package it.arcade.security;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

import javax.crypto.spec.SecretKeySpec;

import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Login, /auth/me e i token che non devono essere accettati. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthControllerTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JwtEncoder encoder;

    @Test
    void staffLogsInAndGetsAToken() throws Exception {
        mvc.perform(login(TestCredentials.STAFF_USER, TestCredentials.PASSWORD))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                // Scadenza nel fuso della fiera, come nell'esempio del contratto (…+01:00)
                .andExpect(jsonPath("$.scade_il").value(Matchers.matchesPattern(
                        "\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}.*\\+0[12]:00")))
                .andExpect(jsonPath("$.utente.username").value("staff.regia"))
                .andExpect(jsonPath("$.utente.ruolo").value("STAFF"))
                .andExpect(jsonPath("$.utente.espositore").value(Matchers.nullValue()));
    }

    @Test
    void theExhibitorComesFromTheToken() throws Exception {
        String token = tokenOf(TestCredentials.EXHIBITOR_USER);

        mvc.perform(SecurityRulesTest.call("GET", "/auth/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("lumen.games"))
                .andExpect(jsonPath("$.ruolo").value("ESPOSITORE"))
                .andExpect(jsonPath("$.espositore.codice").value("ESP042"))
                .andExpect(jsonPath("$.espositore.ragione_sociale").value("Lumen Games S.r.l."));
    }

    @Test
    void aWrongPasswordAndAnUnknownUserGetTheSameAnswer() throws Exception {
        for (MockHttpServletRequestBuilder attempt : new MockHttpServletRequestBuilder[] {
                login(TestCredentials.STAFF_USER, "password-sbagliata"),
                login("nessuno", TestCredentials.PASSWORD)}) {
            mvc.perform(attempt)
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.type").value("https://arcade-milano.invalid/errori/credenziali"))
                    .andExpect(jsonPath("$.title").value("Credenziali non valide"))
                    .andExpect(jsonPath("$.detail").value("Username o password non corretti."));
        }
    }

    @Test
    void missingFieldsAreListed() throws Exception {
        mvc.perform(SecurityRulesTest.call("POST", "/auth/login").content("{\"username\": \" \"}"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.title").value("Dati non validi"))
                .andExpect(jsonPath("$.errori.length()").value(2))
                .andExpect(jsonPath("$.errori[0].campo").value("username"))
                .andExpect(jsonPath("$.errori[1].campo").value("password"));
    }

    @Test
    void anExpiredTokenIsRefused() throws Exception {
        Instant twoDaysAgo = Instant.now().minus(2, ChronoUnit.DAYS);
        String expired = sign(encoder, claims(twoDaysAgo, TokenService.ISSUER));
        expectRefused(expired);
    }

    @Test
    void aTokenSignedWithAnotherSecretIsRefused() throws Exception {
        JwtEncoder other = NimbusJwtEncoder.withSecretKey(new SecretKeySpec(
                        "un-altro-segreto-lungo-almeno-32-caratteri".getBytes(StandardCharsets.UTF_8), "HmacSHA256"))
                .algorithm(MacAlgorithm.HS256).build();
        expectRefused(sign(other, claims(Instant.now(), TokenService.ISSUER)));
    }

    @Test
    void aTokenFromAnotherIssuerIsRefused() throws Exception {
        expectRefused(sign(encoder, claims(Instant.now(), "un-altro-server")));
    }

    @Test
    void aModifiedTokenIsRefused() throws Exception {
        // Si cambia il ruolo nel contenuto del token senza poterlo firmare di nuovo.
        String[] parts = tokenOf(TestCredentials.EXHIBITOR_USER).split("\\.");
        String payload = new String(java.util.Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8)
                .replace("\"ESPOSITORE\"", "\"STAFF\"");
        String forged = parts[0] + "." + java.util.Base64.getUrlEncoder().withoutPadding()
                .encodeToString(payload.getBytes(StandardCharsets.UTF_8)) + "." + parts[2];
        expectRefused(forged);
    }

    private void expectRefused(String token) throws Exception {
        mvc.perform(SecurityRulesTest.call("GET", "/cruscotto/riepilogo").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"))
                .andExpect(jsonPath("$.detail").value("Token non valido o scaduto: rifai il login."));
    }

    /** Un token STAFF con data di emissione e emittente scelti dal test (scade dopo un'ora). */
    private static JwtClaimsSet claims(Instant issuedAt, String issuer) {
        return JwtClaimsSet.builder()
                .issuer(issuer)
                .subject(TestCredentials.STAFF_USER)
                .issuedAt(issuedAt)
                .expiresAt(issuedAt.plus(1, ChronoUnit.HOURS))
                .claim(TokenService.CLAIM_ROLE, Role.STAFF.name())
                .build();
    }

    private static String sign(JwtEncoder encoder, JwtClaimsSet claims) {
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).type("JWT").build();
        return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }

    private String tokenOf(String username) throws Exception {
        String body = mvc.perform(login(username, TestCredentials.PASSWORD))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        JsonNode node = JSON.readTree(body);
        return node.get("token").asString();
    }

    private static MockHttpServletRequestBuilder login(String username, String password) {
        return SecurityRulesTest.call("POST", "/auth/login")
                .content("{\"username\": \"" + username + "\", \"password\": \"" + password + "\"}");
    }
}
