use crate::engine::{self};
use serde::{Deserialize, Serialize};
use utoipa::ToSchema;

#[derive(Deserialize, ToSchema)]
pub struct EnvVarDto {
    pub name: String,
    pub value: String,
}

#[derive(Deserialize, Clone, Debug, ToSchema)]
#[serde(rename_all = "UPPERCASE")]
pub enum AppTypeDto {
    Server,
    Static,
}

impl From<EnvVarDto> for engine::types::EnvVar {
    fn from(value: EnvVarDto) -> Self {
        Self {
            name: value.name,
            value: value.value,
        }
    }
}

#[derive(Deserialize, ToSchema)]
pub struct DeployRequestDto {
    /// Git repository URL (e.g., https://github.com/user/repo)
    pub git_url: String,
    /// Git branch name
    pub git_branch: String,
    /// Optional commit SHA (if not provided, uses branch HEAD)
    pub commit_sha: Option<String>,
    /// Application name
    pub app_name: String,
    /// Application type (Server for containerized, Static for static assets)
    pub app_type: AppTypeDto,
    /// Port the application listens on
    pub app_port: u16,
    /// Environment variables to inject
    pub env_vars: Vec<EnvVarDto>,
}

impl From<DeployRequestDto> for engine::types::DeploymentTaskParams {
    fn from(value: DeployRequestDto) -> Self {
        let mut repo_url = value.git_url.replace("https://", "git://")
            + &format!("#refs/heads/{}", value.git_branch);
        let reference: String;

        if let Some(sha) = value.commit_sha {
            repo_url = format!("{repo_url}#{sha}");
            reference = sha;
        } else {
            reference = value.git_branch;
        }

        let env_vars = value
            .env_vars
            .into_iter()
            .map(engine::types::EnvVar::from)
            .collect();

        Self {
            app_name: value.app_name,
            app_port: value.app_port,
            env_vars,
            repo_url,
            reference,
        }
    }
}

#[derive(Serialize, ToSchema)]
pub struct DeployResponseDto {
    /// Kubernetes job name for tracking build progress
    pub job_name: String,
    /// Current build status
    pub status: BuildStatusDto,
}

#[derive(Serialize, Clone, Debug, ToSchema)]
#[serde(tag = "type", rename_all = "lowercase")]
pub enum BuildStatusDto {
    /// Build job is queued or in progress
    Building,
    /// Build completed successfully, application is running
    Running { url: String },
    /// Build failed
    Failed { reason: String },
}
