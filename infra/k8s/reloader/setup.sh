#!/bin/bash
cd "$(dirname "$0")"

helm repo add stakater https://stakater.github.io/stakater-charts
helm repo update
helm install reloader stakater/reloader -n kube-system -f config.yml
