#!/bin/bash

cd "$(dirname "$0")"

helm repo add headlamp https://kubernetes-sigs.github.io/headlamp/
helm repo update
helm upgrade --install headlamp headlamp/headlamp \
  --namespace observability \
  -f helm.yml