# Dizionario KPI — da concordare

Per ogni indicatore documentare: nome, scopo, formula, granularità, filtri, fonte (la vista in `db/views/`), frequenza di aggiornamento, proprietario, limiti e test di riconciliazione.

Le prime misure e le scelte aperte sono già in [docs/analisi-dati.md](../analisi-dati.md), §4 e §5. Questo file diventa il riferimento dopo l'accordo con il cliente (task F-07, da chiudere prima del SAL 1 del 30/10).

## Indice dei KPI

| KPI | Domanda a cui risponde | Vista `mart` | Task | Scheda |
|---|---|---|---|---|
| Visitatori (presenze) | Come va il 2025 rispetto al 2024? | `presenze_edizione`, `ingressi_orari` | STF-04 | [sotto](#visitatori-presenze) |
| Conversione biglietti → ingressi | Quanti biglietti venduti diventano ingressi? | `conversione_biglietti` | STF-04 | [sotto](#conversione-biglietti--ingressi) |
| Presenza stimata e picco | A che ora i padiglioni sono più pieni? | `presenza_stimata`, `picco_presenza` | STF-04 | [sotto](#presenza-stimata-e-picco-di-presenza) |
| Espositori e ricavi | Come va il 2025 rispetto al 2024? | `vendite_padiglione` | DIR-04 | [sotto](#espositori-e-ricavi) |
| Saturazione spazi | Quali padiglioni rendono di più? | `vendite_padiglione` | DIR-04 | [sotto](#saturazione-spazi) |
| Ricavo per m² | Quali padiglioni rendono di più? | `vendite_padiglione` | DIR-04 | [sotto](#ricavo-per-m²) |
| Ricavo per padiglione | Quali padiglioni rendono di più? | `vendite_padiglione` | DIR-04 | [sotto](#ricavo-per-padiglione) |
| Rinnovi, nuovi e persi | Quali espositori tornano e quali perdiamo? | `rinnovi_espositore`, `rinnovi_edizione` | DIR-04 | [sotto](#rinnovi-nuovi-e-persi) |
| Stato dei pagamenti | (solleciti, incassi, insoluti) | `pagamenti_stato`, `incassi_edizione` | DIR-04, COM-09 | [sotto](#stato-dei-pagamenti) |
| Vendite per giorni all'apertura | Come va il 2026 rispetto alle edizioni precedenti? | `vendite_giorni_apertura` | DIR-08 | [sotto](#vendite-per-giorni-allapertura) |
| Biglietti per giorno di acquisto | In quali giorni il pubblico compra i biglietti? | `biglietti_giorno_acquisto`, `biglietti_anticipo` | DIR-04 | [sotto](#biglietti-per-giorno-di-acquisto) |
| Tentativi non validi | (sicurezza ai varchi, cruscotto staff) | `tentativi_non_validi` | STF-04 | [sotto](#tentativi-non-validi) |
| Visite agli stand | (portale espositori) | `visite_stand_oraria` | POR-07 | [sotto](#visite-agli-stand) |
| Contatti raccolti | (portale espositori) | `contatti_stand` | POR-07, POR-09 | [sotto](#contatti-raccolti) |
| Costo per contatto | Quanto rende lo stand all'espositore? | `costo_per_contatto`, `costo_per_contatto_stand` | DIR-04 | [sotto](#costo-per-contatto) |
| Confronto con la media del padiglione | (portale espositori) | `confronto_padiglione_stand` | POR-07 | [sotto](#confronto-con-la-media-del-padiglione) |
| Confronto tra edizioni | Come va il 2025 rispetto al 2024? | `confronto_edizioni` | DIR-05, DIR-08 | [sotto](#confronto-tra-edizioni) |

Le formule sono proposte iniziali: approvarle con il cliente prima di implementarle. Le schede sul pubblico e quelle di DIR-04 sono implementate; dove la fonte riporta «da creare» il nome della vista è indicativo e i valori di controllo, calcolati dai file del kickoff, che i test di riconciliazione devono riprodurre.

## Regole comuni a tutte le schede

- **Una sola definizione.** Ogni KPI vive in una vista `mart`. API, cruscotto, portale e Power BI la leggono e non applicano altre formule.
- **Edizione sempre come colonna.** Nessuna vista ha colonne «2024», «2025»: il 2026 compare come una riga in più, senza modificare viste né report.
- **`NULL` e non 0 quando il dato non esiste.** Rinnovo e costo per contatto nel 2024, presenze e biglietti di un'edizione non ancora iniziata, ore senza scansioni (A15), stand senza scanner (A16). Uno zero disegnerebbe un crollo che non c'è.
- **`TOTALE` come padiglione.** Le viste per padiglione hanno anche una riga `TOTALE`, come `mart.presenza_stimata`: il totale si legge dalla vista, non si somma in Power BI.
- **Le scelte aperte col cliente sono parametri**, in `core.parametro` (non dentro la vista): quando il cliente decide si aggiorna una riga e la vista non cambia. Elenco in fondo a questo file.
- **Dati di esempio 2026.** Le vendite di esempio di COM-11 devono essere riconoscibili: proposta di un valore `esempio` in `core.contratto.origine` (nuova migrazione) e `stato_dati = 'con dati di esempio'` nel confronto tra edizioni. Da decidere prima di COM-11.
- **Dati personali e minori.** Nessuna vista `mart` restituisce email o nome del referente. Le viste per il portale applicano da sole le tutele (contatti 14-17 esclusi, consenso vuoto = no, celle sotto la soglia oscurate): se la regola sta nella vista vale per tutti i consumatori, e un endpoint non la può dimenticare.

## Modello di scheda

```
### <nome KPI>
- Scopo:
- Formula:
- Granularità e filtri:
- Fonte: db/views/R__<nn>_<nome>.sql
- Proprietario:
- Limiti e assunzioni:
- Test di riconciliazione: db/tests/t<nnn>_<nome>.sql
- Deciso con il cliente il: <data> / ancora aperto
```

## Schede: pubblico e affluenza (STF-04)

### Visitatori (presenze)
- Scopo: quante persone sono entrate in fiera; confronto 2025 contro 2024.
- Formula: righe di `core.ingresso` con `stato = 'valido'`, cioè passaggi riusciti ai varchi meno doppie letture (< 10 s), codici mai venduti e antipassback. Un Family conta una presenza per ogni persona che passa.
- Granularità e filtri: edizione (`mart.presenze_edizione`); per giorno, ora, varco e padiglione in `mart.ingressi_orari`, che sommata dà lo stesso totale.
- Fonte: `db/views/R__10_presenze_edizione.sql`, `db/views/R__11_ingressi_orari.sql`; regola in `core.registra_lettura` (V5).
- Proprietario: BID-1.
- Limiti e assunzioni: presenze, non persone uniche: un abbonato che entra tre giorni conta 3. Il padiglione è quello del varco di ingresso ("ingressi da").
- Test di riconciliazione: `db/tests/t004_viste_affluenza.sql`. A ogni caricamento il controllo bloccante (F-15, `db/views/R__40_riconciliazione.sql`) pretende 45.660 (2024) e 54.599 (2025), altrimenti annulla il caricamento.
- Deciso con il cliente il: ancora aperto (domanda 1 di `docs/analisi-dati.md`).

### Conversione biglietti → ingressi
- Scopo: domanda del brief "quanti biglietti venduti diventano ingressi?".
- Formula: biglietti con almeno un passaggio valido / biglietti venduti × 100.
- Granularità e filtri: edizione e tipo biglietto (`mart.conversione_biglietti`), totale per edizione in `mart.presenze_edizione`.
- Fonte: `db/views/R__10_presenze_edizione.sql`.
- Proprietario: BID-1.
- Limiti e assunzioni: conta i biglietti, non le persone (un Family usato da 3 persone su 4 risulta convertito). Valori: 96,4% nel 2024 e nel 2025.
- Test di riconciliazione: `db/tests/t004_viste_affluenza.sql`.
- Deciso con il cliente il: ancora aperto.

### Presenza stimata e picco di presenza
- Scopo: quante persone ci sono adesso nei padiglioni (cruscotto staff) e qual è stato il massimo (direzione).
- Formula: presenza stimata all'istante t = passaggi validi nell'intervallo (t − permanenza media, t] dello stesso giorno, calcolata ogni 15 minuti dalle 9:00 alle 19:00. Picco = massimo della giornata, con l'ora.
- Granularità e filtri: edizione, giorno, istante, padiglione di ingresso e `TOTALE` (`mart.presenza_stimata`); un valore per giorno e padiglione in `mart.picco_presenza`.
- Fonte: `db/views/R__12_presenza_stimata.sql`; parametri in `core.parametro` (`permanenza_media`, `ora_apertura`, `ora_chiusura`).
- Proprietario: BID-1 con BAD-4 (definizione STF-02).
- Limiti e assunzioni: i tornelli non registrano le uscite, quindi è una **stima**: in interfaccia si scrive "presenza stimata", mai "presenti". Permanenza media proposta: **240 minuti**, il valore che meglio riproduce la curva oraria delle scansioni agli stand 2025 (correlazione 0,94; con 120 minuti 0,68, con 360 minuti 0,73). Cambiarla è un `UPDATE` su `core.parametro`, le viste restano uguali. Picco totale 2025 con questa assunzione: 19.234 persone sabato 20/12 alle 13:30.
- Test di riconciliazione: `db/tests/t004_viste_affluenza.sql`.
- Deciso con il cliente il: ancora aperto (domanda 2 di `docs/analisi-dati.md`).

## Schede: commerciale (DIR-04)

Valori di controllo: calcolati dai file del kickoff (`ARCADE_Commerciale.xlsx`) e uguali a quelli di [docs/analisi-dati.md](../analisi-dati.md), §2 e §4. I test devono ritrovarli sul database caricato.

### Espositori e ricavi
- Scopo: quanti espositori hanno partecipato e quanto hanno pagato; base del confronto tra edizioni.
- Formula: espositori = contratti dell'edizione (1 contratto = 1 espositore = 1 stand). Ricavi = somma di `imponibile_eur`, cioè dopo lo sconto e IVA esclusa; comprende area, maggiorazioni, extra e sponsorizzazioni.
- Granularità e filtri: edizione e padiglione dello stand, più la riga `TOTALE`.
- Fonte: `db/views/R__20_commerciale_base.sql` → `mart.vendite_padiglione` (DIR-04, #89).
- Proprietario: BID-1 e BAD-4; BAD-1 per i dati dei contratti.
- Limiti e assunzioni: dal 2026 contano solo i contratti firmati arrivati con `POST /api/contratti`, non preventivi né opzioni. Un contratto annullato dopo la firma oggi non ha modo di uscire da `core` (domanda aperta in [mapping-dataverse-core.md](../data-dictionary/mapping-dataverse-core.md)): finché non si decide, i ricavi 2026 possono essere sovrastimati.
- Test di riconciliazione: `db/tests/t005_viste_commerciali.sql`. Espositori 88 (2024) e 110 (2025); ricavi 706.310,35 € e 821.730,60 € (il brief arrotonda a 706 k€ e 822 k€).
- Deciso con il cliente il: ancora aperto (il brief conferma i valori, non la definizione).

### Saturazione spazi
- Scopo: quanta parte dello spazio vendibile è stata venduta.
- Formula: m² degli stand con contratto nell'edizione / m² degli stand attivi nell'edizione. «Attivi» = `stand.attivo_dal` ≤ edizione. Per P2 si sottrae il parametro `mq_non_vendibili_p2` (palco, area tornei). In parallelo si espone la saturazione in numero di stand.
- Granularità e filtri: edizione e padiglione, più `TOTALE`.
- Fonte: `mart.vendite_padiglione` (colonne `mq_venduti`, `mq_disponibili`, `saturazione_mq_pct`, `saturazione_stand_pct`).
- Proprietario: BID-1 e BAD-4.
- Limiti e assunzioni: il denominatore cambia da un'edizione all'altra perché la planimetria cresce (115 stand attivi nel 2024, 130 dal 2025, 4.580 m² contro 4.677 m²). P2 è venduto al 22% e 29%: se una parte è occupata da palco e tornei, la saturazione di P2 e del totale è sottostimata (A04). Valore iniziale di `mq_non_vendibili_p2` = 0, cioè nessuna riduzione, finché il cliente non risponde.
- Test di riconciliazione: `t005`. Totale per m²: 66,1% (2024) e 70,8% (2025). Per stand: 76,5% e 84,6%. Per padiglione, 2024: P1 95,5%, P2 22,4%, P3 100%; 2025: P1 98,5%, P2 28,6%, P3 100%.
- Deciso con il cliente il: ancora aperto (domanda 3 di `docs/analisi-dati.md`).

### Ricavo per m²
- Scopo: la redditività dello spazio, per confrontare padiglioni ed edizioni.
- Formula: due indicatori, sempre presentati insieme. **Per m² venduto** = ricavi / m² venduti (quanto rende lo stand venduto). **Per m² disponibile** = ricavi / m² disponibili (quanto rende il padiglione, invenduto compreso).
- Granularità e filtri: edizione e padiglione, più `TOTALE`.
- Fonte: `mart.vendite_padiglione` (`ricavo_per_mq_venduto`, `ricavo_per_mq_disponibile`).
- Proprietario: BID-1 e BAD-4.
- Limiti e assunzioni: i ricavi sono il totale dell'imponibile, quindi comprendono extra e sponsorizzazioni, che sono legate a uno stand ma non ai suoi m². Alternativa possibile: solo area (righe `SPAZIO` e `MAGG` moltiplicate per 1 − sconto). Il denominatore «disponibile» usa gli stessi m² della saturazione, quindi dipende dal parametro su P2.
- Test di riconciliazione: `t005`. Per m² venduto 233,3 € (2024) e 248,0 € (2025); per m² disponibile 154,2 € e 175,7 €. Padiglioni 2025, venduto / disponibile: P1 258 / 254 €, P2 221 / 63 €, P3 227 / 227 €.
- Deciso con il cliente il: ancora aperto (scelta «ricavo totale o solo area» in `analisi-dati.md`, §4).

### Ricavo per padiglione
- Scopo: rispondere a «quali padiglioni rendono di più?».
- Formula: ricavi dei contratti con stand nel padiglione, in euro e come quota del totale dell'edizione. Il padiglione è quello dello stand.
- Granularità e filtri: edizione e padiglione.
- Fonte: `mart.vendite_padiglione` (`ricavo_eur`, `quota_ricavo_pct`).
- Proprietario: BID-1 e BAD-4.
- Limiti e assunzioni: il ricavo assoluto premia chi ha più spazio; va letto insieme al ricavo per m² e alla saturazione.
- Test di riconciliazione: `t005`. 2024: P1 536.516 € (76%), P2 97.827 € (14%), P3 71.967 € (10%). 2025: P1 604.130 € (74%), P2 117.741 € (14%), P3 99.860 € (12%).
- Deciso con il cliente il: non richiede decisioni, segue le definizioni precedenti.

### Rinnovi, nuovi e persi
- Scopo: rispondere a «quali espositori tornano e quali perdiamo?»; base di prelazione e invito al rinnovo.
- Formula: per l'edizione E, un espositore è **tornato** se ha un contratto in E e in E − 1, **nuovo** se ce l'ha in E ma non in E − 1, **perso** se ce l'aveva in E − 1 e non in E. **Tasso di rinnovo** = tornati / espositori di E − 1.
- Granularità e filtri: edizione ed espositore (`rinnovi_espositore`, con lo stato); sintesi per edizione (`rinnovi_edizione`).
- Fonte: `db/views/R__20_commerciale_base.sql` → `mart.rinnovi_espositore`, `mart.rinnovi_edizione` (DIR-04, #89).
- Proprietario: BAD-1 e BID-1.
- Limiti e assunzioni: il 2024 non ha un'edizione precedente, quindi il tasso è `NULL`. Per i contratti 2024 l'espositore viene dall'abbinamento rivisto a mano (A01, `data/reference/abbinamento_contratti_2024.csv`). Conta l'espositore, non lo stand: chi torna con uno stand diverso è «tornato». Finché un'edizione è in vendita, un «perso» non è definitivo: la vista li espone come `da confermare`.
- Test di riconciliazione: `t005`. 2025: 70 tornati, 18 persi, 40 nuovi; tasso 79,5% (70 / 88). Il flag `rinnovo` dei contratti 2025 (70) deve coincidere con il calcolo della vista.
- Deciso con il cliente il: non richiede decisioni sulla formula. Aperta la prelazione 2026 (domanda 10 di `docs/analisi-dati.md`).

### Stato dei pagamenti
- Scopo: sapere cosa è incassato, cosa è in ritardo e cosa è insoluto; alimenta incassi e solleciti.
- Formula: per ogni pagamento (acconto o saldo). **pagato** = `pagato_il` valorizzata. **da pagare** = non pagato e scadenza futura. **in ritardo** = non pagato, scadenza passata da non più di `giorni_insoluto` giorni. **insoluto** = non pagato, scadenza passata da più di `giorni_insoluto` giorni. Colonna a parte `pagato_in_ritardo` = `pagato_il` > `scadenza`.
- Granularità e filtri: contratto e tipo (`pagamenti_stato`); incassato, da incassare e insoluto per edizione.
- Fonte: `db/views/R__22_pagamenti.sql` → `mart.pagamenti_stato`, `mart.incassi_edizione` (DIR-04, #89).
- Proprietario: BID-1 e BAD-2; la stessa regola è calcolata in Dataverse per i solleciti (COM-09, COM-10).
- Limiti e assunzioni: **la regola è scritta in due posti** (viste `mart` e Dataverse): serve un test che confronti i due calcoli sugli stessi contratti di prova. Nei dati storici `importo_eur` è `NULL`: gli importi di acconto e saldo si derivano dalle condizioni di listino (acconto 30% dell'imponibile, saldo il resto), da verificare. Un pagamento storico senza data risulta insoluto, ma resta segnalato con A02 e non va letto come denaro davvero non incassato.
- Test di riconciliazione: `t005`. Pagamenti senza data: 8 acconti (1 nel 2024, 7 nel 2025) e 8 saldi (3 e 5). Un test su dati sintetici copre i quattro stati.
- Deciso con il cliente il: ancora aperto (domanda 6 di `docs/analisi-dati.md`; `giorni_insoluto = 30` è una nostra proposta).

### Vendite per giorni all'apertura
- Scopo: confrontare le vendite 2026, ancora in corso, con le edizioni precedenti allo stesso punto del calendario, invece che con il totale finale.
- Formula: per ogni edizione e per ogni valore di `giorni_all_apertura` (data di inizio edizione − `data_firma`), contratti e ricavi cumulati fino a quel giorno.
- Granularità e filtri: edizione e giorni all'apertura.
- Fonte: `db/views/R__23_vendite_giorni_apertura.sql` → `mart.vendite_giorni_apertura` (da creare).
- Proprietario: BAD-4.
- Limiti e assunzioni: è l'unico confronto corretto tra un'edizione chiusa e una in corso. Il 2026 è composto in parte da dati di esempio (COM-11): vedi le regole comuni.
- Test di riconciliazione: l'ultimo valore cumulato di ogni edizione chiusa coincide con il totale di «Espositori e ricavi».
- Deciso con il cliente il: non richiede decisioni.

## Schede: pubblico e biglietteria (completamento)

### Biglietti per giorno di acquisto
- Scopo: rispondere a «in quali giorni il pubblico compra i biglietti?».
- Formula: numero di biglietti e incasso (prezzo pagato) per giorno di acquisto, con i giorni mancanti all'apertura e il giorno della settimana.
- Granularità e filtri: edizione, data di acquisto, canale.
- Fonte: `db/views/R__21_biglietti_giorno_acquisto.sql` → `mart.biglietti_giorno_acquisto` (edizione, giorno, canale) e `mart.biglietti_anticipo` (edizione e giorni all'apertura, con le quote cumulate nei due sensi); calendario in `core.data`.
- Proprietario: BID-1.
- Limiti e assunzioni: si acquista anche durante la fiera (ultimo acquisto il 22/12/2024 e il 21/12/2025), quindi i giorni all'apertura possono essere negativi. L'ora di acquisto è quella del file, senza indicazione di fuso: da verificare con il fornitore, a differenza dei tornelli 2025 che sono in UTC (A09). Si usa sempre il prezzo pagato, mai quello ricostruito dal codice sconto (A07).
- Test di riconciliazione: biglietti 35.719 (2024) e 42.556 (2025), come `mart.presenze_edizione`. Circa metà (48,4% e 49,2%) è acquistata dal settimo giorno prima dell'apertura in poi, giornate di fiera comprese; circa tre quarti (75,3% e 75,9%) dal trentesimo. Giorno con più acquisti: 21/12/2024 (3.051, secondo giorno di fiera) e 19/12/2025 (3.907, primo giorno).
- Deciso con il cliente il: non richiede decisioni.

### Tentativi non validi
- Scopo: dare allo staff i tentativi di ingresso respinti, separati dalle presenze.
- Formula: letture di `core.ingresso` con stato `codice_sconosciuto` (A11, codici mai venduti), `antipassback` (A12, biglietto già usato da poco) e `respinto`. Le doppie letture (A10) non sono tentativi: sono un errore del lettore e restano fuori.
- Granularità e filtri: edizione, giorno, ora, varco e tipo di tentativo.
- Fonte: `db/views/R__13_tentativi_non_validi.sql` → `mart.tentativi_non_validi` (#91).
- Proprietario: BID-1.
- Limiti e assunzioni: un antipassback non dimostra una frode, indica solo un probabile passaggio del biglietto a un'altra persona. In cruscotto si scrive «tentativi non validi», senza accusare.
- Test di riconciliazione: `t004` (estesa). Codici sconosciuti 35 per edizione; antipassback 195 (2024) e 221 (2025).
- Deciso con il cliente il: non richiede decisioni.

## Schede: stand e portale espositori

I dati degli stand esistono solo per il 2025. Le viste per il portale (POR-07) vanno costruite **dopo le trasformazioni degli stand (F-12)**.

### Visite agli stand
- Scopo: quante volte è stato scansionato lo stand, per giorno e ora.
- Formula: somma di `scansioni` di `core.visita_stand_oraria`. Sono **visite**, non visitatori unici (A17). La riga delle 08:00 di P1-A02 (912 scansioni, A14) è esclusa dalla trasformazione.
- Granularità e filtri: edizione, stand, giorno e ora.
- Fonte: `db/views/R__30_stand.sql` → `mart.visite_stand_oraria` (POR-12, #93).
- Proprietario: BID-3.
- Limiti e assunzioni: le ore senza riga sono **dato mancante** (`NULL`, non 0; A15): 44 stand su 84 non hanno tutte le 30 fasce (P1-A02 ne ha 30 solo contando la riga A14 delle 08:00). 26 stand venduti su 110 non hanno alcun dato (A16): per loro il portale mostra uno stato vuoto, non zero visite.
- Test di riconciliazione: scansioni 35.301 (36.213 con la riga A14); 84 stand venduti con scanner su 110 contratti 2025.
- Deciso con il cliente il: ancora aperto (domanda 8 di `docs/analisi-dati.md`, scanner opzionale nel 2025?).

### Contatti raccolti
- Scopo: i contatti lasciati dai visitatori allo stand, e quanti si possono davvero esportare all'espositore.
- Formula: **raccolti** = righe di `core.contatto_stand`. **Esportabili** = consenso marketing sì e fascia d'età diversa da 14-17. Consenso vuoto = no (A19).
- Granularità e filtri: edizione, stand ed espositore. Il portale vede solo il proprio stand.
- Fonte: `db/views/R__30_stand.sql` → `mart.contatti_stand` e `mart.contatti_stand_profilo` (POR-12, #93). L'email sta in `core.persona_contatto` con accesso ristretto: non passa per la vista.
- Proprietario: BID-3 per la vista, BID-2 per l'export (POR-09).
- Limiti e assunzioni: i minori non si esportano mai, anche con consenso (A18). Le statistiche sul pubblico dei contatti sono aggregate e le celle con meno di `soglia_celle_minima` persone sono oscurate (A20).
- Test di riconciliazione: contatti raccolti 1.707; esportabili 1.684, cioè 1.707 meno 14 minori e 9 consensi vuoti.
- Deciso con il cliente il: ancora aperto per i minori (domanda 7 di `docs/analisi-dati.md`).

### Costo per contatto
- Scopo: quanto costa a un espositore ogni contatto raccolto con lo stand.
- Formula: imponibile del contratto dello stand / contatti dello stesso stand, solo per gli stand con scanner (A16). L'aggregato è la somma dei ricavi di quegli stand / la somma dei loro contatti. Il parametro `costo_contatto_denominatore` sceglie il denominatore: 1 = contatti raccolti, 2 = contatti esportabili, 3 = visite.
- Granularità e filtri: edizione e stand; aggregato per padiglione ed edizione.
- Fonte: `db/views/R__31_costo_per_contatto.sql` → `mart.costo_per_contatto_stand` (per contratto) e `mart.costo_per_contatto` (padiglione e `TOTALE`).
- Proprietario: BAD-4 e BID-3.
- Limiti e assunzioni: nel 2024 non esiste (`NULL`). Il numeratore è quanto paga l'espositore, non il costo sostenuto dalla fiera. Con le visite al posto dei contatti il valore scende a circa un ventesimo, quindi la scelta del denominatore va comunicata sempre accanto al numero.
- Test di riconciliazione: con il denominatore 1: 390,9 € aggregato sugli 84 stand con scanner e 363,4 € mediana per stand. Con le visite: 18,9 € (35.301 scansioni). Con tutti i 110 contratti e i contatti raccolti sarebbe 481,4 €: non è la definizione scelta.
- Deciso con il cliente il: ancora aperto (domanda 4 di `docs/analisi-dati.md`). Valore iniziale del parametro: 1.

### Confronto con la media del padiglione
- Scopo: far vedere all'espositore come va il suo stand rispetto agli altri dello stesso padiglione, senza mostrare i concorrenti.
- Formula: visite del proprio stand per giorno e ora, e media delle visite per stand degli stand del padiglione con scanner nella stessa ora, compreso il proprio.
- Granularità e filtri: edizione, padiglione, giorno e ora; lo stand è sempre quello del token.
- Fonte: `db/views/R__30_stand.sql` → `mart.confronto_padiglione_stand` (POR-12, #93). Sta nello stesso file delle visite perché ne dipende.
- Proprietario: BID-3.
- Limiti e assunzioni: la media si mostra solo se gli stand nel campione sono almeno `min_stand_confronto` (proposta nostra: 5), perché con pochi stand la media permetterebbe di risalire al singolo concorrente. Nessuna riga di un altro stand arriva al portale.
- Test di riconciliazione: POR-08 (isolamento): l'espositore A non riceve righe dello stand B in nessun caso; con meno di 5 stand nel campione la media è `NULL`.
- Deciso con il cliente il: nuova regola, da far conoscere al cliente insieme alle tutele per i minori.

## Confronto tra edizioni

### `mart.confronto_edizioni`
- Scopo: un'unica tabella per la pagina «confronto» di Power BI e per l'API di riepilogo.
- Formula: una riga per KPI, edizione e padiglione, con `valore`, `unita`, `valore_precedente` (stesso KPI nell'edizione precedente, tramite `LAG`), `variazione_assoluta`, `variazione_pct` e `stato_dati`. Formato **lungo**, non largo.
- KPI inclusi (`kpi`): `presenze`, `biglietti_venduti`, `conversione_pct`, `picco_presenza`, `espositori`, `ricavi_eur`, `saturazione_mq_pct`, `ricavo_per_mq_venduto`, `ricavo_per_mq_disponibile`, `tasso_rinnovo_pct`, `costo_per_contatto`.
- Granularità e filtri: `padiglione` vale `TOTALE` o `P1`, `P2`, `P3` dove il KPI ha senso per padiglione.
- Fonte: `db/views/R__40_confronto_edizioni.sql` (da creare), costruita **solo sulle viste base** di questo file, senza ricalcolare nulla.
- Proprietario: BID-1 e BAD-4.
- Limiti e assunzioni: `stato_dati` vale `completa` (edizione chiusa), `in corso` (vendite aperte, 2026) o `con dati di esempio`; `valore` è `NULL` dove il KPI non esiste per quell'edizione. Il report non confronta mai un'edizione in corso con il totale di una chiusa: per le vendite usa `vendite_giorni_apertura`. **Le viste che dipendono dalle viste base vanno nello stesso file o ricreate insieme**: Flyway rilancia solo il file modificato e `DROP VIEW … CASCADE` cancellerebbe il confronto senza ricrearlo.
- Test di riconciliazione: `db/tests/t006_confronto_edizioni.sql`. Ogni `valore` coincide con la vista base di origine. Un test con dati sintetici del 2026 verifica che l'edizione compaia nel confronto senza modificare alcuna vista.
- Deciso con il cliente il: non richiede decisioni.

## Parametri (`core.parametro`)

Esistono già `permanenza_media`, `ora_apertura` e `ora_chiusura` (V6). Quelli sotto richiedono una nuova migrazione (`V8__parametri_kpi.sql`) e partono con `deciso_il` vuoto: sono proposte nostre, da confermare.

| Chiave | Valore iniziale | Unità | Usato da | Domanda al cliente |
|---|---:|---|---|---|
| `mq_non_vendibili_p2` | 0 | m² | saturazione, ricavo per m² disponibile | quanti m² di P2 sono davvero vendibili (3) |
| `costo_contatto_denominatore` | 1 | codice (1 contatti, 2 esportabili, 3 visite) | costo per contatto | contatto = lead o visita (4) |
| `giorni_insoluto` | 30 | giorni | stato dei pagamenti | quando un ritardo diventa insoluto (6) |
| `soglia_celle_minima` | 10 | persone | statistiche sul pubblico nel portale | soglia per oscurare le celle (A20) |
| `min_stand_confronto` | 5 | stand | confronto con la media del padiglione | nuova regola, da comunicare |
