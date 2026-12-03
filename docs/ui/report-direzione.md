# Report direzione · mockup

Il report che la direzione di ARCADE Milano guarda per capire come va la fiera: quattro pagine, pensate per essere lette in una riunione, non per essere esplorate. Il mockup disegnato è [report-direzione-mockup.html](report-direzione-mockup.html), da aprire nel browser (le quattro pagine si cambiano dalle schede in alto).

Serve a DIR-02 (struttura del report), DIR-03 (report Power BI sulle viste `mart`) e alla riunione con il cliente sulle definizioni dei KPI.

## Regole del report

- **Un solo posto per ogni formula.** Il report legge le viste `mart` descritte in [kpi-dictionary.md](../kpi/kpi-dictionary.md) e non calcola nulla. Se un numero qui non torna con il dizionario, ha ragione il dizionario.
- **Il 2026 è una riga o una colonna in più**, non un report nuovo: `mart.confronto_edizioni` ha l'edizione come colonna.
- **Il 2026 non si confronta mai con il totale finale di un'edizione chiusa.** Per le vendite si usa lo stesso numero di giorni all'apertura (`mart.vendite_giorni_apertura`).
- **Dato che non esiste = «non disponibile»**, mai zero (rinnovi e costo per contatto nel 2024).
- **Dati di esempio dichiarati.** Le vendite 2026 di COM-11 sono di esempio: nel report si vede da `stato_dati` ("in corso", "dati di esempio").
- **Le parole dicono cosa misurano.** «Presenza stimata» e non «presenti» (i tornelli non contano le uscite); «visite» e non «visitatori» agli stand.
- **Nessun dato personale**: nel report non compare nessun nome o email.

## Le quattro pagine

| Pagina | Domanda a cui risponde | Contenuto | Viste `mart` |
|---|---|---|---|
| **Sintesi** | Come va in generale? | 4 numeri grandi (presenze, espositori, ricavi, spazio venduto) con variazione sul 2024; ricavi per edizione; 4 cose da guardare (rinnovo, P2 venduto, conversione, picco) | `confronto_edizioni` |
| **Commerciale** | Quali padiglioni rendono di più? Chi torna e chi perdiamo? Come vanno le vendite 2026? | Ricavo per padiglione; saturazione e ricavo per m² (venduto e disponibile); rinnovi, nuovi e persi; vendite cumulate per giorni all'apertura | `vendite_padiglione`, `rinnovi_edizione`, `vendite_giorni_apertura` |
| **Pubblico** | Quanta gente è venuta e come si comporta? | Biglietti venduti, conversione, picco di presenza stimata, tentativi non validi; quando si comprano i biglietti; curva della presenza nel giorno di picco | `presenze_edizione`, `conversione_biglietti`, `picco_presenza`, `presenza_stimata`, `tentativi_non_validi`, `biglietti_anticipo` |
| **Confronto edizioni** | Come va il 2025 rispetto al 2024, e il 2026? | Tabella con una riga per misura e una colonna per edizione, variazione e stato del dato | `confronto_edizioni` |

Tutti i valori 2024 e 2025 sono stati ricalcolati dai file del kickoff (`ARCADE_Commerciale.xlsx`, biglietteria, tornelli, contatti e visite agli stand) con le regole del dizionario KPI e coincidono: presenze 45.660 e 54.599, biglietti 35.719 e 42.556, conversione 96,4%, picco 15.854 e 19.234 (sabato 20/12/2025 alle 13:30), tentativi non validi 230 e 256, quota acquistata negli ultimi 30 giorni 75,3% e 75,9%, ricavi 706.310,35 € e 821.730,60 €, costo per contatto 390,9 € (1.707 contatti, 84 stand con scanner). Le due curve sono disegnate con questi dati. Il 2026 è quello dei 50 contratti di esempio di COM-11 (424.451,60 €, 1.623 m² su 4.677, non ancora firmati); nel report vero tutto arriva dalle viste `mart`.

**Previsioni:** nel repository non ce ne sono (né obiettivi 2026, né stime per gli anni futuri); l'unico riferimento al 2027 è la domanda 10 di [analisi-dati.md](../analisi-dati.md) sulla prelazione. Il report quindi non mostra previsioni.

## Cosa non c'è, di proposito

- **Stato dei pagamenti e solleciti**: sono lavoro del commerciale (COM-09, COM-10), non della direzione. Gli incassi per edizione (`incassi_edizione`) si possono aggiungere alla pagina Commerciale dopo la risposta alla domanda 6 di [analisi-dati.md](../analisi-dati.md).
- **Dati degli stand** (visite, contatti, costo per contatto per stand): sono per il portale espositori. Alla direzione arriva solo il costo per contatto aggregato, nel confronto tra edizioni.

## Punti aperti

1. **Costo per contatto**: il valore mostrato (391 €) usa i contatti raccolti come denominatore; con le visite scende a circa 19 €. Va deciso con il cliente (domanda 4 di analisi-dati.md) e il report deve sempre dire quale denominatore usa.
2. **Saturazione di P2**: se una parte è palco e tornei, il 28,6% è sottostimato (domanda 3).
3. **Ricavo per m²**: totale o solo area (analisi-dati.md, §4). Il mockup mostra il totale.
4. **Persi 2026**: mostrati come «da confermare» finché le vendite sono aperte.
