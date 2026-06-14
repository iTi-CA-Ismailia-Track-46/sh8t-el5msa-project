use std::fs;

use anyhow::Ok;
use anyhow::{Result, anyhow};
use futures::stream::{self, StreamExt, TryStreamExt};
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
        job_name: Option<&str>,
        status: BuildStatusDto,
        image_tag: Option<String>,
        correlation_id: &str,
    ) -> Result<()> {
        info!(
            correlationId = %correlation_id,
            url = %self.base_url,
            job_name = ?job_name,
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
                job_name = ?job_name,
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
            job_name = ?job_name,
            "successfully updated deployment status in crud-api"
        );

        Ok(())
    }
}

#[derive(Serialize)]
#[serde(rename_all = "camelCase")]
struct UpdateRequest<'a> {
    job_name: Option<&'a str>,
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

    pub async fn get_token(&self, repo_url: &str, correlation_id: &str) -> Result<String> {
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
    pub fn new(base_url: &str, ca_cert_path: &str) -> Result<Self> {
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

    pub async fn image_exists(&self, image: &str) -> Result<bool> {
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
                "failed to get image status from registry-api"
            );
            return Err(anyhow::anyhow!(
                "Registry API returned an error: {}",
                status,
            ));
        }

        info!(
            image= %image,
            "successfully retrieved image status from registry-api"
        );

        Ok(true)
    }

    async fn get_repo_tags(&self, app_name: &str) -> Result<Vec<String>> {
        info!(
            url = %self.base_url,
            image = %app_name,
            "getting all image tags"
        );

        let full_url = format!(
            "https://{}/v2/{}/tags/list",
            // NOTE: Expected to have URL without http / https scheme
            self.base_url,
            app_name,
        );

        let resp = self.client.get(full_url).send().await?;

        if !resp.status().is_success() {
            let status = resp.status();

            if matches!(status, StatusCode::NOT_FOUND) {
                return Ok(Vec::new());
            }

            error!(
                %status,
                image = %app_name,
                "failed to get image tags from registry-api"
            );
            return Err(anyhow::anyhow!(
                "Registry API returned an error: {}",
                status,
            ));
        }

        let resp: TagListResponse = resp.json().await?;

        info!(
            image= %app_name,
            "successfully retrieved image tags from registry-api"
        );

        Ok(resp.tags.unwrap_or_default())
    }

    async fn delete_tag(&self, repo: &str, tag: &str) -> Result<()> {
        let full_url = format!(
            "https://{}/v2/{}/manifests/{}",
            // NOTE: Expected to have URL without http / https scheme
            self.base_url,
            repo,
            tag
        );

        let resp = self.client.delete(full_url).send().await?;

        if !resp.status().is_success() {
            let status = resp.status();
            return Err(anyhow::anyhow!(
                "Registry API returned an error: {}",
                status,
            ));
        }

        info!(
            repo = %repo,
            tag = %tag,
            "successfully deleted image tag from registry-api"
        );

        Ok(())
    }

    pub async fn delete_image(&self, app_name: &str) -> Result<()> {
        info!(
            url = %self.base_url,
            app_name = %app_name,
            "deleting all image tags"
        );

        let tags = self.get_repo_tags(app_name).await?;
        const MAX_CONCURRENCY: usize = 5;

        let res = stream::iter(tags)
            .map(|t| async move {
                self.delete_tag(app_name, &t).await?;
                Ok(())
            })
            .buffer_unordered(MAX_CONCURRENCY)
            .try_collect::<()>()
            .await;

        info!(
            app_name = %app_name,
            "successfully deleted image tags from registry-api"
        );

        res
    }
}

#[derive(Deserialize, Debug)]
pub struct TagListResponse {
    pub tags: Option<Vec<String>>, // Option handles null if the repo is empty
}
