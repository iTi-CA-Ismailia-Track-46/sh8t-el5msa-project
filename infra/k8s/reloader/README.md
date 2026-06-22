# Reloader

This directory configures and deploys **Stakater Reloader**, a controller that monitors changes to Kubernetes `ConfigMaps` and `Secrets` and triggers rolling upgrades on associated (Deployments, StatefulSets, DaemonSets) to apply configuration changes live.

## Components & Configuration

*   **`setup.sh`**: Adds the Stakater Helm repository and installs Reloader in the `kube-system` namespace.
*   **`chart.yml`**: Contains metadata about the Reloader Helm chart release (`v2.2.12`).
*   **`helm.yml`**: Custom values file specifying resource requests and limits (Limits: 100m CPU, 100Mi Memory) for the Reloader container.
    *(Note: `setup.sh` refers to `config.yml`, which represents the configuration defined in `helm.yml`.)*

## Setup

Deploy Reloader using the setup script:

```bash
# Ensure helm.yml is specified as the values file in setup.sh if needed, then run:
./setup.sh
```

## Usage

To enable Reloader to automatically reload application pods when configuration changes, add annotations to any deployment manifests:

### Automatic Reload (All ConfigMaps/Secrets)
Add the `reloader.stakater.com/auto: "true"` annotation to any Deployment, StatefulSet, or DaemonSet. This automatically triggers a roll-out if any referenced ConfigMap or Secret changes:

```yaml
apiVersion: apps/v1
kind: Deployment
metadata:
  name: my-service
  annotations:
    reloader.stakater.com/auto: "true"
spec:
  template:
    # ...
```
