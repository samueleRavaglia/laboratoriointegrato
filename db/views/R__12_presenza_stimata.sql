-- Presenza stimata nei padiglioni e picco di presenza (STF-04, definizione in STF-02).
-- I tornelli contano gli ingressi, non le uscite: la presenza in un istante non si misura, si stima.
-- Stima: chi e' entrato negli ultimi `permanenza_media` minuti (core.parametro) e' ancora dentro.
--   presenza_stimata(t) = ingressi validi nell'intervallo (t - permanenza_media, t], stesso giorno
-- Istanti ogni 15 minuti dall'apertura alla chiusura di ogni giorno di fiera (anche 2026: in diretta si riempie).
-- padiglione = 'TOTALE' e' la fiera intera. Il cruscotto mostra "presenza stimata", mai "presenti".

DROP VIEW IF EXISTS mart.presenza_stimata CASCADE;
CREATE VIEW mart.presenza_stimata AS
WITH par AS (
    SELECT max(valore) FILTER (WHERE chiave = 'permanenza_media') AS permanenza,
           max(valore) FILTER (WHERE chiave = 'ora_apertura')     AS apertura,
           max(valore) FILTER (WHERE chiave = 'ora_chiusura')     AS chiusura
    FROM core.parametro
),
istanti AS (
    SELECT d.edizione, d.data, d.giorno_fiera,
           (d.data + make_interval(mins => m)) AT TIME ZONE 'Europe/Rome' AS istante
    FROM core.data d, par,
         generate_series((par.apertura * 60)::int, (par.chiusura * 60)::int, 15) AS m
    WHERE d.edizione IS NOT NULL
),
zone AS (
    SELECT codice AS padiglione FROM core.padiglione
    UNION ALL SELECT 'TOTALE'
)
SELECT t.edizione, t.data, t.giorno_fiera, t.istante,
       (t.istante AT TIME ZONE 'Europe/Rome')::time AS ora_locale,
       z.padiglione,
       (SELECT count(*)
        FROM core.ingresso i JOIN core.varco v ON v.codice = i.varco
        WHERE i.stato = 'valido'
          AND i.edizione = t.edizione
          AND (z.padiglione = 'TOTALE' OR v.padiglione = z.padiglione)
          AND i.letto_il >  t.istante - make_interval(mins => par.permanenza::int)
          AND i.letto_il <= t.istante
          AND (i.letto_il AT TIME ZONE 'Europe/Rome')::date = t.data) AS presenza_stimata,
       par.permanenza::int AS permanenza_minuti
FROM istanti t CROSS JOIN zone z CROSS JOIN par;
COMMENT ON VIEW mart.presenza_stimata IS
    'Stima delle persone presenti ogni 15 minuti, per padiglione di ingresso e totale. Assunzione: core.parametro.permanenza_media';

DROP VIEW IF EXISTS mart.picco_presenza CASCADE;
CREATE VIEW mart.picco_presenza AS
SELECT DISTINCT ON (edizione, data, padiglione)
       edizione, data, giorno_fiera, padiglione,
       presenza_stimata AS picco, ora_locale AS ora_picco, permanenza_minuti
FROM mart.presenza_stimata
ORDER BY edizione, data, padiglione, presenza_stimata DESC, istante;
COMMENT ON VIEW mart.picco_presenza IS
    'KPI picco di presenza: massimo della presenza stimata per giorno e padiglione, con l''ora in cui si raggiunge';
