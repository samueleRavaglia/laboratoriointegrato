package it.arcade.gates;

import java.time.OffsetDateTime;

/**
 * Una lettura al tornello già controllata (schema LetturaVarco): tutti i campi ci sono e hanno il tipo giusto.
 *
 * @param index posizione nella lista inviata, da 0: serve per indicare gli scarti
 */
public record GateReading(int index, int edition, String ticketCode, String gate, OffsetDateTime readAt, boolean passed) {
}
