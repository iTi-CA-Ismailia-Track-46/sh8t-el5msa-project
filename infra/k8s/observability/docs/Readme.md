# Phase 1: Loki + Alloy Log Collection

This phase deploys the log collection layer of your observability stack.

## Architecture

```
┌─────────────────────────────────────────────────────────┐
│                  Your Applications                       │
│  (apps/, pipeline/, auth/, frontend/, storage/, registry)│
└────────────────────┬────────────────────────────────────┘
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
  --data-urlencode 'query={namespace="pipeline"}' \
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
- **Monitored Namespaces:** sh8t-el5msa, storage, registry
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