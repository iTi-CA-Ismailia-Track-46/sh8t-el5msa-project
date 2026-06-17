use gateway_api::httproutes::{
    HTTPRoute, HttpRouteParentRefs, HttpRouteRules, HttpRouteRulesBackendRefs,
    HttpRouteRulesFilters, HttpRouteRulesFiltersUrlRewrite, HttpRouteRulesMatches,
    HttpRouteRulesMatchesPath, HttpRouteRulesMatchesPathType, HttpRouteRulesTimeouts,
    HttpRouteSpec,
};
use kube::{
    Api,
    api::{DeleteParams, ObjectMeta},
};
use tracing::instrument;

use crate::engine::{Result, deployer::Deployer};

impl Deployer {
    #[instrument(skip_all, fields(app_name = %self.app_name))]
    pub async fn create_http_route(&self, domain_name: &str) -> Result<String> {
        let deploy_url = format!("{}.{domain_name}", &self.app_name);
        let public_url = Self::generate_app_url(&self.app_name, domain_name);

        let http_route = HTTPRoute {
            metadata: ObjectMeta {
                name: Some(self.app_name.to_string()),
                namespace: Some(self.app_namespace.to_string()),
                ..Default::default()
            },
            spec: HttpRouteSpec {
                parent_refs: Some(vec![HttpRouteParentRefs {
                    name: "apps-gateway".to_string(),
                    namespace: Some("envoy-gateway-system".to_string()),
                    ..Default::default()
                }]),
                hostnames: Some(vec![deploy_url.clone()]),
                rules: Some(vec![HttpRouteRules {
                    matches: Some(vec![HttpRouteRulesMatches {
                        path: Some(HttpRouteRulesMatchesPath {
                            r#type: Some(HttpRouteRulesMatchesPathType::PathPrefix),
                            value: Some("/".to_string()),
                        }),
                        ..Default::default()
                    }]),
                    timeouts: Some(HttpRouteRulesTimeouts {
                        request: Some("2m".to_string()),
                        backend_request: Some("2m".to_string()),
                    }),
                    filters: Some(vec![HttpRouteRulesFilters {
                        r#type: gateway_api::httproutes::HttpRouteRulesFiltersType::UrlRewrite,
                        url_rewrite: Some(HttpRouteRulesFiltersUrlRewrite {
                            hostname: Some(format!(
                                "{}.{}.svc.cluster.local",
                                self.app_name, self.app_namespace
                            )),
                            ..Default::default()
                        }),
                        ..Default::default()
                    }]),
                    backend_refs: Some(vec![HttpRouteRulesBackendRefs {
                        name: self.app_name.to_string(),
                        port: Some(80),
                        ..Default::default()
                    }]),
                    ..Default::default()
                }]),
            },
            status: None,
        };

        let http_routes: Api<HTTPRoute> = Api::namespaced(self.client.clone(), &self.app_namespace);

        http_routes
            .patch(
                &self.app_name,
                &kube::api::PatchParams::apply("pipeline-service"),
                &kube::api::Patch::Apply(http_route),
            )
            .await?;

        Ok(public_url)
    }

    #[instrument(skip_all, fields(app_name = %self.app_name))]
    pub async fn delete_http_route(&self) -> anyhow::Result<()> {
        let http_routes: Api<HTTPRoute> = Api::namespaced(self.client.clone(), &self.app_namespace);
        http_routes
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
