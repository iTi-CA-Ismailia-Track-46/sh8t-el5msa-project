#!/bin/bash

cd "$(dirname "$0")"

helm repo add kubeview https://code.benco.io/kubeview/deploy/helm
helm repo update

helm upgrade --install kubeview kubeview/kubeview \
  --namespace observability \
  -f helm.yml

