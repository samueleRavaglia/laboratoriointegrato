-- V1: i quattro strati del database (docs/architettura.md, D2).
-- Le tabelle arrivano con le migrazioni successive, una per argomento (V2__staging.sql, V3__core_dimensioni.sql, ...).
-- Regola: una migrazione già su main non si modifica mai; per cambiare qualcosa se ne scrive una nuova.

CREATE SCHEMA IF NOT EXISTS staging;   -- copia 1:1 dei file, tutte colonne text, più file e riga di origine
CREATE SCHEMA IF NOT EXISTS core;      -- modello pulito a stella: tipi, chiavi, fuso orario risolto
CREATE SCHEMA IF NOT EXISTS mart;      -- solo viste: un KPI = una vista, letta da API e Power BI
CREATE SCHEMA IF NOT EXISTS qualita;   -- righe scartate o sospette con il codice anomalia (A01-A21)

COMMENT ON SCHEMA staging IS 'Dati grezzi dei file sorgente, scritti solo dal caricamento';
COMMENT ON SCHEMA core    IS 'Modello dati condiviso BID/BAD';
COMMENT ON SCHEMA mart    IS 'Viste KPI: unica definizione di ogni indicatore';
COMMENT ON SCHEMA qualita IS 'Anomalie trovate e gestite, con codice e regola applicata';
