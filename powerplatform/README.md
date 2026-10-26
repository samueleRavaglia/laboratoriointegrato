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

<!-- Da compilare con F-02 / F-06: nome, scopo, valore da impostare dopo l'importazione (senza segreti). -->

| Nome | Tipo | Scopo | Valore dopo l'importazione |
|---|---|---|---|

Concordare con il BID modello dati, API e definizioni dei KPI: Power BI legge le viste `mart` e non ricalcola nulla.
