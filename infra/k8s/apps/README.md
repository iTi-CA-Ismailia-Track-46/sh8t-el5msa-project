# Apps Namespace Policy Configs

This directory configures resource management constraints and security boundaries for workloads running within the `apps` namespace (typically where user/student applications are deployed).

## Components & Configuration

*   **`limit-apps-resources.yml`**: Defines resource governance using two primary tools:
    *   **`LimitRange` (`student-apps-limits`)**: Specifies container-level defaults and ceilings. If a pod deployment does not specify its resources, it defaults to `50m` CPU / `128Mi` RAM / `125Mi` storage request, and limits are capped at `150m` CPU / `256Mi` RAM / `250Mi` storage.
    *   **`ResourceQuota` (`apps-global-quota`)**: Imposes namespace-wide caps including limits of `1.5` total CPUs, `6Gi` memory, `10Gi` ephemeral storage, and a maximum of `24` services and `24` deployments.
*   **`network-policy.yml`**: Implements network isolation using a **`NetworkPolicy` (`isolate-user-apps`)**:
    *   **Ingress Rules**: Isolates the namespace from random cluster ingress. Only incoming traffic from `elasti` (Kube-Elasti controllers), `envoy-gateway-system` (Ingress Gateway), and other pods in the same `apps` namespace is allowed.
    *   **Egress Rules**: Restricts outbound connections to the `envoy-gateway-system` namespace, the `databases` namespace (for database access), within the `apps` namespace, DNS queries (UDP/53), and the public internet (specifically blocks private subnet blocks: `10.0.0.0/8`, `172.16.0.0/12`, and `192.168.0.0/16`).

## Setup

Deploy these resource and network policies directly to the `apps` namespace:

```bash
kubectl apply -f limit-apps-resources.yml
kubectl apply -f network-policy.yml
```

## Usage

These configurations automatically apply to all pods created in the `apps` namespace. To test and verify:
1.  **Resource Limits**: Deploy a pod without requests/limits defined in `apps` and verify defaults are injected:
    ```bash
    kubectl get pod <pod-name> -n apps -o yaml
    ```
2.  **Network Policy**: Verify that a pod in `apps` cannot reach internal resources outside the permitted namespaces (e.g. `kube-system`), but can perform DNS queries and reach the database namespace or external internet.
