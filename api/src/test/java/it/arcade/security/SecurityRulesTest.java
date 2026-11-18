package it.arcade.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Arrays;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import it.arcade.common.response.OpenApiExamples;

/**
 * Le regole di SecurityConfig devono essere quelle del contratto: per ogni operazione con x-ruoli
 * si prova senza credenziali (401), con ogni ruolo non ammesso (403) e con ogni ruolo ammesso
 * (la richiesta passa). Se qualcuno cambia gli x-ruoli in api/openapi.yaml senza aggiornare
 * SecurityConfig, o viceversa, questo test fallisce.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SecurityRulesTest {

    private static final OpenApiExamples CONTRACT = new OpenApiExamples();

    @Autowired
    private MockMvc mvc;

    @Autowired
    private TokenService tokens;

    @Autowired
    private UserDirectory users;

    static Stream<Arguments> protectedOperations() {
        return CONTRACT.operations().stream()
                .filter(op -> !op.roles().isEmpty())
                .map(op -> Arguments.of(op.method() + " " + op.pathTemplate() + " " + op.roles(), op));
    }

    static Stream<Arguments> openOperations() {
        return CONTRACT.operations().stream()
                .filter(op -> op.roles().isEmpty())
                .map(op -> Arguments.of(op.method() + " " + op.pathTemplate(), op));
    }

    @Test
    void contractUsesOnlyKnownRolesAndEveryRoleIsUsed() {
        var contractRoles = CONTRACT.operations().stream().flatMap(op -> op.roles().stream()).distinct().toList();
        var javaRoles = Arrays.stream(Role.values()).map(Role::name).toList();
        assertThat(contractRoles).containsExactlyInAnyOrderElementsOf(javaRoles);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("protectedOperations")
    void withoutCredentialsIsUnauthorized(String name, OpenApiExamples.Operation op) throws Exception {
        mvc.perform(call(op))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Autenticazione richiesta"));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("protectedOperations")
    void otherRolesAreForbidden(String name, OpenApiExamples.Operation op) throws Exception {
        for (Role role : Role.values()) {
            if (op.roles().contains(role.name())) {
                continue;
            }
            mvc.perform(as(role, call(op)))
                    .andExpect(status().isForbidden())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(jsonPath("$.title").value("Operazione non permessa"));
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("protectedOperations")
    void allowedRolesGetThrough(String name, OpenApiExamples.Operation op) throws Exception {
        for (String roleName : op.roles()) {
            int status = mvc.perform(as(Role.valueOf(roleName), call(op))).andReturn().getResponse().getStatus();
            assertThat(status).as("%s con il ruolo %s", name, roleName).isNotIn(401, 403);
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("openOperations")
    void openOperationsNeedNoCredentials(String name, OpenApiExamples.Operation op) throws Exception {
        int status = mvc.perform(call(op)).andReturn().getResponse().getStatus();
        assertThat(status).isNotIn(401, 403);
    }

    @Test
    void anExhibitorCannotReadTheStaffDashboard() throws Exception {
        mvc.perform(as(Role.ESPOSITORE, call("GET", "/cruscotto/riepilogo")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.type").value("https://arcade-milano.invalid/errori/non-autorizzato"))
                .andExpect(jsonPath("$.detail").value("Il ruolo ESPOSITORE non può usare GET /cruscotto/riepilogo."));
    }

    @Test
    void theTurnstileKeyCannotCreateContracts() throws Exception {
        mvc.perform(as(Role.SERVIZIO_TORNELLI, call("POST", "/contratti")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.detail").value("Il ruolo SERVIZIO_TORNELLI non può usare POST /contratti."));
    }

    @Test
    void anUnknownApiKeyIsUnauthorized() throws Exception {
        mvc.perform(call("POST", "/contratti").header(ApiKeyAuthenticationFilter.HEADER, "chiave-inventata"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Chiave API non valida."));
    }

    @Test
    void anApiKeyAndATokenTogetherAreRefused() throws Exception {
        MockHttpServletRequestBuilder request = as(Role.STAFF, call("GET", "/contratti/C2026-0075"))
                .header(ApiKeyAuthenticationFilter.HEADER, TestCredentials.API_KEYS.get(Role.SERVIZIO_POWER_AUTOMATE));
        mvc.perform(request).andExpect(status().isUnauthorized());
    }

    private MockHttpServletRequestBuilder as(Role role, MockHttpServletRequestBuilder request) {
        return TestCredentials.as(role, request, tokens, users);
    }

    private static MockHttpServletRequestBuilder call(OpenApiExamples.Operation op) {
        return call(op.method(), op.pathTemplate().replaceAll("\\{[^/]+}", "P1-A02"));
    }

    static MockHttpServletRequestBuilder call(String method, String path) {
        MockHttpServletRequestBuilder builder = request(HttpMethod.valueOf(method), "/api" + path).contextPath("/api");
        if ("POST".equals(method)) {
            builder.contentType(MediaType.APPLICATION_JSON).content("{}");
        }
        return builder;
    }
}
