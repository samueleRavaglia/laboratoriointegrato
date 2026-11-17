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
cd api
./mvnw spring-boot:run      # Windows: mvnw.cmd spring-boot:run
./mvnw test                 # test su tutte le operazioni del contratto
```

L'API risponde su `http://localhost:8080/api`, per esempio `GET http://localhost:8080/api/cruscotto/riepilogo`.

Finché un endpoint non ha il suo controller, risponde con l'**esempio scritto in `openapi.yaml`** (`ExampleController`, pacchetto `common.response`), con l'header `X-Arcade-Esempio: true`:

- la risposta è il 201 se il contratto lo prevede, altrimenti il primo 2xx;
- con l'header `Prefer: code=409` (o un altro codice documentato) si ottiene quell'esempio: utile per provare nei flussi Power Automate anche gli errori 409 e 422;
- un percorso che non è nel contratto risponde 404, un metodo sbagliato 405, sempre in `application/problem+json`.

Quando si scrive il controller vero di un endpoint (COM-06, STF-05, F-18…), Spring usa quello e gli altri continuano a rispondere con gli esempi. Se il contratto cambia, lo scheletro si aggiorna da solo: Maven copia `openapi.yaml` nel pacchetto.

**Lo scheletro non controlla chiave API né token**: l'autenticazione arriva con F-14. Le origini del frontend ammesse in sviluppo (CORS) sono in `src/main/resources/application.properties`.
