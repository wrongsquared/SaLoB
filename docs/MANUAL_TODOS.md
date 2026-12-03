# Manual TODO — needs desktop access

> Temporary file. Delete once done.

## 1. Add the new env vars to your real `.env` files

`.env` is gitignored, so this could not be committed.

Add to **both** `backend/services/user-service/.env` and `backend/services/food-service/.env`:

```
KAFKA_BOOTSTRAP_SERVERS=localhost:9094
POSTGRES_READONLY_USER=salob_ro
POSTGRES_READONLY_PASSWORD=<pick-a-value>
```

`KAFKA_BOOTSTRAP_SERVERS` is mandatory — startup fails fast without it.
Kafka's host listener moved to **9094** because **9092** is user-service gRPC.
`RABBITMQ_*` lines can be deleted.

Add to `backend/services/ai-service/.env`:

```
GRPC_PORT=9091
```

Prometheus owns host `:9090`, which is the gRPC starter's default, so ai-service
needs an explicit port. (K8s keeps `GRPC_PORT=9090`.)

Copy the Grafana admin credentials:

```bash
cp backend/infra/observability/.env.example backend/infra/observability/.env
```

Then restart the DB containers so the vars reach them:

```bash
cd backend && docker compose up -d postgres_user postgres_food
```

## 2. Create the role on your EXISTING volumes

`docker-entrypoint-initdb.d` only runs on an empty data directory:

```bash
./backend/scripts/create-readonly-role.sh salob-db-user
./backend/scripts/create-readonly-role.sh salob-db-food
```

## 3. Backfill the Kafka inbox column (existing user DB only)

The Kafka migration added `processed_events.event_type NOT NULL`. Hibernate
cannot add a NOT NULL column to a table that already has rows, so an existing
user-service DB fails at startup with
`column "event_type" ... contains null values`. Backfill it once:

```bash
docker exec -it salob-db-user sh -c \
  'psql -U "$POSTGRES_USER" -d "$POSTGRES_DB" -c "
    ALTER TABLE processed_events ADD COLUMN IF NOT EXISTS event_type varchar(255);
    UPDATE processed_events SET event_type = '"'"'legacy'"'"' WHERE event_type IS NULL;
    ALTER TABLE processed_events ALTER COLUMN event_type SET NOT NULL;"'
```

(A fresh volume creates the table correctly.)

## 4. Verify the read-only role

```bash
docker exec -it salob-db-user psql -U salob_ro -d db_user_name
# SELECT 1;                     -- works
# CREATE TABLE nope (id int);   -- MUST fail with permission denied
```

## 5. Delete this file

```bash
rm docs/MANUAL_TODOS.md
```
