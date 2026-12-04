#!/bin/bash
set -euo pipefail

# psql variables quote passwords as SQL literals rather than interpolating SQL text.
psql --username "$POSTGRES_USER" --dbname postgres --set ON_ERROR_STOP=1 \
  --set app_password="$APP_DB_PASSWORD" \
  --set keycloak_password="$KEYCLOAK_DB_PASSWORD" <<'SQL'
CREATE ROLE ontoaxis LOGIN PASSWORD :'app_password';
CREATE ROLE keycloak LOGIN PASSWORD :'keycloak_password';
CREATE DATABASE ontoaxis OWNER ontoaxis;
CREATE DATABASE keycloak OWNER keycloak;
REVOKE ALL ON DATABASE ontoaxis FROM PUBLIC;
REVOKE ALL ON DATABASE keycloak FROM PUBLIC;
SQL
