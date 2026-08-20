# Kube-Elasti (Dynamic Workload Autoscaler)

This directory configures and deploys **Kube-Elasti**, an open-source Kubernetes autoscaling controller developed by TrueFoundry. It manages `ElastiService` Custom Resource Definitions (CRDs) to enable Prometheus-driven autoscaling, scale-up on incoming HTTP traffic, and automated scale-to-zero for idle user workloads.

---

## 1. Architecture & Functionality

Kube-Elasti operates as a cluster-wide controller in the `elasti` namespace:

```mermaid
graph TD
    UserReq[Incoming HTTP Request] --> Ingress[Envoy Gateway]
    Ingress -->|Emits Active Request Metric| VM[(VictoriaMetrics / Prometheus)]

    subgraph Autoscaling Loop
        ElastiCtrl[Kube-Elasti Controller (elasti namespace)] -->|Polls Metric Trigger| VM
        ElastiCtrl -->|Replicas 0 ➔ 1 on Request| UserApp[App Deployment (apps namespace)]
        ElastiCtrl -->|Scale-to-Zero after 300s Idle| UserApp
    end
```

---

## 2. Components & Files

- **`chart.yml`**: Helm chart metadata referencing `oci://tfy.jfrog.io/tfy-helm/elasti` (v0.1.25) in namespace `elasti`.
- **`helm.yml`**: Helm values configuring proxy environment variables (`elastiResolver.proxy.env.headerForHost: "Host"`).
- **`setup.sh`**: Shell script to install or upgrade the Kube-Elasti Helm chart with custom proxy headers.

---

## 3. Installation

Run the setup script to install the Helm chart into the `elasti` namespace:

```bash
cd infra/k8s/kube-elasti
./setup.sh
```

Verify controller deployment:

```bash
kubectl get pods -n elasti
kubectl get crd elastiservices.elasti.truefoundry.com
```

---

## 4. Integration with Platform Deployer (Momiji)

When an application is deployed, Momiji's Rust engine automatically generates and applies an `ElastiService` manifest in the `apps` namespace:

```yaml
apiVersion: elasti.truefoundry.com/v1alpha1
kind: ElastiService
metadata:
  name: my-app-elasti
  namespace: apps
spec:
  service: my-app
  minTargetReplicas: 1
  cooldownPeriod: 300
  scaleTargetRef:
    apiVersion: apps/v1
    kind: Deployment
    name: my-app
  triggers:
    - type: prometheus
      metadata:
        serverAddress: http://victoriametrics.observability.svc.cluster.local:8428
        query: sum(envoy_cluster_upstream_rq_active{envoy_cluster_name="httproute/apps/my-app/rule/0"})
        threshold: "1"
        uptimeFilter: 'job="integrations/self"'
```

### Key Parameters:

- **`serverAddress`**: Points to the cluster-internal VictoriaMetrics Prometheus endpoint (`:8428`).
- **`query`**: Queries active Envoy Gateway HTTPRoute connection streams for the application.
- **`cooldownPeriod`**: Cooldown window in seconds (default: `300` / 5 minutes) before scaling idle pods down to zero.
- **`threshold`**: Minimum active connections triggering a scale-up event.
