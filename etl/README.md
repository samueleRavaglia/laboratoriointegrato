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
| `quality-rules/` | Descrizione di ogni regola A01–A21: cosa controlla, quanto pesa, cosa decide |
| `reports/` | Esito di ogni caricamento (non versionato) |

## Come si lancia

```bash
bash scripts/carica-dati.sh
```

Serve solo Docker Desktop e i file del kickoff in `data/raw/`. Lo script aggiorna il database con Flyway, converte l'Excel in `data/export/` (non versionata), poi esegue `staging/` e `sql/` **in una sola transazione**: se un passo fallisce, il database resta com'era. Ogni esecuzione ricarica da zero i file e riscrive le loro anomalie; i dati arrivati dall'API non si toccano.

## Come si aggiunge un passo

I file in `sql/` sono numerati e si eseguono in ordine: prima tutte le cartelle `01_normalize`, poi `02_validate`, `03_transform`, `04_report`; dentro ogni cartella in ordine di nome. Usiamo `10_` per i riferimenti, `20_` biglietteria, `30_` tornelli, `40_` stand, `50_` anagrafiche commerciali (espositori, stand, listini), `55_` contratti, righe e pagamenti. I passi condividono la stessa sessione, quindi una tabella `TEMP` creata in `01_normalize` è visibile anche ai passi successivi. Le viste dei KPI **non** stanno qui: vivono in `db/views/`.

Ogni caricamento registra sorgente, timestamp, righe lette, accettate e scartate, più le anomalie con motivazione in `qualita.anomalia`. Non correggere né eliminare in silenzio record originali. Nei test usare dati sintetici. I test di riconciliazione sui numeri del brief stanno in `db/tests/`.
