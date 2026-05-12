#!/bin/bash
cd "$(dirname "$0")"
set -e

podman build -t auth:local .
podman tag auth:local zot.registry.svc.cluster.local:5000/sh8t-el5msa/auth:latest
podman push zot.registry.svc.cluster.local:5000/sh8t-el5msa/auth:latest
