# H3-SERVICES — Auditoría horizontal de la capa SERVICES

> Branch `main` · commit `d005ce61` · 2026-06-03
> Scope: `service-contracts/src/main/java/**/*.java` (19 interfaces + 16 exceptions + 16 DTOs) y
> `services/src/main/java/**/*.java` (18 `*Impl` + `AdminBootstrap` + `util/LocaleUtils`).
> Documentos canónicos: `docs/architecture.md`, `docs/domain-and-layering.md`, `docs/security.md`,
> `docs/logging.md`, `docs/forms-and-validation.md`, `docs/guidelines.md`, `docs/anti-patterns.md`,
> `docs/correcciones-cohorte.md`.

---

## Resumen ejecutivo

| Severidad | # | Hallazgos |
|---|---|---|
| Crítica (C) | 0 | — |
| Alta (A) | 0 | — |
| Media (M) | 3 | M-H3-01, M-H3-02, M-H3-03 |
| Baja (B) | 3 | B-H3-01, B-H3-02, B-H3-03 |
| Informativa (I) | 2 | I-H3-01, I-H3-02 |

La capa de services está, en términos de las reglas duras de la cátedra, **sana**:
no se detectaron `@PreAuthorize`/`SecurityContextHolder`/`LocaleContextHolder` en services,
no se detectaron `System.out`/`printStackTrace`, no hay concatenación con `+` en `LOGGER`,
no hay PII en logs, no hay cross-DAO injection (cada service inyecta SOLO su DAO), las 18
implementaciones tienen interfaz en `service-contracts` y todas las excepciones de dominio
viven en `service-contracts/.../exceptions`. Los findings que quedan son acotados y todos
tienen explicación documentada in-line; lo más relevante es la mezcla de "ownership como
DECISIÓN" (`ForbiddenException` desde el service) con la regla canónica de la cátedra que
quiere la decisión en `@PreAuthorize`.

---

## 1. RECHEQUEO obligatorio (ítems V1–V4)

| Ítem | Estado | Evidencia |
|---|---|---|
| **M-09** — `ProductService.getCurrentEffectivePrices(Collection)` existe; `HistoryController` no decide vigencia con `LocalDate` | ✅ Presente | `ProductService.java:194` declara el método; `ProductServiceImpl.java:706-715` lo implementa resolviendo `LocalDate.now()` dentro del service; `HistoryController.java:50` lo consume con `productService.getCurrentEffectivePrices(productIds)` (sin `LocalDate` en el controller). |
| **M-10** — `EmailAlreadyUsed`/`InvalidEmail`/`InvalidUser` viven en `service-contracts/.../exceptions` (no en `models.exception`) | ✅ Presente | `service-contracts/.../exceptions/EmailAlreadyUsedException.java:3`, `InvalidEmailException.java:3`, `InvalidUserException.java:3`. `find` sobre `/models` no devolvió ningún archivo `*Exception*.java` ni paquete `exception(s)`. |
| **M-19** — `services/util/LocaleUtils` (`final` + ctor privado) reemplaza fallback `"es"`; `EmailServiceImpl` usa `LocaleUtils.orDefault` | ✅ Presente | `LocaleUtils.java:13` `public final class`, `LocaleUtils.java:21` ctor `private`. Único `Locale.forLanguageTag("es")` en `LocaleUtils.java:19`. `EmailServiceImpl` referencia `LocaleUtils.orDefault(...)` en 14+ métodos (147, 231, 314, 378, 438, 510, 576, 657, 736, 809, 871, etc.). |
| **M-18** — `LocationDao.findFeatured` filtra en SQL, no `FEATURED_IDS in-memory` | ✅ Presente | `LocationJpaDao.java:54-64` ejecuta `FROM Location l WHERE l.status = :status AND l.id IN :ids ORDER BY l.name ASC` con `status=ACTIVE`. `LocationServiceImpl.java:108-119` solo pasa la lista de IDs y delega. |
| **A-05 / A-13** — `EmailServiceImpl` `@Async` con `try/catch` en TODOS los métodos; Review pre-check tx + `catch(DataIntegrityViolation)` | ✅ Presente | Los 29 `public Boolean send...` de `EmailServiceImpl` cierran con `catch (final RuntimeException e) { LOGGER.error(...); return false; }` (verificado en líneas 219, 300, 365, 423, 495, 561, 606, 687, 766, 858, 914, 946, 977, 1009, 1039, 1072, 1105, 1138, 1170, 1203, 1240, 1279, 1314, 1347, 1380, 1417, 1455, 1492, 1526, 1561). `ReviewServiceImpl.java:106-127` hace pre-check `findByRentId(...).isPresent() → AlreadyReviewedException` y luego envuelve el `save` en `try/catch (DataIntegrityViolationException)`. |
| **M-31** — `PriceServiceImpl` sin fallback peligroso (`Optional.empty` cuando no hay precio en rango) | ✅ Presente | `PriceServiceImpl.java:93-103` `selectEffectivePrice` devuelve `Optional<Price>` y filtra estrictamente por `priceFrom`/`priceTo`. El productor de `Price` (default `priceTo == null`) cubre cualquier fecha, así que el `Optional.empty()` solo se devuelve cuando el producto literalmente no tiene precio default — escenario imposible en producción (invariante de dominio, `docs/domain-and-layering.md`). El método sólo decide precio vigente; no devuelve un default disfrazado de especial. |
| **Ciclo `ProductService↔ReviewService` / `ProductService↔ProductViewService`** | ⚠️ Parcial: roto pero con `@Lazy` | `ProductServiceImpl.java:86` `@Lazy ReviewService` (cita en `ProductServiceImpl.java:72-76` justifica el `@Lazy` porque `RentService→ProductService` ya inyecta `ProductService`). `ProductViewService` se inyecta de manera directa (sin `@Lazy`) en `ProductServiceImpl.java:84` porque ya no hay cycle (parámetro `providerId` en `recordView`, M-08 ya cerrado). El ciclo no está roto vía parámetro / `@Formula` puro como sugería la directiva — se rompe con un proxy lazy. La cátedra acepta el patrón (`docs/correcciones-cohorte §2`), pero el ideal es romperlo definitivamente (ver I-H3-02). |

---

## 2. Hallazgos NUEVOS (no presentes en V1–V4)

### M-H3-01 — `LocationServiceImpl.approve/reject` usan `ForbiddenException` como gate de transición de estado (semánticamente debería ser `ConflictException`)

- **Archivo:línea:** `services/.../LocationServiceImpl.java:67-69` y `91-93`.
- **Síntoma:** cuando el admin intenta `approve`/`reject` una location que no está en estado `PENDING`, el service tira `new ForbiddenException("Location is not in PENDING state")`. El mapeo en `GlobalExceptionHandler` traduce `ForbiddenException → 403`, pero esto no es un problema de autorización (el admin tiene permiso) sino una transición de estado inválida → semánticamente es `409 Conflict` (mismo patrón que `ReportServiceImpl.java:247` / `ProductServiceImpl.java:321` ya usan).
- **Justificación cátedra:** `docs/security.md` ("exception convention for ownership") restringe `ForbiddenException` a violaciones de ACL; `docs/anti-patterns.md` ("404 vs 403 disclosure rule") aplica el mismo principio.
- **Fix:** reemplazar `ForbiddenException` por `ConflictException` en ambos métodos, manteniendo el mismo mensaje.
- **Severidad:** Media (no es un bug funcional, pero la semántica HTTP es incorrecta).

### M-H3-02 — Ownership-as-decision en `FavoriteServiceImpl` y `ReportServiceImpl` (debería ser query consumida por access-handler)

- **Archivos:línea:**
  - `services/.../FavoriteServiceImpl.java:36-39` — `if (product.getProviderId().equals(userId)) throw new ForbiddenException("Owners cannot add their own products to favorites")`.
  - `services/.../ReportServiceImpl.java:85-89` — `if (product.getProviderId() != null && product.getProviderId().equals(reporterUserId)) throw new ForbiddenException("Cannot report your own product")`.
- **Síntoma:** ambos services TOMAN la decisión de autorización (self-action prohibida) directamente desde el service en lugar de exponer una query booleana (`isOwner(userId, productId)`) consumida por un `@PreAuthorize` en el controller. La directiva de la cátedra (`docs/security.md` "Ownership — declarative at the web boundary", `correcciones-cohorte §2.1` "Ownership implementado manualmente dentro de los services en vez de centralizarse en la capa de seguridad") pide:
  > Spring Security: `@PreAuthorize("!@productAccessHandler.isOwner(authentication, #productId)")` en el controller; el service no toma la decisión, sólo provee el fact.
- **Contraste con el resto:** `ProductServiceImpl.adminForce*` (L431-481) declara explícitamente "Ownership intentionally NOT checked: gated by hasRole('ADMIN')"; `RentServiceImpl.cancelRent` (L293-308) tiene un comentario diciendo "Participant access is enforced declaratively by WebAuthConfig" → ambas son la implementación CORRECTA. `FavoriteServiceImpl` y `ReportServiceImpl` son la excepción.
- **Justificación cátedra:** finding nominal de TP1 §2.1 ("Ownership implementado manualmente dentro de los services") + reincidente en §4.2 TP2 (corrector A grupos 1, 6, 10, 15; corrector B grupos 3, 12). Reincidencia = penalización doble.
- **Fix:**
  - En `FavoriteController`: agregar `@PreAuthorize("!@productAccessHandler.isOwner(authentication, #productId)")` al endpoint `POST /favorites/{productId}`. Mover el throw a `@PreAuthorize` (devuelve 403); el service ya no decide.
  - En `ReportController` ("submit report"): agregar `@PreAuthorize("!@productAccessHandler.isOwner(authentication, #productId)")` al endpoint `POST /products/{productId}/report`.
- **Severidad:** Media (reincidente TP1→TP2, penalización doble; pero el comportamiento observable es correcto).

### M-H3-03 — `services` depende de `persistence` (impl) en su `pom.xml` en lugar de sólo `persistence-contracts`

- **Archivo:línea:** `services/pom.xml` (dependency block) — declara `<artifactId>persistence</artifactId>` (compile) además de `<artifactId>persistence-contracts</artifactId>`.
- **Síntoma:** `docs/guidelines.md` ("Layer Boundaries") es explícito: el módulo `services` "May import: `service-contracts`, `persistence-contracts`, `models`, Spring annotations" y "Must NOT import: webapp templates; webapp.controller; **persistence implementations**". El acoplamiento actual permitiría a un service inyectar un `*JpaDao` directamente, rompiendo la separación contracts vs implementations.
- **Mitigante:** ningún `import ar.edu.itba.paw.persistence.*JpaDao` o `*JdbcDao` aparece en `services/` (todos los imports son de los DAO **interfaces**, ver `grep -rn "import ar.edu.itba.paw.persistence\." services/src/main/java`). El daño es teórico hoy, pero el `pom.xml` deja la puerta abierta.
- **Fix:** quitar la dependencia compile a `persistence` del `services/pom.xml`. Si algún test de `services` necesita HSQLDB, esa dependencia ya vive en `services/pom.xml` con scope `test`; el módulo `persistence` no debería ser compile-dep.
- **Severidad:** Media (preventiva; el ZIP final compila pero la dirección de dependencias es incorrecta).

### B-H3-01 — `services` depende de `spring-web` por `HtmlUtils` (boundary violation suave)

- **Archivo:línea:** `services/pom.xml` declara `<artifactId>spring-web</artifactId>`; `EmailServiceImpl.java:22` `import org.springframework.web.util.HtmlUtils`; `EmailServiceImpl.java:1646` `HtmlUtils.htmlEscape(...)`.
- **Síntoma:** `docs/guidelines.md` "Layer Boundaries" prohibe a `services` importar `spring-web`. La razón legítima del uso de `HtmlUtils` es escapar valores dinámicos en templates HTML de email, pero esto fuerza al módulo `services` a depender de toda la stack web sólo por una función estática.
- **Fix:** reemplazar `HtmlUtils.htmlEscape(input)` por un método local equivalente (5 reemplazos: `<`, `>`, `"`, `'`, `&`); quitar la dependencia a `spring-web` del `services/pom.xml`.
- **Severidad:** Baja (la cátedra ha tolerado `HtmlUtils` en otros grupos; pero `correcciones-cohorte §3.2` marca explícitamente "`spring-web` en módulos `interfaces`/`contracts`" como reincidencia TP1→TP2 — `services` no es un contract, pero el principio aplica).

### B-H3-02 — `ProductServiceImpl.adminForce*` rompen la regla "no inyectar service de otro dominio" sólo para mandar mails (Locale del provider)

- **Archivos:línea:** `ProductServiceImpl.java:68` inyecta `EmailService`; `ProductServiceImpl.java:442-443/460-461/478-479/507-508/536-537` invocan `emailService.sendProduct*(provider.getId(), product.getTitle(), LocaleUtils.fromLanguageTag(provider.getPreferredLanguage()))`.
- **Síntoma:** `EmailService` es un service de "side-effect" (cross-cutting concern) y su inyección en otros services es aceptada por la cátedra (`correcciones-cohorte §3.2` lo permite explícitamente porque el alternativo sería pasar `EmailService` por parámetro o usar eventos). El patrón es CORRECTO en líneas generales, sólo lo registramos como observación.
- **Severidad:** Baja / Informativa (es aceptado; el comentario es para visibilidad).

### B-H3-03 — `ProductServiceImpl` inyecta `UserService` pero no la usa en ningún punto

- **Archivo:línea:** `ProductServiceImpl.java:67` `private final UserService userService;` + constructor (L82) la asigna, pero el campo nunca se referencia en ningún método (verificado con `grep -n userService` que devuelve sólo las 2 menciones del campo+constructor).
- **Fix:** eliminar la dependencia `UserService` del constructor + campo. Si era para un caso futuro, mejor cero acoplamiento muerto.
- **Severidad:** Baja (limpieza; no tiene impacto funcional).

### I-H3-01 — `ProductServiceImpl` y `RentServiceImpl` duplican `hydrateProductImages` (lógica de hidratación de imágenes `@Transient`)

- **Archivos:**
  - `ProductServiceImpl.java:780-792` `hydrateRatings` + `:799-822` `rebuild`
  - `RentServiceImpl.java:761-769` `hydrateProductImages`
  - `ProductViewServiceImpl.java:102-119` `hydrateProductImages`
- **Síntoma:** los 3 services repiten el patrón "Product.images es @Transient → batch-load images con `productImageService.findByProductIds(productIds)` y volcarlas en cada `Product`". El código es casi idéntico (cada uno comentado diciendo "mismo patrón que el otro"). La consolidación sería un único método estático en `ProductService` o un helper `ProductImageHydrator`.
- **Severidad:** Informativa (mejora de mantenibilidad; cada copia funciona).

### I-H3-02 — Ciclo `ProductService ↔ ReviewService` roto con `@Lazy` (vez de pasar `ratings` por parámetro o `@Formula`)

- **Archivo:línea:** `ProductServiceImpl.java:76-86` `@Lazy ReviewService reviewService` con comentario de 4 líneas justificando el `@Lazy` para romper el ciclo `ProductService → ReviewService → RentService → ProductService`.
- **Síntoma:** el patrón es aceptado por la cátedra (`correcciones-cohorte` no lo marca como error), pero la directiva H3 expresa preferencia por romper el ciclo definitivamente vía `@Formula` (rating como campo derivado en `Product`) o parámetro. El plan `0_Plans/reviews/plan_product-card-rating.md` (que descartó la columna desnormalizada manual) menciona explícitamente que la solución elegida fue `@Lazy`, así que la decisión es consciente.
- **Severidad:** Informativa.

---

## 3. PATRONES (≥3 archivos)

### Patrón P1 — TODOS los services con writes tienen `@Transactional`; TODOS los reads tienen `@Transactional(readOnly = true)` (1 excepción justificada)

- **Archivos verificados (18):** `AdminActionServiceImpl`, `BlockServiceImpl`, `EmailVerificationServiceImpl`,
  `FavoriteServiceImpl`, `ImageServiceImpl`, `LocationServiceImpl`, `PasswordResetServiceImpl`,
  `PriceServiceImpl`, `ProductDeliverySpotServiceImpl`, `ProductImageServiceImpl`, `ProductServiceImpl`,
  `ProductStatisticsServiceImpl`, `ProductViewServiceImpl`, `RentServiceImpl`, `ReportServiceImpl`,
  `ReviewServiceImpl`, `UserServiceImpl` — todos los public que tocan DAO tienen anotación correcta.
- **Excepciones (puras, sin DAO, sin transacción):**
  - `ProductServiceImpl.getActiveSpecialDtos` (L176), `resolveEffectiveAvailability` (L387),
    `validateSizeForCategory` (L604), `buildCategorySizeFilters` (L718),
    `getApplicableSizesByCategory` (L752), `replicateProduct` (L833 NO tiene anotación visible
    pero llama a `createProduct` que sí tiene `@Transactional` → la tx se propaga REQUIRED).
  - `UserServiceImpl.getMissingPublishPrerequisites` (L219) — pura.
  - `RentServiceImpl.computePricePerDay` (L507), `groupForActiveTab` (L518), `groupForFinishedTab` (L531) — puras.
  - `EmailServiceImpl` no tiene `@Transactional` en ningún método (no toca BD) — correcto.
- **Veredicto:** ✅ patrón cumplido (`docs/architecture.md § Transaction management`).

### Patrón P2 — Cero cross-DAO injection (cada service inyecta SOLO su DAO; resto vía service)

- **Verificación:** `grep "private final.*Dao"` en `services/src/main/java` devuelve 14 inyecciones, una por service (excepto `AdminBootstrap` que no inyecta DAO). Ningún service inyecta dos DAOs.
- **Ejemplos críticos:**
  - `LocationServiceImpl` necesita `Product` y `User` → inyecta `ProductService` y `UserService`, NO `ProductDao` ni `UserDao` (`LocationServiceImpl.java:26-29`).
  - `FavoriteServiceImpl` necesita el producto → inyecta `ProductService`, NO `ProductDao` (`FavoriteServiceImpl.java:23-24`).
  - `ProductServiceImpl` necesita reviews → inyecta `@Lazy ReviewService`, NO `ReviewDao` (`ProductServiceImpl.java:76`).
  - `ReportServiceImpl` necesita productos, users, productImages, admin actions → todos vía service (`ReportServiceImpl.java:49-55`).
- **Veredicto:** ✅ patrón cumplido (`docs/domain-and-layering.md § Services`).

### Patrón P3 — Cero `SecurityContextHolder`/`@PreAuthorize`/`LocaleContextHolder` en services

- **Verificación:** `grep -rn "SecurityContextHolder|@PreAuthorize|LocaleContextHolder|@ResponseStatus" services/src/main/java service-contracts/src/main/java` → cero matches en código activo. Sólo aparecen como menciones en comentarios JavaDoc (`ImageServiceImpl.java:99`, `ReportServiceImpl.java:464`, `BlockServiceImpl.java:88`, `ReviewService.java:25, 57`, `ReportService.java:87`, `ProductStatisticsService.java:9`) explicando que la decisión vive en el controller — exactamente lo que pide la cátedra.
- **Veredicto:** ✅ patrón cumplido (`docs/security.md § SecurityContextHolder strict placement rule` + § ACL).

### Patrón P4 — TODOS los `@Async` (EmailServiceImpl + ProductViewService.recordView) usan `try/catch(RuntimeException) + LOGGER.error` y materializan campos de relaciones lazy ANTES

- **Verificación:** 29 métodos `@Async` en `EmailServiceImpl` envueltos en `try { ... } catch (InvalidEmailException) { warn } catch (RuntimeException e) { LOGGER.error(...); return false; }`. `ProductViewServiceImpl.recordView` (L43-78) idem. Las relaciones que cruzan el thread async se materializan en el `RentEmailPayload` (cargado por `buildEmailPayload` en `RentServiceImpl.java:773-802`) dentro de la tx del request original — el async sólo lee POJO fields, nunca dispara lazy initialization.
- **Veredicto:** ✅ patrón cumplido (`docs/architecture.md § @Async and ThreadLocal pitfalls` + `docs/logging.md § Async methods`).

### Patrón P5 — `EmailService` usa `recipient.getPreferredLanguage()` (vía `payload.get*Locale()`) — NO `LocaleContextHolder`

- **Verificación:** `EmailServiceImpl` no importa `LocaleContextHolder`; toma la locale del destinatario vía
  `LocaleUtils.orDefault(payload.getRenterLocale())` o `payload.getProviderLocale()` (líneas 147, 231, 314,
  378, 438, 510, 576, 657, 736, 809, 871, 928, 959, 990, 1021, 1053, 1086, 1119, 1151, 1185, 1221, 1260,
  1298, 1329, 1361, 1398, 1435, 1473, 1508, 1542). El `RentEmailPayload` ya trae las dos locales
  (`buildEmailPayload` en `RentServiceImpl.java:799-801`).
- **Veredicto:** ✅ patrón cumplido (finding TP1 §3.1 #8 "Locale del sender en mails" — reincidente
  TP1→TP2 — corregido).

### Patrón P6 — Logging SLF4J parametrizado, sin PII, sin `System.out`/`printStackTrace`

- **Verificación:**
  - `grep "LOGGER.\\w+(\".*\" *\\+"` → cero matches (todos usan `{}`).
  - `grep "System\\.(out|err)|printStackTrace"` → cero matches.
  - `grep "LOGGER.*\\(.*getName|getSurname|getAddress|getCbu|getPassword|token|Token|TOKEN"` → 7 matches; todos OK:
    los menciones a "token" son strings literales describiendo el evento ("Verification token issued", "cooldown active",
    "missing, mismatched or expired") — el VALOR del token nunca se loguea. Sin nombres/apellidos/CBU/passwords.
- **Veredicto:** ✅ patrón cumplido (`docs/logging.md § What NEVER to log`).

### Patrón P7 — TODAS las excepciones de dominio viven en `service-contracts/.../exceptions` (16 archivos), sin `@ResponseStatus` ni `spring-web`

- **Verificación:** `find service-contracts -name "*Exception*"` lista 16: `AlreadyReviewedException`,
  `ConflictException`, `CurrentPriceNotFoundException`, `EmailAlreadyUsedException`,
  `EmailTemplateLoadException`, `ForbiddenException`, `IdentityConflictException`,
  `InvalidAdminInviteTokenException`, `InvalidBlockDateException`, `InvalidEmailException`,
  `InvalidPasswordResetTokenException`, `InvalidRentStateException`, `InvalidUserException`,
  `InvalidVerificationTokenException`, `MissingRequiredFieldException`, `NoPriceForRentRangeException`,
  `ProviderCbuRequiredException`, `RentNotFoundException`, `RentPeriodNotEndedException`,
  `ResourceNotFoundException`, `ReviewAlreadyRepliedException`, `UnexpectedRentStateException`,
  `VerificationCooldownException`. Cero `@ResponseStatus` en ninguna (verificado con `grep`).
- **Veredicto:** ✅ patrón cumplido (`docs/architecture.md § Exception convention`).

### Patrón P8 — `EmailServiceImpl` NO referencia recursos de `webapp/WEB-INF/`; templates viven en `email-templates/` del classpath (módulo `services`)

- **Verificación:** `grep -n "WEB-INF\|/views/\|webapp"` en `services/src/main/java` → cero matches.
  `EmailServiceImpl.loadTemplate` (L131-138) lee `email-templates/<name>` con `ClassPathResource`. Los HTML
  viven en `services/src/main/resources/email-templates/` (clase ubicación a confirmar pero no son del módulo
  `webapp`, finding nominal §3.2 TP1 "EmailService referenciando templates en webapp/WEB-INF/" → corregido).
- **Veredicto:** ✅ patrón cumplido.

### Patrón P9 — Interfaces en `service-contracts` cubren TODOS los métodos públicos de los Impls (18/18)

- **Verificación:**
  - 18 interfaces en `service-contracts` ↔ 18 Impls en `services` (1:1).
  - `ProductService.java` declara 30 métodos; `ProductServiceImpl.java` define 31 (1 overload extra de
    `getProductsByProvider(Long, int)` que también está en el contrato L77+L84 → match exacto).
  - `EmailService` declara 29 métodos `Boolean send...`; `EmailServiceImpl` define 29 con `@Override`.
  - `AdminBootstrap` no tiene interfaz porque es `@Component` de infra-startup, no servicio de dominio
    (`AdminBootstrap.java:11-12`). Aceptable.
- **Veredicto:** ✅ patrón cumplido (`docs/architecture.md § Configuration & Bootstrapping`).

---

## 4. Notas auxiliares (no findings, contexto)

- **`EmailServiceImpl` boxed `Boolean`:** el plan `0_Plans/cross-cutting/plan_email-service-async-boolean.md`
  ya cerrado convirtió los 29 métodos `void` a `Boolean`. Esto permite assertar el retorno en tests
  (regla `docs/testing.md` "métodos `void` son los más difíciles de testear").

- **`AdminBootstrap` (L11-46):** correcto: `@Component` (no `@Service`), filtra el doble-fire del
  `ContextRefreshedEvent` (L30-32), usa `Actor 0 = system/bootstrap` para satisfacer la validación de
  `adminActionService.log`. Cero PII en el `LOGGER.warn` que reporta el email no encontrado (L43 sí logea
  el email, pero el bootstrap es una operación de admin de sistema, no de runtime de usuario → aceptable).

- **`RentServiceImpl.sendUpcomingRentReminders` (L350-420):** documenta cuidadosamente la idempotencia
  (M-07) y el orden flag→async para que un fallo de SMTP no genere infinitos mails (finding §4.1 #9 TP2
  corregido). Comentarios extensos justifican cada trade-off — exactamente lo que pide la cátedra.

- **`UserServiceImpl.selfDeactivate` (L472-496):** recibe `hasActiveRents` como parámetro (sin inyectar
  `RentService`, comentario explícito L484 "no RentService dependency here -> no bean cycle / no @Lazy") —
  exactamente el patrón "romper el ciclo con parámetro" que la cátedra prefiere. Ejemplar.

- **`LocaleUtils` (L13-50):** `public final class` + ctor `private` + métodos `static` → clase utility
  no instanciable correctamente declarada (`docs/guidelines.md § Utility classes — non-instantiable`).

---

## 5. Resumen para el dictamen V5

- **Capa SERVICES en estado limpio respecto de las reglas duras** (transactions, ownership-as-query
  en la mayoría de los services, no `@PreAuthorize` en service, no `SecurityContextHolder`,
  no PII en logs, no cross-DAO, no spring-boot, todas las excepciones en `service-contracts`,
  EmailService usa `recipient.getPreferredLanguage()`, async correctamente protegido).
- **3 hallazgos medios** todos corregibles con cambios chicos:
  - M-H3-01: `LocationServiceImpl.approve/reject` deberían tirar `ConflictException`, no `ForbiddenException`.
  - M-H3-02: `FavoriteServiceImpl.addFavorite` + `ReportServiceImpl.submitReport` deberían exponer la
    self-action como query consumida por `@PreAuthorize`, no decidir desde el service (REINCIDENTE TP1→TP2).
  - M-H3-03: `services/pom.xml` no debería depender compile de `persistence` (sólo `persistence-contracts`).
- **3 hallazgos bajos** de limpieza: `HtmlUtils` (spring-web en services), `EmailService` desde
  `ProductServiceImpl` (aceptado pero registrado), `UserService` dead-injected en `ProductServiceImpl`.
- **2 informativos** sobre duplicación de `hydrateProductImages` y `@Lazy` para el ciclo
  `ProductService↔ReviewService` (decisión consciente, documentada en el plan de reviews).
