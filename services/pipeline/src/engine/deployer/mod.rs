use kube::Client;

use crate::api::Context;

pub mod database;
mod deployment;
mod elasti_service;
mod http_route;
mod service;

pub struct Deployer {
    client: Client,
    pub app_name: String,
    pub app_namespace: String,
}

impl Deployer {
    pub fn new(client: Client, app_name: &str, app_namespace: &str) -> Self {
        Self {
            client,
            app_name: app_name.to_string(),
            app_namespace: app_namespace.to_string(),
        }
    }

    pub fn generate_app_url(app_name: &str, base_domain: &str) -> String {
        format!("https://{app_name}.{base_domain}")
    }

    pub fn generate_image_name(
        registry_url: Option<&str>,
        app_name: &str,
        reference: &str,
    ) -> String {
        match registry_url {
            Some(url) => format!("{}/{}:{}", url, app_name, reference),
            None => format!("{}:{}", app_name, reference),
        }
    }

    /// Applies all Kubernetes resources for a server application.
    /// Returns the public URL of the application.
    pub async fn apply_full_infra(
        &self,
        context: &Context,
        image_name: &str,
        port: u16,
        env_vars: &[crate::engine::types::EnvVar],
    ) -> Result<String, String> {
        self.create_deployment(image_name, port, env_vars)
            .await
            .map_err(|e| e.to_string())?;

        self.create_service(port).await.map_err(|e| e.to_string())?;

        let url = self
            .create_http_route(&context.config.base_domain_name)
            .await
            .map_err(|e| e.to_string())?;

        self.create_elasti_service(
            &context.config.elastiservice_prom_url,
            context.config.elastiservice_cooldown_period,
        )
        .await
        .map_err(|e| e.to_string())?;

        Ok(url)
    }
}
