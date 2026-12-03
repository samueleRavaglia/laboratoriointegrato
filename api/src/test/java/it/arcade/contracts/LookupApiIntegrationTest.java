package it.arcade.contracts;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import it.arcade.integration.DatabaseTest;
import it.arcade.security.Role;
import it.arcade.security.TestCredentials;
import it.arcade.security.TokenService;
import it.arcade.security.UserDirectory;

/**
 * GET /contratti/{codice} e GET /espositori/{codice} (COM-08) su un PostgreSQL vero:
 * rispondono con i dati di core, non con gli esempi del contratto, e solo a Power Automate e allo staff.
 */
@SpringBootTest
@AutoConfigureMockMvc
class LookupApiIntegrationTest extends DatabaseTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private TokenService tokens;

    @Autowired
    private UserDirectory users;

    /** L'espositore ESP970 con l'anagrafica completa e il suo contratto C2026-0970 con due righe. */
    @BeforeAll
    static void seed() {
        asOwner("""
                INSERT INTO core.stand (codice, padiglione, mq, posizione, attivo_dal) VALUES ('P3-L01', 'P3', 24, 'linea', 2024);
                INSERT INTO core.espositore (id, ragione_sociale, partita_iva, settore, citta)
                VALUES ('ESP970', 'Lettura Test S.r.l.', '01234567890', 'Videogiochi', 'Torino');
                INSERT INTO core.contratto (id, edizione, id_espositore, codice_stand, data_firma, imponibile_listino_eur,
                                            sconto_pct, imponibile_eur, rinnovo, origine)
                VALUES ('C2026-0970', 2026, 'ESP970', 'P3-L01', '2026-11-20', 3000, 0.10, 2700, true, 'power_apps');
                INSERT INTO core.riga_contratto (id_contratto, riga, codice_voce, descrizione, quantita, prezzo_unitario_eur, importo_eur)
                VALUES ('C2026-0970', 2, 'SP-LOGO', 'Logo in mappa', 1, 120, 120),
                       ('C2026-0970', 1, 'SPAZIO-P3', 'Area espositiva P3', 24, 120, 2880);
                """);
    }

    @Test
    void aContractIsReadFromCoreWithItsLinesInOrder() throws Exception {
        mvc.perform(as(Role.SERVIZIO_POWER_AUTOMATE, get("/api/contratti/C2026-0970")))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist("X-Arcade-Esempio"))
                .andExpect(jsonPath("$.codice").value("C2026-0970"))
                .andExpect(jsonPath("$.espositore.codice").value("ESP970"))
                .andExpect(jsonPath("$.espositore.ragione_sociale").value("Lettura Test S.r.l."))
                .andExpect(jsonPath("$.codice_stand").value("P3-L01"))
                .andExpect(jsonPath("$.data_firma").value("2026-11-20"))
                .andExpect(jsonPath("$.sconto_pct").value(0.10))
                .andExpect(jsonPath("$.imponibile_eur").value(2700))
                .andExpect(jsonPath("$.rinnovo").value(true))
                .andExpect(jsonPath("$.righe.length()").value(2))
                .andExpect(jsonPath("$.righe[0].codice_voce").value("SPAZIO-P3"))
                .andExpect(jsonPath("$.righe[1].codice_voce").value("SP-LOGO"))
                .andExpect(jsonPath("$.origine").value("power_apps"));
    }

    @Test
    void anUnknownContractIsNotFound() throws Exception {
        mvc.perform(as(Role.SERVIZIO_POWER_AUTOMATE, get("/api/contratti/C2026-9999")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Non trovato"))
                .andExpect(jsonPath("$.detail").value("Il contratto C2026-9999 non esiste."));
    }

    @Test
    void anExhibitorIsReadFromCore() throws Exception {
        mvc.perform(as(Role.SERVIZIO_POWER_AUTOMATE, get("/api/espositori/ESP970")))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist("X-Arcade-Esempio"))
                .andExpect(jsonPath("$.codice").value("ESP970"))
                .andExpect(jsonPath("$.ragione_sociale").value("Lettura Test S.r.l."))
                .andExpect(jsonPath("$.partita_iva").value("01234567890"))
                .andExpect(jsonPath("$.settore").value("Videogiochi"))
                .andExpect(jsonPath("$.citta").value("Torino"))
                .andExpect(jsonPath("$.referente").doesNotExist())
                .andExpect(jsonPath("$.email").doesNotExist());
    }

    @Test
    void anUnknownExhibitorIsNotFound() throws Exception {
        mvc.perform(as(Role.SERVIZIO_POWER_AUTOMATE, get("/api/espositori/ESP999")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("L'espositore ESP999 non esiste."));
    }

    @Test
    void theStaffCanReadBoth() throws Exception {
        mvc.perform(as(Role.STAFF, get("/api/contratti/C2026-0970"))).andExpect(status().isOk());
        mvc.perform(as(Role.STAFF, get("/api/espositori/ESP970"))).andExpect(status().isOk());
    }

    @Test
    void otherServicesAndExhibitorsCannotRead() throws Exception {
        mvc.perform(as(Role.SERVIZIO_APP_SCANNER, get("/api/contratti/C2026-0970"))).andExpect(status().isForbidden());
        mvc.perform(as(Role.SERVIZIO_TORNELLI, get("/api/espositori/ESP970"))).andExpect(status().isForbidden());
        mvc.perform(as(Role.ESPOSITORE, get("/api/espositori/ESP970"))).andExpect(status().isForbidden());
        mvc.perform(get("/api/contratti/C2026-0970").contextPath("/api")).andExpect(status().isUnauthorized());
    }

    private MockHttpServletRequestBuilder as(Role role, MockHttpServletRequestBuilder request) {
        return TestCredentials.as(role, request.contextPath("/api"), tokens, users);
    }
}
