# Frontend (SvelteKit)

SvelteKit + TypeScript frontend for the Sh8t El5msa platform.

## Routes

- `/login`
- `/apps` (dashboard)
- `/apps/new` (app registration)
- `/apps/[id]` (app details with redeploy + deletion actions)

## API integration

The app uses internal SvelteKit server routes under `/api/**` as a proxy to avoid browser CORS issues.

- Auth API: `POST /api/v1/auth`, `POST /api/v1/auth/refresh`, `GET /api/v1/auth/verify`
- CRUD API: `/apps`, `/apps/{id}`, `/apps/{id}/redeploy`, `/apps/{id}` (DELETE), `/apps/{id}/env` (GET, PUT), `/apps/{id}/env/{key}` (DELETE)

## Environment variables

Create `.env` in `services/frontend`:

```env
PUBLIC_AUTH_API_BASE_URL=http://localhost:8000/api/v1
PUBLIC_CRUD_API_BASE_URL=http://localhost:8080
```

## Run

```sh
bun run dev
```

## Quality checks

```sh
bun run lint
bun run check
bun run build
```

## Docker

```sh
docker build -t frontend:local .
docker run --rm -p 3000:3000 \
  -e PUBLIC_AUTH_API_BASE_URL=http://localhost:8000/api/v1 \
  -e PUBLIC_CRUD_API_BASE_URL=http://localhost:8080 \
  frontend:local
```

## Kubernetes

```sh
bash ./k8s/build-and-push.sh
kubectl apply -f ./k8s/config-map.yml
kubectl apply -f ./k8s/deployment.yml
kubectl apply -f ./k8s/httproute.yml
```
