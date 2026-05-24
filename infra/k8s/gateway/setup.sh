cd "$(dirname "$0")"

# Install and setup NGINX Gateway Fabric
kubectl kustomize "https://github.com/nginx/nginx-gateway-fabric/config/crd/gateway-api/standard" | kubectl apply -f -
helm upgrade --install ngf oci://ghcr.io/nginx/charts/nginx-gateway-fabric --create-namespace --wait -n nginx-gateway -f config.yml

# Create gateway
kubectl apply -f ./gateway.yml

# Configure gateway
kubectl apply -f ./http-to-https.yml
