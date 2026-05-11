#!/bin/bash
# Must be run after infra/k8s.setup.sh
# Assumes Kubectl is installed and zot registry is configured with correct hostname

# Pipeline service
sh ./pipeline/k8s/build-and-push.sh
kubectl apply -f ./pipeline/k8s/all.yaml
kubectl wait --for=condition=Ready deployment/pipeline -n build-pipeline --timeout=60s

# Auth service
sh ./auth/build-and-push.sh
kubectl apply -f ./auth/deployment
kubectl wait --for=condition=Ready deployment/auth -n auth --timeout=60s

# CRUD service
sh ./crud/k8s/build-and-push.sh
# Init postgres
kubectl apply -f ./crud/k8s/postgres-deployment.yaml
kubectl wait --for=condition=Ready deployment/postgres -n crud --timeout=60s

# Init service
kubectl apply -f ./crud/k8s/crud-configmap.yaml
kubectl apply -f ./crud/k8s/all.yaml
kubectl wait --for=condition=Ready deployment/crud -n crud --timeout=60s
