package it.arcade.portal;

import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import it.arcade.integration.DatabaseTest;
import it.arcade.security.Role;
import it.arcade.security.SecurityProperties;
import it.arcade.security.TestCredentials;
import it.arcade.security.TokenService;
import it.arcade.security.UserDirectory;

/**
 * GET /portale/* su un PostgreSQL vero (POR-07): ogni espositore vede solo il proprio stand, con le tutele di POR-08.
 *
 * <p>Dati sintetici, padiglione P1:
 * - ESP991 (A): stand P1-K01 nel 2024 (senza scanner) e nel 2025; visite il 19/12/2025 alle 10 (10) e alle 11 (20),
 *   il 20/12/2025 alle 10 (5); tre contatti 2025: uno esportabile, uno di un minore con consenso, uno senza consenso.
 * - ESP992 (B): stand P1-K02 nel 2025; 100 visite il 19/12/2025 alle 10.
 */
@SpringBootTest
@AutoConfigureMockMvc
class PortalApiIntegrationTest extends DatabaseTest {

    private static final UserDirectory.RegisteredUser A = exhibitor("ESP991", "Alfa Giochi S.r.l.");
    private static final UserDirectory.RegisteredUser B = exhibitor("ESP992", "Beta Retro S.r.l.");

    @Autowired
    private MockMvc mvc;

    @Autowired
    private TokenService tokens;

    @Autowired
    private UserDirectory users;

    @BeforeAll
    static void seed() {
        asOwner("""
                INSERT INTO core.provincia VALUES ('ND', 'Non dichiarata'), ('MI', 'Milano') ON CONFLICT DO NOTHING;
                INSERT INTO core.espositore (id, ragione_sociale) VALUES ('ESP991', 'Alfa Giochi S.r.l.'), ('ESP992', 'Beta Retro S.r.l.');
                INSERT INTO core.stand (codice, padiglione, mq, posizione, attivo_dal)
                VALUES ('P1-K01', 'P1', 24, 'angolo', 2024), ('P1-K02', 'P1', 16, 'linea', 2024);
                INSERT INTO core.contratto (id, edizione, id_espositore, codice_stand, data_firma, imponibile_listino_eur,
                                            sconto_pct, imponibile_eur, rinnovo, origine)
                VALUES ('C2024-9801', 2024, 'ESP991', 'P1-K01', '2024-06-01', 4000, 0, 4000, false, 'storico'),
                       ('C2025-9801', 2025, 'ESP991', 'P1-K01', '2025-06-01', 4000, 0, 4000, true, 'storico'),
                       ('C2025-9802', 2025, 'ESP992', 'P1-K02', '2025-06-01', 3000, 0, 3000, false, 'storico');
                INSERT INTO core.visita_stand_oraria (codice_stand, edizione, ora_inizio, scansioni, sorgente)
                VALUES ('P1-K01', 2025, '2025-12-19 10:00+01', 10, 'test'),
                       ('P1-K01', 2025, '2025-12-19 11:00+01', 20, 'test'),
                       ('P1-K01', 2025, '2025-12-20 10:00+01', 5, 'test'),
                       ('P1-K02', 2025, '2025-12-19 10:00+01', 100, 'test');
                INSERT INTO core.persona_contatto (email)
                VALUES ('pk1@test.invalid'), ('pk2@test.invalid'), ('pk3@test.invalid');
                INSERT INTO core.contatto_stand (id, codice_stand, edizione, id_espositore, id_persona, raccolto_il, fascia_eta,
                                                 provincia, consenso_marketing, interesse, sorgente)
                SELECT 'LK' || n, 'P1-K01', 2025, 'ESP991', p.id, '2025-12-19 12:00+01', f, 'MI', c, 'evento', 'test'
                FROM (VALUES (1, '25-34', true), (2, '14-17', true), (3, '18-24', false)) AS v(n, f, c)
                JOIN core.persona_contatto p ON p.email = 'pk' || n || '@test.invalid';
                """);
    }

    private static UserDirectory.RegisteredUser exhibitor(String code, String name) {
        return new UserDirectory.RegisteredUser(code, Role.ESPOSITORE, new SecurityProperties.Exhibitor(code, name), "");
    }

    private MockHttpServletRequestBuilder as(UserDirectory.RegisteredUser user, MockHttpServletRequestBuilder request) {
        return request.header(HttpHeaders.AUTHORIZATION, "Bearer " + tokens.issue(user).token());
    }

    @Test
    void withoutAnEditionTheLatestStandIsShown() throws Exception {
        mvc.perform(as(A, get("/portale/stand")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.edizione").value(2025))
                .andExpect(jsonPath("$.espositore.codice").value("ESP991"))
                .andExpect(jsonPath("$.espositore.ragione_sociale").value("Alfa Giochi S.r.l."))
                .andExpect(jsonPath("$.stand.codice").value("P1-K01"))
                .andExpect(jsonPath("$.stand.padiglione").value("P1"))
                .andExpect(jsonPath("$.stand.mq").value(24))
                .andExpect(jsonPath("$.stand.posizione").value("angolo"))
                .andExpect(jsonPath("$.con_scanner").value(true));

        mvc.perform(as(A, get("/portale/stand").param("edizione", "2024")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.edizione").value(2024))
                .andExpect(jsonPath("$.con_scanner").value(false));
    }

    @Test
    void visitsAreSumsOfTheHourlyRowsAndMissingHoursStayNull() throws Exception {
        mvc.perform(as(A, get("/portale/visite").param("edizione", "2025")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.codice_stand").value("P1-K01"))
                .andExpect(jsonPath("$.totale").value(35))
                .andExpect(jsonPath("$.per_giorno[0].data").value("2025-12-19"))
                .andExpect(jsonPath("$.per_giorno[0].visite").value(30))
                .andExpect(jsonPath("$.per_giorno[1].visite").value(5))
                .andExpect(jsonPath("$.per_giorno[2].visite").value(nullValue()))       // 21/12: nessun dato, non zero
                .andExpect(jsonPath("$.per_ora.length()").value(30))                    // 3 giorni x 10 ore
                .andExpect(jsonPath("$.per_ora[0].ora").value(9))
                .andExpect(jsonPath("$.per_ora[0].visite").value(nullValue()))
                .andExpect(jsonPath("$.per_ora[1].visite").value(10));
    }

    @Test
    void anExhibitorNeverSeesAnotherOne() throws Exception {
        mvc.perform(as(B, get("/portale/visite")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.codice_stand").value("P1-K02"))
                .andExpect(jsonPath("$.totale").value(100));
        // B non ha contatti: non vede quelli di A, e non c'è un parametro per chiederli
        mvc.perform(as(B, get("/portale/contatti").param("codice_stand", "P1-K01")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.codice_stand").value("P1-K02"))
                .andExpect(jsonPath("$.raccolti").value(0))
                .andExpect(jsonPath("$.profilo.length()").value(0));
    }

    @Test
    void thePavilionAverageIsHiddenWhenTheSampleIsTooSmall() throws Exception {
        // Alle 10 del 19/12 hanno dati solo 2 stand di P1, sotto min_stand_confronto (5): una media rivelerebbe B
        mvc.perform(as(A, get("/portale/confronto-padiglione").param("edizione", "2025")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.padiglione").value("P1"))
                .andExpect(jsonPath("$.per_ora[1].ora").value(10))
                .andExpect(jsonPath("$.per_ora[1].visite").value(10))
                .andExpect(jsonPath("$.per_ora[1].stand_nel_campione").value(2))
                .andExpect(jsonPath("$.per_ora[*].media_padiglione", everyItem(is(nullValue()))));
    }

    @Test
    void contactsAreOnlyAggregatedWithTheProtections() throws Exception {
        mvc.perform(as(A, get("/portale/contatti").param("edizione", "2025")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.raccolti").value(3))
                .andExpect(jsonPath("$.esportabili").value(1))      // il minore e il senza consenso no (A18, A19)
                .andExpect(jsonPath("$.minori").value(1))
                .andExpect(jsonPath("$.senza_consenso").value(1))
                // tre contatti in tutto: ogni cella è sotto soglia (10), quindi "altre" oscurata (A20)
                .andExpect(jsonPath("$.profilo[*].oscurato", everyItem(is(true))))
                .andExpect(jsonPath("$.profilo[*].contatti", everyItem(is(nullValue()))))
                .andExpect(jsonPath("$..email").doesNotExist());
    }

    @Test
    void theSummaryComesFromTheMartViewAndKeepsMissingDataNull() throws Exception {
        // A nel 2025: 35 visite, ora migliore il 19/12 alle 11; nel 2024 niente scanner, quindi nessun confronto
        mvc.perform(as(A, get("/portale/riepilogo")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.edizione").value(2025))
                .andExpect(jsonPath("$.visite").value(35))
                .andExpect(jsonPath("$.visite_anno_prima").value(nullValue()))
                .andExpect(jsonPath("$.differenza_pct").value(nullValue()))
                .andExpect(jsonPath("$.momento_migliore.data").value("2025-12-19"))
                .andExpect(jsonPath("$.momento_migliore.ora").value(11))
                .andExpect(jsonPath("$.momento_migliore.visite").value(20))
                .andExpect(jsonPath("$.contatti_esportabili").value(1))
                .andExpect(jsonPath("$.rinnovo.prelazione").value(true))
                .andExpect(jsonPath("$.rinnovo.scadenza_prelazione").value(nullValue()));

        mvc.perform(as(A, get("/portale/riepilogo").param("edizione", "2024")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.visite").value(nullValue()))
                .andExpect(jsonPath("$.momento_migliore").value(nullValue()))
                .andExpect(jsonPath("$.rinnovo.prelazione").value(false));   // ha già il contratto 2025

        // B vede solo il suo, e lo staff non entra
        mvc.perform(as(B, get("/portale/riepilogo")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.visite").value(100));
        mvc.perform(TestCredentials.as(Role.STAFF, get("/portale/riepilogo"), tokens, users))
                .andExpect(status().isForbidden());
    }

    @Test
    void errorsFollowTheContract() throws Exception {
        mvc.perform(as(A, get("/portale/stand").param("edizione", "2026")))
                .andExpect(status().isNotFound());
        mvc.perform(as(A, get("/portale/visite").param("edizione", "2019")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errori[0].campo").value("edizione"));
        mvc.perform(TestCredentials.as(Role.STAFF, get("/portale/stand"), tokens, users))
                .andExpect(status().isForbidden());
    }
}
