use anyhow::bail;
use futures::io::Lines;
use futures::{AsyncBufReadExt, StreamExt};
use k8s_openapi::api::batch::v1::Job;
use k8s_openapi::api::core::v1::Pod;
use kube::api::{ListParams, LogParams};
use kube::runtime::watcher::{self, Config};
use kube::{Api, Client};
use tracing::{debug, error, info, warn};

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

pub async fn get_job_log_stream(
    client: Client,
    job_name: String,
    build_namespace: String,
) -> anyhow::Result<Lines<impl futures::AsyncBufRead>> {
    let lp = ListParams::default().labels(&format!("job-name={job_name}"));
    let api = Api::<Pod>::namespaced(client, &build_namespace);
    let pod_list = api.list(&lp).await?;

    if let Some(Some(pod_name)) = pod_list.items.first().map(|p| &p.metadata.name) {
        let log_params = LogParams {
            follow: true,
            timestamps: true,
            ..Default::default()
        };
        let log_stream = api.log_stream(pod_name, &log_params).await?;

        return Ok(log_stream.lines());
    }

    // TODO: Code smell?
    bail!("Job not found")
}
