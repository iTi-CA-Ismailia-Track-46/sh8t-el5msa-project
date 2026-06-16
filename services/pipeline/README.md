# 🍁 Momiji ー 紅葉 (Pipeline & Deployment Service)

<img align="right" width="200" src="https://static.wikia.nocookie.net/topstrongest/images/5/53/Satomura_momiji_2064.jpg/revision/latest?cb=20160819113115" alt="wife">
    
<!--<p align="center">
  <img src="./path/to/your/1920x1080-momiji.png" width="800" alt="Momiji Banner">
</p>-->

---

Momiji is the core execution engine of the platform. Written in Rust, it acts as the heavy lifter responsible for taking deployment requests, building application images from source, provisioning databases, and managing Kubernetes resources. It operates downstream from the CRUD API, executing the requested state changes within the cluster.

<br clear="all" />

## Architecture Overview

Momiji sits at the center of the platform's infrastructure deployment cycle. It does not store state; rather, it receives intent from the CRUD API and reconciles that intent against the Kubernetes cluster and internal infrastructure.

```mermaid
graph TD
    %% External/Upstream
    CRUD[CRUD API] -->|POST /deploy| Momiji
    CRUD -->|POST /databases| Momiji

    %% Momiji Core
    subgraph Momiji Service
        API[Axum HTTP API]
        Engine[Execution Engine]
        Deployer[K8s Deployer]
        DBExec[Database Execer]

        API --> Engine
        Engine --> Deployer
        Engine --> DBExec
    end

    %% Downstream Dependencies
    Momiji -->|Status Updates| CRUD
    Momiji -->|Fetch Tokens| GHProxy[GitHub API Proxy]
    Deployer -->|Create/Watch Resources| K8sAPI[Kubernetes API]
    Deployer -->|Check/Delete Images| Registry[Internal Docker Registry]
    Deployer -->|Upload Static Assets| MinIO[MinIO / S3]
    DBExec -->|Exec SQL| AdminPods[DB Admin Pods]

    %% K8s Resources Managed
    subgraph Managed Resources
        K8sAPI -.-> Jobs[Kaniko/Node Jobs]
        K8sAPI -.-> Deployments
        K8sAPI -.-> Services
        K8sAPI -.-> HTTPRoutes
        K8sAPI -.-> ElastiServices
    end

```

## The Deployment Lifecycle

Because Momiji operations can take several minutes (e.g., building a Docker image), processes are handled asynchronously. The service immediately acknowledges the request and spawns a background Tokio task to handle the orchestration.

```mermaid
sequenceDiagram
    participant C as CRUD API
    participant M as Momiji
    participant G as GitHub Proxy
    participant K as Kubernetes API

    C->>M: POST /deploy (App Config)
    M-->>C: 200 OK (Returns Job Name, Status: Building)

    Note over M: Background Task Spawns
    M->>G: Fetch GitHub Access Token
    G-->>M: Token Returned

    M->>K: Create Kaniko Build Job
    loop Watcher
        M->>K: Check Job Status
        K-->>M: Still Running...
    end
    K-->>M: Job Completed (Success)

    M->>C: PUT /status (Status: Deploying)

    M->>K: Patch Deployment, Service, HTTPRoute
    loop Watcher
        M->>K: Check Deployment Rollout
        K-->>M: Scaling Replicas...
    end
    K-->>M: Rollout Complete

    M->>C: PUT /status (Status: Running, URL attached)

```

---

## Observability & Tracing

Momiji is built to be easily debuggable within a distributed environment.

- **Correlation IDs:** Every incoming request to Momiji is expected to have an `x-correlation-id` header (injected by the upstream CRUD API or gateway). If one is not provided, Momiji generates a UUID.
- **Log Propagation:** This ID is attached to the request lifecycle and passed into the background execution threads. All `tracing` logs emitted during a build/deployment contain this `correlationId`.
- **Searching Logs:** To trace a failed deployment, search your log aggregator (e.g., Loki/Elasticsearch) for the `correlationId`. This will pull up the exact API request, the Kaniko job creation, the Kubernetes watcher logs, and the final webhook response to the CRUD API.

---

## Local Development

### Prerequisites

- Rust toolchain (stable)
- Access to a configured Kubernetes cluster (`~/.kube/config`)
- Access to internal platform services (CRUD API, Docker Registry, MinIO)

### Building and Running

```bash
# Compile and run locally
cargo run

# Build for release
cargo build --release

```

---

## Configuration

Momiji relies on environment variables loaded at startup. In the cluster, these are typically provided via a ConfigMap or Secret.

| Environment Variable            | Purpose                                      | Example Value                             |
| ------------------------------- | -------------------------------------------- | ----------------------------------------- |
| `APP_PORT`                      | Port the Axum server listens on              | `8080`                                    |
| `LOG_FORMAT`                    | Logging output format (`json` or `pretty`)   | `json`                                    |
| `REGISTRY_URL`                  | Internal container registry host             | `registry.default.svc.cluster.local:5000` |
| `REGISTRY_CA_PATH`              | Path to custom CA cert for the registry      | `/var/run/secrets/registry/ca.crt`        |
| `BUILD_NAMESPACE`               | K8s namespace where build jobs are spawned   | `platform-builds`                         |
| `MAX_BUILD_SECONDS`             | Timeout for build jobs before termination    | `1800`                                    |
| `APPS_NAMESPACE`                | Target K8s namespace for deployed user apps  | `user-workloads`                          |
| `UPDATE_DEPLOYMENT_URL`         | CRUD API webhook for status updates          | `http://crud-api:8080/internal/status`    |
| `GITHUB_TOKEN_URL`              | Internal service URL to fetch GitHub tokens  | `http://github-proxy:8080/token`          |
| `BASE_DOMAIN_NAME`              | Base domain for generated HTTPRoutes         | `apps.myplatform.com`                     |
| `MINIO_SERVER_URL`              | S3 backend for static apps                   | `http://minio:9000`                       |
| `MINIO_ACCESS_KEY`              | MinIO Access Key                             | `admin`                                   |
| `MINIO_SECRET_KEY`              | MinIO Secret Key                             | `supersecret`                             |
| `DEPLOYMENT_WAIT_TIMEOUT`       | Seconds to wait for a K8s Deployment rollout | `300`                                     |
| `ELASTISERVICE_PROM_URL`        | Prometheus URL for auto-scaling metrics      | `http://prometheus:9090`                  |
| `ELASTISERVICE_COOLDOWN_PERIOD` | Cooldown period for custom auto-scaler       | `300`                                     |
| `DB_DEPLOY_NAMESPACE`           | K8s namespace where DB Admin pods live       | `platform-databases`                      |
| `DB_POSTGRES_POD_NAME`          | Name of the Postgres Admin Pod for `exec`    | `postgres-admin-0`                        |
| `DB_POSTGRES_SECRET_NAME`       | Secret containing PG root credentials        | `postgres-root-secret`                    |
| `DB_MYSQL_POD_NAME`             | Name of the MySQL Admin Pod for `exec`       | `mysql-admin-0`                           |
| `DB_MYSQL_SECRET_NAME`          | Secret containing MySQL root credentials     | `mysql-root-secret`                       |

---

## Kubernetes RBAC Requirements

Because Momiji is highly privileged and manages infrastructure dynamically, it requires specific RBAC permissions bound to its ServiceAccount.

To function correctly, Momiji must be granted the following cluster permissions:

- **Apps & Deployments:**
- `apps/v1`: `Deployments` (get, list, watch, create, update, patch, delete)

- **Jobs & Batch Execution:**
- `batch/v1`: `Jobs` (get, list, watch, create, delete)

- **Core Networking & Secrets:**
- `core/v1`: `Services` (get, list, watch, create, patch, delete)
- `core/v1`: `Secrets` (get, list) - _Required to read DB credentials._

- **Database Pod Execution:**
- `core/v1`: `Pods` (get, list)
- `core/v1`: `Pods/exec` (create) - _Required to run `psql` and `mysql` commands directly inside the admin pods._

- **Gateway & Routing:**
- `gateway.networking.k8s.io/v1`: `HTTPRoutes` (get, list, watch, create, patch, delete)

- **Custom Resources:**
- `elasti.truefoundry.com/v1alpha1`: `ElastiServices` (get, list, watch, create, patch, delete)

---

## API Documentation

The API is fully documented using a code-first OpenAPI 3.0 approach via `utoipa`. When running the service, explore the interactive documentation:

- **Scalar UI**: `http://localhost:<APP_PORT>/docs`
- **OpenAPI JSON**: `http://localhost:<APP_PORT>/api-docs`
