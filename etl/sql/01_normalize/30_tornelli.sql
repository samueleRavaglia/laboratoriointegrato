-- Tornelli: due fornitori, due formati (A09), ricondotti a una tabella sola (n_lettura).
--   2024 (fornitore A): data e ora separate, ora LOCALE, varco "P1 Nord", esito 1/0
--   2025 e 2026 (fornitore B): ISO 8601 in UTC, varco "P1-Nord", esito OK/KO
-- In entrambi i casi letto_il e' timestamptz: il 2025 non risulta piu' anticipato di un'ora.

CREATE TEMP TABLE n_lettura AS
SELECT 'tornelli_2024.csv'                                         AS sorgente,
       riga::int                                                   AS riga,
       2024::smallint                                              AS edizione,
       codice,
       replace(varco, ' ', '-')                                    AS varco,
       to_timestamp(data || ' ' || ora, 'DD/MM/YYYY HH24:MI:SS')   AS letto_il,   -- ora locale (sessione Europe/Rome)
       esito = '1'                                                 AS esito
FROM staging.tornelli_2024
UNION ALL
SELECT 'tornelli_2025.csv',
       riga::int,
       2025::smallint,
       ticket_code,
       gate_id,
       timestamp_utc::timestamptz,                                               -- la 'Z' finale dice UTC
       result = 'OK'
FROM staging.tornelli_2025
UNION ALL
SELECT 'tornelli_2026.csv',
       riga::int,
       2026::smallint,
       ticket_code,
       gate_id,
       timestamp_utc::timestamptz,
       result = 'OK'
FROM staging.tornelli_2026;
