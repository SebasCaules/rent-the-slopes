# 05 — SPA Frontend (React+Vite / Angular)

> **Parte de la migración REST.** La SPA reemplaza las JSP server-side y consume la API REST (Jersey/JAX-RS) descrita en [`API_DOCUMENTATION.md`](API_DOCUMENTATION.md). Este plan cubre **solo el frontend**: estructura del proyecto, build+hosting desde el WAR, auth por token, routing client-side, i18n, consumo de la API, testing y el mapeo de cada pantalla JSP actual a su componente/ruta de la SPA.
>
> **Fuentes:** `wiki/concepts/spa-frontend.md` (canónica), `wiki/sources/clase-8-spa-frontend.md`, `API_DOCUMENTATION.md` §3 (auth/token), §4 (paginación `Link`), §9 (SPA), §10 (P9/P10/P11).
>
> **Estado del repo (HEAD):** Spring 5.3.33 · Java 21 · Maven multi-módulo (`webapp`, `services`, `service-contracts`, `persistence`, `persistence-contracts`, `models`) · **sin módulo frontend, sin Jersey, sin JWT todavía** · 43 JSPs en `webapp/src/main/webapp/WEB-INF/views/`. Este plan asume que `01`–`04` (Jersey + auth JWT + DTOs + ExceptionMappers + paginación `Link`) ya están en marcha o resueltos en paralelo.

---

## Objetivo

Construir una **Single Page Application** que reemplace el frontend JSP/JSTL renderizado server-side por un **thick client** que corre en el browser y consume la API REST vía JSON. Toda la lógica de presentación, routing y manejo de estado pasa al cliente; el server deja de renderizar HTML y solo expone recursos REST (+ sirve los estáticos de la SPA).

**Trade-off central que asumimos (de la clase 8):** la SPA tiene que descargar *nuestra* lógica **y** la del framework antes de ser usable → peor first impression. Se mitiga con bundling + minificación + cache no condicional + file revving (Fase 2). A cambio se gana dinamismo (sin recarga de pantalla) y separation of concern (front desacoplado del back).

> **La validación se hace dos veces.** En una SPA la validación client-side **no reemplaza** la server-side: la API sigue validando con `@Valid` + `ConstraintViolationMapper` (ver `API_DOCUMENTATION.md` §8.2). La SPA valida para UX (feedback inmediato), no por seguridad.

---

## Decisión de framework — P10

La cátedra **descarta NextJS**: NextJS depende de un **servidor de Node** en runtime (para su SSR) y **Pampero solo tiene Tomcat**, no Node. Quedan dos caminos viables, ambos buildean a **estáticos servidos por Tomcat** (sin SSR, sin Node en runtime — el Node solo se usa en *build-time*):

| | **React + Vite** (recomendado) | **Angular** |
|---|---|---|
| Filosofía | Non-opinionated, solo view layer | Heavily opinionated, enterprise, "todo dado" |
| Decisiones a tomar | Muchas (sumar router, estado, i18n, http client a mano) | Pocas (viene resuelto), solo **resolver i18n** |
| Router | React Router (la cátedra menciona Tanstack como alternativa) | Angular Router (incluido) |
| Build | **Vite** (esbuild + Rollup; rápido, file revving y minificación out of the box) | Angular CLI (esbuild) |
| i18n | `react-i18next` | `@angular/localize` |
| Testing | Vitest + React Testing Library | Jasmine/Karma o Vitest |
| Peso / curva | Más liviano, más control, ecosistema enorme (~84% usage statolfjs 2023) | Más pesado, más guiado, menos leeway |

**Recomendación: React + Vite.** Es lo más liviano y flexible, Vite da file revving + minificación + tree-shaking sin config, y NO arrastra el problema de NextJS (es un build a estáticos puros). El costo es sumar 3-4 librerías a mano (router, i18n, http). Angular es defendible si se prefiere "todo resuelto" a costa de peso.

> **Clave para la final, valga el framework que sea:** el build produce **estáticos** (`.html`/`.js`/`.css` con hash) que Tomcat sirve como archivos. **No hay SSR ni runtime de Node en producción.** Si se elige React hay que **sacar explícitamente cualquier dependencia de SSR** (por eso NO NextJS).

> **P10** — ¿React+Vite o Angular? ¿`frontend-maven-plugin` para hostear desde el WAR está OK? (consolidado en §10 de `API_DOCUMENTATION.md`). **El resto de este plan usa React+Vite como hipótesis de trabajo**; si se cierra en Angular, los nombres de librería cambian (`@angular/localize`, Angular Router, `HttpInterceptor`) pero las fases son idénticas.

---

## Fase 1 — Estructura del proyecto frontend

**Dónde vive el front.** Dos opciones; elegir según el `frontend-maven-plugin`:

- **(A — recomendada) Módulo Maven nuevo `frontend/`** al nivel de los demás módulos. Se agrega a `<modules>` del `pom.xml` padre **antes de `webapp`** (para que se ejecute primero — ver Fase 2). El módulo `frontend` corre el `frontend-maven-plugin`, buildea la SPA, y empaqueta el resultado como recurso que `webapp` consume.
- **(B) Dentro de `webapp/src/main/frontend/`** y el `frontend-maven-plugin` se configura directamente en `webapp/pom.xml`, copiando el bundle a `webapp/src/main/webapp/`. Menos módulos, pero acopla el ciclo de build del front al del WAR.

La wiki dice textual: *"agregar la dependencia del módulo frontend para que se ejecute primero"* → favorece **(A)**, módulo aparte. Decisión a confirmar con el equipo (no es de cátedra, es interna).

**Package manager:** `npm` (el más estándar y el que `frontend-maven-plugin` instala nativo). `pnpm`/`yarn`/`bun` son alternativas más rápidas pero agregan fricción con el plugin.

**Bundler:** **Vite** (esbuild en dev, Rollup en build). Da dev server con HMR, y en `vite build` produce el bundle minificado + tree-shaken + con **hash en los nombres** (file revving) sin configuración extra.

**Estructura de carpetas propuesta (React+Vite):**

```
frontend/                          (o webapp/src/main/frontend/)
├── pom.xml                        (solo si es módulo Maven — corre frontend-maven-plugin)
├── package.json
├── vite.config.ts                 (base path = context path del WAR, ej. "/paw-2026a-10/")
├── index.html                     (único entry point de la SPA)
├── public/                        (favicon, assets que no pasan por el bundler)
└── src/
    ├── main.tsx                   (bootstrap: Router + i18n provider + AuthProvider)
    ├── api/
    │   ├── client.ts              (fetch wrapper / interceptor: Bearer + 401 + Accept-Language)
    │   ├── pagination.ts          (parser del header Link → {next,prev,first,last})
    │   └── resources/             (products.ts, rents.ts, users.ts, reports.ts, ...)
    ├── auth/
    │   ├── AuthContext.tsx        (token en storage, login/logout, user actual)
    │   └── ProtectedRoute.tsx     (gate de rutas; redirect a /login si no hay token)
    ├── routes/                    (un componente por ruta — ver mapeo de pantallas)
    ├── components/                (product-card, calendar, modal, rating-stars, paginator...)
    ├── i18n/
    │   ├── index.ts               (config react-i18next)
    │   └── locales/{es,en,fr}.json
    └── hooks/                     (useProducts, useRent, usePagination...)
```

`vite.config.ts` debe setear `base` al **context path** del despliegue (`/paw-2026a-10/`) para que los assets con hash y el router resuelvan bien detrás del context path de Tomcat (mismo problema que `<c:url>` resolvía en JSP).

---

## Fase 2 — Build + hosting desde el WAR

**Objetivo:** `mvn package` (desde la raíz) produce un WAR que contiene backend + SPA buildeada, listo para deploy en Tomcat/Pampero. Sin Node en el server.

### 2.1 `frontend-maven-plugin`

Usar **`com.github.eirslett:frontend-maven-plugin`** (`github.com/eirslett/frontend-maven-plugin`) — el bridge entre Maven y JS. En el `pom.xml` del módulo frontend (o de `webapp`):

1. **`install-node-and-npm`** — descarga Node+npm en *build-time* (versión fija, ej. `v20.x`). Esto NO mete Node en el WAR; es solo para construir.
2. **`npm install`** — instala las dependencias del `package.json`.
3. **`npm run build`** (`vite build`) — produce el bundle minificado con file revving en `frontend/dist/`.
4. **Copiar el bundle** a `webapp/src/main/webapp/` (vía `maven-resources-plugin` o el `outputDirectory` del build) para que el `maven-war-plugin` lo empaquete dentro del WAR.

Como la versión del plugin y de Node deben centralizarse, declarar las versiones en el **`<dependencyManagement>` / `<properties>` del POM padre** (regla del proyecto: nada de versiones en POMs hijos — ver `docs/setup.md`).

**Orden de módulos:** agregar el módulo `frontend` a `<modules>` del padre **antes de `webapp`** y declarar la dependencia de `webapp` sobre `frontend` (o el orden reactor) para que el front se buildee primero y sus estáticos estén disponibles cuando se empaqueta el WAR.

### 2.2 File revving + Cache-Control + `UnconditionalCacheFilter`

**File revving** (revision + versioning): Vite ya genera nombres con hash (`index-a3f9c2.js`, `main-7b1e.css`). Archivo nuevo → hash nuevo → nombre nuevo → el browser lo baja; si el nombre no cambió, lo sirve de cache **para siempre sin preguntar**. Esto es lo que habilita el **cache no condicional** (más agresivo que el condicional, que siempre hace un request de chequeo).

Para que el browser cachee agresivamente esos assets hasheados, el server debe mandar `Cache-Control` largo + `immutable`:

```java
// header en las responses de estáticos
response.setHeader("Cache-Control", "public, max-age=" + MAX_TIME + ", immutable");
```

Dos lugares (de la wiki §7):

- **Resource handlers de Spring:** `registry.setCachePeriod(MAX_TIME)` para los handlers que sirven los assets de la SPA.
- **`UnconditionalCacheFilter`** (a implementar, p.ej. `ar.edu.itba.paw.webapp.config.UnconditionalCacheFilter`) registrado en `web.xml`, que setea el `Cache-Control` para **todas** las responses de assets:

```xml
<filter>
  <filter-name>unconditionalCacheFilter</filter-name>
  <filter-class>ar.edu.itba.paw.webapp.config.UnconditionalCacheFilter</filter-class>
</filter>
```

> **El `index.html` NO debe cachearse agresivamente** (no tiene hash en el nombre): si se cachea immutable, el browser nunca ve la versión nueva que apunta a los nuevos hashes de JS/CSS. Servir `index.html` con `Cache-Control: no-cache` (revalidación condicional) y solo los assets con hash como `immutable`. El `UnconditionalCacheFilter` debe excluir `index.html` (y las rutas de la SPA que forwardean a él).

### 2.3 Deep links de la SPA vía Jersey `forwardOn404`

La SPA es un **único punto de entrada** (`index.html`) con routing client-side. Si el usuario refresca en `/products/34` o pega un deep link, el browser pide `GET /products/34` al server — pero esa es una **ruta de la SPA**, no necesariamente un recurso de la API que devuelva HTML.

Solución de la migración (ver `API_DOCUMENTATION.md` §0 y §9): Jersey se monta como **filtro en `/*` con `forwardOn404=true`**. Cuando la API no matchea un recurso (404), Jersey **forwardea** al contenedor, que sirve el estático correspondiente (o `index.html` como fallback para que el router client-side resuelva la ruta). Esto deja:

- Convivencia API + estáticos en el mismo context path.
- Deep links / refresh / bookmark de la SPA funcionando (caen siempre en `index.html`, el router resuelve la vista).
- El `filter-mapping` de Jersey va **detrás** de `openEntityManagerInViewFilter` y `springSecurityFilterChain` en `web.xml`.

> El detalle de configuración de Jersey vive en los planes `01`–`03`; acá solo se documenta que **el frontend depende de `forwardOn404`** para que los deep links no devuelvan 404 crudo.

---

## Fase 3 — Auth (token JWT en el cliente)

La API es **stateless** (ver `API_DOCUMENTATION.md` §3): `POST /auth {email, password}` → `201 {token, user:{...}}` (token también en header; `/auth` es el recurso "autenticación", sin verbo en la URL). La SPA guarda el token y lo manda en cada request:

```
Authorization: Bearer <JWT>
```

### 3.1 Dónde guardar el token — trade-off del apunte (clase 8 slide 26)

| Storage | Riesgo | Notas |
|---|---|---|
| **Local Storage** | **XSS** — cualquier script inyectado lee el token | Control total de cuándo se manda (solo en requests de la API); no va en assets |
| **Cookie** | **MITM** + se manda en **todos** los requests (incluidos assets) → overhead de red; menos control de cuándo se envía | Mitigable con `HttpOnly`+`Secure`+`SameSite`, pero `HttpOnly` impide leerla desde JS |

La cátedra presenta el trade-off sin imponer uno (decisión del lado SPA). **Recomendación: Local Storage** (control explícito de cuándo se manda el `Authorization` header, no contamina los requests de assets, y la app ya tiene `<c:out>`/escaping disciplinado que mitiga XSS — que en la SPA se traduce a NO usar `dangerouslySetInnerHTML` con datos de usuario). Si se prioriza mitigar XSS sobre MITM, ir a cookie `HttpOnly`.

### 3.2 Cliente HTTP central / interceptor

Un único `api/client.ts` (wrapper de `fetch` o `axios` con interceptor) que:

1. **Inyecta `Authorization: Bearer <token>`** en cada request si hay token.
2. **Inyecta `Accept-Language`** con el locale activo de la SPA (para que el `ConstraintViolationMapper` localice los errores — ver Fase 5/6).
3. **Inyecta `Accept`** con el media type correcto (content negotiation — ver Fase 6).
4. **Maneja 401** (sin token / token inválido / expirado): limpia el token guardado y **redirige a `/login`** (preservando la ruta destino para volver tras loguearse, equivalente al `?next=` actual).
5. **Maneja 403** (sin permiso / ownership): redirige a una vista de "no autorizado" (manejada client-side).

> **Logout:** stateless ⇒ el cliente **descarta el token** del storage y redirige a `/login`. No hay request de logout obligatorio (`API_DOCUMENTATION.md` §3, P3 sobre revocación server-side). Refresh token P2.

---

## Fase 4 — Routing (client-side)

`react-router` (o Tanstack Router, que la cátedra menciona como alternativa preferida por el docente; Angular Router si Angular).

**Reglas de la clase 8 (slide 19):**

- La **URL debe reflejar la vertical** (modelo mental): `/products/34`, `/rents/12`, `/admin/users` — replicar lo que en Spring venía "gratis".
- **Refresh / bookmark / link compartido caen SIEMPRE en la misma vista** (gracias a `forwardOn404` + `index.html` fallback de Fase 2.3).
- **Redirects y cambios de vista son internos:** salvo por fetch de datos, cambiar de ruta **NO dispara un nuevo request de página** al server.
- **404 / 403 se manejan mayormente en el cliente** (rutas no matcheadas → componente `NotFound`; respuestas 403 de la API → vista `Forbidden`).
- **Las rutas del front pueden NO matchear las llamadas a la API.** Ejemplo: la ruta SPA `/catalog` consume `GET /products?...`; la ruta `/my-rents` consume `GET /rents?role=renter`. No asumir 1:1 ruta-URL ↔ endpoint-API.

**Rutas protegidas:** un componente `ProtectedRoute` que chequea el token (y el rol para `/admin/*`) y redirige a `/login` si falta. Esto es defensa de UX — la **autorización real la sigue haciendo el server** (Spring Security `@PreAuthorize` + access handlers reutilizados, ver `API_DOCUMENTATION.md` §3). La SPA oculta/muestra según el rol del `user` que vino en el login, igual que `<sec:authorize>` ocultaba en JSP, pero nunca confía en eso para seguridad.

---

## Fase 5 — i18n — P9

La SPA tiene sus **propios bundles** de traducción (la cátedra: *"el server solo localiza los errores vía `Accept-Language`"*). El `MessageSource`/4 bundles `messages*.properties` del backend dejan de servir textos a la vista — solo localizan mensajes de error de validación que devuelve el `ConstraintViolationMapper`.

- **React:** `react-i18next` con bundles `src/i18n/locales/{es,en,fr}.json`. **Angular:** `@angular/localize`.
- Cubre **pluralización**, **interpolación de variables**, y **formatos de fecha/hora/moneda por locale** (esto último reemplaza el helper `pawfn:fmtDateTime`/`pawfn:fmtDate` de las JSP — ahora `Intl.DateTimeFormat`/`Intl.NumberFormat` del browser).
- **Migrar las claves existentes:** los `messages_es/en/fr.properties` actuales son la fuente para poblar los JSON de la SPA (mismas claves, mismos textos). Mantener los 3 locales (es default, en, fr) — sigue valiendo la regla de los 3 idiomas del proyecto.
- El locale activo de la SPA viaja al server en el header **`Accept-Language`** de cada request (lo setea el cliente HTTP de Fase 3.2), para que los errores de validación vuelvan en el idioma correcto.

> **P9** — ¿bundles solo en la SPA + `Accept-Language` para errores (lo que asume este plan), o exponer un endpoint `GET /messages?lang=` desde el server para que la SPA consuma las traducciones? La opción del endpoint evita duplicar las claves entre back y front, pero la cátedra describió bundles propios de la SPA.

---

## Fase 6 — Consumo de la API

### 6.1 Paginación — seguir el header `Link`, NO construir URLs a mano

La paginación viaja en el header **`Link`** con `rel` tipados (ver `API_DOCUMENTATION.md` §4):

```
Link: <https://host/products?page=1>; rel="first",
      <https://host/products?page=3>; rel="next",
      <https://host/products?page=1>; rel="prev",
      <https://host/products?page=9>; rel="last"
```

El cliente debe **parsear el header `Link`** (`api/pagination.ts`) y usar las URLs `next`/`prev`/`first`/`last` **tal cual vienen** — NO reconstruir `?page=N&...` a mano (eso replica el bug que el JSP evitaba con `<c:url><c:param>`, y rompe si el server cambia el esquema de query). El paginador de la UI renderiza botones que navegan a la URL que dictó el server.

> **P4** (de `API_DOCUMENTATION.md`) afecta acá: si el server además manda `X-Total-Count` o un envelope `{content, page, totalCount}`, el parser de paginación lo usa para mostrar "N de M". Si es solo `Link`, el total se infiere del `rel="last"`.

### 6.2 Content negotiation

El cliente manda `Accept` con el media type esperado. Si se cierra el versionado por media type (P1):

```
Accept: application/vnd.paw.product.v1+json
```

Si se queda en `application/json`, el cliente manda eso. El `api/client.ts` centraliza el `Accept` por recurso.

### 6.3 Manejo de errores — `ErrorDto {field, errorMessage}`

El cuerpo de error estándar de la API es una **lista de `ErrorDto {field, errorMessage}`** (ver `API_DOCUMENTATION.md` §5/§6). El cliente:

- **400 (validación):** mapea cada `{field, errorMessage}` al input correspondiente del form (equivalente a `<form:errors path="field">` de la JSP). El `errorMessage` ya viene localizado por el server según `Accept-Language`.
- **401:** redirect a login (Fase 3.2).
- **403:** vista de forbidden.
- **404:** vista not-found (o lo maneja el router si es ruta inexistente).
- **409 (conflicto de estado — máquina de Rent, reporte ya resuelto, etc.):** mostrar el mensaje de conflicto sin romper la vista.
- **413 (upload demasiado grande):** mensaje en el form de upload.

NO usar try/catch genérico que trague el error — propagar al manejador central del cliente HTTP (espejo de la regla "controllers no hacen try-catch de negocio" del backend).

---

## Fase 7 — Testing

De la clase 8 (slide 21): **tests unitarios en el cliente, mockeando la API.**

- **Qué SÍ testear:** la **lógica de negocio del cliente** — manejo y persistencia de estado, parser del header `Link`, el interceptor de auth (inyecta Bearer, maneja 401), mapeo de `ErrorDto` a campos del form, hooks de datos (`useProducts`, `useRent`), transiciones de UI según el estado del rent.
- **Qué NO testear:** la parte estática (que un botón renderice, que un componente pinte) — no aporta.
- **Herramientas:** **Vitest + React Testing Library** (React) o Jasmine/Karma (Angular). Mockear la API con MSW (Mock Service Worker) o stubs del `api/client.ts` — el equivalente client-side de "mockear los DAOs con Mockito" en los service tests del backend.

---

## Mapeo de pantallas JSP → componentes/rutas de la SPA

Inventario de las 43 JSPs actuales (`webapp/src/main/webapp/WEB-INF/views/`). `layout/head.jsp` y los `error/*.jsp` no son pantallas (head = template; errores = manejados client-side en Fase 4/6). `me` = usuario del token.

| Pantalla JSP actual | Ruta SPA | Endpoint(s) API que consume |
|---|---|---|
| `landing/landing.jsp` | `/` | `GET /locations` (+ destacados) |
| `catalog/catalog.jsp` | `/catalog` | `GET /products?location=&category=&...&page=` (`Link`) |
| `products/detail.jsp` | `/products/:id` | `GET /products/:id`, `GET /products/:id/quote`, `GET /products/:id/availability`, `GET /products/:id/images` |
| `products/availability.jsp` | (embebido en detalle) | `GET /products/:id/availability` |
| `publish/publishProduct.jsp` | `/products/new` | `POST /products` (multipart P11) |
| `edit/editProduct.jsp` | `/products/:id/edit` | `GET /products/:id` → `PUT /products/:id` |
| `replicate/replicateProduct.jsp` | `/products/:id/replicate` | `POST /products {replicateFrom:id}` P8 |
| `statistics/product.jsp` | `/products/:id/stats` | `GET /products/:id/statistics` |
| `pauses/manage.jsp` | `/products/:id/pauses` | `GET/POST /products/:id/pauses`, `DELETE …/:blockId` |
| `my-listings/products.jsp` | `/my-listings` | `GET /users/:id/products?page=` (`Link`; el `:id` propio sale del login) |
| `my-listings/reports.jsp` | `/my-listings/reports` | `GET …` (reports del provider) |
| `my-listings/product-reports.jsp` | `/products/:id/reports` | `GET /products/:id/reports` |
| `my-listings/report-respond.jsp` | `/products/:id/reports/:rid/respond` | `POST /reports/:id/responses {text}` |
| `dashboard/rents-list.jsp` | `/my-rents` (renter) y `/my-products-rents` (provider) | `GET /rents?role=renter&filter=&page=` / `GET /rents?role=provider&...` (`Link`) |
| `rent/manage.jsp` | `/rents/:id` | `GET /rents/:id` + transiciones (`PATCH /rents/:id {status}` / sub-recursos P5) |
| `rent/review.jsp` | `/rents/:id/review` | `GET/POST /rents/:id/review` (multipart P11), `PUT …/reply` |
| `favorites/favorites.jsp` | `/favorites` | `GET /users/:id/favorites`, `PUT/DELETE …/:pid` |
| `history/list.jsp` | `/my-history` | `GET /users/:id/history?page=` (`Link`) |
| `profile/index.jsp` | `/profile` | `GET /users/:id`, `PATCH /users/:id`, `PUT …/password`, `PUT …/profile-picture` (multipart P11) |
| `profile/pickup-spot-setup.jsp` | `/profile/pickup-spots/setup` (onboarding wall) | `POST /users/:id/pickup-spots` |
| `location/requestLocation.jsp` | `/locations/request` | `POST /location-requests {city, region}` |
| `auth/login.jsp` | `/login` | `POST /auth` → guarda token (`/login` es ruta de la SPA, no recurso de la API) |
| `auth/register.jsp` | `/register` | `POST /users` |
| `auth/reset-password.jsp` / `reset-password-invalid.jsp` | `/reset-password` (con `?token`) | `POST /password-resets/:token`; estado inválido = vista client-side (token 410) |
| `auth/verify-email-sent.jsp` / `verify-email-invalid.jsp` | `/verify-email` | `POST /email-verifications {token}` |
| `auth/reactivate-account.jsp` | `/account/reactivate` | `POST /account-reactivations {email,password}` |
| `auth/admin-invite-invalid.jsp` | `/register` (con `?adminInviteToken`) estado inválido | manejado en el flujo de registro (token 410) |
| `admin/users.jsp` | `/admin/users` | `GET /users?search=&page=`, `PATCH /users/:id {role}` / `{enabled}` P6 |
| `admin/products.jsp` | `/admin/products` | `GET /products?…`, `PATCH /products/:id {status}` |
| `admin/reports.jsp` | `/admin/reports` | `GET /reports?status=&reason=&…&page=` |
| `admin/reports-repeated.jsp` | `/admin/reports/repeated` | `GET /reports?groupBy=product` |
| `admin/reports-by-product.jsp` | `/admin/reports/by-product/:id` | `GET /products/:id/reports`, `PATCH …/reports {resolution}` (bulk)  |
| `admin/report-detail.jsp` | `/admin/reports/:id` | `GET /reports/:id`, `PATCH /reports/:id {resolution|status}`, `POST …/questions` |
| `admin/locations.jsp` | `/admin/locations` | `GET /location-requests?status=PENDING`, `GET /locations`, `PATCH /location-requests/:id`, `POST /locations` |
| `admin/actions.jsp` | `/admin/actions` | `GET /admin-actions?actionType=&actor=&from=&to=&page=` |
| (binario, no pantalla) `images/{id}` | — | `GET /images/:id` (binario, ACL) — consumido como `src` de `<img>`, no como ruta |

**Componentes reutilizables** (de los custom tags actuales en `WEB-INF/tags/`): `ProductCard`, `Calendar`/`DatePicker`, `Modal` (Bootstrap), `RatingStars`, `Paginator` (consume el `Link` parseado), `EmptyState`, `BackLink`, `PageHeader`, `RentActionPanel`, `AdminReportItem`, `ReviewCard`, `StatCard`, `ExpandableText`. Migrar 1:1 a componentes de la SPA.

---

## Decisiones abiertas (consolidado — ver `API_DOCUMENTATION.md` §10)

- **P9 — i18n:** ¿bundles solo en la SPA + `Accept-Language` para errores (asumido en Fase 5), o endpoint `GET /messages?lang=`?
- **P10 — framework:** ¿React+Vite (recomendado) o Angular? ¿`frontend-maven-plugin` para hostear desde el WAR OK?
- **P11 — uploads en API JSON:** ¿`multipart/form-data` (`jersey-media-multipart`) o base64 en JSON o endpoint binario aparte, para foto de producto / comprobante de pago / foto de perfil? Afecta a los forms `publish`, `replicate`, `rent/review`, `profile`. **Hasta cerrarse, asumir `multipart/form-data`** (es lo que hace el backend hoy y lo que menos cambia el flujo).

Adicionalmente afectan al frontend (decisiones del lado API, no del SPA, pero el cliente se construye según ellas): **P1** (versionado por media type → afecta el header `Accept`), **P4** (paginación: solo `Link` vs `X-Total-Count`/envelope → afecta el parser), **P5** (transiciones de estado de Rent: `PATCH {status}` vs sub-recursos → afecta cómo el `rent/manage` dispara las acciones).

---

## Checklist (de la clase 8, sección 8)

- [ ] **Framework elegido** (React+Vite recomendado / Angular) — P10 cerrada con la cátedra. Sin NextJS (Pampero = Tomcat, sin Node en runtime).
- [ ] **Estructura del proyecto:** módulo `frontend/` (o `webapp/src/main/frontend/`), `npm`, Vite, carpetas `api/`/`auth/`/`routes/`/`components/`/`i18n/`.
- [ ] **Build integrado:** `frontend-maven-plugin` instala Node/npm en build-time, corre `npm run build`, copia el bundle al WAR. Módulo frontend corre **primero**. Versiones en el POM padre.
- [ ] **File revving:** Vite hashea los nombres de los assets. `index.html` con `no-cache`; assets hasheados con `Cache-Control: public, max-age=…, immutable`.
- [ ] **`UnconditionalCacheFilter`** registrado en `web.xml` (+ `registry.setCachePeriod` en los resource handlers), excluyendo `index.html`.
- [ ] **Minificación** de JS/CSS en `vite build` (out of the box).
- [ ] **Deep links** funcionan vía Jersey `forwardOn404` → fallback a `index.html`; refresh/bookmark caen en la misma vista.
- [ ] **Auth por token (JWT):** `Authorization: Bearer` en cada request; storage decidido (Local Storage vs cookie, con su trade-off XSS/MITM); cliente HTTP central maneja 401 → `/login`. Sin sesión/cookies para auth.
- [ ] **Routing client-side:** URL refleja la vertical; rutas protegidas (`ProtectedRoute`); 404/403 manejados en el cliente; rutas SPA ≠ URLs de la API.
- [ ] **i18n** (`react-i18next`/`@angular/localize`) con los 3 locales (es/en/fr) migrados desde `messages*.properties`; `Accept-Language` enviado en cada request; formatos de fecha/moneda por locale (`Intl.*`).
- [ ] **Paginación:** parser del header `Link`, navegar por las URLs que da el server (no construir `?page=N` a mano).
- [ ] **Content negotiation:** `Accept` correcto por recurso (media type versionado si P1 lo pide).
- [ ] **Errores:** mapear `ErrorDto {field, errorMessage}` a los inputs; sin try/catch genérico (manejador central).
- [ ] **Tests** de lógica de negocio del cliente mockeando la API (Vitest+RTL / MSW); no testear la parte estática.
- [ ] **Las 43 pantallas JSP** mapeadas a componentes/rutas de la SPA (tabla de mapeo arriba).

---

## Ver también

- [`API_DOCUMENTATION.md`](API_DOCUMENTATION.md) — contrato de la API que esta SPA consume (auth §3, paginación `Link` §4, errores §5, DTOs §6, catálogo de recursos §7, preguntas §10).
- `wiki/concepts/spa-frontend.md` — concepto canónico (React vs Angular, ES Modules, bundlers, cache+file revving, hosting desde Spring).
- `wiki/sources/clase-8-spa-frontend.md` — destilado de la clase fuente.
- Planes hermanos: `01`–`04` (Jersey setup, auth JWT, DTOs/ExceptionMappers, paginación) — pendientes de redactar.
