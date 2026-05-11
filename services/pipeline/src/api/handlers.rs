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

    let deploy_params: DeploymentTaskParams = req.into();
    let build_params = BuildParams {
        app_name: &deploy_params.app_name,
        build_namespace: &context.config.build_namespace,
        image_registry: &context.config.registry_url,
        max_build_seconds: context.config.max_build_seconds,
        reference: &deploy_params.reference,
        repo_url: &deploy_params.repo_url,
    };

    let job_name = engine::create_build_job(&context.kube_client, build_params)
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
        "build job created; setting status=building"
    );

    engine::spawn_pipeline(context, job_name.clone(), deploy_params);

    info!(job_name = %job_name, "responding to deploy request");

    response::Result::Ok(Json(DeployResponseDto {
        job_name,
        status: BuildStatusDto::Building,
    }))
}
