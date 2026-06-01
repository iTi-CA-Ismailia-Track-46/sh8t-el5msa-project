#!/bin/bash

cd "$(dirname "$0")"

# TODO: Add resource limits to each db
kubectl create namespace databases

k apply -f mysql-sealed-secret.yml
k apply -f mysql.yml

k apply -f postgres-sealed-secret.yml
k apply -f postgres.yml
