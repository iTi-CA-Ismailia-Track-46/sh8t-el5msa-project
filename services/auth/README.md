# 🔐 Auth Service (Authentication & Token Provider)

Auth is the security gatekeeper of the platform. Written in Go using the `go-chi` router, it is responsible for validating user credentials, interfacing with the external `.NET` Student portal, and issuing/refreshing JWT (JSON Web Tokens) to secure microservice communication.

---

## Architecture & Workflow

The Auth service does not maintain its own persistent database of users. Instead, it delegates credential verification to an external authentication portal by programmatically simulating login requests.

```mermaid
graph TD
    FE[SvelteKit Frontend] -->|POST /auth/login| Auth[Go Auth Service]
    FE -->|POST /auth/refresh| Auth
    CRUD[CRUD API] -->|GET /auth/verify| Auth
    
    Auth -->|Scrapes/POSTs Form| ITI[apps.iti.gov.eg]
```

### Authentication Lifecycle

Because the upstream provider is a classic ASP.NET MVC application using forms, login requires capturing standard ASP.NET security tokens.

```mermaid
sequenceDiagram
    participant FE as Frontend / User
    participant A as Go Auth Service
    participant ITI as ITI Portal (.NET)

    FE->>A: POST /api/v1/auth (Username, Password)
    A->>ITI: GET /intlogin.aspx (Fetch form state)
    ITI-->>A: Return HTML (Extract __VIEWSTATE, __EVENTVALIDATION, etc.)
    A->>ITI: POST /intlogin.aspx (Submit form fields + credentials)
    
    alt Credentials Invalid
        ITI-->>A: 200 OK with login form page (Redirect failed)
        A-->>FE: 401 Unauthorized
    else Credentials Valid
        ITI-->>A: 302 Redirect to CourseEval.aspx
        A->>A: Generate JWT Access & Refresh Tokens
        A-->>FE: 200 OK (Tokens in JSON body + HttpOnly cookie)
    end
```

---

## Observability & Tracing

- **Correlation ID:** Uses a middleware to propagate `x-correlation-id`. If present in headers, it is injected into all request logging contexts. If missing, a new one is generated.
- **Structured Logging:** Employs Go's native `slog` library for structured JSON output, enabling easy searching and log aggregation in central tools like Loki.

---

## Local Development

### Prerequisites

- Go 1.22+ installed locally.
- `air` utility (optional, for hot reload support).

### Running and Building

```bash
# Run locally with hot reloading (requires 'air')
air

# Run using standard go execution
go run ./cmd/api/

# Build production binary
go build -o auth-service ./cmd/api/
```

---

## Configuration

The Auth service reads configurations from a `.env` file or direct environment variables.

| Environment Variable             | Purpose                                                    | Default Value                                                                 |
| -------------------------------- | ---------------------------------------------------------- | ----------------------------------------------------------------------------- |
| `HOST`                           | IP address the server binds to                            | `0.0.0.0`                                                                     |
| `PORT`                           | Port the server listens on                                 | `8000`                                                                        |
| `AUTH_URL`                       | External .NET login portal endpoint                        | `https://apps.iti.gov.eg/ManagementSystem/intlogin.aspx`                      |
| `AUTH_SUCCESS_URL`               | Redirect target confirming successful login                | `https://apps.iti.gov.eg/ManagementSystem/Student/CourseEval.aspx`            |
| `JWT_SECRET`                     | Secret key used to sign Access tokens                      | `(None - Required in prod)`                                                   |
| `REFRESH_TOKEN_SECRET`           | Secret key used to sign Refresh tokens                     | `(None - Required in prod)`                                                   |
| `ACCESS_TOKEN_EXPIRE_IN_MINUTES` | Access Token lifetime in minutes                           | `15`                                                                          |
| `REFRESH_EXPIRE_IN_MINUTES`      | Refresh Token lifetime in minutes                          | `140`                                                                         |
| `LOGIN_DATA_USERNAME_ID`         | HTML form username field key                               | `txtUsername`                                                                 |
| `LOGIN_DATA_PASSWORD_ID`         | HTML form password field key                               | `txtpassword`                                                                 |
| `LOGIN_DATA_BTN_ID`              | HTML form submit button ID key                             | `btnlogin`                                                                    |
| `LOGIN_DATA_BTN_VALUE`           | HTML form submit button submit value                       | `Login`                                                                       |
| `LOGIN_DATA_VIEWSTATE_ID`        | HTML form ASP.NET viewstate field key                      | `__VIEWSTATE`                                                                |
| `LOGIN_DATA_VIEWSTATE_GENERATOR_ID` | HTML form ASP.NET viewstate generator key               | `__VIEWSTATEGENERATOR`                                                        |
| `LOGIN_DATA_EVENT_VALIDATION_ID` | HTML form ASP.NET event validation key                    | `__EVENTVALIDATION`                                                           |

---

## API Endpoints Documentation

All routes are prefixed with `/api/v1`.

### Public / Health

- **`GET /healthy`**: Returns basic service liveness status.
- **`GET /ready`**: Returns service readiness status.

### Authentication Router

- **`POST /auth`**: Authenticate client.
  - **Body**: `{ "username": "<username>", "password": "<password>" }`
  - **Returns**: HTTP 200 with tokens, cookies set.
- **`POST /auth/refresh`**: Refresh current session.
  - **Body (Optional)**: `{ "refreshToken": "<token>" }` (Can also be provided via Cookie)
  - **Returns**: HTTP 200 with new token pair.
- **`GET /auth/verify`**: Verify validity of the token.
  - **Headers**: `Authorization: Bearer <Access Token>`
  - **Returns**: HTTP 200 with user payload if valid.