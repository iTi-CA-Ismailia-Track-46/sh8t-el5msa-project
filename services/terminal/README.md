# 🖥️ Terminal Service (Kubernetes Pod Exec Gateway)

The Terminal service is an interactive WebSocket gateway. Written in TypeScript and running on the Bun runtime using Hono's native WebSocket helper (`hono/bun`), it allows users to securely attach shell terminal sessions (e.g. bash, sh) directly to running pod containers in the Kubernetes cluster using the `@kubernetes/client-node` API client.

---

## Architecture Overview

The Terminal service coordinates with the CRUD coordinator to authenticate requests, resolve target pod instances in the cluster, and map incoming text streams directly to running containers.

```mermaid
graph TD
    FE[xterm.js Client / Frontend] -->|1. Request Terminal Token| CRUD[CRUD Service]
    CRUD -->|2. Issue Token| TS[Terminal Service]
    CRUD -.->|Returns single-use JWT Token| FE
    FE -->|3. WS Upgrade /terminal?token=...| TS
    TS -->|4. Resolve Target Pod| K8s[Kubernetes API]
    TS -->|5. Exec Attach TTY| K8s
    K8s -.-> Pod[Target Pod Container]
    TS ---|6. Pipe Stdin / Stdout TTY| Pod
```

### Connection & Token Exchange Flow

To prevent unauthorized connection access, WebSocket connections are authenticated using short-lived, single-use JWTs signed by a shared secret key.

```mermaid
sequenceDiagram
    participant UI as Browser (xterm.js)
    participant CRUD as CRUD Service
    participant TS as Terminal Service
    participant K as Kubernetes API

    UI->>CRUD: Get Terminal Connection Info
    CRUD->>TS: POST /token (userId, namespace, deployment, entry)
    TS-->>CRUD: Return JWT (Expiry: 5m, signed with TERMINAL_SECRET)
    CRUD-->>UI: Return WebSocket connection URL + token
    UI->>TS: WebSocket Connection GET /terminal?token=JWT
    TS->>TS: Verify JWT signature & Check if JTI is already used
    TS->>TS: Verify User Session limit (max 2 active sessions)
    TS->>K: Resolve Running Pod for Deployment
    K-->>TS: Return Pod Name + Container ID
    TS->>K: Attach to pod exec channel (TTY mode)
    TS-->>UI: WS Upgrade complete & Shell connection attached
```

---

## Key Features & Security Enforcements

1. **Namespace Denylist**: To maintain cluster security, requests aiming at critical system namespaces (e.g. `kube-system`, `observability`, `cert-manager`, `storage`, and the platform itself) are immediately rejected with an HTTP 403.
2. **Single-Use Tokens**: Every JWT token contains a unique `jti` claim. The terminal service tracks active tokens in a `tokenStore` memory map; if a token is reused, the connection is instantly rejected.
3. **Session Throttling**: Users are limited to a maximum of 2 concurrent active terminal sessions simultaneously.
4. **Shell Execution Fallback**: If the requested shell (such as `/bin/bash`) fails to execute within the target container, the gateway automatically falls back to secondary options (`/bin/sh`, `/bin/ash`, `/busybox/sh`) to guarantee a working connection.
5. **Inactivity Cleansers**: Periodically cleans up inactive sessions. If no inputs are registered for a session over 10 minutes, the websocket connection is terminated.

---

## Local Development

### Prerequisites

- **Bun** runtime installed locally.
- Active Kubernetes config file (typically `~/.kube/config`) with permissions to list pods, read deployments, and create pod/exec sockets.

### Setup and Running

```bash
# Install dependencies
bun install

# Run the gateway locally on port 3002
bun run dev

# Check code format
bun run lint

# Format codebase
bun run format

# Compile source files to javascript distribution
bun run build
```

---

## Configuration

Settings are controlled by environment variables loaded at startup.

| Environment Variable | Purpose | Default / Example Value |
| -------------------- | ------- | ----------------------- |
| `PORT` | Server bind port | `3002` |
| `TERMINAL_SECRET` | Secret key used to verify and sign session JWTs | `(Required - Exits on omission)` |
| `LOG_FORMAT` | Logger styling (`json` or `pretty`) | `pretty` in development, `json` in production |
| `INACTIVITY_LIMIT_MS`| Close session after period of inactivity | `600000` (10 minutes) |
| `PING_INTERVAL_MS` | WebSocket keepalive ping intervals | `20000` (20 seconds) |
| `TOKEN_RESET_MS` | Expiry interval of tracking cache for consumed JTIs | `90000` (90 seconds) |

---

## API Endpoints Documentation

### Health Endpoint

- **`GET /health`**: Returns liveness status.

### Token Issuer

- **`POST /token`**: Generates a signed connection token.
  - **Body**:
    ```json
    {
      "userId": "user-uuid",
      "namespace": "project-namespace",
      "deploymentName": "deployment-name",
      "entry": "/bin/bash",
      "containerName": "optional-container"
    }
    ```
  - **Returns**: HTTP 200 with `{ "token": "<JWT>" }`.

### Terminal Gateway WebSocket

- **`GET /terminal`**: Upgrades the connection to a WebSocket.
  - **Query Parameters**: `token` (JWT token generated from `/token`)
  - **WebSocket Lifecycle**:
    - Pipes incoming socket text chunks directly to the pod container input.
    - Captures container output streams and returns them to the socket.
    - Sends periodic PING messages to verify socket liveness.
