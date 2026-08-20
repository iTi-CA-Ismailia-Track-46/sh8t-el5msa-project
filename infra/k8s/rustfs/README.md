# RustFS (S3-Compatible Object Storage)

This directory configures and deploys **RustFS** (a Rust-based, high-performance, S3-compatible object storage service) in the `storage` namespace. It hosts user and student application static files, acts as an S3 storage backend, and exposes an administrative dashboard.

## Components & Configuration

*   **`setup.sh`**: Creates the `storage` namespace, registers the RustFS Helm repository, deploys the Helm chart, and applies the routes and credentials.
*   **`chart.yml`**: Contains metadata for the RustFS Helm release (`v0.1.13`).
*   **`helm.yml`**: Defines the Helm deployment values:
    *   Runs in `standalone` mode (1 replica) using `local-path` storage.
    *   Provisions `10Gi` of persistent storage for data, and `100Mi` for logs.
    *   Mounts access credentials from the existing secret `rustfs-auth`.
    *   Enables the management console and sets the logs to `warn`.
    *   *(Note: `setup.sh` refers to `config.yml`, which represents the configuration defined in `helm.yml`.)*
*   **`rustfs-auth-sealed.yml`**: An encrypted `SealedSecret` (`rustfs-auth`) provisioning the S3 credentials `RUSTFS_ACCESS_KEY` and `RUSTFS_SECRET_KEY` inside the namespace.
*   **`httproute.yml`**: Maps HTTP ingress routes through `apps-gateway`:
    1.  **`rustfs-admin-subdomain`**: Maps the administrative console (`rustfs-svc` port `9001`) to the host `rustfs.internal.sh8t-el5msa.opik.net`.
    2.  **`rustfs-other-subdomains`**: Catches all wildcards `*.sh8t-el5msa.opik.net` and routes them to `spa-nginx` on port `80` (which dynamically retrieves the files from the S3 API on port `9000`).

## Setup

Run the storage service setup script:

```bash
./setup.sh
```

## Usage

### 1. Storage Admin Console
Access the RustFS administrative dashboard through any browser at:
```
http://rustfs.internal.sh8t-el5msa.opik.net
```
Log in using the credentials defined in the decrypted `rustfs-auth` secret.

### 2. S3 API Endpoint
Other cluster services (like build pipelines or backend applications) can communicate with the S3-compatible API using the service endpoint:
```
http://rustfs-svc.storage.svc.cluster.local:9000
```
This is the endpoint used by `spa-nginx` to dynamically pull static index files and resources to host client-side SPAs.
