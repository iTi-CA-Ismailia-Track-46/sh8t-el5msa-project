#!/bin/bash
cd "$(dirname "$0")/.."
set -e

podman build -t pipeline:local .
podman tag pipeline:local zot.registry.svc.cluster.local:5000/pipeline:latest
podman push zot.registry.svc.cluster.local:5000/pipeline:latest
