use crate::{api::errors::AppError, engine::Result};
use anyhow::anyhow;
use k8s_openapi::{
    ByteString,
    api::core::v1::{Pod, Secret},
};
use kube::{Api, Client, api::AttachParams};
use std::collections::BTreeMap;
use tokio::io::AsyncReadExt;
use tracing::{error, info, instrument};

pub mod mysql;
pub mod postgres;

pub trait DatabaseProvider: Send {
    fn get_pod_name(&self) -> String;
    fn get_secret_name(&self) -> String;
    fn get_name(&self) -> &str;
    fn get_username(&self) -> &str;
    fn get_create_command(&self, secret_data: &BTreeMap<String, ByteString>) -> Result<String>;
    fn get_delete_command(&self, secret_data: &BTreeMap<String, ByteString>) -> Result<String>;
}

pub struct DatabaseDeployer {
    client: Client,
    pub db_namespace: String,
}

impl DatabaseDeployer {
    pub fn new(client: Client, namespace: &str) -> Self {
        Self {
            client,
            db_namespace: namespace.to_string(),
        }
    }

    #[instrument(skip(self, db), fields(db_name = %db.get_name(), db_username = %db.get_username()))]
    pub async fn create(&self, db: Box<dyn DatabaseProvider>) -> Result<()> {
        info!("creating database");
        let pods: Api<Pod> = Api::namespaced(self.client.clone(), &self.db_namespace);
        let ap = AttachParams {
            stderr: true,
            ..Default::default()
        };

        let secrets: Api<Secret> = Api::namespaced(self.client.clone(), &self.db_namespace);
        let db_secret_data = secrets
            .get(&db.get_secret_name())
            .await?
            .data
            .ok_or_else(|| AppError::Internal(anyhow!("Secret not found")))?;

        let create_command = db.get_create_command(&db_secret_data)?;
        let command = vec!["/bin/sh", "-c", &create_command];

        let mut attached = pods.exec(&db.get_pod_name(), command, &ap).await?;

        let mut stderr = String::new();
        if let Some(mut stream) = attached.stderr() {
            stream.read_to_string(&mut stderr).await?;
        }

        attached
            .join()
            .await
            .map_err(|e| AppError::Internal(anyhow!(e)))?;

        if !stderr.trim().is_empty() {
            error!("database creation command failed, stderr: {}", stderr);
            // TODO: create trait fn for db specific error msgs
            if stderr.to_lowercase().contains("exists") {
                return Err(AppError::Conflict(format!(
                    "Database '{}' already exists.",
                    db.get_name()
                )));
            } else {
                return Err(AppError::Internal(anyhow!(
                    "Database creation failed: {}",
                    stderr
                )));
            }
        }

        info!("database created successfully");

        Ok(())
    }

    #[instrument(skip(self, db), fields(db_name = %db.get_name(), db_username = %db.get_username()))]
    pub async fn delete(&self, db: Box<dyn DatabaseProvider>) -> Result<()> {
        info!("deleting database");
        let pods: Api<Pod> = Api::namespaced(self.client.clone(), &self.db_namespace);
        let ap = AttachParams {
            stderr: true,
            ..Default::default()
        };

        let secrets: Api<Secret> = Api::namespaced(self.client.clone(), &self.db_namespace);
        let db_secret_data = secrets
            .get(&db.get_secret_name())
            .await?
            .data
            .ok_or_else(|| AppError::Internal(anyhow!("Secret not found")))?;

        let delete_command = db.get_delete_command(&db_secret_data)?;
        let command = vec!["/bin/sh", "-c", &delete_command];

        let mut attached = pods.exec(&db.get_pod_name(), command, &ap).await?;

        let mut stderr = String::new();
        if let Some(mut stream) = attached.stderr() {
            stream.read_to_string(&mut stderr).await?;
        }

        if let Err(_) = attached.join().await {
            error!("database deletion command failed, stderr: {}", stderr);
            return Err(AppError::Internal(anyhow!(
                "Database deletion failed: {}",
                stderr
            )));
        };

        info!("database deleted successfully");

        Ok(())
    }
}
