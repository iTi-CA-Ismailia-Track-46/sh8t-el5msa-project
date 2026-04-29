!#/bin/bash

docker build -t pipeline:local .
docker tag pipeline:local zot.registry.svc.cluster.local:5000/pipeline:latest
docker push zot.registry.svc.cluster.local:5000/pipeline:latest
