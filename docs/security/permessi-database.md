# Permessi del database e dati personali (F-20)

Principio: ognuno vede solo quello che gli serve (SECURITY.md, minimo privilegio). I dati personali stanno in `core`, mai nelle viste `mart` che vanno a Power BI, API e portale.

## Dove sono i dati personali

I file del kickoff sono sintetici, ma li trattiamo come reali.

| Dato | Dove sta | Chi lo vede |
|---|---|---|
| Referente ed email del referente dell'espositore | `core.espositore.referente`, `email_referente` | solo il proprietario del database (`arcade`) e il back-office in Dataverse |
| Email dei visitatori che lasciano il contatto allo stand (A21) | `core.persona_contatto.email`, tabella separata | solo il proprietario; l'export con tutele (POR-09) avrà un ruolo dedicato |
| Fascia d'età, provincia, consenso dei contatti | `core.contatto_stand` | nelle viste `mart` solo in forma aggregata, con le tutele per i minori (A18) e le celle sotto soglia oscurate (A20) |
| Biglietti e ingressi | `core.biglietto`, `core.ingresso` | nessun dato identificativo: codice biglietto, fascia, provincia |
| Credenziali del portale espositori (POR-06) | `core.account_espositore.password_hash`, solo hash BCrypt | l'API al login; nessuna vista `mart` (t006 vieta colonne `password`); le password le imposta solo lo staff con `scripts/imposta-password-espositore.sh` |

La ragione sociale e il codice dell'espositore non sono dati personali: compaiono nelle viste per la direzione (rinnovi, pagamenti).

## Ruoli e utenze

| Ruolo / utenza | Tipo | Può | Non può | Dove è definito |
|---|---|---|---|---|
| `arcade` | proprietario | tutto: migrazioni, caricamento, viste | — | `docker-compose.yml`, `.env` |
| `arcade_mart_lettura` | gruppo, senza login | leggere tutte le viste `mart`, anche quelle create in seguito | entrare in `core`, `staging`, `qualita`; creare o modificare oggetti | `db/permissions/R__90_ruoli.sql` |
| `powerbi` | utenza con login | quello che può `arcade_mart_lettura`; transazioni solo in lettura, massimo 5 connessioni | tutto il resto | `scripts/sql/crea-utenti.sql`, password in `.env` |
| `arcade_api_scrittura` | gruppo, senza login | `SELECT` su `core.edizione`, `core.stand`, `core.contratto`, `core.riga_contratto`, `core.varco`, `core.ingresso` e sulle colonne aziendali di `core.espositore`; `INSERT` su espositore (stesse colonne), contratto e righe; `EXECUTE` su `core.registra_lettura()` (STF-05); `SELECT` su `core.account_espositore` e `INSERT` di username, espositore e origine (POR-06); `SELECT` e `INSERT` su `core.pagamento`, `UPDATE` solo di scadenza, data di pagamento e importo (COM-12) | leggere referente ed email del referente e `core.biglietto`; scrivere direttamente in `core.ingresso`; scrivere o cambiare password ed eseguire `core.imposta_password_espositore()` / `core.crea_account_prova()`; `UPDATE`, `DELETE`; entrare in `staging` e `qualita` | `db/permissions/R__91_api.sql` |
| `arcade_portale` | gruppo, senza login | eseguire le funzioni `portale.*` (righe dell'espositore della sessione) | entrare in `mart`, `core`, `staging`, `qualita` | `db/permissions/R__92_portale.sql` |
| `arcade_api` | utenza con login | quello che possono `arcade_mart_lettura` e `arcade_api_scrittura`; passa ad `arcade_portale` per le letture del portale; massimo 20 connessioni | tutto il resto | `scripts/sql/crea-utenti.sql`, password `API_DB_PASSWORD` in `.env` |

Le viste `mart` girano con i diritti del loro proprietario: chi ha `arcade_mart_lettura` legge una vista che usa `core.contratto` senza poter leggere `core.contratto` direttamente. Per questo la protezione dei dati personali sta tutta nella scelta delle colonne delle viste.

### Da completare con le altre task

Questi ruoli non si possono definire finché non esistono API e contratto OpenAPI:

- **Utenza dell'API** (COM-06, fatto): `arcade_api` con `arcade_mart_lettura` e `arcade_api_scrittura`. Il ruolo di scrittura copre `POST /contratti`, `POST /varchi/letture`, gli account espositori (POR-06) e `POST /pagamenti` (COM-12); le scansioni (POR-03) aggiungeranno i loro permessi in `R__91_api.sql`.
- **Funzioni che scrivono per conto dell'API** (STF-05): `core.registra_lettura()` è `SECURITY DEFINER` con `search_path` fisso, e la può eseguire solo `arcade_api_scrittura` (in PostgreSQL una funzione è eseguibile da tutti finché non si toglie `EXECUTE` a PUBLIC). Così l'API registra letture senza permessi su `core.biglietto`, `core.ingresso` in scrittura e `qualita`.
- **Ruolo di export contatti** (POR-09): `SELECT` su `core.persona_contatto`, usato solo dall'endpoint di export, che applica consenso sì, nessun minore e solo il proprio stand.
- **Seconda barriera del portale** (POR-08, fatto): vedi la sezione qui sotto.

## Area espositori: la seconda barriera (POR-08)

Gli endpoint `/portale` filtrano già sull'espositore del token (D8). In più, il database restituisce solo le righe dell'espositore, anche se un endpoint dimentica il filtro:

1. ogni lettura del portale passa da `it.arcade.access.ExhibitorScope`: transazione in sola lettura, `SET LOCAL ROLE arcade_portale`, espositore del token in `arcade.espositore` (solo per quella transazione);
2. `arcade_portale` non ha accesso a `mart`, `core`, `staging`, `qualita`: può solo eseguire le funzioni `portale.*` (`db/permissions/R__92_portale.sql`);
3. `portale.visite_stand_oraria()`, `portale.confronto_padiglione_stand()`, `portale.contatti_stand()`, `portale.contatti_stand_profilo()` restituiscono le righe della vista `mart` con lo stesso nome **solo per l'espositore della sessione**; senza espositore in sessione, nessuna riga.

Perché non la *Row Level Security* sulle tabelle `core`: le viste `mart` calcolano anche valori tra espositori (media del padiglione per il confronto, celle sotto soglia oscurate). Filtrare le tabelle prima del calcolo darebbe a ogni espositore una media fatta solo sul suo stand. Il filtro sta quindi sulle righe in uscita, dopo il calcolo: il KPI resta uno, in `mart`. Sono funzioni e non viste perché le viste `mart` si ricreano con `DROP VIEW … CASCADE`, che cancellerebbe viste costruite sopra.

Cosa non copre: una SQL injection potrebbe cambiare l'espositore di sessione; le query dell'API usano sempre parametri. Verifiche: `db/tests/t010_isolamento_portale.sql` (A non vede B, senza sessione nessuna riga, il ruolo non legge `mart` e `core`, la media del padiglione è quella di `mart`), `t006` punto 10, `ExhibitorScopeIntegrationTest`.

## Regole

1. **Nessuna colonna personale in `mart`.** Il test `db/tests/t006_permessi.sql` fallisce se una vista `mart` ha colonne con nomi come `email`, `referente`, `persona`, `telefono`, `codice_fiscale` o `cognome`. Una vista nuova che ne ha bisogno non va in `mart`.
2. **Nessuna password in Git.** Le migrazioni creano solo ruoli di gruppo senza login. Le utenze con password le crea `scripts/crea-utenti-db.sh` leggendo `.env`, che è escluso da Git. `.env.example` contiene solo valori da sviluppo locale.
3. **Power BI legge solo `mart`.** Se nel navigatore di Power BI compaiono tabelle di `core`, la connessione usa l'utenza sbagliata (vedi `powerplatform/powerbi/README.md`).
4. **Screenshot e demo.** Nelle slide e nelle demo non compaiono email, nomi di referenti o righe di `core.persona_contatto`, anche se i dati sono sintetici.

## Come si verifica

```bash
bash scripts/check-db.sh          # t006: permessi del ruolo e nessuna colonna personale in mart
bash scripts/crea-utenti-db.sh    # crea powerbi e arcade_api
docker compose exec db psql -U powerbi -d arcade -c "select * from mart.presenze_edizione"   # funziona
docker compose exec db psql -U powerbi -d arcade -c "select * from core.espositore"          # permission denied
```
