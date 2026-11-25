-- t012: le viste di supporto del cruscotto (F-18) esistono e rispondono come le tabelle core da cui leggono.
DO $$
BEGIN
    IF (SELECT count(*) FROM mart.padiglione) <> 3 THEN
        RAISE EXCEPTION 'mart.padiglione: attesi 3 padiglioni';
    END IF;
    IF (SELECT count(*) FROM mart.giorno_fiera) <> 9 THEN
        RAISE EXCEPTION 'mart.giorno_fiera: attesi 9 giorni di fiera (3 edizioni)';
    END IF;
    IF (SELECT data FROM mart.giorno_fiera WHERE edizione = 2025 AND giorno_fiera = 2) <> '2025-12-20' THEN
        RAISE EXCEPTION 'mart.giorno_fiera: il giorno 2 del 2025 deve essere il 20/12';
    END IF;
    IF to_regclass('mart.ultimo_passaggio_varco') IS NULL THEN
        RAISE EXCEPTION 'mart.ultimo_passaggio_varco mancante';
    END IF;
END $$;
