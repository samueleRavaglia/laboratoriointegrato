#!/usr/bin/env bash
# Demo finale (CON-05, copione in docs/process/demo-finale.md): i due passi che nella demo non hanno uno schermo
# nostro, cioè il contratto che arriverebbe da Power Apps e le scansioni che arriverebbero dall'app allo stand.
# Passano dall'API vera, con le stesse chiavi e le stesse regole.
#
#   bash scripts/demo-finale.sh vendita            contratto 2026 di ESP010 per lo stand P1-A09 (C2026-9001)
#   bash scripts/demo-finale.sh scansioni [quante] scansioni allo stand sabato 19/12/2026 (default 240)
#   bash scripts/demo-finale.sh pulisci            cancella contratto, scansioni e contatti della demo
#
# Ripetibile: rilanciare vendita o scansioni non crea doppioni. Dati inventati, email @example.com.
# Serve: docker compose up -d, dati caricati (scripts/carica-dati.sh), chiavi in .env, curl.
set -euo pipefail
cd "$(dirname "$0")/.."
export MSYS_NO_PATHCONV=1

[ -f .env ] && set -a && . ./.env && set +a
API="${SIMULATORE_API:-http://localhost:8080/api}"
CONTRATTO=C2026-9001
ESPOSITORE=ESP010
STAND=P1-A09
PREFISSO=de000000-0000-4000-8000-          # gli id delle scansioni di questa demo iniziano così

psql_db() { docker compose exec -T db psql -U "${POSTGRES_USER:-arcade}" -d "${POSTGRES_DB:-arcade}" -v ON_ERROR_STOP=1 -q "$@"; }

# invia <percorso> <chiave API> <json>: lascia lo stato HTTP in STATO e il corpo della risposta in CORPO
invia() {
    local risposta
    risposta=$(curl -sS -w '\n%{http_code}' -X POST "$API$1" \
        -H "X-API-Key: $2" -H 'Content-Type: application/json' --data-binary "$3")
    STATO=${risposta##*$'\n'}
    CORPO=${risposta%$'\n'*}
}

vendita() {
    : "${ARCADE_API_KEY_POWER_AUTOMATE:?Manca ARCADE_API_KEY_POWER_AUTOMATE in .env}"
    # Listino 2026 (docs/process/listino-e-planimetria.md): 144 m² in P1, posizione angolo (+10% sull'area)
    invia /contratti "$ARCADE_API_KEY_POWER_AUTOMATE" '{
      "codice": "'$CONTRATTO'", "edizione": 2026,
      "espositore": {"codice": "'$ESPOSITORE'"},
      "codice_stand": "'$STAND'", "data_firma": "2026-11-20",
      "imponibile_listino_eur": 34456, "sconto_pct": 0.05, "imponibile_eur": 32733.20, "rinnovo": true,
      "righe": [
        {"riga": 1, "codice_voce": "SPAZIO-P1",   "descrizione": "Area espositiva P1-A09",     "quantita": 144, "prezzo_unitario_eur": 190,  "importo_eur": 27360},
        {"riga": 2, "codice_voce": "MAGG-ANGOLO", "descrizione": "Maggiorazione angolo",       "quantita": 1,   "prezzo_unitario_eur": 2736, "importo_eur": 2736},
        {"riga": 3, "codice_voce": "EX-EL6",      "descrizione": "Allaccio elettrico",         "quantita": 1,   "prezzo_unitario_eur": 420,  "importo_eur": 420},
        {"riga": 4, "codice_voce": "EX-ARR",      "descrizione": "Arredo base",                "quantita": 144, "prezzo_unitario_eur": 25,   "importo_eur": 3600},
        {"riga": 5, "codice_voce": "EX-PASS",     "descrizione": "Pass espositore aggiuntivi", "quantita": 8,   "prezzo_unitario_eur": 20,   "importo_eur": 160},
        {"riga": 6, "codice_voce": "EX-PARK",     "descrizione": "Parcheggio carico/scarico",  "quantita": 3,   "prezzo_unitario_eur": 60,   "importo_eur": 180}
      ]}'
    case "$STATO" in
        201) echo "Contratto $CONTRATTO registrato: $ESPOSITORE ha lo stand $STAND per il 2026." ;;
        200) echo "Contratto $CONTRATTO già registrato: nessun doppione." ;;
        *)   echo "Errore $STATO: $CORPO"; exit 1 ;;
    esac
}

scansioni() {
    : "${ARCADE_API_KEY_APP_SCANNER:?Manca ARCADE_API_KEY_APP_SCANNER in .env}"
    quante="${1:-240}"
    # quante scansioni su 24 cadono in ogni ora, dalle 9 alle 18: la forma di una giornata vera
    ore=(9 10 10 11 11 11 12 12 12 13 13 13 13 14 14 14 15 15 15 16 16 17 17 18)
    fasce=(18-24 25-34 18-24 35-44 25-34 45+)
    nuove=0 gia=0 contatti=0
    for ((i = 1; i <= quante; i++)); do
        ora=${ore[$((i % ${#ore[@]}))]}
        fascia=${fasce[$((i % ${#fasce[@]}))]}
        (( i % 20 == 0 )) && fascia=14-17                              # un minore ogni tanto: mai esportabile
        consenso=false; (( i % 3 != 0 )) && consenso=true
        invia "/stand/$STAND/scansioni" "$ARCADE_API_KEY_APP_SCANNER" "$(printf \
            '{"id_scansione":"%s%012d","edizione":2026,"scansionata_il":"2026-12-19T%02d:%02d:%02d+01:00","fascia_eta":"%s","provincia":"MI","consenso_marketing":%s,"email":"demo-visitatore%d@example.com"}' \
            "$PREFISSO" "$i" "$ora" $((i * 7 % 60)) $((i % 60)) "$fascia" "$consenso" "$i")"
        case "$STATO" in
            201) nuove=$((nuove + 1)); if [[ $CORPO == *'"contatto_registrato":true'* ]]; then contatti=$((contatti + 1)); fi ;;
            200) gia=$((gia + 1)) ;;
            *)   echo "Errore $STATO alla scansione $i: $CORPO"; exit 1 ;;
        esac
        (( i % 40 == 0 )) && echo "  $i di $quante..."
    done
    echo "Scansioni allo stand $STAND: $nuove nuove ($contatti con contatto), $gia già presenti."
}

pulisci() {
    psql_db <<SQL
BEGIN;
-- Lo stand della demo nel 2026 esiste solo per la demo: via le scansioni dello script e quelle fatte a mano
-- dallo scanner allo stand (web/exhibitor-portal/scanner.html), con i loro contatti.
DELETE FROM core.contatto_stand WHERE id LIKE '$PREFISSO%' OR (codice_stand = '$STAND' AND edizione = 2026);
DELETE FROM core.persona_contatto p WHERE p.email LIKE '%@example.com'
    AND NOT EXISTS (SELECT 1 FROM core.contatto_stand c WHERE c.id_persona = p.id);
DELETE FROM core.scansione_stand WHERE id::text LIKE '$PREFISSO%' OR (codice_stand = '$STAND' AND edizione = 2026);
DELETE FROM core.visita_stand_oraria WHERE codice_stand = '$STAND' AND edizione = 2026 AND sorgente = 'app_scanner';
DELETE FROM core.contratto WHERE id = '$CONTRATTO';
COMMIT;
SQL
    echo "Dati della demo cancellati. Per la giornata simulata: bash scripts/simula-giornata.sh pulisci"
}

case "${1:-}" in
    vendita)   vendita ;;
    scansioni) scansioni "${2:-}" ;;
    pulisci)   pulisci ;;
    *)         sed -n '2,11p' "$0" | sed 's/^# \{0,1\}//'; exit 2 ;;
esac
