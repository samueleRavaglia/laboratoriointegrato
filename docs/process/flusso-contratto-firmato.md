# Flusso "Contratto firmato → API"

Flusso Power Automate che, quando un preventivo diventa **Firmato**, manda il contratto all'API di Samuele (`POST /api/contratti`) tramite il connettore personalizzato `ARCADE API`.

Riferimento: COM-08 (#32). Dipende da COM-06 (#30, API) e COM-07 (#31, dal preventivo al contratto).

**Stato al 2 dicembre 2026:** costruito e salvato, **disattivato**, **non ancora testato**. Il test aspetta l'indirizzo del Dev Tunnel e la chiave API.

## Come è fatto

Nome: `Contratto firmato → API`, dentro la soluzione `LaboratorioIntegrato`.

### Trigger
Dataverse, "Quando una riga viene aggiunta, modificata o eliminata":
- tipo di modifica: **Aggiorna**
- tabella: **Preventivo**
- ambito: **Organizzazione**
- colonne: `kteam_stato` (aggiornare `Esito invio` non fa ripartire il flusso)

### Condizione
`triggerOutputs()?['body/kteam_stato']` è uguale a `249200002` (**Firmato**).

Valori di `Stato`: Preventivo 249200000, Inviato 249200001, Firmato 249200002, Annullato 249200003.

### Ramo "Se sì"

| # | Azione | Cosa fa |
|---|---|---|
| 1 | `Righe del contratto` (Elenca righe, tabella `Riga contratto`) | filtro `_kteam_preventivo_value eq <ID preventivo>`, espande `kteam_voce($select=kteam_codice)` per avere il codice della voce di listino |
| 2 | `Espositore` (Recupera una riga tramite ID) | legge `kteam_codice` e `kteam_ragionesociale` |
| 3 | `Stand` (Recupera una riga tramite ID) | legge `kteam_codice` |
| 4 | `Righe per API` (Seleziona) | trasforma le righe nel formato dell'API |
| 5 | `Registra un contratto firmato` (connettore ARCADE API, `createContract`) | chiama l'API |
| 6a | `Esito inviato` (Aggiorna una riga) | parte solo se il passo 5 riesce: `Esito invio` = Inviato |
| 6b | `Esito errore` (Aggiorna una riga) | parte solo se il passo 5 fallisce o va in timeout: `Esito invio` = Errore, `Errore invio` = risposta dell'API |

Valori di `Esito invio`: Da inviare 249200000, Inviato 249200001, Errore 249200002.

### Mappatura verso `createContract`

| Campo API | Origine in Dataverse |
|---|---|
| `codice` | `Preventivo.kteam_numero` (Numero Contratto, formato `C2026-0001`) |
| `edizione` | `Preventivo.kteam_edizione` |
| `espositore.codice` | `Espositore.kteam_codice` |
| `espositore.ragione_sociale` | `Espositore.kteam_ragionesociale` |
| `codice_stand` | `Stand.kteam_codice` |
| `data_firma` | `Preventivo.kteam_datafirma` (formato `yyyy-MM-dd`) |
| `imponibile_listino_eur` | `Preventivo.kteam_imponibilelistino` |
| `sconto_pct` | `Preventivo.kteam_sconto` (vedi punti aperti) |
| `imponibile_eur` | `Preventivo.kteam_imponibile` |
| `rinnovo` | `Preventivo.kteam_rinnovo` |
| `righe[].riga` | `Riga contratto.kteam_nriga` |
| `righe[].codice_voce` | `Voce di listino.kteam_codice` (via `kteam_voce`) |
| `righe[].descrizione` | `Riga contratto.kteam_descrizione` |
| `righe[].quantita` | `Riga contratto.kteam_quantita` |
| `righe[].prezzo_unitario_eur` | `Riga contratto.kteam_prezzounitario` |
| `righe[].importo_eur` | `Riga contratto.kteam_importo` |

Partita IVA, settore e città dell'espositore non vengono inviati. Tra i sistemi viaggiano solo codici, mai gli ID (GUID) di Dataverse.

## Connettore `ARCADE API`

- Creato dal file `powerplatform/connector/arcade-api.swagger.json`: 6 azioni (`getHealth`, `createContract`, `getContract`, `getExhibitor`, `upsertPayment`, `registerStandScan`).
- Autenticazione: chiave API, intestazione `X-API-Key`.
- Host: ancora il segnaposto `api.esempio.invalid`, URL di base `/api`.
- Connessione creata con una chiave provvisoria. La chiave vera (`ARCADE_API_KEY_POWER_AUTOMATE`) non va mai messa nel repo.
- Le azioni sono Premium: serve una licenza Power Automate adeguata.

## Punti aperti

1. **Sconto**: l'API accetta solo valori da 0 a 1 (0,10 = 10%). Va verificato se `kteam_sconto` è memorizzato come 0,10 o come 10. Nel secondo caso l'espressione diventa `div(triggerOutputs()?['body/kteam_sconto'],100)`.
2. **Indirizzo del tunnel e chiave API**: da ottenere da Samuele. Poi si aggiorna l'host del connettore (senza `https://`) e la connessione.
3. **Test**: prima `getHealth`, poi un preventivo di prova portato a Firmato. Verificare anche il caso di errore (codice già usato con dati diversi → 409) e la ripetizione con gli stessi dati (200, nessun duplicato).
4. **Ritentativi**: il flusso oggi non ritenta in automatico, scrive l'errore sul preventivo. Valutare i criteri di nuovo tentativo dell'azione `Registra un contratto firmato`.
5. **Attivazione**: il flusso va acceso solo dopo il test.
6. **Esportazione**: esportare la soluzione con `scripts/pp-export.ps1` e fare approvare la PR.
