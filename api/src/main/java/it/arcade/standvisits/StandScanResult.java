package it.arcade.standvisits;

import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Risposta di POST /stand/{codice}/scansioni (schema EsitoScansione): quello che è stato salvato.
 * minore = true per le fasce dei minori; contatto_registrato = false se manca il consenso, l'email o è un minore.
 */
public record StandScanResult(
        @JsonProperty("id_scansione") UUID id,
        @JsonProperty("codice_stand") String standCode,
        @JsonProperty("minore") boolean minor,
        @JsonProperty("contatto_registrato") boolean contactRegistered) {
}
