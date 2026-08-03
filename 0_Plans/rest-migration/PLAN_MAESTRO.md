# PLAN MAESTRO — Entrega final: API REST (Jersey) + SPA React

> **Este es el único documento que hay que abrir para saber qué falta.** Consolida los 12 planes de
> `0_Plans/rest-migration/` en un checklist único con las guidelines duras inline y el detalle por link.
>
> Escrito 2026-07-26 sobre verificación empírica del repo (`main` @ `d6738b13`), no sobre lo que afirman
> los docs. Reemplaza a `final/README.md` (índice del set) y a `final/EXEC_STATE.md` (estado vivo), ambos
> archivados en [`legacy-plans/rest-migration/final-superseded/`](../legacy-plans/rest-migration/final-superseded/).

---

## Índice

| § | Sección |
|---|---|
| [R](#resumen--los-95-pasos-de-un-vistazo) | **Resumen — los 95 pasos de un vistazo** |
| [0](#0-cómo-usar-este-documento) | Cómo usar este documento |
| [1](#1-estado-real-verificado-2026-07-26) | Estado real verificado |
| [2](#2-checklist-maestro--resumen) | Checklist maestro — resumen |
| [3](#3-guidelines-duras--el-contrato-rest) | Guidelines duras — el contrato REST |
| [4](#4-guidelines-duras--capas-y-proyecto) | Guidelines duras — capas y proyecto |
| [5](#5-guidelines-operativas-de-sesión) | Guidelines operativas de sesión |
| [6](#6-tramo-a--backend-infra-b0--b1--b2--27-pasos) | **Tramo A** — Backend infra (B0 · B1 · B2) |
| [7](#7-tramo-b--rollout-de-recursos-por-ola-b30b33--41-pasos) | **Tramo B** — Rollout de recursos por ola (B3.0–B3.3) |
| [8](#8-tramo-c--desbloqueo-del-frontend-y-check-real-por-ola) | **Tramo C** — Desbloqueo del frontend y CHECK-real |
| [9](#9-tramo-d--fin1-purga-mvcjsp-y-war-final) | **Tramo D** — FIN.1: purga MVC/JSP y WAR final |
| [10](#10-tramo-e--despliegue-y-entrega) | **Tramo E** — Despliegue y entrega |
| [11](#11-agujeros-declarados-h-01h-14) | Agujeros declarados (H-01..H-14) |
| [12](#12-deuda-abierta-y-fixes-sugeridos) | Deuda abierta y fixes sugeridos |
| [13](#13-gates-y-comandos) | Gates y comandos |
| [14](#14-lo-ya-hecho-histórico-con-trazabilidad) | Lo ya hecho (histórico con trazabilidad) |
| [15](#15-decisiones-tomadas-en-ejecución) | Decisiones tomadas en ejecución |
| [16](#16-mapa-de-documentos-del-set) | Mapa de documentos del set |
| [17](#17-defensa) | Defensa |
| [18](#18-conflictos-entre-docs-detectados-el-2026-07-26) | Conflictos entre docs detectados |
| [19](#19-bitácora-del-maestro) | Bitácora del maestro |

---

## Resumen — los 95 pasos de un vistazo

Ruta única: **A → B → C → D → E**. Cada tramo es precondición dura del siguiente. El backend REST está en 0 %
y la SPA está terminada contra mocks, así que todo lo pendiente es backend, más los pasos de SPA que dependen
de él, la purga y el despliegue. El primer paso pendiente es siempre el primer checkbox sin tildar de [§6](#6-tramo-a--backend-infra-b0--b1--b2--27-pasos).

| Bloque | Pasos | Qué hace y por qué | Qué toca |
|---|---|---|---|
| **B0** — Infra Jersey ([§6](#b0--infra-jersey-8)) | 8 | Monta JAX-RS bajo `/api/*`, detrás de Spring Security y sin tocar el `DispatcherServlet`: las dos superficies conviven mientras dura la migración. Un `PingResource` prueba el cableado antes de escribir un recurso de negocio. | `pom.xml` · `webapp/pom.xml` · `webapp/.../api/` (nuevo: `JerseyConfig`, `ObjectMapperContextResolver`, `PingResource`) · `WebConfig` (`@ComponentScan`) · `web.xml` (filtro `/api/*`) · `WebAuthConfig` |
| **B1** — Auth JWT stateless ([§6](#b1--auth-jwt-stateless-7)) | 7 | Cambia la sesión por JWT: `POST /api/auth` con Basic devuelve access+refresh en headers de response, y un filtro rehidrata la identidad en cada request. Sin identidad transportada no se puede autorizar ningún recurso. | `webapp/.../auth/` (`JwtTokenService`, `JwtAuthenticationFilter`, `DisabledReasonResolver`; muere `LoginFailureHandler`) · `WebAuthConfig` (STATELESS; caen `formLogin`/`rememberMe`/`logout`/`ignoring()`) · `application.properties` + `.example` · `api/AuthResource` |
| **B2** — DTOs, mappers y paginación ([§6](#b2--dtos-mappers-y-paginación-12)) | 12 | Construye el vocabulario que todo el rollout reusa: 24 `ExceptionMapper` traducen las excepciones de dominio a status HTTP (así ningún recurso lleva try/catch), `PaginationLinks` traduce `Page<T>` a header `Link` + `X-Total-Count`, `ErrorDto` y `@PATCH` fijan el formato de error y el verbo de edición. | `webapp/.../api/dto/ErrorDto` · `api/mapper/` (24 clases: 404, 403, 409×11, 400, 410×3, 413, 500, `ConstraintViolationMapper`) · `api/provider/` (`@PATCH`, `PaginationLinks`) · borra 2 excepciones muertas |
| **Ola 0** — users + tokens + images ([§7](#ola-0--users--tokens--images-8)) | 8 | Identidad y binarios: registro, listado y `PATCH` por rol, la rama unificada de token temporal (reset/verify/reactivate) y las imágenes con ETag. Es la base de todo: sin usuario ni imagen no hay producto ni reserva. | `api/UserResource` · `api/ImageResource` + sus DTOs · `auth/UserAccessHandler` (6º access handler, nuevo) · `buildResetUrl`/`buildVerifyUrl` (agregan `&email=`) |
| **Ola 1** — products y satélites ([§7](#ola-1--products-y-satélites-13)) | 13 | El grueso del dominio y de las pantallas: catálogo con filtros, detalle, publicar/editar/replicar, cotización, disponibilidad, estadísticas, pausas, imágenes N-N, favoritos, pickup spots e historial. | `api/ProductResource` · `api/FavoriteResource` · `api/PickupSpotResource` + DTOs |
| **Ola 2** — rents + reviews ([§7](#ola-2--rents--reviews-9)) | 9 | El ciclo de reserva completo — crear, responder, pagar, devolver — colapsado en un solo `PATCH /rents/{id}` en vez de las 7 acciones POST del MVC, más reviews y el reply del provider. | `api/RentResource` · `api/ReviewResource` + DTOs · 2 de los 3 cambios de servicio permitidos (`RentService.initiatePayment` overload, `ReviewService.findById`) |
| **Ola 3** — moderación + locations + admin-actions ([§7](#ola-3--moderación--locations--admin-actions-11)) | 11 | Cierra el rollout: reportes con payload por rol, conversación admin↔provider, resolución con guard de conflicto de interés, locations y la auditoría de acciones admin. A partir de acá la API cubre las 36 pantallas. | `api/ReportResource` · `api/LocationResource` · `api/AdminActionsResource` + DTOs |
| **Tramo C** — desbloqueo del frontend ([§8](#8-tramo-c--desbloqueo-del-frontend-y-check-real-por-ola)) | 7 | La SPA nunca corrió contra la API real, solo contra MSW: un `CHECK-real` por ola la valida con el backend puesto. Después `S-E.1` saca el `DispatcherServlet` y deja el catch-all a `index.html` — con eso muere la demo JSP, por eso no va antes de `B3.3.CHECK`. | `web.xml` (queda: Jersey `/api/*` → default servlet `/assets/*` → catch-all) · headers de cache del WAR · ajustes puntuales en `frontend/src/` |
| **Tramo D** — FIN.1, purga ([§9](#9-tramo-d--fin1-purga-mvcjsp-y-war-final)) | 9 | Borrado único y planificado de las 15 rutas del MVC/JSP, con preview obligatorio por path. Se hace recién acá porque hasta `S-E.CHECK` el JSP es la única superficie que responde. | Borra `WEB-INF/views/`, `WEB-INF/tags/`, `paw-functions.tld`, `controller/`, `form/`, `interceptor/`, `onboarding/`, `dto/`, `assets/js/`, `css/`, `assets/images/` · purga parcial de `validation/` y `util/` · **edita** (no borra) `WebConfig.java` |
| **Tramo E** — despliegue y entrega ([§10](#10-tramo-e--despliegue-y-entrega)) | 11 | Lo que ningún doc del set cubría y sin lo cual la entrega no existe fuera de la máquina de desarrollo: secreto JWT del server, context-path vs `base` de Vite, MSW fuera del bundle, logs, datos de demo, spec y guion de defensa. | `application.properties` del server · `docs/setup.md` · `swagger-ui/openapi.yaml` · seed de demo · guion de defensa |

**Corte mínimo demostrable:** hasta el final del Tramo B con las 4 olas — auth + catálogo + reserva + moderación
(`00 §12 P14`). Los 78 pasos ya cerrados (Fase 0, andamiaje SPA, las 36 pantallas, i18n, cache, tests y las dos
auditorías) están en [§14](#14-lo-ya-hecho-histórico-con-trazabilidad).

---

## 0. Cómo usar este documento

**Regla de autoridad.** Ante conflicto, este orden:

1. **`PLAN_MAESTRO.md`** (este doc) — qué falta, en qué orden, bajo qué reglas, y **cuál es el estado**.
2. **[`final/00-decisiones-y-convenciones.md`](final/00-decisiones-y-convenciones.md)** — el contrato REST (SSOT). Si el maestro y `00` discrepan sobre una regla, manda `00` y se corrige el maestro.
3. **[`final/05-execution-runbook.md`](final/05-execution-runbook.md)** — el texto literal de cada paso (touches / qué hacer / done-test / rollback). El maestro comprime; `05` es el original.
4. **[`final/01`](final/01-backend-rest-api.md) §5** (endpoints), **[`final/04`](final/04-frontend-transfer-spec.md)** (pantallas y decisiones D-nn), **[`final/03`](final/03-frontend-design-system.md)** (design system) — referencia que citan los pasos.

**El estado vive acá y solo acá.** Los checkboxes de este documento son el único registro de qué está hecho.
`final/EXEC_STATE.md` quedó archivado: no se actualiza más. Al cerrar un paso se tilda su checkbox y se anota
el commit al lado. No se abre un segundo ledger.

**Cómo se lee un paso pendiente:**

```
- [ ] **B0.1 — Deps Jersey en el pom padre** · toca `pom.xml`
      `mvn help:evaluate -Dexpression=jersey.version -q -DforceStdout` → 2.43
```

La primera línea es qué hacer y qué archivos toca; la segunda es el **done-test** — el comando que decide si
el paso está cerrado. **No se avanza con un done-test rojo.**

**Las 5 reglas de ejecución del runbook siguen vigentes:**

1. No avances con un done-test rojo. Se arregla el paso actual; nunca "a ver si se arregla solo".
2. Respetá las dependencias. Dentro de una fase, el orden numérico es el orden de ejecución.
3. No re-decidas: si algo contradice a `00`/`01`/`04`, ganan esos docs; anotalo y seguí con lo que dicen.
4. `mvn test` (services + persistence) debe seguir verde tras cada fase backend — esa capa no se toca.
5. Los pasos de pantalla citan su sección de `04` y los componentes de `03 §4`: leer esa sección completa antes del primer archivo.

---

## 1. Estado real verificado (2026-07-26)

Verificado con `grep`/`ls`/`git`/`mvn`/`vitest` sobre `main` @ `d6738b13`. **No** copiado de los docs — varios
de ellos tienen números viejos (ver [§18](#18-conflictos-entre-docs-detectados-el-2026-07-26)).

| Área | Estado real | Evidencia |
|---|---|---|
| **Backend REST** | **0 %.** No existe `webapp/.../webapp/api/`; cero hits de `jersey`/`jjwt` en los 8 `pom.xml` (padre + 7 módulos); no existen `JerseyConfig` ni `JwtTokenService`; `DispatcherServlet` sigue mapeado a `/` (2 ocurrencias en `web.xml`) | `ls webapp/src/main/java/ar/edu/itba/paw/webapp/api/` → no existe |
| **SPA React** | **Completa y verde.** 36 rutas + catch-all, 94 componentes, 41 namespaces i18n ×3 locales, 122 archivos de test | `frontend/src/App.tsx` |
| **Tests frontend** | **1058/1058 en 122 archivos** (no 996/119 como dicen `MIGRATION.md` y el veredicto F7) | `cd frontend && npx vitest run` |
| **Tests backend** | **1116 casos verdes en 35 clases** (persistence 524 · services 592), 0 en `webapp/`/`models/` | `mvn test -pl persistence,services` |
| **Typecheck / lint / i18n** | `tsc -b --noEmit` verde · `oxlint` 0 errores (11 warnings preexistentes) · `check:i18n` sin gaps ×3 | `npm run check:i18n` |
| **WAR** | `webapp/pom.xml` **ya empaqueta** `../frontend/dist` (`S-A.3` cerrado). Pero como `web.xml` sigue mapeando `DispatcherServlet` a `/`, **el `index.html` del SPA no se sirve**: el WAR contiene las dos superficies y hoy solo responde la vieja | `unzip -l webapp/target/webapp.war` |
| **Legacy vivo** | 44 JSP en 19 carpetas · 54 tags · 35 controllers (97 métodos mapeados) · 45 forms · 71 clases de validación · 3 view-DTOs · 29 CSS · 14 JS | `find`/`ls` |
| **Dominio** | 60 migraciones Flyway · 26 excepciones · 5 access handlers (`Image`, `PickupSpot`, `Product`, `Rent`, `Report`) · 10 clases en `auth/` | intactos, no se tocan |
| **git** | Rama actual **`main`**. **La rama `rest-migration` NO existe** (se pusheó como `github/main`). Remotos: `github` (`SebasCaules/rent-the-slopes`, ramas `main` + `legacy-jsp`) y `origin` (Bitbucket de la cátedra) | `git branch -a` |
| **Working tree** | **137 archivos sin commitear**: 128 `M` (**114** bajo `frontend/src` = la ola design-system entera; 119 entradas de ese árbol contando sus 5 `??`), 8 `??` (incl. `MIGRATION.md`, `run.sh`, `0_Plans/audits/design-system/`), 1 `D` | `git status --porcelain` |
| **Contrato** | 96 endpoints MVC colapsan en **76 URNs REST**; `openapi.yaml` cubre 30 paths / 49 operaciones / 35 schemas (cobertura 77/77) | `swagger-ui/openapi.yaml` |

> **Lo importante en una línea:** el frontend está terminado y verde contra mocks; **todo lo que falta es
> backend**, más los 4 pasos SPA que dependen de él, la purga y el despliegue.

---

## 2. Checklist maestro — resumen

| Tramo | Alcance | Pasos | Estado |
|---|---|---|---|
| [A](#6-tramo-a--backend-infra-b0--b1--b2--27-pasos) | Backend infra: Jersey · JWT stateless · DTOs/mappers/paginación | 27 | ☐ 0/27 |
| [B](#7-tramo-b--rollout-de-recursos-por-ola-b30b33--41-pasos) | Rollout de recursos, 4 olas (users/images · products · rents/reviews · moderación) | 41 | ☐ 0/41 |
| [C](#8-tramo-c--desbloqueo-del-frontend-y-check-real-por-ola) | Desbloqueo SPA (`S-E.1`, `S-E.CHECK`, `S-H.2`) + 4 `CHECK-real` | 7 | ☐ 0/7 |
| [D](#9-tramo-d--fin1-purga-mvcjsp-y-war-final) | `FIN.1` purga MVC/JSP + `F-F`/`F-G` del repo | 9 | ☐ 0/9 |
| [E](#10-tramo-e--despliegue-y-entrega) | Despliegue, seed de demo, guion de defensa | 11 | ☐ 0/11 |
| [Hechos](#14-lo-ya-hecho-histórico-con-trazabilidad) | Fase 0 (G-01..G-09) · andamiaje S-A..S-E · 36 pantallas · i18n · cache · tests · auditorías F7 y DS | 78 | ☑ 78/78 |

**Total pendiente: 95 pasos.** Ruta crítica: **A → B → C → D → E**, sin atajos (cada tramo es precondición
dura del siguiente). El **corte mínimo demostrable** (`00 §12 P14`) es hasta el final del Tramo B con las
olas 0–3 completas: auth + catálogo + reserva + moderación.

---

## 3. Guidelines duras — el contrato REST

Las reglas que un ejecutor backend viola sin querer. Fuente: [`final/00`](final/00-decisiones-y-convenciones.md)
(SSOT). **Si cambia `00`, se re-copia este bloque entero; nunca se edita solo acá.**

### 3.1 Recursos y URNs (`00 §1`)

- **R1** — La URL nombra un **recurso**; el verbo va en el método HTTP. Prohibido `/rents/{id}/review` como acción, `/getUser`, `/users/create`, `/make-admin`.
- **R2** — **Un atributo no es un recurso.** `password`, `profilePicture`, `role`, `status`, `averageRating` son **campos** → `PATCH /users/{id}`. Nunca `PUT /users/{id}/password` ni `POST /users/{id}/make-admin`.
- **R3** — **Dos URLs al mismo recurso = error grave.** Si una colección contiene otra entidad fuerte, devolvé **links**, no la entidad duplicada.
- **R4** — **Filtros y ordenamientos no son recursos**: van en query params. Litmus test: si `POST /books/bestRated` no tiene sentido, no es recurso.
- **R5** — Una URL cuyo contenido depende de quién llama no es URN (nada de `/api/user` = "el yo").
- **R6** — **Entidad débil** se accede vía el padre: `/users/{id}/pickup-spots`, no `/pickup-spots`.
- **R7** — Se referencian otros recursos **por id en el body**, no por paths armados a mano.

### 3.2 Verbos y códigos (`00 §2`)

| Verbo | Respuesta OK | Body |
|---|---|---|
| `GET` | `200` (+ `Link` si es lista) | el recurso / array pelado |
| `POST` | **`201` + `Location`** | **ninguno** |
| `PATCH` | **`200`** | la entidad modificada |
| `DELETE` | `204` | ninguno |

- **R8** — **Nunca `PUT`, siempre `PATCH`** para editar.
- **R9** — `POST` → `201` + `Location`, **sin body**. Header custom opcional `X-Rent-Slopes-Resource-Id`.
- **R10** — `PATCH` → `200` + entidad (el front la guarda y se ahorra el `GET`).
- **R11** — Códigos: `400` validación · `401` sin/mal token · `403` prohibido · `404` no existe · `405` (gratis de Jersey) · `409` conflicto de estado · `410` token consumido/expirado · `413` upload grande.
- **R12** — El status HTTP alcanza. Prohibido "siempre `200` con success/error en el body".
- **R12b** — Un `PATCH`/`DELETE` apunta a **UN** URN, nunca a un set filtrado por query. **Bulk = N operaciones desde el cliente.**

### 3.3 HATEOAS (`00 §3`)

- **R13/R14** — Todo `GET` devuelve bloque **`_links`** (HAL-lite) con `self` + relaciones; los `href` los arma `UriInfo`. El cliente **nunca** construye URLs.
- **R15** — Relaciones fuertes **como link, no embebidas** (evita `LazyInitializationException`, fuga de PII y R3).
- **R16** — HATEOAS "de nombre" = error grave: si ponés un campo link, **populalo**.

### 3.4 Paginación (`00 §4`)

- **R17** — Metadata en el header **`Link` (RFC 8288)** con rels `first`/`prev`/`next`/`last` + **`X-Total-Count`**. Nunca en el body.
- **R18** — **Paginá toda lista.** Única excepción aceptada: tope duro ≤10 en pickup spots.
- **R19** — El conteo se hace con `COUNT` reusando el patrón **1+1** de los DAOs, con el **clamp en el DAO**. El recurso solo traduce `Page<T>` → header `Link`.
- **R20** — El body de una colección es un **array pelado**, sin wrapper `{items, pagination}`.

### 3.5 MIME y versionado (`00 §5`)

- **R21** — Vendor media type: `application/vnd.paw.<recurso>.v1+json`.
- **R22** — El MIME define **formato**, nunca la operación. MIME "decorated" sí para representación en `GET`; jamás para elegir qué hace un `POST`/`PATCH`.
- **R23** — El vendor MIME se usa con intención, no como adorno universal.

**Variantes declaradas:** `vnd.paw.user.token-request.v1+json` (mail unificado reset/verify/reactivate) ·
`vnd.paw.product.decorated.v1+json` (headers `X-Rent-Slopes-Average-Rating`/`-Rating-Count`) ·
`vnd.paw.report.decorated.v1+json` (6 headers `X-Rent-Slopes-Report-*`).

### 3.6 Auth stateless (`00 §6`, `00 §7`)

- **R24** — **Sin `/login` como recurso**: `Authorization: Basic base64(email:password)`. Base64 obligatorio.
- **R25** — Los tokens vuelven en headers de **response**: `X-Access-Token` / `X-Refresh-Token`. Nunca en `Authorization` (es header de request) ni en el body.
- **R26** — Requests autenticadas: `Authorization: Bearer <accessToken>`.
- **R27** — Ante `401 {errorCode: TOKEN_EXPIRED}` se refresca **rotando los dos** tokens (refresh single-use). **`403` nunca se refresca.**
- **R28** — El refresh se resuelve **reintentando el request que falló** desde el interceptor central. Refresh-por-request = replay = error grave.
- **N0-5** — Mecanismo exacto: `POST /auth` con `Authorization: Bearer <refresh>` → `200` + ambos tokens rotados → reintento único del request original.
- **R29** — Delegar en `UserDetailsService`; nada de validar credenciales a mano.
- **R30/R30b** — CSRF disabled es **correcto** en una API stateless (no es finding). CORS no hace falta: mismo origen. Si igual se configura, nunca wildcard ni localhost en prod; **preferir `permitAll()` en el `SecurityFilterChain` sobre `WebSecurityCustomizer.ignoring()`** (que saltea CORS **y** la renovación de token), y nunca marcar el mismo endpoint como `ignored` y protegido por un voter. *Hoy el código tiene un `ignoring()` sobre `/assets/**` — justo lo que va a servir el SPA (`WebAuthConfig.java:64-68`): lo desarma `B1.5`.*
- **Token temporal** (`00 §7`): el token de reset/verify/reactivate **funciona como contraseña temporal**. TTL corto + un `@Scheduled` que limpie los vencidos — **ese job no existe hoy** (el único `@Scheduled` del repo es el recordatorio de rentas): ver [H-15](#11-agujeros-declarados-h-01h-14). El mail lleva **`?token=&email=`** (ambos) y la redención va por `Basic base64(email:token)` → devuelve access+refresh → el front hace `PATCH /users/{id}` con la password nueva. Un solo MIME `token-request` dispara los tres casos y el backend decide qué mail manda.

### 3.7 Routing (`00 §8`)

- **R31** — La API vive bajo **`/api/*`**. Prohibido montar Jersey en `/*` con `forwardOn404` (rompe los 404 de dominio).
- **R32** — Jersey queda **detrás** de `openEntityManagerInViewFilter` y `springSecurityFilterChain`.
- **R33** — Refrescar/compartir/bookmarkear cualquier ruta del SPA **no puede dar 404**. Prohibido el atajo "mapear todo 404 a index.html".
- **R34** — El `base` del bundler debe coincidir con el context-path del WAR (`D-27`: `serve → '/'`, build → `'/paw-2026a-10/'`).

### 3.8 Cache (`00 §10`)

- **R35** — Cache no condicional **+** file-revving van **siempre juntos**. Uno sin el otro se marca grave.
- **R36** — El hash de contenido es parte del nombre del archivo; assets con `Cache-Control: public, max-age=<mucho>, immutable`.
- **R37** — Imágenes de BD editables **no** llevan cache inmutable plano: **ETag** o URL que cambia con el contenido.
- **R38** — El cliente no pisa el cache del servidor (`Pragma` es inválido; `Expires: 0` sobre assets revved anula el propósito).

### 3.9 Errores, capas y testing (`00 §11`)

- **R39** — `ExceptionMapper<E>` por status, registrado. **Cero try/catch por método** en el recurso.
- **R40** — **`jersey-bean-validation` en `webapp/pom.xml <dependencies>`** (no solo en el `dependencyManagement` del padre) o `@Valid` pasa de largo y un POST inválido da **500 en vez de 400**. *El gotcha del video.*
- **R41** — `ConstraintViolationMapper` extrae el **leaf** del property path (`password`, no `create.arg0.password`) y localiza con el `MessageSource` + **`Accept-Language`**. Nunca `LocaleContextHolder` (NPE en contexto Jersey).
- **R42** — **DTOs en la frontera, nunca entidades JPA.** Sin `java.sql`, sin PII, sin agregados no seteables.
- **R43** — Lógica de negocio en **services**, no en el recurso. `@Transactional` solo en services.
- **R44** — La app nunca crea archivos en disco. Fechas en **ISO 8601**.
- **R45** — **Tests de frontend obligatorios** por enunciado: lógica mockeando la API, no markup estático.
- **R46** — El SPA es un **módulo Maven** y `mvn clean package` produce el WAR completo funcionando.
- **R47** — Los tests de persistencia siguen `docs/testing.md`.

---

## 4. Guidelines duras — capas y proyecto

### 4.1 La regla madre

> **Jersey reemplaza solo la capa de controllers.** `services`, `persistence` (100 % JPA/Hibernate, patrón 1+1,
> clamp en el DAO), `models`, **Spring Security como motor de authz** (`@PreAuthorize` + los access handlers),
> `MessageSource` y las transacciones **no se tocan**. La migración es de **superficie** + de **transporte de identidad**.

### 4.2 Los únicos 3 cambios de servicio permitidos (`01 §0`)

- [ ] `webapp/.../auth/UserAccessHandler.isSelf(Authentication, Long)` — 6º access handler, único mecanismo de "self" para `GET/PATCH /users/{id}`, favoritos e history (lo crea `B3.0.1`).
- [ ] Overload `RentService.initiatePayment(Long rentId, PaymentMethod, Long paymentImageId)` + impl — hoy solo acepta `byte[]` (lo agrega `B3.2.4`).
- [ ] `ReviewService.findById(Long reviewId)` + impl — hoy solo existe `findByRentId` (lo agrega `B3.2.7`).

Todo lo demás es cableado REST: **ningún paso reimplementa reglas de negocio.** Validadores, máquinas de
estado y guards de ownership se reusan tal cual.

### 4.3 Limpieza de excepciones (`01 §0 A.2`)

- [ ] Borrar `CurrentPriceNotFoundException` y `EmailAlreadyUsedException` (cero throw sites, código muerto) — paso `B2.11`.
- [ ] `VerificationCooldownException` se mapea a **409**.
- [ ] `InvalidEmailException` **no** se mapea (no llega a la frontera).

### 4.4 Piezas que se reusan sin tocar

Patrón 1+1 + `Pagination.clamp` (`ProductJpaDao` es la forma canónica) · los 5 access handlers existentes ·
`AuthUser`/`UserDetailsService` · las 26 excepciones de dominio · los flujos de token (`PasswordResetService`,
`EmailVerificationService`) · los validators y sus contratos (`NewPasswordsMatching`, `PriceRangeBounds`,
`HasPickupSpotSelection`, `@ProviderSettableStatus`, `@AdminSelectableResolution`) · el `ObjectMapper` de
`WebConfig` · los 4 bundles i18n del backend.

### 4.5 Reglas de la cátedra que siguen aplicando

- `@PreAuthorize` **solo en la capa web** (cero en services) — reincidente TP1→TP2.
- `@Transactional` en services: `readOnly = true` en lecturas, sin flags en escrituras.
- Tests solo en `persistence/` y `services/`. **Nunca** en `webapp/` ni `models/`.
- Sin `java.sql.*` fuera de `persistence`. Sin `Optional` como campo o parámetro. Sin magic strings/numbers.
- Versiones de dependencias **solo** en el pom padre.
- Logs: SLF4J parametrizado (`{}`), sin PII (nombre, apellido, dirección, CBU, tokens, passwords).
- Checklist negativo completo: [`docs/anti-patterns.md`](../../docs/anti-patterns.md) y [`docs/correcciones-cohorte.md §5`](../../docs/correcciones-cohorte.md).

---

## 5. Guidelines operativas de sesión

- **BD, server y mails los ejecuta el usuario.** Nunca correr `psql`, `mvn jetty:run` ni enviar mails: se
  entrega el comando listo para copiar. Antes de cualquier comando destructivo, primero el **preview**.
- **Nunca manipular credenciales/roles en la BD dev** para reproducir un bug.
- **Operativa git.** El repo de trabajo es `github` (`SebasCaules/rent-the-slopes`, rama `main`); `origin`
  (Bitbucket de la cátedra) queda intacto para las entregas. La regla vigente hasta hoy fue: Claude prepara los
  archivos y entrega el bloque de comandos, el usuario ejecuta `git add`/`commit`/`push`.
  **Pendiente de confirmación del usuario (2026-07-26):** se planteó relajarla y la redacción exacta del
  reemplazo no está acordada. Hasta que se confirme, rige la regla anterior. Todo paso destructivo
  (la purga del Tramo D) lleva **siempre** un comando de PREVIEW antes del borrado.
- **Commits:** una línea breve + trailer, sin body.
- **Fixes sugeridos** que caen fuera del scope de un paso van a la tabla `S-nn` de
  [`design-sync/plan_hallazgos-app-desde-design-sync.md`](../design-sync/plan_hallazgos-app-desde-design-sync.md),
  nunca dispersos. Un bug se describe una sola vez.
- **No re-litigar lo adjudicado:** todo prompt de auditoría incluye [`audits/ADJUDICACIONES.md`](../audits/ADJUDICACIONES.md).
- **i18n:** toda key nueva del backend va en los 4 bundles en el mismo edit; toda key de la SPA en los 3 locales. Correr `npm run check:i18n` antes de cerrar.
- **Releer (`Read`) todo archivo compartido** inmediatamente antes del primer edit si hubo sub-agentes o pasó tiempo.
- **Sin emojis** en documentos para la cátedra.

---

## 6. Tramo A — Backend infra (B0 · B1 · B2) — 27 pasos

**Precondición:** ninguna. Es el tramo que desbloquea todo lo demás.
**Referencia:** [`05` Parte I](final/05-execution-runbook.md) · [`01 §2–§4`](final/01-backend-rest-api.md).

**Convención de paquetes:** recursos/DTOs/mappers/providers JAX-RS → `ar.edu.itba.paw.webapp.api`
(+ `.dto`, `.mapper`, `.provider`); infraestructura de seguridad (JWT, filtros) → `ar.edu.itba.paw.webapp.auth`.

### B0 — Infra Jersey (8)

- [ ] **B0.1 — Deps Jersey en el pom padre** · toca `pom.xml`
      `jersey.version=2.43` + las 6 entradas de `01 §2.1` en `dependencyManagement`, con `<exclusion>` de `javax.validation:validation-api` dentro de `jersey-server`.
      `mvn help:evaluate -Dexpression=jersey.version -q -DforceStdout` → `2.43`
- [ ] **B0.2 — Deps Jersey en `webapp/pom.xml`** · toca `webapp/pom.xml` · dep: B0.1
      Las mismas 6 deps solo con groupId+artifactId. **Comentario XML en `jersey-bean-validation` citando R40.**
      `mvn -pl webapp -am dependency:tree -Dincludes=org.glassfish.jersey.ext:jersey-bean-validation` → 2.43, `validation-api` en una sola versión
- [ ] **B0.3 — Paquete `webapp.api` + `JerseyConfig` + `@ComponentScan`** · dep: B0.2
      `JerseyConfig` (`@Component`, `@ApplicationPath("/api")`, `packages(webapp.api)`, registra `MultiPartFeature` + `JacksonFeature`, `RESPONSE_SET_STATUS_OVER_SEND_ERROR=true`) + sumar el paquete al `@ComponentScan` de `WebConfig`.
      `mvn -pl webapp -am compile` → BUILD SUCCESS
- [ ] **B0.4 — `ObjectMapperContextResolver`** · dep: B0.3
      `ContextResolver<ObjectMapper>` con `@Provider` + `@Component` para reusar el `ObjectMapper` de `WebConfig` (JavaTimeModule, sin timestamps). Verificar que `jersey-media-moxy` no esté en el classpath.
      `mvn -pl webapp -am compile` → BUILD SUCCESS
- [ ] **B0.5 — `PingResource` (PoC)** · dep: B0.3
      `@Path("ping")` `@Component` con un `@GET @Produces(APPLICATION_JSON)` que devuelve `{"status":"ok"}`.
      `mvn -pl webapp -am compile` → BUILD SUCCESS
- [ ] **B0.6 — `web.xml`: filtro Jersey bajo `/api/*`** · dep: B0.4, B0.5
      `<filter>` jersey (`ServletContainer` + init-param `javax.ws.rs.Application=JerseyConfig`) y su mapping `/api/*` **después** de `springSecurityFilterChain` (R32). **No** tocar todavía el `DispatcherServlet` ni los `<error-page>` — eso es `S-E.1`.
      `grep -c "DispatcherServlet" web.xml` sigue en 2 · el mapping `/api/*` está presente
- [ ] **B0.7 — `WebAuthConfig`: `permitAll` temporal para `/api/ping`** · dep: B0.5
      `.requestMatchers("/api/ping").permitAll()` **antes** del matcher de `/admin/**` (first-match-wins). Matcher temporal que `B1.5` reubica.
      `grep -n '"/api/ping").permitAll()'` → 1 línea, antes de `/admin/**`
- [ ] **B0.CHECK — Checkpoint Fase 0**
      `mvn clean package -q` · Jetty · `curl /api/ping` → `200 {"status":"ok"}` · `curl /` → `200` (**el MVC sigue vivo**)

### B1 — Auth JWT stateless (7)

- [ ] **B1.1 — Deps `jjwt` + `jwt.*` en `application.properties`** · dep: B0.CHECK
      `jjwt.version=0.12.6` (api compile, impl y jackson runtime) + `jwt.secret`, `jwt.access.expiration.seconds=900`, `jwt.refresh.expiration.seconds=2592000`. **Crear `application.example.properties`.**
      `dependency:tree -Dincludes=io.jsonwebtoken` → 3 artifacts · `grep -c '^jwt\.' application.properties` → 3
- [ ] **B1.2 — `JwtTokenService`** · dep: B1.1
      `@Component` en `webapp.auth`: claims `uid`/`roles`/`locale`/`typ`, `generateAccess`/`generateRefresh` vía `Keys.hmacShaKeyFor`, `parse()` que devuelve `Optional` vacío ante cualquier fallo, `isExpired()` que distingue expirado. `typ` vale exactamente `access`/`refresh`.
      `mvn -pl webapp -am compile` → BUILD SUCCESS
- [ ] **B1.3 — `JwtAuthenticationFilter`** · dep: B1.2
      `OncePerRequestFilter`: lee `Authorization: Bearer`, rehidrata `AuthUser` vía `UserDetailsService` (revalida `enabled` contra DB), y si expiró marca `JWT_EXPIRED_ATTRIBUTE`.
      `mvn -pl webapp -am compile` → BUILD SUCCESS
- [ ] **B1.4 — `DisabledReasonResolver`** · dep: B0.CHECK
      Extraer la clasificación de `LoginFailureHandler.resolveBaseFailureUrl` a un `@Component` con `enum Reason{UNVERIFIED,DEACTIVATED,BANNED}` y `classify(email)`. Paso aditivo.
      `mvn -pl webapp -am compile` → BUILD SUCCESS
- [ ] **B1.5 — `WebAuthConfig` → STATELESS** · dep: B1.3, B1.4
      Reescritura: `SessionCreationPolicy.STATELESS`, `@Bean AuthenticationManager`, bloque de matchers `/api/**`, **fuera** `formLogin`/`rememberMe`/`logout`, `addFilterBefore(jwtFilter)`, `exceptionHandling` que responde **JSON** (`TOKEN_EXPIRED`/`UNAUTHENTICATED`/`FORBIDDEN`), y borrar `LoginFailureHandler`. **Además (R30b):** eliminar el `@Bean webSecurityCustomizer()` de `WebAuthConfig.java:64-68` (`ignoring()` sobre `/css/**`, `/js/**`, `/assets/**`, `/favicon.ico`) y reemplazarlo por matchers `permitAll()` — `ignoring()` saltea CORS y la renovación de token, y `/assets/**` es lo que sirve el SPA.
      `grep -rn LoginFailureHandler webapp/src/main/java` → vacío · `grep -n SessionCreationPolicy.STATELESS` → 1 · `grep -c WebSecurityCustomizer .../WebAuthConfig.java` → 0
- [ ] **B1.6 — `AuthResource` (`/api/auth`)** · dep: B1.5
      Un `POST` que discrimina por esquema: **Basic** → login o redención de token temporal; **Bearer** → refresh rotando ambos. `DELETE` → `204` logout stateless sin blacklist.
      ver `B1.CHECK`
- [ ] **B1.CHECK — Checkpoint Fase 1**
      `POST /api/auth -u E:P` → `200` + `X-Access-Token`/`X-Refresh-Token` · password mala → `401` **JSON** · Bearer refresh → tokens rotados · `DELETE` sin token → `401`, con token → `204` · `/` → `200`
      *(requiere un usuario verificado; el `UPDATE users SET verified = TRUE WHERE email = '<EMAIL>'` lo corre el usuario)*

### B2 — DTOs, mappers y paginación (12)

- [ ] **B2.1 — `ErrorDto`** · dep: B1.CHECK
      3 campos (`field`, `errorMessage`, `errorCode`) con `@JsonInclude(NON_NULL)` + factories `of(msg)`, `of(msg,code)`, `ofField(field,msg)`.
- [ ] **B2.2 — Anotación `@PATCH`** · dep: B0.3
      `@Target(METHOD) @Retention(RUNTIME) @HttpMethod("PATCH")` — JAX-RS no la trae.
- [ ] **B2.3 — `PaginationLinks`** · dep: B0.3
      Utility `final` no instanciable: `Page<T>` → header `Link` (first/prev/next/last) + `X-Total-Count`, con `replaceQueryParam(page)` para **preservar los filtros**.
- [ ] **B2.4 — Mappers familia 404** · dep: B2.1
      2 clases: `ResourceNotFoundException` y `RentNotFoundException` (no comparten ancestro). **No** escribir mapper para `MethodArgumentTypeMismatchException` (es de Spring MVC).
- [ ] **B2.5 — Mappers familia 403** · dep: B2.1
      2 clases: `ForbiddenException` y `org.springframework.security.access.AccessDeniedException`. Loguean `WARN`.
- [ ] **B2.6 — Mappers familia 409 (11 clases)** · dep: B2.1
      9 con skeleton genérico (`Conflict`, `InvalidRentState`, `RentPeriodNotEnded`, `ProviderCbuRequired`, `NoPriceForRentRange`, `PickupSpotInUse`, `AlreadyReviewed`, `ReviewAlreadyReplied`, `VerificationCooldown`) + `MissingPickupSpot` (`errorCode: PICKUP_SPOT_CONFLICT`) + `IdentityConflict` (`IDENTITY_CONFLICT` + los nombres en conflicto, **sin PII en el log**).
      `find webapp/.../api/mapper -name '*Conflict*' -o …` → 11
- [ ] **B2.7 — Mappers familia 400 no-validación** · dep: B2.1
      3 clases con el mismo `LOGGER.warn` que su handler actual: `MissingRequiredField`, `InvalidUser`, `InvalidBlockDate`.
- [ ] **B2.8 — `ConstraintViolationMapper`** · dep: B2.1
      Único mapper `@Provider` + `@Component` que inyecta `MessageSource`. Locale desde `@Context HttpHeaders.getAcceptableLanguages` (**nunca** `LocaleContextHolder`), **leaf** del property path como `field`, `messageTemplate` resuelto contra el `MessageSource`. No overridear el Validator de Jersey. *La verificación funcional real llega con el primer DTO `@Valid` del rollout.*
- [ ] **B2.9 — Mappers familia 410** · dep: B2.1
      3 clases (`InvalidPasswordResetToken`, `InvalidVerificationToken`, `InvalidAdminInviteToken`) con log **estático**: no interpolar `ex.getMessage()` para no filtrar el token.
- [ ] **B2.10 — 413 + 500** · dep: B2.1
      `PayloadTooLargeExceptionMapper` sobre `MultipartException` (cubre `MaxUploadSizeExceededException` por jerarquía) + `GenericExceptionMapper<RuntimeException>` que loguea `ERROR` con stacktrace y responde 500 genérico.
- [ ] **B2.11 — Borrar las 2 excepciones muertas** · dep: B2.4–B2.10
      `grep -rln 'CurrentPriceNotFoundException\|EmailAlreadyUsedException' --include=*.java .` → sin resultados
- [ ] **B2.CHECK — Checkpoint Fase 2**
      `mvn clean package -q` sin *duplicate provider* · `/api/ping` → 200 · `POST /api/auth` → 200 + tokens · `find api/mapper -name '*.java' | wc -l` → **24**

### Definition of Done del Tramo A

- [ ] `mvn clean package` verde desde la raíz.
- [ ] `B0.CHECK`, `B1.CHECK` y `B2.CHECK` pasan los tres, en orden.
- [ ] `grep -rn "LoginFailureHandler"` sin resultados.
- [ ] Ninguna decisión de los planes viejos sobrevivió (`PUT` para editar, `forwardOn404` sobre `/*`, tokens en `Authorization` de la respuesta).
- [ ] La app MVC/JSP sigue sirviendo `/` con 200 en los tres checkpoints.

---

## 7. Tramo B — Rollout de recursos por ola (B3.0–B3.3) — 41 pasos

**Precondición:** `B2.CHECK`. **Referencia:** [`05` Parte II](final/05-execution-runbook.md) ·
[`01 §5`](final/01-backend-rest-api.md) (la fila de cada endpoint) · [`04 §2`](final/04-frontend-transfer-spec.md) (decisiones `D-nn`).

**Convención de DTOs:** factory `fromEntity(UriInfo, Entity)` + overload `fromEntity(UriInfo)` para `.map(...)`.
Payloads: `XxxCreateDto` / `XxxPatchDto`. Bloque `_links` **siempre** presente.

**Contrato de facto:** la SPA ya consume 9 recursos raíz con **37 operaciones mockeadas** en
`frontend/src/test/msw/handlers.ts`. Ese set es lo que el backend tiene que satisfacer para que la suite de
1058 tests siga siendo el gate.

**Chequeos que no entran en SpEL** y van en la primera línea del método (patrón repetido 3 veces):
`B3.1.3` (`#dto.source` → `isOwner`), `B3.2.1` (`#dto.productId` → `canCreateRent`), `B3.3.5b` (`#dto.reportId` → `!isProviderOfReport`).

### Ola 0 — users + tokens + images (8)

- [ ] **B3.0.1 — `UserResource`: `GET /users` + `GET /users/{id}`** · crea `UserAccessHandler.isSelf` y `UserDto` · dep: B2.CHECK
      ADMIN `GET /api/users?page=1` → `Link` + `X-Total-Count` · self `GET /api/users/1` → **0 ocurrencias de `password`** · otro user → `403`
- [ ] **B3.0.2 — `POST /users` (registro normal)** · dep: B3.0.1
      Público, `@Consumes vnd.paw.user.v1+json`; `UserCreateDto` reusa `@NewUser`/`@NewPasswordMatch`.
      → `201` + `Location` + `X-Rent-Slopes-Resource-Id`, **sin body** · passwords que no matchean → `400` con `field=password`
- [ ] **B3.0.3 — `POST /users` rama `token-request`** (reset / verify / reactivate unificados, D-05/D-11) · dep: B3.0.2
      2º `@POST` discriminado por `@Consumes vnd.paw.user.token-request.v1+json`, body `{email}`, público; el service elige el mail.
      email existente → `202` sin body · email inexistente → **`202` idéntico** (anti-enumeración)
- [ ] **B3.0.4 — `PATCH /users/{id}` (campos por rol, D-08/D-24)** · dep: B3.0.1
      `UserPatchDto` (`password`, `profilePictureImageId`, `cbu`, `role`, `enabled`, `reason`) despachando a 4 métodos de `UserService`.
      self `{name}` → `200` · self `{role:ADMIN}` → `403` · ADMIN `{role:ADMIN}` sobre otro → `200`
- [ ] **B3.0.5 — Rama admin-invite de `POST /users` (D-18, POST-first)** · dep: B3.0.2, B3.0.4
      `{email, role:ADMIN}` sin password, exige ADMIN.
      email nuevo → `201` · email existente → **`409 USER_EXISTS` + `X-Rent-Slopes-Resource-Id`** (la SPA encadena el `PATCH`) · sin token → `401`
- [ ] **B3.0.6 — `ImageResource`: `GET /images/{id}` (binario + ACL)** · dep: B2.CHECK
      Content-Type real + **ETag** (cierra `S-H.2`); `@PreAuthorize @imageAccessHandler.canView` si `isProtected`, público si no.
      → `200` + binario + ETag · inexistente → `404` · protegida con no-owner → `403`
- [ ] **B3.0.7 — `POST /images` (multipart) + foto de perfil en 2 pasos** · dep: B3.0.6, B3.0.4
      `curl -F 'file=@photo.jpg'` → `201` + `Location` + Resource-Id · `PATCH /api/users/1 {profilePictureImageId}` → `200`
- [ ] **B3.0.CHECK — Checkpoint Ola 0**
      `mvn clean package -q` + batería de 8 curl: registro (Ana/Beto) → login Basic → listado ADMIN → PATCH self → subir/leer imagen → los 2 negativos (`401`, `403`)
      **Además: cerrar D-04** — `buildResetUrl`/`buildVerifyUrl` deben emitir `?token=&email=` (hoy solo `token`), o reset/verify/reactivate no se pueden redimir. Ver [H-04](#11-agujeros-declarados-h-01h-14).

### Ola 1 — products y satélites (13)

- [ ] **B3.1.1 — `GET /products`** (catálogo público + `owner=` + filtros ADMIN, D-12/D-16) · dep: B3.0.CHECK
      Tres superficies en un endpoint: catálogo (incluye `size.<category>`, `minPrice.`/`maxPrice.` dinámicos), `owner={id}` (self/ADMIN, agrega el campo derivado `stale`), y `status=`/`titleQuery=`/`providerQuery=` **solo ADMIN**.
      `?category=CLOTHING` → `Link` + `X-Total-Count` · self `?owner=1` → items con `stale` · otro `?owner=1` → `403`
- [ ] **B3.1.2 — `GET /products/{id}` + MIME decorated** · dep: B3.1.1
      2 `@Produces`: plano y `decorated` con headers `X-Rent-Slopes-Average-Rating`/`-Rating-Count` desde el `@Formula`.
      Accept decorated → ambos headers · inexistente → `404`
- [ ] **B3.1.3 — `POST /products` (multipart) + rama `{source:id}` (replicar, D-17)** · dep: B3.1.2
      `PublishProductDto` con `PublishGroup` + `@ValidProductImages`; `isOwner` del producto fuente en la 1ª línea del método.
      → `201` + `Location` · `{source: <producto ajeno>}` → `403`
- [ ] **B3.1.4 — `PATCH /products/{id}` (edit + status + reorden, D-13) + `DELETE`** · dep: B3.1.3
      `imageIds` ordenado define el orden y **la omisión desconecta**; `status` pasa por `@ProviderSettableStatus`; `DELETE` = `updateStatus(DELETED)` → `204`.
      owner `{title}` → `200` · owner `{status:UNDER_REVIEW}` → `400` · ADMIN `{status:DELETED}` → `200`
- [ ] **B3.1.5 — `GET /products/{id}/quote`** · dep: B3.1.2
      Público; parsear `LocalDate` en try/catch → `BadRequestException`.
      `?from=2026-08-01&to=2026-08-05` → `200` con desglose · `from=not-a-date` → **`400`, no 500**
- [ ] **B3.1.6 — `GET /products/{id}/availability` (payload por rol, D-02/D-03)** · dep: B3.1.2
      Público: `blockedDateRanges` + `specialPrices`. Owner: además `rents` **denormalizado** (`renterName` + `totalPrice`) para evitar N+1 client-side.
      anónimo → sin `rents` · owner → `rents` es lista
- [ ] **B3.1.7 — `GET /products/{id}/statistics` (D-14)** · dep: B3.1.2
      Owner-only; el DTO espeja `ProductStatistics` y manda los `label` como **clave i18n sin resolver**.
      owner → `200` · otro → `403` · los `label` son claves tipo `statistics.slice.xxx`, no texto humano
- [ ] **B3.1.8 — `GET/POST /products/{id}/pauses` + `DELETE /pauses/{blockId}`** · dep: B3.1.2
      Owner-only; `BlockService.createManualBlock`. (P15: se mantiene el sub-recurso, se descarta `/blocks/{id}` top-level.)
      `POST` → `201` + `Location` · `DELETE` → `204` · solapando un rango pausado → `409`
- [ ] **B3.1.9 — Imágenes N-N: `GET/POST/DELETE /products/{id}/images`** · dep: B3.1.4, B3.0.7
      `GET` público (solo `_links`), `POST {imageId}` owner → `201`, `DELETE /{imgId}` borra **la conexión** → `204`.
      tras el `DELETE`, `GET /api/images/<imgId>` **sigue en 200**
- [ ] **B3.1.10 — `FavoriteResource` (patrón conexión, D-15)** · dep: B3.1.2
      `GET /users/{id}/favorites` paginado con **solo `_links`** (R3), `POST {productId}` → `201`, `DELETE /{productId}` → `204`. Self-only.
      el `GET` no trae campos de producto · otro user → `403`
- [ ] **B3.1.11 — `PickupSpotResource`: CRUD bajo `/users/{id}/pickup-spots`** · dep: B3.0.CHECK
      Entidad débil (R6), tope duro ≤10 sin paginar (excepción de R18). Self-only + `PickupSpotAccessHandler.isOwner`.
      `POST` → `201` + `Location` · `DELETE` de un spot en uso → `409`
- [ ] **B3.1.12 — `GET /users/{id}/history` (D-15)** · dep: B3.1.10
      Self-only; lista paginada de **links** a `/products/{id}`. *(Ubicación abierta: `UserResource` o sub-path en `FavoriteResource` — mismo shape.)*
      → header `Link` presente · otro user → `403`
- [ ] **B3.1.CHECK — Checkpoint Ola 1**
      `mvn clean package -q` + cadena sobre el mismo producto: crear → verlo en catálogo → favoritear → pausar → borrar

### Ola 2 — rents + reviews (9)

- [ ] **B3.2.1 — `POST /rents`** · dep: B3.1.CHECK
      `{productId, startDate, endDate, pickupSpotId}` **sin** `paymentMethod`; guard `canCreateRent`.
      renter → `201` + `Location` · el provider del producto → `403`
- [ ] **B3.2.2 — `GET /rents/{id}` + `GET /rents?role=&filter=&page=`** · dep: B3.2.1
      Siempre scoped al self del token (**no se expone `userId` en el query**); `canAccessAsParticipant` en el detalle.
      `?role=renter&page=1` → header `Link` · rent ajeno → `403`
- [ ] **B3.2.3 — `PATCH /rents/{id}` — respond** · dep: B3.2.2
      `canAccessAsProvider` **evaluado antes** del `@Valid` (autorización primero, validación después).
      provider `{status:ACCEPTED}` → `200` · repetido → `409` · renter `{status:ACCEPTED}` → `403`
- [ ] **B3.2.4 — `PATCH /rents/{id}` — initiate-payment** · dep: B3.2.3, B3.0.7 · **cambio de servicio permitido**
      Renter-only con `paymentImageId` (comprobante subido antes por `POST /images`). Agrega el overload `RentService.initiatePayment(rentId, method, paymentImageId)`.
      `POST /api/images` → IMG_ID · `PATCH {paymentMethod, paymentImageId, status:PAYMENT_PENDING}` → `200`
- [ ] **B3.2.5 — `PATCH /rents/{id}` — resto de transiciones** · dep: B3.2.4
      accept-payment → **`PAYMENT_ACCEPTED`** · cancel · cancel-payment · initiate-return · confirm-return. Status con typo → `400`, no 500.
      transición inválida → `409`
      > ⚠ **Corregir antes de ejecutar:** el done-test de `05 B3.2.5` todavía manda `{"status":"ACTIVE"}`, pero `RentStatus` **no tiene `ACTIVE`** (G-06 cerró esto a `PAYMENT_ACCEPTED` en `01:422`). El done-test quedó desalineado.
- [ ] **B3.2.6 — `POST /rents/{id}/reviews` (multipart)** · dep: B3.2.2
      `rating`, `comment`, ≤5 imágenes (`@ValidReviewImages`), `canAccessAsRenter`.
      → `201` + `Location: /api/reviews/{id}` (URN canónica única, R3) · repetido → `409`
- [ ] **B3.2.7 — `ReviewResource`: `GET /reviews/{id}` + `GET /reviews?productId=`** · dep: B3.2.6 · **cambio de servicio permitido**
      Agrega `ReviewService.findById(reviewId)` + impl.
      `?productId=1&page=1` → header `Link` · participante `GET /reviews/{id}` → `200` · no relacionado → `403` · sin `productId` → `400`
- [ ] **B3.2.8 — `PATCH /reviews/{id}` (reply del provider)** · dep: B3.2.7
      Única mutación posible; autoriza con `productAccessHandler.isOwner` sobre el `productId` de la review.
      → `200` · repetido → `409`
- [ ] **B3.2.CHECK — Checkpoint Ola 2**
      Cadena completa sobre el mismo `rentId`: crear → aceptar → iniciar pago → aceptar pago → devolución → review → reply

### Ola 3 — moderación + locations + admin-actions (11)

- [ ] **B3.3.1 — `POST /reports`** · dep: B3.2.CHECK
      `{productId, reason, comments}` con `@ReportReasonRequired`, autenticado. El `productId` va **en el body**, no en el path.
      → `201` + `Location` · sin `reason` → `400`
- [ ] **B3.3.2 — `GET /reports` (ADMIN, filtros + `groupBy`, D-22)** · dep: B3.3.1
      ADMIN-only cuando el query trae `status`/`reason`/`from`/`to` sin `product=`. `groupBy=product|provider` cubre el leaderboard de repetidos (sin endpoint nuevo).
      ADMIN `?status=PENDING&page=1` → `200` + `Link` · USER → `403`
- [ ] **B3.3.3 — `GET /reports?product={id}` (payload por rol) + MIME decorated (D-19) + `?awaitingProviderResponse`** · dep: B3.3.2
      Misma URN para admin y provider dueño; **el provider no ve la identidad del reportante** (campos omitidos del DTO). Los agregados viajan en 6 headers `X-Rent-Slopes-Report-*`.
      provider → ningún item con `reporterEmail` · Accept decorated → los 6 headers
- [ ] **B3.3.4 — `GET /reports/{id}`** · dep: B3.3.3
      ADMIN o `isProviderOfReport`; campo derivado `conflictOfInterest` **solo para ADMIN** (D-21).
      ADMIN → `200` con `conflictOfInterest` · sin relación → `403`
- [ ] **B3.3.5 — `PATCH /reports/{id}` (resolve) + guard de conflicto de interés (D-21)** · dep: B3.3.4
      `{resolution}` con `@AdminSelectableResolution`; ADMIN **y** `!isProviderOfReport`. **Bulk = N PATCH desde el cliente** (R12b): no se agrega endpoint batch.
      ADMIN `{resolution:WARNING_ISSUED}` → `200` · admin que es provider → `403` · `PROVIDER_DELETED_PRODUCT` (auto-only) → `400`
- [ ] **B3.3.5b — `PATCH /products/{id}` — start-review (ADMIN, D-21)** · dep: B3.3.5, B3.1.4
      start-review es un estado **del producto**, no del report (`ReportStatus` no tiene `UNDER_REVIEW`): `{status:UNDER_REVIEW, reportId}`.
      ADMIN → `200` · admin provider del producto → `403` · repetido → `409`
- [ ] **B3.3.6 — `POST/GET /reports/{id}/conversation` (D-23)** · dep: B3.3.4
      `POST {text}` despacha a `askProviderForInfo` o `respondToAdmin` según el rol; `GET` arma **≤2 mensajes** desde los campos singulares actuales (**sin migración de schema**). Sin `DELETE`.
      ADMIN `POST` → `201` · provider `GET` → array ≤2 · provider `POST` → `201`
- [ ] **B3.3.7 — `LocationResource`: `GET /locations`** · dep: B3.2.CHECK
      Público `findAllActive`; `?featured=true` público (**subconjunto curado distinto de "activas"** — alimenta la landing); `?status=` **solo ADMIN**.
      → activas · `?featured=true` → subconjunto distinto · ADMIN `?status=PENDING` → `200` · USER `?status=` → `403`
- [ ] **B3.3.8 — `POST /locations` (campos por rol, D-09) + `PATCH /locations/{id}`** · dep: B3.3.7
      Body `{city, region}` (nombres del contrato, **no** los del form MVC); `slug`/`status` solo ADMIN — para un USER se ignoran y queda `PENDING`.
      USER con `status:ACTIVE` → `201` pero queda `PENDING` · ADMIN `PATCH {status:ACTIVE, slug}` → `200`
- [ ] **B3.3.9 — `AdminActionsResource`: `GET /admin-actions` (D-20)** · dep: B3.3.6
      ADMIN; params `actionType`/`actor`/`from`/`to`/`report`/`page`. `report={id}` → `findReportTimeline` (**el scope lo arma el server**, no el cliente).
      `?page=1` → header `Link` · `?report=1` → timeline scoped · USER → `403`
- [ ] **B3.3.CHECK — Checkpoint Ola 3 (rollout completo)**
      Cadena: crear reporte → start-review → conversación admin↔provider → resolver → verlo en `/admin-actions?report={id}` · **+ recorrer el checklist de defensa de `00 §13` completo**

### Cobertura verificada del rollout

Los 4 gaps que el [anexo de endpoints](final/_ANEXO-endpoints-inventory.md) marcaba sin fila en `01 §5` quedan
cubiertos: `GET /admin/products` → `B3.1.1` · `GET /my-listings/reports` → `B3.3.3` (`?awaitingProviderResponse`) ·
filtro `size.<category>` → `B3.1.1` · landing con `findFeatured()` → `B3.3.7` (`?featured=true`).

Colapsos que **no** hay que contar como endpoints separados: 7 acciones `POST /rents/{id}/*` → **un** `PATCH /rents/{id}` ·
4 endpoints de perfil → **un** `PATCH /users/{id}` · deactivate/reactivate (admin y self) → `PATCH /users/{id} {enabled, reason?}` ·
`bulk-resolve` → N × `PATCH /reports/{id}` desde el cliente.

---

## 8. Tramo C — Desbloqueo del frontend y CHECK-real por ola

**Los 3 pasos SPA que quedaron `BLOCKED-on-backend`** más los 4 gates que nadie escribió: la SPA está verde
contra MSW, **nunca corrió contra la API real**.

> **Orden importa.** `S-E.1` saca el `DispatcherServlet` y con él muere la demo JSP. **No ejecutarlo antes de
> `B3.3.CHECK`**: hasta entonces el JSP es la única superficie que responde.

- [ ] **CR-0 — CHECK-real Ola 0** · dep: B3.0.CHECK
      Levantar el WAR, apagar MSW (`localStorage.removeItem('rts-mock')`) y recorrer `/login`, `/register`, `/reset-password`, `/verify-email`, `/account/reactivate`, `/profile`, `/onboarding/pickup-spot`, `/admin/users` contra la API real.
      **Cierra dos asunciones abiertas:** (a) `RegisterPage` asume que tras `201` con `adminInviteToken` hay que loguear client-side con las credenciales (S-03); (b) `ResetPasswordPage` deja los tokens de la redención en storage (S-22) — decidir si fuerza re-login.
- [ ] **CR-1 — CHECK-real Ola 1** · dep: B3.1.CHECK
      Landing, catálogo (filtros + paginación + back/forward), detalle, availability, publish/edit/replicate, my-listings, favorites, history, statistics, pauses, locations/request.
- [ ] **CR-2 — CHECK-real Ola 2** · dep: B3.2.CHECK
      Dashboards renter/provider, `/rents/:id` con las transiciones reales, review + reply.
- [ ] **CR-3 — CHECK-real Ola 3** · dep: B3.3.CHECK
      Las 8 pantallas admin + las 3 de my-listings/reports.
- [ ] **S-E.1 — `web.xml` final** · dep: **B3.3.CHECK** (no antes)
      Sale el `DispatcherServlet`; quedan: filtro Jersey `/api/*` → default servlet para `/assets/*` → catch-all `/*` a `index.html`. **Prohibido** el atajo "todo 404 → index.html" (R33).
      `grep -c "DispatcherServlet" web.xml` → **0**
- [ ] **S-E.CHECK — Checkpoint E (el más importante para la nota)** · dep: S-E.1
      URL compartible reproduce la vista · **F5 en `/products/5` y `/admin/users` no da 404** · back/forward respeta filtros y páginas · `GET /api/products/999999` devuelve **404 JSON**, no `index.html` · `<title>` por página
- [ ] **S-H.2 — ETag para `/api/images/{id}`** · dep: B3.0.6
      Ya queda cubierto si `B3.0.6` emitió el ETag: acá solo se verifica.
      `curl -I /api/images/1` → `ETag` presente · repetir con `If-None-Match` → `304`

**Además, del lado del WAR (parte server de `S-H.1`, que quedó a medias):**

- [ ] Headers `Cache-Control: public, max-age=<mucho>, immutable` para `/assets/*` y `no-cache` para `index.html` (R35/R36/R38). El file-revving del lado Vite ya está hecho (hashes de contenido + 5 grupos de chunks).

---

## 9. Tramo D — FIN.1: purga MVC/JSP y WAR final

**Precondición dura:** Tramos A, B y C completos (`B0`–`B3.3` + `S-E.CHECK`) y el gate de
[§13](#13-gates-y-comandos) verde. `MIGRATION.md §6` lo dice explícito: **el borrado es un paso único y
planificado, no un goteo.** Hasta entonces no se borra nada del legacy.

El manifiesto de abajo es la foto al 2026-07-26; se regenera contra el código real antes de ejecutar.

### Lo que muere (15 paths)

- [ ] `WEB-INF/views/` (44 JSP en 19 carpetas) · `WEB-INF/tags/` (54 tags) · `WEB-INF/paw-functions.tld`
- [ ] `webapp/assets/js/` (14 JS legacy) · `webapp/css/` (**la ubicación**: la SPA bundlea su propia copia en `frontend/src/styles/rts/`. **Ojo: no es byte-idéntica** — 8 de 29 archivos difieren, 5 con contenido real distinto (`admin`, `navbar`, `publish`, `profile`, `modals`) y en varios la copia SPA es la que tiene lo nuevo) · `webapp/assets/images/` (copia ya en `frontend/public/`)
- [ ] `controller/` (35 clases) · `form/` (45) · `interceptor/` · `onboarding/` · `dto/` (3 view-DTOs)
- [ ] `validation/` — **purga parcial**: parte se reusa en los DTOs de la API (`B2.8`). Revisar clase por clase.
- [ ] `util/DisplayFormat` — muere si solo lo referencian JSP/TLD. Verificar con grep antes.
- [ ] `WebConfig.java` — **se edita, no se borra**: caen `@EnableWebMvc`, `WebMvcConfigurer`, `viewResolver()`, `multipartResolver()`, `extendMessageConverters()`, `addInterceptors()`, el override de `getValidator()`. Sobreviven `dataSource`, `entityManagerFactory`, `transactionManager`, `messageSource`, `validator()`, `flyway`, `passwordEncoder`, `objectMapper()`, `mailSender`, `taskExecutor` + `@EnableTransactionManagement`/`@EnableAsync`/`@EnableScheduling`.
- [ ] `web.xml` — ya editado en `S-E.1`.

### Ejecución (con preview obligatorio)

- [ ] `diff -rq webapp/src/main/webapp/css frontend/src/styles/rts` y confirmar que la copia de la SPA es **superset** antes de borrar los CSS legacy (hoy 8 archivos difieren).
- [ ] Regenerar la lista exacta contra el estado real del código en ese momento (el manifiesto es la foto de hoy).
- [ ] **Preview de cada borrado** — `git rm -r -n <path>` por cada path del manifiesto. Solo si el preview coincide, repetir sin `-n`.
- [ ] Editar `WebConfig.java` y `web.xml` (edición, no borrado) y revisar el diff.

### Lo que SOBREVIVE a la purga (no tocar)

`frontend/` (el módulo Maven de la SPA) · las 5 capas de dominio (`models`, `persistence-contracts`,
`persistence`, `service-contracts`, `services`) · `webapp/.../api/` (los recursos JAX-RS que crean los Tramos A y B) ·
`webapp/.../auth/` (access handlers + `UserDetailsService` + `JwtTokenService`/`JwtAuthenticationFilter`) ·
`WebAuthConfig.java` · el `WebConfig.java` recortado (`dataSource`, `entityManagerFactory`, `transactionManager`,
`messageSource`, `validator()`, `flyway`, `passwordEncoder`, `objectMapper()`, `mailSender`, `taskExecutor`,
placeholder configurer + `@EnableTransactionManagement`/`@EnableAsync`/`@EnableScheduling`) ·
`webapp/src/main/resources/i18n/` (mails + `ConstraintViolationMapper` + insumo de los bundles de la SPA) ·
`0_Plans/` · `docs/` · `.design-sync/`.

### F-G — verificación post-purga

- [ ] `mvn clean package` verde
- [ ] `find webapp/src/main/webapp/WEB-INF/views -type f | wc -l` → `0` (o el directorio ya no existe)
- [ ] `grep -c "DispatcherServlet" webapp/src/main/webapp/WEB-INF/web.xml` → `0`
- [ ] `cd frontend && npm run test` verde
- [ ] App navegable entera por la UI (login, catálogo, publicar, reservar, aceptar, pagar, devolver, reseñar, admin): **cero JSPs, cero 500 inesperados**
- [ ] Checklist de defensa de `00 §13` recorrido línea por línea contra el código real
- [ ] Push a los dos remotos según corresponda: `github` (`SebasCaules/rent-the-slopes`, rama `main`) es el repo de trabajo; `origin` (Bitbucket de la cátedra) **no se borra** y es el de las entregas — qué y cuándo sincronizar hacia allá es decisión del equipo, entrega por entrega

---

## 10. Tramo E — Despliegue y entrega

**Ningún doc del set cubre esto** (agujero H-01). El runbook termina en `FIN.1`; `docs/setup.md` describe la
app JSP. Esto es lo mínimo para que la entrega exista fuera de la máquina de desarrollo.

- [ ] **`application.properties` del server** — sumar `jwt.secret` (valor robusto, ≥32 bytes aleatorios, **nunca** commiteado), `jwt.access.expiration.seconds`, `jwt.refresh.expiration.seconds`. Verificar `app.base-url` real.
- [ ] **Vaciar `admin.bootstrap.email`** tras el primer deploy — corre en **cada** arranque y re-promueve a un admin degradado o baneado (`docs/setup.md`).
- [ ] **Context-path vs `vite base`** — `D-27` fija `/paw-2026a-10/`. Si el context-path del deploy difiere, los assets dan 404 (R34).
- [ ] **Actualizar `docs/setup.md`** — agregar las claves `jwt.*`, retirar las secciones de JSP/Jetty que la purga deja mintiendo. Está importado por `CLAUDE.md`: queda en contexto de cada sesión.
- [ ] **Verificar que MSW no entra al bundle de producción** — hoy el modo demo vive detrás de `localStorage['rts-mock']` + import dinámico. Un mock en el WAR entregado es un finding directo.
- [ ] **Logs en el server** — ruta accesible, `RollingFileAppender` con `maxHistory`, archivos con prefijo del proyecto. Root `WARN`, `ar.edu.itba` `INFO`. `logback-test.xml` excluido del WAR.
- [ ] **Seed de datos de demo** — no existe procedimiento (`populator.sql` es de tests HSQLDB). Definir qué usuarios/productos/reservas/reportes hacen falta para mostrar las 4 olas, y dejarlo escrito.
- [ ] **Clon de humo** — `git clone` en un directorio aparte + `mvn clean package` verde (pendiente desde F-D).
- [ ] **Regenerar `openapi.yaml`** si cambió algo de `00`/`01 §5` durante el rollout, y re-verificar 30 paths / 49 ops / 35 schemas + cobertura. Re-derivar fixtures MSW si hace falta (S-20).
- [ ] **Guion de demo** — qué se muestra, en qué orden, con qué usuario. La entrega se juega en la defensa.
- [ ] **Decisiones abiertas de `F-D`** — el repo GitHub quedó **público** (criterio propio, no directiva de la cátedra), **colaboradores no invitados**, protección de `legacy-jsp` no aplicada. Cerrarlas o dejarlas asumidas por escrito.

---

## 11. Agujeros declarados (H-01..H-14)

Lo que **ningún** doc del set cubre. Están acá para que no se descubran en la defensa.

| ID | Agujero | Dónde se ataca |
|---|---|---|
| H-01 | Despliegue: no existe procedimiento | [Tramo E](#10-tramo-e--despliegue-y-entrega) |
| H-02 | `CHECK-real` por ola: declarados "pendientes" 6 veces, **nunca definidos como pasos** | [Tramo C](#8-tramo-c--desbloqueo-del-frontend-y-check-real-por-ola) (`CR-0..CR-3`) |
| H-03 | Seed / datos de demo | Tramo E |
| H-04 | **Deep-links de mails (D-04):** el contrato exige `?token=&email=` pero `buildResetUrl`/`buildVerifyUrl` emiten solo `token`, y **ningún paso `B3.x` lo tiene como touch**. Sin esto, reset/verify/reactivate no se pueden redimir | `B3.0.CHECK` |
| H-05 | Apagado de MSW en producción: falta el gate de que `test/msw/` no entra al bundle | Tramo E |
| H-06 | **Tests del backend REST:** `docs/testing.md` prohíbe tests en `webapp/` y `R45` solo obliga tests de frontend → los recursos JAX-RS quedan sin cobertura. Falta la **decisión explícita** y qué se responde en la defensa | [§17](#17-defensa) |
| H-07 | i18n del backend post-purga: sobreviven `messages*.properties` (mails + `ConstraintViolationMapper`) pero `check:i18n` solo mira `frontend/src/i18n/`. Falta gate de paridad de los 4 bundles | Tramo D |
| H-08 | Limpieza documental de la purga: `docs/views-and-jsp.md`, `docs/forms-and-validation.md` y partes de `docs/architecture.md`/`docs/security.md` quedan describiendo código inexistente | Tramo D |
| H-09 | Actualizar `MIGRATION.md`, `CATALOG.md` y `PAW_Directives.md` al cerrar cada tramo: ningún paso los tiene como touch (se sincronizaron a mano el 2026-07-26, junto con `README.md`, `legacy-plans/README.md` y `run.sh status`) | [§19](#19-bitácora-del-maestro) |
| H-10 | Plan de contingencia: no hay corte definido si el backend no llega. Hoy la demo depende del JSP o de MSW. **Decidir antes de arrancar B0**, no durante | ahora |
| H-11 | Gate de performance / N+1 en los recursos nuevos: el contrato exige 1+1 y `COUNT` pero **ningún checkpoint lo verifica** (`show_sql` / conteo de queries). Es el hallazgo estrella de TP2 | agregar a cada `B3.n.CHECK` |
| H-12 | Documentar los headers custom (`X-Rent-Slopes-Resource-Id`, `-Average-Rating`, `-Rating-Count`, `-Report-*`, `X-Access-Token`, `X-Refresh-Token`) en `openapi.yaml` | Tramo E |
| H-13 | Guion de demo + checklist de entrega consolidado | Tramo E · §17 |
| H-14 | `application.example.properties` (lo crea `B1.1`) y `docs/setup.md` sin las claves `jwt.*` | `B1.1` · Tramo E |
| H-15 | **`@Scheduled` de limpieza de tokens vencidos:** `00 §7.1` lo exige junto al TTL corto, pero no existe en el repo, §4.4 declara los flujos de token "se reusan sin tocar" y ningún paso `B3.x` lo tiene como touch. Nadie lo va a escribir | `B3.0.CHECK` |

---

## 12. Deuda abierta y fixes sugeridos

La tabla completa (`A-01..A-10` + `S-01..S-30`) vive en
[`design-sync/plan_hallazgos-app-desde-design-sync.md`](../design-sync/plan_hallazgos-app-desde-design-sync.md)
— **destino único de los fixes sugeridos**. Acá solo los **abiertos**, con su gatillo:

| ID | Qué | Gatillo |
|---|---|---|
| **A-01** | `rent-action-panel.tag` sin ramas `RETURNED`/`RETURN_LATE`: una reserva devuelta le dice al usuario que fue cancelada. **Bug funcional Alta del JSP que hoy sirve la demo.** El lado SPA ya está resuelto | Sesión aparte sobre el JSP, mientras siga sirviendo la demo |
| **S-03** | `RegisterPage` asume login client-side tras `201` con `adminInviteToken` | `CR-0` |
| **S-22** | `ResetPasswordPage` deja los tokens de la redención en storage tras cambiar la password | `CR-0` |
| **S-16** | `Select.tsx` con el mismo patrón de asterisco dentro del `<label>` que S-01 arregló en `TextInput` | Oportunista |
| **S-18** | `Pagination.withPage` reescribe el param `page` a mano en vez de usar las URLs de las rels | Oportunista |
| **S-19** | `ProductPausesPage` no pasa `placeholder` al `DateRangePicker` | Oportunista |
| **S-20** | Drift informativo del `openapi.yaml` vs decisiones más nuevas | **Antes de arrancar B0** |
| **S-23** | `ProductCard`/`RentCard` con `dropdown-menu-end` sin `data-bs-popper`: la clase es un no-op sin el JS de Bootstrap y el menú ancla a la izquierda. No verificado en runtime | Oportunista |
| **S-24** | Overflow horizontal en la landing a ≤390px (`.navbar-container` + `.row.g-5`) | Oportunista |
| **S-25** | Salto de heading h1→h3 en `MyProductReportsPage`. Hoy es paridad fiel del JSP; **post-FIN.1 esa justificación se evapora** | Post-FIN.1 |
| **S-26** | Asimetría `<Button>` vs `<button className>` en `AdminUsersPage` (la motivación del JSP desapareció) | Oportunista |
| **S-27** | Ya aplicado en la copia que bundlea la SPA (`frontend/src/styles/rts/admin.css`: 0 hits). Sobrevive solo en `webapp/src/main/webapp/css/admin.css:2796-2832`, que muere en FIN.1 | Sin acción |
| **S-28** | Tono inconsistente de "pausar publicación": success en `MyListingsPage`, danger en los menús admin | Oportunista |
| **S-29** | `PageLoading` anidado en un `section-secondary` → `<section>` dentro de `<section>` | Oportunista |
| **S-30** | `ReplicateProductPage` perdió el `text-center` de su loading | Sin acción salvo reclamo visual |

**Declinados por decisión (no re-abrir):** `FX-12` (colapsar `Price`/`RentTotalPrice`) y `FX-15` (unificar la API
de headings) — se mantiene la fidelidad del port; consolidación opcional post-paridad (N0-3).
**Pendiente humano:** verificación visual en browser de los hallazgos DS con delta de píxeles (DS-01 error pages,
DS-07/08 RentManage en light+dark, DS-10 auth alerts, DS-20 8px del header) — `./run.sh demo` + navegar.

---

## 13. Gates y comandos

```
./run.sh doctor      # verifica java 21+, node 22.12+, maven, application.properties
./run.sh install     # mvn install -DskipTests + npm ci
./run.sh demo        # SPA con la API mockeada (MSW) — sin backend ni PostgreSQL
./run.sh dev         # SPA contra la API real (necesita ./run.sh api en otra terminal)
./run.sh api         # WAR completo (API + SPA) en Jetty :8080
./run.sh build       # build completo
./run.sh check       # gate: typecheck + lint + paridad i18n + tests front y back
./run.sh swagger     # Swagger UI en http://localhost:9090/swagger-ui/
```

Gates individuales:

| Gate | Comando | Verde hoy |
|---|---|---|
| Tests frontend | `cd frontend && npx vitest run` | 1058/1058 en 122 archivos |
| Typecheck | `cd frontend && npx tsc -b --noEmit` | exit 0 |
| Lint | `cd frontend && npx oxlint` | 0 errores (11 warnings preexistentes) |
| Paridad i18n | `cd frontend && npm run check:i18n` | sin gaps ×3 |
| Tests backend | `mvn test -pl models,persistence-contracts,persistence,service-contracts,services` | 1116 casos |
| WAR | `mvn clean package` | verde |

**Qué gate corre en cada checkpoint:** los `B*.CHECK` exigen `mvn clean package` verde + los curl del paso
(Jetty lo levanta el usuario). Los `CR-*` exigen además la suite frontend verde **con MSW apagado**. `FIN.1`
exige los cuatro gates juntos.

---

## 14. Lo ya hecho (histórico con trazabilidad)

78 pasos cerrados. Se conservan tildados para trazabilidad de la defensa; **no se re-ejecutan**.

### Fase 0 — reconciliación (9 gaps, 2026-07-25)

- [x] **G-01** anexo de reconciliación port↔runbook (`_ANEXO-reconciliacion-port.md`, 54 componentes + deltas D-a..D-h)
- [x] **G-02** commit del port — `7d7f9a95` + `32990cda`
- [x] **G-03** branch de trabajo *(nota: `rest-migration` ya no existe — se pusheó como `github/main`; ver [§18 C-01](#18-conflictos-entre-docs-detectados-el-2026-07-26))*
- [x] **G-04** `02-react-spa.md` degradado a referencia conceptual
- [x] **G-05** `ErrorPage` con creación única en `S-E.4` (`components/`, 5 props, + `RouteNotFound`)
- [x] **G-06** accept-payment cerrado a `PAYMENT_ACCEPTED` en `01:422` y `05 B3.2.5`
- [x] **G-07** referencias a archivos fantasma limpiadas + `_ANEXO-endpoints-inventory.md` reconstruido (96 endpoints cruzados)
- [x] **G-08** triage de la fix-list `03 §8` (6 mueren con la SPA, 4 resueltos en el port, paquete CSS `S-B.4b`, FX-12/FX-15 declinados, A-01 a sesión aparte)
- [x] **G-09** `openapi.yaml` regenerado desde `01 §5` (30 paths · 49 ops · 35 schemas, cobertura 77/77)

### Andamiaje SPA (S-A..S-E)

- [x] **S-A.1–S-A.3 + CHECK** — módulo Maven `frontend`, `frontend-maven-plugin`, `dist/` empaquetado en el WAR — `14067de7`
- [x] **S-B.1–S-B.4 + CHECK** — scaffold Vite, `base` condicional (D-27), estructura de `src/`, `colors.css` byte-idéntico, Manrope (D-26) — `14067de7`. ⚠ **La parte Manrope de `S-B.4` fue revertida** el 2026-07-26 por paridad con el legacy — ver [N0-11](#15-decisiones-tomadas-en-ejecución)
- [x] **S-B.4b** — paquete de fixes CSS compartido (11 ítems: FX-04, FX-08, FX-17, FX-22, FX-23, FX-24/26, FX-25, FX-27, FX-28, A-02) — `70029e40`
- [x] **S-C.1–S-C.4 + CHECK** — `client.ts` con interceptores, parser del header `Link`, `QueryClient`, test de refresh-by-retry — `cfee9f53`
- [x] **S-D.1–S-D.5 + CHECK** — `tokenStore`, `refreshTokens()` real, `AuthContext` + `ProtectedRoute`, páginas mínimas de auth, flujo token-temporal — `cfee9f53`
- [x] **S-E.2–S-E.4** — theme pre-paint inline, `document.title` por ruta, `ErrorPage` parametrizado (6 códigos) — `cfee9f53`
- [ ] `S-E.1` y `S-E.CHECK` → [Tramo C](#8-tramo-c--desbloqueo-del-frontend-y-check-real-por-ola) (bloqueados por backend)

### Las 36 pantallas (S-F0..S-F3)

- [x] **Ola 0 (S-F0.0–S-F0.9, 10 pasos)** — componentes base + `/login`, `/register`, `/reset-password`, `/verify-email[/sent]`, `/account/reactivate`, `/profile`, `/onboarding/pickup-spot`, error pages, `/admin/users` — `f6b77427`
- [x] **Ola 1 (S-F1.0–S-F1.13, 14 pasos)** — componentes compartidos + landing, catálogo, detalle, availability, my-listings, publish, edit, replicate, statistics, pauses, favorites, history, locations/request — `202ff52d` + `ec87d218`
- [x] **Ola 2 (S-F2.0–S-F2.4, 5 pasos)** — `RentTabs`/`RentCard`/`DashboardRowGroup` + `/dashboard/rents`, `/dashboard/received`, `/rents/:id`, `/rents/:id/review`
- [x] **Ola 3 (S-F3.0–S-F3.10, 11 pasos)** — componentes admin + las 8 pantallas admin y las 3 de my-listings/reports

Cada pantalla pasó verificación adversarial contra los 12 estándares de `04 §1` antes de cerrarse.

### Transversales

- [x] **S-G.1–S-G.3** — bundles es/en/fr generados desde `messages*.properties` (41 namespaces ×3), wiring `react-i18next` + `<html lang>` + `Accept-Language`, barrido final de hardcodeados
- [x] **S-H.1** (lado frontend) — hash de contenido + code-splitting en 5 grupos de rutas (7 archivos JS en `dist/`). *La parte de headers del WAR queda en [Tramo C](#8-tramo-c--desbloqueo-del-frontend-y-check-real-por-ola).*
- [x] **S-I.1–S-I.2** — tests transversales (parser `Link`, interceptor 401→refresh→retry / 403 no refresca, mapeo `ErrorDto`→campos) + corrida completa verde
- [ ] `S-H.2` → Tramo C (backend puro)

### Auditorías cerradas

- [x] **F7 — auditoría final del pipeline frontend** (2026-07-25): 7 auditores horizontales + verificación adversarial, 20 findings → 12 confirmados → 12 corregidos. Sin hallazgos altos abiertos.
- [x] **Dictamen design-system** (2026-07-26): 20 hallazgos DS-01..DS-20 en 5 tramos verificados + auditoría final adversarial. Ver [`audits/design-system/`](../audits/design-system/TODO_design-system.md). Dejó la deuda S-27..S-30.

---

## 15. Decisiones tomadas en ejecución

Se conservan porque **cierran preguntas que un ejecutor volvería a abrir**.

| ID | Decisión |
|---|---|
| **N0-1** | `S-E.1`/`S-E.CHECK` tienen dependencia dura de backend B0: quedan BLOCKED. El resto del frontend corrió mock-first (MSW) |
| **N0-2** | `ErrorPage` se crea UNA vez en `S-E.4`, en `components/`, con `{code, icon?, headingKey?, descKey?, ctaKey?}` + wrapper `RouteNotFound` |
| **N0-3** | FX-12 y FX-15 **declinados**: se mantiene la fidelidad del port. A-01 va en sesión aparte sobre el JSP |
| **N0-4** | Paso nuevo `S-B.4b` (paquete de fixes CSS compartido): la SPA bundlea los `webapp/css/*.css` reales, así que el JSP se beneficia gratis |
| **N0-5** | Mecanismo de refresh: ante `401 TOKEN_EXPIRED` → `POST /auth` con `Authorization: Bearer <refresh>` → 200 + ambos tokens rotados → reintento único. `403` nunca se refresca |
| **N0-6** | Las 3 filas ⚠ del anexo de endpoints están cubiertas por contrato: `POST /account/reactivate` → token temporal (D-05) · `GET /rents/{id}/review` → elegibilidad derivada del `RentDto` · `GET /verify-email` → D-04 |
| **N0-7** | `frontend.node.version` = **v22.12.0** (no v20.11.0): Vite 8 exige `^20.19 \|\| >=22.12`. **`05 §S-A.2` nunca se parcheó** — ver [§18 C-03](#18-conflictos-entre-docs-detectados-el-2026-07-26) |
| **N0-8** | El paquete CSS `S-B.4b` (`70029e40`) vivía en el branch `rest-migration`. **Inaplicable hoy**: ese branch es el `main` actual, el cherry-pick ya está de hecho |
| **N0-9** | El runtime de `react-i18next` se adelantó a la Ola 0: namespaces por pantalla con las claves reales de `messages*.properties`. Cero texto hardcodeado desde la primera pantalla |
| **N0-10** | El CSS completo del design system se bundlea en la SPA (`frontend/src/styles/rts/*.css` = copia de `webapp/css/*.css` en el orden de `head.jsp`) + bootstrap 5.3.8 / bootstrap-icons 1.11.3 por npm |
| **N0-11** | **`D-26` REVERTIDA (2026-07-26): la SPA NO carga Manrope.** `S-B.4` había agregado un `<link>` de Google Fonts en `index.html` porque `typography.css` declara `"Manrope"` primera en el stack de `.text`. Verificado en browser: cargaba de verdad (6 pesos) y los títulos pasaban a Manrope. Pero `head.jsp` **nunca** la sirvió — no tiene link ni `@font-face` en todo `webapp/src/main/` — así que la app entregada siempre renderizó el fallback. Prevalece la **paridad visual con el legacy** sobre la intención declarada en el CSS. El `<link>` se quitó; `typography.css` queda intacto (el JSP tiene la misma declaración muerta). El propio `D-26` contempla la vuelta atrás: *"si en la demo se prefiere el fallback, basta quitar el link"*. Render resultante = legacy exacto: `.text` (títulos vía `H1..H4`) en **Avenir Next**, todo lo demás en la fuente del sistema vía `--bs-body-font-family`. Medido: título 469 px, idéntico a forzar `"Avenir Next"`, contra 384 px del control `serif`. Commit `674a1104` |

**Decisiones de integración con impacto backend** (las 21 `D-nn` que el ejecutor backend **debe** leer aunque
vivan en un doc "de frontend" — detalle en [`04 §2`](final/04-frontend-transfer-spec.md)):
`D-02`/`D-03` (availability por rol, denormalizado) · `D-04` (mails con `?token=&email=`) · `D-05` (self-reactivación
sin endpoint propio) · `D-08` (derivados de user solo para self) · `D-09` (`{city, region}`) · `D-11` (un solo MIME
`token-request` para reset/verify/reactivate) · `D-12` (`stale`) · `D-13` (reorden de imágenes por lista ordenada) ·
`D-14` (labels de statistics como clave i18n) · `D-15` (patrón conexión en favoritos/history) · `D-16` (`owner=`
ajeno → 403) · `D-17` (`{source:id}`) · `D-18` (invite POST-first con 409 `USER_EXISTS`) · `D-19` (MIME decorated
de reports, agregados en headers) · `D-20` (timeline por `admin-actions?report={id}`) · `D-21`
(`conflictOfInterest`) · `D-22` (`groupBy=provider` para el leaderboard) · `D-23` (conversation como ≤2 mensajes
sin migrar schema) · `D-24` (`{enabled, reason?}`) · `D-27` (`base` del bundler = context-path del WAR).

---

## 16. Mapa de documentos del set

| Doc | Qué es | Estado |
|---|---|---|
| **[PLAN_MAESTRO.md](PLAN_MAESTRO.md)** (este) | Checklist único + guidelines + estado | **Entrada** |
| [`final/00-decisiones-y-convenciones.md`](final/00-decisiones-y-convenciones.md) | **El contrato REST (SSOT).** R1–R47, P1–P15, checklist de defensa, reglas por recurso | Vigente — mandatorio |
| [`final/01-backend-rest-api.md`](final/01-backend-rest-api.md) | Backend: teoría + **§5 con los 76 endpoints** (firma de servicio, DTO, access handler, ola) | Vigente — se abre en cada paso `B3.x` |
| [`final/03-frontend-design-system.md`](final/03-frontend-design-system.md) | Design system verificado: tokens light/dark, los 54 tags con props, patrones JS/UX, a11y, i18n | Vigente — **referencia congelada**. Su §8 (fix-list FX) ya fue triageada en G-08: **no re-abrir** |
| [`final/04-frontend-transfer-spec.md`](final/04-frontend-transfer-spec.md) | 36 pantallas + 12 estándares React + **27 decisiones D-01..D-27** | Vigente — las `D-nn` son contrato |
| [`final/05-execution-runbook.md`](final/05-execution-runbook.md) | Los 141 pasos con texto literal, done-test y rollback | Vigente — **el original de cada paso** |
| [`final/06-orquestacion-frontend-e2e.md`](final/06-orquestacion-frontend-e2e.md) | Cómo se ejecutó el tramo frontend multi-sesión (jerarquía N0/N1/N2/N2v, build→verify adversarial, presupuestos en tokens) | Vigente como **plantilla** — está escrito para el frontend ya ejecutado; para el backend se re-instancia el método, no se sigue al pie |
| [`final/_ANEXO-reconciliacion-port.md`](final/_ANEXO-reconciliacion-port.md) | Deltas D-a..D-h, los 54 componentes portados con sus trampas, los 20 de creación nueva, **el triage completo de los 28 FX + 10 A** | Vigente — su §3 ya está consumido; §5 es la única jurisprudencia del triage |
| [`final/_ANEXO-endpoints-inventory.md`](final/_ANEXO-endpoints-inventory.md) | Las 96 filas MVC → endpoint REST → ola (96 = 80 mapeados + 15 que mueren con la SPA + 1) | Vigente — **evidencia de cobertura e input del manifiesto de purga** |
| [`swagger-ui/openapi.yaml`](swagger-ui/openapi.yaml) + `index.html` + `run-swagger.sh` | Spec ejecutable (artefacto de defensa) + viewer | Vigente — **artefacto**, no plan. Se regenera si cambia `00`/`01 §5` |
| ~~`final/README.md`~~ | Índice del set | **Archivado** → reemplazado por este doc |
| ~~`final/02-react-spa.md`~~ | Teoría de las fases A–I del andamiaje SPA | **Archivado** — 100 % redundante con `05`/`00`/`04` y con 4 puntos stale. Se conserva por su bloque "Stack" (por qué React+Vite y no NextJS) como material de defensa |
| ~~`final/EXEC_STATE.md`~~ | Estado vivo del pipeline | **Archivado** — el estado son los checkboxes de este doc |

Los archivados viven en [`legacy-plans/rest-migration/final-superseded/`](../legacy-plans/rest-migration/final-superseded/).

---

## 17. Defensa

### Checklist de `00 §13` (recorrer contra el código antes de entregar)

- [ ] Cada recurso = **una** URN; sin acciones-verbo, sin filtros-como-recurso, sin dos-URLs-mismo-recurso.
- [ ] Atributos (`password`/`role`/`status`/foto) por `PATCH`; `averageRating` solo lectura vía MIME decorated sobre `GET`.
- [ ] `POST`→`201`+`Location` sin body · `PATCH`→`200`+entidad · `DELETE`→`204`.
- [ ] `_links` poblados de verdad en cada respuesta; el cliente no construye URLs.
- [ ] Paginación en `Link` header + `X-Total-Count`, `COUNT` no select-all, toda lista paginada.
- [ ] Stateless: sin `JSESSIONID`; access en `X-Access-Token`, request con `Bearer`; refresh single-use rota ambos; refresh-by-retry.
- [ ] Basic en base64; authz delegada a Spring Security; sin chequeos manuales de credenciales.
- [ ] CORS: mismo origen (SPA dentro del WAR); sin wildcard ni localhost en prod; `permitAll()` sobre `ignoring()`.
- [ ] Favoritos: saber defender el **patrón conexión** y por qué no es `PUT`.
- [ ] `ExceptionMapper` por status; `jersey-bean-validation` presente; mensajes localizados por `Accept-Language`.
- [ ] DTOs sin PII, sin `java.sql`, sin agregados no seteables; imágenes binario+headers, nunca base64.
- [ ] Cache no condicional **+** file-revving juntos; ETag para imágenes de BD; el cliente no pisa el cache.
- [ ] SPA: estado en la URL (bookmark/refresh/back-forward andan); deep-link no da 404; `<title>` por página; interceptor central; tests de lógica.
- [ ] Módulo `frontend` Maven; `mvn clean package` produce el WAR completo y deploya.
- [ ] Jersey detrás de OEMIV + Spring Security; `@Transactional` solo en services.

### Preguntas a tener respondidas

- **"¿Por qué el MIME type dispara el mail de reset?"** — Es el único punto donde nuestra consulta roza R22. Respuesta: es una **representación/variante del recurso `user`**, no una operación nueva; el `PATCH`-blanqueo queda documentado como alternativa (`00 §7`).
- **"¿Por qué favoritos usa `POST` con id en el body y no `PUT`?"** — Relación N–N pura sin id propio: lo que se crea es la **conexión**, mismo caso que producto–imagen, que la consulta avaló (`00 §9`).
- **"¿Dónde están los tests del backend REST?"** — **Sin respuesta escrita hoy** (agujero H-06): `docs/testing.md` prohíbe tests en `webapp/` y `R45` solo obliga tests de frontend. Decidir la postura antes de la defensa.
- **"¿Por qué CSRF está deshabilitado?"** — Es correcto en una API stateless y es el patrón que mostró la cátedra (`docs/security.md`). Está adjudicado en [`ADJUDICACIONES.md`](../audits/ADJUDICACIONES.md): no es finding.
- **"¿Por qué React+Vite y no NextJS?"** — NextJS depende de Node en runtime y el server de la cátedra solo tiene Tomcat. Vite da file-revving, minificación y tree-shaking sin runtime propio.

**Artefactos a mostrar:** Swagger UI (`./run.sh swagger`) · el WAR único con la SPA adentro · las dos suites
de tests verdes · `openapi.yaml`.

---

## 18. Conflictos entre docs detectados el 2026-07-26

Verificados contra el repo. **Este documento ya usa los valores correctos**; se listan para que nadie
"corrija" el maestro hacia el número viejo, y para poder saldarlos cuando se toque cada doc.

| ID | Conflicto | Valor correcto |
|---|---|---|
| C-01 | `EXEC_STATE` y G-03 dan por creada la rama **`rest-migration`**; `git branch -a` solo tiene `main` y `legacy-jsp` | El trabajo está en **`main`**. N0-8 (cherry-pick de `S-B.4b`) es **inaplicable**: ya está |
| C-02 | Tres cardinalidades de tests frontend: 996/119 (veredicto F7), 993/119 (`S-I.2`), 1058/122 (real). `MIGRATION.md` ya fue corregido | **1058 en 122 archivos** |
| C-03 | `05 §S-A.2` dice `frontend.node.version = v20.11.0`; el `pom.xml` real y N0-7 dicen **v22.12.0** | **v22.12.0** — un ejecutor que siga `05` al pie de la letra rompe el build |
| C-04 | "rollout en **5 olas**" (`01`, `README`, `CATALOG`) vs **4 olas** backend (`05`, `EXEC_STATE`) | **4 olas** (`B3.0`..`B3.3`) |
| C-05 | Tres cardinalidades de endpoints: ~96 · 96=80+15+1 · 77/77 · 76 | Frase canónica: **96 endpoints MVC colapsan en 76 URNs REST; el spec cubre 77 operaciones** |
| C-06 | ~~`CATALOG.md` y `MIGRATION.md` con fecha 2026-07-25 y entradas del 26~~ | **Saldado el 2026-07-26** |
| C-07 | `README` y `03` describen la fix-list `03 §8` como "**no aplicada**"; G-08 la dio por triageada | **Triageada.** No re-abrir los 28 ítems |
| C-08 | `S-B.4b` (creado por N0-4) **no tiene fila** en la tabla de pasos ni entra en el conteo de 141 | Está hecho (`70029e40`); acá figura tildado |
| C-09 | `S-11` figura abierto y cerrado a la vez (su estado remite a `S-17`, que es otra fila) | Cerrado por decisión |
| C-10 | `04` quedó describiendo claves i18n que el código ya no usa (S-04/S-05/S-06 se cerraron a favor de la implementación) | Manda la implementación |
| C-11 | `02` sigue afirmando 4 cosas falsas (base Vite fija, ola de `/locations/request`, storage semi-abierto, sin pasos `FIN`) | Archivado |
| C-12 | `ErrorPage` con dos ubicaciones en circulación | `components/` con 5 props (N0-2) |
| C-13 | G-06 cerrado en `01` y `05` pero el done-test de `B3.2.5` quedó con `{status:ACTIVE}` | **`PAYMENT_ACCEPTED`** |
| C-14 | `F-D` figura "✅ (parcial)" con 3 decisiones abiertas debajo (repo público, colaboradores sin invitar, `legacy-jsp` sin proteger) | [Tramo E](#10-tramo-e--despliegue-y-entrega) |
| C-15 | `docs/security.md` documenta **3** access handlers; el código tiene **5** (+1 que crea `B3.0.1`) | 5 hoy, **6** tras `B3.0.1` |

**Además, sin commitear:** 137 archivos, incluidos `MIGRATION.md`, `run.sh` y `0_Plans/audits/design-system/`
completo — que `CATALOG.md` ya indexa. `git log` **no refleja el estado real de la SPA**.

---

## 19. Bitácora del maestro

**Qué se toca acá:** el estado (checkboxes + commit), los agujeros que se cierran, la deuda que se salda, los
conflictos de §18 cuando se saldan.

**Qué NO se toca acá:** las reglas del contrato (van en `00` y se re-copian a §3), el texto literal de un paso
(va en `05`), la descripción de un fix sugerido (va en la tabla `S-nn` de design-sync).

**Al cerrar cada tramo:** tildar sus checkboxes con el commit, actualizar el contador de §2, y re-sincronizar
`MIGRATION.md` §2 (tabla de estado del pipeline), `CATALOG.md` y `PAW_Directives.md`. Los tres se sincronizaron
a mano el 2026-07-26, pero **ningún paso los tiene como touch** (agujero H-09), así que vuelven a quedar viejos
solos. Lo mismo `./run.sh status`, que lee los checkboxes de este archivo.

| Fecha | Cambio |
|---|---|
| 2026-07-26 | Creado. Consolida los 12 docs de `rest-migration/`; absorbe `final/README.md`, `final/EXEC_STATE.md` y `final/02-react-spa.md` (archivados en `legacy-plans/rest-migration/final-superseded/`); estado verificado empíricamente contra `main` @ `d6738b13` |
| 2026-07-26 | **`D-26` revertida** — la SPA deja de cargar Manrope: se quita el `<link>` de Google Fonts de `frontend/index.html` para que los títulos rendericen como en el JSP entregado (Avenir Next) en vez de Manrope. Nueva decisión **N0-11**; `S-B.4` marcado como parcialmente revertido en §14. Verificado en browser sobre `localhost:5173` + gate verde (build 7 chunks, 1058 tests). Sin cambios en `frontend/src/styles/rts/` — las 3 copias que se habían tocado volvieron a ser byte-idénticas al `webapp/css/`. Quedó dentro de `674a1104`, un commit-barrido cuyo mensaje (*"refactor: rename files and add loading states…"*) no menciona el font: buscar por `N0-11`, no por el mensaje |
| 2026-07-26 | Agregada la sección **Resumen — los 95 pasos de un vistazo** al inicio (antes de §0): una fila por bloque (`B0`, `B1`, `B2`, olas 0-3, tramos C/D/E) con qué hace, por qué y qué archivos toca. Es índice, no estado: los checkboxes de §6-§10 siguen siendo el único registro de lo hecho |
| 2026-07-26 | Verificación adversarial (4 ejes: completitud de pasos · fidelidad de reglas · exactitud de números · coherencia del archivado). 17 hallazgos crudos → **14 confirmados y corregidos**: `run.sh status` reapuntado al maestro (el archivado lo había roto), `PAW_Directives.md`/`README.md`/`legacy-plans/README.md`/`final/06` reapuntados, R30b completado con la cláusula `permitAll()` sobre `ignoring()` (+ touch nuevo en `B1.5`), el CSS deja de declararse "byte-idéntico" (8 de 29 difieren) y suma un `diff` obligatorio antes de la purga, la lista de `D-nn` backend pasa de 15 a 21, `H-15` (el `@Scheduled` de limpieza de tokens que nadie iba a escribir), y los commits `f6b77427`/`202ff52d` recuperados en §14 |
