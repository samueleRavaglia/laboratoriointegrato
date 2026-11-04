-- V2: staging, copia 1:1 dei file consegnati al kickoff (docs/architettura.md, D2) e registro dei caricamenti.
-- Una tabella per file. Tutte le colonne sono text e nessuna e' NULL: il COPY usa NULL '\N',
-- quindi una cella vuota resta stringa vuota e la decisione su cosa significa la prende la trasformazione.
-- I nomi delle colonne seguono l'ordine dell'intestazione del file (snake_case, senza accenti).
-- "riga" e' il numero della riga di dati nel file (1 = prima riga dopo l'intestazione).

-- ---------------------------------------------------------------- biglietteria (fornitore biglietteria)
CREATE TABLE staging.biglietteria_2024 (
    riga            bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_ordine       text NOT NULL,
    id_biglietto    text NOT NULL,
    data_acquisto   text NOT NULL,   -- gg/mm/aaaa hh:mi, ora locale
    canale          text NOT NULL,
    tipo_biglietto  text NOT NULL,
    giorno_valido   text NOT NULL,   -- gg/mm/aaaa oppure "3 giorni"
    prezzo          text NOT NULL,   -- decimale con virgola
    persone         text NOT NULL,
    fascia_eta      text NOT NULL,
    provincia       text NOT NULL,
    codice_sconto   text NOT NULL
);
CREATE TABLE staging.biglietteria_2025 (LIKE staging.biglietteria_2024 INCLUDING ALL);

-- ---------------------------------------------------------------- tornelli (due fornitori diversi, A09)
CREATE TABLE staging.tornelli_2024 (
    riga    bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    data    text NOT NULL,   -- gg/mm/aaaa
    ora     text NOT NULL,   -- hh:mi:ss, ora locale
    varco   text NOT NULL,   -- "P1 Nord"
    codice  text NOT NULL,
    esito   text NOT NULL    -- 1 = passato, 0 = respinto
);

CREATE TABLE staging.tornelli_2025 (
    riga           bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    timestamp_utc  text NOT NULL,   -- ISO 8601 in UTC
    ticket_code    text NOT NULL,
    gate_id        text NOT NULL,   -- "P1-Nord"
    result         text NOT NULL    -- OK / KO
);

-- ---------------------------------------------------------------- scanner agli stand (solo 2025)
CREATE TABLE staging.visite_stand_2025 (
    riga          bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    codice_stand  text NOT NULL,
    data          text NOT NULL,
    ora           text NOT NULL,
    scansioni     text NOT NULL
);

CREATE TABLE staging.contatti_stand_2025 (
    riga                bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_contatto         text NOT NULL,
    codice_stand        text NOT NULL,
    id_espositore       text NOT NULL,
    data_ora            text NOT NULL,   -- colonna "timestamp" del file
    email               text NOT NULL,
    fascia_eta          text NOT NULL,
    provincia           text NOT NULL,
    consenso_marketing  text NOT NULL,
    interesse           text NOT NULL
);

-- ---------------------------------------------------------------- commerciale (Excel, un foglio = un CSV)
CREATE TABLE staging.commerciale_espositori (
    riga             bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_espositore    text NOT NULL,
    ragione_sociale  text NOT NULL,
    partita_iva      text NOT NULL,
    settore          text NOT NULL,
    citta            text NOT NULL,
    referente        text NOT NULL,
    email_referente  text NOT NULL
);

CREATE TABLE staging.commerciale_planimetria (
    riga             bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    codice_stand     text NOT NULL,
    padiglione       text NOT NULL,
    nome_padiglione  text NOT NULL,
    mq               text NOT NULL,
    posizione        text NOT NULL,
    attivo_dal       text NOT NULL
);

CREATE TABLE staging.commerciale_listino_2026 (
    riga                 bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    codice               text NOT NULL,
    voce                 text NOT NULL,
    unita                text NOT NULL,
    prezzo_unitario_eur  text NOT NULL,
    disponibilita        text NOT NULL,
    note                 text NOT NULL
);

CREATE TABLE staging.commerciale_contratti (
    riga                    bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_contratto            text NOT NULL,
    edizione                text NOT NULL,
    id_espositore           text NOT NULL,   -- vuoto nel 2024 (A01)
    ragione_sociale         text NOT NULL,
    partita_iva             text NOT NULL,
    codice_stand            text NOT NULL,
    data_firma              text NOT NULL,
    imponibile_listino_eur  text NOT NULL,
    sconto_pct              text NOT NULL,
    imponibile_eur          text NOT NULL,
    acconto_scadenza        text NOT NULL,
    acconto_pagato_il       text NOT NULL,
    saldo_scadenza          text NOT NULL,
    saldo_pagato_il         text NOT NULL,
    rinnovo                 text NOT NULL
);

CREATE TABLE staging.commerciale_righe_contratto (
    riga_file            bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,  -- "riga" e' gia' una colonna del foglio
    id_contratto         text NOT NULL,
    riga                 text NOT NULL,
    codice_voce          text NOT NULL,
    descrizione          text NOT NULL,
    quantita             text NOT NULL,
    prezzo_unitario_eur  text NOT NULL,
    importo_eur          text NOT NULL
);

-- ---------------------------------------------------------------- tabelle di decodifica versionate (data/reference)
CREATE TABLE staging.ref_province (
    riga             bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    valore_sorgente  text NOT NULL,
    sigla            text NOT NULL,
    nome             text NOT NULL
);

CREATE TABLE staging.ref_tipi_biglietto (
    riga           bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    codice         text NOT NULL,
    edizione       text NOT NULL,
    nome_sorgente  text NOT NULL
);

-- ---------------------------------------------------------------- registro dei caricamenti
-- Una riga per file a ogni esecuzione di scripts/carica-dati.sh: quante righe lette, accettate, scartate.
CREATE TABLE qualita.caricamento (
    id               bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    sorgente         text        NOT NULL,
    eseguito_il      timestamptz NOT NULL DEFAULT now(),
    righe_lette      integer     NOT NULL,
    righe_accettate  integer,
    righe_scartate   integer
);
COMMENT ON TABLE qualita.caricamento IS 'Esito di ogni caricamento per file sorgente: lette = accettate + scartate';

CREATE INDEX anomalia_sorgente_codice_idx ON qualita.anomalia (sorgente, codice);
