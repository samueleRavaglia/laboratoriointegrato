# Power Platform — BAD

| Cartella | Contenuto |
|---|---|
| `solutions/LaboratorioIntegrato/` | La soluzione Power Apps + Power Automate **spacchettata** con `pac solution unpack`: back-office commerciale, app scanner, tabelle Dataverse e flussi. È la versione che si legge e si revisiona nelle PR. |
| `environment-variables/` | Elenco delle variabili d'ambiente della soluzione (URL dell'API, nomi delle connessioni), **senza valori segreti**. |
| `powerbi/` | Report direzionale in formato progetto `.pbip` (`dataset/` per il modello, `reports/` per le pagine). Non versionare i `.pbix`. |
| `dist/` | Zip temporanei prodotti dagli script. Esclusi da Git (`.gitignore`). |

## Perché la soluzione è spacchettata e non uno zip

Lo zip è un binario: nella pull request GitHub mostra solo "file modificato", due esportazioni si sovrascrivono senza avviso e la cronologia non dice cosa è cambiato. Spacchettata, ogni tabella, colonna, vista e flusso è un file di testo: la review vede la differenza, `git log` dice chi ha cambiato un flusso e quando, e chiunque nel team può spiegare cosa contiene la soluzione (criterio di valutazione). Lo zip si ricostruisce in qualsiasi momento con `pac solution pack` e si allega alle release (vedi sotto).

## Soluzione e publisher

| | |
|---|---|
| Soluzione | `LaboratorioIntegrato` (non gestita) |
| Publisher | `kineticteam` — Kinetic Team |
| Prefisso | `kteam` (es. tabella `kteam_contratto`) |
| Prefisso valori di scelta | `24920` |
| Lingua base | Italiano (1040) |

**Ogni componente si crea dall'interno della soluzione** (make.powerapps.com → Soluzioni → `LaboratorioIntegrato` → Nuovo). Se lo crei fuori, prende il publisher di default (prefisso `cr…`) e non finisce nell'esportazione.

## Prerequisiti (una volta per postazione)

1. Power Platform CLI: estensione **Power Platform Tools** di VS Code, oppure `dotnet tool install --global Microsoft.PowerApps.CLI.Tool`. Verifica con `pac` (stampa la versione).
2. Collegamento all'ambiente del team:

   ```powershell
   pac auth create --environment <URL dell'ambiente, es. https://xxxx.crm4.dynamics.com>
   pac auth list        # il profilo attivo è segnato con *
   ```

L'URL dell'ambiente non è un segreto ma non va messo nei file versionati: lo trovi in Power Platform admin center → Ambienti.

## Flusso di lavoro

L'**ambiente condiviso** è dove si lavora; Git ne conserva le fotografie revisionate.

1. Lavori sul tuo componente nell'ambiente, dentro la soluzione.
2. A fine task, dal tuo branch aggiornato (`git pull --rebase origin main`):

   ```powershell
   .\scripts\pp-export.ps1
   ```

   Pubblica le personalizzazioni, esporta la soluzione non gestita e la spacchetta in `solutions/LaboratorioIntegrato/`, cancellando i file dei componenti rimossi.
3. Controlli `git status` / `git diff`, fai commit e apri la PR come per il codice.

Regole:

- **Un'esportazione alla volta.** Prima di esportare avvisa sul canale del team: due PR nate da esportazioni in parallelo toccano gli stessi file (`Customizations.xml`, `Solution.xml`) e vanno in conflitto.
- **L'esportazione è una fotografia di tutto l'ambiente.** Se il diff contiene componenti di un collega ancora in lavorazione, scrivilo nella descrizione della PR invece di toglierli a mano: modificare l'XML a mano rompe facilmente il pacchetto.
- **I conflitti si risolvono ri-esportando**, non modificando l'XML: allinea il branch con `main` e lancia di nuovo lo script.
- **Nessun segreto nelle variabili d'ambiente.** Il valore corrente di una variabile viene esportato con la soluzione: tienilo vuoto o con un valore di sviluppo, e documenta qui sotto i valori da impostare dopo l'importazione.

## Ricostruire lo zip e importarlo

```powershell
.\scripts\pp-pack.ps1            # crea powerplatform\dist\LaboratorioIntegrato.zip
.\scripts\pp-pack.ps1 -Import    # crea lo zip e lo importa nell'ambiente del profilo pac attivo
```

Dopo l'importazione in un ambiente nuovo vanno create le connessioni (riferimenti di connessione) e impostate le variabili d'ambiente.

## Release per SAL e consegna

Allo SAL e alla consegna lo zip ricostruito si allega a una release GitHub, così chi valuta importa la soluzione senza installare `pac`:

```powershell
.\scripts\pp-pack.ps1
gh release create sal1 powerplatform\dist\LaboratorioIntegrato.zip --title "SAL 1" --notes "Soluzione Power Platform non gestita"
```

## Limiti noti

- Le **app canvas** restano file `.msapp` (binari) dentro `CanvasApps/`: la loro modifica si vede nel diff ma non riga per riga. Tabelle, flussi e app model-driven invece sono testo. Chi lavora su un'app canvas descrive nella PR cosa ha cambiato.
- Connessioni e licenze: i connettori HTTP e personalizzati sono premium (F-02, `docs/architettura.md` D7). Documentare qui l'esito e le connessioni necessarie, senza credenziali.

## Variabili d'ambiente e connessioni

La soluzione non ha variabili d'ambiente. Dopo l'importazione in un ambiente nuovo si creano le connessioni dei riferimenti qui sotto e si imposta l'indirizzo dei connettori personalizzati. Nessun segreto è nel repository.

| Nome | Tipo | Scopo | Valore dopo l'importazione |
|---|---|---|---|
| Microsoft Dataverse (`new_sharedcommondataserviceforapps_4e307`) | Riferimento di connessione | Trigger e letture dei flussi «Preventivo inviato → mail al cliente», «Contratto firmato → API» e «Pagamento → API» | Connessione Dataverse di chi importa |
| Office 365 Outlook (`new_sharedoffice365_0bfdf`) | Riferimento di connessione | Invio della mail con il preventivo al cliente | Account Outlook che invia i preventivi |
| OneDrive for Business (`rcas_sharedonedriveforbusiness_61ff3`) | Riferimento di connessione | File usati dal flusso della mail | Account OneDrive di chi importa |
| ARCADE API (`kteam_sharedarcade20api…_068a3`) | Riferimento di connessione, connettore personalizzato | Invio dei contratti firmati e dei pagamenti all'API (`POST /contratti`, `GET /contratti/{codice}`, `POST /pagamenti`) | Connessione con la chiave `X-API-Key` del servizio, dal `.env` sul PC che fa girare l'API |
| Host dei connettori ARCADE API e ARCADE Varchi | Impostazione dei due connettori | Indirizzo dell'API | Nella soluzione è `api.esempio.invalid` in entrambi: sostituirlo con l'indirizzo del Dev Tunnel del PC della demo (`<codice>-8082.euw.devtunnels.ms`, vedi [connector/README.md](connector/README.md)). Lo stesso indirizzo nei due connettori |
| ARCADE Varchi | Connettore personalizzato | Registrazione delle letture ai varchi dall'app Kinetick (`RegistraLettura` · `POST /varchi/letture`) | Connessione con la chiave dei tornelli (`ARCADE_API_KEY_TORNELLI` del `.env`). `letto_il` si lascia vuoto: l'ora la decide l'API |
| Excel Online (Business) (`kteam_sharedexcelonlinebusiness_399f6`) | Riferimento di connessione | Non usato da nessun flusso o app | Si può ignorare |
| Flusso «Pagamento → API» | Flusso | Acconto, saldo e incassi creati dal gestionale vanno all'API (`POST /pagamenti`, COM-09/COM-10). Aspetta fino a 2 minuti che il contratto sia arrivato | Usa le connessioni Dataverse e ARCADE API già sopra |

### Prima della demo: cosa fare nel portale

Da fare una volta, dopo aver importato lo zip, nell'ambiente della demo e con il tunnel del PC che fa girare l'API.

1. **Connettori**: in ARCADE API e in ARCADE Varchi, scheda *Generale*, **Host** = indirizzo del tunnel (`<codice>-8082.euw.devtunnels.ms`), lo stesso nei due. Salva il connettore.
2. **Connessioni**: ARCADE API con la chiave `ARCADE_API_KEY_POWER_AUTOMATE`, ARCADE Varchi con `ARCADE_API_KEY_TORNELLI` (dal `.env` di quel PC, mai in chat o nel repository).
3. **Flussi accesi**: «Contratto firmato → API», «Pagamento → API» e «Preventivo inviato → mail al cliente» devono risultare *Attivato*. Se un flusso resta spento, di solito manca una connessione del punto 2.
4. **App Kinetick** (Power Apps Studio):
   - *Dati* → ARCADE Varchi → **Aggiorna**: il connettore ora ha `letto_il` facoltativo;
   - in `bcrMirino.OnChange` e in `btnCercaManuale.OnSelect` togli la riga `letto_il: …` dalla chiamata `ARCADEVarchi.RegistraLettura`. L'ora la decide l'API: durante il simulatore è l'ora della fiera, quindi la lettura compare sul cruscotto della giornata simulata. (In `bcrMirino` oggi `Now()` passa come testo nel formato della lingua del telefono, senza fuso: con ogni probabilità l'API scarta la lettura e la fotocamera risponde «NON valido».)
   - Salva, pubblica, poi `.\scripts\pp-export.ps1` per riportare l'app nel repository.
5. **Prova**: firma un preventivo dal gestionale. Il campo *Esito invio* diventa «Inviato» e il contratto compare nell'area espositori. Se diventa «Errore», *Errore invio* riporta la risposta dell'API.

Le **scansioni allo stand**: per una giornata intera c'è `bash scripts/demo-finale.sh scansioni`. L'app di scansione deve chiamare `registerStandScan` con una connessione ARCADE API **a parte**, con la chiave `ARCADE_API_KEY_APP_SCANNER`: quella di Power Automate riceve 403.

### Pulsanti verso le pagine web

Il gestionale può aprire le pagine della piattaforma dati in una nuova scheda. Si fa in Power Apps Studio, poi si salva, si pubblica e si lancia `.\scripts\pp-export.ps1`.

1. In **App → Formulas** l'indirizzo delle pagine, in un posto solo:

   ```
   UrlPiattaforma = "http://localhost:8081";
   ```

2. Pulsanti, per esempio nella schermata **Direzione**, con `OnSelect`:

   | Pulsante | OnSelect |
   |---|---|
   | Cruscotto in diretta | `Launch(UrlPiattaforma & "/staff-dashboard/", {}, LaunchTarget.New)` |
   | Sabato 2025 sul cruscotto | `Launch(UrlPiattaforma & "/staff-dashboard/?edizione=2025&data=2025-12-20", {}, LaunchTarget.New)` |
   | Qualità dei dati | `Launch(UrlPiattaforma & "/staff-dashboard/qualita.html", {}, LaunchTarget.New)` |
   | Area espositori | `Launch(UrlPiattaforma & "/exhibitor-portal/", {}, LaunchTarget.New)` |

`localhost` vuol dire «il PC che apre l'app»: i pulsanti funzionano quando il gestionale è aperto nel browser del PC dove gira Docker, come nella demo. Da un telefono o da un altro PC non si aprono. Le pagine non passano dal tunnel di proposito, perché esporrebbero a Internet login e dati personali. Il cruscotto chiede l'accesso dello staff; l'area espositori chiede quello dell'espositore.

L'altro verso, dal cruscotto al gestionale, è il link **Gestionale ↗** del cruscotto staff: si attiva con `POWERAPPS_GESTIONALE_URL` in `.env` (docs/guida-avvio.md, 6.4).


Concordare con il BID modello dati, API e definizioni dei KPI: Power BI legge le viste `mart` e non ricalcola nulla.
