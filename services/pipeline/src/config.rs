use serde::Deserialize;

#[derive(Deserialize, Debug, Clone)]
pub struct Config {
    // Also should be set in Dockerfile
    pub app_port: u16,
    pub registry_url: String,
    pub registry_ca_path: String,
    pub build_namespace: String,
    pub max_build_seconds: u16,
    /// NOTE: Subject to change (by using namespace for each app)
    pub apps_namespace: String,
    /// Used to contact CRUD API, must include the full URL path
    pub update_deployment_url: String,
    /// Used to get GitHub Token from GitHub API, must include the full URL path
    pub github_token_url: String,
    pub base_domain_name: String,
    pub minio_server_url: String,
    pub minio_access_key: String,
    pub minio_secret_key: String,
    pub deployment_wait_timeout: u64,
    pub elastiservice_prom_url: String,
    pub elastiservice_cooldown_period: u64,
}

impl Config {
    pub fn load() -> envy::Result<Config> {
        envy::from_env()
    }
}
