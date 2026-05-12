#!/bin/bash

cd "$(dirname "$0")"

REGISTRY_IP="10.96.163.253"
HOSTNAME="zot.registry.svc.cluster.local"
NODE_NAME="local-control-plane"

# Check for root
if [[ $EUID -ne 0 ]]; then
   echo "This script must be run as root (sudo)"
   exit 1
fi

echo "--- Updating /etc/hosts ---"
sed -i "/$HOSTNAME/d" /etc/hosts
echo "$REGISTRY_IP $HOSTNAME" >> /etc/hosts

# Create certificates
kubectl apply -f https://github.com/cert-manager/cert-manager/releases/latest/download/cert-manager.yaml # Install cert-manager
kubectl wait --for=condition=Available deployment/cert-manager -n cert-manager --timeout=60s

kubectl apply -f ./main-issuer.yml
kubectl apply -f ./iti-issuer.yaml

kubectl apply -f ./certs

kubectl wait --for=condition=Ready certificate/iti-ca -n cert-manager --timeout=60s
kubectl wait --for=condition=Ready certificate/zot-tls -n registry --timeout=60s # I think this works

echo "--- Extracting Certificates from K8s ---"
kubectl get secret iti-ca-secret -n cert-manager -o jsonpath='{.data.tls\.crt}' | base64 -d > /tmp/iti-root.crt
kubectl get secret zot-tls-secret -n registry -o jsonpath='{.data.tls\.crt}' | base64 -d > /tmp/zot.crt

echo "--- Updating /etc/hosts inside Kind node ---"
# Remove old entry if exists and add new one
docker exec $NODE_NAME sh -c "sed -i '/$HOSTNAME/d' /etc/hosts && echo '$REGISTRY_IP $HOSTNAME' >> /etc/hosts"

echo "--- Injecting CA and updating trust store ---"
docker cp /tmp/iti-root.crt $NODE_NAME:/usr/local/share/ca-certificates/iti.crt
docker cp /tmp/zot.crt $NODE_NAME:/usr/local/share/ca-certificates/zot.crt
docker exec $NODE_NAME update-ca-certificates

echo "--- Restarting Containerd ---"
docker exec $NODE_NAME systemctl restart containerd

echo "Done! Kind node now trusts $HOSTNAME"
