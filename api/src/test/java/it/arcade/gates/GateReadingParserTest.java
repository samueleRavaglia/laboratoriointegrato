package it.arcade.gates;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.OffsetDateTime;
import java.util.Set;

import org.junit.jupiter.api.Test;

import it.arcade.common.validation.FieldError;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Controlli di GateReadingParser, senza Spring e senza database. */
class GateReadingParserTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final Set<String> GATES = Set.of("P1-Nord", "P1-Sud", "P2-Ovest", "P3-Est");
    private static final Set<Integer> EDITIONS = Set.of(2024, 2025, 2026);
    private static final OffsetDateTime NOW = OffsetDateTime.parse("2026-12-19T10:15:00+01:00");

    @Test
    void theContractExampleIsValid() {
        GateReadingParser.Parsed parsed = parse("""
                {"edizione": 2026, "codice_biglietto": "T26004217", "varco": "P1-Nord",
                 "letto_il": "2026-12-19T11:42:03+01:00", "esito_varco": true}""");
        assertThat(parsed.rejected()).isNull();
        assertThat(parsed.reading()).isEqualTo(new GateReading(0, 2026, "T26004217", "P1-Nord",
                OffsetDateTime.parse("2026-12-19T11:42:03+01:00"), true));
    }

    @Test
    void everyWrongFieldIsListed() {
        GateReadingParser.Parsed parsed = parse("""
                {"edizione": 2031, "codice_biglietto": "T 1", "varco": "P1 Nord",
                 "letto_il": "2026-12-19 11:42", "esito_varco": "si"}""");
        assertThat(parsed.reading()).isNull();
        assertThat(parsed.rejected().errors()).extracting(FieldError::field)
                .containsExactly("edizione", "codice_biglietto", "varco", "letto_il", "esito_varco");
    }

    @Test
    void aTimeWithoutTimeZoneIsRefused() {
        // Senza fuso non si sa se è ora italiana o UTC: un'ora di differenza sul cruscotto.
        GateReadingParser.Parsed parsed = parse("""
                {"edizione": 2026, "codice_biglietto": "T1", "varco": "P1-Nord",
                 "letto_il": "2026-12-19T11:42:03", "esito_varco": true}""");
        assertThat(parsed.rejected().errors()).extracting(FieldError::field).containsExactly("letto_il");
    }

    @Test
    void missingFieldsAreRequired() {
        assertThat(parse("{}").rejected().errors()).extracting(FieldError::field)
                .containsExactly("edizione", "codice_biglietto", "varco", "esito_varco");
        assertThat(parse("42").rejected().errors()).extracting(FieldError::field).containsExactly("lettura");
    }

    @Test
    void withoutATimeTheReadingTakesTheApiClock() {
        // L'app dei varchi in Power Apps non sa che ora è nella giornata simulata: la decide l'API.
        for (String time : new String[] {"", "\"letto_il\": \"\",", "\"letto_il\": null,", "\"letto_il\": \"  \","}) {
            GateReadingParser.Parsed parsed = parse("""
                    {"edizione": 2026, "codice_biglietto": "T1", "varco": "P1-Nord", %s "esito_varco": true}"""
                    .formatted(time));
            assertThat(parsed.rejected()).as(time).isNull();
            assertThat(parsed.reading().readAt()).as(time).isEqualTo(NOW);
        }
    }

    @Test
    void aTimeThatIsNotTextIsStillRefused() {
        GateReadingParser.Parsed parsed = parse("""
                {"edizione": 2026, "codice_biglietto": "T1", "varco": "P1-Nord", "letto_il": 42, "esito_varco": true}""");
        assertThat(parsed.rejected().errors()).extracting(FieldError::field).containsExactly("letto_il");
    }

    @Test
    void theBodyNeedsBetweenOneAndFiveHundredReadings() {
        assertThat(GateReadingParser.checkBody(tree("{}"))).hasSize(1);
        assertThat(GateReadingParser.checkBody(tree("{\"letture\": {}}"))).hasSize(1);
        assertThat(GateReadingParser.checkBody(tree("{\"letture\": []}"))).hasSize(1);
        assertThat(GateReadingParser.checkBody(tree("{\"letture\": [{}]}"))).isEmpty();
    }

    private static GateReadingParser.Parsed parse(String json) {
        return GateReadingParser.parse(0, tree(json), GATES, EDITIONS, NOW);
    }

    private static JsonNode tree(String json) {
        return JSON.readTree(json);
    }
}
