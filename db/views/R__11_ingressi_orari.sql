-- Ingressi validi per giorno, ora, varco e padiglione (STF-04).
-- Ora locale Europe/Rome. Il padiglione e' quello del varco: sono "ingressi da", non "presenti in".
-- giorno_fiera (1, 2, 3) serve a confrontare la stessa ora tra edizioni (domande "a che ora i padiglioni sono piu' pieni?").

DROP VIEW IF EXISTS mart.ingressi_orari CASCADE;
CREATE VIEW mart.ingressi_orari AS
SELECT i.edizione,
       (i.letto_il AT TIME ZONE 'Europe/Rome')::date                    AS data,
       d.giorno_fiera,
       extract(hour FROM i.letto_il AT TIME ZONE 'Europe/Rome')::int    AS ora,
       v.padiglione,
       i.varco,
       count(*)                                                         AS ingressi
FROM core.ingresso i
JOIN core.varco v ON v.codice = i.varco
LEFT JOIN core.data d ON d.data = (i.letto_il AT TIME ZONE 'Europe/Rome')::date
WHERE i.stato = 'valido'
GROUP BY 1, 2, 3, 4, 5, 6;
COMMENT ON VIEW mart.ingressi_orari IS
    'Presenze per edizione, giorno, ora (0-23 locale), varco. La somma su tutte le righe di un''edizione = mart.presenze_edizione.presenze';
