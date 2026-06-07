#!/bin/bash

cd "$(dirname "$0")"

# TODO: Add resource limits to each db
kubectl create namespace databases

kubectl apply -f mysql-sealed-secret.yml
kubectl apply -f mysql.yml

kubectl apply -f postgres-sealed-secret.yml
kubectl apply -f postgres.yml
