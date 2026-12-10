package it.arcade.gates;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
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
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import it.arcade.integration.DatabaseTest;
import it.arcade.security.ApiKeyAuthenticationFilter;
import it.arcade.security.Role;
import it.arcade.security.TestCredentials;
import tools.jackson.databind.json.JsonMapper;

/**
 * POST /varchi/letture su un PostgreSQL vero: la classificazione deve essere quella di core.registra_lettura(),
 * la stessa del caricamento dai file. Ogni test usa codici biglietto diversi.
 */
@SpringBootTest
@AutoConfigureMockMvc
@RecordApplicationEvents
class GateReadingApiIntegrationTest extends DatabaseTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String T0 = "2026-12-19T11:42:03+01:00";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ApplicationEvents events;

    /** Biglietti 2026 venduti T269001…T269009 (dati sintetici, come in db/tests/t003). */
    @BeforeAll
    static void seed() {
        asOwner("""
                INSERT INTO core.provincia VALUES ('ND', 'Non dichiarata') ON CONFLICT DO NOTHING;
                INSERT INTO core.tipo_biglietto VALUES ('TEST') ON CONFLICT DO NOTHING;
                INSERT INTO core.biglietto (id, id_ordine, edizione, acquistato_il, canale, tipo_biglietto, prezzo_eur,
                                            persone, fascia_eta, provincia, sorgente)
                SELECT 'T26900' || n, 'OTEST', 2026, '2026-11-01 10:00+01', 'Online', 'TEST', 20, 1, 'ND', 'ND', 'test'
                FROM generate_series(1, 9) AS n;
                INSERT INTO core.tipo_biglietto VALUES ('ABB3') ON CONFLICT DO NOTHING;
                INSERT INTO core.tipo_biglietto_nome VALUES (2026, 'Abbonamento 3 giorni', 'ABB3') ON CONFLICT DO NOTHING;
                INSERT INTO core.biglietto (id, id_ordine, edizione, acquistato_il, canale, tipo_biglietto, giorno_valido,
                                            prezzo_eur, persone, fascia_eta, provincia, sorgente)
                VALUES ('T269010', 'OTEST', 2026, '2026-11-01 10:00+01', 'Online', 'ABB3', NULL, 45, 1, 'ND', 'ND', 'test'),
                       ('T269011', 'OTEST', 2026, '2026-11-01 10:00+01', 'Online', 'TEST', '2026-12-19', 20, 4, 'ND', 'ND', 'test');
                """);
    }

    @Test
    void eachValidReadingComesBackWithItsTicketInOrderOfSending() throws Exception {
        mvc.perform(send(
                        reading("T269010", "P1-Nord", "2026-12-19T12:00:00+01:00", true),  // abbonamento
                        reading("TFALSO10", "P1-Nord", "2026-12-19T11:00:00+01:00", true), // prima nel tempo, mai venduto
                        reading("T269011", "P1-Sud", "2026-12-19T12:00:00+01:00", true)))  // un giorno, 4 persone
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.letture.length()").value(3))
                .andExpect(jsonPath("$.letture[0].codice_biglietto").value("T269010"))
                .andExpect(jsonPath("$.letture[0].stato").value("valido"))
                .andExpect(jsonPath("$.letture[0].tipo").value("ABB3"))
                .andExpect(jsonPath("$.letture[0].nome_tipo").value("Abbonamento 3 giorni"))
                .andExpect(jsonPath("$.letture[0].validita").value("Tutti i giorni"))
                .andExpect(jsonPath("$.letture[0].durata").value("3 giorni"))
                .andExpect(jsonPath("$.letture[1].codice_biglietto").value("TFALSO10"))
                .andExpect(jsonPath("$.letture[1].stato").value("codice_sconosciuto"))
                .andExpect(jsonPath("$.letture[1].tipo").doesNotExist())
                .andExpect(jsonPath("$.letture[2].nome_tipo").value("TEST"))
                .andExpect(jsonPath("$.letture[2].validita").value("19/12/2026"))
                .andExpect(jsonPath("$.letture[2].durata").value("1 giorno"))
                .andExpect(jsonPath("$.letture[2].persone").value(4));
    }

    @Test
    void readingsAreClassifiedLikeTheFileLoad() throws Exception {
        mvc.perform(send(
                        reading("T269001", "P1-Nord", T0, true),                          // valido
                        reading("T269001", "P1-Nord", "2026-12-19T11:42:08+01:00", true),  // 5 s dopo: doppia lettura
                        reading("T269001", "P1-Sud", "2026-12-19T11:45:00+01:00", false),  // respinto dopo l'ingresso
                        reading("TFALSO01", "P1-Nord", T0, true),                         // mai venduto
                        reading("T269002", "P2-Ovest", T0, false)))                       // respinto, mai entrato
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ricevute").value(5))
                .andExpect(jsonPath("$.registrate").value(5))
                .andExpect(jsonPath("$.gia_presenti").value(0))
                .andExpect(jsonPath("$.per_stato.valido").value(1))
                .andExpect(jsonPath("$.per_stato.doppia_lettura").value(1))
                .andExpect(jsonPath("$.per_stato.antipassback").value(1))
                .andExpect(jsonPath("$.per_stato.codice_sconosciuto").value(1))
                .andExpect(jsonPath("$.per_stato.respinto").value(1))
                .andExpect(jsonPath("$.scarti.length()").value(0));

        assertThat(scalar("SELECT count(*) FROM core.ingresso WHERE sorgente = 'api' AND codice_biglietto IN "
                + "('T269001', 'TFALSO01', 'T269002')")).isEqualTo("5");
        // Le anomalie A10, A11, A12 le scrive la funzione in qualita, dove l'API non ha permessi diretti.
        assertThat(scalar("SELECT string_agg(codice, ',' ORDER BY codice) FROM qualita.anomalia "
                + "WHERE sorgente = 'api' AND chiave IN ('T269001', 'TFALSO01')")).isEqualTo("A10,A11,A12");
    }

    @Test
    void aRetryOfTheSameBlockCountsNothingTwice() throws Exception {
        MockHttpServletRequestBuilder[] twice = {
                send(reading("T269003", "P1-Nord", T0, true), reading("T269004", "P1-Sud", T0, true)),
                send(reading("T269003", "P1-Nord", T0, true), reading("T269004", "P1-Sud", T0, true))};
        mvc.perform(twice[0]).andExpect(jsonPath("$.registrate").value(2));
        mvc.perform(twice[1])
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.registrate").value(0))
                .andExpect(jsonPath("$.gia_presenti").value(2))
                .andExpect(jsonPath("$.per_stato.valido").value(0));
        assertThat(scalar("SELECT count(*) FROM core.ingresso WHERE codice_biglietto IN ('T269003', 'T269004')"))
                .isEqualTo("2");
    }

    @Test
    void aBlockIsProcessedInTimeOrder() throws Exception {
        // Il simulatore manda prima la lettura delle 11:42:08 e poi quella delle 11:42:03: conta l'istante, non l'ordine.
        mvc.perform(send(
                        reading("T269005", "P1-Nord", "2026-12-19T11:42:08+01:00", true),
                        reading("T269005", "P1-Nord", T0, true)))
                .andExpect(jsonPath("$.per_stato.valido").value(1))
                .andExpect(jsonPath("$.per_stato.doppia_lettura").value(1));
        assertThat(scalar("SELECT stato FROM core.ingresso WHERE codice_biglietto = 'T269005' ORDER BY letto_il LIMIT 1"))
                .isEqualTo("valido");
    }

    @Test
    void wrongReadingsAreRejectedOneByOneAndTheOthersAreSaved() throws Exception {
        mvc.perform(send(
                        reading("T269006", "P1-Nord", T0, true),
                        reading("T269006", "P4-Nord", T0, true),
                        reading("T269006", "P1-Nord", "ieri alle 11", true),
                        Map.of("edizione", 2026, "codice_biglietto", "T269006", "varco", "P1-Nord", "letto_il", T0)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ricevute").value(4))
                .andExpect(jsonPath("$.registrate").value(1))
                .andExpect(jsonPath("$.scarti.length()").value(3))
                .andExpect(jsonPath("$.scarti[0].indice").value(1))
                .andExpect(jsonPath("$.scarti[0].errori[0].campo").value("varco"))
                .andExpect(jsonPath("$.scarti[0].errori[0].messaggio").value("Valore non ammesso: P4-Nord"))
                .andExpect(jsonPath("$.scarti[1].indice").value(2))
                .andExpect(jsonPath("$.scarti[1].errori[0].campo").value("letto_il"))
                .andExpect(jsonPath("$.scarti[2].indice").value(3))
                .andExpect(jsonPath("$.scarti[2].errori[0].campo").value("esito_varco"));
    }

    @Test
    void aWrongBodyIsRefusedWhole() throws Exception {
        mvc.perform(raw("{}")).andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errori[0].campo").value("letture"));
        mvc.perform(raw("{\"letture\": []}")).andExpect(status().isUnprocessableContent());

        List<Object> tooMany = new ArrayList<>();
        for (int i = 0; i < 501; i++) {
            tooMany.add(reading("T269007", "P1-Nord", T0, true));
        }
        mvc.perform(raw(JSON.writeValueAsString(Map.of("letture", tooMany))))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errori[0].messaggio").value("Al massimo 500 letture per chiamata, ricevute 501"));
    }

    @Test
    void aReadingWithoutTimeIsRegisteredAtTheApiTime() throws Exception {
        // L'app dei varchi in Power Apps non manda letto_il: vale l'ora dell'API (FairClock, qui senza simulazione).
        mvc.perform(raw("""
                        {"letture": [{"edizione": 2026, "codice_biglietto": "T269007", "varco": "P1-Nord",
                                      "letto_il": "", "esito_varco": true}]}"""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.registrate").value(1))
                .andExpect(jsonPath("$.per_stato.valido").value(1))
                .andExpect(jsonPath("$.scarti.length()").value(0));
        assertThat(scalar("SELECT abs(extract(epoch FROM now() - letto_il)) < 60 FROM core.ingresso "
                + "WHERE codice_biglietto = 'T269007'")).isEqualTo("t");
    }

    @Test
    void theDashboardViewSeesTheReadingRightAway() throws Exception {
        String before = scalar(quarterHour());
        mvc.perform(send(reading("T269008", "P3-Est", "2026-12-20T15:31:00+01:00", true)))
                .andExpect(jsonPath("$.per_stato.valido").value(1));
        assertThat(Integer.parseInt(scalar(quarterHour()))).isEqualTo(Integer.parseInt(before) + 1);
    }

    @Test
    void parallelRetriesRegisterTheReadingOnce() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(4);
        try {
            List<Future<String>> answers = new ArrayList<>();
            for (int i = 0; i < 4; i++) {
                answers.add(pool.submit(() -> mvc.perform(send(reading("T269009", "P1-Nord", T0, true)))
                        .andReturn().getResponse().getContentAsString()));
            }
            int registered = 0;
            for (Future<String> answer : answers) {
                registered += JSON.readTree(answer.get()).get("registrate").intValue();
            }
            assertThat(registered).isEqualTo(1);
        } finally {
            pool.shutdown();
        }
        assertThat(scalar("SELECT count(*) FROM core.ingresso WHERE codice_biglietto = 'T269009'")).isEqualTo("1");
    }

    @Test
    void newReadingsTellTheLiveDashboardAndRetriesDoNot() throws Exception {
        // STF-08: dopo il commit di letture nuove parte l'evento per il cruscotto in diretta; un nuovo tentativo no.
        MockHttpServletRequestBuilder twice = send(reading("T269001", "P2-Ovest", "2026-12-20T10:00:00+01:00", true));
        mvc.perform(twice).andExpect(jsonPath("$.registrate").value(1));
        assertThat(events.stream(GateReadingsRegistered.class)).extracting(GateReadingsRegistered::registered).containsExactly(1);

        events.clear();
        mvc.perform(send(reading("T269001", "P2-Ovest", "2026-12-20T10:00:00+01:00", true)))
                .andExpect(jsonPath("$.gia_presenti").value(1));
        assertThat(events.stream(GateReadingsRegistered.class)).isEmpty();
    }

    @Test
    void onlyTheTurnstileKeyCanSendReadings() throws Exception {
        mvc.perform(post("/api/varchi/letture").contextPath("/api")
                        .header(ApiKeyAuthenticationFilter.HEADER, TestCredentials.API_KEYS.get(Role.SERVIZIO_POWER_AUTOMATE))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON.writeValueAsString(Map.of("letture", List.of(reading("T269001", "P1-Nord", T0, true))))))
                .andExpect(status().isForbidden());
    }

    /** Ingressi del varco P3-Est nel quarto d'ora 15:30 del 20/12/2026, dalla vista del cruscotto. */
    private static String quarterHour() {
        return "SELECT ingressi FROM mart.ingressi_quarto_ora WHERE varco = 'P3-Est' "
                + "AND inizio = timestamptz '2026-12-20 15:30:00+01'";
    }

    private static Map<String, Object> reading(String ticket, String gate, String readAt, boolean passed) {
        return Map.of("edizione", 2026, "codice_biglietto", ticket, "varco", gate, "letto_il", readAt, "esito_varco", passed);
    }

    @SafeVarargs
    private static MockHttpServletRequestBuilder send(Map<String, Object>... readings) {
        return raw(JSON.writeValueAsString(Map.of("letture", List.of(readings))));
    }

    private static MockHttpServletRequestBuilder raw(String body) {
        return post("/api/varchi/letture").contextPath("/api")
                .header(ApiKeyAuthenticationFilter.HEADER, TestCredentials.API_KEYS.get(Role.SERVIZIO_TORNELLI))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body);
    }
}
