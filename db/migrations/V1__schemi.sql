-- V1: i quattro strati del database (docs/architettura.md, D2).
-- Le tabelle arrivano nelle migrazioni successive, dopo l'approvazione dello schema al SAL 1.
-- Convenzione Flyway: V<numero>__<descrizione>.sql, mai modificare una migrazione gia' su main.

CREATE SCHEMA IF NOT EXISTS staging;  -- copia 1:1 dei file sorgente, colonne text
CREATE SCHEMA IF NOT EXISTS core;     -- modello pulito a stella
CREATE SCHEMA IF NOT EXISTS mart;     -- viste KPI: unica definizione degli indicatori
CREATE SCHEMA IF NOT EXISTS qualita;  -- righe scartate o sospette con codice anomalia

COMMENT ON SCHEMA staging IS 'Dati grezzi caricati con COPY, nessuna trasformazione';
COMMENT ON SCHEMA core    IS 'Modello pulito: tipi, chiavi, fuso Europe/Rome, nomi unificati tra edizioni';
COMMENT ON SCHEMA mart    IS 'Viste per API e Power BI: ogni KPI e'' calcolato solo qui';
COMMENT ON SCHEMA qualita IS 'Registro anomalie (codici A01-A21 di docs/analisi-dati.md)';

-- Registro delle anomalie: ogni scarto o correzione lascia traccia qui.
CREATE TABLE IF NOT EXISTS qualita.anomalia (
    id             bigserial PRIMARY KEY,
    codice         text        NOT NULL,          -- es. 'A10'
    sorgente       text        NOT NULL,          -- es. 'tornelli_2025.csv'
    riga_sorgente  integer,
    chiave         text,                          -- es. codice biglietto o id contratto
    descrizione    text        NOT NULL,
    azione         text        NOT NULL CHECK (azione IN ('scartata', 'corretta', 'segnalata')),
    rilevata_il    timestamptz NOT NULL DEFAULT now()
);
