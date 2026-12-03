# App di scansione · disegno

L'app Power Apps che legge i QR. Ha due usi, con lo stesso componente di lettura (PCF) e due destinazioni diverse dei dati:

| Uso | Dove | Dove finisce il dato | Stato |
|---|---|---|---|
| **Ingresso** | varchi | tabella Dataverse `Scansione` | in costruzione (PCF `ScannerIngressi`) |
| **Stand** | stand degli espositori | `POST /api/stand/{codice}/scansioni` (`registerStandScan`) | da disegnare, è l'oggetto di POR-02 |

Serve a POR-02 (disegno), POR-03 (schermate), POR-05 (collegamento all'API).

## Per chi e dove

- **Chi usa l'app:** staff ai varchi e personale dello stand, in piedi, con il telefono in una mano.
- **Rete:** quella di fiera, che si satura. L'app deve poter continuare a lavorare quando la rete cade (vedi «Senza rete»).
- **Regola generale:** chi scansiona non vede i dati del visitatore. Vede solo l'esito.

## Mockup

Il mockup approvato il 26/11. Le immagini sono in `img/`, accanto a questo file.

| Lettura | Ingresso consentito | Già scansionato | Non valido |
|---|---|---|---|
| ![Schermata di lettura con mirino e interruttore Scansiona / Inserisci codice](img/app-scansione-lettura.png) | ![Esito verde: ingresso consentito](img/app-scansione-esito-ok.png) | ![Esito giallo: già scansionato](img/app-scansione-esito-gia-scansionato.png) | ![Esito rosso: biglietto non valido](img/app-scansione-esito-non-valido.png) |

- **Lettura:** barra in alto con il giorno, camera con mirino arancione e linea che sale e scende, interruttore in basso tra **Scansiona** e **Inserisci codice**.
- **Esiti:** a tutto schermo, con colore, simbolo e titolo. Verde = consentito, giallo = già scansionato, rosso = non valido. Hanno un solo scopo: dire subito se la persona può entrare.
- **Biglietto del visitatore:** è un'altra schermata, per chi ha comprato il biglietto, non per chi scansiona ([immagine](img/app-scansione-biglietto-visitatore.png)).

**Differenza da sistemare.** Nel mockup gli esiti mostrano anche nome, numero del biglietto, tipo e validità. La decisione presa dopo il mockup (26/11 sera) è che chi scansiona **non vede i dati del visitatore**: dopo la lettura compare solo l'esito per 3–4 secondi. Se si segue la decisione, nelle tre schermate di esito vanno tolti nome e scheda con i dettagli. La nota (per esempio «Il biglietto vale per un altro giorno») può restare, perché non contiene dati personali.

## Il componente di lettura (PCF)

Solo la lettura del QR è in TypeScript (PCF `ScannerIngressi`). Tutto il resto dell'app è Power Apps nativo (Power Fx).

- Vista camera con linea di scansione che sale e scende.
- Interruttore **Scansiona / Inserisci codice**, per quando il QR non si legge.
- Dopo la lettura il componente mostra l'esito per 3–4 secondi e passa al prossimo, senza altri tocchi.

## Contenuto del QR

Il QR del biglietto contiene i dati, non un rimando alla tabella `Biglietti_QR`:

- nome e cognome
- data e ora di inizio evento
- id del biglietto
- tipo di ingresso: Singolo, Family, Vip, Espositore
- se è cliente o espositore

Per lo stand l'API accetta un solo campo `codice_biglietto` (massimo 50 caratteri, senza spazi, **D-API-2 ancora da confermare**). Quindi dal QR allo stand si manda l'**id del biglietto**, non l'intero contenuto.

## Uso 1 · Ingresso

### Esiti

| Esito | Colore | Quando | Cosa si vede |
|---|---|---|---|
| **Valido** | verde | biglietto valido per il giorno | «OK» |
| **Già scansionato** | giallo | già entrato e ingresso ancora attivo | «Già scansionato» |
| **Non valido** | rosso | biglietto non valido per quel giorno (es. giorno 2 con biglietto solo per il giorno 1) | «Non valido» |

Il **Vip** è sempre valido. Durata biglietto: 1, 2 o 3 giorni. Le schermate di esito non mostrano nome, cognome o altri dati.

### Dati scritti

Una riga nella tabella Dataverse `Scansione` per ogni lettura, con tipo biglietto (Singolo / Family / Vip / Espositore) e durata (1-2-3 giorni).

## Uso 2 · Stand

### Accesso

Ogni stand ha il suo codice (`{codice}` nell'URL). L'app lo conosce all'avvio, non lo chiede a ogni scansione. La chiave dell'API (`ARCADE_API_KEY_APP_SCANNER`, ruolo `SERVIZIO_APP_SCANNER`) sta nella connessione e non compare mai nell'interfaccia.

### Flusso delle schermate

1. **Lettura QR** (PCF).
2. **Fascia d'età**: 5 bottoni grandi, uno per fascia accettata dall'API: `14-17`, `18-24`, `25-34`, `35-44`, `45+`.
3. **Provincia** (facoltativa). Se vuota vale ND, non dichiarata.
4. **Consenso marketing**: interruttore **spento di default**, il consenso non si presume mai. Se acceso compaiono email e interesse (facoltativo).
5. **Conferma**: esito per 3–4 secondi, poi si torna alla lettura.

### Regole sui minori

- Fascia `14-17` = minore. La schermata dell'email **non compare**.
- Anche se arrivasse, l'API non salva mai l'email di un minore: `contatto_registrato` torna `false`.
- L'email viene salvata solo con consenso e solo per adulti.

### Dati inviati

Corpo di `registerStandScan` (schema `ScansioneNuova`):

| Campo | Obbligatorio | Da dove viene |
|---|---|---|
| `id_scansione` | sì | UUID generato dall'app a ogni lettura (chiave di idempotenza) |
| `edizione` | sì | 2026 |
| `scansionata_il` | sì | data e ora con fuso orario, dentro l'anno dell'edizione |
| `fascia_eta` | sì | schermata 2 |
| `consenso_marketing` | sì | schermata 4 (`false` di default) |
| `codice_biglietto` | no | id del biglietto letto dal QR (D-API-2) |
| `provincia` | no | schermata 3, sigla in maiuscolo |
| `email` | no | schermata 4, solo con consenso e adulto |
| `interesse` | no | schermata 4, massimo 200 caratteri |

### Risposte dell'API

| Codice | Significato | Cosa fa l'app |
|---|---|---|
| 201 | scansione registrata | conferma verde |
| 200 | già registrata (stesso `id_scansione`) | conferma verde, nessun doppione |
| 404 | codice stand sconosciuto | errore di configurazione, avvisa lo staff |
| 422 | dato non valido (es. email scritta male) | riporta alla schermata del campo, da correggere |

L'esito contiene `contatto_registrato`: `false` se manca il consenso o se è un minore. L'app mostra «Registrata» e non promette mai che il contatto sia stato salvato.

## Senza rete

- La scansione si mette in una coda sul telefono con il suo `id_scansione`.
- L'app la rinvia appena torna la rete. Poiché l'invio è idempotente (stesso UUID → 200), un rinvio non crea doppioni.
- In alto compare il numero di scansioni in attesa.
- Per l'ingresso il controllo «già scansionato» richiede i dati aggiornati: senza rete l'app deve dirlo, non indovinare.

## Punti aperti

| # | Domanda | Con chi |
|---|---|---|
| D-API-2 | cosa contiene `codice_biglietto` e se resta entro 50 caratteri | Samuele (BID) |
| 1 | dove tenere la coda offline (collezione locale o `SaveData`) | noi |
| 2 | quando partono le scansioni agli stand (parte futura rispetto all'ingresso) | gruppo |
| 3 | se dopo la scansione di ingresso anche il personale vede almeno il tipo di biglietto | gruppo |
| 4 | chiave `ARCADE_API_KEY_APP_SCANNER` e host del tunnel per POR-05 | Samuele (BID) |
