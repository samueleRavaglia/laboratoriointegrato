# Dizionario KPI — da concordare

Per ogni indicatore documentare: nome, scopo, formula, granularità, filtri, fonte (la vista in `db/views/`), frequenza di aggiornamento, proprietario, limiti e test di riconciliazione.

Le prime misure e le scelte aperte sono già in [docs/analisi-dati.md](../analisi-dati.md), §4 e §5. Questo file diventa il riferimento dopo l'accordo con il cliente (task F-07, da chiudere prima del SAL 1 del 30/10).

KPI iniziali proposti:

- Visitatori (presenze): passaggi validi ai tornelli meno le doppie letture
- Ingressi registrati e conversione biglietti venduti / ingressi
- Picco di presenza per padiglione (solo con un'assunzione sulle uscite)
- Saturazione degli spazi espositivi
- Ricavo per m², con denominatore e ricavi inclusi esplicitati
- Costo per contatto valido
- Tasso di rinnovo espositori

Le formule sono proposte iniziali: approvarle con il cliente prima di implementarle.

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
