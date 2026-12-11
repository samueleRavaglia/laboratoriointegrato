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
| `scripts/` | Comandi di utilità: `carica-dati.sh` (caricamento), `crea-account-prova.sh` (account della demo), `simula-giornata.sh` (simulatore), `apri-tunnel.sh` e `genera-connettore.sh` (Power Platform verso l'API), `check-db.sh` (database), `pp-export.ps1` e `pp-pack.ps1` (soluzione Power Platform) |

## Principi

1. PostgreSQL è il modello dati condiviso; schema e ownership si concordano tra BAD e BID.
2. Ogni KPI è definito una volta sola, in una vista di `db/views/`, e riusato da API e Power BI.
3. Le importazioni sono ripetibili e tracciabili; le anomalie non si scartano mai in silenzio: finiscono in `qualita.anomalia`.
4. Nessun segreto, dato personale o esportazione originale nei commit.
5. Il portale si protegge lato server: l'identità dell'espositore viene dal token, mai dal browser.
6. Ogni cambio di schema passa da una migrazione versionata e da una review.

## Avvio da zero

Serve solo:
- **Docker Desktop**, acceso;
- **Git for Windows**, che porta anche Git Bash per gli script `.sh`.

Java, Maven, PostgreSQL e Python non vanno installati: girano nei container. I comandi sono per **PowerShell** e si lanciano nella cartella del progetto.

### 1. Scaricare il progetto

```powershell
git clone https://github.com/samueleRavaglia/laboratoriointegrato.git
```

```powershell
cd laboratoriointegrato
```

```powershell
copy .env.example .env
```

`.env` contiene password e chiavi di sviluppo ed è escluso da Git. I valori di `.env.example` vanno bene per lavorare sul proprio PC.

### 2. Avviare tutto

```powershell
docker compose up -d
```

Parte in ordine: PostgreSQL → migrazioni (Flyway) → utenze del database → API → pagine. **La prima volta** si compila anche l'API e servono 2–3 minuti, le volte dopo pochi secondi. Per controllare:

```powershell
curl.exe http://localhost:8080/api/health
```

Deve rispondere `{"stato":"ok","database":"ok",...}`. Con `docker compose ps -a`: `db` è *healthy*, `api` e `web` sono *running*, e `flyway` e `utenti` sono *exited (0)* perché hanno finito il loro lavoro.

### 3. Caricare i dati

Copia in `data/raw/` i sette file consegnati al kickoff. I nomi esatti sono in [data/README.md](data/README.md), e la cartella non entra in Git. Poi:

```powershell
& "C:\Program Files\Git\bin\bash.exe" scripts/carica-dati.sh
```

Lo script porta i dati da staging a core, mette le anomalie in `qualita.anomalia` e scrive l'esito a video e in `etl/reports/`. Alla fine confronta 36 numeri con il brief, per esempio 45.660 e 54.599 presenze e 88 e 110 espositori. Se anche uno non torna, il caricamento si annulla e il database resta com'era (F-15). Si può rilanciare quando si vuole: ricarica da zero i dati dei file, ma non tocca quelli arrivati dall'API.

Poi gli account di prova degli espositori, tutti con la password `ARCADE_DEMO_PASSWORD` di `.env`:

```powershell
& "C:\Program Files\Git\bin\bash.exe" scripts/crea-account-prova.sh
```

In PowerShell `bash` apre la bash di WSL, non Git Bash: per questo gli script si lanciano con il percorso completo. Da una finestra di Git Bash basta `bash scripts/carica-dati.sh`.

### 4. Aprire le pagine

| Cosa | Indirizzo | Accesso |
|---|---|---|
| Cruscotto staff, un giorno di fiera 2025 | http://localhost:8081/staff-dashboard/?data=2025-12-20 | `staff.regia` e la password `ARCADE_DEMO_PASSWORD` (`sviluppo-arcade` in `.env.example`) |
| Cruscotto staff in diretta | http://localhost:8081/staff-dashboard/ | come sopra. Fuori dai giorni di fiera è tutto a zero: per vederlo muoversi c'è il simulatore |
| Area espositori | http://localhost:8081/exhibitor-portal/ | un codice espositore, per esempio `ESP010`, con la stessa password |
| API | http://localhost:8080/api/health | contratto in [api/openapi.yaml](api/openapi.yaml), guida in [api/README.md](api/README.md) |
| Power BI Desktop | server `localhost:5432`, database `arcade`, utenza `powerbi` | password `POWERBI_DB_PASSWORD`, vedi [powerplatform/powerbi/README.md](powerplatform/powerbi/README.md) |

### 5. Per la demo

- **Giornata simulata**: il cruscotto in diretta con i numeri che salgono. Comandi e regole in [web/README.md](web/README.md).

  ```powershell
  & "C:\Program Files\Git\bin\bash.exe" scripts/simula-giornata.sh avvia 2025-12-20 60 09:00
  ```

  ```powershell
  & "C:\Program Files\Git\bin\bash.exe" scripts/simula-giornata.sh pulisci
  ```

- **Power Platform verso l'API**: Dev Tunnel, gateway e connettore, in [powerplatform/connector/README.md](powerplatform/connector/README.md).

### Spegnere, aggiornare, ripartire

| Per | Comando |
|---|---|
| Spegnere: i dati restano | `docker compose stop` |
| Ripartire | `docker compose up -d` |
| Dopo un `git pull`: migrazioni nuove e API ricompilata | `docker compose up -d --build` |
| Ripartire con il database vuoto: **cancella tutti i dati**, poi si rifà il punto 3 | `docker compose down -v` |

### Se qualcosa non va

| Sintomo | Causa e rimedio |
|---|---|
| `docker` risponde «error during connect» | Docker Desktop è spento: avvialo e aspetta che dica *Engine running* |
| «port is already allocated» (5432, 8080 o 8081) | La porta è già occupata, per esempio da un PostgreSQL installato sul PC o da un'API avviata con `./mvnw`. Ferma quel programma, oppure cambia `POSTGRES_PORT` o `WEB_PORT` in `.env` |
| `bash scripts/…` apre Ubuntu o non trova il file | In PowerShell `bash` è WSL: usa `& "C:\Program Files\Git\bin\bash.exe" scripts/…` |
| La pagina dice «Il servizio non risponde» | L'API è spenta o sta ancora compilando: controlla con `docker compose ps` e `docker compose logs api` |
| «Utente o password non corretti» | La password è `ARCADE_DEMO_PASSWORD` di `.env`. Gli espositori entrano solo dopo `crea-account-prova.sh` |
| Cruscotto tutto a zero | È normale fuori dai giorni di fiera: usa `?data=2025-12-20` o il simulatore |
| `flyway` esce con «applied migration not resolved locally» | Il database ha una migrazione arrivata da un branch che non hai. Torna su `main` aggiornato (`git pull`). Se l'avviso resta, prima di `flyway repair` chiedi a chi ha scritto la migrazione |
| `devtunnel` non riconosciuto | Il terminale è stato aperto prima dell'installazione: aprine uno nuovo |
| Il tunnel scrive «Connection lost» o «Not authorized» | Di solito il PC è andato in sospensione. Ctrl+C, poi `apri-tunnel.sh avvia`. Se non basta: `devtunnel user login -g -d` |

### Per chi sviluppa

- **API con `./mvnw`**, cioè Java 21 sul PC: prima `docker compose stop api`, poi [api/README.md](api/README.md). Le pagine usano la porta 8080 del PC in tutti e due i casi.
- **Database**: le migrazioni si provano con `scripts/check-db.sh`, vedi [db/README.md](db/README.md).
- **Power Platform (BAD)**: Power Platform CLI e `.\scripts\pp-pack.ps1 -Import`, vedi [powerplatform/README.md](powerplatform/README.md).
- **Numeri dell'analisi**: `pip install -r analisi/requirements.txt`, poi `python analisi/profilazione.py`.

## Come lavoriamo

Branch, commit e pull request: [CONTRIBUTING.md](CONTRIBUTING.md). Sicurezza e dati personali: [SECURITY.md](SECURITY.md).

Il piano è nel GitHub Project del team: 6 epic, una issue per task, milestone settimanali da S1 (SAL 1, 30 ottobre) a S6 (consegna, 4 dicembre).

## Stato (10 dicembre)

**Funziona ed è nel repository:**
- modello dati con staging, core e mart, e caricamento ripetibile dei file 2024–2026 con le anomalie A01–A24. Il caricamento si annulla se i numeri del brief non tornano;
- API con accesso per ruoli, contratti, pagamenti, letture ai varchi, scansioni agli stand, cruscotto, area espositori ed export dei contatti con le tutele;
- cruscotto staff in diretta, pagina qualità dati (STF-09) e area espositori con il riepilogo post-fiera (POR-10);
- simulatore di giornata;
- tunnel e connettore per Power Platform;
- soluzione Power Platform `LaboratorioIntegrato` ([powerplatform/](powerplatform/)): le 8 tabelle Dataverse, il gestionale (Commerciale, Planimetria con la mappa 3D `Kinetik.MappaFiera`, Direzione), le app di scansione e i flussi «Preventivo inviato → mail al cliente», «Contratto firmato → API» e «Pagamento → API».

Per avviare tutto da zero: [docs/guida-avvio.md](docs/guida-avvio.md).

Presentazione finale (10 minuti, demo compresa; scaletta e tempi nelle note): [docs/presentazione/ARCADE-Milano-Presentazione-Finale.pptx](docs/presentazione/ARCADE-Milano-Presentazione-Finale.pptx).

**Manca:**
- il report Power BI: la BI per la direzione è nel gestionale Power Apps (vedi sotto).

### BI direzionale

La BI per la direzione è nella schermata **Direzione** del gestionale Power Apps, non in un report Power BI separato. È una scelta: chi dirige la fiera ha nella stessa app le vendite, la mappa dei padiglioni e gli indicatori, e passa dai numeri allo stand o al contratto senza cambiare strumento.

Da dove arrivano i numeri:
- **parte commerciale** (saturazione, m² venduti, contratti firmati, ricavi, incassi): calcolata in diretta dalle tabelle Dataverse `Preventivo`, `Stand` e `Pagamento`;
- **parte del pubblico** (presenze, biglietti, conversione, picchi, curve orarie): i valori 2024 e 2025 ricalcolati dai file del kickoff con le regole di [docs/kpi/kpi-dictionary.md](docs/kpi/kpi-dictionary.md) e verificati con le viste `mart` (presenze 45.660 e 54.599, picco 19.234 sabato alle 13:30). Sono scritti nell'app: **non si aggiornano da soli** quando arrivano dati nuovi.

Il report Power BI previsto dal brief non è stato realizzato. La base è pronta: viste `mart`, utenza `powerbi` in sola lettura e mockup delle quattro pagine ([docs/ui/report-direzione-mockup.html](docs/ui/report-direzione-mockup.html)). Per collegare Power BI Desktop basta seguire [powerplatform/powerbi/README.md](powerplatform/powerbi/README.md), senza modifiche al modello.

Lo stato settimanale per il cliente è in [docs/weekly-status/](docs/weekly-status/).
