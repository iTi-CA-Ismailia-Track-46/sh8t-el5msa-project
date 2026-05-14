use crate::{
    api::{
        Context,
        dtos::{BuildStatusDto, DeployRequestDto, DeployResponseDto},
        errors::AppError,
    },
    engine::{
        self,
        types::{BuildParams, DeploymentTaskParams},
    },
};
use axum::{Json, extract::State, response};
use tracing::{error, info};

/// Handles application deployment
pub async fn deploy_handler(
    State(context): State<Context>,
    Json(req): Json<DeployRequestDto>,
) -> response::Result<Json<DeployResponseDto>, AppError> {
    info!(
        app_name = %req.app_name,
        git_branch = %req.git_branch,
        git_url = %req.git_url,
        app_port = req.app_port,
        "received deploy request"
    );

    let app_type = req.app_type.clone();
    let deploy_params: DeploymentTaskParams = req.into();
    let build_params = BuildParams {
        app_name: &deploy_params.app_name,
        build_namespace: &context.config.build_namespace,
        image_registry: &context.config.registry_url,
        max_build_seconds: context.config.max_build_seconds,
        reference: &deploy_params.reference,
        repo_url: &deploy_params.repo_url,
    };

    let job_name = match app_type {
        crate::api::dtos::AppTypeDto::Server => {
            let job_name = engine::create_image_build_job(&context.kube_client, build_params)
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
                "server app build job created; setting status=building"
            );

            engine::spawn_pipeline(context, job_name.clone(), deploy_params);

            job_name
        }
        crate::api::dtos::AppTypeDto::Static => {
            let job_name = engine::create_static_build_job(&context.kube_client, &context.config, build_params)
                .await?;

            info!(
                job_name = %job_name,
                app_name = %deploy_params.app_name,
                "static app build job created; setting status=building"
            );

            job_name
        }
    };

    info!(job_name = %job_name, "responding to deploy request");

    response::Result::Ok(Json(DeployResponseDto {
        job_name,
        status: BuildStatusDto::Building,
    }))
}

/// Liveness probe - Quick check if the process is alive.
pub async fn healthz_handler() -> &'static str {
    "OK"
}

/// Readiness probe - Verifies dependencies are accessible before accepting traffic.
pub async fn readyz_handler(State(context): State<Context>) -> Result<&'static str, AppError> {
    context.kube_client.apiserver_version().await.map_err(|e| {
        error!(error = %e, "Readiness check failed: Kubernetes API server unreachable");
        AppError::Internal("Kubernetes API unreachable".to_string())
    })?;

    Ok("OK")
}
