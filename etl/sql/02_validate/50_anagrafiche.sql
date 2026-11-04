-- Commerciale, anagrafiche: regole sui listini (A03) e sulla planimetria.

-- A03 il listino storico non esiste: ricostruito per ogni edizione (una riga per edizione, non per voce)
INSERT INTO qualita.anomalia (codice, sorgente, chiave, descrizione, azione)
SELECT 'A03', 'ARCADE_Commerciale.xlsx', edizione::text,
       format('Listino %s non presente nel file: %s voci ricostruite dalle righe dei contratti', edizione, count(*)),
       'corretta'
FROM n_listino WHERE edizione < 2026
GROUP BY edizione;

-- A03 la stessa voce ha piu' prezzi nella stessa edizione: il listino ricostruito non e' affidabile per quella voce
INSERT INTO qualita.anomalia (codice, sorgente, chiave, descrizione, azione)
SELECT 'A03', 'ARCADE_Commerciale.xlsx', codice,
       format('Voce %s %s: %s prezzi diversi nei contratti, nel listino ricostruito il minimo', codice, edizione, prezzi_trovati),
       'segnalata'
FROM n_listino WHERE prezzi_trovati > 1;

-- Stand con padiglione o posizione che core non conosce: non si puo' vendere ne' calcolare la saturazione
INSERT INTO qualita.anomalia (codice, sorgente, riga_sorgente, chiave, descrizione, azione)
SELECT 'A22', 'ARCADE_Commerciale.xlsx', s.riga, s.codice,
       format('Stand con padiglione "%s" o posizione "%s" non validi', s.padiglione, s.posizione), 'scartata'
FROM n_stand s
WHERE NOT EXISTS (SELECT 1 FROM core.padiglione p WHERE p.codice = s.padiglione)
   OR s.posizione NOT IN ('linea', 'angolo', 'penisola', 'isola');
