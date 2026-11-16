"""
Profilazione dei dati consegnati al kickoff (edizioni 2024 e 2025).

Scopo: rendere RIPRODUCIBILI tutti i numeri citati in docs/analisi-dati.md.
Non e' l'ETL di produzione (quello vive in etl/ ed e' in SQL): e' lo strumento
con cui abbiamo scoperto formati, chiavi e anomalie.

Uso:
    pip install pandas openpyxl
    python analisi/profilazione.py            # legge da data/raw/
    python analisi/profilazione.py <cartella>

Ogni sezione stampa un'etichetta [Axx] che corrisponde a una riga del
registro anomalie in docs/analisi-dati.md.
"""
import re
import sys
from pathlib import Path

import pandas as pd

RAW = Path(sys.argv[1]) if len(sys.argv) > 1 else Path(__file__).resolve().parents[1] / "data" / "raw"
pd.set_option("display.width", 200)
pd.set_option("display.max_columns", 30)


def titolo(t):
    print(f"\n{'=' * 70}\n{t}\n{'=' * 70}")


# ---------------------------------------------------------------- caricamento
def carica_commerciale():
    # partita_iva come testo: alcune iniziano con 0 e pandas le troncherebbe
    return pd.read_excel(RAW / "ARCADE_Commerciale.xlsx", sheet_name=None, dtype={"partita_iva": str})


def carica_biglietteria(anno):
    b = pd.read_csv(RAW / f"biglietteria_{anno}.csv", sep=";", dtype=str, keep_default_na=False)
    b["prezzo"] = b["Prezzo"].str.replace(",", ".").astype(float)  # decimale con virgola
    b["persone"] = b["Persone"].astype(int)
    b["ts_acquisto"] = pd.to_datetime(b["Data acquisto"], format="%d/%m/%Y %H:%M")
    return b


def carica_tornelli(anno):
    """Normalizza i due formati in: code, gate, ts (ora locale Europe/Rome), ok."""
    if anno == 2024:
        t = pd.read_csv(RAW / "tornelli_2024.csv", sep=";", dtype=str, keep_default_na=False)
        t["ts"] = pd.to_datetime(t["data"] + " " + t["ora"], format="%d/%m/%Y %H:%M:%S")  # gia' locale
        t["ok"] = t["esito"] == "1"
        t = t.rename(columns={"codice": "code", "varco": "gate"})
        t["gate"] = t["gate"].str.replace(" ", "-")  # "P1 Nord" -> "P1-Nord" come nel 2025
    else:
        t = pd.read_csv(RAW / "tornelli_2025.csv", dtype=str, keep_default_na=False)
        # 2025 e' in UTC: senza conversione tutti gli ingressi risultano 1 ora prima
        t["ts"] = pd.to_datetime(t["timestamp_utc"]).dt.tz_convert("Europe/Rome").dt.tz_localize(None)
        t["ok"] = t["result"] == "OK"
        t = t.rename(columns={"ticket_code": "code", "gate_id": "gate"})
    t["giorno"] = t["ts"].dt.normalize()
    return t[["code", "gate", "ts", "giorno", "ok"]]


SUFFISSI = r"\b(s\.?r\.?l\.?s?\.?|s\.?p\.?a\.?|aps|srls|srl|spa)\b"


def chiave_nome(s):
    s = re.sub(SUFFISSI, " ", s.lower())
    s = re.sub(r"[^a-z0-9 ]", " ", s)
    return " ".join(s.split())


def senza_plurale(k):
    return " ".join(w[:-1] if w.endswith("s") and len(w) > 3 else w for w in k.split())


# ---------------------------------------------------------------- commerciale
def commerciale():
    x = carica_commerciale()
    e, p, c, r = x["Espositori"], x["Planimetria"], x["Contratti"], x["Righe_contratto"]

    titolo("COMMERCIALE - volumi")
    for k, d in x.items():
        print(f"{k:18s} {d.shape[0]:5d} righe")
    print(c.groupby("edizione").agg(contratti=("id_contratto", "size"),
                                    con_id_espositore=("id_espositore", "count"),
                                    imponibile=("imponibile_eur", "sum")).round(2))

    titolo("[A01] Contratti 2024 senza id_espositore / partita IVA -> match per ragione sociale")
    e["k"] = e["ragione_sociale"].map(chiave_nome)
    idx = dict(zip(e["k"], e["id_espositore"]))
    c24 = c[c.edizione == 2024].copy()
    c24["k"] = c24["ragione_sociale"].map(chiave_nome)
    c24["id_esatto"] = c24["k"].map(idx)
    c24["id_plurale"] = c24["k"].map(senza_plurale).map(idx)
    c24["id_match"] = c24["id_esatto"].fillna(c24["id_plurale"])
    print("match esatto (dopo normalizzazione maiuscole/suffissi):", c24["id_esatto"].notna().sum())
    print("match solo togliendo la 's' finale ('Bussola Gears.'):", (c24["id_esatto"].isna() & c24["id_plurale"].notna()).sum())
    print("non abbinati:", c24["id_match"].isna().sum(), "| id duplicati:", c24["id_match"].duplicated().sum())
    print(c24[c24["id_esatto"].isna()][["id_contratto", "ragione_sociale", "id_match"]].to_string(index=False))

    titolo("Retention espositori 2024 -> 2025 (con il match sopra)")
    s24, s25 = set(c24["id_match"]), set(c[c.edizione == 2025]["id_espositore"])
    print(f"2024={len(s24)}  2025={len(s25)}  tornati={len(s24 & s25)}  persi={len(s24 - s25)}  nuovi={len(s25 - s24)}")
    c25 = c[c.edizione == 2025]
    print("flag 'rinnovo' coerente col calcolo:", (c25["rinnovo"] == c25["id_espositore"].isin(s24)).all())

    titolo("Coerenza importi (righe -> imponibile_listino -> sconto -> imponibile)")
    somma = r.groupby("id_contratto")["importo_eur"].sum()
    d1 = (c["id_contratto"].map(somma) - c["imponibile_listino_eur"]).abs().gt(0.01).sum()
    d2 = (c["imponibile_listino_eur"] * (1 - c["sconto_pct"]) - c["imponibile_eur"]).abs().gt(0.01).sum()
    print("contratti con righe != imponibile_listino:", d1, "| imponibile != listino*(1-sconto):", d2)

    rr = r.merge(c[["id_contratto", "edizione", "codice_stand", "sconto_pct"]], on="id_contratto").merge(p, on="codice_stand")
    print("\n[A03] Prezzo al m2 applicato per edizione/padiglione (listino 2026: 190/170/125):")
    print(rr[rr.codice_voce == "SPAZIO"].groupby(["edizione", "padiglione"])["prezzo_unitario_eur"].agg(["min", "max"]))

    titolo("[A02] Pagamenti: date mancanti, saldi oltre la fiera, acconto dopo saldo")
    print("acconto non pagato:", c["acconto_pagato_il"].isna().sum(), "| saldo non pagato:", c["saldo_pagato_il"].isna().sum())
    apertura = {2024: pd.Timestamp("2024-12-20"), 2025: pd.Timestamp("2025-12-19")}
    dopo = c[c["saldo_pagato_il"] > c["edizione"].map(apertura)]
    print("saldi pagati DOPO l'apertura della fiera:", len(dopo), "-> date:", dopo["saldo_pagato_il"].dt.date.unique())
    print("acconto pagato dopo il saldo:", (c["acconto_pagato_il"] > c["saldo_pagato_il"]).sum())

    titolo("[A04] Saturazione e ricavo per m2 (bozza: definizioni da concordare)")
    rr["netto"] = rr["importo_eur"] * (1 - rr["sconto_pct"])
    for ed in (2024, 2025):
        disp = p[p.attivo_dal <= ed]
        vend = c[c.edizione == ed].merge(p, on="codice_stand")
        g = pd.DataFrame({
            "stand_disp": disp.groupby("padiglione").size(),
            "stand_vend": vend.groupby("padiglione").size(),
            "mq_disp": disp.groupby("padiglione")["mq"].sum(),
            "mq_vend": vend.groupby("padiglione")["mq"].sum(),
            "ricavo": rr[rr.edizione == ed].groupby("padiglione")["netto"].sum(),
        })
        g.loc["TOT"] = g.sum()
        g["sat_mq_%"] = (g.mq_vend / g.mq_disp * 100).round(1)
        g["eur_mq_venduto"] = (g.ricavo / g.mq_vend).round(0)
        g["eur_mq_disponibile"] = (g.ricavo / g.mq_disp).round(0)
        print(f"\n{ed}\n", g.round(0).to_string())
    return x


# ---------------------------------------------------------------- pubblico
def pubblico():
    for anno in (2024, 2025):
        b, t = carica_biglietteria(anno), carica_tornelli(anno)
        titolo(f"BIGLIETTERIA E TORNELLI {anno}")
        print("biglietti:", len(b), "| ordini:", b["ID ordine"].nunique(), "| persone vendute:", b["persone"].sum())
        print("[A08] tipi biglietto:", sorted(b["Tipo biglietto"].unique()))
        print("[A05] varianti provincia:", b["Provincia"].nunique(), "| vuote:", (b["Provincia"] == "").sum())
        print("[A06] fascia eta vuota:", (b["Fascia eta titolare"] == "").sum())
        # i codici SCUOLA/STUDENTI non cambiano il prezzo, EARLY10 si' (-10%)
        print("[A07] prezzo medio per codice sconto (biglietto principale):")
        principale = b[b["Tipo biglietto"].isin(["Intero", "Giornaliero intero"])]
        print(principale.groupby("Codice sconto")["prezzo"].mean().round(2).to_dict())
        gratis = b[(b.prezzo == 0) & (b["Codice sconto"] != "")]
        print("      codici sconto su biglietti gratuiti:", len(gratis))

        noti = t["code"].isin(b["ID biglietto"])
        print("\nscansioni:", len(t), "| OK:", t.ok.sum(), "| KO:", (~t.ok).sum())
        print("[A11] codici sconosciuti (non venduti):", (~noti).sum(), "tutti KO:", t[~noti].ok.eq(False).all())
        primo_ok = t[t.ok].groupby("code")["ts"].min()
        ko_noti = t[~t.ok & noti]
        print("[A12] KO su biglietti validi:", len(ko_noti), "| di cui DOPO il primo ingresso valido:",
              (ko_noti["ts"] > ko_noti["code"].map(primo_ok)).sum())

        ok = t[t.ok].sort_values("ts").copy()
        ok["dt"] = ok.groupby("code")["ts"].diff().dt.total_seconds()
        persone = ok["code"].map(b.set_index("ID biglietto")["persone"])
        doppie = ok["dt"] < 10
        print("[A10] doppie letture (< 10 s stesso codice):", doppie.sum())
        dt_giorno = ok.groupby(["code", "giorno"])["ts"].diff().dt.total_seconds()
        rientri = ok[(persone == 1) & dt_giorno.ge(60)]
        print("      rientri nello stesso giorno di biglietti singoli (>= 60 s):", len(rientri))
        fam = ok[persone == 4].groupby(["code", "giorno"]).size()
        print("[A13] Family: scansioni per codice/giorno:", fam.value_counts().sort_index().to_dict())

        presenze = len(ok) - doppie.sum()
        print(f"\n>>> PRESENZE (OK - doppie letture) = {presenze}   <- brief: 45.700 (2024) / 54.600 (2025)")
        usati = ok["code"].nunique()
        print(f">>> biglietti usati almeno una volta = {usati}/{len(b)} = {usati / len(b):.1%}")
        print("ingressi per ora (locale):", ok[~doppie]["ts"].dt.hour.value_counts().sort_index().to_dict())
        print("ingressi per varco:", ok[~doppie]["gate"].value_counts().to_dict())


# ---------------------------------------------------------------- stand
def stand(x):
    c25 = x["Contratti"].query("edizione == 2025")
    v = pd.read_csv(RAW / "visite_stand_2025.csv", dtype={"scansioni": int})
    k = pd.read_csv(RAW / "contatti_stand_2025.csv", dtype=str, keep_default_na=False)

    titolo("VISITE AGLI STAND 2025")
    print("righe:", len(v), "| stand con scanner:", v.codice_stand.nunique(), "su", len(c25), "venduti")
    print("[A14] fasce orarie:", v["ora"].value_counts().sort_index().to_dict())
    print("      riga anomala:", v[v.ora == "08:00"].to_dict("records"))
    slot = v[v.ora != "08:00"].groupby("codice_stand").size()   # la riga A14 delle 08:00 non e' una fascia valida
    print("[A15] stand con ore mancanti (attese 30, senza la riga A14):", (slot < 30).sum())
    print("[A16] stand venduti senza visite:", len(set(c25.codice_stand) - set(v.codice_stand)))
    print("scansioni totali (esclusa 08:00):", v[v.ora != "08:00"].scansioni.sum())

    titolo("CONTATTI AGLI STAND 2025")
    print("contatti:", len(k), "| email distinte:", k.email.nunique(), "| stand:", k.codice_stand.nunique())
    print("[A18] minori (14-17):", (k.fascia_eta == "14-17").sum(), "con consenso marketing:",
          ((k.fascia_eta == "14-17") & (k.consenso_marketing == "SI")).sum())
    print("[A19] consenso vuoto:", (k.consenso_marketing == "").sum())
    m = k.merge(c25[["codice_stand", "id_espositore"]], on="codice_stand", suffixes=("", "_contratto"))
    print("coerenza stand/espositore con i contratti:", (m.id_espositore == m.id_espositore_contratto).all())

    titolo("Costo per contatto (bozza)")
    imp = c25.set_index("codice_stand")["imponibile_eur"]
    n = k.groupby("codice_stand").size()
    cpc = (imp / n).dropna()
    print(f"aggregato: {imp[n.index].sum() / n.sum():.1f} EUR/contatto | mediana per stand: {cpc.median():.1f}")


if __name__ == "__main__":
    x = commerciale()
    pubblico()
    stand(x)
