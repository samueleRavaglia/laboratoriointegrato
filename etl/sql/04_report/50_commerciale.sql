-- Riconciliazione commerciale con i numeri del brief (docs/analisi-dati.md, par. 2; docs/kpi/kpi-dictionary.md).
-- Legge le viste mart (DIR-04), come la riconciliazione del pubblico: se il numero torna qui, torna in Power BI.
-- Non sostituisce i test di riconciliazione (F-15): li rende visibili a ogni caricamento.
\echo
\echo 'Riconciliazione commerciale (atteso = profilazione dei dati, confermata dal brief; letto da mart.vendite_padiglione)'
WITH atteso(edizione, espositori, ricavi, saturazione_mq, saturazione_stand, per_mq_venduto, per_mq_disponibile) AS (
    VALUES (2024,  88, 706310.35, 66.1, 76.5, 233.26, 154.22),
           (2025, 110, 821730.60, 70.8, 84.6, 248.03, 175.70)
)
SELECT a.edizione, v.espositori, a.espositori AS espositori_attesi, v.ricavo_eur AS ricavi, a.ricavi AS ricavi_attesi,
       v.saturazione_mq_pct, v.saturazione_stand_pct, v.ricavo_per_mq_venduto, v.ricavo_per_mq_disponibile,
       CASE WHEN v.espositori = a.espositori AND v.ricavo_eur = a.ricavi
             AND v.saturazione_mq_pct = a.saturazione_mq AND v.saturazione_stand_pct = a.saturazione_stand
             AND v.ricavo_per_mq_venduto = a.per_mq_venduto AND v.ricavo_per_mq_disponibile = a.per_mq_disponibile
            THEN 'ok' ELSE 'DIVERSO' END AS esito
FROM atteso a
LEFT JOIN mart.vendite_padiglione v ON v.edizione = a.edizione AND v.padiglione = 'TOTALE'
ORDER BY a.edizione;
-- Nota: con mq_non_vendibili_p2 diverso da 0 (core.parametro) saturazione e ricavo per m2 disponibile cambiano
-- di proposito: l'esito DIVERSO segnala che i valori attesi vanno aggiornati con la decisione del cliente.

\echo
\echo 'Espositori 2024 -> 2025 (atteso: 70 tornati, 18 persi, 40 nuovi, tasso 79,5%; flag rinnovo coerente; da mart.rinnovi_edizione)'
SELECT tornati, persi, nuovi, tasso_rinnovo_pct, rinnovi_flag_diversi,
       CASE WHEN tornati = 70 AND persi = 18 AND nuovi = 40 AND tasso_rinnovo_pct = 79.5 AND rinnovi_flag_diversi = 0
            THEN 'ok' ELSE 'DIVERSO' END AS esito
FROM mart.rinnovi_edizione WHERE edizione = 2025;

\echo
\echo 'Pagamenti storici senza data (atteso: acconti 1 e 7, saldi 3 e 5, tutti segnalati A02; da mart.pagamenti_stato)'
WITH atteso(edizione, acconti, saldi) AS (VALUES (2024, 1, 3), (2025, 7, 5)),
reale AS (
    SELECT edizione,
           count(*) FILTER (WHERE tipo = 'acconto' AND pagato_il IS NULL)                AS acconti,
           count(*) FILTER (WHERE tipo = 'saldo' AND pagato_il IS NULL)                  AS saldi,
           count(*) FILTER (WHERE pagato_il IS NULL AND NOT segnalato_a02)               AS non_segnalati
    FROM mart.pagamenti_stato GROUP BY edizione
)
SELECT a.edizione, r.acconti, a.acconti AS acconti_attesi, r.saldi, a.saldi AS saldi_attesi, r.non_segnalati,
       CASE WHEN r.acconti = a.acconti AND r.saldi = a.saldi AND r.non_segnalati = 0 THEN 'ok' ELSE 'DIVERSO' END AS esito
FROM atteso a LEFT JOIN reale r USING (edizione)
ORDER BY a.edizione;
