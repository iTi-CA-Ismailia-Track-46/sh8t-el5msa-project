use axum::{
    Json,
    http::StatusCode,
    response::{IntoResponse, Response},
};
use serde::Serialize;
use serde_json::json;
use utoipa::ToSchema;

#[derive(Debug, Serialize, ToSchema, Clone)]
pub enum AppError {
    KubeError(String),
    Validation(String),
    Internal(String),
}

#[derive(Debug, Serialize, ToSchema)]
pub struct ErrorResponseDto {
    pub error: String,
}

impl IntoResponse for AppError {
    fn into_response(self) -> Response {
        let (status, message) = match self {
            AppError::KubeError(ref msg) => (StatusCode::BAD_GATEWAY, msg.clone()),
            AppError::Validation(ref msg) => (StatusCode::UNPROCESSABLE_ENTITY, msg.clone()),
            AppError::Internal(ref msg) => (StatusCode::INTERNAL_SERVER_ERROR, msg.clone()),
        };

        let body = Json(json!({ "error": message }));
        let mut response = (status, body).into_response();
        response.extensions_mut().insert(self);
        response
    }
}

// Allow using '?' on anyhow::Result
impl From<anyhow::Error> for AppError {
    fn from(err: anyhow::Error) -> Self {
        Self::Internal(err.to_string())
    }
}
