package it.arcade.quality;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
 * GET /qualita/anomalie su un PostgreSQL vero (STF-09). Le anomalie di prova stanno in sorgenti che nessun
 * altro test usa, e si leggono filtrando per sorgente: il database è condiviso tra le classi di test.
 */
@SpringBootTest
@AutoConfigureMockMvc
class QualityApiIntegrationTest extends DatabaseTest {

    private static final String SOURCE = "apiqualita_2024.csv";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private TokenService tokens;

    @Autowired
    private UserDirectory users;

    @BeforeAll
    static void seed() {
        asOwner("""
                DELETE FROM qualita.anomalia WHERE sorgente = 'apiqualita_2024.csv';
                INSERT INTO qualita.anomalia (codice, sorgente, riga_sorgente, chiave, descrizione, azione)
                VALUES ('A11', 'apiqualita_2024.csv', 1, 'SEGRETO1', 'riga di ESP999', 'scartata'),
                       ('A10', 'apiqualita_2024.csv', 2, 'SEGRETO2', 'riga di ESP999', 'scartata'),
                       ('A10', 'apiqualita_2024.csv', 3, 'SEGRETO3', 'riga di ESP999', 'scartata');
                """);
    }

    private MockHttpServletRequestBuilder asStaff(MockHttpServletRequestBuilder request) {
        return TestCredentials.as(Role.STAFF, request, tokens, users);
    }

    @Test
    void countsRowsByCodeWithoutRowData() throws Exception {
        mvc.perform(asStaff(get("/qualita/anomalie").param("sorgente", SOURCE)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.anomalie.length()").value(2))
                .andExpect(jsonPath("$.anomalie[0].codice").value("A10"))
                .andExpect(jsonPath("$.anomalie[0].righe").value(2))
                .andExpect(jsonPath("$.anomalie[0].azione").value("scartata"))
                .andExpect(jsonPath("$.anomalie[0].descrizione")
                        .value("Doppia lettura dello stesso codice entro 10 secondi"))
                .andExpect(jsonPath("$.anomalie[0].chiave").doesNotExist())
                .andExpect(jsonPath("$.anomalie[1].codice").value("A11"))
                .andExpect(jsonPath("$.anomalie[1].righe").value(1));
    }

    @Test
    void theEditionFilterUsesTheYearOfTheFile() throws Exception {
        mvc.perform(asStaff(get("/qualita/anomalie").param("sorgente", SOURCE).param("edizione", "2025")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.anomalie.length()").value(0));
        mvc.perform(asStaff(get("/qualita/anomalie").param("edizione", "2023")))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    void onlyTheStaffCanReadIt() throws Exception {
        mvc.perform(get("/qualita/anomalie")).andExpect(status().isUnauthorized());
        mvc.perform(TestCredentials.as(Role.ESPOSITORE, get("/qualita/anomalie"), tokens, users))
                .andExpect(status().isForbidden());
    }
}
