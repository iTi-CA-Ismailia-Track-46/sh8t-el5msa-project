use crate::api::dtos::{
    AppTypeDto, BuildStatusDto, DeployRequestDto, DeployResponseDto, DeployStrategyDto,
};
use crate::api::{Context, errors::AppError};
use crate::engine::deploy::{
    create_elasti_service, create_http_route, create_service, generate_app_url,
};
use crate::engine::types::{
    DeployParams, DeploymentTaskParams, ServerBuildParams, StaticBuildParams,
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
    let app_config = req.app_config.clone();
    let plain_repo_url = req.git_url.clone();
    let deploy_strategy = req.strategy.clone();
    let root_directory = req.root_directory.clone();
    let deploy_params: DeploymentTaskParams = req.into();

    let plain_image_tag =
        generate_image_name(None, &deploy_params.app_name, &deploy_params.reference);

    if let AppTypeDto::Server(ref config) = app_config
        && matches!(deploy_strategy, DeployStrategyDto::PreferFastPath)
        && context
            .registry_api_client
            .image_exists(&plain_image_tag)
            .await?
    {
        info!(image_tag = %plain_image_tag, "image found in registry; performing fast-path deployment (patch only)");

        let full_image_tag = generate_image_name(
            Some(&context.config.registry_url),
            &deploy_params.app_name,
            &deploy_params.reference,
        );

        let deployment_params = DeployParams {
            app_name: &deploy_params.app_name,
            app_namespace: &context.config.apps_namespace,
            image_name: &full_image_tag,
            port: config.port,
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

    info!(
        app_name = %deploy_params.app_name,
        strategy = ?deploy_strategy,
        "proceeding with full build pipeline"
    );

    let github_token = context
        .github_api_client
        .get_token(&plain_repo_url, &correlation_id)
        .await?;

    let job_name = match &app_config {
        AppTypeDto::Server(config) => {
            let params = ServerBuildParams {
                app_name: &deploy_params.app_name,
                build_namespace: &context.config.build_namespace,
                image_registry: &context.config.registry_url,
                max_build_seconds: context.config.max_build_seconds,
                reference: &deploy_params.reference,
                repo_url: &deploy_params.repo_url,
                root_directory: &root_directory,
                dockerfile_path: &config.dockerfile_path,
                github_token: &github_token,
            };
            create_build_job(&context.kube_client, &params).await
        }
        AppTypeDto::Static(config) => {
            let params = StaticBuildParams {
                app_name: &deploy_params.app_name,
                build_namespace: &context.config.build_namespace,
                max_build_seconds: context.config.max_build_seconds,
                reference: &deploy_params.reference,
                repo_url: &plain_repo_url,
                root_directory: &root_directory,
                build_command: &config.build_command,
                dist_folder: &config.output_dir,
                env_vars: &deploy_params.env_vars,
                minio_server_url: &context.config.minio_server_url,
                minio_access_key: &context.config.minio_access_key,
                minio_secret_key: &context.config.minio_secret_key,
                github_token: &github_token,
            };
            create_build_job(&context.kube_client, &params).await
        }
    }
    .map_err(|e| {
        error!(
            error = %e,
            app_name = %deploy_params.app_name,
            "failed to create build job"
        );
        AppError::KubeError(format!("Failed to create build job: {e}"))
    })?;

    info!(job_name = %job_name, "build job created; spawning background pipeline");

    spawn_pipeline(
        context.clone(),
        job_name.clone(),
        deploy_params,
        app_config,
        correlation_id,
    );

    Ok(DeployResponseDto {
        job_name: Some(job_name),
        status: BuildStatusDto::Building,
    })
}

/// Spawns the pipeline orchestration in a background task.
pub fn spawn_pipeline(
    context: Context,
    job_name: String,
    params: DeploymentTaskParams,
    app_type: AppTypeDto,
    correlation_id: String,
) {
    tokio::spawn(async move {
        info!(
            correlationId = %correlation_id,
            job_name = %job_name,
            app_type = ?app_type,
            "background execution thread started"
        );

        let (image_tag, status) = match app_type {
            AppTypeDto::Server(_) => {
                match orchestrate_server_pipeline(&context, &job_name, params, &correlation_id)
                    .await
                {
                    Ok((image_tag, url)) => (Some(image_tag), BuildStatusDto::Running { url }),
                    Err(reason) => (None, BuildStatusDto::Failed { reason }),
                }
            }
            AppTypeDto::Static(_) => {
                match orchestrate_static_pipeline(&context, &job_name, params).await {
                    Ok(url) => (None, BuildStatusDto::Running { url }),
                    Err(reason) => (None, BuildStatusDto::Failed { reason }),
                }
            }
        };

        info!(
            correlationId = %correlation_id,
            job_name = %job_name,
            "triggering pipeline status update to crud-api"
        );
        if let Err(e) = context
            .crud_api_client
            .update_status(&job_name, status, image_tag, &correlation_id)
            .await
        {
            error!(
                correlationId = %correlation_id,
                job_name = %job_name,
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
    fields(job_name = %job_name)
)]
pub async fn orchestrate_server_pipeline(
    context: &Context,
    job_name: &str,
    params: DeploymentTaskParams,
    correlation_id: &str,
) -> Result<(String, String), String> {
    let orchestration_span = info_span!(
        "pipeline.orchestration",
        app_name = %params.app_name,
        reference = %params.reference,
        app_port = params.app_port
    );
    let _enter = orchestration_span.enter();

    info!("waiting for build job completion");
    let success = wait_for_job(
        context.kube_client.clone(),
        job_name,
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
        context.config.registry_url, params.app_name, params.reference
    );
    info!(
        %image_name,
        namespace = context.config.apps_namespace,
        "starting deployment apply"
    );

    let http_route_url = apply_server_infrastructure(
        context,
        &params.app_name,
        &image_name,
        params.app_port,
        &params.env_vars,
    )
    .await?;

    info!("deployment infrastructure applied successfully");

    info!(
        app_name = %params.app_name,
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
        app_name = %params.app_name,
        namespace = %context.config.apps_namespace,
        "starting deployment wait"
    );
    wait_for_deployment(
        context.kube_client.clone(),
        &params.app_name,
        &context.config.apps_namespace,
        context.config.deployment_wait_timeout,
    )
    .await?;

    info!(
        app_name = %params.app_name,
        url = %http_route_url,
        "deployment complete, application is running"
    );

    Ok((image_name, http_route_url.to_string()))
}

/// Orchestration for static apps: just wait for build job
#[instrument(
    name = "pipeline.static_build",
    skip(context),
    fields(job_name = %job_name)
)]
pub async fn orchestrate_static_pipeline(
    context: &Context,
    job_name: &str,
    params: DeploymentTaskParams,
) -> Result<String, String> {
    info!("waiting for static build job completion");
    let success = wait_for_job(
        context.kube_client.clone(),
        job_name,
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

    let static_url = format!(
        "https://{}.{}",
        params.app_name, context.config.base_domain_name
    );
    info!(%static_url, "static app built successfully");

    Ok(static_url)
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
