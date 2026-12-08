# ai-service

Chat/SSE service backed by DeepSeek, plus food verification helpers.

- HTTP `:8084`, gRPC `:9091` (K8s uses `GRPC_PORT=9090`)
- No seed profile; does not seed

## Setup

```bash
cp .env.example .env
```

- `DEEPSEEK_API_KEY` — **required**. Create one at
  <https://platform.deepseek.com/>. The service refuses to start if it is blank.
- `FOOD_SERVICE_GRPC_ADDRESS` — must point at a running `food-service` for food
  lookups.

## Run

```bash
./gradlew bootRun
```

## Test

```bash
./gradlew test
```
