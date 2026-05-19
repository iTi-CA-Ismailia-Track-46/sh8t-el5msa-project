use crate::engine::types::{DeployParams, EnvVar};
use anyhow::Ok;
use gateway_api::httproutes::{
    HTTPRoute, HttpRouteParentRefs, HttpRouteRules, HttpRouteRulesBackendRefs,
    HttpRouteRulesMatches, HttpRouteRulesMatchesPath, HttpRouteRulesMatchesPathType, HttpRouteSpec,
};
use k8s_openapi::api::apps::v1::{Deployment, DeploymentSpec};
use k8s_openapi::api::core::v1::{
    Container, ContainerPort, EnvVar as K8sEnvVar, PodSpec, PodTemplateSpec, Service, ServicePort,
    ServiceSpec,
};
use k8s_openapi::apimachinery::pkg::apis::meta::v1::LabelSelector;
use k8s_openapi::apimachinery::pkg::util::intstr::IntOrString;
use kube::api::ObjectMeta;
use kube::{Api, Client};
use std::collections::BTreeMap;

pub async fn create_deployment<'a>(
    client: &Client,
    DeployParams {
        app_name,
        job_name,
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

    let mut labels = BTreeMap::new();
    labels.insert("app".to_string(), app_name.to_string());

    let mut annotations = BTreeMap::new();
    annotations.insert("sh8t-el5msa/build-id".to_string(), job_name.to_string());
    annotations.insert("sh8t-el5msa/app-name".to_string(), job_name.to_string());

    let deployment = Deployment {
        metadata: ObjectMeta {
            name: Some(app_name.to_string()),
            namespace: Some(app_namespace.to_string()),
            annotations: Some(annotations),
            ..Default::default()
        },
        spec: Some(DeploymentSpec {
            replicas: Some(1),
            selector: LabelSelector {
                match_labels: Some(labels.clone()),
                ..Default::default()
            },
            template: PodTemplateSpec {
                metadata: Some(ObjectMeta {
                    labels: Some(labels.clone()),
                    ..Default::default()
                }),
                spec: Some(PodSpec {
                    containers: vec![Container {
                        name: app_name.to_string(),
                        image: Some(image_name.to_string()),
                        ports: Some(vec![ContainerPort {
                            container_port: i32::from(port),
                            ..Default::default()
                        }]),
                        image_pull_policy: Some("Always".to_string()),
                        env: Some(env),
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

    let service = Service {
        metadata: ObjectMeta {
            name: Some(app_name.to_string()),
            namespace: Some(app_namespace.to_string()),
            ..Default::default()
        },
        spec: Some(ServiceSpec {
            selector: Some(labels),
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

pub async fn create_http_route(
    client: &Client,
    app_name: &str,
    app_namespace: &str,
    domain_name: &str,
) -> anyhow::Result<String> {
    let deploy_url = format!("{app_name}.{domain_name}");

    let http_route = HTTPRoute {
        metadata: ObjectMeta {
            name: Some(app_name.to_string()),
            namespace: Some(app_namespace.to_string()),
            ..Default::default()
        },
        spec: HttpRouteSpec {
            parent_refs: Some(vec![HttpRouteParentRefs {
                name: "apps-gateway".to_string(),
                namespace: Some("default".to_string()),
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

    Ok(format!("http://{deploy_url}"))
}
