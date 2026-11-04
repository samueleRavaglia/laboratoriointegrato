#!/usr/bin/env bash
# Demo dei dati per il SAL (traccia in docs/process/demo-sal-6-11.md). Si ferma dopo ogni passo: Invio per proseguire.
# Mostra solo aggregati e codici biglietto: nessun dato personale a schermo.
# Le prove "dal vivo" (passi 3 e 5) girano in una transazione annullata: il database resta com'era.
#
# Uso:   bash scripts/demo-sal.sh            (dopo docker compose up -d)
#        bash scripts/demo-sal.sh --no-pause (prova senza fermarsi)
set -euo pipefail
cd "$(dirname "$0")/.."
export MSYS_NO_PATHCONV=1

[ -f .env ] && set -a && . ./.env && set +a
pausa() { [ "${1:-}" = "--no-pause" ] || read -rp $'\n--- Invio per continuare ---' _; }
MODO="${1:-}"
sql() { docker compose exec -T db psql -U "${POSTGRES_USER:-arcade}" -d "${POSTGRES_DB:-arcade}" -q -P pager=off -v ON_ERROR_STOP=1; }
titolo() { printf '\n\033[1m== %s ==\033[0m\n' "$1"; }

titolo "1. Un comando: dai file del cliente al database"
bash scripts/carica-dati.sh
pausa "$MODO"

titolo "2. Le anomalie non spariscono: esempi per regola"
sql <<'SQL'
SELECT codice, azione, chiave AS biglietto, sorgente, riga_sorgente AS riga, descrizione
FROM (
    SELECT a.*, row_number() OVER (PARTITION BY codice ORDER BY sorgente DESC, riga_sorgente) AS n
    FROM qualita.anomalia a WHERE codice IN ('A10', 'A11', 'A12')
) x
WHERE n <= 2
ORDER BY codice;
SQL
pausa "$MODO"

titolo "3. La stessa regola in tempo reale (prova annullata alla fine)"
sql <<'SQL'
BEGIN;
INSERT INTO core.biglietto (id, id_ordine, edizione, acquistato_il, canale, tipo_biglietto, giorno_valido,
                            prezzo_eur, persone, fascia_eta, provincia, sorgente)
VALUES ('TDEMO', 'ODEMO', 2026, now(), 'Online', 'INTERO', '2026-12-18', 22, 1, 'ND', 'ND', 'demo');

SELECT 'passa al varco P1-Nord'           AS evento, core.registra_lettura(2026::smallint, 'TDEMO', 'P1-Nord', '2026-12-18 10:00:00+01', true,  'demo') AS stato
UNION ALL
SELECT 'ripassa 4 secondi dopo',                      core.registra_lettura(2026::smallint, 'TDEMO', 'P1-Nord', '2026-12-18 10:00:04+01', true,  'demo')
UNION ALL
SELECT 'un amico prova a entrare con lo stesso codice', core.registra_lettura(2026::smallint, 'TDEMO', 'P1-Sud',  '2026-12-18 10:02:00+01', false, 'demo')
UNION ALL
SELECT 'codice falso',                                core.registra_lettura(2026::smallint, 'TFALSO', 'P2-Ovest', '2026-12-18 10:03:00+01', false, 'demo');

SELECT edizione, presenze, doppie_letture, codici_sconosciuti, antipassback
FROM mart.presenze_edizione WHERE edizione = 2026;
ROLLBACK;
SQL
pausa "$MODO"

titolo "4. Le domande del cliente"
sql <<'SQL'
\echo 'Come va il 2025 rispetto al 2024?'
SELECT edizione, biglietti_venduti, persone_vendute, presenze, conversione_pct AS "biglietti -> ingressi %"
FROM mart.presenze_edizione WHERE edizione < 2026 ORDER BY edizione;

\echo 'A che ora i padiglioni sono piu pieni? Picco stimato per giorno'
SELECT edizione, giorno_fiera AS giorno, data, picco, ora_picco
FROM mart.picco_presenza WHERE padiglione = 'TOTALE' AND edizione < 2026 ORDER BY edizione, giorno_fiera;

\echo 'Ingressi per ora, primo giorno: stessa ora, due edizioni'
SELECT ora,
       sum(ingressi) FILTER (WHERE edizione = 2024) AS "2024",
       sum(ingressi) FILTER (WHERE edizione = 2025) AS "2025"
FROM mart.ingressi_orari WHERE giorno_fiera = 1 GROUP BY ora ORDER BY ora;

\echo 'Ingressi per padiglione (ingressi DA, non presenti IN)'
SELECT padiglione,
       sum(ingressi) FILTER (WHERE edizione = 2024) AS "2024",
       sum(ingressi) FILTER (WHERE edizione = 2025) AS "2025"
FROM mart.ingressi_orari GROUP BY padiglione ORDER BY padiglione;
SQL
pausa "$MODO"

titolo "5. Un'assunzione da decidere insieme: la permanenza media (prova annullata alla fine)"
sql <<'SQL'
SELECT chiave, valore, unita, coalesce(deciso_il::text, 'da confermare') AS deciso_il FROM core.parametro ORDER BY chiave;

\echo 'Picco 2025 con permanenza 240 minuti (proposta)'
SELECT data, picco, ora_picco FROM mart.picco_presenza WHERE edizione = 2025 AND padiglione = 'TOTALE' ORDER BY data;

BEGIN;
UPDATE core.parametro SET valore = 180 WHERE chiave = 'permanenza_media';
\echo 'Stesso calcolo se il cliente dice 180 minuti: cambia una riga, non il codice'
SELECT data, picco, ora_picco FROM mart.picco_presenza WHERE edizione = 2025 AND padiglione = 'TOTALE' ORDER BY data;
ROLLBACK;
SQL

titolo "Fine: database invariato, nessun dato personale mostrato"
