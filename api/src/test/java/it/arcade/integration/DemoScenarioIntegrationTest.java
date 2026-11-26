package it.arcade.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import it.arcade.security.ApiKeyAuthenticationFilter;
import it.arcade.security.Role;
import it.arcade.security.TestCredentials;
import tools.jackson.databind.json.JsonMapper;

/**
 * Il percorso della demo dall'inizio alla fine (CON-03), solo attraverso gli endpoint HTTP e su un PostgreSQL vero:
 * contratto da Power Automate → account dell'espositore → password dallo staff → login → pagamenti → letture ai
 * varchi nel cruscotto → export dei contatti, e un secondo espositore che non vede nulla del primo.
 *
 * <p>Ogni passo ha già i suoi test dettagliati; qui si controlla che i pezzi funzionino insieme, nello stesso
 * database, come alla demo del SAL. I dati che non arrivano ancora da un endpoint (biglietti venduti, contatti
 * raccolti allo stand: POR-03) li inserisce il test come farebbe il caricamento dai file.
 */
@SpringBootTest
@AutoConfigureMockMvc
class DemoScenarioIntegrationTest extends DatabaseTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String DEMO = "ESP981";
    private static final String ALTRO = "ESP982";
    private static final String PASSWORD = "password-della-demo";

    @Autowired
    private MockMvc mvc;

    @BeforeAll
    static void seed() {
        asOwner("""
                INSERT INTO core.stand (codice, padiglione, mq, posizione, attivo_dal)
                VALUES ('P2-S01', 'P2', 36, 'angolo', 2026), ('P2-S02', 'P2', 36, 'linea', 2026);
                INSERT INTO core.provincia VALUES ('ND', 'Non dichiarata'), ('MI', 'Milano') ON CONFLICT DO NOTHING;
                INSERT INTO core.tipo_biglietto VALUES ('TEST') ON CONFLICT DO NOTHING;
                INSERT INTO core.biglietto (id, id_ordine, edizione, acquistato_il, canale, tipo_biglietto, prezzo_eur,
                                            persone, fascia_eta, provincia, sorgente)
                VALUES ('T269901', 'ODEMO', 2026, '2026-11-20 10:00+01', 'Online', 'TEST', 20, 1, 'ND', 'ND', 'demo');
                """);
    }

    @Test
    void theDemoWorksFromContractToContactExport() throws Exception {
        // 1. Power Automate registra due contratti firmati: nascono gli espositori e i loro account, senza password
        contract("C2026-0801", DEMO, "Demo Games S.r.l.", "P2-S01").andExpect(status().isCreated());
        contract("C2026-0802", ALTRO, "Altra Fiera S.r.l.", "P2-S02").andExpect(status().isCreated());
        login(DEMO).andExpect(status().isUnauthorized());

        // 2. Lo staff imposta le password (scripts/imposta-password-espositore.sh) e gli espositori entrano
        asOwner("SELECT core.imposta_password_espositore('" + DEMO + "', '" + PASSWORD + "');"
                + "SELECT core.imposta_password_espositore('" + ALTRO + "', '" + PASSWORD + "');");
        String demoToken = token(DEMO);
        mvc.perform(withToken(get("/api/auth/me"), demoToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.espositore.codice").value(DEMO))
                .andExpect(jsonPath("$.espositore.ragione_sociale").value("Demo Games S.r.l."));

        // 3. Arriva l'acconto, poi il suo pagamento: Power BI (mart.pagamenti_stato) passa da "da pagare" a "pagato"
        payment("C2026-0801", null).andExpect(status().isCreated());
        assertThat(paymentState("C2026-0801")).isEqualTo("da pagare");
        payment("C2026-0801", LocalDate.now(ZoneId.of("Europe/Rome")).toString()).andExpect(status().isOk());
        assertThat(paymentState("C2026-0801")).isEqualTo("pagato");

        // 4. Il giorno della fiera i tornelli inviano le letture: il cruscotto conta una presenza, non due
        String gateBefore = scalar(quarterHourAtNorthGate());
        readings().andExpect(status().isOk())
                .andExpect(jsonPath("$.per_stato.valido").value(1))
                .andExpect(jsonPath("$.per_stato.doppia_lettura").value(1));
        assertThat(Integer.parseInt(scalar(quarterHourAtNorthGate()))).isEqualTo(Integer.parseInt(gateBefore) + 1);

        // 5. Allo stand si raccolgono contatti (oggi dal caricamento dei file; POST scansioni è POR-03)
        asOwner("""
                INSERT INTO core.persona_contatto (email) VALUES
                    ('demo-1@esempio.invalid'), ('demo-2@esempio.invalid'), ('demo-3@esempio.invalid');
                INSERT INTO core.contatto_stand (id, codice_stand, edizione, id_espositore, id_persona, raccolto_il,
                                                 fascia_eta, provincia, consenso_marketing, interesse, sorgente)
                SELECT 'DEMO-' || n, 'P2-S01', 2026, 'ESP981',
                       (SELECT id FROM core.persona_contatto WHERE email = 'demo-' || n || '@esempio.invalid'),
                       timestamptz '2026-12-19 15:00+01' + n * interval '1 minute',
                       CASE WHEN n = 3 THEN '14-17' ELSE '25-34' END, 'MI', true, 'Giochi indie', 'demo'
                FROM generate_series(1, 3) AS n;
                """);

        // 6. L'espositore scarica i suoi contatti: i due adulti con consenso, non il minore
        String csv = export(demoToken);
        assertThat(csv.lines()).hasSize(1 + 2);
        assertThat(csv).contains("demo-1@esempio.invalid").contains("demo-2@esempio.invalid")
                .doesNotContain("demo-3@esempio.invalid");

        // 7. Un altro espositore non vede nulla del primo, e nessun espositore entra nel cruscotto dello staff
        String altroToken = token(ALTRO);
        assertThat(export(altroToken)).doesNotContain("demo-");
        mvc.perform(withToken(get("/api/cruscotto/riepilogo"), demoToken)).andExpect(status().isForbidden());

        // Il registro conta due esportazioni, una per espositore
        assertThat(scalar("SELECT string_agg(id_espositore || ':' || righe, ',' ORDER BY id_espositore) "
                + "FROM core.export_contatti WHERE id_espositore IN ('ESP981', 'ESP982')")).isEqualTo("ESP981:2,ESP982:0");
    }

    private ResultActions contract(String code, String exhibitor, String companyName, String stand) throws Exception {
        Map<String, Object> body = Map.of(
                "codice", code, "edizione", 2026,
                "espositore", Map.of("codice", exhibitor, "ragione_sociale", companyName),
                "codice_stand", stand, "data_firma", "2026-11-05",
                "imponibile_listino_eur", 10000, "sconto_pct", 0.1, "imponibile_eur", 9000, "rinnovo", false,
                "righe", List.of(Map.of("riga", 1, "codice_voce", "SPAZIO-P2", "descrizione", "Area espositiva P2",
                        "quantita", 1, "prezzo_unitario_eur", 10000, "importo_eur", 10000)));
        return mvc.perform(service(post("/api/contratti"), Role.SERVIZIO_POWER_AUTOMATE, body));
    }

    private ResultActions payment(String contract, String paidOn) throws Exception {
        Map<String, Object> body = new HashMap<>();
        body.put("codice_contratto", contract);
        body.put("tipo", "acconto");
        body.put("scadenza", "2099-11-30");
        body.put("pagato_il", paidOn);
        body.put("importo_eur", 2700);
        return mvc.perform(service(post("/api/pagamenti"), Role.SERVIZIO_POWER_AUTOMATE, body));
    }

    private ResultActions readings() throws Exception {
        Map<String, Object> body = Map.of("letture", List.of(
                Map.of("edizione", 2026, "codice_biglietto", "T269901", "varco", "P1-Nord",
                        "letto_il", "2026-12-19T11:40:00+01:00", "esito_varco", true),
                Map.of("edizione", 2026, "codice_biglietto", "T269901", "varco", "P1-Nord",
                        "letto_il", "2026-12-19T11:40:05+01:00", "esito_varco", true)));
        return mvc.perform(service(post("/api/varchi/letture"), Role.SERVIZIO_TORNELLI, body));
    }

    private ResultActions login(String username) throws Exception {
        return mvc.perform(post("/api/auth/login").contextPath("/api").contentType(MediaType.APPLICATION_JSON)
                .content(JSON.writeValueAsString(Map.of("username", username, "password", PASSWORD))));
    }

    private String token(String username) throws Exception {
        String body = login(username).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return JSON.readTree(body).get("token").asString();
    }

    private String export(String token) throws Exception {
        byte[] file = mvc.perform(withToken(get("/api/portale/contatti/export?edizione=2026"), token))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();
        return new String(file, 3, file.length - 3, StandardCharsets.UTF_8);   // senza il BOM
    }

    private static MockHttpServletRequestBuilder service(MockHttpServletRequestBuilder request, Role role,
                                                          Map<String, Object> body) {
        return request.contextPath("/api")
                .header(ApiKeyAuthenticationFilter.HEADER, TestCredentials.API_KEYS.get(role))
                .contentType(MediaType.APPLICATION_JSON)
                .content(JSON.writeValueAsString(body));
    }

    private static MockHttpServletRequestBuilder withToken(MockHttpServletRequestBuilder request, String token) {
        return request.contextPath("/api").header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
    }

    private static String paymentState(String contract) {
        return scalar("SELECT stato FROM mart.pagamenti_stato WHERE id_contratto = '" + contract + "' AND tipo = 'acconto'");
    }

    private static String quarterHourAtNorthGate() {
        return "SELECT ingressi FROM mart.ingressi_quarto_ora WHERE varco = 'P1-Nord' "
                + "AND inizio = timestamptz '2026-12-19 11:30:00+01'";
    }
}
