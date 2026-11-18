package it.arcade.contracts;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

import it.arcade.common.validation.FieldError;

/** Regole di ContractValidator, senza Spring e senza database. */
class ContractValidatorTest {

    /** Il contratto d'esempio di api/openapi.yaml (C2026-0075): 12816 × 0,95 = 12175,20. */
    static ContractRequest example() {
        return new ContractRequest("C2026-0075", 2026,
                new ContractRequest.Exhibitor("ESP136", "Polygon Peak S.r.l.", "01234567890", "Videogiochi", "Milano"),
                "P1-C04", LocalDate.of(2026, 11, 5),
                new BigDecimal("12816"), new BigDecimal("0.05"), new BigDecimal("12175.2"), false,
                List.of(line(1, "SPAZIO-P1", "7560"), line(2, "MAGG-ANGOLO", "756"), line(3, "SP-STAGE", "4500")));
    }

    static ContractRequest.Line line(int number, String item, String amount) {
        return new ContractRequest.Line(number, item, "Voce " + item, BigDecimal.ONE, new BigDecimal(amount), new BigDecimal(amount));
    }

    @Test
    void theContractExampleIsValid() {
        assertThat(ContractValidator.validate(example())).isEmpty();
    }

    @Test
    void netPriceMustFollowRuleA22() {
        ContractRequest wrong = withNetPrice(example(), "12000");
        assertThat(ContractValidator.validate(wrong)).containsExactly(new FieldError("imponibile_eur",
                "Atteso 12175.20 (imponibile_listino_eur × (1 − sconto_pct)), ricevuto 12000.00"));
    }

    @Test
    void oneCentOfRoundingIsAccepted() {
        assertThat(ContractValidator.validate(withNetPrice(example(), "12175.21"))).isEmpty();
        assertThat(ContractValidator.validate(withNetPrice(example(), "12175.22"))).hasSize(1);
    }

    @Test
    void linesMustAddUpToTheListPrice() {
        ContractRequest c = example();
        ContractRequest wrong = new ContractRequest(c.code(), c.edition(), c.exhibitor(), c.standCode(), c.signedOn(),
                c.listPrice(), c.discount(), c.netPrice(), c.renewal(),
                List.of(line(1, "SPAZIO-P1", "7560"), line(2, "MAGG-ANGOLO", "756")));
        assertThat(ContractValidator.validate(wrong)).extracting(FieldError::field).containsExactly("righe");
    }

    @Test
    void missingFieldsAreAllListed() {
        ContractRequest empty = new ContractRequest(null, null, null, null, null, null, null, null, null, null);
        assertThat(ContractValidator.validate(empty)).extracting(FieldError::field).containsExactly(
                "codice", "edizione", "espositore", "codice_stand", "data_firma",
                "imponibile_listino_eur", "imponibile_eur", "sconto_pct", "rinnovo", "righe");
    }

    @Test
    void formatsAndRangesAreChecked() {
        ContractRequest c = example();
        ContractRequest wrong = new ContractRequest("2026-75", c.edition(),
                new ContractRequest.Exhibitor("136", null, null, null, null), "P9-C04", c.signedOn(),
                c.listPrice(), new BigDecimal("1.5"), c.netPrice(), c.renewal(), c.lines());
        assertThat(ContractValidator.validate(wrong)).extracting(FieldError::field)
                .containsExactly("codice", "espositore.codice", "codice_stand", "sconto_pct");
    }

    @Test
    void tooManyDecimalsAreRefusedInsteadOfRoundedSilently() {
        ContractRequest c = example();
        ContractRequest wrong = new ContractRequest(c.code(), c.edition(), c.exhibitor(), c.standCode(), c.signedOn(),
                c.listPrice(), new BigDecimal("0.05001"), c.netPrice(), c.renewal(), c.lines());
        assertThat(ContractValidator.validate(wrong))
                .containsExactly(new FieldError("sconto_pct", "Al massimo 4 decimali"));
    }

    @Test
    void lineNumbersMustBeUnique() {
        ContractRequest c = example();
        ContractRequest wrong = new ContractRequest(c.code(), c.edition(), c.exhibitor(), c.standCode(), c.signedOn(),
                c.listPrice(), c.discount(), c.netPrice(), c.renewal(),
                List.of(line(1, "SPAZIO-P1", "7560"), line(1, "MAGG-ANGOLO", "756"), line(3, "SP-STAGE", "4500")));
        assertThat(ContractValidator.validate(wrong)).extracting(FieldError::field).containsExactly("righe[1].riga");
    }

    private static ContractRequest withNetPrice(ContractRequest c, String netPrice) {
        return new ContractRequest(c.code(), c.edition(), c.exhibitor(), c.standCode(), c.signedOn(),
                c.listPrice(), c.discount(), new BigDecimal(netPrice), c.renewal(), c.lines());
    }
}
