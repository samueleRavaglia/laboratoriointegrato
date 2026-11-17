package it.arcade.security;

/**
 * I ruoli del contratto (x-ruoli in api/openapi.yaml).
 *
 * <p>STAFF ed ESPOSITORE sono persone: entrano con /auth/login e usano un token JWT.
 * I ruoli SERVIZIO_* sono programmi (Power Automate, tornelli, app scanner): entrano con
 * la propria chiave nell'header X-API-Key.
 */
public enum Role {

    STAFF(true),
    ESPOSITORE(true),
    SERVIZIO_POWER_AUTOMATE(false),
    SERVIZIO_TORNELLI(false),
    SERVIZIO_APP_SCANNER(false);

    private final boolean person;

    Role(boolean person) {
        this.person = person;
    }

    /** Vero per i ruoli che fanno login con utente e password. */
    public boolean isPerson() {
        return person;
    }

    /** Il nome che Spring Security usa per hasRole(...): ROLE_STAFF, ROLE_ESPOSITORE... */
    public String authority() {
        return "ROLE_" + name();
    }
}
