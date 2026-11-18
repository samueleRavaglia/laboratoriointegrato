#!/usr/bin/env bash
# Crea gli account di prova del portale per gli espositori 2024-2025 (POR-06), tutti con la password
# ARCADE_DEMO_PASSWORD di .env. Da lanciare dopo scripts/carica-dati.sh, che carica espositori e contratti.
# Ripetibile: aggiorna la password degli account di prova, non tocca quelli nati da un contratto.
#
# Uso:   bash scripts/crea-account-prova.sh
# Serve: docker compose up -d, dati caricati, ARCADE_DEMO_PASSWORD in .env (almeno 10 caratteri)
set -euo pipefail
cd "$(dirname "$0")/.."
export MSYS_NO_PATHCONV=1
[ -f .env ] && set -a && . ./.env && set +a
DB_USER="${POSTGRES_USER:-arcade}"
DB_NAME="${POSTGRES_DB:-arcade}"
: "${ARCADE_DEMO_PASSWORD:?Manca ARCADE_DEMO_PASSWORD in .env (vedi .env.example)}"
export ARCADE_DEMO_PASSWORD

docker compose exec -T -e ARCADE_DEMO_PASSWORD db psql -U "$DB_USER" -d "$DB_NAME" -v ON_ERROR_STOP=1 -q -t -A -f - <<'SQL'
\getenv demo_password ARCADE_DEMO_PASSWORD
SELECT 'Account di prova creati o aggiornati: ' || core.crea_account_prova(:'demo_password');
SQL
echo "Username = codice espositore (per esempio ESP042), password = ARCADE_DEMO_PASSWORD."
