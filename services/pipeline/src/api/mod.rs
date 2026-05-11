use crate::{clients::CrudApiClient, config::Config, engine::types::BuildState};
use axum::{Router, routing::post};
use dashmap::DashMap;
use std::sync::Arc;

pub mod dtos;
mod handlers;
mod errors;

pub type StatusStore = Arc<DashMap<String, BuildState>>;

#[derive(Clone)]
pub struct Context {
    pub config: Config,
    pub kube_client: kube::Client,
    pub crud_api_client: CrudApiClient,
    // TODO: remove
    pub status_store: StatusStore,
}

impl Context {
    pub async fn try_initialize(config: Config) -> anyhow::Result<Context> {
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

pub async fn create_router(config: Config) -> anyhow::Result<Router> {
    let context = Context::try_initialize(config).await?;

    Ok(Router::new()
        .route("/deploy", post(handlers::deploy_handler))
        // .route("/status/{job_name}", get(status_handler))
        .with_state(context))
}
