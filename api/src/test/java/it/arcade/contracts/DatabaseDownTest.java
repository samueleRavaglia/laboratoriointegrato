package it.arcade.contracts;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import it.arcade.security.ApiKeyAuthenticationFilter;
import it.arcade.security.Role;
import it.arcade.security.TestCredentials;
import tools.jackson.databind.json.JsonMapper;

/** Con il database irraggiungibile Power Automate deve ricevere 503 e Retry-After, non un 500 generico. */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:postgresql://localhost:1/arcade",   // porta senza nessun server
        "spring.datasource.hikari.connection-timeout=1000"})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class DatabaseDownTest {

    @Autowired
    private MockMvc mvc;

    @Test
    void aContractWhileTheDatabaseIsDownGets503() throws Exception {
        mvc.perform(post("/api/contratti").contextPath("/api")
                        .header(ApiKeyAuthenticationFilter.HEADER, TestCredentials.API_KEYS.get(Role.SERVIZIO_POWER_AUTOMATE))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonMapper.builder().build().writeValueAsString(ContractValidatorTest.example())))
                .andExpect(status().isServiceUnavailable())
                .andExpect(header().string("Retry-After", "30"))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Servizio temporaneamente non disponibile"));
    }
}
