# data/

- `raw/` — **non versionata**. Copiare qui i file consegnati al kickoff con questi nomi esatti:
  `ARCADE_Commerciale.xlsx`, `biglietteria_2024.csv`, `biglietteria_2025.csv`, `tornelli_2024.csv`, `tornelli_2025.csv`, `visite_stand_2025.csv`, `contatti_stand_2025.csv`.
  Contengono dati da trattare come personali: non vanno in Git, né in chat, né in screenshot della demo.
- `reference/` — tabelle di decodifica **versionate**, ricavate dall'analisi e verificate sui dati 2024 e 2025 (nessuna variante senza mappatura):
  - `province.csv`: le 64 grafie trovate (`MI`, `MILANO`, `Milano`…) → sigla;
  - `tipi_biglietto.csv`: codice stabile del tipo biglietto e nome usato in ciascuna edizione.

  Se arrivano nuove grafie (es. dati 2026) si aggiunge una riga qui: il caricamento le segnala in `qualita.anomalia` finché non sono mappate.
- `samples/` — esclusivamente dati sintetici e anonimizzati, per test e demo.
