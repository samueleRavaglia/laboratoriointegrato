-- V10: account degli espositori per il portale (POR-06).
--
-- Ogni contratto arrivato dall'API crea l'account del suo espositore (COM-06, stessa transazione).
-- L'account nasce senza password: esiste, ma nessuno puo' entrare finche' lo staff non imposta la password
-- con scripts/imposta-password-espositore.sh. Come l'espositore la riceve nella fiera vera e' la decisione
-- aperta D-API-9 (api/openapi.yaml).
--
-- Le password non sono mai salvate in chiaro: solo hash BCrypt ($2a$...), lo stesso formato che l'API
-- verifica al login (Spring Security BCryptPasswordEncoder). L'hash lo calcola pgcrypto dentro il database,
-- cosi' la password non passa da file o da righe di comando.

CREATE EXTENSION IF NOT EXISTS pgcrypto WITH SCHEMA public;

CREATE TABLE core.account_espositore (
    username       text        PRIMARY KEY,   -- = codice espositore ("ESP042"): l'espositore lo trova nel contratto
    id_espositore  text        NOT NULL UNIQUE REFERENCES core.espositore,   -- un account per espositore
    password_hash  text,                      -- NULL = password non ancora impostata: login impossibile
    attivo         boolean     NOT NULL DEFAULT true,   -- false = accesso sospeso senza cancellare l'account
    origine        text        NOT NULL CHECK (origine IN ('contratto', 'prova')),
    creato_il      timestamptz NOT NULL DEFAULT now(),
    password_il    timestamptz,               -- quando la password e' stata impostata l'ultima volta
    CHECK (username = id_espositore),
    CHECK (password_hash IS NULL OR password_hash LIKE '$2a$%')
);
COMMENT ON TABLE core.account_espositore IS
    'Accesso al portale espositori (POR-06). Credenziali: mai in mart, mai in chiaro';
COMMENT ON COLUMN core.account_espositore.password_hash IS 'Hash BCrypt (pgcrypto, gen_salt bf); NULL = da attivare';

-- Imposta o cambia la password di un account. La usa solo lo staff (scripts/imposta-password-espositore.sh):
-- l'API non puo' eseguirla (EXECUTE tolto a PUBLIC qui sotto).
CREATE FUNCTION core.imposta_password_espositore(p_codice text, p_password text) RETURNS void
LANGUAGE plpgsql AS $$
BEGIN
    IF p_password IS NULL OR length(p_password) < 10 THEN
        RAISE EXCEPTION 'La password deve avere almeno 10 caratteri';
    END IF;
    UPDATE core.account_espositore
    SET password_hash = public.crypt(p_password, public.gen_salt('bf', 10)),
        password_il = now()
    WHERE username = upper(p_codice);
    IF NOT FOUND THEN
        RAISE EXCEPTION 'Nessun account per l''espositore %', upper(p_codice);
    END IF;
END $$;

-- Account di prova per la demo: uno per ogni espositore con un contratto 2024 o 2025, tutti con la stessa
-- password (ARCADE_DEMO_PASSWORD, scripts/crea-account-prova.sh). Ripetibile: aggiorna la password solo
-- degli account di prova, non tocca quelli nati da un contratto. Restituisce quanti account ha creato o aggiornato.
CREATE FUNCTION core.crea_account_prova(p_password text) RETURNS integer
LANGUAGE plpgsql AS $$
DECLARE
    n integer;
BEGIN
    IF p_password IS NULL OR length(p_password) < 10 THEN
        RAISE EXCEPTION 'La password deve avere almeno 10 caratteri';
    END IF;
    INSERT INTO core.account_espositore (username, id_espositore, password_hash, origine, password_il)
    SELECT e.id, e.id, public.crypt(p_password, public.gen_salt('bf', 10)), 'prova', now()
    FROM (SELECT DISTINCT id_espositore AS id FROM core.contratto WHERE edizione IN (2024, 2025)) e
    ON CONFLICT (id_espositore) DO UPDATE
        SET password_hash = EXCLUDED.password_hash, password_il = EXCLUDED.password_il
        WHERE core.account_espositore.origine = 'prova';
    GET DIAGNOSTICS n = ROW_COUNT;
    RETURN n;
END $$;

REVOKE EXECUTE ON FUNCTION core.imposta_password_espositore(text, text) FROM PUBLIC;
REVOKE EXECUTE ON FUNCTION core.crea_account_prova(text) FROM PUBLIC;
