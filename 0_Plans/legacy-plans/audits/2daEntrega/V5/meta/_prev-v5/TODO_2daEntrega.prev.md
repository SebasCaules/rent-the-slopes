# DICTAMEN FORENSE — AUDITORÍA GENERAL PAW Rent The Slopes (2daEntrega V5)

> **Auditor:** General Audit (vertical + horizontal)
> **Caso:** `paw-2026a-10` · branch `main` · commit `caafdf0`
> **Fecha:** 2026-06-01
> **Metodología:** doble pasada paralela — 8 agentes verticales por feature + 8 agentes horizontales por capa, con deduplicación y validación cruzada (cada hallazgo releído contra el código real y justificado contra `docs/*.md` / wiki / `PAW_Directives.md`).
> **Veredicto:** Sistema **funcional y en buen estado de entrega**. Cero críticos. Las trampas TP2 graves (cascada EAGER, paginación in-memory, `@PreAuthorize` en services, `LocaleContextHolder` en mails, `Mockito.verify` directo, XSS) **no se reproducen**. Quedan **2 ALTOS** (autorización frágil por `@P` ausente; `spring-web` filtrado en `services` — reincidente B6 TP2), **24 MEDIOS** (robustez transaccional, layering de presentación, hygiene de modelo/CSS/tests) y **10 BAJOS**. Total: **36 hallazgos** (0 CRÍTICOS · 2 ALTOS · 24 MEDIOS · 10 BAJOS).

---

## CONTEXTO

Auditoría **completamente nueva** sobre el estado actual del código en `caafdf0`. Las pasadas previas (V1–V4, consolidadas en [`../ESTADO.md`](../ESTADO.md)) se usaron **solo como referencia de formato y de findings-zona** (qué fix se decía cerrado), nunca como contenido — el código se reauditó de cero.

**Metodología en dos pasadas:**

1. **VERTICAL (8 agentes)** — un agente por feature, de raíz a punta (modelo → DAO → service → controller → JSP/tags → forms → validators → tests): `AUTH`, `CATALOG`, `PRODUCT-MGMT`, `RENTS`, `REVIEWS`, `MODERATION`, `PROFILE-FAVS`, `STATS-AUX`, `PAUSES-AVAIL`.
2. **HORIZONTAL (8 agentes)** — un agente por capa atravesando todas las features: `H1-MODELS`, `H2-PERSISTENCE`, `H3-SERVICES`, `H4-CONTROLLERS`, `H5-VIEWS`, `H6-INFRA`, `H7-TESTING`, `H8-I18N`.

Los outputs crudos de los 16 agentes están en [`meta/raw-agent-outputs/`](meta/raw-agent-outputs/) (auditar la auditoría).

**Inventario revisado:** 299 `.java` · 41 JSP + 47 tags · 26 CSS · 6 JS · 7 POMs · 37 migraciones Flyway (V1–V37) · `schema.sql` HSQLDB · 4 bundles i18n.

**Búsquedas dirigidas (evidencia, no sustituto del Read):** `@PreAuthorize`/`@P(`, `@Transactional` en DAOs, `SecurityContextHolder`/`LocaleContextHolder` en services, `Mockito.verify`/`spy`/`AtomicReference`, `<%` scriptlets, `style=`/`!important`/hex en CSS, `spring-boot-*`, `LIKE` escape, `EAGER`, `.setRole/.setEnabled`, paridad de keys i18n key-a-key.

**Validación anti-alucinación:** cada hallazgo ALTA/MEDIA fue releído en el archivo:línea citado antes de incluirse. Se descartaron a [Apéndice A](#apéndice-a--hallazgos-descartados-durante-la-validación) 2 findings falsos (un agente afirmó que no existe `UserJpaDaoTest` — sí existe; otro reportó "drift de keys i18n" refutado por el diff key-a-key que dio paridad perfecta).

---

## TREE del proyecto

<pre>
paw-2026a-10/
├── <a href="../../../../pom.xml">pom.xml</a>                                                       ✅ versiones/scopes centralizados; sin spring-boot
│   └── (hijos)                                                          ❌ B3 (plugin versions duplicadas ×6)
├── models/src/main/java/.../models/
│   ├── <a href="../../../../models/src/main/java/ar/edu/itba/paw/models/User.java">User.java</a>                                                ❌ M1 (setRole/setEnabled/setInvitedAsAdmin sin callers)
│   ├── <a href="../../../../models/src/main/java/ar/edu/itba/paw/models/Product.java">Product.java</a>                                             ❌ M1 (setStatus libre), L2 (@Formula rating dup)
│   ├── <a href="../../../../models/src/main/java/ar/edu/itba/paw/models/BlockedDateRange.java">BlockedDateRange.java</a>                                    ❌ M2 (fechas como String)
│   ├── <a href="../../../../models/src/main/java/ar/edu/itba/paw/models/ReviewView.java">ReviewView.java</a>                                          ❌ M2 (createdAtFormatted String + formatter al service)
│   ├── <a href="../../../../models/src/main/java/ar/edu/itba/paw/models/SpecialPriceView.java">SpecialPriceView.java</a>                                    ❌ M2 (dead code + String)
│   ├── <a href="../../../../models/src/main/java/ar/edu/itba/paw/models/Image.java">Image.java</a>                                               ⚠️ M3 (getBytes() sin copia defensiva)
│   ├── <a href="../../../../models/src/main/java/ar/edu/itba/paw/models/Page.java">Page.java</a>                                                ⚠️ M3 (getContent() mutable)
│   └── enums/                                                           ✅ todos LAZY-safe, getMessageCode; sin java.sql/Optional/EAGER
├── persistence/src/main/java/.../persistence/
│   ├── <a href="../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/ProductJpaDao.java">ProductJpaDao.java</a>                                       ❌ L2 (AVG_RATING dup); ✅ 1+1, LIKE escape, EXISTS provider
│   ├── <a href="../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/ImageJpaDao.java">ImageJpaDao.java</a>                                         ❌ A3 (grantAccess N+1 write)
│   ├── <a href="../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/ProductImagesJpaDao.java">ProductImagesJpaDao.java</a>                                 ❌ A3 (addImages/setOrder N+1 write)
│   ├── <a href="../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/RentJpaDao.java">RentJpaDao.java</a>                                          ⚠️ A7 (countRepeatRenters .size())
│   └── (resto JpaDao)                                                   ✅ cero @Transactional, LAZY, 1+1, Page metadata
├── persistence/src/main/resources/db/migration/                        ✅ V1–V37 (V27 sintaxis HSQLDB-style: BAJA, ver B-04 ESTADO)
├── persistence/src/test/
│   ├── (write tests)                                                    ❌ T1 (em.flush() faltante ×~8)
│   ├── <a href="../../../../persistence/src/test/java/ar/edu/itba/paw/persistence/RentJdbcDaoTest.java">RentJdbcDaoTest.java</a>                                     ❌ C3 (zombi, 4 líneas)
│   └── resources/{schema.sql, populator.sql, test.sql}                  ❌ T6 (test.sql huérfano/stale)
├── services/
│   ├── <a href="../../../../services/pom.xml">pom.xml</a>                                                  ❌ L1 (spring-web — layer leak)
│   └── src/main/java/.../services/
│       ├── <a href="../../../../services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java">RentServiceImpl.java</a>                                 ❌ A1 (@Async en tx), L4 (computeProgressBar), A6 (rango 1 día)
│       ├── <a href="../../../../services/src/main/java/ar/edu/itba/paw/services/EmailServiceImpl.java">EmailServiceImpl.java</a>                                ❌ S2 (PII en log de subject); ✅ @Async try/catch, recipient locale
│       ├── <a href="../../../../services/src/main/java/ar/edu/itba/paw/services/ProductImageServiceImpl.java">ProductImageServiceImpl.java</a>                         ❌ S3 (syncImages sin validar ownership de imageId)
│       ├── <a href="../../../../services/src/main/java/ar/edu/itba/paw/services/ProductViewServiceImpl.java">ProductViewServiceImpl.java</a>                          ⚠️ A5 (find-then-save race; mitigado por UNIQUE V36)
│       └── (resto)                                                      ✅ @Transactional correcto, 1:1 DAO, sin @PreAuthorize/SCH
├── services/src/test/                                                   ❌ T2 (argThat=verify encubierto), T4 (passthrough tests), T5 (BlockService gap)
├── webapp/src/main/java/.../webapp/
│   ├── config/<a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java">WebConfig.java</a>                                    ❌ B1 (Jackson sin declarar), C4 (scan auth dup + PasswordEncoder)
│   ├── config/<a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebAuthConfig.java">WebAuthConfig.java</a>                                ✅ matchers ok, rememberMe @Value, @EnableMethodSecurity
│   ├── controller/<a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProductController.java">ProductController.java</a>                        ❌ S1 (@P ausente), A4 (try/catch quote)
│   ├── controller/<a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/RentRequestController.java">RentRequestController.java</a>                    ❌ S1 (@P ×10), A4 (initiatePayment), L3 (toReviewView)
│   ├── controller/<a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/FavoritesController.java">FavoritesController.java</a>                      ❌ C1 (@PathVariable sin nombre — reinc. B-06)
│   ├── controller/<a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/DashboardController.java">DashboardController.java</a>                      ❌ L3 (computeTabCounts)
│   ├── controller/{Edit,Pauses,ProductAvailability,ProductStatistics,Replicate,MyListings*}  ❌ S1 (@P ausente)
│   └── controller/<a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProductControllerAdvice.java">ProductControllerAdvice.java</a>                  ❌ C2 (handleReviewError dead)
├── webapp/src/main/webapp/WEB-INF/views/
│   └── products/<a href="../../../../webapp/src/main/webapp/WEB-INF/views/products/detail.jsp">detail.jsp</a>                                       ❌ A2 (${product.*} → meta rota)
├── webapp/src/main/webapp/WEB-INF/tags/
│   ├── <a href="../../../../webapp/src/main/webapp/WEB-INF/tags/h1.tag">h1.tag</a> / h2 / h3 / h4 / <a href="../../../../webapp/src/main/webapp/WEB-INF/tags/p.tag">p.tag</a>                                  ❌ V2 (operador EL `+=`)
│   ├── <a href="../../../../webapp/src/main/webapp/WEB-INF/tags/rent-card.tag">rent-card.tag</a>                                            ❌ V4 (<form> crudo, no <form:form>)
│   └── (resto)                                                          ✅ <c:out>, <c:url>, <spring:message>, <sec:authorize>; sin scriptlets/style inline
├── webapp/src/main/webapp/WEB-INF/views/layout/<a href="../../../../webapp/src/main/webapp/WEB-INF/views/layout/head.jsp">head.jsp</a>            ❌ V5 (&lt;link&gt; CSS roto)
├── webapp/src/main/webapp/css/                                          ❌ V1 (688 hex fuera de colors.css ×17 archivos)
├── webapp/src/main/webapp/assets/js/<a href="../../../../webapp/src/main/webapp/assets/js/calendar-shared.js">calendar-shared.js</a>           ❌ V3 (effectivePriceAt = business logic)
├── webapp/src/main/resources/i18n/                                      ⚠️ I1 (~30 keys huérfanas); ✅ paridad es/en/fr perfecta
├── webapp/src/main/resources/logback*.xml                              ❌ B4 (logback-test.xml en src/main)
└── <a href="../../../../.gitignore">.gitignore</a>                                                       ❌ B2 (falta *.iml/bin/out/.vscode)
</pre>

---

## TABLA DE HALLAZGOS

| ID | Severidad | Área | Descripción corta | Archivo:línea |
|----|-----------|------|-------------------|---------------|
| **S1** | **ALTA** | Seguridad | `@PreAuthorize(...#id)` sin `@P("id")` en 9 controllers (26 anotaciones) | `RentRequestController.java:53` (+8 archivos) |
| **L1** | **ALTA** | Layering | `spring-web` declarado en `services/pom.xml` (layer leak, reinc. B6 TP2) | `services/pom.xml:90-93` |
| S2 | MEDIA | Seguridad | PII (nombre+apellido del renter) logueada en el `subject` del mail | `EmailServiceImpl.java:1383,1387` |
| S3 | MEDIA | Seguridad | `syncImages` no valida pertenencia `imageId → productId` | `ProductImageServiceImpl.java:41-67` |
| A1 | MEDIA | Atomicidad | Mail `@Async` disparado dentro de `@Transactional` sin `afterCommit` (28 sitios) | `RentServiceImpl.java:132` (+27) |
| A2 | MEDIA | Robustez | `detail.jsp` usa `${product.*}` pero el modelo expone `publication` → meta rota | `detail.jsp:12` |
| A3 | MEDIA | Performance | N+1 writes: INSERT/UPDATE en loop | `ImageJpaDao.java:67`, `ProductImagesJpaDao.java:28,103` |
| A4 | MEDIA | Atomicidad | `try/catch` de excepción de negocio en controller | `ProductController.java:115`, `RentRequestController.java:143` |
| A5 | MEDIA | Atomicidad | `recordView` find-then-save race (mitigado por UNIQUE V36; ERROR log en race normal) | `ProductViewServiceImpl.java:37-69` |
| A6 | MEDIA | Robustez | `DateRange`/`DateRangeValidator` rechaza un rango de un solo día | `DateRangeValidator.java:19` |
| L2 | MEDIA | Layering | SQL de rating duplicado entre `Product.@Formula` y `ProductJpaDao` | `Product.java:96`, `ProductJpaDao.java:41` |
| L3 | MEDIA | Layering | Transformación de presentación en controllers (4 sitios) | `DashboardController.java:88`, `RentRequestController.java:69` |
| L4 | MEDIA | Layering | `computeProgressBar` (CSS modifiers de UI) vive en el service | `RentServiceImpl.java:649-694` |
| M1 | MEDIA | Modelo | Setters sensibles sin callers (`setRole/setEnabled/setInvitedAsAdmin`, `setStatus`) | `User.java:335-338`, `Product.java:150` |
| M2 | MEDIA | Modelo | Modelos con fechas formateadas como `String` (+ `DateTimeFormatter` al service) | `BlockedDateRange.java:6`, `ReviewView.java:8` |
| V1 | MEDIA | Vista/CSS | 688 colores HEX hardcodeados fuera de `colors.css` (viola `design-system.md`) | `css/` (17 archivos) |
| V2 | MEDIA | Vista | Operador EL `+=` (inexistente) en tags de tipografía | `h1.tag:12`, `p.tag:13` (+3) |
| V3 | MEDIA | Vista/JS | `effectivePriceAt` (qué precio aplica) implementado en JS | `calendar-shared.js:116` |
| V4 | MEDIA | Vista | `rent-card.tag` postea con `<form>` crudo en vez de `<form:form>` | `rent-card.tag:170-179` |
| V5 | MEDIA | Vista | `<link>` Bootstrap CSS roto (markup `...>` + sin SRI) | `head.jsp:38` |
| T1 | MEDIA | Testing | `em.flush()` faltante antes de `JdbcTestUtils` en ~8 tests JPA de write | `RentJpaDaoTest.java:115` (+7) |
| T2 | MEDIA | Testing | `Mockito.verify` encubierto vía `argThat` / `thenAnswer+setField` | `RentServiceImplTest.java:1166`, `LocationServiceImplTest.java:97` |
| T4 | MEDIA | Testing | Tests de métodos passthrough (no business logic) | `BlockServiceImplTest`, `ImageServiceImplTest` (+2) |
| T5 | MEDIA | Testing | Coverage gap: `createManualBlock`/`deleteManualBlock` sin tests | `BlockServiceImplTest.java` |
| B1 | MEDIA | Build | `ObjectMapper`/Jackson usado en `WebConfig` sin declarar en POM | `WebConfig.java:161` |
| B3 | MEDIA | Build | `<pluginManagement>` con versiones duplicadas idénticas en 6 POMs hijos | `models/pom.xml:50` (+5) |
| B4 | MEDIA | Build | `logback-test.xml` en `src/main/resources` (mitigado por `packagingExcludes`) | `webapp/src/main/resources/logback-test.xml` |
| C1 | BAJA | Calidad | `@PathVariable` sin nombre en `FavoritesController` (reinc. B-06 V4) | `FavoritesController.java:45,56` |
| C2 | BAJA | Calidad | Dead code: `handleReviewError` advice fantasma + `findEligibleRentForReview` (4 capas) | `ProductControllerAdvice.java:24`, `ReviewService.java:29` |
| C3 | BAJA | Calidad | `RentJdbcDaoTest` zombi (4 líneas, 0 `@Test`) | `RentJdbcDaoTest.java` |
| C4 | BAJA | Config | `@ComponentScan` de `WebConfig` solapa `webapp.auth` + `PasswordEncoder` fuera de `WebAuthConfig` | `WebConfig.java:55,156` |
| M3 | BAJA | Modelo | `Image.getBytes()` / `Page.getContent()` sin copia defensiva | `Image.java:40`, `Page.java:17` |
| A7 | BAJA | Performance | `countRepeatRenters` cuenta en memoria con `.size()` en vez de `COUNT(*)` | `RentJpaDao.java:413` |
| B2 | BAJA | Build | `.gitignore` incompleto (`*.iml`, `bin/`, `out/`, `.vscode/`, `webapp/logs/`) | `.gitignore` |
| I1 | BAJA | i18n | ~30 keys i18n huérfanas (definidas y nunca usadas) | `messages*.properties` |
| T6 | BAJA | Testing | `test.sql` huérfano/stale (no referenciado por `TestConfiguration`) | `persistence/src/test/resources/test.sql` |
| B5 | BAJA | Build | Versiones obsoletas: `PostgreSQL92Dialect`, SLF4J 1.7.5, Logback 1.1.2, `logback-ext-spring` | `WebConfig.java:195`, `pom.xml:31` |

---

## S1 — `@PreAuthorize(...#id)` sin `@P("id")` en 9 controllers

**Severidad:** ALTA
**Estado:** ⬜ pendiente
**Tipo:** PATRÓN (26 anotaciones en 9 archivos)

**Localización:**
- [`RentRequestController.java:53,77,91,107,124,151,158,166,173,180`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/RentRequestController.java) — 10×
- [`EditProductController.java:35,43,76`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/EditProductController.java), [`PausesController.java:45,54,68`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/PausesController.java), [`ReplicateProductController.java:30,38`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ReplicateProductController.java), [`MyListingsProductReportsController.java:49`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/MyListingsProductReportsController.java), [`MyListingsReportsController.java:55,67`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/MyListingsReportsController.java), [`ProductAvailabilityController.java:44`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProductAvailabilityController.java), [`ProductStatisticsController.java:25`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProductStatisticsController.java), [`ProductController.java:86`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProductController.java)

**Problema:** Verificado por grep: **0 ocurrencias de `@P(` en todo el paquete `controller`**, contra 26 `@PreAuthorize` cuya SpEL referencia `#id`/`#productId`/`#rentId`. Ejemplo (`ProductController.java:86-88`):

```java
@PreAuthorize("@rentAccessHandler.canCreateRent(authentication, #id)")
@PostMapping("/products/{id}/rent")
public ModelAndView rentProduct(@PathVariable("id") final Long id, ...)
```

El binding de `#id` en la SpEL depende de que el bytecode preserve el nombre del parámetro (`-parameters`), flag que **no está declarado** en ningún POM. Spring Security 5.8 introdujo `@P` precisamente para no depender de eso. Sin `@P`, si Spring no resuelve el nombre, la SpEL falla en evaluación — y un fallo de evaluación de `@PreAuthorize` típicamente cierra el acceso (403 espurio) pero, según el `MethodSecurityExpressionHandler` y el orden de argumentos, puede degradar a binding posicional incorrecto. Hoy la app funciona (con la metadata de debug por defecto), por lo que es un riesgo **latente de robustez de la capa de autorización**, no un agujero activo — pero `docs/security.md` lo documenta como obligatorio y la corrección es mecánica.

**Fix propuesto:**
```java
import org.springframework.security.access.method.P;

@PreAuthorize("@rentAccessHandler.canCreateRent(authentication, #id)")
@PostMapping("/products/{id}/rent")
public ModelAndView rentProduct(@P("id") @PathVariable("id") final Long id, ...)
```

**Archivos a modificar:** los 9 controllers listados — agregar `@P("<nombre>")` a cada `@PathVariable` referenciado por una SpEL de `@PreAuthorize`. Plan detallado en [`alta/plan_1_S1.md`](alta/plan_1_S1.md).

**Justificación:**
- **docs/security.md** (Ownership — declarative at the web boundary) — el ejemplo canónico es literal: *"the path variable is annotated with `@P` so the SpEL `#id` resolves regardless of the compiler's `-parameters` flag (Spring Security 5.8)"* con `public ModelAndView editForm(@P("id") @PathVariable("id") final Long id)`.
- **docs/guidelines.md** (`@PathVariable` / `@RequestParam` — name your parameters) — el mismo principio: nunca depender del flag `-parameters` para resolución por nombre en runtime.

---

## L1 — `spring-web` declarado en `services/pom.xml` (layer leak, reincidente B6 TP2)

**Severidad:** ALTA
**Estado:** ⬜ pendiente

**Localización:** [`services/pom.xml:90-93`](../../../../services/pom.xml) — único uso: [`EmailServiceImpl.java:22`](../../../../services/src/main/java/ar/edu/itba/paw/services/EmailServiceImpl.java)

**Problema:** El módulo `services` declara `spring-web` (capa webapp) en su POM. Verificado: el único símbolo usado es `org.springframework.web.util.HtmlUtils` (`EmailServiceImpl.java:22`), para escapar HTML en los cuerpos de mail. `docs/guidelines.md` (Layer Boundaries) lista explícitamente que `services` **debe NOT importar** la capa web; sólo puede usar `spring-context` + `spring-tx`. La cátedra marcó este patrón como **reincidente** TP1→TP2 (grupo B6 corrector B: *"`spring-web` en módulo de interfaces"*).

```xml
<dependency>
  <groupId>org.springframework</groupId>
  <artifactId>spring-web</artifactId>
</dependency>
```

El impacto funcional es bajo (un solo helper de escaping, fácilmente reemplazable), pero es una violación de frontera de capa documentada y reincidente — exactamente el tipo de finding que el corrector busca activamente.

**Fix propuesto:** Reemplazar `HtmlUtils.htmlEscape(...)` por un escaper local en `services` (o `org.apache.commons.text.StringEscapeUtils` si ya está disponible transitivo) y eliminar la dependencia `spring-web` de `services/pom.xml`.

```java
// services: escaper local mínimo (sin dependencia webapp)
private static String escapeHtml(final String s) {
    if (s == null) return "";
    return s.replace("&", "&amp;").replace("<", "&lt;")
            .replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&#39;");
}
```

**Archivos a modificar:** [`services/pom.xml`](../../../../services/pom.xml), [`EmailServiceImpl.java`](../../../../services/src/main/java/ar/edu/itba/paw/services/EmailServiceImpl.java). Plan detallado en [`alta/plan_2_L1.md`](alta/plan_2_L1.md).

**Justificación:**
- **docs/guidelines.md** (Layer Boundaries) — *"`services` ... Must NOT import: webapp templates; `webapp.controller`; persistence implementations"*; `spring-web` es la capa de la webapp.
- **docs/correcciones-cohorte.md §4.2** (Reincidencias TP1→TP2) — *"`spring-web` en módulo de interfaces — B6"*. Reincidencia = penalización doble.
- **docs/setup.md** (Dependencies — Spring 5) — cada módulo usa el módulo Spring que corresponde a su capa.

---

## S2 — PII (nombre + apellido) logueada en el `subject` del mail

**Severidad:** MEDIA
**Estado:** ⬜ pendiente

**Localización:** [`EmailServiceImpl.java:1383,1387`](../../../../services/src/main/java/ar/edu/itba/paw/services/EmailServiceImpl.java) (subject construido en `:211`)

**Problema:** Verificado: `email.rent-request.subject=Nueva reserva - {0}` y el subject se arma con `cleanDisplayName + " " + cleanRenterSurname` (`EmailServiceImpl.java:211`). El helper `send` loguea el subject ya formateado:

```java
LOGGER.info("Email sent to={} subject={}", cleanTo, cleanSubject);          // :1383
LOGGER.error("Failed to send mail to={} subject={}", cleanTo, cleanSubject, e); // :1387
```

Resultado: cada mail de reserva escribe `subject=Nueva reserva - Ana Pérez` en el log → **nombre y apellido del renter** quedan en el archivo. `docs/logging.md` lista nombre/apellido como **PII prohibida**. Aplica también a `email.rent-decision.subject.accepted/rejected` (`{0}` = nombre).

**Fix propuesto:** Loguear la **clave del mensaje** en vez del subject resuelto.
```java
// el helper send(...) recibe además messageKey y lo loguea
LOGGER.info("Email sent to={} messageKey={}", cleanTo, messageKey);
```

**Justificación:**
- **docs/logging.md** (What NEVER to log — PII) — *"The following must never appear in any log message: User name, surname, address, CBU, ..."*.
- **docs/anti-patterns.md** (Checklist negativo) — *"No hay PII en logs (sin nombres, apellidos, ...)"*.

---

## S3 — `syncImages` no valida pertenencia `imageId → productId`

**Severidad:** MEDIA
**Estado:** ⬜ pendiente

**Localización:** [`ProductImageServiceImpl.java:41-67`](../../../../services/src/main/java/ar/edu/itba/paw/services/ProductImageServiceImpl.java)

**Problema:** `syncImages(productId, existingOrder, newImageBytes)` recibe `existingOrder` desde `EditProductForm.existingImageOrder` sin validar que cada `imageId` pertenezca al `productId`. `setOrder` ejecuta `UPDATE ... WHERE product_id = :productId AND image_id = :imageId`, que filtra IDs ajenos **silenciosamente** (no falla, pero tampoco aplica), de modo que un payload manipulado reporta éxito sin efecto. La operación de ownership la cubre `@PreAuthorize` en el controller (el provider es dueño del producto), pero el contenido del payload (qué imágenes) no se valida contra el producto.

**Fix propuesto:** Rechazar IDs que no pertenezcan al producto antes de reordenar.
```java
final Set<Long> owned = new HashSet<>(productImageDao.getImageIdsByProductId(productId));
if (existingOrder != null && !owned.containsAll(existingOrder)) {
    throw new ForbiddenException("image does not belong to product " + productId);
}
```

**Justificación:**
- **docs/security.md** (Ownership) — consistencia de payloads cruzados; el web layer autoriza el recurso pero el service debe rechazar referencias internas ajenas.
- **docs/correcciones-cohorte.md §3.1 #2** — validación de ownership es finding transversal.

---

## A1 — Mail `@Async` disparado dentro de `@Transactional` sin `afterCommit` (28 sitios)

**Severidad:** MEDIA
**Estado:** ⬜ pendiente
**Tipo:** PATRÓN (≥28 call-sites en 8 services)

**Localización (representativos):** [`RentServiceImpl.java:132`](../../../../services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java) (`createRent`), `:254,262,297,313,321,342,350`; [`ProductServiceImpl.java:349,367,385,414,443`](../../../../services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java); [`ReportServiceImpl.java:100,295,445`](../../../../services/src/main/java/ar/edu/itba/paw/services/ReportServiceImpl.java); [`UserServiceImpl.java:368,495`](../../../../services/src/main/java/ar/edu/itba/paw/services/UserServiceImpl.java); [`LocationServiceImpl.java:81,103`](../../../../services/src/main/java/ar/edu/itba/paw/services/LocationServiceImpl.java); [`EmailVerificationServiceImpl.java:61`](../../../../services/src/main/java/ar/edu/itba/paw/services/EmailVerificationServiceImpl.java); [`PasswordResetServiceImpl.java:58`](../../../../services/src/main/java/ar/edu/itba/paw/services/PasswordResetServiceImpl.java).

**Problema:** El método está dentro de `@Transactional`, escribe al DAO y dispara `emailService.sendXxx(...)` (que es `@Async`) **antes del commit**. El thread async puede ejecutar el SMTP antes de que el caller commitee; si la transacción hace rollback (validador posterior, FK, lock timeout, fallo de flush), el mail ya salió describiendo un estado que no persistió. Verificado en `createRent` (`@Transactional` línea 95, `sendRentRequest` última sentencia antes del `return`):

```java
final Rent created = rentDao.createRent(...);
LOGGER.info("Rent created id={} ...", created.getId(), ...);
emailService.sendRentRequest(buildEmailPayload(created.getId()));   // :132 — async, pre-commit
return created;
```

La ventana de fallo es estrecha (el envío es la última operación), pero el patrón es homogéneo en 8 services. El único sitio que mitiga el riesgo de reenvío es el cron (`RentServiceImpl:413-417`, `markReminderSent` antes del async — M-07 V4).

> **Nota de calibración:** la trampa TP2 que la cátedra gradúa explícitamente es *"`@Async` accediendo a relaciones lazy sin materializar"* (`LazyInitializationException`), no la carrera commit/SMTP. Por eso este finding queda **MEDIA** (robustez / inconsistencia latente), no ALTA — aunque es el patrón más extendido del audit.

**Fix propuesto:** Envolver el disparo en un hook post-commit; construir el payload **antes** del hook.
```java
final RentEmailPayload payload = buildEmailPayload(created);  // construir con la entidad ya en mano
TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
    @Override public void afterCommit() { emailService.sendRentRequest(payload); }
});
```

**Justificación:**
- **docs/architecture.md** (`@Async` and ThreadLocal pitfalls / Transaction management) — *"`@Transactional` does not propagate the active transaction to the async thread"*.
- **docs/anti-patterns.md §4.1** (trampas TP2) — `@Async` no comparte el contexto transaccional del caller.

---

## A2 — `detail.jsp` usa `${product.*}` pero el modelo expone `publication`

**Severidad:** MEDIA
**Estado:** ⬜ pendiente

**Localización:** [`detail.jsp:12`](../../../../webapp/src/main/webapp/WEB-INF/views/products/detail.jsp) vs [`ProductController.java:77`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProductController.java)

**Problema:** Verificado: el controller publica el producto como `"publication"` (`mav.addObject("publication", product)`), nunca como `"product"`. El JSP usa `${publication.*}` 40 veces, pero la línea 12 quedó con `${product.*}`:

```jsp
<c:set var="metaDescription" value="${product.title} — ${product.description}"/>
```

Como `${product.title}` y `${product.description}` resuelven a vacío, `metaDescription` queda `" — "`. Y como `" — "` **no está vacío**, el fallback de `head.jsp:23-24` (`<c:if test="${empty metaDescription}">`) no aplica, así que cada página de detalle sirve `<meta name="description" content=" — ">`. Bug funcional de SEO/meta en todas las páginas de producto.

**Fix propuesto:**
```jsp
<c:set var="metaDescription" value="${publication.title} — ${publication.description}"/>
```

**Justificación:**
- **docs/views-and-jsp.md** — el JSP consume lo que el controller publica en el modelo; un atributo inexistente es bug silencioso.
- **docs/domain-and-layering.md** (Single Source of Truth) — el resto del JSP usa `publication`; la línea 12 es una divergencia.

---

## A3 — N+1 writes: INSERT/UPDATE en loop

**Severidad:** MEDIA
**Estado:** ⬜ pendiente
**Tipo:** PATRÓN (3 métodos en 2 DAOs)

**Localización:** [`ImageJpaDao.java:67-76`](../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/ImageJpaDao.java) (`grantAccess`), [`ProductImagesJpaDao.java:28-43`](../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/ProductImagesJpaDao.java) (`addImages`), `:103-114` (`setOrder`)

**Problema:** Los tres métodos reciben una colección y ejecutan un `INSERT`/`UPDATE` por iteración. `grantAccess` con 100 usuarios = 100 INSERTs; `addImages` con 7 imágenes = 7 round-trips. Es el patrón N+1-write que `docs/guidelines.md` y `docs/anti-patterns.md` marcan. (El N de `grantAccess` hoy es ~1-2 usuarios — finding A-17 V4 ya recomendó diferirlo; `addImages` es más relevante.)

**Fix propuesto:** Bulk INSERT (`VALUES (...),(...),...`) o batch JDBC; para `setOrder`, un único `UPDATE ... SET position = CASE image_id WHEN ... END`.

**Justificación:**
- **docs/guidelines.md** (Data Access & Performance) — *"Avoid N+1 query patterns. Do not: fetch entities in a loop calling the DAO multiple times"*.
- **docs/anti-patterns.md §2** — N+1 queries (error grave).

---

## A4 — `try/catch` de excepción de negocio en controllers

**Severidad:** MEDIA
**Estado:** ⬜ pendiente

**Localización:** [`ProductController.java:115-121`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProductController.java) (`quote`), [`RentRequestController.java:143-149`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/RentRequestController.java) (`readBytes`)

**Problema:** `ProductController.quote` captura `NoPriceForRentRangeException` y devuelve 422, pero `GlobalExceptionHandler` ya mapea esa excepción (a 409). El catch inline duplica el manejo, **con un status distinto** (422 vs 409). `RentRequestController.readBytes` envuelve `IOException` en `UncheckedIOException` que cae al catch-all `RuntimeException → 500`. `docs/guidelines.md` es explícito: los controllers no manejan excepciones de negocio.

```java
try {
    final RentPriceResult result = productService.computeRentPrice(id, from, to);
    return ResponseEntity.ok(QuoteResponse.from(result));
} catch (NoPriceForRentRangeException e) {
    return ResponseEntity.unprocessableEntity().build();
}
```

**Fix propuesto:** Mover el manejo a un `@ExceptionHandler` (en `ProductControllerAdvice` o `GlobalExceptionHandler`) que devuelva `ResponseEntity.unprocessableEntity()`; mover la lectura de bytes del upload al service.

**Justificación:**
- **docs/guidelines.md** (Error Handling) — *"Controllers must not use try-catch for business errors. All exceptions must be handled via @ControllerAdvice"*.
- **docs/anti-patterns.md** (Checklist negativo) — *"No hay try-catch de excepciones de negocio en controllers"*.

---

## A5 — `recordView` find-then-save race (mitigado por UNIQUE V36)

**Severidad:** MEDIA
**Estado:** ⬜ pendiente

**Localización:** [`ProductViewServiceImpl.java:37-69`](../../../../services/src/main/java/ar/edu/itba/paw/services/ProductViewServiceImpl.java)

**Problema:** Dos requests concurrentes pueden hacer `findByUserAndProduct → empty → save`; el segundo `save` viola la UNIQUE `(user_id, product_id)` de V36, cae en el `catch (RuntimeException)`, **loguea ERROR** (falso positivo de error para una race esperada) y retorna `false`. La integridad está protegida por la constraint, pero la vista se sub-contabiliza y se ensucia el log de errores.

**Fix propuesto:** Upsert atómico (`INSERT ... ON CONFLICT (user_id, product_id) DO UPDATE` en Postgres / `MERGE` en HSQLDB) y catchear `DataIntegrityViolationException` específica a nivel `DEBUG`, no `ERROR`.

**Justificación:**
- **docs/logging.md** (Log levels) — `ERROR` es para fallos inesperados, no para una colisión de constraint esperada bajo concurrencia.
- **docs/anti-patterns.md §4.1 #9** — patrón análogo (cron sin flag idempotente) penalizado.

---

## A6 — `DateRange`/`DateRangeValidator` rechaza un rango de un solo día

**Severidad:** MEDIA
**Estado:** ⬜ pendiente

**Localización:** [`DateRangeValidator.java:19`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/DateRangeValidator.java)

**Problema:** El validador usa `from.isBefore(to)` (estricto), que rechaza `from == to`. Pero `RentServiceImpl.computeTotalDays` es **inclusivo** (`+1`, "May 1→3 = 3 días"), así que un alquiler/pausa de un solo día es válido por dominio pero el form lo rechaza. Inconsistencia entre la regla de validación y la de cómputo. (También aplica a `PauseForm`.)

**Fix propuesto:** `!from.isAfter(to)` (permite mismo día), o documentar explícitamente el requisito de ≥2 días si fuese intencional.

**Justificación:**
- **docs/forms-and-validation.md** — la semántica del rango debe ser explícita y consistente con la del service.
- **docs/domain-and-layering.md** (Single Source of Truth) — la definición de "rango válido" no puede diferir entre validador y service.

---

## L2 — SQL de rating duplicado entre `Product.@Formula` y `ProductJpaDao`

**Severidad:** MEDIA
**Estado:** ⬜ pendiente

**Localización:** [`Product.java:96-99`](../../../../models/src/main/java/ar/edu/itba/paw/models/Product.java) (`@Formula`) y [`ProductJpaDao.java:41-44,343,396`](../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/ProductJpaDao.java) (`AVG_RATING_SUBQUERY`)

**Problema:** La misma expresión SQL "promedio de reviews del producto" vive duplicada en el `@Formula` del modelo y en el subquery del DAO (usado para sort/filtro `minRating`). Si cambia el criterio (excluir spam, ponderar antigüedad), hay que tocar dos lugares que pueden divergir en silencio. Es el mismo tipo de finding que la cátedra nos marcó en TP1 (el `RowMapper` de `Review` que reconstruía `User` duplicando `UserJdbcDao`).

**Fix propuesto:** Extraer la expresión a una constante SQL compartida, o resolver el sort/filtro reutilizando el campo `@Formula` desde JPQL.

**Justificación:**
- **docs/domain-and-layering.md** (Single Source of Truth) — *"Every business rule must have a single authoritative implementation"*.
- **docs/correcciones-cohorte.md §2.1** (Grupo 10 TP1, Persistencia) — finding nominal de duplicación SQL entre capas.

---

## L3 — Transformación de presentación en controllers

**Severidad:** MEDIA
**Estado:** ⬜ pendiente
**Tipo:** PATRÓN (4 sitios)

**Localización:** [`DashboardController.java:88-94`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/DashboardController.java) (`computeTabCounts`), [`RentRequestController.java:69-75`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/RentRequestController.java) (`toReviewView` + formatter al service), [`ProductAvailabilityController.java:64-71`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProductAvailabilityController.java) (`toRanges` con `name+surname`), [`CatalogController.java:124-130`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/CatalogController.java) (normalización `minRating % 0.5`)

**Problema:** Cuatro controllers hacen transformaciones que pertenecen al service: `computeTabCounts` mapea `Map<EnumA,Long> → Map<String,Long>` (idéntico en forma al finding nominal TP1 `computeReviewableRentIds`); `toReviewView` formatea fechas e inyecta un `DateTimeFormatter` al `ReviewService`; `toRanges` concatena `name + " " + surname` (decisión de presentación con matiz de privacidad); `CatalogController` normaliza `minRating` (regla "múltiplo de 0.5"). `docs/domain-and-layering.md` prohíbe transformaciones complejas y lógica en controllers.

> El finding nominal grave TP1 (`CatalogController.parseCategoryFilters`) **sí está migrado** a `productService.buildCategorySizeFilters` (verificado) — esto es deuda residual de menor magnitud, pero `computeTabCounts` es reincidencia-zona del patrón nominal.

**Fix propuesto:** Mover cada transformación al service / a un view-model (`RentDashboardView.getTabCountsBySlug()`, `ReviewView` con `LocalDate` formateado en JSP, `RentRangeView` con `renterDisplayName` resuelto en service, `productService.normalizeMinRating`).

**Justificación:**
- **docs/domain-and-layering.md** (Controllers) — *"Controllers must not perform complex data transformations: filter collections; sort domain data; deduplicate"*.
- **docs/correcciones-cohorte.md §2.1** — `DashboardController.computeReviewableRentIds` y `CatalogController.parseCategoryFilters` fueron findings nominales del Grupo 10.

---

## L4 — `computeProgressBar` (CSS modifiers de UI) en `RentServiceImpl`

**Severidad:** MEDIA
**Estado:** ⬜ pendiente

**Localización:** [`RentServiceImpl.java:649-694`](../../../../services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java)

**Problema:** `computeProgressBar(RentStatus)` decide los CSS modifiers (`"future"`, `"active"`, `"done"`, `"error"`) de cada nodo/conector del progress bar, consumidos directamente como clases CSS en `manage.jsp:235`. Es decisión puramente de presentación viviendo en el service.

**Fix propuesto:** Mover a un método del DTO `RentManageView` o a `RentStatus.getProgressView()` (la lógica de qué etapa está activa es del dominio; los nombres de clase CSS son de la vista — el enum puede exponer el estado y el tag derivar la clase).

**Justificación:**
- **docs/domain-and-layering.md** (Services / DTOs) — el service no debe emitir tokens de presentación (clases CSS).

---

## M1 — Setters sensibles sin callers (`setRole/setEnabled/setInvitedAsAdmin`, `setStatus`)

**Severidad:** MEDIA
**Estado:** ⬜ pendiente

**Localización:** [`User.java:335-338`](../../../../models/src/main/java/ar/edu/itba/paw/models/User.java), [`Product.java:150-151`](../../../../models/src/main/java/ar/edu/itba/paw/models/Product.java)

**Problema:** Verificado por grep: **cero callers en producción** de `setRole`, `setEnabled`, `setInvitedAsAdmin` (los cambios legítimos pasan por `changeRole`, `deactivate`/`reactivate`, `acceptAdminInvite`). Son dead code, y como `User` usa field-access de Hibernate, persisten al flush — un `loggedUser.setRole(ADMIN)` desde cualquier capa escalaría privilegios. No hay vector activo (no se llaman), pero son un footgun latente que el plan `plan_user-domain-methods-m3.md` (M-13 V4) buscaba eliminar; quedaron sin migrar. `Product.setStatus`/`setStatusBeforeReview` igual: permiten saltear la state machine.

```java
public void setCbu(final String cbu) { this.cbu = cbu; }            // tiene callers de test (justificado)
public void setEnabled(final boolean enabled) { this.enabled = enabled; }       // 0 callers
public void setInvitedAsAdmin(final boolean invitedAsAdmin) { ... }             // 0 callers
public void setRole(final UserRole role) { this.role = role; }                  // 0 callers — vector latente
```

**Fix propuesto:** Eliminar `setRole`/`setEnabled`/`setInvitedAsAdmin` (el Builder cubre los fixtures de test); reemplazar `Product.setStatus`/`setStatusBeforeReview` por métodos intencionales (`activate`/`pause`/`delete`/`enterReview`/`exitReview`).

**Justificación:**
- **docs/architecture.md** (Coding Style — Models) — *"The mutation surface should stay in the service layer"*.
- **docs/security.md** — autorización declarativa; un `setRole` libre rompe el ACL.

---

## M2 — Modelos con fechas formateadas como `String`

**Severidad:** MEDIA
**Estado:** ⬜ pendiente
**Tipo:** PATRÓN (3 modelos)

**Localización:** [`BlockedDateRange.java:6-7`](../../../../models/src/main/java/ar/edu/itba/paw/models/BlockedDateRange.java), [`ReviewView.java:8`](../../../../models/src/main/java/ar/edu/itba/paw/models/ReviewView.java), [`SpecialPriceView.java:5-7`](../../../../models/src/main/java/ar/edu/itba/paw/models/SpecialPriceView.java)

**Problema:** Tres modelos guardan fechas (y un monto) ya formateadas como `String`. `docs/views-and-jsp.md` lo cita textualmente como anti-pattern. El síntoma sistémico: `ReviewService.getReviewViewsByProduct` se ve obligado a recibir un `DateTimeFormatter` como parámetro (contaminando el contrato del service con presentación), y `SpecialPriceView` es además **dead code** (cero consumidores).

**Fix propuesto:** Cambiar los campos a `LocalDate`/`LocalDateTime`/`BigDecimal`; eliminar el `DateTimeFormatter` de la firma de `ReviewService`; formatear en JSP (`<fmt:formatDate>`); borrar `SpecialPriceView`.

**Justificación:**
- **docs/views-and-jsp.md** (Antipatterns) — *"Modelos del dominio con fechas formateadas como `String` — el formateo es responsabilidad de la vista, no del modelo"*.
- **docs/domain-and-layering.md** (Views) — el formateo de fechas pertenece a la vista.

---

## V1 — 688 colores HEX hardcodeados fuera de `colors.css`

**Severidad:** MEDIA
**Estado:** ⬜ pendiente
**Tipo:** PATRÓN (17 archivos CSS, 688 ocurrencias)

**Localización:** [`webapp/src/main/webapp/css/`](../../../../webapp/src/main/webapp/css/) — peores: `badges.css`, `dashboard.css` (incl. bloque dark-mode), `reviews.css`, `cards.css`, `publish.css`, `buttons.css`, `typography.css:12`, `calendar.css:116,172,186,220`.

**Problema:** Verificado: 688 literales `#rrggbb` en 17 archivos CSS distintos de `colors.css`. `docs/design-system.md §2` es explícito (verificado, línea 25): *"Todos los tokens viven en `colors.css` ... **Nunca** hardcodear valores HEX en otros archivos — usar la variable"*. Los hex hardcodeados rompen el dark mode (las celdas afectadas no recambian con `:root[data-theme="dark"]`).

**Fix propuesto:** Reemplazar cada literal por el token semántico de `colors.css` (`var(--color-...)`). Es un sweep mecánico; priorizar los bloques dentro de selectores de dark-mode.

**Justificación:**
- **docs/design-system.md §2** — regla explícita del proyecto (688 violaciones).
- **docs/guidelines.md** (CSS Guidelines) — separación de concerns; consistencia del tema.

---

## V2 — Operador EL `+=` (inexistente) en tags de tipografía

**Severidad:** MEDIA
**Estado:** ⬜ pendiente
**Tipo:** PATRÓN (5 tags)

**Localización:** [`h1.tag:12,13`](../../../../webapp/src/main/webapp/WEB-INF/tags/h1.tag), `h2.tag:10`, `h3.tag:12`, `h4.tag:10`, [`p.tag:13`](../../../../webapp/src/main/webapp/WEB-INF/tags/p.tag)

**Problema:** Verificado:
```jsp
<c:set var="colorClass" value="${not empty c ? 'text-color-' += c : ''}" />
```
EL **no tiene operador `+=`** (sólo `+` aritmético). La expresión no produce la concatenación esperada → `colorClass` queda mal formado y la clase de color probablemente no se aplica. Es reincidencia interna (ya señalado en `ui-ux/fix-ui-improvements.md`).

**Fix propuesto:** Concatenar con `fn:` o composición de strings EL válida:
```jsp
<c:set var="colorClass" value="${not empty c ? 'text-color-'.concat(c) : ''}" />
```
(o construir la clase con `<c:choose>` / `fn:`).

**Justificación:**
- **docs/views-and-jsp.md** (EL quick reference) — operadores válidos de EL; `+=` no existe.

---

## V3 — `effectivePriceAt` (qué precio aplica) implementado en JS

**Severidad:** MEDIA
**Estado:** ⬜ pendiente

**Localización:** [`calendar-shared.js:116-122`](../../../../webapp/src/main/webapp/assets/js/calendar-shared.js)

**Problema:** Verificado: la función decide qué precio (especial vs default) aplica en una fecha — regla de negocio que el server ya resuelve en `ProductServiceImpl.computeRentPrice`. Está duplicada en JS. Atenuante: el total real cobrado lo computa `GET /products/{id}/quote` server-side; el JS solo pinta el label de la celda del calendario. Pero es lógica de dominio duplicada en la vista, reincidencia-zona del finding de precios TP1.

**Fix propuesto:** El server entrega el precio ya resuelto por fecha (DTO `{from, to, amount}`); el JS sólo hace lookup.

**Justificación:**
- **docs/domain-and-layering.md** (Views & JavaScript) — *"They must NOT: decide which price applies; apply fallback rules"*.
- **docs/anti-patterns.md §3.1 #1** — lógica de negocio en vistas (error conceptual grave); reincidente.

---

## V4 — `rent-card.tag` postea con `<form>` crudo en vez de `<form:form>`

**Severidad:** MEDIA
**Estado:** ⬜ pendiente

**Localización:** [`rent-card.tag:170-179`](../../../../webapp/src/main/webapp/WEB-INF/tags/rent-card.tag)

**Problema:** Verificado: el respond de provider usa `<form action=...>` HTML crudo con `<input type="hidden" name="accepted" value="false"/>`, mientras el controller recibe `@Valid @ModelAttribute("rentResponseForm") RentResponseForm`. No usa `<form:form modelAttribute="rentResponseForm">`. (Justificación NO-CSRF: la convención del proyecto para forms validados es `<form:form>` + `<form:errors>`; ver plan WB-8 `0_Plans/rents/plan_fix-wb8-rent-response-form.md`.) El impacto real es bajo porque `accepted` es un hidden con valor fijo (no hay input de usuario que pueda fallar validación), pero rompe la convención y no inicializa el form via `@ModelAttribute`.

**Fix propuesto:** Migrar a `<form:form modelAttribute="rentResponseForm">` con `<form:hidden path="accepted"/>` y agregar `@ModelAttribute("rentResponseForm")` factory en el controller (ya existe el plan WB-8).

**Justificación:**
- **docs/forms-and-validation.md** (Controller-side rules) — forms validados usan la Spring form taglib + `BindingResult`.

---

## V5 — `<link>` Bootstrap CSS roto en `head.jsp`

**Severidad:** MEDIA
**Estado:** ⬜ pendiente

**Localización:** [`head.jsp:38`](../../../../webapp/src/main/webapp/WEB-INF/views/layout/head.jsp)

**Problema:** El `<link rel="stylesheet" ...bootstrap.min.css ...>` tiene un `...` literal sobrante en el markup y perdió los atributos `integrity`/`crossorigin` (SRI) que el `<script>` hermano (línea 40) sí tiene. Afecta las 41 páginas. (SRI es defensa-en-profundidad; el `...` es markup mal formado.)

**Fix propuesto:** Reparar el `<link>` con su `integrity`/`crossorigin` correctos (espejo del `<script>`).

**Justificación:**
- **docs/views-and-jsp.md** — markup correcto y consistente; el `<script>` ya usa SRI.

---

## T1 — `em.flush()` faltante antes de `JdbcTestUtils` en tests JPA de write

**Severidad:** MEDIA
**Estado:** ⬜ pendiente
**Tipo:** PATRÓN (~8 test classes)

**Localización:** [`RentJpaDaoTest.java:115`](../../../../persistence/src/test/java/ar/edu/itba/paw/persistence/RentJpaDaoTest.java), `BlockJpaDaoTest`, `PriceJpaDaoTest`, `ProductJpaDaoTest`, `FavoriteJpaDaoTest`, `ImageJpaDaoTest`, `ProductImagesJpaDaoTest`, `ProductViewJpaDaoTest`. (Los que **sí** flushean — positivo: `AdminActionJpaDaoTest`, `LocationJpaDaoTest`, `ReportJpaDaoTest`.)

**Problema:** Los tests de write hacen `dao.createX(...)` seguido de `JdbcTestUtils.countRowsInTableWhere(...)` sin `em.flush()`. Hoy no produce falso positivo porque `em.persist` con `GenerationType.IDENTITY` fuerza el INSERT inmediato, pero para mutaciones por dirty-checking (sin flush) el cambio queda en el first-level cache y `JdbcTestUtils` leería estado viejo. La trampa TP2 (`docs/correcciones-cohorte.md §4.1 #8`) existe para no depender de ese detalle.

**Fix propuesto:** `em.flush();` antes de cada assert de `JdbcTestUtils` que sigue a una mutación.

**Justificación:**
- **docs/testing.md** (Schema parity / Hibernate) y **docs/correcciones-cohorte.md §4.1 #8** — *"Tests de Hibernate sin `em.flush()` antes del assert"* (grupo 5 corrector B).

---

## T2 — `Mockito.verify` encubierto vía `argThat` / `thenAnswer+setField`

**Severidad:** MEDIA
**Estado:** ⬜ pendiente
**Tipo:** PATRÓN (3 test classes)

**Localización:** [`RentServiceImplTest.java:1166`](../../../../services/src/test/java/ar/edu/itba/paw/services/RentServiceImplTest.java), [`ProductServiceImplTest.java:691,725`](../../../../services/src/test/java/ar/edu/itba/paw/services/ProductServiceImplTest.java) (`argThat` que valida los args forwardeados), [`LocationServiceImplTest.java:97,133`](../../../../services/src/test/java/ar/edu/itba/paw/services/LocationServiceImplTest.java) (`thenAnswer` + `ReflectionTestUtils.setField` para mutar el arg).

**Problema:** `argThat` condicional sobre los argumentos pasados al mock (el propio comentario en `ProductServiceImplTest` lo admite: *"argThat enforces the service forwarded the trimmed query"*) valida **implementación** (qué args se forwardearon), no comportamiento observable — es `Mockito.verify` encubierto. `thenAnswer + setField` muta el argumento por reflection, variante del `AtomicReference + doAnswer` que la cátedra ya nos marcó nominalmente en TP1. Reincidencia.

**Fix propuesto:** Reemplazar por mocks planos (`thenReturn(valorEsperado)`) y assertar el **valor de retorno** del service.

**Justificación:**
- **docs/testing.md** (Why no `Mockito.verify` / `Mockito.spy`) — validar comportamiento, no implementación.
- **docs/correcciones-cohorte.md §2.1** — `AtomicReference + doAnswer` fue finding nominal del Grupo 10 TP1.

---

## T4 — Tests de métodos passthrough

**Severidad:** MEDIA
**Estado:** ⬜ pendiente
**Tipo:** PATRÓN

**Localización:** [`BlockServiceImplTest.java`](../../../../services/src/test/java/ar/edu/itba/paw/services/BlockServiceImplTest.java) (`createBlock`/`findById`/`getBlocksByProduct`), [`ImageServiceImplTest.java:172`](../../../../services/src/test/java/ar/edu/itba/paw/services/ImageServiceImplTest.java) (`deleteById`/`deleteByIds`), `ProductImageServiceImplTest` (`findByProductId(s)`), `LocationServiceImplTest:272` (`findFeatured`).

**Problema:** Varios tests ejercitan métodos que son passthroughs triviales al DAO (sólo loguean y delegan). `docs/testing.md` dice que esos no deben testearse a nivel service — duplica el test del DAO y, en los casos de `deleteById`, probar "una excepción del mock se propaga" testea la JVM, no comportamiento.

**Fix propuesto:** Eliminar los tests passthrough; concentrar la cobertura de service en métodos con lógica.

**Justificación:**
- **docs/testing.md** (What to test in services) — *"If a service method is a passthrough to a DAO, do not write a service test"*.

---

## T5 — Coverage gap: `createManualBlock`/`deleteManualBlock` sin tests

**Severidad:** MEDIA
**Estado:** ⬜ pendiente

**Localización:** [`BlockServiceImplTest.java`](../../../../services/src/test/java/ar/edu/itba/paw/services/BlockServiceImplTest.java) vs [`BlockServiceImpl.java:72-94`](../../../../services/src/main/java/ar/edu/itba/paw/services/BlockServiceImpl.java)

**Problema:** Los 5 tests existentes cubren passthroughs (ver T4), pero los 3 métodos con lógica real quedan sin tests: `createManualBlock` (rechaza fecha pasada → `InvalidBlockDateException`), `deleteManualBlock` (ownership/integridad → `ResourceNotFoundException` ×2), `getBlockedDateRanges` (fusión de 2 colecciones). Cero `assertThrows` en el archivo.

**Fix propuesto:** Agregar ≥5 tests (happy + unhappy de `createManualBlock`/`deleteManualBlock`).

**Justificación:**
- **docs/testing.md** (Required test coverage) — cada método mutador con happy path + un test por business rule rejection.

---

## B1 — `ObjectMapper`/Jackson usado en `WebConfig` sin declarar en POM

**Severidad:** MEDIA
**Estado:** ⬜ pendiente

**Localización:** [`WebConfig.java:49,161-163`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java)

**Problema:** `@Bean ObjectMapper` + `import com.fasterxml.jackson.databind.ObjectMapper` pero ningún POM declara `jackson-databind` explícitamente — entra sólo como transitiva. Si una dependencia upstream deja de traerlo, la app falla en startup. (= finding B-05 V4, aún abierto.)

**Fix propuesto:** Agregar `<jackson.version>` al `<properties>` del POM padre + entry en `<dependencyManagement>` + referencia en `webapp/pom.xml`.

**Justificación:**
- **docs/setup.md** (Dependency Management) — toda dependencia usada se declara explícitamente (versión en el padre, referencia en el hijo).

---

## B3 — `<pluginManagement>` duplicado en 6 POMs hijos

**Severidad:** MEDIA
**Estado:** ⬜ pendiente
**Tipo:** PATRÓN (6 POMs)

**Localización:** [`models/pom.xml:50-89`](../../../../models/pom.xml), `persistence-contracts/pom.xml:26-67`, `persistence/pom.xml:93-135`, `service-contracts/pom.xml:26-68`, `services/pom.xml:117-159`, `webapp/pom.xml:173-217`

**Problema:** El mismo bloque de 9 plugin versions (`maven-clean/resources/compiler/jar/install/deploy/site/...`) está duplicado idéntico en 6 POMs (~480 LOC). El root sólo gestiona `maven-surefire-plugin`. Mismo principio DRY que las dependency versions (que la cátedra penalizó como grave en TP1).

**Fix propuesto:** Mover el `<pluginManagement>` entero al `<build>` del POM padre; eliminar de los hijos.

**Justificación:**
- **docs/setup.md** (Dependency Management) — centralización en el padre; aplica también a `<pluginManagement>`.
- **docs/anti-patterns.md** (Severidad: error grave) — versiones en poms hijos.

---

## B4 — `logback-test.xml` en `src/main/resources`

**Severidad:** MEDIA
**Estado:** ⬜ pendiente

**Localización:** [`webapp/src/main/resources/logback-test.xml`](../../../../webapp/src/main/resources/logback-test.xml) + [`webapp/pom.xml:163-172`](../../../../webapp/pom.xml) (`<packagingExcludes>`)

**Problema:** El dev config (con `org.hibernate.SQL=DEBUG` + `org.hibernate.orm.jdbc.bind=TRACE` — SQL y parámetros en claro) vive en `src/main/resources`, no en `src/test/resources`. Logback prefiere `logback-test.xml` sobre `logback.xml` si lo encuentra en el classpath. La **única** defensa contra que entre al WAR de prod es la regla `<packagingExcludes>**/logback-test.xml</packagingExcludes>` por nombre exacto. Está mitigado hoy, pero un rename del archivo rompería el exclude silenciosamente y filtraría DEBUG/TRACE a prod (la cátedra gradúa "logging DEBUG en prod" como grave).

**Fix propuesto:** Renombrar a `logback-dev.xml` y referenciarlo explícito en `mvn jetty:run` (`-Dlogback.configurationFile=logback-dev.xml`), o moverlo a `src/test/resources/` — así nunca depende del exclude por nombre.

**Justificación:**
- **docs/logging.md** (Dev vs prod Logback configs) — la exclusión vía `maven-war-plugin` evita que el DEBUG config filtre a prod; el riesgo de regresión por rename es real.
- **docs/anti-patterns.md** — loguear a DEBUG/INFO en prod (error conceptual grave).

---

## Hallazgos BAJA

Cada uno con 1 referencia canónica; detalle compacto.

- **C1 — `@PathVariable` sin nombre en `FavoritesController`** ([`:45,56`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/FavoritesController.java)). `addFavorite`/`removeFavorite` usan `@PathVariable final Long productId` sin `("productId")`. Reincidente B-06 V4 (aún abierto). **docs/guidelines.md** (`@PathVariable` — name your parameters). Fix: `@PathVariable("productId")`.
- **C2 — Dead code en advice + service.** [`ProductControllerAdvice.handleReviewError`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProductControllerAdvice.java) está scoped a `ProductController`, pero el flujo de review vive en `RentRequestController` → nunca dispara. [`findEligibleRentForReview`](../../../../service-contracts/src/main/java/ar/edu/itba/paw/services/ReviewService.java) está declarado en 4 capas (contract+impl+DAO contract+DAO) sin un solo caller. **docs/guidelines.md** (Repository hygiene). Fix: eliminar ambos.
- **C3 — `RentJdbcDaoTest` zombi.** Verificado: 4 líneas, 0 `@Test`; reemplazado por `RentJpaDaoTest`. **docs/anti-patterns.md** (archivos basura / tests comentados). Fix: borrar.
- **C4 — `@ComponentScan` solapado + `PasswordEncoder` mal ubicado.** [`WebConfig.java:55`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java) escanea `webapp.auth` que `WebAuthConfig.java:36` ya cubre; `PasswordEncoder` (`:156`) es auth y debería vivir en `WebAuthConfig`. **docs/architecture.md** (Configuration). Fix: quitar `webapp.auth` del scan de `WebConfig`; mover `passwordEncoder` a `WebAuthConfig`.
- **M3 — `Image.getBytes()` / `Page.getContent()` sin copia defensiva.** [`Image.java:40`](../../../../models/src/main/java/ar/edu/itba/paw/models/Image.java) retorna el `byte[]` interno; [`Page.java:17`](../../../../models/src/main/java/ar/edu/itba/paw/models/Page.java) retorna la lista mutable. `User.getFavorites()`/`Product.getImages()` ya usan `Collections.unmodifiableList`. **docs/anti-patterns.md** (Listas mutables entre capas). Fix: `bytes.clone()` / `List.copyOf`.
- **A7 — `countRepeatRenters` cuenta en memoria.** [`RentJpaDao.java:413`](../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/RentJpaDao.java) trae los renter-IDs y hace `.size()` en Java en vez de `COUNT(*)` de un subquery. **docs/anti-patterns.md §4.1 #5**. Fix: `COUNT(*)` envolviendo el `GROUP BY ... HAVING`.
- **B2 — `.gitignore` incompleto.** Falta `*.iml`, `bin/`, `out/`, `.vscode/`, `webapp/logs/`. **docs/guidelines.md** (Repository hygiene). (= B-02 V4.) Fix: agregar entries.
- **I1 — ~30 keys i18n huérfanas.** `footer.howToPublish.*`, `adminInvite.accept.*`, `admin.products.{delete,pause}.*`, etc., definidas en los 3 bundles pero nunca consumidas (confirmado tras descartar ~266 falsos positivos de keys resueltas dinámicamente / Bean-Validation). **docs/views-and-jsp.md** (i18n). Fix: barrido en los 3 bundles a la vez (preservar paridad).
- **T6 — `test.sql` huérfano/stale.** [`persistence/src/test/resources/test.sql`](../../../../persistence/src/test/resources/test.sql) no es referenciado por `TestConfiguration` (que sólo carga `schema.sql`+`populator.sql`) y divergió del schema actual. **docs/testing.md** (Persistence tests). Fix: eliminar.
- **B5 — Versiones obsoletas.** `PostgreSQL92Dialect` ([`WebConfig.java:195`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java)), SLF4J 1.7.5 + Logback 1.1.2 ([`pom.xml:31-32`](../../../../pom.xml)), `logback-ext-spring` 0.1.1 (2014, para Spring 3.x). **docs/setup.md** (versiones en el padre — deuda, no error). Fix: subir a `PostgreSQL10Dialect`, SLF4J 1.7.36, Logback 1.2.13; verificar si `logback-ext-spring` se usa.

---

## Apéndice A — Hallazgos descartados durante la validación

| ID propuesto | Agente | Severidad inicial | Razón del descarte |
|---|---|---|---|
| H2 A-08 | H2-PERSISTENCE | MEDIA | **Falso positivo.** Afirmó *"no existe `UserJpaDaoTest`"*; el inventario y `ls` confirman que `UserJpaDaoTest.java`, `ReportJpaDaoTest.java`, `ReviewJpaDaoTest.java`, `RentJpaDaoTest.java` **sí existen**. El propio agente dudó en su output (líneas 310-312). |
| H6-07 | H6-INFRA | MEDIA | **Refutado por evidencia más fuerte.** Reportó "drift de keys i18n" basándose sólo en conteo de líneas (1966/1977/2001). H8-I18N hizo el **diff key-a-key real**: paridad perfecta (1574 keys idénticas en los 3 bundles, 0 faltantes). El delta de líneas son comentarios/blancos. |
| CSRF disabled | H4, varios | — | Excluido por skill rule §5: `WebAuthConfig.csrf(...disable)` es decisión consciente del equipo; `${_csrf.*}` en JSPs no es dead code. |
| `application.properties` | H6, varios | — | Excluido por skill rule §6: fuera de scope (contiene credenciales reales). Sí se reportó lo inferible del Java (B1 Jackson). |
| "Observaciones positivas" H6 (~25) | H6-INFRA | — | El propio agente las marcó como ⚠️ no-findings (BOM correcto, `@DependsOn(flyway)`, `additivity=false`, `commons-fileupload` ya migrado, etc.). No son hallazgos. |
| H6-43 severidad ALTA "MultipartFile en services" | H6-INFRA | ALTA | **Matizado, no descartado.** El leak de `spring-web` es real (→ L1) pero el uso es `HtmlUtils` (escaping), no `MultipartFile`/`HttpServletRequest`. Se mantiene como L1 ALTA por la frontera de capa + reincidencia B6, con la precisión del uso real. |

---

## Apéndice B — Verificación de build

```text
mvn clean compile → (no ejecutado en esta pasada — auditoría estática)
mvn test          → (no ejecutado en esta pasada)
```

> El estado vivo `../ESTADO.md` reporta `mvn test` verde (338 persistencia + 344 servicios) al cierre de V4. Esta auditoría es estática sobre `caafdf0` (working tree limpio); ningún hallazgo introduce cambios. Se recomienda correr `mvn clean test` antes de aplicar fixes para fijar la línea base.

---

## Apéndice C — Glosario de referencias

- **`CLAUDE.md`** — instrucciones top-level del repo.
- **`docs/architecture.md`** — citado en S1(implícito), A1, L4, M1, B1, C4.
- **`docs/security.md`** — citado en S1, S3, M1.
- **`docs/guidelines.md`** — citado en L1, A3, A4, V1, C1, M3, B5.
- **`docs/domain-and-layering.md`** — citado en A2, A6, L2, L3, L4, M2, V3.
- **`docs/forms-and-validation.md`** — citado en A6, V4.
- **`docs/views-and-jsp.md`** — citado en A2, M2, V2, V5, I1.
- **`docs/logging.md`** — citado en S2, A5, B4.
- **`docs/testing.md`** — citado en T1, T2, T4, T5, T6.
- **`docs/setup.md`** — citado en L1, B1, B3, B5.
- **`docs/design-system.md`** — citado en V1 (§2: tokens en `colors.css`, nunca HEX literal).
- **`docs/anti-patterns.md`** — citado en A1, A3, A4, A5, A7, V3, M3, B2, B3, B4, C3.
- **`docs/correcciones-cohorte.md`** — citado en L1 (§4.2 reinc. B6), L2/L3 (§2.1 Grupo 10), S2, T1 (§4.1 #8), T2 (§2.1), V3.
- **`PAW_Directives.md`** — `~/Desktop/ITBA/26-1C/PAW/paw-2026a-10/PAW_Directives.md`.
- **Wiki:** `~/Desktop/ITBA/26-1C/PAW/PAW_Obsidian/wiki/` — `concepts/spring-security.md`, `concepts/hibernate-jpa.md`, `concepts/testing-practices.md`, `analyses/errores-comunes-tp1.md`, `sources/correcciones-segunda-entrega.md`.

---

*Outputs crudos de los 16 agentes en [`meta/raw-agent-outputs/`](meta/raw-agent-outputs/). Planes individuales de los ALTOS en [`alta/`](alta/).*
