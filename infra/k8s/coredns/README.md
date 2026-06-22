# CoreDNS Customization

This directory contains utility scripts to customize internal Kubernetes name resolution (**CoreDNS**). Specifically, it injects DNS rewrite rules to map wildcard application domains directly to the API Gateway.

## Components & Configuration

*   **`deploy.sh`**: Fetches the active CoreDNS configuration, dynamically inserts a rewrite rule for the application's domain name, updates the config, and restarts the CoreDNS deployment.

## How It Works

Local developments usually require complex external DNS configuration to route domains like `*.sh8t-el5msa.opik.net` to the cluster ingress. The script solves this internally:
1.  It retrieves the `coredns` ConfigMap from the `kube-system` namespace.
2.  It appends a rewrite rule matching the domain pattern:
    `rewrite name regex (.*)\.sh8t-el5msa\.opik\.net envoy-envoy-gateway-system-apps-gateway-e3229a93.envoy-gateway-system.svc.cluster.local answer auto`
3.  Any query inside the cluster for `[anything].sh8t-el5msa.opik.net` is automatically answered with the cluster-internal IP of the Envoy Gateway service.
4.  The script triggers a rolling restart (`kubectl rollout restart deployment coredns`) to apply the configuration.

## Setup & Execution

Run the customization script:

```bash
./deploy.sh
```
