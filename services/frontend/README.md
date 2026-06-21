# 🌐 SvelteKit Frontend (Developer Dashboard)

This service is the user dashboard console of the platform. Built using Svelte 5, SvelteKit 2, styled with Tailwind CSS v4, and utilizing Shadcn-Svelte components, it runs on the Bun runtime for fast build and render performance.

---

## Key Features

1. **Dashboard Console**: Create, configure, manage, and redeploy user-defined applications and databases.
2. **Real-time Pod Terminal**: Integrates `xterm.js` with `addon-attach` and `addon-fit` to render responsive shell connections straight inside Kubernetes pod containers.
3. **API Proxying**: Implements server-side endpoint proxying (`/api/**`) using SvelteKit's `hooks.server.ts` to coordinate secure API calls, validate user sessions via the Auth service, and prevent cross-origin (CORS) complications.
4. **JWT Session Lifecycle**: Automatically intercepts request cookies to manage JWT access and refresh tokens, refreshing credentials seamlessly behind the scenes.

```mermaid
graph TD
    User[Developer Browser] -->|Interacts| UI[SvelteKit App]
    UI -->|API Calls /api/*| ServerHooks[SvelteKit Server Hooks]
    ServerHooks -->|1. Validate JWT / Verify| Auth[Auth Service]
    ServerHooks -->|2. Orchestrate Resources| CRUD[CRUD Service]

    UI -->|3. WS /terminal?token=...| Term[Terminal Service]
```

---

## Local Development

### Prerequisites

- **Bun** runtime installed locally.

### Setup and Running

```bash
# Install package dependencies
bun install

# Run the SvelteKit development server (Vite hot reloading)
bun run dev

# Run static TypeScript type check
bun run check

# Check formatting and lint rules
bun run lint

# Format code with Prettier
bun run format
```

### Environment Configuration

Create a `.env` file in the root of the `services/frontend` directory:

```env
PUBLIC_AUTH_API_BASE_URL=http://localhost:8000/api/v1
PUBLIC_CRUD_API_BASE_URL=http://localhost:8080
```

---

## Production Build & Deploy

### Building the SvelteKit App

The project is configured to build using the `@eslym/sveltekit-adapter-bun` adapter, optimization-tuned for deployment inside Bun containers.

```bash
# Build the production bundle
bun run build

# Preview the built application
bun run preview
```

### Docker Deployments

```bash
# Build the local Docker image
docker build -t frontend:local .

# Run the container locally (exposing on port 3000)
docker run --rm -p 3000:3000 \
  -e PUBLIC_AUTH_API_BASE_URL=http://localhost:8000/api/v1 \
  -e PUBLIC_CRUD_API_BASE_URL=http://localhost:8080 \
  frontend:local
```

### Kubernetes Configurations

Kubernetes manifests are located in the `./k8s` directory.

```bash
# Build and push to target registry (configured in the script)
bash ./k8s/build-and-push.sh

# Apply configurations and routing maps to your cluster
kubectl apply -f ./k8s/config-map.yml
kubectl apply -f ./k8s/deployment.yml
kubectl apply -f ./k8s/httproute.yml
```
