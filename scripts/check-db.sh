#!/usr/bin/env bash
# Verifica che lo schema si costruisca da zero e che i test SQL passino.
# Ricrea un database temporaneo, applica come Flyway (prima db/migrations in ordine di versione,
# poi le ripetibili di db/views e db/permissions in ordine alfabetico) ed esegue db/tests.
#
# Uso:   bash scripts/check-db.sh
# Serve: psql e un PostgreSQL raggiungibile. Variabili: PGHOST, PGPORT, PGUSER, PGPASSWORD
#        (default: localhost, 5432, arcade, arcade_dev: quelli di docker compose).
set -euo pipefail
cd "$(dirname "$0")/.."

export PGHOST="${PGHOST:-localhost}" PGPORT="${PGPORT:-5432}" PGUSER="${PGUSER:-arcade}" PGPASSWORD="${PGPASSWORD:-arcade_dev}"
DB="arcade_check_$$"

# --- controlli sui nomi dei file ---------------------------------------------------------------
bad=$(find db/migrations -maxdepth 1 -type f -name '*.sql' ! -regex '.*/V[0-9]+__[A-Za-z0-9_]+\.sql' || true)
[ -z "$bad" ] || { echo "Nome migrazione non valido (atteso V<n>__descrizione.sql):"; echo "$bad"; exit 1; }
dups=$(find db/migrations -maxdepth 1 -type f -name 'V*.sql' | sed -E 's#.*/V([0-9]+)__.*#\1#' | sort -n | uniq -d || true)
[ -z "$dups" ] || { echo "Versione migrazione duplicata: $dups"; exit 1; }
bad=$(find db/views db/permissions -maxdepth 1 -type f -name '*.sql' ! -regex '.*/R__[A-Za-z0-9_]+\.sql' || true)
[ -z "$bad" ] || { echo "Nome ripetibile non valido (atteso R__<nn>_nome.sql):"; echo "$bad"; exit 1; }

# --- database temporaneo -----------------------------------------------------------------------
psql -v ON_ERROR_STOP=1 -q -d postgres -c "CREATE DATABASE $DB"
trap 'psql -q -d postgres -c "DROP DATABASE IF EXISTS $DB" >/dev/null 2>&1 || true' EXIT

run() { echo "  $1"; psql -v ON_ERROR_STOP=1 -q -d "$DB" -f "$1" >/dev/null; }

echo "Migrazioni:"
for f in $(find db/migrations -maxdepth 1 -type f -name 'V*.sql' | sort -V); do run "$f"; done

echo "Viste e permessi:"
for f in $(find db/views db/permissions -maxdepth 1 -type f -name 'R__*.sql' | awk -F/ '{print $NF" "$0}' | sort | cut -d' ' -f2-); do run "$f"; done

echo "Test:"
n=0
for f in $(find db/tests -maxdepth 1 -type f -name 't*.sql' | sort); do run "$f"; n=$((n+1)); done

echo "OK: database ricostruito da zero, $n test superati."
