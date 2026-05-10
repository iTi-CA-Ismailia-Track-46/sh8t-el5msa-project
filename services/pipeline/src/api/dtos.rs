use serde::{Deserialize, Serialize};

use crate::engine::{self, types::PipelineStatus};

#[derive(Deserialize)]
pub struct EnvVarDto {
    pub name: String,
    pub value: String,
}

impl From<EnvVarDto> for engine::types::EnvVar {
    fn from(value: EnvVarDto) -> Self {
        Self {
            name: value.name,
            value: value.value,
        }
    }
}

#[derive(Deserialize)]
pub struct DeployRequestDto {
    pub git_url: String,
    pub git_branch: String,
    pub commit_sha: Option<String>,
    pub app_name: String,
    pub app_port: u16,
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

#[derive(Serialize)]
pub struct DeployResponseDto {
    pub job_name: String,
    pub status: BuildStatusDto,
}

#[derive(Serialize, Clone, Debug)]
#[serde(tag = "type", rename_all = "lowercase")]
pub enum BuildStatusDto {
    Building,
    Deploying,
    Running { url: String },
    Failed { reason: String },
}

impl From<PipelineStatus> for BuildStatusDto {
    fn from(state: PipelineStatus) -> Self {
        match state {
            PipelineStatus::Building => BuildStatusDto::Building,
            PipelineStatus::Deploying => BuildStatusDto::Deploying,
            PipelineStatus::Running { url } => BuildStatusDto::Running { url },
            PipelineStatus::Failed { reason } => BuildStatusDto::Failed { reason },
        }
    }
}
