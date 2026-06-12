use crate::engine::types::{DeployParams, EnvVar};
use anyhow::Ok;
use gateway_api::httproutes::{
    HTTPRoute, HttpRouteParentRefs, HttpRouteRules, HttpRouteRulesBackendRefs,
    HttpRouteRulesFilters, HttpRouteRulesFiltersUrlRewrite, HttpRouteRulesMatches,
    HttpRouteRulesMatchesPath, HttpRouteRulesMatchesPathType, HttpRouteRulesTimeouts,
    HttpRouteSpec,
};
use k8s_openapi::api::apps::v1::{Deployment, DeploymentSpec};
use k8s_openapi::api::core::v1::{
    Capabilities, Container, ContainerPort, EnvVar as K8sEnvVar, PodSpec, PodTemplateSpec,
    SeccompProfile, SecurityContext, Service, ServicePort, ServiceSpec,
};
use k8s_openapi::apimachinery::pkg::apis::meta::v1::LabelSelector;
use k8s_openapi::apimachinery::pkg::util::intstr::IntOrString;
use kube::api::{ApiResource, DynamicObject, GroupVersionKind, ObjectMeta, Patch, PatchParams};
use kube::{Api, Client};
use serde_json::json;
use std::collections::BTreeMap;

pub async fn create_deployment<'a>(
    client: &Client,
    DeployParams {
        app_name,
        image_name,
        app_namespace,
        port,
        env_vars,
    }: DeployParams<'a>,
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
    pod_labels.insert("app".to_string(), app_name.to_string());
    pod_labels.insert("sh8t-el5msa/app-name".to_string(), app_name.to_string());

    let deployment = Deployment {
        metadata: ObjectMeta {
            name: Some(app_name.to_string()),
            namespace: Some(app_namespace.to_string()),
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
                        name: app_name.to_string(),
                        image: Some(image_name.to_string()),
                        ports: Some(vec![ContainerPort {
                            container_port: i32::from(port),
                            ..Default::default()
                        }]),
                        image_pull_policy: Some("Always".to_string()),
                        env: Some(env),
                        security_context: Some(SecurityContext {
                            allow_privilege_escalation: Some(false),
                            capabilities: Some(Capabilities {
                                drop: Some(vec!["ALL".to_string()]),

                                ..Default::default()
                            }),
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

    let deployments: Api<Deployment> = Api::namespaced(client.clone(), app_namespace);

    // use patch to handle both create and update (idempotent)
    deployments
        .patch(
            app_name,
            &kube::api::PatchParams::apply("pipeline-service"),
            &kube::api::Patch::Apply(deployment),
        )
        .await?;

    Ok(())
}

pub async fn create_service(
    client: &Client,
    app_name: &str,
    app_namespace: &str,
    port: u16,
) -> anyhow::Result<()> {
    let mut pod_labels = BTreeMap::new();
    pod_labels.insert("app".to_string(), app_name.to_string());
    pod_labels.insert("sh8t-el5msa/app-name".to_string(), app_name.to_string());

    let service = Service {
        metadata: ObjectMeta {
            name: Some(app_name.to_string()),
            namespace: Some(app_namespace.to_string()),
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

    let services: Api<Service> = Api::namespaced(client.clone(), app_namespace);
    services
        .patch(
            app_name,
            &kube::api::PatchParams::apply("pipeline-service"),
            &kube::api::Patch::Apply(service),
        )
        .await?;

    Ok(())
}

pub fn generate_app_url(app_name: &str, base_domain: &str) -> String {
    format!("https://{app_name}.{base_domain}")
}

pub async fn create_http_route(
    client: &Client,
    app_name: &str,
    app_namespace: &str,
    domain_name: &str,
) -> anyhow::Result<String> {
    let deploy_url = format!("{app_name}.{domain_name}");
    let public_url = generate_app_url(app_name, domain_name);

    let http_route = HTTPRoute {
        metadata: ObjectMeta {
            name: Some(app_name.to_string()),
            namespace: Some(app_namespace.to_string()),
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
                        hostname: Some(format!("{app_name}.{app_namespace}.svc.cluster.local")),
                        ..Default::default()
                    }),
                    ..Default::default()
                }]),
                backend_refs: Some(vec![HttpRouteRulesBackendRefs {
                    name: app_name.to_string(),
                    port: Some(80),
                    ..Default::default()
                }]),
                ..Default::default()
            }]),
        },
        status: None,
    };

    let http_routes: Api<HTTPRoute> = Api::namespaced(client.clone(), app_namespace);

    http_routes
        .patch(
            app_name,
            &kube::api::PatchParams::apply("pipeline-service"),
            &kube::api::Patch::Apply(http_route),
        )
        .await?;

    Ok(public_url)
}

pub async fn create_elasti_service(
    client: &Client,
    app_name: &str,
    app_namespace: &str,
    elastiservice_prom_url: &str,
) -> anyhow::Result<()> {
    let elasti_service_name = format!("{}-elasti", app_name);

    let query = format!(
        "sum(envoy_cluster_upstream_rq_active{{envoy_cluster_name=\"httproute/{}/{}/rule/0\"}})",
        app_namespace, app_name
    );

    let elasti_service_json = json!({
        "apiVersion": "elasti.truefoundry.com/v1alpha1",
        "kind": "ElastiService",
        "metadata": {
            "name": elasti_service_name,
            "namespace": app_namespace,
        },
        "spec": {
            "service": app_name,
            "minTargetReplicas": 1,
            "cooldownPeriod": 60,
            "scaleTargetRef": {
                "apiVersion": "apps/v1",
                "kind": "Deployment",
                "name": app_name,
            },
            "triggers": [
                {
                    "type": "prometheus",
                    "metadata": {
                        "serverAddress": elastiservice_prom_url,
                        "query": query,
                        "threshold": "1",
                        "uptimeFilter": "job=\"integrations/self\"",
                    },
                },
            ],
        },
    });

    let elasti_service: DynamicObject = serde_json::from_value(elasti_service_json)?;

    let gvk = GroupVersionKind::gvk("elasti.truefoundry.com", "v1alpha1", "ElastiService");
    let api_resource = ApiResource::from_gvk(&gvk);

    let api: Api<DynamicObject> =
        Api::namespaced_with(client.clone(), app_namespace, &api_resource);

    api.patch(
        &elasti_service_name,
        &PatchParams::apply("pipeline-service"),
        &Patch::Apply(elasti_service),
    )
    .await?;

    Ok(())
}
