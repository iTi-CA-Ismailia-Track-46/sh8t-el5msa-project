pub struct StaticBuildParams<'a> {
    pub app_name: &'a str,
    /// Doesn't include sha or branch, and with https scheme
    pub repo_url: &'a str,
    /// Either commit sha or branch
    pub reference: &'a str,
    pub build_namespace: &'a str,
    pub max_build_seconds: u16,
    pub root_directory: &'a str,
    pub build_command: &'a str,
    pub dist_folder: &'a str,
    pub env_vars: &'a [EnvVar],
    pub minio_server_url: &'a str,
    pub minio_access_key: &'a str,
    pub minio_secret_key: &'a str,
    pub github_token: &'a str,
}

pub struct ServerBuildParams<'a> {
    pub image_registry: &'a str,
    pub app_name: &'a str,
    /// Includes sha or branch
    pub repo_url: &'a str,
    /// Either commit sha or branch
    pub reference: &'a str,
    pub build_namespace: &'a str,
    pub root_directory: &'a str,
    pub dockerfile_path: &'a str,
    pub max_build_seconds: u16,
    pub github_token: &'a str,
}

pub struct DeployParams<'a> {
    pub app_name: &'a str,
    pub image_name: &'a str,
    pub app_namespace: &'a str,
    pub port: u16,
    pub env_vars: &'a [EnvVar],
}

#[derive(Debug)]
pub struct EnvVar {
    pub name: String,
    pub value: String,
}

#[derive(Debug)]
pub struct DeploymentTaskParams {
    pub app_name: String,
    pub env_vars: Vec<EnvVar>,
    pub app_config: AppConfig,
}

#[derive(Debug)]
pub enum AppConfig {
    Server(ServerAppConfig),
    DockerImage(DockerImageAppConfig),
    Static(StaticAppConfig),
}

#[derive(Debug)]
pub struct ServerAppConfig {
    pub port: u16,
    pub repo_url: String,
    pub reference: String,
    pub dockerfile_path: String,
    pub root_directory: String,
}

#[derive(Debug)]
pub struct DockerImageAppConfig {
    pub port: u16,
    pub image_ref: String,
}

#[derive(Debug)]
pub struct StaticAppConfig {
    pub reference: String,
    pub repo_url: String,
    pub build_command: String,
    pub output_dir: String,
    pub root_directory: String,
}
