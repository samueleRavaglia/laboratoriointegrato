-- t002: le tabelle di staging e del modello a stella (D5) esistono e le dimensioni fisse sono popolate.
DO $$
DECLARE
    mancanti text;
BEGIN
    SELECT string_agg(t, ', ') INTO mancanti
    FROM unnest(ARRAY[
        'staging.biglietteria_2024', 'staging.biglietteria_2025', 'staging.tornelli_2024', 'staging.tornelli_2025',
        'staging.visite_stand_2025', 'staging.contatti_stand_2025', 'staging.commerciale_espositori',
        'staging.commerciale_planimetria', 'staging.commerciale_listino_2026', 'staging.commerciale_contratti',
        'staging.commerciale_righe_contratto', 'staging.ref_province', 'staging.ref_tipi_biglietto',
        'staging.ref_abbinamento_2024',
        'core.edizione', 'core.data', 'core.padiglione', 'core.varco', 'core.fascia_eta', 'core.provincia',
        'core.provincia_variante', 'core.tipo_biglietto', 'core.tipo_biglietto_nome', 'core.stand', 'core.espositore',
        'core.biglietto', 'core.ingresso', 'core.visita_stand_oraria', 'core.persona_contatto', 'core.contatto_stand',
        'core.listino_voce', 'core.contratto', 'core.riga_contratto', 'core.pagamento', 'qualita.caricamento'
    ]) AS t
    WHERE to_regclass(t) IS NULL;
    IF mancanti IS NOT NULL THEN
        RAISE EXCEPTION 'Tabelle mancanti: %', mancanti;
    END IF;

    IF (SELECT count(*) FROM core.edizione) <> 3 THEN
        RAISE EXCEPTION 'core.edizione: attese 3 edizioni (2024, 2025, 2026)';
    END IF;
    IF (SELECT count(*) FROM core.data WHERE giorno_fiera IS NOT NULL) <> 9 THEN
        RAISE EXCEPTION 'core.data: attesi 9 giorni di fiera';
    END IF;
    IF (SELECT count(*) FROM core.varco) <> 4 THEN
        RAISE EXCEPTION 'core.varco: attesi 4 varchi';
    END IF;
END $$;
