package it.arcade.analytics;

import java.time.LocalDate;

import jakarta.servlet.http.HttpServletResponse;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Letture del cruscotto staff (F-18, STF-06) sulle viste mart, solo per il ruolo STAFF (SecurityConfig).
 * Sostituiscono gli esempi dello scheletro F-09 per questi tre percorsi; /cruscotto/stream resta a STF-08.
 *
 * <p>Parametri facoltativi: edizione (se manca, quella del giorno) e data (se manca, oggi in Europe/Rome).
 */
@RestController
public class DashboardController {

    static final String SIMULATION_HEADER = "X-Arcade-Simulazione";

    private final DashboardService service;

    public DashboardController(DashboardService service) {
        this.service = service;
    }

    @GetMapping("/cruscotto/riepilogo")
    public DashboardSummary summary(
            @RequestParam(name = "edizione", required = false) Integer edition,
            @RequestParam(name = "data", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            HttpServletResponse response) {
        markSimulation(response);
        return service.summary(edition, date);
    }

    @GetMapping("/cruscotto/ingressi-orari")
    public HourlyEntries hourlyEntries(
            @RequestParam(name = "edizione", required = false) Integer edition,
            @RequestParam(name = "data", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            HttpServletResponse response) {
        markSimulation(response);
        return service.hourlyEntries(edition, date);
    }

    @GetMapping("/cruscotto/stand")
    public TopStands topStands(
            @RequestParam(name = "edizione", required = false) Integer edition,
            @RequestParam(name = "limite", defaultValue = "3") int limit,
            HttpServletResponse response) {
        markSimulation(response);
        return service.topStands(edition, limit);
    }

    /**
     * Durante una simulazione (STF-07) le risposte portano l'header {@value #SIMULATION_HEADER}: il cruscotto mostra
     * la fascia SIMULAZIONE e nessuno scambia la giornata riprodotta per la fiera vera. Come X-Arcade-Esempio
     * dello scheletro, e' un'informazione sulla risposta e non cambia il contenuto del contratto.
     */
    private void markSimulation(HttpServletResponse response) {
        if (service.simulated()) {
            response.setHeader(SIMULATION_HEADER, "true");
        }
    }
}
