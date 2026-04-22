use crate::pipeline::deploy::create_deployment;
use crate::pipeline::watch::wait_for_job;
use crate::router::{AppState, BuildStatus, DeployRequest, StatusStore};
use crate::{APPS_NAMESPACE, REGISTRY_URL};
use kube::Client;

pub use build::create_build_job;

mod build;
mod deploy;
mod watch;

pub async fn watch_and_deploy(
    client: Client,
    job_name: String,
    req: DeployRequest,
    store: StatusStore,
) {
    let success = wait_for_job(client.clone(), job_name.clone()).await;

    if !success {
        store.insert(
            job_name.clone(),
            AppState {
                status: BuildStatus::Failed {
                    reason: "Kaniko build failed".into(),
                },
            },
        );

        return;
    }

    store.insert(
        job_name.clone(),
        AppState {
            status: BuildStatus::Deploying,
        },
    );

    let image = format!("{REGISTRY_URL}/{}:{}", req.app_name, req.git_ref);

    match create_deployment(&client, &req.app_name, req.app_port, &image, APPS_NAMESPACE).await {
        Ok(url) => {
            store.insert(
                job_name.clone(),
                AppState {
                    status: BuildStatus::Running { url },
                },
            );
        }
        Err(e) => {
            store.insert(
                job_name.clone(),
                AppState {
                    status: BuildStatus::Failed {
                        reason: e.to_string(),
                    },
                },
            );
        }
    }
}
