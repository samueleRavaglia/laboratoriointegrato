-- Biglietti per giorno di acquisto (DIR-04). Domanda del brief: "in quali giorni il pubblico compra i biglietti?".
-- Data di acquisto in ora locale Europe/Rome. giorni_all_apertura = primo giorno di fiera - data di acquisto:
-- negativo per i biglietti comprati a fiera iniziata (0 = primo giorno). Incasso = prezzo pagato, mai ricostruito
-- dal codice sconto (A07). Biglietti, non persone: un Family e' un biglietto (persone a parte).

DROP VIEW IF EXISTS mart.biglietti_giorno_acquisto CASCADE;
CREATE VIEW mart.biglietti_giorno_acquisto AS
WITH b AS (
    SELECT b.edizione, (b.acquistato_il AT TIME ZONE 'Europe/Rome')::date AS data_acquisto,
           b.canale, b.persone, b.prezzo_eur
    FROM core.biglietto b
)
SELECT b.edizione,
       b.data_acquisto,
       e.data_inizio - b.data_acquisto       AS giorni_all_apertura,
       d.giorno_settimana,                    -- 1 = lunedi' ... 7 = domenica
       d.giorno_fiera,                        -- 1, 2, 3 se comprato durante la fiera
       b.canale,
       count(*)                               AS biglietti,
       sum(b.persone)                         AS persone,
       sum(b.prezzo_eur)                      AS incasso_eur
FROM b
JOIN core.edizione e ON e.anno = b.edizione
LEFT JOIN core.data d ON d.data = b.data_acquisto
GROUP BY b.edizione, b.data_acquisto, e.data_inizio, d.giorno_settimana, d.giorno_fiera, b.canale;
COMMENT ON VIEW mart.biglietti_giorno_acquisto IS
    'Biglietti, persone e incasso per edizione, giorno di acquisto e canale. Totale biglietti = mart.presenze_edizione.biglietti_venduti';

-- Quanto prima si compra: una riga per edizione e giorni all'apertura, tutti i canali.
--   quota_cumulata_pct     = biglietti comprati con almeno questo anticipo (questo giorno o prima)
--   quota_da_qui_pct       = biglietti comprati da questo giorno in poi, giornate di fiera comprese
-- Esempio: giorni_all_apertura = 7 -> quota_da_qui_pct 48,4% (2024) e 49,2% (2025): meta' arriva nell'ultima settimana.
DROP VIEW IF EXISTS mart.biglietti_anticipo CASCADE;
CREATE VIEW mart.biglietti_anticipo AS
WITH g AS (
    SELECT edizione, giorni_all_apertura, sum(biglietti) AS biglietti, sum(incasso_eur) AS incasso_eur
    FROM mart.biglietti_giorno_acquisto
    GROUP BY edizione, giorni_all_apertura
)
SELECT edizione,
       giorni_all_apertura,
       biglietti,
       incasso_eur,
       round(100.0 * biglietti / sum(biglietti) OVER w_ed, 2)                                   AS quota_pct,
       round(100.0 * sum(biglietti) OVER (w_ed ORDER BY giorni_all_apertura DESC)
                   / sum(biglietti) OVER w_ed, 1)                                               AS quota_cumulata_pct,
       round(100.0 * sum(biglietti) OVER (w_ed ORDER BY giorni_all_apertura ASC)
                   / sum(biglietti) OVER w_ed, 1)                                               AS quota_da_qui_pct
FROM g
WINDOW w_ed AS (PARTITION BY edizione);
COMMENT ON VIEW mart.biglietti_anticipo IS
    'Distribuzione degli acquisti per giorni all''apertura, con quote cumulate nei due sensi. Somma di biglietti = biglietti venduti';
