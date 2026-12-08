# food-service

Owns eateries, foods and food entries; publishes Kafka events for WTF
recalculation.

- HTTP `:8083`, gRPC `:9093`
- Seeds on `SPRING_PROFILES_ACTIVE=seed`, after `user-service` is up (user IDs
  come over gRPC)

## Setup

```bash
cp .env.example .env
```

All lines are required; development defaults are prefilled.

- `ONEMAP_EMAIL`, `ONEMAP_PASSWORD` — required for OneMap search/seeding
  (<https://www.onemap.gov.sg/apidoc/>); the service refuses to start if blank.
- `GOOGLE_PLACES_API_KEY` — required for Google Places lookups; the service
  refuses to start if blank.
- `USER_SERVICE_GRPC_ADDRESS` — must point at a running `user-service` for
  seeding.

## Run

```bash
SPRING_PROFILES_ACTIVE=seed ./gradlew bootRun
```

## Test

```bash
./gradlew test
```
