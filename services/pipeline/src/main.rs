use crate::router::create_router;

mod pipeline;
mod router;

// Also set in Dockerfile
const PORT: u16 = 6969;
pub const REGISTRY_URL: &str = "zot.registry.svc.cluster.local:5000";
pub const BUILD_NAMESPACE: &str = "build-pipeline";
// Subject to change (using namespace for each app)
pub const APPS_NAMESPACE: &str = "apps";

#[tokio::main]
async fn main() -> anyhow::Result<()> {
    let listener = tokio::net::TcpListener::bind(format!("0.0.0.0:{PORT}")).await?;
    let app = create_router();

    axum::serve(listener, app).await?;

    Ok(())
}
