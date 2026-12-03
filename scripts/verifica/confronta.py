"""Confronta cruscotto e portale (letti dall'API) con le viste mart (DIR-09). Lo lancia scripts/verifica-numeri.sh.

Su stdin arriva il JSON di valori_mart.sql. Solo libreria standard: nessun pacchetto da installare.
"""
import json
import os
import sys
import urllib.error
import urllib.request

API = os.environ["ARCADE_API"]
PASSWORD = os.environ["ARCADE_DEMO_PASSWORD"]


def chiama(percorso, token=None, corpo=None):
    intestazioni = {"Content-Type": "application/json", "Host": "localhost:8081"}
    if token:
        intestazioni["Authorization"] = "Bearer " + token
    dati = json.dumps(corpo).encode() if corpo else None
    with urllib.request.urlopen(urllib.request.Request(API + percorso, data=dati, headers=intestazioni), timeout=60) as r:
        if r.headers.get("X-Arcade-Esempio") == "true":
            sys.exit(f"{percorso} risponde con l'esempio del contratto, non con i dati veri.")
        return json.load(r)


def accedi(utente):
    return chiama("/auth/login", corpo={"username": utente, "password": PASSWORD})["token"]


class Controllo:
    """Conta i confronti di un gruppo e ricorda quelli che non tornano."""

    def __init__(self, nome):
        self.nome, self.fatti, self.diversi = nome, 0, []

    def uguale(self, cosa, pagina, vista):
        self.fatti += 1
        if pagina != vista:
            self.diversi.append(f"{cosa}: la pagina dice {pagina}, la vista {vista}")


def main():
    mart = json.load(sys.stdin)
    entrate = Controllo("Cruscotto: ingressi per giorno e padiglione")
    orari = Controllo("Cruscotto: ingressi per ora")
    presenza = Controllo("Cruscotto: presenza stimata")
    totale = Controllo("Cruscotto: somma dei giorni = presenze dell'edizione")
    portale = Controllo("Portale: visite e contatti di ogni espositore 2025")
    somme = Controllo("Portale: somma degli espositori = totali 2025")

    righe = mart["ingressi"]
    presenze_viste = {(p["data"], p["istante"], p["padiglione"]): p["presenza_stimata"] for p in mart["presenza"]}
    staff = accedi("staff.regia")
    per_edizione = {}
    for edizione, data in sorted({(r["edizione"], r["data"]) for r in righe}):
        del_giorno = [r for r in righe if r["data"] == data]
        riepilogo = chiama(f"/cruscotto/riepilogo?edizione={edizione}&data={data}", staff)
        oggi = riepilogo["ingressi_oggi"]["valore"]
        per_edizione[edizione] = per_edizione.get(edizione, 0) + oggi
        entrate.uguale(f"{data} totale", oggi, sum(r["ingressi"] for r in del_giorno))
        istante = riepilogo["presenza_stimata"]["istante"][:16]
        presenza.uguale(f"{data} {istante[11:]} totale", riepilogo["presenza_stimata"]["valore"],
                        presenze_viste.get((data, istante, "TOTALE")))
        for p in riepilogo["padiglioni"]:
            entrate.uguale(f"{data} {p['codice']}", p["ingressi_oggi"],
                           sum(r["ingressi"] for r in del_giorno if r["padiglione"] == p["codice"]))
            presenza.uguale(f"{data} {istante[11:]} {p['codice']}", p["presenza_stimata"],
                            presenze_viste.get((data, istante, p["codice"])))
        for o in chiama(f"/cruscotto/ingressi-orari?edizione={edizione}&data={data}", staff)["ore"]:
            vista = sum(r["ingressi"] for r in del_giorno if r["ora"] == o["ora"])
            orari.uguale(f"{data} ore {o['ora']}", o["oggi"] or 0, vista)

    for e in mart["edizioni"]:
        totale.uguale(str(e["edizione"]), per_edizione.get(e["edizione"], 0), e["presenze"])

    visite = raccolti = esportabili = con_scanner = 0
    for esp in mart["espositori"]:
        try:
            token = accedi(esp["codice"])
        except urllib.error.HTTPError as errore:
            sys.exit(f"Accesso di {esp['codice']} non riuscito ({errore.code}): lanciare scripts/crea-account-prova.sh")
        v = chiama("/portale/visite?edizione=2025", token)["totale"]
        c = chiama("/portale/contatti?edizione=2025", token)
        portale.uguale(f"{esp['codice']} visite", v, esp["visite"])
        portale.uguale(f"{esp['codice']} contatti raccolti", c["raccolti"], esp["raccolti"])
        portale.uguale(f"{esp['codice']} contatti esportabili", c["esportabili"], esp["esportabili"])
        visite += v or 0
        raccolti += c["raccolti"] or 0
        esportabili += c["esportabili"] or 0
        con_scanner += v is not None
    atteso = mart["stand_2025"]
    somme.uguale("visite", visite, atteso["visite"])
    somme.uguale("contatti raccolti", raccolti, atteso["contatti_raccolti"])
    somme.uguale("contatti esportabili", esportabili, atteso["contatti_esportabili"])
    somme.uguale("stand con scanner", con_scanner, atteso["stand_con_scanner"])

    controlli = [entrate, orari, presenza, totale, portale, somme]
    for c in controlli:
        esito = "ok" if not c.diversi else f"{len(c.diversi)} DIVERSI"
        print(f"{c.nome:<55} {c.fatti:>4} confronti  {esito}")
        for riga in c.diversi[:5]:
            print("    " + riga)

    print("\nDa cercare nel report Power BI (valori delle viste mart):")
    for e, v, p in zip(mart["edizioni"], mart["vendite"], mart["picco"]):
        print(f"  {e['edizione']}: presenze {e['presenze']} · biglietti {e['biglietti_venduti']} · "
              f"conversione {e['conversione_pct']}% · tentativi non validi {e['tentativi']} · "
              f"picco {p['picco']} ({p['data']} {p['ora']})")
        print(f"        espositori {v['espositori']} · ricavi {v['ricavo_eur']} € · spazio venduto {v['saturazione_mq_pct']}%")
    print(f"  2025: costo per contatto {atteso['costo_per_contatto']} € · contatti {atteso['contatti_raccolti']} · "
          f"visite {atteso['visite']}")

    if any(c.diversi for c in controlli):
        sys.exit("\nI numeri NON tornano.")
    print("\nI numeri di cruscotto e portale tornano con le viste mart.")


main()
