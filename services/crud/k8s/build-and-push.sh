#!/bin/bash
cd "$(dirname "$0")/.."
set -e

podman build -t crud:local .
podman tag crud:local zot.registry.svc.cluster.local:5000/sh8t-el5msa/crud:latest
podman push zot.registry.svc.cluster.local:5000/sh8t-el5msa/crud:latest
