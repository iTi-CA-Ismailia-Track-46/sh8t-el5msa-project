use crate::{clients::CrudApiClient, config::Config};
use axum::{Router, routing::post};

pub mod dtos;
mod errors;
mod handlers;

#[derive(Clone)]
pub struct Context {
    pub config: Config,
    pub kube_client: kube::Client,
    pub crud_api_client: CrudApiClient,
}

impl Context {
    pub async fn try_initialize(config: Config) -> anyhow::Result<Context> {
        Ok(Context {
            kube_client: kube::Client::try_default().await?,
            crud_api_client: CrudApiClient::new(
                reqwest::Client::new(),
                &config.update_deployment_url,
            ),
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
