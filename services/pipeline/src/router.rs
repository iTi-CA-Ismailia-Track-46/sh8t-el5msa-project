use crate::{
    REGISTRY_URL,
    clients::CrudApiClient,
    config::Config,
    pipeline::{create_build_job, watch_and_deploy},
    util::{self, UpdateDeploymentStatusRequest},
};
use axum::{
    Json, Router,
    extract::{Path, State},
    response,
    routing::{get, post},
};
use dashmap::DashMap;
use kube::Client;
use serde::{Deserialize, Serialize};
use std::sync::Arc;
use tracing::{error, info, warn};

#[derive(Serialize, Clone, Debug)]
#[serde(tag = "type", rename_all = "lowercase")]
pub enum BuildStatus {
    Building,
    Deploying,
    Running { url: String },
    Failed { reason: String },
}

pub struct AppState {
    pub status: BuildStatus,
}

pub type StatusStore = Arc<DashMap<String, AppState>>;

#[derive(Clone)]
pub struct Context {
    pub config: Config,
    pub kube_client: kube::Client,
    pub crud_api_client: CrudApiClient,
    // TODO: remove
    pub status_store: StatusStore,
}

impl Context {
    pub async fn try_initialize() -> anyhow::Result<Context> {
        let config = Config::load()?;

        Ok(Context {
            kube_client: kube::Client::try_default().await?,
            crud_api_client: CrudApiClient::new(
                reqwest::Client::new(),
                &config.update_deployment_url,
            ),
            status_store: Arc::new(DashMap::new()),
            config,
        })
    }
}

pub async fn create_router() -> anyhow::Result<Router> {
    let context = Context::try_initialize().await?;

    Ok(Router::new()
        .route("/deploy", post(deploy_handler))
        .route("/status/{job_name}", get(status_handler))
        .with_state(context))
}

#[derive(Deserialize)]
pub struct EnvVar {
    pub name: String,
    pub value: String,
}

#[derive(Deserialize)]
pub struct DeployRequest {
    pub git_url: String,
    pub git_branch: String,
    pub commit_sha: Option<String>,
    pub app_name: String,
    pub app_port: u16,
    pub env_vars: Vec<EnvVar>,
}

#[derive(Serialize)]
struct DeployResponse {
    job_name: String,
    status: BuildStatus,
}

async fn deploy_handler(
    State(Context {
        status_store: store,
        ..
    }): State<Context>,
    Json(req): Json<DeployRequest>,
) -> response::Result<Json<DeployResponse>> {
    info!(
        app_name = %req.app_name,
        git_branch = %req.git_branch,
        git_url = %req.git_url,
        app_port = req.app_port,
        "received deploy request"
    );

    let client = Client::try_default().await.map_err(|e| {
        error!(error = %e, "failed to initialize kube client");
        "Couldn't initialize Kube client"
    })?;

    let job_name = create_build_job(
        &client,
        REGISTRY_URL,
        &req.app_name,
        &req.git_url,
        &req.git_branch,
        &req.commit_sha,
    )
    .await
    .map_err(|e| {
        error!(
            error = %e,
            app_name = %req.app_name,
            git_branch = %req.git_branch,
            "failed to create kaniko build job"
        );
        "Failed to run Kaniko job"
    })?;

    info!(
        job_name = %job_name,
        app_name = %req.app_name,
        "build job created; setting status=building"
    );

    store.insert(
        job_name.clone(),
        AppState {
            status: BuildStatus::Building,
        },
    );

    let job_name_clone = job_name.clone();
    tokio::spawn(async move {
        info!(job_name = %job_name_clone, "spawned background build/deploy watcher");
        let image_tag = watch_and_deploy(client, job_name_clone.clone(), &req, &store).await;
        let current_status = store
            .get(&job_name_clone)
            .map(|s| s.status.clone())
            .expect("job must be there");

        let req = UpdateDeploymentStatusRequest {
            job_name: job_name_clone.clone(),
            status: current_status,
            image_tag,
        };

        info!(job_name = %job_name_clone, "triggering background status update to crud-api");
        if let Err(e) = util::send_update_deployment_req(req).await {
            error!(job_name = %job_name_clone, error = %e, "background status update failed");
        }
    });

    info!(job_name = %job_name, "responding to deploy request");

    response::Result::Ok(Json(DeployResponse {
        job_name,
        status: BuildStatus::Building,
    }))
}

async fn status_handler(
    State(Context {
        status_store: store,
        ..
    }): State<Context>,
    Path(job_name): Path<String>,
) -> Json<Option<BuildStatus>> {
    let status = store.get(&job_name).map(|s| s.status.clone());

    match &status {
        Some(BuildStatus::Building) => {
            info!(job_name = %job_name, status = "building", "status lookup")
        }
        Some(BuildStatus::Deploying) => {
            info!(job_name = %job_name, status = "deploying", "status lookup")
        }
        Some(BuildStatus::Running { url }) => {
            info!(job_name = %job_name, status = "running", url = %url, "status lookup")
        }
        Some(BuildStatus::Failed { reason }) => {
            warn!(job_name = %job_name, status = "failed", reason = %reason, "status lookup")
        }
        None => warn!(job_name = %job_name, "status lookup for unknown job"),
    }

    Json(status)
}
