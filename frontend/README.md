# `frontend` — SPA React de Rent The Slopes

Módulo Maven que contiene la **single-page application** de la entrega final. Consume la API REST
(`/api/*`) y se empaqueta dentro del WAR: `frontend-maven-plugin` instala Node, corre `npm ci` y
`npm run build` en la fase `prepare-package`, y `maven-war-plugin` copia `frontend/dist/` como
web resource del módulo `webapp`.

No se corre `mvn` acá directamente — el reactor lo hace desde la raíz. Para desarrollo usá
[`../run.sh`](../run.sh).

## Correrlo

```bash
../run.sh demo    # dev server con la API mockeada (MSW) — no necesita backend ni PostgreSQL
../run.sh dev     # dev server contra la API real en :8080
../run.sh check   # typecheck + lint + paridad i18n + tests
```

Equivalentes directos con npm:

| Script | Qué hace |
|---|---|
| `npm run dev` | Vite dev server en `:5173`; `/api` hace proxy a `:8080` |
| `npm run build` | `tsc -b` + `vite build` → `dist/` (con `base` = context-path del WAR) |
| `npm run preview` | Sirve el build de producción localmente |
| `npm run test` | Vitest (jsdom + Testing Library + MSW), una corrida |
| `npm run test:watch` | Vitest en modo watch |
| `npm run typecheck` | `tsc -b --noEmit` |
| `npm run lint` | oxlint |
| `npm run check:i18n` | Paridad es/en/fr + claves usadas vs definidas |

**Modo demo:** abrí `http://localhost:5173/?mock=1` para activar el service worker de MSW
(el flag queda en `localStorage['rts-mock']`); `?mock=0` lo apaga. Solo funciona en dev —
ni MSW ni las fixtures entran al bundle de producción.

## Estructura

| Carpeta | Contenido |
|---|---|
| `src/routes/` | 36 pantallas + `Layout`/`RouteFallback`/`RouteNotFound`, agrupadas por vertical (`auth`, `catalog`, `products`, `dashboard`, `admin`, …) |
| `src/components/` | 92 componentes compartidos, portados de los 54 custom tags JSP |
| `src/api/` | Cliente axios (interceptores 401 → refresh → retry), parser del header `Link`, `queryClient` |
| `src/auth/` | `tokenStore`, `AuthContext`, `ProtectedRoute`, flujo de token temporal |
| `src/hooks/` · `src/lib/` | Hooks y helpers de presentación |
| `src/i18n/locales/{es,en,fr}/` | Bundles por namespace, generados desde `messages*.properties` |
| `src/styles/` | Design system: `colors.css` + los CSS de la app + bootstrap por npm |
| `src/test/` | Setup de Vitest y handlers/fixtures de MSW |
| `scripts/check-i18n.mjs` | Chequeo de paridad i18n sin dependencias externas |

## Convenciones

- **Cero texto hardcodeado**: todo string visible sale de los 3 bundles i18n.
- **Estado en la URL**: filtros, paginación y tabs son query params — recargar cae en el mismo estado.
- **Sin lógica de negocio en componentes**: la decisión la toma la API; el componente renderiza.
- `base` del build es `/paw-2026a-10/` (context-path del WAR) y `/` en dev — ver `vite.config.ts`.
- Node mínimo **v22.12** (Vite 8); la versión que usa el build de Maven está en el pom padre
  (`frontend.node.version`).

Especificación pantalla por pantalla:
[`0_Plans/rest-migration/final/04-frontend-transfer-spec.md`](../0_Plans/rest-migration/final/04-frontend-transfer-spec.md).
Design system: [`0_Plans/rest-migration/final/03-frontend-design-system.md`](../0_Plans/rest-migration/final/03-frontend-design-system.md).
