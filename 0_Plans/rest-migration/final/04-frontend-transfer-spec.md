# 04 — Transfer spec: JSP → React (pantalla por pantalla)

> **Qué es esto.** La especificación de **qué debe reproducir exactamente la SPA React** por cada pantalla del frontend actual — el "qué se traslada al futuro". Cada sección de pantalla fue escrita leyendo el JSP y el controller reales completos y **verificada adversarialmente** contra el repo (HEAD `128d2778`), el contrato de endpoints ([`01 §5`](01-backend-rest-api.md)) y el catálogo de componentes ([`03 §4`](03-frontend-design-system.md)). Un dev React construye cada pantalla desde su sección **sin abrir el JSP**.
>
> **Cómo se relaciona con el resto del set:** [`02-react-spa.md`](../../legacy-plans/rest-migration/final-superseded/02-react-spa.md) da el andamiaje (fases A–I: build, cliente API, auth, routing); este doc da el **contenido** de la Fase F (pantalla por pantalla). [`03-frontend-design-system.md`](03-frontend-design-system.md) da los componentes y tokens que estas specs citan. [`05-execution-runbook.md`](05-execution-runbook.md) secuencia todo en pasos atómicos.
>
> **Toda "open question" que aparezca inline en las verticales está RESUELTA en §2 (Decisiones de integración)** — la mención inline queda como contexto de dónde salió la duda; la decisión de §2 manda.

## §0 — Índice de pantallas

| Ola | Vista JSP | Ruta React | Sección |
|---|---|---|---|
| 0 | `auth/login.jsp` | `/login?next=` | V2 §1 |
| 0 | `auth/register.jsp` (+ `admin-invite-invalid`) | `/register?next=&email=&token=` | V2 §2 |
| 0 | `auth/reset-password.jsp` (+ `-invalid`) | `/reset-password?token=&email=` | V2 §3 |
| 0 | `auth/verify-email-sent.jsp` (+ `-invalid`) | `/verify-email/sent?email=` · `/verify-email?token=&email=` | V2 §4 |
| 0 | `auth/reactivate-account.jsp` | `/account/reactivate?email=` | V2 §5 |
| 0 | `profile/index.jsp` | `/profile?intent=` | V2 §6 |
| 0 | `profile/pickup-spot-setup.jsp` | `/onboarding/pickup-spot` | V2 §7 |
| 0 | `error/{400,403,404,409,413,500}.jsp` | componente `ErrorPage` client-side | V2 §9 |
| 0 | `admin/users.jsp` | `/admin/users` | V5 §1 |
| 1 | `landing/landing.jsp` | `/` | V1 §1 |
| 1 | `catalog/catalog.jsp` | `/products?…` (caso canónico estado-en-URL) | V1 §2 |
| 1 | `products/detail.jsp` | `/products/:id` | V1 §3 |
| 1 | `products/availability.jsp` | `/products/:id/availability` | V1 §4 |
| 1 | `my-listings/products.jsp` | `/my-listings` | V3 §1 |
| 1 | `publish/publishProduct.jsp` | `/publish` | V3 §2 |
| 1 | `edit/editProduct.jsp` | `/products/:id/edit` | V3 §3 |
| 1 | `replicate/replicateProduct.jsp` | `/products/:id/replicate` | V3 §4 |
| 1 | `statistics/product.jsp` | `/products/:id/statistics` | V3 §5 |
| 1 | `pauses/manage.jsp` | `/products/:id/pauses` | V3 §6 |
| 1 | `favorites/favorites.jsp` | `/favorites` | V3 §7 |
| 1 | `history/list.jsp` | `/history` | V3 §8 |
| 1 | `location/requestLocation.jsp` | `/locations/request` | V2 §8 |
| 2 | `dashboard/rents-list.jsp` (renter) | `/dashboard/rents` | V4 §1 |
| 2 | `dashboard/rents-list.jsp` (provider) | `/dashboard/received` | V4 §2 |
| 2 | `rent/manage.jsp` | `/rents/:rentId` | V4 §3 |
| 2 | `rent/review.jsp` | `/rents/:rentId/review` | V4 §4 |
| 3 | `admin/products.jsp` | `/admin/products` | V5 §2 |
| 3 | `admin/reports.jsp` | `/admin/reports` | V5 §3 |
| 3 | `admin/reports-repeated.jsp` | `/admin/reports/repeated` | V5 §4 |
| 3 | `admin/reports-by-product.jsp` | `/admin/reports/by-product/:productId` | V5 §5 |
| 3 | `admin/report-detail.jsp` | `/admin/reports/:reportId` | V5 §6 |
| 3 | `admin/locations.jsp` | `/admin/locations` | V5 §7 |
| 3 | `admin/actions.jsp` | `/admin/actions` | V5 §8 |
| 3 | `my-listings/reports.jsp` | `/my-listings/reports` | V5 §9 |
| 3 | `my-listings/product-reports.jsp` | `/my-listings/products/:id/reports` | V5 §10 |
| 3 | `my-listings/report-respond.jsp` | `/my-listings/reports/:reportId` | V5 §11 |

> El **orden de migración** es el de las olas espejo de `01 §5` / `02 Fase F`: no construir una pantalla cuya API no esté migrada. Corte mínimo demostrable = olas 0–3 completas (`00 §12 P14`).

---

## §1 — Estándares React duros (obligatorios en toda pantalla)

1. **Componentes:** el catálogo de `03 §4` es la SSOT del mapping tag→componente. Toda pieza de UI que exista como tag se construye **una vez** con el nombre PascalCase de esa tabla y se reusa; los componentes marcados NUEVO en las verticales se agregan al catálogo al crearse.
2. **Data fetching:** un módulo `api/queries/<recurso>.ts` por recurso. Query keys jerárquicas: `['products', filters]` / `['products', id]`. Mutations con `onSuccess`: **200 + entidad → `setQueryData`**, **204 → `invalidateQueries`** (consulta §14, `00 §2 R10`). Los componentes usan solo hooks — nunca `axios` directo (el cliente central de `02 Fase C` es el único que toca HTTP).
3. **Paginación:** el paginador se alimenta **solo** del header `Link` (rels `first/prev/next/last`) + `X-Total-Count` (`00 §4 R17`) vía `parseLinkHeader` — el cliente jamás construye URLs de página a mano.
4. **Estado-en-URL:** `useSearchParams` es la única fuente de verdad de filtros/tabs/búsqueda/página. Reglas de `docs/pagination-and-search.md`: cambiar un filtro o la búsqueda → `page=1`; cambiar página → conserva todo; paginaciones múltiples en una vista → params distintos (`rentsPage`/`receivedPage`). Refresh/compartir/back-forward reproducen la vista exacta (`00 §8 R33`).
5. **Formularios:** validación client espejo de las reglas Bean Validation del form actual (cada vertical las lista) + submit vía mutation; un `400` devuelve `ErrorDto[]` y **cada error se mapea a su input por `field`** (nombre exacto del campo del DTO). Los `errorCode` (`01 §4.3`) disparan flujos (p. ej. `TOKEN_EXPIRED`→refresh, `USER_EXISTS`→rama PATCH del invite).
6. **Guards y rutas:** `ProtectedRoute` por rol es **solo UX** — la authz real es el `@PreAuthorize` del backend; un 403 de API renderiza la página 403 client-side. `document.title` cambia por ruta (clave i18n por pantalla).
7. **i18n:** `react-i18next` con los bundles generados según `03 §6` (qué migra vs qué queda en backend). `Accept-Language` viaja en el interceptor. Cero texto hardcodeado — incluye `aria-label`, `alt`, `title` y `document.title`.
8. **CSS y theming:** `colors.css` se porta idéntico (tokens + `data-theme`); los componentes reusan las clases documentadas en `03`; sin HEX fuera de `colors.css`, sin `!important`; todo componente nuevo es dark-mode-ready (`03 §1`).
9. **Paridad JS obligatoria** (`03 §5`): clipboard **HTTP-safe** (el deploy es HTTP — fallback `execCommand`), spinner en submit, toasts `.rts-toast`, char counters en textareas con maxlength, theme pre-paint script en `index.html` (leer `rts-theme` antes del primer render).
10. **Imágenes:** siempre 2 pasos — `POST /images` (binario) → id → `PATCH`/`POST` del recurso dueño. Nunca base64 en JSON (`00 §9`).
11. **Guard de carrera en fetches dependientes de input** (fechas del quote, search-as-you-type): `AbortController` o el ciclo de TanStack — nunca un `fetch` suelto sin protección (V1 §3 documenta el race latente actual que esto arregla).
12. **Tests (Vitest + RTL + MSW):** cada pantalla implementa los bullets de su sección "Tests"; los transversales (parser `Link`, interceptor 401→refresh→retry / 403 no refresca, mapeo `ErrorDto`→campos) viven en `02 Fase I`. Se testea **lógica**, no markup estático (`00 §11 R45`).

---

## §2 — Decisiones de integración (resoluciones de las open questions de las verticales)

> Tomadas por el overseer en la sesión de hardening; las que modifican el **contrato** ya están aplicadas en `00`/`01` (se cita la regla). Las demás son decisiones de frontend que este doc fija.

| # | Duda (vertical) | Decisión |
|---|---|---|
| D-01 | `applicableSizesByCategory` del filtro de catálogo (V1) | **Constante de dominio replicada en el front** (espejo de `Category.usesSize()` + `Size`): es vocabulario estático que solo cambia con deploy — no merece endpoint. Se genera un `domain.ts` con los enums y su compatibilidad talles/categoría |
| D-02 | `blockedDates`/`specialPrices` del detalle público (V1) | Vienen de **`GET /products/{id}/availability`** — misma URN con **payload por rol**: público = fechas bloqueadas + precios especiales; owner = además reservas denormalizadas (renter + total). Contrato: `01 §5 Ola 1` fila availability |
| D-03 | Shape del payload de availability para el owner (V1) | **Denormalizado** (renterName + totalPrice por reserva) para evitar N+1 client-side. Contrato: misma fila |
| D-04 | Links de mail solo con `?token=` (V2) | El mail lleva **`?token=&email=`** — la redención necesita ambos para el `Basic`. Contrato: `00 §7.3` |
| D-05 | Self-reactivación sin endpoint (V2) | Cubierta por el **mecanismo unificado de token-temporal**: disparo `POST /users` MIME token-request; el backend detecta la cuenta self-deactivated, manda el mail de reactivación y **re-habilita al redimir**. Contrato: `00 §7.7` + fila agrupada de `01 Ola 0` |
| D-06 | Cómo distingue el front unverified/deactivated/banned en el 401 de login (V2) | Campo **`errorCode`** del `ErrorDto` (`UNVERIFIED`/`DEACTIVATED`/`BANNED`). Contrato: `01 §4.3` |
| D-07 | `IdentityConflictException` sin mapper (V2) | Se agrega al **`ConflictExceptionMapper` (409)** con `errorCode: IDENTITY_CONFLICT` + nombres en conflicto en el body. Contrato: `01 §4.3` |
| D-08 | Campos derivados del usuario (`missingPublishPrerequisites`, `hasActiveRents`, `bankTransferObligation`, `missingProfileFields`) (V2/V3) | **Embebidos en `GET /users/{id}` solo para self** (payload por rol; se omiten para otros consumidores). Sin endpoints dedicados |
| D-09 | Body de `POST /locations` (V2/V5) | **`{city, region}`** (nombres del contrato, no del form MVC); ADMIN además `slug`/`status`. Contrato: `01 §5 Ola 3` |
| D-10 | Discriminador del 409 pickup-spot-conflict (V2) | `errorCode: PICKUP_SPOT_CONFLICT` (`01 §4.3`) |
| D-11 | Reenvío de verificación vs reset (V2) | **Un solo MIME token-request** — el backend decide el mail según el estado de la cuenta. Contrato: `00 §7.7` |
| D-12 | Badge `stale` de my-listings (V3) | Campo derivado **`stale`** en `ProductDto` solo cuando `owner=self`. Contrato: `01 §5 Ola 1` fila my-listings |
| D-13 | Reorden de imágenes existentes en edit (V3) | **`PATCH /products/{id}` `{imageIds:[...]}`** — la lista ordenada completa define orden (y omisión = desconexión); altas/bajas individuales por `POST`/`DELETE` de la conexión. Contrato: `01 §5 Ola 1` fila imágenes |
| D-14 | DTO de statistics (V3) | Espeja 1:1 `ProductStatistics`; los `label` de slices son **claves i18n sin resolver** que la SPA resuelve. Contrato: fila statistics |
| D-15 | Identidad del favorito (V3) | **Patrón conexión** (la tabla real tiene PK compuesta, sin surrogate id — mismo caso que producto–imagen, consulta §7): `POST /users/{id}/favorites {productId}` para agregar, **`DELETE /users/{id}/favorites/{productId}`** para quitar; `_links.self` de cada entrada = esa URL de conexión. History usa el mismo shape. Contrato: fila favoritos de `01 §5 Ola 1` + nota ⚠ en `00 §9` |
| D-16 | `GET /products?owner=` arbitrario (V3) | `owner≠self` sin ADMIN → **403**. Contrato: fila my-listings |
| D-17 | P8 replicar (V3) | Confirmado **`POST /products` `{source:id}`** (multipart). `00 §12 P8` |
| D-18 | Elección de rama del invite-admin (V5) | **POST-first**: `POST /users` → si `409 {errorCode:USER_EXISTS}` + `X-Rent-Slopes-Resource-Id`, la SPA encadena `PATCH /users/{id}`. Contrato: `01 §5 Ola 0` |
| D-19 | `ProductReportSummary` (V5) | MIME **decorated** sobre `GET /reports?product={id}` → agregados en headers `X-Rent-Slopes-*` (patrón averageRating). Contrato: `01 §5 Ola 3` |
| D-20 | Timeline del reporte (V5) | **`GET /admin-actions?report={id}`** (scope producto+provider+report armado server-side). Contrato: fila admin-actions |
| D-21 | Conflicto de interés admin (V5) | `ReportDto` (vista ADMIN) incluye derivado **`conflictOfInterest: boolean`** (el admin autenticado es provider del producto) — la SPA deshabilita botones; el backend igual deniega con 403 (defensa real, `@PreAuthorize` existente) |
| D-22 | Leaderboard de reportes repetidos (V5) | **`groupBy=provider`** como valor adicional del param existente. Contrato: fila reports |
| D-23 | Modelo de conversation (V5) | El endpoint **envuelve los campos singulares actuales como lista de ≤2 mensajes** — sin migración de schema en esta entrega; contrato listo para N. Contrato: fila conversation |
| D-24 | `reason` del deactivate (V2/V5) | **`{enabled, reason?}`** (≤500, opcional). Contrato: `01 §5 Ola 0` |
| D-25 | Bug latente detectado (V5, no bloquea) | `reports-by-product.jsp` referencia `profilePictureByUserId` que su controller **no** puebla (bug preexistente del JSP; en la SPA no aplica porque el dato viaja en DTOs). Registrado — no se corrige acá |
| D-26 | Fuente Manrope (`03 §2.1` la deja abierta: hoy se declara pero **nunca se carga** — la app renderiza con el fallback del sistema) | **La SPA carga Manrope de verdad**: `<link>` de Google Fonts (pesos 400–800) en `index.html`. Es lo que `typography.css` siempre quiso; el "look actual" es un bug de carga, no una decisión de diseño. Si en la demo se prefiere el fallback, basta quitar el link |
| D-27 | Context path local vs Pampero (el `base` de Vite apunta a `/paw-2026a-10/` pero Jetty local sirve en `/`) | `vite.config.ts` con **`base` condicional**: `command === 'serve' ? '/' : '/paw-2026a-10/'`. Para probar el WAR integrado localmente igual que prod, el `jetty-maven-plugin` de `webapp` agrega `<webApp><contextPath>/paw-2026a-10</contextPath></webApp>` **a partir del paso S-E.1 del runbook** — desde ahí, todo `curl` local lleva el prefijo (los checkpoints backend previos corren sin prefijo, antes de ese cambio) |

---
## Vertical 1 — Landing + Catálogo + Detalle de producto

Fuentes leídas completas: `landing/landing.jsp` + `LandingController`, `catalog/catalog.jsp` + `CatalogController`, `products/detail.jsp` + `ProductController`, `products/availability.jsp` + `ProductAvailabilityController`, y los tags involucrados (`modal.tag`, `review-card.tag` — vía catálogo `03 §4`). Endpoints citados literal de `01-backend-rest-api.md` §5 (Ola 0/1/2); si una pantalla necesita un dato sin fila en esa tabla, queda anotado en `open_questions` del retorno estructurado, no inventado acá.

---

### 1. `landing/landing.jsp` → `/`

- **Ruta React:** `/` — sin params.
- **Guard:** público. Backend: `GET /` no existe como tal en la API (era `LandingController.landing()`); en la SPA no hay endpoint dedicado — ver **Datos/Endpoints**.
- **Componentes** (de `03 §4`): `Navbar`, `H1`, `P`, `LocationCard` (uno por location destacada), `H2`/`H3`/`H4` (títulos de sección + "cómo funciona"), `SearchBar` (dentro del hero), `FeedbackModal` (modal de verificación de mail exitosa), `Footer`.
- **Datos / Endpoints** (`01 §5`):
  - Locations destacadas de la home: `GET /locations?featured=true` (Ola 3 — "landing/catálogo locations", curado vs. "activas"; `LocationService.findFeatured`). Público.
  - **NO hay endpoint propio para `/`** — la pantalla es 100% estática + la llamada a locations de arriba. No inventar un `GET /landing`.
- **Estado-en-URL:** ninguno propio. El `SearchBar` embebido en el hero envía a `/products?search=...` (ver pantalla 2) — no trae hidden fields de otro filtro porque no hay ningún filtro activo en `/`.
- **Formularios:** ninguno propio (el `SearchBar` es GET simple, sin validación — ver pantalla 2 para su contrato completo).
- **i18n:** `landing.title`, `landing.hero.title`, `landing.hero.subtitle`, `landing.hero.imageAlt`, `landing.locations.title`, `landing.locations.subtitle`, `landing.howitworks.title`, `landing.howitworks.step{1,2,3}.title`, `landing.howitworks.step{1,2,3}.desc`, `auth.verifySuccess.home.title`, `auth.verifySuccess.home.desc`, `auth.verify.success.goHome`.
- **Paridad no obvia:**
  - El grid de imágenes de location (`bariloche.jpg`, `san-martin.jpg`, `mendoza.png`, `ushuaia.jpg`, fallback genérico) hoy resuelve por **slug hardcodeado en un `c:choose`** en el JSP, no por dato del backend. Reproducir el mismo mapeo estático `slug → asset` en React (mover los 4 archivos + el fallback a `src/assets/images/locations/`); si el backend agrega una location con slug nuevo, cae al fallback — mismo comportamiento, no un 404 de asset.
  - `LocationCard` tiene una prop `productCount` **muerta** (nunca poblada por el caller ni renderizada por el tag — ver `03 §4.3`): no reproducir un subtítulo "N productos disponibles" en React, no existe hoy.
  - **Modal de verificación de mail exitosa** (`verifySuccessModal`): hoy es un **flash attribute** (`RedirectAttributes.addFlashAttribute("verifySuccess", true)` en `VerifyEmailController`, sobrevive un único redirect servidor). En la SPA no hay flash attributes de servidor — el patrón equivalente es: `VerifyEmailScreen` completa la verificación llamando al endpoint de token-temporal (ver pantalla de auth, fuera de esta vertical) y **navega a `/` con `state: { verifySuccess: true }`** (React Router `navigate(..., { state })`) o un query param efímero (`/?verified=1`) que la pantalla limpia de la URL tras mostrar el modal (con `history.replaceState`, igual al patrón que ya usa `detail.jsp` para el `rentSent`/errores de binding — ver pantalla 3). Se abre automáticamente al montar (mismo timing que el `DOMContentLoaded` + `new bootstrap.Modal(...).show()` de hoy).
  - `<html lang>` deriva de `pageContext.response.locale` (resuelto por Spring) — en la SPA es el locale activo de `react-i18next` (ver `02-react-spa.md` Fase G), seteado en el `<html lang>` real del documento, no hardcodeado `"es"`.
- **Tests (Vitest):**
  - Dado `GET /locations?featured=true` devuelve N locations, se renderizan N `LocationCard` con el link `/products?location={slug}` correcto (mock MSW).
  - El modal de verificación exitosa se muestra solo cuando el estado de navegación/query trae el flag, y no reaparece tras limpiar la URL (recargar `/` sin el flag no lo vuelve a abrir).
  - El fallback de imagen de location se aplica para un slug no reconocido (no rompe el render, no pide un asset inexistente).

---

### 2. `catalog/catalog.jsp` → `/products`

> Nota de nombre de ruta: el plan de rollout (`02 §Fase F`) fija la ruta React en `/products` (no `/catalog`) porque espeja 1:1 el recurso REST `GET /products`. Mantener `/products` como URL pública del catálogo.

- **Ruta React:** `/products` — sin path params, todo el estado vive en la query string (ver **Estado-en-URL**). Es **el caso canónico** de estado-en-URL de todo el frontend.
- **Guard:** público. `GET /products?...` es público (`01 §5` Ola 1: `"GET /catalog?..." → "GET /products?..." | público`).
- **Componentes** (de `03 §4`): `Navbar`, `PageHeader` (título + subtítulo + `countText` ya formateado por el backend — pluralización `choice`, ver **i18n**), `FilterPanel` (`sticky`), `FilterSection` (una por grupo: rango de fechas, ubicación, categoría, género, condición, moneda, rating mínimo), `FilterCheckbox` (ubicación/categoría/talle-anidado/género/condición/moneda), `DateRangePicker`/`Calendar` (modo `filterModes` — el filtro de rango de fechas del catálogo, distinto del calendario de reserva de la pantalla de detalle), `SearchBar`, `Select`/`Dropdown` (sort), `ProductCard` (uno por item del catálogo), `EmptyState` (sin resultados), `Pagination`. **Ad-hoc NUEVO:** `RatingFilterStars` (el widget de estrellas mitad-a-mitad sobre el hidden `minRating` — hoy es JS inline en el propio `catalog.jsp`, no un tag; en React es un componente controlado propio, ver **Paridad no obvia**).
- **Datos / Endpoints** (`01 §5`):
  - Listado: `GET /products?location=&category=&gender=&condition=&currency=&search=&minRating=&orderBy=&direction=&dateFrom=&dateTo=&minPrice.<cur>=&maxPrice.<cur>=&size.<categorySlug>=&page=` — público. Respuesta: array de `ProductDto` en el body + `Link` header (`rel=first/prev/next/last`) + `X-Total-Count` (`00 §4 R17`). El front pagina siguiendo el `Link`, no computando `totalPages` a mano (parsear con el `api/links.ts` de `02 §C.2`).
  - Ubicaciones para el filtro: `GET /locations` (activas). Público.
  - Talles aplicables por categoría (`applicableSizesByCategory` hoy es un `@ModelAttribute` calculado server-side por `ProductService`) — **sin fila propia en `01 §5`**; es una tabla estática de dominio (`Category.usesSize()` × talles válidos por categoría). Ver `open_questions`: confirmar si esto se sirve por un endpoint (`GET /products/sizes-by-category`?) o si es una constante que se replica en el frontend (el enum `Size`/`Category` con su relación ya vive en `models`, podría hardcodearse en el cliente como tabla de dominio estática, igual que las opciones de categoría/género/condición/moneda que hoy son `Category.values()`/`Gender.values()`/etc. servidos como `@ModelAttribute` puro, sin endpoint).
  - Favoritos del usuario logueado (para pintar el corazón activo en cada `ProductCard`): `GET /users/{id}/favorites` (Ola 1). Solo si hay usuario autenticado; anónimo no pinta ningún corazón activo.
- **Estado-en-URL:** **todo** el estado de la pantalla vive en la query string — ningún filtro, tab, orden o página en estado React puro. Params exactos (mismos nombres que hoy, 1:1 con el backend):
  - `search` (string) — buscador.
  - `location` (multi-valor, repetido: `location=bariloche&location=mendoza`) — slugs de `Location`.
  - `category` (multi-valor) — slugs de `Category`.
  - `size.<categorySlug>` (multi-valor, **un param distinto por categoría seleccionada**, ej. `size.clothing=m&size.footwear=42`) — solo aplica si esa categoría está en `category`.
  - `gender` (multi-valor), `condition` (multi-valor), `currency` (multi-valor).
  - `minPrice.<currencySlug>` / `maxPrice.<currencySlug>` (uno por moneda seleccionada en `currency`) — números; solo se envían para monedas efectivamente chequeadas.
  - `dateFrom` / `dateTo` (ISO date) — **ambos o ninguno** (si solo uno está seteado el backend lo descarta silenciosamente; replicar la misma regla client-side antes de armar la URL, no depender solo del servidor).
  - `minRating` (número, múltiplos de 0.5 en `[0.5, 5.0]`) — cualquier otro valor se trata como "sin filtro" (ver **Paridad no obvia**).
  - `orderBy` + `direction` (slugs combinados en el `<Select>` como `"{orderBy}-{direction}"`, partidos por el **último** `-` porque `total-price` ya trae uno — replicar el mismo split, no `split('-')[0]`).
  - `page` (entero, 1-based).
  - **Reglas de reset** (idénticas a `docs/pagination-and-search.md`): cambiar **cualquier** filtro (checkbox, rango de precio, rango de fechas, rating) → `page=1`, conserva `search` + demás filtros + sort. Nueva búsqueda (`search`) → `page=1`, conserva filtros + sort. Cambiar de página → conserva todo lo demás sin tocar. Cambiar el sort → **no** resetea la página hoy (el JSP no fuerza `page=1` al cambiar `orderBy`/`direction` — solo lo hacen los checkboxes/precio/fecha/rating/búsqueda; replicar exactamente, no "mejorar" agregando un reset ahí).
  - Si la query llega completamente vacía (`allParams` vacío), el controller **redirige** a `/catalog` limpio (`UrlUtils.redirectIfEmptyParams`) — en la SPA esto es simplemente el estado por defecto de la ruta sin query string, no requiere una redirección explícita.
- **Formularios:** No hay un "form" de submit-y-validar clásico — son 3 sub-formularios GET que comparten estado (filtros / búsqueda / paginación), cada uno *validado por el backend al vuelo* (son query params, no `@Valid`, ver `docs/pagination-and-search.md`):
  - **Rango de fechas** (`CatalogDateRangeForm`): `dateFrom` debe ser hoy o futuro (`@FutureOrPresentDate`), `dateFrom <= dateTo`. Si inválido, el backend **descarta el filtro** (no lo aplica) y devuelve el error vía `BindingResult` — en REST esto llega como parte de la respuesta 200 normal (el filtro simplemente no se aplicó) más, potencialmente, un 400 si se decide validar estrictamente; **asumido:** replicar client-side la validación (fecha no pasada, from≤to) para no depender de que el 200 traiga alguna señal de "filtro rechazado" — confirmar contrato exacto de error en la implementación real del endpoint (`open_questions`).
  - **Rango de precio por moneda** (`CatalogPriceRangeForm`): por cada moneda seleccionada, `min`/`max` son `@Positive` (si están presentes) y `min <= max` (`@ValidPriceRange`). Igual que arriba: cliente valida en paralelo antes de armar la URL; si el backend rechaza un valor, el catálogo simplemente no aplica ese filtro para esa moneda (no 500, no rompe la página) — mostrar el error al lado del input de esa moneda si el backend expone algo mapeable a `{field, errorMessage}`, si no, aplicar la misma regla client-side sin esperar respuesta del servidor.
  - No hay POST en esta pantalla — todo es navegación GET.
- **i18n:** `catalog.heading`, `catalog.subtitle`, `catalog.count` (clave `choice` con el total ya pluralizado — no reimplementar el plural en JS, pedir el string armado o replicar la regla `ChoiceFormat` en el bundle i18n de React, ver `docs/views-and-jsp.md` sección pluralización), `catalog.empty.title`, `catalog.empty.desc`, `catalog.empty.publish`, `filter.label.{location,category,gender,condition,currency,dateRange,minRating}`, `filter.priceRange.{min,max}`, `filter.sizes.nested.title`, `filter.clear`, `filter.currency.hint`, `filter.minRating.{any,suffix}`, `enum.category.<slug>`, `enum.size.<slug>`, `enum.gender.<slug>`, `enum.condition.<slug>`, `enum.currency.<slug>`, `currency.symbol.<slug>`, `catalog.sort.label`, `catalog.sort.<orderBySlug>.<directionSlug>` (una key por combinación de sort disponible), `catalog.days` (choice), `catalog.dateRange.pill`.
- **Paridad no obvia:**
  - **Sort options condicionales:** el sort `PRICE` y `TOTAL_PRICE` son **mutuamente excluyentes** según si hay rango de fechas activo (`CatalogOrderBy.isApplicableWithDateRange`) — el `<Select>` de sort debe recalcular sus opciones disponibles cada vez que `dateFrom`/`dateTo` cambian, y si el `orderBy` actual deja de ser válido el backend decide el `effectiveOrderBy` (swap automático) — la SPA debe leer el `orderBy` **efectivo** de la respuesta (o replicar la regla) para no mostrar un sort seleccionado que ya no aplica.
  - **Talles anidados dentro de categoría:** el checkbox de un talle (`size.<categorySlug>`) solo se muestra si esa categoría está chequeada; **destildar una categoría debe destildar (client-side, sin ida al servidor) todos sus talles antes de re-navegar** — hoy es JS puro en el `change` listener del form (`if target.name === 'category' && !checked → destildar size.<value>`), replicar la misma limpieza antes de construir la nueva query string.
  - **Toggle de rango de precio por moneda:** tildar/destildar una moneda revela/oculta (y **limpia**) sus 2 inputs de precio — si se destilda una moneda con valores cargados, esos valores se descartan antes de navegar (no quedan huérfanos en la URL).
  - **Filtro de rating con clic en el valor activo lo limpia** (toggle, no solo selección): clickear la misma estrella/mitad ya seleccionada vuelve `minRating` a "sin filtro", no lo re-selecciona.
  - **El pill de rango de fechas** (`catalog.dateRange.pill`, ej. "12/07 - 15/07 · 3 días") se renderiza una vez por página cuando hay filtro de fechas activo y se pasa a cada `ProductCard` (`rentRangePill`) junto con `rentTotal`/`rentDays` — cuando hay rango de fechas, el `ProductCard` muestra el **total estimado del período**, no el precio por día (mutuamente excluyentes, decidido por el backend vía `CatalogItem.rentTotal`).
  - **Submit "silencioso" de inputs vacíos:** antes de re-navegar, el form actual **deshabilita** los inputs de texto/número vacíos para que no dejen params fantasma (`dateFrom=&minRating=`) en la URL — al construir la query string en React, simplemente **omitir** cualquier param vacío/null en vez de enviarlo vacío (mismo resultado, forma más natural en JS que en un `<form>` HTML).
  - **Cada acción de filtro re-navega inmediatamente** (checkbox `change` → submit; precio → submit en `blur`/Enter, no por keystroke; select de sort → submit en `change`) — no hay botón "Aplicar filtros"; replicar el mismo modelo de "cambio dispara navegación" (con un debounce equivalente para los inputs de precio, ya que hoy solo dispara en blur/change, no en cada tecla).
  - **`ProductCard` en el catálogo nunca usa `editUrl`** (modo owner) — siempre modo lectura pública con corazón de favorito condicional a `loggedUser` y `noFavorite` no seteado.
- **Tests (Vitest):**
  - Construir la query string desde un estado de filtros dado replica exactamente los nombres de param (`location`, `size.<slug>`, `minPrice.<cur>`, `minRating`, `orderBy`/`direction` combinados) — snapshot de la URL generada para una combinación representativa.
  - Cambiar un filtro checkbox resetea `page` a 1 pero conserva `search` y el resto de filtros; cambiar de página no toca ningún filtro.
  - Destildar una categoría limpia sus `size.<slug>` seleccionados antes de navegar (no quedan huérfanos en la URL resultante).
  - El toggle de rating (clic en el valor ya activo) limpia `minRating` de la URL en vez de reafirmarlo.
  - Parseo del header `Link` de una respuesta mock de `GET /products` produce los números de página correctos para el componente `Pagination` (reuso del test de `api/links.ts`, si no está ya cubierto ahí).

---

### 3. `products/detail.jsp` → `/products/:id`

- **Ruta React:** `/products/:id`. Query params opcionales de **prefill, no de estado propio de esta pantalla**: `?dateFrom=&dateTo=` (llegan desde el catálogo al clickear un `ProductCard` con rango de fechas activo, ver `0_Plans/products/plan_carry-catalog-date-range-to-detail.md`) y `?page=` (paginación de reviews, ver abajo).
- **Guard:** público, con una regla de negocio server-side que determina qué se puede ver (no es un guard de rol, es el propio `GET /products/{id}` el que decide):
  - Producto `ACTIVE` con provider habilitado → 200 normal, cualquiera (incluso anónimo).
  - Producto **no-`ACTIVE`** (pausado/eliminado/bajo revisión/etc.) + **anónimo** → **404** (no hay contexto histórico que mostrar a un visitante no logueado).
  - Producto no-`ACTIVE` + **autenticado** (cualquier usuario, no solo el dueño) → 200, pero la SPA debe renderizar el **modo histórico read-only** (banner "esta publicación ya no está activa", sin acciones de reserva/favorito/reportar/compartir-CTA — ver **Paridad no obvia**). El campo que decide esto en el DTO es el estado de `Product` (`active`), no un flag aparte.
  - Producto con provider deshabilitado por un admin → 404 para cualquiera (mismo tratamiento que "no existe").
- **Componentes** (de `03 §4`): `Navbar`, `ImageCarousel`, `ProductBadge` (condición), `H1`, `Button` (share/favorito/reportar/editar/replicar/pausas), `Price`, `DateRangePicker`/`Calendar` (calendario de reserva de la página, con precios por día), `PriceSummary`/`ProductAttributeTotal` (resumen "por día × días = total", poblado por el quote), `P`, `ProductAttributesGrid` (brand/size/category/gender), `ProductAttribute` (pickup spots + métodos de pago, reusando el mismo estilo de chip), `H2` (sección reviews), `ReviewCard` (uno por review), `Pagination` (reviews), `EmptyState` (sin reviews), `ReservationModal` (`modal.tag`), `FeedbackModal` (resultado de reserva enviada / verificación / reporte enviado), `ShareLinkModal`, `ConfirmModal` (×2, acciones admin: pausar/eliminar), `Select`/`Dropdown` (motivo de reporte, dentro del modal de reporte). **Ad-hoc NUEVO:** `ReportProductModal` (form de reporte — hoy es markup inline en `detail.jsp`, no un tag propio; en React es un componente propio que envuelve `Select` + `TextInput` + el flujo de 2 modales encadenados reporte→confirmación), `AdminProductActionsMenu` (dropdown flotante sobre la imagen con pausar/reanudar/eliminar, visible solo `hasRole('ADMIN')` y no-owner y no-historical).
- **Datos / Endpoints** (`01 §5`):
  - Detalle del producto: `GET /products/{id}` — público, **MIME "decorated"** (`application/vnd.paw.product.v1+json` con variante decorated) para traer `averageRating`/`ratingCount` calculados vía headers custom `X-Rent-Slopes-*` (`00 §5 R22`) en vez de como atributo crudo del body — el cliente arma el objeto de rating combinando body + esos headers. Trae también `imageIds`, `pickupSpots` (con su propio horario), `paymentPreference`, `effectivePrice`/`defaultPrice`, bloques ya resueltos.
  - Fechas bloqueadas para el calendario: **sin fila propia en `01 §5`** — hoy es `blockedDatesJson` armado server-side por `BlockService.getBlockedDateRanges`. Ver `open_questions`: ¿es parte del payload de `GET /products/{id}/availability` (que sí tiene fila, pública) o necesita su propio sub-recurso? **Asumido** por ahora: reusar `GET /products/{id}/availability` también desde el detalle público (mismo endpoint que alimenta la pantalla de disponibilidad del owner, filtrando en el cliente lo que corresponda mostrar a un no-owner — o el backend ya devuelve una vista reducida para no-owner; confirmar en implementación).
  - Precios especiales para las etiquetas del calendario: mismo caso que arriba — hoy `specialPricesJson` sale de `ProductService.getActiveSpecialDtos`, sin endpoint dedicado en la tabla. **Asumido:** viene embebido en `GET /products/{id}` (el DTO decorated) en vez de un endpoint aparte, dado que es información inherente al producto, no a la disponibilidad.
  - Cotización en vivo (calendario de la página **y** dentro del modal de reserva): `GET /products/{id}/quote?from=&to=` — público, ya devuelve JSON `{total, segments:[{from,to,pricePerDay,days,subtotal}]}` (`QuoteResponse`, sin cambios de forma). **Nunca calcular el precio client-side** — cualquier cambio de fechas dispara este fetch; hoy **solo el modal** descarta respuestas obsoletas con un contador de secuencia, el calendario de la página no (ver **Paridad no obvia**) — la SPA debe proteger **ambos** consumidores.
  - Reviews del producto: `GET /reviews?productId={id}&page=` (Ola 2 — filtro por query param, no por path) — público, paginado (`Link` + `X-Total-Count`).
  - Estado de favorito del usuario logueado sobre este producto: viene de `GET /users/{id}/favorites` (Ola 1) — la SPA puede resolverlo del listado ya cacheado por TanStack Query en vez de un endpoint 1:1 por producto; **si no está cacheado**, no hay fila explícita para "is this product favorited by me" — asumido: se infiere del listado completo de favoritos del usuario (ya paginado/limitado, `00 §9`).
  - Crear reserva: `POST /rents {productId, from, to, pickupSpotId}` (Ola 2) → 201 — **sin `paymentMethod`**: el método de pago se elige en la transición a pago (`01 §5 Ola 2`). Requiere login (`renter`); el `@PreAuthorize` real hoy es `@rentAccessHandler.canCreateRent(authentication, #id)` — replicar como guard de UI (ocultar/deshabilitar CTA de reserva si no logueado, si sos el dueño, o si el backend igual rechazaría) pero **la autorización real la sigue haciendo el servidor** (403 si se intenta igual).
  - Reportar producto: `POST /reports {productId, reason, comments}` (Ola 3) → 201. Requiere login.
  - Favorito toggle: `POST /users/{me}/favorites {productId}` (agregar) / `DELETE /users/{me}/favorites/{productId}` (quitar) (Ola 1, patrón conexión — D-15).
  - Acciones admin (pausar/reanudar/eliminar): `PATCH /products/{id} {status}` / `DELETE /products/{id}` (Ola 1) — requiere `ROLE_ADMIN`, solo si no-owner y no-historical.
- **Estado-en-URL:** ninguno propio de filtrado — el único query param con estado real es `page` para la paginación de reviews (`GET /reviews?productId={id}&page=`), y `dateFrom`/`dateTo` como **prefill de solo lectura al montar** (no se re-sincronizan con la URL mientras el usuario mueve el calendario — hoy, además, las fechas elegidas se persisten en `localStorage` bajo la key `paw.rent.dates.<productId>` para sobrevivir un refresh sin volver a la URL de prefill; replicar el mismo mecanismo de persistencia local, no subirlo a la URL).
- **Formularios:**
  - **`RentForm`** (reserva, dentro del `ReservationModal` — mismo modelAttribute que la página, comparten calendario sincronizado):
    - `startDate` / `endDate`: requeridos, `startDate` debe ser hoy o futuro (`@FutureOrPresentDate`), `startDate < endDate` (`@ValidDateRange`, error atado a `endDate`), y el rango completo debe estar disponible (`@ValidRentAvailability` — sin overlap con bloqueos/reservas existentes).
    - `pickupSpotId`: requerido (`@NotNull`) — auto-seleccionado y oculto si el producto tiene un solo pickup spot; tile de radio si tiene varios.
    - Mapeo de 400: `field` `startDate`/`endDate`/`pickupSpotId` → resaltar el input correspondiente (mismo patrón que hoy con `<form:errors path="...">`); si el 400 llega antes de que el usuario haya tocado el calendario (ej. reabrir tras un error de validación previo), el modal debe reabrirse automáticamente mostrando el error (hoy: `<spring:hasBindErrors name="rentForm">` fuerza `openModal()` en `DOMContentLoaded` — replicar como: si la mutación de crear reserva falla con 400, reabrir el modal con los errores en vez de navegar).
    - Validación client-side espejada: ambas fechas presentes antes de permitir submit (hoy `validateModalForm()` solo chequea eso — el resto lo valida el server); no bloquear submit por disponibilidad client-side (esa validación es 100% server, el calendario solo pinta los bloqueos ya conocidos).
  - **`ReportProductForm`** (dentro del modal de reporte):
    - `reason`: requerido (`@ReportReasonRequired` rechaza el placeholder vacío) — el botón de submit debe permanecer deshabilitado hasta elegir un motivo (paridad de UX, no solo validación).
    - `comments`: opcional, `@Size(max = 1000)` — normalizar `\r\n` → `\n` antes de contar caracteres si se implementa un contador (el backend ya lo hace en el `setComments`, pero un contador client-side de caracteres debe contar igual que el backend para no mostrar un número distinto del que el 400 reportaría).
    - Mapeo de 400: `field` `reason`/`comments` → error bajo el select/textarea correspondiente.
    - Flujo de 2 pasos: click en "Enviar reporte" (con motivo elegido) → modal de **confirmación** (no envía todavía) → confirmar ahí recién dispara el `POST`. Cancelar la confirmación reabre el form de reporte con el input intacto (no se pierde lo tipeado).
- **i18n:** `product.rentDates`, `product.rentDates.placeholder`, `product.total`, `product.perDay`, `product.totalDays`, `product.requestBooking`, `product.availabilityNote`, `product.description`, `confirm.close`, `product.sent.success.{title,desc}`, `product.sent.error.{title,desc}`, `product.sent.understood`, `product.selfProvider.disabled`, `reviews.section.title`, `reviews.empty.{title,desc}`, `reviews.count` (choice), `product.detail.owner.{edit,replicate}`, `product.pauses.manage`, `product.detail.admin.label`, `admin.products.action.{pause,resume,delete}`, `admin.products.pause.confirm.*`, `admin.products.delete.confirm.*`, `product.historical.{title,desc}`, `product.share.button`, `product.detail.report.button`, `favorite.{add,remove}`, `favorite.flash.{added,removed}`, `product.flash.selfProviderError`, `enum.condition.<slug>`, `enum.category.<slug>`, `enum.gender.<slug>`, `enum.size.<slug>`, `currency.symbol.<slug>`, `product.pickupSpots.label`, `product.pickupSpots.schedule` (con 2 argumentos from/to), `product.pickupSpots.showMore` (con argumento numérico)/`showLess`, `product.detail.paymentMethods.label`, `product.payment.cash.label`, `product.payment.bankTransfer.label`, `product.report.modal.title`, `product.report.modal.intro`, `product.report.reason.{label,placeholder}`, `product.report.comments.{label,placeholder}`, `product.report.{submit,cancel}`, `product.report.confirm.{title,body,confirmBtn,cancelBtn}`, `product.report.flash.error.{self,invalid}`, `product.report.sent.title`, `product.report.flash.success`, `report.reason.<ENUM_NAME>` (usa `.name()`, no `.slug` — distinto del resto de enums de la app), `modal.title`, `modal.subtitle`, `modal.rentDates`, `modal.rentDates.placeholder`, `modal.total`, `modal.perDay`, `modal.totalDays`, `modal.btn.{cancel,confirm}`, `modal.sending`, `modal.pickupSpot.label`, `carousel.close`, `carousel.prev`, `carousel.next`.
- **Paridad no obvia:**
  - **Modo histórico:** producto no-`ACTIVE` visto por un usuario autenticado → ocultar por completo: acciones (compartir/favorito/reportar), tarjeta de reserva/CTA, y el bloque de acciones admin. Mostrar solo el banner informativo + los datos. Es un derivado puro de `product.active`, no un campo aparte del DTO.
  - **El precio nunca se calcula en el cliente.** Tanto el resumen de la página (fuera del modal) como el del modal de reserva llaman a `GET /products/{id}/quote` en cada cambio de fecha. **Hoy solo el modal** (`modal.tag`, contador `modalQuoteSeq`) descarta respuestas que llegan fuera de orden; el calendario de la página (`products/detail.jsp`, `updatePriceSummary`) hace un `fetch` liso sin ningún guard — es una race condition latente en el código actual (el usuario puede cambiar de fecha más rápido de lo que resuelve el fetch anterior y ver el precio de una selección vieja). La SPA **debe** proteger ambos consumidores por igual con `AbortController` o el patrón de invalidación de TanStack Query, no un simple `useEffect` sin guard de carrera — esto además cierra el race latente que hoy solo existe en el calendario de página.
  - **Persistencia local de fechas elegidas:** `localStorage['paw.rent.dates.<productId>']` guarda `{from, to}` mientras el usuario no confirma la reserva; se restaura al volver a la página **solo si el calendario llega vacío** (si vino un prefill válido por query param o por bind de error, ese prefill gana). Se limpia justo antes de que el submit del modal salga hacia el servidor (no antes, para no perder el estado si el usuario cancela el submit por validación client-side).
  - **El calendario de la página y el del modal están sincronizados**: abrir el modal (`show.bs.modal` hoy) copia las fechas ya elegidas en el calendario de la página hacia el calendario del modal y dispara el quote ahí también — en React esto es simplemente **compartir el mismo estado de fechas** entre ambos componentes (o levantar el estado a un padre común), no dos calendarios independientes.
  - **Pickup spots — un solo spot vs. varios:** un solo spot se auto-selecciona (oculto al usuario salvo mostrar la tile informativa, sin controles); varios spots = grupo de radio buttons nativo. Esta rama de UI debe replicarse exactamente (no convertir el caso de 1 spot en un select con una sola opción — la UX actual lo trata como "no hay nada que elegir").
  - **Botón de favorito con 3 estados posibles** según el `ProductCard`/detalle: interactivo (viewer logueado no-owner), oculto (`noFavorite` o eres el dueño) — en el detalle específicamente: el botón de favorito **no se muestra si sos el dueño** (`isOwner`), y si no estás logueado, el botón de reportar redirige a `/login` en vez de abrir el modal (mismo patrón para favoritos: hoy el corazón directamente no se renderiza si `loggedUser` es null, no hay una versión "click → ir a login" para favoritos como sí la hay para reportar — no inventar ese flujo, replicar la asimetría real).
  - **Compartir:** el modal de compartir arma la URL con `window.location.origin + path` (donde `path` es la URL canónica del producto, `history.replaceState`-friendly) y expone WhatsApp/Facebook con la URL codificada + botón "copiar" que **debe** usar `window.pawCopyToClipboard` (o el equivalente helper compartido en React) — el deploy corre sobre HTTP, `navigator.clipboard` es `undefined` ahí, así que el copy tiene que tener el fallback `execCommand` (ver `docs/views-and-jsp.md`, "Copy-to-clipboard").
  - **Reviews:** el resumen de rating junto al título de la sección (estrellas + score + count) solo se muestra si `ratingCount > 0` — sin reviews, directamente `EmptyState`, sin fila de "0.0 ★ (0)". El score usa 1 decimal (`fmt:formatNumber maxFractionDigits="1"` hoy) — replicar el mismo redondeo/formato, no mostrar más decimales.
  - **Reviews con fotos:** cada `ReviewCard` puede tener un grid de fotos que abre un **lightbox** propio (script `review-photos.js`, separado del lightbox del `ImageCarousel` de las fotos del producto — son 2 lightboxes distintos con sus propios controles prev/next/close, no reusar el mismo componente sin verificar que soporte doble instancia en la misma página, ver bug conocido de `ImageCarousel`/`ProductCard` con flags globales compartidos en `03 §4`).
  - **Reply del provider a una review** se muestra dentro del mismo `ReviewCard` (ícono reply + texto + fecha) — es de solo lectura desde esta pantalla (la respuesta se escribe desde `rent-action-panel` en la gestión de la reserva, fuera de esta vertical); no agregar acá un formulario de respuesta.
  - **Acciones admin sobre el producto** (pausar/reanudar/eliminar) van con modal de confirmación (`ConfirmModal`) antes de disparar el `PATCH`/`DELETE` — nunca ejecutar la acción directo al click del ítem del dropdown.
  - **`<html lang>`** dinámico por locale activo (no hardcodear `"es"`), igual que en landing/catálogo.
- **Tests (Vitest):**
  - Cambiar el rango de fechas del calendario de la página dispara exactamente un fetch de quote por selección estable (no uno por cada movimiento intermedio del mouse) y descarta la respuesta de un fetch anterior si llega después de uno más nuevo (mock con delays invertidos).
  - Con un solo pickup spot, el formulario de reserva envía ese id sin mostrar ningún control de selección; con varios, requiere que el usuario elija uno antes de permitir el submit client-side.
  - El modo histórico (producto no-activo, usuario autenticado) oculta CTA de reserva/favorito/reportar/admin y muestra el banner; el mismo producto para un usuario anónimo nunca llega a renderizarse (la carga de datos falla con 404 antes).
  - El flujo de reporte no dispara el `POST` hasta confirmar en el segundo modal, y cancelar la confirmación conserva el motivo/comentario ya cargado en el primer modal.

---

### 4. `products/availability.jsp` → `/products/:id/availability`

- **Ruta React:** `/products/:id/availability`.
- **Guard:** owner-self. Backend: `@PreAuthorize("@productAccessHandler.isOwner(authentication, #id)")` sobre `GET /products/{id}/availability` — 403 si el usuario autenticado no es el dueño del producto (o si es anónimo, redirige a login vía el flujo estándar de auth). `ProtectedRoute` client-side: requiere sesión + verificación de ownership contra el producto cargado (mismo patrón que el resto de pantallas "owner-self" — el guard real de todos modos lo hace el servidor).
- **Componentes** (de `03 §4`): `Navbar`, `PageHeader` (con `BackLink` a `/my-listings` y un slot de acción a la derecha con el botón "Gestionar pausas"), `AvailabilityCalendar` (modo solo-lectura — `rentedRangesJson`/`pausedRangesJson`), `H4` (título de la lista de reservas), `RentStatusBadge` (badge de estado por cada reserva listada), `EmptyState`/mensaje simple para "sin reservas" (hoy es un `<p>` plano, no un `EmptyState` completo — replicar como texto simple, no forzar el componente pesado si el original no lo usa).
- **Datos / Endpoints** (`01 §5`):
  - `GET /products/{id}/availability` (Ola 1) — owner. Debe traer: el producto (para `paused`/`effectivePrice`/`defaultPrice`), las reservas activas del producto con su rango de fechas + nombre del renter + precio total + moneda + estado, y los bloques de pausa (rango de fechas, sin nombre asociado). **Nota de forma:** hoy esto es un único `ModelAndView` con 5 objetos distintos armados a mano por el controller (`rentedRangesJson`, `pausedRangesJson`, `specialPricesJson`, `product`, `rents`) — en REST esto debería resolverse como **un solo payload de `GET /products/{id}/availability`** con esa forma (bloques reservados + bloques pausados + precios especiales activos), no 5 llamadas separadas; confirmar el shape exacto del DTO en la implementación (`open_questions`: ¿el DTO de availability incluye el nombre del renter y el precio total de cada reserva, o hay que cruzarlo con `GET /rents/{id}` por cada uno? Preferible que el propio endpoint de availability ya traiga esos campos denormalizados, como hace hoy el JSON armado a mano, para no introducir N+1 en el cliente).
- **Estado-en-URL:** ninguno — el mes visible del calendario es estado de UI puro (no viaja a la URL ni al backend; el filtrado de la lista de reservas por mes visible es 100% client-side sobre los datos ya cargados, ver **Paridad no obvia**).
- **Formularios:** ninguno — pantalla 100% de lectura.
- **i18n:** `availability.title`, `availability.rents.title`, `availability.rents.empty`, `availability.rents.empty.month`, `availability.backToListings`, `product.pauses.manage`, `availability.paused.banner`, `currency.symbol.<slug>`.
- **Paridad no obvia:**
  - **Filtrado dinámico de la lista de reservas por mes visible del calendario:** al navegar el calendario a otro mes (evento `availcal:monthchange` hoy), la lista de reservas de la derecha se filtra **client-side** para mostrar solo las que solapan ese mes (comparando `data-rent-from`/`data-rent-to` contra el primer/último día del mes visible) — no es un refetch al backend, es un filtro puro sobre los datos ya cargados. Si no hay ninguna reserva visible para ese mes, se muestra el mensaje `availability.rents.empty.month` (distinto del mensaje de "no hay reservas en absoluto", `availability.rents.empty`).
  - **Hover cruzado calendario↔lista:** pasar el mouse sobre una celda "reservada" del calendario resalta la card de esa reserva en la lista (y viceversa, hover sobre la card resalta las celdas del calendario que caen en su rango). Es un efecto puramente visual sobre datos ya en memoria — implementar con estado de "id resaltado" compartido entre ambos componentes, no con manipulación directa del DOM como hoy.
  - **Banner de "publicación pausada"** se muestra solo si `product.paused` es true — es un derivado del estado del producto, no un campo aparte.
  - El botón "Gestionar pausas" navega a `/products/:id/pauses?from=availability` — el query param `from=availability` es señal de "volver acá" para esa pantalla (fuera de esta vertical); mantenerlo igual en la SPA si la pantalla de pausas lo consume para el botón de volver.
- **Tests (Vitest):**
  - Navegar el calendario a un mes sin reservas solapadas oculta todas las cards y muestra el mensaje `availability.rents.empty.month`; navegar a un mes con reservas las vuelve a mostrar.
  - El hover sobre una card resalta exactamente las celdas del calendario dentro de su rango `[from, to]` (inclusive) y ninguna otra.
  - El banner de "pausado" se muestra si y solo si el producto cargado tiene `paused = true`.

---

## Notas transversales de la vertical (no repetidas por pantalla)

- **Precio nunca en el cliente:** las 3 pantallas con calendario de precios (`catalog` para el total estimado, `detail` para el quote de reserva, `availability` para las etiquetas de precio por día) reciben el cálculo ya resuelto del backend (`CatalogItem.rentTotal` en catálogo, `GET /products/{id}/quote` en detalle, precios especiales embebidos en `GET /products/{id}/availability`) — ninguna reimplementa la regla de precedencia `Price.EFFECTIVE_ORDER` en JS.
- **`<c:out>`/XSS:** todo texto de usuario que hoy pasa por `<c:out>` (título/descripción del producto, comentario de review, comentario de reporte, nombre de renter) se renderiza en React vía JSX de texto plano (`{value}`), nunca `dangerouslySetInnerHTML` — paridad automática, no requiere anotación por pantalla salvo esta nota general.
- **Clipboard HTTP-safe:** el único uso en esta vertical es el botón "copiar" del `ShareLinkModal` en el detalle — ver pantalla 3.

---

## Vertical 2 — Auth + Perfil + Pickup spots + Solicitud de location (Ola 0)

> Fuentes leídas completas: `auth/{login,register,reset-password,reset-password-invalid,verify-email-sent,verify-email-invalid,reactivate-account,admin-invite-invalid}.jsp`, `profile/{index,pickup-spot-setup}.jsp`, `location/requestLocation.jsp`, `error/{400,403,404,409,413,500}.jsp` + sus controllers (`LoginController`, `LoginControllerAdvice`, `PasswordResetController`, `VerifyEmailController`, `AccountReactivateController`, `ProfileController`, `PickupSpotSetupController`, `RequestLocationController`, `GlobalExceptionHandler`) + forms (`LoginForm`, `RegisterForm`, `ForgotPasswordForm`, `ResetPasswordForm`, `ReactivateAccountForm`, `ResendVerifyEmailForm`, `UpdateNameForm`, `UpdateSurnameForm`, `UpdateCbuForm`, `ChangePasswordForm`, `UpdateProfilePictureForm`, `PickupSpotForm`, `SelfDeactivateForm`, `RequestLocationForm`).
>
> **Gap de diseño detectado (afecta las pantallas 3 y 4, ver `open_questions`):** el patrón "token = contraseña temporal" de `00 §7` redime con `Authorization: Basic base64(email:token)`, pero los links de mail de reset (`PasswordResetServiceImpl.buildResetUrl`) y de verify (`EmailVerificationServiceImpl.buildVerifyUrl`) hoy llevan **solo** `?token=...`, sin `email`. El token es un `UUID.randomUUID()` opaco (no un JWT), así que el front no puede derivar el email del token. Asumido abajo: el backend agrega `&email=` a ambos links (cambio de una línea en cada `build*Url`, Ola 0) para que el front arme el Basic. Ninguna pantalla de esta vertical asume un endpoint que no esté en `01 §5`.

---

### 1. `auth/login.jsp` → `/login`

- **Ruta React:** `/login?next=<path>` — `next` es la única query param; espeja el `?next=` server-side actual (destino protegido a donde volver tras loguearse).
- **Guard:** público. Si ya hay token válido en `tokenStore`, redirigir a `next` (o `/`) sin mostrar el form (paridad con el `if (loggedUser != null) redirect` del controller).
- **Componentes:** `AuthNavbar`, `H2`, `TextInput` (email, password), `Button`, `FeedbackModal` (2 instancias: `forgotSentModal` éxito de "te mandamos el mail", `resetSuccessModal` con `staticBackdrop`). Modal "olvidé mi contraseña" es un modal Bootstrap ad-hoc (no hay tag dedicado en el catálogo — nuevo componente **NUEVO** `ForgotPasswordModal`, form propio con `TextInput` email). Alertas de error (`auth-alert--warning/info/danger`) son **NUEVO** componente `AuthAlert` (variant `warning|info|danger`, icono+título+mensaje+CTA opcional).
- **Datos / Endpoints:**
  - Submit login: `POST /auth` con `Authorization: Basic base64(email:password)` (no es un body JSON — `00 §6 R24`). Éxito → `200` + headers `X-Access-Token`/`X-Refresh-Token`; guardar tokens, navegar a `next` o `/`.
  - Error de login: el backend distingue no-verificado / desactivado / baneado / credenciales inválidas (`DisabledReasonResolver`, `01 §3.4`). **El shape exacto del error 401 no está especificado en `00`/`01` más allá de mencionar el resolver** — ver `open_questions`. Asumido: `401` con body `{"errorCode": "UNVERIFIED"|"DEACTIVATED"|"BANNED"|"INVALID_CREDENTIALS"}` que el front mapea al `AuthAlert` correspondiente (antes eran los 4 casos de `?error=` en la URL).
  - "Olvidé mi contraseña": `POST /users` con MIME especial de reset + `{email}` en el body (`00 §7`, dispara el mail). Siempre responde éxito (anti-enumeración) → abre `forgotSentModal`.
- **Estado-en-URL:** solo `next` (se preserva en el submit vía hidden/param, no en filtros/paginación). Ninguna paginación en esta pantalla.
- **Formularios:**
  - Login: `email` (`@NotBlank @Email @Size(max=255)`), `password` (`@NotBlank @Size(min=8,max=100)`), `rememberMe` (checkbox — con JWT esto controla si se persiste el refresh token en `localStorage` vs. `sessionStorage`/memoria; no hay campo de servidor equivalente, es puramente client-side ahora). Mapeo de 400 no aplica (login no es un `@Valid` de Jersey — es Basic auth; los 400 de email/password vacíos se validan client-side antes de armar el header Basic).
  - Forgot-password modal: `email` (`@NotBlank @Email @Size(max=255)`) → 400 `ErrorDto{field:"email"}` si el backend igual valida el MIME especial.
- **i18n:** `auth.login.*` (title/email/password/rememberMe/submit/noAccount/register/error*/reactivate.cta/loggedOut/registered/forgotPassword), `auth.forgot.*` (title/description/email/submit/cancel/sending/sent.title/sent.desc/sent.understood), `auth.reset.success.*` (title/desc/goLogin), `account.reactivate.success`, `confirm.close`.
- **Paridad no obvia:**
  - 4 variantes de alerta de error mutuamente excluyentes (`unverified`/`deactivated`/`banned`/genérico) — la de `deactivated` incluye un CTA a `/account/reactivate`.
  - Flashes "sesión cerrada" (`?logout`) y "registro exitoso" (`?registered`) — en SPA esto es un toast/flash pasado por `location.state` de React Router tras el `navigate()` de logout/registro, no un query param persistente.
  - El modal de forgot-password tiene su propio botón con estado "enviando..." (`data-loading-text`) — reproducir con estado `isPending` de la mutation.
  - Tras un reset de password exitoso, se abre `resetSuccessModal` con `data-bs-backdrop="static"` (no se puede cerrar con click afuera/Escape) — en React, modal de resultado no descartable salvo el botón.
  - El link "olvidé mi contraseña" abre el modal (`data-bs-target`), no navega — mantener como modal, no ruta separada.
- **Tests (Vitest):**
  - El interceptor de auth: login exitoso guarda `X-Access-Token`/`X-Refresh-Token` en el store correcto según `rememberMe`.
  - Mapeo de `errorCode` del 401 → qué `AuthAlert` variant se renderiza (los 4 casos).
  - `next` sobrevive al submit y se usa para el redirect post-login (mockeando `POST /auth` 200).
  - El submit del forgot-password form dispara `POST /users` con el MIME correcto y abre el modal de éxito al resolver, incluso si el email no existe (anti-enumeración: mismo comportamiento).

---

### 2. `auth/register.jsp` → `/register`

- **Ruta React:** `/register?next=<path>&email=<prefill>&token=<adminInviteToken>` — `email`/`token` prefillean el form cuando se llega desde un link de invitación admin (`GET /register?email=...&token=...` hoy).
- **Guard:** público. Si ya hay token válido, redirigir a `/`.
- **Componentes:** `AuthNavbar`, `H2`, `TextInput` (name, surname, email, password con `passwordRules`, confirmPassword con `matchInput`), `Button` (con estado loading). Modal de conflicto de identidad (`identityConflictModal`, `data-bs-backdrop="static"`) es **NUEVO** componente `IdentityConflictModal` (2 columnas comparando nombre/apellido existente vs. nuevo, cada una con botón "mantener este").
- **Datos / Endpoints:**
  - Submit: `POST /users` → `201 Created` + `Location` (registro exitoso, sin verificación requerida) **o** redirect a verificación (ver pantalla 4) **o** `409` de conflicto de identidad (ver abajo) **o** `410 Gone` si `adminInviteToken` es inválido/consumido/expirado (`GoneExceptionMapper` → `InvalidAdminInviteTokenException`, `01 §4.3`) → el front muestra un estado de error inline (equivalente a `admin-invite-invalid.jsp`, ver "Paridad no obvia").
  - Body: `{name, surname, email, password, confirmPassword, identityChoice?, adminInviteToken?}`.
  - Conflicto de identidad (`IdentityConflictException`, hoy atrapada por `LoginControllerAdvice` — un `@ControllerAdvice` **scoped al controller MVC**, no un `ExceptionMapper` de la tabla de `01 §4.3`): el nombre/apellido enviado difiere del stub existente (invite admin con nombre distinto). **No está en la tabla de `ExceptionMapper`s de `01 §4.3`** — asumido: mapea a `409 Conflict` con un body enriquecido `{errorCode:"IDENTITY_CONFLICT", existingName, existingSurname, newName, newSurname}` (no el `ErrorDto{field,errorMessage}` genérico). Ver `open_questions`.
  - Reintento tras elegir en el modal: mismo `POST /users` con `identityChoice` seteado a `"EXISTING"` o `"NEW"` (valores de `IdentityChoice` enum vía `.name()`).
- **Estado-en-URL:** `next`, `email`, `token` (todos de solo-lectura al montar, no cambian con la interacción del usuario).
- **Formularios:** `name`/`surname` (`@NotBlank @Size(max=80)`), `email` (`@NotBlank @Email @Size(max=255)`, **readonly** si `adminInviteToken` está presente — mostrar el hint `auth.register.email.invite.locked`), `password`/`confirmPassword` (`@NotBlank @Size(min=8,max=100)`, class-level `@PasswordsMatch` → error en `confirmPassword`), `@NewUser` class-level (email ya registrado — se saltea cuando hay `adminInviteToken`, error en `email`). Mapeo 400: `ErrorDto.field` → el input correspondiente (`name`/`surname`/`email`/`password`/`confirmPassword`).
- **i18n:** `auth.register.*` (title/name/surname/email/email.invite.locked/password/confirmPassword/submit/hasAccount/login/submitting/conflict.title/conflict.subtitle/conflict.existing/conflict.new/conflict.name/conflict.surname/conflict.keep).
- **Paridad no obvia:**
  - El botón submit cambia a spinner + texto "enviando..." mientras la mutation está en curso.
  - El modal de conflicto es `static` backdrop + sin tecla Escape — el usuario **debe** elegir una opción (no hay botón "cancelar").
  - `admin-invite-invalid.jsp` (410) se renderiza como una **pantalla completa** en MVC (no un inline); en la SPA, decidir si es un estado inline en `/register` o una redirección a una ruta de error dedicada — asumido: estado inline (icono + texto + CTA "volver a /login") reemplazando el form, mismo patrón que las otras "-invalid".
  - El email es de solo lectura cuando viene de invite — el input debe estar `disabled` (no solo `readOnly`) para que no se intente re-enviar editado, pero igual viajar en el body del `POST` (usar valor controlado, no del DOM).
- **Tests (Vitest):**
  - Cuando `adminInviteToken` está presente, el campo email se renderiza deshabilitado y prellenado, y `@NewUser` no se dispara client-side.
  - `POST /users` devuelve `409 IDENTITY_CONFLICT` → se abre el modal con los 4 valores (existingName/existingSurname/newName/newSurname) y el click en cada botón reintenta con el `identityChoice` correcto.
  - `POST /users` devuelve `410` → se reemplaza el form por el estado "invite inválido".
  - Mapeo de `400 ErrorDto[]` a los 5 campos posibles.

---

### 3. `auth/reset-password.jsp` (+ `auth/reset-password-invalid.jsp`) → `/reset-password`

- **Ruta React:** `/reset-password?token=<token>&email=<email>` — **`email` es un query param NUEVO** que el link de mail debe empezar a incluir (ver gap de diseño en el encabezado del fragmento); sin él el front no puede armar el `Basic`.
- **Guard:** público.
- **Componentes:** `AuthNavbar`, `H2`, `TextInput` (password con `passwordRules`, confirmPassword con `matchInput`), `Button`. Estado inválido/expirado: mismo patrón que `admin-invite-invalid` — icono + `H2` + `P` + `Button` (href a `/login`) — **NUEVO** componente compartido `TokenInvalidState` (icono, título, descripción, CTA) reusado también en la pantalla 4.
- **Datos / Endpoints:**
  - Al montar: `POST /auth` con `Authorization: Basic base64(email:token)` (patrón `00 §7`; reemplaza el `passwordResetService.validateToken(token)` que hoy corre en el `GET`). `200` → guarda access+refresh, muestra el form de nueva contraseña. `410 Gone` (`InvalidPasswordResetTokenException`) → renderiza `TokenInvalidState` (paridad con `reset-password-invalid.jsp`).
  - Submit del form: `PATCH /users/{id}` `{password}` (id sale del claim del access token temporal obtenido en el paso anterior) → `200` → limpiar tokens temporales, mostrar `resetSuccessModal` (ver pantalla 1) y redirigir a `/login`.
- **Estado-en-URL:** `token`, `email` (de solo lectura).
- **Formularios:** `password`/`confirmPassword` (`@NotBlank @Size(min=8,max=100)`, class-level `@PasswordsMatch` → error en `confirmPassword`). Mapeo 400 → `password`/`confirmPassword`.
- **i18n:** `auth.reset.title/password/confirmPassword/submit`, `auth.reset.invalidToken`, `auth.reset.backToLogin`.
- **Paridad no obvia:** el flujo cambia de forma: hoy el `GET` valida el token **antes** de mostrar el form (si es inválido, nunca se ve el form); en la SPA la validación es la llamada `POST /auth` al montar — mientras resuelve, mostrar un loading state (no hay hoy un "cargando" server-side porque el `GET` era síncrono). El submit ya no manda `token` en el body (viajaba como hidden field) — ahora la identidad ya está probada por el access token temporal del paso 1, el `PATCH` solo lleva `password`.
- **Tests (Vitest):**
  - `POST /auth` Basic con email:token exitoso → habilita el form; fallido (410) → muestra `TokenInvalidState`.
  - El submit arma el body `{password}` (sin `token`) y usa el access token temporal en el header `Authorization: Bearer` del `PATCH`.
  - `@PasswordsMatch` client-side: passwords distintos deshabilitan el submit / muestran error antes de llamar a la API.

---

### 4. `auth/verify-email-sent.jsp` (+ `auth/verify-email-invalid.jsp`, deep-link `/verify-email`) → `/verify-email/sent` y `/verify-email`

- **Ruta React:** `/verify-email/sent?email=<email>` (landing tras registro) y `/verify-email?token=<token>&email=<email>` (deep-link del mail — **`email` es el mismo query param NUEVO** que en la pantalla 3).
- **Guard:** público.
- **Componentes:** `AuthNavbar`, `H2`, `P` (con el email interpolado vía i18n `arguments`), `Button` (variant secundario, "reenviar"). Estado inválido reusa `TokenInvalidState` (pantalla 3).
- **Datos / Endpoints:**
  - `/verify-email` (deep-link): al montar, `POST /auth` `Basic email:token` (mismo patrón token-temporal) → `200` → cuenta verificada + login automático (tokens guardados) → redirect a `/`. `410 Gone` (`InvalidVerificationTokenException`) → `TokenInvalidState`.
  - `/verify-email/sent`: reenviar → `POST /users` con MIME especial (mismo mecanismo de disparo que forgot-password, pero para verificación — **no está desambiguado en la tabla de `01 §5 Ola 0`, que solo lista el disparo de reset**; asumido: el mismo `POST /users` con un MIME distinto, o un segundo trigger sobre el mismo recurso). Ver `open_questions`.
- **Estado-en-URL:** `email` (para mostrarlo y prefillear el reenvío), `token` (solo en `/verify-email`).
- **Formularios:** reenvío = `email` oculto (`@Size(max=255)`, sin más validación — el submit es un botón, no hay campo visible). Sin mapeo de 400 relevante (anti-enumeración: siempre "éxito").
- **i18n:** `auth.verifySent.title/resend/resendSent/desc` (con argumento `email`), `auth.verifyInvalid.title/desc`, `auth.reset.backToLogin`.
- **Paridad no obvia:** el `GET /verify-email` real (deep-link) hoy hace login automático server-side (`AuthSupport.autoLogin`) y redirige a `/` o `/login` según si la cuenta terminó habilitada; en la SPA, tras el `POST /auth` exitoso el front decide el redirect (a `/` si el usuario quedó `enabled`, o a `/login` con flash si no — caso borde: cuenta desactivada antes de verificar el email). El flash "resendSent" se muestra inline en la misma pantalla (no un modal).
- **Tests (Vitest):**
  - `/verify-email?token=&email=` exitoso → guarda tokens y redirige a `/`.
  - `/verify-email` con token inválido/expirado (410) → `TokenInvalidState`.
  - Reenviar en `/verify-email/sent` → siempre muestra el flash de éxito, incluso si el email no existe.

---

### 5. `auth/reactivate-account.jsp` → `/account/reactivate`

- **Ruta React:** `/account/reactivate?email=<prefill>`.
- **Guard:** público (un usuario desactivado no puede autenticarse, así que este flujo es necesariamente anónimo).
- **Componentes:** `AuthNavbar`, `H2`, `P` (help text), `TextInput` (email, password), `Button`, link "volver a login".
- **Datos / Endpoints:** resuelto — es la fila agrupada `verify / forgot / reset / reactivate` de `01 §5 Ola 0` (patrón token = contraseña temporal, `00 §7` mecanismo #7: un solo MIME `token-request`). Disparo: la SPA pide el token por mail con `POST /users` (MIME `token-request` + `{email}`); el backend, al ver la cuenta `self-deactivated` (`enabled=false`), manda el mail de reactivación. El usuario vuelve del mail con `?token=&email=`. Redención: la SPA hace `POST /auth` con `Authorization: Basic base64(email:token)` — el backend re-habilita la cuenta al redimir el token y devuelve `access`+`refresh` ("Verify y reactivación = mismo mecanismo (primer login con el token temporal)", `01 §5 Ola 0`).
- **Estado-en-URL:** `email` (prefill).
- **Formularios:** `email` (`@NotBlank @Email @Size(max=254)`), `password` (`@NotBlank @Size(max=200)`), class-level `@ReactivatableAccount` (error genérico en `password` — anti-enumeración: no distingue "no existe" de "contraseña incorrecta" de "ya estaba activa"). Mapeo 400/409 → siempre bindear el mensaje genérico al campo `password` (mismo comportamiento que hoy: 3 catches en el controller —`ConflictException`/`ForbiddenException`/`ResourceNotFoundException`— todos colapsan al mismo error inline).
- **i18n:** `account.reactivate.title/email/password/submit/help/backToLogin`, `account.reactivate.success` (usada en `/login` tras el redirect).
- **Paridad no obvia:** éxito → redirige a `/login` con flash `reactivateSuccess` (mostrado en la pantalla 1, no acá). El error de "race condition" (estado cambió entre validar y ejecutar) se muestra igual que un error de credenciales normal — no un mensaje distinto.
- **Tests (Vitest):**
  - Cualquiera de los 3 escenarios de error del backend (conflict/forbidden/not-found) se renderiza como el mismo mensaje genérico en `password`.
  - Éxito → redirige a `/login` pasando el flag de flash (vía `location.state`, no query param persistente).

---

### 6. `profile/index.jsp` → `/profile`

- **Ruta React:** `/profile?intent=publish` (el query param `intent=publish` reproduce el "vine desde publicar y me falta un requisito" — hoy dispara scroll+auto-edit al primer campo faltante).
- **Guard:** USER (self — no hay concepto de ver el perfil de otro; el id sale siempre del claim del token).
- **Componentes:** `Navbar`, `H1`, `FormSection` (×4: personal / pickup-spots / cbu / danger-zone), `TextInput` (inline edit pattern — ver nota abajo, no es el modo estándar de `TextInput`), `Button`, `ConfirmModal` (×2: eliminar pickup spot, desactivar cuenta), `TimeWheel` (×2 por spot, modo `time-input`), `Select`/`TextInput` no aplican para el resto. Modales de foto (`ProfilePhotoModal`, **NUEVO** — upload con preview + barra de progreso) y cambio de contraseña (`ProfilePasswordModal`, **NUEVO** — 3 `TextInput`) son ad-hoc, no están en el catálogo. Modal de edición de pickup spot por-spot (**NUEVO** `PickupSpotEditModal`, uno instanciado por spot con sus propios `TimeWheel`).
- **Datos / Endpoints:**
  - `GET /users/{id}` — trae `name`, `surname`, `email`, `cbu`, `profilePictureImageId` (link a `/images/{id}`). **Asumido, no en la tabla explícitamente:** el DTO también expone `missingPublishPrerequisites` (para el banner "te falta X para publicar") y `hasActiveRents` (para la danger zone) como campos calculados — son hechos de negocio ya resueltos server-side (`userService.getMissingPublishPrerequisites`, `rentService.hasActiveRents`), consistentes con R42 (DTOs pueden traer agregados calculados, no solo columnas crudas). Ver `open_questions` si se prefiere separarlos en llamadas propias.
  - `GET /users/{id}/pickup-spots` — lista paginada o ≤10 (`00 §9`, `R18`). Cada `PickupSpotDto` trae `description`, `availabilityFrom`, `availabilityTo`, `_links.self`.
  - Nombre: `PATCH /users/{id}` `{name}` → `200`.
  - Apellido: `PATCH /users/{id}` `{surname}` → `200`.
  - CBU: `PATCH /users/{id}` `{cbu}` (string vacío = limpiar CBU; rechazado con `409` si `bankTransferObligation` es true — **asumido que `GET /users/{id}` también expone `bankTransferObligation`** para que el front replique el guard de `@CbuRemovable` client-side, igual que hoy lo hace `ProfileController` al construir `UpdateCbuForm`).
  - Password: `PATCH /users/{id}` `{currentPassword, newPassword}` (o el shape que el backend elija — `@CurrentPasswordMatches` necesita `currentPassword` para revalidar contra el hash existente).
  - Foto: `POST /images` (multipart binario) → `201` + `Location` + header con el id → luego `PATCH /users/{id}` `{profilePictureImageId}`.
  - Agregar pickup spot: `POST /users/{id}/pickup-spots` `{description, availabilityFrom, availabilityTo}` → `201`.
  - Editar pickup spot: `PATCH /users/{id}/pickup-spots/{spotId}` `{description, availabilityFrom, availabilityTo}` → `200`.
  - Borrar pickup spot: `DELETE /users/{id}/pickup-spots/{spotId}` → `204`, **o `409`** (`PickupSpotInUseException` — "es el único punto de retiro de una publicación") → mostrar el error inline (hoy es un flash `pickupSpotInUse`).
  - Desactivar cuenta: `PATCH /users/{id}` `{enabled:false, reason?}` — contrato confirmado en `01 §5 Ola 0` (`reason` opcional, ≤500 chars, hoy `SelfDeactivateForm`) → `409` si ya está desactivada o tiene rents activos (bloqueado también client-side ocultando el CTA si `hasActiveRents`, igual que hoy). Éxito → limpiar tokens (equivalente a `/logout` — no hay sesión que Spring Security cierre; el front simplemente descarta los tokens) y redirigir a `/login`.
- **Estado-en-URL:** solo `intent` (no hay filtros/paginación de listas — la lista de pickup spots es ≤10 o paginada según la decisión del backend, sin controles de página visibles hoy).
- **Formularios:**
  - `updateNameForm`/`updateSurnameForm`: `@NotBlank @Size(max=80)` → 400 en `name`/`surname`.
  - `updateCbuForm`: `@Size(max=22)` + `@Pattern(^$|^\d{22}$)` (mensaje `cbu.invalid`) + class-level `@CbuRemovable` (bloquea limpiar si `bankTransferObligation`) → 400/409 en `cbu`.
  - `changePasswordForm`: `currentPassword` (`@NotBlank`, valida contra la actual — server-side, no client), `newPassword`/`confirmPassword` (`@NotBlank @Size(min=8,max=100)`, class-level `@NewPasswordMatch` → error en `confirmPassword`).
  - `updatePictureForm`: `@ValidProfilePicture` (tamaño/tipo — mismo guard client-side de 10 MB que hoy, antes de llamar a `POST /images`).
  - `pickupSpotForm`/edición: `description` (`@NotBlank @Size(max=200)`), `availabilityFrom`/`availabilityTo` (`@NotNull`, formato `HH:mm`), class-level `@ValidPickupSpotTimeRange` (`from < to`) → error en el campo que corresponda (el time-wheel ya impide seleccionar `to <= from` en la UI, pero el server sigue siendo la autoridad).
  - `selfDeactivateForm`: `reason` opcional (`@Size(max=500)`).
- **i18n:** `profile.*` completo (title/subtitle/photo.*/cbu.*/password.*/personal.*/pickupSpots.*/dangerZone.*/deactivate.*/flash.*/action.*/publishGate.*/modal.*), `confirm.close`, `validation.profile.picture.size`, `NotBlank`, `product.pickupSpots.schedule`, `cbu.invalid`.
- **Paridad no obvia:**
  - **Edición inline por campo** (no un form grande): cada campo (nombre/apellido/CBU) es de solo-lectura hasta tocar el lápiz; "cancelar" restaura el valor original sin llamar al server; solo "confirmar" dispara el `PATCH`. Esto es client-state puro (no hay equivalente de servidor) — en React: un estado `isEditing` por campo + valor "original" guardado para el cancel.
  - El banner `publishIntent` hace **scroll automático + abre el editor inline** del primer campo faltante (`data-publish-prereq`) al cargar con `?intent=publish` — reproducir con un `useEffect` que corra tras el primer render con datos.
  - Foto: preview client-side con `FileReader` antes de subir, guard de tamaño (10 MB) que **limpia la selección** si excede, barra de progreso simulada (no es progreso real de upload, es una animación de intervalo hasta 90% — mismo comportamiento cosmético, no XHR progress event).
  - Pickup spots: alta es una **tarjeta inline** (no modal) que se revela/oculta con un botón "+"; edición y borrado sí son modales (uno de edición por spot, uno de confirmación de borrado compartido con JS que selecciona qué spot borrar).
  - El modal de confirmar-borrado de pickup spot se restilea a "destructivo" (ícono, color de botón) al montar — reproducir como una prop `variant="danger"` de `ConfirmModal`, no manipulación de DOM post-render.
  - Guard client-side en el modal de edición de pickup spot: descripción vacía bloquea el submit con error inline **antes** de llamar al server (igual que el server, doble defensa).
  - CBU: solo dígitos permitidos al tipear (`oninput` que descarta no-numéricos) — reproducir con un handler `onChange` que filtra.
  - Danger zone: si `hasActiveRents`, el CTA de desactivar ni se muestra (solo una nota) — no es solo deshabilitarlo, se **oculta**.
- **Tests (Vitest):**
  - Guard `@CbuRemovable` client-side: intentar limpiar el CBU con `bankTransferObligation=true` bloquea el submit o el server devuelve 409 y se muestra inline.
  - El toggle "editar → cancelar" de un campo inline restaura el valor original sin llamar a la API.
  - Subida de foto: archivo > 10 MB deshabilita el submit y muestra el error, sin llamar a `POST /images`.
  - Borrar un pickup spot en uso (`409 PickupSpotInUseException`) muestra el mensaje de error sin sacar el spot de la lista.
  - `?intent=publish` + un prerequisito faltante dispara el auto-scroll + auto-edit del campo correspondiente (mock del DTO con `missingPublishPrerequisites`).

---

### 7. `profile/pickup-spot-setup.jsp` → `/onboarding/pickup-spot`

- **Ruta React:** `/onboarding/pickup-spot` (muro de onboarding — sin query params).
- **Guard:** USER. **Client-side redirect guard adicional:** si el usuario no cumple `PickupSpotOnboardingPolicy.requiresOnboarding` (server-side hoy; en la SPA, inferido de que `GET /users/{id}` no marca `missingPublishPrerequisites` conteniendo `PICKUP_SPOTS` **y** el usuario no tiene publicaciones sin pickup spot), redirigir a `/`. **Asumido:** no hay un endpoint dedicado "requiresOnboarding" en la tabla — el front decide con los datos ya disponibles de `GET /users/{id}` (ver `open_questions` si se prefiere un campo explícito `requiresPickupSpotOnboarding: boolean` en el DTO en vez de inferirlo).
- **Componentes:** `AuthNavbar`, `H1`/`H2` (aside + form panel), `TimeWheel` (×2, modo `time-input`), y el layout de 2 columnas (aside oscuro + form panel) es **NUEVO** componente `OnboardingShell` (no hay tag equivalente — es único de esta pantalla).
- **Datos / Endpoints:**
  - `POST /users/{id}/pickup-spots` `{description, availabilityFrom, availabilityTo}` → `201`. **Nota de paridad de dominio:** el backend actual (`createFirstPickupSpotWithBackfill`) además "backfillea" el spot recién creado sobre todas las publicaciones sin pickup spot del usuario — esto es lógica de servicio, no cambia el contrato REST (mismo endpoint, efecto colateral server-side).
  - Chips de "campos faltantes" (`missingFields`): vienen de `User.missingProfileFields()` — **asumido** que `GET /users/{id}` expone esto como parte del DTO (lista de enums con `messageCode`).
  - Logout: descartar tokens localmente + redirect a `/login` (no hay `POST /logout` real en REST stateless — el "logout" es un no-op de servidor, el cliente simplemente tira los tokens).
- **Estado-en-URL:** ninguno.
- **Formularios:** mismas reglas que `PickupSpotForm` de la pantalla 6 (`description` `@NotBlank @Size(max=200)`, `availabilityFrom`/`availabilityTo` `@NotNull` + `@ValidPickupSpotTimeRange`).
- **i18n:** `onboarding.pickupSpot.*` (title/intro/step/benefit1-3/missing/formTitle/formSubtitle/submit/descHelp/descPlaceholder/timeLabel/timeHelp), `profile.pickupSpots.description.label/from.label/to.label`, `navbar.logout`.
- **Paridad no obvia:** esta pantalla es una **pared bloqueante** (no tiene navbar completa, no tiene forma de navegar a otro lado salvo logout) — el `ProtectedRoute` debe forzar esta ruta cuando el guard aplica, igual que el `PickupSpotOnboardingInterceptor` hoy intercepta cualquier navegación server-side.
- **Tests (Vitest):**
  - El guard de onboarding redirige a `/onboarding/pickup-spot` cuando el DTO indica el prerequisito faltante, y deja pasar cuando no.
  - Submit exitoso redirige a `/` (no vuelve a mostrar el muro).
  - `@ValidPickupSpotTimeRange` client-side: `to <= from` bloquea el submit con error visible.

---

### 8. `location/requestLocation.jsp` → `/locations/request`

- **Ruta React:** `/locations/request`.
- **Guard:** USER.
- **Componentes:** `Navbar`, `H1`, `P`, `FormSection`, `TextInput` (×2: cityName, countryRegion), `Button` (×2: cancelar con `href` a `/products` — hoy es `/catalog`, ruta React `/products` por la tabla de olas espejo — y submit).
- **Datos / Endpoints:** `POST /locations` `{status:"PENDING", city, region}` (`00 §9`/`01 §5 Ola 3` — nombres de campo exactos `city`/`region` a confirmar contra el DTO real; el form hoy usa `cityName`/`countryRegion`, mapear en el submit). → `201`.
- **Estado-en-URL:** ninguno.
- **Formularios:** `cityName`/`countryRegion` (`@NotBlank @Size(max=100)`) → 400 en los campos correspondientes.
- **i18n:** `location.request.title/subtitle/label.name/label.region/city.placeholder/region.placeholder/btn.submit/btn.cancel/flash.success`.
- **Paridad no obvia:** tras el submit exitoso, la vista actual hace un **redirect a sí misma** (`redirect:/locations/request`) con un flash de éxito — en la SPA, tras el `201` mostrar el flash inline y **limpiar el form** (no navegar), o navegar a la misma ruta sin parámetros para replicar el "empezar de nuevo" — decisión de UX libre, no hay comportamiento adicional que preservar (el form no vuelve a mostrar los datos enviados).
- **Tests (Vitest):**
  - Submit exitoso limpia el form y muestra el flash de éxito.
  - Mapeo de 400 `ErrorDto[]` a `cityName`/`countryRegion`.

---

### 9. Páginas de error `error/{400,403,404,409,413,500}.jsp` → rutas cliente propias

- **Ruta React:** no son rutas navegables por URL propia — son **componentes de estado** que el router/manejador global de errores renderiza:
  - `400`/`404`/`500` → error boundary genérico de React Router (o un componente `ErrorPage` invocado por el `errorElement` de cada ruta, o por el interceptor de Axios ante esos status en una llamada de datos).
  - `403` → mismo `ErrorPage`, variante específica; se activa cuando la API responde `403` a una acción del usuario (ownership/rol) **o** cuando `ProtectedRoute` bloquea client-side por rol antes de llamar a la API.
  - `409` → variante con 2 sub-casos: genérico y "pickup spot" (`pickupSpotConflict`) — hoy diferenciado por un flag del modelo; en la SPA, el front decide la variante inspeccionando el `errorCode`/mensaje del body 409 (**asumido**, no hay un campo `errorCode` estandarizado para 409 en `01 §4.3` más allá del status — ver `open_questions`).
  - `413` → se activa cuando cualquier `POST /images` (o cualquier multipart) responde `413 Payload Too Large` (`MaxUploadSizeExceededException`/`MultipartException`).
- **Guard:** ninguno — son estados de fallback, no rutas protegidas.
- **Componentes:** `H1` (código numérico grande), `H2` (heading), `P` (descripción), `Button` (CTA "volver al inicio"). Candidato a un único componente `ErrorPage` parametrizado por `{code, icon, headingKey, descKey, ctaKey}` — las 6 variantes son estructuralmente idénticas (icono + h1 + h2 + p + botón), solo cambian el ícono Bootstrap y las 4 claves i18n.
- **Datos / Endpoints:** ninguno propio — se disparan por el status de otra llamada.
- **Estado-en-URL:** ninguno.
- **Formularios:** ninguno.
- **i18n:** `error.400.*`, `error.403.title/desc`, `error.404.*`, `error.409.*` + `error.409.pickupSpot.*`, `error.413.title/desc`, `error.500.*`, `error.back`.
- **Paridad no obvia:** en MVC estas vistas se sirven vía `@ExceptionHandler` (404/403/413/500) o `web.xml` `<error-page>`; en la SPA **no existe un catch-all de servidor** para rutas cliente inexistentes (eso ya lo resuelve el catch-all a `index.html` de `00 §8`/`02 Fase E` — un 404 de **ruta del SPA** nunca debe llegar a este componente, solo un 404 de **datos** (`GET /api/products/999999` genuino) debe mostrarlo). No confundir "ruta no encontrada" (maneja React Router con su propio "not found" de rutas, opcionalmente el mismo componente) con "recurso no encontrado" (maneja este `ErrorPage` al fallar un `GET` de datos).
- **Tests (Vitest):**
  - Un `GET` de datos que responde 404/403/409/413/500 renderiza el `ErrorPage` con el código y las claves i18n correctas.
  - El 409 con el flag de "pickup spot" (según lo que decida el backend) renderiza la variante específica; cualquier otro 409 renderiza la genérica.

---

## Open questions (para el overseer / equipo backend)

1. **Reset y verify: el link de mail no lleva `email`, solo `token`.** El patrón `00 §7` redime con `Basic base64(email:token)`, pero `PasswordResetServiceImpl.buildResetUrl` y `EmailVerificationServiceImpl.buildVerifyUrl` arman hoy `.../reset-password?token=...` y `.../verify-email?token=...` sin email (el token es un `UUID` opaco, no codifica el email). **Asumido en este fragmento:** el backend agrega `&email=` a ambos links en la Ola 0. Si se prefiere no exponer el email en el link, la alternativa es un endpoint de lookup-por-token que no está en la tabla de `01 §5` — confirmar antes de implementar.
2. **Shape del error 401 de `POST /auth`** que distingue no-verificado / desactivado / baneado / credenciales inválidas (hoy 4 casos de `?error=` server-side, clasificados por `DisabledReasonResolver` según `01 §3.4`). Ni `00` ni `01` especifican el body JSON exacto. Asumido `{"errorCode": "UNVERIFIED"|"DEACTIVATED"|"BANNED"|"INVALID_CREDENTIALS"}` — confirmar el nombre real del campo y los valores del enum con el equipo backend antes de implementar el mapeo en el front.
3. **`IdentityConflictException` (registro con invite admin de nombre distinto) no está en la tabla de `ExceptionMapper`s de `01 §4.3`.** Hoy es un `@ControllerAdvice` scoped al controller MVC (`LoginControllerAdvice`), no uno de los 26 mapeados. Asumido: nuevo `409` con body enriquecido `{errorCode:"IDENTITY_CONFLICT", existingName, existingSurname, newName, newSurname}` (no encaja en el `ErrorDto{field,errorMessage}` genérico de validación). Confirmar si se agrega un `ExceptionMapper` dedicado o si se resuelve de otra forma.
4. **Disparo de reenvío de email de verificación** (`POST /verify-email/resend` hoy) no está desambiguado del disparo de reset en la tabla de Ola 0 (que solo describe el MIME especial de "reset"). Asumido: un segundo MIME/variante sobre el mismo `POST /users`, o confirmar si necesita su propio recurso.
5. **Self-reactivación de cuenta (`/account/reactivate`) — (resuelto — el mecanismo es la fila agrupada de `01 Ola 0`).** Ver sección 5: disparo `POST /users` (MIME `token-request` + `{email}`) → el backend, al ver la cuenta `self-deactivated`, manda el mail de reactivación; redención `POST /auth` con `Authorization: Basic base64(email:token)` → el backend re-habilita la cuenta al redimir el token y devuelve `access`+`refresh` (mismo mecanismo que verify, `01 §5 Ola 0`).
6. **Campos exactos del `UserDto`** asumidos en este fragmento pero no confirmados contra un DTO real: `missingPublishPrerequisites`, `hasActiveRents`, `bankTransferObligation`, `missingProfileFields` (chips de onboarding). Todos son hechos ya calculados server-side hoy (no lógica nueva), pero su presencia en el DTO de `GET /users/{id}` (vs. endpoints separados) no está decidida en `00`/`01`.
7. **Nombres de campo del body de `POST /locations`** (`city`/`region` asumidos por analogía con `00 §9`) vs. los nombres del form actual (`cityName`/`countryRegion`) — no hay un DTO de referencia en `01`/`00` para confirmar el nombre exacto.
8. **`error/409.jsp`'s `pickupSpotConflict` flag** — cómo lo distingue el front de un 409 genérico (¿`errorCode` en el body? ¿mensaje?) no está definido en `01 §4.3` (que solo lista la excepción `MissingPickupSpotException` como subclase de `ConflictException`, sin campo discriminador en el `ErrorDto`).

---

## Vertical 3 — Superficie del provider + favoritos + historial (Ola 1)

Fuente: `MyListingsController`, `PublishProductController`, `EditProductController`, `ReplicateProductController`, `ProductStatisticsController`, `PausesController`, `FavoritesController`, `HistoryController` + sus JSP + `product-details-fields.tag` + `product-card.tag` + `ProductFormOptionsHelper`. Contrato REST: `01-backend-rest-api.md §5 Ola 1` + `00-decisiones-y-convenciones.md §9`.

---

### 1. `my-listings/products.jsp` → `/my-listings`

- **Ruta React:** `/my-listings?page=` (sin filtros propios — la página lista todas las publicaciones del provider logueado).
- **Guard:** USER. Backend: ningún `@PreAuthorize` explícito en `MyListingsController` — la lista se scopea implícitamente al `loggedUser.getId()`, así que el equivalente REST (`GET /products?owner={id}`) debe forzar `owner=self` en vez de aceptar un `owner` arbitrario del cliente (si el backend no lo hace, es un gap de seguridad a confirmar en la Ola 1 del backend — ver `open_questions`).
- **Componentes:** `PageHeader` (title+subtitle+countText, con el link secundario a la bandeja de moderación inyectado como `children`/acción — **NUEVO** ad-hoc: `MyListingsInboxLink`, un `<a>` con ícono+badge de contador, no está en el catálogo de componentes), `EmptyState`, `ProductCard` (modo owner: `editUrl` presente, `stale` prop), `Pagination`, `ConfirmModal` ×3 (delete/pause/activate), `Button`.
- **Datos / Endpoints** (`01 §5 Ola 1`):
  - Listado: `GET /products?owner={loggedUserId}&page=` (Link header → `Pagination`; `X-Total-Count` → `countText`).
  - Badge "reportes esperando respuesta": `GET /reports?awaitingProviderResponse=true&page=1` — el número lo da el header `X-Total-Count` de esa misma respuesta (no hay un endpoint de "solo el conteo"; pedir `pageSize=1` para no traer contenido de más). **Asumido** — no está en `00`/`01`, marcar en `open_questions`.
  - Badge "stale" (30+ días sin reservas) por producto: **no tiene endpoint definido en `00`/`01`.** Hoy es lógica de servicio (`RentService.findStaleProductIds`) aplicada sobre la página ya traída — la SPA no puede recalcularlo en el cliente (violaría "lógica de negocio en el cliente"). **Asumido:** el DTO de `GET /products?owner=` debe traer un campo `stale: boolean` por producto, calculado server-side igual que hoy. Marcar en `open_questions` para que el backend lo agregue al DTO en la Ola 1.
  - Pausar / activar: `PATCH /products/{id}` `{status: "ACTIVE"|"PAUSED"}`. Eliminar: `DELETE /products/{id}` (soft delete) → `204` (`01 §5 Ola 1`: status es atributo vía `PATCH`, eliminar es su propio verbo `DELETE`).
- **Estado-en-URL:** `page` únicamente. Sin filtros ni búsqueda en esta pantalla.
- **Formularios:** ninguno propio (las mutaciones de estado son toggles/botones, no forms con validación).
- **i18n:** `myListings.*` (title, subtitle, empty.*, delete.*, pause.*, activate.*, flash.editSaved, flash.statusActivated/Paused/Deleted, reports.entryPoint.*, stale.banner.*, stale.badge*), `catalog.count` (pluralización `choice`), `productCard.*` (vía `ProductCard`).
- **Paridad no obvia:**
  - Banner "reportes esperando respuesta" y banner "stale" son **condicionales** (`reportsAwaitingCount > 0`, `staleCount > 0`) — no textos siempre visibles.
  - El toggle de switch Activo/Pausado en cada card **no** dispara la mutación al tocarlo: abre un `ConfirmModal` (pausar o activar) y solo confirma-y-envía si el usuario acepta; si cancela, el switch **vuelve a su posición anterior** (el JSP legacy hace esto escuchando `hidden.bs.modal`). Replicar: el `onChange` del switch no debe mutar el estado hasta la confirmación.
  - Eliminar es **irreversible** y usa el mismo patrón de modal (icono danger).
  - Estados `UNDER_REVIEW` y `PAUSED_NO_PICKUP_SPOT` **no tienen toggle**: muestran una etiqueta bloqueada con explicación (no son estados que el provider pueda setear manualmente — ver `@ProviderSettableStatus` en el backend). `DELETED` no tiene switch (spacer para mantener alineado el dropdown de 3 puntos).
  - Flashes tras redirect (`editSuccess`, `statusActivated`, `statusPaused`, `statusDeleted`) hoy vienen de `RedirectAttributes` (PRG); en SPA se resuelven como **toasts** disparados por el `onSuccess` de cada mutación (200 → `PATCH` devuelve la entidad, no hace falta redirect).
  - Toda mutación de estado es **owner-only**: el 403 del backend debe mapearse a error visible, no a un simple fallo silencioso.
- **Tests (Vitest):**
  - El modal de pausar/activar revierte el estado visual del switch si el usuario cancela (mock de MSW no debe recibir ningún request en ese caso).
  - Confirmar pausa/activación/borrado dispara `PATCH /products/{id}` con el `status` correcto y ninguna otra mutación.
  - El banner de "stale" y el de "reportes esperando" solo se renderizan cuando sus contadores son `> 0`.
  - Cambiar de página conserva la ausencia de filtros (no hay estado que perder, pero validar que `page` viaja en la URL y sobrevive a un refresh).

---

### 2. `publish/publishProduct.jsp` → `/publish`

- **Ruta React:** `/publish` (sin params).
- **Guard:** USER. Sin `@PreAuthorize` de ownership (cualquier usuario logueado puede publicar) — pero el backend gatea la creación real: si `userService.getMissingPublishPrerequisites(loggedUser)` no está vacío (hoy: falta de pickup spots), el submit real nunca llega a crear el producto.
- **Componentes:** `H1`, `P`, `ProductImagesSection` (o su descomposición: `ImageUpload` + grid de previews), y — siguiendo la nota del catálogo (`product-details-fields.tag` es candidato a partirse — **NUEVO**, 5 sub-componentes: `ProductBasicFields` (title/description/location/category/brand/size/gender/condition), `ProductPricingFields` (price/currency), `SpecialPricesEditor` (lista dinámica de `DateRangePicker` + input monto), `PaymentMethodsFields` (2 checkboxes cash/transfer + hint CBU), `PickupSpotsFields` (catálogo de spots seleccionables + alta inline con 2× `TimeWheel`)), `Button` (cancelar/submit), modal de "perfil incompleto" (**NUEVO** ad-hoc `PublishGateModal` — bloqueante, `data-bs-backdrop=static`, sin cerrar).
- **Datos / Endpoints:**
  - Prefill de opciones: `GET /locations` (activas, para el `Select` de ubicación), enums `Category`/`Condition`/`Gender`/`Size`/`Currency` — **sin endpoint**, son vocabularios estáticos del código; la SPA los declara localmente y los traduce con `enum.category.<slug>`, etc. (mismas claves i18n que el backend).
  - Catálogo de pickup spots del usuario: `GET /users/{id}/pickup-spots` (propio id, del claim del token).
  - Prerequisitos de publicación: **no está en `01`/`00`.** Asumido: `GET /users/{id}` (el propio) trae un campo server-computado `missingPublishPrerequisites: string[]` (hoy solo `PICKUP_SPOTS`) — o un endpoint dedicado. Marcar en `open_questions`.
  - Crear: `POST /products` (multipart: campos + hasta 7 imágenes) → `201 Created` + `Location` → la SPA redirige a `/products/{id}` (parseado del header `Location`, no de un body).
- **Estado-en-URL:** ninguno (formulario de una sola pantalla, sin filtros).
- **Formularios:** (validación client mirror de `PublishProductForm` + grupo `PublishGroup`)
  - `title`: requerido, máx 120 → input con `maxlength` + contador (`TextInput` con `charCount`).
  - `description`: requerido, máx `1000` (`PublishProductForm.DESCRIPTION_MAX_LENGTH`) → textarea con contador.
  - `price`: requerido, `>= 0.01`, hasta 10 dígitos enteros + 2 decimales (`9999999999.99`).
  - `currency`, `locationId`, `category`, `gender`, `condition`: requeridos (`Select`).
  - `brand`: opcional, máx 80.
  - `size`: requerido **solo si** `category.usesSize()` (mapa `categoryGroupMap`/`sizeGroupMap`/`sizelessGroups` — igual que hoy expuesto vía `ProductFormOptionsHelper.buildPublishFormConfigJson`, la SPA debe reproducir esa tabla localmente o pedirla server-side; **asumido**: se sirve como constante embebida en el bundle React, ya que son enums fijos del dominio — no hay endpoint para esto).
  - `acceptsCash` / `acceptsBankTransfer`: al menos uno marcado; si `acceptsBankTransfer` y el usuario no tiene CBU → error (mirror de `@ValidProductPaymentMethods`; el "tiene CBU" viaja embebido en el `GET /users/{id}` del usuario logueado, nunca se recalcula en el cliente).
  - `selectedSpotIds` / `newSpots[]`: al menos un pickup spot ofrecido (catálogo seleccionado **o** ≥1 fila nueva completa); filas nuevas incompletas se ignoran server-side, filas con algún campo pero no todos son error (`description` ≤200, `availabilityFrom < availabilityTo`); máx 20 filas nuevas por submit; sin duplicados de `description` (trim, case-insensitive) entre filas nuevas.
  - `specialPrices[]`: cada una `priceFrom < priceTo` requerido + `amount` con las mismas reglas de `price`; sin solapamiento entre sí ni con el precio default (mirror de `@NoOverlappingSpecialPrices`/`@NoSpecialMatchingDefault` — el backend es la fuente de verdad, el cliente solo da feedback inmediato).
  - `productImages`: mirror de límites (`maxMb=10`, `maxFiles=7`) — vienen de `GET` config o constantes locales; tipo PNG/JPEG.
  - Mapeo 400 → campo: `ErrorDto.field` llega en `dot.path` (`specialPrices[0].priceTo`, `newSpots[2].description`) — el cliente debe parsear el índice para pintar el error en la fila correcta del array dinámico.
- **i18n:** `publish.*` (title/subtitle/btn.cancel/submit/gate.*), `form.section.images*`, `form.section.details`, `form.section.pricing`, `form.label.*`, `form.placeholder.*`, `form.defaultPrice.note`, `form.addSpecialPrice`/`removeSpecialPrice`/`specialPrice.none`/`specialPrice.note`, `product.pickupSpots.*`, `product.payment.*`, `validation.specialPrice.*`, `validation.publishProductForm.price.digits`, `publishForm.upload.*`, `publishForm.image.*`, `publishForm.number.invalid`, `enum.category/size/gender/condition/currency.*`.
- **Paridad no obvia:**
  - **Modal de gate bloqueante**: si `missingPublishPrerequisites` no está vacío, se muestra un modal `static backdrop` (no cerrable) con un CTA a `/profile?intent=publish` — el form de fondo queda visualmente presente pero inutilizable (clase `publish-page--gated`). Esto ocurre en el GET inicial, no en el submit.
  - **Doble chequeo del mismo gate en el submit**: aunque el modal ya bloquea, el POST real vuelve a chequear `missingPublishPrerequisites` server-side y redirige a `/profile?intent=publish` si cambió el estado entre el GET y el POST (carrera). La SPA debe manejar ese caso (ej. un 409/redirect explícito del backend — **confirmar el código exacto en `open_questions`**, hoy es un simple `redirect:` MVC sin status de error).
  - **Size select se oculta/limpia dinámicamente** cuando la categoría elegida no usa talle (`sizelessGroups`) — replicar con un `useEffect` sobre el `category` seleccionado, limpiando `size` a `null` cuando corresponda (mismo dato que ya usa `plan_auto-deselect-sizes-on-category-deselect.md`).
  - **Precio y precios especiales usan el mismo `js-price-amount` mirror**: el input numérico HTML5 (`type=number`) no valida decimales/formatos de todos los locales — el proyecto ya vive con esta limitación, replicar igual (no inventar validación adicional del lado del navegador más estricta que el server).
  - **Special prices es una lista dinámica** (agregar/quitar filas con un botón, cada fila con su propio `DateRangePicker` + monto) — en React, estado de array controlado, no clonado de `<template>`.
  - **Pickup spots inline** usa 2× `TimeWheel` (`from`/`to`) por fila nueva, más el catálogo de spots existentes como checkboxes con horario ya fijo (solo lectura del horario del catálogo).
  - Botón "Cancelar" hace `history.back()` si hay referrer del mismo host, si no redirige a home — en SPA esto es simplemente `navigate(-1)` con fallback a `/`.
  - Tras un submit exitoso NO se debe permitir volver atrás y re-enviar el form (patrón PRG) — en SPA esto se resuelve solo (navegación a `/products/{id}` reemplaza la ruta).
- **Tests (Vitest):**
  - El `Select` de talle se deshabilita/limpia cuando se elige una categoría sin talle, y se vuelve a habilitar si se elige una con talle.
  - El mapeo de un 400 con `field: "specialPrices[1].priceTo"` pinta el error en la segunda fila de precios especiales, no en un campo genérico.
  - Al menos un método de pago marcado es requerido antes de permitir submit (mirror client-side); si se marca transferencia sin CBU, se bloquea con el mensaje que linkea a `/profile`.
  - El modal de gate se muestra si `missingPublishPrerequisites` no está vacío y no se puede cerrar sin navegar a `/profile`.

---

### 3. `edit/editProduct.jsp` → `/products/:id/edit`

- **Ruta React:** `/products/:id/edit`.
- **Guard:** owner-self. Backend: `@PreAuthorize("@productAccessHandler.isOwner(authentication, #id)")` en GET y POST — la SPA replica con `ProtectedRoute` + gate cliente, pero la autoridad real es el 403 del backend.
- **Componentes:** los mismos de `/publish` (`ProductBasicFields`, `ProductPricingFields`, `SpecialPricesEditor`, `PaymentMethodsFields`, `PickupSpotsFields`) + `FormSection` (galería de fotos existentes) + **NUEVO** `ExistingImageGallery` (grid reordenable por drag, sin badge de portada — ver Paridad no obvia) + **NUEVO** `PriceConflictModal` (aviso cuando el precio default nuevo entra en conflicto con precios especiales existentes) + `Button`.
- **Datos / Endpoints:**
  - Prefill: `GET /products/{id}` (título/desc/ubicación/condición/talle/marca/género/categoría/precio default/moneda/payment preference/imágenes/pickup spots actuales — todo lo que hoy arma `buildFormFromProduct`), `GET /products/{id}/images` (ids + orden, para el grid reordenable), precios especiales activos — **asumido**: parte del mismo `GET /products/{id}` o un sub-recurso no listado en `01`; marcar en `open_questions` si el backend no expone precios especiales en el DTO de detalle.
  - Catálogo pickup spots del owner: `GET /users/{id}/pickup-spots`.
  - Guardar: `PATCH /products/{id}` con todos los campos editables + `existingImageOrder` (array de ids en el orden final) — **la posición de las imágenes existentes no tiene endpoint propio explícito en `01`/`00`**; asumido que viaja como campo del mismo `PATCH`. Marcar en `open_questions`.
  - Agregar imágenes nuevas: `POST /images` (binario, una request por archivo) → id → `POST /products/{id}/images {imageId}` (adjunta la conexión). Nunca base64.
  - Quitar una imagen existente: `DELETE /products/{id}/images/{imgId}` (borra la conexión, no el binario).
- **Estado-en-URL:** ninguno.
- **Formularios:** mismas reglas que `/publish`, más:
  - `productImages` usa `@AtLeastOneImage(groups=EditGroup)`: la suma de imágenes existentes que quedan + nuevas subidas debe ser ≥1 (no se puede dejar el producto sin fotos).
  - `currency` **no editable** (se muestra como texto plano + `hidden` input) — la moneda del producto no cambia tras publicado.
  - `@NoOverlappingSpecialPrices`/`@NoSpecialMatchingDefault` corren también en el grupo `EditGroup`.
- **i18n:** `edit.*` (title/subtitle/section.addPhotos/addPhotos.desc/images.max/btn.discard/btn.save/section.currentPhotos/currentPhotos.desc/specialConflict.modal.*), `confirm.close`, más todas las claves compartidas de `/publish` (`form.*`, `product.pickupSpots.*`, `product.payment.*`, `validation.specialPrice.*`).
- **Paridad no obvia:**
  - **Galería de imágenes existentes es reordenable por drag-and-drop** — el orden final se envía como `existingImageOrder` (array de ids). **Sin badge de portada**: `edit-images.js` (el JS legacy real de esta galería) no implementa cover/portada; el flag `showCoverBadge` es de `upload-handler.js` (grid de subida de imágenes **nuevas**, distinto componente — usado con `true` en `publish-form.js` y `false` en `review-form.js`). No replicar el badge en `ExistingImageGallery`.
  - **`PriceConflictModal`**: si el usuario cambia el precio default (o implícitamente las fechas de un especial) de forma que quede en conflicto con precios especiales ya guardados, se muestra un modal de confirmación **antes** de permitir el submit, listando cada conflicto (rango + monto) con el precio default nuevo destacado arriba. Esto es **validación adelantada en el cliente para UX** (evitar un roundtrip 400), pero la verdad sigue siendo el 400 del servidor si el usuario fuerza el submit sin pasar por el modal.
  - **Botón "Descartar"** navega a `/my-listings` (no `history.back()` como en publish) — asimetría real entre las 2 pantallas, replicar tal cual.
  - Currency deshabilitada visualmente pero **igual viaja en el payload** (mismo valor, no se toca) — en React esto es simplemente no incluir un `<Select>` editable, mandar el valor original tal cual.
  - Flash post-guardado (`editSuccess`) hoy es un redirect a `/my-listings`; en SPA: `PATCH` exitoso → toast + `navigate('/my-listings')`.
- **Tests (Vitest):**
  - Reordenar el grid de imágenes existentes produce el array `existingImageOrder` correcto (lógica de drag, no el render visual).
  - El conflicto de precios especiales dispara el modal y **bloquea** el submit hasta que el usuario confirme explícitamente.
  - `currency` no aparece como campo editable pero se preserva en el payload del `PATCH`.
  - Subir 0 imágenes nuevas cuando ya existen imágenes (`existingImageOrder` no vacío) no dispara el error de `@AtLeastOneImage`; vaciar completamente el grid existente sin subir nuevas sí lo dispara.

---

### 4. `replicate/replicateProduct.jsp` → `/products/:id/replicate`

- **Ruta React:** `/products/:id/replicate` (el `:id` es el producto **fuente**, nunca cambia a lo largo del flujo).
- **Guard:** owner-self del producto fuente (`@productAccessHandler.isOwner`, mismo handler que edit).
- **Componentes:** idénticos a `/publish` (currency editable, a diferencia de edit) + galería de fotos de la fuente (solo lectura, mismas imágenes pre-seleccionadas como `existingImageOrder` inicial) + `PriceConflictModal` (comparte el mismo JS/CSS que edit).
- **Datos / Endpoints:**
  - Prefill: `GET /products/{id}` (producto fuente) + `GET /products/{id}/images` + `GET /users/{id}/pickup-spots`.
  - Crear el nuevo producto: **P8 abierto en `00 §12`** — la tabla de `01 §5 Ola 1` fija `POST /products` `{source: id}` (junto con el resto de los campos del form, multipart) como la forma reconciliada; la alternativa esbozada (`POST /products/{id}/replicate`) queda descartada salvo que el equipo la re-abra. Usar `POST /products` con un campo `source` (el id del producto fuente) más todos los campos editables del form + imágenes nuevas + `existingImageOrder` (referenciando ids de imagen de la fuente que se copian) → `201 Created` + `Location` → `navigate` al nuevo producto.
- **Estado-en-URL:** ninguno.
- **Formularios:** mismas reglas que `/edit` (usa `EditProductForm`/`EditGroup`: `@AtLeastOneImage`, `@NoOverlappingSpecialPrices`, `@NoSpecialMatchingDefault`), **pero** `currency` sí es editable acá (a diferencia de edit) — `product-details-fields` se invoca sin `currencyEditable=false`.
- **i18n:** `replicate.*` (title/subtitle/section.addPhotos/addPhotos.desc/images.max/btn.discard/btn.submit/section.sourcePhotos/sourcePhotos.desc), más `edit.specialConflict.modal.*` (reutilizadas tal cual, mismas claves) y las compartidas de `/publish`.
- **Paridad no obvia:**
  - **El link de "Descartar" apunta al producto FUENTE** (`/products/{id}` con el id original), no a ningún producto nuevo — fácil de romper en React si se reusa mal el `id` de la ruta tras la creación.
  - El formulario es un **clon editable**: todos los campos vienen pre-poblados desde la fuente pero son completamente editables antes de crear (a diferencia de edit, donde se está mutando el original).
  - Igual que en edit: reordenar/quitar imágenes de la fuente antes de crear el nuevo producto usa el mismo mecanismo (`existingImageOrder` + posible adición de imágenes nuevas).
- **Tests (Vitest):**
  - El botón "Descartar" navega al producto fuente (`/products/:sourceId`), nunca a una ruta relativa que dependa del producto recién creado.
  - El submit exitoso navega a `/products/{newId}` usando el id devuelto por el header `Location`, no el `:id` de la ruta actual.
  - `currency` es editable acá (a diferencia de `/edit`) — el `Select` de moneda está presente y habilitado.

---

### 5. `statistics/product.jsp` → `/products/:id/statistics`

- **Ruta React:** `/products/:id/statistics`.
- **Guard:** owner-self (`@productAccessHandler.isOwner`).
- **Componentes:** `PageHeader` (con `backHref` a `/products/:id`), `StatCard` ×9 (con `explanation` → tooltip, `numeric` → formateo), gráfico de dona SVG **NUEVO** ad-hoc `RentStatusDoughnut` (no está en el catálogo — es markup SVG inline, no un tag reusable), 2× gráfico de barras SVG **NUEVO** ad-hoc `MonthlyBarChart` (views/revenue, mismo componente parametrizado por variant), `MonthGrid`/`CalendarHeatmap` **NUEVO** ad-hoc (12 celdas mes con check si tuvo reservas).
- **Datos / Endpoints:** `GET /products/{id}/statistics` (`01 §5 Ola 1`, fila `GET /products/{id}/stats` → `GET /products/{id}/statistics`). **DTO no especificado en detalle en `00`/`01`** — asumido que espeja 1:1 el modelo `ProductStatistics` actual: `productId`, `productTitle`, `currency`, `approvedRents`, `totalRents`, `totalRevenue`, `totalViews`, `identifiedViewers`, `conversionRate` (nullable), `averageRentDurationDays` (nullable), `reviewCount`, `averageRating` (nullable), `repeatRenters`, `rentStatusSlices[]` (`{cssClass, label, count, percent, dashLength, dashGap, dashOffset}` — `label` es una **clave i18n**, no texto resuelto: el front debe traducirla con `t(slice.label)`), `viewsLast12Months[]`/`revenueLast12Months[]` (`{month: {year, monthValue}, value, barHeightPercent}`), `monthsWithRentsThisYear[]` (lista de `monthValue` 1-12). Marcar el shape exacto en `open_questions` para confirmar con el backend al implementar el DTO.
- **Estado-en-URL:** ninguno (pantalla puramente de lectura, sin filtros/paginación).
- **Formularios:** ninguno.
- **i18n:** `productStats.*` (title/subtitle.for/noData/empty.value/card.*.explain/card.*/chart.*/tooltip.month/heatmap.title/section.reviews/back.toProduct), `month.abbrev.<1-12>`, `currency.symbol.<slug>`.
- **Paridad no obvia:**
  - **Todas las cards son tooltips condicionales**: solo se agrega `tabindex`/`data-bs-toggle=tooltip` cuando `explanation` está presente — en React usar una librería de tooltip (o replicar con Bootstrap JS) solo quien lo necesite, no siempre.
  - **3 secciones tienen estado vacío propio** (`totalRents==0` para la dona, `totalViews==0` para el chart de vistas, `totalRevenue==0` para el chart de revenue) — cada uno con su propio ícono+mensaje, no un único empty-state genérico de la pantalla.
  - El **`label` de cada slice de la dona es una clave i18n resuelta en la vista**, no un string ya traducido por el backend — la SPA debe llamar `t(slice.label)` (o el DTO debe cambiar a mandar la clave cruda, que es lo asumido arriba).
  - Los valores `null` (`conversionRate`, `averageRentDurationDays`, `averageRating`) se muestran como un placeholder (`—` o similar vía `emptyVal`), no como `0` ni como texto vacío.
  - El heatmap de 12 meses usa `Month` (enum Java 1-12) cruzado contra `monthsWithRentsThisYear` — checkear membership, no comparar por índice de array.
- **Tests (Vitest):**
  - Formateo de tooltip de barra mensual: compone `"{mes abreviado} {año}"` + (para revenue) `"{símbolo de moneda} {monto con 2 decimales}"`.
  - Cada uno de los 3 gráficos (dona, vistas, revenue) renderiza su estado vacío cuando el contador correspondiente es 0, y el gráfico cuando es > 0.
  - Valores `null` de `conversionRate`/`averageRentDurationDays`/`averageRating` se muestran con el placeholder, no `NaN`/`0%`.

---

### 6. `pauses/manage.jsp` → `/products/:id/pauses`

- **Ruta React:** `/products/:id/pauses?from=availability` (el query param `from` es opcional y solo toma el valor literal `"availability"`, para saber a dónde volver).
- **Guard:** owner-self (`@productAccessHandler.isOwner`).
- **Componentes:** `PageHeader` (con `backHref`/`backText` condicional: si `from=availability` vuelve a `/products/:id/availability`, si no a `/products/:id`), tabla simple (**NUEVO** ad-hoc `PausesTable`, no hay un tag de tabla en el catálogo), `Button` (eliminar por fila, crear), `DateRangePicker` (`Calendar`, con `rentedBlocksSelection=true` para no poder pausar sobre una fecha ya reservada), `H2`, `P`.
- **Datos / Endpoints:**
  - Listado + calendario: `GET /products/{id}/pauses` (lista de pausas manuales, usada tanto para la tabla como para pintar `blockedRanges` del calendario) + `GET /products/{id}/availability` (rangos ya reservados, para `rentedRangesJson` — el calendario no permite pausar sobre una fecha con reserva activa).
  - Crear pausa: `POST /products/{id}/pauses` `{pauseFrom, pauseTo}` → 201 (o 200+entidad si se sigue R10 de PATCH-como-default; para creación es `201`+`Location` según R9).
  - Eliminar pausa: `DELETE /products/{id}/pauses/{blockId}`.
- **Estado-en-URL:** `from` (valor `"availability"` o ausente) — se preserva en el submit del form de creación y en el link de eliminar (para volver al origen correcto tras la acción).
- **Formularios:** `pauseFrom`/`pauseTo` — rango de fechas (`from < to`), no puede solaparse con una pausa existente (`@NonOverlappingPause`, `productId` es contexto server-side, no bindable) ni con una reserva activa (reflejado visualmente por `rentedBlocksSelection` en el calendario, pero la validación autoritativa es del servidor → 409 si se fuerza un rango inválido).
- **i18n:** `product.pauses.*` (title/create/delete/from/to/empty/form.range), `availability.title`.
- **Paridad no obvia:**
  - El **origen de navegación se preserva en 2 lugares distintos**: el `backHref` del header Y el query param oculto que viaja en el submit del form de creación y en cada botón "Eliminar" de la tabla — si se pierde en cualquiera de los 2, el usuario "se pierde" el flujo de volver a `/availability`.
  - El calendario mezcla 2 tipos de rango bloqueado con semántica distinta: `blockedRanges` (pausas manuales, estas SÍ se pueden borrar acá) vs `rentedRangesJson` (reservas activas, presentadas para que el owner no intente pausar encima, pero **no se gestionan desde esta pantalla**).
  - Tras crear/eliminar una pausa, el flujo es PRG (redirect a la misma pantalla) — en SPA: invalidar la query de pausas + disponibilidad tras la mutación.
- **Tests (Vitest):**
  - Con `from=availability` en la URL, el `backHref` apunta a `/products/:id/availability`; sin el param, apunta a `/products/:id`.
  - El query param `from` viaja intacto en la mutación de crear pausa y en la de eliminar (no se resetea).
  - El calendario de creación marca como no-seleccionables tanto los rangos de `blockedRanges` como los de `rentedRangesJson` (aunque solo los primeros sean "propios" de esta pantalla).

---

### 7. `favorites/favorites.jsp` → `/favorites`

- **Ruta React:** `/favorites?page=`.
- **Guard:** USER (implícito — no hay `@PreAuthorize` en el GET porque scopea al `loggedUser`; ver mismo gap de "forzar owner=self" que en my-listings).
- **Componentes:** `PageHeader`, `EmptyState` (CTA a `/catalog`), `ProductCard` (`isFavorite={true}`, sin `editUrl`), `Pagination`.
- **Datos / Endpoints:**
  - Listado: `GET /users/{id}/favorites?page=` (el propio id, del claim del token). **Regla HATEOAS crítica (`00 §9`, `R3`):** esta respuesta es una lista **paginada de links a `/products/{id}`**, NO objetos `Product` completos. La SPA debe resolver cada link con un `GET /products/{id}` adicional para poder renderizar el `ProductCard` (título, imagen, precio, rating, etc.) — usar `useQueries` en paralelo por página (máx `PAGE_SIZE` requests simultáneos, no en cascada). Esto es una divergencia deliberada de performance vs. el MVC actual (que trae `Product` completo en una sola query) — está aceptada por el contrato REST, no es un bug a "arreglar".
  - Cada entrada trae `_links:{self, product}` donde `self = /users/{id}/favorites/{productId}` (la URL de la conexión — no hay id propio del favorito; **resuelto en D-15**, patrón conexión).
  - Quitar de favoritos: `DELETE /users/{me}/favorites/{productId}` (la conexión — D-15).
- **Estado-en-URL:** `page` únicamente.
- **Formularios:** ninguno.
- **i18n:** `myFavorites.*` (title/subtitle/empty.title/empty.desc/empty.cta), `favorite.flash.added`/`favorite.flash.removed` (toasts tras add/remove — hoy vía flash attribute + redirect, en SPA vía `onSuccess`), `catalog.count`, `favorite.remove`/`favorite.indicator` (vía `ProductCard`).
- **Paridad no obvia:**
  - El N+1 de resolver cada link a producto (arriba) es la diferencia más grande vs. las demás pantallas del vertical — no intentar "optimizarlo" trayendo `Product` embebido, eso violaría R15 (relaciones fuertes solo como link).
  - El corazón siempre está en estado "favorito" (relleno) en esta pantalla — no hay toggle a "agregar", solo a "quitar". Al quitar, la card debe desaparecer de la lista (invalidar/actualizar la query de favoritos), no solo cambiar el ícono.
  - Toast de éxito al agregar/quitar es un flash **cross-page** en MVC (se agrega antes de un redirect desde `/products/{id}` u otra pantalla) — en SPA, si el corazón se togglea desde el detalle de producto (otra vertical), el toast de "agregado a favoritos" debe aparecer ahí mismo (sin redirect), y esta pantalla de `/favorites` solo necesita su propio toast de "quitado" cuando el remove ocurre acá.
- **Tests (Vitest):**
  - Cargar la página de favoritos dispara 1 request de lista + N requests de resolución de producto (uno por link), en paralelo, no en cascada secuencial.
  - Quitar un favorito llama `DELETE /users/{me}/favorites/{productId}` (D-15) y remueve la card de la lista sin esperar un refetch completo.
  - Estado vacío (`page.totalCount === 0`) renderiza el CTA a `/catalog`, no una lista vacía silenciosa.

---

### 8. `history/list.jsp` → `/history`

- **Ruta React:** `/history?page=` (nombre de ruta según la tabla de olas espejo del backend en `02 Fase F`, que mapea `my-history.jsp` → `/history`; la JSP fuente vive en `history/list.jsp` y el controller expone `GET /my-history`).
- **Guard:** USER.
- **Componentes:** `PageHeader`, `EmptyState` (CTA a `/catalog`), `ProductCard` (sin `editUrl`, sin `isFavorite`/`noFavorite` — el corazón se muestra según si el viewer es owner o no, comportamiento por defecto del componente), `Pagination`. Debajo de cada card, una línea de texto con ícono reloj + "última vez visto" (**NUEVO** ad-hoc, no es un componente separado del catálogo — un `<p>` simple con `formatDateTime`).
- **Datos / Endpoints:**
  - Listado: `GET /users/{id}/history?page=` (propio id). A diferencia de favoritos, **no** hay indicación explícita en `00`/`01` de que esta lista use el mismo patrón de "solo links" — pero por consistencia con R3/R15 (relaciones fuertes como link) es razonable asumir el mismo patrón: la SPA resuelve cada `ProductView` a su producto vía `GET /products/{id}` si el DTO de historial no embebe el producto completo. Marcar en `open_questions` para confirmar si el DTO de historial trae el producto embebido (dato "propio" del historial, no de otro agregado — podría justificarse distinto a favoritos) o solo el link.
  - Precio vigente por producto: hoy resuelto server-side (`productService.getCurrentEffectivePrices`) y no debe recalcularse en el cliente — **asumido** que viene embebido en cada item de la respuesta de historial (el precio "efectivo hoy" es lógica de negocio, nunca se computa en el front). Si el DTO de historial no lo trae, habría que pedirlo por separado — marcar en `open_questions`.
- **Estado-en-URL:** `page` únicamente.
- **Formularios:** ninguno.
- **i18n:** `myHistory.*` (title/subtitle/empty.title/empty.desc/empty.cta/lastViewed), `catalog.count`.
- **Paridad no obvia:**
  - El `lastViewedAt` es un **upsert por (usuario, producto)**: la lista muestra la última vez, no cada visita histórica — un producto visto 5 veces aparece **una sola vez** en la lista, con la fecha más reciente.
  - El precio mostrado es el **efectivo hoy**, no el que tenía el producto cuando se vio por última vez — no confundir con un "precio histórico".
  - Formateo de fecha vía `pawfn:fmtDateTime` (`dd/MM/yyyy HH:mm`) — en la SPA, replicar el mismo patrón fijo (no locale-aware) salvo que se decida mejorarlo, ya que hoy tampoco lo es en el backend.
- **Tests (Vitest):**
  - Un producto visitado más de una vez por el usuario aparece una sola vez en la lista renderizada (si el DTO no lo garantiza, validar que el front no duplica por error de key).
  - El precio mostrado corresponde al campo "efectivo hoy" del item, no a un campo de "precio en el momento de la visita" (si existiera, no debe usarse acá).
  - Estado vacío CTA a `/catalog`.

---

## Notas transversales del vertical

- **`ProductDetailsFields` se parte en React**, no se replica como monolito de 470 líneas (nota explícita del catálogo de componentes, `03 §4.2`): `ProductBasicFields`, `ProductPricingFields`, `SpecialPricesEditor`, `PaymentMethodsFields`, `PickupSpotsFields`. Las 3 pantallas que lo usan (`/publish`, `/products/:id/edit`, `/products/:id/replicate`) comparten estos 5 sub-componentes con props ligeramente distintas (`currencyEditable`, valores de prefill).
- **`existingImageOrder` / adjuntar-imagen-nueva-vía-2-pasos / quitar-imagen-vía-DELETE-conexión** es el mismo mecanismo en `/edit` y `/replicate` — un único hook compartido (p. ej. `useProductImageEditor(productId)`) evita duplicar la lógica de drag-reorder + upload + attach + detach.
- **`PriceConflictModal` es compartido** entre `/edit` y `/replicate` (mismo JS/CSS hoy: `price-conflict-modal.js`, mismas claves i18n `edit.specialConflict.modal.*`).
- **Ningún endpoint de este vertical expone lógica de negocio al cliente** (stale, missingPublishPrerequisites, precio efectivo, conflictos de precio en el server) — donde el contrato REST no lo especifica todavía, se asumió que el campo migra al DTO correspondiente en vez de recalcularse en React; todos esos puntos están marcados arriba y repetidos en `open_questions`.


---

## VERTICAL 4 — Dashboard de reservas + gestión + reviews (Ola 2)

Fuentes leídas completas: `dashboard/rents-list.jsp`, `DashboardController.java`, `RentFilterTab.java`, `RentDashboardCategory.java`, `RentDashboardView.java`, `RentServiceImpl` (`groupForActiveTab`/`groupForFinishedTab`, L617-839), `FinishedDashboardRow.java`, `RentData.java`; `rent/manage.jsp` (completo, 1149 líneas), `rent-action-panel.tag` (completo, ~1065 líneas incl. JS embebido), `rent-manage.js` (251 líneas), `RentManageView.java`; `rent/review.jsp`, `RentRequestController.java`, `ReviewForm.java`, `ReviewReplyForm.java`, `InitiatePaymentForm.java`, `RentResponseForm.java`.

**Nota de alcance transversal a las 4 pantallas:** esta vertical es la máquina de estados más compleja del proyecto. El contrato REST de Ola 2 (`01 §5`) resuelve **todas** las transiciones con **un solo verbo**: `PATCH /rents/{id} {status:...}` (con `409` si la transición es inválida) — nunca sub-recursos de acción (`/respond`, `/cancel`, `/accept-payment`, etc. desaparecen como URLs). El front debe modelar el mapa `(role, status) → acciones disponibles` como una tabla de configuración explícita (no `if`/`else` anidados como el JSP), y cada acción dispara el **mismo** `PATCH` con un body distinto.

✅ **Discrepancia CERRADA (2026-07-25, F0 · G-06 de `06`): `01 §5 Ola 2` ya fue corregido a `{status:PAYMENT_ACCEPTED}`.** Texto original del hallazgo: la fila `POST /rents/{id}/accept-payment` → `PATCH /rents/{id} {status:ACTIVE}` usa el valor `ACTIVE`, pero el enum de dominio real (`RentStatus`, verificado en `RentManageView`/`rent-action-panel.tag`) no tiene un valor `ACTIVE` — el estado equivalente se llama `PAYMENT_ACCEPTED` en todo el código (progress step 4, badges, i18n `manage.step4.*`). Asumido para esta spec: el body real es `{status:"PAYMENT_ACCEPTED"}`, replicando el nombre del enum de dominio tal como aparece en el resto de la tabla (`REJECTED`, `CANCELLED`, etc.). **Marcado en `open_questions`.**

---

### 1. `dashboard/rents-list.jsp` (rol renter) → `/dashboard/rents`

- **Ruta React:** `/dashboard/rents?filter={slug}&page={n}` — `filter` ∈ `activas|finalizadas|caducadas|rechazadas` (default `activas` si falta/inválido, mismo fallback que `RentFilterTab.fromSlugOrDefault`), `page` entero ≥1.
- **Guard:** USER autenticado (cualquier rol) — es el propio dashboard del renter logueado, no hay ownership adicional que chequear (el filtro `role=renter` en el backend ya acota a `loggedUser.id`). Backend real: sin `@PreAuthorize` explícito en `DashboardController.myRents` — solo requiere sesión vía el matcher global `anyRequest().hasAnyRole("USER","ADMIN")`.
- **Componentes** (de `03 §4`): `PageHeader` (title+subtitle+countText), `RentTabs` (columna izquierda, sticky), `EmptyState` (sin reservas en absoluto), `RentCard` (grilla, una por reserva), `Pagination` (solo en la fila "Finalizadas" o en tabs planos). **NUEVO:** `DashboardRowGroup` (el `<details>`/`<summary>` colapsable que agrupa `RentCard`s por sub-fila — no es un tag cataloged, es markup ad-hoc de `rents-list.jsp:76-110`; en React: componente `<details>`-based o Radix Collapsible, con contador de fila y chevron).
- **Datos / Endpoints** (`01 §5`): `GET /rents?role=renter&filter={slug}&page={n}` (header `Link` rel=first/prev/next/last + `X-Total-Count`). El body es un array de `RentDto` (ver campos de `RentData`: `rentId`, `rentStatus`, `productId`, `productTitle`, `productImageIds`, `location`, `otherUser` (nombre del provider), `rentFrom`/`rentTo`, `priceAtRentTime`, `currency`, `finished`, + `canReview` asumido embebido — ver nota abajo). **Asumido:** como el filtro `activas`/`finalizadas` implica **agrupar** por sub-estado en el cliente (el backend hoy pre-agrupa en `RentDashboardView.groupedRows`, un concepto de presentación que no sobrevive en un DTO REST), el front debe re-derivar el agrupamiento client-side a partir de `rentStatus`/`finished` de cada `RentDto` — mismas reglas que `groupForActiveTab`/`groupForFinishedTab` (ver "Paridad no obvia"). **No hay endpoint separado para los `tabCounts`** (contador por tab en `RentTabs`) — asumido: se piden las 4 combinaciones de `filter` con `page=1` y se lee `X-Total-Count` de cada una, o (mejor) se pide una sola vez sin filtro y se cuenta client-side si el backend expusiera todos los rents sin paginar — **marcado en `open_questions`**, no hay endpoint dedicado a "conteo por categoría" en `01 §5`.
- **Estado-en-URL:** `filter` (cambiar de tab → resetea `page=1`, ver `RentTabs`/`docs/pagination-and-search.md`) + `page` (cambiar de página conserva `filter`). Sin buscador ni otros filtros en esta pantalla.
- **Formularios:** ninguno.
- **i18n:** `dashboard.myRents.title`, `dashboard.subtitle.renter`, `dashboard.rents.empty.action.publish`/`.catalog` (no aplica a renter, es la rama provider), `dashboard.rents.empty.title/message` (vía `emptyTitleCode`/`emptyMessageCode` = `dashboard.rents.empty.title`/`dashboard.rents.empty.message`), `dashboard.counter.noun` (choice, arg=totalCount), `dashboard.counter.filtered` (arg={shownCount},{totalCount},{counterNoun}), `dashboard.row.empty`, `dashboard.rents.row.{pending|approved|payment-pending|return-pending|confirmed|completed}` (rows de Activas/Finalizadas — prefijo `i18nPrefix="rents"`; claves reales verificadas en `messages.properties:1309-1314`, con guion — `payment-pending`/`return-pending`, no `payment_pending`), `enum.rent-dashboard-category.*` (no se usa directo en la vista, es metadata del enum), `rent.flash.stateError` (flash de error tras una transición de estado inválida — ver abajo).
- **Paridad no obvia:**
  - **Regla de agrupamiento por tab (crítica, no está en ningún endpoint):**
    - Tab **Activas**: agrupar por `RentStatus` en el orden `RentStatus.valuesForDashboardCategory(ACTIVE)` (= `PENDING`, `APPROVED`, `PAYMENT_PENDING`, `RETURN_PENDING` — 4 estados, en ese orden exacto de declaración del enum en `RentStatus.java:11-22`, reusado tal cual como `RentServiceImpl.ACTIVE_ROW_ORDER`, L617-618), una fila `<details>` colapsable por status con su slug (`enum.rent-dashboard-category`/status slug) como i18n key `dashboard.rents.row.{slug}`. Fila vacía muestra `dashboard.row.empty`, no se omite.
    - Tab **Finalizadas**: 2 filas fijas `confirmed` (rents `PAYMENT_ACCEPTED` o `RETURNED` con `rentTo >= hoy`) / `completed` (`rentTo < hoy`, i.e. `finished=true` en el DTO) *(S-15, 2026-07-25: la categoría FINISHED del enum real incluye `RETURNED` además de `PAYMENT_ACCEPTED`)* — replicar exactamente el criterio de `RentData.isFinished()`/`groupForFinishedTab`, no inventar una fecha de corte distinta. **Sí pagina** (a diferencia de Activas, que no pagina porque "suele caber" — nota textual del JSP línea 112).
    - Tabs **Caducadas** y **Rechazadas**: grilla plana, sin agrupamiento, con paginación siempre visible si `totalPages > 1`.
    - ⚠ La carpeta `0_Plans/rents/plan_rents-dashboard-tabs.md` (histórico) menciona "sub-tabs en Rechazadas" pero el código actual **no** agrupa Rechazadas (es flat). Verificar con el equipo si esa sub-división nunca se implementó o fue revertida — no replicar sub-tabs para Rechazadas salvo que se confirme lo contrario.
  - **Empty state de "sin reservas en absoluto" es contextual por rol:** CTA "Publicar" → `/publish` si no hay ninguna reserva (cualquier tab) — en la vista de renter la CTA real es "Ver catálogo" → `/catalog` (el bloque `role eq 'provider'` no aplica acá).
  - `rentStateError` flash: si el usuario llega con un query param/estado que indica que una transición de rent falló (ver pantalla 3), se muestra un banner de error (`rts-flash` — toast global, ver `03` sistema de toasts) — replicar el mecanismo de toast, no un `<span class="d-none">` oculto.
  - Tooltips Bootstrap se inicializan on-load para cualquier `[data-bs-toggle="tooltip"]` remanente — en React, inicializar tooltips (o usar un componente Tooltip propio) tras el render de cada `RentCard`.
- **Tests (Vitest):**
  - Dado un array de `RentDto` con estados mixtos, `groupActiveRents()`/`groupFinishedRents()` devuelven las filas en el orden y bucketing correctos (incluida fila vacía).
  - Cambiar de tab resetea `page` a 1 en la URL; cambiar de página conserva `filter`.
  - Tab sin ninguna reserva (`totalCount === 0`) renderiza `EmptyState` con CTA "Ver catálogo" y no renderiza `RentTabs`-content ni paginación.
  - Un rent con `finished=false` y `rentTo` futura cae en la fila `confirmed`; uno con `rentTo` pasada cae en `completed` (mockeando `Date.now()`).

---

### 2. `dashboard/rents-list.jsp` (rol provider) → `/dashboard/received`

- **Ruta React:** `/dashboard/received?filter={slug}&page={n}` — mismos valores de `filter` que la pantalla 1.
- **Guard:** USER autenticado (mismo criterio: sin `@PreAuthorize` de ownership adicional — el `role=provider` en la query ya acota a `loggedUser.id` como proveedor).
- **Componentes:** idénticos a la pantalla 1 (`PageHeader`, `RentTabs`, `EmptyState`, `DashboardRowGroup` [NUEVO], `RentCard`, `Pagination`). Se recomienda que ambas pantallas compartan **un solo** componente de página parametrizado por `role: "renter" | "provider"` (mismo JSP hoy hace exactamente eso vía `role`/`i18nPrefix`/`baseHref`) en vez de duplicar el layout.
- **Datos / Endpoints:** `GET /rents?role=provider&filter={slug}&page={n}` (Link). Misma forma de `RentDto` que la pantalla 1, pero `otherUser` es el nombre del **renter**, no del provider. **`reviewableRentIds` no aplica a esta vista** (`DashboardController.myProductRents` pasa `Collections.emptySet()` — un provider nunca ve el CTA de reseña) — el campo `canReview` del DTO (si existe, ver nota pantalla 1) debe ser `false`/ausente para el rol `provider`.
- **Estado-en-URL:** igual que pantalla 1.
- **Formularios:** ninguno.
- **i18n:** `dashboard.received.title`, `dashboard.subtitle.provider`, `dashboard.received.empty.title/message`, `dashboard.rents.row.*` con prefijo `i18nPrefix="received"` (⚠ verificar que las keys de fila usen namespace `dashboard.received.row.*`, no `dashboard.rents.row.*`, replicando el patrón `dashboard.${i18nPrefix}.row.${rowSlug}` del JSP línea 85), resto igual que pantalla 1.
- **Paridad no obvia:**
  - Mismas reglas de agrupamiento Activas/Finalizadas que pantalla 1.
  - **Empty state contextual difiere:** para provider, la CTA de "sin reservas" es "Publicar" → `/publish` (no "Ver catálogo").
  - Ningún `RentCard` de esta vista muestra el CTA "dejar reseña" (eso es exclusivo del renter) — no pasar `reviewableRentIds` o pasarlo vacío.
- **Tests (Vitest):**
  - El empty-state CTA apunta a `/publish` (no `/catalog`) cuando `role=provider`.
  - Ningún `RentCard` renderizado en esta vista incluye el botón de reseña aunque el mock de `RentDto` traiga `canReview:true` (defensa: la lógica de "quién puede reseñar" es responsabilidad del rol de la pantalla, no un dato per-DTO mal seteado).
  - Reusa los mismos tests de agrupamiento de la pantalla 1 contra el hook/función compartida (no reimplementar el bucketing dos veces).

---

### 3. `rent/manage.jsp` → `/rents/:rentId`

- **Ruta React:** `/rents/:rentId` (+ opcional `?reviewSent=true` / `?replySent=true` como query params efímeros que disparan un toast de éxito — no deep-linkeables persistentemente, se limpian tras mostrarse).
- **Guard:** participante de la reserva (renter **o** provider de ese rent). Backend real: `@PreAuthorize("@rentAccessHandler.canAccessAsParticipant(authentication, #rentId)")` en `GET /rents/{rentId}` — 403 si no sos ni renter ni provider de esa reserva.
- **Componentes** (de `03 §4`): `ProductCard` (miniatura del producto arrendado, variant sin overlay de owner), **NUEVO** `RentProgressStepper` (la barra vertical de 6 pasos clickeables — no es un tag cataloged, es markup inline en `manage.jsp:317-500`; en React: componente controlado por `activeStepIndex` + click-to-navigate entre paneles, sin scroll-jump — ver JS abajo), `RentActionPanel` (panel de acción del paso activo — el componente de estado más grande del proyecto, ver `03 §4.9`; **recomendado partir en un mapa `(isProvider, rentStatus) → ComponenteDeAcción` en vez de replicar los ~20 `c:choose` anidados**), **NUEVO** `RentStepSnapshot` (el contenido de solo-lectura de un paso ya completado/error — ícono halo + eyebrow "Paso 0N" + texto; se repite 6 veces con variantes success/danger/muted en el JSP, candidato a un único componente con prop `tone`), `SelectedPickupSpot`, `ProductAttribute`/`ProductAttributesGrid` (sección "Persona" y "Reserva"), `ConfirmModal` (7 instancias — una por acción irreversible), `FeedbackModal`-shape (el "modal de resultado" post accept/reject, ver `03 §4.8` nota de unificación), `ReviewCard` (reseña ya enviada, sección inferior), `Button`, `BackLink` (no está en este JSP — no aplica), `H1`/`H4`/`P`.
- **Datos / Endpoints** (`01 §5`):
  - `GET /rents/{rentId}` → `RentManageDto` con (mínimo, según `RentManageView`): `rentId`, `rentStatus`, `paymentImageId`, `paymentProofPdf` (boolean — ⚠ **no está en la tabla `01 §5` como campo del DTO pero existe en el dominio**; asumido que viaja en el DTO para que el front decida imagen-vs-PDF sin depender del evento `onerror` de `<img>` como hace hoy el JS legacy — ver "Paridad no obvia"), `paymentMethod`, `paymentPreference` (snapshot `CASH`/`BANK_TRANSFER`/`BOTH`), `isViewerProvider` (⚠ este campo es "quién soy yo mirando esto" — viola R5 de `00 §1` si se devuelve tal cual desde un recurso genérico; **asumido** que el backend lo resuelve server-side comparando `rentStatus`+token contra `renterId`/`providerId` y lo incluye como conveniencia, igual que hace hoy `RentManageView` — no hay forma más REST de expresarlo porque la vista es literalmente distinta según quién la pide), `renterFullName`/`renterEmail`, `providerFullName`/`providerEmail`/`providerAddress`/`providerCbu`, `product` (link a `/products/{id}`, no embebido — R15), `currentPrice` (o al menos `pricePerDay`/`currency`), `dateFrom`/`dateTo`/`totalDays`, `canInitiateReturn`, `pricePerDay`/`totalPrice`, `progressNodes`/`progressConnectors` (⚠ **candidato fuerte a NO viajar por la API** — son 6 enums de presentación (`DONE`/`ACTIVE`/`FUTURE`/`ERROR`) que el front puede derivar 100% de `rentStatus`+`isViewerProvider` con una función pura, evitando que el backend calcule estado de UI; **marcado en `open_questions`** — si el equipo decide no exponerlos, el front implementa el mapeo `rentStatus → 6 nodos` como lógica de presentación pura, portando la tabla de `manage.jsp:63-249`), `selectedPickupSpot` (objeto o link).
  - `canReview` / `reviewWindowOpen`: **no vienen de `GET /rents/{id}` en ninguna tabla existente** — asumido que se incluyen como campos booleanos del mismo `RentManageDto` (son hechos derivados del rent+review, no un recurso propio) — **marcado en `open_questions`**.
  - **Review asociada:** el rent puede tener una review con su propio URN único `/reviews/{id}` (`00 §9` reviews). Asumido: `RentManageDto._links.review` está **presente solo si existe una review** (link condicional, `@JsonInclude(NON_NULL)`, R14) → el front hace `GET /reviews/{id}` solo si el link está poblado, en vez de intentar `GET /reviews?rentId={id}` (no documentado en `01 §5`).
  - **Transiciones — todas vía el mismo verbo, cambia solo el body:**
    | Acción (JSP legacy) | REST (`01 §5`) | Rol | Body |
    |---|---|---|---|
    | Aceptar/rechazar solicitud (`POST /respond`) | `PATCH /rents/{id}` | provider | `{status:"ACCEPTED"}` o `{status:"REJECTED"}` |
    | Iniciar pago con comprobante (`POST /initiate-payment`, transfer) | `POST /images` (binario, el comprobante) → id; luego `PATCH /rents/{id}` | renter | `{paymentMethod:"UPLOAD", paymentImageId:<id>, status:"PAYMENT_PENDING"}` |
    | Marcar pagado en efectivo (`POST /initiate-payment`, cash) | `PATCH /rents/{id}` (sin subida previa) | renter | `{paymentMethod:"CASH", status:"PAYMENT_PENDING"}` |
    | Aceptar pago (`POST /accept-payment`) | `PATCH /rents/{id}` | provider | `{status:"PAYMENT_ACCEPTED"}` (G-06 cerrado — coincide con `01 §5`) |
    | Cancelar reserva (`POST /cancel`) | `PATCH /rents/{id}` | participante | `{status:"CANCELLED"}` |
    | Cancelar pago (`POST /cancel-payment`) | `PATCH /rents/{id}` | participante | `{status:"PAYMENT_CANCELLED"}` |
    | Iniciar devolución (`POST /initiate-return`) | `PATCH /rents/{id}` | renter | `{status:"RETURN_PENDING"}` |
    | Confirmar devolución (`POST /confirm-return`) | `PATCH /rents/{id}` | provider | `{status:"RETURNED"}` |

    Cada `PATCH` puede devolver `409` si la transición es inválida (carrera con el cron de expiración, doble-click, etc.) — el front debe capturarlo y mostrar el toast `rent.flash.stateError` (ver pantalla 1) en vez de dejar la UI en un estado inconsistente. **Autorización primero:** un `PATCH` con rol equivocado da `403` antes de evaluar si la transición es válida (`00 §9` rents).
  - Responder solicitud (`respond`) hoy hace **PRG con flash attribute** `responded=accepted|rejected` que dispara el modal de resultado inline. En REST: tras el `PATCH` exitoso, el front dispara el modal de resultado localmente (no hay flash de servidor) — mismo contenido (email de contacto del renter, CTA "Entendido").
- **Estado-en-URL:** ninguno persistente (el paso activo del stepper se deriva de `rentStatus`, no de la URL — clickear un paso pasado/error solo cambia qué panel se ve, sin cambiar la ruta). `reviewSent`/`replySent` son query params de un solo uso (toast + limpieza de la URL, similar a un flash attribute vía `history.replaceState`).
- **Formularios:**
  - **Responder solicitud:** sin campos — 2 botones (Aceptar/Rechazar) cada uno abre un `ConfirmModal` que al confirmar dispara el `PATCH`. Validación: ninguna (`RentResponseForm` solo tiene `@NotNull Boolean accepted`, pero en REST el valor va fijo en el body del botón clickeado, no hay campo de usuario).
  - **Iniciar pago (transfer):** campo único `paymentProof` (archivo, imagen o PDF, máx. 10 MB client-side — mismo límite que el JS legacy en `rent-manage.js`/`rent-action-panel.tag` líneas 996). Validación server real (`InitiatePaymentForm` + `@ValidPaymentProof`/`@PaymentProofRequiredIfUpload`): el archivo es **obligatorio** cuando `paymentMethod=UPLOAD` (default), tipo MIME `image/png,image/jpeg,application/pdf`, tamaño máx. 10 MB. Mapeo de 400 → el único campo posible es `paymentProof` (o `paymentImageId` si el 400 viniera del `PATCH` en vez de la subida). Botón de submit deshabilitado hasta que se elija un archivo (paridad UX, no server-side).
  - **Marcar pagado en efectivo:** sin campos — un botón que abre `ConfirmModal` y dispara el `PATCH` con `paymentMethod:"CASH"`.
  - **Responder reseña (`reviewReplyForm`):** endpoint `PATCH /reviews/{id}` `{reply}` (`01 §5 Ola 2`, fila `POST /rents/{id}/review/reply` → `PATCH /reviews/{id} {reply}`, rol provider — reply es atributo de la review, una sola URN) — campo `reply` — `@NotBlank @Size(max=500)` (`ReviewReplyForm.REPLY_MAX_LENGTH`). Mapeo 400 → campo `reply`. Solo visible si `view.viewerProvider && empty reviewView.reply` (el provider no puede responder dos veces la misma reseña). El form vive en `rent/manage.jsp:1073-1093` (no en `rent/review.jsp`), postea a `/rents/${view.rentId}/review/reply` en el MVC legacy.
- **i18n:** prefijos `manage.*` (progreso, paneles, acciones, confirmaciones, resultados — decenas de keys, ver el bloque de `<spring:message>` al inicio del JSP líneas 64-239 para el listado exhaustivo), `manage.progress.tip.step{1-6}.*` (tooltips contextuales por rol+estado), `manage.confirm.*` (textos de los 7 `ConfirmModal`), `manage.result.{accepted,rejected}.*`, `manage.review.footer.*`/`manage.review.reply.*`, `reviews.form.charCount.suffix`, `rent.review.reply.placeholder`, `carousel.close/prev/next` (lightbox del comprobante y de las fotos de la reseña), `currency.symbol.{slug}`.
- **Paridad no obvia:**
  - **La matriz `(isProvider, rentStatus)` completa debe portarse 1:1** — son 12 valores de `RentStatus` × 2 roles. Usar un mapa/tabla tipado (TS `Record`) en vez de `if`/`else`, para que el compilador fuerce cubrir los 12 casos (mismo consejo que `03 §4.9` da para `RentStatusBadge`, con más razón acá porque el "otherwise" del JSP cae a un fallback legacy que no debería alcanzarse — no replicar silenciosamente ese fallback, hacerlo un error visible en dev).
  - **Snapshot de método de pago (`rentPaymentPreference`) determina la UI del renter en `APPROVED`:** `BOTH` → radio chooser transferencia/efectivo (toggle client-side entre 2 bloques, sin re-fetch); `CASH` solo → bloque efectivo directo; `BANK_TRANSFER` solo → bloque transferencia directo. Esto es un dato del **rent** (snapshot al crearse), no de la disponibilidad actual del producto — no volver a consultar el producto para esto.
  - **Visor de comprobante con fallback PDF:** el comprobante se sirve como imagen (`<img src="/images/{id}">` en MVC; en REST, la URL del binario sigue siendo `GET /images/{id}` con `Content-Type` real). Si el `Content-Type` es PDF, el `<img>` falla a cargar (evento `error`) y el JS legacy inyecta un `<iframe>` con controles de zoom propios (+/-, sin toolbar nativa) — en React, decidir el visor **por `Content-Type` de la respuesta o por `paymentProofPdf` del DTO** (ver nota de datos arriba) en vez de depender de un evento `onError` de `<img>` (frágil, pero es el mecanismo actual — preservar como fallback si el campo no está disponible). El zoom in/out con cache-busting (`?_v=N`) y `location.replace` (no agrega al history) debe preservarse si se reimplementa el visor con `<iframe>`.
  - **Lightbox de comprobante:** click en la imagen abre un overlay fullscreen (`Escape` cierra, click fuera cierra) — vive a nivel página, no dentro del panel de acción, porque el snapshot de un paso terminal (que no renderiza `RentActionPanel`) también necesita abrirlo.
  - **Copy-to-clipboard en 3 lugares** (email del renter, email del provider, CBU) — **todos** deben usar el helper HTTP-safe `window.pawCopyToClipboard` (ver `docs/views-and-jsp.md`), nunca `navigator.clipboard` directo (el deploy de cátedra es HTTP). El feedback visual es un swap de ícono a check verde por 1.5s.
  - **Banner "Reserva finalizada" (renter, `canReview=true`):** aparece **encima** de todo el layout (antes del hero), no dentro del stepper — es un CTA prominente separado, no un paso más.
  - **Reseña embebida al pie:** si existe (`GET /reviews/{id}` resuelto vía link), se muestra con `ReviewCard` + (si sos el provider y no respondiste aún) el form de respuesta. Si no existe, se muestra un estado vacío con 3 variantes de copy (`open`/`closed`/`pending`) según si la ventana de reseña sigue abierta, ya cerró sin reseña, o la reserva sigue en curso — **replicar las 3 variantes de i18n**, no colapsarlas en un solo texto genérico.
  - **`aria-hidden`/`role="tabpanel"` en los paneles del stepper** — el patrón es de tabs ARIA (role="tablist"/"tab"/"tabpanel"), preservar para accesibilidad.
  - **Tooltips en los nodos del stepper** se inicializan con `trigger: 'hover focus'` (no solo hover) — accesible por teclado.
  - **Reparenting de modales Bootstrap a `<body>`** (JS legacy línea ~211 de `rent-manage.js`) es un workaround de stacking-context de MVC/CSS — **no aplica en React** si los modales se implementan con un portal real (`createPortal`), que ya resuelve esto de raíz.
- **Tests (Vitest):**
  - Dado `(isProvider, rentStatus)` para cada uno de los 24 pares relevantes (12 estados × 2 roles), el mapa de acciones devuelve el set correcto de botones/paneles visibles (al menos los pares con acción: PENDING, APPROVED, PAYMENT_PENDING, PAYMENT_ACCEPTED, RETURN_PENDING × 2 roles).
  - Un `PATCH /rents/{id}` que responde `409` muestra el toast de error y no optimistic-update el estado local del rent.
  - El chooser de método de pago (`rentPaymentPreference=BOTH`) alterna la visibilidad de los bloques transfer/cash sin disparar ningún request.
  - El formulario de iniciar pago rechaza (client-side) un archivo > 10 MB antes de intentar el POST a `/images`.
  - El link `_links.review` ausente en el DTO no dispara ningún `GET /reviews/{id}` (evita un 404 innecesario).

---

### 4. `rent/review.jsp` → `/rents/:rentId/review`

- **Ruta React:** `/rents/:rentId/review`.
- **Guard:** renter de esa reserva únicamente. Backend real: `@PreAuthorize("@rentAccessHandler.canAccessAsRenter(authentication, #rentId)")` en ambos `GET` y `POST /rents/{rentId}/review`. **Redirect adicional server-side hoy:** si `!reviewService.isEligibleForReview(userId, rentId)` el `GET` MVC redirige a `/rents/{rentId}` sin error — en React, el equivalente es: si el `RentManageDto` (o un fetch previo) trae `canReview:false`, la ruta debe redirigir client-side a `/rents/:rentId` en vez de renderizar el form (evita que un renter llegue a la pantalla de reseña de una reserva no elegible tecleando la URL).
- **Componentes:** `H1`/`P` (hero), **NUEVO** `StarRatingInput` (5 estrellas clickeables con `radio` nativo debajo — no está en el catálogo de `03`, es específico de esta pantalla; nombres accesibles vía `aria-label` por estrella + readout de texto "Excelente"/"Bueno"/etc. condicional al valor seleccionado), `TextInput` variant textarea+charCount (comentario — aunque el JSP no usa literalmente `<paw:text-input>` acá, ver nota abajo), `ImageUpload` (fotos opcionales, `multiple=true`), `BackLink`, botón de submit custom (no usa `Button` tag, tiene su propia clase `review-card-form__submit` con ícono — replicar visualmente o unificar bajo `Button` con `iconClass`, decisión de implementación).
- **Datos / Endpoints:**
  - `GET /rents/{rentId}` (mismo `RentManageDto` de la pantalla 3) — se reusa para mostrar el nombre del provider (`providerFullName`) y el título del producto (`product.title`) en la "franja de destinatario" (el JSP arma `providerDisplayName`/`productTitle` a partir del mismo `view` que `manage.jsp`, no hay un endpoint nuevo).
  - `POST /rents/{id}/reviews` (plural, `00 §9`) → `201 Created` + `Location: /reviews/{id}`, body: `{rating: 1-5, comment?: string, imageIds?: number[]}`. **Las fotos son un flujo de 2 pasos** (patrón imágenes, `00 §9`): cada archivo se sube primero con `POST /images` → id, y el array de `imageIds` resultantes va en el body del `POST /rents/{id}/reviews`. **No** es multipart directo al recurso de review (a diferencia del MVC legacy, que sí manda `enctype="multipart/form-data"` con los bytes inline) — replicar el patrón de 2 pasos consistente con "images" y "foto de perfil" del resto del contrato, no el multipart legacy.
- **Estado-en-URL:** ninguno.
- **Formularios (`ReviewForm` real):**
  - `rating`: `@NotNull @Min(1) @Max(5)` — input tipo radio-group de 5 estrellas (orden visual invertido en el DOM: el JSP itera `i=1..5` pero asigna `value = 6 - i`, o sea la estrella más a la izquierda vale 5 — **preservar el layout visual, no el orden del value** — esto es el truco CSS clásico de "star rating con checkbox/radio + `flex-direction: row-reverse`" para que `:checked ~ label` funcione hacia la izquierda; en React no hace falta el truco si el estado se maneja con JS, pero preservar qué estrella representa qué valor). Mapeo 400 → campo `rating`.
  - `comment`: opcional, `@Size(max=500)`. Mapeo 400 → campo `comment`. Contador de caracteres client-side (mismo patrón visual que el reply de `manage.jsp`, con `data-char-current`/`data-char-max`).
  - `reviewImages`: opcional, `@ValidReviewImages(maxFiles=5, maxSizeMb=10)` — validación client-side: máx. 5 archivos, ≤10 MB c/u, tipos `image/png,image/jpeg` (mismo patrón que `image-upload.tag`, `accept` no incluye PDF acá a diferencia del comprobante de pago). Mapeo 400 → sin un campo específico por archivo individual (el validador es a nivel de lista completa) — mostrar el error como banner genérico del formulario si el 400 no trae un `field` útil.
- **i18n:** `rent.review.title`, `rent.review.subtitle`, `reviews.form.eyebrow/recipient/rating.label/rating.prompt/rating.1..5/comment.label/comment.placeholder/photos.label/photos.hint/submit/back`, `form.section.images.drag/browse/formats`.
- **Paridad no obvia:**
  - **Envío exitoso redirige a `/rents/:rentId?reviewSent=true`** (PRG) — en React: tras `201`, navegar a `/rents/:rentId` y disparar un toast de éxito (`reviews.form.sent.title`) en vez de depender del query param persistente.
  - **Errores de validación no redirigen** (PRG solo en éxito) — permanecen en `/rents/:rentId/review` re-renderizando el mismo form con los errores del `BindingResult`/equivalente 400.
  - El preview grid de fotos (`#review-image-preview-grid`) se puebla client-side desde `upload-handler.js` (no server-rendered) — mismo patrón que otros uploads del proyecto (`image-preview-grid`), reusar el componente/hook de preview si ya existe en otra vertical (publish/edit product) en vez de reimplementarlo.
  - El botón de submit tiene `data-no-spinner` — a diferencia de otros submits del proyecto que sí muestran un spinner global de "enviando", este explícitamente lo omite (UX deliberada, no un olvido) — no agregar un spinner genérico acá.
- **Tests (Vitest):**
  - Seleccionar la estrella N asigna `rating=N` (verificar los 5 valores, no solo un caso).
  - Un `comment` de más de 500 caracteres es rechazado client-side antes del submit (o al menos trunca/deshabilita, según la decisión de implementación) — y si igual llega un 400 del server con `field=comment`, el mensaje se ata al textarea.
  - Subir un 6to archivo de foto es rechazado client-side (máx. 5).
  - Tras un `201` exitoso, el flujo de "review images" hizo N llamadas a `POST /images` (una por foto) **antes** del `POST /rents/{id}/reviews` con los `imageIds` resultantes — cubrir el caso `reviewImages=[]` (sin fotos) donde no se hace ningún `POST /images` previo.

---

## Notas finales de la vertical

- **`open_questions` consolidadas** (repetidas de arriba para visibilidad): (1) ✅ cerrada (G-06, 2026-07-25): es `PAYMENT_ACCEPTED` y `01 §5` ya está corregido; (2) si `canReview`/`reviewWindowOpen`/`progressNodes`/`progressConnectors` viajan en el `RentManageDto` o se derivan 100% client-side (recomendado: derivarlos client-side, son presentación pura); (3) cómo se obtienen los `tabCounts` por categoría del dashboard sin un endpoint de conteo dedicado; (4) si existe `_links.review` condicional en `RentManageDto` para descubrir el review asociado (no documentado explícitamente en `00`/`01`, pero consistente con el patrón HATEOAS + "review vive en su URN único").
- Todas las transiciones de estado comparten **un solo verbo `PATCH /rents/{id}`** — es el corazón de esta vertical y el motivo por el que se llama "la máquina de estados" en el prompt. Cualquier implementación que reintroduzca sub-rutas de acción (`/rents/{id}/respond`, `/rents/{id}/cancel`, etc.) viola `00 §1 R1/R2` y debe rechazarse en review.

---

## Vertical 5 — Admin + moderación + locations + audit log (Ola 3)

Fuentes leídas completas: `AdminController.java`, `AdminLocationController.java`, `ReportController.java`,
`MyListingsReportsController.java`, `MyListingsProductReportsController.java`, `ReportControllerAdvice.java`,
y los 11 JSPs de esta vertical + `admin-tabs.tag`. Endpoints citados textual desde `01-backend-rest-api.md §5`
(Ola 0/1/3) y reglas de `00-decisiones-y-convenciones.md §9`. Donde la tabla reconciliada usa un nombre de
query-param distinto al que usa hoy el JSP/controller, se anota el mapeo explícito — el nombre **REST**
(de la tabla) es el que debe usar la SPA.

---

### 1. `admin/users.jsp` → `/admin/users`
- **Ruta React:** `/admin/users`
- **Guard:** ADMIN (`WebAuthConfig`: `/admin/**` → `hasRole("ADMIN")`; sin `@PreAuthorize` de recurso adicional en este controller)
- **Componentes** (de 03 §4): `PageHeader`, `AdminTabs` (`active="users"`), `Button`, `TextInput` (NUEVO uso: el campo de invitación hoy es `<form:input>` crudo, no `<paw:text-input>` — usar `TextInput` igual para consistencia visual, es una divergencia de la JSP no del design system), `EmptyState`, `Pagination`. NUEVO (ad-hoc, no en catálogo): `RoleBadgeMenu` / `StatusBadgeMenu` (los chips de rol/estado que abren modal — 3 estados: interactivo/locked-disabled/locked-self), `DeactivateUserModal`, `ManageRoleModal`, `ReactivateUserModal`, `ResetPasswordModal` (los 4 son variantes de la familia visual `FeedbackModal` pero con formulario embebido y contenido poblado dinámicamente — no son instancias literales de `<paw:feedback-modal>` en la JSP, son markup ad-hoc que comparte las clases `.feedback-modal__*`).
- **Datos / Endpoints** (01 §5 Ola 0):
  - `GET /users?search=&page=` (Link) — ⚠ la JSP/controller usa el query param `query`, la tabla reconciliada lo llama `search`; usar `search` en la SPA.
  - `PATCH /users/{id} {role:"ADMIN"|"USER"}` — promote/demote.
  - `PATCH /users/{id} {enabled:false, reason}` — deactivate. La tabla solo documenta `{enabled}`; el campo `reason` (≤500, opcional) es una extensión **asumida** para no perder el `DeactivateUserForm.reason` actual — confirmar con el equipo si viaja en el mismo `PATCH` o en un sub-recurso aparte.
  - `PATCH /users/{id} {enabled:true}` — reactivate.
  - `POST /users` con MIME "reset" + `{email}` — disparo de reset-password (patrón `00 §7`); el admin ya conoce el email de la fila, se lo pasa al trigger.
  - Invite admin: **abierto** — ver `open_questions`.
- **Estado-en-URL:** `search`, `page`. Buscar con un query nuevo no trae `page` en el form → resetea a 1 implícitamente. Sin filtros adicionales en esta pantalla.
- **Formularios:**
  - Invite admin: `email` (`@NotBlank @Email @Size(max=255)`) → 400 mapea a `email`.
  - Deactivate: `reason` (`@Size(max=500)`, opcional) → 400 mapea a `reason`.
  - Sin inputs de body en promote/demote/reactivate/reset-password (solo confirmación).
- **i18n:** `admin.users.*`, `admin.panel.count.aria`, `admin.tab.*` (vía `AdminTabs`), `confirm.close`, `form.charCount.suffix`.
- **Paridad no obvia:**
  - Los chips de **rol** y **estado** SON el control (no hay botones separados): 3 estados de renderizado — activo+no-self → interactivo (abre modal), disabled/self → `locked` con candado + tooltip explicando por qué no se puede clickear.
  - Fila del propio admin actuante (`isSelf`) se resalta igual que una fila disabled (`admin-row--self admin-row--disabled`) y lleva badge "(vos)".
  - Sub-texto bajo el chip "Desactivado": distingue `deactivationSource` `SELF` (voluntario) vs `ADMIN` (ban) — dos i18n keys distintas.
  - Los 4 modales (deactivate/manage-role/reactivate/reset-password) hoy se pueblan con JS leyendo `data-user-id`/`data-user-email` del botón que abrió el modal (`show.bs.modal`); en React esto es simplemente estado local (userId/email seleccionados) pasado como props al modal.
  - "Manage role" modal cambia ícono/texto/color de botón dinámicamente según `isAdmin` (grant=cyan primary / revoke=danger) — un solo componente con variante computada, no dos modales.
  - Tooltips Bootstrap en los chips (`trigger:'hover'`, se ocultan al click para no solaparse con el modal que se abre).
  - Flash messages (`rts-flash` spans ocultos, leídos por JS de toasts) por cada acción exitosa — en la SPA esto se reemplaza por un toast disparado directamente tras la respuesta 200/201 del `PATCH`/`POST`, sin pasar por redirect+flash.
  - Botón "reset password" solo visible para cuentas `enabled=true`; para `isSelf` aparece deshabilitado con tooltip.
- **Tests (Vitest):**
  - El chip de rol/estado renderiza la variante correcta (interactivo/locked-disabled/locked-self) según `enabled` + `isSelf`.
  - `promote`/`demote` disparan `PATCH /users/{id}` con el `role` correcto y actualizan la fila sin recargar toda la lista.
  - El form de invitación valida formato de email client-side antes de togglear el submit.
  - Cambiar el buscador resetea `page` a 1 en la URL resultante.

---

### 2. `admin/products.jsp` → `/admin/products`
- **Ruta React:** `/admin/products`
- **Guard:** ADMIN
- **Componentes:** `PageHeader`, `AdminTabs` (`active="products"`), `Select` (status/category — hoy `<select>` crudo, no `dropdown.tag`, mismo criterio que en pantalla 1), `TextInput` (titleQuery, providerQuery), `Button`, `EmptyState`, `Pagination`, `ConfirmModal` (pause y delete SÍ usan `<paw:confirm-modal>` literal). NUEVO: `AdminProductStatusMenu` (dropdown Bootstrap: resume directo / pause con confirm / delete con confirm / link a reports si `UNDER_REVIEW` / pill estática si `DELETED`).
- **Datos / Endpoints** (01 §5 Ola 1, fila literal — coincide 1:1 con los nombres de query param actuales):
  - `GET /products?status=&category=&titleQuery=&providerQuery=&page=` (Link) — **ADMIN-only**: estos filtros de moderación (estados no-`ACTIVE`, excluye `DELETED` de las opciones) no están disponibles para un no-admin en el mismo endpoint público de catálogo.
  - `PATCH /products/{id} {status:"PAUSED"}` — pause.
  - `PATCH /products/{id} {status:"ACTIVE"}` — resume.
  - `DELETE /products/{id}` — delete (soft).
- **Estado-en-URL:** `status`, `category`, `titleQuery`, `providerQuery`, `page`. El form de filtros manda `page=1` oculto (reset explícito al aplicar filtros). Patrón "staged chips": remover un chip con la `×` NO dispara el submit — solo limpia el campo del form y muestra "cambios pendientes"; el `page=1` se aplica recién al click en "Aplicar" (`admin-filters.js`, `window.initAdminFilters`). Reproducir con estado de "draft filters" vs "filtros aplicados" en React.
- **Formularios:** ninguno con Bean Validation (GET de filtros); valores de enum inválidos se ignoran server-side, nunca 500.
- **i18n:** `admin.products.*`, `admin.panel.count.aria`, `enum.status.*`, `enum.category.*`.
- **Paridad no obvia:**
  - Click en la fila entera navega al detalle del producto, EXCEPTO si el click cae en la celda de status o de acciones (`e.target.closest(...)` guard).
  - El pill de status ES el trigger del menú de acciones: `DELETED` → pill estática (sin menú); `UNDER_REVIEW` → link directo a `/admin/reports/by-product/{id}` (no hay pause/delete mientras está en revisión — la única salida es resolver el reporte); resto → dropdown con Resume (si pausado) u Pausar+Eliminar.
  - Confirm modals de pause/delete se re-temáticas por JS al cargar la página (ícono+color warning para pause, danger para delete) — un solo `ConfirmModal` reusado con props de tono, no dos componentes.
  - Chips de filtro activo con badge de conteo (`admin-panel__count--accent`) en el header del panel de filtros.
- **Tests (Vitest):**
  - Construcción del query string de filtros preserva los ya aplicados y resetea `page=1` al aplicar uno nuevo.
  - El pill de status renderiza la variante correcta (pill estática DELETED / link UNDER_REVIEW / dropdown resto).
  - Confirmar pause/delete dispara el `PATCH`/`DELETE` correcto solo tras confirmar en el modal (no al primer click).
  - Empty state cambia de mensaje/CTA según haya o no filtros activos.

---

### 3. `admin/reports.jsp` → `/admin/reports`
- **Ruta React:** `/admin/reports`
- **Guard:** ADMIN
- **Componentes:** `PageHeader`, `AdminTabs` (`active="reports"`), NUEVO `ReportsSubTabs` (nav interna Dashboard/Repetidos — no está en el catálogo de tags, es un `<nav>` inline repetido en 2 JSPs), `Select` (status/reason), `DateRangePicker` (`calendar.tag` con `filterModes={true}`, `allowFuture={false}`, `allowPast={true}`, `allowSameDay={true}`), `TextInput` (productQuery/reporterQuery), `Button`, `EmptyState`, `Pagination`.
- **Datos / Endpoints** (01 §5 Ola 3):
  - `GET /reports?status=&reason=&product=&reporter=&from=&to=&page=` (Link). ⚠ Mapeo de nombres: JSP/controller usa `productQuery`→`product`, `reporterQuery`→`reporter`, `fromDate`→`from`, `toDate`→`to`.
- **Estado-en-URL:** `status`, `reason`, `from`, `to`, `product`, `reporter`, `page`. Mismo patrón "staged chips + Aplicar" que en pantalla 2 (`admin-filters.js` con `calendarId` extra para sincronizar el date-range picker). Cambiar cualquier filtro resetea `page=1` (hidden field).
- **Formularios:** el date-range filter usa `@PastOrPresentDate` + `@ValidDateRange` (`ReportFilterDateRangeForm`, campos `fromDate`/`toDate`) — es un filtro GET, no un POST, así que un rango inválido se **descarta silenciosamente** server-side (`dateRangeBindingResult.hasErrors()` → warning log, filtro ignorado, nunca 500). El front debería validar el rango client-side igual (from ≤ to, no futuro) para no mandar un filtro que el server va a tirar.
- **i18n:** `admin.reports.*`, `report.status.*`, `report.reason.*`.
- **Paridad no obvia:**
  - Chip de fecha tiene 4 variantes de texto (exacta/rango/solo-desde/solo-hasta) según qué combinación de `from`/`to` está presente.
  - Empty state distingue "sin reportes en absoluto" vs "sin resultados para estos filtros" (con CTA a limpiar filtros).
  - La fila de la tabla resuelve avatar/cover-image por mapas precomputados (`coverImageByProductId`, `profilePictureByUserId`) — evita N+1; en REST esto se resuelve con los `imageIds`/`profilePictureImageId` ya presentes en cada `ReportDto` (o un segundo fetch batched), no requests por fila.
- **Tests (Vitest):**
  - El chip de fecha muestra el texto correcto para cada una de las 4 combinaciones.
  - Cambiar un filtro (status/reason/query) resetea la página a 1 en la URL resultante, preservando los demás filtros.
  - Empty state alterna correctamente entre "sin reportes" y "sin resultados filtrados".

---

### 4. `admin/reports-repeated.jsp` → `/admin/reports/repeated`
- **Ruta React:** `/admin/reports/repeated`
- **Guard:** ADMIN
- **Componentes:** `PageHeader`, `AdminTabs` (`active="reports"`), `ReportsSubTabs` (mismo NUEVO de la pantalla 3, tab activo distinto), `EmptyState`, `AdminReportsListModal` (uno por fila de cada leaderboard), `Button`.
- **Datos / Endpoints:**
  - `GET /reports?groupBy=product` — documentado en 01 §5 Ola 3 para el leaderboard de **productos** repetidos (`repeatedProducts` + `reportsByProduct`).
  - Leaderboard de **proveedores** repetidos (`repeatedProviders` + `reportsByProvider`): **sin endpoint documentado.** Ver `open_questions`.
- **Estado-en-URL:** ninguno (sin paginación ni filtros en esta vista — son rankings completos).
- **Formularios:** ninguno.
- **i18n:** `admin.reports.repeated.*`, `admin.reports.tab.*`, `admin.reports.byProduct.openDashboard`.
- **Paridad no obvia:**
  - Fila `#1` de cada leaderboard lleva estilo especial (`admin-leaderboard__row--top`).
  - Cada fila tiene DOS CTAs distintas: botón icon-only "ver" (abre `AdminReportsListModal` con el detalle de todos los reportes de esa fila) y botón primario "abrir dashboard" que navega a `/admin/reports/by-product/{id}` (solo en el leaderboard de productos — el de proveedores no tiene dashboard equivalente, solo el modal).
  - Empty state de 3 niveles: ambos leaderboards vacíos (CTA vuelve al dashboard normal) vs solo uno vacío (empty state compacto solo en esa columna).
- **Tests (Vitest):**
  - El primer elemento de cada leaderboard recibe el estilo "top".
  - El modal de una fila muestra exactamente los reportes de `reportsByProduct[id]` / `reportsByProvider[id]`.
  - Los 3 casos de empty state (ninguno, solo productos, solo proveedores) renderizan el mensaje correcto.

---

### 5. `admin/reports-by-product.jsp` → `/admin/reports/by-product/:productId`
- **Ruta React:** `/admin/reports/by-product/:productId`
- **Guard:** ADMIN, con gate adicional de conflicto de interés: `@PreAuthorize("!@productAccessHandler.isOwner(...)")` en el bulk-resolve (un admin dueño del producto reportado no puede resolver en bloque).
- **Componentes:** `PageHeader` (`backHref` a `/admin/reports`), `AdminTabs` (`active="reports"`), `ProductCard` (aside, `noFavorite`), `Select` (resolución bulk), `TextInput` (reason bulk, textarea), `Button`, `AdminReportItem` (lista de reportes, `showProduct={false}`), `Pagination`.
- **Datos / Endpoints:**
  - `GET /products/{id}` — producto + provider.
  - `GET /reports?product={id}&page=` — misma URN que usa el provider en `/my-listings/products/{id}/reports` (payload filtrado por rol; ADMIN ve todo).
  - Resumen (`pendingCount`/`resolvedCount`/`rejectedCount`/`countByReason`/`firstReportedAt`/`lastReportedAt`) — **sin endpoint documentado**, ver `open_questions`.
  - Bulk resolve: **N × `PATCH /reports/{id} {resolution, reason}`** — una llamada por cada reporte `PENDING` de la lista actual (nunca un `PATCH /reports?product=` global, prohibido por R12b).
- **Estado-en-URL:** `page` (paginación de `reportsPage`). Se preserva en un hidden field del form de bulk-resolve para que un error de validación no salte de vuelta a la página 1 (H-51).
- **Formularios:** bulk resolve — `resolution` (`@NotNull @AdminSelectableResolution` — excluye `PROVIDER_DELETED_PRODUCT`), `reason` (`@Size(max=500)`), `confirmed` (`@AssertTrue` — checkbox de confirmación obligatorio). 400 mapea a `resolution`/`reason`/`confirmed`.
- **i18n:** `admin.reports.byProduct.*`, `report.reason.*`, `report.resolution.action.*`.
- **Paridad no obvia:**
  - **Conflicto de interés:** si el admin logueado es el provider del producto, TODOS los campos del bulk-form quedan deshabilitados + banner de advertencia (`admin-callout--warning`). Hoy resuelto server-side vía `<sec:authorize access="@productAccessHandler.isOwner(...)">` en el render; la SPA necesita este dato para deshabilitar el form ANTES de intentar la acción — no hay campo documentado en el DTO de producto para esto. Ver `open_questions`.
  - Bulk-resolve del cliente = loop de N `PATCH` — el front debe tolerar éxito parcial (algún `PATCH` puede fallar con 403/409 si dos admins resuelven a la vez) y refrescar la lista al final mostrando cuántos se resolvieron realmente.
  - Panel de bulk-action se oculta (reemplazado por un callout de éxito) cuando `pendingCount == 0`.
  - Reason-chips de distribución por motivo (`countByReason`) — 6 variantes de color por `ReportReason`.
- **Tests (Vitest):**
  - El bulk-resolve dispara exactamente un `PATCH /reports/{id}` por cada reporte pendiente visible, con el `resolution`/`reason` del form.
  - El checkbox `confirmed` bloquea el submit hasta estar marcado.
  - Cuando `isOwnProduct` es true, ningún input del bulk-form es interactivo.
  - `pendingCount === 0` reemplaza el panel de acción por el callout de éxito.

---

### 6. `admin/report-detail.jsp` → `/admin/reports/:reportId`
- **Ruta React:** `/admin/reports/:reportId`
- **Guard:** ADMIN, con gate adicional: `resolve`/`start-review`/`ask` requieren `!@reportAccessHandler.isProviderOfReport(...)` (conflicto de interés).
- **Componentes:** `PageHeader` (`backHref`), `AdminTabs` (`active="reports"`), `ExpandableText` (comentarios del reporte, pregunta admin, respuesta provider — `lines=5` cada uno), `ProductCard` (aside, `noFavorite`), `Select` (resolución), `TextInput` (reason/question, textarea), `Button`, `ConfirmModal` (ask-question).
- **Datos / Endpoints:**
  - `GET /reports/{id}`.
  - `GET /products/{id}` — preview del producto reportado (puede no existir si fue borrado entre el reporte y ahora; el front debe manejar 404 mostrando el estado "producto no disponible").
  - `PATCH /reports/{id} {resolution, reason}` — resolve.
  - Iniciar revisión: `PATCH /products/{id} {status:"UNDER_REVIEW", reportId}` (el estado es del **producto** — `01 §5 Ola 3`; `ReportStatus` no tiene UNDER_REVIEW).
  - `POST /reports/{id}/conversation {text}` — ask-provider question (sub-recurso `conversation`, `00 §9`).
  - Timeline de historial (`historyActions` — acciones de producto/provider/report acotadas al lifetime de ESTE reporte): **sin endpoint documentado**, ver `open_questions`.
- **Estado-en-URL:** ninguno (pantalla de detalle, sin paginación).
- **Formularios:**
  - Resolve: `resolution` (`@NotNull @AdminSelectableResolution`), `reason` (`@Size(max=500)`).
  - Ask: `question` (`@NotBlank @Size(min=10,max=2000)`).
- **i18n:** `admin.report.detail.*`, `report.status.*`, `report.reason.*`, `report.resolution.*`, `admin.action.type.*`.
- **Paridad no obvia:**
  - Hero de 4 estados computado client-side a partir de `report.status` + `report.product.status` + conflicto-de-interés: `conflict` (admin es provider + report PENDING) → `start` (PENDING + producto no en revisión) → `active` (PENDING + producto `UNDER_REVIEW`, CTA scrollea a `#resolve-section`) → `terminal` (report ya resuelto/rechazado). Sin rama para "PENDING con producto borrado" (no hero).
  - Sección "Ask provider" solo se muestra si `status===PENDING && !adminQuestion && product existe`; sección "Resolve" solo si `status===PENDING`.
  - Conversación es de **una sola pregunta + una sola respuesta** (campos singulares `adminQuestion`/`providerResponse`, no una lista) — contradice la forma de sub-recurso plural que documenta `00 §9` (`GET/POST /reports/{id}/conversation`, "ordenado por timestamp"). Ver `open_questions`.
  - Modal de "preguntar al provider" hace un chequeo de longitud client-side (`≥10` caracteres) antes de mostrar el confirm-modal; si el texto es corto, deja que el submit real dispare la validación server-side (mismo mensaje de error que en el resto del form).
  - Timeline lateral ordenado **más reciente primero**, con la creación del reporte siempre fijada al final.
  - Botones de resolve/ask quedan deshabilitados (no solo escondidos) cuando hay conflicto de interés, con el mismo callout de advertencia repetido en ambas secciones.
- **Tests (Vitest):**
  - La lógica de selección del hero (`start`/`active`/`terminal`/`conflict`/ninguno) para las 5 combinaciones de estado.
  - El botón de "preguntar" no abre el modal de confirmación si el textarea tiene menos de 10 caracteres (deja que el submit real falle con el mensaje del server).
  - `resolve` requiere `resolution` seleccionado antes de habilitar el submit.
  - Cuando hay conflicto de interés, los inputs de resolve/ask están deshabilitados.

---

### 7. `admin/locations.jsp` → `/admin/locations`
- **Ruta React:** `/admin/locations`
- **Guard:** ADMIN
- **Componentes:** `PageHeader`, `AdminTabs` (`active="locations"`), `TextInput` (slug por fila pendiente + cityName/countryRegion/slug del form de alta), `Button`, `EmptyState`.
- **Datos / Endpoints:**
  - `GET /locations?status=PENDING` — pendientes (filtro admin-only; un no-admin no puede pedir este status).
  - `GET /locations` — activas (mismo endpoint público, default = activas).
  - `PATCH /locations/{id} {status:"ACTIVE", slug}` — approve.
  - `PATCH /locations/{id} {status:"REJECTED"}` — reject (sin `slug`).
  - `POST /locations {cityName, countryRegion, slug}` — alta directa por admin. La tabla (01 §5 Ola 3) documenta el `POST /locations {status:PENDING, city, region}` **solo para la solicitud de un usuario común**; para el alta directa del admin no hay body explícito documentado — **asumido**: `{cityName, countryRegion, slug, status:"ACTIVE"}` (mirror del alta hoy en `LocationService.createByAdmin`, que crea la location ya activa). Confirmar con backend antes de fijar el contrato. Nota también el mismatch de nombres: la tabla abrevia `city`/`region`, el form real usa `cityName`/`countryRegion` — usar los nombres reales del form.
- **Estado-en-URL:** ninguno (dos listas completas, sin paginación en esta vista).
- **Formularios:**
  - Approve (por fila): `slug` (`@NotBlank @Size(max=50) @Pattern("([a-z0-9]+(-[a-z0-9]+)*)?")`) → 400 mapea al campo `slug` de ESA fila específica (no a un form global — cada fila pendiente tiene su propio estado de error).
  - Create: `cityName` (`@NotBlank @Size(max=100)`), `countryRegion` (`@NotBlank @Size(max=100)`), `slug` (mismo patrón que approve, `@Size(max=50)`).
- **i18n:** `admin.locations.*`.
- **Paridad no obvia:**
  - El formulario de approve va **embebido en cada fila** de la tabla de pendientes (no un modal ni un form global) — un slug inválido en la fila N solo muestra el error en esa fila, sin afectar las demás.
  - Reject no tiene confirm-modal, es un submit directo.
  - Contador de caracteres inline en el input de slug (`data-char-count`), igual patrón que el textarea de deactivate-user.
  - Locations activas se muestran como grid de tiles (no tabla) con pin + nombre + region + slug con tooltip.
- **Tests (Vitest):**
  - El error de validación de slug en una fila pendiente no afecta el estado de las demás filas.
  - Reject dispara `PATCH` sin confirm-modal previo.
  - El form de alta valida `cityName`/`countryRegion`/`slug` antes de habilitar submit.

---

### 8. `admin/actions.jsp` → `/admin/actions`
- **Ruta React:** `/admin/actions`
- **Guard:** ADMIN
- **Componentes:** `PageHeader`, `AdminTabs` (`active="actions"`), `Select` (actionType), `DateRangePicker` (`calendar.tag`, `filterModes`), `TextInput` (actorQuery), `Button`, `EmptyState`, `Pagination`.
- **Datos / Endpoints** (01 §5 Ola 3):
  - `GET /admin-actions?actionType=&actor=&from=&to=&page=` (Link). ⚠ Mapeo: JSP usa `actorQuery`→`actor`, `fromDate`→`from`, `toDate`→`to`.
- **Estado-en-URL:** `actionType`, `actor`, `from`, `to`, `page`. Mismo patrón "staged chips + Aplicar" (`admin-filters.js` con `calendarId`), cambiar cualquier filtro resetea `page=1`.
- **Formularios:** filtro de fecha `@PastOrPresentDate` + `@ValidDateRange` (`AdminActionFilterDateRangeForm`) — igual que en reports, un rango inválido se descarta silenciosamente (log warning, filtro ignorado, nunca 500); replicar la validación client-side (no futuro, from ≤ to) para evitar el descarte silencioso confuso.
- **i18n:** `admin.actions.*`, `admin.action.type.*`, `admin.actions.target.*`, `admin.action.reason.auto.*`, `common.showMore`/`common.showLess`.
- **Paridad no obvia:**
  - Chip de target (`USER`/`PRODUCT`/`REPORT`) con ícono + i18n distinto por tipo (`admin.actions.target.user/product/report`, con el `targetId` como argumento).
  - Columna "razón": si `a.reason` existe, se clampea a 2 líneas con toggle "ver más/ver menos" que **solo aparece si el texto realmente desborda** (`text.scrollHeight - text.clientHeight > 1`, chequeado con re-chequeo en `window.load` por si una web-font tardía cambia el layout) — en React, usar un `ResizeObserver`/medición post-mount en vez de un chequeo fijo en `useEffect` inicial, para no perder el caso de fuente tardía.
  - Si no hay `reason` (acciones auto-generadas), cae a una clave i18n `admin.action.reason.auto.{actionType}` opcional; si esa key tampoco existe, renderiza un em-dash — no es un error, es un fallback intencional de 2 niveles.
- **Tests (Vitest):**
  - El toggle "ver más" solo se muestra cuando el texto realmente excede el clamp de 2 líneas (mockeando altura de texto).
  - El fallback de razón auto-generada cae al em-dash cuando no hay `reason` ni key de auto-reason.
  - Cambiar el filtro de actionType resetea `page` a 1, preservando `actor`/`from`/`to`.

---

### 9. `my-listings/reports.jsp` → `/my-listings/reports`
- **Ruta React:** `/my-listings/reports`
- **Guard:** USER (provider) — sin `@PreAuthorize` de recurso individual en el listado (el service ya scopea por `loggedUser.getId()`; el JWT resuelve el `providerId` del token, no de un param).
- **Componentes:** `PageHeader`, `EmptyState`, `Button`, `Pagination`.
- **Datos / Endpoints** (01 §5 Ola 3):
  - `GET /reports?awaitingProviderResponse=true&page=` (Link; scoped al provider autenticado).
- **Estado-en-URL:** `page`.
- **Formularios:** ninguno en esta pantalla (solo lectura + navegación a la respuesta).
- **i18n:** `myListings.reports.*`.
- **Paridad no obvia:**
  - Cada card muestra: título de producto (placeholder de ícono, sin imagen real embebida), badge "pendiente", la pregunta del admin truncada por CSS (no `ExpandableText` — es un `<p>` simple sin clamp explícito en esta vista, verificar con el diseño real si conviene clampear), meta "pregunta de · fecha", CTA "responder".
  - Flash de éxito (`providerResponseSentReportId`) tras volver de responder — en la SPA, mostrar el toast inmediatamente tras el 201/200 de `POST /reports/{id}/conversation` en la pantalla 11, sin depender de un redirect+flash.
- **Tests (Vitest):**
  - Empty state se muestra cuando `reports` está vacío.
  - La paginación preserva la ruta base sin filtros adicionales.

---

### 10. `my-listings/product-reports.jsp` → `/my-listings/products/:productId/reports`
- **Ruta React:** `/my-listings/products/:productId/reports`
- **Guard:** owner-self (`@PreAuthorize("@productAccessHandler.isOwner(authentication, #productId)")`)
- **Componentes:** `PageHeader` (`backHref` a `/my-listings`), `ProductCard` (aside, `noFavorite`), `EmptyState`, `Pagination`.
- **Datos / Endpoints:**
  - `GET /products/{id}` — ownership vía `@PreAuthorize`; 404 si no existe.
  - `GET /reports?product={id}&page=` — misma URN que el admin (pantalla 5), payload filtrado por rol: el provider **nunca** ve identidad del reportante, el motivo original del reporte ni los comentarios libres del reportante — solo status, fechas, resolución, y la conversación admin↔provider.
  - Timeline por reporte (`actionsByReportId` — acciones admin batcheadas por múltiples `reportId` en una sola query para evitar N+1): **sin endpoint batch documentado**, ver `open_questions` (mismo gap que en pantalla 6, agravado acá porque son N reportes en una sola página).
- **Estado-en-URL:** `page`.
- **Formularios:** ninguno (solo lectura).
- **i18n:** `myListings.productReports.*`, `report.status.*`, `admin.action.type.*`, `admin.report.detail.conversation.role.*`.
- **Paridad no obvia:**
  - Callout de privacidad ("no vas a ver quién reportó ni por qué") siempre visible arriba de la lista, incluso con lista vacía.
  - Por cada reporte: conversación (si `adminQuestion` existe) + timeline cronológico (submitted → adminQuestion → providerResponse → acciones admin, en ese orden — al revés del orden "más reciente primero" de la pantalla 6, que es newest-first; acá es **oldest-first** para que la resolución cierre la línea de tiempo visualmente).
  - CTA "responder" solo aparece si `status===PENDING && adminQuestion existe && !providerResponse` — navega a la pantalla 11.
- **Tests (Vitest):**
  - El timeline se ordena cronológicamente (oldest-first), a diferencia de la vista admin.
  - El CTA "responder" solo se muestra bajo las 3 condiciones exactas (`PENDING` + pregunta + sin respuesta).
  - El callout de privacidad se renderiza siempre, incluso con `reports` vacío.

---

### 11. `my-listings/report-respond.jsp` → `/my-listings/reports/:reportId`
- **Ruta React:** `/my-listings/reports/:reportId`
- **Guard:** owner (`@PreAuthorize("@reportAccessHandler.isProviderOfReport(authentication, #reportId)")`, tanto en GET como en el submit)
- **Componentes:** `PageHeader` (`backHref` a `/my-listings/reports`), `ProductCard` (aside), `TextInput` (response, textarea), `Button`, `ConfirmModal`.
- **Datos / Endpoints:**
  - `GET /reports/{id}` — payload scoped a provider (solo pregunta del admin + producto, sin reporter/reason/comments).
  - `GET /products/{id}` — preview del producto reportado (puede faltar si fue borrado).
  - `POST /reports/{id}/conversation {text: response}` — submit de la respuesta (sub-recurso `conversation`, `00 §9`).
- **Estado-en-URL:** ninguno.
- **Formularios:** `response` (`@NotBlank @Size(min=10,max=2000)`) → 400 mapea a `response`.
- **i18n:** `myListings.report.respond.*`, `admin.report.detail.conversation.role.*`, `validation.report.respond.alreadyDone`.
- **Paridad no obvia:**
  - Confirm-modal client-side gatea el submit solo si el textarea ya tiene ≥10 caracteres (igual patrón que la pantalla 6); si no, deja que el submit real dispare el error de validación estándar.
  - **Conflicto 409:** si el reporte ya fue respondido o resuelto entre que el provider abrió la pantalla y submitea (`ConflictException`, hoy capturado por `ReportControllerAdvice` con un redirect + flash `respondConflict`), en la SPA esto es un `409` de `ConflictExceptionMapper` sobre el `POST /reports/{id}/conversation` — mostrar el mismo callout de advertencia (`admin.report.detail.conflict` + `validation.report.respond.alreadyDone`) **inline, sin navegar**, en vez de redirigir.
  - Sidebar sin datos del reportante (a diferencia de la vista admin de detalle) — solo el producto.
- **Tests (Vitest):**
  - El botón "responder" no abre el confirm-modal si el textarea tiene menos de 10 caracteres.
  - Un `409` de la API muestra el callout de conflicto sin navegar fuera de la pantalla.
  - Un submit exitoso (`201`/`200`) navega de vuelta a `/my-listings/reports` con un toast de éxito.

---

## Notas transversales de la vertical

- **`AdminTabs`** y el NUEVO **`ReportsSubTabs`** resuelven el tab activo por una prop explícita (`active`), no por comparación de URL actual como hace `Navbar` — mantener esa asimetría al portar (cada pantalla admin pasa su propio `active` a mano, no hay auto-detección de ruta).
- **Patrón "filtros con Aplicar diferido"** (`admin-filters.js` / `window.initAdminFilters`) se repite en 3 pantallas (`products`, `reports`, `actions`): remover un chip de filtro NO dispara un fetch inmediato, solo limpia el input correspondiente y marca "cambios pendientes" hasta que se aprieta "Aplicar". Portar como un único hook (`useDeferredFilters` o similar) reusado en las 3 pantallas, no reimplementado 3 veces.
- **Avatares/covers por mapa precomputado** (`profilePictureByUserId`, `coverImageByProductId`) aparece en `users` (solo `profilePictureByUserId`, vía `buildUsersView`) y en `reports`/`reports-repeated` (ambos mapas, vía `listReports`/`listRepeatedReports`) — confirma que el DTO de `Report`/`User`/`Product` debe traer el id de imagen ya resuelto (no requiere que el front arme el mapa a mano vía N llamadas). `report-detail` (`buildReportDetailView`) NO usa estos mapas: agrega `reportedProduct` directo y la vista no los referencia — verificado, no aplica al DTO de detalle.
- **Toasts vs flash+redirect:** todo flujo `POST`/`PATCH` seguido hoy de `redirect + RedirectAttributes.addFlashAttribute(...)` se vuelve, en la SPA, un toast disparado directamente sobre la respuesta 2xx — no hay necesidad de replicar el patrón PRG (post-redirect-get) del lado cliente.

---

## Open questions (no resueltas — para el overseer)

1. **Invite admin (pantalla 1):** la tabla reconciliada (01 §5 Ola 0) describe dos ramas — `PATCH /users/{id} {role:"ADMIN"}` si el email ya existe, `POST /users {email, role:"ADMIN"}` si no — pero el formulario de invitación solo tiene el `email` como input; el cliente no conoce el `id` del usuario existente de antemano. Falta especificar si (a) la SPA hace un `GET /users?search=<email>` previo para resolver el id antes de decidir la rama, o (b) un único `POST /users {email, role:"ADMIN"}` debe resolver ambas ramas server-side (mirror del `UserServiceImpl.inviteAdmin` actual, que hoy devuelve `PROMOTED`/`INVITED`/`ALREADY_ADMIN`).
2. **`ProductReportSummary` (pantalla 5):** `pendingCount`/`resolvedCount`/`rejectedCount`/`countByReason`/`firstReportedAt`/`lastReportedAt` no tienen endpoint documentado en `01`/`00`. ¿Viaja embebido en la respuesta de `GET /reports?product={id}` (metadata adicional) o requiere un endpoint de agregación nuevo?
3. **Timeline de reporte (pantallas 6 y 10):** `adminActionService.findReportTimeline(...)` (acotado al lifetime de un reporte, mezclando acciones de producto/provider/report) y `adminActionService.findByTargets(REPORT, reportIds)` (batch para N reportes en una página) no tienen equivalente en la tabla de `GET /admin-actions?actionType=&actor=&from=&to=&page=` (que filtra por tipo/actor/fecha global, no por `targetId`/lote de ids ni por lifetime de un reporte). Confirmar si hace falta un query param `targetId=`/`targetIds=` sobre `GET /admin-actions`, o un sub-recurso dedicado.
4. **Conflicto de interés como dato consumible (pantallas 5 y 6):** hoy `isOwnProduct`/`isOwnReportedProduct` se resuelven server-side en el render vía `<sec:authorize access="@productAccessHandler.isOwner(...)">` / `@reportAccessHandler.isProviderOfReport(...)`. La SPA necesita este booleano ANTES de intentar la acción (para deshabilitar los forms), pero no hay campo documentado en `ProductDto`/`ReportDto` que lo exponga. ¿Se agrega como campo del DTO (ej. `isOwnResource`) o el front debe inferirlo comparando `product.providerId` con el `userId` del JWT decodificado client-side?
5. **`GET /reports?groupBy=provider` (pantalla 4):** la tabla solo documenta `?groupBy=product`; el leaderboard de proveedores repetidos (`repeatedProviders`/`reportsByProvider`) no tiene endpoint equivalente documentado. ¿Se espera el mismo query param con otro valor, o un endpoint separado?
6. **Modelo de conversación singular vs. sub-recurso plural (pantalla 6):** el dominio actual de `Report` tiene una sola pregunta admin + una sola respuesta provider (campos singulares). `00 §9` documenta `/reports/{id}/conversation` como una lista ordenada por timestamp ("ida y vuelta"). ¿El backend migra a una lista real de mensajes en esta migración, o `GET /reports/{id}/conversation` simplemente devuelve un array de 0-2 elementos que refleja los mismos dos campos de hoy?
7. **Body exacto de `POST /locations` para alta directa de admin (pantalla 7):** la tabla solo documenta el `POST /locations {status:PENDING, city, region}` para la solicitud de un usuario común; el alta directa del admin (`LocationService.createByAdmin`, hoy crea la location ya `ACTIVE` con `slug` explícito) no tiene fila propia. Asumido `{cityName, countryRegion, slug, status:"ACTIVE"}` — confirmar antes de fijar el contrato del formulario de alta.
8. **Campo `reason` en `PATCH /users/{id}` de deactivate (pantalla 1):** la tabla solo documenta `{enabled}` como body; el `reason` opcional (`DeactivateUserForm.reason`, ≤500 chars) que hoy se persiste junto con la desactivación no tiene lugar confirmado en el contrato — asumido que viaja en el mismo `PATCH`.
