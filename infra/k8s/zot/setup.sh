#!/bin/bash

cd "$(dirname "$0")"

kubectl create namespace registry
# Add StorageClass
kubectl apply -k ./

helm repo add project-zot http://zotregistry.dev/helm-charts
helm repo update project-zot
helm upgrade --install zot project-zot/zot --namespace registry --create-namespace -f ./config.yaml
