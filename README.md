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
both this service and the IdP (locally in `.env`; in Kubernetes through a Secret, see [Deploy with Helm](#deploy-with-helm)):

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

## Deploy with Helm

The chart is in `chart/`. It creates a Deployment and a ClusterIP Service (port 80 → container 8080). There is
no Ingress: the API is internal and only the IdP calls it. The service has its own database: in dev the chart
runs a Postgres pod for it (`postgres.enabled`), in prod it points at a managed Postgres (`database.url`).
Liquibase migrates the schema when the app pods start.

The commands below assume the namespace `iam-svc-dir` already exists.

### Values files

| File | Use |
|---|---|
| `chart/values.yaml` | Defaults for every setting |
| `chart/values-dev.yaml` | Local Docker Desktop: locally built image, in-chart Postgres, 1 replica, throwaway dev credentials |
| `chart/values-prod.yaml` | Production: GHCR image, 2 replicas, managed Postgres, Secret created outside Helm |

The environment files only list what differs from `values.yaml`; Helm merges them on top of it. Settings:

| Value | Default | Purpose |
|---|---|---|
| `replicaCount` | `2` | Number of pods |
| `image.repository` | `ghcr.io/mtanvir9666/iam-svc-dir` | Image to run |
| `image.tag` | chart `appVersion` | Image tag; CI sets it per release (e.g. the git SHA) |
| `image.pullPolicy` | `IfNotPresent` | `Never` for a locally built image |
| `imagePullSecrets` | `[]` | Registry credentials if the image is private |
| `database.url` | _(empty)_ | JDBC URL of the managed database; required unless `postgres.enabled` |
| `database.user` | `directory` | DB user (also the user the dev Postgres creates) |
| `postgres.enabled` | `false` | Dev only: run Postgres in the release and point the app at it |
| `postgres.image` | `postgres:18-alpine` | Dev Postgres image |
| `postgres.storage` | `1Gi` | Size of the dev Postgres volume |
| `secrets.existingSecret` | _(empty)_ | Name of a Secret with keys `db-password` and `idp-to-directory-key` |
| `secrets.dbPassword` | _(empty)_ | Dev only: used to create the Secret when `existingSecret` is empty |
| `secrets.idpToDirectoryKey` | _(empty)_ | Dev only: same; at least 32 characters |
| `resources` | 250m CPU, 512Mi request / 768Mi limit | Pod resources |

Either `secrets.existingSecret` or both dev values must be set, otherwise the install fails with a message
saying so.

### Dev: Docker Desktop Kubernetes

Enable Kubernetes in Docker Desktop with **Settings → Kubernetes → Cluster provisioning method: kubeadm**.
Only kubeadm shares Docker's image store with the cluster, so a `docker build` is all the cluster needs. In
**kind** mode the node has its own image store, and the pod fails with `ErrImageNeverPull` because the image
isn't there. Switching modes resets the cluster, so create the `iam-svc-dir` namespace again afterwards.

Build the image locally and install. The chart starts Postgres (`iam-svc-dir-postgres`) alongside the app, and
the app waits for it before starting:

```bash
kubectl config use-context docker-desktop

docker build -t iam-svc-dir:dev .
helm upgrade --install iam-svc-dir ./chart -n iam-svc-dir -f chart/values-dev.yaml
kubectl -n iam-svc-dir get pods -w      # wait until iam-svc-dir-... and iam-svc-dir-postgres-0 are READY 1/1
```

The dev database is kept on a volume (PVC `data-iam-svc-dir-postgres-0`) that survives pod restarts and
`helm uninstall`. To start with an empty database, uninstall and then
`kubectl -n iam-svc-dir delete pvc data-iam-svc-dir-postgres-0`.

After code changes, rebuild the image and restart the pod: `kubectl -n iam-svc-dir rollout restart deployment/iam-svc-dir`.

### Prod

Before the first install, replace `CHANGE-ME-prod-db-host` in `chart/values-prod.yaml` with the managed
database's host (and port, if not 5432). Use a database and user that belong to this service only. Then create
the Secret (or sync it from your secret store). Give the IdP the same key.

```bash
kubectl -n iam-svc-dir create secret generic iam-svc-dir-secrets \
  --from-literal=db-password='<postgres password>' \
  --from-literal=idp-to-directory-key="$(openssl rand -base64 32)"

helm upgrade --install iam-svc-dir ./chart -n iam-svc-dir -f chart/values-prod.yaml --set image.tag=<image tag>
```

`helm upgrade --install` installs the first time and upgrades after that, so CI can always run the same command.
`image.tag` stays on the command line because it changes with every release.

If the GHCR package is private, create a pull secret and uncomment `imagePullSecrets` in `values-prod.yaml`:

```bash
kubectl -n iam-svc-dir create secret docker-registry ghcr-pull \
  --docker-server=ghcr.io --docker-username=<github user> --docker-password=<token with read:packages>
```

### Check it

```bash
helm test iam-svc-dir -n iam-svc-dir    # calls the API through the Service without a key and expects 401

kubectl -n iam-svc-dir port-forward svc/iam-svc-dir 8080:80
```

With the port-forward running, the [curl examples](#try-it-with-curl) work against `localhost:8080`. Read the key
from the cluster with:

```bash
export IDP_TO_DIRECTORY_KEY=$(kubectl -n iam-svc-dir get secret <secret name> -o jsonpath='{.data.idp-to-directory-key}' | base64 -d)
```

The Secret is `iam-svc-dir` in dev (created by the chart) and `iam-svc-dir-secrets` in prod. Inside the cluster,
the IdP calls `http://iam-svc-dir.iam-svc-dir.svc.cluster.local`.

### History, roll back, uninstall

```bash
helm history iam-svc-dir -n iam-svc-dir
helm rollback iam-svc-dir <revision> -n iam-svc-dir
helm uninstall iam-svc-dir -n iam-svc-dir   # leaves the namespace, a kubectl-created Secret, the dev Postgres volume and any managed database alone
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
