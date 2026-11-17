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
    public static final String EXHIBITOR_USER = "lumen.games";
    public static final String PASSWORD = "password-dei-test";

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
        String username = role == Role.STAFF ? STAFF_USER : EXHIBITOR_USER;
        UserDirectory.RegisteredUser user = users.find(username).orElseThrow();
        return request.header(HttpHeaders.AUTHORIZATION, "Bearer " + tokens.issue(user).token());
    }
}
