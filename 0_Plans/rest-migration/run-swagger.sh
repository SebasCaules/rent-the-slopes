#!/usr/bin/env bash
#
# Levanta un servidor estático local y abre la Swagger UI de la API REST propuesta.
#
# Sirve la carpeta rest-migration/ (NO solo swagger-ui/) a propósito: así los links
# relativos a los documentos de diseño de final/ resuelven. Swagger UI hace fetch
# del openapi.yaml, por eso necesita servirse (no anda con doble-clic file://).
#
# Uso (o su atajo desde la raíz: ./run.sh swagger):
#   ./run-swagger.sh            # puerto 9090
#   ./run-swagger.sh 8081       # puerto custom
#   PAW_NO_OPEN=1 ./run-swagger.sh   # no abre el navegador (solo sirve)
#
set -euo pipefail

PORT="${1:-9090}"
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
URL="http://localhost:${PORT}/swagger-ui/"

command -v python3 >/dev/null 2>&1 || { echo "Error: falta python3."; exit 1; }

if lsof -ti "tcp:${PORT}" >/dev/null 2>&1; then
  echo "Error: el puerto ${PORT} ya está en uso. Probá: $0 <otro-puerto>"
  exit 1
fi

echo "Sirviendo: ${SCRIPT_DIR}"
echo "Swagger UI: ${URL}"
echo "(Ctrl+C para detener)"

python3 -m http.server "${PORT}" --bind 127.0.0.1 --directory "${SCRIPT_DIR}" >/dev/null 2>&1 &
SRV_PID=$!
trap 'kill "${SRV_PID}" 2>/dev/null || true; echo; echo "Server detenido."; exit 0' INT TERM

# Esperar a que el server responda y recién ahí abrir el navegador.
for _ in $(seq 1 30); do
  if curl -fsS -o /dev/null "http://127.0.0.1:${PORT}/swagger-ui/index.html" 2>/dev/null; then
    break
  fi
  sleep 0.3
done

if [ -z "${PAW_NO_OPEN:-}" ]; then
  if command -v open >/dev/null 2>&1; then open "${URL}"          # macOS
  elif command -v xdg-open >/dev/null 2>&1; then xdg-open "${URL}" # Linux
  fi
fi

wait "${SRV_PID}"
