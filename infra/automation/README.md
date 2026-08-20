# Platform Infrastructure Automation (Ansible)

This directory contains the Ansible playbooks, roles, and inventory configurations used to automate the end-to-end provisioning of the Kubernetes cluster, foundational infrastructure components, and the microservices application grid.

---

## 1. Overview & Architecture

The [`sh8t-el5msa.yml`](file:///home/kofta/shit/koko-project/infra/automation/sh8t-el5msa.yml) playbook orchestrates the complete platform deployment in two sequential phases:

```mermaid
graph TD
    subgraph Phase 1: Foundational Infrastructure
        Basic[1. Basic Server Setup] --> Cert[2. Cert-Manager & TLS]
        Cert --> Reloader[3. Stakater Reloader]
        Reloader --> gVisor[4. gVisor RuntimeClass]
        gVisor --> CoreDNS[5. CoreDNS Rewrites]
        CoreDNS --> Gateway[6. Envoy Gateway API]
        Gateway --> Storage[7. RustFS / MinIO & Databases]
        Storage --> Registry[8. Zot Container Registry]
        Registry --> Kaniko[9. Kaniko Build Namespace]
        Kaniko --> O11y[10. Observability: Alloy, Loki, VM, Grafana]
        O11y --> Sandboxing[11. App Limits & HAProxy]
    end

    subgraph Phase 2: Microservices Application Grid
        Sandboxing --> Auth[12. Auth Service]
        Auth --> CRUD[13. CRUD Service & PostgreSQL]
        CRUD --> Frontend[14. SvelteKit Frontend & Nginx]
        Frontend --> GH[15. GitHub Webhook Ingress]
        GH --> Momiji[16. Momiji Pipeline Engine]
        Momiji --> Terminal[17. Terminal WebSocket Gateway]
    end
```

---

## 2. Prerequisites

Ensure your local development machine or CI runner meets the following requirements:

- **Ansible:** `ansible-core` >= 2.15
- **Ansible Collections:**
  ```bash
  ansible-galaxy collection install kubernetes.core community.general
  ```
- **Local Utilities:** `kubectl`, `helm`, `jq`, and `openssl` installed.
- **SSH Access:** SSH private key with `sudo` permissions on the target server node.
- **Kubernetes Access:** A valid `kubeconfig` on the target machine (default: `/home/ubuntu/.kube/config`).

---

## 3. Directory Layout

```
infra/automation/
├── group_vars/
│   └── all.yml               # Global variables (project directory, kubeconfig path)
├── inventory/
│   └── hosts.ini             # Target server hostnames, SSH keys, and user details
├── roles/                    # Modular Ansible roles for each component
│   ├── common/               # Basic host packages, docker, kernel modules
│   ├── cert-manager/         # TLS issuers, CA certificates
│   ├── gvisor/               # gVisor runsc installation & RuntimeClass
│   ├── haproxy/              # Host-level HAProxy reverse proxy configuration
│   ├── rustfs/               # S3-compatible MinIO object storage
│   ├── databases/            # PostgreSQL / MySQL admin cluster instances
│   ├── auth/                 # Go Auth microservice
│   ├── crud/                 # Spring Boot CRUD orchestrator
│   ├── frontend/             # SvelteKit frontend dashboard
│   ├── github/               # Bun/Hono GitHub webhook handler
│   ├── momiji/               # Rust/Axum pipeline execution engine
│   └── terminal/             # Interactive WebSocket TTY gateway
├── shared/                   # Reusable task templates (apply-manifests, build-and-push)
├── vars/
│   └── vault.yml             # Encrypted secrets and API credentials
└── sh8t-el5msa.yml           # Main execution playbook
```

---

## 4. Configuration

### A. Inventory (`inventory/hosts.ini`)
Update the target server IP, user, and SSH private key path:
```ini
[server]
192.168.1.100 ansible_ssh_private_key_file=~/.ssh/id_rsa ansible_user=ubuntu
```

### B. Global Variables (`group_vars/all.yml`)
Set the target clone path and kubeconfig location on the remote machine:
```yaml
sh8t_el5msa_dir: /tmp/sh8t-el5msa-project
kubeconfig: /home/ubuntu/.kube/config
```

### C. Vault Secrets (`vars/vault.yml`)
Sensitive secrets (JWT keys, registry passwords, GitHub App private keys) are encrypted using Ansible Vault:
```bash
# Edit the encrypted vault file
ansible-vault edit vars/vault.yml
```

---

## 5. Execution Commands

### Full Platform Provisioning
To run the entire provisioning workflow from scratch:
```bash
ansible-playbook -i inventory/hosts.ini sh8t-el5msa.yml --ask-vault-pass
```
*(Or pass `--vault-password-file ~/.vault_pass` to avoid typing password).*

### Running Specific Stages / Roles
You can limit playbook execution using tags or running specific tasks:

```bash
# Redeploy only the microservices (skipping base infra)
ansible-playbook -i inventory/hosts.ini sh8t-el5msa.yml --tags "services"

# Deploy only the Observability stack (Alloy, Loki, VictoriaMetrics, Grafana)
ansible-playbook -i inventory/hosts.ini sh8t-el5msa.yml --tags "observability"

# Redeploy only the Rust Momiji pipeline engine
ansible-playbook -i inventory/hosts.ini sh8t-el5msa.yml --tags "momiji"
```

---

## 6. Verification & Troubleshooting

After execution completes, verify cluster state on the target machine:

```bash
# Check all namespaces and running pods
kubectl get pods -A

# Verify Gateway and HTTPRoute status
kubectl get gateway,httproutes -A

# Check Envoy Proxy health
kubectl get pods -n envoy-gateway-system

# Verify Observability agent collection
kubectl logs -n observability -l app.kubernetes.io/name=alloy --tail=50
```

### Common Issues:
1. **`kubeconfig` permission denied:** Ensure the user running the Ansible playbook has read access to `/home/ubuntu/.kube/config`.
2. **SealedSecrets decryption failure:** Verify that the sealed-secrets master key was backed up and re-applied before generating encrypted manifests.
3. **Zot registry certificate trust:** Ensure the root CA cert generated by Cert-Manager is copied to the node's `/etc/docker/certs.d/` and trusted in the OS trust store.
