-- Riconciliazione degli stand con l'analisi (docs/analisi-dati.md, A14-A21), letta dalle viste mart che usano
-- portale e cruscotto: se tornano qui, tornano anche li'.
\echo
\echo 'Riconciliazione stand 2025 (atteso: 35.301 visite su 84 stand con scanner, 26 senza; 1.707 contatti, 1.684 esportabili, 14 minori, 9 senza consenso)'
WITH v AS (
    SELECT sum(visite)::int AS visite,
           count(DISTINCT codice_stand) FILTER (WHERE con_scanner)     AS con_scanner,
           count(DISTINCT codice_stand) FILTER (WHERE NOT con_scanner) AS senza_scanner
    FROM mart.visite_stand_oraria WHERE edizione = 2025
),
k AS (
    SELECT sum(contatti_raccolti)::int AS raccolti, sum(contatti_esportabili)::int AS esportabili,
           sum(contatti_minori)::int AS minori, sum(contatti_senza_consenso)::int AS senza_consenso
    FROM mart.contatti_stand WHERE edizione = 2025
)
SELECT v.visite, v.con_scanner, v.senza_scanner, k.raccolti, k.esportabili, k.minori, k.senza_consenso,
       CASE WHEN (v.visite, v.con_scanner, v.senza_scanner, k.raccolti, k.esportabili, k.minori, k.senza_consenso)
                 = (35301, 84, 26, 1707, 1684, 14, 9)
            THEN 'ok' ELSE 'DIVERSO' END AS esito
FROM v CROSS JOIN k;
