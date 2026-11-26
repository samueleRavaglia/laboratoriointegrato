package it.arcade.analytics;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

import it.arcade.common.exception.Problems;
import it.arcade.config.FairClock;
import it.arcade.common.validation.FieldError;

/**
 * Le letture del cruscotto staff (F-18): sceglie edizione, giorno e istante di riferimento, poi compone le
 * risposte del contratto con le righe di {@link DashboardRepository}. Nessun conteggio qui: solo la scelta del
 * momento e la forma della risposta.
 *
 * <p>Istante di riferimento: per il giorno di oggi è adesso (cruscotto in diretta); per un altro giorno è la
 * chiusura, così {@code ?data=2025-12-20} mostra i numeri finali di quel giorno (prove, confronto, simulatore).
 */
@Service
public class DashboardService {

    static final ZoneId FAIR_ZONE = ZoneId.of("Europe/Rome");
    static final int FIRST_EDITION = 2024;
    static final int MAX_STANDS = 10;
    static final int STANDS_WINDOW_MINUTES = 60;

    private final DashboardRepository repository;
    private final Clock clock;

    public DashboardService(DashboardRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    /** true se "adesso" è l'ora del simulatore di giornata (STF-07): il cruscotto lo deve dire a chi guarda. */
    public boolean simulated() {
        return clock instanceof FairClock fair && fair.simulated();
    }

    /** Edizione, giorno e istante a cui si riferiscono i numeri. */
    record Moment(int edition, LocalDate date, OffsetDateTime reference) {
        /** L'ora (0-23, Europe/Rome) in cui cade il riferimento; alla chiusura esatta (19:00) è l'ultima ora aperta. */
        int hour() {
            return reference.minusSeconds(1).atZoneSameInstant(FAIR_ZONE).getHour();
        }
    }

    Moment moment(Integer edition, LocalDate date) {
        LocalDate today = LocalDate.now(clock.withZone(FAIR_ZONE));
        LocalDate day = date != null ? date : today;
        int year = edition != null ? edition : day.getYear();
        if (year < FIRST_EDITION) {
            throw Problems.invalid("Edizione non valida.",
                    List.of(new FieldError("edizione", "La prima edizione è il " + FIRST_EDITION + ".")));
        }
        OffsetDateTime reference = day.equals(today)
                ? OffsetDateTime.now(clock.withZone(FAIR_ZONE))
                : repository.dayEnd(year, day).orElse(day.plusDays(1).atStartOfDay(FAIR_ZONE).toOffsetDateTime());
        return new Moment(year, day, local(reference));
    }

    public DashboardSummary summary(Integer edition, LocalDate date) {
        Moment m = moment(edition, date);
        LocalDate lastYearDate = repository.sameDayLastYear(m.edition(), m.date()).orElse(null);

        // Prima gli istanti, poi le letture a istanti fissi: la vista della presenza calcola solo le righe chieste.
        Map<String, DashboardRepository.PresenceRow> presence = repository.lastPresenceInstant(m.edition(), m.date(), m.reference())
                .map(at -> repository.presence(m.edition(), m.date(), at, lastYearDate, sameTimeOn(lastYearDate, at)))
                .orElse(List.of())
                .stream().collect(Collectors.toMap(DashboardRepository.PresenceRow::hall, Function.identity()));
        DashboardRepository.PresenceRow total = presence.get("TOTALE");
        DashboardSummary.Presence estimated = total == null
                ? new DashboardSummary.Presence(0, null, null, null)
                : new DashboardSummary.Presence(total.value(), local(total.at()), total.stayMinutes(), total.changePct());

        OffsetDateTime lastClosed = repository.lastClosedQuarter(m.edition(), m.date(), m.reference()).orElse(null);
        List<DashboardRepository.GateRow> gates = repository.gates(m.edition(), m.date(), m.reference(), lastClosed,
                lastYearDate, sameTimeOn(lastYearDate, lastClosed));
        DashboardSummary.Entries entries = gates.isEmpty()
                ? new DashboardSummary.Entries(0, null)
                : new DashboardSummary.Entries(gates.get(0).totalEntries(), gates.get(0).totalChangePct());

        Map<String, List<DashboardRepository.GateRow>> byHall = new LinkedHashMap<>();
        for (DashboardRepository.GateRow gate : gates) {
            byHall.computeIfAbsent(gate.hall(), k -> new ArrayList<>()).add(gate);
        }
        List<DashboardSummary.Hall> halls = byHall.values().stream().map(rows -> {
            DashboardRepository.GateRow first = rows.get(0);
            DashboardRepository.PresenceRow hallPresence = presence.get(first.hall());
            return new DashboardSummary.Hall(first.hall(), first.hallName(),
                    hallPresence == null ? 0 : hallPresence.value(), first.hallEntries(),
                    rows.stream().map(DashboardService::gate).toList());
        }).toList();

        DashboardRepository.Attempts attempts = repository.attempts(m.edition(), m.date(), m.hour());

        return new DashboardSummary(m.edition(), m.date(), repository.fairDay(m.edition(), m.date()).orElse(null),
                m.reference(), estimated, entries, halls,
                new DashboardSummary.Security(m.hour(), attempts.antipassback(), attempts.unknownCode(), attempts.rejected()));
    }

    /**
     * Varco fermo: l'ultimo quarto d'ora chiuso è a 0 mentre nel resto della fiera qualcuno entra.
     * Senza la seconda condizione, dopo le 17:30 (quando gli ingressi chiudono) tutti i varchi risulterebbero fermi.
     */
    private static DashboardSummary.Gate gate(DashboardRepository.GateRow row) {
        boolean stopped = row.hasClosedQuarter() && row.lastQuarter() == 0 && row.totalLastQuarter() > 0;
        return new DashboardSummary.Gate(row.gate(), row.entriesLastHour(), local(row.lastPassageAt()), stopped);
    }

    public HourlyEntries hourlyEntries(Integer edition, LocalDate date) {
        Moment m = moment(edition, date);
        LocalDate comparison = repository.sameDayLastYear(m.edition(), m.date()).orElse(null);
        Map<Integer, Integer> today = repository.hourlyEntries(m.edition(), m.date());
        Map<Integer, Integer> lastYear = comparison == null ? Map.of() : repository.hourlyEntries(m.edition() - 1, comparison);

        List<HourlyEntries.Hour> hours = repository.openingHours(m.edition(), m.date()).stream().map(h -> {
            OffsetDateTime start = m.date().atTime(LocalTime.of(h, 0)).atZone(FAIR_ZONE).toOffsetDateTime();
            boolean started = !start.isAfter(m.reference());
            boolean complete = !start.plusHours(1).isAfter(m.reference());
            return new HourlyEntries.Hour(h,
                    started ? today.getOrDefault(h, 0) : null,
                    comparison == null ? null : lastYear.getOrDefault(h, 0),
                    complete);
        }).toList();
        return new HourlyEntries(m.date(), comparison, hours);
    }

    public TopStands topStands(Integer edition, int limit) {
        if (limit < 1 || limit > MAX_STANDS) {
            throw Problems.invalid("Limite non valido.",
                    List.of(new FieldError("limite", "Deve essere tra 1 e " + MAX_STANDS + ".")));
        }
        Moment m = moment(edition, null);
        return new TopStands(STANDS_WINDOW_MINUTES, m.reference(),
                repository.topStands(m.edition(), m.date(), m.hour(), limit));
    }

    /** Lo stesso orario (Europe/Rome) in un altro giorno: 11:30 di sabato 2025 -> 11:30 di sabato 2024. */
    private static OffsetDateTime sameTimeOn(LocalDate day, OffsetDateTime at) {
        if (day == null || at == null) {
            return null;
        }
        return day.atTime(at.atZoneSameInstant(FAIR_ZONE).toLocalTime()).atZone(FAIR_ZONE).toOffsetDateTime();
    }

    /** Gli istanti escono con il fuso di Europe/Rome, come chiede il contratto. */
    private static OffsetDateTime local(OffsetDateTime instant) {
        return instant == null ? null : instant.atZoneSameInstant(FAIR_ZONE).toOffsetDateTime();
    }
}
