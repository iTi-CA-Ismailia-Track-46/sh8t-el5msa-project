use tracing::{info, info_span, instrument};

use crate::{
    api::{Context, dtos::BuildStatusDto},
    engine::{deployer::Deployer, types::DockerImageAppConfig, watch::wait_for_deployment},
};

/// Orchestration for docker image apps: deploy → create route
#[instrument(name = "pipeline.docker_image_build", skip(context, deployer))]
pub async fn orchestrate(
    context: &Context,
    env_vars: &[crate::engine::types::EnvVar],
    config: DockerImageAppConfig,
    correlation_id: &str,
    deployer: &Deployer,
) -> Result<(String, String), String> {
    let app_name = &deployer.app_name;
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

    let http_route_url = deployer
        .apply_full_infra(&context, &config.image_ref, config.port, env_vars)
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
