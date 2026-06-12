use crate::api::dtos::BuildStatusDto;
use crate::api::dtos::{DeployRequestDto, DeployResponseDto, DeployStrategyDto};
use crate::api::{Context, errors::AppError};
use crate::engine::deploy::{
    create_elasti_service, create_http_route, create_service, generate_app_url,
};
use crate::engine::types::{
    AppConfig, DeployParams, DeploymentTaskParams, DockerImageAppConfig, ServerAppConfig,
    ServerBuildParams, StaticBuildParams,
};
use crate::engine::watch::{wait_for_deployment, wait_for_job};
use tracing::{error, info, info_span, instrument};

pub use build::create_build_job;
use deploy::create_deployment;

mod build;
mod deploy;
pub mod types;
mod watch;

pub async fn handle_deployment_request(
    context: Context,
    req: DeployRequestDto,
    correlation_id: String,
) -> Result<DeployResponseDto, AppError> {
    let deploy_strategy = req.strategy.clone();
    let deploy_params: DeploymentTaskParams = req.into();

    if let AppConfig::Server(ref c) = deploy_params.app_config {
        let plain_image_tag = generate_image_name(None, &deploy_params.app_name, &c.reference);

        if matches!(deploy_strategy, DeployStrategyDto::PreferFastPath)
            && context
                .registry_api_client
                .image_exists(&plain_image_tag)
                .await?
        {
            info!(image_tag = %plain_image_tag, "image found in registry; performing fast-path deployment (patch only)");

            let full_image_tag = generate_image_name(
                Some(&context.config.registry_url),
                &deploy_params.app_name,
                &c.reference,
            );

            let deployment_params = DeployParams {
                app_name: &deploy_params.app_name,
                app_namespace: &context.config.apps_namespace,
                image_name: &full_image_tag,
                port: c.port,
                env_vars: &deploy_params.env_vars,
            };

            // Only patch the deployment in the fast path
            create_deployment(&context.kube_client, deployment_params).await?;

            // Generate URL
            let url = generate_app_url(&deploy_params.app_name, &context.config.base_domain_name);

            // Wait for readiness
            wait_for_deployment(
                context.kube_client.clone(),
                &deploy_params.app_name,
                &context.config.apps_namespace,
                context.config.deployment_wait_timeout,
            )
            .await
            .map_err(AppError::Internal)?;

            info!(app_name = %deploy_params.app_name, "fast-path deployment successful");

            return Ok(DeployResponseDto {
                job_name: None,
                status: BuildStatusDto::Running { url },
            });
        }
    }

    info!(
        app_name = %deploy_params.app_name,
        strategy = ?deploy_strategy,
        "proceeding with full build pipeline"
    );

    let job_name = match deploy_params.app_config {
        AppConfig::Server(ref c) => {
            let github_token = context
                .github_api_client
                .get_token(&c.repo_url, &correlation_id)
                .await?;

            let params = ServerBuildParams {
                app_name: &deploy_params.app_name,
                build_namespace: &context.config.build_namespace,
                image_registry: &context.config.registry_url,
                max_build_seconds: context.config.max_build_seconds,
                reference: &c.reference,
                repo_url: &c.repo_url,
                root_directory: &c.root_directory,
                dockerfile_path: &c.dockerfile_path,
                github_token: &github_token,
            };
            create_build_job(&context.kube_client, &params)
                .await
                .map(Some)
        }
        AppConfig::Static(ref c) => {
            let github_token = context
                .github_api_client
                .get_token(&c.repo_url, &correlation_id)
                .await?;

            let params = StaticBuildParams {
                app_name: &deploy_params.app_name,
                build_namespace: &context.config.build_namespace,
                max_build_seconds: context.config.max_build_seconds,
                reference: &c.reference,
                repo_url: &c.repo_url,
                root_directory: &c.root_directory,
                build_command: &c.build_command,
                dist_folder: &c.output_dir,
                env_vars: &deploy_params.env_vars,
                minio_server_url: &context.config.minio_server_url,
                minio_access_key: &context.config.minio_access_key,
                minio_secret_key: &context.config.minio_secret_key,
                github_token: &github_token,
            };
            create_build_job(&context.kube_client, &params)
                .await
                .map(Some)
        }
        AppConfig::DockerImage(_) => Ok(None),
    }
    .map_err(|e| {
        error!(
            error = %e,
            app_name = %deploy_params.app_name,
            "failed to create build job"
        );
        AppError::KubeError(format!("Failed to create build job: {e}"))
    })?;

    info!(?job_name, "build job created; spawning background pipeline");

    spawn_pipeline(
        context.clone(),
        job_name.clone(),
        deploy_params,
        correlation_id,
    );

    Ok(DeployResponseDto {
        job_name,
        status: BuildStatusDto::Building,
    })
}

/// Spawns the pipeline orchestration in a background task.
pub fn spawn_pipeline(
    context: Context,
    job_name: Option<String>,
    params: DeploymentTaskParams,
    correlation_id: String,
) {
    tokio::spawn(async move {
        info!(
            correlationId = %correlation_id,
            job_name = job_name.as_deref().unwrap_or("none"),
            app_type = ?&params.app_config,
            "background execution thread started"
        );

        let (image_tag, status) = match params.app_config {
            AppConfig::Server(c) => {
                match orchestrate_server_pipeline(
                    &context,
                    job_name.as_deref(),
                    &params.app_name,
                    &params.env_vars,
                    c,
                    &correlation_id,
                )
                .await
                {
                    Ok((image_tag, url)) => (Some(image_tag), BuildStatusDto::Running { url }),
                    Err(reason) => (None, BuildStatusDto::Failed { reason }),
                }
            }
            AppConfig::Static(_) => {
                match orchestrate_static_pipeline(
                    &context,
                    job_name.as_deref(),
                    &params.app_name,
                    &params.env_vars,
                )
                .await
                {
                    Ok(url) => (None, BuildStatusDto::Running { url }),
                    Err(reason) => (None, BuildStatusDto::Failed { reason }),
                }
            }
            AppConfig::DockerImage(c) => {
                match orchestrate_docker_image_pipeline(
                    &context,
                    &params.app_name,
                    &params.env_vars,
                    c,
                    &correlation_id,
                )
                .await
                {
                    Ok((image_tag, url)) => (Some(image_tag), BuildStatusDto::Running { url }),
                    Err(reason) => (None, BuildStatusDto::Failed { reason }),
                }
            }
        };

        info!(
            correlationId = %correlation_id,
            job_name = job_name.as_deref(),
            "triggering pipeline status update to crud-api"
        );
        if let Err(e) = context
            .crud_api_client
            .update_status(job_name.as_deref(), status, image_tag, &correlation_id)
            .await
        {
            error!(
                correlationId = %correlation_id,
                job_name = ?job_name,
                error = %e,
                "background status update failed"
            );
        }
    });
}

/// Orchestration for server apps: build image → deploy → create route
#[instrument(
    name = "pipeline.watch_and_deploy",
    skip(context),
    fields(job_name = ?job_name)
)]
pub async fn orchestrate_server_pipeline(
    context: &Context,
    job_name: Option<&str>,
    app_name: &str,
    env_vars: &[crate::engine::types::EnvVar],
    config: ServerAppConfig,
    correlation_id: &str,
) -> Result<(String, String), String> {
    let orchestration_span = info_span!(
        "pipeline.orchestration",
        app_name = %app_name,
        reference = %config.reference);

    let _enter = orchestration_span.enter();

    info!("waiting for build job completion");
    let success = wait_for_job(
        context.kube_client.clone(),
        job_name.expect("Must exist in server pipeline"),
        &context.config.build_namespace,
    )
    .await;
    info!(build_succeeded = success, "build job watcher completed");

    if !success {
        error!("kaniko build failed, marking job as failed");
        return Err("Kaniko build failed".to_string());
    }

    let image_name = format!(
        "{}/{}:{}",
        context.config.registry_url, app_name, config.reference
    );
    info!(
        %image_name,
        namespace = context.config.apps_namespace,
        "starting deployment apply"
    );

    let http_route_url =
        apply_server_infrastructure(context, app_name, &image_name, config.port, env_vars).await?;

    info!("deployment infrastructure applied successfully");

    info!(
        app_name = %app_name,
        image = %image_name,
        "updating build status to deploying"
    );

    context
        .crud_api_client
        .update_status(
            job_name,
            BuildStatusDto::Deploying,
            Some(image_name.clone()),
            correlation_id,
        )
        .await
        .map_err(|e| e.to_string())?;

    info!(
        app_name = %app_name,
        namespace = %context.config.apps_namespace,
        "starting deployment wait"
    );
    wait_for_deployment(
        context.kube_client.clone(),
        app_name,
        &context.config.apps_namespace,
        context.config.deployment_wait_timeout,
    )
    .await?;

    info!(
        app_name = %app_name,
        url = %http_route_url,
        "deployment complete, application is running"
    );

    Ok((image_name, http_route_url.to_string()))
}

/// Orchestration for static apps: just wait for build job
#[instrument(
    name = "pipeline.static_build",
    skip(context),
    fields(job_name = ?job_name)
)]
pub async fn orchestrate_static_pipeline(
    context: &Context,
    job_name: Option<&str>,
    app_name: &str,
    env_vars: &[crate::engine::types::EnvVar],
) -> Result<String, String> {
    info!("waiting for static build job completion");
    let success = wait_for_job(
        context.kube_client.clone(),
        job_name.expect("Must exist in static pipeline"),
        &context.config.build_namespace,
    )
    .await;
    info!(
        build_succeeded = success,
        "static build job watcher completed"
    );

    if !success {
        error!("static build job failed, marking as failed");
        return Err("Static build failed".to_string());
    }

    let static_url = format!("https://{}.{}", app_name, context.config.base_domain_name);
    info!(%static_url, "static app built successfully");

    Ok(static_url)
}

/// Orchestration for docker image apps: deploy → create route
#[instrument(name = "pipeline.watch_and_deploy", skip(context))]
pub async fn orchestrate_docker_image_pipeline(
    context: &Context,
    app_name: &str,
    env_vars: &[crate::engine::types::EnvVar],
    config: DockerImageAppConfig,
    correlation_id: &str,
) -> Result<(String, String), String> {
    let orchestration_span = info_span!(
        "pipeline.orchestration",
        app_name = %app_name,
        image_ref = %config.image_ref,
        app_port = config.port
    );
    let _enter = orchestration_span.enter();

    info!(
        image_name = %config.image_ref,
        namespace = context.config.apps_namespace,
        "starting deployment apply"
    );

    let http_route_url =
        apply_server_infrastructure(context, app_name, &config.image_ref, config.port, env_vars)
            .await?;

    info!("deployment infrastructure applied successfully");

    info!(
        app_name = %app_name,
        image = %config.image_ref,
        "updating build status to deploying"
    );

    context
        .crud_api_client
        .update_status(
            None,
            BuildStatusDto::Deploying,
            Some(config.image_ref.clone()),
            correlation_id,
        )
        .await
        .map_err(|e| e.to_string())?;

    info!(
        app_name = %app_name,
        namespace = %context.config.apps_namespace,
        "starting deployment wait"
    );
    wait_for_deployment(
        context.kube_client.clone(),
        app_name,
        &context.config.apps_namespace,
        context.config.deployment_wait_timeout,
    )
    .await?;

    info!(
        app_name = %app_name,
        url = %http_route_url,
        "deployment complete, application is running"
    );

    Ok((config.image_ref, http_route_url.to_string()))
}

/// Internal helper to apply all Kubernetes resources for a server application.
/// Returns the public URL of the application.
async fn apply_server_infrastructure(
    context: &Context,
    app_name: &str,
    image_name: &str,
    port: u16,
    env_vars: &[crate::engine::types::EnvVar],
) -> Result<String, String> {
    let deployment_params = DeployParams {
        app_name,
        app_namespace: &context.config.apps_namespace,
        image_name,
        port,
        env_vars,
    };

    create_deployment(&context.kube_client, deployment_params)
        .await
        .map_err(|e| e.to_string())?;

    create_service(
        &context.kube_client,
        app_name,
        &context.config.apps_namespace,
        port,
    )
    .await
    .map_err(|e| e.to_string())?;

    let url = create_http_route(
        &context.kube_client,
        app_name,
        &context.config.apps_namespace,
        &context.config.base_domain_name,
    )
    .await
    .map_err(|e| e.to_string())?;

    create_elasti_service(
        &context.kube_client,
        app_name,
        &context.config.apps_namespace,
        &context.config.elastiservice_prom_url,
        context.config.elastiservice_cooldown_period,
    )
    .await
    .map_err(|e| e.to_string())?;

    Ok(url)
}

fn generate_image_name(registry_url: Option<&str>, app_name: &str, reference: &str) -> String {
    match registry_url {
        Some(url) => format!("{}/{}:{}", url, app_name, reference),
        None => format!("{}:{}", app_name, reference),
    }
}
