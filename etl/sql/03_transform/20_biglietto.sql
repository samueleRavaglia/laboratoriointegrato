-- Biglietteria -> core.biglietto. Si ricaricano da zero i biglietti dei file di questo caricamento (carica, F-17):
-- quelli delle altre edizioni restano. I biglietti senza tipo (A08) restano fuori.

DELETE FROM core.biglietto WHERE sorgente IN (SELECT sorgente FROM carica);

INSERT INTO core.biglietto (id, id_ordine, edizione, acquistato_il, canale, tipo_biglietto, giorno_valido, prezzo_eur,
                            persone, fascia_eta, provincia, codice_sconto, sorgente, riga_sorgente)
SELECT id_biglietto, id_ordine, edizione, acquistato_il, canale, tipo_biglietto, giorno_valido, prezzo_eur,
       persone, coalesce(fascia_eta, 'ND'), coalesce(provincia, 'ND'), codice_sconto, sorgente, riga
FROM n_biglietto
WHERE tipo_biglietto IS NOT NULL;

UPDATE qualita.caricamento c
SET righe_accettate = (SELECT count(*) FROM core.biglietto b WHERE b.sorgente = c.sorgente),
    righe_scartate  = (SELECT count(*) FROM n_biglietto n WHERE n.sorgente = c.sorgente AND n.tipo_biglietto IS NULL)
WHERE c.eseguito_il = now() AND c.sorgente IN (SELECT sorgente FROM carica WHERE sorgente LIKE 'biglietteria_%');
