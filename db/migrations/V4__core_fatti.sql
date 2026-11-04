-- V4: fatti del modello a stella (docs/architettura.md, D5).
-- Granularita' fine: ogni KPI si calcola da qui nelle viste mart, mai nelle interfacce.
-- Ogni fatto caricato da file conserva sorgente e riga di origine, per risalire al dato grezzo.

-- ---------------------------------------------------------------- pubblico: biglietti
CREATE TABLE core.biglietto (
    id              text        PRIMARY KEY,   -- "T25000001"
    id_ordine       text        NOT NULL,
    edizione        smallint    NOT NULL REFERENCES core.edizione,
    acquistato_il   timestamptz NOT NULL,
    canale          text        NOT NULL,      -- Online, Cassa, Rivenditore partner
    tipo_biglietto  text        NOT NULL REFERENCES core.tipo_biglietto,
    giorno_valido   date,                      -- NULL = valido tutti i giorni (abbonamento)
    prezzo_eur      numeric(8,2) NOT NULL CHECK (prezzo_eur >= 0),
    persone         smallint    NOT NULL CHECK (persone > 0),   -- Family = 4: un biglietto, piu' presenze
    fascia_eta      text        NOT NULL REFERENCES core.fascia_eta,
    provincia       text        NOT NULL REFERENCES core.provincia,
    codice_sconto   text,                      -- canale promozionale, non sconto (A07): KPI sul prezzo pagato
    sorgente        text        NOT NULL,
    riga_sorgente   integer
);
COMMENT ON TABLE core.biglietto IS 'Un biglietto venduto. Biglietti venduti != ingressi != persone: un Family e'' 1 biglietto';
CREATE INDEX biglietto_edizione_idx ON core.biglietto (edizione, tipo_biglietto);

-- ---------------------------------------------------------------- pubblico: letture ai varchi
CREATE TABLE core.ingresso (
    id               bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    edizione         smallint    NOT NULL REFERENCES core.edizione,
    codice_biglietto text        NOT NULL,   -- senza FK: i codici mai venduti (A11) restano visibili
    varco            text        NOT NULL REFERENCES core.varco,
    letto_il         timestamptz NOT NULL,
    esito_varco      boolean     NOT NULL,   -- quello che ha deciso il tornello: true = passato
    stato            text        NOT NULL CHECK (stato IN
                        ('valido', 'doppia_lettura', 'codice_sconosciuto', 'antipassback', 'respinto')),
    sorgente         text        NOT NULL,   -- file o 'api'
    riga_sorgente    integer
);
COMMENT ON TABLE core.ingresso IS
    'Ogni lettura ai varchi, classificata da core.registra_lettura(). Una presenza = una riga con stato = ''valido''';
COMMENT ON COLUMN core.ingresso.stato IS
    'valido; doppia_lettura (A10, < 10 s dallo stesso codice); codice_sconosciuto (A11); antipassback (A12, respinto dopo un ingresso); respinto';
CREATE INDEX ingresso_codice_idx ON core.ingresso (codice_biglietto, letto_il);
CREATE INDEX ingresso_edizione_idx ON core.ingresso (edizione, letto_il) WHERE stato = 'valido';

-- ---------------------------------------------------------------- stand: visite e contatti
CREATE TABLE core.visita_stand_oraria (
    codice_stand   text        NOT NULL REFERENCES core.stand,
    edizione       smallint    NOT NULL REFERENCES core.edizione,
    ora_inizio     timestamptz NOT NULL,   -- inizio della fascia oraria
    scansioni      integer     NOT NULL CHECK (scansioni >= 0),   -- visite, non visitatori unici (A17)
    sorgente       text        NOT NULL,
    riga_sorgente  integer,
    PRIMARY KEY (codice_stand, ora_inizio)
);
COMMENT ON TABLE core.visita_stand_oraria IS 'Scansioni aggregate per stand e ora. Ora assente = dato mancante, non zero (A15)';

-- L'email e' l'unico dato davvero identificativo (A21): sta in una tabella separata con accesso ristretto.
CREATE TABLE core.persona_contatto (
    id     bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    email  text NOT NULL UNIQUE
);
COMMENT ON TABLE core.persona_contatto IS 'Dato personale: accesso solo dal ruolo di export con tutele (POR-09)';

CREATE TABLE core.contatto_stand (
    id                  text        PRIMARY KEY,   -- "L2500001"
    codice_stand        text        NOT NULL REFERENCES core.stand,
    edizione            smallint    NOT NULL REFERENCES core.edizione,
    id_espositore       text        NOT NULL REFERENCES core.espositore,
    id_persona          bigint      NOT NULL REFERENCES core.persona_contatto,
    raccolto_il         timestamptz NOT NULL,
    fascia_eta          text        NOT NULL REFERENCES core.fascia_eta,
    provincia           text        NOT NULL REFERENCES core.provincia,
    consenso_marketing  boolean     NOT NULL,   -- vuoto = false (A19)
    interesse           text,
    sorgente            text        NOT NULL,
    riga_sorgente       integer
);
COMMENT ON COLUMN core.contatto_stand.consenso_marketing IS 'Vuoto nel file = false (A19). I minori non si esportano mai (A18)';
CREATE INDEX contatto_stand_espositore_idx ON core.contatto_stand (id_espositore, edizione);

-- ---------------------------------------------------------------- commerciale: listino, contratti, pagamenti
CREATE TABLE core.listino_voce (
    edizione             smallint NOT NULL REFERENCES core.edizione,
    codice               text     NOT NULL,   -- "SPAZIO-P1", "MAGG-ANGOLO", "SP-STAGE", "EX-EL3"...
    voce                 text     NOT NULL,
    unita                text     NOT NULL,
    prezzo_unitario_eur  numeric(10,4),        -- per le maggiorazioni e' una percentuale (0.10)
    disponibilita        integer,              -- pacchetti di sponsorizzazione disponibili
    note                 text,
    PRIMARY KEY (edizione, codice)
);
COMMENT ON TABLE core.listino_voce IS 'Listino per edizione. 2024 e 2025 ricostruiti dalle righe di contratto (A03)';

CREATE TABLE core.contratto (
    id                      text         PRIMARY KEY,   -- "C2025-0001"
    edizione                smallint     NOT NULL REFERENCES core.edizione,
    id_espositore           text         NOT NULL REFERENCES core.espositore,   -- 2024: da abbinamento (A01)
    codice_stand            text         NOT NULL REFERENCES core.stand,
    data_firma              date         NOT NULL,
    imponibile_listino_eur  numeric(12,2) NOT NULL,
    sconto_pct              numeric(5,4) NOT NULL CHECK (sconto_pct BETWEEN 0 AND 1),
    imponibile_eur          numeric(12,2) NOT NULL,   -- dopo sconto, IVA esclusa: e' il "ricavo" del brief
    rinnovo                 boolean      NOT NULL,
    origine                 text         NOT NULL CHECK (origine IN ('storico', 'power_apps')),
    UNIQUE (edizione, codice_stand)      -- nessuno stand venduto due volte nella stessa edizione
);
COMMENT ON TABLE core.contratto IS '1 contratto = 1 espositore = 1 stand per edizione. Dal 2026 arriva da Power Apps via API';

CREATE TABLE core.riga_contratto (
    id_contratto         text          NOT NULL REFERENCES core.contratto ON DELETE CASCADE,
    riga                 smallint      NOT NULL,
    codice_voce          text          NOT NULL,   -- SPAZIO, MAGG, EX-..., SP-...
    descrizione          text          NOT NULL,
    quantita             numeric(10,2) NOT NULL,
    prezzo_unitario_eur  numeric(12,2) NOT NULL,
    importo_eur          numeric(12,2) NOT NULL,   -- prima dello sconto del contratto
    PRIMARY KEY (id_contratto, riga)
);

CREATE TABLE core.pagamento (
    id_contratto  text          NOT NULL REFERENCES core.contratto ON DELETE CASCADE,
    tipo          text          NOT NULL CHECK (tipo IN ('acconto', 'saldo')),
    scadenza      date          NOT NULL,
    pagato_il     date,                       -- NULL = non pagato; lo stato si calcola, non si salva (A02)
    importo_eur   numeric(12,2),              -- non presente nei dati storici
    PRIMARY KEY (id_contratto, tipo)
);
COMMENT ON TABLE core.pagamento IS 'Scadenze e incassi. Stato (pagato, in ritardo, insoluto) calcolato nelle viste mart';
