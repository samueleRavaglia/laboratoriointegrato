package it.arcade.contracts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import it.arcade.integration.DatabaseTest;
import it.arcade.security.ApiKeyAuthenticationFilter;
import it.arcade.security.Role;
import it.arcade.security.TestCredentials;
import tools.jackson.databind.json.JsonMapper;

/**
 * POR-06 su un PostgreSQL vero: il contratto crea l'account, lo staff imposta la password con la funzione
 * del database (come scripts/imposta-password-espositore.sh), l'espositore entra e il token porta il suo codice.
 */
@SpringBootTest
@AutoConfigureMockMvc
class ExhibitorAccountIntegrationTest extends DatabaseTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String PASSWORD = "password-espositore-test";

    @Autowired
    private MockMvc mvc;

    /** Stand liberi P3-E01…P3-E05; ESP930 ha un contratto 2025 (per gli account di prova). */
    @BeforeAll
    static void seed() {
        asOwner("""
                INSERT INTO core.stand (codice, padiglione, mq, posizione, attivo_dal)
                SELECT 'P3-E0' || n, 'P3', 16, 'linea', 2024 FROM generate_series(1, 5) AS n;
                INSERT INTO core.espositore (id, ragione_sociale) VALUES ('ESP930', 'Storico Games S.r.l.');
                INSERT INTO core.contratto (id, edizione, id_espositore, codice_stand, data_firma, imponibile_listino_eur,
                                            sconto_pct, imponibile_eur, rinnovo, origine)
                VALUES ('C2025-0930', 2025, 'ESP930', 'P3-E05', '2025-10-01', 1000, 0, 1000, false, 'storico');
                """);
    }

    @Test
    void aContractCreatesTheAccountWithoutPassword() throws Exception {
        sendContract("C2026-0301", "P3-E01", "ESP921", "Nuovo Studio S.r.l.").andExpect(status().isCreated());

        assertThat(scalar("SELECT origine || ' ' || (password_hash IS NULL) FROM core.account_espositore "
                + "WHERE username = 'ESP921'")).isEqualTo("contratto true");
        login("ESP921", PASSWORD).andExpect(status().isUnauthorized());   // da attivare: nessuno entra
    }

    @Test
    void afterTheStaffSetsThePasswordTheExhibitorLogsInAndSeesOnlyItsCode() throws Exception {
        sendContract("C2026-0302", "P3-E02", "ESP922", "Pixel Lab S.r.l.").andExpect(status().isCreated());
        asOwner("SELECT core.imposta_password_espositore('ESP922', '" + PASSWORD + "')");

        login("ESP922", "password-sbagliata-123").andExpect(status().isUnauthorized());
        String body = login("esp922", PASSWORD)   // il codice si può scrivere anche in minuscolo
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.utente.username").value("ESP922"))
                .andExpect(jsonPath("$.utente.ruolo").value("ESPOSITORE"))
                .andExpect(jsonPath("$.utente.espositore.codice").value("ESP922"))
                .andExpect(jsonPath("$.utente.espositore.ragione_sociale").value("Pixel Lab S.r.l."))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        String token = JSON.readTree(body).get("token").asString();

        mvc.perform(get("/api/auth/me").contextPath("/api").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.espositore.codice").value("ESP922"));
        mvc.perform(get("/api/cruscotto/riepilogo").contextPath("/api").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    @Test
    void aSuspendedAccountCannotLogIn() throws Exception {
        sendContract("C2026-0303", "P3-E03", "ESP923", "Sospesi S.r.l.").andExpect(status().isCreated());
        asOwner("SELECT core.imposta_password_espositore('ESP923', '" + PASSWORD + "');"
                + "UPDATE core.account_espositore SET attivo = false WHERE username = 'ESP923';");
        login("ESP923", PASSWORD).andExpect(status().isUnauthorized());
    }

    @Test
    void aSecondContractDoesNotCreateASecondAccount() throws Exception {
        sendContract("C2026-0304", "P3-E04", "ESP924", "Due Stand S.r.l.").andExpect(status().isCreated());
        asOwner("SELECT core.imposta_password_espositore('ESP924', '" + PASSWORD + "')");
        String hashBefore = scalar("SELECT password_hash FROM core.account_espositore WHERE username = 'ESP924'");

        // Stesso espositore, altro contratto (un'altra edizione dello stesso stand non serve: basta un altro stand libero)
        asOwner("INSERT INTO core.stand (codice, padiglione, mq, posizione, attivo_dal) VALUES ('P3-F01', 'P3', 16, 'linea', 2024)");
        sendContract("C2026-0305", "P3-F01", "ESP924", null).andExpect(status().isCreated());

        assertThat(scalar("SELECT count(*) FROM core.account_espositore WHERE id_espositore = 'ESP924'")).isEqualTo("1");
        assertThat(scalar("SELECT password_hash FROM core.account_espositore WHERE username = 'ESP924'")).isEqualTo(hashBefore);
    }

    @Test
    void trialAccountsFor2024And2025UseTheDemoPassword() throws Exception {
        assertThat(Integer.parseInt(scalar("SELECT core.crea_account_prova('password-demo-test')"))).isPositive();
        login("ESP930", "password-demo-test")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.utente.espositore.ragione_sociale").value("Storico Games S.r.l."));
    }

    @Test
    void theStaffStillLogsInFromTheConfiguration() throws Exception {
        login(TestCredentials.STAFF_USER, TestCredentials.PASSWORD)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.utente.ruolo").value("STAFF"));
    }

    private ResultActions login(String username, String password) throws Exception {
        return mvc.perform(post("/api/auth/login").contextPath("/api")
                .contentType(MediaType.APPLICATION_JSON)
                .content(JSON.writeValueAsString(java.util.Map.of("username", username, "password", password))));
    }

    private ResultActions sendContract(String code, String stand, String exhibitor, String companyName) throws Exception {
        ContractRequest c = ContractValidatorTest.example();
        ContractRequest contract = new ContractRequest(code, c.edition(),
                new ContractRequest.Exhibitor(exhibitor, companyName, null, null, null),
                stand, c.signedOn(), c.listPrice(), c.discount(), c.netPrice(), c.renewal(), c.lines());
        return mvc.perform(post("/api/contratti").contextPath("/api")
                .header(ApiKeyAuthenticationFilter.HEADER, TestCredentials.API_KEYS.get(Role.SERVIZIO_POWER_AUTOMATE))
                .contentType(MediaType.APPLICATION_JSON)
                .content(JSON.writeValueAsString(contract)));
    }
}
