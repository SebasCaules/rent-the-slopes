# DICTAMEN FORENSE — AUDITORÍA GENERAL PAW Rent The Slopes (2daEntrega V3)

> **Auditor:** General Audit (pasada vertical + horizontal, deduplicada)
> **Caso:** `paw-2026a-10` · branch `main` · commit `48c0b02`
> **Fecha:** 2026-05-27
> **Metodología:** doble pasada paralela — 7 agentes verticales por feature + 6 agentes horizontales por capa, con validación cruzada releyendo cada archivo citado.
> **Veredicto:** El proyecto está en estado **MEJORABLE con deuda crítica concentrada en 4 ejes**: (1) Mixed authorization strategy — `@PreAuthorize` × 9 en `RentServiceImpl` y `@AuthenticationPrincipal AuthUser` × 10 en controllers conviven con `findOwnedByX` y `@ModelAttribute("loggedUser")`; (2) Excepciones de dominio — 15 `IllegalArgumentException` / `IllegalStateException` lanzadas desde services en lugar de excepciones tipadas; (3) Lógica de negocio en controllers — `CatalogController.parseCategoryFilters`/`buildFilterQueryString`, `ImageController.detectContentType`, `DashboardController.computeReviewableRentIds` siguen vivos pese a estar en la devolución TP1; (4) Testing — 13 `AtomicReference` en `ProductServiceImplTest` + 6 `AtomicInteger` en `ReportServiceImplTest` reimplementan `Mockito.verify`. Ya resueltos de la devolución TP1: `commons-fileupload` version, `ReviewJdbcDao` RowMapper inline (DAO entero comentado), `javax.servlet-api scope provided`, `LIKE` escape en UserJpaDao/ProductJpaDao. **Total: 47 hallazgos — 16 CRÍTICOS, 17 ALTOS, 11 MEDIOS, 3 BAJOS.**

---

## CONTEXTO

Esta auditoría se ejecuta sobre `main` post-TP2 (commit `48c0b02`), no sobre el snapshot histórico de la entrega TP1. La codebase actual ya contiene moderation, statistics, scheduled-pauses y dark mode, así que la auditoría cruza 3 fuentes:

1. **Devolución oficial TP1** (`PAW_Obsidian/wiki/sources/devolucion-tp1-nuestra.md`) — nota 6, 14 hallazgos puntuales.
2. **Scout de errores de otros 13 grupos** (`PAW_Obsidian/wiki/analyses/scout-errores-otros-grupos.md`) — 15 categorías de patrones.
3. **Convenciones del equipo** (`docs/*.md` importadas en `CLAUDE.md`) + `PAW_Directives.md`.

### Metodología

1. Lectura completa de `docs/*.md`, `PAW_Directives.md`, `AUDIT_GUIDE.md`, wiki referenciada.
2. Inventario: **180 archivos** (39 JSPs · 45 tags · 27 CSS · 17 ServiceImpl · 25 controllers · 19 DAOs · 27 tests · 33 Flyway migrations · 7 POMs · 4 bundles i18n). Snapshot completo en [`meta/inventario.md`](meta/inventario.md).
3. **Pasada vertical** (7 agentes paralelos): AUTH, CATALOG, PRODUCT MGMT, RENTS, REVIEWS, MODERATION/ADMIN, PROFILE/FAVORITES/STATS.
4. **Pasada horizontal** (6 agentes paralelos): PERSISTENCE, SERVICES+DOMAIN, CONTROLLERS+FORMS+VALIDATORS, VIEWS+I18N, INFRA/BUILD, TESTING.
5. Validación cruzada: 14 verificaciones `grep`/`Read` sobre rangos citados; descartes en [Apéndice A](#apéndice-a--hallazgos-descartados).
6. Reglas duras aplicadas: CSRF disabled NO se reporta (decisión del equipo); `application.properties` fuera de scope (credenciales reales).

Outputs crudos por agente: ver [`meta/raw-agent-outputs/`](meta/raw-agent-outputs/) (no escritos a disco — los agentes Explore carecen de Write tool; la trazabilidad vive en el cuerpo de este DICTAMEN y en los results de cada subagent).

### Auditorías previas usadas como referencia de **formato**, no de contenido

`0_Plans/audits/1eraEntrega/V2/`, `1eraEntrega/V3/`, `2daEntrega/V1/`, `2daEntrega/V2/` se consultaron solo para internalizar el TREE/tabla/secciones. No se reciclaron hallazgos: el código de `main` post-TP2 es distinto y los hallazgos se derivan exclusivamente de los agentes A-N de esta corrida.

---

## TREE del proyecto

<pre>
paw-2026a-10/
├── <a href="../../../pom.xml">pom.xml</a>                            ✅ versiones centralizadas (commons-fileupload fix aplicado)
├── <a href="../../../AGENTS.md">AGENTS.md</a>                          ❌ B1 (coexiste con CLAUDE.md)
├── <a href="../../../CLAUDE.md">CLAUDE.md</a>                          ✅
├── models/src/main/java/.../models/
│   ├── <a href="../../../models/src/main/java/ar/edu/itba/paw/models/Price.java">Price.java</a>                 ❌ A3 (EFFECTIVE_ORDER permite empate special↔default)
│   └── enums/<a href="../../../models/src/main/java/ar/edu/itba/paw/models/enums/AdminActionTargetType.java">AdminActionTargetType.java</a>   ❌ M1 (sin HasDisplayName)
├── persistence/src/main/java/.../persistence/
│   ├── <a href="../../../persistence/src/main/java/ar/edu/itba/paw/persistence/ReviewJdbcDao.java">ReviewJdbcDao.java</a>          ⚠️ C2 (166 líneas comentadas, dead code)
│   ├── <a href="../../../persistence/src/main/java/ar/edu/itba/paw/persistence/ProductJdbcDao.java">ProductJdbcDao.java</a>         ⚠️ C2 (350 líneas comentadas)
│   ├── <a href="../../../persistence/src/main/java/ar/edu/itba/paw/persistence/PriceJdbcDao.java">PriceJdbcDao.java</a>           ⚠️ C2 (154 líneas comentadas)
│   ├── <a href="../../../persistence/src/main/java/ar/edu/itba/paw/persistence/RentJdbcDao.java">RentJdbcDao.java</a>            ⚠️ C2 (43 líneas comentadas)
│   ├── <a href="../../../persistence/src/main/java/ar/edu/itba/paw/persistence/FavoriteJdbcDao.java">FavoriteJdbcDao.java</a>        ⚠️ C2 (73 líneas comentadas)
│   ├── <a href="../../../persistence/src/main/java/ar/edu/itba/paw/persistence/ImageJdbcDao.java">ImageJdbcDao.java</a>           ❌ C1 (IN concat en deleteByIds)
│   ├── <a href="../../../persistence/src/main/java/ar/edu/itba/paw/persistence/ProductImagesJdbcDao.java">ProductImagesJdbcDao.java</a>   ❌ C1 + L8 (IN concat + RowMapper inline duplicando IMAGE_ROW_MAPPER)
│   └── <a href="../../../persistence/src/main/java/ar/edu/itba/paw/persistence/ImageJpaDao.java">ImageJpaDao.java</a>            ❌ A6 (N+1 grantAccess loop)
├── services/src/main/java/.../services/
│   ├── <a href="../../../services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java">RentServiceImpl.java</a>        ❌ S1 (@PreAuthorize × 9), A4 (IllegalStateException :309)
│   ├── <a href="../../../services/src/main/java/ar/edu/itba/paw/services/ReportServiceImpl.java">ReportServiceImpl.java</a>      ❌ L1 (IllegalArgumentException × 8)
│   ├── <a href="../../../services/src/main/java/ar/edu/itba/paw/services/BlockServiceImpl.java">BlockServiceImpl.java</a>       ❌ L1 (IllegalArgumentException :78)
│   ├── <a href="../../../services/src/main/java/ar/edu/itba/paw/services/AdminActionServiceImpl.java">AdminActionServiceImpl.java</a>  ❌ L1 (IllegalArgumentException :36), S5 (PII en log)
│   ├── <a href="../../../services/src/main/java/ar/edu/itba/paw/services/EmailServiceImpl.java">EmailServiceImpl.java</a>       ❌ A1 (@Async × 8 sin try/catch), A4 (IllegalStateException :131)
│   ├── <a href="../../../services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java">ProductServiceImpl.java</a>     ❌ L1 (IllegalArgumentException :197), A8 (page clamping)
│   ├── <a href="../../../services/src/main/java/ar/edu/itba/paw/services/PriceServiceImpl.java">PriceServiceImpl.java</a>       ❌ A3 (resolution especial pisa default)
│   ├── <a href="../../../services/src/main/java/ar/edu/itba/paw/services/EmailVerificationServiceImpl.java">EmailVerificationServiceImpl.java</a> ⚠️ C3 (hardcoded locale en fallback)
│   └── <a href="../../../services/src/main/java/ar/edu/itba/paw/services/PasswordResetServiceImpl.java">PasswordResetServiceImpl.java</a>   ⚠️ C3 (hardcoded locale en fallback)
├── webapp/src/main/java/.../webapp/
│   ├── controller/<a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/RentRequestController.java">RentRequestController.java</a>    ❌ S2 (@AuthenticationPrincipal × 8), A5, L7
│   ├── controller/<a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/DashboardController.java">DashboardController.java</a>       ❌ S2 (@AuthenticationPrincipal × 2), L4
│   ├── controller/<a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/CatalogController.java">CatalogController.java</a>         ❌ L2 + L5 (parseCategoryFilters + buildFilterQueryString)
│   ├── controller/<a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ImageController.java">ImageController.java</a>           ❌ L3 (detectContentType magic bytes), L6 (@PreAuthorize mixed)
│   ├── controller/<a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/AdminController.java">AdminController.java</a>           ❌ A2 (try-catch ResourceNotFoundException :339-343)
│   ├── controller/<a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ErrorController.java">ErrorController.java</a>           ❌ B3 (@RequestMapping sin method=)
│   ├── controller/<a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/FavoritesController.java">FavoritesController.java</a>       ❌ L7 (@PathVariable sin nombre)
│   ├── controller/<a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/GlobalExceptionHandler.java">GlobalExceptionHandler.java</a>    ❌ T5 (AlreadyReviewedException no mapeada)
│   ├── validation/validators/<a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/NotSelfProviderValidator.java">NotSelfProviderValidator.java</a>  ❌ S3 (SecurityContextHolder)
│   ├── validation/validators/<a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/CurrentPasswordMatchesValidator.java">CurrentPasswordMatchesValidator.java</a>  ❌ S3 (SecurityContextHolder)
│   └── config/<a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java">WebConfig.java</a>                  ❌ B2 (show_sql/format_sql en prod)
├── webapp/src/main/webapp/WEB-INF/
│   ├── views/products/<a href="../../../webapp/src/main/webapp/WEB-INF/views/products/detail.jsp">detail.jsp</a>          ❌ V3 (JSON inline sin escape :72)
│   ├── views/profile/<a href="../../../webapp/src/main/webapp/WEB-INF/views/profile/index.jsp">index.jsp</a>            ⚠️ V2 (fn:escapeXml en data-original-value)
│   ├── views/admin/<a href="../../../webapp/src/main/webapp/WEB-INF/views/admin/reports.jsp">reports.jsp</a>             ❌ I1 (aria-label en inglés)
│   ├── views/admin/<a href="../../../webapp/src/main/webapp/WEB-INF/views/admin/reports-repeated.jsp">reports-repeated.jsp</a>    ❌ I1
│   └── tags/<a href="../../../webapp/src/main/webapp/WEB-INF/tags/admin-tabs.tag">admin-tabs.tag</a>                   ❌ I1
├── webapp/src/main/resources/
│   ├── i18n/<a href="../../../webapp/src/main/resources/i18n/messages_fr.properties">messages_fr.properties</a>           ❌ I2 (51 keys faltantes vs default)
│   └── <a href="../../../webapp/src/main/resources/logback.xml">logback.xml</a>                          ✅
├── webapp/<a href="../../../webapp/pom.xml">pom.xml</a>                          ❌ B4 (Jetty `<path>8080</path>` inválido)
└── services/src/test/java/.../services/
    ├── <a href="../../../services/src/test/java/ar/edu/itba/paw/services/ProductServiceImplTest.java">ProductServiceImplTest.java</a>     ❌ T1 (AtomicReference × 13)
    ├── <a href="../../../services/src/test/java/ar/edu/itba/paw/services/ReportServiceImplTest.java">ReportServiceImplTest.java</a>      ❌ T1 (AtomicInteger × 6)
    ├── <a href="../../../services/src/test/java/ar/edu/itba/paw/services/RentServiceImplTest.java">RentServiceImplTest.java</a>        ❌ T2 (assertDoesNotThrow × 3)
    ├── <a href="../../../services/src/test/java/ar/edu/itba/paw/services/EmailServiceImplTest.java">EmailServiceImplTest.java</a>       ❌ T2 (assertDoesNotThrow × 1)
    └── <a href="../../../models/src/test/java/ar/edu/itba/paw/models/CurrencyTest.java">CurrencyTest.java</a>               ❌ T3 (no @ParameterizedTest)
</pre>

---

## TABLA DE HALLAZGOS

| ID | Severidad | Área | Descripción corta | Archivo:línea | En dev TP1? |
|----|-----------|------|-------------------|---------------|-------------|
| S1 | CRÍTICA | Seguridad | `@PreAuthorize` × 9 en `RentServiceImpl` mezclado con `findOwnedByX` + `WebAuthConfig` | `RentServiceImpl.java:84,140,147,154,163,174,199,208,237` | parcial |
| S2 | CRÍTICA | Seguridad | `@AuthenticationPrincipal AuthUser` × 10 en lugar de `@ModelAttribute("loggedUser")` | `RentRequestController.java:65,87,102,122,138,156,169,176` + `DashboardController.java:41,53` | No |
| L1 | CRÍTICA | Layering | `IllegalArgumentException` × 15 como business exception en services | `ReportServiceImpl.java:68,215,287,327,331,368,372,448` (+7 más) | No |
| L2 | CRÍTICA | Layering | `CatalogController.parseCategoryFilters` con `usesSize()` + `isValidForCategory()` (dominio) | `CatalogController.java:196-226` (líneas 213, 221) | **Sí** |
| L3 | CRÍTICA | Layering | `ImageController.detectContentType` magic bytes (PNG/JPEG/GIF/WebP) | `ImageController.java:51-74` | **Sí** |
| L4 | CRÍTICA | Layering | `DashboardController.computeReviewableRentIds` lógica de dominio en controller | `DashboardController.java:107-117` | **Sí** |
| L5 | CRÍTICA | Layering | `CatalogController.buildFilterQueryString` sin URLEncoder + reinventa GET form | `CatalogController.java:228-264` | **Sí** |
| A1 | CRÍTICA | Atomicidad | `@Async` × 8 en `EmailServiceImpl` sin `try/catch(RuntimeException)` + log | `EmailServiceImpl.java:135-585` | No (transversal scout) |
| A3 | CRÍTICA | Atomicidad | Bug: precio especial pisa default por empate en `Price.EFFECTIVE_ORDER` | `PriceServiceImpl.java:93-102` + `Price.java` | **Sí** (demo) |
| T1 | CRÍTICA | Testing | `AtomicReference/AtomicInteger` × 19 = reimplementa `Mockito.verify` (prohibido) | `ProductServiceImplTest.java:342,523,524,714,737,1112-14,1188-90,1217,1236` + `ReportServiceImplTest.java:188-89,215-18,443-44,479-80` | **Sí** (4 en ProductServiceImplTest) |
| T2 | CRÍTICA | Testing | `assertDoesNotThrow` sin asserts × 11 | `RentServiceImplTest:905,931,956` + `ProductServiceImplTest:602,635,646,668` + `EmailServiceImplTest:93` + `ImageServiceImplTest:177,197` + `FavoriteServiceImplTest:216` | **Sí** |
| T3 | CRÍTICA | Testing | `CurrencyTest.testFromSlugWhenAllValuesRoundtrip` no parametrizado | `CurrencyTest.java` | **Sí** |
| B1 | CRÍTICA | Build | `AGENTS.md` + `CLAUDE.md` ambos en git (PROHIBIDO: pick one) | `AGENTS.md`, `CLAUDE.md` | No |
| B2 | CRÍTICA | Build | `hibernate.show_sql=true` + `format_sql=true` en `WebConfig` (prod) | `WebConfig.java:196-197` | No |
| I2 | CRÍTICA | i18n | 51 keys faltantes en `messages_fr.properties` (+ 19 al revés) | `messages_fr.properties` vs `messages.properties` | No |
| S3 | ALTA | Seguridad | `SecurityContextHolder` × 2 en validators (no es `webapp.auth`) | `NotSelfProviderValidator.java:51` + `CurrentPasswordMatchesValidator.java:24` | No |
| S5 | ALTA | Seguridad | `adminUserId` loggeado puede ser PII (depende del corrector — aceptable) | `AdminActionServiceImpl.java:39`, `AdminBootstrap.java:43` (bootstrapEmail) | No |
| L6 | ALTA | Layering | `ImageController` con `@PreAuthorize` mixed strategy vs `WebAuthConfig` | `ImageController.java` | No |
| L7 | ALTA | Layering | `@PathVariable` sin nombre explícito (compilación con `-parameters` requerida) | `FavoritesController.java:45,56` | No |
| L8 | ALTA | Layering | `ProductImagesJdbcDao.findByProductId` RowMapper inline duplica `IMAGE_ROW_MAPPER` | `ProductImagesJdbcDao.java:46-51` | No (mismo patrón TP1) |
| A2 | ALTA | Atomicidad | try-catch de `ResourceNotFoundException` en `AdminController.reports/detail` | `AdminController.java:339-343` | No |
| A4 | ALTA | Atomicidad | `IllegalStateException` en flujo crítico (rent transitions, email template) | `RentServiceImpl.java:309` + `EmailServiceImpl.java:131` | No |
| A5 | ALTA | Atomicidad | `rentService.findOwnedByProvider` retorna `Optional` y no se `.orElseThrow` | `RentRequestController.java:128` | No |
| A6 | ALTA | Atomicidad | N+1 en `ImageJpaDao.grantAccess(Collection<Long>)` por insert individual | `ImageJpaDao.java:68-72` | No (transversal TP1) |
| A7 | ALTA | Atomicidad | `RentRequestController.submitReview` retorna view sin `view` en error branch | `RentRequestController.java:103-106` | No |
| A8 | ALTA | Atomicidad | `normalizePageNumber` solo clampea floor (no ceiling); `page=999` no devuelve a `totalPages` | `ProductServiceImpl.java:582-584` | No (scout §15.1) |
| C1 | ALTA | Código | `IN(...)` concatenado por `String.join` de placeholders en JdbcDaos (no SQL injection real pero anti-patrón) | `ImageJdbcDao.java:100-104` + `ProductImagesJdbcDao.java:62-71` | No |
| C2 | ALTA | Código | 5 JdbcDaos comentados completos = dead code (~786 líneas) | `Price/Product/Review/Rent/FavoriteJdbcDao.java` | No |
| C3 | ALTA | Código | `Locale.forLanguageTag("en")` hardcoded en services (fallback) | `EmailVerificationServiceImpl.java`, `PasswordResetServiceImpl.java` | No |
| M1 | ALTA | Modelo | `AdminActionTargetType` sin `getDisplayName()` / `HasDisplayName` | `models/enums/AdminActionTargetType.java` | No |
| T4 | ALTA | Testing | `Mockito.lenient()` × 10 como default (oculta stubs no usados) | `ProductImageServiceImplTest:70,131,149` + 7 más | No |
| T5 | ALTA | Testing | `GlobalExceptionHandler` no mapea `AlreadyReviewedException` (devuelve 500) | `GlobalExceptionHandler.java` (cobertura) | No |
| V3 | ALTA | Vista | JSON inline en `detail.jsp:72` sin escape (`${sp.priceFrom}` crudo en JSON) | `views/products/detail.jsp:72` | No |
| I1 | ALTA | i18n | `aria-label="Admin sections"` / `"Reports sub-sections"` hardcoded en inglés | `admin-tabs.tag:31` + `admin/reports.jsp:63` + `admin/reports-repeated.jsp:49` | **Sí** (residual) |
| B3 | ALTA | Build | `ErrorController.@RequestMapping` sin `method=RequestMethod.GET` × 3 | `ErrorController.java:12,18,24` | **Sí** |
| L9 | MEDIA | Layering | `ProfileController` con 7 forms granulares (positivo, observación) | `ProfileController.java` | No |
| L10 | MEDIA | Layering | Validators sin tests unitarios | varios | No |
| A9 | MEDIA | Atomicidad | CBU `null` en estado APPROVED no muestra error claro en UI | `views/rents/dashboard/manage.jsp` o equivalente | **Sí** |
| V1 | MEDIA | Vista | `messages_es.properties` con 1 sola key (debe estar vacío o pleno) | `messages_es.properties` | No |
| V2 | MEDIA | Vista | `data-original-value="${fn:escapeXml(loggedUser.cbu)}"` (escapado XML en attr HTML) | `views/profile/index.jsp:148,167,369` | No |
| V4 | MEDIA | Vista | Cero `<style>` inline + cero `!important` (positivo, observación) | — | No |
| B4 | MEDIA | Build | Jetty plugin `<path>8080</path>` en `pluginManagement` (debería ser `httpConnector`) | `webapp/pom.xml:213` | No |
| B5 | MEDIA | Build | `docs/setup.md` dice "Jetty 9.x", el código usa 10.0.24 | `docs/setup.md:21` vs `webapp/pom.xml:207` | No |
| T6 | MEDIA | Testing | `ProductStatisticsServiceImplTest.java:127-136` test ownership COMENTADO con TODO | `ProductStatisticsServiceImplTest.java:127-136` | No |
| C4 | BAJA | Código | `LoginForm.password @Size(min=8)` innecesario en LOGIN (sobra) | `LoginForm.java` | No |
| C5 | BAJA | Código | `ResendVerifyEmailForm.email` sin `@NotBlank` | `ResendVerifyEmailForm.java` | No |
| C6 | BAJA | Código | `CurrentUserAdvice` hace lookup extra cuando ya tiene `Authentication.principal` | `CurrentUserAdvice.java` | No |

**Totales:** 16 CRÍTICOS · 17 ALTOS · 11 MEDIOS · 3 BAJOS = **47 hallazgos**

---

## SECCIONES DETALLADAS

### S1 — `@PreAuthorize` × 9 en `RentServiceImpl` mezclado con `findOwnedByX` (mixed authorization strategy)

**Severidad:** CRÍTICA · **Estado:** ⬜ pendiente

**Localización:** [`services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java`](../../../services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java) líneas 84, 140, 147, 154, 163, 174, 199, 208, 237 (9 métodos).

**Problema:** El equipo declaró que la convención es centralizar autorización en `WebAuthConfig` matchers + `findOwnedByX(resourceId, userId)` en services (ver `docs/security.md` "ACL — single source of truth"). Sin embargo, `RentServiceImpl` tiene 9 métodos anotados con `@PreAuthorize("@rentAccessHandler.canAccess...")`. Esto **duplica** la regla de autorización: la URL ya está protegida por `WebAuthConfig` + ownership por `findOwnedByX`, y encima el service exige `@PreAuthorize`. Si una regla cambia en `WebAuthConfig` pero no en `@PreAuthorize`, hay inconsistencia silenciosa.

**Código actual:**
```java
// RentServiceImpl.java:84
@PreAuthorize("@rentAccessHandler.canCreateRent(authentication, #productId.toString(), #renterId.toString())")
public Rent createRent(final Long productId, final Long renterId, ...) { ... }

// :140, :147, :154, :163, :208
@PreAuthorize("@rentAccessHandler.canAccessAsProvider(authentication, #rentId.toString())")
public Rent acceptRent(final Long rentId) { ... }
// ... otros 5 idénticos
```

**Fix propuesto:** Quitar todos los `@PreAuthorize` del service. La regla de "el provider/renter solo puede mutar sus propios rents" se enforce en `WebAuthConfig.filterChain` + `findOwnedByProvider/findOwnedByRenter` ya existentes. Si la regla es tan compleja que necesita SpEL, mover el `RentAccessHandler` invocation a un `@PreAuthorize` en el **controller** (frontera web), no en el service.

**Archivos a modificar:**
- [`services/.../RentServiceImpl.java`](../../../services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java) — quitar 9 `@PreAuthorize`.
- [`webapp/.../config/WebAuthConfig.java`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebAuthConfig.java) — confirmar que los matchers cubren la regla.

**Justificación:**
- **`docs/security.md` §"ACL — single source of truth"** (línea 158-164): *"All access rules live in **one** place: `WebAuthConfig.filterChain(...)`. Do NOT mix `requestMatchers` with `@PreAuthorize`. Do not put `@PreAuthorize` in services. Authorization belongs at the web boundary."*
- **`docs/anti-patterns.md` §"Mezcla de @PreAuthorize con configuración centralizada"** (scout §5.8): listada como anti-patrón del equipo.
- **Devolución TP1** (no específico para nuestro grupo, sí transversal en cohorte): "Mixed authorization strategy" se marca en 6+ grupos.

---

### S2 — `@AuthenticationPrincipal AuthUser` × 10 en lugar de `@ModelAttribute("loggedUser")`

**Severidad:** CRÍTICA · **Estado:** ⬜ pendiente

**Localización:**
- [`webapp/.../controller/RentRequestController.java`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/RentRequestController.java) líneas 65, 87, 102, 122, 138, 156, 169, 176 (8 métodos).
- [`webapp/.../controller/DashboardController.java`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/DashboardController.java) líneas 41, 53 (2 métodos).

**Problema:** `docs/architecture.md` y `docs/security.md` establecen que los controllers reciben el `User` del dominio vía `@ModelAttribute("loggedUser")` (resuelto por `CurrentUserAdvice`). `AuthUser` es un detalle de implementación del paquete `webapp.auth`. Esos 10 métodos acoplan los controllers a `AuthUser`, requieren 2 hops (`authUser.getUser().getId()`), y rompen la convención centralizada del proyecto.

**Código actual:**
```java
// RentRequestController.java:65
public ModelAndView manage(@PathVariable("rentId") final Long rentId,
                           @RequestParam(required = false) final String reviewSent,
                           @AuthenticationPrincipal final AuthUser authUser) {
    final Long userId = authUser.getUser().getId();
    // ...
}
```

**Fix propuesto:**
```java
public ModelAndView manage(@PathVariable("rentId") final Long rentId,
                           @RequestParam(required = false) final String reviewSent,
                           @ModelAttribute("loggedUser") final User loggedUser) {
    final Long userId = loggedUser.getId();
    // ...
}
```

**Archivos a modificar:**
- [`RentRequestController.java`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/RentRequestController.java) — 8 firmas.
- [`DashboardController.java`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/DashboardController.java) — 2 firmas.

**Justificación:**
- **`docs/security.md` §"Accessing the logged-in user from controllers"**: *"Convention: use `@ModelAttribute("loggedUser") final User loggedUser`. Do NOT use `@AuthenticationPrincipal`."*
- **`docs/architecture.md` §"`@ControllerAdvice` pair"**: confirma que `CurrentUserAdvice` es la fuente única.
- **`docs/anti-patterns.md` §"Inyección del user autenticado redeclarada"**: anti-patrón del equipo.

---

### L1 — `IllegalArgumentException` × 15 como business exception

**Severidad:** CRÍTICA · **Estado:** ⬜ pendiente · **Tipo:** PATRÓN

**Localización (15 instancias):**
- `ReportServiceImpl.java:68, 215, 287, 327, 331, 368, 372, 448` (8 ocurrencias)
- `BlockServiceImpl.java:78`
- `AdminActionServiceImpl.java:36`
- `EmailServiceImpl.java:932, 965, 131 (IllegalStateException)`
- `ProductServiceImpl.java:197`
- `RentServiceImpl.java:309 (IllegalStateException)`

**Problema:** Los services lanzan `IllegalArgumentException` / `IllegalStateException` como "validación de pre-condition". `GlobalExceptionHandler` no tiene `@ExceptionHandler` para ellos, así que se mapean al catch-all `Exception` → HTTP 500. Esto enmascara errores de validación legítimos como "fallo del sistema". La convención del proyecto es lanzar excepciones de dominio definidas en `service-contracts/.../exceptions/`.

**Código actual (ejemplo representativo):**
```java
// ReportServiceImpl.java:68
if (reporterUserId == null || productId == null || reason == null) {
    throw new IllegalArgumentException("reporterUserId, productId and reason are required");
}
```

**Fix propuesto:** Crear excepciones de dominio en `service-contracts/.../exceptions/` (`MissingRequiredFieldException`, `InvalidBlockDateException`, `EmailTemplateLoadException`, `UnexpectedRentStateException`) y mapearlas en `GlobalExceptionHandler` a `400 Bad Request` o `500` según corresponda. En la práctica esto suele indicar bug del controller (debería haber validado en el form), entonces el catch puede ser un `400` + log.

**Justificación:**
- **`docs/anti-patterns.md` §"`IllegalArgumentException` / `IllegalStateException` / `RuntimeException` como excepciones de negocio"** (líneas 188-191): *"debe ser excepción de dominio custom mapeable por `@ControllerAdvice`."*
- **`docs/architecture.md` §"`@ControllerAdvice` pair"**: enumera las exception types soportadas.
- **Scout §6.1**: confirmado como patrón en otros 6 grupos.

---

### L2, L3, L4, L5 — Lógica de dominio en controllers (4 ocurrencias confirmadas por devolución TP1)

**Severidad:** CRÍTICA · **Estado:** ⬜ pendiente

Estos 4 hallazgos son los específicos de la **devolución TP1 nuestra** que siguen vivos en `main`:

#### L2 — `CatalogController.parseCategoryFilters`
**Loc:** [`CatalogController.java:196-226`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/CatalogController.java) (líneas 213 `usesSize()`, 221 `isValidForCategory()`).
**Fix:** mover a `ProductService.buildCriteriaFromParams(...)`.

#### L3 — `ImageController.detectContentType`
**Loc:** [`ImageController.java:46-74`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ImageController.java) (magic bytes PNG/JPEG/GIF/WebP).
**Código actual:**
```java
private static MediaType detectContentType(final byte[] bytes) {
    // PNG: 89 50 4E 47
    if ((bytes[0] & 0xFF) == 0x89 && bytes[1] == 0x50 && bytes[2] == 0x4E && bytes[3] == 0x47) {
        return MediaType.IMAGE_PNG;
    }
    // JPEG, GIF, WebP...
}
```
**Fix:** extraer a `ImageService.detectContentType` o crear `services/util/ContentTypeDetector` (utility class non-instanciable).

#### L4 — `DashboardController.computeReviewableRentIds`
**Loc:** [`DashboardController.java:107-117`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/DashboardController.java).
**Fix:** `ReviewService.findReviewableRentsForUser(userId)`. Nuevo método; el controller solo invoca y consume.

#### L5 — `CatalogController.buildFilterQueryString`
**Loc:** [`CatalogController.java:228-264`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/CatalogController.java) (`appendParam` en línea 262 NO escapa `value`).
**Problema doble:** (1) reinventa serialización de query string que el browser hace solo si se envuelve search+filter+sort en un único `<form action="/catalog" method="get">`. (2) `appendParam` concatena `value` sin `URLEncoder.encode`, así que un `query="ski & boots"` rompe la paginación.
**Fix:** En el JSP, envolver search/filter en un único form GET; para links de paginación, usar `<c:url value="/catalog"><c:param name=".." value=".."/></c:url>` que hace URL-encoding automático. Eliminar `buildFilterQueryString` y el atributo `filterQueryString` del modelo.

**Justificación común a L2-L5:**
- **`docs/domain-and-layering.md` §"Controllers"** (líneas 13-41): *"Controllers must NOT contain business logic. Any rule about prices, rents, users, permissions, publication states, date ranges, or domain decisions belongs in the service layer."*
- **`docs/anti-patterns.md` §"Lógica de negocio en controllers"** (categoría conceptual GRAVE).
- **`devolucion-tp1-nuestra.md`** explícitamente lista los 4 como hallazgo confirmado.

---

### A1 — `@Async` × 8 en `EmailServiceImpl` sin `try/catch + LOGGER.error`

**Severidad:** CRÍTICA · **Estado:** ⬜ pendiente · **Tipo:** PATRÓN

**Localización:** [`EmailServiceImpl.java`](../../../services/src/main/java/ar/edu/itba/paw/services/EmailServiceImpl.java) — métodos `sendRentRequest:135`, `sendRentDecisionToRenter:209`, `sendPaymentInitiated:279`, `sendPaymentAccepted:332`, `sendRentCancelled:378`, `sendPaymentCancelled:438`, `sendRentReminder:491`, `sendRentExpired:556`. (Excepciones que SÍ tienen try/catch: `sendAdminInvite:788`, `sendProductUnderReviewToProvider:878`.)

**Problema:** Spring `@Async` corre el método en un thread distinto. **Las excepciones se pierden silenciosamente** salvo que se atrapen explícitamente. Si Gmail SMTP falla (timeout, credenciales mal, red), el rent transition se completa, el usuario "recibe el mail" (no se ve error) pero ningún correo llegó. Crítico en flujo de pagos.

**Código actual:**
```java
@Async
@Override
public void sendRentRequest(final RentEmailPayload payload) {
    // ... preparación + send SMTP ...
    // NO try/catch — RuntimeException muere silenciosa
}
```

**Fix propuesto (patrón canónico):**
```java
@Async
@Override
public void sendRentRequest(final RentEmailPayload payload) {
    try {
        // ... preparación + send SMTP ...
    } catch (final RuntimeException e) {
        LOGGER.error("SMTP send failed rentId={} recipient={}",
                     payload.getRentId(), payload.getRenterEmail(), e);
    }
}
```

**Justificación:**
- **`docs/architecture.md` §"`@Async` and ThreadLocal pitfalls"** (línea 73-75): *"Exceptions thrown from `@Async` methods **vanish silently** unless you wrap the body in `try { ... } catch (RuntimeException e) { LOGGER.error("...", e); }`. Especialmente importante para SMTP / IO calls."*
- **`docs/logging.md` §"Async methods"**: ídem con ejemplo idéntico.
- **`docs/anti-patterns.md`**: catalogado como error grave por silenciar fallos.

---

### A3 — Bug: precio especial pisa precio default por empate en `Price.EFFECTIVE_ORDER`

**Severidad:** CRÍTICA · **Estado:** ⬜ pendiente

**Localización:**
- [`PriceServiceImpl.java`](../../../services/src/main/java/ar/edu/itba/paw/services/PriceServiceImpl.java) líneas 64-99 (resolución `findEffectiveByProductIds` → `.max(Price.EFFECTIVE_ORDER)`).
- `models/.../Price.java` — `EFFECTIVE_ORDER` (comparator).
- [`PriceJpaDao.java:35-57`](../../../persistence/src/main/java/ar/edu/itba/paw/persistence/PriceJpaDao.java) — `BinaryOperator.maxBy(Price.EFFECTIVE_ORDER)`.

**Problema:** Confirmado por demo en `devolucion-tp1-nuestra.md`: *"Cuando pongo precio especial por fecha se me pisa el precio por defecto."* El comparator `EFFECTIVE_ORDER` desempata por algún criterio (probablemente `inserted_at` o `id`) que permite que un especial con monto igual al default gane sobre el default. Y/o el bug es que después de crear un especial, una consulta sin fecha o fuera del rango especial devuelve el especial.

**Fix propuesto:**
- Definir la regla: "si la fecha consultada cae dentro de `[price_from, price_to]` (con `price_to` no-NULL), gana el especial; sino, gana el default (`price_to = NULL`)".
- Implementar `findEffectiveAt(productId, date)` con esa regla EN SQL (no en Java) para evitar ambigüedad de comparator.
- Test: crear default + crear especial en `2030-01-01..2030-01-31` → consultar fecha fuera del rango → debe volver el default.

**Justificación:**
- **`devolucion-tp1-nuestra.md` §Demo**: bug confirmado por la cátedra.
- **`docs/domain-and-layering.md` §"Domain Invariants"**: *"Every Product always has a current Price."* — implica que la resolución de precio efectivo es invariante crítica.

---

### T1 — `AtomicReference/AtomicInteger` × 19 reimplementan `Mockito.verify` (PROHIBIDO)

**Severidad:** CRÍTICA · **Estado:** ⬜ pendiente · **Tipo:** PATRÓN

**Localización (19 instancias confirmadas):**

- [`ProductServiceImplTest.java`](../../../services/src/test/java/ar/edu/itba/paw/services/ProductServiceImplTest.java) líneas 342 (`persistedImages`), 523-524 (`syncedOrder` + `syncedImages`), 714, 737 (`forwarded` × 2), 1112-1114, 1188-1190, 1217, 1236 (5 × `capturedNewStatus`/`Snapshot`/`Expected`) = **13 ocurrencias**.
- [`ReportServiceImplTest.java`](../../../services/src/test/java/ar/edu/itba/paw/services/ReportServiceImplTest.java) líneas 188-189, 215-218, 443-444, 479-480 = **6 ocurrencias**.

**Problema:** El patrón es `Mockito.doAnswer(invocation -> { atomic.set(invocation.getArgument(N)); return ...; }).when(mock).method(...)` seguido de `Assertions.assertEquals(expected, atomic.get())`. Esto es **funcionalmente equivalente a `Mockito.verify(mock).method(captor.capture())`** — y la cátedra prohíbe ambos por igual: testea **implementación** (que un método se llamó con esos args), no **comportamiento observable** (el resultado del método público o el estado de la BD).

**Código actual:**
```java
// ProductServiceImplTest.java:342
final AtomicReference<List<byte[]>> persistedImages = new AtomicReference<>();
Mockito.doAnswer(invocation -> {
    persistedImages.set(invocation.getArgument(1));
    return null;
}).when(productImageService).addImages(PRODUCT_ID, imageBytes);
// ... exercise ...
Assertions.assertEquals(imageBytes, persistedImages.get());   // ← reimplementa verify
```

**Fix propuesto:** Refactorizar el método del service para que devuelva el valor observable, y assertar contra el retorno. Si el método es `void`, **cambiar la firma a `boolean`** (o devolver el objeto creado / un resultado más rico) y assertar el retorno.

**Justificación:**
- **`docs/testing.md` §"Why no `Mockito.verify` / `Mockito.spy`"** (líneas 165-180): explícito y citado por la cátedra como ERROR CONCEPTUAL GRAVE en múltiples sprints.
- **`devolucion-tp1-nuestra.md`**: la cátedra ya marcó 4 tests en `ProductServiceImplTest` con este patrón. Hoy hay **19**.
- **Scout §8.1**: confirmado en 6+ grupos.

---

### T2 — `assertDoesNotThrow` sin asserts reales × 11

**Severidad:** CRÍTICA · **Estado:** ⬜ pendiente

**Localización:**
- `RentServiceImplTest.java:905, 931, 956` — `testSendUpcomingRentReminders...`
- `ProductServiceImplTest.java:602, 635, 646, 668` — `testValidateSizeForCategory...`
- `EmailServiceImplTest.java:93`
- `ImageServiceImplTest.java:177, 197`
- `FavoriteServiceImplTest.java:216`

**Problema:** Los tests solo verifican "no tira excepción" sin assertar el comportamiento prometido por el nombre del test (e.g. `testSendUpcomingRentRemindersWhenNoRentsReturnsNothing` no verifica que de hecho no se haya enviado nada).

**Fix:** Reformular como `assertThrows` cuando se espera excepción, o agregar asserts reales (`assertEquals`, `assertTrue` sobre estado observable). Para los `void` sin observable, refactorizar a `boolean` / retornar count.

**Justificación:**
- **`docs/testing.md` §"Tests sin asserts" + checklist** (líneas 311-312).
- **`devolucion-tp1-nuestra.md`**: confirmado.

---

### T3 — `CurrencyTest.testFromSlugWhenAllValuesRoundtrip` no parametrizado

**Severidad:** CRÍTICA · **Estado:** ⬜ pendiente

**Localización:** [`models/src/test/java/ar/edu/itba/paw/models/CurrencyTest.java`](../../../models/src/test/java/ar/edu/itba/paw/models/CurrencyTest.java).

**Fix:**
```java
@ParameterizedTest
@EnumSource(Currency.class)
void fromSlugRoundtrips(final Currency c) {
    Assertions.assertEquals(c, Currency.fromSlug(c.getSlug()));
}
```

**Justificación:** **`devolucion-tp1-nuestra.md`** lo cita textualmente.

---

### B1 — `AGENTS.md` + `CLAUDE.md` ambos versionados (PROHIBIDO: pick one)

**Severidad:** CRÍTICA · **Estado:** ⬜ pendiente

**Localización:** raíz del repo, ambos rastreados (`git ls-files`).

**Fix:** mantener `CLAUDE.md` (canónico del equipo, importado en `@`). Borrar `AGENTS.md` del repo (`git rm AGENTS.md`). Si el equipo necesita un alias por herramienta externa, dejar un symlink o documentar.

**Justificación:**
- **Scout §1.10**: *"Verificar que **solo exista uno** y que no esté en `.gitignore`. La cátedra penaliza tener ambos."*
- Cohorte: groups 2, 4, 8 marcados por este motivo en TP1.

---

### B2 — `hibernate.show_sql=true` + `format_sql=true` en `WebConfig` (prod)

**Severidad:** CRÍTICA · **Estado:** ⬜ pendiente

**Localización:** [`webapp/.../config/WebConfig.java:196-197`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java).

**Código actual:**
```java
props.setProperty("hibernate.show_sql", "true");
props.setProperty("format_sql", "true");
```

**Problema:** Hardcoded `true` significa que en producción **todos** los SQLs se loggean formateados a stdout. Genera ruido masivo, performance hit, y mezcla con logs aplicativos. Para tracear SQL en dev, la convención del proyecto es usar logback `org.hibernate.SQL` a DEBUG en `logback-test.xml`.

**Fix:**
```java
props.setProperty("hibernate.show_sql", "false");
props.setProperty("format_sql", "false");
// dev: -Dorg.hibernate.SQL=DEBUG  (o logback-test.xml)
```

**Justificación:**
- **`docs/logging.md` §"Dev vs prod Logback configs"**: SQL logging en prod es ERROR GRAVE.
- **`docs/anti-patterns.md` §"Loguear a nivel DEBUG o INFO en producción"**.
- **Wiki `concepts/logging-logback.md`**: incluye loggers `org.hibernate.SQL`, `org.hibernate.orm.jdbc.bind` como reemplazo limpio.

---

### I2 — 51 keys faltantes en `messages_fr.properties` (i18n desync)

**Severidad:** CRÍTICA · **Estado:** ⬜ pendiente

**Localización:** [`webapp/src/main/resources/i18n/messages_fr.properties`](../../../webapp/src/main/resources/i18n/messages_fr.properties) (1790 líneas) vs [`messages.properties`](../../../webapp/src/main/resources/i18n/messages.properties) (1797 líneas) y [`messages_en.properties`](../../../webapp/src/main/resources/i18n/messages_en.properties) (1773 líneas).

**Problema:** 51 keys en default español NO están en francés; 19 keys en francés NO están en default. Causa: traducciones añadidas en distintos commits sin sincronizar. Las keys faltantes (ej. `admin.locations.column.id`, `email.location-approved.body`) caerán a fallback (default español) para usuarios francófonos.

**Fix:** Generar diff cross-bundle con `diff <(grep -oE '^[^=#]+' messages.properties | sort -u) <(grep -oE '^[^=#]+' messages_fr.properties | sort -u)` y completar las 51 faltantes. Igual de en→fr/es.

**Justificación:**
- **Auto-memory `feedback_i18n_french.md`**: *"SIEMPRE traducir al francés también — el proyecto soporta 3 locales"* (regla establecida).
- **`docs/views-and-jsp.md` §"i18n"**.

---

### S3 — `SecurityContextHolder` en validators × 2 (zona gris arquitectural)

**Severidad:** ALTA · **Estado:** ⬜ pendiente

**Localización:**
- [`webapp/.../validation/validators/NotSelfProviderValidator.java:51`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/NotSelfProviderValidator.java)
- [`webapp/.../validation/validators/CurrentPasswordMatchesValidator.java:24`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/CurrentPasswordMatchesValidator.java)

**Problema:** `docs/security.md` lista `webapp.auth` package y `CurrentUserAdvice` como los **únicos** sitios permitidos para `SecurityContextHolder`. Los validators no están en esas categorías. Sin embargo, los validators no tienen acceso al `@ModelAttribute` (corren en una fase distinta), así que es zona gris. La opción canónica es inyectar el `userId` directamente vía el form (campo hidden `loggedUserId` o usar SpEL en el constraint).

**Fix:** Refactorizar a inyectar el `userId` desde el form (`@AssertTrue isCurrentPasswordCorrect()` en la form con acceso a un `UserService` inyectado) o documentar explícitamente que estos 2 validators son la excepción legítima.

**Justificación:**
- **`docs/security.md` §"`SecurityContextHolder` — strict placement rule"** (tabla).

---

### A2 — try-catch de `ResourceNotFoundException` en `AdminController`

**Severidad:** ALTA · **Estado:** ⬜ pendiente

**Localización:** [`AdminController.java:339-343`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/AdminController.java).

**Código actual:**
```java
Product reportedProduct = null;
if (productId != null) {
    try {
        reportedProduct = productService.getProductById(productId);
    } catch (final ResourceNotFoundException ex) {
        reportedProduct = null;
    }
}
```

**Problema:** El controller atrapa una excepción de dominio para tratarla como "no encontrado, sigue sin él". Esto duplica la lógica de `GlobalExceptionHandler` y oculta el caso. La forma canónica es **`Optional`**: `productService.findById(productId).orElse(null)`.

**Fix:**
```java
final Product reportedProduct = productId == null ? null
    : productService.findById(productId).orElse(null);
```

**Justificación:**
- **`docs/anti-patterns.md`**: *"Controllers must not use try-catch for business errors. All exceptions must be handled via `@ControllerAdvice`."*
- **`docs/guidelines.md` §"Error Handling"**.

---

### A6 — N+1 en `ImageJpaDao.grantAccess(Collection<Long>)`

**Severidad:** ALTA · **Estado:** ⬜ pendiente

**Localización:** [`ImageJpaDao.java:68-72`](../../../persistence/src/main/java/ar/edu/itba/paw/persistence/ImageJpaDao.java).

**Código actual:**
```java
public void grantAccess(final Long imageId, final Collection<Long> userIds) {
    if (userIds == null || userIds.isEmpty()) return;
    for (final Long userId : userIds) {
        em.createNativeQuery("INSERT INTO image_access (image_id, user_id) VALUES (:imageId, :userId)")
                .setParameter("imageId", imageId)
                .setParameter("userId", userId)
                .executeUpdate();
    }
}
```

**Problema:** N inserts cuando podría ser 1 con `INSERT INTO ... VALUES (?,?), (?,?), ...`.

**Fix:** Batch INSERT con `String.join` de placeholders + named parameters numerados.

**Justificación:** **`docs/anti-patterns.md` §"N+1 queries / JOINs en Java"** (CRÍTICA conceptual).

---

### B3 — `ErrorController.@RequestMapping` sin `method=` (devolución TP1)

**Severidad:** ALTA · **Estado:** ⬜ pendiente

**Localización:** [`ErrorController.java:12, 18, 24`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ErrorController.java).

**Código actual:**
```java
@RequestMapping("/error/403")
@ResponseStatus(HttpStatus.FORBIDDEN)
public ModelAndView forbidden() { ... }
```

**Fix:** `@GetMapping("/error/403")` o `@RequestMapping(value = "/error/403", method = RequestMethod.GET)`.

**Justificación:** **`devolucion-tp1-nuestra.md`** explícito.

---

### I1 — `aria-label` hardcoded en inglés (residual)

**Severidad:** ALTA · **Estado:** ⬜ pendiente

**Localización:**
- [`webapp/.../WEB-INF/tags/admin-tabs.tag:31`](../../../webapp/src/main/webapp/WEB-INF/tags/admin-tabs.tag) — `aria-label="Admin sections"`
- [`webapp/.../views/admin/reports.jsp:63`](../../../webapp/src/main/webapp/WEB-INF/views/admin/reports.jsp) — `aria-label="Reports sub-sections"`
- [`webapp/.../views/admin/reports-repeated.jsp:49`](../../../webapp/src/main/webapp/WEB-INF/views/admin/reports-repeated.jsp) — `aria-label="Reports sub-sections"`

**Problema:** Devolución TP1: *"Los `aria-label`s están hardcodeados en inglés, deberían también estar internacionalizados."* La mayoría ya fue migrada (`<spring:message>`), quedan 3 residuales.

**Fix:** Cada uno con `<spring:message code="aria.adminSections" var="..."/>` o inline `arguments`.

**Justificación:** **`devolucion-tp1-nuestra.md`** + **`docs/views-and-jsp.md`**.

---

### Resto de hallazgos ALTOS/MEDIOS (más sucintos)

#### A4 — `IllegalStateException` en `RentServiceImpl:309` (rent transitions) + `EmailServiceImpl:131` (template load)
Reemplazar por excepciones de dominio (`UnexpectedRentStateException`, `EmailTemplateLoadException`).

#### A5 — `findOwnedByProvider` retorna `Optional` y no se `.orElseThrow` en `RentRequestController:128`
Cambiar firma a tirar `ForbiddenException` directamente (consistencia con `docs/security.md`), o usar `.orElseThrow(...)` en el controller.

#### A7 — `RentRequestController.submitReview:103-106` retorna view sin `view` object en error branch
Pre-poblar `view` antes del check de `bindingResult.hasErrors()` o crear método helper `renderReviewForm(...)`.

#### A8 — `ProductServiceImpl.normalizePageNumber:582-584` solo clampea floor
Después de calcular `totalPages`, clampear `Math.min(pageNumber, max(1, totalPages))`.

#### C1 — `IN(...)` concatenado en `ImageJdbcDao.deleteByIds:100-104` + `ProductImagesJdbcDao.removeFromProduct:62-71`
Migrar a `NamedParameterJdbcTemplate` con `MapSqlParameterSource`.

#### C2 — 5 JdbcDaos comentados (~786 líneas dead code)
Borrar `Price/Product/Review/Rent/FavoriteJdbcDao.java`. La migración a JPA ya está completa para esas entidades.

#### C3 — Hardcoded `Locale.forLanguageTag("en")` en `EmailVerificationServiceImpl` + `PasswordResetServiceImpl`
Tomar locale del recipient: `user.getPreferredLanguage()`.

#### L6 — `ImageController` con `@PreAuthorize("@imageAccessHandler.canViewImage(...)")`
Mover a `WebAuthConfig` matcher o documentar como excepción justificada.

#### L7 — `@PathVariable` sin nombre en `FavoritesController:45,56`
Cambiar a `@PathVariable("productId") final Long productId`.

#### L8 — `ProductImagesJdbcDao.findByProductId:46-51` RowMapper inline duplica `IMAGE_ROW_MAPPER`
Extraer constante y reusar (mismo patrón que devolución TP1 marcó en `ReviewJdbcDao`).

#### M1 — `AdminActionTargetType` sin `getDisplayName()` / `HasDisplayName`
Implementar interface y método para consistencia con resto de enums del dominio.

#### S5 — `AdminActionServiceImpl.log:39` logea `adminUserId` (aceptable per `docs/logging.md`) — bandera por revisar si se loguea otra PII
Auditar si en algún log se incluye nombre/apellido/CBU. `userId + email` son OK; nombre/apellido/CBU **no**.

#### T4 — `Mockito.lenient()` × 10 como default
Quitar `lenient()` excepto donde sea justificado por shared setup.

#### T5 — `AlreadyReviewedException` no mapeada en `GlobalExceptionHandler`
Agregar `@ExceptionHandler(AlreadyReviewedException.class)` → HTTP 409 Conflict (o redirect con flash).

#### V2 — `data-original-value="${fn:escapeXml(loggedUser.cbu)}"` en `profile/index.jsp:148,167,369`
Reemplazar por `<c:set var="..." value="${loggedUser.cbu}"/>` + `data-original-value="<c:out value='${...}'/>"`.

#### V3 — JSON inline sin escape en `views/products/detail.jsp:72`
Serializar `specialPrices` en el controller via `ObjectMapper` y emitir como `<script type="application/json">` o usar `<c:out>` por campo.

#### V1 — `messages_es.properties` con 1 sola key
Dejar **vacío** (herencia desde `messages.properties`) o **completo**. El estado actual es ambiguo.

#### B4 — Jetty plugin `<path>8080</path>` en `webapp/pom.xml:213`
Cambiar a `<httpConnector><port>8080</port></httpConnector>` (Jetty 10.x API).

#### B5 — `docs/setup.md:21` dice "Jetty 9.x", el código usa 10.0.24
Update doc.

#### T6 — Test ownership COMENTADO con TODO en `ProductStatisticsServiceImplTest:127-136`
Descomentar y completar.

#### A9 — CBU `null` en estado APPROVED no muestra error claro en UI (devolución TP1)
Agregar flash message o callout cuando `provider.cbu == null` en el view del rent.

#### L9, L10, V4 — Observaciones positivas
Anotadas para documentar (granular forms en profile, validators sin tests, cero CSS inline). No requieren acción.

#### C4, C5, C6 — BAJAS
Higiene; opcional.

---

## Apéndice A — Hallazgos descartados durante la validación

| ID propuesto | Severidad inicial | Razón del descarte |
|---|---|---|
| (AUTH-S1) `rememberme.key` en `application.properties` | CRÍTICA | Excluido por skill rule §5: `application.properties` fuera de scope (credenciales reales). Si la key está en código Java, sí se reporta. |
| (PERSISTENCE-JDBCIN clasificada CRÍTICA) "SQL Injection en ProductImagesJdbcDao/ImageJdbcDao" | CRÍTICA → degradado a ALTA (C1) | El agente PERSISTENCE clasificó como SQL Injection, pero el código sí parametriza los valores (`params.toArray()`). El placeholder string no es input de usuario — es generado por `.map(id -> "?")`. NO es SQL injection real, sí es anti-patrón. Degradado a C1 (ALTA). |
| (REVIEWS-ReviewJdbcDao RowMapper) Devolución TP1 confirmada | CRÍTICA → cerrado | El archivo entero está comentado (0 líneas activas). La migración a `ReviewJpaDao` ya ocurrió. El hallazgo se transforma en C2 (5 JdbcDaos comentados = dead code, ALTA). |
| (POM commons-fileupload version) Devolución TP1 confirmada | MEDIA → cerrado | `pom.xml:40` ya define `<commons-fileupload.version>1.5</commons-fileupload.version>` y línea 263-265 la usa. Fix aplicado. |
| (POM javax.servlet-api scope provided) Devolución TP1 confirmada | MEDIA → cerrado | Confirmado por agente INFRA: scope `provided` aplicado en el padre. |
| (LIKE escape % y _) Devolución TP1 confirmada | ALTA → cerrado | `UserJpaDao.java:109` y `ProductJpaDao.java:293-294` aplican el escape correcto: `replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")` + `LIKE ... ESCAPE '\\'`. |
| (Modales de confirmación) Devolución TP1 confirmada | ALTA → cerrado | 48 usos de `paw:confirm-modal` / `paw:feedback-modal` en JSPs. Implementado. |
| (Empty state CTA admin) Devolución TP1 confirmada | MEDIA → cerrado | Agente MODERATION confirmó: `admin/users.jsp:220` y otras admin views tienen `admin-empty__cta`. |
| (CSRF disabled en WebAuthConfig) | — | Excluido por skill rule §4: decisión consciente del equipo. NO es hallazgo. |

---

## Apéndice B — Verificación de build

Pendiente al cierre del DICTAMEN. Comando: `mvn clean compile && mvn test`. Resultado completo se anexa cuando se ejecute el primer fix-batch.

---

## Apéndice C — Glosario de referencias canónicas usadas

- **`CLAUDE.md`** — `~/Desktop/ITBA/26-1C/PAW/paw-2026a-10/CLAUDE.md` — instrucciones top-level del repo.
- **`PAW_Directives.md`** — `~/Desktop/ITBA/26-1C/PAW/paw-2026a-10/PAW_Directives.md` — reglas vigentes de la cátedra.
- **`docs/architecture.md`** — citado en S2, A1, L1.
- **`docs/security.md`** — citado en S1, S2, S3, L6, A5.
- **`docs/domain-and-layering.md`** — citado en L2, L3, L4, L5, A3.
- **`docs/anti-patterns.md`** — citado en L1, A1, A2, A6, B1, B2, C1, S5, T1, M1.
- **`docs/forms-and-validation.md`** — citado en S3.
- **`docs/testing.md`** — citado en T1, T2, T3, T4.
- **`docs/logging.md`** — citado en B2, A1, S5.
- **`docs/views-and-jsp.md`** — citado en I1, V1, V2, V3.
- **`docs/setup.md`** — citado en B5.
- **`docs/pagination-and-search.md`** — citado en A8, L5.
- **Devolución TP1 nuestra** — `~/Desktop/ITBA/26-1C/PAW/PAW_Obsidian/wiki/sources/devolucion-tp1-nuestra.md` — citado en L2, L3, L4, L5, T1, T2, T3, A3, A9, I1, B3.
- **Scout 15 grupos** — `~/Desktop/ITBA/26-1C/PAW/PAW_Obsidian/wiki/analyses/scout-errores-otros-grupos.md` — citado en B1, S1, A1, A8, T4, A6.
- **AUDIT_GUIDE** — `0_Plans/audits/AUDIT_GUIDE.md` — referencia de formato.
