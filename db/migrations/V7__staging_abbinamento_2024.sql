-- V7: staging della tabella di abbinamento contratti 2024 -> espositori (DIR-02, anomalia A01).
-- I contratti 2024 non hanno id espositore ne' partita IVA: il collegamento e' deciso una volta,
-- rivisto a mano e versionato in data/reference/abbinamento_contratti_2024.csv. Il caricamento lo legge da qui.

CREATE TABLE staging.ref_abbinamento_2024 (
    riga                        bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_contratto                text NOT NULL,
    id_espositore               text NOT NULL,
    metodo                      text NOT NULL,   -- esatto | senza_plurale
    ragione_sociale_contratto   text NOT NULL,
    ragione_sociale_anagrafica  text NOT NULL
);
