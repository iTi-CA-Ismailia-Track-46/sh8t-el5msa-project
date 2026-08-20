use std::collections::BTreeMap;

use crate::{
    api::errors::AppError,
    engine::{Result, deployer::database::DatabaseProvider},
};

#[derive(Debug)]
pub struct MysqlDb {
    name: String,
    username: String,
    password: Option<String>,
    pod_name: String,
    secret_name: String,
}

impl DatabaseProvider for MysqlDb {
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
        let root_password = self.get_credentials(secret_data)?;
        let pwd = self
            .password
            .as_ref()
            .expect("Password must be set for create");

        let cmd = format!(
            "export MYSQL_PWD='{}'; mysql -u root -e \
            \"CREATE DATABASE {}; CREATE USER '{}'@'%' IDENTIFIED BY '{}'; GRANT ALL PRIVILEGES ON {}.* TO '{}'@'%';\"",
            root_password, self.name, self.username, pwd, self.name, self.username
        );

        Ok(cmd)
    }

    fn get_delete_command(
        &self,
        secret_data: &BTreeMap<String, k8s_openapi::ByteString>,
    ) -> Result<String> {
        let root_password = self.get_credentials(secret_data)?;

        let cmd = format!(
            "mysql -u root -p'{}' -e \"DROP DATABASE IF EXISTS {}; DROP USER IF EXISTS '{}'@'%';\"",
            root_password, self.name, self.username
        );

        Ok(cmd)
    }
}

impl MysqlDb {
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
    ) -> Result<String> {
        let raw_pass = secret_data.get("MYSQL_ROOT_PASSWORD").ok_or_else(|| {
            AppError::Validation("Missing MYSQL_ROOT_PASSWORD key in secret".to_string())
        })?;

        let password = String::from_utf8(raw_pass.0.clone())
            .map_err(|e| AppError::Internal(anyhow::anyhow!(e)))?;

        Ok(password)
    }
}
