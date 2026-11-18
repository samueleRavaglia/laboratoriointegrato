package it.arcade.payments;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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
import org.springframework.test.web.servlet.ResultActions;

import it.arcade.integration.DatabaseTest;
import it.arcade.security.ApiKeyAuthenticationFilter;
import it.arcade.security.Role;
import it.arcade.security.TestCredentials;
import tools.jackson.databind.json.JsonMapper;

/**
 * POST /pagamenti su un PostgreSQL vero: pagamenti 2026 dei contratti arrivati dall'API, e mart.pagamenti_stato
 * (la vista che legge Power BI) che ne calcola subito lo stato.
 */
@SpringBootTest
@AutoConfigureMockMvc
class PaymentApiIntegrationTest extends DatabaseTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String FAR_DUE_DATE = "2099-12-01";   // scadenza futura: lo stato resta "da pagare"

    @Autowired
    private MockMvc mvc;

    /** Contratti power_apps C2026-0401…0405 e un contratto storico C2025-0410, tutti dell'espositore ESP950. */
    @BeforeAll
    static void seed() {
        asOwner("""
                INSERT INTO core.espositore (id, ragione_sociale) VALUES ('ESP950', 'Pagamenti Test S.r.l.');
                INSERT INTO core.stand (codice, padiglione, mq, posizione, attivo_dal)
                SELECT 'P2-G0' || n, 'P2', 36, 'linea', 2024 FROM generate_series(1, 6) AS n;
                INSERT INTO core.contratto (id, edizione, id_espositore, codice_stand, data_firma, imponibile_listino_eur,
                                            sconto_pct, imponibile_eur, rinnovo, origine)
                SELECT 'C2026-040' || n, 2026, 'ESP950', 'P2-G0' || n, '2026-11-05', 10000, 0, 10000, false, 'power_apps'
                FROM generate_series(1, 5) AS n;
                INSERT INTO core.contratto (id, edizione, id_espositore, codice_stand, data_firma, imponibile_listino_eur,
                                            sconto_pct, imponibile_eur, rinnovo, origine)
                VALUES ('C2025-0410', 2025, 'ESP950', 'P2-G06', '2025-10-01', 10000, 0, 10000, false, 'storico');
                """);
    }

    @Test
    void aNewPaymentIsSavedAndPowerBiSeesItsStatus() throws Exception {
        send(payment("C2026-0401", "acconto", FAR_DUE_DATE, null, 3000))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.codice_contratto").value("C2026-0401"))
                .andExpect(jsonPath("$.tipo").value("acconto"))
                .andExpect(jsonPath("$.pagato_il").doesNotExist())
                .andExpect(jsonPath("$.importo_eur").value(3000));
        assertThat(stateInMart("C2026-0401", "acconto")).isEqualTo("da pagare false");
    }

    @Test
    void whenThePaymentArrivesTheSamePaymentIsUpdated() throws Exception {
        send(payment("C2026-0402", "saldo", FAR_DUE_DATE, null, 7000)).andExpect(status().isCreated());
        send(payment("C2026-0402", "saldo", FAR_DUE_DATE, "2026-11-10", 7000))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pagato_il").value("2026-11-10"));
        assertThat(stateInMart("C2026-0402", "saldo")).isEqualTo("pagato false");
        assertThat(scalar("SELECT count(*) FROM core.pagamento WHERE id_contratto = 'C2026-0402'")).isEqualTo("1");

        // Pagamento annullato in Dataverse: si rimanda senza data e torna "da pagare"
        send(payment("C2026-0402", "saldo", FAR_DUE_DATE, null, 7000)).andExpect(status().isOk());
        assertThat(stateInMart("C2026-0402", "saldo")).isEqualTo("da pagare false");
    }

    @Test
    void anIdenticalRetryAnswers200() throws Exception {
        Map<String, Object> p = payment("C2026-0403", "acconto", FAR_DUE_DATE, null, 3000);
        send(p).andExpect(status().isCreated());
        send(p).andExpect(status().isOk()).andExpect(jsonPath("$.importo_eur").value(3000));
    }

    @Test
    void anUnknownContractIsInvalid() throws Exception {
        send(payment("C2026-0999", "acconto", FAR_DUE_DATE, null, 3000))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errori[0].campo").value("codice_contratto"))
                .andExpect(jsonPath("$.errori[0].messaggio").value("Il contratto C2026-0999 non esiste in core"));
    }

    @Test
    void aHistoricContractIsLeftToTheFileLoad() throws Exception {
        send(payment("C2025-0410", "saldo", "2025-12-01", "2025-11-20", 7000))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errori[0].messaggio").value(
                        "Il contratto C2025-0410 è storico: i suoi pagamenti arrivano dal caricamento dei file, non dall'API"));
        assertThat(scalar("SELECT count(*) FROM core.pagamento WHERE id_contratto = 'C2025-0410'")).isEqualTo("0");
    }

    @Test
    void aPaymentDatedInTheFutureIsInvalid() throws Exception {
        send(payment("C2026-0404", "acconto", FAR_DUE_DATE, "2099-01-01", 3000))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errori[0].campo").value("pagato_il"));
    }

    @Test
    void parallelRetriesCreateThePaymentOnce() throws Exception {
        Map<String, Object> p = payment("C2026-0405", "saldo", FAR_DUE_DATE, null, 7000);
        ExecutorService pool = Executors.newFixedThreadPool(8);
        try {
            List<Future<Integer>> answers = new ArrayList<>();
            for (int i = 0; i < 8; i++) {
                answers.add(pool.submit(() -> send(p).andReturn().getResponse().getStatus()));
            }
            List<Integer> statuses = new ArrayList<>();
            for (Future<Integer> answer : answers) {
                statuses.add(answer.get());
            }
            assertThat(statuses).containsOnly(201, 200);
            assertThat(statuses).filteredOn(s -> s == 201).hasSize(1);
        } finally {
            pool.shutdown();
        }
        assertThat(scalar("SELECT count(*) FROM core.pagamento WHERE id_contratto = 'C2026-0405'")).isEqualTo("1");
    }

    @Test
    void onlyPowerAutomateCanSendPayments() throws Exception {
        mvc.perform(post("/api/pagamenti").contextPath("/api")
                        .header(ApiKeyAuthenticationFilter.HEADER, TestCredentials.API_KEYS.get(Role.SERVIZIO_TORNELLI))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON.writeValueAsString(payment("C2026-0401", "saldo", FAR_DUE_DATE, null, 7000))))
                .andExpect(status().isForbidden());
    }

    /** Stato e "importo stimato" del pagamento nella vista mart.pagamenti_stato. */
    private static String stateInMart(String contract, String type) {
        return scalar("SELECT stato || ' ' || importo_stimato FROM mart.pagamenti_stato "
                + "WHERE id_contratto = '" + contract + "' AND tipo = '" + type + "'");
    }

    private static Map<String, Object> payment(String contract, String type, String dueOn, String paidOn, int amount) {
        Map<String, Object> p = new HashMap<>();
        p.put("codice_contratto", contract);
        p.put("tipo", type);
        p.put("scadenza", dueOn);
        p.put("pagato_il", paidOn);   // null = non ancora pagato
        p.put("importo_eur", amount);
        return p;
    }

    private ResultActions send(Map<String, Object> payment) throws Exception {
        return mvc.perform(post("/api/pagamenti").contextPath("/api")
                .header(ApiKeyAuthenticationFilter.HEADER, TestCredentials.API_KEYS.get(Role.SERVIZIO_POWER_AUTOMATE))
                .contentType(MediaType.APPLICATION_JSON)
                .content(JSON.writeValueAsString(payment)));
    }
}
