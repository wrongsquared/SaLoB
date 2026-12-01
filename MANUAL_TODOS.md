# Manual TODO — needs desktop access

> Temporary file. Delete once done.

## 1. Add the read-only role vars to your real `.env` files

`.env` is gitignored, so this could not be committed. Add to **both**:

- `backend/user-service/.env`
- `backend/food-service/.env`

```
POSTGRES_READONLY_USER=salob_ro
POSTGRES_READONLY_PASSWORD=<pick-a-value>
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
