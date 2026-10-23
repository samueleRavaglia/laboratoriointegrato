# ETL e qualità dei dati — BID

Pipeline ripetibile: file sorgente → `staging` (testo grezzo, con file e riga di origine) → trasformazioni SQL → `core`. Le regole sono in SQL perché chiunque nel team possa leggerle e spiegarle ([docs/architettura.md](../docs/architettura.md), D3).

| Cartella | Contenuto |
|---|---|
| `extract/` | Conversione dei fogli Excel in CSV (un foglio = un file) |
| `staging/` | Caricamento dei file con `COPY` in `staging` |
| `sql/01_normalize/` | Pulizia dei formati: province, fasce, tipi biglietto, fuso orario |
| `sql/02_validate/` | Regole di qualità: doppie letture, codici falsi, antipassback, scarti |
| `sql/03_transform/` | Scrittura in `core` |
| `quality-rules/` | Descrizione di ogni regola A01–A21: cosa controlla, quanto pesa, cosa decide |
| `reports/` | Esito di ogni caricamento (non versionato) |

I file in `sql/` sono numerati e si eseguono in ordine. Le viste dei KPI **non** stanno qui: vivono in `db/views/`.

Ogni caricamento registra sorgente, timestamp, righe lette, accettate e scartate, più le anomalie con motivazione in `qualita.anomalia`. Non correggere né eliminare in silenzio record originali. Nei test usare dati sintetici. I test di riconciliazione sui numeri del brief stanno in `db/tests/`.
