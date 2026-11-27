"""Genera la specifica del connettore personalizzato di Power Platform (F-19) da api/openapi.yaml.

L'import di un connettore personalizzato accetta OpenAPI 2.0 (Swagger), il contratto e' in OpenAPI 3.0: questo script
prende solo le operazioni dei servizi (x-ruoli SERVIZIO_POWER_AUTOMATE e SERVIZIO_APP_SCANNER, piu' /health) e le
converte. Il contratto resta l'unica fonte: il file generato non si modifica a mano.

    python genera_swagger.py <openapi.yaml> <uscita.json> [--controlla]

Con --controlla non scrive nulla e termina con errore se il file esistente non e' allineato al contratto.
Lo lancia scripts/genera-connettore.sh, in un container Python (serve PyYAML).
"""
import copy
import json
import sys

import yaml

SERVIZI = {"SERVIZIO_POWER_AUTOMATE", "SERVIZIO_APP_SCANNER"}
SEMPRE = {("/health", "get")}
METODI = ("get", "post", "put", "patch", "delete")
CAMPI_PARAMETRO = ("type", "format", "pattern", "enum", "minimum", "maximum", "default", "minLength", "maxLength")
HOST_SEGNAPOSTO = "api.esempio.invalid"   # si cambia nel connettore con l'indirizzo del tunnel


class Convertitore:
    def __init__(self, spec):
        self.spec = spec
        self.schemi = spec["components"]["schemas"]
        self.usati = []

    def _riferito(self, s):
        """Lo schema puntato da un $ref locale, oppure lo schema stesso."""
        if "$ref" in s:
            return copy.deepcopy(self.schemi[s["$ref"].split("/")[-1]])
        return s

    def appiattisci(self, s):
        """allOf -> un solo oggetto: Power Platform legge male allOf, e qui serve solo a unire schemi."""
        if "allOf" not in s:
            return s
        unito = {}
        for parte in s["allOf"]:
            _unisci(unito, self.appiattisci(self._riferito(parte)))
        _unisci(unito, {k: v for k, v in s.items() if k != "allOf"})
        return unito

    def schema(self, s):
        s = self.appiattisci(s)
        if "$ref" in s:
            nome = s["$ref"].split("/")[-1]
            if nome not in self.usati:
                self.usati.append(nome)
            return {"$ref": "#/definitions/" + nome}
        if "oneOf" in s or "anyOf" in s:
            raise ValueError("oneOf/anyOf non esistono in OpenAPI 2.0: " + json.dumps(s, ensure_ascii=False)[:200])
        uscita = {}
        for chiave, valore in s.items():
            if chiave == "nullable":
                if valore:
                    uscita["x-nullable"] = True
            elif chiave == "properties":
                uscita[chiave] = {nome: self.schema(p) for nome, p in valore.items()}
            elif chiave == "items" or (chiave == "additionalProperties" and isinstance(valore, dict)):
                uscita[chiave] = self.schema(valore)
            else:
                uscita[chiave] = valore
        return uscita

    def definizioni(self):
        definizioni, fatti = {}, 0
        while fatti < len(self.usati):           # uno schema puo' aggiungerne altri
            nome = self.usati[fatti]
            definizioni[nome] = self.schema(self.schemi[nome])
            fatti += 1
        return dict(sorted(definizioni.items()))

    def parametro(self, p):
        if "$ref" in p:
            p = self.spec["components"]["parameters"][p["$ref"].split("/")[-1]]
        uscita = {k: p[k] for k in ("name", "in", "description") if k in p}
        uscita["required"] = True if p["in"] == "path" else bool(p.get("required", False))
        schema = self.appiattisci(self._riferito(p.get("schema", {"type": "string"})))
        uscita.update({k: schema[k] for k in CAMPI_PARAMETRO if k in schema})
        return uscita

    def risposta(self, r):
        if "$ref" in r:
            r = self.spec["components"]["responses"][r["$ref"].split("/")[-1]]
        uscita = {"description": r.get("description", "")}
        for tipo in ("application/json", "application/problem+json"):
            contenuto = r.get("content", {}).get(tipo)
            if contenuto and "schema" in contenuto:
                uscita["schema"] = self.schema(contenuto["schema"])
                break
        intestazioni = r.get("headers", {})
        if intestazioni:
            uscita["headers"] = {
                nome: {"type": h.get("schema", {}).get("type", "string"), "description": h.get("description", "")}
                for nome, h in intestazioni.items()}
        return uscita

    def operazione(self, op):
        uscita = {k: op[k] for k in ("tags", "operationId", "summary", "description") if k in op}
        parametri = [self.parametro(p) for p in op.get("parameters", [])]
        corpo = op.get("requestBody")
        if corpo:
            uscita["consumes"] = ["application/json"]
            parametri.append({
                "name": "body",
                "in": "body",
                "required": bool(corpo.get("required", False)),
                "schema": self.schema(corpo["content"]["application/json"]["schema"]),
            })
        if parametri:
            uscita["parameters"] = parametri
        uscita["produces"] = ["application/json", "application/problem+json"]
        uscita["responses"] = {str(codice): self.risposta(r) for codice, r in op["responses"].items()}
        uscita["security"] = [] if op.get("security") == [] else [{"apiKeyAuth": []}]
        return uscita


def _unisci(a, b):
    for chiave, valore in b.items():
        if chiave == "properties":
            a.setdefault("properties", {}).update(valore)
        elif chiave == "required":
            a["required"] = a.get("required", []) + [v for v in valore if v not in a.get("required", [])]
        else:
            a[chiave] = valore


def genera(spec):
    conv = Convertitore(spec)
    percorsi = {}
    for percorso, voce in spec["paths"].items():
        for metodo in METODI:
            op = voce.get(metodo)
            if op is None:
                continue
            if set(op.get("x-ruoli", [])) & SERVIZI or (percorso, metodo) in SEMPRE:
                percorsi.setdefault(percorso, {})[metodo] = conv.operazione(op)
    return {
        "swagger": "2.0",
        "info": {
            "title": "ARCADE Milano API",
            "version": str(spec["info"]["version"]),
            "description": ("Endpoint dei servizi per Power Automate e per l'app di scansione (F-19). "
                            "Generato da api/openapi.yaml con scripts/genera-connettore.sh: non modificare a mano."),
        },
        "host": HOST_SEGNAPOSTO,
        "basePath": "/api",
        "schemes": ["https"],
        "consumes": ["application/json"],
        "produces": ["application/json"],
        "securityDefinitions": {
            "apiKeyAuth": {
                "type": "apiKey",
                "in": "header",
                "name": "X-API-Key",
                "description": "Chiave del servizio (Power Automate o app di scansione): sta nella connessione, mai nel repository",
            }
        },
        "paths": percorsi,
        "definitions": conv.definizioni(),
    }


def main(argv):
    if len(argv) not in (3, 4) or (len(argv) == 4 and argv[3] != "--controlla"):
        print(__doc__)
        return 2
    with open(argv[1], encoding="utf-8") as f:
        testo = json.dumps(genera(yaml.safe_load(f)), ensure_ascii=False, indent=2) + "\n"
    if len(argv) == 4:
        try:
            with open(argv[2], encoding="utf-8") as f:
                attuale = f.read()
        except FileNotFoundError:
            attuale = ""
        if attuale != testo:
            print(argv[2] + " non e' allineato a " + argv[1] + ": rigeneralo con bash scripts/genera-connettore.sh")
            return 1
        print(argv[2] + " allineato al contratto.")
        return 0
    with open(argv[2], "w", encoding="utf-8", newline="\n") as f:
        f.write(testo)
    operazioni = sum(len(v) for v in genera(yaml.safe_load(open(argv[1], encoding="utf-8")))["paths"].values())
    print("Scritto " + argv[2] + ": " + str(operazioni) + " operazioni.")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
