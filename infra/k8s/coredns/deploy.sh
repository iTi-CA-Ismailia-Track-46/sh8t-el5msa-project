#!/bin/bash

cd "$(dirname "$0")"

set -e

NAMESPACE="kube-system"
CM_NAME="coredns"

COREFILE_DATA=$(kubectl get configmap $CM_NAME -n $NAMESPACE -o jsonpath='{.data.Corefile}')

if echo "$COREFILE_DATA" | grep -q ".sh8t-el5msa.opik.net"; then
    echo "The rewrite rule already exists in the ConfigMap. Exiting."
    exit 0
fi

echo "$COREFILE_DATA" | awk '/ready/ {
  print $0
  print "        rewrite name regex (.*)\.sh8t-el5msa\.opik\.net envoy-envoy-gateway-system-apps-gateway-e3229a93.envoy-gateway-system.svc.cluster.local answer auto"
  next
}1' | kubectl apply -f -

kubectl rollout restart deployment coredns -n $NAMESPACE