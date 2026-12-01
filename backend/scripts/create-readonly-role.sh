#!/usr/bin/env bash
# Creates (or updates) the read-only Postgres role on an EXISTING volume.
#
# `docker-entrypoint-initdb.d` only runs on an empty data directory, so this
# script is the "I already have data" path.
#
# Usage:
#   ./backend/scripts/create-readonly-role.sh salob-db-user
#   ./backend/scripts/create-readonly-role.sh salob-db-food
#
# Requires POSTGRES_READONLY_USER and POSTGRES_READONLY_PASSWORD to be set in
# the container's environment (they come from the service .env via env_file).

set -euo pipefail

CONTAINER="${1:-}"
if [[ -z "$CONTAINER" ]]; then
  echo "usage: $0 <container-name>   (e.g. salob-db-user, salob-db-food)" >&2
  exit 1
fi

if ! docker inspect --format '{{.State.Running}}' "$CONTAINER" 2>/dev/null | grep -q true; then
  echo "error: container '$CONTAINER' is not running" >&2
  exit 1
fi

SUPERUSER="$(docker exec "$CONTAINER" printenv POSTGRES_USER)"
DBNAME="$(docker exec "$CONTAINER" printenv POSTGRES_DB)"
RO_USER="$(docker exec "$CONTAINER" printenv POSTGRES_READONLY_USER || true)"
RO_PASS="$(docker exec "$CONTAINER" printenv POSTGRES_READONLY_PASSWORD || true)"

if [[ -z "$RO_USER" || -z "$RO_PASS" ]]; then
  echo "error: POSTGRES_READONLY_USER / POSTGRES_READONLY_PASSWORD not set in '$CONTAINER'" >&2
  echo "       add them to the service .env and restart the container" >&2
  exit 1
fi

echo "Creating read-only role '$RO_USER' on $DBNAME (via $CONTAINER)..."

docker exec -i "$CONTAINER" psql -v ON_ERROR_STOP=1 --username "$SUPERUSER" --dbname "$DBNAME" <<EOSQL
DO \$\$
BEGIN
  IF NOT EXISTS (SELECT FROM pg_roles WHERE rolname = '${RO_USER}') THEN
    EXECUTE format('CREATE ROLE %I LOGIN NOSUPERUSER NOCREATEDB NOCREATEROLE', '${RO_USER}');
  END IF;
  EXECUTE format('ALTER ROLE %I PASSWORD %L', '${RO_USER}', '${RO_PASS}');
END
\$\$;

GRANT CONNECT ON DATABASE "${DBNAME}" TO "${RO_USER}";
GRANT USAGE ON SCHEMA public TO "${RO_USER}";
GRANT SELECT ON ALL TABLES IN SCHEMA public TO "${RO_USER}";
ALTER DEFAULT PRIVILEGES IN SCHEMA public GRANT SELECT ON TABLES TO "${RO_USER}";
EOSQL

echo "Done. Connect as: postgresql://${RO_USER}:<password>@localhost:<port>/${DBNAME}"
