package it.arcade.gates;

/** Tipo e validità di un biglietto, da core.dettaglio_biglietto(). */
public record TicketInfo(String type, String typeName, String validity, String duration, int people) {
}
