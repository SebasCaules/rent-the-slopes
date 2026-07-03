# Migración a REST + SPA — Índice maestro (entrega final)

> ⚠️ **SUPERSEDED (2026-07-02).** Este set se escribió con **14 preguntas abiertas** que la **consulta con el profe** ya resolvió. El set vigente y consolidado vive en [`../final/`](../final/README.md) (3 docs: contrato + backend + React). Estos planes quedan como **histórico**; **no seguir** sus decisiones de `PUT` (ahora siempre `PATCH`), `forwardOn404` sobre `/*` (ahora `/api/*` + precedencia de servlet) ni sus preguntas-abiertas. Reutilizables sin cambio: las deps/versiones, el patrón DTO/ExceptionMapper y el mapeo old→new de endpoints (reconciliado en [`../final/01-backend-rest-api.md`](../final/01-backend-rest-api.md)).

> Plan de la **entrega final** de PAW: migrar la webapp Spring MVC + JSP a una **API REST (Jersey/JAX-RS)** consumida por una **SPA**. Empezar por acá.
>
> **Regla de oro (cátedra):** Jersey reemplaza **solo la capa de controllers**. `services`, `persistence` (JPA/Hibernate), `models`, Spring Security (como motor de authz), `MessageSource` y las transacciones **no se tocan**.

---

## Documento de consulta (leer primero)

| Archivo | Qué es |
|---|---|
| [`API_DOCUMENTATION.md`](API_DOCUMENTATION.md) | **El contrato (prosa).** Modelo de recursos REST (mapeo de los ~70 endpoints actuales → REST), principios (verbos/status/content-negotiation/versionado), auth stateless, paginación `Link`, manejo de errores, DTOs, y las **14 preguntas abiertas para los profes** (§10). Es lo que se lleva a la consulta. |
| [`../swagger-ui/openapi.yaml`](../swagger-ui/openapi.yaml) | **La spec OpenAPI 3.0** de la API propuesta (42 paths · 59 operaciones · 42 schemas) — cubre el 100% de los endpoints de hoy. Derivada de `API_DOCUMENTATION.md §7`. Cargable en Swagger Editor / Swagger UI; los marcadores `Pn` marcan decisiones abiertas. Vive en la carpeta `../swagger-ui/`. |
| [`../swagger-ui/index.html`](../swagger-ui/index.html) + `swagger-ui-*.js/.css` | **Distribución oficial de Swagger UI** (`swagger-ui-dist@5.17.14`) apuntada a `openapi.yaml` (única edición: la `url` en `swagger-initializer.js`). Es el tool, no una página propia. Toda la página vive en `../swagger-ui/`. Abrir sirviendo la carpeta **padre** `rest-migration/` (así el link al documento de diseño, que vive en `../plans/`, resuelve): `cd 0_Plans/rest-migration && python3 -m http.server 9090` → `http://localhost:9090/swagger-ui/` (Swagger UI hace `fetch` del spec, así que necesita servirse — es su flujo estándar). Alternativa sin server: pegar `openapi.yaml` en editor.swagger.io. **End-state:** servirlo desde la webapp vía el webjar `org.webjars:swagger-ui` (parte de los planes 01/03). |

## Planes de ejecución (en orden de dependencia)

| # | Plan | Cubre | Depende de |
|---|---|---|---|
| 01 | [`01-infra-jersey-setup.md`](01-infra-jersey-setup.md) | Deps Jersey en el pom, `web.xml` (sacar `DispatcherServlet`, filtro de Jersey detrás de OEMIV + Security con `forwardOn404`), qué beans de `WebConfig` sobreviven, JSON provider (Jackson vs MOXy), coexistencia JSP↔API | — |
| 02 | [`02-auth-jwt-stateless.md`](02-auth-jwt-stateless.md) | Sesión → JWT stateless: `JwtTokenService`, filtro JWT, `WebAuthConfig` STATELESS, `POST /auth` (login) + `PUT /auth` (refresh), reuso de los 5 access handlers + `@PreAuthorize`, locale por `Accept-Language` | 01 |
| 03 | [`03-dtos-and-exception-mappers.md`](03-dtos-and-exception-mappers.md) | DTOs con factory `fromEntity(UriInfo,…)` + `self`, Bean Validation en el recurso (`jersey-bean-validation` + `ConstraintViolationMapper` localizado), `ExceptionMapper`s 1:1 del `GlobalExceptionHandler`, multipart | 01 |
| 04 | [`04-resource-rollout.md`](04-resource-rollout.md) | Rollout recurso-por-recurso en **5 olas** (auth/users → products → rents → mgmt/favorites → moderación/admin), esqueleto JAX-RS canónico, helper de paginación `Link`, decisión de transiciones de Rent | 01, 02, 03 |
| 05 | [`05-spa-frontend.md`](05-spa-frontend.md) | SPA (React+Vite / Angular), build + hosting desde el WAR (`frontend-maven-plugin`, file revving, `forwardOn404`), auth por token, routing, i18n, mapeo pantalla JSP → ruta | 02, 04 (la API) |

---

## Orden sugerido de trabajo

```
01 infra  →  02 auth  →  03 dtos/mappers  →  04 rollout (olas 0..4)  →  05 SPA
              └─────────────┴── se pueden solapar parcialmente ──┘
```

1. **Antes de codear: cerrar las preguntas de la §10 del `API_DOCUMENTATION.md` con los profes.** Varias (transiciones de estado, versionado, multipart, framework SPA, alcance) cambian el diseño de los planes 03/04/05.
2. Olas de migración (plan 04): empezar por los endpoints que **ya son JSON** (`/products/{id}/quote`, `/images/{id}`) como prueba de concepto del stack.

## Decisiones abiertas (resumen — detalle en `API_DOCUMENTATION.md` §10)

Versionado por media type · JWT refresh/revocación · paginación (`Link` vs `X-Total-Count`) · **transiciones de estado de Rent/Report (modelo A/B/C)** · mutaciones admin sobre users · HATEOAS · replicar producto · i18n en SPA · **framework SPA** · **multipart vs base64** · `/api` namespace · coexistencia vs big-bang · **alcance del final**.

## Fuentes (wiki)

`concepts/rest-api-jersey.md` · `concepts/spa-frontend.md` · `sources/clases-9-10-rest-jersey.md` · `sources/clase-8-spa-frontend.md` · `concepts/hibernate-jpa.md` (patrón 1+1) · `concepts/spring-security.md`. Síntesis transversal en `analyses/migracion-rest-spa-entrega-final.md`.
