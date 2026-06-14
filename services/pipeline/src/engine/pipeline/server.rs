use tracing::{error, info, info_span, instrument};

use crate::{
    api::{Context, dtos::BuildStatusDto},
    engine::{
        deployer::Deployer,
        types::ServerAppConfig,
        watch::{wait_for_deployment, wait_for_job},
    },
};

/// Orchestration for server apps: build image → deploy → create route
#[instrument(
    name = "pipeline.watch_and_deploy",
    skip(context, deployer),
    fields(job_name = ?job_name)
)]
pub async fn orchestrate(
    context: &Context,
    job_name: Option<&str>,
    env_vars: &[crate::engine::types::EnvVar],
    config: ServerAppConfig,
    correlation_id: &str,
    deployer: &Deployer,
) -> Result<(String, String), String> {
    let app_name = &deployer.app_name;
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

    let image_name = Deployer::generate_image_name(
        Some(&context.config.registry_url),
        app_name,
        &config.reference,
    );
    info!(
        %image_name,
        namespace = context.config.apps_namespace,
        "starting deployment apply"
    );

    let http_route_url = deployer
        .apply_full_infra(context, &image_name, config.port, env_vars)
        .await?;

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
