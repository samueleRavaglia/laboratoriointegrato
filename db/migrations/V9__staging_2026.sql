-- V9: staging dei file dell'edizione 2026 (F-17, caricamento incrementale).
-- Stessi formati del 2025: stesso fornitore di biglietteria e fornitore B dei tornelli (ISO 8601 in UTC).
-- Se il 2026 arriva in un altro formato serve una nuova migrazione: lo staging copia il file 1:1.
-- Nel 2026 i dati degli stand e i contratti non arrivano da file ma dall'API (scanner, Power Apps).

CREATE TABLE staging.biglietteria_2026 (LIKE staging.biglietteria_2025 INCLUDING ALL);
CREATE TABLE staging.tornelli_2026     (LIKE staging.tornelli_2025     INCLUDING ALL);

COMMENT ON TABLE staging.biglietteria_2026 IS 'biglietteria_2026.csv come arriva, formato del 2025';
COMMENT ON TABLE staging.tornelli_2026     IS 'tornelli_2026.csv come arriva, formato del fornitore B (2025): orari in UTC';
