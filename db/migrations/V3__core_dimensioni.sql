-- V3: dimensioni condivise del modello a stella (docs/architettura.md, D5).
-- Sono il motivo per cui 2024, 2025 e 2026 si possono confrontare: stessi codici in tutte le edizioni.
-- Le dimensioni fisse (edizioni, padiglioni, varchi, fasce d'eta', calendario) nascono qui;
-- province e tipi biglietto arrivano da data/reference con il caricamento; stand ed espositori dal commerciale.

-- ---------------------------------------------------------------- edizione
CREATE TABLE core.edizione (
    anno         smallint PRIMARY KEY,
    data_inizio  date NOT NULL,
    data_fine    date NOT NULL,
    CHECK (data_fine >= data_inizio)
);
COMMENT ON TABLE core.edizione IS 'Una riga per edizione della fiera; giorni di apertura secondo il brief e i dati';

INSERT INTO core.edizione (anno, data_inizio, data_fine) VALUES
    (2024, '2024-12-20', '2024-12-22'),
    (2025, '2025-12-19', '2025-12-21'),
    (2026, '2026-12-18', '2026-12-20');

-- ---------------------------------------------------------------- calendario
CREATE TABLE core.data (
    data              date PRIMARY KEY,
    anno              smallint NOT NULL,
    mese              smallint NOT NULL,
    giorno_settimana  smallint NOT NULL,   -- 1 = lunedi' ... 7 = domenica (ISO)
    edizione          smallint REFERENCES core.edizione,   -- valorizzata solo nei giorni di fiera
    giorno_fiera      smallint             -- 1, 2, 3 nei giorni di fiera
);
COMMENT ON TABLE core.data IS 'Calendario 2024-2026: serve a Power BI e alle domande "in quali giorni il pubblico compra"';

INSERT INTO core.data (data, anno, mese, giorno_settimana, edizione, giorno_fiera)
SELECT g::date, extract(year FROM g), extract(month FROM g), extract(isodow FROM g),
       e.anno, CASE WHEN e.anno IS NOT NULL THEN g::date - e.data_inizio + 1 END
FROM generate_series('2024-01-01'::date, '2026-12-31'::date, interval '1 day') AS g
LEFT JOIN core.edizione e ON g::date BETWEEN e.data_inizio AND e.data_fine;

-- ---------------------------------------------------------------- padiglione e varco
CREATE TABLE core.padiglione (
    codice  text PRIMARY KEY,
    nome    text NOT NULL
);
INSERT INTO core.padiglione (codice, nome) VALUES
    ('P1', 'Console & PC'),
    ('P2', 'Esports & Community'),
    ('P3', 'Indie, Retro & Cosplay');

CREATE TABLE core.varco (
    codice      text PRIMARY KEY,   -- formato 2025: "P1-Nord"; il 2024 ("P1 Nord") si riconduce qui
    padiglione  text NOT NULL REFERENCES core.padiglione
);
COMMENT ON TABLE core.varco IS 'Porte di ingresso dei padiglioni: gli ingressi sono "ingressi da", non "presenti in"';
INSERT INTO core.varco (codice, padiglione) VALUES
    ('P1-Nord', 'P1'), ('P1-Sud', 'P1'), ('P2-Ovest', 'P2'), ('P3-Est', 'P3');

-- ---------------------------------------------------------------- fascia d'eta'
CREATE TABLE core.fascia_eta (
    codice  text PRIMARY KEY,
    ordine  smallint NOT NULL,
    minore  boolean  NOT NULL   -- true: dati da tutelare (A18, A20), solo aggregati sopra soglia
);
INSERT INTO core.fascia_eta (codice, ordine, minore) VALUES
    ('0-7', 1, true), ('8-13', 2, true), ('14-17', 3, true),
    ('18-24', 4, false), ('25-34', 5, false), ('35-44', 6, false), ('45+', 7, false),
    ('famiglia', 8, true),   -- biglietto Family: comprende minori
    ('ND', 9, false);        -- non dichiarata (A06), esclusa dalle percentuali per eta'

-- ---------------------------------------------------------------- provincia (da data/reference/province.csv)
CREATE TABLE core.provincia (
    sigla  text PRIMARY KEY,   -- 'ND' = non dichiarata (A05)
    nome   text NOT NULL
);

CREATE TABLE core.provincia_variante (
    valore_sorgente  text PRIMARY KEY,   -- grafia trovata nei file, '' compresa
    sigla            text NOT NULL REFERENCES core.provincia
);
COMMENT ON TABLE core.provincia_variante IS 'Decodifica delle grafie libere della biglietteria (A05)';

-- ---------------------------------------------------------------- tipo biglietto (da data/reference/tipi_biglietto.csv)
CREATE TABLE core.tipo_biglietto (
    codice  text PRIMARY KEY   -- codice stabile tra edizioni (A08): INTERO, FAMILY, ABB3...
);

CREATE TABLE core.tipo_biglietto_nome (
    edizione       smallint NOT NULL REFERENCES core.edizione,
    nome_sorgente  text     NOT NULL,
    codice         text     NOT NULL REFERENCES core.tipo_biglietto,
    PRIMARY KEY (edizione, nome_sorgente)
);
COMMENT ON TABLE core.tipo_biglietto_nome IS 'Nome commerciale del tipo biglietto in ciascuna edizione (A08)';

-- ---------------------------------------------------------------- stand ed espositore (dal commerciale; dal 2026 da Dataverse)
CREATE TABLE core.stand (
    codice      text     PRIMARY KEY,   -- "P1-A01"
    padiglione  text     NOT NULL REFERENCES core.padiglione,
    mq          numeric(6,1) NOT NULL CHECK (mq > 0),
    posizione   text     NOT NULL CHECK (posizione IN ('linea', 'angolo', 'penisola', 'isola')),
    attivo_dal  smallint NOT NULL   -- prima edizione in cui lo stand esiste
);

CREATE TABLE core.espositore (
    id               text PRIMARY KEY,   -- "ESP001"
    ragione_sociale  text NOT NULL,
    partita_iva      text,
    settore          text,
    citta            text,
    referente        text,   -- dato personale: resta nel back-office, mai nel portale
    email_referente  text    -- dato personale: idem
);
COMMENT ON COLUMN core.espositore.referente IS 'Dato personale: non esposto da mart e portale';
