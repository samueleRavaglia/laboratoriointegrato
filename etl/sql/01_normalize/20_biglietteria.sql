-- Biglietteria: dai file grezzi a una tabella tipizzata (n_biglietto), ancora senza scartare nulla.
-- Le tabelle di staging delle edizioni non caricate questa volta sono vuote (F-17): l'UNION le attraversa senza righe.
-- Formati: separatore ';', decimali con virgola, date gg/mm/aaaa in ora locale (sessione in Europe/Rome).
-- Decodifiche: tipo biglietto per edizione (A08), provincia libera -> sigla (A05), fascia vuota -> ND (A06).

CREATE TEMP TABLE n_biglietto AS
SELECT b.sorgente,
       b.riga::int                                             AS riga,
       b.edizione::smallint                                    AS edizione,
       b.id_biglietto,
       b.id_ordine,
       to_timestamp(b.data_acquisto, 'DD/MM/YYYY HH24:MI')      AS acquistato_il,
       b.canale,
       b.tipo_biglietto                                        AS tipo_sorgente,
       tn.codice                                               AS tipo_biglietto,      -- NULL = nome non mappato
       CASE WHEN b.giorno_valido ~ '^\d{2}/\d{2}/\d{4}$'
            THEN to_date(b.giorno_valido, 'DD/MM/YYYY') END    AS giorno_valido,       -- NULL = "3 giorni"
       replace(b.prezzo, ',', '.')::numeric(8,2)               AS prezzo_eur,
       b.persone::smallint                                     AS persone,
       b.fascia_eta                                            AS fascia_sorgente,
       CASE WHEN b.fascia_eta = '' THEN 'ND' ELSE fe.codice END AS fascia_eta,         -- NULL = fascia sconosciuta
       b.provincia                                             AS provincia_sorgente,
       pv.sigla                                                AS provincia,           -- NULL = grafia non mappata
       nullif(b.codice_sconto, '')                             AS codice_sconto
FROM (
    SELECT 'biglietteria_2024.csv' AS sorgente, 2024 AS edizione, * FROM staging.biglietteria_2024
    UNION ALL
    SELECT 'biglietteria_2025.csv', 2025, * FROM staging.biglietteria_2025
    UNION ALL
    SELECT 'biglietteria_2026.csv', 2026, * FROM staging.biglietteria_2026
) b
LEFT JOIN core.tipo_biglietto_nome tn ON tn.edizione = b.edizione AND tn.nome_sorgente = b.tipo_biglietto
LEFT JOIN core.provincia_variante pv  ON pv.valore_sorgente = b.provincia
LEFT JOIN core.fascia_eta fe          ON fe.codice = b.fascia_eta;
