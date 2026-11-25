# Regole di qualità: visite e contatti agli stand (A14–A21, A24)

Dove sta ogni regola, cosa decide e quanto pesa sui file degli scanner 2025 (`visite_stand_2025.csv`, `contatti_stand_2025.csv`). I numeri sono quelli dell'ultimo caricamento (`bash scripts/carica-dati.sh`) e coincidono con `docs/analisi-dati.md`.

Azioni in `qualita.anomalia`: **corretta** (entra con il valore deciso dalla regola), **segnalata** (entra com'è, da mostrare), **scartata** (non entra in `core`). Nelle anomalie dei contatti la chiave è l'id del contatto o della persona, **mai l'email**.

| Codice | Regola | Azione | Righe | Dove |
|---|---|---|---:|---|
| A14 | Scansioni fuori dall'orario di apertura (`core.parametro`, 9–19): la riga delle 08:00 da 912 scansioni dello stand P1-A02, quasi certamente un test in allestimento | scartata | 1 | `etl/sql/02_validate/60_stand.sql` |
| A15 | Fasce orarie mancanti rispetto alle 30 attese (3 giorni × 10 ore): un'ora assente è dato mancante, non zero | segnalata, una riga per stand | 44 | idem |
| A16 | Stand venduti senza nessun dato dello scanner: nel portale quell'espositore non avrà visite | segnalata, una riga per stand | 26 | idem |
| A17 | Le visite sono scansioni contate per ora, non persone uniche | regola di presentazione, nessuna riga | — | viste `mart`, portale |
| A18 | Contatto di un minore con consenso marketing: resta nelle statistiche, non si esporta mai all'espositore | segnalata | 14 | idem |
| A19 | Consenso marketing vuoto → no; un valore diverso da SI e NO → no, segnalato | corretta / segnalata | 9 / 0 | idem |
| A21 | Email mancante o non valida → contatto scartato. Persona con contatti a più stand → segnalata: ogni espositore vede solo il proprio | scartata / segnalata | 0 / 19 | `02_validate/60_stand.sql`, `03_transform/60_stand.sql` |
| A24 | Riga degli scanner incoerente con il commerciale: stand senza contratto nell'edizione, contatto con stand ed espositore senza un contratto comune, stessa ora o stesso id contatto ripetuti | scartata | 0 | `02_validate/60_stand.sql` |

Provincia e fascia d'età dei contatti seguono le stesse regole della biglietteria (A05, A06): oggi nessun caso.

A24 oggi non trova righe: tutti i contatti e tutte le visite riguardano stand venduti al loro espositore. Il controllo resta per i dati 2026, che arriveranno dall'app di scansione.

## Cosa entra in `core`

| Tabella | Righe | Note |
|---|---:|---|
| `core.visita_stand_oraria` | 2.450 | 35.301 scansioni su 84 stand; ore assenti non scritte (A15) |
| `core.persona_contatto` | 1.688 | una riga per email: accesso ristretto, nessuna vista `mart` la legge |
| `core.contatto_stand` | 1.707 | con `id_persona`, mai l'email; consenso come booleano |

## Perché il passo è il numero 60

Le regole controllano stand e contratti, e le tabelle hanno chiavi esterne verso stand ed espositori: in un caricamento completo questi arrivano dal commerciale (passi `50_` e `55_`). Con il numero `60_` la scrittura avviene dopo, e i controlli in `02_validate` guardano anche il commerciale dello stesso caricamento (`n_contratto`), come in `55_contratti.sql`. Verificato anche su un database vuoto.

## Riconciliazione

A ogni caricamento `etl/sql/04_report/60_stand.sql` legge `mart.visite_stand_oraria` e `mart.contatti_stand`, le stesse viste del portale: 35.301 visite, 84 stand con scanner e 26 senza, 1.707 contatti raccolti, 1.684 esportabili, 14 di minori, 9 senza consenso.
