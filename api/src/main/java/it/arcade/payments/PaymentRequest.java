package it.arcade.payments;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Corpo di POST /pagamenti (schema PagamentoNuovo): un acconto o un saldo come lo invia Power Automate.
 * pagato_il null = non ancora pagato; importo_eur può mancare.
 */
public record PaymentRequest(
        @JsonProperty("codice_contratto") String contractCode,
        @JsonProperty("tipo") String type,
        @JsonProperty("scadenza") LocalDate dueOn,
        @JsonProperty("pagato_il") LocalDate paidOn,
        @JsonProperty("importo_eur") BigDecimal amount) {
}
