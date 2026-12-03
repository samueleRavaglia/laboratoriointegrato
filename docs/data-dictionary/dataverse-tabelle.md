# Tabelle Dataverse del back-office commerciale

Le tabelle della soluzione `LaboratorioIntegrato` (publisher `kineticteam`, prefisso `kteam_`), come sono state costruite in COM-02. Sono il back-office dell'ufficio commerciale: listino, planimetria, preventivi e contratti, pagamenti. Come ogni colonna corrisponde al modello condiviso in PostgreSQL è in [mapping-dataverse-core.md](mapping-dataverse-core.md); il processo di vendita è in [processo-vendita.md](../process/processo-vendita.md).

## Scelte di progetto

- **Preventivo e contratto sono la stessa tabella** (`kteam_preventivo`, il cui campo principale è "Numero Contratto"): un contratto è un preventivo che passa allo stato *Firmato*. Evita di copiare dati tra due tabelle; le righe stanno in `kteam_Rigacontratto`, collegate al preventivo.
- **Rimandati dopo la demo del 4/12:** la tabella `kteam_prelazione` (COM-14) e una tabella separata per le righe del preventivo.
- **Le tabelle dell'app di scansione** (`kteam_Scansione`, `kteam_Biglietti_QR`) sono descritte in fondo.

## Convenzioni

- **Chiavi alternative:** `kteam_codice` su Espositore, Codice su Stand (`kteam_codicestand`), Codice + Edizione su Voce di listino (`kteam_codicevoceedizione`). Dataverse rifiuta due righe con lo stesso codice, come PostgreSQL.
- **Chiave tra i sistemi = il codice, mai il GUID.** Il codice (`ESP001`, `P1-A01`, `C2026-0001`) è ciò che viaggia verso PostgreSQL. Il GUID di Dataverse non esce da Dataverse.
- **Numero Contratto automatico** (colonna *Numerazione automatica*): `C2026-{SEQNUM:4}`. L'API accetta solo codici del tipo `C2026-0001`.
- **Importi in euro** con colonne *Valuta*; percentuali (sconto) in colonne *Decimale*.
- **Scelte (Choice)** per gli elenchi chiusi. I valori numerici partono da 249200000 (prefisso del publisher). Alle API si inviano sempre le etichette in testo, mai il numero. L'elenco è in fondo.
- I nomi logici sono senza underscore interni (`kteam_datafirma`); i nomi visualizzati sono in italiano.

## Tabelle

### `kteam_espositore` · Espositore

Anagrafica delle aziende, anche quelle in trattativa che non hanno mai firmato.

| Colonna | Tipo | Obbligatoria | Note |
|---|---|---|---|
| `kteam_codice` | Testo | sì | `ESP001` |
| `kteam_ragionesociale` | Testo | sì | |
| `kteam_partitaiva` | Testo | no | testo, non numero: alcune iniziano con 0 |
| `kteam_settore` | Testo | no | |
| `kteam_citta` | Testo | no | |
| `kteam_referente` | Testo | no | dato personale: resta nel back-office |
| `kteam_emailreferente` | Testo | no | dato personale: resta nel back-office |

### `kteam_Stand` · Stand

Planimetria. La forma dello stand (padiglione, m², posizione) arriva dal modello condiviso e non cambia tra le edizioni; lo stato di vendita riguarda l'edizione in corso. Le ultime cinque colonne servono alla mappa 3D e **esistono solo in Dataverse**.

| Colonna | Tipo | Obbligatoria | Note |
|---|---|---|---|
| `kteam_codice` | Testo | sì | `P1-A01` |
| `kteam_padiglione` | Scelta | sì | P1, P2, P3 |
| `kteam_m` | Decimale | no | metri quadri (nome visualizzato "m²") |
| `kteam_posizione` | Scelta | no | linea, angolo, penisola, isola |
| `kteam_attivodal` | Numero intero | no | prima edizione in cui lo stand esiste |
| `kteam_stato` | Scelta | no | libero, opzionato, venduto; solo per l'edizione in corso |
| `kteam_x`, `kteam_y` | Decimale | no | posizione nel padiglione in metri, dal muro ovest e dal muro nord |
| `kteam_larghezza`, `kteam_profondita` | Decimale | no | metri; larghezza × profondità = m² |
| `kteam_allestimento` | Scelta | no | Arcade, Console, Carte collezionabili, Esports, VR, Merch |

**Le coordinate non sono un dato del cliente.** La planimetria consegnata al kickoff ha solo codice, padiglione, m² e posizione. X, Y, larghezza e profondità sono una disposizione costruita dal team in modo che i lati aperti di ogni stand coincidano con la sua posizione (linea 1, angolo 2, penisola 3, isola 4) e che i m² tornino. Va dichiarato come assunzione.

### `kteam_Vocedilistino` · Voce di listino

Una riga per voce ed edizione. Il listino 2026 si gestisce qui (COM-04); 2024 e 2025 arrivano dall'import storico (COM-03) in sola lettura.

| Colonna | Tipo | Obbligatoria | Note |
|---|---|---|---|
| `kteam_codice` | Testo | sì | `SPAZIO-P1`, `MAGG-ANGOLO`, `SP-STAGE`, `EX-EL3`… |
| `kteam_edizione` | Numero intero | sì | |
| `kteam_voce` | Testo | sì | nome della voce |
| `kteam_unita` | Scelta | no | m², % su area, pacchetto, cad., % |
| `kteam_prezzounitario` | Decimale | no | euro, oppure percentuale per le maggiorazioni (0,10) |
| `kteam_disponibilita` | Numero intero | no | pacchetti di sponsorizzazione disponibili |
| `kteam_note` | Testo multiriga | no | |

### `kteam_preventivo` · Preventivo e contratto

Il lavoro dell'ufficio commerciale, dal preventivo alla firma. Quando lo stato diventa *Firmato*, il flusso COM-08 manda il contratto all'API (`POST /contratti`).

| Colonna | Tipo | Obbligatoria | Note |
|---|---|---|---|
| `kteam_numero` | Testo (numerazione automatica) | sì | "Numero Contratto", `C2026-0001`; è il codice del contratto e la chiave di idempotenza dell'API |
| `kteam_espositore` | Ricerca → Espositore | sì | |
| `kteam_stand` | Ricerca → Stand | sì | uno stand non si vende due volte nella stessa edizione |
| `kteam_edizione` | Numero intero | sì | |
| `kteam_stato` | Scelta | sì | Preventivo, Inviato, Firmato, Annullato |
| `kteam_datainvio` | Data e ora | no | quando il preventivo è stato inviato al cliente (fuso dell'utente; `kteam_datafirma` invece è solo data) |
| `kteam_datafirma` | Data | alla firma | |
| `kteam_imponibilelistino` | Valuta | no | somma delle righe |
| `kteam_sconto` | Decimale | no | 0–1, come in PostgreSQL |
| `kteam_imponibile` | Valuta | no | listino × (1 − sconto); è il ricavo dei KPI |
| `kteam_rinnovo` | Sì/No | no | l'espositore aveva un contratto l'edizione prima |
| `kteam_esitoinvio` | Scelta | no | da inviare, inviato, errore; la scrive il flusso COM-08 |
| `kteam_erroreinvio` | Testo multiriga | no | messaggio dell'ultimo errore dell'API |

### `kteam_Rigacontratto` · Righe

Le voci del preventivo/contratto. Quando il contratto è firmato le righe non si modificano.

| Colonna | Tipo | Obbligatoria | Note |
|---|---|---|---|
| `kteam_preventivo` | Ricerca → Preventivo | no | il documento a cui appartiene |
| `kteam_nriga` | Numero intero | no | ordine; va in `riga` dell'API |
| `kteam_voce` | Ricerca → Voce di listino | no | il flusso invia il codice della voce (`codice_voce`) |
| `kteam_descrizione` | Testo | sì | |
| `kteam_quantita` | Decimale | no | m² per l'area, pezzi per gli extra |
| `kteam_prezzounitario` | Valuta | no | |
| `kteam_importo` | Valuta | no | quantità × prezzo, prima dello sconto |

### `kteam_Pagamento` · Pagamento

Acconto (30% alla firma) e saldo (entro 30 giorni prima dell'apertura), come nelle condizioni del listino.

| Colonna | Tipo | Obbligatoria | Note |
|---|---|---|---|
| `kteam_preventivo` | Ricerca → Preventivo | sì | il contratto a cui appartiene |
| `kteam_tipo` | Scelta | no | acconto, saldo |
| `kteam_scadenza` | Data | no | |
| `kteam_datapagamento` | Data | no | vuota = non pagato; il flusso la invia come `pagato_il` |
| `kteam_importo` | Valuta | sì | |
| `kteam_stato` | Scelta | no | In attesa, Completato, Fallito |
| `kteam_metododipagamento` | Scelta | no | Carta, Bonifico, Contanti |
| `kteam_confermato` | Sì/No | no | |
| `kteam_riferimentopagamento`, `kteam_descrizione` | Testo | no | |

Lo stato in Dataverse (In attesa, Completato, Fallito) riguarda l'incasso. Lo stato per i KPI (pagato, in ritardo, insoluto) si calcola in PostgreSQL da scadenza e data di pagamento (COM-09), con la stessa regola per tutti.

### Tabelle dell'app di scansione

| Tabella | Colonne principali |
|---|---|
| `kteam_Scansione` | `kteam_nomescansione`, `kteam_dataeora`, `kteam_codicebiglietto`, `kteam_tipobiglietto`, `kteam_duratabiglietto`, `kteam_edizione`, `kteam_stand`, `kteam_fasciadeta`, `kteam_consensomarketing`, `kteam_email` |
| `kteam_Biglietti_QR` | `kteam_codiceqr`, `kteam_cognomenome`, `kteam_tipobiglietto`, `kteam_espositore`, `kteam_codicestand` |

## Scelte (Choice)

| Scelta | Valore | Etichetta |
|---|---:|---|
| Padiglione | 249200000 / 01 / 02 | P1 Console & PC / P2 Esports & Community / P3 Indie, Retro & Cosplay |
| Posizione stand | 249200000…03 | Linea / Angolo / Penisola / Isola |
| Stato stand | 249200000…02 | Libero / Opzionato / Venduto |
| Allestimento | 249200000…05 | Arcade / Console / Carte collezionabili / Esports / VR / Merch |
| Stato preventivo | 4 valori | Preventivo / Inviato / Firmato / Annullato |
| Esito invio | 249200000…02 | Da inviare / Inviato / Errore |
| Tipo pagamento | 249200000 / 01 | Acconto / Saldo |
| Stato pagamento | 3 valori | In attesa / Completato / Fallito |
| Metodo di pagamento | 3 valori | Carta / Bonifico / Contanti |
| Tipo biglietto | 249200000…03 | Singolo / Family / Vip / Espositore |
| Durata biglietto | 249200000…02 | 1 giorno / 2 giorni / 3 giorni |
| Fascia d'età | 249200000…04 | 14-17 / 18-24 / 25-34 / 35-44 / 45+ |
