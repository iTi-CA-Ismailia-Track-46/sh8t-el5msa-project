use crate::config::Config;
use crate::engine::types::BuildParams;
use anyhow::Ok;
use k8s_openapi::api::batch::v1::{Job, JobSpec};
use k8s_openapi::api::core::v1::{
    Container, KeyToPath, PodSpec, PodTemplateSpec, SecretVolumeSource, Volume, VolumeMount,
};
use kube::api::ObjectMeta;
use kube::{Api, Client};
use uuid::Uuid;

macro_rules! commands {
    ($($cmd:expr),+ $(,)?) => {{
        vec![
            "/bin/sh".to_string(),
            "-c".to_string(),
            vec![$($cmd),+].join(" && ")
        ]
    }};
}

pub async fn create_static_build_job<'a>(
    client: &Client,
    config: &Config,
    BuildParams {
        app_name,
        repo_url,
        reference,
        build_namespace,
        max_build_seconds,
        ..
    }: BuildParams<'a>,
) -> anyhow::Result<String> {
    let job_name = format!("{}-{}", app_name, &Uuid::new_v4().to_string()[..8]);

    let job = Job {
        metadata: ObjectMeta {
            name: Some(job_name.clone()),
            namespace: Some((build_namespace).to_string()),
            ..Default::default()
        },
        spec: Some(JobSpec {
            ttl_seconds_after_finished: Some(120),
            active_deadline_seconds: Some(i64::from(max_build_seconds)),
            template: PodTemplateSpec {
                metadata: None,
                spec: Some(PodSpec {
                    restart_policy: Some("Never".to_string()),
                    containers: vec![Container {
                        name: "static-builder".to_string(),
                        image: Some("node:20-alpine".to_string()),
                        command: Some(commands![
                            "apk add git minio-client",
                            format!(
                                "git clone --revision '{}' '{}' app_src && cd app_src",
                                reference, repo_url
                            )
                            .as_str(),
                            // TODO: add custom build command and dist folder
                            "npm install",
                            "npm run build",
                            format!(
                                "mcli alias set rustfs '{}' '{}' '{}'",
                                config.minio_server_url,
                                config.minio_access_key,
                                config.minio_secret_key
                            )
                            .as_str(),
                            format!("mcli mb --ignore-existing 'rustfs/{}'", app_name).as_str(),
                            format!("mcli anonymous set public 'rustfs/{}'", app_name).as_str(),
                            format!("mcli cp --recursive dist/ 'rustfs/{}'", app_name).as_str()
                        ]),
                        ..Default::default()
                    }],
                    ..Default::default()
                }),
            },
            ..Default::default()
        }),
        ..Default::default()
    };

    let jobs: Api<Job> = Api::namespaced(client.clone(), build_namespace);
    jobs.create(&Default::default(), &job).await?;

    Ok(job_name)
}

pub async fn create_image_build_job<'a>(
    client: &Client,
    BuildParams {
        image_registry,
        app_name,
        repo_url,
        reference,
        build_namespace,
        max_build_seconds,
    }: BuildParams<'a>,
) -> anyhow::Result<String> {
    let job_name = format!("{}-{}", app_name, &Uuid::new_v4().to_string()[..8]);
    let latest_dest = format!("{image_registry}/{app_name}:latest");
    let ref_dest = format!("{image_registry}/{app_name}:{reference}");

    let job = Job {
        metadata: ObjectMeta {
            name: Some(job_name.clone()),
            namespace: Some((*build_namespace).to_string()),
            ..Default::default()
        },
        spec: Some(JobSpec {
            ttl_seconds_after_finished: Some(120),
            active_deadline_seconds: Some(i64::from(max_build_seconds)),
            template: PodTemplateSpec {
                metadata: None,
                spec: Some(PodSpec {
                    restart_policy: Some("Never".to_string()),
                    containers: vec![Container {
                        name: "kaniko".to_string(),
                        image: Some("martizih/kaniko:latest".to_string()),
                        args: Some(vec![
                            format!("--context={repo_url}"),
                            format!("--destination={ref_dest}"),
                            format!("--destination={latest_dest}"),
                            "--insecure".to_string(),
                            "--skip-tls-verify".to_string(),
                            "--insecure-pull".to_string(),
                            "--cache=true".to_string(),
                            format!("--cache-repo={image_registry}/cache"),
                            format!("--registry-mirror={image_registry}"),
                        ]),
                        volume_mounts: Some(vec![VolumeMount {
                            name: "kaniko-secret".to_string(),
                            mount_path: "/kaniko/.docker".to_string(),
                            ..Default::default()
                        }]),
                        ..Default::default()
                    }],
                    volumes: Some(vec![Volume {
                        name: "kaniko-secret".to_string(),
                        secret: Some(SecretVolumeSource {
                            secret_name: Some("registry-creds".to_string()),
                            items: Some(vec![KeyToPath {
                                key: "config.json".to_string(),
                                path: "config.json".to_string(),
                                ..Default::default()
                            }]),
                            ..Default::default()
                        }),
                        ..Default::default()
                    }]),
                    ..Default::default()
                }),
            },
            ..Default::default()
        }),
        ..Default::default()
    };

    let jobs: Api<Job> = Api::namespaced(client.clone(), build_namespace);
    jobs.create(&Default::default(), &job).await?;

    Ok(job_name)
}
