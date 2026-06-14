#!/bin/bash

cd "$(dirname "$0")"

REGISTRY_IP="10.96.163.253"
HOSTNAME="zot.registry.svc.cluster.local"

echo "--- Updating /etc/hosts ---"
sudo sed -i "/$HOSTNAME/d" /etc/hosts
echo "$REGISTRY_IP $HOSTNAME" | sudo tee /etc/hosts > /dev/null

# Let's encrypt thingys
helm repo add cert-manager-dynu-webhook https://dopingus.github.io/cert-manager-webhook-dynu
helm repo update
helm upgrade --install cert-manager-dynu-webhook cert-manager-dynu-webhook/dynu-webhook \
  --namespace cert-manager \

kubectl apply -f "letsencrypt-staging-issuer.yml"
kubectl apply -f "letsencrypt-prod-issuer.yml"
kubectl apply -f "certs/gateway.yml"

echo "--- Applying Certificates ---"
kubectl apply -f https://github.com/cert-manager/cert-manager/releases/latest/download/cert-manager.yaml # Install cert-manager
kubectl wait --for=condition=Available deployment/cert-manager -n cert-manager --timeout=60s

kubectl apply -f ./main-issuer.yml
kubectl apply -f ./iti-issuer.yml

kubectl apply -f ./certs

kubectl wait --for=condition=Ready certificate/iti-ca -n cert-manager --timeout=60s
kubectl wait --for=condition=Ready certificate/zot-tls -n registry --timeout=60s # I think this works

echo "--- Fetching and Trusting Certificate ---"
# We assume you have kubectl access from this node or the cert is available
# If running on a worker without kubectl, you'd scp the cert here first.
if command -v kubectl &> /dev/null; then
    kubectl get secret iti-ca-secret -n cert-manager -o jsonpath='{.data.tls\.crt}' | base64 -d | sudo tee /usr/local/share/ca-certificates/iti.crt > /dev/null
    kubectl get secret zot-tls-secret -n registry -o jsonpath='{.data.tls\.crt}' | base64 -d | sudo tee /usr/local/share/ca-certificates/zot.crt > /dev/null
else
    echo "Warn: kubectl not found. Please ensure /usr/local/share/ca-certificates/iti.crt exists."
fi

sudo update-ca-certificates

echo "--- Restarting Containerd ---"
sudo systemctl restart containerd

echo "Done! Bare metal node now trusts $HOSTNAME"
