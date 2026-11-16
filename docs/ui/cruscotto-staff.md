# Cruscotto staff · wireframe

Il cruscotto che lo staff guarda in fiera su uno schermo grande: quante persone ci sono, da dove entrano, cosa succede ai varchi. Una sola schermata, sempre accesa, aggiornata da sola. Il wireframe disegnato a misura reale è [cruscotto-staff-wireframe.html](cruscotto-staff-wireframe.html), da aprire nel browser.

Serve a STF-03 (layout su risposte di esempio), STF-06 (dati veri), STF-07 (simulatore), STF-08 (aggiornamento automatico) e F-06 (endpoint di lettura).

## Per chi e dove

- **Chi lo guarda:** staff di sala e responsabile sicurezza, in piedi, a 3–6 metri dallo schermo.
- **Dove:** un televisore 55–65" Full HD (1920×1080) in orizzontale, nella regia o all'ingresso.
- **Come:** nessuno lo tocca. Niente clic, menu o tooltip: tutto quello che serve è sempre visibile e si aggiorna da solo.

## Regole di leggibilità

| Elemento | Misura a 1080p | Perché |
|---|---|---|
| Numeri principali (presenza, ingressi) | almeno 120 px | leggibili a 6 metri |
| Numeri dei padiglioni e dei varchi | almeno 64 px | |
| Etichette e testo | almeno 28 px, mai sotto 24 px | |
| Contrasto | testo chiaro su fondo scuro, almeno 7:1 | lo schermo sta in un ambiente illuminato e un fondo scuro abbaglia meno |
| Colore | solo per lo stato (ok, attenzione, allarme), mai da solo: sempre con una parola o un'icona | daltonismo, luce riflessa |

## Le parole

Il cliente ha chiesto numeri che tornano. Le parole devono dire esattamente cosa misura ogni numero.

| Si scrive | Non si scrive | Perché |
|---|---|---|
| **Presenza stimata** | "Presenti", "In fiera adesso" | i tornelli non contano le uscite: la presenza è una stima (STF-02) |
| **Ingressi da P1** | "Persone in P1" | il padiglione è quello del varco: una volta dentro le persone si spostano |
| **Visite agli stand** | "Visitatori agli stand" | le scansioni sono passaggi, non persone uniche (A17) |
| **circa 16.400** | 16.373 | la presenza stimata si arrotonda alle centinaia: la cifra esatta suggerirebbe una precisione che non ha |

Gli ingressi invece sono contati, quindi si mostrano esatti.

## Layout

```
┌────────────────────────────────────────────────────────────────────────────────────────┐
│ ARCADE Milano 2026 · Sabato 19 dicembre · giorno 2 di 3            11:42  ● In diretta │
├──────────────────────────────────────────┬─────────────────────────────────────────────┤
│ PRESENZA STIMATA                         │ INGRESSI OGGI                               │
│ chi è entrato nelle ultime 4 ore         │ passaggi validi ai varchi dalle 9:00        │
│ circa 16.400                             │ 16.420                                      │
│ ▲ 16% sulla stessa ora del 2025          │ ▲ 16% sulla stessa ora del 2025             │
├─────────────────────────────┬────────────┴────────────────┬────────────────────────────┤
│ P1 · Console & PC  ● ok     │ P2 · Esports …     ● ok     │ P3 · Indie, Retro… ● ok    │
│ presenza stimata   ~11.200  │ presenza stimata    ~3.400  │ presenza stimata   ~1.800  │
│ ingressi oggi       11.230  │ ingressi oggi        3.390  │ ingressi oggi       1.800  │
│ ultima ora Nord      3.580  │ ultima ora Ovest     1.950  │ ultima ora Est      1.020  │
│            Sud       2.750  │                             │                            │
├─────────────────────────────┴─────────────────────────────┼────────────────────────────┤
│ INGRESSI PER ORA · oggi e sabato 2025                     │ SICUREZZA                  │
│   ▇▇                                                      │ respinti dopo un ingresso  │
│   ▇▇ ▇▇▇▇                                                 │ (ultimi 15 min)         3  │
│   ▇▇ ▇▇▇▇ ▇▇▇▒                                            │ STAND PIÙ VISITATI         │
│   9    10    11    12    13    14    15    16    17       │ P1-A02                412  │
│ ■ oggi   □ sabato 2025   ▒ ora in corso, incompleta       │ P1-C01                388  │
│                                                           │ P2-B03                301  │
└───────────────────────────────────────────────────────────┴────────────────────────────┘
```

I numeri del wireframe sono **di esempio**, simili al sabato 2025, e tornano tra loro: i padiglioni sommano il totale, i varchi sommano i padiglioni. Alle 11:42 la presenza stimata coincide con gli ingressi del giorno, perché con una permanenza di 4 ore nessuno entrato dalle 9:00 risulta ancora uscito. Non vengono dal database.

### Le zone, dall'alto

1. **Intestazione.** Edizione, giorno e giorno di fiera, ora corrente, stato del collegamento. È la prima cosa da guardare se i numeri sembrano strani.
2. **I due numeri principali.** Presenza stimata e ingressi del giorno, ciascuno con il confronto con la stessa ora dello stesso giorno di fiera dell'anno prima (STF-06). La freccia e la percentuale sono in testo, il colore aiuta ma non è necessario.
3. **I tre padiglioni.** Stessa scheda per tutti, stessa scala: presenza stimata, ingressi da quel padiglione oggi, ingressi dell'ultima ora per ciascun varco (P1 ne ha due, P2 e P3 uno). Nel titolo lo stato dei varchi: "● varchi ok", oppure "● P1-Nord fermo" in rosso se un varco non registra passaggi da 5 minuti in orario di apertura.
4. **Ingressi per ora.** Barre di oggi e dello stesso giorno 2025 affiancate, dalle 9 alle 17 (gli ingressi chiudono alle 17:30). L'ora in corso è tratteggiata perché incompleta.
5. **Sicurezza e stand.** I respinti dopo un ingresso già riuscito negli ultimi 15 minuti (antipassback, A12), il numero che interessa alla sicurezza. Sotto, i tre stand con più visite nell'ultima ora (STF-08), per mandare personale dove c'è ressa.

**Perché i varchi stanno nelle schede dei padiglioni.** Con le misure minime di leggibilità (numeri da 120 px, testo da 28 px) sei zone separate non stanno in 1080 pixel: lo abbiamo verificato nel wireframe. Ogni varco appartiene a un padiglione, quindi la sua riga va nella scheda del padiglione e lo schermo ha una zona in meno da guardare.

## Stati

| Stato | Quando | Cosa si vede |
|---|---|---|
| In diretta | ultimo dato ricevuto da meno di 60 secondi | pallino verde e "In diretta" |
| Dati in ritardo | nessun dato da 1–5 minuti in orario di apertura | pallino giallo e "Ultimo dato 3 min fa"; i numeri restano |
| Collegamento perso | nessun dato da più di 5 minuti, o API irraggiungibile | fascia rossa in alto "Collegamento perso alle 11:37: i numeri sono fermi a quell'ora" |
| Prima dell'apertura | prima delle 9:00 | zeri, "Apertura alle 9:00" al posto del confronto |
| Dopo la chiusura | dopo le 19:00 | numeri finali del giorno e picco con l'ora |
| Simulazione | il simulatore (STF-07) sta riproducendo una giornata 2025 | fascia fissa "SIMULAZIONE · dati del sabato 2025 accelerati": nessuno deve scambiarla per la fiera vera |

## Da dove vengono i numeri

Nessun numero si calcola nel browser né in Java: tutto viene dalle viste `mart` (decisione D4). Gli endpoint sono una **proposta da allineare con F-06**.

| Zona | Vista | Endpoint proposto | Disponibile |
|---|---|---|---|
| Presenza stimata, totale e per padiglione | `mart.presenza_stimata` (ultimo istante ≤ adesso) | `GET /api/cruscotto/riepilogo` | sì (STF-04) |
| Confronto con il 2025 | `mart.presenza_stimata`, stessa `ora_locale` e `giorno_fiera` | idem | sì |
| Ingressi oggi e per padiglione | `mart.ingressi_orari` | idem | sì, ma a ore: vedi sotto |
| Ingressi per ora | `mart.ingressi_orari` | `GET /api/cruscotto/ingressi-orari` | sì |
| Varchi nelle schede, ultima ora | `mart.ingressi_orari` per varco | `GET /api/cruscotto/riepilogo` | sì, ma a ore: vedi sotto |
| Tentativi non validi (respinti dopo un ingresso, codici sconosciuti) | `mart.tentativi_non_validi` | idem | sì (STF-04) |
| Varco fermo, ultima ora, stessa ora del 2025 al quarto d'ora | `mart.ingressi_quarto_ora` (fasce a 0 comprese, `ingressi_cumulati`) | idem | sì (STF-04) |
| Stand più visitati | da aggiungere: vista sulle visite dell'ultima ora | `GET /api/cruscotto/stand` | no (POR-03, #77) |
| Aggiornamento senza ricaricare | eventi dall'API | `GET /api/cruscotto/stream` (SSE) | no (STF-08) |

**"Alla stessa ora" e "ultima ora".** `mart.ingressi_orari` conta per ora intera: alle 11:42 il confronto con il 2025 dovrebbe fermarsi alle 11:42 dell'anno prima, e l'ultima ora va dalle 10:42 alle 11:42, non dalle 11:00. Per questo c'è `mart.ingressi_quarto_ora`: ingressi ogni 15 minuti per varco, con il cumulato del giorno. Alle 11:42 il confronto usa l'ultimo quarto d'ora chiuso (11:30) con lo stesso `giorno_fiera` dell'anno prima; l'ultima ora è la somma degli ultimi quattro quarti d'ora. Un varco con quarti d'ora a 0 in orario di apertura è un varco fermo: le fasce vuote ci sono, a 0.

## Domande per il cliente

1. **Capienza dei padiglioni.** Esiste un limite di sicurezza per padiglione? Se sì, la scheda di ogni padiglione mostra la presenza stimata rispetto al limite, con un allarme vicino alla soglia.
2. **Dove va lo schermo.** In regia basta lo schermo grande; se lo staff lo vuole anche sul telefono, serve una versione verticale (fuori da questo wireframe).
