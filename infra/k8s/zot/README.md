# Zot Registry

This directory configures and deploys **Zot**, a production-grade OCI-compliant image registry designed for containerized environments. It includes container image garbage collection, search APIs, a built-in Web UI, and a sync extension configured to act as an on-demand caching proxy for Docker Hub.

## Components & Configuration

*   **`setup.sh`**: Orchestrates the registry setup:
    1.  Creates the `registry` namespace.
    2.  Applies the Rancher `local-path-provisioner` storage class configuration via Kustomize.
    3.  Installs the Zot Helm chart using configurations from `helm.yml`.
*   **`kustomization.yml`**: Imports Rancher's `local-path-storage` and patches its StorageClass `reclaimPolicy` to `Retain` to prevent data loss.
*   **`chart.yml`**: Contains metadata about the Zot Helm release (`v0.1.117`).
*   **`helm.yml`**: Deploys Zot with the following properties:
    *   **Persistent Storage**: A 20Gi PVC (`zot-pvc`) using the `local-path` storage class.
    *   **Garbage Collection**: Enabled daily, keeping only the 3 most recently pushed tags within a 7-day window.
    *   **Networking**: Exposed as a ClusterIP service with a static cluster IP `10.96.163.253` on port 5000.
    *   **TLS**: Secured via certificate files mounted from the `zot-tls-secret`.
    *   **Sync Proxy**: Configured to proxy and cache Docker Hub (`https://registry-1.docker.io`) on-demand.
    *   **Extensions**: Enables search APIs and the built-in HTML Web UI dashboard.

## Setup

Deploys Zot and registers storage configurations:

```bash
./setup.sh
```

## Usage

### 1. Push and Pull Images Internally
Push and pull container images from within the cluster using Zot's static IP address (port `5000` via `HTTPS`):

```bash
# Tag an image for the internal registry
podman tag my-service:v1 zot.registry.svc.cluster.local:5000/my-service:v1

# Push the image to Zot
podman push zot.registry.svc.cluster.local:5000/my-service:v1
```

### 2. Access the Docker Hub Pull-Through Cache
Zot serves as an on-demand proxy cache for Docker Hub. When pulling library images through Zot, it caches them locally:

```bash
# Pulls alpine from Docker Hub, caching it on Zot for subsequent pulls
docker pull zot.registry.svc.cluster.local:5000/library/alpine:latest
```

### 3. Web UI
If ingress/port-forwarding is established to port `5000`, open any web browser to view the registry contents:
```
https://sh8t-el5msa.opik.net:5000/
```
