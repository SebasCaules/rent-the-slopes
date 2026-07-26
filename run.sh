#!/usr/bin/env bash
#
# run.sh — runner de la ENTREGA FINAL de Rent The Slopes (API REST + SPA React).
#
# Único punto de entrada para levantar, buildear y verificar el stack final.
# Lo legacy (Spring MVC + JSP) NO se corre desde acá: vive congelado en la rama
# `legacy-jsp`. Ver MIGRATION.md para el mapa de qué es legacy y qué es final.
#
#   ./run.sh help          # lista de comandos
#   ./run.sh doctor        # verifica que el entorno esté listo
#   ./run.sh dev           # SPA en modo desarrollo (necesita la API en :8080)
#   ./run.sh demo          # SPA sola, con la API mockeada (MSW) — sin backend
#   ./run.sh api           # WAR completo (API + SPA) en Jetty :8080
#
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
FRONTEND_DIR="${ROOT_DIR}/frontend"
WEBAPP_DIR="${ROOT_DIR}/webapp"
SWAGGER_SCRIPT="${ROOT_DIR}/0_Plans/rest-migration/run-swagger.sh"
PLAN_MAESTRO="${ROOT_DIR}/0_Plans/rest-migration/PLAN_MAESTRO.md"
APP_PROPS="${ROOT_DIR}/webapp/src/main/resources/application.properties"

# Puertos y versiones — deben coincidir con el pom padre y vite.config.ts.
API_PORT=8080          # jetty-maven-plugin (pom padre, pluginManagement)
DEV_PORT=5173          # vite dev server (default)
NODE_MIN_MAJOR=22      # Vite 8 exige node ^20.19 || >=22.12 (decisión N0-7)
NODE_MIN_MINOR=12
JAVA_RELEASE=21        # maven.compiler.release del pom padre

if [ -t 1 ]; then
  BOLD=$'\033[1m'; DIM=$'\033[2m'; RED=$'\033[31m'; GREEN=$'\033[32m'
  YELLOW=$'\033[33m'; BLUE=$'\033[34m'; RESET=$'\033[0m'
else
  BOLD=''; DIM=''; RED=''; GREEN=''; YELLOW=''; BLUE=''; RESET=''
fi

say()  { printf '%s\n' "${BOLD}${BLUE}==>${RESET} ${BOLD}$*${RESET}"; }
ok()   { printf '%s\n' "  ${GREEN}ok${RESET}   $*"; }
warn() { printf '%s\n' "  ${YELLOW}warn${RESET} $*"; }
fail() { printf '%s\n' "  ${RED}fail${RESET} $*"; }
die()  { printf '%s\n' "${RED}Error:${RESET} $*" >&2; exit 1; }

require_cmd() {
  command -v "$1" >/dev/null 2>&1 || die "falta '$1' en el PATH. $2"
}

require_node_modules() {
  if [ ! -d "${FRONTEND_DIR}/node_modules" ]; then
    die "frontend/node_modules no existe. Corré primero: ./run.sh install"
  fi
}

# ---------------------------------------------------------------- comandos ---

cmd_help() {
  cat <<EOF
${BOLD}run.sh${RESET} — runner de la entrega final (API REST + SPA React)

${BOLD}Uso:${RESET} ./run.sh <comando>

${BOLD}Entorno${RESET}
  doctor        Verifica toolchain (java ${JAVA_RELEASE}+, node ${NODE_MIN_MAJOR}.${NODE_MIN_MINOR}+, maven) y config local
  install       Instala dependencias: mvn install -DskipTests + npm ci en frontend/
  status        Estado del pipeline de migración (lee PLAN_MAESTRO.md)

${BOLD}Correr la app${RESET}
  dev           SPA en Vite dev server (:${DEV_PORT}); /api hace proxy a :${API_PORT}
  demo          SPA sola con la API mockeada por MSW — no necesita backend ni BD
  api           WAR completo (API + SPA) en Jetty :${API_PORT}
  swagger       Swagger UI con el contrato OpenAPI de la API

${BOLD}Build y verificación${RESET}
  build         mvn clean package — WAR con la SPA integrada
  test          Suite completa: backend (mvn test) + frontend (vitest)
  test:back     Solo tests Java (persistence + services)
  test:front    Solo tests de la SPA (vitest)
  check         Gate completo: typecheck + lint + paridad i18n + tests
  clean         Borra target/ de todos los módulos y frontend/dist

${BOLD}Ejemplos${RESET}
  ./run.sh demo                  # ver la SPA sin levantar backend ni PostgreSQL
  ./run.sh test:front -- Login   # pasa argumentos extra a vitest
  ./run.sh check                 # lo que hay que tener verde antes de commitear

${DIM}Lo legacy (Spring MVC + JSP) no se corre desde este script — ver MIGRATION.md.${RESET}
EOF
}

cmd_doctor() {
  local problems=0

  say "Toolchain"

  if command -v java >/dev/null 2>&1; then
    local java_major
    java_major="$(java -version 2>&1 | head -1 | sed -E 's/.*version "([0-9]+).*/\1/')"
    if [ "${java_major}" -ge "${JAVA_RELEASE}" ] 2>/dev/null; then
      ok "java ${java_major} (requiere ${JAVA_RELEASE}+)"
    else
      fail "java ${java_major} — el proyecto compila con release ${JAVA_RELEASE}"; problems=$((problems + 1))
    fi
  else
    fail "java no encontrado"; problems=$((problems + 1))
  fi

  if command -v mvn >/dev/null 2>&1; then
    ok "maven $(mvn -v 2>/dev/null | head -1 | awk '{print $3}')"
  else
    fail "maven no encontrado"; problems=$((problems + 1))
  fi

  if command -v node >/dev/null 2>&1; then
    local node_v node_major node_minor
    node_v="$(node -v)"; node_v="${node_v#v}"
    node_major="${node_v%%.*}"
    node_minor="$(printf '%s' "${node_v}" | cut -d. -f2)"
    if [ "${node_major}" -gt "${NODE_MIN_MAJOR}" ] 2>/dev/null \
       || { [ "${node_major}" -eq "${NODE_MIN_MAJOR}" ] && [ "${node_minor}" -ge "${NODE_MIN_MINOR}" ]; } 2>/dev/null; then
      ok "node v${node_v} (requiere v${NODE_MIN_MAJOR}.${NODE_MIN_MINOR}+ por Vite 8)"
    else
      fail "node v${node_v} — Vite 8 exige ^20.19 || >=${NODE_MIN_MAJOR}.${NODE_MIN_MINOR}"; problems=$((problems + 1))
    fi
  else
    fail "node no encontrado"; problems=$((problems + 1))
  fi

  command -v npm >/dev/null 2>&1 && ok "npm $(npm -v)" || { fail "npm no encontrado"; problems=$((problems + 1)); }

  say "Configuración local"

  if [ -f "${APP_PROPS}" ]; then
    ok "webapp/src/main/resources/application.properties presente"
  else
    warn "falta application.properties (gitignored, con credenciales) — ver docs/setup.md"
  fi

  if [ -d "${FRONTEND_DIR}/node_modules" ]; then
    ok "frontend/node_modules instalado"
  else
    warn "frontend/node_modules ausente — corré ./run.sh install"
  fi

  say "Resultado"
  if [ "${problems}" -eq 0 ]; then
    ok "entorno listo"
  else
    fail "${problems} problema(s) que hay que resolver antes de correr la app"
    return 1
  fi
}

cmd_install() {
  require_cmd mvn "Instalá Maven 3.9+."
  require_cmd npm "Instalá Node ${NODE_MIN_MAJOR}.${NODE_MIN_MINOR}+."

  say "Instalando módulos Maven (sin tests)"
  (cd "${ROOT_DIR}" && mvn install -DskipTests)

  say "Instalando dependencias npm de la SPA"
  (cd "${FRONTEND_DIR}" && npm ci)

  ok "listo — probá ./run.sh demo"
}

cmd_dev() {
  require_cmd npm "Instalá Node ${NODE_MIN_MAJOR}.${NODE_MIN_MINOR}+."
  require_node_modules

  say "Vite dev server — SPA en http://localhost:${DEV_PORT}"
  printf '%s\n' "${DIM}Las llamadas a /api hacen proxy a http://localhost:${API_PORT} (vite.config.ts)."
  printf '%s\n' "Necesitás el backend corriendo aparte: ./run.sh api en otra terminal."
  printf '%s\n\n' "Sin backend, usá ./run.sh demo (API mockeada).${RESET}"

  (cd "${FRONTEND_DIR}" && npm run dev -- "$@")
}

cmd_demo() {
  require_cmd npm "Instalá Node ${NODE_MIN_MAJOR}.${NODE_MIN_MINOR}+."
  require_node_modules

  say "Modo demo — SPA con la API mockeada (MSW), sin backend ni PostgreSQL"
  printf '%s\n' "${DIM}Abrí:${RESET} ${BOLD}http://localhost:${DEV_PORT}/?mock=1${RESET}"
  printf '%s\n' "${DIM}El flag queda guardado en localStorage['rts-mock']; para volver a la API real"
  printf '%s\n\n' "abrí http://localhost:${DEV_PORT}/?mock=0.${RESET}"

  (cd "${FRONTEND_DIR}" && npm run dev -- "$@")
}

cmd_api() {
  require_cmd mvn "Instalá Maven 3.9+."

  if [ ! -f "${APP_PROPS}" ]; then
    die "falta ${APP_PROPS} (credenciales de BD/SMTP). Ver docs/setup.md."
  fi

  say "Jetty — WAR completo (API + SPA) en http://localhost:${API_PORT}"
  printf '%s\n\n' "${DIM}Necesita PostgreSQL corriendo. Ctrl+C para frenar.${RESET}"

  (cd "${WEBAPP_DIR}" && mvn jetty:run "$@")
}

cmd_build() {
  require_cmd mvn "Instalá Maven 3.9+."

  say "mvn clean package — compila los 7 módulos y empaqueta la SPA en el WAR"
  (cd "${ROOT_DIR}" && mvn clean package "$@")

  local war="${WEBAPP_DIR}/target/webapp.war"
  [ -f "${war}" ] && ok "WAR: ${war}" || warn "no se encontró ${war}"
}

cmd_test_back() {
  require_cmd mvn "Instalá Maven 3.9+."
  say "Tests Java — persistence (HSQLDB) + services (Mockito)"
  (cd "${ROOT_DIR}" && mvn test "$@")
}

cmd_test_front() {
  require_cmd npm "Instalá Node ${NODE_MIN_MAJOR}.${NODE_MIN_MINOR}+."
  require_node_modules
  say "Tests de la SPA — vitest + Testing Library + MSW"
  (cd "${FRONTEND_DIR}" && npm run test -- "$@")
}

cmd_test() {
  cmd_test_back
  cmd_test_front
  ok "suite completa verde"
}

cmd_check() {
  require_cmd npm "Instalá Node ${NODE_MIN_MAJOR}.${NODE_MIN_MINOR}+."
  require_node_modules

  say "1/5 — typecheck de la SPA (tsc)"
  (cd "${FRONTEND_DIR}" && npm run typecheck)

  say "2/5 — lint de la SPA (oxlint)"
  (cd "${FRONTEND_DIR}" && npm run lint)

  say "3/5 — paridad i18n es/en/fr"
  (cd "${FRONTEND_DIR}" && npm run check:i18n)

  say "4/5 — tests de la SPA"
  (cd "${FRONTEND_DIR}" && npm run test)

  say "5/5 — tests del backend"
  (cd "${ROOT_DIR}" && mvn test)

  ok "todos los gates verdes"
}

cmd_swagger() {
  [ -x "${SWAGGER_SCRIPT}" ] || die "no se encontró ${SWAGGER_SCRIPT}"
  say "Swagger UI del contrato REST"
  "${SWAGGER_SCRIPT}" "$@"
}

cmd_clean() {
  require_cmd mvn "Instalá Maven 3.9+."
  say "mvn clean"
  (cd "${ROOT_DIR}" && mvn clean)
  say "Borrando frontend/dist"
  rm -rf "${FRONTEND_DIR}/dist"
  ok "limpio"
}

cmd_status() {
  [ -f "${PLAN_MAESTRO}" ] || die "no se encontró ${PLAN_MAESTRO}"

  say "Estado del pipeline de migración"

  local done_n todo_n
  done_n="$(grep -c '^- \[x\]' "${PLAN_MAESTRO}" || true)"
  todo_n="$(grep -c '^- \[ \]' "${PLAN_MAESTRO}" || true)"

  printf '  %-22s %s\n' "checkboxes tildados"   "${done_n}"
  printf '  %-22s %s\n' "checkboxes pendientes" "${todo_n}"
  printf '\n'
  printf '%s\n' "${DIM}(cuenta TODOS los checkboxes del maestro, no solo los pasos del runbook;"
  printf '%s\n' "el desglose por tramo está en su §2)${RESET}"
  printf '\n'
  printf '%s\n' "${DIM}Checklist: 0_Plans/rest-migration/PLAN_MAESTRO.md"
  printf '%s\n' "Runbook:   0_Plans/rest-migration/final/05-execution-runbook.md"
  printf '%s\n' "Mapa legacy/final: MIGRATION.md${RESET}"
}

# ------------------------------------------------------------------- main ---

main() {
  local cmd="${1:-help}"
  [ "$#" -gt 0 ] && shift || true

  case "${cmd}" in
    help|-h|--help)  cmd_help ;;
    doctor)          cmd_doctor ;;
    install)         cmd_install ;;
    dev)             cmd_dev "$@" ;;
    demo)            cmd_demo "$@" ;;
    api)             cmd_api "$@" ;;
    build)           cmd_build "$@" ;;
    test)            cmd_test ;;
    test:back|back)  cmd_test_back "$@" ;;
    test:front|front) cmd_test_front "$@" ;;
    check)           cmd_check ;;
    swagger)         cmd_swagger "$@" ;;
    clean)           cmd_clean ;;
    status)          cmd_status ;;
    *)
      printf '%s\n\n' "${RED}Comando desconocido:${RESET} ${cmd}"
      cmd_help
      exit 1
      ;;
  esac
}

main "$@"
