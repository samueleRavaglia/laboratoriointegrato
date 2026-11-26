-- t011: export dei contatti (POR-09, portale.esporta_contatti). Dati sintetici, edizione 2026; il test non lascia dati.
-- Stand TE1 dell'espositore TEA (A): 3 adulti con consenso, 1 adulto senza consenso, 1 di 14-17 con consenso,
-- 1 Family con consenso, 1 adulto con consenso nel 2025. Stand TE2 di TEB (B): 2 adulti con consenso.
DO $$
BEGIN
    INSERT INTO core.provincia VALUES ('MI', 'Milano') ON CONFLICT DO NOTHING;
    INSERT INTO core.espositore (id, ragione_sociale) VALUES ('TEA', 'Export A'), ('TEB', 'Export B');
    INSERT INTO core.stand (codice, padiglione, mq, posizione, attivo_dal)
    VALUES ('TE1', 'P3', 16, 'linea', 2025), ('TE2', 'P3', 16, 'linea', 2025);
    INSERT INTO core.persona_contatto (email) SELECT 't011-' || n || '@esempio.invalid' FROM generate_series(1, 9) AS n;
    INSERT INTO core.contatto_stand (id, codice_stand, edizione, id_espositore, id_persona, raccolto_il, fascia_eta,
                                     provincia, consenso_marketing, interesse, sorgente)
    SELECT 'T011-' || n,
           CASE WHEN n >= 8 THEN 'TE2' ELSE 'TE1' END,
           CASE WHEN n = 7 THEN 2025 ELSE 2026 END,
           CASE WHEN n >= 8 THEN 'TEB' ELSE 'TEA' END,
           (SELECT id FROM core.persona_contatto WHERE email = 't011-' || n || '@esempio.invalid'),
           timestamptz '2026-12-19 10:00+01' + n * interval '1 minute',
           CASE n WHEN 5 THEN '14-17' WHEN 6 THEN 'famiglia' ELSE '25-34' END,
           'MI',
           n <> 4,
           'Giochi indie',
           't011'
    FROM generate_series(1, 9) AS n;
END $$;

-- 1. A esporta il 2026: solo i 3 adulti con consenso del suo stand, e l'esportazione e' registrata con 3 righe
DO $$
DECLARE
    n_righe  integer;
    estranei integer;
BEGIN
    PERFORM set_config('arcade.espositore', 'TEA', true);
    SELECT count(*), count(*) FILTER (WHERE codice_stand <> 'TE1' OR fascia_eta IN ('14-17', 'famiglia'))
    INTO n_righe, estranei FROM portale.esporta_contatti(2026::smallint);
    IF n_righe <> 3 OR estranei <> 0 THEN
        RAISE EXCEPTION 'export di TEA: attese 3 righe solo adulti con consenso, ottenute % (% non ammesse)', n_righe, estranei;
    END IF;
    IF (SELECT righe FROM core.export_contatti WHERE id_espositore = 'TEA' ORDER BY id DESC LIMIT 1) IS DISTINCT FROM 3 THEN
        RAISE EXCEPTION 'esportazione di TEA non registrata con 3 righe';
    END IF;
    -- stessa regola della vista del portale: le righe esportate sono le "esportabili" di mart.contatti_stand
    IF (SELECT contatti_esportabili FROM mart.contatti_stand WHERE codice_stand = 'TE1' AND edizione = 2026) <> 3 THEN
        RAISE EXCEPTION 'mart.contatti_stand e portale.esporta_contatti non contano allo stesso modo';
    END IF;
END $$;

-- 2. A non riceve mai i contatti di B; B riceve solo i suoi 2; senza espositore in sessione nulla e nessuna registrazione
DO $$
DECLARE
    prima bigint;
BEGIN
    PERFORM set_config('arcade.espositore', 'TEA', true);
    IF EXISTS (SELECT 1 FROM portale.esporta_contatti(2026::smallint) WHERE email IN ('t011-8@esempio.invalid', 't011-9@esempio.invalid')) THEN
        RAISE EXCEPTION 'TEA ha esportato i contatti di TEB';
    END IF;
    PERFORM set_config('arcade.espositore', 'TEB', true);
    IF (SELECT count(*) FROM portale.esporta_contatti(2026::smallint)) <> 2 THEN
        RAISE EXCEPTION 'TEB doveva esportare i suoi 2 contatti';
    END IF;
    prima := (SELECT count(*) FROM core.export_contatti);
    PERFORM set_config('arcade.espositore', '', true);
    IF EXISTS (SELECT 1 FROM portale.esporta_contatti(2026::smallint)) OR (SELECT count(*) FROM core.export_contatti) <> prima THEN
        RAISE EXCEPTION 'senza espositore in sessione l''export restituisce righe o registra';
    END IF;
END $$;

-- 3. Con il ruolo del portale l'export funziona, ma le email non si leggono direttamente
SET ROLE arcade_portale;
DO $$
BEGIN
    PERFORM set_config('arcade.espositore', 'TEA', true);
    IF (SELECT count(*) FROM portale.esporta_contatti(2025::smallint)) <> 1 THEN
        RAISE EXCEPTION 'arcade_portale: export 2025 di TEA, attesa 1 riga';
    END IF;
    BEGIN
        PERFORM 1 FROM core.persona_contatto LIMIT 1;
        RAISE EXCEPTION 'arcade_portale ha letto core.persona_contatto';
    EXCEPTION WHEN insufficient_privilege THEN NULL;
    END;
END $$;
RESET ROLE;

-- pulizia
DO $$
BEGIN
    DELETE FROM core.export_contatti WHERE id_espositore IN ('TEA', 'TEB');
    DELETE FROM core.contatto_stand WHERE sorgente = 't011';
    DELETE FROM core.persona_contatto WHERE email LIKE 't011-%@esempio.invalid';
    DELETE FROM core.stand WHERE codice IN ('TE1', 'TE2');
    DELETE FROM core.espositore WHERE id IN ('TEA', 'TEB');
END $$;
