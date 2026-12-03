# Mappatura Dataverse ↔ core

Come i dati del back-office commerciale (Dataverse, [dataverse-tabelle.md](dataverse-tabelle.md)) e il modello condiviso in PostgreSQL (`core`, migrazioni `V3` e `V4`) si corrispondono campo per campo, chi è la fonte di ogni dato e in quale direzione si muove. Completa la decisione D7 di [docs/architettura.md](../architettura.md): Power Platform scrive in PostgreSQL **solo attraverso le API**, mai direttamente nel database.

## Chi è la fonte di cosa

| Dato | Fonte | Verso l'altro sistema | Come | Task |
|---|---|---|---|---|
| Espositori storici (ESP001–ESP135) | `core` (Excel 2024–2025) | → Dataverse, una volta | import storico | COM-03 |
| Espositori nuovi dal 2026 | Dataverse | → `core` | dentro `POST /api/contratti` | COM-06, COM-08 |
| Planimetria (forma degli stand) | `core` (Excel) | → Dataverse, una volta | import storico | COM-03 |
| Stato degli stand (libero, opzionato, venduto) | Dataverse | non esce | | COM-04 |
| Listino 2026 | Dataverse | non esce (vedi sotto) | | COM-04 |
| Listini 2024, 2025 | `core` (ricostruiti, A03) | → Dataverse, una volta | import storico | COM-03 |
| Preventivi e loro righe | Dataverse | non escono | | COM-05 |
| Contratti storici 2024–2025 | `core` | → Dataverse, una volta | import storico (servono a prelazione e rinnovo) | COM-03 |
| Contratti firmati dal 2026, con righe | Dataverse | → `core` | `POST /api/contratti` alla firma | COM-06, COM-08 |
| Pagamenti 2026 | Dataverse | → `core` | `POST /api/pagamenti` a ogni registrazione | COM-12, COM-13 |
| Prelazione | Dataverse | non esce | | COM-14 |

Ogni dato ha **una sola fonte**: chi non è la fonte lo legge e non lo modifica. Così un contratto non può avere due versioni diverse in Power BI e nel portale.

Il listino 2026 non va in `core` perché nessun KPI lo usa: i ricavi vengono dagli importi dei contratti, non dal listino. `core.listino_voce` 2026 resta quello caricato dall'Excel del kickoff, come riferimento.

## Le chiavi

- **Tra i due sistemi viaggiano solo i codici**: `ESP001`, `P1-A01`, `C2026-0001`, `SPAZIO-P1`. In `core` sono chiavi primarie. In Dataverse sono chiavi alternative: `kteam_codice` su Espositore, `kteam_codicestand` (Codice) su Stand e `kteam_codicevoceedizione` (Codice + Edizione) su Voce di listino. Il Numero Contratto è unico perché a numerazione automatica.
- **Il GUID di Dataverse non esce mai.** Le colonne di ricerca (es. `kteam_espositore`) diventano il codice della riga collegata: il flusso legge `kteam_espositore.kteam_codice` e manda `ESP001`.
- **Il codice del contratto è anche la chiave di idempotenza.** Se il flusso ritenta, l'API riceve due volte `C2026-0001` e lo registra una volta sola.

## Campo per campo

Legenda della direzione: **D → C** Dataverse verso `core` (via API), **C → D** `core` verso Dataverse (import storico), **=** stesso valore in entrambi.

### Espositore: `kteam_espositore` ↔ `core.espositore`

| Dataverse | core | Direzione | Conversione |
|---|---|---|---|
| `kteam_codice` | `id` | = | testo |
| `kteam_ragionesociale` | `ragione_sociale` | = | |
| `kteam_partitaiva` | `partita_iva` | = | testo, vuota → NULL |
| `kteam_settore` | `settore` | = | |
| `kteam_citta` | `citta` | = | |
| `kteam_referente` | `referente` | = | dato personale: non esce da back-office e `core` |
| `kteam_emailreferente` | `email_referente` | = | dato personale: idem |

### Stand: `kteam_stand` ↔ `core.stand`

| Dataverse | core | Direzione | Conversione |
|---|---|---|---|
| `kteam_codice` | `codice` | C → D | |
| `kteam_padiglione` | `padiglione` | C → D | scelta → `P1`, `P2`, `P3` |
| `kteam_m` | `mq` | C → D | nome visualizzato "m²" |
| `kteam_posizione` | `posizione` | C → D | scelta → `linea`, `angolo`, `penisola`, `isola` |
| `kteam_attivodal` | `attivo_dal` | C → D | |
| `kteam_stato` | — | solo Dataverse | in `core` "venduto" = esiste un contratto per edizione e stand |
| `kteam_x`, `kteam_y`, `kteam_larghezza`, `kteam_profondita`, `kteam_allestimento` | — | solo Dataverse | servono alla mappa 3D; le coordinate sono un'assunzione del team |

### Voce di listino: `kteam_vocedilistino` ↔ `core.listino_voce`

| Dataverse | core | Direzione | Conversione |
|---|---|---|---|
| `kteam_edizione` + `kteam_codice` | `edizione` + `codice` | C → D per 2024–2025 | chiave composta in entrambi (chiave alternativa `kteam_codicevoceedizione` in Dataverse) |
| `kteam_voce` | `voce` | C → D | |
| `kteam_unita` | `unita` | C → D | scelta → testo (`m²`, `% su area`…) |
| `kteam_prezzounitario` | `prezzo_unitario_eur` | C → D | decimale; percentuale per le maggiorazioni |
| `kteam_disponibilita` | `disponibilita` | C → D | |
| `kteam_note` | `note` | C → D | |

### Contratto: `kteam_preventivo` ↔ `core.contratto`

In Dataverse preventivo e contratto sono la stessa tabella: un contratto è un preventivo in stato *Firmato*.

| Dataverse | core | Direzione | Conversione |
|---|---|---|---|
| `kteam_numero` | `id` | D → C (2026), C → D (storici) | "Numero Contratto", numerazione automatica `C2026-{SEQNUM:4}`; chiave di idempotenza dell'API |
| `kteam_espositore` | `id_espositore` | D → C | ricerca → `kteam_codice` dell'espositore |
| `kteam_stand` | `codice_stand` | D → C | ricerca → `kteam_codice` dello stand |
| `kteam_edizione` | `edizione` | D → C | |
| `kteam_datafirma` | `data_firma` | D → C | data senza ora (`2026-03-15`) |
| `kteam_imponibilelistino` | `imponibile_listino_eur` | D → C | valuta → numero con due decimali |
| `kteam_sconto` | `sconto_pct` | D → C | 0–1 in entrambi |
| `kteam_imponibile` | `imponibile_eur` | D → C | idem |
| `kteam_rinnovo` | `rinnovo` | D → C | sì/no → boolean |
| — | `origine` | | l'API scrive `power_apps`, il caricamento `storico` |
| `kteam_stato` | — | solo Dataverse | si invia solo quando diventa *Firmato* |
| `kteam_datainvio` | — | solo Dataverse | data e ora: quando il preventivo è stato inviato al cliente |
| `kteam_esitoinvio`, `kteam_erroreinvio` | — | solo Dataverse | li scrive il flusso con la risposta dell'API |

### Righe del contratto: `kteam_rigacontratto` ↔ `core.riga_contratto`

Viaggiano **dentro** il contratto, nella stessa chiamata: un contratto in `core` non resta mai senza righe.

| Dataverse | core | Direzione | Conversione |
|---|---|---|---|
| `kteam_preventivo` | `id_contratto` | D → C | implicito: sono nel corpo del contratto |
| `kteam_nriga` | `riga` | D → C | |
| `kteam_voce` | `codice_voce` | D → C | ricerca → `kteam_codice` della voce di listino |
| `kteam_descrizione` | `descrizione` | D → C | |
| `kteam_quantita` | `quantita` | D → C | |
| `kteam_prezzounitario` | `prezzo_unitario_eur` | D → C | valuta → numero |
| `kteam_importo` | `importo_eur` | D → C | idem |

### Pagamento: `kteam_pagamento` ↔ `core.pagamento`

| Dataverse | core | Direzione | Conversione |
|---|---|---|---|
| `kteam_preventivo` | `id_contratto` | D → C | ricerca → `kteam_numero` del contratto |
| `kteam_tipo` | `tipo` | D → C | scelta → `acconto`, `saldo` |
| `kteam_scadenza` | `scadenza` | D → C | data senza ora |
| `kteam_datapagamento` | `pagato_il` | D → C | vuota = non pagato → NULL |
| `kteam_importo` | `importo_eur` | D → C | negli storici è NULL: il file non lo riporta |
| `kteam_stato`, `kteam_metododipagamento`, `kteam_confermato`, `kteam_riferimentopagamento`, `kteam_descrizione` | — | solo Dataverse | lo stato per i KPI si calcola in `core` da scadenza e data di pagamento |

### Solo in Dataverse

I preventivi non ancora firmati e gli stati (stand, preventivo, invio, pagamento) non hanno una tabella in `core`. Sono il lavoro del commerciale prima della firma; i KPI partono dai contratti firmati. Le tabelle `kteam_prelazione` (COM-14) e righe del preventivo separate sono rimandate a dopo la demo del 4/12: oggi non esistono.

## Conversioni comuni

- **Date.** Le colonne Dataverse "Solo data" diventano `date` in PostgreSQL, senza fuso orario. L'unica colonna "Data e ora" del commerciale è `kteam_datainvio` (fuso dell'utente), che resta in Dataverse.
- **Importi.** Dataverse aggiunge a ogni colonna Valuta una copia `_base`: si invia sempre la colonna principale (es. `kteam_imponibile`), che con valuta unica EUR ha lo stesso valore.
- **Scelte.** Si invia il codice testuale (`acconto`, `P1`), mai il numero (249200000…): la tabella di corrispondenza è in fondo a [dataverse-tabelle.md](dataverse-tabelle.md). Se una scelta cambia numero, l'API non se ne accorge.
- **Vuoti.** Una colonna vuota diventa `null` nel JSON e NULL in PostgreSQL. Lo stato di un pagamento si calcola, non si invia.

## Regole che devono valere in entrambi i sistemi

| Regola | In Dataverse | In `core` |
|---|---|---|
| Uno stand si vende una volta per edizione | blocco alla conversione del preventivo (COM-07) | `UNIQUE (edizione, codice_stand)`; l'API risponde 409 |
| Imponibile = listino × (1 − sconto) | calcolo nel preventivo | controllo A22 al caricamento, validazione dell'API |
| Righe = imponibile di listino | somma delle righe | idem |
| Stato del pagamento (pagato, in ritardo, insoluto) | calcolo per i solleciti (COM-09, COM-10) | viste `mart` (DIR-04) con la stessa regola |

## Cosa serve al contratto API (F-06)

La mappatura fissa il corpo delle due chiamate di scrittura del commerciale:

- **`POST /api/contratti`**: `codice`, `edizione`, `espositore` (`codice` più, solo per un espositore nuovo, `ragione_sociale`, `partita_iva`, `settore`, `citta`), `codice_stand`, `data_firma`, `imponibile_listino_eur`, `sconto_pct`, `imponibile_eur`, `rinnovo`, `righe[]` (`riga`, `codice_voce`, `descrizione`, `quantita`, `prezzo_unitario_eur`, `importo_eur`). Il referente e la sua email non viaggiano: servono solo al back-office.
- **`POST /api/pagamenti`**: `codice_contratto`, `tipo`, `scadenza`, `pagato_il`, `importo_eur`.

Risposte che il flusso deve gestire: 201 creato, 200 già presente (ritentativo), 409 stand già venduto, 422 dati non validi con il campo che non va. Il flusso scrive l'esito in `kteam_esitoinvio` e il messaggio in `kteam_erroreinvio`.

## Domande aperte

1. **Contratto modificato o annullato dopo la firma.** Oggi l'API riceve solo contratti firmati e non li modifica. Se il cliente annulla un contratto, serve `DELETE /api/contratti/{codice}` o uno stato `annullato` in `core`? Da decidere con il cliente prima di congelare l'OpenAPI.
2. **Anagrafica espositore modificata in Dataverse.** Con questa proposta un cambio di ragione sociale arriva in `core` solo con il contratto successivo. Se la direzione vuole i nomi aggiornati subito in Power BI, serve una chiamata in più (`PUT /api/espositori/{codice}`).
