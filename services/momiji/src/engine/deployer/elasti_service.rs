use kube::{
    Api,
    api::{ApiResource, DeleteParams, DynamicObject, GroupVersionKind, Patch, PatchParams},
};
use serde_json::json;
use tracing::instrument;

use crate::{
    api::errors::AppError,
    engine::{Result, deployer::Deployer},
};

impl Deployer {
    #[instrument(skip_all, fields(app_name = %self.app_name))]
    pub async fn create_elasti_service(&self, prom_url: &str, cooldown_period: u64) -> Result<()> {
        let elasti_service_name = self.get_elasti_service_name();
        let query = format!(
            "sum(envoy_cluster_upstream_rq_active{{envoy_cluster_name=\"httproute/{}/{}/rule/0\"}})",
            self.app_namespace, self.app_name
        );

        let elasti_service_json = json!({
            "apiVersion": "elasti.truefoundry.com/v1alpha1",
            "kind": "ElastiService",
            "metadata": {
                "name": elasti_service_name,
                "namespace": &self.app_namespace,
            },
            "spec": {
                "service": &self.app_name,
                "minTargetReplicas": 1,
                "cooldownPeriod": cooldown_period,
                "scaleTargetRef": {
                    "apiVersion": "apps/v1",
                    "kind": "Deployment",
                    "name": &self.app_name,
                },
                "triggers": [
                    {
                        "type": "prometheus",
                        "metadata": {
                            "serverAddress": prom_url,
                            "query": query,
                            "threshold": "1",
                            "uptimeFilter": "job=\"integrations/self\"",
                        },
                    },
                ],
            },
        });

        let elasti_service: DynamicObject = serde_json::from_value(elasti_service_json)
            .map_err(|e| AppError::Internal(anyhow::anyhow!(e)))?;

        let api: Api<DynamicObject> = Api::namespaced_with(
            self.client.clone(),
            &self.app_namespace,
            &Self::get_elasti_service_api_resource(),
        );

        api.patch(
            &elasti_service_name,
            &PatchParams::apply("pipeline-service"),
            &Patch::Apply(elasti_service),
        )
        .await?;

        Ok(())
    }

    #[instrument(skip_all, fields(app_name = %self.app_name))]
    pub async fn delete_elasti_service(&self) -> Result<()> {
        let api: Api<DynamicObject> = Api::namespaced_with(
            self.client.clone(),
            &self.app_namespace,
            &Self::get_elasti_service_api_resource(),
        );

        api.delete(
            &self.get_elasti_service_name(),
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

    fn get_elasti_service_api_resource() -> ApiResource {
        let gvk = GroupVersionKind::gvk("elasti.truefoundry.com", "v1alpha1", "ElastiService");
        ApiResource::from_gvk(&gvk)
    }

    fn get_elasti_service_name(&self) -> String {
        format!("{}-elasti", self.app_name)
    }
}
