#!/bin/bash
cd "$(dirname "$0")"
set -e

# Must be run after infra/k8s.setup.sh
# Assumes Kubectl is installed and zot registry is configured with correct hostname

echo "Starting Deployment Pipeline..."

# TODO: Move from here
# Copies root cert so services can communicate with Zot directly (most notably pipeline svc)
kubectl get secret iti-ca-secret -n cert-manager -o json | \
jq 'del(.metadata.namespace, .metadata.uid, .metadata.resourceVersion, .metadata.creationTimestamp, .metadata.annotations, .metadata.labels)' | \
kubectl apply -n sh8t-el5msa -f -

# 1. Pipeline service
echo "Building Pipeline Service..."
bash ./pipeline/k8s/build-and-push.sh
kubectl apply -f ./pipeline/k8s/all.yml
kubectl rollout restart deployment/pipeline -n sh8t-el5msa
kubectl rollout status deployment/pipeline -n sh8t-el5msa --timeout=60s

# 2. Auth service
echo "Building Auth Service..."
bash ./auth/build-and-push.sh
kubectl apply -f ./auth/deployment
kubectl rollout restart deployment/auth -n sh8t-el5msa
kubectl rollout status deployment/auth -n sh8t-el5msa --timeout=60s

# 3. CRUD service - Postgres
# echo "Deploying Postgres..."
# kubectl apply -f ./crud/k8s/db/sealed-secret.yml
# kubectl apply -f ./crud/k8s/db/statefulset.yml
# kubectl apply -f ./crud/k8s/db/network-policy.yml
# kubectl rollout status statefulset/postgres -n sh8t-el5msa --timeout=60s

# 4. CRUD service - Main App
echo "Building CRUD Service..."
bash ./crud/k8s/build-and-push.sh
kubectl apply -f ./crud/k8s/secrets.yml
kubectl apply -f ./crud/k8s/configmap.yml
kubectl apply -f ./crud/k8s/rbac.yml
kubectl apply -f ./crud/k8s/deployment.yml
kubectl rollout restart deployment/crud -n sh8t-el5msa
kubectl rollout status deployment/crud -n sh8t-el5msa --timeout=60s

# # 5. GitHub service
# echo "Building GitHub Service..."
# bash ./github/k8s/build-and-push.sh
# kubectl apply -f ./github/k8s/sealed-github-secrets.yml
# kubectl apply -f ./github/k8s/config-map.yml
# kubectl apply -f ./github/k8s/deployment.yml
# kubectl apply -f ./github/k8s/httproute.yml
# kubectl rollout restart deployment/github -n sh8t-el5msa
# kubectl rollout status deployment/github -n sh8t-el5msa --timeout=60s

# # 6. Frontend service
# echo "Building Frontend Service..."
# bash ./frontend/k8s/build-and-push.sh
# kubectl apply -f ./frontend/k8s/config-map.yml
# kubectl apply -f ./frontend/k8s/deployment.yml
# kubectl apply -f ./frontend/k8s/httproute.yml
# kubectl rollout restart deployment/frontend -n sh8t-el5msa
# kubectl rollout status deployment/frontend -n sh8t-el5msa --timeout=60s

# # 7. Terminal service
# echo "Building Terminal Service..."
# bash ./terminal/k8s/build-and-push.sh
# kubectl apply -f ./terminal/k8s/all.yml
# kubectl rollout restart deployment/terminal -n sh8t-el5msa
# kubectl rollout status deployment/terminal -n sh8t-el5msa --timeout=60s

# echo "All services deployed and healthy!"
