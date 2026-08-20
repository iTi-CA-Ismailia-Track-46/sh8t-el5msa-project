#!/bin/bash

cd "$(dirname "$0")"

kubectl create namespace storage

helm repo add rustfs https://rustfs.github.io/helm/
helm repo update

helm upgrade --install rustfs rustfs/rustfs --namespace storage -f config.yml

kubectl apply -f httproute.yml
kubectl apply -f rustfs-auth-sealed.yml

# Testing pipeline