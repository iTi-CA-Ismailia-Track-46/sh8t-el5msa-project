use anyhow::Ok;
use gateway_api::httproutes::HTTPRoute;
use k8s_openapi::api::{apps::v1::Deployment, core::v1::Service};
use kube::{Api, Client};
use serde_json::json;

use crate::engine::types::{DeployParams, EnvVar};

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
    let mut env_json: Vec<_> = env_vars
        .iter()
        .filter(|EnvVar { name, .. }| name != "PORT")
        .map(|EnvVar { name, value }| json!({ "name": name, "value": value}))
        .collect();

    env_json.push(json!({"name": "PORT", "value": port.to_string()}));

    let deployment: Deployment = serde_json::from_value(json!({
        "apiVersion": "apps/v1",
        "kind": "Deployment",
        "metadata": {
            "name": app_name,
            "namespace": app_namespace
        },
        "spec": {
            "replicas": 1,
            "selector": {
                "matchLabels": { "app": app_name }
            },
            "template": {
                "metadata": {
                    "labels": { "app": app_name }
                },
                "spec": {
                    "containers": [{
                        "name": app_name,
                        "image": image_name,
                        "ports": [{ "containerPort": port }],
                        // pull from local registry, no auth needed
                        "imagePullPolicy": "Always",
                        "env": env_json
                    }]
                }
            }
        }
    }))?;

    let deployments: Api<Deployment> = Api::namespaced(client.clone(), app_namespace);

    // use patch to handle both create and update (idempotent)
    deployments
        .patch(
            app_name,
            &kube::api::PatchParams::apply("pipeline-service"),
            &kube::api::Patch::Apply(deployment),
        )
        .await?;

    let service: Service = serde_json::from_value(json!({
        "apiVersion": "v1",
        "kind": "Service",
        "metadata": {
            "name": app_name,
            "namespace": app_namespace
        },
        "spec": {
            "selector": { "app": app_name },
            "ports": [{ "port": 80, "targetPort": port }]
        }
    }))?;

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
) -> anyhow::Result<String> {
    let deploy_url = format!("{app_name}.app.iti");

    let http_route: HTTPRoute = serde_json::from_value(json!({
        "apiVersion": "gateway.networking.k8s.io/v1",
        "kind": "HTTPRoute",
        "metadata": {
            "name": app_name,
            "namespace": app_namespace
        },
        "spec": {
            "parentRefs": [
                {
                    "name": "apps-gateway",
                    "namespace": "default"
                }
            ],
            "hostnames": [deploy_url],
            "rules": [
                {
                    "matches": [
                        {"path": {"type": "PathPrefix", "value": "/"}}
                    ],
                    "backendRefs": [
                        // NOTE: Port must be 80 to align with svc port
                        {"name": app_name, "port": 80}
                    ]
                }
            ]
        }
    }))?;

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
