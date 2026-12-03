# Listino e planimetria (COM-04)

Come l'ufficio commerciale gestisce il listino 2026 e lo stato degli stand. Spiega anche cosa può leggere e scrivere la mappa 3D (componente PCF `Kinetik.MappaArcade`).

## Chi comanda

Quando due parti non sono d'accordo, vale quella più in alto e si corregge quella più in basso:

1. **PostgreSQL** (`db/migrations`): il modello condiviso con il BID.
2. **Dataverse**: le tabelle della soluzione esportata (`powerplatform/solutions/LaboratorioIntegrato/Entities`), descritte in [dataverse-tabelle.md](../data-dictionary/dataverse-tabelle.md).
3. **I contratti scritti**: il contratto dell'API (`api/openapi.yaml`), [processo-vendita.md](processo-vendita.md) e questo documento.
4. **L'app e il componente della mappa**: si adattano a tutto quello che sta sopra.

Le regole qui sotto vengono da PostgreSQL, dove già esistono:

- `core.contratto` ha `UNIQUE (edizione, codice_stand)`, quindi uno stand non si vende due volte nella stessa edizione.
- `sconto_pct` deve stare tra 0 e 1.
- `core.stand.posizione` vale solo `linea`, `angolo`, `penisola` o `isola`.
- Il padiglione è un codice `P1`, `P2` o `P3`.

## Le tabelle

| Tabella (nome logico) | Cosa contiene | Righe |
|---|---|---|
| `kteam_Vocedilistino` · Voce di listino | una riga per voce ed edizione | 20 voci 2026 |
| `kteam_Stand` · Stand | planimetria e stato di vendita dell'edizione in corso | 130 stand (45 P1, 40 P2, 45 P3) |

## Listino 2026

### Le voci

Sono quelle del foglio `Listino_2026` del cliente, senza modifiche.

| Gruppo | Codici | Unità | Prezzo |
|---|---|---|---|
| Area | `SPAZIO-P1`, `SPAZIO-P2`, `SPAZIO-P3` | m² | 190, 170, 125 € al m² |
| Maggiorazioni | `MAGG-ANGOLO`, `MAGG-PENISOLA`, `MAGG-ISOLA` | % su area | 0,10, 0,15, 0,25 |
| Sponsorizzazioni | `SP-STAGE`, `SP-TORNEO`, `SP-COSPLAY`, `SP-BADGE`, `SP-SOCIAL`, `SP-INDIE` | pacchetto | prezzo e disponibilità della voce |
| Extra | `EX-EL3`, `EX-EL6`, `EX-FIBRA`, `EX-PASS`, `EX-PARK` | cad. | 250, 420, 600, 20, 60 € |
| Extra al m² | `EX-ARR` | m² | 25 € |
| Condizioni | `COND-ACCONTO`, `COND-PRELAZ` | %, nessuna | non sono righe di prezzo: acconto 30%, prelazione fino al 31/03 |

### Come si calcola un preventivo

- **Area** = m² dello stand × prezzo `SPAZIO-` del suo padiglione.
- **Maggiorazione** = area × percentuale della posizione: Linea nessuna, Angolo 10%, Penisola 15%, Isola 25%. Si applica **solo all'area**, mai a extra e sponsorizzazioni.
- **Imponibile listino** = somma delle righe.
- **Sconto** in `kteam_sconto`, da 0 a 1 (0,05 = 5%), come in PostgreSQL. Gli sconti storici sono 0%, 5%, 10%, 15% e 20%.
- **Chi approva lo sconto:** lo decide e lo approva il commerciale quando prepara il preventivo. La firma del cliente sul preventivo lo rende definitivo. Dopo la firma lo sconto non cambia più, perché un contratto firmato non cambia (processo di vendita).
- **Imponibile** = imponibile listino × (1 − sconto).
- Le **sponsorizzazioni** non si vendono oltre la disponibilità della voce, contando i preventivi Inviati e Firmati della stessa edizione.

### Chi lo modifica e cosa non si fa

- Lo modifica solo l'**ufficio commerciale**, e solo per l'edizione 2026. Le voci 2024 e 2025 arrivano dall'import storico (COM-03) e restano in sola lettura.
- **Il codice di una voce non si cambia e la voce non si cancella**: le righe dei contratti la collegano, e il flusso COM-08 manda all'API il codice (`codice_voce`).
- **Cambiare un prezzo non cambia i preventivi esistenti.** Ogni riga di contratto salva il proprio prezzo unitario e il proprio importo. Il nuovo prezzo vale solo per le righe create dopo.
- Il listino 2026 **resta in Dataverse** e non va in PostgreSQL, perché nessun KPI lo usa (vedi [mapping-dataverse-core.md](../data-dictionary/mapping-dataverse-core.md)).

## Stato degli stand

### La regola

È quella del processo di vendita. Lo stato dello stand **segue il preventivo** e non si cambia a mano.

| Evento sul preventivo dello stand | Stato dello stand |
|---|---|
| nessun preventivo, oppure solo preventivi in stato Preventivo o Annullato | **Libero** |
| un preventivo passa a **Inviato** | **Opzionato** |
| il preventivo passa a **Firmato** | **Venduto** |
| il preventivo inviato passa ad **Annullato** | torna **Libero** |

- **Uno stand non si vende due volte nella stessa edizione.** Si può fare un preventivo solo su uno stand Libero.
- Lo stato vale **solo per l'edizione in corso**. In PostgreSQL non esiste: lì "venduto" significa che esiste un contratto per quella edizione e quello stand.
- **Chi lo scrive:** l'app, nello stesso momento in cui cambia lo stato del preventivo. Il componente della mappa lo legge e non lo scrive mai.

### Scelte (valori in Dataverse)

| Colonna | Valori | Etichette |
|---|---|---|
| Stato (`kteam_stato`) | 249200000, 249200001, 249200002 | Libero, Opzionato, Venduto |
| Padiglione (`kteam_padiglione`) | 249200000, 249200001, 249200002 | P1 Console & PC, P2 Esports & Community, P3 Indie, Retro & Cosplay |
| Posizione (`kteam_posizione`) | 249200000…249200003 | Linea, Angolo, Penisola, Isola |
| Allestimento (`kteam_allestimento`, scelta globale) | 249200000…249200005 | Arcade, Console, Carte collezionabili, Esports, VR, Merch |

Nelle formule le scelte si confrontano con il testo dell'etichetta (`Text(Value) = "Opzionato"`), mai con il numero.

## La mappa 3D: cosa legge e cosa scrive

### Cosa legge

| Il componente si aspetta | Colonna Dataverse | Conversione nell'app |
|---|---|---|
| `codice` (testo) | `kteam_codice` | nessuna |
| `padiglione` (numero 1, 2, 3) | `kteam_padiglione` (scelta) | dall'etichetta: "P1…" → 1, "P2…" → 2, "P3…" → 3 |
| `x`, `y`, `larghezza`, `profondita` (metri) | `kteam_x`, `kteam_y`, `kteam_larghezza`, `kteam_profondita` | nessuna |
| `stato` (testo) | `kteam_stato` (scelta) | etichetta: Libero, Opzionato, Venduto |
| `espositore` (testo, facoltativo) | **non è in Stand** | ragione sociale dal preventivo Inviato o Firmato dello stand, nell'edizione in corso; vuoto se lo stand è Libero |
| `allestimento` (testo) | `kteam_allestimento` (scelta) | etichetta |

- I **m²** (`kteam_m`) sono il dato del cliente. Larghezza × profondità deve dare gli stessi m².
- **Le coordinate non sono un dato del cliente.** Sono una disposizione costruita dal team, e in demo va detto.
- **Il tipo di stand.** Il componente lo ricalcola dai lati aperti, con nomi diversi da Dataverse. Fa fede `kteam_posizione`, e i due nomi corrispondono così:

| Componente | Dataverse (`kteam_posizione`) | Lati aperti |
|---|---|---|
| Centro | Linea | 1 |
| Angolo | Angolo | 2 |
| Semi isola | Penisola | 3 |
| Isola | Isola | 4 |

Nell'app e nei documenti si usano i nomi di Dataverse.

### Cosa scrive

- **Solo l'allestimento** (`kteam_allestimento`), e solo se `PuoModificare` è vero, cioè per lo staff commerciale.
- **Scegliere l'allestimento non cambia lo stato dello stand.** L'uscita `NuovoStato` del componente non si usa per scrivere in Dataverse.

## Punti aperti

| # | Cosa | Con chi |
|---|---|---|
| 1 | **Il componente va allineato a questo documento**: padiglione da scelta, stato in sola lettura, nomi delle posizioni. Si rifà partendo da qui, poi si aggiornano `FORMULE_POWERAPPS.txt` e la soluzione esportata (`scripts/pp-export.ps1`) | Riccardo |
| 2 | ~~Stand dei 50 preventivi di esempio (COM-11) ancora Libero~~ **Risolto il 3/12**: aggiornati a Opzionato con un pulsante una tantum (50 Opzionati, 0 Venduti) | — |
| 3 | **Prelazione** (`COND-PRELAZ`, fino al 31/03): rimandata a COM-14 | dopo la demo |
| 4 | ~~Chiavi alternative mancanti~~ **Risolto il 3/12**: create `kteam_codicestand` su Stand e `kteam_codicevoceedizione` su Voce di listino, dopo aver verificato che non ci fossero doppioni (130 e 20 righe) | — |
