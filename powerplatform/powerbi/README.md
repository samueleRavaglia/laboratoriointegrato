# Power BI · collegamento al database (DIR-03)

Power BI Desktop legge **solo le viste `mart`** del PostgreSQL in Docker, con l'utenza `powerbi` in sola lettura. Non serve un gateway: per la demo basta Desktop sulla postazione dove gira il database (`docs/architettura.md`, D4).

## Una volta per postazione

1. Database avviato e dati caricati:
   ```bash
   docker compose up -d
   bash scripts/carica-dati.sh
   ```
2. Nel tuo `.env` c'è `POWERBI_DB_PASSWORD` (se manca, copiala da `.env.example`). Poi crea l'utenza:
   ```bash
   bash scripts/crea-utenti-db.sh     # "Utenza powerbi pronta: sola lettura sulle viste mart."
   ```
   Su Windows lancialo da Git Bash, come gli altri script.

## Collegare Power BI Desktop

1. **Recupera dati → Database PostgreSQL**.
2. Server `localhost:5432`, database `arcade`, modalità **Importa** (non DirectQuery).
3. Credenziali: scheda **Database**, utente `powerbi`, password quella del tuo `.env`.
4. Se compare l'avviso che la connessione crittografata non è disponibile, accetta la connessione senza crittografia: il database è locale e il container non ha un certificato. Se invece compare un errore SSL, vai in *File → Opzioni e impostazioni → Impostazioni origine dati → Modifica autorizzazioni* e togli *Crittografa connessioni*.
5. Nel navigatore compare solo lo schema `mart`, perché l'utenza non vede altro. Seleziona le viste che servono alla pagina.

Se nel navigatore vedi tabelle di `core` o `staging`, ti sei collegato con l'utenza `arcade`: cambia credenziali da *Impostazioni origine dati*.

## Quali viste per quale pagina

| Pagina del report | Viste `mart` | Domanda del brief |
|---|---|---|
| Sintesi | `presenze_edizione`, `vendite_padiglione` (riga `TOTALE`), `rinnovi_edizione`, `incassi_edizione` | Come va il 2025 rispetto al 2024? |
| Commerciale (DIR-07) | `vendite_padiglione`, `rinnovi_espositore`, `rinnovi_edizione`, `pagamenti_stato`, `costo_per_contatto` | Quali padiglioni rendono di più? Chi torna e chi perdiamo? |
| Pubblico e affluenza (DIR-06) | `biglietti_giorno_acquisto`, `biglietti_anticipo`, `ingressi_orari`, `picco_presenza`, `conversione_biglietti` | Quando si comprano i biglietti? A che ora i padiglioni sono più pieni? Quanti biglietti diventano ingressi? |

Definizioni, formule e valori di controllo di ogni vista: [docs/kpi/kpi-dictionary.md](../../docs/kpi/kpi-dictionary.md).

## Regole del modello (DIR-05)

- **Nessuna misura DAX che ricalcola un KPI.** Saturazione, ricavo per m², tasso di rinnovo, costo per contatto arrivano già calcolati dalla vista. In Power BI si usano come colonne, con aggregazione *Non riepilogare* o *Massimo* sulla riga giusta. Se un numero non c'è, si chiede una colonna nella vista, non si scrive una formula.
- **`TOTALE` è una riga.** Le viste per padiglione hanno anche `padiglione = 'TOTALE'`: nei grafici per padiglione va esclusa con un filtro, mai sommata ai padiglioni. Le percentuali non si sommano.
- **L'edizione è una colonna.** Il 2026 compare come una riga in più dopo un aggiornamento, senza toccare il report.
- **`stato_dati`.** `in corso` indica un'edizione non chiusa (oggi il 2026): non va confrontata con il totale di un'edizione chiusa.
- **`NULL` non è zero.** Costo per contatto nel 2024, tasso di rinnovo senza edizione precedente: lasciali vuoti, non sostituirli con 0.

## Cosa entra in Git

Il report si salva come progetto **`.pbip`** in questa cartella (`dataset/` e `reports/`), mai come `.pbix`. La password non viene salvata nel progetto: ognuno la inserisce sulla propria postazione.
