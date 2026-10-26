# Come lavoriamo sulla repo

## Branch

- `main` contiene solo codice approvato. Niente commit diretti.
- Un branch per issue, con prefisso e id della task: `feat/F-10-runner-caricamento`, `fix/STF-05-doppie-letture`, `docs/F-07-definizioni-kpi`, `test/POR-08-isolamento`.
- Prima di aprire la pull request: `git pull --rebase origin main`.

## Commit

Messaggi brevi, al presente, con il tipo davanti: `feat:`, `fix:`, `docs:`, `test:`, `chore:`.

```
feat: runner di caricamento con COPY in staging
fix: conversione UTC -> Europe/Rome sui tornelli 2025
```

## Pull request

- Nella descrizione: `Closes #<numero issue>`. L'issue si chiude al merge e il Project si aggiorna.
- Descrivere scopo, test eseguiti, impatto su schema/API/KPI e note per la demo.
- Almeno **una review**. Le richieste arrivano in automatico ai due team leader (`.github/CODEOWNERS`).
- Cambiamenti a modello dati o KPI richiedono la revisione congiunta di una persona BAD e una BID: è la collaborazione che il cliente valuta.
- Chi approva deve saper spiegare il codice che approva.

## Database

- Lo schema cambia **solo** con una nuova migrazione in `db/migrations/` (`V<n>__descrizione.sql`). Una migrazione già su `main` non si modifica mai: la CI blocca la PR.
- Le viste dei KPI stanno in `db/views/` e si possono modificare.
- Prima di aprire la PR: `bash scripts/check-db.sh` (serve `docker compose up -d`).
- Dopo il 30/10 schema e OpenAPI sono congelati: ogni cambiamento passa da una issue discussa con l'altro team.

## Power Platform

- Nel repository va la soluzione **spacchettata** (`powerplatform/solutions/LaboratorioIntegrato/`), mai lo zip: lo produce `scripts/pp-export.ps1`.
- Ogni componente si crea dentro la soluzione `LaboratorioIntegrato`, con publisher `kineticteam` (prefisso `kteam`).
- Un'esportazione alla volta: avvisa il team prima di lanciare lo script. I conflitti si risolvono ri-esportando, non modificando l'XML a mano.
- Dettagli in [powerplatform/README.md](powerplatform/README.md).

## Dati

- I file del kickoff stanno in `data/raw/` e **non entrano in Git**. Se `git status` li mostra, fermati e controlla `.gitignore`.
- Nessun dato personale o segreto in issue, commit, test, log o screenshot. Per i test usare dati sintetici (`data/samples/`).
