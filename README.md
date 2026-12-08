# SaLoB — SG Crowdsourced Price Intelligence

Crowdsourced food prices in Singapore. Users report what they paid; a trust-weighted
confidence algorithm (`WTF`) computes consensus prices and price trends.

**Status:** active development, localhost only.

## Stack

| Layer | Tech |
|---|---|
| Backend | Java 25, Spring Boot 4, Spring Cloud Gateway |
| Services | `user-service` (8082 / gRPC 9092), `food-service` (8083 / gRPC 9093), `ai-service` (8084), `api-gateway` (8081) |
| Data | PostgreSQL + PostGIS, Redis ×3, Kafka, MinIO |
| Observability | Prometheus, Grafana, Loki + Promtail, Tempo, kafka-exporter |
| Frontend | React 19, Vite, TypeScript, TanStack Query, Zustand, Leaflet |
| Contracts | Protobuf (`shared-proto`), springdoc for REST |

## Task management

Work is tracked in `docs/tasks.json`; use `python3 scripts/tasks.py --help`
(or the `/tasks` commands). Tasks are grouped by `feature`; fetch only what you
need with `--feature <name>` or `--priority <level>`, and run
`python3 scripts/tasks.py features` to discover categories. Finished tasks are
removed, not kept as "done".

See `docs/GOTCHAS.md` for non-obvious traps. The code and `contracts/` are the
source of truth.

## Quick start

```bash
# 1. Env files (each service needs one)
for d in backend/services/user-service backend/services/food-service backend/services/ai-service \
         backend/services/api-gateway backend/infra/minio backend/infra/observability; do
  cp "$d/.env.example" "$d/.env"
done

# 2. Infrastructure
(cd backend && docker compose up -d)

# 3. Publish shared gRPC contracts (services resolve this from Maven Local)
(cd backend/libs/shared-proto && ./gradlew publishToMavenLocal)

# 4. Services — order matters (food-service seeds via user-service gRPC)
(cd backend/services/user-service && SPRING_PROFILES_ACTIVE=seed ./gradlew bootRun)  # terminal 1
(cd backend/services/food-service && SPRING_PROFILES_ACTIVE=seed ./gradlew bootRun)  # terminal 2
(cd backend/services/api-gateway && ./gradlew bootRun)                               # terminal 3

# 5. Frontend
(cd frontend && npm install && npm run dev)                                 # http://localhost:3000
```

First seed takes 30–60s per service. For per-service setup (external API keys,
JWT keystore, run/test commands) see `backend/services/README.md`;
`python3 scripts/boot_all.py --seed` starts everything with the seed profile.

## Observability

`docker compose up -d` also starts Prometheus, Grafana, Loki, Promtail, Tempo and
kafka-exporter.

| UI | URL | Notes |
|---|---|---|
| Grafana | http://localhost:3001 | admin credentials from `backend/infra/observability/.env` |
| Prometheus | http://localhost:9090 | targets: Status → Targets |
| Tempo | http://localhost:3200 | OTLP HTTP ingest on `:4318` |
| Loki | http://localhost:3100 | logs |
| Kafka UI | http://localhost:8085 | topics, groups, messages |
| kafka-exporter | http://localhost:9308/metrics | consumer lag |

Open **Dashboards → SaLoB → SaLoB Observability** for scrape health, HTTP rate and
p95, 5xx rate, JVM heap/GC, DB pool, and **Kafka consumer lag**. Use **Explore**:
Tempo for traces, Loki for logs (log lines link to their trace ID).

Every service exports:

- metrics at `/actuator/prometheus` on its HTTP port (Prometheus scrapes
  `host.docker.internal`, because services run on the host);
- OTLP traces to `http://localhost:4318/v1/traces` (Tempo);
- ECS JSON logs to `backend/services/<service>/logs/<service>.log`, shipped by
  Promtail.

A `POST /api/food-entries/submit` trace spans the food-service HTTP request, the
Kafka `wtf.entry.created send` producer span, and the user-service
`wtf.entry.created process` consumer span.

Port notes: Kafka's host listener is **9094** (9092 is user-service gRPC);
Prometheus owns **9090**, so ai-service gRPC is **9091**. Promtail is upstream
EOL — Grafana Alloy is the successor if this outgrows dev.

All observability UIs and exporters are bound to `127.0.0.1` only. Grafana's
example credentials are dev-only; change them in `backend/infra/observability/.env`
if you ever widen the bind address.

## Testing

```bash
# Backend
cd backend/<service> && ./gradlew test        # unit
./gradlew compileJava                         # compile check

# Frontend (from frontend/)
npx tsc --noEmit
npx vite build
npx playwright test
```

Frontend tests use MSW — no backend required.

## Kubernetes (Minikube, secondary)

Compose + host `bootRun` is the primary workflow. The Minikube path is:

```bash
# 1. Jar + image per service (context = service directory)
(cd backend/services/user-service && ./gradlew bootJar)
docker build -t user-service:1.0 backend/services/user-service

# 2. Make the image visible to the Minikube node
minikube image load user-service:1.0

# 3. Secrets + manifests
cp backend/infra/k8s/user-service/.env.example backend/infra/k8s/user-service/.env
cp backend/infra/k8s/observability/.env.example backend/infra/k8s/observability/.env
# Shared Loki/Tempo/Grafana configs live in backend/infra/observability, so kustomize
# needs the load-restrictor flag. `kubectl apply -k` does not expose it.
kubectl kustomize --load-restrictor LoadRestrictionsNone backend/infra/k8s | kubectl apply -f -

# 4. Static :1.0 tag -> force a new pod
kubectl rollout restart deployment/user-service
kubectl rollout status deployment/user-service

# 5. Grafana
minikube service grafana
# or: http://$(minikube ip):30030
```

Notes:

- `imagePullPolicy: Never` means `docker build` alone is not enough for
  Minikube; use `minikube image load` or build inside `minikube docker-env`.
- Applying manifests updates Secrets but does not restart pods; restart the
  deployment after `.env` changes.
- Kafka exposes a Minikube listener on `host.minikube.internal:9095`; host-run
  services use `localhost:9094`.
- The in-cluster stack lives in `backend/infra/k8s/observability`: Prometheus,
  Grafana, Loki, Tempo, kafka-exporter and a Promtail DaemonSet. Services send
  OTLP to `http://tempo:4318/v1/traces`; Promtail reads `/var/log/pods`.
  Storage is `emptyDir` (ephemeral), which is fine for Minikube but not
  durable. See `backend/AGENTS.md` and the Observability section above.
- Minikube + the host Compose stack is heavy. For a K8s run, stop the host
  observability containers and give Minikube enough memory:
  `(cd backend && docker compose stop grafana prometheus loki tempo promtail kafka-exporter)`
  and `minikube start --memory=4096`.

## Verify before pushing

```bash
pre-commit run --all-files
```

## Config

Each service reads `.env` via `spring.config.import`. `.env.example` is committed and
contains safe dev defaults; `.env` is gitignored. `RequiredEnvGuard` runs
automatically and fails startup with a checklist of missing or blank keys; fill
them in and restart.

Required external keys: `DEEPSEEK_API_KEY` (ai-service), `ONEMAP_EMAIL`,
`ONEMAP_PASSWORD` and `GOOGLE_PLACES_API_KEY` (food-service), `GOOGLE_CLIENT_ID`
(user-service). All must be non-blank; `cp .env.example .env` provides the
lines. See `backend/services/README.md`.

## Principles

1. **Fail fast** — no `${VAR:default}` in YAML.
2. **Exact pins** — no `^`/`~` in npm; Gradle deps locked + checksum-verified.
3. **One owner per dataset** — services never read each other's DB.
4. **Over-engineered on purpose** — a learning project for microservices, gRPC, messaging,
   caching and orchestration.
