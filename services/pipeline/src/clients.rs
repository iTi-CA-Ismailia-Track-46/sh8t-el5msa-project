use serde::Serialize;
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
#[serde(rename_all="camelCase")]
struct UpdateRequest<'a> {
    job_name: &'a str,
    status: BuildStatusDto,
    image_tag: Option<&'a str>,
}
