use crate::{
    api::{
        Context,
        dtos::{
            CreateDbRequestDto, DatabaseTypeDto, DeleteDatabaseQuery, DeployRequestDto,
            DeployResponseDto, ImageFilterQuery,
        },
        errors::{AppError, ErrorResponseDto},
    },
    engine::{
        self, handle_create_db_request, handle_delete_db_request, handle_delete_request,
        types::DeploymentRequestParams,
    },
};
use axum::{
    body::Bytes,
    extract::{Extension, Path, Query, State},
    http::StatusCode,
    response::{self, Json},
};
use tracing::{error, info};

#[utoipa::path(
    post,
    path = "/databases",
    request_body = CreateDbRequestDto,
    responses(
        (status = 201, description = "Database created successfully"),
        (status = 422, description = "Invalid request body", body = ErrorResponseDto),
        (status = 500, description = "Internal server error", body = ErrorResponseDto)
    )
)]
pub async fn create_db_handler(
    State(context): State<Context>,
    Extension(correlation_id): Extension<String>,
    body: Bytes,
) -> Result<StatusCode, AppError> {
    let body_text = String::from_utf8_lossy(&body);
    info!(
        correlationId = %correlation_id,
        payload = %body_text,
        "received create db request payload"
    );

    let req: CreateDbRequestDto = serde_json::from_slice(&body).map_err(|error| {
        error!(
            correlationId = %correlation_id,
            error = %error,
            payload = %body_text,
            "failed to deserialize create db request body"
        );
        AppError::Validation(format!(
            "Failed to deserialize the JSON body into the target type: {error}"
        ))
    })?;

    handle_create_db_request(context, req).await?;

    Ok(StatusCode::CREATED)
}

#[utoipa::path(
    delete,
    path = "/databases/{dbName}",
    params(
        ("dbName" = String, Path, description = "Name of the database to delete"),
        ("username" = String, Query, description = "The username for the database"),
        ("type" = DatabaseTypeDto, Query, description = "The type of database"),
    ),
    responses(
        (status = 204, description = "Database deleted successfully"),
        (status = 422, description = "Invalid request body", body = ErrorResponseDto),
        (status = 500, description = "Internal server error", body = ErrorResponseDto)
    )
)]
pub async fn delete_db_handler(
    State(context): State<Context>,
    Path(db_name): Path<String>,
    Query(params): Query<DeleteDatabaseQuery>,
    Extension(correlation_id): Extension<String>,
) -> Result<StatusCode, AppError> {
    info!(
        correlationId = %correlation_id,
        db_name = %db_name,
        username = %params.username,
        db_type = ?params.db_type,
        "received request to delete database"
    );

    handle_delete_db_request(context, &db_name, &params.username, params.db_type).await?;

    info!(
        correlationId = %correlation_id,
        db_name = %db_name,
        "successfully deleted database"
    );

    Ok(StatusCode::NO_CONTENT)
}

#[utoipa::path(
    delete,
    path = "/apps/{appName}",
    params(
        ("appName" = String, Path, description = "Name of the application to delete"),
        ("hasImage" = bool, Query, description = "Set to true to delete the container image as well")
    ),
    responses(
        (status = 204, description = "Application images successfully scheduled for deletion"),
        (status = 500, description = "Internal server error during deletion", body = ErrorResponseDto)
    )
)]
pub async fn delete_app_handler(
    State(context): State<Context>,
    Path(app_name): Path<String>,
    Query(params): Query<ImageFilterQuery>,
    Extension(correlation_id): Extension<String>,
) -> Result<StatusCode, AppError> {
    info!(
        correlationId = %correlation_id,
        app_name = %app_name,
        "received request to delete application resources"
    );

    handle_delete_request(context, &app_name, params.has_image).await?;

    info!(
        correlationId = %correlation_id,
        app_name = %app_name,
        "successfully deleted application resources"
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
        "delegating deploy request to engine"
    );

    let strategy = req.strategy.clone();
    let deploy_params: DeploymentRequestParams = req.into();

    let response =
        engine::handle_deployment_request(context, deploy_params, strategy, correlation_id.clone())
            .await?;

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
        AppError::Internal(anyhow::anyhow!("Kubernetes API unreachable"))
    })?;

    Ok("OK")
}
