-- V13: la singola scansione allo stand (POR-03, POST /api/stand/{codice}/scansioni).
-- Fino al 2025 le visite arrivavano dai file gia' sommate per ora (core.visita_stand_oraria). Dal 2026 l'app di
-- scansione del BAD (POR-05) manda una scansione alla volta, in tempo reale: ogni scansione resta qui, e la stessa
-- funzione aggiunge 1 alla somma per ora. Cosi' viste mart, portale espositori e cruscotto non cambiano.
--
-- Tutele (contratto API, D-API-2; A18, A21):
--   - la scansione non contiene mai l'email: l'email sta solo in core.persona_contatto, ad accesso ristretto;
--   - l'email si salva solo per un adulto con consenso esplicito: per un minore mai, anche con il consenso;
--   - senza email salvata non c'e' contatto: la scansione conta solo come visita (visite, non visitatori: A17).

CREATE TABLE core.scansione_stand (
    id                   uuid        PRIMARY KEY,   -- generato dall'app: chiave di idempotenza
    edizione             smallint    NOT NULL REFERENCES core.edizione,
    codice_stand         text        NOT NULL REFERENCES core.stand,
    id_espositore        text        NOT NULL REFERENCES core.espositore,
    scansionata_il       timestamptz NOT NULL,
    codice_biglietto     text,                      -- contenuto del QR: da confermare con l'app (D-API-2)
    fascia_eta           text        NOT NULL REFERENCES core.fascia_eta,
    provincia            text        NOT NULL REFERENCES core.provincia,   -- 'ND' se l'app non la manda (A05)
    consenso_marketing   boolean     NOT NULL,
    interesse            text,
    minore               boolean     NOT NULL,
    contatto_registrato  boolean     NOT NULL,
    ricevuta_il          timestamptz NOT NULL DEFAULT now()
);
COMMENT ON TABLE core.scansione_stand IS
    'Una riga per scansione dell''app allo stand (POR-03, dal 2026). Nessuna email: sta in core.persona_contatto';
COMMENT ON COLUMN core.scansione_stand.contatto_registrato IS
    'true solo per un adulto con consenso ed email: allora c''e'' anche la riga di core.contatto_stand con lo stesso id';
CREATE INDEX scansione_stand_stand_idx ON core.scansione_stand (codice_stand, scansionata_il);

CREATE FUNCTION core.registra_scansione(
    p_id                uuid,
    p_edizione          smallint,
    p_codice_stand      text,
    p_scansionata_il    timestamptz,
    p_codice_biglietto  text,
    p_fascia_eta        text,
    p_provincia         text,
    p_consenso          boolean,
    p_email             text,
    p_interesse         text
) RETURNS TABLE (nuova boolean, codice_stand text, minore boolean, contatto_registrato boolean)
LANGUAGE plpgsql AS $$
#variable_conflict use_column
DECLARE
    v_espositore  text;
    v_minore      boolean;
    v_email       text := nullif(lower(btrim(p_email)), '');
    v_contatto    boolean;
    v_persona     bigint;
    v_inserite    integer;
BEGIN
    -- Stessa scansione gia' ricevuta (l'app la rimanda dopo un'assenza di rete): si risponde con quella salvata
    -- e non si conta di nuovo.
    RETURN QUERY SELECT false, s.codice_stand, s.minore, s.contatto_registrato
                 FROM core.scansione_stand s WHERE s.id = p_id;
    IF FOUND THEN
        RETURN;
    END IF;

    SELECT c.id_espositore INTO v_espositore
    FROM core.contratto c WHERE c.edizione = p_edizione AND c.codice_stand = p_codice_stand;
    IF v_espositore IS NULL THEN
        RAISE EXCEPTION 'Lo stand % non ha un espositore nel %', p_codice_stand, p_edizione;
    END IF;
    SELECT f.minore INTO v_minore FROM core.fascia_eta f WHERE f.codice = p_fascia_eta;
    v_contatto := p_consenso AND NOT coalesce(v_minore, true) AND v_email IS NOT NULL;

    -- Due invii identici nello stesso momento: uno solo inserisce, l'altro aspetta e poi risponde con la riga salvata.
    INSERT INTO core.scansione_stand (id, edizione, codice_stand, id_espositore, scansionata_il, codice_biglietto,
                                      fascia_eta, provincia, consenso_marketing, interesse, minore, contatto_registrato)
    VALUES (p_id, p_edizione, p_codice_stand, v_espositore, p_scansionata_il, p_codice_biglietto,
            p_fascia_eta, coalesce(p_provincia, 'ND'), p_consenso, p_interesse, v_minore, v_contatto)
    ON CONFLICT (id) DO NOTHING;
    GET DIAGNOSTICS v_inserite = ROW_COUNT;
    IF v_inserite = 0 THEN
        RETURN QUERY SELECT false, s.codice_stand, s.minore, s.contatto_registrato
                     FROM core.scansione_stand s WHERE s.id = p_id;
        RETURN;
    END IF;

    -- Una visita in piu' nell'ora della scansione (ora di Milano), nella stessa tabella delle visite dai file.
    INSERT INTO core.visita_stand_oraria AS v (codice_stand, edizione, ora_inizio, scansioni, sorgente)
    VALUES (p_codice_stand, p_edizione, date_trunc('hour', p_scansionata_il, 'Europe/Rome'), 1, 'app_scanner')
    ON CONFLICT (codice_stand, ora_inizio) DO UPDATE SET scansioni = v.scansioni + 1;

    IF v_contatto THEN
        INSERT INTO core.persona_contatto (email) VALUES (v_email) ON CONFLICT (email) DO NOTHING;
        SELECT p.id INTO v_persona FROM core.persona_contatto p WHERE p.email = v_email;
        INSERT INTO core.contatto_stand (id, codice_stand, edizione, id_espositore, id_persona, raccolto_il, fascia_eta,
                                         provincia, consenso_marketing, interesse, sorgente)
        VALUES (p_id::text, p_codice_stand, p_edizione, v_espositore, v_persona, p_scansionata_il, p_fascia_eta,
                coalesce(p_provincia, 'ND'), true, p_interesse, 'app_scanner');
    END IF;

    RETURN QUERY SELECT true, p_codice_stand, v_minore, v_contatto;
END $$;

COMMENT ON FUNCTION core.registra_scansione IS
    'Registra una scansione dell''app allo stand (POR-03): visita per ora, contatto solo per adulti con consenso. Idempotente sull''id';
