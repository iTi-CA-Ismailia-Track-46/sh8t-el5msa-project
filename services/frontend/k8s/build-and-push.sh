#!/bin/bash
cd "$(dirname "$0")/.."
set -e

podman build -t frontend:local .
podman tag frontend:local zot.registry.svc.cluster.local:5000/sh8t-el5msa/frontend:latest
podman push zot.registry.svc.cluster.local:5000/sh8t-el5msa/frontend:latest
