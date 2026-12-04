package it.arcade.tickets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import it.arcade.integration.DatabaseTest;

/** POST /biglietti su un PostgreSQL vero, con l'utenza dell'API: senza credenziali, prezzi decisi dal server. */
@SpringBootTest
@AutoConfigureMockMvc
class TicketApiIntegrationTest extends DatabaseTest {

    @Autowired
    private MockMvc mvc;

    /** Tipi di biglietto e province li carica l'ETL dai file: nel database dei test vanno inseriti. */
    @BeforeAll
    static void seed() {
        asOwner("""
                INSERT INTO core.tipo_biglietto VALUES ('INTERO'), ('ABB3') ON CONFLICT DO NOTHING;
                INSERT INTO core.provincia VALUES ('ND', 'Non dichiarata') ON CONFLICT DO NOTHING;
                """);
    }

    @Test
    void anOrderIsSavedWithServerPrices() throws Exception {
        String response = send("""
                {"biglietti":[{"tipo":"INTERO","giorno":"2026-12-19"},{"tipo":"ABB3"}]}""")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.totale_eur").value(71))
                .andExpect(jsonPath("$.biglietti.length()").value(2))
                .andReturn().getResponse().getContentAsString();
        String order = response.replaceAll("(?s).*\"id_ordine\"\\s*:\\s*\"([^\"]+)\".*", "$1");
        assertThat(scalar("SELECT count(*) FROM core.biglietto WHERE id_ordine = '" + order
                + "' AND edizione = 2026 AND sorgente = 'sito' AND id LIKE 'AM26-%'")).isEqualTo("2");
    }

    @Test
    void aWrongOrderSavesNothing() throws Exception {
        String before = scalar("SELECT count(*) FROM core.biglietto WHERE sorgente = 'sito'");
        send("""
                {"biglietti":[{"tipo":"INTERO","giorno":"2026-12-19"},{"tipo":"STAMPA","giorno":"2026-12-19"}]}""")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errori[0].campo").value("biglietti[1].tipo"));
        send("{\"biglietti\":[{\"tipo\":\"INTERO\"}]}").andExpect(status().isUnprocessableContent());
        assertThat(scalar("SELECT count(*) FROM core.biglietto WHERE sorgente = 'sito'")).isEqualTo(before);
    }

    private ResultActions send(String body) throws Exception {
        return mvc.perform(post("/api/biglietti").contextPath("/api")
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }
}
