use crate::{
    api::{
        Context,
        dtos::{AppTypeDto, BuildStatusDto, DeployRequestDto, DeployResponseDto},
        errors::{AppError, ErrorResponseDto},
    },
    engine::{
        self,
        types::{DeploymentTaskParams, ServerBuildParams, StaticBuildParams},
    },
};
use axum::{
    Json,
    extract::{Extension, State},
    response,
};
use tracing::{error, info};

#[utoipa::path(
    post,
    path = "/deploy",
    request_body = DeployRequestDto,
    responses(
        (status = 200, description = "Build job created", body = DeployResponseDto),
        (status = 502, description = "Build job creation failed", body = ErrorResponseDto),
        (status = 500, description = "Internal server error", body = ErrorResponseDto)
    )
)]
pub async fn deploy_handler(
    State(context): State<Context>,
    Extension(correlation_id): Extension<String>,
    Json(req): Json<DeployRequestDto>,
) -> response::Result<Json<DeployResponseDto>, AppError> {
    info!(
        correlationId = %correlation_id,
        app_name = %req.app_name,
        git_branch = %req.git_branch,
        git_url = %req.git_url,
        app_port = req.app_port,
        "received deploy request"
    );

    let app_type = req.app_type.clone();
    let plain_repo_url = req.git_url.clone();
    let deploy_params: DeploymentTaskParams = req.into();

    let job_name = match app_type {
        AppTypeDto::Server => {
            let build_params = ServerBuildParams {
                app_name: &deploy_params.app_name,
                build_namespace: &context.config.build_namespace,
                image_registry: &context.config.registry_url,
                max_build_seconds: context.config.max_build_seconds,
                reference: &deploy_params.reference,
                repo_url: &deploy_params.repo_url,
            };

            let job_name = engine::create_build_job(&context.kube_client, &build_params)
                .await
                .map_err(|e| {
                    error!(
                        error = %e,
                        app_name = %deploy_params.app_name,
                        reference = %deploy_params.reference,
                        "failed to create kaniko build job"
                    );
                    AppError::KubeError("Failed to create kaniko job".to_string())
                })?;

            info!(
                job_name = %job_name,
                app_name = %deploy_params.app_name,
                "server app build job created; spawning background pipeline"
            );

            job_name
        }
        AppTypeDto::Static => {
            let build_params = StaticBuildParams {
                app_name: &deploy_params.app_name,
                build_namespace: &context.config.build_namespace,
                max_build_seconds: context.config.max_build_seconds,
                reference: &deploy_params.reference,
                repo_url: &plain_repo_url,
                // TODO
                build_command: "npm run build",
                dist_folder: "dist",
                minio_server_url: &context.config.minio_server_url,
                minio_access_key: &context.config.minio_access_key,
                minio_secret_key: &context.config.minio_secret_key,
            };

            let job_name = engine::create_build_job(&context.kube_client, &build_params)
                .await
                .map_err(|e| {
                    error!(
                        error = %e,
                        app_name = %deploy_params.app_name,
                        reference = %deploy_params.reference,
                        "failed to create static build job"
                    );
                    AppError::KubeError("Failed to create static build job".to_string())
                })?;

            info!(
                job_name = %job_name,
                app_name = %deploy_params.app_name,
                "static app build job created; spawning background pipeline"
            );

            job_name
        }
    };

    engine::spawn_pipeline(
        context.clone(),
        job_name.clone(),
        deploy_params,
        app_type,
        correlation_id,
    );

    info!(job_name = %job_name, "responding to deploy request");

    Ok(Json(DeployResponseDto {
        job_name,
        status: BuildStatusDto::Building,
    }))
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
