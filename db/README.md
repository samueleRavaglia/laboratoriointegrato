# Database condiviso

PostgreSQL è la fonte autorevole dei dati condivisi. Quattro schemi: `staging` (file grezzi), `core` (modello a stella), `mart` (viste KPI), `qualita` (anomalie). Il perché è in [docs/architettura.md](../docs/architettura.md), D2.

## Dove va cosa

| Cartella | Cosa contiene | Tipo Flyway | Si può modificare? |
|---|---|---|---|
| `migrations/` | Tabelle, vincoli, indici: `V<n>__descrizione.sql` | versionata | **No**, mai dopo il merge su `main`: si scrive una nuova migrazione |
| `views/` | Viste `mart` con i KPI: `R__<nn>_nome.sql` | ripetibile | **Sì**: Flyway la rilancia quando il file cambia |
| `permissions/` | Ruoli e GRANT, anche Row Level Security: `R__9<n>_nome.sql` | ripetibile | Sì |
| `tests/` | Test SQL: `t<nnn>_nome.sql`, falliscono con `RAISE EXCEPTION` | — | Sì |

Gli indici stanno nella migrazione della tabella a cui appartengono, non in una cartella a parte.

## Perché le viste sono ripetibili

Il cliente cambierà le definizioni dei KPI (la commessa lo prevede). Una vista in una migrazione versionata non si potrebbe correggere: ne servirebbe una nuova ogni volta. Come file ripetibile si modifica il file, si apre la PR e al riavvio Flyway la riapplica.

Le ripetibili girano **dopo** tutte le versionate, in ordine alfabetico del nome. Il numero dopo `R__` stabilisce l'ordine: `R__10_...` fino a `R__59_...` per le viste (prima quelle di base, poi quelle che le usano), `R__90_...` e oltre per i permessi. Ogni file inizia con `DROP VIEW IF EXISTS ... CASCADE;` e poi `CREATE VIEW`, perché `CREATE OR REPLACE` non permette di togliere colonne.

## Convenzioni

- Un argomento per migrazione: `V2__staging.sql`, `V3__core_dimensioni.sql`, `V4__core_fatti.sql`.
- Documentare chiavi, granularità e regole di deduplicazione con `COMMENT ON`.
- Non confondere biglietti venduti, ingressi registrati, persone uniche e scansioni agli stand.
- Una fonte ufficiale per ciascun KPI: la vista in `views/`. API e Power BI la leggono, non la ricalcolano.
- `timestamptz` per ogni data e ora, orario di riferimento `Europe/Rome`.

## Provare le modifiche

```bash
docker compose up -d          # applica tutto con Flyway
docker compose logs flyway    # esito
bash scripts/check-db.sh      # ricrea un database vuoto, applica tutto, esegue db/tests
```

`check-db.sh` gira anche in automatico su ogni pull request che tocca `db/` (`.github/workflows/db-check.yml`).
