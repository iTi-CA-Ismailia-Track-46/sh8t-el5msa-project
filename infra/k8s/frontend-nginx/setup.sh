#!/bin/bash

cd "$(dirname "$0")"

kubectl apply -f deployment.yml
kubectl apply -f cm.yml