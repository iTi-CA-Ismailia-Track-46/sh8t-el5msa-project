#!/bin/bash
# setup-zot-kind.sh

NODE_NAME="local-control-plane"
REGISTRY_IP="10.96.163.253"
HOSTNAME="zot.registry.svc.local"

echo "--- Extracting Root CA from K8s ---"
kubectl get secret iti-ca-secret -n cert-manager -o jsonpath='{.data.tls\.crt}' | base64 -d > iti-root.crt

echo "--- Updating /etc/hosts inside Kind node ---"
# Remove old entry if exists and add new one
docker exec $NODE_NAME sh -c "sed -i '/$HOSTNAME/d' /etc/hosts && echo '$REGISTRY_IP $HOSTNAME' >> /etc/hosts"

echo "--- Injecting CA and updating trust store ---"
docker cp iti-root.crt $NODE_NAME:/usr/local/share/ca-certificates/iti.crt
docker exec $NODE_NAME update-ca-certificates

echo "--- Restarting Containerd ---"
docker exec $NODE_NAME systemctl restart containerd

echo "Done! Kind node now trusts $HOSTNAME"
