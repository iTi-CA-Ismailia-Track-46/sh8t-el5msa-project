use futures::StreamExt;
use k8s_openapi::api::apps::v1::Deployment;
use k8s_openapi::api::batch::v1::Job;
use kube::runtime::wait::{Condition, await_condition};
use kube::runtime::watcher::{self, Config};
use kube::{Api, Client};
use std::time::Duration;
use tracing::{debug, error, info, warn};

fn is_deployment_rolled_out() -> impl Condition<Deployment> {
    |obj: Option<&Deployment>| {
        if let Some(dep) = obj
            && let (Some(status), Some(spec)) = (&dep.status, &dep.spec)
        {
            let desired_replicas = spec.replicas.unwrap_or(1);

            return status.observed_generation.unwrap_or(0) == dep.metadata.generation.unwrap_or(0)
                && status.updated_replicas.unwrap_or(0) == desired_replicas
                && status.ready_replicas.unwrap_or(0) == desired_replicas
                && status.available_replicas.unwrap_or(0) == desired_replicas;
        }
        false
    }
}

pub async fn wait_for_deployment(
    client: Client,
    app_name: &str,
    app_namespace: &str,
    timeout_secs: u64,
) -> Result<(), String> {
    info!(
        app_name = %app_name,
        namespace = %app_namespace,
        timeout_secs,
        "waiting for deployment rollout"
    );

    let api = Api::<Deployment>::namespaced(client, app_namespace);
    let cond_future = await_condition(api, app_name, is_deployment_rolled_out());

    match tokio::time::timeout(Duration::from_secs(timeout_secs), cond_future).await {
        Ok(Ok(_)) => {
            info!(
                app_name = %app_name,
                namespace = %app_namespace,
                "deployment rolled out successfully"
            );
            Ok(())
        }
        Ok(Err(e)) => {
            error!(
                app_name = %app_name,
                namespace = %app_namespace,
                error = %e,
                "failed to watch deployment status"
            );
            Err("Failed to watch deployment status".to_string())
        }
        Err(_) => {
            error!(
                app_name = %app_name,
                namespace = %app_namespace,
                timeout_secs,
                "deployment rollout timeout"
            );
            Err(format!(
                "Application failed to start within {} seconds. Check application logs.",
                timeout_secs
            ))
        }
    }
}

pub async fn wait_for_job(client: Client, job_name: &str, build_namespace: &str) -> bool {
    let api = Api::<Job>::namespaced(client, build_namespace);
    let cfg = Config::default().fields(&format!("metadata.name={job_name}"));

    info!(%job_name, namespace = build_namespace, "starting job watcher");
    let mut stream = watcher::watcher(api, cfg).boxed();

    while let Some(event) = stream.next().await {
        match event {
            Ok(watcher::Event::Apply(job)) => {
                let name = job.metadata.name.unwrap_or_else(|| job_name.to_string());
                if let Some(status) = &job.status {
                    let succeeded = status.succeeded.unwrap_or(0);
                    let failed = status.failed.unwrap_or(0);

                    debug!(job = %name, succeeded, failed, "received apply event with job status");

                    if succeeded > 0 {
                        info!(job = %name, "job completed successfully");
                        return true;
                    }
                    if failed > 0 {
                        warn!(job = %name, "job failed");
                        return false;
                    }
                } else {
                    debug!(job = %name, "received apply event without status");
                }
            }
            Ok(watcher::Event::Delete(job)) => {
                let name = job.metadata.name.unwrap_or_else(|| job_name.to_string());
                warn!(job = %name, "job resource deleted while watching");
            }
            Ok(watcher::Event::Init) => {
                debug!(%job_name, "watcher init event");
            }
            Ok(watcher::Event::InitApply(job)) => {
                let name = job.metadata.name.unwrap_or_else(|| job_name.to_string());
                debug!(job = %name, "watcher init-apply event");
            }
            Ok(watcher::Event::InitDone) => {
                debug!(%job_name, "watcher init done");
            }
            Err(e) => {
                error!(%job_name, error = %e, "watcher stream error");
            }
        }
    }

    warn!(%job_name, "watcher stream ended before terminal job state");
    false
}
