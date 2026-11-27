# Connettore personalizzato dell'API ARCADE (F-19)

`arcade-api.swagger.json` è la specifica da importare in Power Platform. Contiene solo le operazioni che usano i servizi con la chiave `X-API-Key`:

| Azione | Chi la usa | Task |
|---|---|---|
| `createContract` · `POST /contratti` | Flusso «contratto firmato» | COM-07, COM-08 |
| `getContract` · `GET /contratti/{codice}` | Flusso: verifica dopo l'invio | COM-08 |
| `getExhibitor` · `GET /espositori/{codice}` | Flusso | COM-08 |
| `upsertPayment` · `POST /pagamenti` | Flussi di acconti, saldi e solleciti | COM-09, COM-10, COM-13 |
| `registerStandScan` · `POST /stand/{codice}/scansioni` | App di scansione allo stand | POR-05 |
| `getHealth` · `GET /health` | Prova della connessione | — |

Il file è **generato** da `api/openapi.yaml`: non si modifica a mano. Il contratto è in OpenAPI 3.0, mentre l'import dei connettori accetta OpenAPI 2.0 (Swagger). Dopo ogni modifica del contratto su queste operazioni:

```bash
bash scripts/genera-connettore.sh             # riscrive il file
bash scripts/genera-connettore.sh controlla   # errore se non è allineato
```

## Come arriva Power Platform all'API

Power Platform gira nel cloud Microsoft e non vede `localhost`. Sul PC dove gira l'API si apre un **Dev Tunnel di Microsoft**: un indirizzo HTTPS pubblico e **fisso** (`https://<nome>-8082.<regione>.devtunnels.ms`). Il tunnel porta a un gateway nginx (`api/gateway/nginx.conf`) che lascia passare **solo** le operazioni della tabella. Login, cruscotto, portale espositori e tornelli da Internet rispondono 404.

```
Power Automate / Power Apps ──HTTPS──▶ Dev Tunnel ──▶ gateway :8082 ──▶ API :8080 ──▶ PostgreSQL
                                                     (solo i servizi)   (X-API-Key)
```

Il tunnel è ad accesso anonimo, perché Power Platform non ha un account da presentargli. Le protezioni sono due:
- il gateway lascia passare solo gli endpoint dei servizi;
- ogni chiamata deve avere la chiave del servizio giusto.

### Una volta sola, sul PC che fa girare l'API

1. Installa la riga di comando e fai il login con il tuo account Microsoft della scuola. Con `-g` invece si usa GitHub.

   ```powershell
   winget install Microsoft.devtunnel
   devtunnel user login
   ```

2. Nel tuo `.env` imposta:
   - `DEVTUNNEL_ID` con un nome tuo, per esempio `arcade-cognome`;
   - chiavi nuove al posto di quelle di sviluppo, generate con `bash scripts/apri-tunnel.sh chiavi`.

   Le chiavi di `.env.example` sono scritte nel repository: con il tunnel aperto chiunque potrebbe usarle, quindi lo script non parte finché ci sono quelle. Dopo aver cambiato le chiavi, riavvia l'API.

3. Crea il tunnel:

   ```bash
   bash scripts/apri-tunnel.sh crea
   ```

### Ogni volta

Con database e API avviati:

```bash
bash scripts/apri-tunnel.sh avvia    # resta aperto e mostra l'indirizzo ("Connect via browser"); Ctrl+C per chiudere
bash scripts/apri-tunnel.sh ferma    # a fine lavoro, spegne il gateway
```

L'indirizzo resta lo stesso a ogni avvio, quindi il connettore non va toccato. Mentre il BAD prova app e flussi, il PC con API e tunnel deve restare acceso. Un tunnel che non si usa per 30 giorni scade: in quel caso si rifà `crea`.

## Creare il connettore (una volta, BAD)

1. Nella soluzione del progetto: **Nuovo → Automazione → Connettore personalizzato → Importa un file OpenAPI** e scegli `arcade-api.swagger.json`.
2. **Generale**: in **Host** metti l'indirizzo del tunnel senza `https://`, per esempio `arcade-cognome-8082.euw.devtunnels.ms`. **URL di base**: `/api`.
3. **Sicurezza**: già impostata dal file, *Chiave API*, intestazione `X-API-Key`.
4. **Crea connettore**. Poi **Test → Nuova connessione**: incolla la chiave del servizio presa dal `.env` del PC con l'API.
   - Per i flussi del commerciale: `ARCADE_API_KEY_POWER_AUTOMATE`.
   - Per l'app di scansione: `ARCADE_API_KEY_APP_SCANNER`.

   Sono due connessioni diverse dello stesso connettore.
5. Prova `getHealth` (deve rispondere `stato: ok`), poi una scrittura.

La chiave sta solo nella connessione, mai nel repository né nella soluzione esportata.

Se una risposta arriva come pagina HTML di avviso di devtunnels.ms invece che in JSON, aggiungi un'intestazione fissa al connettore: **Definizione → Criteri → Imposta intestazione HTTP**, con `X-Tunnel-Skip-AntiPhishing-Page: true`.

## Power BI

Non passa da qui. Power BI Desktop legge le viste `mart` direttamente dal PostgreSQL del PC con l'utenza `powerbi` (DIR-03, `powerplatform/powerbi/README.md`). Non serve né gateway né tunnel.
