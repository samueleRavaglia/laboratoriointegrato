package it.arcade.realtime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import it.arcade.gates.GateReadingsRegistered;
import it.arcade.integration.DatabaseTest;
import it.arcade.security.Role;
import it.arcade.security.TestCredentials;
import it.arcade.security.TokenService;
import it.arcade.security.UserDirectory;

/**
 * GET /cruscotto/stream: cosa riceve un cruscotto collegato (STF-08). Gli eventi leggono le viste mart come i GET
 * del cruscotto (F-18), quindi il test gira su un PostgreSQL vero.
 */
@SpringBootTest
@AutoConfigureMockMvc
class DashboardStreamTest extends DatabaseTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private DashboardStream stream;

    @Autowired
    private TokenService tokens;

    @Autowired
    private UserDirectory users;

    @Test
    void theStaffGetsSummaryAndStandsAsSoonAsItConnects() throws Exception {
        MvcResult result = connectAsStaff();

        mvc.perform(get("/api/cruscotto/stream").contextPath("/api")).andExpect(status().isUnauthorized());
        assertThat(result.getResponse().getContentType()).startsWith(MediaType.TEXT_EVENT_STREAM_VALUE);
        String events = events(result);
        assertThat(events).contains("event:riepilogo").contains("event:stand");
        assertThat(events).contains("\"presenza_stimata\"");   // lo stesso contenuto di GET /cruscotto/riepilogo
    }

    @Test
    void theHeartbeatCarriesTheTimeOfTheFair() throws Exception {
        MvcResult result = connectAsStaff();
        stream.heartbeat();

        Matcher beat = Pattern.compile("event:battito\\ndata:\\{\"ora\":\"(.*?)\"}").matcher(events(result));
        assertThat(beat.find()).isTrue();
        // Come nel contratto: 2026-12-19T11:42:15+01:00, sempre con i secondi e il fuso della fiera
        assertThat(beat.group(1)).matches("\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}\\+0[12]:00");
    }

    @Test
    void manyReadingsTogetherSendOneSummary() throws Exception {
        MvcResult result = connectAsStaff();
        assertThat(count(events(result), "event:riepilogo")).isEqualTo(1);

        // Tre chiamate dei tornelli nello stesso momento: un solo riepilogo in più
        stream.onGateReadings(new GateReadingsRegistered(4));
        stream.onGateReadings(new GateReadingsRegistered(1));
        stream.onGateReadings(new GateReadingsRegistered(2));
        stream.sendSummaryIfNewReadings();
        stream.sendSummaryIfNewReadings();   // nessuna lettura nuova: nessun altro riepilogo

        assertThat(count(events(result), "event:riepilogo")).isEqualTo(2);
    }

    @Test
    void anExhibitorCannotOpenTheStaffStream() throws Exception {
        mvc.perform(TestCredentials.as(Role.ESPOSITORE, get("/api/cruscotto/stream").contextPath("/api"), tokens, users))
                .andExpect(status().isForbidden());
    }

    @Test
    void aClosedDashboardIsForgotten() {
        DashboardStream alone = new DashboardStream(new DashboardSnapshots() {
            @Override
            public Object summary(Integer edition) {
                return "riepilogo";
            }

            @Override
            public Object topStands(Integer edition) {
                return "stand";
            }
        }, Clock.systemUTC());
        SseEmitter emitter = alone.connect(2026);
        assertThat(alone.connected()).isEqualTo(1);

        emitter.complete();   // per esempio: lo schermo è stato spento
        alone.heartbeat();
        assertThat(alone.connected()).isZero();
    }

    private MvcResult connectAsStaff() throws Exception {
        return mvc.perform(TestCredentials.as(Role.STAFF, get("/api/cruscotto/stream").contextPath("/api"), tokens, users))
                .andExpect(request().asyncStarted())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-cache"))
                .andExpect(header().string("X-Accel-Buffering", "no"))
                .andReturn();
    }

    private static String events(MvcResult result) throws Exception {
        return result.getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    private static int count(String text, String what) {
        return text.split(Pattern.quote(what), -1).length - 1;
    }
}
