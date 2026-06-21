# 🐙 GitHub Service (Integration & Webhooks Provider)

This service manages integration between the platform and GitHub Apps. Written in TypeScript and running on the Bun runtime using Hono and `@octokit`, it verifies repository access, fetches listings, generates scoped installation access tokens, and handles push webhooks to trigger automated pipeline runs.

---

## Architecture & Integration Flow

The GitHub service sits between external GitHub App webhook notifications, user-managed repositories, and internal platform services (like the CRUD coordinator and the Rust-based Momiji builder engine).

```mermaid
graph TD
    GH[GitHub Platform] -->|POST /webhook/github| GHS[GitHub Service]
    GHS -->|Trigger Redeploy| CRUD[CRUD Service]
    
    Momiji[Momiji Rust Engine] -->|POST /internal/github/token| GHS
    GHS -->|Auth Token Generation| GH
```

### Automatic Re-deployment Workflow

When code changes are pushed to a monitored repository, GitHub sends a push webhook event to this service, which validates it and notifies the CRUD coordinator.

```mermaid
sequenceDiagram
    participant GH as GitHub Platform
    participant GS as GitHub Service
    participant C as CRUD Service
    participant M as Momiji Engine

    GH->>GS: POST /webhook/github (Webhook Payload)
    GS->>GS: Verify Signature (x-hub-signature-256)
    GS-->>GH: 200 OK (Acknowledge)

    GS->>C: POST /internal/apps/deploy (Repository + Commit Info)
    C->>M: POST /deploy (Trigger build run)
```

---

## Local Development

### Prerequisites

- **Bun** runtime installed locally.
- Active GitHub App configurations and private key files (`.pem`).

### Setup and Running

```bash
# Install package dependencies
bun install

# Run locally in hot reloading development mode
bun run dev

# Run type verification check
bun run typecheck

# Check format standard compliance
bun run lint

# Compile typescript to javascript distribution bundle
bun run build
```

---

## Configuration

Configurations are parsed from environment variables using Zod at startup.

| Environment Variable | Purpose | Default / Example Value |
| -------------------- | ------- | ----------------------- |
| `PORT` | HTTP port the service binds to | `3001` |
| `SERVICE_NAME` | Identifier for the service | `github-apps-webhook` |
| `LOG_FORMAT` | Logging output style (`json` or `pretty`) | `json` in prod, `pretty` in dev |
| `DEPLOY_TARGET_URL` | Upstream endpoint to invoke on push event | `http://localhost:8080/internal/apps/deploy` |
| `GITHUB_WEBHOOK_SECRET` | Secret key used to verify incoming webhook payloads | `(Required)` |
| `GITHUB_APP_ID` | Application identifier for repository access | `(Required)` |
| `GITHUB_PRIVATE_KEY_PATH` | File path containing the App private key PEM | `(Required)` |
| `GITHUB_OWNER` | Target organization/username for issues reporting | `(Required)` |
| `GITHUB_REPO` | Target repository name for issues reporting | `(Required)` |
| `GITHUB_INTERNAL_APP_ID` | Internal GitHub App ID for reporting issues | `(Required)` |
| `GITHUB_INTERNAL_PRIVATE_KEY_PATH` | Path to internal private key PEM | `(Required)` |
| `GITHUB_INTERNAL_WEBHOOK_SECRET` | Webhook secret for internal App integration | `(Required)` |

---

## API Endpoints Documentation

### Public Endpoints

- **`GET /health`**: Liveness probe.
- **`GET /docs`**: Interactive Scalar OpenAPI documentation.
- **`GET /openapi.json`**: OpenAPI JSON specification document.
- **`POST /webhook/github`**: Endpoint to receive incoming GitHub Push events. It parses, verifies headers, and propagates triggers to the CRUD deployment endpoint.

### Internal API Routing

All internal endpoints are prefixed with `/internal`.

- **`POST /internal/github/verify`**: Validates whether the GitHub App has access permissions to a repository.
  - **Body**: `{ "repoUrl": "...", "branch": "..." }`
- **`GET /internal/github/repositories`**: Fetches all repositories that the specified Installation ID is allowed to access.
  - **Query Parameters**: `installationId`
- **`GET /internal/github/user`**: Retrieves owner metadata for an installation.
  - **Query Parameters**: `installationId`
- **`POST /internal/github/token`**: Generates a temporary, scoped repository access token for build executions (e.g. for Kaniko).
  - **Body**: `{ "repoUrl": "..." }`
- **`POST /internal/github/report`**: Reports issues/bugs to the platform repository on GitHub.
  - **Body**: `{ "title": "...", "description": "...", "userId": "...", "appId": 0, "reportCorrelationId": "...", "label": "..." }`
