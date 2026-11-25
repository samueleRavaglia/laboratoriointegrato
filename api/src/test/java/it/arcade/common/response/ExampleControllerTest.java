package it.arcade.common.response;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Set;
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

import it.arcade.security.Role;
import it.arcade.security.TestCredentials;
import it.arcade.security.TokenService;
import it.arcade.security.UserDirectory;
import tools.jackson.databind.json.JsonMapper;

/**
 * Lo scheletro deve rispondere a ogni operazione del contratto con il suo esempio:
 * se qualcuno cambia api/openapi.yaml, questo test controlla tutte le operazioni da solo.
 * Ogni richiesta porta la credenziale di un ruolo ammesso (F-14).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ExampleControllerTest {

    private static final OpenApiExamples CONTRACT = new OpenApiExamples();
    private static final JsonMapper JSON = JsonMapper.builder().build();

    /** Operazioni che hanno già un controller vero: rispondono con dati veri, non con l'esempio. */
    private static final Set<String> REAL_CONTROLLERS = Set.of("login", "getCurrentUser", "createContract", "registerGateReadings", "upsertPayment",
            "getDashboardSummary", "getHourlyEntries", "getTopStands",
            "getMyStand", "getMyVisits", "getPavilionComparison", "getMyContactsSummary");

    @Autowired
    private MockMvc mvc;

    @Autowired
    private TokenService tokens;

    @Autowired
    private UserDirectory users;

    static Stream<Arguments> operations() {
        return CONTRACT.operations().stream()
                .filter(op -> !REAL_CONTROLLERS.contains(op.operationId()))
                .map(op -> Arguments.of(op.method() + " " + op.pathTemplate(), op));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("operations")
    void everyOperationReturnsItsExample(String name, OpenApiExamples.Operation op) throws Exception {
        int expectedStatus = op.defaultStatus();
        OpenApiExamples.Example example = op.examples().get(expectedStatus);

        MockHttpServletRequestBuilder request = call(op.method(), concrete(op.pathTemplate()));
        if (!op.roles().isEmpty()) {
            request = as(Role.valueOf(op.roles().getFirst()), request);
        }

        var result = mvc.perform(request)
                .andExpect(status().is(expectedStatus))
                .andExpect(header().string(ExampleController.EXAMPLE_HEADER, "true"));

        if (example.mediaType().contains("json")) {
            result.andExpect(content().json(JSON.writeValueAsString(example.body()), true));
        } else {
            result.andExpect(content().string((String) example.body()));
        }
    }

    @Test
    void newScanIsCreatedNotARetry() throws Exception {
        // Nel contratto il 200 (reinvio) è scritto prima del 201 (creato): la risposta normale è comunque 201.
        mvc.perform(as(Role.SERVIZIO_APP_SCANNER, call("POST", "/stand/P1-A02/scansioni")))
                .andExpect(status().isCreated());
        mvc.perform(as(Role.SERVIZIO_APP_SCANNER, call("POST", "/stand/P1-A02/scansioni").header("Prefer", "code=200")))
                .andExpect(status().isOk());
    }

    @Test
    void csvExportIsUtf8() throws Exception {
        mvc.perform(as(Role.ESPOSITORE, call("GET", "/portale/contatti/export")))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "text/csv;charset=UTF-8"));
    }

    @Test
    void preferHeaderReturnsADocumentedErrorExample() throws Exception {
        mvc.perform(as(Role.SERVIZIO_APP_SCANNER, call("POST", "/stand/P1-A02/scansioni").header("Prefer", "code=422")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(422));
    }

    @Test
    void preferHeaderWithUndocumentedCodeIsABadRequest() throws Exception {
        mvc.perform(call("GET", "/health").header("Prefer", "code=418"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void unknownPathIsNotFound() throws Exception {
        mvc.perform(as(Role.STAFF, call("GET", "/non-esiste")))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void wrongMethodIsNotAllowedAndListsTheRightOne() throws Exception {
        mvc.perform(as(Role.STAFF, call("GET", "/stand/P1-A02/scansioni")))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(header().string("Allow", "POST"));
    }

    @Test
    void frontendInDevelopmentCanCallTheApi() throws Exception {
        // Un endpoint STAFF ancora servito dallo scheletro: questi test girano senza database
        // (/cruscotto/riepilogo ora legge le viste mart, F-18).
        mvc.perform(as(Role.STAFF, call("GET", "/qualita/anomalie").header("Origin", "http://localhost:5173")))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"));
    }

    @Test
    void browserPreflightNeedsNoCredentials() throws Exception {
        // Il browser manda OPTIONS senza token prima della richiesta vera: deve ricevere i permessi CORS.
        mvc.perform(options("/api/cruscotto/riepilogo").contextPath("/api")
                        .header("Origin", "http://localhost:5173")
                        .header("Access-Control-Request-Method", "GET")
                        .header("Access-Control-Request-Headers", "authorization"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"));
    }

    private MockHttpServletRequestBuilder as(Role role, MockHttpServletRequestBuilder request) {
        return TestCredentials.as(role, request, tokens, users);
    }

    /** Le richieste passano dal prefisso /api, come nell'applicazione vera. */
    static MockHttpServletRequestBuilder call(String method, String path) {
        MockHttpServletRequestBuilder builder = request(HttpMethod.valueOf(method), "/api" + path).contextPath("/api");
        if ("POST".equals(method)) {
            builder.contentType(MediaType.APPLICATION_JSON).content("{}");
        }
        return builder;
    }

    /** /stand/{codice}/scansioni diventa /stand/P1-A02/scansioni */
    static String concrete(String template) {
        return template.replaceAll("\\{[^/]+}", "P1-A02");
    }
}
