package it.arcade.exhibitors;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Risposta di GET /espositori/{codice} (schema Espositore): solo l'anagrafica dell'azienda.
 * Referente ed email del referente non ci sono: l'utenza dell'API non può nemmeno leggerli
 * (db/permissions/R__91_api.sql).
 */
public record ExhibitorView(
        @JsonProperty("codice") String code,
        @JsonProperty("ragione_sociale") String companyName,
        @JsonProperty("partita_iva") String vatNumber,
        @JsonProperty("settore") String sector,
        @JsonProperty("citta") String city) {
}
