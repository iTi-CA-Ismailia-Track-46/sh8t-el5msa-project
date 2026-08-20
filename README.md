# Sh8t El5msa — Cloud-Native Kubernetes Developer Platform (PaaS)

[![Kubernetes](https://img.shields.io/badge/Kubernetes-Gateway%20API-326CE5?logo=kubernetes&logoColor=white)](https://kubernetes.io/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-Java%2025-6DB33F?logo=springboot&logoColor=white)](https://spring.io/)
[![Rust](https://img.shields.io/badge/Rust-Axum%20Engine-DEA584?logo=rust&logoColor=black)](https://www.rust-lang.org/)
[![Go](https://img.shields.io/badge/Go-Auth%20Gateway-00ADD8?logo=go&logoColor=white)](https://go.dev/)
[![Bun & Hono](https://img.shields.io/badge/Bun%20%2F%20Hono-WebSockets%20%26%20Webhooks-FBF0DF?logo=bun&logoColor=black)](https://bun.sh/)
[![SvelteKit](https://img.shields.io/badge/SvelteKit-Tailwind%20%2B%20Shadcn-FF3E00?logo=svelte&logoColor=white)](https://svelte.dev/)

**Sh8t El5msa** is an enterprise-grade, internal developer platform and Kubernetes PaaS. It allows developers to register applications, connect managed databases, trigger automated GitOps build pipelines, stream live container metrics, and attach interactive web shell terminals without writing raw Kubernetes YAML manifests.

---

## System Architecture

```mermaid
graph TD
    User["Developer / Browser"] -->|HTTPS / WSS| Ingress["Envoy Gateway API / NodePort"]
    
    subgraph Frontend & User Control Plane
        Ingress --> FE["SvelteKit 5 Dashboard"]
        FE -->|REST API| CRUD["CRUD Service (Spring Boot 3 / Java 25)"]
        CRUD --> DB[("PostgreSQL StatefulSet")]
        FE -->|WSS /terminal| Terminal["Terminal Service (Bun / Hono / Node-WS)"]
    end

    subgraph Security & External Ingress
        GHWebhooks["GitHub Push Events"] --> Ingress
        Ingress --> GHService["GitHub Service (Bun / Hono)"]
        GHService -->|Verify & Trigger| CRUD
        CRUD -->|Auth Verification| Auth["Auth Service (Go)"]
        Auth -->|Identity Scraper| ITI["apps.iti.gov.eg"]
    end

    subgraph Kubernetes Execution Engine
        CRUD -->|POST /deploy| Momiji["Momiji Engine (Rust / Axum)"]
        Momiji -->|Spawn Kaniko Jobs| BuildNS["Namespace: build-pipeline"]
        BuildNS -->|Push Images| Zot["Zot Container Registry"]
        Momiji -->|Deploy Workloads| AppNS["Namespace: apps (gVisor runsc)"]
        Momiji -->|Upload Static Assets| S3["MinIO Object Storage"]
        Momiji -->|Exec SQL DDL| DBAdmin["DB Admin Pods (Postgres/MySQL)"]
    end

    subgraph Unified Observability Plane
        AppNS & BuildNS -->|Pod Logs & cAdvisor Metrics| Alloy["Grafana Alloy Agent"]
        Alloy -->|"Push Logs (200ms batch)"| Loki[("Grafana Loki")]
        Alloy -->|Push Metrics| VM[("VictoriaMetrics")]
        CRUD -->|Query Logs| Loki
        CRUD -->|Query Metrics| VM
    end
```

---

## Key Platform Features

- **Automated GitOps Pipelines:** GitHub App integration triggers ephemeral Kaniko build jobs upon push, building Dockerfiles or static assets and deploying to Kubernetes automatically.
- **Interactive Web Terminals:** Single-use JWT-authorized WebSocket gateway streaming interactive TTY sessions (`xterm.js`) into live pod containers.
- **Zero-Trust Workload Sandboxing:** User applications run in isolated namespaces using **gVisor (`runsc`)** container virtualization with default-deny network policies and resource limits.
- **Self-Service Managed Databases:** Instant 1-click provisioning of dedicated PostgreSQL and MySQL databases with dynamic credential injection.
- **Modern Ingress & Automated TLS:** Envoy Gateway API with Cert-Manager handles routing, HTTP-to-HTTPS redirection, and retry policies for container cold starts.
- **Unified Observability:** Grafana Alloy collectors aggregate container logs into Loki and metrics (cAdvisor, Envoy Proxy, Node Exporter) into VictoriaMetrics.

---

## Monorepo Structure

```
.
├── services/                 # Application microservices grid
│   ├── auth/                 # Go-based identity and JWT token service
│   ├── crud/                 # Spring Boot 3 central control plane & state manager
│   ├── frontend/             # SvelteKit 5 web dashboard and documentation portal
│   ├── github/               # Bun/Hono GitHub webhook and repository access handler
│   ├── momiji/               # Rust/Axum Kubernetes execution and deployment engine
│   ├── terminal/             # Interactive WebSocket TTY gateway into pods
│   └── deploy.sh             # Microservice rollout and restart script
│
├── infra/                    # Kubernetes manifests and infrastructure automation
│   ├── automation/           # Ansible playbooks and roles for bare-metal/cloud setup
│   └── k8s/                  # Kubernetes component configurations
│       ├── apps/             # Resource quotas, LimitRanges, and NetworkPolicies
│       ├── cert-manager/     # Automated TLS issuers and CA certificates
│       ├── databases/        # PostgreSQL and MySQL admin StatefulSets
│       ├── gateway/          # Envoy Gateway API, HTTPRoutes, and traffic policies
│       ├── gvisor/           # gVisor runtimeClass and installation scripts
│       ├── kaniko/           # Build namespace and registry secret templates
│       ├── o11y-alloy/       # Grafana Alloy log and metric pipeline configuration
│       ├── o11y-loki/        # Loki log aggregation storage
│       ├── o11y-victoriametrics/ # VictoriaMetrics high-performance metric backend
│       ├── reloader/         # Stakater Reloader for automated config rolling restarts
│       ├── rustfs/           # MinIO S3 object storage for static apps
│       ├── sealed-secrets/   # Bitnami SealedSecrets controller
│       └── zot/              # High-performance OCI container registry
│
├── AGENTS.md                 # Agent guidelines and architectural guardrails
├── CONTRIBUTING.md           # Contribution conventions and code standards
└── README.md                 # Root documentation entrypoint
```

---

## Quickstart & Deployment

### 1. Automated Cluster Setup via Ansible
To provision a target node with the full Kubernetes infrastructure and microservices stack:

```bash
cd infra/automation
ansible-playbook -i inventory/hosts.ini sh8t-el5msa.yml --ask-vault-pass
```

### 2. Manual Microservice Deployment
Once the base cluster infrastructure is active, microservices can be compiled, pushed to the registry, and rolled out using:

```bash
cd services
./deploy.sh
```

---

## Documentation Portal

For in-depth guides, API specifications, and architectural deep-dives:

- **Online Docs Portal:** Access `/docs` within the running frontend dashboard.
- **Microservices Specifications:**
  - [Auth Service Specs](services/auth/README.md)
  - [CRUD Control Plane Specs](services/crud/README.md)
  - [Frontend Dashboard Specs](services/frontend/README.md)
  - [GitHub Ingress Specs](services/github/README.md)
  - [Momiji Pipeline Engine Specs](services/momiji/README.md)
  - [Terminal WebSocket Gateway Specs](services/terminal/README.md)
- **Infrastructure Specs:**
  - [Ansible Automation Guide](infra/automation/README.md)
  - [Envoy Gateway Routing](infra/k8s/gateway/README.md)
  - [Observability Pipeline](infra/k8s/observability/README.md)
  - [gVisor Sandbox Security](infra/k8s/gvisor/README.md)
