use anyhow::Ok;
use serde::Serialize;
use tracing::{error, info};

use crate::{UPDATE_DEPLOYMENT_URL, router::BuildStatus};

#[derive(Serialize, Debug)]
#[serde(rename_all = "camelCase")]
pub struct UpdateDeploymentStatusRequest {
    pub job_name: String,
    pub status: BuildStatus,
    pub image_tag: Option<String>,
}

pub async fn send_update_deployment_req(req: UpdateDeploymentStatusRequest) -> anyhow::Result<()> {
    let client = reqwest::Client::new();
    info!(
        url = %UPDATE_DEPLOYMENT_URL,
        job_name = %req.job_name,
        "sending deployment status update to crud-api"
    );

    let resp = client.put(UPDATE_DEPLOYMENT_URL).json(&req).send().await?;

    if !resp.status().is_success() {
        let status = resp.status();
        let body = resp.text().await.unwrap_or_else(|_| "no body".into());
        error!(
            %status,
            %body,
            job_name = %req.job_name,
            "failed to update deployment status in crud-api"
        );
        return Err(anyhow::anyhow!(
            "CRUD API returned error: {} - {}",
            status,
            body
        ));
    }

    info!(job_name = %req.job_name, "successfully updated deployment status in crud-api");

    Ok(())
}
