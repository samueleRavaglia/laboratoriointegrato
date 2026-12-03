# API — BID

Java / Spring Boot, REST con prefisso `/api` (per esempio `POST /api/contratti`), come nei documenti di integrazione con Power Platform. Il contratto è [`openapi.yaml`](openapi.yaml) in questa cartella: si scrive prima del codice e si congela al SAL 1 ([docs/architettura.md](../docs/architettura.md), D6).

## Pacchetti (uno per dominio, in `src/main/java/it/arcade/`)

| Pacchetto | Responsabilità |
|---|---|
| `editions`, `halls`, `stands`, `exhibitors` | Anagrafiche della fiera |
| `contracts`, `payments` | Scritture da Power Automate (`POST /contratti`, `POST /pagamenti`) |
| `tickets`, `gates` | Biglietti e letture ai varchi (`POST /varchi/letture`) |
| `standvisits`, `contacts` | Scansioni agli stand e contatti, con le tutele sui minori |
| `analytics` | Letture sulle viste `mart`: nessuna formula in Java |
| `realtime` | Aggiornamenti in diretta verso il cruscotto (Server-Sent Events) |
| `security`, `access` | Autenticazione, ruoli `STAFF` / `ESPOSITORE`, isolamento per espositore |
| `audit`, `health`, `config`, `common` | Trasversali |

Ogni pacchetto separa controller, service, repository e DTO.

## Database

L'API non possiede lo schema: lo costruisce Flyway con Docker Compose da `../db/migrations`, `../db/views` e `../db/permissions`. L'API non lancia migrazioni e non vanno create migrazioni dentro `api/`.

L'API si collega con l'utenza **`arcade_api`** (`spring.datasource.*` in `application.properties`): legge le viste `mart` e scrive solo quello che serve agli endpoint di scrittura (`db/permissions/R__91_api.sql`). Per crearla, dalla radice della repo:

```bash
docker compose up -d
bash scripts/crea-utenti-db.sh     # usa API_DB_PASSWORD di .env
```

Le query sono SQL scritto a mano con `JdbcClient` e parametri con nome, nei repository dei pacchetti (per esempio `contracts/ContractRepository`). La connessione si apre alla prima richiesta che usa il database: gli endpoint che rispondono con gli esempi funzionano anche a database spento.

## POST /contratti (COM-06)

Power Automate registra un contratto firmato con la chiave `SERVIZIO_POWER_AUTOMATE`. Le regole sono quelle del contratto OpenAPI:

| Caso | Risposta |
|---|---|
| Contratto nuovo e valido | **201** con `Location: /api/contratti/{codice}` e il contratto riletto da `core` (`origine: power_apps`) |
| Stesso codice e stessi dati (il flusso ritenta) | **200**, nulla di duplicato |
| Stesso codice, dati diversi | **409** `contratto-diverso`, con i campi diversi nel `detail` |
| Stand già venduto nell'edizione | **409** `stand-venduto`, con il contratto che lo occupa |
| Campi mancanti o non validi, A22, somma delle righe, edizione o stand sconosciuti, espositore nuovo senza ragione sociale | **422** con l'elenco `errori` |
| Database spento o irraggiungibile | **503** con `Retry-After: 30`: il flusso può ritentare (non ancora scritto nel contratto OpenAPI) |

- Le regole senza database sono in `contracts/ContractValidator` (importi in `BigDecimal`, tolleranza A22 di 0,01 €, al massimo 2 decimali per gli euro e 4 per lo sconto, così un nuovo tentativo non risulta "diverso" per un arrotondamento).
- `contracts/ContractService` scrive espositore nuovo, contratto e righe in una sola transazione. Se due chiamate arrivano insieme, la chiave primaria e il vincolo `UNIQUE (edizione, codice_stand)` fermano la seconda, che si ripete una volta e risponde 200 o 409.
- Un espositore già in archivio non viene modificato dal contratto: l'anagrafica la gestisce il back-office.

## GET /contratti/{codice} e GET /espositori/{codice} (COM-08)

Letture per il flusso di Power Automate (chiave `SERVIZIO_POWER_AUTOMATE`) e per lo staff: le altre chiavi e gli espositori ricevono 403.

- `GET /contratti/{codice}` restituisce il contratto come lo restituisce `POST /contratti`: testata, righe in ordine di numero e `origine` (`storico` per i contratti caricati dai file, `power_apps` per quelli arrivati dal flusso). Serve al flusso per controllare che un invio sia arrivato.
- `GET /espositori/{codice}` restituisce solo l'anagrafica dell'azienda: codice, ragione sociale, partita IVA, settore, città. Referente ed email non escono mai: l'utenza dell'API non può nemmeno leggerli.
- Un codice che non esiste risponde **404** (`Il contratto C2026-9999 non esiste.`), non più con l'esempio del contratto.

## Area espositori: letture solo dall'`ExhibitorScope` (POR-08)

Gli endpoint `/portale` (POR-07) devono leggere i dati **solo** dentro `access/ExhibitorScope` e solo dalle funzioni `portale.*`, mai dalle viste `mart`:

```java
List<Visita> visite = scope.read(db -> db.sql("SELECT data, ora, visite FROM portale.visite_stand_oraria() WHERE edizione = :e")
        .param("e", 2026).query(Visita.class).list());
```

`scope.read` prende l'espositore dal token (`CurrentUser`), passa al ruolo `arcade_portale` e imposta l'espositore della transazione: il database restituisce solo le sue righe. Una query su `mart` dentro lo scope risponde `permission denied for schema mart` invece di mostrare i dati degli altri espositori. Dettagli e motivi in `docs/security/permessi-database.md`.

## Orologio della fiera e simulatore di giornata (STF-07)

"Adesso", per il cruscotto, lo dà il bean `Clock` (`config/ClockConfig`): è un `config/FairClock`, che usa l'ora vera oppure, se nel database c'è una simulazione in corso (`mart.simulazione`, `db/views/R__16_simulazione.sql`), l'ora simulata:

```
ora simulata = inizio_simulato + (adesso - inizio_reale) x velocita     (ferma a fine_simulata, la chiusura)
```

Lo stato si rilegge al massimo ogni 2 secondi; se il database non risponde vale l'ora vera. Durante una simulazione le risposte di `/cruscotto/*` portano l'header `X-Arcade-Simulazione: true` e il cruscotto mostra la fascia **SIMULAZIONE**.

Lo stato lo scrive `scripts/simula-giornata.sh` in `core.parametro` (righe `simulazione_*`), poi `scripts/simulatore/Simulatore.java` rimanda all'API le letture vere del giorno 2025 scelto, al ritmo dello stesso orologio: un solo file Java senza dipendenze, che si esegue con `java Simulatore.java` senza compilare. Uso e limiti in `web/README.md`.

## GET /portale/stand, /visite, /confronto-padiglione, /contatti (POR-07)

L'area espositori (ruolo ESPOSITORE) in `portal/`: `PortalController`, `PortalService`, `PortalRepository`. Ogni risposta si costruisce in **una** transazione di `ExhibitorScope.read`, quindi con il ruolo `arcade_portale` e solo dalle funzioni `portale.*`; lo stand stesso arriva da `portale.stand_espositore()` (`db/permissions/R__93_portale_stand.sql`).

- **L'espositore viene dal token**, mai dalla richiesta: l'unico parametro è `edizione`.
- **Senza `edizione` si mostra l'ultima in cui l'espositore ha uno stand**, non l'edizione in corso: un espositore 2025 che non ha ancora rinnovato vede il suo ultimo anno invece di un 404. Deciso il 26/11, nel contratto è il parametro `EdizionePortale`.
- **Nessuna formula:** totale e visite per giorno sono somme delle righe orarie (D-API-7); un'ora senza dati resta `null` (A15). La media del padiglione è `null` se il campione è sotto `min_stand_confronto`.
- **Errori:** 404 se l'espositore non ha uno stand in quell'edizione, 422 per un'edizione prima del 2024.
- **`/portale/riepilogo` (POR-10)** viene da `portale.riepilogo_espositore()` (vista `mart.riepilogo_espositore`): visite, differenza con l'anno prima, ora migliore, contatti esportabili, prelazione. Senza scanner i numeri sono `null`; la scadenza della prelazione non è nel database ed è `null`. L'export dei contatti (POR-09) è descritto più sotto.

## GET /cruscotto/stream (STF-08)

Lo schermo dello staff resta collegato e riceve eventi Server-Sent Events (`realtime/DashboardStream`), solo con il ruolo STAFF:

| Evento | Quando | Contenuto |
|---|---|---|
| `riepilogo` | subito alla connessione, poi dopo nuove letture ai varchi (al massimo uno ogni 2 secondi) | come `GET /cruscotto/riepilogo` |
| `stand` | subito alla connessione | come `GET /cruscotto/stand` |
| `battito` | ogni 15 secondi | `{"ora": "2026-12-19T11:42:15+01:00"}`: serve allo schermo per "In diretta" / "Dati in ritardo" / "Collegamento perso"; durante il simulatore di giornata (STF-07) è l'ora simulata e c'è anche `"simulazione": true` |

- `POST /varchi/letture` pubblica l'evento interno `GateReadingsRegistered` **dopo** il commit: lo schermo non mostra mai letture annullate.
- Il contenuto arriva da `DashboardSnapshots`, implementata da `MartDashboardSnapshots` con lo stesso `DashboardService` dei GET (F-18): stesse viste `mart`, stesso orologio della fiera, stessi numeri.
- La connessione dura 30 minuti, poi il cruscotto si ricollega. I cruscotti collegati sono in memoria: va bene con una sola istanza dell'API.
- **Autenticazione (D-API-1, proposta):** `EventSource` non manda l'header `Authorization`, quindi il frontend usa `fetch` in streaming con il token, come per gli altri endpoint:

```js
const response = await fetch("/api/cruscotto/stream", { headers: { Authorization: `Bearer ${token}` } });
const reader = response.body.pipeThrough(new TextDecoderStream()).getReader();
let buffer = "";
for (;;) {
  const { value, done } = await reader.read();
  if (done) break;                                  // chiusa dopo 30 minuti o rete caduta: ricollegarsi
  buffer += value;
  let end;
  while ((end = buffer.indexOf("\n\n")) >= 0) {     // ogni evento finisce con una riga vuota
    const block = buffer.slice(0, end);
    buffer = buffer.slice(end + 2);
    const event = block.match(/^event:(.*)$/m)?.[1];                  // "riepilogo" | "stand" | "battito"
    const data = JSON.parse(block.match(/^data:(.*)$/m)?.[1] ?? "null");
  }
}
```

## GET /portale/contatti/export (POR-09)

L'espositore collegato scarica il CSV dei contatti del suo stand (`?edizione=2026`; senza parametro, l'ultima edizione in cui ha uno stand). È il primo endpoint vero del portale e usa `ExhibitorScope.write`: l'espositore viene dal token, il database restituisce solo le sue righe.

- **Regola unica:** `portale.esporta_contatti()` esporta solo consenso sì e fasce non da minori (14-17, Family…), la stessa regola dei "contatti esportabili" di `mart.contatti_stand`: il numero di righe del file è quello mostrato nel portale (un test lo verifica).
- **Registro:** ogni esportazione scrive in `core.export_contatti` chi, quando, quale edizione e quante righe, nella stessa transazione (per questo `write` e non `read`).
- **File:** colonne del contratto `email;fascia_eta;provincia;interesse;raccolto_il`, UTF-8 con BOM (per Excel in italiano), `;` come separatore, virgolette dove servono, `Cache-Control: no-store`. Un valore che inizia con `=`, `+`, `-` o `@` è preceduto da un apostrofo: Excel lo mostra come testo e non lo esegue come formula (`contacts/ContactCsv`).
- Nome del file: `contatti-<stand>-<edizione>.csv`; con più stand o nessuno, `contatti-<codice espositore>-<edizione>.csv`.

## POST /pagamenti (COM-12)

Power Automate registra un acconto o un saldo 2026 con la chiave `SERVIZIO_POWER_AUTOMATE`. Chiave: **contratto + tipo** (al massimo un acconto e un saldo per contratto).

| Caso | Risposta |
|---|---|
| Pagamento nuovo | **201** con il pagamento riletto da `core` |
| Già presente: arriva la data di pagamento, cambia l'importo o la scadenza | **200**, aggiornato |
| Già presente e identico (il flusso ritenta) | **200**, nessuna scrittura |
| Campi non validi, contratto sconosciuto, contratto **storico**, data di pagamento nel futuro | **422** con l'elenco `errori` |

- **Lo stato non si invia e non si salva:** pagato, da pagare, in ritardo e insoluto li calcola `mart.pagamenti_stato`, che Power BI legge. Un pagamento annullato si rimanda con `pagato_il: null`.
- **Solo contratti arrivati dall'API** (`origine = power_apps`): i contratti 2024–2025 e i loro pagamenti si ricaricano da zero dai file (`etl/sql/03_transform/55_contratti.sql`), quindi un pagamento scritto dall'API su un contratto storico sparirebbe.
- Gli invii dello stesso pagamento si mettono in fila (`pg_advisory_xact_lock`), come in `POST /contratti`.
- L'API può aggiornare solo scadenza, data di pagamento e importo, e non può cancellare pagamenti (`R__91_api.sql`).

## POST /stand/{codice}/scansioni (POR-03)

L'app di scansione del BAD (POR-05) manda ogni scansione allo stand, in tempo reale, con la chiave `SERVIZIO_APP_SCANNER` (`ARCADE_API_KEY_APP_SCANNER` in `.env`). Chiave di idempotenza: **`id_scansione`**, un UUID generato dall'app.

| Caso | Risposta |
|---|---|
| Scansione nuova | **201** con `minore` e `contatto_registrato` |
| Stesso `id_scansione` già ricevuto (l'app era senza rete e rimanda) | **200** con l'esito del primo invio, nulla contato due volte |
| Stand inesistente | **404** |
| Campi non validi, stand senza espositore nell'edizione, stesso `id_scansione` su un altro stand | **422** con l'elenco `errori` |

- **Una regola sola, nel database.** Decide tutto `core.registra_scansione()` (`db/migrations/V13__scansioni_stand.sql`). Salva la scansione in `core.scansione_stand`, aggiunge 1 alla visita di quell'ora in `core.visita_stand_oraria` e, **solo per un adulto con consenso ed email**, salva l'email in `core.persona_contatto` e il contatto in `core.contatto_stand` (stesso id della scansione). Fascia 14-17: `minore: true` e l'email non si salva mai, anche con il consenso.
- **L'API non vede le email.** La funzione è `SECURITY DEFINER` come `core.registra_lettura()`: `arcade_api` la può eseguire ma non ha permessi su scansioni, contatti ed email (`db/permissions/R__91_api.sql`, test `db/tests/t013_scansioni_stand.sql`).
- **Subito nel portale e nel cruscotto.** Le visite finiscono nella stessa tabella delle visite caricate dai file, quindi `mart.visite_stand_oraria`, `mart.contatti_stand` e gli endpoint `/portale/*` e `/cruscotto/stand` le vedono senza altri passaggi. Una scansione fuori dagli orari di apertura resta in `core`, ma non compare nel grafico per ora.
- **Contatti 2026.** Dal file 2025 arrivavano anche contatti di minori e senza consenso, che il portale conta tra gli esclusi. Dall'app arrivano solo i contatti salvabili, quindi nel 2026 gli esclusi sono 0.

Prova con l'API avviata (stand e contratto 2026 devono esistere, per esempio da `POST /contratti`):

```bash
curl -s -X POST http://localhost:8080/api/stand/P1-A02/scansioni \
  -H "X-API-Key: sviluppo-app-scanner" -H "Content-Type: application/json" \
  -d '{"id_scansione":"3f6c2a9e-1b7d-4c55-9a0e-6d2b8f41c7a3","edizione":2026,"scansionata_il":"2026-12-19T12:14:31+01:00",
       "codice_biglietto":"T26004217","fascia_eta":"25-34","provincia":"MI","consenso_marketing":true,
       "email":"visitatore@esempio.invalid","interesse":"Giochi indie"}'
```

## POST /varchi/letture (STF-05)

Tornelli e simulatore inviano da 1 a 500 letture per chiamata con la chiave `SERVIZIO_TORNELLI`. Ogni lettura è classificata da **`core.registra_lettura()`**, la stessa funzione SQL del caricamento dai file (V5): valido, doppia lettura entro 10 secondi (A10), codice mai venduto (A11), antipassback (A12) o respinto. Le letture valide entrano subito in `core.ingresso`, quindi le viste del cruscotto (`mart.ingressi_quarto_ora`…) le contano alla lettura successiva.

- **Ogni lettura conta da sola:** una lettura sbagliata (varco sconosciuto, data senza fuso orario, campo mancante) finisce in `scarti` con la sua posizione (`indice`, da 0) e i campi sbagliati; le altre vengono registrate. La risposta è 422 solo se è sbagliato il corpo intero (manca `letture`, lista vuota, più di 500).
- **Ordine di tempo:** le letture di un blocco si elaborano per `letto_il`, non nell'ordine di invio, perché la regola guarda le letture già registrate.
- **Nuovi tentativi (D-API-3):** una lettura uguale a una già registrata (edizione, codice, varco, istante, esito: la chiave della regola A23) non si registra di nuovo e si conta in `gia_presenti`.
- **Chiamate contemporanee:** il blocco intero passa in una transazione che prima blocca i codici biglietto (`pg_advisory_xact_lock`, in ordine, così non ci sono deadlock): due tornelli o due tentativi con lo stesso codice si mettono in fila.
- **Permessi:** l'utenza `arcade_api` può solo eseguire la funzione, che gira con i diritti del proprietario (`SECURITY DEFINER`, `search_path` fisso; `EXECUTE` tolto a PUBLIC). Non scrive direttamente in `core.ingresso`, non legge `core.biglietto` e non entra in `qualita`.
- Prima della fiera vanno caricati i biglietti 2026 (`scripts/carica-dati.sh`): senza biglietto ogni lettura risulta codice sconosciuto.

## GET /qualita/anomalie (STF-09)

Solo STAFF, in `quality/`. Conta le anomalie per codice e azione dalla vista `mart.qualita_anomalie` (`db/views/R__50_qualita_anomalie.sql`): l'API non legge lo schema `qualita` e dalle singole righe non esce nulla (né chiave, né riga, né il testo, che può contenere codici espositore). Filtri facoltativi: `sorgente` ed `edizione` (l'anno nel nome del file); senza filtri conta tutto il registro. La pagina è `web/staff-dashboard/qualita.html`.

## GET /cruscotto/riepilogo, /ingressi-orari, /stand (F-18)

Le letture del cruscotto staff (ruolo STAFF) vengono dalle viste `mart`, non più dagli esempi dello scheletro: `analytics/DashboardController`, `DashboardService`, `DashboardRepository`.

| Parametro | Se manca |
|---|---|
| `data` | oggi (Europe/Rome) |
| `edizione` | l'anno della data |

**Istante di riferimento.** Per il giorno di oggi è adesso: il cruscotto è in diretta. Per un altro giorno è la chiusura (le 19:00 delle viste), così `?data=2025-12-20` mostra i numeri finali di quel giorno. L'orologio è un bean (`config/ClockConfig`): i test lo fermano.

| Numero | Vista | Regola |
|---|---|---|
| Presenza stimata | `mart.presenza_stimata` | ultimo istante (ogni 15 minuti) non successivo al riferimento |
| Ingressi di oggi | `mart.ingressi_quarto_ora` | tutti i quarti d'ora iniziati, quello in corso compreso: il numero sale in diretta |
| Ultima ora di un varco | `mart.ingressi_quarto_ora` | gli ultimi quattro quarti d'ora chiusi |
| Confronto con l'anno prima | le stesse viste | stesso giorno di fiera, stessa ora, all'ultimo quarto d'ora chiuso; `null` se l'anno prima non c'è |
| Varco fermo | `mart.ingressi_quarto_ora` | ultimo quarto d'ora chiuso a 0 **mentre nel resto della fiera qualcuno entra**: dopo le 17:30, quando gli ingressi chiudono, nessun varco risulta fermo |
| Tentativi non validi | `mart.tentativi_non_validi` | l'ora del riferimento (granularità oraria, D-API-8) |
| Stand più visitati | `mart.visite_stand_oraria` | l'ora del riferimento; vuoto finché non arrivano le scansioni (POR-03, F-12) |
| Nomi, calendario, ultimo passaggio | `mart.padiglione`, `mart.giorno_fiera`, `mart.ultimo_passaggio_varco` | `db/views/R__15_cruscotto_supporto.sql` |

**Prestazioni.** Le query passano gli istanti come costanti: con un join sull'istante, `mart.presenza_stimata` calcolerebbe la stima per tutti i quarti d'ora del giorno (secondi invece di millisecondi). Le connessioni dell'API girano con `jit = off` (`application.properties`). Riepilogo di un giorno di fiera a caldo: circa 0,2 s.

## API raggiungibile da Power Platform (F-19)

Power Platform non vede `localhost`. Da questo PC un Dev Tunnel di Microsoft espone un gateway nginx (`api/gateway/nginx.conf`, servizio `gateway` del profilo `tunnel`), che lascia passare solo gli endpoint dei servizi con `X-API-Key`: contratti, pagamenti, espositori, scansioni e `/health`. Tutto il resto da Internet risponde 404.

```bash
bash scripts/apri-tunnel.sh avvia          # chiavi nuove in .env, poi gateway + tunnel
bash scripts/genera-connettore.sh          # specifica del connettore da openapi.yaml, dopo ogni modifica del contratto
```

Le chiavi di sviluppo sono nel repository, quindi lo script non apre il tunnel finché `.env` non ne ha di nuove. Passi per il BID e per il BAD: `powerplatform/connector/README.md`. La decisione e le alternative scartate sono in `docs/api/integrazione-power-platform.md`.

## Test

`src/test/java/it/arcade/`: gli unit test stanno accanto ai pacchetti che provano; i test d'integrazione estendono `integration/DatabaseTest`, che avvia con Testcontainers un PostgreSQL 16.4 vero (serve Docker acceso), costruisce lo schema con Flyway dalle cartelle di `db/` e collega l'API con l'utenza `arcade_api`; `security/` verifica che un espositore non legga i dati di un altro e che i contatti dei minori non escano.

- **Scenario della demo** (`integration/DemoScenarioIntegrationTest`, CON-03): il percorso completo solo attraverso gli endpoint HTTP, in un unico database — contratto da Power Automate, account senza password, password dallo staff, login, pagamento che in `mart.pagamenti_stato` passa da "da pagare" a "pagato", letture ai varchi contate dal cruscotto, export dei contatti senza minori, un secondo espositore che non vede nulla del primo. Se fallisce questo, la demo del SAL non funziona.
- **CI** (`.github/workflows/api-check.yml`): su ogni PR e push su `main` che tocca `api/**` o `db/**`, GitHub esegue `./mvnw -B -ntp test` con Java 21 (circa un minuto e mezzo, di cui una parte per scaricare l'immagine di PostgreSQL). Se un test fallisce, i report sono nella pagina della run, alla voce *Artifacts* (`report-test-api`). I test SQL del database restano in `db-check.yml`.

Gli endpoint si concordano con il BAD e si documentano prima di congelare il contratto.

## Avviare l'API

**Per provarla basta Docker.** `docker compose up -d`, dalla radice della repo, la compila con `Dockerfile` e la avvia su `http://localhost:8080/api` insieme a database, migrazioni e utenze (CON-04, [README principale](../README.md#avvio-da-zero)). Dopo una modifica al codice si ricompila con `docker compose up -d --build api`. Le variabili arrivano da `.env`, l'indirizzo del database lo imposta il compose.

**Per svilupparla** conviene `./mvnw` sul PC, come sotto. Prima si ferma quella del container: `docker compose stop api`.

### Con Java sul PC (scheletro F-09)

Serve solo **Java 21** (per esempio Eclipse Temurin: `winget install EclipseAdoptium.Temurin.21.JDK`). Maven non va installato: lo scarica il wrapper `mvnw` alla prima esecuzione.

```bash
cp .env.example .env        # una volta, dalla radice della repo (Windows: copy .env.example .env)
cd api
./mvnw spring-boot:run      # Windows: mvnw.cmd spring-boot:run
./mvnw test                 # test su tutte le operazioni del contratto e sulle regole di accesso
```

L'API legge i segreti da `../.env` (o da variabili d'ambiente con lo stesso nome): senza `ARCADE_JWT_SECRET` non parte. I test non hanno bisogno di `.env`: usano i valori di `src/test/resources/application-test.properties`.

L'API risponde su `http://localhost:8080/api`, per esempio `GET http://localhost:8080/api/cruscotto/riepilogo`.

Finché un endpoint non ha il suo controller, risponde con l'**esempio scritto in `openapi.yaml`** (`ExampleController`, pacchetto `common.response`), con l'header `X-Arcade-Esempio: true`:

- la risposta è il 201 se il contratto lo prevede, altrimenti il primo 2xx;
- con l'header `Prefer: code=409` (o un altro codice documentato) si ottiene quell'esempio: utile per provare nei flussi Power Automate anche gli errori 409 e 422;
- un percorso che non è nel contratto risponde 404, un metodo sbagliato 405, sempre in `application/problem+json`.

Quando si scrive il controller vero di un endpoint (COM-06, STF-05, F-18…), Spring usa quello e gli altri continuano a rispondere con gli esempi. Se il contratto cambia, lo scheletro si aggiorna da solo: Maven copia `openapi.yaml` nel pacchetto.

Le origini del frontend ammesse in sviluppo (CORS) sono in `src/main/resources/application.properties`.

## Autenticazione e ruoli (F-14)

Ogni endpoint accetta solo i ruoli scritti in `x-ruoli` nel contratto. Le regole sono in `security/SecurityConfig.java`, e `SecurityRulesTest` le confronta con `openapi.yaml` endpoint per endpoint: senza credenziali 401, con un ruolo non ammesso 403, con un ruolo ammesso la richiesta passa. Errori in `application/problem+json`, come nel contratto.

| Chi | Come entra | Ruolo |
|---|---|---|
| Staff, espositori | `POST /api/auth/login` con username e password, poi `Authorization: Bearer <token>` | `STAFF`, `ESPOSITORE` |
| Power Automate | `X-API-Key: <ARCADE_API_KEY_POWER_AUTOMATE>` | `SERVIZIO_POWER_AUTOMATE` |
| Tornelli e simulatore | `X-API-Key: <ARCADE_API_KEY_TORNELLI>` | `SERVIZIO_TORNELLI` |
| App scanner degli stand | `X-API-Key: <ARCADE_API_KEY_APP_SCANNER>` | `SERVIZIO_APP_SCANNER` |

- **Token JWT** firmato con `ARCADE_JWT_SECRET` (HS256), valido 8 ore (`arcade.security.token-duration`). Contiene username, ruolo e, per un espositore, il suo codice: un token modificato, scaduto o firmato con un altro segreto risponde 401.
- **L'espositore viene sempre dal token** (D8): i controller del portale usano `CurrentUser.exhibitorCode()`, mai un codice passato dal browser.
- **Staff**: `staff.regia` (STAFF), in `application.properties`, con la password `ARCADE_DEMO_PASSWORD` tenuta in memoria solo come hash BCrypt (`ConfiguredUserDirectory`).
- **Espositori (POR-06)**: gli account stanno in `core.account_espositore` (V10); lo username è il codice espositore (`ESP042`, anche in minuscolo). `CombinedUserDirectory` cerca prima lo staff, poi il database (`DatabaseUserDirectory`, solo per username con la forma `ESP…`: lo staff entra anche a database spento).
  - `POST /contratti` crea l'account dell'espositore **senza password**, nella stessa transazione del contratto: finché la password manca nessuno può entrare.
  - Lo staff imposta la password con `bash scripts/imposta-password-espositore.sh ESP042` (la si scrive da tastiera; nel database finisce solo l'hash BCrypt calcolato da pgcrypto, compatibile con quello di Spring).
  - Per la demo: `bash scripts/crea-account-prova.sh` dopo `carica-dati.sh` crea un account per ogni espositore 2024–2025 con la password `ARCADE_DEMO_PASSWORD`.
  - Un account con `attivo = false` non entra. L'API non può cambiare password né cancellare account (`R__91_api.sql`).
  - Come l'espositore riceve la password nella fiera vera è la decisione aperta D-API-9 (`openapi.yaml`).
- **Chiavi API**: una per servizio, così la chiave dei tornelli non può creare contratti. In Power Platform la chiave va in una variabile d'ambiente della soluzione, mai nel repository.
- Una richiesta con chiave e token insieme risponde 401: si usa una credenziale sola.

```bash
curl -s -X POST http://localhost:8080/api/auth/login -H "Content-Type: application/json" -d '{"username": "staff.regia", "password": "<ARCADE_DEMO_PASSWORD>"}'
curl -s http://localhost:8080/api/cruscotto/riepilogo -H "Authorization: Bearer <token>"
curl -s -X POST http://localhost:8080/api/contratti -H "X-API-Key: <ARCADE_API_KEY_POWER_AUTOMATE>" -H "Content-Type: application/json" -d '{}'
```

Ancora da fare: `/cruscotto/stream` per ora vuole l'header `Authorization`, che `EventSource` del browser non sa inviare (D-API-1, con STF-08).
