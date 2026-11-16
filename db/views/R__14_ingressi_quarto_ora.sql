-- Ingressi validi ogni 15 minuti per varco (STF-04, per STF-06). Serve al cruscotto per:
--   "alla stessa ora dell'anno prima": ingressi_cumulati del quarto d'ora corrispondente, stesso giorno_fiera
--   "ultima ora": somma degli ultimi quattro quarti d'ora
--   "varco fermo": quarti d'ora a 0 in orario di apertura
-- Fasce dall'apertura alla chiusura (core.parametro ora_apertura, ora_chiusura), in ora locale Europe/Rome.
-- Ogni fascia di ogni giorno di fiera ha una riga anche se nessuno e' entrato (0 e' un dato: il varco era aperto).
-- Stesso modello di mart.presenza_stimata. Gli ingressi fuori orario restano in mart.ingressi_orari.

DROP VIEW IF EXISTS mart.ingressi_quarto_ora CASCADE;
CREATE VIEW mart.ingressi_quarto_ora AS
WITH par AS (
    SELECT max(valore) FILTER (WHERE chiave = 'ora_apertura') AS apertura,
           max(valore) FILTER (WHERE chiave = 'ora_chiusura') AS chiusura
    FROM core.parametro
),
fasce AS (
    SELECT d.edizione, d.data, d.giorno_fiera,
           (d.data + make_interval(mins => m)) AT TIME ZONE 'Europe/Rome' AS inizio
    FROM core.data d, par,
         generate_series((par.apertura * 60)::int, (par.chiusura * 60)::int - 15, 15) AS m
    WHERE d.edizione IS NOT NULL
),
conteggi AS (
    SELECT i.edizione, i.varco,
           date_bin('15 minutes', i.letto_il, timestamptz '2000-01-01 00:00 Europe/Rome') AS inizio,
           count(*) AS ingressi
    FROM core.ingresso i
    WHERE i.stato = 'valido'
    GROUP BY 1, 2, 3
)
SELECT f.edizione,
       f.data,
       f.giorno_fiera,
       f.inizio,
       (f.inizio AT TIME ZONE 'Europe/Rome')::time                           AS ora_locale,
       v.padiglione,
       v.codice                                                              AS varco,
       coalesce(c.ingressi, 0)                                               AS ingressi,
       sum(coalesce(c.ingressi, 0)) OVER (PARTITION BY f.edizione, f.data, v.codice ORDER BY f.inizio) AS ingressi_cumulati
FROM fasce f
CROSS JOIN core.varco v
LEFT JOIN conteggi c ON c.edizione = f.edizione AND c.varco = v.codice AND c.inizio = f.inizio;
COMMENT ON VIEW mart.ingressi_quarto_ora IS
    'Ingressi validi per edizione, giorno, quarto d''ora e varco, con il cumulato del giorno. Fasce senza ingressi = 0. '
    'Per il confronto alla stessa ora tra edizioni usare giorno_fiera e ora_locale';
