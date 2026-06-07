cd "$(dirname "$0")"

# helm upgrade --install eg oci://docker.io/envoyproxy/gateway-helm --version v1.8.1 -n envoy-gateway-system --create-namespace --wait


# Create envoy proxy
kubectl apply -f ./envoy-proxy.yml

# Create reference grant
kubectl apply -f ./ref-grant.yml

# Create gateway class
kubectl apply -f ./gw-class.yml

# Create gateway
kubectl apply -f ./gateway.yml

# Configure gateway
kubectl apply -f ./http-to-https.yml
