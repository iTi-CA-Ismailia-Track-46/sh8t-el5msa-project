use tracing::{error, info, instrument};

use crate::{api::Context, engine::watch::wait_for_job};

/// Orchestration for static apps: just wait for build job
#[instrument(
    name = "pipeline.static_build",
    skip(context),
    fields(job_name = ?job_name)
)]
pub async fn orchestrate(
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
