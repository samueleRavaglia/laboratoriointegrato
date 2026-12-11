# Guida all'avvio di ARCADE Milano

Dal PC vuoto alla demo funzionante, in quest'ordine. Le parti 1–5 bastano per far girare tutta la piattaforma dati sul proprio PC. La parte 6 collega Power Platform e serve solo alla postazione della demo.

I comandi sono per **PowerShell**, lanciati nella cartella del progetto. Gli script `.sh` si lanciano con Git Bash: in PowerShell `bash` apre WSL, non Git Bash.

---

## 0. Cosa serve

| Programma | Perché | Note |
|---|---|---|
| **Docker Desktop** | database, API e pagine girano in container | deve essere acceso (*Engine running*) |
| **Git for Windows** | scaricare il progetto e lanciare gli script `.sh` con Git Bash | |
| **devtunnel** | solo per la parte 6 (Power Platform) | `winget install Microsoft.devtunnel` |
| **Power Platform CLI (`pac`)** | solo per importare la soluzione (parte 6) | vedi [powerplatform/README.md](../powerplatform/README.md) |

Java, Maven, PostgreSQL, Python e Node **non** vanno installati.

Servono anche i **sette file del kickoff** (dati personali). Si passano con la chiavetta o con la cartella del team, mai con Git o con la chat.

---

## 1. Scaricare il progetto e preparare `.env`

```powershell
git clone https://github.com/samueleRavaglia/laboratoriointegrato.git
```

```powershell
cd laboratoriointegrato
```

```powershell
copy .env.example .env
```

`.env` resta sul PC: Git lo ignora, e non va mai incollato in chat. I valori di `.env.example` vanno bene sul proprio PC. Le uniche righe da guardare:

- `ARCADE_DEMO_PASSWORD`: la password dello staff (`staff.regia`) e degli espositori di prova;
- `ARCADE_API_KEY_*`: le chiavi dei servizi. Prima di aprire il tunnel (parte 6) vanno **sostituite** con chiavi nuove, perché quelle di esempio sono pubbliche.

---

## 2. Avviare la piattaforma

```powershell
docker compose up -d --build
```

Parte tutto in ordine: PostgreSQL, migrazioni (Flyway), utenze del database, API, pagine. La prima volta servono 2–3 minuti per compilare l'API.

Controllo:

```powershell
curl.exe http://localhost:8080/api/health
```

La risposta giusta è `{"stato":"ok","database":"ok",...}`. In `docker compose ps -a`, `db` è *healthy*, `api` e `web` sono *running*, `flyway` e `utenti` sono *exited (0)*.

---

## 3. Caricare i dati

1. Copia i sette file del kickoff in `data/raw/`, con i nomi esatti scritti in [data/README.md](../data/README.md):
   - `ARCADE_Commerciale.xlsx`;
   - `biglietteria_2024.csv`, `biglietteria_2025.csv`;
   - `tornelli_2024.csv`, `tornelli_2025.csv`;
   - `visite_stand_2025.csv`, `contatti_stand_2025.csv`.
2. Carica i dati:

   ```powershell
   & "C:\Program Files\Git\bin\bash.exe" scripts/carica-dati.sh
   ```

   Alla fine lo script confronta 36 numeri con il brief: presenze 45.660 e 54.599, espositori 88 e 110, e altri. Se un numero non torna, annulla tutto e il database resta com'era.

3. Crea gli account di prova degli espositori. La password è `ARCADE_DEMO_PASSWORD`:

   ```powershell
   & "C:\Program Files\Git\bin\bash.exe" scripts/crea-account-prova.sh
   ```

4. Verifica che cruscotto e portale mostrino gli stessi numeri delle viste:

   ```powershell
   & "C:\Program Files\Git\bin\bash.exe" scripts/verifica-numeri.sh
   ```

   L'ultima riga deve essere «I numeri di cruscotto e portale tornano con le viste mart».

---

## 4. Le pagine

| Cosa | Indirizzo | Accesso |
|---|---|---|
| Sito pubblico (biglietti simulati) | http://localhost:8081/sito-react/ | libero |
| Cruscotto staff su un giorno 2025 | http://localhost:8081/staff-dashboard/?edizione=2025&data=2025-12-20 | `staff.regia` + `ARCADE_DEMO_PASSWORD` |
| Cruscotto staff in diretta | http://localhost:8081/staff-dashboard/ | come sopra; fuori dai giorni di fiera è a zero, per vederlo muoversi c'è il simulatore |
| Qualità dei dati | http://localhost:8081/staff-dashboard/qualita.html | staff |
| Area espositori | http://localhost:8081/exhibitor-portal/ | codice espositore (es. `ESP010`) + `ARCADE_DEMO_PASSWORD` |
| API e contratto | http://localhost:8080/api/health | [api/openapi.yaml](../api/openapi.yaml) |
| Power BI Desktop | server `localhost:5432`, database `arcade`, utenza `powerbi` | password `POWERBI_DB_PASSWORD` di `.env` |

---

## 5. Comandi di tutti i giorni

| Per | Comando |
|---|---|
| Spegnere (i dati restano) | `docker compose stop` |
| Ripartire | `docker compose up -d` |
| Dopo un `git pull` | `docker compose up -d --build` |
| Vedere gli errori dell'API | `docker compose logs api --tail 100` |
| Ripartire da database vuoto (**cancella tutto**, poi si rifà la parte 3) | `docker compose down -v` |

---

## 6. Collegare Power Platform (solo postazione della demo)

Power Apps e Power Automate scrivono nella piattaforma solo attraverso l'API, con una chiave per servizio. L'API sta sul PC: il **Dev Tunnel** di Microsoft le dà un indirizzo HTTPS fisso. Il gateway lascia passare solo gli endpoint dei servizi.

### 6.1 Chiavi nuove e tunnel (una volta)

```powershell
& "C:\Program Files\Git\bin\bash.exe" scripts/apri-tunnel.sh chiavi
```

Copia le chiavi proposte in `.env`, al posto di quelle di esempio, poi:

```powershell
docker compose up -d api
```

```powershell
devtunnel user login -g -d
```

```powershell
& "C:\Program Files\Git\bin\bash.exe" scripts/apri-tunnel.sh crea
```

`devtunnel user login` lo fa la persona davanti al PC, con il proprio account. L'indirizzo del tunnel (`<codice>-8082.<regione>.devtunnels.ms`) è privato: non va nel repository né in chat.

### 6.2 Aprire il tunnel (ogni volta)

```powershell
& "C:\Program Files\Git\bin\bash.exe" scripts/apri-tunnel.sh avvia
```

Resta in primo piano: la finestra va lasciata aperta. Per chiudere si preme Ctrl+C, poi `apri-tunnel.sh ferma`.

### 6.2 bis In alternativa: collegate da sole all'accensione del PC

Invece di aprire il tunnel a mano ogni volta, una volta sola:

```powershell
.\scripts\avvio-automatico.ps1 installa
```

Registra un'attività di Windows che parte a ogni accesso. Aspetta che Docker e l'API rispondano, avvia il gateway e tiene aperto il tunnel, e lo riapre se cade, per esempio dopo una sospensione. Database, API, pagine e gateway ripartono da soli con Docker (`restart: unless-stopped`). Così, **con Docker acceso, le Power Apps sono collegate senza lanciare altro**.

- In Docker Desktop: *Settings → General → Start Docker Desktop when you sign in*.
- Controllo: `.\scripts\avvio-automatico.ps1 stato`, che mostra l'attività e le ultime righe di `logs/tunnel.log`.
- Per toglierlo: `.\scripts\avvio-automatico.ps1 rimuovi`, che chiude il tunnel e spegne il gateway.
- Il login di `devtunnel` dura qualche giorno. Quando scade, il registro dice «Login di devtunnel scaduto»: si rifà `devtunnel user login -g -d` e il tunnel si riapre da solo entro 5 minuti.
- Il PC deve restare acceso e non in sospensione: le app sono sempre online nel cloud Microsoft, ma l'API sta qui.

### 6.3 Soluzione nell'ambiente Power Platform

1. Importa la soluzione `LaboratorioIntegrato`:

   ```powershell
   .\scripts\pp-pack.ps1 -Import
   ```

   Serve `pac` con il login all'ambiente (lo fa il BAD). In alternativa si importa lo zip dal portale make.powerapps.com.

2. Nel portale segui i cinque passi di [powerplatform/README.md](../powerplatform/README.md), sezione «Prima della demo: cosa fare nel portale»:
   - Host dei connettori ARCADE API e ARCADE Varchi = indirizzo del tunnel;
   - connessioni con le chiavi di `.env`: Power Automate per ARCADE API, Tornelli per ARCADE Varchi;
   - flussi **attivati**: «Contratto firmato → API», «Pagamento → API», «Preventivo inviato → mail al cliente»;
   - app Kinetick: aggiorna la sorgente ARCADE Varchi e togli `letto_il` dalle due chiamate a `RegistraLettura`;
   - prova: firma un preventivo dal gestionale. *Esito invio* diventa «Inviato» e il contratto compare nell'area espositori.

Cosa passa dall'una all'altra parte:

| In Power Platform | Cosa arriva all'API | Chiave |
|---|---|---|
| Preventivo firmato nel gestionale | `POST /contratti` (flusso «Contratto firmato → API») | `ARCADE_API_KEY_POWER_AUTOMATE` |
| Acconto o saldo nel gestionale | `POST /pagamenti` (flusso «Pagamento → API») | `ARCADE_API_KEY_POWER_AUTOMATE` |
| QR letto al varco con l'app Kinetick | `POST /varchi/letture` (connettore ARCADE Varchi) | `ARCADE_API_KEY_TORNELLI` |
| Visita letta allo stand con l'app di scansione | `POST /stand/{codice}/scansioni` (connettore ARCADE API, connessione a parte) | `ARCADE_API_KEY_APP_SCANNER` |
| Schermata Direzione del gestionale | vendite in diretta da Dataverse; numeri del pubblico 2024–2025 verificati e scritti nell'app | — |

### 6.4 Collegamenti tra gestionale e pagine web

- **Dal cruscotto al gestionale**: in `.env` metti `POWERAPPS_GESTIONALE_URL`, cioè il collegamento web dell'app (make.powerapps.com → app → *Dettagli* → *Collegamento web*), poi `docker compose up -d web`. Nel cruscotto, nel pannello in basso a destra, compare **Gestionale ↗** accanto a **Qualità dati**. Si apre per chi ha un account dell'organizzazione con l'app condivisa.
- **Dal gestionale alle pagine**: pulsanti con `Launch(...)` verso cruscotto e qualità dati. La formula è in [powerplatform/README.md](../powerplatform/README.md), sezione «Pulsanti verso le pagine web». Funzionano quando il gestionale è aperto sul PC dove gira Docker, perché le pagine sono su `localhost`.
- Le pagine web **non** passano dal tunnel: esporrebbero a Internet login e dati personali. Da Internet arrivano solo le chiamate dei servizi con la chiave.

---

## 7. La demo

Il copione completo, con le battute e le risposte alle domande, è in [docs/process/demo-finale.md](process/demo-finale.md). In breve:

1. **Vendita**: firma di un preventivo nel gestionale → il contratto arriva all'API. Se in sala Power Platform non risponde, lo stesso contratto si manda con:

   ```powershell
   & "C:\Program Files\Git\bin\bash.exe" scripts/demo-finale.sh vendita
   ```

2. **Giornata di fiera** sul cruscotto in diretta. In una finestra che resta aperta:

   ```powershell
   & "C:\Program Files\Git\bin\bash.exe" scripts/simula-giornata.sh avvia 2025-12-20 30 09:30
   ```

3. **Visite allo stand**: dall'app di scansione allo stand, oppure una giornata intera con:

   ```powershell
   & "C:\Program Files\Git\bin\bash.exe" scripts/demo-finale.sh scansioni
   ```

4. **Area espositori** di `ESP010`, edizione 2026: visite, momento migliore, contatti utilizzabili. Poi l'edizione 2025, che è una fiera completa.
5. **Direzione** nel gestionale Power Apps.

### Dopo la prova: rimettere tutto com'era

```powershell
& "C:\Program Files\Git\bin\bash.exe" scripts/simula-giornata.sh pulisci
```

```powershell
& "C:\Program Files\Git\bin\bash.exe" scripts/demo-finale.sh pulisci
```

Il primo comando ferma l'orologio simulato e cancella biglietti e letture della simulazione. Il secondo cancella contratto, scansioni e contatti della demo, comprese le visite registrate dall'app di scansione sullo stand della demo. Poi `verifica-numeri.sh` deve dire di nuovo che i numeri tornano.

---

## 8. Se qualcosa non va

| Sintomo | Rimedio |
|---|---|
| `docker` risponde «error during connect» | avvia Docker Desktop e aspetta *Engine running* |
| «port is already allocated» (5432, 8080, 8081) | un altro programma usa la porta: fermalo, oppure cambia `POSTGRES_PORT` o `WEB_PORT` in `.env` |
| `bash scripts/…` apre Ubuntu | usa `& "C:\Program Files\Git\bin\bash.exe" scripts/…` |
| La pagina dice «Il servizio non risponde» | l'API è spenta o sta compilando: `docker compose ps`, `docker compose logs api` |
| «Codice espositore o password non corretti» | la password è `ARCADE_DEMO_PASSWORD`; gli espositori entrano solo dopo `crea-account-prova.sh` |
| Cruscotto tutto a zero | normale fuori dai giorni di fiera: usa `?edizione=2025&data=2025-12-20` o il simulatore |
| Il cruscotto mostra ancora «SIMULAZIONE» | `simula-giornata.sh pulisci` |
| `apri-tunnel.sh` si rifiuta di partire | in `.env` ci sono ancora le chiavi di esempio: `apri-tunnel.sh chiavi` |
| Il tunnel scrive «Connection lost» o «Not authorized» | di solito il PC è andato in sospensione: Ctrl+C e `apri-tunnel.sh avvia`; se non basta, `devtunnel user login -g -d` |
| *Esito invio* del preventivo è «Errore» | *Errore invio* riporta la risposta dell'API: tunnel chiuso, Host sbagliato o chiave sbagliata nella connessione |
| Un flusso resta spento | manca la sua connessione (6.3) |

---

## 9. Per chi sviluppa

Test dell'API, senza Java sul PC, dalla cartella del progetto in Git Bash:

```bash
MSYS_NO_PATHCONV=1 docker run --rm -v "$(pwd -W):/repo" -v arcade-m2:/root/.m2 \
  -v //var/run/docker.sock:/var/run/docker.sock \
  -e TESTCONTAINERS_HOST_OVERRIDE=host.docker.internal -e TESTCONTAINERS_RYUK_DISABLED=true \
  --add-host host.docker.internal:host-gateway -w /repo/api maven:3.9.9-eclipse-temurin-21 mvn -B -ntp test
```

Gli stessi test girano in GitHub Actions a ogni pull request. Altre guide:
- API: [api/README.md](../api/README.md);
- database e migrazioni: [db/README.md](../db/README.md), `scripts/check-db.sh`;
- pagine web: [web/README.md](../web/README.md);
- Power Platform: [powerplatform/README.md](../powerplatform/README.md);
- connettore e tunnel: [powerplatform/connector/README.md](../powerplatform/connector/README.md);
- definizioni dei KPI: [docs/kpi/kpi-dictionary.md](kpi/kpi-dictionary.md).
