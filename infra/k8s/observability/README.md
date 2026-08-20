# Phase 1: Loki + Alloy Log Collection

This phase deploys the log collection layer of your observability stack.

## Architecture

```
┌────────────────────────────────────────────────────────────────────────────┐
│                  Your Applications                                         │
│  (apps/, build-pipeline/, observability/, sh8t-el5msa/, storage/, registry)│
└────────────────────┬───────────────────────────────────────────────────────┘
                     │ stdout/stderr logs
                     ↓
         ┌───────────────────────────┐
         │  Container Runtime (CRI)  │
         │  writes to /var/log/pods/ │
         └───────────┬───────────────┘
                     │
                     ↓
         ┌───────────────────────────┐
         │   Alloy DaemonSet         │
         │  • Tails log files        │
         │  • Extracts K8s labels    │
         │  • Parses log formats     │
         └───────────┬───────────────┘
                     │
                     ↓
         ┌───────────────────────────┐
         │        Loki               │
         │  • Indexes by labels      │
         │  • Stores in RustFS (S3)  │
         └───────────────────────────┘
```

## Prerequisites

1. **Running Kubernetes Cluster** (single-node)
2. **RustFS Deployed** in `storage` namespace with service name `rustfs-svc`
3. **RustFS S3 Credentials** (access key + secret key)
4. **Storage Class** available for persistent volumes
5. **kubectl** configured and connected to your cluster

## Quick Start

### 1. Prepare RustFS

Create loki-chunks bucket:

## Verification

### Check Pod Status

```bash
kubectl get pods -n observability

# Expected output:
# NAME      READY   STATUS    RESTARTS   AGE
# loki-0    1/1     Running   0          2m
# alloy-xxx 1/1     Running   0          1m
```

### Check Loki API

```bash
kubectl port-forward -n observability svc/loki 3100:3100
```

Then visit:
- `http://localhost:3100/ready` - Should return "ready"
- `http://localhost:3100/loki/api/v1/labels` - Should show collected labels

### Check Alloy Logs

```bash
kubectl logs -n observability -l app=alloy

# Should see:
# - Kubernetes service discovery messages
# - Pod target discoveries
# - Log lines being processed
```

### Query Logs

Port forward to Loki and query via curl:

```bash
kubectl port-forward -n observability svc/loki 3100:3100

# List all namespaces with logs
curl -G 'http://localhost:3100/loki/api/v1/label/namespace/values'

# Query logs from a specific namespace
curl -G 'http://localhost:3100/loki/api/v1/query' \
  --data-urlencode 'query={namespace="apps"}'

# Query logs from a specific deployment
curl -G 'http://localhost:3100/loki/api/v1/query' \
  --data-urlencode 'query={deployment="crud-api"}'

# Query with time range (last 5 minutes)
curl -G 'http://localhost:3100/loki/api/v1/query_range' \
  --data-urlencode 'query={namespace="build-pipeline"}' \
  --data-urlencode 'start='"$(date -u -d '5 minutes ago' +%s)000000000" \
  --data-urlencode 'end='"$(date -u +%s)000000000"
```

## Components Explained

### Loki (Log Storage)

- **Image:** `grafana/loki:2.9.4`
- **Storage:** RustFS S3-compatible backend for chunks + local PV for index
- **Retention:** 3 days
- **Endpoints:**
  - HTTP: `http://loki.observability.svc.cluster.local:3100`
  - Push: `/loki/api/v1/push`
  - Query: `/loki/api/v1/query`

### Alloy (Log Collector)

- **Image:** `grafana/alloy:v1.0.0`
- **Mode:** DaemonSet (runs on single node)
- **Discovery:** Kubernetes API service discovery
- **Monitored Namespaces:** sh8t-el5msa, storage, registry, apps, build-pipeline, observability
- **Log Parsing:**
  - CRI format extraction
  - JSON structured log parsing
  - Log level detection (TRACE, DEBUG, INFO, WARN, ERROR, FATAL)

### Label Schema

Every log line is tagged with:

| Label | Example | Source |
|-------|---------|--------|
| `cluster` | `paas-cluster` | Static config |
| `namespace` | `apps` | Pod metadata |
| `pod` | `crud-api-7d4f8b9c-xyz` | Pod name |
| `deployment` | `crud-api` | Controller name (extracted from ReplicaSet/StatefulSet/DaemonSet) |
| `container` | `crud-api` | Container name |
| `service` | `crud-api-svc` | Pod label `app` |
| `node` | `node-1` | Node name |
| `level` | `ERROR` | Extracted from log content |

## Troubleshooting

### Loki Pod Not Starting

```bash
# Check logs
kubectl logs -n observability loki-0

# Common issues:
# 1. RustFS connection failure
#    - Verify RustFS is running: kubectl get svc -n storage
#    - Check credentials in secret: kubectl get secret loki-rustfs-credentials -n observability -o yaml
#    - Test connectivity: kubectl run -it --rm debug --image=curlimages/curl --restart=Never -- \
#        curl http://rustfs-service.storage.svc.cluster.local:9000

# 2. Storage class not found
#    - List available: kubectl get storageclass
#    - Update 03-loki-statefulset.yaml with correct storage class

# 3. PVC not binding
#    - Check PVC: kubectl get pvc -n observability
#    - Describe: kubectl describe pvc storage-loki-0 -n observability
```

### Alloy Not Collecting Logs

```bash
# Check Alloy logs
kubectl logs -n observability -l app=alloy

# Common issues:
# 1. No targets discovered
#    - Check RBAC: kubectl auth can-i list pods --as=system:serviceaccount:observability:alloy
#    - Verify namespaces exist: kubectl get namespaces

# 2. Permission denied reading log files
#    - Alloy runs as root (required for /var/log/pods/ access)
#    - Check hostPath mounts in DaemonSet

# 3. Cannot connect to Loki
#    - Test from Alloy pod:
#      kubectl exec -n observability -it <alloy-pod> -- \
#        wget -O- http://loki.observability.svc.cluster.local:3100/ready
```

### No Logs in Loki

```bash
# 1. Check if pods are generating logs
kubectl logs -n apps <your-app-pod> | head

# 2. Check Alloy is discovering targets
kubectl logs -n observability -l app=alloy | grep "discovery"

# 3. Check Alloy is sending to Loki
kubectl logs -n observability -l app=alloy | grep "loki"

# 4. Query Loki for any data
curl -G 'http://localhost:3100/loki/api/v1/label/namespace/values'

# 5. Check Loki ingestion stats
curl 'http://localhost:3100/metrics' | grep loki_ingester
```

### RustFS Connection Issues

```bash
# Test S3 connectivity from Loki pod
kubectl exec -n observability loki-0 -- sh -c '
  export AWS_ACCESS_KEY_ID=your-access-key
  export AWS_SECRET_ACCESS_KEY=your-secret-key
  wget -O- http://rustfs-service.storage.svc.cluster.local:9000
'

# Check if bucket exists
# (Use RustFS admin interface or CLI)
```

# Prometheus + Metrics Collection

deploy the metrics collection layer on top of Loki + Alloy.

## Architecture

```
┌─────────────────────────────────────────────────────────┐
│                  Your Applications                       │
│  (apps/, pipeline/, auth/, frontend/, storage/, registry)│
└────────────────────┬────────────────────────────────────┘
                     │
                     ↓
         ┌───────────────────────────┐
         │    Kubelet (cAdvisor)     │
         │  Container resource usage │
         └───────────┬───────────────┘
                     │
         ┌───────────┴───────────────┐
         │                           │
         ↓                           ↓
┌────────────────┐         ┌────────────────────┐
│ Alloy DaemonSet│         │ kube-state-metrics │
│ • Scrapes      │         │ • K8s object state │
│   cAdvisor     │         │ • Pod/Deploy info  │
│ • Scrapes pods │         └─────────┬──────────┘
│   with annot.  │                   │
└────────┬───────┘                   │
         │                           │
         └───────────┬───────────────┘
                     │
                     ↓
         ┌───────────────────────────┐
         │       Prometheus          │
         │  • TSDB storage           │
         │  • PromQL queries         │
         │  • Recording rules        │
         └───────────────────────────┘
```

## Components

### 1. Prometheus (Metrics Storage)
- **Image:** `prom/prometheus:v2.48.1`
- **Storage:** Local persistent volume (10Gi by default)
- **Retention:** 3 days or 2GB (whichever comes first)
- **Endpoint:** `http://prometheus.observability.svc.cluster.local:9090`

**What it does:**
- Time-series database for metrics
- Scrapes metrics from various sources
- Evaluates recording rules for query optimization
- Provides PromQL query interface

### 2. kube-state-metrics (Kubernetes State)
- **Image:** `registry.k8s.io/kube-state-metrics/kube-state-metrics:v2.10.1`
- **Role:** Exposes Kubernetes object metadata as Prometheus metrics

**Metrics exposed:**
- Pod status and phase
- Deployment replica counts
- Node status
- PersistentVolume status
- Resource requests and limits

### 3. Alloy (Updated - Logs + Metrics)
- **Now collects:** Container logs + metrics 
- **Scrapes:**
  - Kubelet cAdvisor endpoint (container resource usage)
  - Pods with `prometheus.io/scrape=true` annotation
- **Forwards to:** Prometheus via remote_write API

### Access Prometheus UI

```bash
kubectl port-forward -n observability svc/prometheus 9090:9090
```

Visit: http://localhost:9090

## Verification

### Check Pod Status

```bash
kubectl get pods -n observability

# Expected output:
# NAME                                  READY   STATUS    RESTARTS   AGE
# prometheus-0                          1/1     Running   0          2m
# kube-state-metrics-xxxxxxxxxx-xxxxx   1/1     Running   0          3m
# loki-0                                1/1     Running   0          10m
# alloy-xxxxx                           1/1     Running   0          2m
```

### Check Prometheus Targets

```bash
kubectl port-forward -n observability svc/prometheus 9090:9090
```

Visit: http://localhost:9090/targets

You should see:
- `kubernetes-cadvisor` - UP (container metrics)
- `kube-state-metrics` - UP (K8s state)
- `prometheus` - UP (self-monitoring)
- `alloy` - UP (Alloy metrics)

### Query Metrics

Via port-forward or curl:

```bash
# Check if metrics are being collected
curl 'http://localhost:9090/api/v1/query?query=up'

# CPU usage by deployment
curl -G 'http://localhost:9090/api/v1/query' \
  --data-urlencode 'query=sum by (deployment, namespace) (rate(container_cpu_usage_seconds_total{container!=""}[5m]))'

# Memory usage by deployment
curl -G 'http://localhost:9090/api/v1/query' \
  --data-urlencode 'query=sum by (deployment, namespace) (container_memory_working_set_bytes{container!=""})'

# Pod count by namespace
curl -G 'http://localhost:9090/api/v1/query' \
  --data-urlencode 'query=count by (namespace) (kube_pod_info)'
```

## Available Metrics

### Container Resource Metrics (from cAdvisor)

| Metric | Description |
|--------|-------------|
| `container_cpu_usage_seconds_total` | Total CPU time consumed |
| `container_memory_working_set_bytes` | Current working set memory |
| `container_memory_usage_bytes` | Current memory usage |
| `container_network_receive_bytes_total` | Bytes received |
| `container_network_transmit_bytes_total` | Bytes transmitted |
| `container_fs_usage_bytes` | Filesystem usage |
| `container_fs_limit_bytes` | Filesystem limit |

### Kubernetes State Metrics

| Metric | Description |
|--------|-------------|
| `kube_pod_info` | Pod information (namespace, pod, node) |
| `kube_pod_status_phase` | Pod phase (Running, Pending, Failed, etc.) |
| `kube_deployment_status_replicas` | Deployment replica count |
| `kube_deployment_status_replicas_available` | Available replicas |
| `kube_node_info` | Node information |
| `kube_node_status_condition` | Node conditions (Ready, etc.) |
| `kube_persistentvolume_status_phase` | PV phase |

### Recording Rules (Pre-calculated)

includes recording rules for common queries:

| Recording Rule | Description |
|----------------|-------------|
| `pod:container_cpu_usage:sum` | CPU usage aggregated by pod |
| `pod:container_memory_usage_bytes:sum` | Memory usage by pod |
| `deployment:container_cpu_usage:sum` | CPU usage by deployment |
| `deployment:container_memory_usage_bytes:sum` | Memory by deployment |
| `namespace:container_cpu_usage:sum` | CPU usage by namespace |

These rules execute every 30 seconds and store pre-aggregated results for faster queries.

## Common Queries

### Resource Usage

```promql
# CPU usage by deployment (cores)
sum by (deployment, namespace) (
  rate(container_cpu_usage_seconds_total{container!="", container!="POD"}[5m])
)

# Memory usage by deployment (bytes)
sum by (deployment, namespace) (
  container_memory_working_set_bytes{container!="", container!="POD"}
)

# Memory usage by deployment (GB)
sum by (deployment, namespace) (
  container_memory_working_set_bytes{container!="", container!="POD"}
) / 1024 / 1024 / 1024

# Network traffic by deployment (bytes/sec)
sum by (deployment, namespace) (
  rate(container_network_receive_bytes_total[5m]) +
  rate(container_network_transmit_bytes_total[5m])
)
```

### Pod Counts

```promql
# Total pods by namespace
count by (namespace) (kube_pod_info)

# Running pods by deployment
count by (deployment, namespace) (
  kube_pod_status_phase{phase="Running"}
)

# Failed pods
count by (namespace) (
  kube_pod_status_phase{phase="Failed"}
)
```

### Deployment Health

```promql
# Deployment replicas vs desired
kube_deployment_status_replicas_available / kube_deployment_spec_replicas

# Deployments with missing replicas
(
  kube_deployment_spec_replicas - 
  kube_deployment_status_replicas_available
) > 0
```

### Application-Specific Queries

For your platform services:

```promql
# CRUD API CPU usage
sum(rate(container_cpu_usage_seconds_total{deployment="crud", namespace="sh8t-el5msa"}[5m]))

# Momiji Pipeline Service memory
sum(container_memory_working_set_bytes{deployment="pipeline", namespace="sh8t-el5msa"})

# Webhook Service network traffic
sum(
  rate(container_network_receive_bytes_total{deployment="github", namespace="sh8t-el5msa"}[5m]) +
  rate(container_network_transmit_bytes_total{deployment="github", namespace="sh8t-el5msa"}[5m])
)

# Auth Service pods
count(kube_pod_info{namespace="sh8t-el5msa"})
```

## Exposing Custom Metrics from Your Services

If your services want to expose their own application metrics (e.g., HTTP request counts, latencies), add these annotations to your pods:

```yaml
apiVersion: apps/v1
kind: Deployment
metadata:
  name: my-service
  namespace: apps
spec:
  template:
    metadata:
      annotations:
        prometheus.io/scrape: "true"
        prometheus.io/port: "8080"        # Port your metrics endpoint is on
        prometheus.io/path: "/metrics"    # Path to metrics (default: /metrics)
    spec:
      containers:
      - name: my-service
        ports:
        - name: metrics
          containerPort: 8080
```

Alloy will automatically discover and scrape these pods.

## Troubleshooting

### Prometheus Not Starting

```bash
# Check logs
kubectl logs -n observability prometheus-0

# Common issues:
# 1. Storage class not available
kubectl get storageclass
kubectl describe pvc storage-prometheus-0 -n observability

# 2. Configuration error
kubectl exec -n observability prometheus-0 -- promtool check config /etc/prometheus/prometheus.yml

# 3. Permission issues
kubectl describe pod prometheus-0 -n observability
```

### No Metrics Being Collected

```bash
# Check Prometheus targets
kubectl port-forward -n observability svc/prometheus 9090:9090
# Visit http://localhost:9090/targets

# Check Alloy is scraping
kubectl logs -n observability -l app=alloy | grep -i prometheus

# Check kubelet is accessible
kubectl get --raw /api/v1/nodes/$(kubectl get nodes -o jsonpath='{.items[0].metadata.name}')/proxy/metrics/cadvisor | head
```

### kube-state-metrics Not Working

```bash
# Check logs
kubectl logs -n observability -l app=kube-state-metrics

# Test metrics endpoint
kubectl port-forward -n observability svc/kube-state-metrics 8080:8080
curl http://localhost:8080/metrics | grep kube_pod_info

# Check RBAC
kubectl auth can-i list pods --as=system:serviceaccount:observability:kube-state-metrics
```

### Alloy Not Forwarding Metrics

```bash
# Check Alloy logs for errors
kubectl logs -n observability -l app=alloy | grep -i error

# Verify Alloy config
kubectl get configmap alloy-config -n observability -o yaml

# Restart Alloy
kubectl rollout restart daemonset/alloy -n observability
```

## Resource Usage

Expected resource consumption:

| Component | CPU (request) | Memory (request) | CPU (limit) | Memory (limit) |
|-----------|---------------|------------------|-------------|----------------|
| Prometheus | 200m | 256Mi | 200m | 256Mi |
| kube-state-metrics | 100m | 128Mi | 100m | 128Mi |
| **Total** | **300m** | **384Mi** | **300m** | **384Mi** |

## Label Schema

All metrics share these labels for correlation:

| Label | Example | Source |
|-------|---------|--------|
| `cluster` | `paas-cluster` | Static config |
| `namespace` | `apps` | Kubernetes metadata |
| `pod` | `crud-api-7d4f8b9c-xyz` | Pod name |
| `deployment` | `crud-api` | Controller name |
| `container` | `crud-api` | Container name |
| `service` | `crud-api-svc` | Pod label |
| `node` | `node-1` | Node name |
