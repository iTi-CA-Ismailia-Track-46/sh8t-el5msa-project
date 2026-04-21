use crate::BUILD_NAMESPACE;
use futures::StreamExt;
use k8s_openapi::api::batch::v1::Job;
use kube::runtime::watcher::{self, Config};
use kube::{Api, Client};

pub(crate) async fn wait_for_job(client: Client, job_name: String) -> bool {
    let api = Api::<Job>::namespaced(client, BUILD_NAMESPACE);
    let cfg = Config::default().fields(&format!("metadata.name={job_name}"));
    let mut stream = watcher::watcher(api, cfg).boxed();

    while let Some(event) = stream.next().await {
        if let Ok(watcher::Event::Apply(job)) = event
            && let Some(status) = &job.status
        {
            if status.succeeded.unwrap_or(0) > 0 {
                return true;
            }
            if status.failed.unwrap_or(0) > 0 {
                return false;
            }
        }
    }

    false
}
