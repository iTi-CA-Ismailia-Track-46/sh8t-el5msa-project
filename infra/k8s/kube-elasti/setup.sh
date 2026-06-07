cd "$(dirname "$0")"

helm upgrade --install elasti oci://tfy.jfrog.io/tfy-helm/elasti --namespace elasti --create-namespace --set elastiResolver.proxy.env.headerForHost=Host