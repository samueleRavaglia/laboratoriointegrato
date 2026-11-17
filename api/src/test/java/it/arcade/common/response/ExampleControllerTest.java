package it.arcade.common.response;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import tools.jackson.databind.json.JsonMapper;

/**
 * Lo scheletro deve rispondere a ogni operazione del contratto con il suo esempio:
 * se qualcuno cambia api/openapi.yaml, questo test controlla tutte le operazioni da solo.
 */
@SpringBootTest
class ExampleControllerTest {

    private static final OpenApiExamples CONTRACT = new OpenApiExamples();
    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Autowired
    private WebApplicationContext context;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
    }

    static Stream<Arguments> operations() {
        return CONTRACT.operations().stream()
                .map(op -> Arguments.of(op.method() + " " + op.pathTemplate(), op));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("operations")
    void everyOperationReturnsItsExample(String name, OpenApiExamples.Operation op) throws Exception {
        int expectedStatus = op.defaultStatus();
        OpenApiExamples.Example example = op.examples().get(expectedStatus);

        var result = mvc.perform(call(op.method(), concrete(op.pathTemplate())))
                .andExpect(status().is(expectedStatus))
                .andExpect(header().string(ExampleController.EXAMPLE_HEADER, "true"));

        if (example.mediaType().contains("json")) {
            result.andExpect(content().json(JSON.writeValueAsString(example.body()), true));
        } else {
            result.andExpect(content().string((String) example.body()));
        }
    }

    @Test
    void newContractIsCreatedNotARetry() throws Exception {
        // 201 = contratto creato; 200 = reinvio dello stesso contratto, solo se richiesto con Prefer.
        mvc.perform(call("POST", "/contratti"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.codice").value("C2026-0075"));
        mvc.perform(call("POST", "/contratti").header("Prefer", "code=200"))
                .andExpect(status().isOk());
    }

    @Test
    void csvExportIsUtf8() throws Exception {
        mvc.perform(call("GET", "/portale/contatti/export"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "text/csv;charset=UTF-8"));
    }

    @Test
    void preferHeaderReturnsADocumentedErrorExample() throws Exception {
        mvc.perform(call("POST", "/contratti").header("Prefer", "code=409"))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Stand già venduto"));
    }

    @Test
    void preferHeaderWithUndocumentedCodeIsABadRequest() throws Exception {
        mvc.perform(call("GET", "/health").header("Prefer", "code=418"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void unknownPathIsNotFound() throws Exception {
        mvc.perform(call("GET", "/non-esiste"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void wrongMethodIsNotAllowedAndListsTheRightOne() throws Exception {
        mvc.perform(call("GET", "/contratti"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(header().string("Allow", "POST"));
    }

    @Test
    void frontendInDevelopmentCanCallTheApi() throws Exception {
        mvc.perform(call("GET", "/cruscotto/riepilogo").header("Origin", "http://localhost:5173"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"));
    }

    /** Le richieste passano dal prefisso /api, come nell'applicazione vera. */
    private static MockHttpServletRequestBuilder call(String method, String path) {
        MockHttpServletRequestBuilder builder = request(HttpMethod.valueOf(method), "/api" + path).contextPath("/api");
        if ("POST".equals(method)) {
            builder.contentType(MediaType.APPLICATION_JSON).content("{}");
        }
        return builder;
    }

    /** /stand/{codice}/scansioni diventa /stand/P1-A02/scansioni */
    private static String concrete(String template) {
        return template.replaceAll("\\{[^/]+}", "P1-A02");
    }
}
