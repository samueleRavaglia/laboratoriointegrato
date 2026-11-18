#!/usr/bin/env bash
# Imposta o cambia la password di un account espositore del portale (POR-06).
# L'account esiste gia': lo crea POST /api/contratti quando arriva il contratto, senza password.
# La password si scrive da tastiera (non compare a schermo ne' nella cronologia dei comandi) e nel database
# finisce solo come hash BCrypt, calcolato da core.imposta_password_espositore().
#
# Uso:   bash scripts/imposta-password-espositore.sh ESP042
# Serve: docker compose up -d (database avviato e migrazioni applicate)
set -euo pipefail
cd "$(dirname "$0")/.."
export MSYS_NO_PATHCONV=1
[ -f .env ] && set -a && . ./.env && set +a
DB_USER="${POSTGRES_USER:-arcade}"
DB_NAME="${POSTGRES_DB:-arcade}"

CODICE="${1:-}"
[[ "$CODICE" =~ ^[Ee][Ss][Pp][0-9]{3,}$ ]] || { echo "Uso: bash scripts/imposta-password-espositore.sh ESP042"; exit 1; }

read -r -s -p "Nuova password per $CODICE (almeno 10 caratteri): " ARCADE_NUOVA_PASSWORD; echo
read -r -s -p "Ripeti la password: " CONFERMA; echo
[ "$ARCADE_NUOVA_PASSWORD" = "$CONFERMA" ] || { echo "Le due password non coincidono."; exit 1; }
export ARCADE_NUOVA_PASSWORD

# La password passa al container come variabile d'ambiente (non come argomento visibile nell'elenco dei processi)
# e psql la legge con \getenv.
docker compose exec -T -e ARCADE_NUOVA_PASSWORD db psql -U "$DB_USER" -d "$DB_NAME" -v ON_ERROR_STOP=1 -q \
    -v codice="$CODICE" -f - <<'SQL'
\getenv nuova_password ARCADE_NUOVA_PASSWORD
\o /dev/null
SELECT core.imposta_password_espositore(:'codice', :'nuova_password');
SQL
echo "Password impostata per $CODICE: ora puo' entrare nel portale con POST /api/auth/login."
