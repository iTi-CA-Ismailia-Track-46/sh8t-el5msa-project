use axum::{Json, extract::State, response};
use tracing::{error, info};

use crate::{
    api::{
        BuildState, Context,
        dtos::{BuildStatusDto, DeployRequestDto, DeployResponseDto},
        errors::AppError,
    },
    engine::{
        self,
        types::{BuildParams, DeploymentTaskParams, PipelineStatus},
    },
};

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
        "build job created; setting status=building"
    );

    context.status_store.insert(
        job_name.clone(),
        BuildState {
            status: PipelineStatus::Building,
        },
    );

    let job_name_clone = job_name.clone();
    tokio::spawn(async move {
        info!(job_name = %job_name_clone, "spawned background build/deploy watcher");
        let image_tag = engine::watch_and_deploy(&context, &job_name_clone, deploy_params).await;
        let current_status = context
            .status_store
            .get(&job_name_clone)
            .map(|s| s.status.clone())
            .expect("job must be there");

        info!(job_name = %job_name_clone, "triggering background status update to crud-api");
        if let Err(e) = context
            .crud_api_client
            .update_status(&job_name_clone, current_status.into(), image_tag)
            .await
        {
            error!(job_name = %job_name_clone, error = %e, "background status update failed");
        }
    });

    info!(job_name = %job_name, "responding to deploy request");

    response::Result::Ok(Json(DeployResponseDto {
        job_name,
        status: BuildStatusDto::Building,
    }))
}

// async fn status_handler(
//     State(Context {
//         status_store: store,
//         ..
//     }): State<Context>,
//     Path(job_name): Path<String>,
// ) -> Json<Option<BuildStatus>> {
//     let status = store.get(&job_name).map(|s| s.status.clone());

//     match &status {
//         Some(BuildStatus::Building) => {
//             info!(job_name = %job_name, status = "building", "status lookup")
//         }
//         Some(BuildStatus::Deploying) => {
//             info!(job_name = %job_name, status = "deploying", "status lookup")
//         }
//         Some(BuildStatus::Running { url }) => {
//             info!(job_name = %job_name, status = "running", url = %url, "status lookup")
//         }
//         Some(BuildStatus::Failed { reason }) => {
//             warn!(job_name = %job_name, status = "failed", reason = %reason, "status lookup")
//         }
//         None => warn!(job_name = %job_name, "status lookup for unknown job"),
//     }

//     Json(status)
// }
