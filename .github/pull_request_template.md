## Cosa cambia

<!-- Una o due frasi. -->

Closes #

## Come provarlo

<!-- Comandi o passi per verificare. -->

## Checklist

- [ ] Ho fatto `git pull --rebase origin main` prima di aprire la PR
- [ ] Se tocca `db/migrations`: è una **nuova** migrazione (non modifico quelle già su main) e l'ha vista qualcuno dell'altro team
- [ ] Se tocca un KPI: la definizione è nelle viste `db/views`, non duplicata in API o Power BI
- [ ] Se tocca l'API: `api/openapi.yaml` aggiornato
- [ ] Se tocca Power Platform: soluzione esportata con `scripts/pp-export.ps1` (niente zip, niente XML modificato a mano) e nessun segreto nelle variabili d'ambiente
- [ ] Nessun dato di `data/raw/` incluso (né file, né estratti in test o screenshot)
- [ ] Se espone dati agli espositori: il filtro sull'espositore viene dal token
- [ ] So spiegare ogni riga di questa PR, anche quelle scritte con l'AI
