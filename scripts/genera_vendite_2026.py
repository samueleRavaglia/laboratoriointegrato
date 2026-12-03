"""COM-11: genera 50 contratti 2026 di esempio da importare in Dataverse.

Uso: python genera_vendite_2026.py listino_2026.xlsx stand_arcade_2026.xlsx cartella_uscita
Il seme e' fisso: a parita' di file in ingresso escono sempre gli stessi dati.
"""
import random
import sys
from datetime import date, timedelta
from decimal import Decimal, ROUND_HALF_UP
from pathlib import Path

from openpyxl import Workbook, load_workbook

SEME = 2026
QUANTI = 50
SCONTI = {"0": 25, "0.05": 16, "0.10": 5, "0.15": 3, "0.20": 1}  # proporzioni del 2025
PRIMA_FIRMA, ULTIMA_FIRMA = date(2026, 2, 16), date(2026, 11, 30)

NOMI_A = ["Pixel", "Retro", "Neon", "Quantum", "Turbo", "Lunar", "Cyber", "Vector", "Mystic", "Iron"]
NOMI_B = ["Forge", "Harbor", "Garage", "Works", "Arena"]
SETTORI = ["Videogiochi", "Hardware", "Merchandising", "Esports", "Editoria"]
CITTA = ["Milano", "Torino", "Bologna", "Roma", "Verona"]


def cent(x):
    return Decimal(x).quantize(Decimal("0.01"), rounding=ROUND_HALF_UP)


def leggi(percorso):
    righe = load_workbook(percorso, data_only=True).active.iter_rows(values_only=True)
    testa = next(righe)
    return [dict(zip(testa, r)) for r in righe if r[0]]


def scrivi(percorso, testa, righe):
    wb = Workbook()
    ws = wb.active
    ws.append(testa)
    for r in righe:
        ws.append([float(v) if isinstance(v, Decimal) else v for v in r])
    for i, nome in enumerate(testa):
        colonna = chr(ord("A") + i)
        ws.column_dimensions[colonna].width = 24
        for cella in ws[colonna][1:]:
            if isinstance(cella.value, date):
                cella.number_format = "DD/MM/YYYY"
    wb.save(percorso)


def main(file_listino, file_stand, uscita):
    rnd = random.Random(SEME)
    voci = {v["Codice"]: v for v in leggi(file_listino) if v["Edizione"] == 2026}
    stand = rnd.sample(leggi(file_stand), QUANTI)  # senza ripetizioni: uno stand, un contratto

    sconti = [Decimal(s) for s, n in SCONTI.items() for _ in range(n)]
    rnd.shuffle(sconti)

    giorni = (ULTIMA_FIRMA - PRIMA_FIRMA).days
    firme = sorted(PRIMA_FIRMA + timedelta(rnd.randint(0, giorni)) for _ in range(QUANTI))

    nomi = [f"{a} {b} (esempio)" for a in NOMI_A for b in NOMI_B]
    rnd.shuffle(nomi)

    # sponsorizzazioni: pochi contratti, senza superare la disponibilita' del listino
    pacchetti = []
    for codice, quanti in [("SP-STAGE", 1), ("SP-TORNEO", 2), ("SP-COSPLAY", 1), ("SP-SOCIAL", 4), ("SP-INDIE", 1)]:
        assert quanti <= voci[codice]["Disponibilità"]
        pacchetti += [codice] * quanti
    sponsor = dict(zip(rnd.sample(range(QUANTI), len(pacchetti)), pacchetti))

    espositori, preventivi, righe = [], [], []
    for i, (s, sconto, firma) in enumerate(zip(stand, sconti, firme)):
        numero = f"C2026-{9001 + i}"
        nome = nomi[i]
        espositori.append([f"ESP{901 + i}", nome, rnd.choice(SETTORI), rnd.choice(CITTA)])

        mq = Decimal(str(s["m²"]))
        padiglione = s["Padiglione"][:2]
        posizione = s["Posizione"].upper()
        scelte = []  # (codice voce, descrizione, quantita, prezzo unitario)

        area = voci[f"SPAZIO-{padiglione}"]
        prezzo = Decimal(str(area["Prezzo unitario"]))
        scelte.append((area["Codice"], f"{area['Voce']} - stand {s['Codice']}", mq, prezzo))

        if posizione != "LINEA":  # maggiorazione solo sul costo dell'area
            magg = voci[f"MAGG-{posizione}"]
            importo = cent(mq * prezzo * Decimal(str(magg["Prezzo unitario"])))
            scelte.append((magg["Codice"], magg["Voce"], Decimal(1), importo))

        extra = [("EX-EL3" if mq <= 64 else "EX-EL6", 1)]
        if rnd.random() < 0.35:
            extra.append(("EX-FIBRA", 1))
        if rnd.random() < 0.40:
            extra.append(("EX-ARR", mq))
        if rnd.random() < 0.50:
            extra.append(("EX-PASS", rnd.randint(2, 8)))
        if rnd.random() < 0.25:
            extra.append(("EX-PARK", rnd.randint(1, 2)))
        if i in sponsor:
            extra.append((sponsor[i], 1))
        for codice, quantita in extra:
            v = voci[codice]
            scelte.append((codice, v["Voce"], Decimal(str(quantita)), Decimal(str(v["Prezzo unitario"]))))

        listino = Decimal(0)
        for n, (codice, descrizione, quantita, unitario) in enumerate(scelte, start=1):
            importo = cent(quantita * unitario)
            listino += importo
            righe.append([numero, n, voci[codice]["Voce"], descrizione, quantita, cent(unitario), importo])

        invio = firma - timedelta(rnd.randint(5, 20))
        preventivi.append([numero, nome, s["Codice"], 2026, "Inviato", invio, firma,
                           cent(listino), sconto, cent(listino * (1 - sconto)), "No", "Da inviare"])

    testate = {
        "1_espositori": ["Codice", "Ragione sociale", "Settore", "Città"],
        "2_preventivi": ["Numero", "Espositore", "Stand", "Edizione", "Stato", "Data invio", "Data firma",
                         "Imponibile listino", "Sconto %", "Imponibile", "Rinnovo", "Esito invio"],
        "3_righe": ["Preventivo", "N. riga", "Voce", "Descrizione", "Quantità", "Prezzo unitario", "Importo"],
    }
    prova = {p[0] for p in preventivi[:2]}
    parti = {
        "prova": (espositori[:2], preventivi[:2], [r for r in righe if r[0] in prova]),
        "resto": (espositori[2:], preventivi[2:], [r for r in righe if r[0] not in prova]),
    }
    Path(uscita).mkdir(parents=True, exist_ok=True)
    for parte, dati in parti.items():
        for (nome_file, testa), contenuto in zip(testate.items(), dati):
            scrivi(Path(uscita) / f"{parte}_{nome_file}.xlsx", testa, contenuto)


if __name__ == "__main__":
    main(*sys.argv[1:4])
