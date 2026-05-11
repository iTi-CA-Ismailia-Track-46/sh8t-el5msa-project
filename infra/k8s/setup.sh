#!/bin/bash

# Setup cert-manager and certificates (replace baremetal to kind when needed)
sh ./cert-manager/setup_baremetal.sh

# Setup Gateway API with Nginx gateway
sh ./gateway/setup.sh

# Setup kaniko namespaces (assumes Kubectl is installed)
kubectl apply -f ./kaniko

# Setup zot (assumes Kubectl and Helm are installed)
sh ./zot/install.sh
