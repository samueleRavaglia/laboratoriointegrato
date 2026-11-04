# Demo dati per il SAL di venerdì 6/11

Circa 8 minuti, punto 2 della scaletta in [piano-sal-ven-6-11.md](piano-sal-ven-6-11.md). Tutto parte da `bash scripts/demo-sal.sh`, che si ferma dopo ogni passo.

## Prima di entrare in aula

```bash
docker compose up -d
bash scripts/demo-sal.sh --no-pause    # prova completa, circa 30 secondi
```

- I file del kickoff devono essere in `data/raw/`.
- Terminale con carattere grande e sfondo chiaro; finestra larga almeno 140 colonne (le tabelle vanno a capo).
- A schermo compaiono solo aggregati e codici biglietto: **mai** aprire `staging.contatti_stand_2025` o `core.persona_contatto` (email).
- Se il Wi-Fi dell'aula non va non cambia nulla: è tutto locale.

## La traccia

| Passo | Cosa si vede | Cosa dire (in una frase) |
|---|---|---|
| 1. Un comando | Il runner carica 7 file in 10 secondi: righe per file, anomalie per codice, riconciliazione `ok` | "Ci avete dato file da sistemi diversi: con un comando finiscono in un unico modello, e i numeri tornano con i vostri: 45.660 e 54.599 presenze." |
| 2. Le anomalie | Due esempi per doppie letture, codici falsi e antipassback, con file e riga d'origine | "Nessun dato viene buttato: ogni scarto ha la regola che l'ha deciso e la riga del file da cui viene." |
| 3. Tempo reale | Un biglietto 2026 passa, ripassa, viene ceduto, poi un codice falso: `valido`, `doppia_lettura`, `antipassback`, `codice_sconosciuto` | "È la stessa regola che userà il cruscotto durante la fiera: il numero dello staff e quello della direzione non possono essere diversi." |
| 4. Le vostre domande | 2025 contro 2024; picco per giorno; ingressi per ora a confronto; ingressi per padiglione | Rispondere alle domande del brief: "come va il 2025", "a che ora sono più pieni", "quanti biglietti diventano ingressi" (96,4%). |
| 5. Da decidere | La permanenza media è un parametro: 240 minuti dà un picco di 19.234; con 180 diventa 18.116 alle 12:30 | "I tornelli non vedono le uscite. Proponiamo 240 minuti perché è il valore che meglio segue le scansioni agli stand. Va bene per voi?" |

## Le domande da chiudere con il cliente (da annotare)

1. Presenza = passaggio valido ai varchi, un Family conta per ogni persona che passa: confermato?
2. Permanenza media 240 minuti per la presenza stimata: confermata, o avete un conteggio di uscite per tararla?
3. Orari: apertura 9:00, chiusura 19:00?

Le risposte si scrivono in `core.parametro` (`deciso_il`) e nelle schede di `docs/kpi/kpi-dictionary.md`.

## Se qualcosa va storto

- **`Manca data/raw/...`**: copiare i file del kickoff.
- **Il database non risponde**: `docker compose down` e `docker compose up -d`, poi rilanciare. Il caricamento ricostruisce tutto da zero.
- **Un numero è `DIVERSO`**: non improvvisare. Dire che il controllo esiste proprio per questo e mostrare `etl/reports/` con l'ultimo esito buono.
