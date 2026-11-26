package it.arcade.realtime;

import java.io.IOException;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.http.MediaType;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import it.arcade.config.FairClock;
import it.arcade.gates.GateReadingsRegistered;

/**
 * I cruscotti dello staff collegati in diretta (STF-08) e gli eventi che ricevono (contratto: GET /cruscotto/stream).
 *
 * <ul>
 *   <li>appena un cruscotto si collega: {@code riepilogo} e {@code stand}, così lo schermo si riempie subito;</li>
 *   <li>ogni 15 secondi: {@code battito} con l'ora, perché lo schermo sappia se il collegamento è vivo
 *       ("In diretta", "Dati in ritardo", "Collegamento perso": docs/ui/cruscotto-staff.md);</li>
 *   <li>dopo nuove letture ai varchi: un nuovo {@code riepilogo}, al massimo uno ogni 2 secondi anche se
 *       arrivano letture da molti tornelli insieme.</li>
 * </ul>
 *
 * <p>I cruscotti collegati sono tenuti in memoria: va bene con una sola istanza dell'API, come nel progetto.
 * Con più istanze servirebbe un canale comune (per esempio LISTEN/NOTIFY di PostgreSQL).
 */
@Component
public class DashboardStream {

    private static final Logger LOG = LoggerFactory.getLogger(DashboardStream.class);
    private static final ZoneId FAIR_ZONE = ZoneId.of("Europe/Rome");

    /** Dopo 30 minuti la connessione si chiude e il cruscotto si ricollega: nessuna connessione resta appesa. */
    static final long TIMEOUT_MILLIS = 30 * 60 * 1000L;

    private record Client(SseEmitter emitter, Integer edition) {
    }

    private final List<Client> clients = new CopyOnWriteArrayList<>();
    private final AtomicBoolean newReadings = new AtomicBoolean(false);
    private final DashboardSnapshots snapshots;
    private final Clock clock;

    public DashboardStream(DashboardSnapshots snapshots, Clock clock) {
        this.snapshots = snapshots;
        this.clock = clock;
    }

    /** Un cruscotto si collega: riceve subito riepilogo e stand, poi gli aggiornamenti. */
    public SseEmitter connect(Integer edition) {
        SseEmitter emitter = new SseEmitter(TIMEOUT_MILLIS);
        Client client = new Client(emitter, edition);
        emitter.onCompletion(() -> clients.remove(client));
        emitter.onTimeout(() -> clients.remove(client));
        emitter.onError(error -> clients.remove(client));
        clients.add(client);

        send(client, "riepilogo", snapshots.summary(edition));
        send(client, "stand", snapshots.topStands(edition));
        return emitter;
    }

    /** POST /varchi/letture ha registrato letture: il riepilogo va aggiornato al prossimo giro (entro 2 secondi). */
    @EventListener
    public void onGateReadings(GateReadingsRegistered event) {
        if (event.registered() > 0) {
            newReadings.set(true);
        }
    }

    /** Ogni 2 secondi, se sono arrivate letture: un solo riepilogo per tutte, anche se erano cento. */
    @Scheduled(fixedDelay = 2000)
    public void sendSummaryIfNewReadings() {
        if (newReadings.getAndSet(false)) {
            clients.forEach(client -> send(client, "riepilogo", snapshots.summary(client.edition())));
        }
    }

    /**
     * Ogni 15 secondi: il battito, con l'ora della fiera al secondo. Durante il simulatore di giornata (STF-07) e'
     * l'ora simulata e il battito porta anche "simulazione": true, cosi' lo schermo mostra la fascia SIMULAZIONE.
     */
    @Scheduled(fixedRate = 15000)
    public void heartbeat() {
        // ISO_OFFSET_DATE_TIME scrive sempre i secondi (toString() li toglie quando valgono 0)
        String now = OffsetDateTime.now(clock.withZone(FAIR_ZONE)).truncatedTo(ChronoUnit.SECONDS)
                .format(DateTimeFormatter.ISO_OFFSET_DATE_TIME);
        Map<String, Object> beat = new LinkedHashMap<>();
        beat.put("ora", now);
        if (clock instanceof FairClock fair && fair.simulated()) {
            beat.put("simulazione", true);
        }
        clients.forEach(client -> send(client, "battito", beat));
    }

    /** Quanti cruscotti sono collegati in questo momento. */
    public int connected() {
        return clients.size();
    }

    private void send(Client client, String event, Object data) {
        try {
            client.emitter().send(SseEmitter.event().name(event).data(data, MediaType.APPLICATION_JSON));
        } catch (IOException | IllegalStateException closed) {
            // Il cruscotto ha chiuso la pagina o la rete è caduta: lo si toglie, si ricollegherà da solo.
            LOG.debug("Cruscotto scollegato: {}", closed.getMessage());
            clients.remove(client);
            client.emitter().completeWithError(closed);
        }
    }
}
