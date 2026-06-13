# CRUD Service (Core Orchestrator)

The CRUD service is the central "brain" of the Platform. It is a Spring Boot application responsible for orchestrating the lifecycle of user applications, databases, and their deployments. It serves as the primary API for the frontend dashboard and coordinates actions across the Kubernetes cluster, GitHub, and the internal Pipeline service.

## Architecture & Responsibilities

This service does **not** perform actual build tasks or manipulate raw Kubernetes resources directly. Instead, it maintains the canonical state of the system in a PostgreSQL database and delegates execution to specialized microservices:

1.  **State Management**: Stores the definition of `Apps`, `Deployments`, `EnvVars`, and `DatabaseInstances` in PostgreSQL.
2.  **GitHub Integration**: Verifies repository access and coordinates installation webhook callbacks.
3.  **Pipeline Orchestration**: Triggers builds in the Rust-based `pipeline` service via HTTP (`POST /deploy`) and receives asynchronous status updates (`PUT /internal/apps/deployments/status`).
4.  **Database Provisioning**: Calls the internal `kube` service endpoints to dynamically provision PostgreSQL databases using Helm/Operators.
5.  **Security**: Implements a custom `AuthFilter` that intercepts requests and validates Bearer tokens against the centralized Go `auth` service.

## API Documentation (Scalar/OpenAPI)

The API is fully documented using a code-first OpenAPI 3.0 approach via SpringDoc.

When running the service, you can explore the interactive API documentation and test endpoints directly:

- **Scalar UI**: `http://localhost:8080/docs`
- **OpenAPI JSON**: `http://localhost:8080/api/v1/api-docs`

_Note: To test secured endpoints in Scalar UI, click the "Authorize" button and provide a valid JWT Bearer token obtained from the Auth service._

## Local Development

### Prerequisites

- JDK 25 (or newer)
- Docker & Docker Compose (for Testcontainers during testing)
- Access to the internal platform network (Auth, Pipeline, Kube, Loki services)

### Building and Running

The application uses Maven Wrapper (`mvnw`).

```bash
# Compile and run locally
./mvnw spring-boot:run

# Or build the jar
./mvnw clean package
java -jar target/crud-0.0.1-SNAPSHOT.jar
```

### Configuration

Environment variables are used to configure external integrations. For local development, these are usually provided by the platform's `compose.yml`. Key properties include:

- `spring.datasource.*`: Postgres connection details.
- `auth.service.auth-url`: Internal URL for token verification.
- `pipeline.service.url`: Internal URL for triggering builds.
- `kube.service.url`: Internal URL for database provisioning.
- `github.*`: OAuth App and App creation details.

## Testing Strategy

The service maintains a high standard of quality (~90% business logic coverage) using a robust integration testing strategy.

### Testcontainers

All integration tests (`*IntegrationTest.java`) use **Testcontainers**. When you run `./mvnw test`, Spring Boot automatically spins up an ephemeral PostgreSQL Docker container. This ensures that Postgres-specific features (like `jsonb` columns for environment snapshots and `UNIQUE` constraints) are tested exactly as they will run in production.

### Running Tests

```bash
# Run all unit and integration tests
./mvnw test -Dspring.profiles.active=test
```

### Coverage Reports

JaCoCo is configured to generate code coverage reports. After running tests, view the interactive HTML report at:
`target/site/jacoco/index.html`

_(Note: Generated DTOs and logging utilities are excluded from coverage metrics to provide an accurate reflection of business logic health)._

## Deployment

The service is packaged as a Docker container. The standard build process uses the integrated `Dockerfile`.

Continuous Integration is handled via GitHub Actions (`.github/workflows/crud-ci.yml`), which automatically runs tests and posts coverage reports on Pull Requests.
