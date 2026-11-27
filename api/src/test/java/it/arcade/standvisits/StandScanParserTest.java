package it.arcade.standvisits;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.OffsetDateTime;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import it.arcade.common.validation.FieldError;
import tools.jackson.databind.json.JsonMapper;

/** Controlli di StandScanParser, senza Spring e senza database. */
class StandScanParserTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final Set<Integer> EDITIONS = Set.of(2024, 2025, 2026);
    private static final Set<String> PROVINCES = Set.of("MI", "ND");

    @Test
    void theContractExampleIsValid() {
        StandScanParser.Parsed parsed = parse("""
                {"id_scansione": "3f6c2a9e-1b7d-4c55-9a0e-6d2b8f41c7a3", "edizione": 2026,
                 "scansionata_il": "2026-12-19T12:14:31+01:00", "codice_biglietto": "T26004217", "fascia_eta": "25-34",
                 "provincia": "MI", "consenso_marketing": true, "email": "visitatore@esempio.invalid",
                 "interesse": "Giochi indie"}""");
        assertThat(parsed.errors()).isEmpty();
        assertThat(parsed.scan()).isEqualTo(new StandScan(UUID.fromString("3f6c2a9e-1b7d-4c55-9a0e-6d2b8f41c7a3"), 2026,
                OffsetDateTime.parse("2026-12-19T12:14:31+01:00"), "T26004217", "25-34", "MI", true,
                "visitatore@esempio.invalid", "Giochi indie"));
    }

    @Test
    void onlyTheRequiredFieldsAreEnough() {
        StandScanParser.Parsed parsed = parse("""
                {"id_scansione": "3f6c2a9e-1b7d-4c55-9a0e-6d2b8f41c7a3", "edizione": 2026,
                 "scansionata_il": "2026-12-19T12:14:31+01:00", "fascia_eta": "14-17", "consenso_marketing": false,
                 "provincia": "", "email": null}""");
        assertThat(parsed.errors()).isEmpty();
        assertThat(parsed.scan().province()).isNull();
        assertThat(parsed.scan().email()).isNull();
        assertThat(parsed.scan().ticketCode()).isNull();
    }

    @Test
    void everyWrongFieldIsListed() {
        StandScanParser.Parsed parsed = parse("""
                {"id_scansione": "scansione-1", "edizione": 2031, "scansionata_il": "2026-12-19 12:14",
                 "codice_biglietto": "T 1", "fascia_eta": "8-13", "provincia": "XX", "consenso_marketing": "si",
                 "email": "non-una-email", "interesse": 42}""");
        assertThat(parsed.scan()).isNull();
        assertThat(parsed.errors()).extracting(FieldError::field).containsExactly(
                "id_scansione", "edizione", "scansionata_il", "codice_biglietto", "fascia_eta", "provincia",
                "consenso_marketing", "email", "interesse");
    }

    @Test
    void consentIsNeverPresumed() {
        StandScanParser.Parsed parsed = parse("""
                {"id_scansione": "3f6c2a9e-1b7d-4c55-9a0e-6d2b8f41c7a3", "edizione": 2026,
                 "scansionata_il": "2026-12-19T12:14:31+01:00", "fascia_eta": "25-34"}""");
        assertThat(parsed.errors()).containsExactly(
                new FieldError("consenso_marketing", "Obbligatorio: il consenso non si presume mai"));
    }

    @Test
    void theScanMustBeInTheYearOfItsEdition() {
        StandScanParser.Parsed parsed = parse("""
                {"id_scansione": "3f6c2a9e-1b7d-4c55-9a0e-6d2b8f41c7a3", "edizione": 2026,
                 "scansionata_il": "2025-12-19T12:14:31+01:00", "fascia_eta": "25-34", "consenso_marketing": true}""");
        assertThat(parsed.errors()).extracting(FieldError::field).containsExactly("scansionata_il");
    }

    @Test
    void provinceAndEmailAreTidiedUp() {
        StandScanParser.Parsed parsed = parse("""
                {"id_scansione": "3f6c2a9e-1b7d-4c55-9a0e-6d2b8f41c7a3", "edizione": 2026,
                 "scansionata_il": "2026-12-19T12:14:31+01:00", "fascia_eta": "25-34", "consenso_marketing": true,
                 "provincia": " mi ", "email": "  visitatore@esempio.invalid "}""");
        assertThat(parsed.errors()).isEmpty();
        assertThat(parsed.scan().province()).isEqualTo("MI");
        assertThat(parsed.scan().email()).isEqualTo("visitatore@esempio.invalid");
    }

    @Test
    void aBodyThatIsNotAnObjectIsRejected() {
        assertThat(parse("[1, 2]").errors()).extracting(FieldError::field).containsExactly("scansione");
    }

    private static StandScanParser.Parsed parse(String json) {
        return StandScanParser.parse(JSON.readTree(json), EDITIONS, PROVINCES);
    }
}
