package it.arcade.security;

import java.time.Duration;
import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configurazione della sicurezza (prefisso arcade.security in application.properties).
 *
 * <p>I valori segreti (segreto dei token, chiavi API, password degli utenti di prova) arrivano
 * da variabili d'ambiente o dal file .env alla radice della repo, mai da file versionati.
 *
 * @param jwtSecret     segreto per firmare i token (HS256): almeno 32 byte
 * @param tokenDuration durata di un token dopo il login
 * @param apiKeys       una chiave per ogni servizio; una chiave vuota disattiva quel servizio
 * @param demoPassword  password degli utenti di prova; vuota = nessun utente può fare login
 * @param users         utenti di prova, finché gli account non stanno nel database (POR-06)
 */
@ConfigurationProperties(prefix = "arcade.security")
public record SecurityProperties(String jwtSecret, Duration tokenDuration, ApiKeys apiKeys,
                                 String demoPassword, List<UserEntry> users) {

    public SecurityProperties {
        tokenDuration = tokenDuration == null ? Duration.ofHours(8) : tokenDuration;
        apiKeys = apiKeys == null ? new ApiKeys(null, null, null) : apiKeys;
        users = users == null ? List.of() : List.copyOf(users);
    }

    /** Chiavi dei servizi che chiamano l'API con X-API-Key. */
    public record ApiKeys(String powerAutomate, String turnstiles, String standScanner) {
    }

    /** Un utente di prova: lo username, il ruolo e, per gli espositori, il loro espositore. */
    public record UserEntry(String username, Role role, Exhibitor exhibitor) {
    }

    /** L'espositore legato a un account ESPOSITORE (codice ESP… e ragione sociale). */
    public record Exhibitor(String code, String companyName) {
    }
}
