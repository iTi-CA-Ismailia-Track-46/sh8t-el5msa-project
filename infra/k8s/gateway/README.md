# Envoy Gateway

This directory configures and deploys **Envoy Gateway**, an open-source API Gateway for Kubernetes that implements the **Kubernetes Gateway API**. It manages ingress traffic for the cluster, handles HTTP-to-HTTPS redirects, and defines backend traffic retry policies to support cold starts.

## Components & Configuration

*   **`setup.sh`**: Installs Envoy Gateway via Helm and applies all Kubernetes manifests in the correct order.
*   **`chart.yml`**: Contains metadata about the Envoy Gateway Helm chart (`v1.8.1`).
*   **`envoy-proxy.yml`**: Configures the `EnvoyProxy` controller to expose HTTP and HTTPS services via NodePort (ports `30080` and `30443` respectively) using a strategic merge patch.
*   **`gw-class.yml`**: Defines a `GatewayClass` (`envoy`) referencing the custom NodePort EnvoyProxy configurations.
*   **`gateway.yml`**: Sets up the `Gateway` resource (`apps-gateway`) in the `envoy-gateway-system` namespace. It listens on port 80 (HTTP) and port 443 (HTTPS with TLS termination using certificate `app-wildcard-tls`) for hostname `*.sh8t-el5msa.opik.net`.
*   **`http-to-https.yml`**: An `HTTPRoute` that redirects all insecure HTTP traffic on `*.sh8t-el5msa.opik.net` to HTTPS (301 redirect).
*   **`traffic-policy.yml`**: A `BackendTrafficPolicy` that applies retry logic (5 retries with exponential backoff up to 2 seconds) on connection failures and stream refusals to handle application cold-start gaps gracefully.

## Setup

Run the setup script to install Envoy Gateway and apply the resource configuration:

```bash
./setup.sh
```

## Usage

To route traffic to applications using Envoy Gateway, create an `HTTPRoute` manifest pointing to the gateway:

```yaml
apiVersion: gateway.networking.k8s.io/v1
kind: HTTPRoute
metadata:
  name: my-app-route
  namespace: my-namespace
spec:
  parentRefs:
    - name: apps-gateway
      namespace: envoy-gateway-system
  hostnames:
    - "my-app.sh8t-el5msa.opik.net"
  rules:
    - matches:
        - path:
            type: PathPrefix
            value: /
      backendRefs:
        - name: my-app-service
          port: 80
```
Applying this route allows the Envoy Gateway to route incoming request domains matching the hostname to designated service.
