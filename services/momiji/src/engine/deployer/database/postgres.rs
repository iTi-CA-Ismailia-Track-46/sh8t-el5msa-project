use crate::{
    api::errors::AppError,
    engine::{Result, deployer::database::DatabaseProvider},
};
use std::collections::BTreeMap;

#[derive(Debug)]
pub struct PostgresDb {
    name: String,
    username: String,
    password: Option<String>,
    pod_name: String,
    secret_name: String,
}

impl DatabaseProvider for PostgresDb {
    fn get_pod_name(&self) -> String {
        self.pod_name.to_string()
    }

    fn get_secret_name(&self) -> String {
        self.secret_name.to_string()
    }

    fn get_name(&self) -> &str {
        &self.name
    }

    fn get_username(&self) -> &str {
        &self.username
    }

    fn get_create_command(
        &self,
        secret_data: &BTreeMap<String, k8s_openapi::ByteString>,
    ) -> Result<String> {
        let (admin_username, admin_password) = self.get_credentials(secret_data)?;
        let pwd = self.password.as_ref().expect("Must be set");

        let cmd = format!(
            "export PGPASSWORD='{admin_password}'; \
            psql -U {admin_username} -d postgres \
            -c \"CREATE DATABASE {};\" \
            -c \"CREATE USER \"{}\" WITH PASSWORD '{}';\" \
            -c \"GRANT ALL PRIVILEGES ON DATABASE {} TO \"{}\";\"
            ",
            self.name, self.username, pwd, self.name, self.username,
        );

        Ok(cmd)
    }

    fn get_delete_command(
        &self,
        secret_data: &BTreeMap<String, k8s_openapi::ByteString>,
    ) -> Result<String> {
        let (admin_username, admin_password) = self.get_credentials(secret_data)?;

        let cmd = format!(
            "export PGPASSWORD='{admin_password}'; \
            psql -U {admin_username} -d postgres \
            -c \"DROP DATABASE IF EXISTS {};\" \
            -c \"DROP USER IF EXISTS \"{}\";\"",
            self.name, self.username
        );

        Ok(cmd)
    }
}

impl PostgresDb {
    pub fn new(
        name: &str,
        username: &str,
        password: Option<&str>,
        pod_name: &str,
        secret_name: &str,
    ) -> Self {
        Self {
            name: name.to_string(),
            username: username.to_string(),
            password: password.map(String::from),
            pod_name: pod_name.to_string(),
            secret_name: secret_name.to_string(),
        }
    }

    fn get_credentials(
        &self,
        secret_data: &BTreeMap<String, k8s_openapi::ByteString>,
    ) -> Result<(String, String)> {
        let raw_user = secret_data
            .get("POSTGRES_USER")
            .ok_or(AppError::Validation(
                "Missing POSTGRES_USER key in secret".to_string(),
            ))?;
        let raw_pass = secret_data
            .get("POSTGRES_PASSWORD")
            .ok_or(AppError::Validation(
                "Missing POSTGRES_PASSWORD key in secret".to_string(),
            ))?;

        let username = String::from_utf8(raw_user.0.clone())
            .map_err(|e| AppError::Internal(anyhow::anyhow!(e)))?;
        let password = String::from_utf8(raw_pass.0.clone())
            .map_err(|e| AppError::Internal(anyhow::anyhow!(e)))?;

        Ok((username, password))
    }
}
