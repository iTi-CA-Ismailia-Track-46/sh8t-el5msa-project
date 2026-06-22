# Cert-Manager Configuration

This directory handles TLS certificate management across the cluster using **cert-manager**. It manages both public Let's Encrypt certificates (via DNS-01 Dynu webhook verification) and internal self-signed certificates (e.g. for Zot registry), ensuring container runtimes and the host system trust these internal authorities.

## Components & Configuration

*   **`setup_kind.sh`**: Deploys `cert-manager`, configures self-signed and internal CA issuers, generates certs, extracts the CA trust chain, and updates the trust store `/etc/hosts` and `containerd` inside the **Kind cluster node** (`local-control-plane`).
*   **`setup_baremetal.sh`**: Deploys the Dynu webhook provider, provisions Let's Encrypt issuers, installs cert-manager, creates the self-signed certificates, and updates `/etc/hosts` and the local host/worker system's CA trust store (`/usr/local/share/ca-certificates/`).
*   **`main-issuer.yml`**: Defines a self-signed ClusterIssuer (`selfsigned-issuer`) used to bootstrap the internal root CA certificate.
*   **`iti-issuer.yml`**: Configures the internal CA ClusterIssuer (`iti-ca-issuer`) referencing `iti-ca-secret`.
*   **`letsencrypt-staging-issuer.yml` & `letsencrypt-prod-issuer.yml`**: Define ACME ClusterIssuers targeting Let's Encrypt Staging and Production. Both utilize a `dns01` webhook solver configured with Dynu DNS provider (`dynu-secret`).
*   **`certs/` Subdirectory**:
    *   **`ca.yml`**: Generates a self-signed root CA certificate (`iti-ca`) in the `cert-manager` namespace.
    *   **`gateway.yml`**: Generates a wildcard certificate (`app-wildcard-cert`) for `*.sh8t-el5msa.opik.net` and its internal subdomain using Let's Encrypt.
    *   **`zot.yml`**: Generates a TLS certificate (`zot-tls`) for the Zot registry hostname `zot.registry.svc.cluster.local` signed by the internal `iti-ca-issuer`.

## Setup

### For Bare-Metal cluster
```bash
sudo ./setup_baremetal.sh
```

## How It Works

### 1. Let's encrypt

To get a valid let's encrypt cert, we have to do the `DNS-01` challenge. It goes as follows.

1. We request a cert from let's encrypt for a wildcard domain `*.sh8t-el5msa.opik.net`
2. Let's encrypt give us a key that's a random string followed by our domain `<randomString>.sh8t-el5msa.opik.net` and a value which is a another random string.
3. We must add the key value pair as an entry to our dns store. This is done automatically using `cert-manager-dynu-webhook`.
4. Let's encrypt does a simple `nslookup` on the key expecting to find the value string.
5. When it does, it creates our cert.

> Notes: There is a weekly limit for DNS-01 challenges per wildcard/domain combos. So we use `staging` to confirm our configs first.

### 2. Local Trust Store Injection
To allow Kubernetes node components (like containerd) to download images from the TLS-secured Zot registry without certificate errors:
1.  The setup script extracts the self-signed root cert (`iti-ca-secret`) and Zot cert (`zot-tls-secret`).
2.  It copies these crt files to `/usr/local/share/ca-certificates/` (on bare-metal) or inside the Kind node container (`docker cp`).
3.  It runs `update-ca-certificates` and restarts containerd to reload the newly trusted authorities.
