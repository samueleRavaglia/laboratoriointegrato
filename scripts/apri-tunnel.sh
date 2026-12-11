#!/usr/bin/env bash
# API raggiungibile da Power Platform (F-19): indirizzo HTTPS pubblico e fisso verso l'API avviata su questo PC,
# con un Dev Tunnel di Microsoft. Da Internet passano solo gli endpoint dei servizi con la chiave X-API-Key
# (api/gateway/nginx.conf): contratti, pagamenti, espositori, scansioni allo stand e letture ai varchi.
#
#   bash scripts/apri-tunnel.sh chiavi   propone chiavi nuove da copiare in .env (poi si riavvia l'API)
#   bash scripts/apri-tunnel.sh crea     una volta sola: crea il tunnel DEVTUNNEL_ID di .env, accesso anonimo
#   bash scripts/apri-tunnel.sh avvia    gateway + tunnel; resta in primo piano, Ctrl+C per chiudere
#   bash scripts/apri-tunnel.sh sempre   come avvia, ma aspetta Docker e riapre il tunnel se cade (sospensione,
#                                        rete): lo usa l'avvio automatico di Windows (scripts/avvio-automatico.ps1)
#   bash scripts/apri-tunnel.sh ferma    spegne il gateway
#
# Serve: docker compose up -d, l'API avviata (legge da sola .env, api/README.md) e la riga di comando devtunnel,
# con login fatto una volta: devtunnel user login -g -d (powerplatform/connector/README.md). Su Windows da Git Bash.
set -euo pipefail
cd "$(dirname "$0")/.."
export MSYS_NO_PATHCONV=1

ENV_FILE="${ENV_FILE:-.env}"   # un file diverso per la postazione della demo, se serve
[ -f "$ENV_FILE" ] && set -a && . "$ENV_FILE" && set +a
PORTA="${GATEWAY_PORT:-8082}"
TUNNEL="${DEVTUNNEL_ID:-}"
compose() { docker compose --profile tunnel "$@"; }
chiave_nuova() { od -An -tx1 -N24 /dev/urandom | tr -d ' \n'; }

serve_devtunnel() {
    # Un terminale aperto prima di "winget install" non ha ancora la cartella di winget nel PATH
    if ! command -v devtunnel >/dev/null 2>&1 && [ -n "${LOCALAPPDATA:-}" ]; then
        local links
        links="$(cygpath -u "$LOCALAPPDATA" 2>/dev/null || echo "$LOCALAPPDATA")/Microsoft/WinGet/Links"
        [ -x "$links/devtunnel.exe" ] && PATH="$links:$PATH"
    fi
    command -v devtunnel >/dev/null 2>&1 \
        || { echo "Manca la riga di comando devtunnel: winget install Microsoft.devtunnel, poi devtunnel user login -g -d"; exit 1; }
    [ -n "$TUNNEL" ] \
        || { echo "Manca DEVTUNNEL_ID in .env: un nome tuo, per esempio arcade-cognome (minuscole, numeri e trattini)"; exit 1; }
}

# Le chiavi di .env.example sono nel repository: con il tunnel aperto chiunque le userebbe.
controlla_chiave() {
    local nome="$1" valore="${!1:-}"
    if [ -z "$valore" ]; then
        echo "Manca $nome in .env: il servizio non potrebbe entrare."; return 1
    fi
    if [[ "$valore" == sviluppo-* ]] || [ "${#valore}" -lt 32 ]; then
        echo "$nome e' quella di sviluppo o e' troppo corta (meno di 32 caratteri): con il tunnel aperto e' indovinabile."
        return 1
    fi
}

case "${1:-}" in
    chiavi)
        echo "Copia in .env, poi riavvia l'API e passa le chiavi a chi crea le connessioni in Power Platform:"
        echo "ARCADE_API_KEY_POWER_AUTOMATE=$(chiave_nuova)"
        echo "ARCADE_API_KEY_APP_SCANNER=$(chiave_nuova)"
        echo "ARCADE_API_KEY_TORNELLI=$(chiave_nuova)"
        exit 0
        ;;
    crea)
        serve_devtunnel
        # Accesso anonimo: Power Platform non ha un account Microsoft da presentare al tunnel. Protegge la chiave
        # X-API-Key dell'API, e il gateway lascia passare solo gli endpoint dei servizi.
        devtunnel create "$TUNNEL" --allow-anonymous
        devtunnel port create "$TUNNEL" --port-number "$PORTA"
        echo "Tunnel $TUNNEL pronto. Ora: bash scripts/apri-tunnel.sh avvia"
        exit 0
        ;;
    ferma)
        compose stop gateway >/dev/null 2>&1 || true
        compose rm -f gateway >/dev/null 2>&1 || true
        echo "Gateway spento: anche con il tunnel aperto, da Internet l'API non risponde."
        exit 0
        ;;
    avvia|sempre) ;;
    *)
        sed -n '2,15p' "$0" | sed 's/^# \{0,1\}//'
        exit 2
        ;;
esac

serve_devtunnel
errori=0
controlla_chiave ARCADE_API_KEY_POWER_AUTOMATE || errori=1
controlla_chiave ARCADE_API_KEY_APP_SCANNER || errori=1
controlla_chiave ARCADE_API_KEY_TORNELLI || errori=1
if [ "$errori" = 1 ]; then
    echo "Genera chiavi nuove con: bash scripts/apri-tunnel.sh chiavi  (poi riavvia l'API)"
    exit 1
fi

ora() { date '+%Y-%m-%d %H:%M:%S'; }

if [ "${1:-}" = sempre ]; then
    # Avvio automatico: Docker Desktop puo' partire dopo questo script, e il tunnel cade se il PC va in
    # sospensione. Si aspetta l'API, si avvia il gateway, si apre il tunnel; se il tunnel si chiude, si riprova.
    while true; do
        until curl -sf http://localhost:8080/api/health >/dev/null; do sleep 15; done
        compose up -d gateway >/dev/null 2>&1 || { sleep 15; continue; }
        if ! devtunnel user show 2>/dev/null | grep -qi "^logged in as"; then
            echo "$(ora) Login di devtunnel scaduto o assente: in un terminale, devtunnel user login -g -d. Riprovo tra 5 minuti."
            sleep 300; continue
        fi
        echo "$(ora) Apro il tunnel $TUNNEL verso il gateway su http://localhost:$PORTA."
        devtunnel host "$TUNNEL" || true
        echo "$(ora) Tunnel chiuso. Riprovo tra 15 secondi."
        sleep 15
    done
fi

curl -sf http://localhost:8080/api/health >/dev/null \
    || { echo "L'API non risponde su http://localhost:8080: avviala prima (api/README.md)."; exit 1; }

compose up -d gateway >/dev/null 2>&1
for _ in $(seq 1 20); do
    curl -sf "http://localhost:$PORTA/api/health" >/dev/null && break
    sleep 1
done
curl -sf "http://localhost:$PORTA/api/health" >/dev/null \
    || { echo "Il gateway non raggiunge l'API: guarda docker compose --profile tunnel logs gateway"; exit 1; }

cat <<EOF
Gateway pronto su http://localhost:$PORTA: da Internet solo gli endpoint dei servizi.
Apro il tunnel $TUNNEL. L'indirizzo e' quello di "Connect via browser" qui sotto, sempre lo stesso:
nel connettore personalizzato va come Host, senza https://, con URL di base /api.
Ctrl+C chiude il tunnel; poi: bash scripts/apri-tunnel.sh ferma
EOF
exec devtunnel host "$TUNNEL"
