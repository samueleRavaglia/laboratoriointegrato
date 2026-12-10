# Web — BID

- `staff-dashboard/`: cruscotto operativo su schermo grande. Mostra «ingressi da» e «presenza stimata», mai un conteggio esatto dei presenti. Specifica e wireframe in [docs/ui/cruscotto-staff.md](../docs/ui/cruscotto-staff.md).
- `exhibitor-portal/`: portale autenticato con le sole metriche dell'espositore connesso, confrontate con la media del padiglione. In `scanner.html` lo scanner allo stand (POR-05): l'espositore registra le visite al proprio stand (`POST /api/portale/scansioni`).
- `sito-app/` e `sito-react/`: sito pubblico della fiera, con acquisto e invii **simulati**, (home, biglietti con pagamento e mail simulati, eventi, vetrina per gli espositori, pagina «La fiera» con domande frequenti, contatti con modulo simulato), su http://localhost:8081/sito-react/. Non chiama l'API e non salva dati; il codice QR lo disegna `qr.js`, senza librerie, e i biglietti (`AM26-…`) non valgono ai varchi. È fatto in **React**: eccezione alla regola qui sotto ("senza framework e senza compilazione"). Il codice sta in `sito-app/`, `sito-react/` è il risultato compilato che nginx serve, quindi per la demo non serve Node. Dopo una modifica: `cd web/sito-app`, `npm ci` la prima volta, poi `npm run build` e si committano tutte e due le cartelle. Oltre a React usa **gsap**, solo per la galleria a fisarmonica degli eventi ([licenza](https://gsap.com/standard-license)). Le foto in `sito-app/public/foto/` sono di repertorio ([licenza Unsplash](https://unsplash.com/license)), non della fiera: l'autore è scritto sotto ognuna nella pagina Eventi.
- `shared/`: codice comune alle pagine: `api.js` (login, token, chiamate a `/api`) e `formato.js` (numeri, date e ore in italiano).

Le autorizzazioni si applicano lato server: non fidarsi di filtri o identificativi controllati dal browser.

## Tecnologia

HTML, CSS e JavaScript del browser, **senza framework e senza compilazione**: ogni file in questa cartella è quello che il browser esegue. Una pagina si legge e si spiega riga per riga, e non serve installare Node.

I numeri non si calcolano qui: arrivano già calcolati dalle viste `mart` attraverso l'API (decisione D4). Le pagine formattano e basta (arrotondamenti, separatori, date).

## Avvio

Le pagine le serve nginx (servizio `web` di `docker-compose.yml`) su **http://localhost:8081**, e lo stesso indirizzo inoltra `/api` all'API Spring Boot sul PC (`web/nginx.conf`): pagine e API stanno sotto lo stesso indirizzo, quindi niente CORS.

1. Database, API e pagine insieme (passi completi e problemi comuni nel [README principale](../README.md#avvio-da-zero)):

   ```bash
   docker compose up -d
   ```

2. Chi sviluppa l'API sul PC con Java 21 ferma quella del container e avvia la sua: le pagine usano la porta 8080 in tutti e due i casi.

   ```bash
   docker compose stop api
   cd api
   ./mvnw spring-boot:run
   ```

3. Apri http://localhost:8081/staff-dashboard/ e accedi con `staff.regia` e la password `ARCADE_DEMO_PASSWORD` di `.env`.

   Area espositori: http://localhost:8081/exhibitor-portal/ con il codice espositore (per esempio `ESP010`) e la stessa password, dopo `bash scripts/crea-account-prova.sh`.

Finché un endpoint non ha il suo controller vero, l'API risponde con l'esempio del contratto (scheletro F-09) e il cruscotto lo dice con l'avviso **DATI DI ESEMPIO** nell'intestazione.

Il cruscotto resta collegato a `/api/cruscotto/stream` (STF-08): i numeri cambiano appena arrivano letture ai varchi, senza ricaricare. Gli ingressi per ora si rileggono ogni 30 secondi. Se lo stream non risponde il cruscotto legge ogni 15 secondi e riprova lo stream dopo 30. Con `?data=` (un giorno passato) usa solo la lettura periodica.

Per rivedere un giorno passato si aggiungono i parametri all'indirizzo, che il cruscotto passa all'API: `http://localhost:8081/staff-dashboard/?edizione=2025&data=2025-12-20`.

## Qualità dei dati (STF-09)

http://localhost:8081/staff-dashboard/qualita.html, con l'account dello staff: quante righe anomale ci sono per ogni codice e se sono state scartate, corrette o solo segnalate. Si filtra per file. Serve a mostrare al cliente che le anomalie sono state gestite.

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

