use crate::engine::{self};
use serde::{Deserialize, Serialize};
use utoipa::ToSchema;

#[derive(Deserialize, ToSchema)]
pub struct EnvVarDto {
    pub name: String,
    pub value: String,
}

#[derive(Deserialize, Clone, Debug, ToSchema)]
#[serde(rename_all = "UPPERCASE", tag = "appType")]
pub enum AppTypeDto {
    /// Server for containerized applications
    Server(ServerConfigDto),
    /// Static for static assets / SPAs
    Static(StaticConfigDto),
}

#[derive(Deserialize, Clone, Debug, ToSchema)]
pub struct ServerConfigDto {
    /// Port the application listens on
    pub port: u16,
}

#[derive(Deserialize, Clone, Debug, ToSchema)]
pub struct StaticConfigDto {
    /// Command used to build the application (defaults to `npm run build`)
    #[serde(default = "default_build_command")]
    pub build_command: String,
    /// Output directory of built assets (defaults to `dist`)
    #[serde(default = "default_output_dir")]
    pub output_dir: String,
}
fn default_build_command() -> String {
    "npm run build".to_string()
}

fn default_output_dir() -> String {
    "dist".to_string()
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
#[serde(rename_all = "camelCase")]
pub struct DeployRequestDto {
    /// Git repository URL (e.g., https://github.com/user/repo)
    pub git_url: String,
    /// Git branch name
    pub git_branch: String,
    /// Optional commit SHA (if not provided, uses branch HEAD)
    pub commit_sha: Option<String>,
    /// Application name
    pub app_name: String,
    /// Directory where build should occur
    pub root_directory: String,
    /// The application specific configuration payload
    pub app_config: AppTypeDto,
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

        let app_port = match value.app_config {
            AppTypeDto::Server(server_config_dto) => server_config_dto.port,
            // `from` should not be called when app type is static anyway
            AppTypeDto::Static(_) => 3000,
        };

        Self {
            app_name: value.app_name,
            app_port,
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
