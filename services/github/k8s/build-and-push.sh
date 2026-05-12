#!/bin/bash
cd "$(dirname "$0")/.."
set -e

podman build -t github:local .
podman tag github:local zot.registry.svc.cluster.local:5000/sh8t-el5msa/github:latest
podman push zot.registry.svc.cluster.local:5000/sh8t-el5msa/github:latest
