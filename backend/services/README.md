# Backend services

Four deployable Spring Boot services plus shared gRPC contracts.

| Service | HTTP | gRPC | Dev profile | Setup |
|---|---|---|---|---|
| `api-gateway` | 8081 | — | — | [README](api-gateway/README.md) |
| `user-service` | 8082 | 9092 | seeds | [README](user-service/README.md) |
| `food-service` | 8083 | 9093 | seeds (after user-service) | [README](food-service/README.md) |
| `ai-service` | 8084 | 9091 | — | [README](ai-service/README.md) |

Shared protobuf contracts live in `../libs/shared-proto` (publish with
`./gradlew publishToMavenLocal` before compiling a service).

## Run

Backend only, from `backend/`:

```bash
python3 run.py          # all four services
python3 run.py --seed   # seed profile for user- and food-service
```

One service:

```bash
cd backend/services/<service>
SPRING_PROFILES_ACTIVE=seed ./gradlew bootRun   # user-service / food-service
./gradlew bootRun                               # ai-service / api-gateway
```

## Environment

Each service reads `.env` from its own directory (`spring.config.import`). Copy
the example once:

```bash
cd backend/services/<service>
cp .env.example .env
```

Every `${VAR}` in `application*.yaml` must be present and non-blank.
`RequiredEnvGuard` runs automatically at startup — you do not call it. If a
value is missing or blank, startup fails with a checklist listing every affected
key; copy `.env.example` to `.env`, fill those lines, and start again. External
keys (Google login, OneMap, Google Places, DeepSeek) are required too.

Never commit `.env`.
