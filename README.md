# ARCADE Milano · Laboratorio integrato

Piattaforma unica per la fiera ARCADE Milano: vendita di stand e sponsorizzazioni, acquisizione di biglietteria, tornelli e scanner, Business Intelligence per organizzatori ed espositori.

Team: 3 BID (Business Intelligence Software Developer) e 4 BAD (Business Application Developer). Il punto d'incontro tra i due team è il **modello dati condiviso** in PostgreSQL.

## Struttura della repo

Le cartelle seguono le responsabilità, non i team (vedi [docs/architettura.md](docs/architettura.md), decisione D1).

| Cartella | Contenuto | Riferimento |
|---|---|---|
| `db/migration/` | Migrazioni Flyway dello schema PostgreSQL (`staging`, `core`, `mart`, `qualita`) | BID-1 · BAD-1 |
| `etl/` | Runner di caricamento, trasformazioni SQL numerate (`etl/sql/`), test di riconciliazione (`etl/test/`) | BID-1 |
| `api/` | REST API Java / Spring Boot e contratto `openapi.yaml` | BID-2 |
| `web/` | Cruscotto staff (`web/staff/`) e portale espositori (`web/portale/`) | BID-3 |
| `powerplatform/` | Soluzione Power Apps esportata con `pac solution unpack`, flussi, report Power BI | BAD |
| `docs/` | Architettura, analisi dati, KPI, processo di vendita, stato settimanale al cliente | tutti |
| `analisi/` | Script di esplorazione dei dati | tutti |
| `data/reference/` | Tabelle di riferimento versionate (province, abbinamento espositori 2024) | tutti |
| `data/raw/` | File del kickoff. **Non entra in Git** (dati personali, decisione D9) | — |

## Avvio in locale

Prerequisiti: Docker Desktop, Git.

```bash
git clone https://github.com/samueleRavaglia/laboratoriointegrato.git
cd laboratoriointegrato
cp .env.example .env          # su Windows: copy .env.example .env
docker compose up -d
```

`docker compose up` avvia PostgreSQL e applica le migrazioni Flyway di `db/migration/`. Il database risponde su `localhost:5432` (credenziali nel file `.env`).

Per controllare che sia tutto a posto:

```bash
docker compose ps                         # postgres "healthy", flyway "exited (0)"
docker compose logs flyway                # elenco delle migrazioni applicate
docker compose exec postgres psql -U arcade -d arcade -c "\dn"   # schemi staging, core, mart, qualita
```

Poi copia i file consegnati al kickoff in `data/raw/`. La cartella è esclusa da Git, quindi i file restano solo sul tuo computer.

## Come lavoriamo

Le regole su branch, commit e pull request sono in [CONTRIBUTING.md](CONTRIBUTING.md). In breve: nessun commit diretto su `main`, un branch per issue, pull request con almeno una review.

Il piano di lavoro è nel GitHub Project del team: 6 epic, 67 task, milestone settimanali da S1 (SAL 1, 30 ottobre) a S6 (consegna, 4 dicembre).

## Documenti

- [Architettura e decisioni](docs/architettura.md)
- [Analisi dei dati del kickoff](docs/analisi-dati.md)
