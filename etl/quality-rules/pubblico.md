# Regole di qualità: biglietteria e tornelli (A05–A13, A23)

Dove sta ogni regola, cosa decide e quanto pesa sui dati 2024 + 2025. I numeri sono quelli dell'ultimo caricamento (`bash scripts/carica-dati.sh`) e coincidono con `docs/analisi-dati.md`.

Azioni in `qualita.anomalia`: **corretta** (entra con il valore deciso dalla regola), **segnalata** (entra com'è, da mostrare), **scartata** (non entra in `core`, o non conta come presenza).

| Codice | Regola | Azione | Righe | Dove |
|---|---|---|---:|---|
| A05 | Provincia vuota → `ND`; grafia non presente in `data/reference/province.csv` → `ND` finché non si aggiunge la riga | corretta / segnalata | 4.683 / 0 | `etl/sql/02_validate/20_biglietteria.sql` |
| A06 | Fascia d'età vuota o sconosciuta → `ND` | corretta / segnalata | 3.101 / 0 | idem |
| A07 | Codice sconto su biglietto gratuito: traccia il canale, nei KPI conta il prezzo pagato | segnalata | 1.438 | idem |
| A08 | Nome del tipo biglietto non presente in `data/reference/tipi_biglietto.csv`: senza tipo stabile non si confronta tra edizioni | scartata | 0 | idem |
| A09 | Tornelli del fornitore B (2025, 2026) in UTC: convertiti in `Europe/Rome` (una riga per file). Varco sconosciuto: lettura scartata | corretta / scartata | 1 / 0 | `etl/sql/01_normalize/30_tornelli.sql`, `02_validate/30_tornelli.sql` |
| A10 | Stesso codice passato meno di 10 s dopo un passaggio: doppia lettura, non è una presenza | scartata | 2.071 | `core.registra_lettura` (V5) |
| A11 | Codice mai venduto: tentativo con biglietto falso o di test | scartata | 70 | idem |
| A12 | Respinto dopo un ingresso già riuscito: antipassback | scartata | 416 | idem |
| A13 | Più presenze valide in un giorno di quante persone copre il biglietto (Family) | segnalata | 0 | `etl/sql/03_transform/30_ingresso.sql` |
| A23 | Lettura del file tornelli già arrivata in tempo reale dall'API (stessa edizione, codice, varco, istante ed esito): non si registra due volte | scartata | 0 (2024, 2025) | `etl/sql/02_validate/30_tornelli.sql` |

## Perché A10–A12 sono una funzione nel database

La stessa regola serve due volte: al caricamento dei file storici e quando l'API riceve le letture in tempo reale (STF-05). Se fosse scritta due volte, prima o poi il cruscotto e il report conterebbero presenze diverse. `core.registra_lettura()` guarda le letture già registrate, quindi le letture vanno passate **in ordine di tempo**: il caricamento le ordina, l'API le riceve già in ordine.

## Presenze

Una presenza è una riga di `core.ingresso` con `stato = 'valido'`. Con questa regola: **45.660** (2024) e **54.599** (2025), come il brief (45.700 e 54.600 arrotondati). Un Family conta una presenza per ogni passaggio valido, fino a 4 al giorno.

## Dati da file e dall'API nella stessa edizione (F-17, A23)

Dal 2026 le letture ai varchi arrivano prima dall'API, durante la fiera (`POST /api/varchi/letture`, sorgente `api`), e poi eventualmente dal file del fornitore. Le due fonti convivono in `core.ingresso`:

- il caricamento del file **non cancella mai** le righe con sorgente `api`;
- una riga del file uguale a una lettura già arrivata dall'API si scarta con A23. Entrano solo le letture che l'API non ha ricevuto, per esempio durante un'interruzione di rete;
- le letture del file passano da `core.registra_lettura` come le altre e vedono anche quelle dell'API. Una doppia lettura o un antipassback rispetto a una lettura dell'API vengono riconosciuti.

Prova con i file sintetici di `data/samples/2026/` e tre letture simulate dall'API: 15 righe nel file, 2 scartate con A23, 13 presenze (10 dal file e 3 dall'API), 2024 e 2025 invariati.
