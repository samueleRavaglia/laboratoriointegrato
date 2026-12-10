# Copione della demo finale (CON-05)

Una sola storia, circa 10 minuti: **vendo lo stand → la giornata di fiera → l'espositore vede il riepilogo → la direzione confronta → parte il rinnovo.**

Il protagonista è l'espositore `ESP010`, stand `P1-A09`. Il contratto arriva dal back-office Power Apps attraverso il flusso «Contratto firmato → API»; se in sala il flusso non è disponibile, lo stesso contratto lo manda `scripts/demo-finale.sh vendita` allo stesso indirizzo. Le visite allo stand si registrano dallo scanner dell'area espositori (`scanner.html`); le 240 visite di una giornata intera le manda `scripts/demo-finale.sh scansioni`. Tutto passa dall'API vera, con le stesse regole.

Servono in `main`: il portale con il riepilogo (POR-10), la pagina qualità dati (STF-09), il sito con la pagina Contatti e questo copione.

## La sera prima o mezz'ora prima

In **Git Bash**, dalla cartella del repository, con Docker Desktop avviato e i file del kickoff in `data/raw/`:

```bash
git switch main && git pull
docker compose up -d --build
bash scripts/carica-dati.sh
bash scripts/crea-account-prova.sh
bash scripts/demo-finale.sh pulisci
bash scripts/simula-giornata.sh pulisci
```

Fare **una prova completa** del copione, poi rilanciare gli ultimi due comandi per ripartire da zero. Serve Java 21 per il simulatore.

Aprire in schede separate (password: `ARCADE_DEMO_PASSWORD` di `.env`, **mai a schermo**):

| Scheda | Indirizzo | Account |
|---|---|---|
| Sito della fiera | http://localhost:8081/sito-react/ | nessuno |
| Cruscotto staff | http://localhost:8081/staff-dashboard/ | `staff.regia` |
| Qualità dei dati | http://localhost:8081/staff-dashboard/qualita.html | `staff.regia` |
| Area espositori | http://localhost:8081/exhibitor-portal/ | `ESP010` |

Più due finestre Git Bash con carattere grande. Staff ed espositore usano la stessa memoria del browser: **aprire l'area espositori in una finestra in incognito**, così un accesso non scollega l'altro.

## La traccia

### 0. Il problema (1 minuto)

Mostrare la home del sito.

> «La fiera lavorava con file e sistemi separati. Adesso c'è un solo modello dei dati: quello che vedete negli schermi viene tutto da lì.»

### 1. Vendo lo stand (1 minuto)

Prima, nell'area espositori, il 2025 di `ESP010`: in fondo c'è l'invito al rinnovo con la prelazione sullo stand. Poi:

```bash
bash scripts/demo-finale.sh vendita
```

Ricaricare il portale: ora propone il 2026, ancora senza dati; scegliendo il 2025 dice che c'è già un contratto successivo.

> «Il contratto firmato nel back-office arriva all'API: controlla gli importi, impedisce di vendere due volte lo stesso stand e crea l'account dell'espositore.»

Nella versione finale il contratto lo manda Power Automate (COM-08, lavoro BAD); qui lo mandiamo noi allo stesso indirizzo. Se qualcuno chiede dei doppioni: rilanciare il comando, risponde «già registrato».

### 2. La giornata di fiera (3 minuti)

Nella prima finestra (resta in esecuzione):

```bash
bash scripts/simula-giornata.sh avvia 2025-12-20 30 09:30
```

Mostrare il cruscotto: fascia **SIMULAZIONE**, ingressi che salgono, varchi per padiglione, sicurezza. Nella seconda finestra, mentre si parla (circa 30 secondi):

```bash
bash scripts/demo-finale.sh scansioni
```

> «Queste sono le letture vere di un sabato del 2025, rimandate come se fosse adesso: un'ora di fiera ogni due minuti. Doppie letture e biglietti ceduti vengono riconosciuti dalle stesse regole usate per lo storico. Intanto l'app allo stand registra i visitatori.»

Per far vedere l'app allo stand dal vivo, su un telefono o in un'altra scheda: `http://localhost:8081/exhibitor-portal/scanner.html`, accesso come `ESP010`. Scegliere la fascia d'età, spuntare il consenso, scrivere un'email e premere **Registra la visita**: l'esito dice se è visita e contatto, solo visita o un minore (solo visita, email mai salvata). Provare un 14-17 con l'email per mostrare la tutela.

> «Questo è lo scanner che l'espositore usa allo stand. Registra solo sul proprio stand: lo stand viene dall'accesso, non da un campo della pagina.»

Il confronto con l'anno prima resta intorno allo 0%: la giornata riprodotta è proprio quella del 2025. Non alzare la velocità: a 60, nel picco delle 10–11, il simulatore resta indietro. Se nel terminale scrive che è indietro di qualche minuto, recupera da solo.

### 3. L'espositore vede il riepilogo (2 minuti)

Area espositori, edizione 2026: visite, momento migliore, contatti. Nel grafico **scegliere «Sabato 19 dicembre»** (si apre sul venerdì, che nella simulazione è vuoto).

> «L'espositore vede solo il proprio stand. I contatti sono solo di adulti che hanno dato il consenso: la regola sta nel database, non nella pagina.»

Poi scegliere l'edizione **2025**: è il riepilogo di una fiera intera, con le visite per ora e la media del padiglione.

Cose da sapere se le chiedono:

- il 2026 segna un forte calo sull'anno prima perché c'è **un solo giorno simulato** contro i tre del 2025;
- nel 2026 la media del padiglione non compare: ha dati un solo stand, e mostrarla rivelerebbe i numeri di quello stand;
- «Visite» sono scansioni, non persone diverse.

### 4. La direzione confronta (2 minuti)

Gestionale Power Apps, schermata **Direzione**. Il report Power BI non c'è: la BI della direzione è questa schermata.

- **Parte commerciale**: stand venduti, saturazione, incassi. È letta in diretta da Dataverse, quindi cambia con le vendite fatte dal gestionale.
- **Parte pubblico** (presenze, picchi, curva delle entrate 2024 e 2025): i numeri sono **scritti nell'app**. Sono quelli verificati sulle viste del database, ma non si aggiornano da soli. Va detto, senza aspettare la domanda:

> «Le vendite qui sono in diretta. I numeri del pubblico invece li abbiamo riportati a mano dalle viste che avete appena visto sul cruscotto: il passo successivo è collegarli, con Power BI sulle stesse viste.»

Se chiedono da dove vengono quei numeri, mostrarli dalle viste del database:

```bash
docker compose exec -T db sh -c 'psql -U "$POSTGRES_USER" -d "$POSTGRES_DB" -P pager=off -c "SELECT edizione, presenze, conversione_pct FROM mart.presenze_edizione ORDER BY 1"'
docker compose exec -T db sh -c 'psql -U "$POSTGRES_USER" -d "$POSTGRES_DB" -P pager=off -c "SELECT edizione, stato_dati, stand_venduti, saturazione_mq_pct, ricavo_eur FROM mart.vendite_padiglione WHERE padiglione = '\''TOTALE'\'' ORDER BY 1"'
```

Poi la pagina **Qualità dei dati**.

> «45.660 presenze nel 2024 e 54.599 nel 2025: sono i vostri numeri. E ogni riga scartata o corretta è contata, con la regola che l'ha decisa.»

Nel 2026 c'è solo il contratto venduto davanti a loro: le vendite vere 2026 stanno ancora nel back-office.

### 5. Parte il rinnovo (1 minuto)

Area espositori, edizione 2026, in fondo: «Il tuo stand ti aspetta», prelazione sullo stand `P1-A09`, pulsante **Parla del rinnovo**.

> «Finita la fiera l'espositore ha i suoi risultati e l'invito a tornare nello stesso posto: da qui riparte il ciclo.»

La scadenza della prelazione non è ancora nel database (regola scritta: fino al 31/03) e il flusso di rinnovo del back-office è COM-14 (lavoro BAD): dirlo, non simularlo.

## Numeri attesi (per accorgersi se qualcosa non va)

| Dove | Valore |
|---|---|
| Presenze 2024 / 2025 | 45.660 / 54.599 |
| Ricavi 2024 / 2025 | 706.310 € / 821.731 € |
| 2026 dopo la vendita | 1 stand venduto, 32.733 € |
| Portale 2026 dopo le scansioni | 240 visite, momento migliore alle 13, 152 contatti |

## Se qualcosa va storto

| Problema | Cosa fare |
|---|---|
| Le pagine non rispondono | `docker compose up -d`, aspettare mezzo minuto, ricaricare |
| `vendita` risponde «Stand già venduto» | lo stand ha un altro contratto 2026: `bash scripts/demo-finale.sh pulisci`; se resta, saltare il passo e dirlo |
| Il simulatore non parte | manca Java 21: mostrare il cruscotto su un giorno passato, http://localhost:8081/staff-dashboard/?edizione=2025&data=2025-12-20 |
| Errore di validazione di Flyway all'avvio | in locale sono rimaste viste di un branch non ancora in `main`: tornare su quel branch |
| Un numero non torna | non improvvisare: `bash scripts/carica-dati.sh` rifà il caricamento e il controllo di riconciliazione |

## Dopo la demo

```bash
bash scripts/demo-finale.sh pulisci
bash scripts/simula-giornata.sh pulisci
```
