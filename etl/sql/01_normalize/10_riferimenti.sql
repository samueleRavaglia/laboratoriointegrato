-- Riferimenti: province e tipi biglietto da data/reference (versionati) alle dimensioni core.
-- Si aggiorna senza cancellare: una grafia o un tipo nuovo si aggiunge al CSV e al prossimo caricamento entra qui.

INSERT INTO core.provincia (sigla, nome)
SELECT DISTINCT sigla, nome FROM staging.ref_province
ON CONFLICT (sigla) DO UPDATE SET nome = EXCLUDED.nome;

INSERT INTO core.provincia_variante (valore_sorgente, sigla)
SELECT valore_sorgente, sigla FROM staging.ref_province
ON CONFLICT (valore_sorgente) DO UPDATE SET sigla = EXCLUDED.sigla;

INSERT INTO core.tipo_biglietto (codice)
SELECT DISTINCT codice FROM staging.ref_tipi_biglietto
ON CONFLICT DO NOTHING;

INSERT INTO core.tipo_biglietto_nome (edizione, nome_sorgente, codice)
SELECT edizione::smallint, nome_sorgente, codice FROM staging.ref_tipi_biglietto
ON CONFLICT (edizione, nome_sorgente) DO UPDATE SET codice = EXCLUDED.codice;
