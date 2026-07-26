# 7. Admin y moderación

> 🏠 [Índice del dossier](../DEMO_DOSSIER.md) · 📂 [Archivos referenciados](archivos-referenciados.md) · 🧩 [Parte A — Hibernate/JPA](00-hibernate-jpa.md). Citas como `Archivo.java:línea`.

## Panel de usuarios admin
**Endpoints / capas:** `AdminController` (`/admin/users**`) → `UserService` → `UserJpaDao` + `AdminActionService` (audit) + `EmailService`.

**Qué pasa en el back:**
- `GET /admin/users`: `searchPaginated` + `findAdminUserIds()` + `findProfilePictureIdsByUserIds(...)` (avatares en bloque, no N+1).
- **Desactivar/Reactivar/Promote/Demote** con guards: no auto-desactivarse (403), no re-desactivar (409), no promover disabled (409), self-demote (409), **last-admin** (409, cuenta admins vía `findIdsByRole(ADMIN)`). Cada uno loguea `AdminAction`.
- **Reset forzado:** `passwordResetService.adminTriggerReset(...)` (el admin nunca ve la password). **Invitar admin:** devuelve enum `AdminInviteResult`.

**Hibernate / JPA:**
- **Búsqueda paginada con patrón 1+1** (`UserJpaDao.searchPaginated`): COUNT + native `SELECT id ... LIMIT/OFFSET` + fetch por `id IN`. Clampea page fuera de rango.
- **Escape de `LIKE`** vía `LikeEscaper.containsPattern` + `ESCAPE '\'`.

**Preguntas anticipadas:**
- *¿Cómo evitás el N+1 de avatares?* `findProfilePictureIdsByUserIds(userIds)` en una query, el JSP lo lee de un `Map`.
- *¿Dónde está "no dejar el sistema sin admins"?* En el service (`demoteFromAdmin`), 409.
- *Self-demote, ¿403 o 409?* 409: el actor SÍ es admin (no es fallo de auth), es conflicto de estado.
- *¿El reset lo dispara el admin con la password en mano?* No: dispara el flujo de token por mail.

## Sistema de reports
**Endpoints / capas:** alta `ReportController`; moderación `AdminController`; provider `MyListingsReportsController`/`MyListingsProductReportsController`. `ReportService`/`ReportJpaDao`.

**Qué pasa en el back:**
- **Alta:** `@PreAuthorize("!@productAccessHandler.isOwner(...)")` impide auto-reportarse; `@ReportReasonRequired`. Se permite reportar varias veces (UNIQUE quitada en V46).
- **Listado filtrado:** `ReportCriteria` (status/reason/fechas/productQuery/reporterQuery); enums inválidos ignorados; se exponen solo nombres de enum validados (evita `NoSuchMessageException`).
- **Resolución individual y bulk:** `bulkResolveProductReports` toma **lock pesimista** sobre el producto antes de leer los PENDING; aplica el action terminal una vez; un mail por reporter único.
- **Back-and-forth** (1 ronda): `askProviderForInfo`/`respondToAdmin` con guards → 409.
- **Pausa `UNDER_REVIEW`:** `adminStartReview` deriva el producto **del report** (anti-IDOR), snapshot `status_before_review`.
- **Auto-conclusión al borrar producto:** `concludeReportsOnProductDeletion` (V51).

**Hibernate / JPA:**
- **`findByCriteria` 1+1 + filtros dinámicos** (`WHERE 1=1` + condiciones con `ParamMap`), query 3 con `JOIN FETCH r.product JOIN FETCH p.provider JOIN FETCH r.reporter`.
- **`LIKE` parentizado y escapado**; cada filtro es su propio `AND`.
- **Lock pesimista** en bulk (`SELECT ... FOR UPDATE`).
- **`@Lazy ReportService` en `ProductServiceImpl`** rompe el ciclo de beans.
- Agregaciones `GROUP BY ... HAVING COUNT(r) >= :min` (conteo en SQL, no `.size()`).

**Preguntas anticipadas:**
- *¿Por qué 1+1 y no `JOIN FETCH` con `setMaxResults`?* `JOIN FETCH`+paginación trae la colección entera y pagina in-process.
- *¿Cómo serializás dos admins resolviendo el mismo producto?* Lock pesimista; el segundo termina con 409.
- *¿No tenés un ciclo `ProductService ↔ ReportService`?* Sí, lo rompo con `@Lazy`.
- *¿El admin puede poner UNDER_REVIEW un producto cualquiera?* No: `adminStartReview` deriva el producto del report (anti-IDOR).

## Entidad `Report`
- Constructor de negocio arranca en `PENDING`; métodos de dominio `resolve`/`reject`/`markTerminal`/`askProviderForInfo`/`recordProviderResponse`.
- FKs como **entidades** (`@ManyToOne(LAZY)` product/reporter/resolvedBy/adminQuestionBy), `@Enumerated(STRING)` en reason/status/resolution.

**Preguntas anticipadas:**
- *¿Por qué métodos de dominio?* El caller expresa la transición; la superficie de mutación queda en el service.
- *¿Por qué `EnumType.STRING`?* Estabilidad: agregar un valor no corrompe filas viejas.
- *¿`markTerminal` y `resolve` no es duplicación?* No: `resolve` cascadea action + notifica; `markTerminal` solo flipea el estado para el loop bulk.

## Audit log (`AdminAction`)
- `log(...)` crea la fila con `em.getReference(User.class, adminUserId)`. Filtros `/admin/actions` (`AdminActionCriteria`).
- **Timeline por report** (`findReportTimeline`): junta actions del report + los del producto/provider dentro de la ventana de vida del report.
- **`findByTargets`** (provider product-reports): 1 query `WHERE targetId IN (:ids)` + group in-memory, `JOIN FETCH a.adminUser` — evita N+1.

**Hibernate / JPA:**
- **`findByCriteria` 1+1 con `JOIN FETCH a.adminUser`**.
- `targetId` es `Long` plano **a propósito** (polimórfico: apunta a report/product/user según `target_type`).

**Preguntas anticipadas:**
- *¿Por qué `targetId` es `Long` y no una entidad?* Puntero polimórfico (`target_type` define la tabla).
- *¿N+1 al traer el timeline de cada report?* No: `findByTargets` con `targetId IN (:ids)` en una query.
- *¿El provider ve quién lo reportó?* No: solo status/fechas/resolución.

## Locations dinámicas
**Endpoints / capas:** `RequestLocationController`/`AdminLocationController` → `LocationService`/`LocationJpaDao`.

**Qué pasa en el back:**
- **Request:** `createPending` con `em.getReference(User.class, requesterId)`; estado `PENDING`.
- **Approve:** carga con `findByIdWithRequester` (JOIN FETCH), **rechaza si no PENDING → 409**, `location.approve(slug)` → ACTIVE, **activa los productos `PENDING_LOCATION`** que esperaban esa location, mail al requester en su locale.

**Hibernate / JPA:**
- **`findByIdWithRequester` = `LEFT JOIN FETCH l.requester`** (lee el requester sin lazy-load fuera de sesión; `LEFT` porque las ACTIVE creadas por admin tienen `requester=null`).
- **`findByStatus` también `LEFT JOIN FETCH l.requester`** (panel de moderación sin N+1; sin `DISTINCT` porque requester es to-one).
- `existsByStatus` usa `SELECT 1 ... setMaxResults(1)` en vez de `COUNT`.

**Preguntas anticipadas:**
- *¿Por qué `findByIdWithRequester`?* Para leer `requester.name` en `approve/reject` sin `LazyInitializationException`.
- *¿Dos admins aprueban la misma location?* El segundo encuentra status ≠ PENDING → 409.
- *¿`LEFT` o `INNER` JOIN FETCH?* `LEFT`: las creadas por admin no tienen requester.
- *¿Aprobar qué efecto colateral tiene?* Activa los productos en `PENDING_LOCATION` que esperaban esa location.

## Seguridad del área admin
- **`/admin/** → hasRole("ADMIN")`** declarado **antes** del catch-all (first-match-wins). Los endpoints admin **NO duplican `@PreAuthorize`** (una sola casa por endpoint).
- Per-resource ownership donde el actor NO es admin sí usa `@PreAuthorize` + access-handler (alta de report, provider responde, provider ve sus reports).
- `ReportAccessHandler` responde una **query** booleana; la **decisión** la toma `@PreAuthorize`. 403 vs 404: handler devuelve `false` ante inexistente → 403 (no leak de existencia).

**Preguntas anticipadas:**
- *¿Por qué `/admin/**` no tiene `@PreAuthorize` además del matcher?* Una sola casa por endpoint; gatearlo dos veces es antipattern.
- *¿Por qué el access-handler devuelve boolean y no tira `ForbiddenException`?* Responde un hecho; la autorización la decide `@PreAuthorize`. Tirar 403 desde el service sería violación de capas.
- *¿CSRF no está deshabilitado?* Sí, deliberado, patrón de la cátedra (`docs/security.md`); no es finding.
