#!/bin/bash

cd "$(dirname "$0")"

kubectl create namespace observability

# Move rustfs secrets to observaility namespace
kubectl get secret rustfs-auth --namespace=storage -o json | jq 'del(.metadata.namespace, .metadata.uid, .metadata.resourceVersion, .metadata.creationTimestamp, .metadata.ownerReferences)' | kubectl apply --namespace=observability -f -

cd ./loki

kubectl apply -f config.yml
kubectl apply -f deployment.yml
kubectl apply -f services.yml

kubectl wait --for=condition=ready pod -l app=loki -n observability --timeout=300s

cd ../alloy

kubectl apply -f config.yml
kubectl apply -f permissions.yml
kubectl apply -f deployment.yml

kubectl wait --for=condition=ready pod -l app=alloy -n observability --timeout=120s

cd ../kube-state-metrics

kubectl apply -f permissions.yml
kubectl apply -f deployment.yml

kubectl wait --for=condition=ready pod -l app=kube-state-metrics -n observability --timeout=120s

cd ../victoriametrics

kubectl apply -f deployment.yml
kubectl apply -f services.yml

kubectl wait --for=condition=ready pod -l app=victoriametrics -n observability --timeout=120s

cd ../grafana

kubectl apply -k .
kubectl apply -f config.yml
kubectl apply -f deployment.yml
kubectl apply -f httproute.yml

kubectl wait --for=condition=ready pod -l app=grafana -n observability --timeout=120s
