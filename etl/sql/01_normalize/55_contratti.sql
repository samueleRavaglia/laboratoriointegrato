-- Commerciale, contratti: foglio Contratti e Righe_contratto in tabelle tipizzate.
-- I contratti 2024 non hanno id espositore (A01): lo prende dalla tabella versionata data/reference/abbinamento_contratti_2024.csv.

CREATE TEMP TABLE n_contratto AS
SELECT c.riga::int                                              AS riga,
       c.id_contratto                                           AS id,
       c.edizione::smallint                                     AS edizione,
       coalesce(nullif(c.id_espositore, ''), a.id_espositore)   AS id_espositore,   -- NULL = non abbinato
       c.id_espositore = ''                                     AS senza_id,
       a.metodo                                                 AS metodo_abbinamento,
       c.codice_stand,
       c.data_firma::date                                       AS data_firma,
       c.imponibile_listino_eur::numeric(12,2)                  AS imponibile_listino_eur,
       c.sconto_pct::numeric(5,4)                               AS sconto_pct,
       c.imponibile_eur::numeric(12,2)                          AS imponibile_eur,
       c.rinnovo::boolean                                       AS rinnovo,
       c.acconto_scadenza::date                                 AS acconto_scadenza,
       nullif(c.acconto_pagato_il, '')::date                    AS acconto_pagato_il,
       c.saldo_scadenza::date                                   AS saldo_scadenza,
       nullif(c.saldo_pagato_il, '')::date                      AS saldo_pagato_il,
       (SELECT sum(r.importo_eur::numeric) FROM staging.commerciale_righe_contratto r
        WHERE r.id_contratto = c.id_contratto)                  AS somma_righe,
       NULL::text                                               AS motivo_scarto
FROM staging.commerciale_contratti c
LEFT JOIN staging.ref_abbinamento_2024 a ON a.id_contratto = c.id_contratto;

CREATE TEMP TABLE n_riga AS
SELECT id_contratto, riga::smallint AS riga, codice_voce, descrizione, quantita::numeric(10,2) AS quantita,
       prezzo_unitario_eur::numeric(12,2) AS prezzo_unitario_eur, importo_eur::numeric(12,2) AS importo_eur
FROM staging.commerciale_righe_contratto;
