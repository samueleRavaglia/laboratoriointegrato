# Tabelle Dataverse del back-office commerciale

Le tabelle che COM-02 crea nella soluzione `LaboratorioIntegrato` (publisher `kineticteam`, prefisso `kteam_`). Sono il back-office dell'ufficio commerciale: listino, planimetria, preventivi, contratti, pagamenti e prelazione. Come ogni colonna corrisponde al modello condiviso in PostgreSQL è in [mapping-dataverse-core.md](mapping-dataverse-core.md).

## Convenzioni

- **Chiave tra i sistemi = il codice, mai il GUID.** Ogni tabella che passa a PostgreSQL ha una colonna codice (`ESP001`, `P1-A01`, `C2026-0001`) dichiarata **chiave alternativa**. Il GUID di Dataverse non esce da Dataverse.
- **Codici nuovi con numerazione automatica** (colonna *Autonumber*): `ESP{SEQNUM:3}` partendo da 136 (gli storici arrivano a ESP135), `PRV-2026-{SEQNUM:4}`, `C2026-{SEQNUM:4}`.
- **Date "Solo data"** con comportamento *Indipendente dal fuso orario* per firme, scadenze e pagamenti: una scadenza del 20/11 resta il 20/11 per chiunque la legga.
- **Importi in euro** con colonne *Valuta*, valuta unica EUR. Percentuali (sconto, maggiorazioni) in colonne *Decimale*.
- **Scelte (Choice)** dove il valore viene da un elenco chiuso; i valori numerici partono da 100000000 come da standard Dataverse. L'elenco con i codici corrispondenti è in fondo a questo file.
- I nomi logici sono senza underscore interni (`kteam_datafirma`); i nomi visualizzati in italiano.

## Tabelle

### `kteam_espositore` · Espositore

Anagrafica delle aziende, anche quelle in trattativa che non hanno mai firmato.

| Colonna | Tipo | Obbligatoria | Note |
|---|---|---|---|
| `kteam_codice` | Testo (Autonumber) | sì | `ESP001`; chiave alternativa |
| `kteam_ragionesociale` | Testo | sì | colonna nome principale |
| `kteam_partitaiva` | Testo (11) | no | testo, non numero: alcune iniziano con 0 |
| `kteam_settore` | Testo | no | |
| `kteam_citta` | Testo | no | |
| `kteam_referente` | Testo | no | dato personale: resta nel back-office |
| `kteam_emailreferente` | Testo (Email) | no | dato personale: resta nel back-office |

### `kteam_stand` · Stand

Planimetria. La forma dello stand (padiglione, m², posizione) non cambia da un'edizione all'altra; lo stato di vendita riguarda l'edizione in corso.

| Colonna | Tipo | Obbligatoria | Note |
|---|---|---|---|
| `kteam_codice` | Testo | sì | `P1-A01`; nome principale e chiave alternativa |
| `kteam_padiglione` | Scelta *Padiglione* | sì | |
| `kteam_mq` | Decimale (1) | sì | maggiore di 0 |
| `kteam_posizione` | Scelta *Posizione stand* | sì | determina la maggiorazione |
| `kteam_attivodal` | Numero intero | sì | prima edizione in cui lo stand esiste |
| `kteam_stato` | Scelta *Stato stand* | sì | libero, opzionato, venduto (COM-01); solo per l'edizione in corso |

### `kteam_listinovoce` · Voce di listino

Una riga per voce ed edizione. Il listino 2026 si gestisce qui (COM-04); 2024 e 2025 arrivano dall'import storico (COM-03) in sola lettura.

| Colonna | Tipo | Obbligatoria | Note |
|---|---|---|---|
| `kteam_codice` | Testo | sì | `SPAZIO-P1`, `MAGG-ANGOLO`, `SP-STAGE`, `EX-EL3`… |
| `kteam_edizione` | Numero intero | sì | chiave alternativa: edizione + codice |
| `kteam_voce` | Testo | sì | nome principale |
| `kteam_unita` | Scelta *Unità di listino* | no | m², % su area, pacchetto, cad., %; vuota per le condizioni senza prezzo (prelazione) |
| `kteam_prezzounitario` | Decimale (4) | no | euro, oppure percentuale per le maggiorazioni (0,10) |
| `kteam_disponibilita` | Numero intero | no | pacchetti di sponsorizzazione disponibili |
| `kteam_note` | Testo multiriga | no | |

### `kteam_preventivo` · Preventivo

Esiste solo in Dataverse: è il lavoro dell'ufficio commerciale prima della firma (COM-05).

| Colonna | Tipo | Obbligatoria | Note |
|---|---|---|---|
| `kteam_numero` | Testo (Autonumber) | sì | `PRV-2026-0001`; nome principale |
| `kteam_espositore` | Ricerca → Espositore | sì | |
| `kteam_stand` | Ricerca → Stand | sì | |
| `kteam_edizione` | Numero intero | sì | |
| `kteam_stato` | Scelta *Stato preventivo* | sì | bozza, inviato, accettato, rifiutato, scaduto |
| `kteam_validofino` | Data (solo data) | sì | |
| `kteam_imponibilelistino` | Valuta | sì | somma delle righe |
| `kteam_sconto` | Decimale (4) | sì | 0–1, come in PostgreSQL |
| `kteam_imponibile` | Valuta | sì | listino × (1 − sconto) |

### `kteam_rigapreventivo` e `kteam_rigacontratto` · Righe

Stesse colonne. Alla conversione in contratto (COM-07) le righe del preventivo si copiano: il contratto firmato non cambia se poi qualcuno modifica il preventivo.

| Colonna | Tipo | Obbligatoria | Note |
|---|---|---|---|
| `kteam_preventivo` / `kteam_contratto` | Ricerca | sì | il documento a cui appartiene |
| `kteam_riga` | Numero intero | sì | ordine; chiave alternativa con il documento |
| `kteam_codicevoce` | Testo | sì | `SPAZIO`, `MAGG`, `EX-…`, `SP-…`, come nelle righe storiche |
| `kteam_descrizione` | Testo | sì | nome principale |
| `kteam_quantita` | Decimale (2) | sì | m² per l'area, pezzi per gli extra |
| `kteam_prezzounitario` | Valuta | sì | |
| `kteam_importo` | Valuta | sì | quantità × prezzo, prima dello sconto |

### `kteam_contratto` · Contratto

Nasce dalla conversione di un preventivo accettato. Quando è firmato, il flusso COM-08 lo manda all'API.

| Colonna | Tipo | Obbligatoria | Note |
|---|---|---|---|
| `kteam_codice` | Testo (Autonumber) | sì | `C2026-0001`; nome principale e chiave alternativa |
| `kteam_preventivo` | Ricerca → Preventivo | no | vuota per i contratti storici importati |
| `kteam_espositore` | Ricerca → Espositore | sì | |
| `kteam_stand` | Ricerca → Stand | sì | uno stand non si vende due volte nella stessa edizione (COM-07) |
| `kteam_edizione` | Numero intero | sì | |
| `kteam_stato` | Scelta *Stato contratto* | sì | bozza, firmato, annullato |
| `kteam_datafirma` | Data (solo data) | alla firma | |
| `kteam_imponibilelistino` | Valuta | sì | |
| `kteam_sconto` | Decimale (4) | sì | 0–1 |
| `kteam_imponibile` | Valuta | sì | è il ricavo dei KPI |
| `kteam_rinnovo` | Sì/No | sì | l'espositore aveva un contratto l'edizione prima |
| `kteam_esitoinvio` | Scelta *Esito invio* | no | da inviare, inviato, errore; la scrive il flusso COM-08 |
| `kteam_inviatoil` | Data e ora | no | ultimo invio riuscito all'API |
| `kteam_erroreinvio` | Testo multiriga | no | messaggio dell'ultimo errore |

### `kteam_pagamento` · Pagamento

Due righe per contratto: acconto (30% alla firma) e saldo (entro 30 giorni prima dell'apertura), come nelle condizioni del listino.

| Colonna | Tipo | Obbligatoria | Note |
|---|---|---|---|
| `kteam_contratto` | Ricerca → Contratto | sì | chiave alternativa con il tipo |
| `kteam_tipo` | Scelta *Tipo pagamento* | sì | acconto, saldo |
| `kteam_scadenza` | Data (solo data) | sì | |
| `kteam_pagatoil` | Data (solo data) | no | vuota = non pagato |
| `kteam_importo` | Valuta | sì | |
| `kteam_esitoinvio`, `kteam_inviatoil` | come nel contratto | no | per il flusso pagamento → API (COM-13) |

Lo stato (pagato, in ritardo, insoluto) non è una colonna: si calcola da scadenza e data di pagamento, con la stessa regola delle viste in PostgreSQL (COM-09).

### `kteam_prelazione` · Prelazione

Esiste solo in Dataverse (COM-14). Chi ha esposto l'edizione prima ha diritto allo stesso stand fino alla scadenza del listino (31/03).

| Colonna | Tipo | Obbligatoria | Note |
|---|---|---|---|
| `kteam_espositore` | Ricerca → Espositore | sì | |
| `kteam_stand` | Ricerca → Stand | sì | lo stand dell'anno prima |
| `kteam_edizione` | Numero intero | sì | l'edizione per cui vale |
| `kteam_contrattoprecedente` | Ricerca → Contratto | sì | il contratto che dà il diritto |
| `kteam_scadenza` | Data (solo data) | sì | |
| `kteam_stato` | Scelta *Stato prelazione* | sì | in attesa, esercitata, rinunciata, scaduta |

## Scelte (Choice)

| Scelta | Valore | Etichetta | Codice in PostgreSQL |
|---|---:|---|---|
| Padiglione | 100000000 | P1 Console & PC | `P1` |
| | 100000001 | P2 Esports & Community | `P2` |
| | 100000002 | P3 Indie, Retro & Cosplay | `P3` |
| Posizione stand | 100000000 | Linea | `linea` |
| | 100000001 | Angolo | `angolo` |
| | 100000002 | Penisola | `penisola` |
| | 100000003 | Isola | `isola` |
| Unità di listino | 100000000 | m² | `m²` |
| | 100000001 | % su area | `% su area` |
| | 100000002 | Pacchetto | `pacchetto` |
| | 100000003 | cad. | `cad.` |
| | 100000004 | % | `%` (condizioni: acconto) |
| Tipo pagamento | 100000000 | Acconto | `acconto` |
| | 100000001 | Saldo | `saldo` |
| Stato stand | 100000000 / 01 / 02 | Libero / Opzionato / Venduto | (solo Dataverse) |
| Stato preventivo | 100000000…04 | Bozza / Inviato / Accettato / Rifiutato / Scaduto | (solo Dataverse) |
| Stato contratto | 100000000…02 | Bozza / Firmato / Annullato | (solo Dataverse: in PostgreSQL arrivano solo i firmati) |
| Esito invio | 100000000…02 | Da inviare / Inviato / Errore | (solo Dataverse) |
| Stato prelazione | 100000000…03 | In attesa / Esercitata / Rinunciata / Scaduta | (solo Dataverse) |

Le scelte si creano come **scelte globali** nella soluzione, così le usano tutte le tabelle e i flussi con gli stessi valori.
