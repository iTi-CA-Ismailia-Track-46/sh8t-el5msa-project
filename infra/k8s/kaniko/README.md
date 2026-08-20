# Kaniko Pipeline Configuration

This directory contains resources to bootstrap namespaces and registry authorization configurations for running **Kaniko** image-building jobs inside the cluster.

## Components & Configuration

*   **`namespaces.yml`**: Provisions two namespaces:
    *   **`apps`**: Where compiled/built user applications are deployed and run.
    *   **`build-pipeline`**: Where Kaniko image build jobs and pipeline orchestration APIs run.
*   **`secret.yml`**: Provisions an `Opaque` secret named `registry-creds` in the `build-pipeline` namespace. It contains an unauthenticated base64-encoded docker configuration file (`config.json`) pointing to the local Zot registry (`zot.registry.svc.cluster.local:5000`).

## Setup

Apply the manifests:

```bash
kubectl apply -f namespaces.yml
kubectl apply -f secret.yml
```

## Usage

Kaniko builds container images from a Dockerfile inside a Kubernetes pod without needing Docker daemon access. It mounts the registry credential secret to authenticate with the internal Zot registry:

```yaml
apiVersion: v1
kind: Pod
metadata:
  name: kaniko-build
  namespace: build-pipeline
spec:
  containers:
  - name: kaniko
    image: gcr.io/kaniko-project/executor:latest
    args:
    - "--context=git://github.com/my-repo/my-app"
    - "--destination=zot.registry.svc.cluster.local:5000/my-app:latest"
    - "--insecure" # Required if internal TLS is self-signed/not globally verified by Kaniko's default trust store
    volumeMounts:
    - name: kaniko-secret
      mountPath: /kaniko/.docker
  volumes:
  - name: kaniko-secret
    secret:
      secretName: registry-creds
      items:
      - key: config.json
        path: config.json
```
Applying a job like this lets Kaniko pull code, build the image, and push it directly to the cluster-local Zot registry.
