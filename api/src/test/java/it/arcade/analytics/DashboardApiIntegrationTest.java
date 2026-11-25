package it.arcade.analytics;

import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import it.arcade.integration.DatabaseTest;
import it.arcade.security.Role;
import it.arcade.security.TestCredentials;
import it.arcade.security.TokenService;
import it.arcade.security.UserDirectory;

/**
 * GET /cruscotto/* su un PostgreSQL vero (F-18): i numeri devono essere quelli delle viste mart.
 *
 * <p>Giorno di prova: domenica 21/12/2025 (giorno 3), confrontato con domenica 22/12/2024. Gli altri test non
 * usano questi giorni. L'orologio è fermo alle 10:45 del 21/12/2025, così "adesso" è sempre lo stesso.
 *
 * <p>Letture registrate con core.registra_lettura(), come fanno il caricamento e POST /varchi/letture:
 * - 2025, P1-Nord: TF18001 alle 10:00 (valido), di nuovo alle 10:00:05 (doppia lettura), respinto alle 10:40 (antipassback)
 * - 2025, P1-Sud: TF18002 alle 10:05; P2-Ovest: TF18003 alle 10:20; P3-Est: nessuno
 * - 2024, P1-Nord: TF18004 alle 10:10
 */
@SpringBootTest
@AutoConfigureMockMvc
class DashboardApiIntegrationTest extends DatabaseTest {

    @TestConfiguration
    static class FixedClock {
        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(Instant.parse("2025-12-21T09:45:00Z"), ZoneId.of("Europe/Rome"));   // 10:45 a Roma
        }
    }

    @Autowired
    private MockMvc mvc;

    @Autowired
    private TokenService tokens;

    @Autowired
    private UserDirectory users;

    @BeforeAll
    static void seed() {
        asOwner("""
                INSERT INTO core.provincia VALUES ('ND', 'Non dichiarata') ON CONFLICT DO NOTHING;
                INSERT INTO core.tipo_biglietto VALUES ('TEST') ON CONFLICT DO NOTHING;
                INSERT INTO core.biglietto (id, id_ordine, edizione, acquistato_il, canale, tipo_biglietto, prezzo_eur,
                                            persone, fascia_eta, provincia, sorgente)
                VALUES ('TF18001', 'OF18', 2025, '2025-12-01 10:00+01', 'Online', 'TEST', 20, 1, 'ND', 'ND', 'test'),
                       ('TF18002', 'OF18', 2025, '2025-12-01 10:00+01', 'Online', 'TEST', 20, 1, 'ND', 'ND', 'test'),
                       ('TF18003', 'OF18', 2025, '2025-12-01 10:00+01', 'Online', 'TEST', 20, 1, 'ND', 'ND', 'test'),
                       ('TF18004', 'OF18', 2024, '2024-12-01 10:00+01', 'Online', 'TEST', 20, 1, 'ND', 'ND', 'test');
                SELECT core.registra_lettura(2025::smallint, 'TF18001', 'P1-Nord', '2025-12-21 10:00:00+01', true, 'test');
                SELECT core.registra_lettura(2025::smallint, 'TF18001', 'P1-Nord', '2025-12-21 10:00:05+01', true, 'test');
                SELECT core.registra_lettura(2025::smallint, 'TF18002', 'P1-Sud', '2025-12-21 10:05:00+01', true, 'test');
                SELECT core.registra_lettura(2025::smallint, 'TF18003', 'P2-Ovest', '2025-12-21 10:20:00+01', true, 'test');
                SELECT core.registra_lettura(2025::smallint, 'TF18001', 'P1-Sud', '2025-12-21 10:40:00+01', false, 'test');
                SELECT core.registra_lettura(2024::smallint, 'TF18004', 'P1-Nord', '2024-12-22 10:10:00+01', true, 'test');
                """);
    }

    private MockHttpServletRequestBuilder asStaff(MockHttpServletRequestBuilder request) {
        return TestCredentials.as(Role.STAFF, request, tokens, users);
    }

    @Test
    void summaryNowCountsWhatTheViewsCount() throws Exception {
        mvc.perform(asStaff(get("/cruscotto/riepilogo")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.edizione").value(2025))
                .andExpect(jsonPath("$.data").value("2025-12-21"))
                .andExpect(jsonPath("$.giorno_fiera").value(3))
                // presenza stimata alle 10:45: i tre ingressi validi (la doppia lettura non conta)
                .andExpect(jsonPath("$.presenza_stimata.valore").value(3))
                .andExpect(jsonPath("$.presenza_stimata.permanenza_minuti").value(240))
                .andExpect(jsonPath("$.presenza_stimata.istante").value("2025-12-21T10:45:00+01:00"))
                // 2024 alla stessa ora: 1 presente -> +200%
                .andExpect(jsonPath("$.presenza_stimata.confronto_anno_prima_pct").value(200.0))
                .andExpect(jsonPath("$.ingressi_oggi.valore").value(3))
                .andExpect(jsonPath("$.ingressi_oggi.confronto_anno_prima_pct").value(200.0))
                .andExpect(jsonPath("$.padiglioni.length()").value(3))
                .andExpect(jsonPath("$.padiglioni[0].codice").value("P1"))
                .andExpect(jsonPath("$.padiglioni[0].nome").value("Console & PC"))
                .andExpect(jsonPath("$.padiglioni[0].presenza_stimata").value(2))
                .andExpect(jsonPath("$.padiglioni[0].ingressi_oggi").value(2))
                .andExpect(jsonPath("$.padiglioni[0].varchi[0].codice").value("P1-Nord"))
                .andExpect(jsonPath("$.padiglioni[0].varchi[0].ingressi_ultima_ora").value(1))
                .andExpect(jsonPath("$.padiglioni[0].varchi[0].ultimo_passaggio_il").value("2025-12-21T10:00:00+01:00"))
                // l'ultimo quarto d'ora chiuso (10:30-10:45) è a 0 ovunque: nessun varco risulta fermo
                .andExpect(jsonPath("$.padiglioni[0].varchi[0].fermo").value(false))
                .andExpect(jsonPath("$.padiglioni[2].codice").value("P3"))
                .andExpect(jsonPath("$.padiglioni[2].varchi[0].ingressi_ultima_ora").value(0))
                .andExpect(jsonPath("$.padiglioni[2].varchi[0].ultimo_passaggio_il").value(nullValue()))
                .andExpect(jsonPath("$.sicurezza.ora").value(10))
                .andExpect(jsonPath("$.sicurezza.antipassback").value(1))
                .andExpect(jsonPath("$.sicurezza.codice_sconosciuto").value(0));
    }

    @Test
    void aPastDayShowsTheFinalNumbers() throws Exception {
        // 22/12/2024 non è oggi: riferimento alla chiusura (19:00), quando la stima delle 4 ore è tornata a 0
        mvc.perform(asStaff(get("/cruscotto/riepilogo").param("data", "2024-12-22")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.edizione").value(2024))
                .andExpect(jsonPath("$.aggiornato_il").value("2024-12-22T19:00:00+01:00"))
                .andExpect(jsonPath("$.ingressi_oggi.valore").value(1))
                .andExpect(jsonPath("$.ingressi_oggi.confronto_anno_prima_pct").value(nullValue()))
                .andExpect(jsonPath("$.presenza_stimata.valore").value(0));
    }

    @Test
    void aDayWithoutTheFairAnswersWithZeros() throws Exception {
        // 25/11/2025 non è un giorno di fiera: nessun dato, ma una risposta valida (prima o dopo l'evento)
        mvc.perform(asStaff(get("/cruscotto/riepilogo").param("data", "2025-11-25")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.giorno_fiera").value(nullValue()))
                .andExpect(jsonPath("$.presenza_stimata.valore").value(0))
                .andExpect(jsonPath("$.ingressi_oggi.valore").value(0))
                .andExpect(jsonPath("$.padiglioni.length()").value(0));
        mvc.perform(asStaff(get("/cruscotto/ingressi-orari").param("data", "2025-11-25")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data_confronto").value(nullValue()))
                .andExpect(jsonPath("$.ore.length()").value(0));
    }

    @Test
    void hourlyEntriesStopAtTheCurrentHour() throws Exception {
        mvc.perform(asStaff(get("/cruscotto/ingressi-orari")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").value("2025-12-21"))
                .andExpect(jsonPath("$.data_confronto").value("2024-12-22"))
                .andExpect(jsonPath("$.ore[0].ora").value(9))
                .andExpect(jsonPath("$.ore[0].oggi").value(0))
                .andExpect(jsonPath("$.ore[0].completa").value(true))
                .andExpect(jsonPath("$.ore[1].ora").value(10))
                .andExpect(jsonPath("$.ore[1].oggi").value(3))
                .andExpect(jsonPath("$.ore[1].anno_prima").value(1))
                .andExpect(jsonPath("$.ore[1].completa").value(false))
                .andExpect(jsonPath("$.ore[2].ora").value(11))
                .andExpect(jsonPath("$.ore[2].oggi").value(nullValue()))
                .andExpect(jsonPath("$.ore[2].anno_prima").value(0));
    }

    @Test
    void topStandsIsEmptyWithoutScans() throws Exception {
        mvc.perform(asStaff(get("/cruscotto/stand")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.finestra_minuti").value(60))
                .andExpect(jsonPath("$.stand.length()").value(0));
    }

    @Test
    void invalidParametersAre422() throws Exception {
        mvc.perform(asStaff(get("/cruscotto/stand").param("limite", "50")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errori[0].campo").value("limite"));
        mvc.perform(asStaff(get("/cruscotto/riepilogo").param("edizione", "2019")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errori[0].campo").value("edizione"));
    }

    @Test
    void responsesAreNoLongerExamples() throws Exception {
        mvc.perform(asStaff(get("/cruscotto/riepilogo")))
                .andExpect(result -> {
                    if (result.getResponse().getHeader("X-Arcade-Esempio") != null) {
                        throw new AssertionError("Il riepilogo risponde ancora con l'esempio dello scheletro");
                    }
                });
    }
}
