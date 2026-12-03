# «I numeri tornano» (DIR-09)

Cruscotto, portale e report Power BI devono mostrare gli stessi numeri. La regola che lo rende possibile: ogni KPI si calcola **una volta sola**, nelle viste `mart`; le pagine e il report leggono e formattano.

## Cruscotto e portale: controllo automatico

```bash
docker compose up -d
bash scripts/carica-dati.sh          # se i dati non ci sono già
bash scripts/crea-account-prova.sh   # account degli espositori
bash scripts/verifica-numeri.sh
```

Lo script legge i valori dalle viste `mart` (`scripts/verifica/valori_mart.sql`), poi chiede gli stessi numeri all'API **come fanno le pagine**, con il login dello staff e di ogni espositore (`scripts/verifica/confronta.py`), e li confronta uno a uno. Dura circa mezzo minuto ed esce con errore se un solo numero è diverso.

| Gruppo | Cosa confronta |
|---|---|
| Cruscotto: ingressi | i 6 giorni di fiera 2024 e 2025, totale e per padiglione; ora per ora |
| Cruscotto: presenza stimata | alla chiusura di ogni giorno, totale e per padiglione |
| Cruscotto: somma dei giorni | uguale alle presenze dell'edizione (il numero che mostra il report) |
| Portale: espositori | visite, contatti raccolti ed esportabili di tutti gli espositori 2025, uno per uno |
| Portale: somme | la somma degli espositori è uguale ai totali 2025, e gli stand con scanner sono gli stessi |

Esito del 3/12/2026 sui dati del kickoff: **tutti i confronti tornano**.

## Report Power BI: controllo a mano

Lo script alla fine stampa i valori delle viste da cercare nel report. Chi controlla segna la colonna a destra con il report aperto.

| Numero | 2024 | 2025 | Vista `mart` | Nel report |
|---|---:|---:|---|:---:|
| Presenze | 45.660 | 54.599 | `presenze_edizione` | ☐ |
| Biglietti venduti | 35.719 | 42.556 | `presenze_edizione` | ☐ |
| Conversione biglietti | 96,4% | 96,4% | `presenze_edizione` | ☐ |
| Tentativi non validi | 230 | 256 | `presenze_edizione` | ☐ |
| Picco di presenza stimata | 15.854 (21/12 13:30) | 19.234 (20/12 13:30) | `picco_presenza` | ☐ |
| Espositori | 88 | 110 | `vendite_padiglione` | ☐ |
| Ricavi espositori e sponsor | 706.310,35 € | 821.730,60 € | `vendite_padiglione` | ☐ |
| Spazio venduto | 66,1% | 70,8% | `vendite_padiglione` | ☐ |
| Costo per contatto | non disponibile | 390,94 € | `costo_per_contatto` | ☐ |
| Contatti agli stand | non disponibile | 1.707 | `costo_per_contatto` | ☐ |

Se un numero del report è diverso, di solito è una misura DAX che ricalcola un KPI: va tolta, e si legge la colonna della vista (regola di [report-direzione.md](../ui/report-direzione.md)).

## Cosa non copre

- **Il report Power BI** non si può controllare da script: la colonna qui sopra resta da compilare.
- **Il 2026** cambia mentre si controlla (vendite in corso, giornata simulata): si controllano le edizioni chiuse.
- Che i numeri delle viste siano **giusti** rispetto al brief lo controlla la riconciliazione del caricamento (F-15, `db/views/R__40_riconciliazione.sql`). Qui si controlla che le pagine dicano le stesse cose delle viste.
