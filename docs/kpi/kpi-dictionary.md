# Dizionario KPI — da concordare

Per ogni indicatore documentare: nome, scopo, formula, granularità, filtri, fonte (la vista in `db/views/`), frequenza di aggiornamento, proprietario, limiti e test di riconciliazione.

Le prime misure e le scelte aperte sono già in [docs/analisi-dati.md](../analisi-dati.md), §4 e §5. Questo file diventa il riferimento dopo l'accordo con il cliente (task F-07, da chiudere prima del SAL 1 del 30/10).

KPI iniziali proposti:

- Visitatori (presenze): passaggi validi ai tornelli meno le doppie letture
- Ingressi registrati e conversione biglietti venduti / ingressi
- Picco di presenza per padiglione (solo con un'assunzione sulle uscite)
- Saturazione degli spazi espositivi
- Ricavo per m², con denominatore e ricavi inclusi esplicitati
- Costo per contatto valido
- Tasso di rinnovo espositori

Le formule sono proposte iniziali: approvarle con il cliente prima di implementarle.

## Modello di scheda

```
### <nome KPI>
- Scopo:
- Formula:
- Granularità e filtri:
- Fonte: db/views/R__<nn>_<nome>.sql
- Proprietario:
- Limiti e assunzioni:
- Test di riconciliazione: db/tests/t<nnn>_<nome>.sql
- Deciso con il cliente il: <data> / ancora aperto
```

## Schede: pubblico e affluenza (STF-04)

### Visitatori (presenze)
- Scopo: quante persone sono entrate in fiera; confronto 2025 contro 2024.
- Formula: righe di `core.ingresso` con `stato = 'valido'`, cioè passaggi riusciti ai varchi meno doppie letture (< 10 s), codici mai venduti e antipassback. Un Family conta una presenza per ogni persona che passa.
- Granularità e filtri: edizione (`mart.presenze_edizione`); per giorno, ora, varco e padiglione in `mart.ingressi_orari`, che sommata dà lo stesso totale.
- Fonte: `db/views/R__10_presenze_edizione.sql`, `db/views/R__11_ingressi_orari.sql`; regola in `core.registra_lettura` (V5).
- Proprietario: BID-1.
- Limiti e assunzioni: presenze, non persone uniche: un abbonato che entra tre giorni conta 3. Il padiglione è quello del varco di ingresso ("ingressi da").
- Test di riconciliazione: `db/tests/t004_viste_affluenza.sql`; a ogni caricamento `etl/sql/04_report/20_pubblico.sql` confronta con 45.660 (2024) e 54.599 (2025).
- Deciso con il cliente il: ancora aperto (domanda 1 di `docs/analisi-dati.md`).

### Conversione biglietti → ingressi
- Scopo: domanda del brief "quanti biglietti venduti diventano ingressi?".
- Formula: biglietti con almeno un passaggio valido / biglietti venduti × 100.
- Granularità e filtri: edizione e tipo biglietto (`mart.conversione_biglietti`), totale per edizione in `mart.presenze_edizione`.
- Fonte: `db/views/R__10_presenze_edizione.sql`.
- Proprietario: BID-1.
- Limiti e assunzioni: conta i biglietti, non le persone (un Family usato da 3 persone su 4 risulta convertito). Valori: 96,4% nel 2024 e nel 2025.
- Test di riconciliazione: `db/tests/t004_viste_affluenza.sql`.
- Deciso con il cliente il: ancora aperto.

### Presenza stimata e picco di presenza
- Scopo: quante persone ci sono adesso nei padiglioni (cruscotto staff) e qual è stato il massimo (direzione).
- Formula: presenza stimata all'istante t = passaggi validi nell'intervallo (t − permanenza media, t] dello stesso giorno, calcolata ogni 15 minuti dalle 9:00 alle 19:00. Picco = massimo della giornata, con l'ora.
- Granularità e filtri: edizione, giorno, istante, padiglione di ingresso e `TOTALE` (`mart.presenza_stimata`); un valore per giorno e padiglione in `mart.picco_presenza`.
- Fonte: `db/views/R__12_presenza_stimata.sql`; parametri in `core.parametro` (`permanenza_media`, `ora_apertura`, `ora_chiusura`).
- Proprietario: BID-1 con BAD-4 (definizione STF-02).
- Limiti e assunzioni: i tornelli non registrano le uscite, quindi è una **stima**: in interfaccia si scrive "presenza stimata", mai "presenti". Permanenza media proposta: **240 minuti**, il valore che meglio riproduce la curva oraria delle scansioni agli stand 2025 (correlazione 0,94; con 120 minuti 0,68, con 360 minuti 0,73). Cambiarla è un `UPDATE` su `core.parametro`, le viste restano uguali. Picco totale 2025 con questa assunzione: 19.234 persone sabato 20/12 alle 13:30.
- Test di riconciliazione: `db/tests/t004_viste_affluenza.sql`.
- Deciso con il cliente il: ancora aperto (domanda 2 di `docs/analisi-dati.md`).
