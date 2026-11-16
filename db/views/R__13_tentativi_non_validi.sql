-- Tentativi di ingresso non validi (STF-04, scheda "Tentativi non validi" del dizionario KPI). Per il cruscotto staff.
-- Sono le letture che il varco ha respinto, separate dalle presenze:
--   codice_sconosciuto  codice mai venduto (A11)
--   antipassback        biglietto gia' entrato da poco (A12): indica un probabile passaggio ad altri, non una frode
--   respinto            respinto senza un ingresso precedente
-- Le doppie letture (A10) non sono tentativi: sono un errore del lettore e restano fuori.
-- In interfaccia: "tentativi non validi", senza accusare nessuno.

DROP VIEW IF EXISTS mart.tentativi_non_validi CASCADE;
CREATE VIEW mart.tentativi_non_validi AS
SELECT i.edizione,
       (i.letto_il AT TIME ZONE 'Europe/Rome')::date                    AS data,
       d.giorno_fiera,
       extract(hour FROM i.letto_il AT TIME ZONE 'Europe/Rome')::int    AS ora,
       v.padiglione,
       i.varco,
       i.stato                                                          AS tipo,
       count(*)                                                         AS tentativi
FROM core.ingresso i
JOIN core.varco v ON v.codice = i.varco
LEFT JOIN core.data d ON d.data = (i.letto_il AT TIME ZONE 'Europe/Rome')::date
WHERE i.stato IN ('codice_sconosciuto', 'antipassback', 'respinto')
GROUP BY 1, 2, 3, 4, 5, 6, 7;
COMMENT ON VIEW mart.tentativi_non_validi IS
    'Letture respinte per edizione, giorno, ora, varco e tipo (codice_sconosciuto, antipassback, respinto). '
    'Doppie letture escluse. 2024: 35 codici sconosciuti e 195 antipassback; 2025: 35 e 221';
