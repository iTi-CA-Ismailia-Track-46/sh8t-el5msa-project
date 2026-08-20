# Headlamp Dashboard

This directory configures and deploys **Headlamp**, an extensible, modern web UI and dashboard for visualizing Kubernetes cluster.

## Components & Configuration

*   **`deploy.sh`**: Registers the Headlamp Helm repository and installs/upgrades Headlamp in the `observability` namespace.
*   **`chart.yml`**: Contains metadata for the Headlamp Helm release (`v0.42.0`).
*   **`helm.yml`**: Custom values configuration for the Helm release. It configures the dashboard plugins (`defaultInCluster: true`) and exposes Headlamp via a ClusterIP service on port 80.
*   **`httproute.yml`**: Configures an `HTTPRoute` mapped to host `headlamp.internal.sh8t-el5msa.opik.net` targeting the Headlamp service, routing external traffic via `apps-gateway`.
*   **`permissions.yml`**: Sets up a ServiceAccount (`headlamp-admin`), binds it to the cluster role `view` (read-only rights), and provisions a long-lived service account token Secret (`headlamp-admin-token`).

## Setup

1.  Deploy Headlamp to the cluster:
    ```bash
    ./deploy.sh
    ```
2.  Apply the HTTPRoute and authentication permission configurations:
    ```bash
    kubectl apply -f httproute.yml
    kubectl apply -f permissions.yml
    ```

## Usage

1.  **Access the Dashboard**: Open any browser and navigate to:
    ```
    http://headlamp.internal.sh8t-el5msa.opik.net
    ```
2.  **Retrieve Login Token**: Headlamp requires a token to authenticate. Fetch the decoded token for the `headlamp-admin` service account:
    ```bash
    kubectl get secret headlamp-admin-token -n observability -o jsonpath='{.data.token}' | base64 --decode
    ```
    Paste this token into the login screen to access the dashboard with viewer permissions. If it doesn't work, generate a toke using `kubectl create token`.
