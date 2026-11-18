package it.arcade.contacts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.Year;
import java.time.ZoneId;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import it.arcade.integration.DatabaseTest;
import it.arcade.security.ApiKeyAuthenticationFilter;
import it.arcade.security.Role;
import it.arcade.security.SecurityProperties;
import it.arcade.security.TestCredentials;
import it.arcade.security.TokenService;
import it.arcade.security.UserDirectory;

/**
 * GET /portale/contatti/export su un PostgreSQL vero (POR-09).
 * Stand P3-K01 di ESP971 (A): 3 adulti con consenso (uno con un "interesse" scritto come formula), 1 adulto senza
 * consenso, 1 di 14-17 con consenso. Stand P3-K02 di ESP972 (B): 2 adulti con consenso. ESP973 non ha stand.
 */
@SpringBootTest
@AutoConfigureMockMvc
class ContactExportIntegrationTest extends DatabaseTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private TokenService tokens;

    @Autowired
    private UserDirectory users;

    @BeforeAll
    static void seed() {
        asOwner("""
                INSERT INTO core.provincia VALUES ('MI', 'Milano'), ('TO', 'Torino') ON CONFLICT DO NOTHING;
                INSERT INTO core.espositore (id, ragione_sociale)
                VALUES ('ESP971', 'Export A S.r.l.'), ('ESP972', 'Export B S.r.l.'), ('ESP973', 'Senza Stand S.r.l.');
                INSERT INTO core.stand (codice, padiglione, mq, posizione, attivo_dal)
                VALUES ('P3-K01', 'P3', 16, 'linea', 2026), ('P3-K02', 'P3', 16, 'linea', 2026);
                INSERT INTO core.contratto (id, edizione, id_espositore, codice_stand, data_firma, imponibile_listino_eur,
                                            sconto_pct, imponibile_eur, rinnovo, origine)
                VALUES ('C2026-0701', 2026, 'ESP971', 'P3-K01', '2026-06-01', 3000, 0, 3000, false, 'power_apps'),
                       ('C2026-0702', 2026, 'ESP972', 'P3-K02', '2026-06-01', 3000, 0, 3000, false, 'power_apps');
                INSERT INTO core.persona_contatto (email) SELECT 'export-' || n || '@esempio.invalid' FROM generate_series(1, 7) AS n;
                INSERT INTO core.contatto_stand (id, codice_stand, edizione, id_espositore, id_persona, raccolto_il,
                                                 fascia_eta, provincia, consenso_marketing, interesse, sorgente)
                SELECT 'EXP-' || n,
                       CASE WHEN n >= 6 THEN 'P3-K02' ELSE 'P3-K01' END, 2026,
                       CASE WHEN n >= 6 THEN 'ESP972' ELSE 'ESP971' END,
                       (SELECT id FROM core.persona_contatto WHERE email = 'export-' || n || '@esempio.invalid'),
                       timestamptz '2026-12-19 12:00+01' + n * interval '1 minute',
                       CASE WHEN n = 5 THEN '14-17' ELSE '25-34' END,
                       CASE WHEN n = 2 THEN 'TO' ELSE 'MI' END,
                       n <> 4,
                       CASE WHEN n = 3 THEN '=HYPERLINK("http://esempio.invalid")' ELSE 'Giochi indie' END,
                       'test'
                FROM generate_series(1, 7) AS n;
                """);
    }

    @Test
    void anExhibitorDownloadsOnlyItsConsentedAdultContacts() throws Exception {
        var response = mvc.perform(as("ESP971", get("/api/portale/contatti/export?edizione=2026")))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, "text/csv;charset=UTF-8"))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"contatti-P3-K01-2026.csv\""))
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andReturn().getResponse();
        String csv = text(response.getContentAsByteArray());

        assertThat(csv.lines()).hasSize(1 + 3)
                .first().isEqualTo("email;fascia_eta;provincia;interesse;raccolto_il");
        assertThat(csv).contains("export-1@esempio.invalid;25-34;MI;Giochi indie;2026-12-19T12:01:00+01:00")
                .contains("export-2@esempio.invalid;25-34;TO")
                .contains("\"'=HYPERLINK(\"\"http://esempio.invalid\"\")\"")   // la formula resta testo
                .doesNotContain("export-4@").doesNotContain("export-5@")       // senza consenso, 14-17
                .doesNotContain("export-6@").doesNotContain("export-7@");      // stand di un altro espositore

        // Stessa regola della vista del portale: le righe esportate sono le "esportabili" di mart.contatti_stand
        assertThat(scalar("SELECT contatti_esportabili FROM mart.contatti_stand WHERE codice_stand = 'P3-K01' AND edizione = 2026"))
                .isEqualTo("3");
        // ... e l'esportazione è registrata: chi, quante righe
        assertThat(scalar("SELECT id_espositore || ' ' || edizione || ' ' || righe FROM core.export_contatti "
                + "WHERE id_espositore = 'ESP971' ORDER BY id DESC LIMIT 1")).isEqualTo("ESP971 2026 3");
    }

    @Test
    void anotherExhibitorGetsOnlyItsOwnContacts() throws Exception {
        String csv = text(mvc.perform(as("ESP972", get("/api/portale/contatti/export")))   // senza edizione: l'ultima con uno stand
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"contatti-P3-K02-2026.csv\""))
                .andReturn().getResponse().getContentAsByteArray());
        assertThat(csv.lines()).hasSize(1 + 2);
        assertThat(csv).contains("export-6@").contains("export-7@").doesNotContain("export-1@");
    }

    @Test
    void anExhibitorWithoutAStandGetsAnEmptyFile() throws Exception {
        String year = String.valueOf(Year.now(ZoneId.of("Europe/Rome")).getValue());
        String csv = text(mvc.perform(as("ESP973", get("/api/portale/contatti/export")))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"contatti-ESP973-" + year + ".csv\""))
                .andReturn().getResponse().getContentAsByteArray());
        assertThat(csv.lines()).containsExactly("email;fascia_eta;provincia;interesse;raccolto_il");
    }

    @Test
    void staffAndServicesCannotExportContacts() throws Exception {
        mvc.perform(TestCredentials.as(Role.STAFF, get("/api/portale/contatti/export").contextPath("/api"), tokens, users))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/portale/contatti/export").contextPath("/api")
                        .header(ApiKeyAuthenticationFilter.HEADER, TestCredentials.API_KEYS.get(Role.SERVIZIO_POWER_AUTOMATE)))
                .andExpect(status().isForbidden());
    }

    /** Un token ESPOSITORE per il codice dato, come dopo un login (l'account in sé è provato in POR-06). */
    private MockHttpServletRequestBuilder as(String exhibitorCode, MockHttpServletRequestBuilder request) {
        UserDirectory.RegisteredUser user = new UserDirectory.RegisteredUser(exhibitorCode, Role.ESPOSITORE,
                new SecurityProperties.Exhibitor(exhibitorCode, "Test"), "");
        return request.contextPath("/api").header(HttpHeaders.AUTHORIZATION, "Bearer " + tokens.issue(user).token());
    }

    /** Il CSV senza il BOM iniziale. */
    private static String text(byte[] file) {
        assertThat(file).startsWith((byte) 0xEF, (byte) 0xBB, (byte) 0xBF);
        return new String(file, 3, file.length - 3, StandardCharsets.UTF_8);
    }
}
