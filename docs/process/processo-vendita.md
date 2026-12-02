# Processo di vendita (COM-01)

Stati di stand, preventivo, contratto, pagamento e prelazione, con chi fa cosa. Le colonne e le scelte corrispondenti sono in [dataverse-tabelle.md](../data-dictionary/dataverse-tabelle.md).

## Stati

| Oggetto | Stati e passaggi |
|---|---|
| Stand | Libero → Opzionato (preventivo inviato) → Venduto (contratto firmato). Torna Libero se il preventivo è rifiutato o scade, o se il contratto è annullato. |
| Preventivo | Bozza → Inviato → Accettato, Rifiutato o Scaduto (dopo la data "valido fino"). |
| Contratto | Bozza, creato dal preventivo accettato con le righe copiate → Firmato (con data di firma) oppure Annullato. |
| Pagamento | Due righe per contratto: acconto del 30% alla firma e saldo entro 30 giorni prima dell'apertura. Lo stato (pagato, in ritardo, insoluto) si calcola da scadenza e data di pagamento, non si salva. |
| Prelazione | In attesa → Esercitata (genera un preventivo sullo stesso stand), Rinunciata o Scaduta. Vale per chi ha esposto l'edizione prima, fino al 31/03. |

## Chi fa cosa

| Chi | Cosa |
|---|---|
| Ufficio commerciale (Power Apps) | Gestisce il listino, crea i preventivi, li converte in contratto, registra la firma e i pagamenti. |
| Flussi Power Automate | Alla firma mandano il contratto all'API (COM-08), poi i pagamenti (COM-13), e scrivono l'esito dell'invio. Inviano i solleciti. |
| API e database (BID) | Registrano il contratto e creano l'account dell'espositore. |
| Direzione | Legge i risultati in Power BI. |

## Regole

- Uno stand non si vende due volte nella stessa edizione.
- Un contratto firmato non cambia più.
- Tra i sistemi viaggiano solo i codici (`C2026-0001`, `P1-A01`), mai gli ID di Dataverse.
- Se un invio all'API fallisce, il contratto resta firmato e l'esito "errore" resta visibile per il nuovo tentativo.

## Da decidere

- Chi approva uno sconto sul preventivo.
- Dopo quanti giorni dalla scadenza un pagamento è insoluto. Proposta: 30, in attesa della risposta del cliente (decisione 6 dello stato settimanale del 27/11).
