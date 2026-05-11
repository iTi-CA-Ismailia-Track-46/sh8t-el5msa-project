!#/bin/bash

docker build -t crud:local .
docker tag crud:local zot.registry.svc.cluster.local:5000/crud:latest
docker push zot.registry.svc.cluster.local:5000/crud:latest
