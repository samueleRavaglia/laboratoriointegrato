package it.arcade.payments;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.junit.jupiter.api.Test;

import it.arcade.common.validation.FieldError;

/** Regole di PaymentValidator, senza Spring e senza database. */
class PaymentValidatorTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 11, 23);

    @Test
    void theContractExampleIsValid() {
        assertThat(PaymentValidator.validate(new PaymentRequest("C2026-0075", "acconto", LocalDate.of(2026, 11, 30),
                null, new BigDecimal("3652.56")), TODAY)).isEmpty();
    }

    @Test
    void aPaymentCanBeRegisteredTodayButNotTomorrow() {
        assertThat(PaymentValidator.validate(payment(TODAY), TODAY)).isEmpty();
        assertThat(PaymentValidator.validate(payment(TODAY.plusDays(1)), TODAY))
                .extracting(FieldError::field).containsExactly("pagato_il");
    }

    @Test
    void theAmountMayBeMissingButNotNegativeOrWithThreeDecimals() {
        assertThat(PaymentValidator.validate(withAmount(null), TODAY)).isEmpty();
        assertThat(PaymentValidator.validate(withAmount("-1"), TODAY)).extracting(FieldError::message)
                .containsExactly("Non può essere negativo");
        assertThat(PaymentValidator.validate(withAmount("10.005"), TODAY)).extracting(FieldError::message)
                .containsExactly("Al massimo 2 decimali");
    }

    @Test
    void requiredFieldsAndFormatsAreListed() {
        assertThat(PaymentValidator.validate(new PaymentRequest(null, null, null, null, null), TODAY))
                .extracting(FieldError::field).containsExactly("codice_contratto", "tipo", "scadenza");
        assertThat(PaymentValidator.validate(new PaymentRequest("2026-75", "rata", LocalDate.of(2026, 11, 30), null, null), TODAY))
                .extracting(FieldError::field).containsExactly("codice_contratto", "tipo");
    }

    private static PaymentRequest payment(LocalDate paidOn) {
        return new PaymentRequest("C2026-0075", "saldo", LocalDate.of(2026, 12, 1), paidOn, new BigDecimal("8522.64"));
    }

    private static PaymentRequest withAmount(String amount) {
        return new PaymentRequest("C2026-0075", "saldo", LocalDate.of(2026, 12, 1), null,
                amount == null ? null : new BigDecimal(amount));
    }
}
