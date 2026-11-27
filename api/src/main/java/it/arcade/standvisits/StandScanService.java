package it.arcade.standvisits;

import java.util.List;

import org.springframework.stereotype.Service;

import it.arcade.common.exception.Problems;
import it.arcade.common.validation.FieldError;
import tools.jackson.databind.JsonNode;

/**
 * Registra una scansione allo stand arrivata dall'app del BAD (POR-03).
 *
 * <ol>
 *   <li>lo stand dell'indirizzo deve esistere → altrimenti 404;</li>
 *   <li>campi della scansione (StandScanParser) → 422 con l'elenco dei campi sbagliati;</li>
 *   <li>lo stand deve avere un espositore nell'edizione, a cui attribuire visita e contatto → altrimenti 422;</li>
 *   <li>core.registra_scansione(): scansione nuova → 201; stesso id_scansione già ricevuto → 200 con l'esito
 *       salvato, senza contare di nuovo. Lo stesso id su un altro stand è un errore dell'app → 422.</li>
 * </ol>
 *
 * <p>La regola dei minori e del consenso è nella funzione SQL, non qui: chi la legge la trova in un posto solo.
 */
@Service
public class StandScanService {

    public record Result(boolean created, StandScanResult scan) {
    }

    private final StandScanRepository repository;

    public StandScanService(StandScanRepository repository) {
        this.repository = repository;
    }

    public Result register(String standCode, JsonNode body) {
        if (!repository.standExists(standCode)) {
            throw Problems.notFound("Lo stand " + standCode + " non esiste.");
        }
        StandScanParser.Parsed parsed = StandScanParser.parse(body, repository.editions(), repository.provinces());
        if (!parsed.errors().isEmpty()) {
            throw Problems.invalid("La scansione non è valida.", parsed.errors());
        }
        StandScan scan = parsed.scan();
        if (repository.exhibitor(scan.edition(), standCode).isEmpty()) {
            throw Problems.invalid("Lo stand non ha un espositore nell'edizione.", List.of(new FieldError("codice_stand",
                    "Lo stand " + standCode + " non ha un espositore nel " + scan.edition()
                            + ": la scansione non si può attribuire a nessuno")));
        }

        StandScanRepository.Registered registered = repository.register(standCode, scan);
        if (!registered.standCode().equals(standCode)) {
            throw Problems.invalid("id_scansione già usato.", List.of(new FieldError("id_scansione",
                    "Già registrato per lo stand " + registered.standCode() + ": ogni scansione deve avere un id nuovo")));
        }
        return new Result(registered.created(),
                new StandScanResult(scan.id(), registered.standCode(), registered.minor(), registered.contactRegistered()));
    }
}
