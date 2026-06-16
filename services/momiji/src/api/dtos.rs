use crate::engine::{
    self,
    types::{AppConfig, DockerImageAppConfig, ServerAppConfig, StaticAppConfig},
};
use serde::{Deserialize, Serialize};
use utoipa::ToSchema;

#[derive(Deserialize, ToSchema)]
pub struct EnvVarDto {
    pub name: String,
    pub value: String,
}

#[derive(Deserialize, Clone, Debug, ToSchema)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE", tag = "appType")]
pub enum AppTypeDto {
    /// Server for containerized applications
    Server(ServerConfigDto),
    /// Static for static assets / SPAs
    Static(StaticConfigDto),
    /// DockerImage for external docker images
    DockerImage(DockerImageConfigDto),
}

#[derive(Deserialize, Clone, Debug, ToSchema)]
#[serde(rename_all = "camelCase")]
pub struct ServerConfigDto {
    /// Port the application listens on
    pub port: u16,
    /// Dockerfile location relative to root directory
    pub dockerfile_path: String,
    #[serde(flatten)]
    pub git_source: GitSourceDto,
}

#[derive(Deserialize, Clone, Debug, ToSchema)]
#[serde(rename_all = "camelCase")]
pub struct StaticConfigDto {
    /// Command used to build the application
    pub build_command: String,
    /// Output directory of built assets
    pub output_dir: String,
    #[serde(flatten)]
    pub git_source: GitSourceDto,
}

#[derive(Deserialize, Clone, Debug, ToSchema)]
#[serde(rename_all = "camelCase")]
pub struct DockerImageConfigDto {
    /// Port the application listens on
    pub port: u16,
    /// Reference to Docker image
    pub image_ref: String,
}

impl From<EnvVarDto> for engine::types::EnvVar {
    fn from(value: EnvVarDto) -> Self {
        Self {
            name: value.name,
            value: value.value,
        }
    }
}

#[derive(Deserialize, Clone, Debug, Default, ToSchema)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE")]
pub enum DeployStrategyDto {
    /// Default. Always spins up Kaniko/Static Builder to build from scratch.
    #[default]
    ForceBuild,
    /// Checks registry first. If image exists, updates K8s directly. If not, falls back to ForceBuild.
    PreferFastPath,
}

#[derive(Deserialize, Clone, Debug, Default, ToSchema)]
#[serde(rename_all = "camelCase")]
pub struct GitSourceDto {
    /// Git repository URL (e.g., https://github.com/user/repo)
    pub git_url: String,
    /// Git branch name
    pub git_branch: String,
    /// Optional commit SHA (if not provided, uses branch HEAD)
    pub commit_sha: Option<String>,
    /// Directory where build should occur
    pub root_directory: String,
}

#[derive(Deserialize, ToSchema)]
#[serde(rename_all = "camelCase")]
pub struct DeployRequestDto {
    /// Application name
    pub app_name: String,
    /// The application specific configuration payload
    pub app_config: AppTypeDto,
    /// Environment variables to inject
    pub env_vars: Vec<EnvVarDto>,
    /// Strategy used to build Apps
    pub strategy: DeployStrategyDto,
}

impl From<DeployRequestDto> for engine::types::DeploymentRequestParams {
    fn from(value: DeployRequestDto) -> Self {
        fn get_reference(source: &GitSourceDto) -> String {
            if let Some(ref sha) = source.commit_sha {
                sha.to_string()
            } else {
                source.git_branch.to_string()
            }
        }
        let env_vars = value
            .env_vars
            .into_iter()
            .map(engine::types::EnvVar::from)
            .collect();

        let app_config = match value.app_config {
            AppTypeDto::Server(c) => AppConfig::Server(ServerAppConfig {
                port: c.port,
                reference: get_reference(&c.git_source),
                repo_url: c.git_source.git_url,
                dockerfile_path: c.dockerfile_path,
                root_directory: c.git_source.root_directory,
            }),
            AppTypeDto::DockerImage(c) => AppConfig::DockerImage(DockerImageAppConfig {
                port: c.port,
                image_ref: c.image_ref,
            }),
            AppTypeDto::Static(c) => AppConfig::Static(StaticAppConfig {
                reference: get_reference(&c.git_source),
                repo_url: c.git_source.git_url,
                build_command: c.build_command,
                output_dir: c.output_dir,
                root_directory: c.git_source.root_directory,
            }),
        };

        Self {
            app_name: value.app_name,
            env_vars,
            app_config,
        }
    }
}

#[derive(Serialize, ToSchema)]
pub struct DeployResponseDto {
    /// Kubernetes job name for tracking build progress
    pub job_name: Option<String>,
    /// Current build status
    pub status: BuildStatusDto,
}

#[derive(Serialize, Clone, Debug, ToSchema)]
#[serde(tag = "type", rename_all = "lowercase")]
pub enum BuildStatusDto {
    /// Build job is queued or in progress
    Building,
    /// Build Completed successfully, application is being deployed
    Deploying,
    /// Deployment completed successfully, application is running
    Running { url: String },
    /// Build failed
    Failed { reason: String },
}

#[derive(Deserialize)]
pub struct ImageFilterQuery {
    #[serde(rename = "hasImage")]
    pub has_image: bool,
}

#[derive(Deserialize, ToSchema)]
#[serde(rename_all = "camelCase")]
pub struct CreateDbRequestDto {
    // TODO: Add validation
    pub name: String,
    pub username: String,
    pub password: String,
    pub db_type: DatabaseTypeDto,
}

#[derive(Deserialize, ToSchema, Debug)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE")]
pub enum DatabaseTypeDto {
    Postgres,
    #[serde(rename = "MYSQL")]
    MySQL,
}

#[derive(Deserialize, ToSchema)]
pub struct DeleteDatabaseQuery {
    pub username: String,
    #[serde(rename = "type")]
    pub db_type: DatabaseTypeDto,
}
