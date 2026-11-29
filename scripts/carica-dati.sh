#!/usr/bin/env bash
# Runner di caricamento (docs/architettura.md, D3): un comando, rilanciabile da zero.
#   1. database e migrazioni aggiornati (docker compose, Flyway)
#   2. Excel del commerciale -> un CSV per foglio in data/export/ (container "extract"), se e' nel caricamento
#   3. COPY dei file in staging, poi gli SQL numerati di etl/sql/ in ordine, in UNA transazione:
#      se un passo fallisce il database resta com'era prima del caricamento.
# L'esito (righe lette/accettate/scartate, anomalie, riconciliazione) va a video e in etl/reports/.
#
# Uso:
#   bash scripts/carica-dati.sh            tutte le edizioni: i file del kickoff (2024, 2025) sono obbligatori,
#                                          quelli del 2026 si caricano se sono in data/raw/
#   bash scripts/carica-dati.sh 2026       solo i file del 2026 (F-17): 2024 e 2025 restano come sono,
#                                          i dati arrivati dall'API non si toccano mai
#   bash scripts/carica-dati.sh 2025 2026  piu' edizioni insieme
# Serve: Docker Desktop e i file in data/raw/ (nomi in data/README.md).
set -euo pipefail
cd "$(dirname "$0")/.."
export MSYS_NO_PATHCONV=1   # Git Bash su Windows: non tradurre i percorsi /data/... del container

[ -f .env ] && set -a && . ./.env && set +a
DB_USER="${POSTGRES_USER:-arcade}"
DB_NAME="${POSTGRES_DB:-arcade}"

# File che il runner sa leggere, con l'edizione a cui appartengono. L'Excel del commerciale contiene i contratti
# 2024 e 2025 e le anagrafiche: si carica intero quando c'e' una delle due edizioni.
# Una nuova edizione richiede: tabelle di staging (migrazione), COPY in etl/staging, ramo UNION in 01_normalize.
FILE_EDIZIONE=(
    "biglietteria_2024.csv:2024"   "tornelli_2024.csv:2024"
    "biglietteria_2025.csv:2025"   "tornelli_2025.csv:2025"
    "visite_stand_2025.csv:2025"   "contatti_stand_2025.csv:2025"
    "ARCADE_Commerciale.xlsx:2024" "ARCADE_Commerciale.xlsx:2025"
    "biglietteria_2026.csv:2026"   "tornelli_2026.csv:2026"
)
EDIZIONI_NOTE="2024 2025 2026"
KICKOFF=(ARCADE_Commerciale.xlsx biglietteria_2024.csv biglietteria_2025.csv tornelli_2024.csv tornelli_2025.csv
         visite_stand_2025.csv contatti_stand_2025.csv)

if [ $# -eq 0 ]; then
    for f in "${KICKOFF[@]}"; do
        [ -f "data/raw/$f" ] || { echo "Manca data/raw/$f: copia i file del kickoff (data/README.md)"; exit 1; }
    done
    EDIZIONI=($EDIZIONI_NOTE)
else
    EDIZIONI=("$@")
    for e in "${EDIZIONI[@]}"; do
        [[ " $EDIZIONI_NOTE " == *" $e "* ]] || {
            echo "Edizione $e non prevista: il runner conosce $EDIZIONI_NOTE (per aggiungerne una: etl/README.md)"; exit 1; }
    done
fi

# Quali file entrano in questo caricamento: edizione scelta e file presente in data/raw/
CARICA=()
for voce in "${FILE_EDIZIONE[@]}"; do
    f="${voce%%:*}"; e="${voce##*:}"
    if [[ " ${EDIZIONI[*]} " == *" $e "* ]] && [ -f "data/raw/$f" ] && [[ " ${CARICA[*]} " != *" $f "* ]]; then
        CARICA+=("$f")
    fi
done
[ ${#CARICA[@]} -gt 0 ] || { echo "Nessun file in data/raw/ per l'edizione ${EDIZIONI[*]}"; exit 1; }
echo "File di questo caricamento: ${CARICA[*]}"

# Variabili psql: una per file (on/off), lette da etl/staging/10_carica_file.sql
VARIABILI=()
PREAMBOLO="CREATE TEMP TABLE carica (sorgente text PRIMARY KEY, edizione smallint);"
for voce in "${FILE_EDIZIONE[@]}"; do
    f="${voce%%:*}"
    nome="${f%.*}"; [ "$f" = "ARCADE_Commerciale.xlsx" ] && nome="commerciale"
    if [[ " ${CARICA[*]} " == *" $f "* ]]; then stato=on; else stato=off; fi
    [[ " ${VARIABILI[*]} " == *" -v $nome="* ]] || VARIABILI+=(-v "$nome=$stato")
done
for f in "${CARICA[@]}"; do
    e=""; [[ "$f" =~ _([0-9]{4})\.csv$ ]] && e="${BASH_REMATCH[1]}"
    PREAMBOLO+=" INSERT INTO carica VALUES ('$f', ${e:-NULL});"
done

echo "1/3 Database e migrazioni"
docker compose up -d --wait db >/dev/null
docker compose run --rm flyway >/dev/null

if [[ " ${CARICA[*]} " == *" ARCADE_Commerciale.xlsx "* ]]; then
    echo "2/3 Excel -> CSV"
    docker compose --profile etl run --rm --build extract /data/raw/ARCADE_Commerciale.xlsx /data/export commerciale
else
    echo "2/3 Excel -> CSV: non in questo caricamento, contratti e anagrafiche restano come sono"
fi

echo "3/3 Staging, trasformazioni e controllo dei numeri"
mkdir -p etl/reports
report="etl/reports/caricamento_$(date +%Y%m%d_%H%M%S).txt"
# 05_controllo e' l'ultimo passo: se i numeri del brief non tornano (F-15) l'errore annulla l'intera transazione.
# Gli errori di psql finiscono anche nel report (2>&1), cosi' chi lo legge dopo vede perche' e' fallito.
if ! {
    echo "SET TIME ZONE 'Europe/Rome';"
    echo "$PREAMBOLO"
    for dir in etl/staging etl/sql/01_normalize etl/sql/02_validate etl/sql/03_transform etl/sql/04_report etl/sql/05_controllo; do
        for f in $(find "$dir" -maxdepth 1 -type f -name '*.sql' | sort); do
            echo "\\echo '  $f'"
            cat "$f"
            echo
        done
    done
} | docker compose exec -T db psql -U "$DB_USER" -d "$DB_NAME" -v ON_ERROR_STOP=1 "${VARIABILI[@]}" \
      --single-transaction -q -f - 2>&1 \
  | tee "$report"; then
    echo
    echo "CARICAMENTO ANNULLATO: il database e' rimasto com'era prima. Motivo qui sopra e in $report"
    exit 1
fi

echo "Esito salvato in $report"
