// Simulatore di giornata (STF-07): rimanda all'API le letture ai tornelli di un giorno 2025, al ritmo
// dell'orologio simulato, come farebbero i tornelli veri durante la fiera. Lo lancia scripts/simula-giornata.sh.
//
// Un solo file, solo la libreria standard di Java 21: si esegue con "java Simulatore.java ..." senza compilare.
//
// Argomenti:
//   1 file CSV delle letture, ordinate nel tempo: codice_biglietto,varco,letto_il (secondi dal 1970),esito_varco (t/f)
//   2 indirizzo dell'API (http://localhost:8080/api)
//   3 chiave del servizio tornelli (ARCADE_API_KEY_TORNELLI)
//   4 ora simulata di partenza, 5 ora reale di partenza (secondi dal 1970), 6 velocita'
//
// L'ora simulata e' la stessa che usa l'API (it.arcade.config.FairClock):
//   ora simulata = partenza simulata + (adesso - partenza reale) x velocita'
// Ogni secondo si mandano le letture con letto_il <= ora simulata, al massimo 500 per chiamata (POST /varchi/letture).

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class Simulatore {

    static final ZoneId FIERA = ZoneId.of("Europe/Rome");
    static final int MASSIMO_PER_CHIAMATA = 500;
    static final DateTimeFormatter ISO = DateTimeFormatter.ISO_OFFSET_DATE_TIME;
    static final DateTimeFormatter ORA = DateTimeFormatter.ofPattern("HH:mm").withZone(FIERA);
    static final Pattern REGISTRATE = Pattern.compile("\"registrate\"\\s*:\\s*(\\d+)");

    record Lettura(String codice, String varco, Instant lettoIl, boolean esito) {
        String json() {
            return "{\"edizione\":" + lettoIl.atZone(FIERA).getYear()
                    + ",\"codice_biglietto\":\"" + codice + "\""
                    + ",\"varco\":\"" + varco + "\""
                    + ",\"letto_il\":\"" + ISO.format(lettoIl.atZone(FIERA).toOffsetDateTime()) + "\""
                    + ",\"esito_varco\":" + esito + "}";
        }
    }

    public static void main(String[] args) throws Exception {
        if (args.length != 6) {
            System.err.println("Uso: java Simulatore.java <letture.csv> <api> <chiave> <partenza simulata> <partenza reale> <velocita>");
            System.exit(2);
        }
        List<Lettura> letture = leggi(Path.of(args[0]));
        String api = args[1].replaceAll("/+$", "");
        String chiave = args[2];
        Instant partenzaSimulata = Instant.ofEpochSecond(Long.parseLong(args[3]));
        Instant partenzaReale = Instant.ofEpochSecond(Long.parseLong(args[4]));
        double velocita = Double.parseDouble(args[5]);

        HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
        System.out.printf("%,d letture da rimandare, velocita' %sx: una giornata di 10 ore dura circa %d minuti.%n",
                letture.size(), args[5], Math.round(600 / velocita));

        int inviate = 0, registrate = 0;
        String ultimaOraMostrata = "";
        while (inviate < letture.size()) {
            Instant oraSimulata = partenzaSimulata.plusMillis(
                    Math.round(Duration.between(partenzaReale, Instant.now()).toMillis() * velocita));
            List<Lettura> blocco = new ArrayList<>();
            while (inviate + blocco.size() < letture.size()
                    && !letture.get(inviate + blocco.size()).lettoIl().isAfter(oraSimulata)
                    && blocco.size() < MASSIMO_PER_CHIAMATA) {
                blocco.add(letture.get(inviate + blocco.size()));
            }
            if (!blocco.isEmpty()) {
                registrate += invia(http, api, chiave, blocco);
                inviate += blocco.size();
            }
            if (inviate < letture.size()
                    && Duration.between(letture.get(inviate).lettoIl(), oraSimulata).toMinutes() > 5) {
                System.out.printf("Il simulatore e' indietro di %d minuti simulati: l'API non regge questa velocita', riducila.%n",
                        Duration.between(letture.get(inviate).lettoIl(), oraSimulata).toMinutes());
            }
            String ora = ORA.format(oraSimulata);
            if (!ora.substring(0, 2).equals(ultimaOraMostrata)) {
                ultimaOraMostrata = ora.substring(0, 2);
                System.out.printf("ore %s · %,d letture inviate, %,d registrate%n", ora, inviate, registrate);
            }
            if (blocco.size() < MASSIMO_PER_CHIAMATA) {
                Thread.sleep(1000);   // in pari con l'ora simulata: si aspetta il secondo dopo
            }
        }
        System.out.printf("Fine: %,d letture inviate, %,d registrate come nuove.%n", inviate, registrate);
    }

    static List<Lettura> leggi(Path file) throws Exception {
        List<Lettura> letture = new ArrayList<>();
        for (String riga : Files.readAllLines(file)) {
            if (riga.isBlank()) {
                continue;
            }
            String[] c = riga.split(",");
            letture.add(new Lettura(c[0], c[1], Instant.ofEpochSecond(Long.parseLong(c[2])), c[3].startsWith("t")));
        }
        return letture;
    }

    /** Una chiamata POST /varchi/letture; restituisce quante letture l'API ha registrato. Un nuovo tentativo se fallisce. */
    static int invia(HttpClient http, String api, String chiave, List<Lettura> blocco) throws Exception {
        StringBuilder corpo = new StringBuilder("{\"letture\":[");
        for (int i = 0; i < blocco.size(); i++) {
            corpo.append(i == 0 ? "" : ",").append(blocco.get(i).json());
        }
        corpo.append("]}");
        HttpRequest richiesta = HttpRequest.newBuilder(URI.create(api + "/varchi/letture"))
                .timeout(Duration.ofSeconds(30))
                .header("Content-Type", "application/json")
                .header("X-API-Key", chiave)
                .POST(HttpRequest.BodyPublishers.ofString(corpo.toString()))
                .build();
        for (int tentativo = 1; ; tentativo++) {
            HttpResponse<String> risposta;
            try {
                risposta = http.send(richiesta, HttpResponse.BodyHandlers.ofString());
            } catch (java.io.IOException e) {
                risposta = null;
            }
            if (risposta != null && risposta.statusCode() == 200) {
                Matcher m = REGISTRATE.matcher(risposta.body());
                return m.find() ? Integer.parseInt(m.group(1)) : 0;
            }
            if (risposta != null && (risposta.statusCode() == 401 || risposta.statusCode() == 403)) {
                System.err.println("L'API rifiuta la chiave dei tornelli: controlla ARCADE_API_KEY_TORNELLI in .env.");
                System.exit(1);
            }
            if (tentativo == 3) {
                System.err.println("L'API non risponde (" + (risposta == null ? "nessuna risposta" : "HTTP " + risposta.statusCode())
                        + "): simulazione interrotta.");
                System.exit(1);
            }
            Thread.sleep(2000);
        }
    }
}
