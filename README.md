# SaLoB — SG Crowdsourced Price Intelligence

Crowdsourced food prices in Singapore. Users report what they paid; a trust-weighted
confidence algorithm (`WTF`) computes consensus prices and price trends.

**Status:** active development, localhost only.

## Stack

| Layer | Tech |
|---|---|
| Backend | Java 25, Spring Boot 4, Spring Cloud Gateway |
| Services | `user-service` (8082 / gRPC 9092), `food-service` (8083 / gRPC 9093), `ai-service` (8084), `api-gateway` (8081) |
| Data | PostgreSQL + PostGIS, Redis ×3, RabbitMQ, MinIO |
| Frontend | React 19, Vite, TypeScript, TanStack Query, Zustand, Leaflet |
| Contracts | Protobuf (`shared-proto`), springdoc for REST |

See `docs/TECHNICAL.md` for architecture, data flows and algorithms.

## Quick start

```bash
# 1. Env files (each service needs one)
for d in backend/user-service backend/food-service backend/ai-service \
         backend/api-gateway backend/rabbitmq backend/minio; do
  cp "$d/.env.example" "$d/.env"
done

# 2. Infrastructure
(cd backend && docker compose up -d)

# 3. Publish shared gRPC contracts (services resolve this from Maven Local)
(cd backend/shared-proto && ./gradlew publishToMavenLocal)

# 4. Services — order matters (food-service seeds via user-service gRPC)
(cd backend/user-service && SPRING_PROFILES_ACTIVE=dev ./gradlew bootRun)   # terminal 1
(cd backend/food-service && SPRING_PROFILES_ACTIVE=dev ./gradlew bootRun)   # terminal 2
(cd backend/api-gateway && ./gradlew bootRun)                               # terminal 3

# 5. Frontend
(cd frontend && npm install && npm run dev)                                 # http://localhost:3000
```

First seed takes 30–60s per service.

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

## Verify before pushing

```bash
pre-commit run --all-files
```

## Config

Each service reads `.env` via `spring.config.import`. `.env.example` is committed and
contains safe dev defaults; `.env` is gitignored. Missing env vars fail fast — no hidden
defaults.

Optional blanks in `.env.example`: `ONEMAP_API_TOKEN`, `GOOGLE_CLIENT_ID`,
`GOOGLE_CLIENT_SECRET`, `OPENAI_API_KEY`, `DEEPSEEK_API_KEY`. Features degrade gracefully
when absent.

## Principles

1. **Fail fast** — no `${VAR:default}` in YAML.
2. **Exact pins** — no `^`/`~` in npm; Gradle deps locked + checksum-verified.
3. **One owner per dataset** — services never read each other's DB.
4. **Over-engineered on purpose** — a learning project for microservices, gRPC, messaging,
   caching and orchestration.
