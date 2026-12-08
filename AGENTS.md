# SaLoB - SG Crowdsourced Price Intelligence Platform

## Workflow

1. Branch from `main`: `<type>/<name>` (`feature`, `fix`, `docs`, `chore`).
2. Plan first. Ask before coding if the design, API contract or data model is unclear.
3. Implement. Use the `/tasks` commands for tasks and delete them when done; update `docs/GOTCHAS.md` when behaviour or known traps change.
4. Commit as `type(scope): description`; let the hooks run.
5. PR: what changed, why, and the risks. Get a review.

Domain rules:

- Frontend: `frontend/FRONTEND.md`
- Backend: `backend/BACKEND.md`
- Agent guardrails: `backend/AGENTS.md`, `frontend/AGENTS.md`
- Service setup (env, external keys, run/test): `backend/services/<service>/README.md`
- API: springdoc is the source. Read `/v3/api-docs` or `contracts/<service>-openapi.json`; never hand-write specs.

## Task management

Manage tasks with the `/tasks` commands (or `python3 scripts/tasks.py --help`).
Every task has a `feature` category; list only what you need with
`--feature <name>`, `--priority <level>` or `--status <status>`, and use
`python3 scripts/tasks.py features` to discover categories. Finished tasks are
removed, not kept as `done`. Do not read or edit `docs/tasks.json` directly; it
is blocked in the OpenCode config.

## Ports (host)

Services, infra and tools share the host network namespace in local dev
(`./gradlew bootRun` + `docker compose`). Host ports are global.

| Component | Host port(s) | Notes |
|---|---|---|
| `frontend` (Vite) | 3000 | `npm run dev` |
| `api-gateway` | 8081 | HTTP |
| `user-service` | 8082 HTTP, 9092 gRPC | |
| `food-service` | 8083 HTTP, 9093 gRPC | |
| `ai-service` | 8084 HTTP, 9091 gRPC | K8s uses `GRPC_PORT=9090` (`backend/infra/k8s/ai-service`) |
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

Use a free port and update every copy: `docker-compose.yaml`, the local and
`backend/infra/k8s` `.env.example` files, `README.md`, `docs/GOTCHAS.md`, and this
table. Check with `ss -ltn` and `(cd backend && docker compose config -q)`.

Observability UIs/exporters bind to `127.0.0.1`. Kafka, Postgres, Redis and
MinIO stay on all interfaces for the Minikube workflow; keep them on a trusted
network.

## Kubernetes

Compose + host `bootRun` is the primary dev path. Minikube is secondary; see
`backend/AGENTS.md` and `backend/infra/k8s/`.

## Checks

Hooks are the source of truth. Do not bypass them:

- pre-commit runs on commit.
- pre-push runs compile, OpenAPI/Zod drift, K8s render/env and `tsc`.
- Before claiming done, run both stages:
  `pre-commit run --all-files` and
  `pre-commit run --hook-stage pre-push --all-files`.
  Then run targeted tests for changed services and Playwright for UI changes.

CI is the final backstop.

## Security

- OWASP basics; authn/authz server-side; never trust the client.
- Secrets via env only; never hardcode or log them.
- Pin npm packages to exact versions (no `^`/`~`).
- Log key actions; read logs with `tail` or `grep -C`, not whole files.

## Guardrails

- Ask before breaking APIs, using access keys, or overriding dependencies
  without a documented reason.
- 3-strike rule: stop and ask.
- No new Markdown files after a feature; update existing docs.
- Optimistic UI for user actions; revert on error.
