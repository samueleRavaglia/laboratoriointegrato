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

Il cruscotto resta collegato a `/api/cruscotto/stream` (STF-08): i numeri cambiano appena arrivano letture ai varchi, senza ricaricare. Gli ingressi per ora si rileggono ogni 30 secondi. Se lo stream non risponde il cruscotto legge ogni 15 secondi e riprova lo stream dopo 30. Con `?data=` (un giorno passato) usa solo la lettura periodica.

Per rivedere un giorno passato si aggiungono i parametri all'indirizzo, che il cruscotto passa all'API: `http://localhost:8081/staff-dashboard/?edizione=2025&data=2025-12-20`.

## Demo dal vivo: il simulatore di giornata (STF-07)

Per mostrare il cruscotto mentre i numeri cambiano, con l'API avviata e i dati 2024–2025 caricati:

```bash
bash scripts/simula-giornata.sh avvia 2025-12-20 60 09:00
```

Riproduce sabato 20/12/2025 come sabato 19/12/2026, dalle 9:00, a velocità 60: un'ora di fiera ogni minuto, l'intera giornata in circa 10 minuti. Le letture passano da `POST /api/varchi/letture` come quelle dei tornelli veri, quindi valgono le stesse regole: alla fine la giornata simulata ha gli stessi numeri di quella vera (21.304 ingressi validi, 421 doppie letture, 84 antipassback, 14 codici falsi).

- **Il cruscotto lo dice:** fascia SIMULAZIONE in alto, orologio con l'ora simulata. Il confronto con l'anno prima è 0%, perché la giornata riprodotta è proprio quella del 2025.
- **Biglietti:** il simulatore copia i biglietti 2025 come biglietti 2026 con il prefisso `S26` (sorgente `simulatore`), senza toccare quelli veri o d'esempio.
- **Velocità:** oltre 100 l'API non riesce a registrare il picco delle 10–11 in tempo; il simulatore avvisa se resta indietro.
- **Alla chiusura** (le 19:00 simulate) l'orologio si ferma e il cruscotto resta sulla giornata finita.
- **Per finire:** `bash scripts/simula-giornata.sh ferma` riporta l'ora vera; `bash scripts/simula-giornata.sh pulisci` cancella anche biglietti e letture della simulazione.

Serve Java 21 sul PC, oppure Docker: senza `java` lo script usa l'immagine Maven già usata per l'API.

