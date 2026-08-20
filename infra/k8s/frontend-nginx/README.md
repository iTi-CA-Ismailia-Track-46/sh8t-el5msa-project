# Frontend Nginx (SPA Reverse Proxy)

This directory configures and deploys an **Nginx reverse proxy** designed to serve dynamically hosted Single Page Applications (SPAs) stored within `rustfs` (an S3-compatible file/object storage service).

## Components & Configuration

*   **`setup.sh`**: Deploys the Nginx configmap, deployment, and service to the `storage` namespace.
*   **`deployment.yml`**: Defines a 1-replica Nginx deployment (`nginx:1.27-alpine`) with Stakater Reloader support (`reloader.stakater.com/auto: "true"`), mounting the ConfigMap configuration under `/etc/nginx/conf.d`, and exposes it via a ClusterIP service on port 80.
*   **`cm.yml`**: Contains the Nginx server configuration (`default.conf`) that dynamic-routes incoming host subdomains to corresponding S3/RustFS buckets:
    *   **Host Mapping**: Regex maps the subdomain in `[bucket-name].sh8t-el5msa.opik.net` to `$bucket_name`.
    *   **DNS Resolution**: Uses the Kubernetes cluster DNS (`10.96.0.10`) to resolve the storage service dynamically.
    *   **SPA Root Routing**: Maps requests to `/` to proxy through to `http://rustfs-svc:9000/$bucket_name/index.html`.
    *   **Directory XML Listing Protection**: Intercepts requests ending with `/` and rewrites them to `/index.html` to prevent raw directory listing XML responses.
    *   **SPA Client-side Routing Fallback**: Any request resulting in `404` or `403` gets proxy-served from `/$bucket_name/index.html` to allow client-side routers (e.g. Svelte, React, Vue) to handle the route.

## Setup

Deploy the config map and proxy server to the cluster:

```bash
./setup.sh
```

## Usage

When user or student application sites are uploaded into S3 buckets (via RustFS) named after their host subdomain, they become accessible immediately.
For example, if a static build file is uploaded to a bucket named `my-svelte-app`, it will be served automatically at:
```
http://my-svelte-app.sh8t-el5msa.opik.net/
```
No Nginx reload or config change is required for new apps since the bucket mapping is completely dynamic.
