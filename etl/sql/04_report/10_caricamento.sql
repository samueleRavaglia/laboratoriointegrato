-- Esito del caricamento appena eseguito: righe lette, accettate, scartate per file.
-- Accettate e scartate restano vuote finche' la trasformazione di quel file non esiste.
\echo
\echo 'Righe per file'
SELECT sorgente, righe_lette AS lette, righe_accettate AS accettate, righe_scartate AS scartate
FROM qualita.caricamento
WHERE eseguito_il = now()   -- now() e' l'inizio della transazione: solo le righe di questo caricamento
ORDER BY sorgente;
