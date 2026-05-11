# GitHub Apps Webhook Service — Routes Documentation
This service handles GitHub webhooks, verifies repository access using a GitHub App, and triggers deployments to an internal deploy service.

---

# Base Service

- port: 3001

---

## DEPLOY_TARGET_URL (build pipeline)

Sends:
POST request from this service

To:
Deployment service

Payload:
{
  "repoUrl": "<GitHub clone URL>",
  "branch": "<branch name>",
  "commitSha": "<commit hash>"
}

---
# Routes

## GET /health

Returns:
{
  "status": "ok",
  "service": "github-apps-webhook"
}

---

## POST /webhook/github

Receives:
GitHub webhook payload (push event)

Headers:
- x-hub-signature-256
- x-github-delivery

Body:
{
  "ref": "refs/heads/<branch>",
  "after": "<commit_sha>",
  "repository": {
    "clone_url": "<repo_url>"
  },
  "installation": {
    "id": <installation_id>
  }
}

Returns:
{
  "success": true,
  "message": "Webhook received and processed"
}

OR (error)

401:
{
  "error": "Webhook verification failed"
}

---

## POST /internal/github/verify

Receives:
{
  "repoUrl": "<github_repo_url>",
  "branch": "<branch>"
}

Returns (success):
{
  "commitSha": "<latest_commit_sha>",
  "success": true
}

Returns (errors):

400:
{
  "error": "repoUrl is required"
}

400:
{
  "error": "Invalid GitHub repository URL",
  "success": false
}

403:
{
  "error": "No GitHub App installation found with access to this repository",
  "success": false
}

500:
{
  "error": "Failed to verify repository access",
  "success": false
}