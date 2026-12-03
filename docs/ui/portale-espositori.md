# Portale espositori · wireframe

L'area dove l'espositore vede **il proprio** stand: quante visite, quando, quali contatti può usare, come va rispetto al padiglione e, dopo la fiera, il riepilogo con l'invito al rinnovo. Il disegno è in [portale-espositori-wireframe.html](portale-espositori-wireframe.html), da aprire nel browser (le schermate si cambiano dalle schede in alto).

Serve a POR-04 (pagine), POR-07 (dati veri), POR-09 (esportazione), POR-10 (riepilogo) e F-06 (endpoint). Il wireframe è scritto a portale già avviato: descrive come deve essere, e dice sotto cosa manca ancora.

## Per chi e dove

- **Chi lo guarda:** il referente di un'azienda espositrice, non un tecnico.
- **Quando:** durante la fiera dal telefono, allo stand; dopo la fiera dal computer, per decidere se tornare.
- **Come:** poche cose in una sola pagina che scorre; l'unica scelta è l'edizione (e il giorno nel grafico).

## Le schermate

| Schermata | Domanda a cui risponde | Contenuto | Endpoint |
|---|---|---|---|
| **Accesso** | | codice espositore e password | `POST /auth/login` |
| **Intestazione** | Di chi sono questi numeri? | ragione sociale, stand, padiglione, m², posizione, edizione | `GET /portale/stand` |
| **Riepilogo** | Com'è andata? | visite (e confronto con l'anno prima), momento migliore, contatti raccolti, contatti usabili | `GET /portale/riepilogo`, `/visite`, `/contatti` |
| **Visite per ora** | Quando passano da me? E gli altri? | barre per ora del giorno scelto, con il segno della media per stand del padiglione | `GET /portale/visite`, `/confronto-padiglione` |
| **Contatti** | Chi ho incontrato? | fascia d'età e provincia, solo aggregate | `GET /portale/contatti` |
| **Rinnovo** | E l'anno prossimo? | prelazione sul proprio stand e a chi rivolgersi | `GET /portale/riepilogo` |

## Regole

- **L'espositore viene dal token**, mai da un campo della pagina o dall'indirizzo (D8). La pagina non ha un modo per scegliere un altro stand.
- **Nessun calcolo nel browser** (D4): totali, differenze, medie arrivano già pronti dalle viste `mart`.
- **Dato che non c'è = trattino**, mai zero (A15, A16). Uno zero direbbe «non è passato nessuno».
- **Media del padiglione solo con almeno `min_stand_confronto` stand** (5): con meno si risalirebbe ai numeri di un concorrente.
- **Contatti solo aggregati**; i gruppi sotto `soglia_celle_minima` (10) sono riuniti in «altre» o nascosti (A20). Usabili solo i contatti di adulti con consenso (A18).
- **Le parole dicono cosa misurano:** «visite» sono scansioni, non visitatori diversi.
- **Invito al rinnovo solo dopo aver esposto**: mai per un'edizione ancora da svolgere.

## Stati da prevedere

| Stato | Cosa si vede |
|---|---|
| Edizione senza scanner (2024) | un avviso che lo dice; niente grafico né contatti |
| Edizione ancora da svolgere | «visite e contatti compaiono durante la fiera»; niente rinnovo |
| Nessuno stand in quell'anno | un avviso, e si può scegliere un'altra edizione |
| Ora senza dati | trattino al posto della barra |
| Pochi stand con dati | niente segno della media, con la spiegazione |
| Sessione scaduta | si torna all'accesso con un messaggio |
| Account non espositore | «Questo account non è di un espositore» |

## Telefono

Sotto 600 px i numeri vanno in colonna, i pulsanti dei giorni vanno a capo e il grafico scorre di lato (non si rimpicciolisce fino a diventare illeggibile).

## Punti aperti

1. **Pulsante «Scarica i contatti»:** l'esportazione esiste nell'API (`GET /portale/contatti/export`, POR-09) ma la pagina non ha ancora il pulsante.
2. **Scadenza della prelazione:** la regola scritta è «fino al 31/03» ([processo di vendita](../process/processo-vendita.md)) ma la data non è nel database: la pagina rimanda al referente commerciale.
3. **«Parla del rinnovo»:** porta al modulo di contatto del sito, che è dimostrativo. Il flusso vero di rinnovo è del back-office (COM-14).
