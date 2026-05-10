use crate::engine::types::BuildParams;
use anyhow::Ok;
use k8s_openapi::api::batch::v1::Job;
use kube::{Api, Client};
use serde_json::json;
use uuid::Uuid;

pub async fn create_build_job<'a>(
    client: &Client,
    BuildParams {
        image_registry,
        app_name,
        repo_url,
        reference,
        build_namespace,
        max_build_seconds,
    }: &BuildParams<'a>,
) -> anyhow::Result<String> {
    let job_name = format!("{}-{}", app_name, &Uuid::new_v4().to_string()[..8]);
    let latest_dest = format!("{image_registry}/{app_name}:latest");
    // let reference = if let Some(sha) = commit_sha.as_ref() {
    //     sha
    // } else {
    //     git_branch
    // };
    let ref_dest = format!("{image_registry}/{app_name}:{reference}");
    // let git_url = construct_git_url(repo_url, git_branch, commit_sha);

    let job: Job = serde_json::from_value(json!({
    "apiVersion": "batch/v1",
    "kind": "Job",
    "metadata": {
        "name": job_name,
        "namespace": build_namespace
    },
    "spec": {
        "ttlSecondsAfterFinished": 120,
        "activeDeadlineSeconds": max_build_seconds,
        "template": {
            "spec": {
                "restartPolicy": "Never",
                "containers": [{
                    "name": "kaniko",
                    "image": "martizih/kaniko:latest",
                    "args": [
                        format!("--context={}", repo_url),
                        format!("--destination={}", ref_dest),
                        format!("--destination={}", latest_dest),
                        "--insecure",
                        "--skip-tls-verify",
                        "--insecure-pull",
                        "--cache=true",
                        format!("--cache-repo={image_registry}/cache"),
                        format!("--registry-mirror={image_registry}")
                    ],
                    "volumeMounts": [{
                        "name": "kaniko-secret",
                        "mountPath": "/kaniko/.docker"
                    }]
                }],
                "volumes": [{
                    "name": "kaniko-secret",
                    "secret": {
                        "secretName": "registry-creds",
                        "items": [{"key": "config.json", "path": "config.json"}]
                    }
                }]
            }
        }
    }}))?;

    let jobs: Api<Job> = Api::namespaced(client.clone(), build_namespace);
    jobs.create(&Default::default(), &job).await?;

    Ok(job_name)
}

// fn construct_git_url(repo_url: &str, git_branch: &str, commit_sha: &Option<String>) -> String {
//     let base_url = repo_url.replace("https://", "git://") + &format!("#refs/heads/{git_branch}");

//     if let Some(sha) = commit_sha {
//         return base_url + "#" + sha;
//     }

//     base_url
// }
