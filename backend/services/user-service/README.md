# user-service

Owns users, auth (JWT + Google), WTF scores and the read-only DB role.

- HTTP `:8082`, gRPC `:9092`
- Seeds on `SPRING_PROFILES_ACTIVE=seed`
- Start it before `food-service`, which looks up user IDs over gRPC

## Setup

```bash
cp .env.example .env
```

All lines in `.env.example` are required; development defaults are prefilled.

- `GOOGLE_CLIENT_ID` — required for Google login; the service refuses to start
  if it is blank.
- `JWT_KEY_ALIAS`, `JWT_KEYSTORE_PASSWORD` — JWT signing keystore. A dev keystore
  is committed at `src/main/resources/salob.p12` (alias `salob-key`, default
  password `password`). To regenerate it:

```bash
keytool -genkeypair -alias salob-key -keyalg RSA -keysize 2048 \
  -storetype PKCS12 -keystore src/main/resources/salob.p12 \
  -validity 3650 -storepass "$JWT_KEYSTORE_PASSWORD"
```

Changing the keystore password requires updating `JWT_KEYSTORE_PASSWORD` in
`.env`.

## Run

```bash
SPRING_PROFILES_ACTIVE=seed ./gradlew bootRun
```

## Test

```bash
./gradlew test
```
