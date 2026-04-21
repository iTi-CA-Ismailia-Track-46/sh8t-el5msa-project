Nearly done of building pipeline service in Rust
app name + repo + ref -> running Deployment + Gateway API URL when impl'd

**Note:**  Needs `apps` namespace to be created

**Note on Zot**

This thing kills internet usage even for an `nginx:alpine` image

> In Zot v2.1.16, if you pull nginx:latest via an on-demand proxy, Zot is designed to act as a full mirror. This means:
	It sees the "Index" (the list of all architectures).
	It assumes that as a registry, it should store the whole Index so it can serve any client that asks for it later.
	The "Extra" Data: The good news is that while it pulls multiple manifests, it only pulls the blobs (layers) once. If the amd64 and arm64 images share the same base layers, Zot's deduplication handles it.


But for normal images it works

<img width="942" height="1020" alt="image" src="https://github.com/user-attachments/assets/915216b6-444e-4525-8d2f-519df8171d9d" />

