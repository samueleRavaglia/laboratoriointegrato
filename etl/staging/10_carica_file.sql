-- Staging: COPY 1:1 dei file in staging (V2__staging.sql). Gira dentro la transazione di scripts/carica-dati.sh.
-- NULL '\N': nessuna cella vuota diventa NULL, resta stringa vuota (il significato lo decide la trasformazione).
-- I percorsi /data/... sono la cartella data/ della repo, montata in sola lettura nel container del database.

TRUNCATE staging.biglietteria_2024, staging.biglietteria_2025, staging.tornelli_2024, staging.tornelli_2025,
         staging.visite_stand_2025, staging.contatti_stand_2025, staging.commerciale_espositori,
         staging.commerciale_planimetria, staging.commerciale_listino_2026, staging.commerciale_contratti,
         staging.commerciale_righe_contratto, staging.ref_province, staging.ref_tipi_biglietto,
         staging.ref_abbinamento_2024
    RESTART IDENTITY;

-- biglietteria: separatore ';', 2025 in UTF-8 con accenti
COPY staging.biglietteria_2024 (id_ordine, id_biglietto, data_acquisto, canale, tipo_biglietto, giorno_valido, prezzo,
                                persone, fascia_eta, provincia, codice_sconto)
    FROM '/data/raw/biglietteria_2024.csv' (FORMAT csv, DELIMITER ';', HEADER, NULL '\N', ENCODING 'UTF8');
COPY staging.biglietteria_2025 (id_ordine, id_biglietto, data_acquisto, canale, tipo_biglietto, giorno_valido, prezzo,
                                persone, fascia_eta, provincia, codice_sconto)
    FROM '/data/raw/biglietteria_2025.csv' (FORMAT csv, DELIMITER ';', HEADER, NULL '\N', ENCODING 'UTF8');

-- tornelli: 2024 con ';' e fine riga CRLF (COPY lo gestisce), 2025 con ',' (A09)
COPY staging.tornelli_2024 (data, ora, varco, codice, esito)
    FROM '/data/raw/tornelli_2024.csv' (FORMAT csv, DELIMITER ';', HEADER, NULL '\N');
COPY staging.tornelli_2025 (timestamp_utc, ticket_code, gate_id, result)
    FROM '/data/raw/tornelli_2025.csv' (FORMAT csv, HEADER, NULL '\N');

-- scanner agli stand
COPY staging.visite_stand_2025 (codice_stand, data, ora, scansioni)
    FROM '/data/raw/visite_stand_2025.csv' (FORMAT csv, HEADER, NULL '\N');
COPY staging.contatti_stand_2025 (id_contatto, codice_stand, id_espositore, data_ora, email, fascia_eta, provincia,
                                  consenso_marketing, interesse)
    FROM '/data/raw/contatti_stand_2025.csv' (FORMAT csv, HEADER, NULL '\N');

-- commerciale: CSV prodotti da etl/extract/excel_to_csv.py
COPY staging.commerciale_espositori (id_espositore, ragione_sociale, partita_iva, settore, citta, referente, email_referente)
    FROM '/data/export/commerciale_espositori.csv' (FORMAT csv, HEADER, NULL '\N');
COPY staging.commerciale_planimetria (codice_stand, padiglione, nome_padiglione, mq, posizione, attivo_dal)
    FROM '/data/export/commerciale_planimetria.csv' (FORMAT csv, HEADER, NULL '\N');
COPY staging.commerciale_listino_2026 (codice, voce, unita, prezzo_unitario_eur, disponibilita, note)
    FROM '/data/export/commerciale_listino_2026.csv' (FORMAT csv, HEADER, NULL '\N');
COPY staging.commerciale_contratti (id_contratto, edizione, id_espositore, ragione_sociale, partita_iva, codice_stand,
                                    data_firma, imponibile_listino_eur, sconto_pct, imponibile_eur, acconto_scadenza,
                                    acconto_pagato_il, saldo_scadenza, saldo_pagato_il, rinnovo)
    FROM '/data/export/commerciale_contratti.csv' (FORMAT csv, HEADER, NULL '\N');
COPY staging.commerciale_righe_contratto (id_contratto, riga, codice_voce, descrizione, quantita, prezzo_unitario_eur,
                                          importo_eur)
    FROM '/data/export/commerciale_righe_contratto.csv' (FORMAT csv, HEADER, NULL '\N');

-- tabelle di decodifica versionate
COPY staging.ref_province (valore_sorgente, sigla, nome)
    FROM '/data/reference/province.csv' (FORMAT csv, HEADER, NULL '\N');
COPY staging.ref_tipi_biglietto (codice, edizione, nome_sorgente)
    FROM '/data/reference/tipi_biglietto.csv' (FORMAT csv, HEADER, NULL '\N');
COPY staging.ref_abbinamento_2024 (id_contratto, id_espositore, metodo, ragione_sociale_contratto, ragione_sociale_anagrafica)
    FROM '/data/reference/abbinamento_contratti_2024.csv' (FORMAT csv, HEADER, NULL '\N');

-- Un nuovo caricamento sostituisce le anomalie del precedente per gli stessi file:
-- ogni trasformazione le riscrive. I dati arrivati dall'API (sorgente 'api') non si toccano.
DELETE FROM qualita.anomalia
WHERE sorgente IN ('biglietteria_2024.csv', 'biglietteria_2025.csv', 'tornelli_2024.csv', 'tornelli_2025.csv',
                   'visite_stand_2025.csv', 'contatti_stand_2025.csv', 'ARCADE_Commerciale.xlsx');

-- Registro: righe lette per file. Accettate e scartate le scrive la trasformazione del file.
INSERT INTO qualita.caricamento (sorgente, righe_lette)
SELECT * FROM (VALUES
    ('biglietteria_2024.csv',   (SELECT count(*) FROM staging.biglietteria_2024)::int),
    ('biglietteria_2025.csv',   (SELECT count(*) FROM staging.biglietteria_2025)::int),
    ('tornelli_2024.csv',       (SELECT count(*) FROM staging.tornelli_2024)::int),
    ('tornelli_2025.csv',       (SELECT count(*) FROM staging.tornelli_2025)::int),
    ('visite_stand_2025.csv',   (SELECT count(*) FROM staging.visite_stand_2025)::int),
    ('contatti_stand_2025.csv', (SELECT count(*) FROM staging.contatti_stand_2025)::int),
    ('ARCADE_Commerciale.xlsx', (SELECT count(*) FROM staging.commerciale_contratti)::int)
) AS v(sorgente, righe_lette);
