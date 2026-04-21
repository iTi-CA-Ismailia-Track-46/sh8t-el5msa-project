## Kofta's updates (Part 1)

### Backend
As koko said we're gonna use microservices, what can I currently think of is:
- Auth service: iTi website auth preferably, manual auth if needed
- CRUD API service: This can either be 1 or 2 services depending on how much we want decoupling, it should do:
	- CRUD on whatever data store we're gonna use for user / apps related info like name etc
	- Contact api-server / etcd to get any deployments info we need to show to the user
	- **Note:** we could get rid of a data store and put everything in etcd but well, **no** (too much load on cluster)
- External fetching (webhook) service: For example to contact GitHub App and fetch any needed data etc
- API Gateway: to provide a single interface to frontend for all these services (either premade like Kong or manual)

#### Communication
REST is best for simplicity, but I'd prefer trying / learning gRPC for internal service communication. And use REST for API Gateway to simplify frontend OR if we're using TypeScript for the gateway we can utilize something like tRPC (or just make generated OpenAPI bindings for REST)

#### Language Decision
- Auth: whatever easiest, TS or python I guess
- CRUD: TS probably won't be good here especially in K8s communication part. So either Go, **Java** (recommended for **Adham**) or Rust (not even recommended by me)
- Webhook: if we needed performance then Rust or Go, otherwise any
- API Gateway (if non pre-made): Performance is key so Rust (or maybe Go)

### Frontend
We can always delay that until we have a working prototype
Shouldn't be so hard to build if we decided on everything early-on and let AI cook
I'm a React hater so I'd recommend something simpler like svelte (used it before, pretty easy to reason about)

### Kubernetes
Will leave this for our k8s pros so I don't have much to say here
But we might need some custom operators for any non-builtin features we need (OpenShift typa shi). Should be easy as most of us built operators / admission controllers before

以上
