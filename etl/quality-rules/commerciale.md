# Regole di qualità: commerciale (A01–A03, A22)

Dove sta ogni regola, cosa decide e quanto pesa sul file `ARCADE_Commerciale.xlsx` (2024 + 2025). I numeri sono quelli dell'ultimo caricamento (`bash scripts/carica-dati.sh`) e coincidono con `docs/analisi-dati.md`.

Azioni in `qualita.anomalia`: **corretta** (entra con il valore deciso dalla regola), **segnalata** (entra com'è, da mostrare), **scartata** (non entra in `core`).

| Codice | Regola | Azione | Righe | Dove |
|---|---|---|---:|---|
| A01 | Contratto 2024 senza id espositore: l'espositore viene da `data/reference/abbinamento_contratti_2024.csv` (79 per ragione sociale normalizzata, 9 togliendo la "s" finale). Senza abbinamento il contratto si scarta | corretta / scartata | 88 / 0 | `etl/sql/02_validate/55_contratti.sql` |
| A02 | Acconto o saldo senza data (8 + 8), saldo registrato dopo l'apertura della fiera (25, tutti in due sole date: probabile registrazione cumulativa), acconto pagato dopo il saldo (2). Nessuna data si corregge: lo stato del pagamento si calcola nelle viste | segnalata | 43 | idem |
| A03 | Listini 2024 e 2025 assenti: ricostruiti dalle righe dei contratti con i codici del 2026 (area al m² per padiglione, maggiorazione come % sull'area, extra e sponsorizzazioni a prezzo unitario). Se una voce avesse più prezzi in un'edizione verrebbe segnalata | corretta / segnalata | 2 / 0 | `etl/sql/01_normalize/50_anagrafiche.sql`, `02_validate/50_anagrafiche.sql` |
| A22 | Riga commerciale non coerente: stand con padiglione o posizione sconosciuti, contratto su stand inesistente o non ancora attivo, stand venduto due volte nella stessa edizione (vince il contratto firmato prima), importi che non tornano (righe ≠ imponibile di listino, imponibile ≠ listino × (1 − sconto)) | scartata / segnalata | 0 | `02_validate/50_anagrafiche.sql`, `02_validate/55_contratti.sql` |

A22 oggi non trova casi: sono i controlli che `docs/analisi-dati.md` elenca come superati. Restano attivi per i dati che arriveranno.

## Cosa entra in `core`

| Tabella | Righe | Note |
|---|---:|---|
| `core.espositore` | 135 | anagrafica completa, anche chi non ha mai firmato; referente ed email restano nel back-office |
| `core.stand` | 130 | planimetria 2026 con `attivo_dal` |
| `core.listino_voce` | 56 | 2024 e 2025 ricostruiti (18 voci ciascuno), 2026 dal file (20 voci) |
| `core.contratto` | 198 | 88 nel 2024, 110 nel 2025, `origine = 'storico'` |
| `core.riga_contratto` | 950 | importi prima dello sconto del contratto |
| `core.pagamento` | 396 | acconto e saldo per contratto, con scadenza e data di pagamento |

Espositori e stand si aggiornano senza cancellare, perché contatti, visite e contratti 2026 li referenziano. I contratti storici si ricaricano da zero; quelli arrivati da Power Apps (`origine = 'power_apps'`) non si toccano.

## Riconciliazione

A ogni caricamento `etl/sql/04_report/50_commerciale.sql` confronta con il brief:

- **Espositori:** 88 (2024) e 110 (2025), uno per contratto.
- **Ricavi:** 706.310,35 € e 821.730,60 €.
- **Rinnovi:** 70 tornati, 18 persi, 40 nuovi; il flag `rinnovo` del file coincide con il calcolo.
