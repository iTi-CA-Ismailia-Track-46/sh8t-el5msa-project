## Kofta Day 1
### Kaniko

So this thing is pretty simple, give it creds (docker secret) + pointer to dockerfile and context (might need PVC) and it builds and pushes a docker image to a registry

It supports pulling from a Git repo directly. Need to decide to use that or have another script that clones from github first
until we move to a github app that'd support private repos. or use another CI/CD solution

We can set a custom registry for both building and caching layers. should be used whenever a local image registry is built (probably will do next)

**Note:** volume / volume-claim files are not needed unless we're doing a local folder approach

### Zot (internal registry)
Seems to have all features we need + more
Lightweight (single binary)

Supports putting container image data locally (for testing) and in S3 (aka when MinIO is installed)

Kaniko had an interesting option to set a mirror registry for pulling
so `FROM nginx` would point to local registry
And zot can check dockerhub registries if it didn't find an image locally

#### Progress
Kaniko Job works fine, builds and pushes to local registry and even pulls `FROM nginx` from the local registry

Zot works fine and proxies images from docker if needed. But needs more config to run on MinIO etc

Also the only caveat is that we currently cannot pull from it as K8S strictly needs HTTPS
Solution is either
- Change containerd config to disable HTTPS
- Or make Zot use HTTPS (think ingress + `cert-manager`) (Recommended option)
