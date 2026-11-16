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
