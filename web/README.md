# Web — BID

- `staff-dashboard/`: cruscotto operativo su schermo grande. Mostra «ingressi da» e «presenza stimata», mai un conteggio esatto dei presenti. Specifica e wireframe in [docs/ui/cruscotto-staff.md](../docs/ui/cruscotto-staff.md).
- `exhibitor-portal/`: portale autenticato con le sole metriche dell'espositore connesso, confrontate con la media del padiglione.
- `shared/`: codice comune alle pagine: `api.js` (login, token, chiamate a `/api`) e `formato.js` (numeri, date e ore in italiano).

Le autorizzazioni si applicano lato server: non fidarsi di filtri o identificativi controllati dal browser.

## Tecnologia

HTML, CSS e JavaScript del browser, **senza framework e senza compilazione**: ogni file in questa cartella è quello che il browser esegue. Una pagina si legge e si spiega riga per riga, e non serve installare Node.

I numeri non si calcolano qui: arrivano già calcolati dalle viste `mart` attraverso l'API (decisione D4). Le pagine formattano e basta (arrotondamenti, separatori, date).

## Avvio

Le pagine le serve nginx (servizio `web` di `docker-compose.yml`) su **http://localhost:8081**, e lo stesso indirizzo inoltra `/api` all'API Spring Boot sul PC (`web/nginx.conf`): pagine e API stanno sotto lo stesso indirizzo, quindi niente CORS.

1. Database e pagine:

   ```bash
   docker compose up -d
   ```

2. API (in un altro terminale, con Java 21; le variabili arrivano da `.env`):

   ```bash
   cd api
   ./mvnw spring-boot:run
   ```

   Senza Java sul PC si può avviare in un container, dalla radice della repo:

   ```bash
   docker run --rm -p 8080:8080 -v "$PWD:/repo" -v arcade-m2:/root/.m2 -w /repo/api maven:3.9.9-eclipse-temurin-21 mvn -q -DskipTests spring-boot:run
   ```

3. Apri http://localhost:8081/staff-dashboard/ e accedi con `staff.regia` e la password `ARCADE_DEMO_PASSWORD` di `.env`.

   Area espositori: http://localhost:8081/exhibitor-portal/ con il codice espositore (per esempio `ESP010`) e la stessa password, dopo `bash scripts/crea-account-prova.sh`.

Finché un endpoint non ha il suo controller vero, l'API risponde con l'esempio del contratto (scheletro F-09) e il cruscotto lo dice con l'avviso **DATI DI ESEMPIO** nell'intestazione.

Per rivedere un giorno passato si aggiungono i parametri all'indirizzo, che il cruscotto passa all'API: `http://localhost:8081/staff-dashboard/?edizione=2025&data=2025-12-20`.
