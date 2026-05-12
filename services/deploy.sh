#!/bin/bash
cd "$(dirname "$0")"
set -e

# Must be run after infra/k8s.setup.sh
# Assumes Kubectl is installed and zot registry is configured with correct hostname

echo "Starting Deployment Pipeline..."

# 1. Pipeline service
echo "Building Pipeline Service..."
bash ./pipeline/k8s/build-and-push.sh
kubectl apply -f ./pipeline/k8s/all.yaml
kubectl rollout status deployment/pipeline -n sh8t-el5msa --timeout=60s

# # 2. Auth service
# echo "Building Auth Service..."
# bash ./auth/build-and-push.sh
# kubectl apply -f ./auth/deployment
# kubectl rollout status deployment/auth -n sh8t-el5msa --timeout=60s

# # 3. CRUD service - Postgres
# echo "Deploying Postgres..."
# kubectl apply -f ./crud/k8s/ns.yaml
# kubectl apply -f ./crud/k8s/postgres-sealed-secret.yaml
# kubectl apply -f ./crud/k8s/postgres-deployment.yaml
# kubectl rollout status deployment/postgres -n sh8t-el5msa --timeout=60s

# # 4. CRUD service - Main App
# echo "Building CRUD Service..."
# bash ./crud/k8s/build-and-push.sh
# kubectl apply -f ./crud/k8s/crud-db-sealed-secret.yaml
# kubectl apply -f ./crud/k8s/crud-configmap.yaml
# kubectl apply -f ./crud/k8s/all.yaml
# kubectl rollout restart deployment/crud -n sh8t-el5msa
# kubectl rollout status deployment/crud -n sh8t-el5msa --timeout=60s

echo "All services deployed and healthy!"
