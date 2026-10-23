# Architettura e decisioni

> Ogni decisione ha il formato: **cosa** decidiamo, **perché**, **alternativa scartata**. Quando una decisione cambia, si aggiorna qui con la data: è il documento che mostriamo al cliente quando chiede "perché avete fatto così".

## Il principio guida

Il cliente valuta soprattutto due cose che i fogli Excel oggi non garantiscono: **i numeri devono tornare tra le diverse viste** e **i dati devono essere protetti** (concorrenti, minori). Entrambe si ottengono con la stessa scelta: **un solo posto dove i dati vengono puliti e un solo posto dove i KPI vengono calcolati**. Tutto il resto (API, cruscotto, portale, Power BI) legge da lì e non ricalcola nulla.

```
 SORGENTI                    POSTGRESQL                                   CONSUMATORI
 ─────────                   ─────────────────────────────────────────    ───────────────────────
 CSV biglietteria ─┐         staging  →  core  →  mart (viste KPI)         ┌→ API Spring Boot ─→ cruscotto staff
 CSV tornelli ─────┤  COPY   (testo     (tipi,    un'unica definizione  ───┤                   └→ portale espositori
 CSV stand ────────┤ ──────→  grezzo)    chiavi,   di ogni indicatore      └→ Power BI direzione
 Excel commerciale ┘                     flag di
                                         qualità)
 Dataverse (2026) ─── Power Automate ──→ API ──→ core
 App scanner stand ── Power Apps ──────→ API ──→ core   (tempo reale)
                                         qualita: scarti e anomalie
```

## D1. Un unico repository, una cartella per responsabilità

**Cosa.** Monorepo con cartelle `db/`, `etl/`, `api/`, `web/`, `powerplatform/`, `docs/`, `analisi/`, `data/`.

**Perché.** È richiesto dalla consegna, ma è anche la scelta giusta: lo schema dati è il contratto tra BAD e BID, e se vive nello stesso repository di chi lo usa ogni modifica è visibile a tutti nella stessa pull request. Le cartelle seguono i **confini di responsabilità**, non i team: così chi apre `db/` sa che lì c'è lo schema, chiunque l'abbia scritto.

**Scartato.** Due repository BAD e BID: duplicherebbero lo schema e romperebbero la richiesta di collaborazione.

## D2. Tre strati nel database: staging, core, mart (più qualità)

**Cosa.** Quattro schemi PostgreSQL:

| Schema | Contenuto | Chi scrive | Chi legge |
|---|---|---|---|
| `staging` | copia 1:1 dei file, tutte colonne `text`, più nome file e riga di origine | solo il caricamento | solo le trasformazioni |
| `core` | modello pulito: tipi corretti, chiavi, fuso orario risolto, nomi unificati tra edizioni | trasformazioni e API di scrittura | mart, API |
| `mart` | **viste** con i KPI e le aggregazioni per le interfacce | nessuno (sono viste) | API, Power BI |
| `qualita` | righe scartate o sospette, con il codice anomalia (A01…A21) | trasformazioni | staff, demo al cliente |

**Perché.** L'analisi ha mostrato che gli stessi dati arrivano in formati diversi da un anno all'altro (tornelli: separatore, nomi colonne, fuso orario). Caricando tutto come testo in staging il caricamento **non fallisce mai** per un formato inatteso; la pulizia avviene dopo, in SQL, dove ogni regola è leggibile e testabile. Lo schema `qualita` rende visibile "le anomalie sono state trovate e gestite", che è un criterio di valutazione esplicito: in demo possiamo mostrare la tabella degli scarti con la regola applicata.

**Scartato.** Pulire i dati prima di caricarli (in Excel o in uno script): le regole diventerebbero invisibili e non ripetibili quando arrivano i dati 2026.

## D3. Il caricamento è ELT in SQL, non un programma separato

**Cosa.** I file vengono caricati con `COPY` di PostgreSQL in `staging`; le trasformazioni sono file `.sql` numerati in `etl/sql/` eseguiti in ordine da uno script. Il foglio Excel viene prima esportato in CSV (un foglio = un file) dallo stesso script.

**Perché.** I volumi sono piccoli (~200.000 righe in totale): PostgreSQL li trasforma in pochi secondi, quindi non serve uno strumento ETL dedicato. Il SQL è il linguaggio che tutti e 7 conoscono (BAD compresi): chiunque può leggere la regola che scarta le doppie letture e spiegarla, come richiede la commessa. Le stesse trasformazioni girano identiche su 2024, 2025 e 2026.

**Scartato.** ETL in Java dentro Spring Boot: più codice, più lento da scrivere, e le regole sui dati finirebbero mescolate al codice delle API. ETL in Python: un linguaggio in più fuori dallo stack richiesto. Python resta solo in `analisi/` per l'esplorazione.

## D4. I KPI si calcolano una volta sola, nelle viste `mart`

**Cosa.** Ogni indicatore concordato col cliente diventa una vista (es. `mart.presenze_giornaliere`, `mart.saturazione_padiglione`, `mart.costo_per_contatto`). L'API e Power BI leggono quelle viste e **non applicano altre formule**.

**Perché.** È il modo più semplice per garantire che "i numeri tornino tra le viste": se il cruscotto, il portale e il report della direzione leggono la stessa vista, non possono divergere. Quando il cliente cambia una definizione (succederà, la commessa lo prevede), si cambia un solo file.

**Scartato.** Misure DAX in Power BI e formule in Java che replicano la stessa logica: due implementazioni dello stesso KPI prima o poi danno due numeri diversi.

## D5. Modello `core` a stella

**Cosa.** Fatti a grana fine collegati a dimensioni condivise:

- dimensioni: `edizione`, `data`, `padiglione`, `stand`, `espositore`, `tipo_biglietto` (codice stabile + nome per edizione), `provincia`, `fascia_eta`, `varco`;
- fatti: `biglietto`, `ingresso` (passaggio ai tornelli), `visita_stand_oraria`, `contatto_stand`, `contratto` e `riga_contratto`, `pagamento`.

**Perché.** Le domande del cliente sono quasi tutte "misura X per edizione / padiglione / ora / tipo": la stella risponde con join semplici, ed è anche il modello che Power BI si aspetta, quindi il BAD lo importa senza riadattarlo. Le dimensioni condivise sono ciò che rende confrontabili 2024 e 2025 (anomalia A08: i tipi biglietto cambiano nome).

## D6. Il contratto API si scrive prima del codice (OpenAPI)

**Cosa.** `api/openapi.yaml` scritto e approvato prima dell'implementazione; si congela al SAL 1 insieme allo schema.

**Perché.** Il cruscotto, il portale e i flussi Power Automate dipendono dalle API. Con il contratto scritto, frontend e Power Platform possono lavorare in parallelo usando dati di esempio, senza aspettare il backend. Inoltre il SAL 1 chiede esplicitamente di presentare e congelare il contratto.

## D7. Come si incontrano Power Platform e PostgreSQL

È il punto più rischioso del progetto e va chiarito con il tutor **entro la prossima settimana**.

**Situazione.** Dal 2026 i contratti nascono in Power Apps (Dataverse) e le scansioni allo stand arrivano dall'app Power Apps del BAD. Entrambi devono finire nel modello condiviso, e le scansioni devono arrivare in tempo reale al cruscotto.

**Proposta.** La Power Platform scrive **attraverso le nostre API**, non direttamente nel database:

- Power Automate, alla firma di un contratto, chiama `POST /api/contratti`;
- l'app scanner chiama `POST /api/stand/{codice}/scansioni` a ogni lettura;
- Power BI legge le viste `mart` in modalità import (aggiornamento programmato).

**Perché.** Un solo punto d'ingresso applica le stesse validazioni a tutti, e il database resta in mano al BID.

**Rischio da verificare.** In Power Automate e Power Apps i connettori **HTTP** e **PostgreSQL** sono *premium*: se le licenze del corso non li includono, servono alternative (es. scrittura su Dataverse o su un file condiviso e importazione periodica dal lato nostro, che però non è tempo reale). Power BI su un database locale richiede inoltre un *gateway* per l'aggiornamento dal servizio: per la demo basta Power BI Desktop.

## D8. Sicurezza: ogni espositore vede solo il proprio stand, i minori non escono mai

**Cosa.**
- Autenticazione sulle API con due ruoli: `STAFF` e `ESPOSITORE`. Il token dell'espositore contiene il suo `id_espositore`, e le query del portale filtrano **sempre** su quel valore lato server (mai su un parametro passato dal browser).
- I contatti con fascia `14-17` e quelli senza consenso esplicito non sono mai restituiti agli espositori (A18, A19).
- Le statistiche sul pubblico sono solo aggregate e le celle con meno di 10 persone sono oscurate (A20).
- Le email dei visitatori stanno in una tabella separata con permessi ristretti (A21).
- In aggiunta, *Row Level Security* di PostgreSQL sulle tabelle degli stand come seconda barriera.

**Perché.** "Gli espositori non devono vedere i dati dei concorrenti" e "i dati dei minori devono essere tutelati" sono requisiti minimi: un filtro dimenticato in un solo endpoint basta per fallirli, quindi li applichiamo in più punti.

## D9. I dati grezzi non entrano in Git

**Cosa.** `data/raw/` è escluso dal repository; si versionano solo le tabelle di riferimento (`data/reference/`) e il codice.

**Perché.** Il brief chiede di trattare i nomi come dati personali. Un file personale finito in Git resta nella cronologia anche dopo averlo cancellato. Ognuno copia i file del kickoff nella propria cartella locale.

## D10. Ambiente identico per tutti con Docker

**Cosa.** `docker compose up` avvia PostgreSQL con la stessa versione e configurazione per tutti, e un servizio Flyway applica le migrazioni di `db/migration/` a ogni avvio.

**Perché.** Sette persone con sette installazioni diverse di PostgreSQL perdono ore su problemi di ambiente. Con Flyway lo schema è versionato come il codice: chi scarica la repo ottiene esattamente lo schema degli altri.

**Aggiornamento 23/10/2026.** Le migrazioni le applica un servizio `flyway` in Docker Compose, non Spring Boot. Così il database è utilizzabile da subito, anche da chi non avvia l'API (BAD, Power BI). Quando l'API userà Flyway punterà alla stessa cartella `db/migration/`: le migrazioni restano una sola.
