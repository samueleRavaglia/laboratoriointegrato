# data/

- `raw/` — **non versionata**. Copiare qui i file consegnati al kickoff con questi nomi esatti:
  `ARCADE_Commerciale.xlsx`, `biglietteria_2024.csv`, `biglietteria_2025.csv`, `tornelli_2024.csv`, `tornelli_2025.csv`, `visite_stand_2025.csv`, `contatti_stand_2025.csv`.
  Contengono dati da trattare come personali: non vanno in Git, né in chat, né in screenshot della demo.
- `reference/` — tabelle di decodifica **versionate**, ricavate dall'analisi e verificate sui dati 2024 e 2025 (nessuna variante senza mappatura):
  - `province.csv`: le 64 grafie trovate (`MI`, `MILANO`, `Milano`…) → sigla;
  - `tipi_biglietto.csv`: codice stabile del tipo biglietto e nome usato in ciascuna edizione;
  - `abbinamento_contratti_2024.csv`: per ognuno degli 88 contratti 2024, che non hanno id espositore né partita IVA (A01), l'espositore dell'anagrafica a cui appartiene. Generato confrontando le ragioni sociali senza maiuscole, punteggiatura e suffissi societari (`esatto`, 79) e, se non basta, senza la "s" finale (`senza_plurale`, 9); le 9 righe `senza_plurale` sono state controllate una per una e ogni espositore compare una volta sola. Se un abbinamento è sbagliato si corregge la riga qui, non il caricamento. Le due colonne con le ragioni sociali servono a chi rivede la tabella.

  Se arrivano nuove grafie (es. dati 2026) si aggiunge una riga qui: il caricamento le segnala in `qualita.anomalia` finché non sono mappate.
- `samples/` — esclusivamente dati sintetici e anonimizzati, per test e demo.
  - `2026/biglietteria_2026.csv`, `2026/tornelli_2026.csv`: pochi biglietti e letture inventati, nel formato del 2025, con un caso per ogni regola (A05–A12). Servono a provare il caricamento incrementale (F-17): si copiano in `raw/` e si lancia `bash scripts/carica-dati.sh 2026`.
- `reference/tipi_biglietto.csv` ha anche le righe 2026, con gli stessi nomi del 2025: se il fornitore li cambia, i biglietti si scartano con A08 finché non si aggiunge la riga.
