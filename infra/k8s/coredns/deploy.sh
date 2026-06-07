#!/bin/bash

cd "$(dirname "$0")"

set -e

NAMESPACE="kube-system"
CM_NAME="coredns"

CURRENT_CM=$(kubectl get configmap $CM_NAME -n $NAMESPACE -o yaml)

if echo "$CURRENT_CM" | grep -q "sh8t-el5msa\\.opik\\.net"; then
    echo "The rewrite rule already exists in the ConfigMap. Exiting."
    exit 0
fi

echo "$CURRENT_CM" | awk '/ready/ {
  print $0
  print "        rewrite name regex ^(.*)\\.sh8t-el5msa\\.opik\\.net\\.$ {1}.apps.svc.cluster.local."
  next
}1' | kubectl apply -f -

kubectl rollout restart deployment coredns -n $NAMESPACE