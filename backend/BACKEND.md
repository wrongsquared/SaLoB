# Backend Guidelines

## Structure

- Deployable services live under `backend/services/` (one folder each:
  `api-gateway`, `food-service`, `user-service`, `ai-service`); keep boundaries
  strict. Each folder has a `README.md` with setup, env requirements and
  run/test commands.
- Shared contracts live in `backend/libs/shared-proto`; do not share business
  logic across services.
- Infrastructure and tooling live under `backend/infra/` (`k8s`, `observability`,
  `minio`, `k6`).

## Build & Run

- Use the Gradle wrapper (`./gradlew`) per service.
- Keep Dockerfiles in sync with the service build.
- Local infra dependencies belong in `backend/docker-compose.yaml`.

## Seeding Order (Critical)

Services have a hard seeding dependency through gRPC:

1. Start infra: `docker compose up -d`.
2. Create `.env` files: `cp .env.example .env` in each service directory.
3. Seed `user-service` first with `SPRING_PROFILES_ACTIVE=seed ./gradlew bootRun`
   — it creates roles and users.
4. Seed `food-service` second with `SPRING_PROFILES_ACTIVE=seed ./gradlew bootRun`
   — it looks up user IDs via gRPC, then seeds eateries, foods, entries, votes
   and flags.
5. Start `api-gateway` with `./gradlew bootRun` (no seed data).

Food-service seeding before user-service will fail because there are no user IDs
to reference.

## APIs & DTOs

- Validate input at the service boundary.
- Keep API changes backward compatible; ask before breaking changes.
- HTTP DTOs carry `@Schema(requiredMode = ..., types = ...)` so springdoc emits
  the right required/nullable shape. The generated contract is
  `contracts/<service>-openapi.json`; never hand-write it.
- Java records are positional: changing field order changes constructor calls.
  Update builders and callers.

## Config & Security

- Config via env; never commit secrets. `RequiredEnvGuard` fails startup with a
  checklist of missing/blank `${VAR}`s. Keep its `REQUIRED` list in sync with
  `application*.yaml`; the guard test enforces this.
- Enforce authn/authz server-side.
- Security headers and rate limiting belong at the edge/gateway, not in each
  controller.

## Infrastructure

- Kubernetes manifests live in `backend/infra/k8s/`; keep changes declarative.
