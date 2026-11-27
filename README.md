# ARCADE Milano · Laboratorio integrato

Piattaforma unica per la fiera ARCADE Milano: vendita di stand e sponsorizzazioni, acquisizione di biglietteria, tornelli e scanner agli stand, Business Intelligence per organizzatori ed espositori.

Team: 3 BID (Business Intelligence Software Developer) e 4 BAD (Business Application Developer). Il punto d'incontro è il **modello dati condiviso** in PostgreSQL: il BID lo progetta e lo alimenta, il BAD porta i dati commerciali e ci costruisce sopra la BI direzionale.

## Come è organizzata la repo

Le cartelle seguono le responsabilità, non i team ([docs/architettura.md](docs/architettura.md), D1). I nomi del codice sono in inglese, i documenti in italiano.

| Cartella | Contenuto |
|---|---|
| `db/` | Schema PostgreSQL: `migrations/` (versionate), `views/` (KPI, ripetibili), `permissions/`, `tests/`. Vedi [db/README.md](db/README.md) |
| `etl/` | Caricamento dei file sorgente: `extract/`, `staging/`, `sql/01_normalize` → `02_validate` → `03_transform`, `quality-rules/`, `reports/` |
| `api/` | REST API Java / Spring Boot, un pacchetto per dominio in `src/main/java/it/arcade/`. Contratto `openapi.yaml` |
| `web/` | `staff-dashboard/` (cruscotto in fiera), `exhibitor-portal/` (portale espositori), `shared/` |
| `powerplatform/` | `solutions/LaboratorioIntegrato/` (Power Apps e Power Automate spacchettati con `pac`), `environment-variables/`, `powerbi/` (progetto `.pbip`). Vedi [powerplatform/README.md](powerplatform/README.md) |
| `analisi/` | Profilazione esplorativa dei dati: riproduce i numeri di `docs/analisi-dati.md` |
| `data/` | `raw/` (**non in Git**), `reference/` (tabelle di decodifica), `samples/` (solo dati sintetici) |
| `docs/` | Analisi, architettura, KPI, dizionario dati, API, sicurezza, test, processo, UI, note riunioni, stato settimanale |
| `scripts/` | Comandi di utilità: `check-db.sh` (database), `pp-export.ps1` e `pp-pack.ps1` (soluzione Power Platform) |

## Principi

1. PostgreSQL è il modello dati condiviso; schema e ownership si concordano tra BAD e BID.
2. Ogni KPI è definito una volta sola, in una vista di `db/views/`, e riusato da API e Power BI.
3. Le importazioni sono ripetibili e tracciabili; le anomalie non si scartano mai in silenzio: finiscono in `qualita.anomalia`.
4. Nessun segreto, dato personale o esportazione originale nei commit.
5. Il portale si protegge lato server: l'identità dell'espositore viene dal token, mai dal browser.
6. Ogni cambio di schema passa da una migrazione versionata e da una review.

## Avvio in locale

Prerequisiti: Docker Desktop e Git.

```bash
git clone https://github.com/samueleRavaglia/laboratoriointegrato.git
cd laboratoriointegrato
cp .env.example .env          # su Windows: copy .env.example .env
docker compose up -d
```

`docker compose up` avvia PostgreSQL 16 e un servizio Flyway che applica le migrazioni. Il database risponde su `localhost:5432`.

```bash
docker compose ps                                              # db "healthy", flyway "exited (0)"
docker compose logs flyway                                     # migrazioni applicate
docker compose exec db psql -U arcade -d arcade -c "\dn"      # staging, core, mart, qualita
```

Poi copia i sette file consegnati al kickoff in `data/raw/` (nomi esatti in [data/README.md](data/README.md)). La cartella è esclusa da Git. Per caricarli nel database:

```bash
bash scripts/carica-dati.sh    # staging -> core, anomalie in qualita.anomalia, esito in etl/reports/
```

Su Windows gli script `.sh` vanno lanciati da **Git Bash**. In PowerShell `bash` apre la bash di WSL, che non vede la configurazione Docker del progetto: da PowerShell si usa il percorso completo.

```powershell
& "C:\Program Files\Git\bin\bash.exe" scripts/carica-dati.sh
```

Per Power BI Desktop serve l'utenza in sola lettura sulle viste `mart`: `bash scripts/crea-utenti-db.sh` (password in `.env`). Collegamento e regole del modello in [powerplatform/powerbi/README.md](powerplatform/powerbi/README.md), permessi e dati personali in [docs/security/permessi-database.md](docs/security/permessi-database.md).

Per chi lavora su Power Platform (BAD): installa la Power Platform CLI, collegati all'ambiente del team e importa la soluzione con `.\scripts\pp-pack.ps1 -Import`. Passi completi in [powerplatform/README.md](powerplatform/README.md).

Per riprodurre i numeri dell'analisi:

```bash
pip install -r analisi/requirements.txt
python analisi/profilazione.py
```

## Come lavoriamo

Branch, commit e pull request: [CONTRIBUTING.md](CONTRIBUTING.md). Sicurezza e dati personali: [SECURITY.md](SECURITY.md).

Il piano è nel GitHub Project del team: 6 epic, 67 task, milestone settimanali da S1 (SAL 1, 30 ottobre) a S6 (consegna, 11 dicembre).

## Stato

Le cartelle con `.gitkeep` sono punti di organizzazione previsti, non funzionalità già implementate. Oggi esistono: lo schema iniziale (`V1__schemi.sql`), l'ambiente Docker, le tabelle di riferimento (province e tipi biglietto), lo script di profilazione, il controllo automatico del database e la soluzione Power Platform `LaboratorioIntegrato` (publisher `kineticteam`, ancora senza componenti).
