# Struttura Dataverse: back-office commerciale ARCADE Milano

Questo documento descrive le tabelle Dataverse del lato BAD (gestione commerciale) e spiega perché sono fatte così. Fa da complemento a `mapping-dataverse-core.md`, che descrive la corrispondenza con il modello condiviso PostgreSQL (`core`).

## In breve

- Dataverse contiene il **lavoro commerciale**: espositori, stand, listino, contratti, righe e pagamenti.  
- PostgreSQL (`core`) contiene il **modello condiviso** per BI e portali. Lo alimenta il BID.  
- I dati 2026 passano da Dataverse a `core` **solo attraverso le API** (decisione D7), mai scrivendo direttamente nel database.  
- Ogni dato ha **una sola fonte**: chi non è la fonte lo legge e non lo modifica.

## Ambiente e soluzione

| Voce | Valore |
| :---- | :---- |
| Ambiente | Microsoft Power Platform 2026 (tipo Developer) |
| Soluzione | ARCADE Milano |
| Publisher | KTeam, prefisso `kteam` |

Il prefisso `kteam_` viene aggiunto da Dataverse a ogni tabella e colonna. Per questo le intestazioni del file di import non lo contengono: scriverlo due volte avrebbe prodotto nomi come `kteam_kteam_codice`. Il prefisso non si può cambiare dopo la creazione, ed è il motivo per cui è stato fissato prima di creare qualsiasi tabella.

## Le tabelle

I nomi tra parentesi sono i nomi del file `mapping-dataverse-core.md`. Nell'ambiente alcune tabelle hanno nomi visualizzati diversi, perché l'import assistito dall'IA li ha proposti così.

| Tabella nell'ambiente | Tabella nel mapping | A cosa serve |
| :---- | :---- | :---- |
| espositore | `kteam_espositore` | Anagrafica degli espositori |
| stand | `kteam_stand` | Planimetria: ogni stand con padiglione, metri quadri e posizione |
| listino voce | `kteam_listinovoce` | Voci di listino per edizione |
| contratto espositore | `kteam_contratto` | Contratto di un espositore per uno stand e un'edizione |
| riga contratto | `kteam_rigacontratto` | Righe di dettaglio di un contratto |
| pagamento contratto | `kteam_pagamento` | Acconti e saldi legati a un contratto |

I nomi schema delle tabelle (quelli che contano per flussi e API) vanno controllati e annotati qui, se diversi da quelli del mapping.

### espositore

| Colonna | Tipo previsto | Note |
| :---- | :---- | :---- |
| codice | Testo | Colonna primaria e chiave alternativa (`ESP001`) |
| ragionesociale | Testo |  |
| partitaiva | Testo | Vuota diventa NULL in `core` |
| settore | Testo |  |
| citta | Testo |  |
| referente | Testo | Dato personale: non esce da back-office e `core` |
| emailreferente | Email | Dato personale: idem |

### stand

| Colonna | Tipo previsto | Note |
| :---- | :---- | :---- |
| codice | Testo | Colonna primaria e chiave alternativa (`P1-A01`) |
| padiglione | Scelta | P1, P2, P3 |
| mq | Decimale |  |
| posizione | Scelta | linea, angolo, penisola, isola |
| attivodal | Solo data |  |
| stato | Scelta | Libero, opzionato, venduto. Esiste solo in Dataverse |

### listino voce

| Colonna | Tipo previsto | Note |
| :---- | :---- | :---- |
| codice | Testo | Colonna primaria (`SPAZIO-P1`) |
| edizione | Numero intero | Insieme a `codice` forma la chiave alternativa |
| voce | Testo |  |
| unita | Scelta | Per esempio `m²`, `% su area` |
| prezzounitario | Decimale | Percentuale per le maggiorazioni |
| disponibilita | Testo |  |
| note | Testo |  |

### contratto espositore

| Colonna | Tipo previsto | Note |
| :---- | :---- | :---- |
| codice | Testo | Colonna primaria e chiave alternativa (`C2026-0001`). È anche la chiave di idempotenza dell'API |
| espositore | Ricerca | Verso espositore |
| stand | Ricerca | Verso stand |
| edizione | Numero intero |  |
| datafirma | Solo data |  |
| imponibilelistino | Valuta |  |
| sconto | Decimale | Da 0 a 1 |
| imponibile | Valuta |  |
| rinnovo | Sì/No |  |
| stato | Scelta | Si invia a `core` solo quando diventa Firmato |
| preventivo | Ricerca | Verso preventivo, quando la tabella esisterà |
| esitoinvio | Scelta | Scritta dal flusso con la risposta dell'API |
| inviatoil | Data e ora | Scritta dal flusso |
| erroreinvio | Testo multilinea | Scritta dal flusso |

### riga contratto

| Colonna | Tipo previsto | Note |
| :---- | :---- | :---- |
| (colonna primaria) | Testo | Aggiunta per tecnica, non è nel mapping |
| contratto | Ricerca | Verso contratto espositore |
| riga | Numero intero |  |
| codicevoce | Testo | Resta testo: non è una Ricerca verso il listino |
| descrizione | Testo |  |
| quantita | Decimale |  |
| prezzounitario | Valuta |  |
| importo | Valuta |  |

### pagamento contratto

| Colonna | Tipo previsto | Note |
| :---- | :---- | :---- |
| (colonna primaria) | Testo | Aggiunta per tecnica, non è nel mapping |
| contratto | Ricerca | Verso contratto espositore |
| tipo | Scelta | acconto, saldo |
| scadenza | Solo data |  |
| pagatoil | Solo data | Vuota se non ancora pagato |
| importo | Valuta |  |

## Le relazioni

In Dataverse una relazione si crea dal lato "molti" con una colonna **Ricerca**.

| Colonna Ricerca | Tabella padre | Cardinalità |
| :---- | :---- | :---- |
| contratto espositore.espositore | espositore | 1 a N |
| contratto espositore.stand | stand | 1 a N |
| riga contratto.contratto | contratto espositore | 1 a N |
| pagamento contratto.contratto | contratto espositore | 1 a N |
| contratto espositore.preventivo | preventivo | 1 a N nel modello, in pratica 1 a 1 (da creare) |

`listino voce` non ha relazioni: nel mapping la riga contratto riporta il codice della voce come testo, non come collegamento.

## Perché è fatto così

**Un solo prefisso, nessun suffisso.** Il prefisso lo aggiunge Dataverse. Il nome schema di una tabella o colonna non si cambia dopo la creazione, quindi un errore nel nome si ripara solo ricreando.

**Tra i due sistemi viaggiano solo i codici** (`ESP001`, `P1-A01`, `C2026-0001`, `SPAZIO-P1`). Il GUID interno di Dataverse non esce mai: le Ricerche diventano il codice della riga collegata. Per questo `codice` è una chiave alternativa in ogni tabella principale, così i dati si caricano e si aggiornano partendo dal codice.

**Il codice del contratto è la chiave di idempotenza.** Se il flusso Power Automate ritenta l'invio, l'API riceve due volte `C2026-0001` e lo registra una volta sola.

**I valori delle scelte si inviano come testo** (`acconto`, `P1`), mai come numero Dataverse. Se una scelta cambia numero, l'API non se ne accorge.

**Le righe del contratto viaggiano dentro il contratto**, nella stessa chiamata API. Un contratto in `core` non resta mai senza righe.

**Le colonne primarie di riga contratto e pagamento sono aggiunte.** In Dataverse la colonna primaria deve essere di testo e non può diventare una Ricerca. Nel mapping la colonna `contratto` è un collegamento, quindi serviva un'altra colonna come primaria. Non è un campo del mapping: va concordata con il BID e non invia nulla a `core`.

**Le date sono "Solo data".** Nel mapping sono date senza ora, per evitare problemi di fuso orario tra Dataverse e PostgreSQL.

## Da fare e punti aperti

- **Chiavi alternative** da creare: `codice` su espositore, stand, contratto; `edizione` \+ `codice` su listino voce.  
- **Tabelle solo Dataverse non ancora create:** `preventivo`, `rigapreventivo`, `prelazione`. Il mapping le cita ma non ne descrive le colonne.  
- **Tipi da verificare**, perché il mapping non li specifica del tutto: `stand.stato`, `listino voce.unita`, `listino voce.disponibilita`, `listino voce.edizione`, `contratto.edizione`, `contratto.stato`, `contratto.esitoinvio`, `riga contratto.riga`.  
- **Date nell'import dei dati veri.** L'import da Excel ha scambiato giorno e mese in date con giorno da 1 a 12 (1 aprile letto come 4 gennaio). Prima del caricamento dello storico: date come testo ISO (`2026-04-01`) o impostazioni locali esplicite, e controllo di un campione.  
- **Dati di prova.** Le righe di esempio importate da Excel vanno cancellate.  
- **Domande aperte dal mapping:** annullamento di un contratto dopo la firma, e aggiornamento dell'anagrafica espositore in `core`.