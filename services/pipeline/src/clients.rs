use std::fs;

use anyhow::anyhow;
use reqwest::{Certificate, StatusCode};
use serde::{Deserialize, Serialize};
use tracing::{error, info};

use crate::api::{CORRELATION_ID_HEADER, REQUEST_ID_HEADER, dtos::BuildStatusDto};

#[derive(Clone)]
pub struct CrudApiClient {
    client: reqwest::Client,
    base_url: String,
}

impl CrudApiClient {
    pub fn new(client: reqwest::Client, base_url: &str) -> Self {
        CrudApiClient {
            client,
            base_url: base_url.to_string(),
        }
    }

    pub async fn update_status(
        &self,
        job_name: &str,
        status: BuildStatusDto,
        image_tag: Option<String>,
        correlation_id: &str,
    ) -> anyhow::Result<()> {
        info!(
            correlationId = %correlation_id,
            url = %self.base_url,
            job_name = %job_name,
            "sending deployment status update to crud-api"
        );

        let req = UpdateRequest {
            image_tag: image_tag.as_deref(),
            job_name,
            status,
        };

        let resp = self
            .client
            .put(&self.base_url)
            .header(CORRELATION_ID_HEADER, correlation_id)
            .header(REQUEST_ID_HEADER, correlation_id)
            .json(&req)
            .send()
            .await?;

        if !resp.status().is_success() {
            let status = resp.status();
            let body = resp.text().await.unwrap_or_else(|_| "no body".into());
            error!(
                correlationId = %correlation_id,
                %status,
                %body,
                job_name = %job_name,
                "failed to update deployment status in crud-api"
            );
            return Err(anyhow::anyhow!(
                "CRUD API returned error: {} - {}",
                status,
                body
            ));
        }

        info!(
            correlationId = %correlation_id,
            job_name = %job_name,
            "successfully updated deployment status in crud-api"
        );

        Ok(())
    }
}

#[derive(Serialize)]
#[serde(rename_all = "camelCase")]
struct UpdateRequest<'a> {
    job_name: &'a str,
    status: BuildStatusDto,
    image_tag: Option<&'a str>,
}

#[derive(Clone)]
pub struct GitHubApiClient {
    client: reqwest::Client,
    base_url: String,
}

impl GitHubApiClient {
    pub fn new(client: reqwest::Client, base_url: &str) -> Self {
        GitHubApiClient {
            client,
            base_url: base_url.to_string(),
        }
    }

    pub async fn get_token(&self, repo_url: &str, correlation_id: &str) -> anyhow::Result<String> {
        info!(
            correlationId = %correlation_id,
            url = %self.base_url,
            repo_url = %repo_url,
            "getting repo token from github service"
        );

        let req = GetTokenRequest { repo_url };

        let resp = self
            .client
            .post(&self.base_url)
            .header(CORRELATION_ID_HEADER, correlation_id)
            .header(REQUEST_ID_HEADER, correlation_id)
            .json(&req)
            .send()
            .await?;

        if !resp.status().is_success() {
            let status = resp.status();

            error!(
                correlationId = %correlation_id,
                %status,
                repo_url = %repo_url,
                "failed get repo token in github-api"
            );
            return Err(anyhow::anyhow!("GitHub API returned an error: {}", status,));
        }

        let body_json: GetTokenResponse = resp.json().await?;

        info!(
            correlationId = %correlation_id,
            repo_url = %repo_url,
            "successfully retrieved token from github-api"
        );

        // TODO: Check expires at

        Ok(body_json.token)
    }
}

#[derive(Serialize)]
#[serde(rename_all = "camelCase")]
struct GetTokenRequest<'a> {
    repo_url: &'a str,
}

#[derive(Deserialize)]
#[serde(rename_all = "camelCase")]
struct GetTokenResponse {
    // success: bool,
    token: String,
    // expires_at: String,
}

#[derive(Clone)]
pub struct RegistryApiClient {
    client: reqwest::Client,
    base_url: String,
}

impl RegistryApiClient {
    pub fn new(base_url: &str, ca_cert_path: &str) -> anyhow::Result<Self> {
        let builder = reqwest::Client::builder();

        let pem_data = fs::read(ca_cert_path)
            .map_err(|e| anyhow!("Failed to read custom CA file at {}: {}", ca_cert_path, e))?;

        let cert = Certificate::from_pem(&pem_data)
            .map_err(|e| anyhow!("Failed to parse custom CA cert: {}", e))?;

        Ok(RegistryApiClient {
            client: builder.tls_certs_merge(vec![cert]).build()?,
            base_url: base_url.to_string(),
        })
    }

    pub async fn image_exists(&self, image: &str) -> anyhow::Result<bool> {
        info!(
            url = %self.base_url,
            image = %image,
            "checking if image exists in registry"
        );

        let (repository, tag) = image.split_once(':').ok_or(anyhow!("image tag invalid"))?;

        let full_url = format!(
            "https://{}/v2/{}/manifests/{}",
            // NOTE: Expected to have URL without http / https scheme
            self.base_url,
            repository,
            tag
        );

        let resp = self.client.head(full_url).send().await?;

        if !resp.status().is_success() {
            let status = resp.status();

            if matches!(status, StatusCode::NOT_FOUND) {
                return Ok(false);
            }

            error!(
                %status,
                image = %image,
                "failed get repo token in github-api"
            );
            return Err(anyhow::anyhow!(
                "Registry API returned an error: {}",
                status,
            ));
        }

        info!(
            image= %image,
            "successfully retrieved token from github-api"
        );

        Ok(true)
    }
}
