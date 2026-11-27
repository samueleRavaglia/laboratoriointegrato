package it.arcade.standvisits;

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
 * POST /stand/{codice}/scansioni su un PostgreSQL vero: la scansione dell'app diventa una visita nelle viste mart
 * (quelle del portale espositori) e un contatto solo per un adulto con consenso.
 */
@SpringBootTest
@AutoConfigureMockMvc
class StandScanApiIntegrationTest extends DatabaseTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Autowired
    private MockMvc mvc;

    /** Stand P2-M01…M06 venduti a ESP940 nel 2026; P2-M09 senza espositore nel 2026. */
    @BeforeAll
    static void seed() {
        asOwner("""
                INSERT INTO core.provincia VALUES ('MI', 'Milano'), ('ND', 'Non dichiarata') ON CONFLICT DO NOTHING;
                INSERT INTO core.espositore (id, ragione_sociale) VALUES ('ESP940', 'Scansioni Test S.r.l.');
                INSERT INTO core.stand (codice, padiglione, mq, posizione, attivo_dal)
                SELECT 'P2-M0' || n, 'P2', 24, 'linea', 2026 FROM generate_series(1, 9) AS n;
                INSERT INTO core.contratto (id, edizione, id_espositore, codice_stand, data_firma, imponibile_listino_eur,
                                            sconto_pct, imponibile_eur, rinnovo, origine)
                SELECT 'C2026-094' || n, 2026, 'ESP940', 'P2-M0' || n, '2026-11-05', 8000, 0, 8000, false, 'power_apps'
                FROM generate_series(1, 6) AS n;
                """);
    }

    @Test
    void anAdultWithConsentIsAVisitAndAContact() throws Exception {
        send("P2-M01", scan("00000000-0000-4000-8000-000000000941", "2026-12-19T11:14:31+01:00", "25-34", true,
                "Visitatore.Uno@esempio.invalid"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id_scansione").value("00000000-0000-4000-8000-000000000941"))
                .andExpect(jsonPath("$.codice_stand").value("P2-M01"))
                .andExpect(jsonPath("$.minore").value(false))
                .andExpect(jsonPath("$.contatto_registrato").value(true));
        // il portale espositori legge queste viste: la scansione delle 11:14 è una visita delle 11
        assertThat(scalar("SELECT visite FROM mart.visite_stand_oraria WHERE codice_stand = 'P2-M01' "
                + "AND ora_inizio = '2026-12-19 11:00+01'")).isEqualTo("1");
        assertThat(scalar("SELECT contatti_esportabili FROM mart.contatti_stand "
                + "WHERE codice_stand = 'P2-M01' AND edizione = 2026")).isEqualTo("1");
        assertThat(scalar("SELECT count(*) FROM core.persona_contatto "
                + "WHERE email = 'visitatore.uno@esempio.invalid'")).isEqualTo("1");
    }

    @Test
    void aMinorIsCountedButTheEmailIsNeverSaved() throws Exception {
        send("P2-M02", scan("00000000-0000-4000-8000-000000000942", "2026-12-19T15:02:00+01:00", "14-17", true,
                "minore@esempio.invalid"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.minore").value(true))
                .andExpect(jsonPath("$.contatto_registrato").value(false));
        assertThat(scalar("SELECT visite FROM mart.visite_stand_oraria WHERE codice_stand = 'P2-M02' "
                + "AND ora_inizio = '2026-12-19 15:00+01'")).isEqualTo("1");
        assertThat(scalar("SELECT count(*) FROM core.persona_contatto WHERE email = 'minore@esempio.invalid'")).isEqualTo("0");
    }

    @Test
    void withoutConsentTheEmailIsDropped() throws Exception {
        send("P2-M03", scan("00000000-0000-4000-8000-000000000943", "2026-12-19T10:30:00+01:00", "35-44", false,
                "senza.consenso@esempio.invalid"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.minore").value(false))
                .andExpect(jsonPath("$.contatto_registrato").value(false));
        assertThat(scalar("SELECT count(*) FROM core.persona_contatto "
                + "WHERE email = 'senza.consenso@esempio.invalid'")).isEqualTo("0");
    }

    @Test
    void theAppSendingTheSameScanAgainAnswers200AndCountsOnce() throws Exception {
        Map<String, Object> s = scan("00000000-0000-4000-8000-000000000944", "2026-12-19T12:00:00+01:00", "18-24", true,
                "ritorno@esempio.invalid");
        send("P2-M04", s).andExpect(status().isCreated());
        send("P2-M04", s)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contatto_registrato").value(true));
        assertThat(scalar("SELECT sum(visite) FROM mart.visite_stand_oraria WHERE codice_stand = 'P2-M04'")).isEqualTo("1");
        assertThat(scalar("SELECT count(*) FROM core.contatto_stand WHERE codice_stand = 'P2-M04'")).isEqualTo("1");
    }

    @Test
    void parallelRetriesCountTheScanOnce() throws Exception {
        Map<String, Object> s = scan("00000000-0000-4000-8000-000000000945", "2026-12-19T13:00:00+01:00", "45+", true,
                "parallelo@esempio.invalid");
        ExecutorService pool = Executors.newFixedThreadPool(8);
        try {
            List<Future<Integer>> answers = new ArrayList<>();
            for (int i = 0; i < 8; i++) {
                answers.add(pool.submit(() -> send("P2-M05", s).andReturn().getResponse().getStatus()));
            }
            List<Integer> statuses = new ArrayList<>();
            for (Future<Integer> answer : answers) {
                statuses.add(answer.get());
            }
            assertThat(statuses).containsOnly(201, 200);
            assertThat(statuses).filteredOn(code -> code == 201).hasSize(1);
        } finally {
            pool.shutdown();
        }
        assertThat(scalar("SELECT sum(visite) FROM mart.visite_stand_oraria WHERE codice_stand = 'P2-M05'")).isEqualTo("1");
        assertThat(scalar("SELECT count(*) FROM core.contatto_stand WHERE codice_stand = 'P2-M05'")).isEqualTo("1");
    }

    @Test
    void theSameIdOnAnotherStandIsAnAppError() throws Exception {
        send("P2-M06", scan("00000000-0000-4000-8000-000000000946", "2026-12-19T16:00:00+01:00", "25-34", false, null))
                .andExpect(status().isCreated());
        send("P2-M01", scan("00000000-0000-4000-8000-000000000946", "2026-12-19T16:00:00+01:00", "25-34", false, null))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errori[0].campo").value("id_scansione"));
    }

    @Test
    void anUnknownStandIsNotFound() throws Exception {
        send("P9-Z99", scan("00000000-0000-4000-8000-000000000947", "2026-12-19T11:00:00+01:00", "25-34", false, null))
                .andExpect(status().isNotFound());
    }

    @Test
    void aStandWithoutAnExhibitorInTheEditionIsInvalid() throws Exception {
        send("P2-M09", scan("00000000-0000-4000-8000-000000000948", "2026-12-19T11:00:00+01:00", "25-34", false, null))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errori[0].campo").value("codice_stand"))
                .andExpect(jsonPath("$.errori[0].messaggio").value(
                        "Lo stand P2-M09 non ha un espositore nel 2026: la scansione non si può attribuire a nessuno"));
        assertThat(scalar("SELECT count(*) FROM core.visita_stand_oraria WHERE codice_stand = 'P2-M09'")).isEqualTo("0");
    }

    @Test
    void wrongFieldsAreListed() throws Exception {
        Map<String, Object> s = scan("non-un-uuid", "2026-12-19T11:00:00+01:00", "8-13", false, "non-una-email");
        s.put("provincia", "XX");
        send("P2-M01", s)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errori[*].campo").value(org.hamcrest.Matchers.contains(
                        "id_scansione", "fascia_eta", "provincia", "email")));
    }

    @Test
    void onlyTheScannerAppCanSendScans() throws Exception {
        mvc.perform(post("/api/stand/P2-M01/scansioni").contextPath("/api")
                        .header(ApiKeyAuthenticationFilter.HEADER, TestCredentials.API_KEYS.get(Role.SERVIZIO_TORNELLI))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON.writeValueAsString(
                                scan("00000000-0000-4000-8000-000000000949", "2026-12-19T11:00:00+01:00", "25-34", false, null))))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/stand/P2-M01/scansioni").contextPath("/api")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON.writeValueAsString(
                                scan("00000000-0000-4000-8000-000000000949", "2026-12-19T11:00:00+01:00", "25-34", false, null))))
                .andExpect(status().isUnauthorized());
    }

    private static Map<String, Object> scan(String id, String scannedAt, String ageBand, boolean consent, String email) {
        Map<String, Object> s = new HashMap<>();
        s.put("id_scansione", id);
        s.put("edizione", 2026);
        s.put("scansionata_il", scannedAt);
        s.put("codice_biglietto", "T26004217");
        s.put("fascia_eta", ageBand);
        s.put("provincia", "MI");
        s.put("consenso_marketing", consent);
        s.put("email", email);
        s.put("interesse", "Giochi indie");
        return s;
    }

    private ResultActions send(String standCode, Map<String, Object> scan) throws Exception {
        return mvc.perform(post("/api/stand/" + standCode + "/scansioni").contextPath("/api")
                .header(ApiKeyAuthenticationFilter.HEADER, TestCredentials.API_KEYS.get(Role.SERVIZIO_APP_SCANNER))
                .contentType(MediaType.APPLICATION_JSON)
                .content(JSON.writeValueAsString(scan)));
    }
}
