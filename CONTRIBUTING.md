# Come lavoriamo sulla repo

## Branch

- `main` contiene solo codice approvato. Niente commit diretti.
- Un branch per issue, con l'id della task nel nome:
  - `feature/F-10-runner-caricamento`
  - `fix/STF-05-doppie-letture`
  - `docs/F-07-definizioni-kpi`
- Prima di aprire la pull request: `git pull --rebase origin main`.

## Commit

Messaggi brevi, al presente, con il tipo davanti:

```
feat: runner di caricamento con COPY in staging
fix: conversione UTC -> Europe/Rome sui tornelli 2025
docs: definizioni KPI per il SAL 1
chore: aggiorna docker-compose
```

## Pull request

- Titolo come il commit principale, descrizione dal template.
- Nella descrizione: `Closes #<numero issue>`. Così l'issue si chiude da sola al merge e il Project si aggiorna.
- Almeno **una review**. Sulle parti condivise (`db/`, `api/openapi.yaml`, `docs/`) la review la fa una persona dell'altro team: è la collaborazione BID/BAD che il cliente valuta.
- Chi approva deve saper spiegare il codice che approva.

## Database

- Lo schema cambia **solo** con una nuova migrazione in `db/migration/` (`V<n>__descrizione.sql`).
- Una migrazione già su `main` non si modifica mai.
- Dopo il 30/10 schema e OpenAPI sono congelati: ogni cambiamento passa da una issue discussa con l'altro team.

## Dati

- I file del kickoff stanno in `data/raw/` e **non entrano in Git**. Se `git status` li mostra, fermati e controlla `.gitignore`.
- Nessun dato personale in issue, commit, screenshot o log.
