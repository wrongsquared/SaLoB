# Manual TODO — needs desktop access

> Temporary file. Delete once done.

## 1. Add the new env vars to your real `.env` files

`.env` is gitignored, so this could not be committed. Add to **both**
`backend/user-service/.env` and `backend/food-service/.env`:

```
KAFKA_BOOTSTRAP_SERVERS=localhost:9092
POSTGRES_READONLY_USER=salob_ro
POSTGRES_READONLY_PASSWORD=<pick-a-value>
```

`KAFKA_BOOTSTRAP_SERVERS` is now mandatory — startup fails fast without it.
`RABBITMQ_*` lines can be deleted.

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

## 3. Verify it is actually read-only

```bash
docker exec -it salob-db-user psql -U salob_ro -d db_user_name
# SELECT 1;                     -- works
# CREATE TABLE nope (id int);   -- MUST fail with permission denied
```

## 4. Delete this file

```bash
rm MANUAL_TODOS.md
```
