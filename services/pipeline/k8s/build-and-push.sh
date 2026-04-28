!#/bin/bash

kubectl -n registry port-forward svc/zot 5000:5000&
docker build -t pipeline:local .
docker tag pipeline:local localhost:5000/pipeline:latest
docker push localhost:5000/pipeline:latest
