# Vendite 2026 di esempio (COM-11, #35)

50 contratti **inventati**, per avere vendite e saturazione 2026 in demo. Non sono dati del cliente.

## Come si riconoscono
- Espositori `ESP901` … `ESP950`, con "(esempio)" nella ragione sociale
- Contratti `C2026-9002` … `C2026-9051` (numerazione automatica di Dataverse, partita da 9001; il 9001 è stato usato da una prova e cancellato)

In PostgreSQL `core.contratto.origine` resta `power_apps`: il valore `esempio` proposto nel dizionario KPI non è stato introdotto.

## Come sono generati
`python genera_vendite_2026.py listino_2026.xlsx stand_arcade_2026.xlsx out` (richiede `openpyxl`; seme fisso, stesso risultato a ogni esecuzione).

- 50 stand diversi, scelti a caso tra i 130
- Area = m² × prezzo del padiglione; maggiorazione solo sull'area (angolo 10%, penisola 15%, isola 25%)
- Extra a caso (allaccio sempre; fibra, arredo, pass e parcheggio a volte); 9 sponsorizzazioni, entro le disponibilità del listino
- Sconti con le proporzioni del 2025: 0% 25, 5% 16, 10% 5, 15% 3, 20% 1
- Imponibile = listino × (1 − sconto); invio e firma tra fine gennaio e il 29/11/2026
- Stato `Inviato`, esito `Da inviare`, rinnovo `No`

Totale: 50 contratti, 199 righe, imponibile 424.451,60 €.

## Come sono stati caricati
L'importazione da Excel in Preventivo scartava le righe senza errori, quindi il caricamento è stato fatto con un pulsante in un'app canvas di servizio (`carica-vendite-2026-onselect.txt`, formula `OnSelect`):
- cerca espositore e stand per codice e crea preventivo e righe con `Patch`;
- al primo clic carica 2 contratti di prova, al secondo gli altri;
- salta gli espositori che hanno già un preventivo, quindi non crea doppioni.

Espositori importati da Excel (`*_1_espositori.xlsx`).

## Limiti
- Il rinnovo 2026 non è significativo (espositori tutti nuovi).
- Niente pagamenti; lo stato degli stand resta `Libero`.
- I contratti arrivano in PostgreSQL solo portandoli a `Firmato` con il flusso COM-08 acceso.
