# Sealed Secrets

This directory configures and deploys **Bitnami Sealed Secrets**. It allows encrypting Kubernetes Secrets into a custom resource (`SealedSecret`), which is safe to commit to version control (like GitHub) since only the controller in the cluster holds the decryption keys.

## Components & Configuration

*   **`setup.sh`**: Performs the complete installation process:
    1.  Applies `certificate.yml` to provision the custom decryption key.
    2.  Installs the Sealed Secrets Helm chart in the `kube-system` namespace.
    3.  Fetches, downloads, and installs the matching `kubeseal` CLI tool version on the host node.
*   **`certificate.yml`**: Defines a cert-manager `Certificate` resource (`sh8t-el5msa-project-sealed-secrets-key`) used as the active encryption root CA for the Sealed Secrets controller.
*   **`chart.yml`**: Metadata for the Sealed Secrets Helm release (`v2.18.6`).
*   **`helm.yml`**: Helm values overrides (empty by default).

## Setup

Run the setup script to install the cluster controller and the `kubeseal` CLI:

```bash
./setup.sh
```

## Usage

### 1. Create a local Secret (do not commit to Git)
Write credentials to a standard Kubernetes Secret file:

```yaml
# secret.yaml
apiVersion: v1
kind: Secret
metadata:
  name: db-credentials
  namespace: default
type: Opaque
stringData:
  password: "super-secret-password"
```

### 2. Seal the Secret
Encrypt the Secret locally using the `kubeseal` command-line utility. The resulting `SealedSecret` manifest is fully encrypted and safe to upload to public repositories:

```bash
kubeseal --format yaml < secret.yaml > sealed-secret.yaml
```

### 3. Deploy to the Cluster
Apply the `SealedSecret` to the cluster. The Sealed Secrets controller will automatically decrypt it and output a standard Kubernetes `Secret` in the matching namespace:

```bash
kubectl apply -f sealed-secret.yaml
```

### 4. Verification
Ensure that the decrypted `Secret` was created:

```bash
kubectl get secret db-credentials -o yaml
```
