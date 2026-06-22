# gVisor Runtime Class

This directory contains configuration and deployment scripts to install **gVisor** (a secure container sandbox runtime) on Kubernetes nodes and register it as a cluster runtime class.

## Components & Configuration

*   **`deploy.sh`**: Installs gVisor (`runsc`) on the host system via the official apt repo, updates `/etc/containerd/config.toml` (handling both containerd v1 and v2 configurations dynamically), restarts containerd, and registers the `gvisor` RuntimeClass.
*   **`runtimeClass.yml`**: Defines the Kubernetes `RuntimeClass` resource named `gvisor` that uses the `runsc` handler.

## Setup

Run the deployment script on Kubernetes nodes (or a node with access to edit containerd configurations and run `kubectl` commands):

```bash
./deploy.sh
```

## Usage

Deploy users' workloads inside the gVisor sandbox (which isolates the container from the host kernel for security), specify `runtimeClassName: gvisor` in users' Pod specification:

```yaml
apiVersion: v1
kind: Pod
metadata:
  name: secure-pod
spec:
  runtimeClassName: gvisor
  containers:
    - name: secure-app
      image: alpine
      command: ["sleep", "3600"]
```
Applying this will run the pod's containers in a gVisor sandboxed environment, preventing direct system calls to the host kernel. This is necessary to protect from malicous use of the `terminal` service.
