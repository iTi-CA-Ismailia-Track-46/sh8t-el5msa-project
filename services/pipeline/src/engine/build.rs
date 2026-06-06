use std::collections::BTreeMap;

use crate::engine::types::{ServerBuildParams, StaticBuildParams};
use anyhow::Ok;
use k8s_openapi::api::batch::v1::{Job, JobSpec};
use k8s_openapi::api::core::v1::{
    Container, EnvVar, KeyToPath, PodSpec, PodTemplateSpec, SecretVolumeSource, Volume, VolumeMount,
};
use kube::api::ObjectMeta;
use kube::{Api, Client};
use uuid::Uuid;

/// Trait defining build-specific configuration
pub trait BuildConfig {
    fn app_name(&self) -> &str;
    fn build_namespace(&self) -> &str;
    fn max_build_seconds(&self) -> u32;
    fn image(&self) -> &str;
    fn build_commands(&self) -> Option<Vec<String>>;
    fn build_args(&self) -> Option<Vec<String>>;
    fn build_env_vars(&self) -> Option<Vec<EnvVar>>;
    fn volumes(&self) -> Option<Vec<Volume>>;
    fn volume_mounts(&self) -> Option<Vec<VolumeMount>>;
    fn init_containers(&self) -> Option<Vec<Container>>;

    fn repo_url(&self) -> &str;
    fn reference(&self) -> &str;
    fn github_token(&self) -> Option<String> {
        None
    }

    fn git_clone_container(&self) -> Container {
        let stripped_url = self
            .repo_url()
            .trim_start_matches("https://")
            .trim_start_matches("git://");
        let stripped_url = stripped_url.split("#").next().unwrap_or(stripped_url);

        let mut args = vec![
            "clone".to_string(),
            "--revision".to_string(),
            self.reference().to_string(),
        ];

        let mut env_vars = Vec::new();
        if let Some(token) = self.github_token() {
            env_vars.push(EnvVar {
                name: "GITHUB_TOKEN".to_string(),
                value: Some(token),
                ..Default::default()
            });

            args.push(format!(
                "https://x-access-token:$(GITHUB_TOKEN)@{}",
                stripped_url
            ));
        } else {
            args.push(format!("https://{}", stripped_url));
        }

        args.push("/workspace/src".to_string());

        Container {
            name: "git-clone".to_string(),
            image: Some("alpine/git:latest".to_string()),
            args: Some(args),
            env: Some(env_vars),
            volume_mounts: self.volume_mounts(),
            ..Default::default()
        }
    }
}

impl<'a> BuildConfig for ServerBuildParams<'a> {
    fn app_name(&self) -> &str {
        self.app_name
    }

    fn build_namespace(&self) -> &str {
        self.build_namespace
    }

    fn max_build_seconds(&self) -> u32 {
        self.max_build_seconds.into()
    }

    fn image(&self) -> &str {
        "martizih/kaniko:latest"
    }

    fn repo_url(&self) -> &str {
        self.repo_url
    }

    fn reference(&self) -> &str {
        self.reference
    }

    fn github_token(&self) -> Option<String> {
        Some(self.github_token.to_string())
    }

    fn build_commands(&self) -> Option<Vec<String>> {
        None
    }

    fn build_args(&self) -> Option<Vec<String>> {
        let latest_dest = format!("{}/{}:latest", self.image_registry, self.app_name);
        let ref_dest = format!(
            "{}/{}:{}",
            self.image_registry, self.app_name, self.reference
        );

        Some(vec![
            "--context=dir:///workspace/src".to_string(),
            format!("--context-sub-path={}", self.root_directory),
            format!("--dockerfile={}", self.dockerfile_path),
            format!("--destination={}", ref_dest),
            format!("--destination={}", latest_dest),
            "--skip-tls-verify".to_string(),
            "--cache=true".to_string(),
            "--log-format=json".to_string(),
            "--verbosity=info".to_string(),
            format!("--cache-repo={}/cache", self.image_registry),
            format!("--registry-mirror={}", self.image_registry),
        ])
    }

    fn build_env_vars(&self) -> Option<Vec<EnvVar>> {
        None
    }

    fn volumes(&self) -> Option<Vec<Volume>> {
        Some(vec![
            Volume {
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
            },
            Volume {
                name: "workspace".to_string(),
                empty_dir: Some(Default::default()),
                ..Default::default()
            },
        ])
    }

    fn volume_mounts(&self) -> Option<Vec<VolumeMount>> {
        Some(vec![
            VolumeMount {
                name: "kaniko-secret".to_string(),
                mount_path: "/kaniko/.docker".to_string(),
                ..Default::default()
            },
            VolumeMount {
                name: "workspace".to_string(),
                mount_path: "/workspace".to_string(),
                ..Default::default()
            },
        ])
    }

    fn init_containers(&self) -> Option<Vec<Container>> {
        Some(vec![self.git_clone_container()])
    }
}

impl<'a> BuildConfig for StaticBuildParams<'a> {
    fn app_name(&self) -> &str {
        self.app_name
    }

    fn build_namespace(&self) -> &str {
        self.build_namespace
    }

    fn max_build_seconds(&self) -> u32 {
        self.max_build_seconds.into()
    }

    fn image(&self) -> &str {
        "rustfs/rc:v0.1.20"
    }

    fn repo_url(&self) -> &str {
        self.repo_url
    }

    fn reference(&self) -> &str {
        self.reference
    }

    fn github_token(&self) -> Option<String> {
        Some(self.github_token.to_string())
    }

    fn build_commands(&self) -> Option<Vec<String>> {
        Some(vec!["/bin/sh".to_string(), "-c".to_string()])
    }

    fn build_args(&self) -> Option<Vec<String>> {
        Some(vec![
            "rc alias set rustfs $MINIO_URL $ACCESS_KEY $SECRET_KEY && \
                  rc mb --ignore-existing rustfs/$APP_NAME && \
                  rc anonymous set public rustfs/$APP_NAME && \
                  rc rm --recursive --force rustfs/$APP_NAME && \
                  rc cp --recursive /workspace/src/$DIST_FOLDER rustfs/$APP_NAME"
                .to_string(),
        ])
    }

    fn build_env_vars(&self) -> Option<Vec<EnvVar>> {
        let minio_vars = [
            ("MINIO_URL", self.minio_server_url),
            ("ACCESS_KEY", self.minio_access_key),
            ("SECRET_KEY", self.minio_secret_key),
            ("APP_NAME", self.app_name),
            ("DIST_FOLDER", self.dist_folder),
        ];

        Some(
            minio_vars
                .iter()
                .map(|(k, v)| EnvVar {
                    name: k.to_string(),
                    value: Some(v.to_string()),
                    ..Default::default()
                })
                .collect(),
        )
    }

    fn volumes(&self) -> Option<Vec<Volume>> {
        Some(vec![Volume {
            name: "workspace".to_string(),
            empty_dir: Some(Default::default()),
            ..Default::default()
        }])
    }

    fn volume_mounts(&self) -> Option<Vec<VolumeMount>> {
        Some(vec![VolumeMount {
            name: "workspace".to_string(),
            mount_path: "/workspace".to_string(),
            ..Default::default()
        }])
    }

    fn init_containers(&self) -> Option<Vec<Container>> {
        let node_builder = Container {
            name: "node-builder".to_string(),
            image: Some("node:20-alpine".to_string()),
            working_dir: Some(format!("/workspace/src/{}", self.root_directory)),
            command: Some(vec!["/bin/sh".to_string(), "-c".to_string()]),
            args: Some(vec![format!("npm install && {}", self.build_command)]),
            volume_mounts: self.volume_mounts(),
            env: Some(
                self.env_vars
                    .iter()
                    .map(|e| EnvVar {
                        name: e.name.clone(),
                        value: Some(e.value.clone()),
                        ..Default::default()
                    })
                    .collect(),
            ),
            ..Default::default()
        };

        Some(vec![self.git_clone_container(), node_builder])
    }
}

/// Creates a build job for any build configuration type
pub async fn create_build_job(
    client: &Client,
    config: &impl BuildConfig,
) -> anyhow::Result<String> {
    let job_name = format!("{}-{}", config.app_name(), &Uuid::new_v4().to_string()[..8]);

    let mut container = Container {
        name: format!("{}-builder", config.app_name()),
        image: Some(config.image().to_string()),
        ..Default::default()
    };

    if let Some(commands) = config.build_commands() {
        container.command = Some(commands);
    }

    if let Some(args) = config.build_args() {
        container.args = Some(args);
    }

    if let Some(env_vars) = config.build_env_vars() {
        container.env = Some(env_vars);
    }

    container.volume_mounts = config.volume_mounts();

    let mut pod_labels = BTreeMap::new();
    pod_labels.insert("sh8t-el5msa/build-id".to_string(), job_name.clone());

    let job = Job {
        metadata: ObjectMeta {
            name: Some(job_name.clone()),
            namespace: Some(config.build_namespace().to_string()),
            ..Default::default()
        },
        spec: Some(JobSpec {
            ttl_seconds_after_finished: Some(120),
            active_deadline_seconds: Some(i64::from(config.max_build_seconds())),
            template: PodTemplateSpec {
                metadata: Some(ObjectMeta {
                    labels: Some(pod_labels),
                    ..Default::default()
                }),
                spec: Some(PodSpec {
                    restart_policy: Some("Never".to_string()),
                    containers: vec![container],
                    init_containers: config.init_containers(),
                    volumes: config.volumes(),
                    ..Default::default()
                }),
            },
            ..Default::default()
        }),
        ..Default::default()
    };

    let jobs: Api<Job> = Api::namespaced(client.clone(), config.build_namespace());
    jobs.create(&Default::default(), &job).await?;

    Ok(job_name)
}
