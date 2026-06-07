#!/bin/bash
cd "$(dirname "$0")/.."
set -e

podman build -t terminal:local .
podman tag terminal:local zot.registry.svc.cluster.local:5000/sh8t-el5msa/terminal:latest
podman push zot.registry.svc.cluster.local:5000/sh8t-el5msa/terminal:latest
