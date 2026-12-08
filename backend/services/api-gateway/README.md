# api-gateway

Spring Cloud Gateway: routes `/api/**`, relays JWTs and rate-limits via Redis.

- HTTP `:8081`
- No seed profile; no database

## Setup

```bash
cp .env.example .env
```

All lines are required; development defaults are prefilled.

- `JWK_SET_URI` — must point at `user-service`'s JWKS endpoint
  (`http://localhost:8082/.well-known/jwks.json`).
- `USER_SERVICE_URI`, `FOOD_SERVICE_URI`, `AI_SERVICE_URI` — upstream service
  base URLs.
- `REDIS_*` — rate-limit token bucket.

## Run

```bash
./gradlew bootRun
```

## Test

```bash
./gradlew test
```
