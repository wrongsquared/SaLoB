#!/bin/sh
# Creates a read-only role during first-time database initialisation.
#
# IMPORTANT: PostgreSQL only runs /docker-entrypoint-initdb.d scripts when the
# data directory is EMPTY. On an existing volume this file does nothing — use
# backend/scripts/create-readonly-role.sh instead.
set -e

# Never abort database initialisation if the tooling role is not configured:
# a non-zero exit here permanently breaks first boot on a fresh volume.
if [ -z "${POSTGRES_READONLY_USER:-}" ] || [ -z "${POSTGRES_READONLY_PASSWORD:-}" ]; then
	echo "readonly role: skipped (POSTGRES_READONLY_USER/PASSWORD not set)"
	exit 0
fi

psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname "$POSTGRES_DB" <<-EOSQL
	CREATE ROLE "${POSTGRES_READONLY_USER}" LOGIN PASSWORD '${POSTGRES_READONLY_PASSWORD}'
		NOSUPERUSER NOCREATEDB NOCREATEROLE NOINHERIT;
	GRANT CONNECT ON DATABASE "${POSTGRES_DB}" TO "${POSTGRES_READONLY_USER}";
	GRANT USAGE ON SCHEMA public TO "${POSTGRES_READONLY_USER}";
	GRANT SELECT ON ALL TABLES IN SCHEMA public TO "${POSTGRES_READONLY_USER}";
	ALTER DEFAULT PRIVILEGES IN SCHEMA public
		GRANT SELECT ON TABLES TO "${POSTGRES_READONLY_USER}";
EOSQL
