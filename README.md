# iam-svc-dir

Directory service (v1): it owns **tenants** and **users** (profile and status) so the IdP can create users
at signup and look them up at login, while user profiles live outside the IdP.

It does not own passwords or sessions (IdP), or roles and permissions (AuthZ, later). Only the IdP calls it.

Stack: Java 21, Spring Boot 4, Gradle (Kotlin DSL), PostgreSQL 18, Liquibase, Testcontainers.

## API

All endpoints are internal and require `Authorization: Bearer <IDP_TO_DIRECTORY_KEY>`; otherwise they return
`401 {"error":"unauthorized"}`.

| IdP action | Call | Success | Errors |
|---|---|---|---|
| Signup | `POST /internal/v1/tenants` | 201 | 400 bad input, 409 `email_taken` |
| Login | `GET /internal/v1/users?user_name={email}` | 200 | 404 |
| `/me` | `GET /internal/v1/users/{id}` | 200 | 404 |
| Test: deactivated user loses access | `POST /internal/v1/users/{id}/deactivate` | 200 | 404 |

`active` in responses is `true` only when the user **and** their tenant are active, so the IdP doesn't need
to know that rule. Lookup by email is case-insensitive.

## The service key

There is no endpoint that issues a token. `IDP_TO_DIRECTORY_KEY` is a static secret that you generate and give to
both this service and the IdP (in production through the secret store; later a Kubernetes Secret via Helm):

```bash
openssl rand -base64 32
```

The service refuses to start if the key is missing or shorter than 32 characters. It compares keys in constant
time. (v3 of the design replaces this key with OAuth client credentials.)

## Run locally

Requires Java 21 and Docker.

```bash
cp .env.example .env
# put the output of `openssl rand -base64 32` into IDP_TO_DIRECTORY_KEY in .env

docker compose up -d db     # Postgres 18 on localhost:5432
./gradlew bootRun           # reads .env; Liquibase migrates schema "directory" on startup
```

Or run everything in containers: `docker compose up --build`.

- API: http://localhost:8080
- Health (no key needed, separate port): http://localhost:8081/actuator/health
  (Kubernetes probes: `/actuator/health/liveness` and `/actuator/health/readiness`)

### Try it with curl

```bash
set -a; source .env; set +a
AUTH="Authorization: Bearer $IDP_TO_DIRECTORY_KEY"

# Signup: create a tenant and its first user
curl -s -X POST http://localhost:8080/internal/v1/tenants \
  -H "$AUTH" -H 'Content-Type: application/json' \
  -d '{"name":"Coca-Cola","admin":{"email":"dana@coca-cola.com","name":"Dana Lee"}}'
# 201 {"tenant_id":"...","user_id":"..."}   (same email again -> 409 {"error":"email_taken"})

# Login: look up by email (case-insensitive)
curl -s -H "$AUTH" 'http://localhost:8080/internal/v1/users?user_name=Dana@Coca-Cola.com'
# 200 {"user_id":"...","tenant_id":"...","active":true}

USER_ID=<user_id from above>

# /me: read the user with their tenant
curl -s -H "$AUTH" http://localhost:8080/internal/v1/users/$USER_ID
# 200 {"user_id":"...","tenant_id":"...","email":"dana@coca-cola.com","display_name":"Dana Lee","active":true,
#      "tenant":{"name":"Coca-Cola","status":"active"}}

# Deactivate (test path)
curl -s -X POST -H "$AUTH" "http://localhost:8080/internal/v1/users/$USER_ID/deactivate"
# 200 {"user_id":"...","active":false}

# Without the key
curl -s -i http://localhost:8080/internal/v1/users/$USER_ID
# 401 {"error":"unauthorized"}
```

## Configuration

| Env var | Default | Purpose |
|---|---|---|
| `DB_URL` | `jdbc:postgresql://localhost:5432/directory` | JDBC URL |
| `DB_USER` | `directory` | DB user |
| `DB_PASSWORD` | _(empty)_ | DB password |
| `IDP_TO_DIRECTORY_KEY` | _(none, required)_ | Shared service key, at least 32 chars |
| `PORT` | `8080` | API port |
| `MANAGEMENT_PORT` | `8081` | Actuator health port |

The DB user needs rights to create the `directory` schema and the `citext` extension (a trusted extension,
so database owner is enough).

## Database

Liquibase changelogs are in `src/main/resources/db/changelog/`. v1 creates schema `directory` with tables
`tenants` and `users` as in the design doc. Columns and tables for later versions are added by new changesets
in the version that needs them; never edit an applied changeset.

## Tests

```bash
./gradlew test
```

Integration tests start Postgres 18 in Docker via Testcontainers and cover every item in the design doc's
"Done when" list. `./gradlew bootTestRun` starts the app against a throwaway Postgres container.
