package it.arcade.standvisits;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Una scansione allo stand già controllata (StandScanParser), pronta per core.registra_scansione().
 * province, email e interest sono null se l'app non li ha mandati; email è senza spazi ai lati.
 */
public record StandScan(UUID id, int edition, OffsetDateTime scannedAt, String ticketCode, String ageBand,
                        String province, boolean consent, String email, String interest) {
}
