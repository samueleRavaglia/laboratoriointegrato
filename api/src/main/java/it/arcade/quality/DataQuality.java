package it.arcade.quality;

import java.util.List;

/** Risposta di GET /qualita/anomalie (schema AnomalieQualita): conteggi per codice, nessun dato di riga. */
public record DataQuality(List<Issue> anomalie) {

    /** azione: scartata, corretta o segnalata (qualita.anomalia). */
    public record Issue(String codice, String descrizione, String azione, int righe) {
    }
}
