#!/usr/bin/env bash
# Crea o aggiorna le utenze con login del database (F-20, DIR-03): "powerbi", sola lettura sulle viste mart,
# e "arcade_api", l'utenza dell'API Spring Boot (COM-06).
# Le password stanno in .env (mai in Git). I ruoli e i permessi li applica Flyway da db/permissions/.
#
# Uso:   bash scripts/crea-utenti-db.sh
# Serve: docker compose up -d (database avviato e migrazioni applicate), POWERBI_DB_PASSWORD e API_DB_PASSWORD in .env
set -euo pipefail
cd "$(dirname "$0")/.."
export MSYS_NO_PATHCONV=1

[ -f .env ] && set -a && . ./.env && set +a
DB_USER="${POSTGRES_USER:-arcade}"
DB_NAME="${POSTGRES_DB:-arcade}"
: "${POWERBI_DB_PASSWORD:?Manca POWERBI_DB_PASSWORD in .env (vedi .env.example)}"
: "${API_DB_PASSWORD:?Manca API_DB_PASSWORD in .env (vedi .env.example)}"

docker compose up -d --wait db >/dev/null
docker compose run --rm flyway >/dev/null   # ruoli di gruppo e permessi aggiornati prima delle utenze

docker compose exec -T db psql -U "$DB_USER" -d "$DB_NAME" -v ON_ERROR_STOP=1 -q \
    -v powerbi_password="$POWERBI_DB_PASSWORD" -v api_password="$API_DB_PASSWORD" -f - < scripts/sql/crea-utenti.sql
