-- t014: controllo bloccante della riconciliazione (F-15, qualita.verifica_riconciliazione).
-- Il database dei test non ha i dati dei file: e' il caso di un caricamento rotto, in cui le viste mart non hanno
-- i numeri del brief. Il controllo deve fermarsi e dire quali numeri mancano. Il caso giusto (tutti i numeri
-- tornano) lo prova ogni caricamento vero con scripts/carica-dati.sh.

-- 1. I numeri del brief sono scritti una volta sola, per edizione
DO $$
BEGIN
    IF (SELECT valore FROM qualita.valore_atteso WHERE indicatore = 'presenze' AND edizione = 2024) <> 45660
       OR (SELECT valore FROM qualita.valore_atteso WHERE indicatore = 'presenze' AND edizione = 2025) <> 54599
       OR (SELECT valore FROM qualita.valore_atteso WHERE indicatore = 'espositori' AND edizione = 2025) <> 110
       OR (SELECT valore FROM qualita.valore_atteso WHERE indicatore = 'ricavo_eur' AND edizione = 2024) <> 706310.35 THEN
        RAISE EXCEPTION 'qualita.valore_atteso non ha i numeri del brief';
    END IF;
    IF EXISTS (SELECT 1 FROM qualita.valore_atteso GROUP BY area, indicatore, edizione HAVING count(*) > 1) THEN
        RAISE EXCEPTION 'un valore atteso e'' scritto due volte';
    END IF;
END $$;

-- 2. Senza dati nelle viste mart, ogni numero atteso risulta DIVERSO, non "ok" per mancanza di confronto
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM qualita.riconciliazione WHERE esito = 'ok' AND reale IS NULL) THEN
        RAISE EXCEPTION 'un numero senza dati risulta ok';
    END IF;
    IF (SELECT count(*) FROM qualita.riconciliazione WHERE edizione = 2025)
       <> (SELECT count(*) FROM qualita.valore_atteso WHERE edizione = 2025) THEN
        RAISE EXCEPTION 'la riconciliazione non riporta tutti i numeri attesi del 2025';
    END IF;
END $$;

-- 3. Il controllo si ferma, e il messaggio dice quale numero non torna e cosa fare
DO $$
BEGIN
    BEGIN
        PERFORM qualita.verifica_riconciliazione(ARRAY[2025]::smallint[]);
        RAISE EXCEPTION 'il controllo e'' passato senza i dati del 2025';
    EXCEPTION WHEN raise_exception THEN
        IF SQLERRM NOT LIKE 'Riconciliazione fallita (F-15)%'
           OR SQLERRM NOT LIKE '%pubblico presenze 2025: atteso 54599, trovato 0%'           -- edizione senza ingressi
           OR SQLERRM NOT LIKE '%stand visite 2025: atteso 35301, trovato nessun dato%'      -- vista senza righe
           OR SQLERRM LIKE '%2024%' THEN
            RAISE EXCEPTION 'messaggio del controllo inatteso: %', SQLERRM;
        END IF;
    END;
END $$;

-- 4. Un caricamento che tocca solo il 2026 non ha numeri attesi: il controllo passa e lo dice (0 controllati)
DO $$
BEGIN
    IF qualita.verifica_riconciliazione(ARRAY[2026]::smallint[]) <> 0 THEN
        RAISE EXCEPTION 'il 2026 non ha numeri attesi: attesi 0 controlli';
    END IF;
END $$;

-- 5. Dentro una transazione, l'errore del controllo annulla anche le scritture fatte prima (come il caricamento)
DO $$
BEGIN
    BEGIN
        INSERT INTO core.parametro (chiave, valore, unita, descrizione) VALUES ('t014_scritto_prima', 1, 'n', 't014');
        PERFORM qualita.verifica_riconciliazione(ARRAY[2024, 2025]::smallint[]);
    EXCEPTION WHEN raise_exception THEN
        NULL;
    END;
    IF EXISTS (SELECT 1 FROM core.parametro WHERE chiave = 't014_scritto_prima') THEN
        RAISE EXCEPTION 'la scrittura fatta prima del controllo fallito e'' rimasta';
    END IF;
END $$;
