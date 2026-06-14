use tracing::{error, info};

use crate::{
    api::{Context, dtos::BuildStatusDto},
    engine::{
        deployer::Deployer,
        types::{AppConfig, DeploymentRequestParams},
    },
};

mod docker_image;
mod server;
mod static_app;

/// Spawns the pipeline orchestration in a background task.
pub fn spawn(
    context: Context,
    job_name: Option<String>,
    params: DeploymentRequestParams,
    correlation_id: String,
    deployer: Deployer,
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
                match server::orchestrate(
                    &context,
                    job_name.as_deref(),
                    &params.env_vars,
                    c,
                    &correlation_id,
                    &deployer,
                )
                .await
                {
                    Ok((image_tag, url)) => (Some(image_tag), BuildStatusDto::Running { url }),
                    Err(reason) => (None, BuildStatusDto::Failed { reason }),
                }
            }
            AppConfig::Static(_) => {
                match static_app::orchestrate(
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
                match docker_image::orchestrate(
                    &context,
                    &params.env_vars,
                    c,
                    &correlation_id,
                    &deployer,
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
