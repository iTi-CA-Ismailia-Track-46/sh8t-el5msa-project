#!/bin/bash

cd "$(dirname "$0")"

set -eo pipefail

curl -fsSL https://gvisor.dev/archive.key \
  | sudo gpg --yes --dearmor -o /usr/share/keyrings/gvisor-archive-keyring.gpg

echo "deb [arch=$(dpkg --print-architecture) signed-by=/usr/share/keyrings/gvisor-archive-keyring.gpg] \
https://storage.googleapis.com/gvisor/releases release main" \
  | sudo tee /etc/apt/sources.list.d/gvisor.list > /dev/null

sudo apt-get update -qq
sudo apt-get install -y runsc

CONTAINERD_CONFIG="/etc/containerd/config.toml"
CONTAINERD_MAJOR=$(containerd --version | awk '{print $3}' | cut -d. -f1 | tr -d 'v')

sudo cp "$CONTAINERD_CONFIG" "${CONTAINERD_CONFIG}.bak"

sudo awk '
  /^\[plugins\.[^\]]*runsc/ { skip=1 }   # start of a runsc block → skip
  skip && /^\[/ && !/runsc/ { skip=0 }   # next top-level block → stop skipping
  !skip { print }                         # print everything that is not skipped
' "$CONTAINERD_CONFIG" | sudo tee "${CONTAINERD_CONFIG}.clean" > /dev/null
sudo mv "${CONTAINERD_CONFIG}.clean" "$CONTAINERD_CONFIG"

if [ "$CONTAINERD_MAJOR" -ge 2 ]; then
  sudo tee -a "$CONTAINERD_CONFIG" > /dev/null <<'EOF'

# gVisor runtime — containerd v2
[plugins.'io.containerd.cri.v1.runtime'.containerd.runtimes.runsc]
  runtime_type = "io.containerd.runsc.v1"

[plugins.'io.containerd.cri.v1.runtime'.containerd.runtimes.runsc.options]
  TypeUrl = "io.containerd.runsc.v1.options"
EOF
else
  sudo tee -a "$CONTAINERD_CONFIG" > /dev/null <<'EOF'

# gVisor runtime — containerd v1
[plugins."io.containerd.grpc.v1.cri".containerd.runtimes.runsc]
  runtime_type = "io.containerd.runsc.v1"

[plugins."io.containerd.grpc.v1.cri".containerd.runtimes.runsc.options]
  TypeUrl = "io.containerd.runsc.v1.options"
EOF
fi

sudo systemctl restart containerd
echo Verification:
runsc --version
sudo containerd config dump 2>&1 | grep -A6 runsc || echo "(no runsc found — check config manually)"

kubectl apply -f "k8s/runtimeClass.yml"