# Vertical Audit — MODERATION / ADMIN slice
Branch `main` · commit `38f6d5f` · 2026-05-24

## Scope reviewed
- `webapp/.../controller/AdminController.java`
- `webapp/.../controller/AdminLocationController.java`
- `webapp/.../controller/ReportController.java`
- `webapp/.../controller/RequestLocationController.java`
- Forms: `InviteAdminForm`, `DeactivateUserForm`, `ReportProductForm`, `ResolveReportForm`, `CreateLocationForm`, `ApproveLocationForm`, `RequestLocationForm`
- Services: `AdminBootstrap`, `ReportServiceImpl`, `LocationServiceImpl`, `AdminActionServiceImpl`, `UserServiceImpl` (admin-related sections)
- Service contracts: `ReportService`, `LocationService`, `AdminActionService`, `AdminInviteResult`
- Persistence: `ReportJpaDao`, `LocationJpaDao`, `AdminActionJpaDao`, `UserJpaDao` (createInvitedAdmin / markVerified / findEnabledByRole)
- Models: `Report`, `AdminAction`, `Location`, enums (`ReportReason`, `ReportStatus`, `ReportResolution`, `AdminActionType`, `AdminActionTargetType`, `LocationStatus`)
- Views: `admin/users.jsp`, `admin/locations.jsp`, `admin/products.jsp`, `admin/reports.jsp`, `admin/reports-repeated.jsp`, `admin/report-detail.jsp`, `admin/actions.jsp`
- Tags: `admin-tabs.tag`, `admin-reports-list-modal.tag`
- Migrations: V18, V19, V24, V25, V26, V29, V30
- Auth wiring: `WebAuthConfig`, `AuthUser`, `UserDetailsService`, `LoginController`

---

## HALLAZGOS

### C-1 — SEVERIDAD CRÍTICA — Escalación de privilegios por hijack del invite-admin stub user
**Tipo:** S (Seguridad / Privilege escalation)

**Justificación.** `UserService.inviteAdmin` (UserServiceImpl:407-432) llama a `userDao.createInvitedAdmin(email)` que persiste un user con `role=ADMIN`, `password=null`, `verified=false` (`UserJpaDao:44-55`). El email queda libre para ser tomado por cualquier visitante anónimo:

1. Atacante hace `POST /register` con el email del invitee + su propia contraseña.
2. `UserServiceImpl.registerOrLinkGuest` (línea 213-244) encuentra el user existente → ejecuta `completeGuestRegistration(user.getId(), trimmedName, trimmedSurname, rawPassword)` (línea 241), que setea name/surname/password DEL ATACANTE.
3. Inmediatamente después (línea 242) llama `userDao.markVerified(user.getId())` → `verified=true`.
4. `LoginController.register` (línea 80) chequea `user.isVerified()` → true → **salta el envío de mail de verificación** y llama `AuthSupport.autoLogin(...)`.
5. El atacante queda auto-logueado como `ROLE_ADMIN` sin haber tenido nunca acceso al inbox del invitee.

El único guardarraíl en el flujo "guest claim" original era `IdentityConflictException` cuando el nombre del stub diferia — pero los stubs de admin se crean con `name=""` y `surname=""` (UserJpaDao:46-47), así que **cualquier nombre coincide** con la rama "no nameDiffers → completeGuestRegistration → markVerified".

**Impacto.** Privilege escalation total: anyone que conozca/adivine el mail invitado obtiene un admin verified. La ventana de explotación es desde `inviteAdmin` hasta que el invitee real logre completar registro. Borrar el feature de "invitar a nuevos emails" no alcanza — el daño actual está en producción si el feature se usó alguna vez.

**Remediación.** Cualquiera de estas (combinables):
- Que `createInvitedAdmin` cree el user con `role=USER` y registre la promoción para aplicar SÓLO después de que el invitee verifique su email (vía verification token sin clave de admin).
- Que el flujo `registerOrLinkGuest` detecte `role=ADMIN` en el stub y NO llame `markVerified` automáticamente; en su lugar, mantenga verified=false y dispare `EmailVerificationService.issueToken(...)`.
- Adicionalmente, gating `inviteAdmin` para usuarios YA REGISTRADOS solamente (sin crear stubs); para emails nuevos, mostrar al admin "primero el usuario debe registrarse".

**Archivos relevantes.**
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/persistence/src/main/java/ar/edu/itba/paw/persistence/UserJpaDao.java:44-55`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/services/src/main/java/ar/edu/itba/paw/services/UserServiceImpl.java:213-245`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/webapp/src/main/java/ar/edu/itba/paw/webapp/controller/LoginController.java:66-90`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/services/src/main/java/ar/edu/itba/paw/services/UserServiceImpl.java:407-432`

---

### S-2 — SEVERIDAD ALTA — Productos de usuarios desactivados siguen siendo públicos
**Tipo:** S (Seguridad / Data exposure) — viola contrato de moderación.

**Justificación.** El plan de moderación dice "no exponer datos de deactivated users en catálogo/búsqueda/reviews públicas". Sin embargo:
- `ProductJpaDao.buildWhereClause` (ProductJpaDao:250-280) filtra **solo por `p.status = ACTIVE`** — no incluye `p.provider.enabled = TRUE`.
- `ProductJpaDao.findById` y `getProductById` no chequean `provider.enabled`.
- Ningún DAO o service desactiva los productos cuando un usuario es deactivated (`UserServiceImpl.deactivateUser` solo modifica columnas en `users`, no toca `products.status`).
- Las reservas existentes, reviews públicas y el catálogo siguen mostrando el provider deactivated.

**Impacto.** Un proveedor que el admin desactivó por mala conducta sigue capturando ventas y exposición pública. Su nombre/email/etiqueta de provider sigue apareciendo en producto, reviews, mails de confirmación, etc. La moderación es cosmética.

**Remediación.**
- Decidir el contrato: ¿`deactivateUser` debe cascade-pause-toda-su-publicación o solo bloquear su login? Lo mínimo razonable es que el catálogo público filtre por `JOIN users provider ... WHERE provider.enabled = TRUE`.
- Agregar la cláusula en `ProductJpaDao.buildWhereClause` y todos los `findById`/`findEffectivePrice` que devuelven productos a usuarios anónimos.
- Audit-trail: mostrar al admin (en la UI de products tab) un estado visual cuando el provider está deactivated.

**Archivos relevantes.**
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/persistence/src/main/java/ar/edu/itba/paw/persistence/ProductJpaDao.java:250-280`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/services/src/main/java/ar/edu/itba/paw/services/UserServiceImpl.java:357-383`

---

### S-3 — SEVERIDAD ALTA — DisabledException ⇒ "unverified" UI message (confusing & misleading)
**Tipo:** S / UX-Sec

**Justificación.** `WebAuthConfig.loginFailureHandler` mapea `DisabledException` → `/login?error=unverified` (línea 160-161). Spring Security lanza `DisabledException` cuando `UserDetails.isEnabled()` es false. En `AuthUser:16`, `enabled = isVerified() && isEnabled()` — es decir, una sola excepción cubre dos escenarios distintos:
1. Usuario no verificó email.
2. Usuario fue **deactivated por un admin** (`users.enabled=false`).

La UI muestra "tu cuenta no está verificada" en ambos casos, y el JSP `auth/login.jsp` ofrece un link de "reenviar verificación". Un usuario deactivated que sigue las indicaciones puede pedir un mail de verificación; `EmailVerificationServiceImpl.confirm` llama `markVerified` que no toca `enabled`, así que técnicamente no recupera login — pero el flujo es confuso y filtra información (un atacante puede distinguir "deactivated" vs "never registered" vs "registered-not-verified" por el mensaje).

**Remediación.**
- Distinguir `DisabledException` vs `LockedException` (o usar el bit `accountNonLocked` para users deactivated y dejar `enabled` solo para "no verificado").
- Mostrar en login un mensaje genérico ("no podemos autenticarte"), o uno específico ("tu cuenta fue desactivada por un administrador") que aparezca SÓLO en el caso correspondiente.

**Archivos relevantes.**
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebAuthConfig.java:158-165`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/webapp/src/main/java/ar/edu/itba/paw/webapp/auth/AuthUser.java:12-19`

---

### M-4 — SEVERIDAD MEDIA — Reportes duplicados (spam de moderación) no se previenen
**Tipo:** M (Moderación / Abuse)

**Justificación.** `ReportServiceImpl.submitReport` (líneas 61-114) valida:
- reporterUserId != null
- productId existe
- reporter != provider

No valida si el `reporter` YA reportó ese mismo producto. No hay `UNIQUE (product_id, reporter_user_id, status='PENDING')` en `V26__create_reports_table.sql`. Un user puede flood-attack el panel admin con N reportes contra el mismo producto, y los conteos en `findProductReportCounts` y `findProviderReportCounts` quedan inflados (la query del DAO ReportJpaDao:158-166 hace `COUNT(r)` sin distinct por reporter, así que la pestaña "Repeated reports" cuenta repeticiones del mismo reporter).

**Impacto.** El admin ve un producto "reportado 50 veces" cuando en realidad fue 50 reports del mismo user. Falso positivo de moderación. Además, cualquier user puede armar un denial-of-attention contra un competitor para colapsar el dashboard admin.

**Remediación.**
- DAO: agregar `UNIQUE (product_id, reporter_user_id)` o bien tolerar duplicados pero hacer `COUNT(DISTINCT reporter_user_id)` en las queries de reincidencia.
- Service: en `submitReport`, chequear si ya hay un report PENDING de ese reporter sobre ese producto; si sí, throw `ConflictException` (o silenciosamente devolver el existente).

**Archivos relevantes.**
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/services/src/main/java/ar/edu/itba/paw/services/ReportServiceImpl.java:61-114`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/persistence/src/main/resources/db/migration/V26__create_reports_table.sql`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/persistence/src/main/java/ar/edu/itba/paw/persistence/ReportJpaDao.java:158-227`

---

### M-5 — SEVERIDAD MEDIA — Audit log incompleto: location create/approve/reject NO se registran
**Tipo:** M (Auditoría / Compliance)

**Justificación.** `LocationServiceImpl.createByAdmin`, `approve`, `reject` solo escriben al logger SLF4J (`LOGGER.info`). No invocan `adminActionService.log(...)`.
Más grave: aunque el código quisiera hacerlo, **no podría**: el CHECK CONSTRAINT en V25 limita `target_type IN ('USER', 'PRODUCT', 'REPORT')` y el enum `AdminActionTargetType` no incluye `LOCATION`. Tampoco hay valores `AdminActionType` para `LOCATION_APPROVED`/`LOCATION_REJECTED`/`LOCATION_CREATED`.

**Impacto.** El audit log (`/admin/actions`) es incompleto: una acción admin importante (curar el catálogo de ciudades) queda fuera del registro persistente. No hay forma de auditar "quién aprobó la ciudad X".

**Remediación.**
- Migración Flyway que extiende los CHECKs de `admin_actions` para incluir `LOCATION` y los action types correspondientes.
- Enum `AdminActionTargetType` agrega `LOCATION`; enum `AdminActionType` agrega `LOCATION_APPROVED`, `LOCATION_REJECTED`, `LOCATION_CREATED_BY_ADMIN`.
- Service calls `adminActionService.log(...)` en cada path admin de `LocationServiceImpl`.
- Schema test `persistence/src/test/resources/schema.sql` actualizado para mantener parity (regla `docs/setup.md`).

**Archivos relevantes.**
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/services/src/main/java/ar/edu/itba/paw/services/LocationServiceImpl.java:52-102`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/persistence/src/main/resources/db/migration/V25__create_admin_actions_table.sql`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/models/src/main/java/ar/edu/itba/paw/models/enums/AdminActionTargetType.java`

---

### M-6 — SEVERIDAD MEDIA — Locations: sin uniqueness por (name, country_region); sin validación de reserved slugs
**Tipo:** M (Data integrity / UX)

**Justificación.**
- V29/V30 solo declaran `UNIQUE (slug)`. Dos `Location` con `name='Bariloche'` (case-sensitive) pueden convivir si tienen slugs distintos (`bariloche` y `bariloche-2`). Pueden ser dos PENDING o uno ACTIVE y otro PENDING, etc. La UX del admin muestra duplicados visualmente idénticos.
- No hay normalización de `name`/`countryRegion` (trim sí, lowercase no). `Bariloche` y `BARILOCHE` son distintos.
- `CreateLocationForm.slug` y `ApproveLocationForm.slug` aceptan el regex `([a-z0-9]+(-[a-z0-9]+)*)?` (también el vacío — `NotBlank` lo bloquea pero igualmente el regex tolera). No hay lista negra: `admin`, `login`, `api`, `well-known`, `static`, `assets`, `error` son válidos. Si en el futuro se usa slug para construir paths de UI, abre door para path-collision con rutas reservadas.

**Remediación.**
- DB: `UNIQUE (LOWER(name), LOWER(country_region))` o índice funcional.
- Validator custom `@UniqueLocationName` que llame al service.
- Lista de slugs reservados en `CreateLocationForm`/`ApproveLocationForm` via custom validator.

**Archivos relevantes.**
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/persistence/src/main/resources/db/migration/V29__dynamic_locations.sql`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/persistence/src/main/resources/db/migration/V30__add_location_slug.sql`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/webapp/src/main/java/ar/edu/itba/paw/webapp/form/CreateLocationForm.java`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/services/src/main/java/ar/edu/itba/paw/services/LocationServiceImpl.java:51-58`

---

### A-7 — SEVERIDAD ALTA — Defense in depth: services admin NO verifican rol del actor
**Tipo:** S (Defense in depth) — regla "Single source of truth" del `docs/security.md`.

**Justificación.** Los métodos `UserService.promoteToAdmin`, `demoteFromAdmin`, `deactivateUser`, `reactivateUser`, `inviteAdmin`, `ProductService.adminForcePause`, `adminForceResume`, `adminForceDelete`, `ReportService.resolveReport`, `rejectReport`, `LocationService.approve`, `reject`, `createByAdmin` reciben un `actorAdminId`/`actorUserId` y **confían sin verificar** que ese ID corresponde a un user con `role=ADMIN`. La comprobación está sólo en el matcher `/admin/**` de `WebAuthConfig`. Un comentario en `ProductServiceImpl.adminForceDelete:286-287` lo asume explícitamente ("Ownership intentionally NOT checked: this method is reachable only from /admin/** endpoints").

`ProductServiceImpl.adminForcePause` no chequea ni rol ni ownership; cualquier user que pueda invocar el método (por ej., desde código que evolucione mañana — un job, un API REST nuevo, una llamada interna) podría pausar productos arbitrarios pasando un `actorUserId` legítimo.

`AdminBootstrap` (línea 40) llama `userService.promoteToAdmin(0L, user.getId())` — el `actorUserId=0L` no existe en `users`. El service confía y registra una `AdminAction` con `admin_user_id=0`. Más importante: el patrón "passing 0L for 'system' actor" sería un bypass si algún path no-admin lograra invocar `promoteToAdmin(0L, ...)`.

Este es el mismo error que `docs/anti-patterns.md` señala como "error conceptual grave" en otras features ("Validación de ownership manual en controllers"), pero al revés: aquí la ACL vive 100% en el matcher web, y el service confía. La proyección al sprint 2 con APIs/JSON cambia el modelo de amenaza — el service será reusable por una API REST que tal vez no esté gated por `hasRole("ADMIN")`.

**Remediación.**
- `@PreAuthorize("hasRole('ADMIN')")` en los métodos admin-only de `UserService`, `ProductService` (adminForce*), `ReportService`, `LocationService`. Ya hay `@EnableMethodSecurity` en `WebAuthConfig:37`, así que el infra está listo.
- En `AdminBootstrap.promoteIfConfigured`, crear un método dedicado `bootstrapPromote(targetUserId)` que NO requiera actor; documentarlo y restringirlo (`@SuppressFBWarnings`/`package-private` accesible solo desde el bootstrap).

**Archivos relevantes.**
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java:283-336`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/services/src/main/java/ar/edu/itba/paw/services/UserServiceImpl.java:290-432`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/services/src/main/java/ar/edu/itba/paw/services/AdminBootstrap.java:40-41`

---

### V-8 — SEVERIDAD MEDIA — Posible XSS atributo via `<spring:message arguments="${u.email}" var="...">`
**Tipo:** V (Vista / XSS)

**Justificación.** En `admin/users.jsp:260-261`:
```jsp
<spring:message code="admin.users.avatar.alt" arguments="${u.email}" var="userAvatarAlt"/>
<img src="${userAvatarUrl}" alt="${userAvatarAlt}" class="admin-user-avatar__img"/>
```
`<spring:message>` con `arguments=` resuelve el mensaje vía `MessageFormat` (Java) y guarda el resultado en `userAvatarAlt`. **No** HTML-escapa la salida. Luego `alt="${userAvatarAlt}"` interpola RAW dentro de un atributo HTML.

Por defecto el email de usuario tiene formato `local@domain.tld` (caracteres seguros), pero la columna `email` no rechaza `"`, `<`, `>` ni `'` ni nada que escapen el atributo. Un atacante que registre el email `x" onload="alert(1)" "@evil.com` (técnicamente válido por RFC 5322 dentro de quoted-local-part — no sé si el form actual lo permite) puede romper el `alt=`.

Mismo patrón se repite en `admin/users.jsp:404-412` (template para modal intro con `arguments="__USERID__"` — aquí el placeholder es seguro, pero el patrón de "build via spring:message y luego usar raw" es una mina futura).

Y en `admin/reports.jsp:168-181`: `<spring:message arguments="${chipStatusVal}" var="chipStatus"/>`, después `<c:out value="${chipStatus}"/>` — aquí SÍ se escapa.

**Remediación.**
- En `users.jsp:261` envolver con `<c:out>`: `alt="<c:out value='${userAvatarAlt}'/>"`.
- Auditar el resto de los `<spring:message ... var="x"/>` que luego se inyectan crudos en atributos HTML.

**Archivos relevantes.**
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/webapp/src/main/webapp/WEB-INF/views/admin/users.jsp:260-261, 411-412`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/webapp/src/main/webapp/WEB-INF/views/admin/locations.jsp:212-213`

---

### V-9 — SEVERIDAD BAJA — JS template interpolation: `<c:out>` no JS-escapa
**Tipo:** V (Vista / Defense in depth)

**Justificación.** `admin/users.jsp:411-412`:
```jsp
var baseUrl = '<c:out value="${deactivateBaseUrl}"/>';
var introTemplate = '<c:out value="${deactivateIntroTemplate}" escapeXml="true"/>';
```
`<c:out>` escapea `<`, `>`, `&`, `"`, `'` pero `'` se transforma en `&#039;`, lo cual dentro de un string literal JavaScript no se interpreta. Sin embargo `</` en el contenido sí cierra el `<script>` (HTML parser corre antes que JS), y si el i18n template incluye `</script>`, rompe la página.

Hoy el contenido viene de `<c:url>` o de un mensaje i18n controlado por el equipo, así que el riesgo práctico es nulo. Pero el patrón es frágil: si mañana el template aceptara un argumento user-controlado, podría desencadenar XSS.

**Remediación.** Mover los valores a `data-*` atributos del DOM y leerlos en JS con `getAttribute`. Patrón ya usado en `admin/products.jsp` (con `onclick="window.adminConfirmPauseProduct(${p.id})"` — TIENE problema similar: `${p.id}` se interpola raw en JS, pero el id es un Long generado por la BD, así que el riesgo concreto es nulo, pero el patrón es vulnerable a regresiones).

**Archivos relevantes.**
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/webapp/src/main/webapp/WEB-INF/views/admin/users.jsp:405-421`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/webapp/src/main/webapp/WEB-INF/views/admin/products.jsp:162-168`

---

### A-10 — SEVERIDAD ALTA — `AdminController.reportDetail` mete lógica de orquestación que debería estar en service
**Tipo:** A (Arquitectura) — `docs/domain-and-layering.md`

**Justificación.** `AdminController.reportDetail` (líneas 321-359) compone 6 fuentes de datos para armar la vista: el report, el producto, el price, los admin actions sobre el report, sobre el producto, sobre el user. Hace `try/catch (ResourceNotFoundException)` (línea 334-338) — un anti-pattern explícito de `docs/anti-patterns.md` ("No hay try-catch de excepciones de negocio en controllers"). El controller también define lógica de "si reportedProduct está null o no, no mostrar price" — eso es lógica de presentación que la vista resuelve, OK; pero la composición sí pertenece al service.

Patrón correcto: crear un `ReportDetailView` DTO computado por `ReportService.getReportDetail(reportId)` (o un nuevo `ReportDetailService`). El controller queda en una sola llamada:
```java
final ReportDetailView view = reportService.getReportDetail(reportId);
mav.addObject("report", view);
```

**Archivos relevantes.**
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/webapp/src/main/java/ar/edu/itba/paw/webapp/controller/AdminController.java:321-359`

---

### A-11 — SEVERIDAD MEDIA — `ReportServiceImpl.resolveReport` redirige a `rejectReport` internamente (semántica confusa)
**Tipo:** A (Arquitectura / Diseño de API)

**Justificación.** `ReportServiceImpl.resolveReport` línea 215-218 hace:
```java
if (resolution == ReportResolution.NO_ACTION) {
    return rejectReport(adminId, reportId, adminReason);
}
```
El contrato del interface (`ReportService.java:50`) dice "Resolution NO_ACTION is not allowed here — use rejectReport". El service rompe su propia precondición. El controller `AdminController.resolveReport` (línea 361-381) ya hace el switch correcto antes (`if resolution == NO_ACTION then rejectReport else resolveReport`), así que esta rama no debería ejecutarse en práctica. Pero el código está, y si alguien llama directamente al service con `NO_ACTION`, lo redirige. Es código muerto + violación de Single-Responsibility.

**Remediación.** O hacer que `resolveReport` tire `IllegalArgumentException` cuando le pasen `NO_ACTION` (consistente con el contract), o eliminar la rama y dejar que el controller siempre haga el switch. Lo segundo es más simple.

**Archivos relevantes.**
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/services/src/main/java/ar/edu/itba/paw/services/ReportServiceImpl.java:215-218`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/service-contracts/src/main/java/ar/edu/itba/paw/services/ReportService.java:50`

---

### M-12 — SEVERIDAD MEDIA — `LocationServiceImpl.findFeatured` hardcodea IDs 1-4
**Tipo:** M (Brittle code)

**Justificación.** `LocationServiceImpl:104-119`:
```java
private static final java.util.Set<Long> FEATURED_IDS = new java.util.HashSet<>(
        java.util.Arrays.asList(1L, 2L, 3L, 4L));
```
Hardcoded BIGSERIAL ids. Si la migración cambia el orden de inserts, o si se borra el row con id=2, o si se hace una restauración a un entorno staging con secuencia distinta, los "featured" rompen sin error. Magic numbers explícitos prohibidos por `docs/guidelines.md`.

**Remediación.** Columna `is_featured BOOLEAN` en `locations`, default `FALSE`, set `TRUE` para los seed locations en V29. El método se vuelve `locationDao.findFeatured()` con SQL `WHERE is_featured = TRUE`.

**Archivos relevantes.**
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/services/src/main/java/ar/edu/itba/paw/services/LocationServiceImpl.java:104-119`

---

### M-13 — SEVERIDAD MEDIA — `AdminBootstrap` puede correr múltiples veces en mismo deploy
**Tipo:** M (Bootstrap correctness)

**Justificación.** `AdminBootstrap.promoteIfConfigured` (línea 27-45) escucha `ContextRefreshedEvent`. El guard (`event.getApplicationContext().getParent() != null`) evita doble disparo entre root context y dispatcher servlet context, pero `ContextRefreshedEvent` también se dispara en cualquier refresh manual del context (raro en producción pero técnicamente posible). Más relevante: si la property `admin.bootstrap.email` apunta a un usuario que ya es admin, `promoteToAdmin` retorna `false` sin error pero igualmente intenta el path de log y NO crea action — está bien — pero el `LOGGER.info("Admin bootstrap promoted userId={}", user.getId())` se loggea aunque NO se haya promovido (línea 41). Inconsistencia menor.

**Remediación.** Inspeccionar `promoteToAdmin`'s `boolean` return y solo loggear "promoted" cuando es true.

**Archivos relevantes.**
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/services/src/main/java/ar/edu/itba/paw/services/AdminBootstrap.java:37-44`

---

### B-14 — SEVERIDAD BAJA — `AdminAction.adminUserId=0L` (system actor) viola FK
**Tipo:** B (Bug latente / Data integrity)

**Justificación.** `AdminBootstrap` invoca `userService.promoteToAdmin(0L, user.getId())` (línea 40). Dentro de `UserServiceImpl.promoteToAdmin`, la rama `if (actorUserId != null && actorUserId > 0L)` (línea 300) skipea el `adminActionService.log(...)` cuando actor=0. Está OK aquí. **PERO** otros admin paths NO tienen ese guard: `UserServiceImpl.demoteFromAdmin`, `deactivateUser`, `reactivateUser`, `inviteAdmin`, `ProductServiceImpl.adminForce*`, `ReportServiceImpl.resolveReport`/`rejectReport`. Si alguien (un bug futuro, un test, un job interno) llama esos métodos con `actor=0L`, el `adminActionService.log(0L, ...)` tirará excepción al insertar — `admin_actions.admin_user_id` es `BIGINT NOT NULL REFERENCES users(id)` (V25).

**Remediación.** Quitar el patrón "0L = system actor" — modelar un `User` "system" sintético con id=1 reservado, o introducir `Optional<Long> actorAdminId` en cada método admin y manejar el caso `Optional.empty` en `AdminActionService.log`.

**Archivos relevantes.**
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/services/src/main/java/ar/edu/itba/paw/services/UserServiceImpl.java:300-303`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/services/src/main/java/ar/edu/itba/paw/services/AdminBootstrap.java:40`

---

### C-15 — SEVERIDAD CRÍTICA — CSRF está deshabilitado (TODA la app)
**Tipo:** S (Seguridad / CSRF)

**Justificación.** `WebAuthConfig:122`: `.csrf(AbstractHttpConfigurer::disable)`. **Out-of-scope per instrucciones** del audit ("Cero CSRF") — pero amerita mención porque toda la moderación es state-changing POST: `/admin/users/{id}/deactivate`, `/admin/users/{id}/demote`, `/admin/products/{id}/delete`, `/admin/reports/{id}/resolve`, etc. Un admin logueado que abre una página de un atacante en otra tab puede ser engañado en CSRF para deactivate users, deletear productos, demoter admins peers. Documentado por el equipo como decisión consciente; lo dejamos asentado.

**Archivos relevantes.**
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebAuthConfig.java:122`

---

### T-16 — SEVERIDAD MEDIA — Falta tests de moderación (no se encontraron tests para Report/AdminAction/Location services)
**Tipo:** T (Testing)

**Justificación.** No hay tests visibles en `services/src/test/` ni en `persistence/src/test/` que ejerciten `ReportServiceImpl`, `LocationServiceImpl`, `AdminActionServiceImpl`, ni `ReportJpaDao`, `LocationJpaDao`, `AdminActionJpaDao`. `docs/testing.md` exige cobertura de happy + unhappy paths para todo lo que muta BD. Specially:
- `submitReport`: happy + reporter==provider rechaza + product missing rechaza.
- `resolveReport`/`rejectReport`: happy + not-pending + cascade behaviors.
- `deactivateUser`: happy + self-deactivate + already-deactivated + cascade verification (when implemented).
- `approve`/`reject` location: happy + not-pending + slug uniqueness.

**Remediación.** Plan de cobertura en `0_Plans/tests/services/plan_moderation-service-tests.md` y `0_Plans/tests/persistence/plan_moderation-dao-tests.md`.

---

### I-17 — SEVERIDAD INFO — `RequestLocationController.requestLocation` no valida que el user esté verified
**Tipo:** I (Política)

**Justificación.** Cualquier user authenticated (incluso un user recién registrado, no verified — aunque el matcher exige `USER` o `ADMIN` role, y `verified=false` debería bloquear el login al disparar `DisabledException`...). Actualmente Spring Security gate by `enabled`, así que el path requiere verified. OK. Pero el `requestLocation` flow no impone rate-limiting; un user puede crear N PENDING locations idénticas. Combinado con el M-6 (sin uniqueness por name), el admin queda con un dashboard inundable.

**Remediación.** Rate-limit (1 por hora por user) o exigir uniqueness por name en V29.

**Archivos relevantes.**
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/services/src/main/java/ar/edu/itba/paw/services/LocationServiceImpl.java:42-49`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/webapp/src/main/java/ar/edu/itba/paw/webapp/controller/RequestLocationController.java`

---

### L-18 — SEVERIDAD MEDIA — Logging incluye contenido de `comments`/`reason` del usuario (PII potencial)
**Tipo:** L (Logging / Privacy)

**Justificación.** `ReportServiceImpl.submitReport` LOG line 81: `LOGGER.info("Report submitted reportId={} productId={} reporterUserId={} reason={}", ...)` — solo emite `reason` (enum), no comments. ✅ OK.

PERO `LocationServiceImpl.requestLocation:47`: `LOGGER.info("Location requested locationId={} name='{}' requesterId={}", saved.getId(), name, requesterId)` — `name` viene del input del user. Puede contener PII si el user pone su domicilio en el nombre de la ciudad. Bajo riesgo, pero `docs/logging.md` exige sólo identificadores en logs (allow: id, email, enums, counts). `name` y `slug` de ubicaciones son técnicamente "controlled vocabulary" después de aprobación, pero antes de aprobación son input arbitrario.

**Remediación.** Loggear `nameLength` en vez de `name`, o filtrar al primer aprobación.

**Archivos relevantes.**
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/services/src/main/java/ar/edu/itba/paw/services/LocationServiceImpl.java:47, 56, 73`

---

### A-19 — SEVERIDAD INFO — `AdminLocationController` orden de matchers OK pero hay `@ModelAttribute` con DB calls en cada request
**Tipo:** A (Performance)

**Justificación.** `AdminLocationController:33-41` declara 2 `@ModelAttribute` methods que llaman `locationService.findByStatus(PENDING)` y `locationService.findAllActive()` **en CADA request al controller**. Para POST de approve/reject/create, esto añade 2 queries innecesarias que no se usan en la response (es redirect). Mejor: invocarlos sólo en el GET handler.

**Archivos relevantes.**
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/webapp/src/main/java/ar/edu/itba/paw/webapp/controller/AdminLocationController.java:33-41`

---

### V-20 — SEVERIDAD BAJA — `auth/login.jsp` muestra mismo mensaje para "unverified" y "deactivated"
Ver S-3 (mismo issue, capa view).

---

## RESUMEN EJECUTIVO

| ID | Sev | Categoría | Título corto |
|---|---|---|---|
| C-1 | **CRÍTICA** | S | Hijack de invite-admin stub via /register → privilege escalation |
| S-2 | ALTA | S | Catálogo no filtra productos de providers desactivados |
| S-3 | ALTA | S | DisabledException unificada para unverified y deactivated |
| A-7 | ALTA | A | Servicios admin no verifican rol del actor (defense in depth) |
| A-10 | ALTA | A | AdminController.reportDetail tiene orquestación + try/catch business |
| M-4 | MEDIA | M | Reports duplicados no se previenen → falso positivo en repeated counts |
| M-5 | MEDIA | M | Audit log no incluye acciones sobre Location |
| M-6 | MEDIA | M | Locations sin uniqueness por name; sin reserved slug list |
| V-8 | MEDIA | V | Posible XSS en `alt=` via `<spring:message arguments="${u.email}">` |
| A-11 | MEDIA | A | resolveReport redirige internamente a rejectReport rompiendo contrato |
| M-12 | MEDIA | M | `LocationServiceImpl.FEATURED_IDS` hardcodea ids 1-4 |
| M-13 | MEDIA | M | AdminBootstrap loguea "promoted" aunque promoteToAdmin haya retornado false |
| T-16 | MEDIA | T | Cero tests para Report/Location/AdminAction services y DAOs |
| L-18 | MEDIA | L | `Location.name` (user input) loggeado al INFO antes de moderation |
| C-15 | (out-scope) | S | CSRF disabled — fuera del scope por instrucciones |
| V-9 | BAJA | V | Patrón frágil de inyectar via `<c:out>` en JS literals |
| B-14 | BAJA | B | actorAdminId=0L "system actor" puede romper FK admin_actions.admin_user_id |
| V-20 | BAJA | V | Mensaje confuso de login (ver S-3) |
| I-17 | INFO | I | RequestLocation sin rate-limit / dedupe → posible spam |
| A-19 | INFO | A | @ModelAttribute de AdminLocationController hace queries innecesarias en POST |

**Critical path to fix (orden sugerido):**
1. **C-1** (hijack) — bloquear ANTES de cualquier release.
2. **S-2** (deactivated providers exposed) — invalida la promesa de moderación.
3. **A-7** (@PreAuthorize en services admin) — defense in depth.
4. **M-4** (dedupe reports) + **M-5** (audit log Location) — completitud de moderación.
5. **S-3** (UI message inconsistente) — UX/security UX.
6. **V-8** + **T-16** — XSS + tests.
