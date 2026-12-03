package it.arcade.contracts;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Risposta di POST /contratti e GET /contratti/{codice} (schema Contratto): il contratto come è salvato in core,
 * riletto dal database.
 */
public record ContractView(
        @JsonProperty("codice") String code,
        @JsonProperty("edizione") int edition,
        @JsonProperty("espositore") Exhibitor exhibitor,
        @JsonProperty("codice_stand") String standCode,
        @JsonProperty("data_firma") LocalDate signedOn,
        @JsonProperty("imponibile_listino_eur") BigDecimal listPrice,
        @JsonProperty("sconto_pct") BigDecimal discount,
        @JsonProperty("imponibile_eur") BigDecimal netPrice,
        @JsonProperty("rinnovo") boolean renewal,
        @JsonProperty("righe") List<Line> lines,
        @JsonProperty("origine") String origin) {

    /** Come nell'esempio del contratto: codice e ragione sociale, nient'altro dell'anagrafica. */
    public record Exhibitor(
            @JsonProperty("codice") String code,
            @JsonProperty("ragione_sociale") String companyName) {
    }

    public record Line(
            @JsonProperty("riga") int number,
            @JsonProperty("codice_voce") String itemCode,
            @JsonProperty("descrizione") String description,
            @JsonProperty("quantita") BigDecimal quantity,
            @JsonProperty("prezzo_unitario_eur") BigDecimal unitPrice,
            @JsonProperty("importo_eur") BigDecimal amount) {
    }
}
