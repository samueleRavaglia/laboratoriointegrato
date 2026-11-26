#!/usr/bin/env bash
# Simulatore di giornata (STF-07): riproduce un giorno di fiera 2025 come giornata 2026, accelerato, per mostrare
# il cruscotto in diretta. Le letture passano dall'API come quelle dei tornelli veri (POST /varchi/letture),
# quindi le regole sono le stesse: doppie letture, codici falsi, antipassback.
#
#   bash scripts/simula-giornata.sh avvia [giorno 2025] [velocita] [ora di partenza]
#        es.  bash scripts/simula-giornata.sh avvia 2025-12-20 60 09:00    (sabato, 1 ora simulata al minuto)
#        Velocita' oltre 100 non sono utili: il picco delle 10-11 supera le letture che l'API registra al secondo.
#   bash scripts/simula-giornata.sh ferma     l'API torna all'ora vera (i dati simulati restano)
#   bash scripts/simula-giornata.sh pulisci   ferma e cancella biglietti e letture della simulazione
#
# Cosa fa "avvia":
#   1. copia i biglietti 2025 come biglietti 2026 con il prefisso S26 (sorgente "simulatore"), se non ci sono gia';
#   2. cancella le letture di una simulazione precedente dello stesso giorno;
#   3. scrive in core.parametro da che ora e a che velocita' parte l'orologio simulato (mart.simulazione):
#      da quel momento l'API e il cruscotto usano l'ora simulata;
#   4. rimanda all'API le letture vere del giorno 2025 (stesso giorno della settimana nel 2026: +364 giorni).
# Alla chiusura (le 19:00 simulate) l'orologio si ferma. Alla fine, o con Ctrl+C, la simulazione resta attiva:
# il cruscotto continua a mostrare la giornata finche' non si lancia "ferma".
#
# Serve: docker compose up -d, dati caricati (scripts/carica-dati.sh), API avviata.
# Variabili facoltative: SIMULATORE_API (default http://localhost:8080/api).
set -euo pipefail
cd "$(dirname "$0")/.."
export MSYS_NO_PATHCONV=1

[ -f .env ] && set -a && . ./.env && set +a
DB_USER="${POSTGRES_USER:-arcade}"
DB_NAME="${POSTGRES_DB:-arcade}"
psql_db() { docker compose exec -T db psql -U "$DB_USER" -d "$DB_NAME" -v ON_ERROR_STOP=1 -q "$@"; }

ferma() {
    psql_db -c "DELETE FROM core.parametro WHERE chiave LIKE 'simulazione_%';"
    echo "Simulazione ferma: l'API usa di nuovo l'ora vera."
}

case "${1:-}" in
    ferma)
        ferma
        exit 0
        ;;
    pulisci)
        ferma
        psql_db <<'SQL'
DELETE FROM qualita.anomalia WHERE sorgente = 'api' AND chiave LIKE 'S26%';
DELETE FROM core.ingresso WHERE sorgente = 'api' AND codice_biglietto LIKE 'S26%';
DELETE FROM core.biglietto WHERE sorgente = 'simulatore';
SQL
        echo "Biglietti e letture della simulazione cancellati."
        exit 0
        ;;
    avvia) ;;
    *)
        sed -n '2,12p' "$0" | sed 's/^# \{0,1\}//'
        exit 2
        ;;
esac

GIORNO="${2:-2025-12-20}"
VELOCITA="${3:-60}"
DA="${4:-09:00}"
API="${SIMULATORE_API:-http://localhost:8080/api}"
CHIAVE="${ARCADE_API_KEY_TORNELLI:?Manca ARCADE_API_KEY_TORNELLI in .env}"
[[ "$GIORNO" =~ ^2025-12-(19|20|21)$ ]] || { echo "Il giorno deve essere un giorno di fiera 2025: 2025-12-19, 20 o 21"; exit 2; }
[[ "$VELOCITA" =~ ^[0-9]+([.][0-9]+)?$ ]] || { echo "Velocita' non valida: $VELOCITA"; exit 2; }
[[ "$DA" =~ ^[0-9]{2}:[0-9]{2}$ ]] || { echo "Ora di partenza non valida: $DA (formato HH:MM)"; exit 2; }
curl -sf "$API/health" >/dev/null || { echo "L'API non risponde su $API: avviala prima (web/README.md)"; exit 1; }

mkdir -p data/export
LETTURE="data/export/simulazione_${GIORNO}.csv"

echo "1/3 Biglietti 2026 della simulazione e pulizia delle letture precedenti"
psql_db -v giorno="$GIORNO" <<'SQL'
SET TIME ZONE 'Europe/Rome';
INSERT INTO core.biglietto (id, id_ordine, edizione, acquistato_il, canale, tipo_biglietto, giorno_valido, prezzo_eur,
                            persone, fascia_eta, provincia, codice_sconto, sorgente)
SELECT 'S26' || substr(id, 4), 'OS26' || substr(id_ordine, 4), 2026, acquistato_il + interval '364 days', canale,
       tipo_biglietto, giorno_valido + 364, prezzo_eur, persone, fascia_eta, provincia, codice_sconto, 'simulatore'
FROM core.biglietto
WHERE edizione = 2025 AND sorgente = 'biglietteria_2025.csv'
ON CONFLICT (id) DO NOTHING;
DELETE FROM qualita.anomalia WHERE sorgente = 'api' AND chiave LIKE 'S26%';
DELETE FROM core.ingresso
WHERE sorgente = 'api' AND codice_biglietto LIKE 'S26%'
  AND (letto_il AT TIME ZONE 'Europe/Rome')::date = CAST(:'giorno' AS date) + 364;
SQL

echo "2/3 Letture del $GIORNO da rimandare"
psql_db -v giorno="$GIORNO" -At <<'SQL' > "$LETTURE"
COPY (SELECT regexp_replace(codice_biglietto, '^T25', 'S26'), varco, extract(epoch FROM letto_il + interval '364 days')::bigint, esito_varco FROM core.ingresso WHERE edizione = 2025 AND sorgente = 'tornelli_2025.csv' AND (letto_il AT TIME ZONE 'Europe/Rome')::date = CAST(:'giorno' AS date) ORDER BY letto_il, id) TO STDOUT WITH (FORMAT csv)
SQL
[ -s "$LETTURE" ] || { echo "Nessuna lettura del $GIORNO: i dati 2025 sono caricati? (scripts/carica-dati.sh)"; exit 1; }

echo "3/3 Orologio simulato e invio all'API"
read -r PARTENZA_SIMULATA PARTENZA_REALE < <(psql_db -At -F ' ' -v giorno="$GIORNO" -v da="$DA" -v velocita="$VELOCITA" <<'SQL'
SET TIME ZONE 'Europe/Rome';
DELETE FROM core.parametro WHERE chiave LIKE 'simulazione_%';
INSERT INTO core.parametro (chiave, valore, unita, descrizione) VALUES
    ('simulazione_inizio_reale', floor(extract(epoch FROM clock_timestamp())), 'secondi',
     'Simulatore di giornata (STF-07): ora reale di partenza. Si toglie con scripts/simula-giornata.sh ferma'),
    ('simulazione_inizio_simulato', extract(epoch FROM (CAST(:'giorno' AS date) + 364 + CAST(:'da' AS time))::timestamp AT TIME ZONE 'Europe/Rome'),
     'secondi', 'Simulatore di giornata (STF-07): ora simulata di partenza'),
    ('simulazione_velocita', CAST(:'velocita' AS numeric), 'x', 'Simulatore di giornata (STF-07): secondi simulati per secondo reale'),
    ('simulazione_fine_simulata',
     extract(epoch FROM (CAST(:'giorno' AS date) + 364 + make_time((SELECT valore::int FROM core.parametro WHERE chiave = 'ora_chiusura'), 0, 0))::timestamp AT TIME ZONE 'Europe/Rome'),
     'secondi', 'Simulatore di giornata (STF-07): alla chiusura l''orologio simulato si ferma');
SELECT max(valore) FILTER (WHERE chiave = 'simulazione_inizio_simulato')::bigint,
       max(valore) FILTER (WHERE chiave = 'simulazione_inizio_reale')::bigint
FROM core.parametro;
SQL
)
echo "Giornata del $GIORNO riprodotta come $(date -d "$GIORNO + 364 days" +%F 2>/dev/null || echo "giorno 2026") dalle $DA."
echo "Apri il cruscotto: http://localhost:8081/staff-dashboard/ (in alto compare SIMULAZIONE). Ctrl+C per interrompere."

if command -v java >/dev/null 2>&1; then
    java scripts/simulatore/Simulatore.java "$LETTURE" "$API" "$CHIAVE" "$PARTENZA_SIMULATA" "$PARTENZA_REALE" "$VELOCITA"
else
    # Senza Java sul PC: stessa JDK in un container, che raggiunge l'API del PC su host.docker.internal
    API_CONTAINER="${API/localhost/host.docker.internal}"
    docker run --rm -i --add-host host.docker.internal:host-gateway -v "$(pwd -W 2>/dev/null || pwd):/repo" -w /repo \
        maven:3.9.9-eclipse-temurin-21 java scripts/simulatore/Simulatore.java \
        "$LETTURE" "$API_CONTAINER" "$CHIAVE" "$PARTENZA_SIMULATA" "$PARTENZA_REALE" "$VELOCITA"
fi
echo "La simulazione resta attiva: per tornare all'ora vera, bash scripts/simula-giornata.sh ferma"
