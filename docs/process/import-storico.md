# Import storico in Dataverse (COM-03)

Che cosa del 2024–2025 e della planimetria è stato portato da PostgreSQL in Dataverse, una volta sola, per far lavorare l'ufficio commerciale sull'edizione 2026. Le regole di precedenza sono quelle di [listino-e-planimetria.md](listino-e-planimetria.md): PostgreSQL, poi Dataverse, poi i documenti, poi l'app.

## Cosa c'è in Dataverse

| Dato | Tabella | Righe | Origine | Stato |
|---|---|---:|---|---|
| Espositori storici `ESP001`–`ESP135` | Espositore (`kteam_espositore`) | 135 | foglio "Espositori" di `ARCADE_Commerciale.xlsx`, la stessa fonte di `core.espositore` | caricati il 3/12 (verificati: 185 in tutto con i 50 di esempio) |
| Planimetria 2026 | Stand (`kteam_stand`) | 130 | foglio "Planimetria"; X, Y, larghezza e profondità sono un'assunzione del team per la mappa 3D | caricata (COM-04) |
| Listino 2026 | Voce di listino (`kteam_vocedilistino`) | 20 | foglio "Listino_2026" | caricato (COM-04) |

In Espositore ci sono anche i 50 espositori di esempio della demo (`ESP901`–`ESP950`, COM-11): sono riconoscibili dal codice e da "(esempio)" nella ragione sociale.

## Come sono stati caricati gli espositori

- Con un pulsante di un'app Power Apps di servizio (fuori dalla soluzione), che crea solo i codici che non esistono già: rilanciarlo non crea doppioni.
- I valori sono quelli del foglio, senza modifiche.
- Prima del caricamento il foglio è stato controllato: 135 codici diversi, partite IVA tutte di 11 cifre (testo, perché alcune iniziano con 0), nessun valore più lungo di 48 caratteri.
- La chiave alternativa su Codice (COM-04) rifiuta un secondo espositore con lo stesso codice.
- **La formula del pulsante non è nel repository**: contiene nomi ed email dei referenti, che sono dati personali del file del cliente (`data/raw` non si versiona).

## Cosa resta solo in PostgreSQL

| Dato | Perché non è in Dataverse |
|---|---|
| Contratti 2024–2025 (198) con le righe (950) | servono ai KPI e a Power BI, che li leggono da `core`. Il commerciale lavora solo sull'edizione 2026 |
| Listini 2024 e 2025 (ricostruiti, A03) | nessuna schermata del back-office li usa; restano in `core.listino_voce` |

## Cosa manca e dove va

| Cosa | Dove |
|---|---|
| **Prelazione** (chi ha esposto nel 2025 ha diritto allo stesso stand fino al 31/03): tabella `kteam_prelazione` calcolata dai contratti 2025 | rimandata a **COM-14**, dopo la demo del 4/12, come già scritto in [processo-vendita.md](processo-vendita.md) |
| **Rinnovo** sul preventivo 2026 (l'espositore aveva un contratto nel 2025): senza i contratti storici in Dataverse l'app non lo può calcolare, quindi oggi lo segna il commerciale | da decidere con COM-14: o la tabella della prelazione porta anche il rinnovo, o lo calcola l'API in `core` |

## Come verificarlo

In un'app Power Apps con la tabella Espositore:

```
ClearCollect(colE; Espositori);;
Notify(CountRows(colE) & " espositori: " & CountRows(Filter(colE; !StartsWith(Codice; "ESP9"))) & " storici, " & CountRows(Filter(colE; StartsWith(Codice; "ESP9"))) & " di esempio")
```

Risultato atteso: 185 espositori, 135 storici, 50 di esempio.
