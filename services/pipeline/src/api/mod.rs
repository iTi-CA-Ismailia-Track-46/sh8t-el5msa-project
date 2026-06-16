use crate::{
    clients::{CrudApiClient, GitHubApiClient, RegistryApiClient},
    config::Config,
};
use axum::{
    Router,
    extract::Request,
    http::HeaderValue,
    middleware::{self, Next},
    response::Response,
    routing::{delete, get, post},
};
use std::time::Instant;
use tracing::{debug, error, info, warn};
use utoipa::OpenApi;
use utoipa_scalar::{Scalar, Servable};
use uuid::Uuid;

pub mod dtos;
pub mod errors;
mod handlers;

#[derive(OpenApi)]
#[openapi(
    paths(
        handlers::healthz_handler,
        handlers::readyz_handler,

        // Apps
        handlers::deploy_handler,
        handlers::delete_app_handler,

        // Databases
        handlers::create_db_handler,
        handlers::delete_db_handler
    ),
    components(schemas(
        dtos::EnvVarDto,
        dtos::AppTypeDto,
        dtos::ServerConfigDto,
        dtos::StaticConfigDto,
        dtos::DeployRequestDto,
        dtos::DeployResponseDto,
        dtos::CreateDbRequestDto,
        dtos::DatabaseTypeDto,
        dtos::BuildStatusDto,
        errors::ErrorResponseDto
    )),
    info(
        title = "Pipeline Service API",
        version = "0.1.0",
        description = "Build and deployment pipeline service for managing application deployments"
    )
)]
struct ApiDoc;

#[derive(Clone)]
pub struct Context {
    pub config: Config,
    pub kube_client: kube::Client,
    pub crud_api_client: CrudApiClient,
    pub github_api_client: GitHubApiClient,
    pub registry_api_client: RegistryApiClient,
}

impl Context {
    pub async fn try_initialize(config: Config) -> anyhow::Result<Context> {
        Ok(Context {
            kube_client: kube::Client::try_default().await?,
            crud_api_client: CrudApiClient::new(
                reqwest::Client::new(),
                &config.update_deployment_url,
            ),
            github_api_client: GitHubApiClient::new(
                reqwest::Client::new(),
                &config.github_token_url,
            ),
            registry_api_client: RegistryApiClient::new(
                &config.registry_url,
                &config.registry_ca_path,
            )?,
            config,
        })
    }
}

pub const CORRELATION_ID_HEADER: &str = "x-correlation-id";
pub const REQUEST_ID_HEADER: &str = "x-request-id";

fn correlation_id_from_request(request: &Request) -> String {
    request
        .headers()
        .get(CORRELATION_ID_HEADER)
        .or_else(|| request.headers().get(REQUEST_ID_HEADER))
        .and_then(|value| value.to_str().ok())
        .filter(|value| !value.is_empty())
        .map(std::borrow::ToOwned::to_owned)
        .unwrap_or_else(|| Uuid::new_v4().to_string())
}

async fn correlation_logging_middleware(mut request: Request, next: Next) -> Response {
    let started_at = Instant::now();
    let correlation_id = correlation_id_from_request(&request);
    request
        .extensions_mut()
        .insert::<String>(correlation_id.clone());

    let method = request.method().clone();
    let path = request.uri().path().to_string();
    let mut response = next.run(request).await;

    if let Ok(header_value) = HeaderValue::from_str(&correlation_id) {
        response
            .headers_mut()
            .insert(CORRELATION_ID_HEADER, header_value.clone());
        response
            .headers_mut()
            .insert(REQUEST_ID_HEADER, header_value);
    }

    let status = response.status();
    let duration_ms = started_at.elapsed().as_millis();
    let level_message = "http_request_completed";
    let loggable_error = response.extensions().get::<errors::LoggableError>();

    macro_rules! log_request_completed {
        ($log_macro:ident) => {
            if let Some(err) = loggable_error {
                $log_macro!(
                    correlationId = %correlation_id,
                    method = %method,
                    path = %path,
                    status = status.as_u16(),
                    durationMs = duration_ms,
                    error = %err.0,
                    "{level_message}"
                )
            } else {
                $log_macro!(
                    correlationId = %correlation_id,
                    method = %method,
                    path = %path,
                    status = status.as_u16(),
                    durationMs = duration_ms,
                    "{level_message}"
                )
            }
        };
    }
    if status.is_server_error() {
        log_request_completed!(error);
    } else if status.is_client_error() {
        log_request_completed!(warn);
    } else if path == "/healthz" || path == "/readyz" {
        log_request_completed!(debug);
    } else {
        log_request_completed!(info);
    }

    response
}

pub async fn create_router(config: Config) -> anyhow::Result<Router> {
    let context = Context::try_initialize(config).await?;
    let api = ApiDoc::openapi();
    let api_json = serde_json::to_string(&api)?;
    let docs_router = Scalar::with_url("/docs", api);

    Ok(Router::new()
        .route("/deploy", post(handlers::deploy_handler))
        .route("/apps/{appName}", delete(handlers::delete_app_handler))
        .route("/databases", post(handlers::create_db_handler))
        .route("/databases/{dbName}", delete(handlers::delete_db_handler))
        .route("/healthz", get(handlers::healthz_handler))
        .route("/readyz", get(handlers::readyz_handler))
        .route(
            "/api-docs",
            get(async move || {
                Response::builder()
                    .header(axum::http::header::CONTENT_TYPE, "application/json")
                    .body(axum::body::Body::from(api_json))
                    .expect("Must be valid JSON")
            }),
        )
        .merge(docs_router)
        .layer(middleware::from_fn(correlation_logging_middleware))
        .with_state(context))
}
