-- t009: account espositori (POR-06, V10). Dati sintetici, il test non lascia dati.
DO $$
DECLARE
    h text;
    n integer;
BEGIN
    INSERT INTO core.espositore (id, ragione_sociale) VALUES ('ESP901', 'Test Uno S.r.l.'), ('ESP902', 'Test Due S.r.l.');
    INSERT INTO core.stand (codice, padiglione, mq, posizione, attivo_dal) VALUES ('P3-Z01', 'P3', 16, 'linea', 2024);
    INSERT INTO core.contratto (id, edizione, id_espositore, codice_stand, data_firma, imponibile_listino_eur,
                                sconto_pct, imponibile_eur, rinnovo, origine)
    VALUES ('C2025-9901', 2025, 'ESP901', 'P3-Z01', '2025-10-01', 1000, 0, 1000, false, 'storico');

    -- 1. Un account nasce senza password e il nome e' il codice espositore
    INSERT INTO core.account_espositore (username, id_espositore, origine) VALUES ('ESP902', 'ESP902', 'contratto');
    IF (SELECT password_hash FROM core.account_espositore WHERE username = 'ESP902') IS NOT NULL THEN
        RAISE EXCEPTION 'un account nuovo non deve avere password';
    END IF;
    BEGIN
        INSERT INTO core.account_espositore (username, id_espositore, origine) VALUES ('altro', 'ESP901', 'contratto');
        RAISE EXCEPTION 'username diverso dal codice espositore accettato';
    EXCEPTION WHEN check_violation THEN NULL;
    END;

    -- 2. La password si salva solo come hash BCrypt, verificabile con crypt()
    PERFORM core.imposta_password_espositore('esp902', 'password-del-test-t009');
    h := (SELECT password_hash FROM core.account_espositore WHERE username = 'ESP902');
    IF h NOT LIKE '$2a$10$%' OR h <> public.crypt('password-del-test-t009', h) THEN
        RAISE EXCEPTION 'hash BCrypt non valido: %', left(h, 7);
    END IF;
    BEGIN
        PERFORM core.imposta_password_espositore('ESP902', 'corta');
        RAISE EXCEPTION 'password corta accettata';
    EXCEPTION WHEN raise_exception THEN
        IF SQLERRM NOT LIKE 'La password deve avere%' THEN RAISE; END IF;
    END;
    BEGIN
        PERFORM core.imposta_password_espositore('ESP999', 'password-del-test-t009');
        RAISE EXCEPTION 'password impostata su un account inesistente';
    EXCEPTION WHEN raise_exception THEN
        IF SQLERRM NOT LIKE 'Nessun account%' THEN RAISE; END IF;
    END;

    -- 3. Account di prova per gli espositori 2024-2025: ESP901 ha un contratto 2025; ripetibile;
    --    non tocca la password di un account nato da un contratto
    n := core.crea_account_prova('password-di-prova-t009');
    IF NOT EXISTS (SELECT 1 FROM core.account_espositore WHERE username = 'ESP901' AND origine = 'prova') THEN
        RAISE EXCEPTION 'account di prova per ESP901 non creato';
    END IF;
    PERFORM core.crea_account_prova('password-di-prova-t009');
    IF (SELECT count(*) FROM core.account_espositore WHERE id_espositore = 'ESP901') <> 1 THEN
        RAISE EXCEPTION 'crea_account_prova ripetuta ha duplicato l''account';
    END IF;
    IF h <> (SELECT password_hash FROM core.account_espositore WHERE username = 'ESP902') THEN
        RAISE EXCEPTION 'crea_account_prova ha cambiato la password di un account nato da un contratto';
    END IF;

    -- pulizia
    DELETE FROM core.account_espositore WHERE username = 'ESP902' OR origine = 'prova';
    DELETE FROM core.contratto WHERE id = 'C2025-9901';
    DELETE FROM core.stand WHERE codice = 'P3-Z01';
    DELETE FROM core.espositore WHERE id IN ('ESP901', 'ESP902');
END $$;
