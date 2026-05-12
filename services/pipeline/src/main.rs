use tracing::info;
use tracing_subscriber::{EnvFilter, fmt};

use crate::{api::create_router, config::Config};

mod api;
mod clients;
mod config;
mod engine;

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

    let config = Config::load()?;

    info!(port = config.app_port, "starting pipeline service");

    let listener = tokio::net::TcpListener::bind(format!("0.0.0.0:{}", config.app_port)).await?;
    info!(addr = %listener.local_addr()?, "tcp listener bound");

    let app = create_router(config).await?;
    info!("router initialized; serving requests");

    axum::serve(listener, app).await?;

    Ok(())
}
