use crate::router::create_router;
use tracing::info;
use tracing_subscriber::{EnvFilter, fmt};

mod config;
mod pipeline;
mod router;
mod util;
mod clients;

const PORT: u16 = 6969;
pub const REGISTRY_URL: &str = "zot.registry.svc.cluster.local:5000";
pub const BUILD_NAMESPACE: &str = "build-pipeline";
pub const MAX_BUILD_SECONDS: u16 = 300;
// Subject to change (using namespace for each app)
pub const APPS_NAMESPACE: &str = "apps";
pub const UPDATE_DEPLOYMENT_URL: &str = "http://localhost:8080/internal/apps/deployments/status";

#[tokio::main]
async fn main() -> anyhow::Result<()> {
    rustls::crypto::aws_lc_rs::default_provider()
        .install_default()
        .expect("failed to install rustls crypto provider");

    fmt()
        .with_env_filter(
            EnvFilter::try_from_default_env().unwrap_or_else(|_| EnvFilter::new("info")),
        )
        .with_target(true)
        .init();

    info!(port = PORT, "starting pipeline service");

    let listener = tokio::net::TcpListener::bind(format!("0.0.0.0:{PORT}")).await?;
    info!(addr = %listener.local_addr()?, "tcp listener bound");

    let app = create_router().await?;
    info!("router initialized; serving requests");

    axum::serve(listener, app).await?;

    Ok(())
}
