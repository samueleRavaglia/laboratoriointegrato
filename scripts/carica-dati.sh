#!/usr/bin/env bash
# Runner di caricamento (docs/architettura.md, D3): un comando, rilanciabile da zero.
#   1. database e migrazioni aggiornati (docker compose, Flyway)
#   2. Excel del commerciale -> un CSV per foglio in data/export/ (container "extract")
#   3. COPY dei file in staging, poi gli SQL numerati di etl/sql/ in ordine, in UNA transazione:
#      se un passo fallisce il database resta com'era prima del caricamento.
# L'esito (righe lette/accettate/scartate, anomalie, riconciliazione) va a video e in etl/reports/.
#
# Uso:   bash scripts/carica-dati.sh
# Serve: Docker Desktop e i file del kickoff in data/raw/ (nomi in data/README.md).
set -euo pipefail
cd "$(dirname "$0")/.."
export MSYS_NO_PATHCONV=1   # Git Bash su Windows: non tradurre i percorsi /data/... del container

[ -f .env ] && set -a && . ./.env && set +a
DB_USER="${POSTGRES_USER:-arcade}"
DB_NAME="${POSTGRES_DB:-arcade}"

FILES=(ARCADE_Commerciale.xlsx biglietteria_2024.csv biglietteria_2025.csv tornelli_2024.csv tornelli_2025.csv
       visite_stand_2025.csv contatti_stand_2025.csv)
for f in "${FILES[@]}"; do
    [ -f "data/raw/$f" ] || { echo "Manca data/raw/$f: copia i file del kickoff (data/README.md)"; exit 1; }
done

echo "1/3 Database e migrazioni"
docker compose up -d --wait db >/dev/null
docker compose run --rm flyway >/dev/null

echo "2/3 Excel -> CSV"
docker compose --profile etl run --rm --build extract /data/raw/ARCADE_Commerciale.xlsx /data/export commerciale

echo "3/3 Staging e trasformazioni"
mkdir -p etl/reports
report="etl/reports/caricamento_$(date +%Y%m%d_%H%M%S).txt"
{
    echo "SET TIME ZONE 'Europe/Rome';"
    for dir in etl/staging etl/sql/01_normalize etl/sql/02_validate etl/sql/03_transform etl/sql/04_report; do
        for f in $(find "$dir" -maxdepth 1 -type f -name '*.sql' | sort); do
            echo "\\echo '  $f'"
            cat "$f"
            echo
        done
    done
} | docker compose exec -T db psql -U "$DB_USER" -d "$DB_NAME" -v ON_ERROR_STOP=1 --single-transaction -q -f - \
  | tee "$report"

echo "Esito salvato in $report"
