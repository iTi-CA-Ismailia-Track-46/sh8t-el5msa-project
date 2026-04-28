use crate::{MAX_BUILD_SECONDS, REGISTRY_URL};
use anyhow::Ok;
use k8s_openapi::api::batch::v1::Job;
use kube::{Api, Client};
use serde_json::json;
use uuid::Uuid;

use crate::BUILD_NAMESPACE;

pub async fn create_build_job(
    client: &Client,
    registry: &str,
    app_name: &str,
    repo_url: &str,
    git_branch: &str,
    commit_sha: &Option<String>,
) -> anyhow::Result<String> {
    let job_name = format!("{}-{}", app_name, &Uuid::new_v4().to_string()[..8]);
    let latest_dest = format!("{registry}/{app_name}:latest");
    let reference = if let Some(sha) = commit_sha.as_ref() {
        sha
    } else {
        git_branch
    };
    let ref_dest = format!("{registry}/{app_name}:{reference}");
    let git_url = construct_git_url(repo_url, git_branch, commit_sha);

    dbg!(&git_url, reference, &ref_dest);

    let job: Job = serde_json::from_value(json!({
    "apiVersion": "batch/v1",
    "kind": "Job",
    "metadata": {
        "name": job_name,
        "namespace": BUILD_NAMESPACE
    },
    "spec": {
        "ttlSecondsAfterFinished": 120,
        "activeDeadlineSeconds": MAX_BUILD_SECONDS,
        "template": {
            "spec": {
                "restartPolicy": "Never",
                "containers": [{
                    "name": "kaniko",
                    "image": "martizih/kaniko:latest",
                    "args": [
                        format!("--context={}", git_url),
                        format!("--destination={}", ref_dest),
                        format!("--destination={}", latest_dest),
                        "--insecure",
                        "--skip-tls-verify",
                        "--insecure-pull",
                        "--cache=true",
                        format!("--cache-repo={REGISTRY_URL}/cache"),
                        format!("--registry-mirror={REGISTRY_URL}")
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

    let jobs: Api<Job> = Api::namespaced(client.clone(), BUILD_NAMESPACE);
    jobs.create(&Default::default(), &job).await?;

    Ok(job_name)
}

fn construct_git_url(repo_url: &str, git_branch: &str, commit_sha: &Option<String>) -> String {
    let base_url = repo_url.replace("https://", "git://") + &format!("#refs/heads/{git_branch}");

    if let Some(sha) = commit_sha {
        return base_url + "#" + sha;
    }

    base_url
}
