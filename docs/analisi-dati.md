# Analisi dei dati consegnati al kickoff

> Stato: bozza del 16/10/2026, da discutere con il cliente prima del SAL 1 (30/10).
> Ogni numero qui sotto si rigenera con `python analisi/profilazione.py`; le etichette **[Axx]** corrispondono alle sezioni stampate dallo script.

## 1. Cosa ci hanno dato

| File | Righe | Formato | Sistema di origine |
|---|---:|---|---|
| `ARCADE_Commerciale.xlsx` | 5 fogli | Excel | fogli dell'ufficio commerciale |
| `biglietteria_2024.csv` | 35.719 | `;`, decimali con virgola, date `gg/mm/aaaa` | fornitore biglietteria |
| `biglietteria_2025.csv` | 42.556 | come sopra, UTF-8 con accenti | fornitore biglietteria |
| `tornelli_2024.csv` | 46.824 | `;`, fine riga **CRLF**, data e ora separate, ora locale | fornitore tornelli **A** |
| `tornelli_2025.csv` | 55.992 | `,`, ISO 8601 in **UTC**, nomi colonne inglesi | fornitore tornelli **B** |
| `visite_stand_2025.csv` | 2.451 | aggregato orario per stand | scanner agli stand |
| `contatti_stand_2025.csv` | 1.707 | un contatto per riga, con email | scanner agli stand |

Fogli Excel: Espositori (135), Planimetria (130 stand), Listino_2026 (20 voci), Contratti (198: 88 nel 2024, 110 nel 2025), Righe_contratto (950).

**La conseguenza architetturale più importante:** i due anni di tornelli arrivano da fornitori diversi con formati, nomi, separatori e fusi orari diversi. Un caricamento "file per file" non regge: serve una zona di *staging* che accetta il formato grezzo e una trasformazione che riporta tutto a un unico modello. Lo stesso vale per i nomi dei tipi biglietto, cambiati tra 2024 e 2025.

## 2. I numeri del brief tornano?

Sì, tutti, e questo ci dà le definizioni operative che il cliente usa senza averle mai scritte.

| Indicatore del brief | 2024 brief | 2024 dati | 2025 brief | 2025 dati | Definizione che li riproduce |
|---|---:|---:|---:|---:|---|
| Espositori | 88 | 88 | 110 | 110 | contratti firmati nell'edizione (1 contratto = 1 espositore = 1 stand) |
| Biglietti | 35.700 | 35.719 | 42.600 | 42.556 | righe di biglietteria (un Family conta 1 biglietto) |
| **Presenze** | 45.700 | **45.660** | 54.600 | **54.599** | **passaggi validi ai tornelli meno le doppie letture (< 10 s sullo stesso codice)** |
| Ricavi espositori e sponsor | 706 k€ | 706.310 € | 822 k€ | 821.731 € | somma di `imponibile_eur` (dopo sconto, IVA esclusa) |

La definizione di *presenza* è la scoperta più utile: un Family genera circa 4 passaggi (uno per persona), un abbonamento uno per giorno, e le doppie letture del lettore vanno tolte. Va confermata col cliente ma i numeri coincidono al visitatore.

## 3. Registro anomalie

Per ognuna: cosa abbiamo trovato, quanto pesa, come proponiamo di gestirla. "Gestire" significa sempre: **non buttare il dato**, marcarlo con un flag in una tabella di scarti o di qualità, e decidere per regola esplicita cosa entra nei KPI.

### Commerciale

| # | Anomalia | Quanto | Gestione proposta |
|---|---|---:|---|
| A01 | I contratti 2024 non hanno `id_espositore` né partita IVA. La ragione sociale è scritta in modo diverso dall'anagrafica (maiuscolo, suffissi societari diversi, "Bussola Gears." invece di "Bussola Gear S.r.l.s.") | 88 contratti; 79 abbinati dopo normalizzazione, 9 solo togliendo una "s" finale | Abbinamento in due passi (normalizzato, poi senza plurale), salvato in una tabella di mapping **rivista a mano e versionata**. Tutti gli 88 trovano un espositore univoco. Dal 2026 il problema sparisce perché il contratto nasce in Power Apps già collegato all'id. |
| A02 | Pagamenti incompleti o strani | 8 acconti e 8 saldi senza data; 25 saldi pagati dopo l'apertura, tutti nella stessa data (19/01/2025 e 18/01/2026); 2 acconti pagati dopo il saldo | Le date "tutte uguali" sembrano registrazioni cumulative a fine pratica, non pagamenti reali: chiedere. Gli acconti mancanti con saldo pagato sono probabilmente pagamenti unici. Nessun dato viene corretto: lo stato pagamento si calcola (`pagato`, `in ritardo`, `insoluto`). |
| A03 | Il listino storico non esiste: c'è solo il 2026 | prezzi al m² 2024: 165/150/110; 2025: 180/160/120; 2026: 190/170/125 | Ricostruiamo i listini 2024 e 2025 dalle righe di contratto (sono coerenti al centesimo) e li carichiamo come listini storici. |
| A04 | Il padiglione P2 è venduto al 22% (2024) e 29% (2025) dei m², contro il 96-100% di P1 e P3. Restano invenduti gli stand più grandi (fino a 120 m²) | 1.328 m² invenduti nel 2025 su 1.860 | Non è un errore dei dati ma cambia la saturazione: **chiedere se parte di P2 è occupata da palco e tornei** e quindi non vendibile. In tal caso il denominatore della saturazione va ridotto. |

Controlli superati (da citare al cliente, perché "i numeri tornano" è un criterio di valutazione): somma righe = imponibile di listino su tutti i 198 contratti; imponibile = listino × (1 − sconto) ovunque; nessuno stand venduto due volte nella stessa edizione; nessuno stand venduto prima di esistere (`attivo_dal`); maggiorazioni sempre coerenti con la posizione dello stand; il flag `rinnovo` 2025 coincide con il nostro calcolo di ritorno (70 tornati, 18 persi, 40 nuovi).

### Biglietteria

| # | Anomalia | Quanto | Gestione proposta |
|---|---|---:|---|
| A05 | Provincia a testo libero: `MI`, `MILANO`, `Milano`, `Monza e Brianza`, `MONZA E BRIANZA`... | 64 varianti per 21 province reali; 2.158 + 2.525 vuote | Tabella di riferimento `data/reference/province.csv` (variante → sigla). Vuoto → `ND`. |
| A06 | Fascia d'età del titolare mancante | 1.382 + 1.719 | Categoria `ND`, esclusa dalle percentuali per età. |
| A07 | Codici sconto `SCUOLA` e `STUDENTI` non cambiano il prezzo; codici sconto applicati a biglietti gratuiti (omaggio, stampa) | 678 + 760 biglietti gratuiti con codice | Probabilmente il codice traccia il canale promozionale, non lo sconto. Chiedere. Nei KPI usiamo sempre il prezzo pagato, mai il prezzo ricostruito dal codice. |
| A08 | Tipi biglietto rinominati tra 2024 e 2025 (`Intero` → `Giornaliero intero`, `Abb. 3gg` → `Abbonamento 3 giorni`...) | 8 tipi per anno | Dimensione "tipo biglietto" con codice stabile e nome per edizione, per confrontare le edizioni. |

### Tornelli

| # | Anomalia | Quanto | Gestione proposta |
|---|---|---:|---|
| A09 | Due formati completamente diversi (vedi §1); il 2025 è in **UTC** | tutto il 2025 | Conversione a `Europe/Rome` in trasformazione. Senza, tutti gli orari 2025 risultano anticipati di un'ora e il confronto orario tra edizioni è falso. In database salviamo `timestamptz`. |
| A10 | Doppie letture: stesso codice letto due volte in meno di 10 secondi | 934 + 1.137 | Scartate dalle presenze (è la regola che riproduce il brief). |
| A11 | Codici mai venduti, sempre respinti, tutti a secondi `:00` | 35 + 35 | Tentativi con biglietti falsi o di test: tabella scarti, KPI separato "tentativi non validi". |
| A12 | Respinti (KO) su biglietti validi, sempre dopo un ingresso già riuscito (mediana ~1 minuto dopo) | 195 + 221 | Antipassback: qualcuno passa il biglietto a un altro. Non sono ingressi, ma sono un dato di sicurezza utile allo staff. |
| A13 | I Family generano un numero variabile di passaggi | 4 in circa due terzi dei casi (67-68%), ma anche 1, 2, 3, 5, 6 | Una presenza per passaggio valido (coerente col brief). **Verificato col caricamento (4/11):** i casi da 5-6 passaggi sono tutti doppie letture (A10); tolte quelle, nessun Family supera 4 presenze in un giorno. La regola A13 resta attiva nel caricamento e oggi non trova casi. |

**Limite strutturale (non un errore):** i tornelli registrano **solo ingressi, mai uscite**, e i biglietti singoli non rientrano mai nello stesso giorno. Quindi la "presenza nel padiglione in un dato momento", che lo staff vuole vedere e la direzione chiama "picco di presenza", **non è misurabile direttamente**. Servono assunzioni da concordare: ad esempio una permanenza media (che possiamo stimare dalle visite agli stand, attive fino alle 19) o una curva di uscita. Inoltre i varchi sono le porte d'ingresso dei padiglioni (P1 ne ha due), ma una volta dentro le persone si spostano: la distribuzione per padiglione va presentata come "ingressi da", non "presenti in".

Altri fatti utili: il 96,4% dei biglietti venduti diventa almeno un ingresso in entrambe le edizioni; quasi il 90% degli ingressi avviene tra le 9 e le 13 (picco tra le 10 e le 11); gli ingressi chiudono alle 17:30.

### Stand (solo 2025)

| # | Anomalia | Quanto | Gestione proposta |
|---|---|---:|---|
| A14 | Una riga alle 08:00, prima dell'apertura, con 912 scansioni (P1-A02) | 1 riga, il 2,5% di tutte le scansioni | Quasi certamente un test o un carico in allestimento: esclusa, in tabella scarti. |
| A15 | Fasce orarie mancanti (atteso 10 ore × 3 giorni = 30 righe per stand) | 44 stand su 84 (P1-A02 ha 30 righe, ma una è la riga A14 delle 08:00) | Ora assente = scanner spento o nessuna visita? Non distinguibile: la mostriamo come "dato mancante", non come zero. |
| A16 | Stand venduti senza alcun dato scanner | 26 su 110 | Questi espositori non avrebbero nulla nel portale. Chiedere se lo scanner era opzionale; nel 2026 lo scanner è l'app Power Apps del BAD, quindi va previsto per tutti. |
| A17 | Le visite sono conteggi orari aggregati, non persone | 35.301 scansioni | "Visite" ≠ "visitatori unici". Il portale deve dirlo chiaramente. |

### Dati personali e minori

| # | Fatto | Quanto | Conseguenza |
|---|---|---:|---|
| A18 | Contatti di minori (14-17) con consenso marketing `SI` | 14 | Proposta prudente: i contatti di minori **non vengono mai esportati all'espositore**, a prescindere dal consenso. Va comunque sentito il cliente. |
| A19 | Consenso marketing vuoto | 9 | Vuoto = **no**. Nessun default favorevole. |
| A20 | Biglietteria con fascia d'età e provincia di titolari minori (0-7, 8-13, 14-17) | 13.115 (2024), 15.384 (2025) | Solo statistiche aggregate, con soglia minima (es. celle sotto 10 persone oscurate). Nessun endpoint restituisce righe di biglietto. |
| A21 | Email dei visitatori nei contatti; 19 persone hanno lasciato il contatto a più stand | 1.688 email distinte | L'email è l'unico dato davvero identificativo: va in una tabella separata con accesso ristretto. Ogni espositore vede solo i contatti del proprio stand. |

I dati commerciali (referenti, email aziendali) sono dati personali anche loro: restano nel back-office e non escono nel portale.

## 4. Indicatori: prime misure e scelte da concordare

Valori calcolati con le definizioni più semplici, **da presentare al cliente come proposta**, non come verità.

| KPI | 2024 | 2025 | Scelta da far confermare |
|---|---:|---:|---|
| Visitatori (presenze) | 45.660 | 54.599 | definizione del §2 |
| Saturazione spazi (m² venduti / m² disponibili) | 66,1% | 70,8% | denominatore di P2 (A04); in alternativa a numero di stand: 76,5% / 84,6% |
| Ricavo per m² venduto | 233 € | 248 € | ricavo totale o solo area? Le sponsorizzazioni sono legate a uno stand ma non ai suoi m² |
| Ricavo per m² disponibile | 154 € | 176 € | misura la redditività del padiglione, non del singolo stand |
| Costo per contatto (2025) | — | 391 € aggregato, 363 € mediana per stand | numeratore: quanto paga l'espositore (imponibile)? Denominatore: contatti raccolti o visite? Con le visite scende a ~19 €. Nel 2024 non esiste. |
| Picco di presenza | — | — | non misurabile senza assunzione sulle uscite (vedi limite strutturale) |

Domanda del brief "quali padiglioni rendono di più": P1 genera il 74% del ricavo 2025 su metà dei m²; P3 è pieno ma piccolo; P2 ha il problema di saturazione.

## 5. Domande da portare al cliente

In ordine di impatto sullo schema (lo schema si congela il 30/10).

1. **Presenze**: confermate la definizione "passaggi validi meno doppie letture"? Un Family conta 4 presenze anche se passa 3 volte?
2. **Picco nei padiglioni**: non registrate le uscite. Accettate una stima basata su una permanenza media? Esiste un dato di uscita o un conteggio manuale da usare per tararla?
3. **P2**: quanti m² sono davvero vendibili (palco, area tornei)?
4. **Costo per contatto**: costo per chi (espositore o fiera)? Contatto = lead raccolto o visita allo stand?
5. **Codici sconto** SCUOLA/STUDENTI: perché non scontano?
6. **Pagamenti**: le date uguali di gennaio sono registrazioni cumulative? Come si gestisce un acconto mai pagato?
7. **Minori**: possiamo escludere sempre i contatti 14-17 dagli export agli espositori?
8. **Scanner stand**: era opzionale nel 2025? Nel 2026 sarà per tutti?
9. **Date**: il documento di commessa dice "fine novembre", il brief e i dati dicono dicembre (2026: 18-20 dicembre). Confermiamo dicembre.
10. **Prelazione**: il listino la prevede fino al 31/03/2026, ma oggi è ottobre: la prelazione 2026 è già chiusa? Serve gestirla per il 2027?
