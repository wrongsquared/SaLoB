# SaLoB - SG Crowdsourced Price Intelligence Platform

## Workflow
1. **Branch:** Create from `main` as `<prefix>/<name>` (`feature`, `fix`, `docs`, `chore`, ...).
2. **Plan:** Outline approach, files, risks, dependencies.
   a. **ASK BEFORE CODING** — Clarify design, API contracts, data models, etc. upfront to avoid rework.
   b. **API contracts**: springdoc is the source of truth. Read the live spec at `GET /v3/api-docs` on each service (or the committed snapshot in `contracts/<service>/openapi.json`). Don't hand-write specs.
   c. Frontend → `frontend/FRONTEND.md` + `docs/moodboard`. Backend → `backend/BACKEND.md`.
   d. **Parallelism:** Consider whether the plan can use subagents (Task tool) for independent workstreams (e.g. backend + frontend in parallel).
3. **Execute & Iterate:** Implement, diagnose failures, re-execute. Keep security & logging in mind (see sections below).
4. **Document:** Update `docs/roadmap.json` and `docs/TECHNICAL.md` as needed. (`docs/PRD.md` and `docs/ADR.md` no longer exist — code is the source of truth.)
5. **Write Tests:** Unit, integration (Testcontainers), UI (Playwright + screenshots).
   a. Frontend: prefer MSW over live backends (see `frontend/FRONTEND.md` for Playwright + MSW setup).
   b. Seed order: user-service before food-service (gRPC dependency).
   c. Screenshot tests for new screens; `npx playwright test --update-snapshots` for baselines.
6. **Verify:**
   a. Run `pre-commit run --all-files` before commits.
   b. Compile-check: `./gradlew compileJava` per service (publish shared-proto to MavenLocal first).
   c. Type-check: `npx tsc --noEmit` from `frontend/`.
   d. Build verification: `npx vite build` from `frontend/` (catches parse errors `tsc` misses, e.g. from escape sequences in source).
   e. Run dev server, verify UI, then `npx playwright test`.
7. **Commit & PR:**
   a. Pre-commit hooks run automatically on `git commit`.
   b. Scan for secrets (`detect-secrets` baseline in `.secrets.baseline`).
   c. Message format: `type(scope): description`.
   d. PR describes changes, rationale, context.
   e. Use subagent for PR review (quality, architecture, API contract).

## Ports (host)

Services, infra and tools all share the host network namespace in local dev
(`./gradlew bootRun` + `docker compose`), so **every host port must be unique**.
Check this table before adding a service, dependency or tool.

| Component | Host port(s) | Notes |
|---|---|---|
| `frontend` (Vite) | 3000 | `npm run dev` |
| `api-gateway` | 8081 | HTTP |
| `user-service` | 8082 HTTP, 9092 gRPC | |
| `food-service` | 8083 HTTP, 9093 gRPC | |
| `ai-service` | 8084 HTTP, 9091 gRPC | K8s uses `GRPC_PORT=9090` (`backend/k8s/ai-service`) |
| Grafana | 3001 host, 30030 Minikube NodePort | UI (container listens on 3000) |
| Prometheus | 9090 host; ClusterIP `prometheus:9090` in K8s | use `kubectl port-forward` in Minikube |
| Loki | 3100 host; Service `loki:3100` in K8s | HTTP push/query |
| Tempo | 3200 HTTP, 4317 OTLP/gRPC, 4318 OTLP/HTTP | host + in-cluster Service `tempo` |
| kafka-exporter | 9308 | |
| Kafka | 9094 host, 9095 Minikube | host PLAINTEXT 9094; pods use `host.minikube.internal:9095`; `kafka:29092` in-network; controller 9093 is container-internal |
| kafka-ui | 8085 | |
| PostgreSQL | 5433 user, 5434 food | |
| Redis | 6380 gateway, 6381 user, 6382 food | |
| MinIO | 9000 API, 9001 console | |

Observability UIs and exporters (Grafana, Prometheus, Loki, Tempo,
kafka-exporter, kafka-ui) bind to `127.0.0.1` only. Kafka, Postgres, Redis and
MinIO stay on all interfaces because the Minikube workflow reaches them through
`host.minikube.internal`; do not expose those beyond a trusted network.

**Rules**

- Never reuse a host port. Two components listening on the same host port is a
  startup failure (or, worse, one silently serves the other's traffic).
- Prefer unused ranges for new host ports: **8090–8099** (HTTP),
  **9190–9199** (gRPC), **9400–9499** (exporters/tools).
- Container-internal ports can stay conventional; only the `ports:` mapping is
  global. A service may listen on `:9092` inside its container while the host
  maps it to `:9094`.
- When conventions collide (Kafka vs gRPC `9092`, Grafana vs Vite `3000`), move
  the infrastructure/tool port, not an established application port.
- After changing ports, update: `docker-compose.yaml`, the relevant
  `.env.example` (local **and** `backend/k8s`), `README.md`, `docs/TECHNICAL.md`,
  and this table.
- Verify with `ss -ltn` and `(cd backend && docker compose config -q)` before
  claiming success.

## Kubernetes (secondary)

Compose + host `bootRun` is the primary dev path. Minikube is secondary; the
image/rollout workflow and current gaps live in `backend/AGENTS.md`.

- Observability is deployed in-cluster by `backend/k8s/observability`
  (Prometheus, Grafana, Loki, Tempo, kafka-exporter, Promtail). Services send
  OTLP to `http://tempo:4318/v1/traces` and Promtail reads `/var/log/pods`.
- Because shared configs live in `backend/observability`, apply with:
  `kubectl kustomize --load-restrictor LoadRestrictionsNone backend/k8s | kubectl apply -f -`
  (`kubectl apply -k` cannot pass that flag).
- Any port or Compose change must be mirrored in `backend/k8s/*/.env.example`
  and the port table above.
- Render manifests with `python3 scripts/validate_k8s.py`; never commit
  `backend/k8s/*/.env`.

## Deterministic checks

Agents forget; hooks do not. Before claiming done:

- `pre-commit run --all-files`
- `pre-commit run --hook-stage pre-push --all-files` (compile, OpenAPI drift,
  `tsc`, k8s render)
- `(cd backend && docker compose config -q)`
- `python3 scripts/validate_k8s.py`
- `python3 scripts/validate_k8s_env.py`
- targeted tests for every changed service

CI is the final backstop. Do not use `git commit --no-verify` or
`git push --no-verify`.

## Security
- OWASP Top 10 awareness.
- Pin npm packages to exact versions (no `^`/`~`).
- Security headers on all API responses.
- Secrets via env only; never hardcode or log.
- Rate-limit + validate public endpoints.
- Authn/authz server-side; never trust the client.

## Logging
- Log key actions for monitoring; never log secrets.
- Prefer `tail` or `grep -C` over reading full logs.

## Guardrails
- Ask before: undocumented dependency overrides, API breaks, access keys.
- 3-strike rule: stop and request direction.
- No new MD files post-feature; update existing docs.
- Optimistic UI for user actions (show success immediately, revert on error).

## Backend DTOs
- Java records are positional — field order changes constructor parameter order. Update builder calls accordingly.
