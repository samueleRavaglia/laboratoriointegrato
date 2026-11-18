package it.arcade.security;

import java.util.Map;

import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Credenziali dei test: un token per le persone, una chiave per i servizi.
 * I valori sono quelli di src/test/resources/application-test.properties.
 */
public final class TestCredentials {

    public static final String STAFF_USER = "staff.regia";
    public static final String PASSWORD = "password-dei-test";

    /**
     * L'espositore dei test che non usano il database. Gli account espositore stanno in core.account_espositore
     * (POR-06): qui il token si crea direttamente, come se l'espositore avesse appena fatto login.
     */
    public static final UserDirectory.RegisteredUser EXHIBITOR = new UserDirectory.RegisteredUser(
            "ESP042", Role.ESPOSITORE, new SecurityProperties.Exhibitor("ESP042", "Lumen Games S.r.l."), "");

    public static final Map<Role, String> API_KEYS = Map.of(
            Role.SERVIZIO_POWER_AUTOMATE, "chiave-test-power-automate",
            Role.SERVIZIO_TORNELLI, "chiave-test-tornelli",
            Role.SERVIZIO_APP_SCANNER, "chiave-test-app-scanner");

    private TestCredentials() {
    }

    /** Aggiunge alla richiesta la credenziale giusta per il ruolo: Bearer per le persone, X-API-Key per i servizi. */
    public static MockHttpServletRequestBuilder as(Role role, MockHttpServletRequestBuilder request,
                                                   TokenService tokens, UserDirectory users) {
        if (!role.isPerson()) {
            return request.header(ApiKeyAuthenticationFilter.HEADER, API_KEYS.get(role));
        }
        UserDirectory.RegisteredUser user = role == Role.STAFF ? users.find(STAFF_USER).orElseThrow() : EXHIBITOR;
        return request.header(HttpHeaders.AUTHORIZATION, "Bearer " + tokens.issue(user).token());
    }
}
