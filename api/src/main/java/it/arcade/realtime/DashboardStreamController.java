package it.arcade.realtime;

import jakarta.servlet.http.HttpServletResponse;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * GET /cruscotto/stream (STF-08): Server-Sent Events per lo schermo dello staff, solo ruolo STAFF (SecurityConfig).
 *
 * <p>D-API-1: il browser non può mandare l'header Authorization con EventSource. La proposta è che il cruscotto
 * usi fetch() in streaming con "Authorization: Bearer &lt;token&gt;", come per gli altri endpoint: niente cookie
 * e niente token nell'indirizzo (finirebbe nei log). Esempio in api/README.md.
 */
@RestController
public class DashboardStreamController {

    private final DashboardStream stream;

    public DashboardStreamController(DashboardStream stream) {
        this.stream = stream;
    }

    @GetMapping(path = "/cruscotto/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(@RequestParam(name = "edizione", required = false) Integer edizione,
                             HttpServletResponse response) {
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-cache");
        response.setHeader("X-Accel-Buffering", "no");   // un proxy (per esempio nginx) non deve trattenere gli eventi
        return stream.connect(edizione);
    }
}
