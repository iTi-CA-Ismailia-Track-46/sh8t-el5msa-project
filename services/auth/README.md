# Auth Service

Authenticate users throw the apps.iti site and return Access token and refresh token
refresh token will be returned in cookies and in the returned JSON 

# Endpoints
Base: /api/v1/
## Health
- healthy GET
- ready GET
You can see examples at health.http

## Auth
- auth POST
- auth/verify GET
- auth/refresh POST
You can see example at api.http

You can refresh the token either by providing it in the body or as cookie

# How to run
- With air
```
air
```
- With go
```
go run ./cmd/api/
```