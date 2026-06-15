use std::collections::BTreeMap;

use k8s_openapi::{
    api::core::v1::{Service, ServicePort, ServiceSpec},
    apimachinery::pkg::util::intstr::IntOrString,
};
use kube::{
    Api,
    api::{DeleteParams, ObjectMeta},
};
use tracing::instrument;

use crate::engine::deployer::Deployer;

impl Deployer {
    #[instrument(skip_all, fields(app_name = %self.app_name))]
    pub async fn create_service(&self, port: u16) -> anyhow::Result<()> {
        let mut pod_labels = BTreeMap::new();
        pod_labels.insert("app".to_string(), self.app_name.to_string());
        pod_labels.insert(
            "sh8t-el5msa/app-name".to_string(),
            self.app_name.to_string(),
        );

        let service = Service {
            metadata: ObjectMeta {
                name: Some(self.app_name.to_string()),
                namespace: Some(self.app_namespace.to_string()),
                ..Default::default()
            },
            spec: Some(ServiceSpec {
                selector: Some(pod_labels),
                ports: Some(vec![ServicePort {
                    port: 80,
                    target_port: Some(IntOrString::Int(i32::from(port))),
                    ..Default::default()
                }]),
                ..Default::default()
            }),
            ..Default::default()
        };

        let services: Api<Service> = Api::namespaced(self.client.clone(), &self.app_namespace);
        services
            .patch(
                &self.app_name,
                &kube::api::PatchParams::apply("pipeline-service"),
                &kube::api::Patch::Apply(service),
            )
            .await?;

        Ok(())
    }

    #[instrument(skip_all, fields(app_name = %self.app_name))]
    pub async fn delete_service(&self) -> anyhow::Result<()> {
        let services: Api<Service> = Api::namespaced(self.client.clone(), &self.app_namespace);

        services
            .delete(
                &self.app_name,
                &DeleteParams {
                    ..Default::default()
                },
            )
            .await
            .map(|_| ())
            .or_else(|err| match err {
                kube::Error::Api(ref ae) if ae.is_not_found() => Ok(()),
                other => Err(anyhow::Error::from(other)),
            })?;

        Ok(())
    }
}
