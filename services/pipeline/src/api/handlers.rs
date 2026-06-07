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
    body::Bytes,
    extract::{Extension, State},
    response::{self},
};
use tracing::{error, info};

#[utoipa::path(
    post,
    path = "/deploy",
    request_body = DeployRequestDto,
    responses(
        (status = 200, description = "Build job created", body = DeployResponseDto),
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
        "received deploy request"
    );

    let app_config = req.app_config.clone();
    let plain_repo_url = req.git_url.clone();
    let root_directory = req.root_directory.clone();
    let deploy_params: DeploymentTaskParams = req.into();
    let github_token = context
        .github_api_client
        .get_token(&plain_repo_url, &correlation_id)
        .await?;

    let job_name = match app_config {
        AppTypeDto::Server(ref config) => {
            let build_params = ServerBuildParams {
                app_name: &deploy_params.app_name,
                build_namespace: &context.config.build_namespace,
                image_registry: &context.config.registry_url,
                max_build_seconds: context.config.max_build_seconds,
                reference: &deploy_params.reference,
                repo_url: &deploy_params.repo_url,
                root_directory: &root_directory,
                dockerfile_path: &config.dockerfile_path,
                github_token: &github_token,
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
        AppTypeDto::Static(ref config) => {
            let build_params = StaticBuildParams {
                app_name: &deploy_params.app_name,
                build_namespace: &context.config.build_namespace,
                max_build_seconds: context.config.max_build_seconds,
                reference: &deploy_params.reference,
                repo_url: &plain_repo_url,
                root_directory: &root_directory,
                build_command: &config.build_command,
                dist_folder: &config.output_dir,
                env_vars: &deploy_params.env_vars,
                minio_server_url: &context.config.minio_server_url,
                minio_access_key: &context.config.minio_access_key,
                minio_secret_key: &context.config.minio_secret_key,
                github_token: &github_token,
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
        app_config,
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
