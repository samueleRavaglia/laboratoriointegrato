package it.arcade.common.response;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.regex.Pattern;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;

/**
 * Legge il contratto openapi.yaml e ne ricava, per ogni operazione, gli esempi di risposta
 * e i ruoli ammessi (x-ruoli, usati dai test di sicurezza di F-14).
 * È il "catalogo" usato da {@link ExampleController}: nessun esempio è scritto nel codice Java.
 */
@Component
public class OpenApiExamples {

    /** Una risposta documentata: codice HTTP, tipo di contenuto ed esempio (può mancare). */
    public record Example(int status, String mediaType, Object body) {
    }

    /**
     * Un'operazione del contratto, per esempio GET /portale/visite.
     * {@code roles} sono i ruoli ammessi (x-ruoli): vuoto per gli endpoint aperti, come /health.
     */
    public record Operation(String method, String pathTemplate, Pattern pathPattern,
                            String operationId, Map<Integer, Example> examples, List<String> roles) {

        /**
         * La risposta normale: 201 se il contratto la documenta (creazione, per esempio POST /contratti,
         * dove 200 è il reinvio dello stesso contratto), altrimenti il primo codice 2xx.
         */
        public int defaultStatus() {
            if (examples.containsKey(201)) {
                return 201;
            }
            return examples.keySet().stream()
                    .filter(code -> code >= 200 && code < 300)
                    .findFirst()
                    .orElseThrow();
        }

        public boolean matches(String path) {
            return pathPattern.matcher(path).matches();
        }
    }

    private static final String CONTRACT = "openapi.yaml";
    private static final List<String> METHODS = List.of("get", "post", "put", "patch", "delete");

    private final Map<String, Object> spec;
    private final List<Operation> operations;

    public OpenApiExamples() {
        this.spec = load();
        this.operations = Collections.unmodifiableList(readOperations());
    }

    public List<Operation> operations() {
        return operations;
    }

    /** L'operazione con questo metodo e questo percorso (senza il prefisso /api). */
    public Optional<Operation> find(String method, String path) {
        return candidates(path).stream()
                .filter(op -> op.method().equalsIgnoreCase(method))
                .findFirst();
    }

    /** I metodi documentati per un percorso: servono per rispondere 405 con l'header Allow. */
    public List<String> methodsFor(String path) {
        return candidates(path).stream().map(Operation::method).distinct().toList();
    }

    // Prima i percorsi senza parametri: /portale/contatti/export vince su eventuali /{codice}.
    private List<Operation> candidates(String path) {
        return operations.stream()
                .filter(op -> op.matches(path))
                .sorted(Comparator.comparing((Operation op) -> op.pathTemplate().contains("{")))
                .toList();
    }

    @SuppressWarnings("unchecked")
    private List<Operation> readOperations() {
        List<Operation> result = new ArrayList<>();
        Map<String, Object> paths = (Map<String, Object>) spec.get("paths");
        for (Map.Entry<String, Object> path : paths.entrySet()) {
            Map<String, Object> item = (Map<String, Object>) path.getValue();
            for (String method : METHODS) {
                Map<String, Object> op = (Map<String, Object>) item.get(method);
                if (op == null) {
                    continue;
                }
                Map<Integer, Example> examples = new TreeMap<>();
                Map<String, Object> responses = (Map<String, Object>) op.get("responses");
                for (Map.Entry<String, Object> response : responses.entrySet()) {
                    int status = Integer.parseInt(response.getKey());
                    examples.put(status, toExample(status, resolve((Map<String, Object>) response.getValue())));
                }
                List<String> roles = (List<String>) op.getOrDefault("x-ruoli", List.of());
                result.add(new Operation(method.toUpperCase(), path.getKey(), toPattern(path.getKey()),
                        (String) op.get("operationId"), Collections.unmodifiableMap(examples), List.copyOf(roles)));
            }
        }
        return result;
    }

    @SuppressWarnings("unchecked")
    private static Example toExample(int status, Map<String, Object> response) {
        Map<String, Object> content = (Map<String, Object>) response.get("content");
        if (content == null || content.isEmpty()) {
            return new Example(status, null, null);
        }
        Map.Entry<String, Object> first = content.entrySet().iterator().next();
        Map<String, Object> media = (Map<String, Object>) first.getValue();
        return new Example(status, first.getKey(), media.get("example"));
    }

    /** Segue un $ref del tipo #/components/responses/NonTrovato fino alla risposta vera. */
    @SuppressWarnings("unchecked")
    private Map<String, Object> resolve(Map<String, Object> node) {
        Object ref = node.get("$ref");
        if (!(ref instanceof String target)) {
            return node;
        }
        Object current = spec;
        for (String key : target.replaceFirst("^#/", "").split("/")) {
            current = ((Map<String, Object>) current).get(key);
        }
        return resolve((Map<String, Object>) current);
    }

    /** /stand/{codice}/scansioni diventa ^/stand/[^/]+/scansioni$ */
    private static Pattern toPattern(String template) {
        StringBuilder regex = new StringBuilder("^");
        for (String part : template.split("(?=\\{)|(?<=\\})")) {
            regex.append(part.startsWith("{") ? "[^/]+" : Pattern.quote(part));
        }
        return Pattern.compile(regex.append("$").toString());
    }

    private static Map<String, Object> load() {
        Yaml yaml = new Yaml(new SafeConstructor(new LoaderOptions()));
        try (InputStream in = new ClassPathResource(CONTRACT).getInputStream()) {
            Map<String, Object> loaded = yaml.load(in);
            return new LinkedHashMap<>(loaded);
        } catch (IOException e) {
            throw new UncheckedIOException("Contratto " + CONTRACT + " non trovato nel classpath", e);
        }
    }
}
