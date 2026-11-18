package it.arcade.contracts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import it.arcade.integration.DatabaseTest;
import it.arcade.security.ApiKeyAuthenticationFilter;
import it.arcade.security.Role;
import it.arcade.security.TestCredentials;
import tools.jackson.databind.json.JsonMapper;

/**
 * POST /contratti su un PostgreSQL vero, con l'utenza arcade_api e i suoi permessi minimi.
 * Ogni test usa un codice contratto e uno stand diversi, così i test non si disturbano.
 */
@SpringBootTest
@AutoConfigureMockMvc
class ContractApiIntegrationTest extends DatabaseTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Autowired
    private MockMvc mvc;

    /** Stand liberi P1-C01…P1-C08, lo stand P1-C09 già venduto (C2026-0061), l'espositore ESP042 già in archivio. */
    @BeforeAll
    static void seed() {
        asOwner("""
                INSERT INTO core.stand (codice, padiglione, mq, posizione, attivo_dal)
                SELECT 'P1-C0' || n, 'P1', 36, 'angolo', 2024 FROM generate_series(1, 9) AS n;
                INSERT INTO core.stand (codice, padiglione, mq, posizione, attivo_dal)
                SELECT 'P2-D0' || n, 'P2', 36, 'linea', 2024 FROM generate_series(1, 5) AS n;
                INSERT INTO core.espositore (id, ragione_sociale) VALUES ('ESP042', 'Lumen Games S.r.l.');
                INSERT INTO core.contratto (id, edizione, id_espositore, codice_stand, data_firma, imponibile_listino_eur,
                                            sconto_pct, imponibile_eur, rinnovo, origine)
                VALUES ('C2026-0061', 2026, 'ESP042', 'P1-C09', '2026-10-01', 7560, 0, 7560, false, 'storico');
                """);
    }

    @Test
    void aSignedContractIsSavedInCore() throws Exception {
        mvc.perform(send(contract("C2026-0101", "P1-C01", "ESP901", "Pixel Forge S.r.l.")))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/contratti/C2026-0101"))
                .andExpect(jsonPath("$.codice").value("C2026-0101"))
                .andExpect(jsonPath("$.espositore.codice").value("ESP901"))
                .andExpect(jsonPath("$.espositore.ragione_sociale").value("Pixel Forge S.r.l."))
                .andExpect(jsonPath("$.imponibile_eur").value(12175.2))
                .andExpect(jsonPath("$.righe.length()").value(3))
                .andExpect(jsonPath("$.origine").value("power_apps"));

        assertThat(scalar("SELECT origine FROM core.contratto WHERE id = 'C2026-0101'")).isEqualTo("power_apps");
        assertThat(scalar("SELECT count(*) FROM core.riga_contratto WHERE id_contratto = 'C2026-0101'")).isEqualTo("3");
        assertThat(scalar("SELECT ragione_sociale FROM core.espositore WHERE id = 'ESP901'")).isEqualTo("Pixel Forge S.r.l.");
    }

    @Test
    void aRetryWithTheSameDataAnswers200AndDuplicatesNothing() throws Exception {
        ContractRequest contract = contract("C2026-0102", "P1-C02", "ESP902", "Retro Arcade S.n.c.");
        mvc.perform(send(contract)).andExpect(status().isCreated());
        mvc.perform(send(contract))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.codice").value("C2026-0102"));

        assertThat(scalar("SELECT count(*) FROM core.contratto WHERE id = 'C2026-0102'")).isEqualTo("1");
        assertThat(scalar("SELECT count(*) FROM core.riga_contratto WHERE id_contratto = 'C2026-0102'")).isEqualTo("3");
    }

    @Test
    void theSameCodeWithDifferentDataIsAConflict() throws Exception {
        ContractRequest contract = contract("C2026-0103", "P1-C03", "ESP042", null);
        mvc.perform(send(contract)).andExpect(status().isCreated());

        ContractRequest changed = new ContractRequest(contract.code(), contract.edition(), contract.exhibitor(),
                contract.standCode(), contract.signedOn(), contract.listPrice(), contract.discount(),
                contract.netPrice(), true, contract.lines());
        mvc.perform(send(changed))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.type").value("https://arcade-milano.invalid/errori/contratto-diverso"))
                .andExpect(jsonPath("$.detail").value("Il contratto C2026-0103 esiste già con dati diversi: rinnovo."));
    }

    @Test
    void aStandAlreadySoldInTheEditionIsAConflict() throws Exception {
        mvc.perform(send(contract("C2026-0104", "P1-C09", "ESP042", null)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Stand già venduto"))
                .andExpect(jsonPath("$.detail").value(
                        "Lo stand P1-C09 ha già un contratto per l'edizione 2026 (C2026-0061)."))
                .andExpect(jsonPath("$.instance").value("/api/contratti"));
        assertThat(scalar("SELECT count(*) FROM core.contratto WHERE id = 'C2026-0104'")).isEqualTo("0");
    }

    @Test
    void unknownEditionStandAndNamelessNewExhibitorAreListed() throws Exception {
        ContractRequest c = contract("C2030-0001", "P3-Z99", "ESP903", null);
        ContractRequest wrong = new ContractRequest(c.code(), 2030, c.exhibitor(), c.standCode(), c.signedOn(),
                c.listPrice(), c.discount(), c.netPrice(), c.renewal(), c.lines());
        mvc.perform(send(wrong))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errori[0].campo").value("edizione"))
                .andExpect(jsonPath("$.errori[1].campo").value("codice_stand"))
                .andExpect(jsonPath("$.errori[2].campo").value("espositore.ragione_sociale"));
    }

    @Test
    void wrongAmountsAreRefusedBeforeWriting() throws Exception {
        ContractRequest c = contract("C2026-0105", "P1-C05", "ESP042", null);
        ContractRequest wrong = new ContractRequest(c.code(), c.edition(), c.exhibitor(), c.standCode(), c.signedOn(),
                c.listPrice(), c.discount(), new BigDecimal("12000"), c.renewal(), c.lines());
        mvc.perform(send(wrong))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.title").value("Dati non validi"))
                .andExpect(jsonPath("$.errori[0].campo").value("imponibile_eur"));
        assertThat(scalar("SELECT count(*) FROM core.contratto WHERE id = 'C2026-0105'")).isEqualTo("0");
    }

    @Test
    void anExistingExhibitorIsNotChangedByAContract() throws Exception {
        mvc.perform(send(contract("C2026-0106", "P1-C06", "ESP042", "Un altro nome S.p.A.")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.espositore.ragione_sociale").value("Lumen Games S.r.l."));
        assertThat(scalar("SELECT ragione_sociale FROM core.espositore WHERE id = 'ESP042'")).isEqualTo("Lumen Games S.r.l.");
    }

    @Test
    void parallelRetriesCreateTheContractOnce() throws Exception {
        // 5 giri da 8 invii contemporanei dello stesso contratto, con un espositore nuovo ogni volta:
        // in ogni giro un solo 201, tutti gli altri 200 (mai 409 o 500).
        ExecutorService pool = Executors.newFixedThreadPool(8);
        try {
            for (int round = 1; round <= 5; round++) {
                String code = "C2026-020" + round;
                ContractRequest contract = contract(code, "P2-D0" + round, "ESP91" + round, "Studio " + round + " S.r.l.");
                List<Future<Integer>> answers = new ArrayList<>();
                for (int i = 0; i < 8; i++) {
                    Callable<Integer> call = () -> mvc.perform(send(contract)).andReturn().getResponse().getStatus();
                    answers.add(pool.submit(call));
                }
                List<Integer> statuses = new ArrayList<>();
                for (Future<Integer> answer : answers) {
                    statuses.add(answer.get());
                }
                assertThat(statuses).as("giro %d", round).containsOnly(201, 200);
                assertThat(statuses).as("giro %d", round).filteredOn(s -> s == 201).hasSize(1);
                assertThat(scalar("SELECT count(*) FROM core.riga_contratto WHERE id_contratto = '" + code + "'"))
                        .isEqualTo("3");
            }
        } finally {
            pool.shutdown();
        }
    }

    @Test
    void theTurnstileKeyCannotWriteContracts() throws Exception {
        mvc.perform(post("/api/contratti").contextPath("/api")
                        .header(ApiKeyAuthenticationFilter.HEADER, TestCredentials.API_KEYS.get(Role.SERVIZIO_TORNELLI))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON.writeValueAsString(contract("C2026-0108", "P1-C08", "ESP042", null))))
                .andExpect(status().isForbidden());
        assertThat(scalar("SELECT count(*) FROM core.contratto WHERE id = 'C2026-0108'")).isEqualTo("0");
    }

    /** Il contratto d'esempio di openapi.yaml con codice, stand ed espositore scelti dal test. */
    private static ContractRequest contract(String code, String stand, String exhibitorCode, String companyName) {
        ContractRequest c = ContractValidatorTest.example();
        return new ContractRequest(code, c.edition(),
                new ContractRequest.Exhibitor(exhibitorCode, companyName, null, null, null),
                stand, c.signedOn(), c.listPrice(), c.discount(), c.netPrice(), c.renewal(), c.lines());
    }

    private static MockHttpServletRequestBuilder send(ContractRequest contract) {
        return post("/api/contratti").contextPath("/api")
                .header(ApiKeyAuthenticationFilter.HEADER, TestCredentials.API_KEYS.get(Role.SERVIZIO_POWER_AUTOMATE))
                .contentType(MediaType.APPLICATION_JSON)
                .content(JSON.writeValueAsString(contract));
    }
}
