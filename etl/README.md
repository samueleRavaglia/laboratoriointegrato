# ETL e qualità dei dati — BID

Pipeline ripetibile: file sorgente → `staging` (testo grezzo, con file e riga di origine) → trasformazioni SQL → `core`. Le regole sono in SQL perché chiunque nel team possa leggerle e spiegarle ([docs/architettura.md](../docs/architettura.md), D3).

| Cartella | Contenuto |
|---|---|
| `extract/` | Conversione dei fogli Excel in CSV (un foglio = un file), in un container Python con solo `openpyxl` |
| `staging/` | Caricamento dei file con `COPY` in `staging` |
| `sql/01_normalize/` | Pulizia dei formati: province, fasce, tipi biglietto, fuso orario |
| `sql/02_validate/` | Regole di qualità: doppie letture, codici falsi, antipassback, scarti |
| `sql/03_transform/` | Scrittura in `core` |
| `sql/04_report/` | Esito del caricamento: righe per file, anomalie, riconciliazione con i numeri del brief |
| `sql/05_controllo/` | Controllo bloccante (F-15): se un numero del brief non torna, il caricamento si annulla |
| `quality-rules/` | Descrizione di ogni regola A01–A24: cosa controlla, quanto pesa, cosa decide |
| `reports/` | Esito di ogni caricamento (non versionato) |

## Come si lancia

```bash
bash scripts/carica-dati.sh            # tutto: file del kickoff obbligatori, 2026 se presente in data/raw/
bash scripts/carica-dati.sh 2026       # solo il 2026: 2024 e 2025 restano come sono
bash scripts/carica-dati.sh 2025 2026  # piu' edizioni
```

Serve solo Docker Desktop e i file in `data/raw/`. Lo script aggiorna il database con Flyway, converte l'Excel in `data/export/` (non versionata) se è nel caricamento, poi esegue `staging/` e `sql/` **in una sola transazione**: se un passo fallisce, il database resta com'era.

**I numeri del brief devono tornare (F-15).** L'ultimo passo, `sql/05_controllo/`, confronta 36 numeri con le viste mart: presenze, biglietti, espositori, ricavi, saturazione, rinnovi, pagamenti senza data, visite e contatti agli stand. I valori attesi sono scritti una volta sola, in `db/views/R__40_riconciliazione.sql`. Se anche uno solo non torna, il caricamento si annulla e lo script scrive quali numeri sono diversi: il database resta con i dati di prima, quelli giusti. Si controllano le edizioni toccate dal caricamento, quindi `carica-dati.sh 2026` non controlla niente. Se un numero cambia per una decisione voluta, per esempio `mq_non_vendibili_p2` in `core.parametro`, si aggiorna il valore atteso in quel file scrivendo il motivo nella colonna `fonte`.

**Caricamento incrementale (F-17).** Ogni esecuzione ricarica da zero solo i file del caricamento e riscrive solo le loro anomalie. Il runner li elenca nella tabella temporanea `carica` e accende una variabile psql per ognuno (`:biglietteria_2026`…). Ogni passo che cancella da `core` lo fa con `WHERE sorgente IN (SELECT sorgente FROM carica)`, mai con l'elenco dei file scritto a mano. I dati arrivati dall'API (sorgente `api`, contratti con origine `power_apps`) non si toccano mai. L'Excel del commerciale contiene 2024 e 2025: si ricarica intero quando c'è una delle due edizioni e non si tocca quando si carica solo il 2026.

Nel 2026 arrivano da file i biglietti (`biglietteria_2026.csv`, da caricare **prima** della fiera: senza biglietti in `core` ogni lettura dall'API risulta «codice sconosciuto») ed eventualmente, dopo la fiera, i tornelli (`tornelli_2026.csv`). Le letture già ricevute dall'API si scartano con A23 ([quality-rules/pubblico.md](quality-rules/pubblico.md)). Contratti, scansioni e contatti 2026 arrivano solo dall'API. Per provare senza dati reali: copia i file sintetici di `data/samples/2026/` in `data/raw/` e lancia `bash scripts/carica-dati.sh 2026`.

## Come si aggiunge un'edizione

1. Una migrazione con le tabelle di staging dei nuovi file (come `V9__staging_2026.sql`; se il formato cambia, colonne nuove).
2. I `COPY` in `staging/10_carica_file.sql`, dentro `\if :<nome_file>`, e la riga nel conteggio di `qualita.caricamento`.
3. Il ramo `UNION ALL` nel `01_normalize` del file.
4. Il file con la sua edizione in `FILE_EDIZIONE` ed `EDIZIONI_NOTE` di `scripts/carica-dati.sh`.
5. I nomi dei tipi biglietto della nuova edizione in `data/reference/tipi_biglietto.csv`, altrimenti i biglietti si scartano con A08.

## Come si aggiunge un passo

I file in `sql/` sono numerati e si eseguono in ordine: prima tutte le cartelle `01_normalize`, poi `02_validate`, `03_transform`, `04_report`, `05_controllo`; dentro ogni cartella in ordine di nome. Usiamo `10_` per i riferimenti, `20_` biglietteria, `30_` tornelli, `50_` anagrafiche commerciali (espositori, stand, listini), `55_` contratti, righe e pagamenti, `60_` visite e contatti agli stand. Gli stand vengono dopo il commerciale perché i loro controlli e le chiavi esterne guardano stand, espositori e contratti ([quality-rules/stand.md](quality-rules/stand.md)). I passi condividono la stessa sessione, quindi una tabella `TEMP` creata in `01_normalize` è visibile anche ai passi successivi. Le viste dei KPI **non** stanno qui: vivono in `db/views/`.

Ogni caricamento registra sorgente, timestamp, righe lette, accettate e scartate, più le anomalie con motivazione in `qualita.anomalia`. Non correggere né eliminare in silenzio record originali. Nei test usare dati sintetici. I valori attesi della riconciliazione sono in `db/views/R__40_riconciliazione.sql`. Il test del controllo bloccante è `db/tests/t014_riconciliazione.sql`.
