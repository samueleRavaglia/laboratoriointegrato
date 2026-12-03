# Processo di vendita (COM-01)

Stati di stand, preventivo/contratto e pagamento, con chi fa cosa. Le colonne e le scelte corrispondenti sono in [dataverse-tabelle.md](../data-dictionary/dataverse-tabelle.md).

Preventivo e contratto sono **un'unica tabella**: un contratto è un preventivo arrivato allo stato *Firmato*.

## Stati

| Oggetto | Stati e passaggi |
|---|---|
| Preventivo/contratto | Preventivo → Inviato → Firmato. In ogni momento può diventare Annullato. |
| Stand | Libero → Opzionato (preventivo inviato) → Venduto (contratto firmato). Torna Libero se il preventivo viene annullato. |
| Pagamento | Due righe per contratto: acconto del 30% alla firma e saldo entro 30 giorni prima dell'apertura. Stato: In attesa → Completato, oppure Fallito. |

Per i KPI lo stato del pagamento (pagato, in ritardo, insoluto) si calcola in PostgreSQL da scadenza e data di pagamento, non dallo stato di Dataverse.

La prelazione (chi ha esposto l'edizione prima ha diritto allo stesso stand fino al 31/03) è rimandata dopo la demo del 4/12 (COM-14).

## Chi fa cosa

| Chi | Cosa |
|---|---|
| Ufficio commerciale (Power Apps) | Gestisce il listino, crea i preventivi, li porta a Firmato, registra i pagamenti. |
| Flussi Power Automate | Quando un contratto diventa Firmato lo mandano all'API (COM-08); mandano i pagamenti (COM-13) e scrivono l'esito dell'invio. |
| API e database (BID) | Registrano il contratto e creano l'account dell'espositore. |
| Direzione | Legge i risultati in Power BI. |

## Regole

- Uno stand non si vende due volte nella stessa edizione.
- Un contratto firmato non cambia più.
- Lo sconto lo decide e lo approva il commerciale quando prepara il preventivo; con la firma del cliente diventa definitivo.
- Tra i sistemi viaggiano solo i codici (`C2026-0001`, `P1-A01`), mai gli ID di Dataverse.
- Il codice del contratto è generato da Dataverse (`C2026-{SEQNUM:4}`) ed è la chiave di idempotenza dell'API: se il flusso ritenta, il contratto non si duplica.
- Se un invio all'API fallisce, il contratto resta Firmato e l'esito "Errore" con il messaggio resta visibile per il nuovo tentativo.

## Da decidere

- Dopo quanti giorni dalla scadenza un pagamento è insoluto. Proposta: 30, in attesa della risposta del cliente (decisione 6 dello stato settimanale del 27/11).
