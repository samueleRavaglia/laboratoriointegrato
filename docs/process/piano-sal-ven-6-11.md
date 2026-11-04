# Piano per il SAL di venerdì 6 novembre

> Stato al 4/11, verificato su GitHub: chiuse solo F-01, F-02, F-03. Nessuna PR aperta e nessun altro branch sul remoto. Tutto il resto, comprese le task del SAL 1 del 30/10, risulta ancora da mergiare.
> Questo piano è una proposta: le riassegnazioni vanno confermate dal team prima di toccare le issue.

## Obiettivo

Arrivare a venerdì con **una fetta verticale che funziona** e con i documenti congelati, non con tante cose a metà. Il cliente valuta che i numeri tornino, che le anomalie siano gestite e che il sistema giri end-to-end: la demo parte da lì.

### Cosa mostriamo (in ordine di demo)

1. **Dati caricati con un comando**: `docker compose up` poi il runner (F-10). Staging → core per tornelli e stand 2025 (F-11 parziale, F-12).
2. **Anomalie trovate e gestite**: tabella `qualita.anomalia` con i codici (A05–A21) e quante righe per codice. È il criterio più facile da dimostrare.
3. **Riconciliazione**: presenze 54.599, biglietti 42.600, espositori 110 e 821.731 € (2025) contro 45.660, 35.700, 88 e 706.310 € (2024), come nel brief.
4. **Documenti congelati**: schema `core` (F-05), `openapi.yaml` v1 (F-06), dizionario KPI con le assunzioni e le domande al cliente (F-07, STF-02), processo di vendita (COM-01).
5. **Cruscotto staff su risposte di esempio** (STF-03) contro lo scheletro API (F-09), per far vedere il «durante».
6. **Back-office**: tabelle Dataverse (COM-02), listino e planimetria (COM-04), preventivo (COM-05) se arriva a un punto mostrabile.

### Cosa NON promettiamo venerdì

F-14 completa (basta uno stub di ruoli), POR-03, COM-03, F-13 completa, tutto il Power BI. Slittano a S3 e si dichiara in apertura.

## Oggi (mercoledì 4/11) — 20 minuti di stand-up, prima di tutto

Ognuno risponde per le proprie task: **fatto e mergiato / fatto non mergiato (dove?) / in corso / non iniziato**. Se il lavoro è su un PC e non su un branch, si pusha oggi.

| Task | Chi | Stato (da compilare) |
|---|---|---|
| F-05 schema `core` | Samuele + Riccardo | |
| F-06 OpenAPI v1 | Imad + Amine | |
| F-07 definizioni KPI | Albertogreppi | |
| COM-01 processo di vendita | FCIMSTE | |
| COM-02 tabelle Dataverse | Riccardo | |
| POR-01 / STF-01 wireframe | Youssef | |
| STF-02 presenza stimata | Samuele + Albertogreppi | |
| F-10 runner | Samuele | |
| F-09 scheletro API | Imad | |

Regola: tutto quello che serve a venerdì entra in `main` con una PR entro **giovedì 5/11 ore 18**, così venerdì mattina si prova la demo.

## Chi fa cosa fino a venerdì

| Persona | Mer 4/11 | Gio 5/11 | Ven 6/11 mattina |
|---|---|---|---|
| Samuele (BID-1) | F-05 (migrazione V2: `core` a stella) → F-10 runner | F-11 tornelli (A09–A13) + riconciliazione | Prova demo dati |
| Imad (BID-2) | F-06 `openapi.yaml` se non mergiato → F-09 scheletro | F-09 pronto e in `main`; F-14 solo ruoli STAFF/ESPOSITORE stub | Prova demo API |
| Youssef (BID-3) | STF-01 wireframe → STF-03 su dati di esempio | F-12 stand (A14–A15, A18–A21) appena c'è il runner | Prova cruscotto |
| Riccardo (BAD-1) | F-05 mapping Dataverse ↔ core → COM-02 | COM-02 chiusa; COM-03 solo se resta tempo | Prova Dataverse |
| FCIMSTE (BAD-2) | COM-01 → COM-04 | COM-05 preventivo fino a un punto mostrabile | Prova Power Apps |
| Amine (BAD-3) | F-06 con Imad → POR-02 | POR-02 chiusa; **F-16 non serve** (licenze ok) | Prova flusso |
| Albertogreppi (BAD-4) | F-07 (con domande) → STF-02 | DIR-02 (preso da Riccardo) + DIR-01 mockup | Prova KPI |

### Riassegnazioni proposte (da approvare)

- **DIR-02** (abbinamento 88 contratti 2024): da Riccardo ad Albertogreppi. Riccardo è in fila su DIR-02, F-13, COM-03; Albertogreppi è scarico fino al 12/11.
- **F-16**: chiudere come non necessaria. F-02 è chiusa e il documento sulle licenze indica HTTP e custom connector utilizzabili nel nostro ambiente. Resta la conferma del tutor sulle policy DLP.
- **COM-12 e POR-06**: da Imad a Samuele (Imad regge la catena F-14 → COM-06 → COM-08, che porta alla demo del SAL 2).
- **Parte biglietteria di F-11** (A05–A08): a Youssef dopo F-12, se F-11 non chiude in tempo.

## Task da aggiungere (buchi trovati)

| Nuova task | Proposta di responsabile | Quando |
|---|---|---|
| #76 F-18 · Endpoint GET veri sulle viste `mart` (sostituiscono le risposte di esempio) | Youssef, con Imad per le convenzioni | S3, prima di STF-06 e POR-07 |
| #77 POR-12 · Viste `mart` di visite, contatti e media padiglione per il portale | Samuele | S3, insieme a STF-04 |
| #78 F-19 · API raggiungibile da Power Platform (HTTPS pubblico o tunnel; decisione Power BI/gateway) | Imad + Amine | Decisione entro il 9/11, serve per COM-08 |
| #79 F-20 · Dati personali: utenti DB in sola lettura, nessun dato personale in `mart` e Power BI, `db/permissions/` | Samuele + Albertogreppi | S3 |

## Scaletta del SAL (circa 25 minuti)

1. **Perché così** (3 min): un solo posto dove si puliscono i dati, un solo posto dove si calcolano i KPI (D2, D4 in `docs/architettura.md`).
2. **Dati e anomalie dal vivo** (8 min): runner, tabella delle anomalie, riconciliazione.
3. **Contratto e KPI** (5 min): OpenAPI, definizioni KPI, **domande al cliente** (chiusura: presenza stimata, soglia 10, costo per contatto).
4. **Il «prima» e il «durante»** (6 min): preventivo in Power Apps, cruscotto su dati di esempio.
5. **Cosa viene dopo** (3 min): SAL 2 del 13/11 con le due edizioni e un contratto 2026 venduto.

## Rischi da dire ad alta voce

- Il ritardo sulle task del SAL 1: lo comunichiamo noi, con il piano di recupero.
- Catena critica del SAL 2: F-10 → F-11 → STF-05, e F-14 → COM-06 → COM-08 → CON-01. Se uno slitta di un giorno, il 13/11 salta.
- DIR-05 (modello Power BI) è pianificata il 13/11, lo stesso giorno della demo: anticiparla a mercoledì 11.
- La licenza dei connettori e le policy DLP vanno confermate dal tutor: la domanda è nel documento F-02 e non ha ancora risposta.

## Da non dimenticare

- Nessun dato personale in screenshot, slide o commit: la demo usa solo i dati sintetici del kickoff.
- Chi presenta una parte deve saperla spiegare riga per riga (CON-06): assegnare a ognuno una parte da presentare.
