#!/bin/bash

cd "$(dirname "$0")"

kubectl create namespace sh8t-el5msa

# Setup cert-manager and certificates (replace baremetal to kind when needed)
bash ./cert-manager/setup_baremetal.sh

# Setup sealed-secrets
bash ./sealed-secrets/setup.sh

# Setup Gateway API with Nginx gateway
bash ./gateway/setup.sh

# Setup kaniko namespaces (assumes Kubectl is installed)
kubectl apply -f ./kaniko

# Setup zot (assumes Kubectl and Helm are installed)
bash ./zot/setup.sh

# Setup reloader (assumes Kubectl and Helm are installed)
bash ./reloader/setup.sh

# Setup reloader (assumes Kubectl and Helm are installed)
bash ./observability/setup.sh