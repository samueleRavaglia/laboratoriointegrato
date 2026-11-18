package it.arcade.payments;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.fasterxml.jackson.annotation.JsonProperty;

/** Risposta di POST /pagamenti (schema Pagamento): il pagamento come è salvato in core, riletto dal database. */
public record PaymentView(
        @JsonProperty("codice_contratto") String contractCode,
        @JsonProperty("tipo") String type,
        @JsonProperty("scadenza") LocalDate dueOn,
        @JsonProperty("pagato_il") LocalDate paidOn,
        @JsonProperty("importo_eur") BigDecimal amount) {
}
