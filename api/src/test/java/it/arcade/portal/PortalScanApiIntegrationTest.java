package it.arcade.portal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.convention.TestBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import it.arcade.integration.DatabaseTest;
import it.arcade.security.Role;
import it.arcade.security.SecurityProperties;
import it.arcade.security.TokenService;
import it.arcade.security.UserDirectory;

/**
 * POST /portale/scansioni (POR-05) su un PostgreSQL vero. L'orologio dell'API è fermo a sabato 20/12/2025 alle 11:30,
 * il secondo giorno della fiera 2025: è il caso del simulatore durante la demo.
 *
 * <p>Dati sintetici: ESP993 ha lo stand P1-K03 nel 2026 (contratto da Power Apps); ESP994 non ha stand.
 */
@SpringBootTest
@AutoConfigureMockMvc
class PortalScanApiIntegrationTest extends DatabaseTest {

    private static final UserDirectory.RegisteredUser WITH_STAND = exhibitor("ESP993", "Gamma Arcade S.r.l.");
    private static final UserDirectory.RegisteredUser WITHOUT_STAND = exhibitor("ESP994", "Delta Senza Stand S.r.l.");

    @TestBean
    private Clock clock;

    @Autowired
    private MockMvc mvc;

    @Autowired
    private TokenService tokens;

    static Clock clock() {
        return Clock.fixed(Instant.parse("2025-12-20T10:30:00Z"), ZoneId.of("Europe/Rome"));
    }

    @BeforeAll
    static void seed() {
        asOwner("""
                INSERT INTO core.provincia VALUES ('ND', 'Non dichiarata'), ('MI', 'Milano') ON CONFLICT DO NOTHING;
                INSERT INTO core.espositore (id, ragione_sociale)
                VALUES ('ESP993', 'Gamma Arcade S.r.l.'), ('ESP994', 'Delta Senza Stand S.r.l.');
                INSERT INTO core.stand (codice, padiglione, mq, posizione, attivo_dal) VALUES ('P1-K03', 'P1', 24, 'linea', 2024);
                INSERT INTO core.contratto (id, edizione, id_espositore, codice_stand, data_firma, imponibile_listino_eur,
                                            sconto_pct, imponibile_eur, rinnovo, origine)
                VALUES ('C2026-9803', 2026, 'ESP993', 'P1-K03', '2026-11-05', 4000, 0, 4000, false, 'power_apps');
                """);
    }

    @Test
    void theVisitGoesToTheOwnStandOnTheSameFairDayOfItsEdition() throws Exception {
        // Nessuna edizione e nessuna ora: lo stand è quello del token, l'ora quella dell'API (sabato 2025, ore 11:30)
        // portata al sabato della fiera 2026, il 19/12.
        send(WITH_STAND, """
                {"id_scansione": "00000000-0000-4000-8000-000000000993", "fascia_eta": "25-34",
                 "consenso_marketing": true, "email": "gamma.visita@esempio.invalid", "provincia": "MI"}""")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.codice_stand").value("P1-K03"))
                .andExpect(jsonPath("$.minore").value(false))
                .andExpect(jsonPath("$.contatto_registrato").value(true));
        assertThat(scalar("SELECT visite FROM mart.visite_stand_oraria WHERE codice_stand = 'P1-K03' "
                + "AND ora_inizio = '2026-12-19 11:00+01'")).isEqualTo("1");
    }

    @Test
    void aMinorIsAVisitWithoutContact() throws Exception {
        send(WITH_STAND, """
                {"id_scansione": "00000000-0000-4000-8000-000000000994", "edizione": 2026,
                 "scansionata_il": "2026-12-19T15:10:00+01:00", "fascia_eta": "14-17",
                 "consenso_marketing": true, "email": "gamma.minore@esempio.invalid"}""")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.minore").value(true))
                .andExpect(jsonPath("$.contatto_registrato").value(false));
        assertThat(scalar("SELECT count(*) FROM core.persona_contatto WHERE email = 'gamma.minore@esempio.invalid'"))
                .isEqualTo("0");
    }

    @Test
    void wrongFieldsAreListed() throws Exception {
        send(WITH_STAND, """
                {"id_scansione": "00000000-0000-4000-8000-000000000995", "fascia_eta": "99+"}""")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errori[*].campo").isArray());
    }

    @Test
    void anExhibitorWithoutStandCannotScan() throws Exception {
        send(WITHOUT_STAND, """
                {"id_scansione": "00000000-0000-4000-8000-000000000996", "fascia_eta": "25-34", "consenso_marketing": false}""")
                .andExpect(status().isNotFound());
    }

    private ResultActions send(UserDirectory.RegisteredUser user, String body) throws Exception {
        return mvc.perform(post("/api/portale/scansioni").contextPath("/api")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokens.issue(user).token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private static UserDirectory.RegisteredUser exhibitor(String code, String name) {
        return new UserDirectory.RegisteredUser(code, Role.ESPOSITORE, new SecurityProperties.Exhibitor(code, name), "");
    }
}
