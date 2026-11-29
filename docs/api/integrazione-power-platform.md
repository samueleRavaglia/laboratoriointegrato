# ARCADE Milano – Integrazione Power Platform e API

Laboratorio Integrato ITS – team BAD e BID · 27 ottobre 2026

## Cosa si può fare e chi decide cosa

Le app e i flussi Power Platform del BAD possono parlare con le API Spring Boot del BID, sia per leggere sia per scrivere. HTTP e custom connector sono premium, ma nel nostro ambiente di sviluppo li possiamo usare senza problemi. Restano da decidere due cose: come collegarsi e chi decide cosa.

### Cosa possiamo fare

Dal lato BAD possiamo leggere listino e affluenza e scrivere contratti, acconti e scansioni allo stand sul modello dati condiviso. Power Apps non chiama un indirizzo web da sola: passa da un connettore personalizzato oppure da un flusso Power Automate. Power BI può leggere dal database PostgreSQL o dalle API; con il BID va verificato come, soprattutto se serve un gateway.

### Le strade possibili

**Strada 1, custom connector (consigliata).** Il BID consegna la specifica OpenAPI e il BAD la importa, ottenendo azioni pronte con nomi chiari, da usare sia nelle app sia nei flussi. Si mantiene in un solo posto. Richiede una specifica pulita e un'API raggiungibile da internet.

**Strada 2, azione HTTP nei flussi.** Ogni flusso chiama l'indirizzo scrivendo a mano metodo, intestazioni e corpo. Parte subito, ma si ripete e diventa difficile da mantenere. È il nostro piano B.

**Strada 3, flusso ponte.** L'app avvia un flusso che chiama l'API e restituisce il risultato. Va bene quando servono più chiamate in sequenza, ma aggiunge attesa.

Power BI diretto serve solo per la lettura e i report: non copre vendita e scansione.

### Chi decide cosa

Il BID decide gli endpoint, il formato di richieste e risposte, i codici di errore, dove viene pubblicata l'API e lo schema PostgreSQL. Consegna anche la specifica OpenAPI.

Il BAD decide quali azioni servono da app e flussi, quale strada usare, come gestire errori e nuovi tentativi nei flussi e come organizzare soluzione, ambiente e licenze.

Si decidono insieme il contratto API da congelare il 30 ottobre, il metodo di autenticazione, i formati di date, ID e importi, le regole sulle anomalie e come garantire che gli espositori vedano solo i propri dati e che i dati dei minori siano tutelati.

## Decisione F-19 (27 novembre)

**Come Power Automate e Power Apps raggiungono l'API.** Si usa un Dev Tunnel di Microsoft dal PC che fa girare API e database, verso un gateway nginx che lascia passare solo gli endpoint dei servizi con la chiave `X-API-Key`. Passi e comandi sono in `powerplatform/connector/README.md`.

| Scelta | Perché |
|---|---|
| **Dev Tunnel di Microsoft**, indirizzo fisso `*.devtunnels.ms` | Lo raggiunge anche la rete della scuola. Il nome resta lo stesso a ogni avvio, quindi il connettore si configura una volta. L'account della scuola non ha il permesso di usarli, quindi il login è con GitHub. |
| Non il tunnel rapido di Cloudflare né ngrok | La rete della scuola li blocca: errore SSL verso `api.trycloudflare.com` e `ngrok.com`, prova del 27/11. Cloudflare in più cambia indirizzo a ogni avvio. |
| Non un hosting in cloud | Non c'è tempo prima del 4/12. Servirebbero un account a pagamento e il database online con i dati dei visitatori. |
| **Gateway** davanti all'API (`api/gateway/nginx.conf`) | Il tunnel è ad accesso anonimo, perché Power Platform non ha un account da presentargli. Da Internet passano solo contratti, pagamenti, espositori, scansioni e `/health`. Login, cruscotto, portale e tornelli rispondono 404. |
| **Chiavi nuove** quando il tunnel è aperto | Le chiavi di `.env.example` sono nel repository: `scripts/apri-tunnel.sh` non parte finché ci sono quelle. |
| **Connettore personalizzato** da `powerplatform/connector/arcade-api.swagger.json` | Il file è generato dal contratto (`scripts/genera-connettore.sh`), perché l'import accetta OpenAPI 2.0. La chiave sta nella connessione, non nella soluzione. |
| **Power BI Desktop** collegato direttamente al PostgreSQL del PC | Legge solo le viste `mart` con l'utenza `powerbi` (DIR-03). Non serve né gateway dati né tunnel. |

Provato il 27/11 dall'indirizzo pubblico: `/health` risponde, login e cruscotto rispondono 404, la chiave di sviluppo è rifiutata, pagamenti, contratti e scansioni arrivano all'API.

Limite noto: API e tunnel girano sul PC di un membro del BID, che deve restare acceso mentre il BAD prova app e flussi e durante la demo.

## Come impostarlo

L'ordine conta: prima il BID rende l'API raggiungibile e documentata, poi il BAD costruisce il connettore sopra la specifica.

1. Il BID rende l'API raggiungibile. Un'API su localhost non è visibile dal cloud di Power Platform: serve un indirizzo HTTPS pubblico (hosting o tunnel di sviluppo) oppure un gateway dati.
2. Il BID espone la specifica OpenAPI, per esempio con springdoc-openapi. Se l'import della versione 3 dà problemi, si converte in versione 2 o si definiscono le azioni a mano.
3. Insieme si sceglie l'autenticazione. Per il progetto la chiave API in un'intestazione è la più semplice. La chiave non va nel repository: nella soluzione si usa una variabile d'ambiente.
4. Il BAD crea una soluzione dedicata nell'ambiente di sviluppo, così connettore, app e flussi si esportano insieme.
5. Il BAD crea il custom connector dentro la soluzione: Nuovo, Connettore personalizzato, Importa file OpenAPI. Poi controlla indirizzo base, tipo di sicurezza e azioni.
6. Il BAD prova ogni azione dalla scheda Test del connettore, una lettura e una scrittura, e crea la connessione con la chiave.
7. Il BAD lo usa nei flussi, dove compare come gruppo di azioni, e in Power Apps, aggiungendolo come origine dati. Nei flussi imposta nuovi tentativi e un ramo per gli errori.
8. Insieme si versiona tutto nel repository Git: specifica OpenAPI, soluzione esportata e un README con i passi, le variabili d'ambiente e il requisito di licenza premium.

### Prima del SAL 1 (30 ottobre)

Servono l'elenco degli endpoint che il BAD deve chiamare, in lettura e in scrittura, l'indirizzo base di test con il metodo di autenticazione, ed esempi di richiesta e risposta per i casi principali e per gli errori.

Se il connettore dà problemi si passa alla strada 2 con gli stessi endpoint: il contratto API non cambia.

### Da chiedere al tutor

- HTTP e custom connector sono inclusi nelle licenze del nostro ambiente di sviluppo, e possiamo usarli sia nei flussi sia in Power Apps? La risposta decide come Power Platform parla con le API.
- Ci sono politiche DLP o altri blocchi dell'amministratore che impediscono l'azione HTTP o i connettori personalizzati?
- L'ambiente è condiviso tra tutto il team o è personale? Chi può eseguire app e flussi durante le demo con il cliente, e con quale licenza?

### Consigli

**Spezzare i caricamenti grandi.** Le chiamate HTTP hanno un tempo massimo di risposta e un limite di dimensione, quindi i dati delle edizioni 2024 e 2025 non vanno inviati in una sola richiesta. Meglio caricarli a blocchi di dimensione moderata, con la dimensione concordata con il BID.

Per farlo bene l'API dovrebbe accettare un blocco alla volta e rispondere con il numero di righe ricevute e con gli eventuali scarti. Se un blocco fallisce, il flusso lo riprova da solo senza duplicare i dati già caricati. Queste regole vanno scritte nel contratto API prima di congelarlo, il 30 ottobre.
