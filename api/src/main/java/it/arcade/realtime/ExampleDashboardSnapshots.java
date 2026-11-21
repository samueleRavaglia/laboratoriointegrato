package it.arcade.realtime;

import org.springframework.stereotype.Component;

import it.arcade.common.response.OpenApiExamples;

/**
 * Contenuto provvisorio degli eventi: gli esempi del contratto per GET /cruscotto/riepilogo e GET /cruscotto/stand,
 * gli stessi che oggi restituiscono quei GET (scheletro F-09). Da sostituire con le viste mart quando arriva F-18.
 */
@Component
public class ExampleDashboardSnapshots implements DashboardSnapshots {

    private final Object summary;
    private final Object topStands;

    public ExampleDashboardSnapshots(OpenApiExamples contract) {
        this.summary = example(contract, "/cruscotto/riepilogo");
        this.topStands = example(contract, "/cruscotto/stand");
    }

    @Override
    public Object summary(Integer edition) {
        return summary;
    }

    @Override
    public Object topStands(Integer edition) {
        return topStands;
    }

    private static Object example(OpenApiExamples contract, String path) {
        OpenApiExamples.Operation operation = contract.find("GET", path)
                .orElseThrow(() -> new IllegalStateException("Il contratto non ha GET " + path));
        return operation.examples().get(operation.defaultStatus()).body();
    }
}
