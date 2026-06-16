use anyhow::Ok;
use k8s_openapi::api::apps::v1::DeploymentSpec;
use k8s_openapi::api::core::v1::{
    Container, ContainerPort, PodSpec, PodTemplateSpec, SeccompProfile, SecurityContext,
};
use k8s_openapi::api::{apps::v1::Deployment, core::v1::EnvVar as K8sEnvVar};
use k8s_openapi::apimachinery::pkg::apis::meta::v1::LabelSelector;
use kube::Api;
use kube::api::{DeleteParams, ObjectMeta};
use std::collections::BTreeMap;
use tracing::instrument;

use crate::engine::{deployer::Deployer, types::EnvVar};

impl Deployer {
    #[instrument(skip_all, fields(app_name = %self.app_name))]
    pub async fn create_deployment(
        &self,
        image_name: &str,
        port: u16,
        env_vars: &[EnvVar],
    ) -> anyhow::Result<()> {
        let mut env: Vec<K8sEnvVar> = env_vars
            .iter()
            .filter(|EnvVar { name, .. }| name != "PORT")
            .map(|EnvVar { name, value }| K8sEnvVar {
                // Need to clone as env_vars is a reference
                name: name.clone(),
                value: Some(value.clone()),
                ..Default::default()
            })
            .collect();

        env.push(K8sEnvVar {
            name: "PORT".to_string(),
            value: Some(port.to_string()),
            ..Default::default()
        });

        let mut pod_labels = BTreeMap::new();
        pod_labels.insert("app".to_string(), self.app_name.to_string());
        pod_labels.insert(
            "sh8t-el5msa/app-name".to_string(),
            self.app_name.to_string(),
        );

        let deployment = Deployment {
            metadata: ObjectMeta {
                name: Some(self.app_name.to_string()),
                namespace: Some(self.app_namespace.to_string()),
                ..Default::default()
            },
            spec: Some(DeploymentSpec {
                replicas: Some(1),
                selector: LabelSelector {
                    match_labels: Some(pod_labels.clone()),
                    ..Default::default()
                },
                template: PodTemplateSpec {
                    metadata: Some(ObjectMeta {
                        labels: Some(pod_labels.clone()),
                        ..Default::default()
                    }),
                    spec: Some(PodSpec {
                        automount_service_account_token: Some(false),
                        runtime_class_name: Some("gvisor".to_string()),
                        containers: vec![Container {
                            name: self.app_name.to_string(),
                            image: Some(image_name.to_string()),
                            ports: Some(vec![ContainerPort {
                                container_port: i32::from(port),
                                ..Default::default()
                            }]),
                            image_pull_policy: Some("Always".to_string()),
                            env: Some(env),
                            security_context: Some(SecurityContext {
                                allow_privilege_escalation: Some(false),
                                seccomp_profile: Some(SeccompProfile {
                                    type_: "RuntimeDefault".to_string(),
                                    ..Default::default()
                                }),
                                ..Default::default()
                            }),
                            ..Default::default()
                        }],
                        ..Default::default()
                    }),
                },
                ..Default::default()
            }),
            ..Default::default()
        };

        let deployments: Api<Deployment> =
            Api::namespaced(self.client.clone(), &self.app_namespace.to_string());

        // use patch to handle both create and update (idempotent)
        deployments
            .patch(
                &self.app_name.to_string(),
                &kube::api::PatchParams::apply("pipeline-service"),
                &kube::api::Patch::Apply(deployment),
            )
            .await?;

        Ok(())
    }

    #[instrument(skip_all, fields(app_name = %self.app_name))]
    pub async fn delete_deployment(&self) -> anyhow::Result<()> {
        let deployments: Api<Deployment> =
            Api::namespaced(self.client.clone(), &self.app_namespace);

        deployments
            .delete(&self.app_name, &DeleteParams::default())
            .await
            .map(|_| ())
            .or_else(|err| match err {
                kube::Error::Api(ref ae) if ae.is_not_found() => Ok(()),
                other => Err(anyhow::Error::from(other)),
            })?;

        Ok(())
    }
}
