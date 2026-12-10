package it.arcade.gates;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import it.arcade.common.exception.Problems;
import it.arcade.common.validation.FieldError;
import tools.jackson.databind.JsonNode;

/**
 * Registra le letture dei tornelli (STF-05, POST /varchi/letture).
 *
 * <ol>
 *   <li>corpo intero non valido (niente "letture", lista vuota, più di 500) → 422;</li>
 *   <li>ogni lettura si controlla da sola: quelle sbagliate vanno negli scarti con la loro posizione;
 *       senza letto_il vale l'ora dell'API, che durante il simulatore è l'ora della fiera;</li>
 *   <li>le altre si ordinano per istante, perché la regola guarda le letture già registrate
 *       (una doppia lettura è tale solo se la prima è già in archivio);</li>
 *   <li>in una sola transazione: blocco dei codici biglietto, poi per ogni lettura
 *       "già presente?" (D-API-3) oppure core.registra_lettura().</li>
 * </ol>
 */
@Service
public class GateReadingService {

    /** Gli stati di core.registra_lettura(), nell'ordine del contratto: la risposta li riporta sempre tutti. */
    static final List<String> STATUSES = List.of("valido", "doppia_lettura", "codice_sconosciuto", "antipassback", "respinto");

    private final GateReadingRepository repository;
    private final TransactionTemplate transaction;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public GateReadingService(GateReadingRepository repository, TransactionTemplate transaction,
                              ApplicationEventPublisher events, Clock clock) {
        this.repository = repository;
        this.transaction = transaction;
        this.events = events;
        this.clock = clock;
    }

    public GateReadingsResult register(JsonNode body) {
        List<FieldError> bodyErrors = GateReadingParser.checkBody(body);
        if (!bodyErrors.isEmpty()) {
            throw Problems.invalid("Il corpo della richiesta non è valido.", bodyErrors);
        }
        JsonNode items = body.get("letture");

        Set<String> gates = repository.gates();
        Set<Integer> editions = repository.editions();
        // Una sola ora per tutto il blocco: durante il simulatore è l'ora della fiera (FairClock)
        OffsetDateTime now = OffsetDateTime.now(clock);
        List<GateReading> valid = new ArrayList<>();
        List<GateReadingsResult.Rejected> rejected = new ArrayList<>();
        for (int i = 0; i < items.size(); i++) {
            GateReadingParser.Parsed parsed = GateReadingParser.parse(i, items.get(i), gates, editions, now);
            if (parsed.reading() != null) {
                valid.add(parsed.reading());
            } else {
                rejected.add(parsed.rejected());
            }
        }
        // A parità di istante resta l'ordine di invio.
        valid.sort(Comparator.comparing(GateReading::readAt).thenComparingInt(GateReading::index));

        Map<String, Integer> byStatus = new LinkedHashMap<>();
        STATUSES.forEach(status -> byStatus.put(status, 0));
        int[] alreadyPresent = {0};
        Map<GateReading, String> states = new LinkedHashMap<>();

        if (!valid.isEmpty()) {
            transaction.executeWithoutResult(tx -> {
                repository.lockTickets(valid.stream().map(GateReading::ticketCode).distinct().toList());
                for (GateReading reading : valid) {
                    String state;
                    if (repository.alreadyRegistered(reading)) {
                        alreadyPresent[0]++;
                        state = "gia_presente";
                    } else {
                        state = repository.register(reading);
                        byStatus.merge(state, 1, Integer::sum);
                    }
                    states.put(reading, state);
                }
            });
        }
        List<GateReadingsResult.Outcome> outcomes = outcomes(states);

        int registered = valid.size() - alreadyPresent[0];
        if (registered > 0) {
            // Dopo il commit: il cruscotto in diretta (STF-08) manda un riepilogo aggiornato, mai letture annullate.
            events.publishEvent(new GateReadingsRegistered(registered));
        }
        return new GateReadingsResult(items.size(), registered, alreadyPresent[0], byStatus, rejected, outcomes);
    }

    /**
     * L'esito di ogni lettura valida, nell'ordine di invio, con tipo e validità del biglietto per la schermata
     * dell'app dei varchi. I dettagli si leggono dopo il commit, con una query per edizione e non una per lettura:
     * il simulatore manda centinaia di letture per richiesta.
     */
    private List<GateReadingsResult.Outcome> outcomes(Map<GateReading, String> states) {
        Map<Integer, Map<String, TicketInfo>> infoByEdition = new HashMap<>();
        states.keySet().stream()
                .collect(Collectors.groupingBy(GateReading::edition,
                        Collectors.mapping(GateReading::ticketCode, Collectors.toSet())))
                .forEach((edition, codes) -> infoByEdition.put(edition, repository.ticketInfo(edition, codes)));
        return states.entrySet().stream()
                .sorted(Comparator.comparingInt(e -> e.getKey().index()))
                .map(e -> GateReadingsResult.Outcome.of(e.getKey().ticketCode(), e.getValue(),
                        infoByEdition.get(e.getKey().edition()).get(e.getKey().ticketCode())))
                .toList();
    }
}
