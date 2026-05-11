use crate::api::Context;
use crate::engine::deploy::{create_deployment, create_http_route};
use crate::engine::types::{BuildState, DeployParams, DeploymentTaskParams, PipelineStatus};
use crate::engine::watch::wait_for_job;
use tracing::{error, info, info_span, instrument};

pub use build::create_build_job;

mod build;
mod deploy;
pub mod types;
mod watch;

#[instrument(
    name = "pipeline.watch_and_deploy",
    skip(context),
    fields(job_name = %job_name)
)]
pub async fn watch_and_deploy(
    context: &Context,
    job_name: &str,
    params: DeploymentTaskParams,
) -> Option<String> {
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
        context.status_store.insert(
            job_name.to_string(),
            BuildState {
                status: PipelineStatus::Failed {
                    reason: "Kaniko build failed".into(),
                },
            },
        );
        return None;
    }

    // NOTE: I guess this gets overridden quickly as create_deployment doesn't wait until resources are actually created
    info!("build succeeded, transitioning status to deploying");
    context.status_store.insert(
        job_name.to_string(),
        BuildState {
            status: PipelineStatus::Deploying,
        },
    );

    let image = format!(
        "{}/{}:{}",
        context.config.registry_url, params.app_name, params.reference
    );
    info!(%image, namespace = context.config.apps_namespace, "starting deployment apply");

    let deployment_params = DeployParams {
        app_name: &params.app_name,
        app_namespace: &context.config.apps_namespace,
        image_name: &image,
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
            )
            .await
            {
                Ok(url) => url,
                Err(e) => {
                    error!(error = %e, "httproute creation failed, marking job as failed");
                    context.status_store.insert(
                        job_name.to_string(),
                        BuildState {
                            status: PipelineStatus::Failed {
                                reason: e.to_string(),
                            },
                        },
                    );
                    return None;
                }
            }
        }
        Err(e) => {
            error!(error = %e, "deployment failed, marking job as failed");
            context.status_store.insert(
                job_name.to_string(),
                BuildState {
                    status: PipelineStatus::Failed {
                        reason: e.to_string(),
                    },
                },
            );
            return None;
        }
    };

    info!(%http_route_url, "httproute created successfully, transitioning to running");
    context.status_store.insert(
        job_name.to_string(),
        BuildState {
            status: PipelineStatus::Running {
                url: http_route_url.to_string(),
            },
        },
    );

    return Some(image);
}
