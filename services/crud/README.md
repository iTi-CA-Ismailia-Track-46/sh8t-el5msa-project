# 🧠 CRUD Service (Core Platform Orchestrator)

The CRUD service is the central brain of the platform. Written in Java using Spring Boot, it coordinates resource creation, configures environments, manages user credentials and repository listings, and reconciles state with external services. It serves as the primary API backend for the SvelteKit-based frontend dashboard.

---

## Architecture & Responsibilities

The CRUD service does **not** perform actual build tasks or manipulate raw Kubernetes resources directly. Instead, it maintains the canonical state of the system in a PostgreSQL database and delegates execution to specialized microservices:

1. **State Management**: Stores the definition of `Apps`, `Deployments`, `EnvVars`, and `DatabaseInstances` in PostgreSQL.
2. **GitHub Integration**: Verifies repository access and coordinates installation webhook callbacks.
3. **Pipeline Orchestration**: Triggers builds in the Rust-based `Momiji` engine via HTTP (`POST /deploy`) and receives asynchronous status updates (`PUT /internal/apps/deployments/status`).
4. **Database Provisioning**: Triggers database setups dynamically.
5. **Terminal Sessions**: Generates secure pod session tokens by contacting the `Terminal` service and return WebSocket URLs.
6. **Security**: Implements a custom filter verifying Bearer tokens against the Go `Auth` service.

```mermaid
graph TD
    FE[SvelteKit Frontend] -->|REST API| CRUD[CRUD Service]
    CRUD -->|JDBC| DB[(PostgreSQL)]
    
    CRUD -->|HTTP GET /verify| Auth[Auth Service]
    CRUD -->|HTTP POST /deploy| Momiji[Momiji Rust Engine]
    CRUD -->|HTTP GET /repos| GH[GitHub Service]
    CRUD -->|HTTP POST /token| Term[Terminal Service]
```

---

## Local Development

### Prerequisites

- **JDK 25** (or newer)
- **Docker & Docker Compose** (for Testcontainers during verification test suite runs)
- Access to the internal platform services (Auth, Momiji, GitHub, Loki, etc.)

### Building and Running

The application uses Maven Wrapper (`mvnw`).

```bash
# Compile and run locally
./mvnw spring-boot:run

# Build the execution JAR
./mvnw clean package
java -jar target/crud-0.0.1-SNAPSHOT.jar
```

### Running Tests

All integration tests (`*IntegrationTest.java`) use **Testcontainers** to spin up an ephemeral PostgreSQL instance automatically:

```bash
# Run all unit and integration tests
./mvnw test -Dspring.profiles.active=test

# View code coverage report (JaCoCo)
# Open target/site/jacoco/index.html in browser
```

---

## Configuration

Configurations are managed in `src/main/resources/application.properties` and can be overridden via environment variables.

| Configuration Property | Purpose | Default / Example Value |
| ---------------------- | ------- | ----------------------- |
| `spring.datasource.url` | JDBC connection URL for PostgreSQL | `jdbc:postgresql://localhost:5432/demo` |
| `spring.datasource.username` | Database username | `demo` |
| `spring.datasource.password` | Database password | `demo` |
| `springdoc.swagger-ui.path` | Swagger UI documentation path | `/api/v1/swagger-ui.html` |
| `scalar.path` | Scalar interactive UI docs path | `/docs` |
| `auth.service.server-url` | Base URL of the Go Auth service | `http://localhost:8000/api/v1` |
| `momiji.service.server-url` | Base URL of the Momiji deployer service | `http://localhost:6969` |
| `github.service.server-url` | Base URL of the GitHub Integration service | `http://localhost:3001` |
| `github.app-creation-url` | Creation endpoint for the GitHub App | `https://github.com/apps/sh8t-el5msa-platform/installations/new` |
| `terminal.service.server-url` | Host/Port of the Terminal gateway service | `localhost:3002` |
| `loki.service.server-url` | Base URL of Grafana Loki service | `http://localhost:3001` |
| `loki.service.max-retention-days` | Maximum retention for logs | `3` |
| `encryption.key` | 32-character key for encrypting secrets | `<32-char-key>` |
| `minio.server_url` | MinIO storage backend URL | `https://play.min.io` |

---

## API Documentation

The API endpoints are fully documented using OpenAPI 3.0 via SpringDoc:

- **Scalar UI Docs**: `http://localhost:8080/docs`
- **OpenAPI JSON Spec**: `http://localhost:8080/api/v1/api-docs`
