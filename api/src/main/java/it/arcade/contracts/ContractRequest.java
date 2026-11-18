package it.arcade.contracts;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Corpo di POST /contratti (schema ContrattoNuovo in api/openapi.yaml), come lo invia Power Automate.
 *
 * <p>Gli importi sono BigDecimal: con i double 0,1 + 0,2 non fa 0,3 e il controllo A22 sbaglierebbe.
 * I campi sono oggetti (Integer, Boolean) e non tipi primitivi, così un campo mancante resta null
 * e {@link ContractValidator} lo segnala invece di leggerlo come 0 o false.
 */
public record ContractRequest(
        @JsonProperty("codice") String code,
        @JsonProperty("edizione") Integer edition,
        @JsonProperty("espositore") Exhibitor exhibitor,
        @JsonProperty("codice_stand") String standCode,
        @JsonProperty("data_firma") LocalDate signedOn,
        @JsonProperty("imponibile_listino_eur") BigDecimal listPrice,
        @JsonProperty("sconto_pct") BigDecimal discount,
        @JsonProperty("imponibile_eur") BigDecimal netPrice,
        @JsonProperty("rinnovo") Boolean renewal,
        @JsonProperty("righe") List<Line> lines) {

    /** Schema EspositoreNelContratto: per un espositore già presente basta il codice. */
    public record Exhibitor(
            @JsonProperty("codice") String code,
            @JsonProperty("ragione_sociale") String companyName,
            @JsonProperty("partita_iva") String vatNumber,
            @JsonProperty("settore") String sector,
            @JsonProperty("citta") String city) {
    }

    /** Schema RigaContratto: una voce del listino (spazio, maggiorazioni, extra, sponsorizzazioni). */
    public record Line(
            @JsonProperty("riga") Integer number,
            @JsonProperty("codice_voce") String itemCode,
            @JsonProperty("descrizione") String description,
            @JsonProperty("quantita") BigDecimal quantity,
            @JsonProperty("prezzo_unitario_eur") BigDecimal unitPrice,
            @JsonProperty("importo_eur") BigDecimal amount) {
    }
}
