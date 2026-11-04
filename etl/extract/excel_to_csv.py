"""
Converte ogni foglio di un file Excel in un CSV (un foglio = un file), per il COPY in staging.

E' l'unico passo del caricamento fuori da SQL (docs/architettura.md, D3): PostgreSQL non legge .xlsx.
Non trasforma nulla: scrive i valori come testo, celle vuote come stringa vuota, date in ISO 8601.

Uso (lo lancia scripts/carica-dati.sh dentro il container "extract"):
    python excel_to_csv.py <file.xlsx> <cartella_output> <prefisso>
Esempio: commerciale -> data/export/commerciale_espositori.csv, commerciale_contratti.csv, ...
"""
import csv
import datetime as dt
import sys
from pathlib import Path

from openpyxl import load_workbook


def testo(v):
    if v is None:
        return ""
    if isinstance(v, dt.datetime):
        # Excel non ha fuso orario: la data resta "locale" e la interpreta la trasformazione
        return v.date().isoformat() if v.time() == dt.time(0) else v.isoformat(sep=" ")
    if isinstance(v, dt.date):
        return v.isoformat()
    if isinstance(v, bool):
        return "true" if v else "false"
    if isinstance(v, float) and v.is_integer():
        return str(int(v))
    return str(v)


def main(sorgente, cartella, prefisso):
    out = Path(cartella)
    out.mkdir(parents=True, exist_ok=True)
    wb = load_workbook(sorgente, read_only=True, data_only=True)
    for ws in wb.worksheets:
        nome = out / f"{prefisso}_{ws.title.lower()}.csv"
        righe = 0
        with nome.open("w", newline="", encoding="utf-8") as f:
            w = csv.writer(f)
            for r in ws.iter_rows(values_only=True):
                if all(c is None for c in r):
                    continue
                w.writerow([testo(c) for c in r])
                righe += 1
        print(f"{nome.name}: {righe - 1} righe")


if __name__ == "__main__":
    if len(sys.argv) != 4:
        sys.exit(__doc__)
    main(*sys.argv[1:])
