# Power Platform — BAD

- `solutions/`: la soluzione Power Apps + Power Automate **spacchettata** con `pac solution unpack` (back-office commerciale, app scanner e flussi vivono lì dentro). Mai gli zip.
- `environment-variables/`: elenco delle variabili d'ambiente della soluzione (URL dell'API, nomi delle connessioni), senza valori segreti.
- `powerbi/`: report direzionale in formato progetto `.pbip` (`dataset/` per il modello, `reports/` per le pagine). Non versionare i `.pbix`.

Documentare qui connessioni e licenze necessarie (in particolare i connettori HTTP, vedi D7). Non includere credenziali. Concordare con il BID modello dati, API e definizioni dei KPI: Power BI legge le viste `mart` e non ricalcola nulla.
