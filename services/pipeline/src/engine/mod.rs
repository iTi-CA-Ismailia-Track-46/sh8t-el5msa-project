use crate::api::Context;
use crate::api::dtos::{AppTypeDto, BuildStatusDto};
use crate::engine::deploy::{create_deployment, create_elasti_service, create_http_route};
use crate::engine::types::{DeployParams, DeploymentTaskParams};
use crate::engine::watch::{wait_for_deployment, wait_for_job};
use tracing::{error, info, info_span, instrument};

pub use build::create_build_job;

mod build;
mod deploy;
pub mod types;
mod watch;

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

    let deployment_params = DeployParams {
        app_name: &params.app_name,
        app_namespace: &context.config.apps_namespace,
        image_name: &image_name,
        port: params.app_port,
        env_vars: &params.env_vars,
    };

    let http_route_url = match create_deployment(&context.kube_client, deployment_params).await {
        Ok(_) => {
            info!("deployment applied successfully, creating httproute");
            match create_http_route(
                &context.kube_client,
                &params.app_name,
                &context.config.apps_namespace,
                &context.config.base_domain_name,
            )
            .await
            {
                Ok(url) => {
                    info!(
                        app_name = %params.app_name,
                        image = %image_name,
                        "updating build status to deploying"
                    );

                    match create_elasti_service(
                        &context.kube_client,
                        &params.app_name,
                        &context.config.apps_namespace,
                        &context.config.elastiservice_prom_url,
                    )
                    .await
                    {
                        Ok(_) => info!("ElastiService created successfully"),
                        Err(e) => {
                            error!(
                                error = %e,
                                app_name = %params.app_name,
                                namespace = %context.config.apps_namespace,
                                "failed to create ElastiService"
                            );
                            return Err(format!("couldn't create elasti service: {}", e));
                        }
                    };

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
                        url = %url,
                        "deployment complete, application is running"
                    );
                    url
                }
                Err(e) => {
                    error!(
                        error = %e,
                        "httproute creation failed, marking job as failed"
                    );
                    return Err(e.to_string());
                }
            }
        }
        Err(e) => {
            error!(
                error = %e,
                "deployment failed, marking job as failed"
            );
            return Err(e.to_string());
        }
    };

    info!(%http_route_url, "httproute created successfully");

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
