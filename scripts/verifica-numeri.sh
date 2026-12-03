#!/usr/bin/env bash
# «I numeri tornano» (DIR-09): confronta quello che mostrano cruscotto e portale, letto dall'API come fanno le
# pagine, con le viste mart, che sono quelle che legge Power BI. Alla fine stampa i numeri da cercare nel report.
# Dettagli in docs/testing/verifica-numeri.md.
#
#   bash scripts/verifica-numeri.sh        esce con errore se un solo numero è diverso
#
# Serve: docker compose up -d, dati caricati (scripts/carica-dati.sh), account di prova
# (scripts/crea-account-prova.sh), ARCADE_DEMO_PASSWORD in .env. Solo Docker: lo script Python gira in un container.
set -euo pipefail
cd "$(dirname "$0")/.."
export MSYS_NO_PATHCONV=1

[ -f .env ] && set -a && . ./.env && set +a
: "${ARCADE_DEMO_PASSWORD:?Manca ARCADE_DEMO_PASSWORD in .env (vedi .env.example)}"
export ARCADE_DEMO_PASSWORD

# i valori delle viste mart, in un solo JSON che passa allo script
docker compose exec -T db psql -U "${POSTGRES_USER:-arcade}" -d "${POSTGRES_DB:-arcade}" \
    -v ON_ERROR_STOP=1 -q -t -A -f - < scripts/verifica/valori_mart.sql |
docker run --rm -i --add-host=host.docker.internal:host-gateway -e ARCADE_DEMO_PASSWORD \
    -e ARCADE_API="${ARCADE_API:-http://host.docker.internal:8081/api}" \
    -v "$(pwd -W 2>/dev/null || pwd):/repo:ro" -w /repo python:3.12.8-slim python scripts/verifica/confronta.py
