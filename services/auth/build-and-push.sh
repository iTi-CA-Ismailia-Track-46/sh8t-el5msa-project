docker build -t auth:local .
docker tag pipeline:local zot.registry.svc.cluster.local:5000/auth:latest
docker push zot.registry.svc.cluster.local:5000/auth:latest