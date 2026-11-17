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

L'API non possiede lo schema: Flyway punta a `../db/migrations`, `../db/views` e `../db/permissions`, le stesse cartelle usate da Docker Compose. Non creare migrazioni dentro `api/`.

## Test

`src/test/java/it/arcade/`: gli unit test stanno accanto ai pacchetti che provano; `integration/` usa Testcontainers con un PostgreSQL vero; `security/` verifica che un espositore non legga i dati di un altro e che i contatti dei minori non escano.

Gli endpoint si concordano con il BAD e si documentano prima di congelare il contratto.

## Avviare lo scheletro (F-09)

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
- **Utenti di prova**: `staff.regia` (STAFF) e `lumen.games` (ESPOSITORE, `ESP042`), con la password `ARCADE_DEMO_PASSWORD`, tenuta in memoria solo come hash BCrypt. Sono in `application.properties` finché gli account non stanno nel database (POR-06): allora basterà un'altra implementazione di `UserDirectory`.
- **Chiavi API**: una per servizio, così la chiave dei tornelli non può creare contratti. In Power Platform la chiave va in una variabile d'ambiente della soluzione, mai nel repository.
- Una richiesta con chiave e token insieme risponde 401: si usa una credenziale sola.

```bash
curl -s -X POST http://localhost:8080/api/auth/login -H "Content-Type: application/json" -d '{"username": "staff.regia", "password": "<ARCADE_DEMO_PASSWORD>"}'
curl -s http://localhost:8080/api/cruscotto/riepilogo -H "Authorization: Bearer <token>"
curl -s -X POST http://localhost:8080/api/contratti -H "X-API-Key: <ARCADE_API_KEY_POWER_AUTOMATE>" -H "Content-Type: application/json" -d '{}'
```

Ancora da fare: `/cruscotto/stream` per ora vuole l'header `Authorization`, che `EventSource` del browser non sa inviare (D-API-1, con STF-08).
