-- Stand (solo 2025): scansioni orarie e contatti dai file degli scanner, in tabelle tipizzate, senza scartare nulla.
-- Numero 60 e non 40: le regole guardano stand, espositori e contratti, che in un caricamento completo arrivano
-- dal commerciale nei passi 50 e 55 (n_stand, n_contratto) e vanno in core solo nel loro 03_transform.
-- Le tabelle di staging dei file non caricati questa volta sono vuote (F-17): qui non ci sono righe.

-- Visite: una riga per stand e ora. ora_inizio e' l'inizio della fascia, in ora locale (sessione Europe/Rome).
CREATE TEMP TABLE n_visita AS
SELECT 'visite_stand_2025.csv'                                          AS sorgente,
       riga::int                                                        AS riga,
       2025::smallint                                                   AS edizione,
       codice_stand,
       data::date                                                       AS data,
       left(ora, 2)::int                                                AS ora,
       to_timestamp(data || ' ' || ora, 'YYYY-MM-DD HH24:MI')           AS ora_inizio,
       scansioni::int                                                   AS scansioni,
       NULL::text                                                       AS motivo_scarto
FROM staging.visite_stand_2025;

-- Contatti: l'email si normalizza (minuscole, senza spazi) perche' identifica la persona tra piu' stand (A21).
-- Consenso: solo "SI" e' un si'; vuoto = no (A19). Provincia e fascia con le stesse decodifiche della biglietteria.
CREATE TEMP TABLE n_contatto AS
SELECT 'contatti_stand_2025.csv'                                        AS sorgente,
       k.riga::int                                                      AS riga,
       2025::smallint                                                   AS edizione,
       k.id_contatto                                                    AS id,
       k.codice_stand,
       k.id_espositore,
       to_timestamp(k.data_ora, 'YYYY-MM-DD HH24:MI')                   AS raccolto_il,
       lower(btrim(k.email))                                            AS email,
       k.fascia_eta                                                     AS fascia_sorgente,
       CASE WHEN k.fascia_eta = '' THEN 'ND' ELSE fe.codice END         AS fascia_eta,   -- NULL = fascia sconosciuta
       coalesce(fe.minore, false)                                       AS minore,       -- core.fascia_eta: 14-17 e piu' giovani
       k.provincia                                                      AS provincia_sorgente,
       pv.sigla                                                         AS provincia,    -- NULL = grafia non mappata
       k.consenso_marketing                                             AS consenso_sorgente,
       upper(btrim(k.consenso_marketing)) = 'SI'                        AS consenso_marketing,
       nullif(btrim(k.interesse), '')                                   AS interesse,
       NULL::text                                                       AS motivo_scarto
FROM staging.contatti_stand_2025 k
LEFT JOIN core.fascia_eta fe          ON fe.codice = k.fascia_eta
LEFT JOIN core.provincia_variante pv  ON pv.valore_sorgente = k.provincia;
