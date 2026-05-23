#!/bin/bash
cd "$(dirname "$0")/.."
set -e

podman build -t zot.registry.svc.cluster.local:5000/sh8t-el5msa/github:latest .
podman push zot.registry.svc.cluster.local:5000/sh8t-el5msa/github:latest
