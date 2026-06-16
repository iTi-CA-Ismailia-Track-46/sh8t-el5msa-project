use crate::api::dtos::{BuildStatusDto, CreateDbRequestDto, DatabaseTypeDto};
use crate::api::dtos::{DeployResponseDto, DeployStrategyDto};
use crate::api::{Context, errors::AppError};
use crate::engine::deployer::Deployer;
use crate::engine::deployer::database::mysql::MysqlDb;
use crate::engine::deployer::database::postgres::PostgresDb;
use crate::engine::deployer::database::{DatabaseDeployer, DatabaseProvider};
use crate::engine::types::{
    AppConfig, DeploymentRequestParams, ServerBuildParams, StaticBuildParams,
};
use crate::engine::watch::wait_for_deployment;
use anyhow::anyhow;
use tracing::{error, info, instrument};

pub use build::create_build_job;
pub type Result<T> = std::result::Result<T, AppError>;

mod build;
mod deployer;
mod pipeline;
pub mod types;
mod watch;

#[instrument(skip(context, req), fields(db_name = %req.name, db_username = %req.username, db_type = ?req.db_type))]
pub async fn handle_create_db_request(context: Context, req: CreateDbRequestDto) -> Result<()> {
    let db: Box<dyn DatabaseProvider> = match req.db_type {
        DatabaseTypeDto::Postgres => Box::new(PostgresDb::new(
            &req.name,
            &req.username,
            Some(&req.password),
            &context.config.db_postgres_pod_name,
            &context.config.db_postgres_secret_name,
        )),
        DatabaseTypeDto::MySQL => Box::new(MysqlDb::new(
            &req.name,
            &req.username,
            Some(&req.password),
            &context.config.db_mysql_pod_name,
            &context.config.db_mysql_secret_name,
        )),
    };

    let db_deployer =
        DatabaseDeployer::new(context.kube_client, &context.config.db_deploy_namespace);

    db_deployer.create(db).await?;

    Ok(())
}

#[instrument(skip(context), fields(db_name = %db_name, db_username = %username, db_type = ?db_type))]
pub async fn handle_delete_db_request(
    context: Context,
    db_name: &str,
    username: &str,
    db_type: DatabaseTypeDto,
) -> Result<()> {
    let db: Box<dyn DatabaseProvider> = match db_type {
        DatabaseTypeDto::Postgres => Box::new(PostgresDb::new(
            &db_name,
            &username,
            None,
            &context.config.db_postgres_pod_name,
            &context.config.db_postgres_secret_name,
        )),
        DatabaseTypeDto::MySQL => Box::new(MysqlDb::new(
            &db_name,
            &username,
            None,
            &context.config.db_mysql_pod_name,
            &context.config.db_mysql_secret_name,
        )),
    };

    let db_deployer =
        DatabaseDeployer::new(context.kube_client, &context.config.db_deploy_namespace);

    db_deployer.delete(db).await?;

    Ok(())
}

pub async fn handle_delete_request(
    context: Context,
    app_name: &str,
    has_image: bool,
) -> Result<()> {
    let deployer = Deployer::new(
        context.kube_client,
        app_name,
        &context.config.apps_namespace,
    );

    info!(app_name = %app_name, "deleting elasti service");

    deployer.delete_elasti_service().await?;

    info!(app_name = %app_name, "deleting http route");

    deployer.delete_http_route().await?;

    info!(app_name = %app_name, "deleting service");

    deployer.delete_service().await?;

    info!(app_name = %app_name, "deleting deployment");

    deployer.delete_deployment().await?;

    if has_image {
        info!(app_name = %app_name, "deleting registry image");

        context
            .registry_api_client
            .delete_image(&app_name)
            .await
            .map_err(|e| {
                error!(
                    app_name = %app_name,
                    error = %e,
                    "failed to delete images from registry"
                );
                AppError::Internal(anyhow::anyhow!(
                    "Failed to delete images for {}: {}",
                    app_name,
                    e
                ))
            })?;
    }

    Ok(())
}

pub async fn handle_deployment_request(
    context: Context,
    deploy_params: DeploymentRequestParams,
    deploy_strategy: DeployStrategyDto,
    correlation_id: String,
) -> Result<DeployResponseDto> {
    let deployer = Deployer::new(
        context.kube_client.clone(),
        &deploy_params.app_name,
        &context.config.apps_namespace,
    );

    if let AppConfig::Server(ref c) = deploy_params.app_config {
        let plain_image_tag =
            Deployer::generate_image_name(None, &deploy_params.app_name, &c.reference);

        if matches!(deploy_strategy, DeployStrategyDto::PreferFastPath)
            && context
                .registry_api_client
                .image_exists(&plain_image_tag)
                .await?
        {
            info!(image_tag = %plain_image_tag, "image found in registry; performing fast-path deployment (patch only)");

            let full_image_tag = Deployer::generate_image_name(
                Some(&context.config.registry_url),
                &deploy_params.app_name,
                &c.reference,
            );

            // Only patch the deployment in the fast path
            deployer
                .create_deployment(&full_image_tag, c.port, &deploy_params.env_vars)
                .await?;

            // Generate URL
            let url = Deployer::generate_app_url(
                &deploy_params.app_name,
                &context.config.base_domain_name,
            );

            // Wait for readiness
            wait_for_deployment(
                context.kube_client.clone(),
                &deploy_params.app_name,
                &context.config.apps_namespace,
                context.config.deployment_wait_timeout,
            )
            .await
            .map_err(|e| AppError::Internal(anyhow!(e)))?;

            info!(app_name = %deploy_params.app_name, "fast-path deployment successful");

            return Ok(DeployResponseDto {
                job_name: None,
                status: BuildStatusDto::Running { url },
            });
        }
    }

    info!(
        app_name = %deploy_params.app_name,
        strategy = ?deploy_strategy,
        "proceeding with full build pipeline"
    );

    let job_name = match deploy_params.app_config {
        AppConfig::Server(ref c) => {
            let github_token = context
                .github_api_client
                .get_token(&c.repo_url, &correlation_id)
                .await?;

            let params = ServerBuildParams {
                app_name: &deploy_params.app_name,
                build_namespace: &context.config.build_namespace,
                image_registry: &context.config.registry_url,
                max_build_seconds: context.config.max_build_seconds,
                reference: &c.reference,
                repo_url: &c.repo_url,
                root_directory: &c.root_directory,
                dockerfile_path: &c.dockerfile_path,
                github_token: &github_token,
            };
            create_build_job(&context.kube_client, &params)
                .await
                .map(Some)
        }
        AppConfig::Static(ref c) => {
            let github_token = context
                .github_api_client
                .get_token(&c.repo_url, &correlation_id)
                .await?;

            let params = StaticBuildParams {
                app_name: &deploy_params.app_name,
                build_namespace: &context.config.build_namespace,
                max_build_seconds: context.config.max_build_seconds,
                reference: &c.reference,
                repo_url: &c.repo_url,
                root_directory: &c.root_directory,
                build_command: &c.build_command,
                dist_folder: &c.output_dir,
                env_vars: &deploy_params.env_vars,
                minio_server_url: &context.config.minio_server_url,
                minio_access_key: &context.config.minio_access_key,
                minio_secret_key: &context.config.minio_secret_key,
                github_token: &github_token,
            };
            create_build_job(&context.kube_client, &params)
                .await
                .map(Some)
        }
        AppConfig::DockerImage(_) => Ok(None),
    }
    .map_err(|e| {
        error!(
            error = %e,
            app_name = %deploy_params.app_name,
            "failed to create build job"
        );
        e
    })?;

    info!(?job_name, "build job created; spawning background pipeline");

    pipeline::spawn(
        context.clone(),
        job_name.clone(),
        deploy_params,
        correlation_id,
        deployer,
    );

    Ok(DeployResponseDto {
        job_name,
        status: BuildStatusDto::Building,
    })
}
