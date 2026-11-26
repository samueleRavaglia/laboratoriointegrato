-- t006: minimo privilegio e nessun dato personale nelle viste mart (F-20, DIR-03).
DO $$
DECLARE
    elenco text;
BEGIN
    -- 1. Nessuna colonna di mart ha un nome da dato personale (email, referente, persona, telefono, codice fiscale)
    --    ne' da credenziale (password, POR-06)
    SELECT string_agg(table_name || '.' || column_name, ', ') INTO elenco
    FROM information_schema.columns
    WHERE table_schema = 'mart'
      AND column_name ~* '(email|referente|persona|telefono|codice_fiscale|cognome|password)';
    IF elenco IS NOT NULL THEN
        RAISE EXCEPTION 'Colonne con dati personali nelle viste mart: %', elenco;
    END IF;

    -- 2. Il ruolo di lettura legge tutte le viste mart
    SELECT string_agg(c.relname, ', ') INTO elenco
    FROM pg_class c JOIN pg_namespace n ON n.oid = c.relnamespace
    WHERE n.nspname = 'mart' AND c.relkind IN ('r', 'v', 'm')
      AND NOT has_table_privilege('arcade_mart_lettura', c.oid, 'SELECT');
    IF elenco IS NOT NULL THEN
        RAISE EXCEPTION 'arcade_mart_lettura non puo'' leggere: %', elenco;
    END IF;

    -- 3. ... e non entra negli strati interni, ne' scrive in mart
    SELECT string_agg(s, ', ') INTO elenco
    FROM unnest(ARRAY['staging', 'core', 'qualita']) AS s
    WHERE has_schema_privilege('arcade_mart_lettura', s, 'USAGE');
    IF elenco IS NOT NULL THEN
        RAISE EXCEPTION 'arcade_mart_lettura ha accesso agli schemi: %', elenco;
    END IF;
    IF has_schema_privilege('arcade_mart_lettura', 'mart', 'CREATE') THEN
        RAISE EXCEPTION 'arcade_mart_lettura puo'' creare oggetti in mart';
    END IF;

    -- 4. Una vista creata dopo i permessi (Flyway rilancia solo il file della vista cambiata) e' gia' leggibile
    CREATE VIEW mart.t006_nuova AS SELECT 1 AS x;
    IF NOT has_table_privilege('arcade_mart_lettura', 'mart.t006_nuova', 'SELECT') THEN
        RAISE EXCEPTION 'Una nuova vista mart non eredita il SELECT per arcade_mart_lettura (privilegi di default)';
    END IF;
    DROP VIEW mart.t006_nuova;
END $$;

-- 5. Prova vera con il ruolo: legge una vista mart, viene respinto su core.espositore (referente ed email)
SET ROLE arcade_mart_lettura;
SELECT count(*) FROM mart.presenze_edizione;
DO $$
BEGIN
    PERFORM 1 FROM core.espositore LIMIT 1;
    RAISE EXCEPTION 'arcade_mart_lettura ha letto core.espositore: non deve';
EXCEPTION WHEN insufficient_privilege THEN
    NULL;   -- atteso
END $$;
RESET ROLE;

-- 6. Ruolo di scrittura dell'API (COM-06, R__91_api.sql): inserisce contratti, non li modifica ne' cancella,
--    non legge referente ed email del referente, non entra in staging e qualita.
DO $$
DECLARE
    elenco text;
BEGIN
    IF NOT has_table_privilege('arcade_api_scrittura', 'core.contratto', 'INSERT')
       OR NOT has_table_privilege('arcade_api_scrittura', 'core.riga_contratto', 'INSERT') THEN
        RAISE EXCEPTION 'arcade_api_scrittura non puo'' inserire contratti e righe';
    END IF;
    SELECT string_agg(t || ' ' || p, ', ') INTO elenco
    FROM unnest(ARRAY['core.contratto', 'core.riga_contratto', 'core.espositore', 'core.stand']) AS t,
         unnest(ARRAY['UPDATE', 'DELETE', 'TRUNCATE']) AS p
    WHERE has_table_privilege('arcade_api_scrittura', t, p);
    IF elenco IS NOT NULL THEN
        RAISE EXCEPTION 'arcade_api_scrittura ha permessi che non deve avere: %', elenco;
    END IF;
    IF has_column_privilege('arcade_api_scrittura', 'core.espositore', 'referente', 'SELECT')
       OR has_column_privilege('arcade_api_scrittura', 'core.espositore', 'email_referente', 'SELECT') THEN
        RAISE EXCEPTION 'arcade_api_scrittura legge i dati personali del referente';
    END IF;
    SELECT string_agg(s, ', ') INTO elenco
    FROM unnest(ARRAY['staging', 'qualita']) AS s
    WHERE has_schema_privilege('arcade_api_scrittura', s, 'USAGE');
    IF elenco IS NOT NULL THEN
        RAISE EXCEPTION 'arcade_api_scrittura ha accesso agli schemi: %', elenco;
    END IF;
END $$;

-- 7. Letture ai varchi dall'API (STF-05): la funzione la esegue solo l'API, gira con i diritti del proprietario,
--    e l'API continua a non poter scrivere direttamente in core.ingresso ne' leggere core.biglietto.
DO $$
DECLARE
    f constant text := 'core.registra_lettura(smallint, text, text, timestamptz, boolean, text, integer)';
BEGIN
    IF NOT has_function_privilege('arcade_api_scrittura', f, 'EXECUTE') THEN
        RAISE EXCEPTION 'arcade_api_scrittura non puo'' eseguire core.registra_lettura';
    END IF;
    IF has_function_privilege('arcade_mart_lettura', f, 'EXECUTE') THEN
        RAISE EXCEPTION 'core.registra_lettura e'' eseguibile da chi non deve (PUBLIC o arcade_mart_lettura)';
    END IF;
    IF NOT (SELECT prosecdef FROM pg_proc WHERE oid = f::regprocedure) THEN
        RAISE EXCEPTION 'core.registra_lettura deve essere SECURITY DEFINER';
    END IF;
    IF has_table_privilege('arcade_api_scrittura', 'core.ingresso', 'INSERT')
       OR has_table_privilege('arcade_api_scrittura', 'core.biglietto', 'SELECT') THEN
        RAISE EXCEPTION 'arcade_api_scrittura scrive in core.ingresso o legge core.biglietto senza passare dalla funzione';
    END IF;
END $$;

-- 8. Account espositori (POR-06): l'API li crea e li legge, ma non cambia password ne' cancella account,
--    e non puo' eseguire le funzioni dello staff che impostano le password.
DO $$
BEGIN
    IF NOT has_table_privilege('arcade_api_scrittura', 'core.account_espositore', 'SELECT')
       OR NOT has_column_privilege('arcade_api_scrittura', 'core.account_espositore', 'username', 'INSERT') THEN
        RAISE EXCEPTION 'arcade_api_scrittura non puo'' creare o leggere gli account espositori';
    END IF;
    IF has_table_privilege('arcade_api_scrittura', 'core.account_espositore', 'UPDATE')
       OR has_table_privilege('arcade_api_scrittura', 'core.account_espositore', 'DELETE')
       OR has_column_privilege('arcade_api_scrittura', 'core.account_espositore', 'password_hash', 'INSERT') THEN
        RAISE EXCEPTION 'arcade_api_scrittura puo'' scrivere password o cancellare account';
    END IF;
    IF has_function_privilege('arcade_api_scrittura', 'core.imposta_password_espositore(text, text)', 'EXECUTE')
       OR has_function_privilege('arcade_api_scrittura', 'core.crea_account_prova(text)', 'EXECUTE') THEN
        RAISE EXCEPTION 'arcade_api_scrittura puo'' eseguire le funzioni dello staff sulle password';
    END IF;
END $$;

-- 9. Pagamenti (COM-12): l'API inserisce e aggiorna scadenza, data di pagamento e importo, ma non cambia
--    contratto o tipo di un pagamento e non lo cancella.
DO $$
BEGIN
    IF NOT has_table_privilege('arcade_api_scrittura', 'core.pagamento', 'INSERT')
       OR NOT has_column_privilege('arcade_api_scrittura', 'core.pagamento', 'pagato_il', 'UPDATE') THEN
        RAISE EXCEPTION 'arcade_api_scrittura non puo'' registrare o aggiornare i pagamenti';
    END IF;
    IF has_column_privilege('arcade_api_scrittura', 'core.pagamento', 'id_contratto', 'UPDATE')
       OR has_column_privilege('arcade_api_scrittura', 'core.pagamento', 'tipo', 'UPDATE')
       OR has_table_privilege('arcade_api_scrittura', 'core.pagamento', 'DELETE') THEN
        RAISE EXCEPTION 'arcade_api_scrittura puo'' spostare o cancellare pagamenti';
    END IF;
END $$;

-- 10. Ruolo del portale (POR-08): solo le funzioni portale.*, nessun accesso diretto agli schemi dei dati,
--     e le funzioni portale non sono eseguibili da chi non deve (PUBLIC, Power BI).
DO $$
DECLARE
    elenco text;
BEGIN
    SELECT string_agg(s, ', ') INTO elenco
    FROM unnest(ARRAY['staging', 'core', 'mart', 'qualita']) AS s
    WHERE has_schema_privilege('arcade_portale', s, 'USAGE');
    IF elenco IS NOT NULL THEN
        RAISE EXCEPTION 'arcade_portale ha accesso agli schemi: %', elenco;
    END IF;
    SELECT string_agg(p.oid::regprocedure::text, ', ') INTO elenco
    FROM pg_proc p JOIN pg_namespace n ON n.oid = p.pronamespace
    WHERE n.nspname = 'portale'
      AND (NOT has_function_privilege('arcade_portale', p.oid, 'EXECUTE')
           OR has_function_privilege('arcade_mart_lettura', p.oid, 'EXECUTE'));
    IF elenco IS NOT NULL THEN
        RAISE EXCEPTION 'permessi sbagliati sulle funzioni portale: %', elenco;
    END IF;
END $$;

-- 11. Export dei contatti (POR-09): le email escono solo da portale.esporta_contatti(); nessun ruolo dell'API
--     legge core.persona_contatto o scrive il registro delle esportazioni direttamente.
DO $$
DECLARE
    elenco text;
BEGIN
    SELECT string_agg(r || ' ' || t || ' ' || p, ', ') INTO elenco
    FROM unnest(ARRAY['arcade_api_scrittura', 'arcade_mart_lettura', 'arcade_portale']) AS r,
         unnest(ARRAY['core.persona_contatto', 'core.export_contatti']) AS t,
         unnest(ARRAY['SELECT', 'INSERT', 'UPDATE', 'DELETE']) AS p
    WHERE has_table_privilege(r, t, p);
    IF elenco IS NOT NULL THEN
        RAISE EXCEPTION 'permessi diretti su email o registro export: %', elenco;
    END IF;
END $$;
