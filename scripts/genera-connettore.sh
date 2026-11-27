#!/usr/bin/env bash
# Rigenera la specifica del connettore personalizzato di Power Platform da api/openapi.yaml (F-19).
# Va lanciato a ogni modifica del contratto che tocca contratti, pagamenti, espositori o scansioni.
#
#   bash scripts/genera-connettore.sh             scrive powerplatform/connector/arcade-api.swagger.json
#   bash scripts/genera-connettore.sh controlla   errore se il file non e' allineato al contratto
#
# Serve solo Docker: lo script Python gira in un container con PyYAML.
set -euo pipefail
cd "$(dirname "$0")/.."
export MSYS_NO_PATHCONV=1

USCITA=powerplatform/connector/arcade-api.swagger.json
OPZIONE=""
[ "${1:-}" = "controlla" ] && OPZIONE="--controlla"

docker run --rm -v "$(pwd -W 2>/dev/null || pwd):/repo" -w /repo python:3.12.8-slim sh -c \
    "pip install -q --disable-pip-version-check --root-user-action=ignore pyyaml==6.0.2 \
     && python scripts/connettore/genera_swagger.py api/openapi.yaml $USCITA $OPZIONE"
