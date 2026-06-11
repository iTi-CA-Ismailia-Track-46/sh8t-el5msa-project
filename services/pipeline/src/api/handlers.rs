use crate::{
    api::{
        Context,
        dtos::{DeployRequestDto, DeployResponseDto},
        errors::{AppError, ErrorResponseDto},
    },
    engine,
};
use axum::{
    body::Bytes,
    extract::{Extension, Path, State},
    http::StatusCode,
    response::{self, Json},
};
use tracing::{error, info};

#[utoipa::path(
    delete,
    path = "/apps/{appName}",
    params(
        ("appName" = String, Path, description = "Name of the application to delete")
    ),
    responses(
        (status = 204, description = "Application images successfully scheduled for deletion"),
        (status = 500, description = "Internal server error during deletion", body = ErrorResponseDto)
    )
)]
pub async fn delete_app_handler(
    State(context): State<Context>,
    Path(app_name): Path<String>,
    Extension(correlation_id): Extension<String>,
) -> Result<StatusCode, AppError> {
    info!(
        correlationId = %correlation_id,
        app_name = %app_name,
        "received request to delete app images"
    );

    // This currently only deletes images from the Zot registry.
    // It can be extended later to delete all Kubernetes resources for the app.
    context
        .registry_api_client
        .delete_image(&app_name)
        .await
        .map_err(|e| {
            error!(
                correlationId = %correlation_id,
                app_name = %app_name,
                error = %e,
                "failed to delete images from registry"
            );
            AppError::Internal(format!("Failed to delete images for {}: {}", app_name, e))
        })?;

    info!(
        correlationId = %correlation_id,
        app_name = %app_name,
        "successfully deleted app images from registry"
    );

    Ok(StatusCode::NO_CONTENT)
}

#[utoipa::path(
    post,
    path = "/deploy",
    request_body = DeployRequestDto,
    responses(
        (status = 200, description = "Build job created or deployment updated", body = DeployResponseDto),
        (status = 422, description = "Invalid request body", body = ErrorResponseDto),
        (status = 502, description = "Build job creation failed", body = ErrorResponseDto),
        (status = 500, description = "Internal server error", body = ErrorResponseDto)
    )
)]
pub async fn deploy_handler(
    State(context): State<Context>,
    Extension(correlation_id): Extension<String>,
    body: Bytes,
) -> response::Result<Json<DeployResponseDto>, AppError> {
    let body_text = String::from_utf8_lossy(&body);
    info!(
        correlationId = %correlation_id,
        payload = %body_text,
        "received deploy request payload"
    );

    let req: DeployRequestDto = serde_json::from_slice(&body).map_err(|error| {
        error!(
            correlationId = %correlation_id,
            error = %error,
            payload = %body_text,
            "failed to deserialize deploy request body"
        );
        AppError::Validation(format!(
            "Failed to deserialize the JSON body into the target type: {error}"
        ))
    })?;

    info!(
        correlationId = %correlation_id,
        app_name = %req.app_name,
        git_branch = %req.git_branch,
        git_url = %req.git_url,
        "delegating deploy request to engine"
    );

    let response = engine::handle_deployment_request(context, req, correlation_id.clone()).await?;

    Ok(Json(response))
}

#[utoipa::path(
    get,
    path = "/healthz",
    responses((status = 200, description = "Service is alive", body = String))
)]
pub async fn healthz_handler() -> &'static str {
    "OK"
}

#[utoipa::path(
    get,
    path = "/readyz",
    responses(
        (status = 200, description = "Service is ready", body = String),
        (status = 500, description = "Dependency check failed", body = ErrorResponseDto)
    )
)]
pub async fn readyz_handler(State(context): State<Context>) -> Result<&'static str, AppError> {
    context.kube_client.apiserver_version().await.map_err(|e| {
        error!(
            error = %e,
            "Readiness check failed: Kubernetes API server unreachable"
        );
        AppError::Internal("Kubernetes API unreachable".to_string())
    })?;

    Ok("OK")
}
