-- Controllo bloccante (F-15): ultimo passo del caricamento, nella stessa transazione. Se un numero del brief non
-- torna, qualita.verifica_riconciliazione() da' errore, psql si ferma (ON_ERROR_STOP) e tutto il caricamento viene
-- annullato: il database resta com'era prima. I valori attesi sono in db/views/R__40_riconciliazione.sql.
--
-- Si controllano le edizioni toccate da questo caricamento: quelle dei file CSV caricati e, se c'e' l'Excel del
-- commerciale (contratti e anagrafiche 2024 e 2025), anche il 2024 e il 2025. Il 2026 non ha numeri attesi:
-- "carica-dati.sh 2026" non controlla niente, perche' non tocca i dati 2024 e 2025.
\echo
\echo 'Controllo bloccante: i numeri del brief devono tornare tutti (F-15)'
SELECT qualita.verifica_riconciliazione(ARRAY(
           SELECT edizione FROM carica WHERE edizione IS NOT NULL
           UNION
           SELECT e FROM unnest(ARRAY[2024, 2025]::smallint[]) AS e
           WHERE EXISTS (SELECT 1 FROM carica WHERE sorgente = 'ARCADE_Commerciale.xlsx')
       )::smallint[]) AS numeri_controllati_tutti_ok;
