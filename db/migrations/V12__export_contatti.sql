-- V12: registro delle esportazioni dei contatti (POR-09).
-- Il contratto chiede che ogni esportazione venga registrata: chi, quando, quante righe. Il registro non contiene
-- email ne' altri dati dei visitatori: solo il codice dell'espositore che ha scaricato il file.
-- Lo scrive solo portale.esporta_contatti() (db/permissions/R__92_portale.sql), nella stessa transazione dell'export.
CREATE TABLE core.export_contatti (
    id             bigint      GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_espositore  text        NOT NULL REFERENCES core.espositore,
    edizione       smallint    NOT NULL REFERENCES core.edizione,
    righe          integer     NOT NULL CHECK (righe >= 0),
    esportato_il   timestamptz NOT NULL DEFAULT now()
);
COMMENT ON TABLE core.export_contatti IS
    'Registro delle esportazioni dei contatti dal portale (POR-09): chi, quando, quante righe. Nessun dato dei visitatori';
CREATE INDEX export_contatti_espositore_idx ON core.export_contatti (id_espositore, esportato_il);
