# Database Services

This directory contains resources to deploy stateful Postgres and MySQL databases in the `databases` namespace. They utilize persistent volumes for storage, are protected by sealed secrets for credentials, and use Stakater Reloader to automatically restart when credentials are changed.

## Components & Configuration

*   **`setup.sh`**: Creates the `databases` namespace and applies the sealed secrets and database manifests.
*   **`mysql.yml`**: Defines a 1Gi `PersistentVolumeClaim` (using `local-path`), a 1-replica MySQL `StatefulSet` (image `mysql:9.7`) loading environment variables from the `mysql-db-secret`, and a ClusterIP `Service` exposing port `3306`.
*   **`mysql-sealed-secret.yml`**: The encrypted Bitnami SealedSecret containing the sensitive MySQL configurations (like database name, root password, user credentials).
*   **`postgres.yml`**: Defines a 1Gi `PersistentVolumeClaim` (using `local-path`), a 1-replica Postgres `StatefulSet` (image `postgres:16-alpine`) loading configuration from the `postgres-db-secret`, and a ClusterIP `Service` exposing port `5432`.
*   **`postgres-sealed-secret.yml`**: The encrypted Bitnami SealedSecret containing the sensitive Postgres configurations (like `POSTGRES_DB`, `POSTGRES_USER`, `POSTGRES_PASSWORD`).

## Setup

Run the database setup script:

```bash
./setup.sh
```

## Usage & Integration

### Automatic Restart (Reloader)
Both database deployments have the following annotation:
```yaml
annotations:
  reloader.stakater.com/auto: "true"
```
If a new version of the sealed secret with updated credentials, Reloader will automatically detect the secret changes and trigger a rolling update of the database pod to mount the new configuration variables.

### Connection Strings
Other pods in the cluster can connect to these databases using their internal DNS names:

*   **MySQL**: `mysql-db.databases.svc.cluster.local:3306`
*   **PostgreSQL**: `postgres-db.databases.svc.cluster.local:5432`
