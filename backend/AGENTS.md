# Backend Agent Rules

Read `backend/BACKEND.md` first. This file adds agent-specific guardrails.

## Build

- After a `shared-proto` change: `cd backend/libs/shared-proto && ./gradlew publishToMavenLocal`
  before compiling a service.
- Use the per-service wrapper.
- After a dependency change, regenerate locks and checksums:
  `./gradlew --write-verification-metadata sha256 assemble testClasses spotlessCheck --write-locks`
  (skip `spotlessCheck` for `ai-service`; it is not in the pre-commit formatter).
- Boot 4 auto-configuration traps: see `docs/GOTCHAS.md`.

## Setup & environment

- Each service reads `.env` via `spring.config.import`; copy `.env.example` first.
- `RequiredEnvGuard` runs automatically and fails startup with a checklist when
  a `${VAR}` from `application*.yaml` is missing or blank. When adding a new
  `${VAR}`, add it to the service's `RequiredEnvGuard.REQUIRED`; the matching
  test enforces sync. Context tests opt out with `app.env-guard.enabled=false`.
- Per-service setup (external keys, JWT keystore, run/test commands) lives in
  `backend/services/<service>/README.md`.

## Runtime

- Seed order is strict: `user-service` before `food-service` (food seeds via user gRPC).
- Host ports live in the root `AGENTS.md`.
- Kafka listeners: host `localhost:9094`, Minikube pods
  `host.minikube.internal:9095`, in-network containers `kafka:29092`.
- Observability is the host Compose stack. Services write ECS JSON to
  `<service>/logs/<service>.log`; in-cluster tracing stays off until LGTM is
  deployed in-cluster.

## Kubernetes (secondary)

Compose + host `bootRun` is primary.

```bash
(cd backend/services/<service> && ./gradlew bootJar)
docker build -t <service>:1.0 backend/services/<service>
minikube image load <service>:1.0

cp backend/infra/k8s/<service>/.env.example backend/infra/k8s/<service>/.env
cp backend/infra/k8s/observability/.env.example backend/infra/k8s/observability/.env
kubectl kustomize --load-restrictor LoadRestrictionsNone backend/infra/k8s | kubectl apply -f -

kubectl rollout restart deployment/<service>
kubectl rollout status deployment/<service>
```

- `imagePullPolicy: Never` means `minikube image load` (or building inside
  `minikube docker-env`) is required.
- Secret changes do not restart pods: rollout restart after env changes.
- K8s render/env checks run in pre-push; never commit `backend/infra/k8s/*/.env`.
- In-cluster LGTM uses `emptyDir`, so traces/logs are ephemeral.
- Minikube + host Compose can exhaust the host. Stop host observability first,
  then `minikube start --memory=4096`.

## Tests

- Run targeted tests for the changed service; the full suite belongs in CI.
- Kafka consumers have unit-level guards only; broker-backed produce/consume is
  deferred to the chaos/load phase.
- Do not add per-service `AGENTS.md` files; per-service setup belongs in
  `backend/services/<service>/README.md`.
