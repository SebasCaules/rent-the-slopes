# DICTAMEN FORENSE — AUDITORÍA GENERAL PAW Rent The Slopes (2daEntrega V1)

> **Auditor:** General Audit (pasada vertical paralela)
> **Caso:** `paw-2026a-10` · branch `moderation` · commit `d2dd86b`
> **Fecha:** 2026-05-20
> **Metodología:** 8 agentes verticales en paralelo (uno por feature, de raíz a punta) sobre 263 archivos Java, 73 JSP/tag, 27 CSS, 28 migraciones Flyway y los bundles i18n. Pasada horizontal omitida; los patrones cross-feature emergieron orgánicamente de la pasada vertical y fueron consolidados en deduplicación. Validación anti-alucinación: cada hallazgo de severidad CRÍTICA/ALTA fue verificado releyendo el archivo en el rango citado **antes** de incluirlo en el DICTAMEN. 2 hallazgos del agente de SHARED-INFRA se descartaron en validación (ver Apéndice A).
> **Veredicto:** **SISTEMA FUNCIONAL CON DEFECTOS BLOQUEANTES DE BUILD Y POLÍTICA DE SEGURIDAD GLOBAL ROTA.** La rama `moderation` introdujo el panel admin, sistema de reports y desactivación de usuarios; el plan está bien diseñado pero la entrega tiene **4 hallazgos CRÍTICOS** que impiden un build limpio (Flyway V24/V25 duplicados, tabla `reports` duplicada en HSQLDB, `hibernate.show_sql=true` en prod) y **CSRF deshabilitado globalmente sin justificación**, mientras el código intenta usar `${_csrf.token}` en un JSP — síntoma de implementación inconclusa. Otros 18 hallazgos ALTOS cubren patrones cross-feature: 10 usos de `@AuthenticationPrincipal AuthUser` en controllers (`docs/security.md` exige `@ModelAttribute("loggedUser")`), 2 validators que acceden a `SecurityContextHolder` (violación de strict-placement), N+1 en dashboard, ausencia de tests para admin/reports DAOs+services, conflación de `verified && enabled` en `AuthUser` (UX confuso + disclosure), zero validación de transiciones de `ProductStatus`, y race posible en `RentService.createRent`. **Total: 57 hallazgos consolidados — 4 CRÍTICOS · 18 ALTOS · 22 MEDIOS · 13 BAJOS · 3 descartados (`application.properties` fuera de scope por skill rule).**

---

## CONTEXTO Y METODOLOGÍA

Esta es una **auditoría completamente nueva** sobre el branch `moderation` (segunda entrega). Las pasadas V1/V2/V3 de la 1era entrega **se usaron solo como referencia de formato** (estructura del TREE, tabla, secciones detalladas) — el contenido es 100% original.

**Pasada vertical (completada):** 8 agentes paralelos cubrieron `AUTH`, `CATALOG`, `PRODUCT MANAGEMENT`, `RENTS`, `REVIEWS`, `MODERATION/ADMIN`, `PROFILE & FAVORITES`, `STATISTICS + HISTORY`, `SHARED INFRA`. Cada agente leyó TODA la cadena de su feature (model → DAO → service → controller → forms → validators → JSP → tests → migrations), corrió ~12 búsquedas dirigidas (grep) y produjo hallazgos con archivo:línea exactos y justificación contra `docs/<archivo>.md` / `wiki/` / `PAW_Directives.md`.

**Pasada horizontal (omitida):** los patrones cross-feature (CSRF disabled, `@AuthenticationPrincipal AuthUser`, V24/V25 duplicados, `hibernate.show_sql=true`, DAOs zombis comentados, `SecurityContextHolder` en validators) ya emergieron de la pasada vertical y se consolidaron como PATRONES en este DICTAMEN. Los outputs crudos individuales viven en `meta/raw-agent-outputs/vertical-*.md`.

**Validación anti-alucinación:** todo hallazgo CRÍTICO y ALTO fue re-leído con `Read` antes de confirmar. Justificaciones validadas contra los archivos canónicos. Hallazgos sin evidencia o con justificación inválida → Apéndice A.

**Inventario revisado:** 263 `.java`, 73 `.jsp`/`.tag`, 27 `.css`, 5 `.js`, 28 migraciones Flyway, 4 bundles i18n, `logback.xml` + `logback-test.xml`, `pom.xml` raíz + 6 hijos.

---

## TREE DEL PROYECTO

Leyenda: ✅ verificado sin issues (o solo cosméticos) · ❌ requiere cambios (referencia hallazgo) · ⚠️ observación menor

<pre>
paw-2026a-10/
├── <a href="../../../../pom.xml">pom.xml</a>                                                        ✅ versiones centralizadas, scopes correctos
├── <a href="../../../../CLAUDE.md">CLAUDE.md</a>                                                       ✅
├── <a href="../../../../PAW_Directives.md">PAW_Directives.md</a>                                              ✅
├── <a href="../../../../.gitignore">.gitignore</a>                                                      ✅
│
├── models/src/main/java/ar/edu/itba/paw/models/
│   ├── <a href="../../../../models/src/main/java/ar/edu/itba/paw/models/Product.java">Product.java</a>                                              ❌ M1 (campos @Transient hidratados por service → acoplamiento implícito)
│   ├── <a href="../../../../models/src/main/java/ar/edu/itba/paw/models/Rent.java">Rent.java</a>                                                 ❌ M2 (fetch LAZY a Product/Block/Renter sin JOIN FETCH → V2-N+1)
│   ├── <a href="../../../../models/src/main/java/ar/edu/itba/paw/models/User.java">User.java</a>                                                 ⚠️ falta equals/hashCode (no bloqueante)
│   ├── exception/
│   │   ├── <a href="../../../../models/src/main/java/ar/edu/itba/paw/models/exception/EmailAlreadyUsedException.java">EmailAlreadyUsedException.java</a>                           ❌ C2 (debería vivir en service-contracts/exceptions/)
│   │   ├── <a href="../../../../models/src/main/java/ar/edu/itba/paw/models/exception/InvalidEmailException.java">InvalidEmailException.java</a>                               ❌ C2
│   │   ├── <a href="../../../../models/src/main/java/ar/edu/itba/paw/models/exception/InvalidSizeForCategoryException.java">InvalidSizeForCategoryException.java</a>                     ❌ C2
│   │   └── <a href="../../../../models/src/main/java/ar/edu/itba/paw/models/exception/InvalidUserException.java">InvalidUserException.java</a>                                ❌ C2
│   └── enums/                                                  ✅ todos correctos (Category, RentStatus, ProductStatus, etc.)
│
├── persistence-contracts/                                       ✅ interfaces limpias
│
├── persistence/src/main/
│   ├── java/ar/edu/itba/paw/persistence/
│   │   ├── <a href="../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/ProductJdbcDao.java">ProductJdbcDao.java</a>                                     ❌ B5 (zombi — 351 líneas commented, borrar)
│   │   ├── <a href="../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/PriceJdbcDao.java">PriceJdbcDao.java</a>                                       ❌ B5 (zombi — 155 líneas commented)
│   │   ├── <a href="../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/RentJdbcDao.java">RentJdbcDao.java</a>                                        ❌ B5 (zombi — 540+ líneas commented)
│   │   ├── <a href="../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/ReviewJdbcDao.java">ReviewJdbcDao.java</a>                                      ❌ B5 (zombi — 167 líneas commented)
│   │   ├── <a href="../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/FavoriteJdbcDao.java">FavoriteJdbcDao.java</a>                                    ❌ B5 (zombi)
│   │   ├── <a href="../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/RentJpaDao.java">RentJpaDao.java</a>                                         ❌ V2 (fetchByIds sin JOIN FETCH → N+1 en dashboard)
│   │   ├── <a href="../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/ReviewJpaDao.java">ReviewJpaDao.java</a>                                       ❌ M3 (findEligibleRentForReview vs isEligibleForReview con criterios distintos)
│   │   ├── <a href="../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/UserJpaDao.java">UserJpaDao.java</a>                                         ✅ LIKE escape OK
│   │   ├── <a href="../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/ProductJpaDao.java">ProductJpaDao.java</a>                                      ✅ filtrado ACTIVE OK; LIKE escape OK
│   │   └── otros DAOs JPA                                       ✅
│   └── resources/db/migration/
│       ├── <a href="../../../../persistence/src/main/resources/db/migration/V24__add_product_views.sql">V24__add_product_views.sql</a>                            ❌ B1 (CONFLICT con V24__add_user_deactivation_columns.sql)
│       ├── <a href="../../../../persistence/src/main/resources/db/migration/V24__add_user_deactivation_columns.sql">V24__add_user_deactivation_columns.sql</a>                ❌ B1
│       ├── <a href="../../../../persistence/src/main/resources/db/migration/V25__add_return_statuses.sql">V25__add_return_statuses.sql</a>                          ❌ B1
│       └── <a href="../../../../persistence/src/main/resources/db/migration/V25__create_admin_actions_table.sql">V25__create_admin_actions_table.sql</a>                   ❌ B1
│
├── persistence/src/test/
│   ├── java/                                                    ⚠️ falta tests para AdminActionJpaDao, ReportJpaDao, ProductViewJpaDao (T1)
│   └── resources/
│       └── <a href="../../../../persistence/src/test/resources/schema.sql">schema.sql</a>                                              ❌ B2 (CREATE TABLE reports duplicado líneas 188 + 227)
│
├── service-contracts/                                           ✅
│
├── services/src/main/java/ar/edu/itba/paw/services/
│   ├── <a href="../../../../services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java">RentServiceImpl.java</a>                                    ❌ A1 (race en createRent), L4 (cancelRent ownership inline), L5 (respond duplicate check)
│   ├── <a href="../../../../services/src/main/java/ar/edu/itba/paw/services/ReportServiceImpl.java">ReportServiceImpl.java</a>                                  ❌ A2 (emails dentro de @Transactional), S5 (safeName PII leak)
│   ├── <a href="../../../../services/src/main/java/ar/edu/itba/paw/services/UserServiceImpl.java">UserServiceImpl.java</a>                                    ❌ S6 (deactivateUser no impide desactivar otro admin)
│   ├── <a href="../../../../services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java">ProductServiceImpl.java</a>                                 ❌ V4 (normalizePageNumber sin clamp high)
│   ├── <a href="../../../../services/src/main/java/ar/edu/itba/paw/services/ReviewServiceImpl.java">ReviewServiceImpl.java</a>                                  ❌ A4 (catch DuplicateKeyException sobre DAO JPA — nunca dispara)
│   ├── <a href="../../../../services/src/main/java/ar/edu/itba/paw/services/ProductStatisticsServiceImpl.java">ProductStatisticsServiceImpl.java</a>                       ❌ I1 (labels hardcodeadas en español), A5 (over-fetch)
│   ├── <a href="../../../../services/src/main/java/ar/edu/itba/paw/services/EmailServiceImpl.java">EmailServiceImpl.java</a>                                   ⚠️ A3 (sendEmailVerification sin try/catch en body builder)
│   ├── <a href="../../../../services/src/main/java/ar/edu/itba/paw/services/PasswordResetServiceImpl.java">PasswordResetServiceImpl.java</a>                           ✅ usa recipient.getPreferredLanguage; no double-encoding
│   └── <a href="../../../../services/src/main/java/ar/edu/itba/paw/services/EmailVerificationServiceImpl.java">EmailVerificationServiceImpl.java</a>                       ✅
│
├── services/src/test/                                           ❌ T1 (sin tests para AdminActionService/ReportService/Statistics/inviteAdmin), T2 (Mockito.mock(Rent.class)/mock(Product.class)), T3 (UserServiceImplTest cubre 12 passthroughs)
│
├── webapp/src/main/
│   ├── java/ar/edu/itba/paw/webapp/
│   │   ├── auth/
│   │   │   └── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/auth/AuthUser.java">AuthUser.java</a>                                       ❌ S3 (conflaciona verified && enabled → UX/disclosure)
│   │   ├── config/
│   │   │   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebAuthConfig.java">WebAuthConfig.java</a>                                  ❌ S1 (CSRF disabled, línea 122)
│   │   │   └── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java">WebConfig.java</a>                                      ❌ B3 (hibernate.show_sql=true en prod, líneas 196-197)
│   │   ├── controller/
│   │   │   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/RentRequestController.java">RentRequestController.java</a>                          ❌ L1 (8 usos @AuthenticationPrincipal), L5 (respond duplicate check), V3 (RentResponseForm bypass)
│   │   │   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/DashboardController.java">DashboardController.java</a>                            ❌ L1 (2 usos @AuthenticationPrincipal), L7 (compute en controller)
│   │   │   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/CatalogController.java">CatalogController.java</a>                              ❌ V5 (appendParam sin URL encoding)
│   │   │   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/EditProductController.java">EditProductController.java</a>                          ❌ L2 (updateStatus sin validar transición), L8 (IllegalStateException desde controller)
│   │   │   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ImageController.java">ImageController.java</a>                                ❌ L3 (permitAll + @PreAuthorize doble régimen)
│   │   │   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/LoginController.java">LoginController.java</a>                                ❌ A6 (estado zombi en registro)
│   │   │   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/AdminController.java">AdminController.java</a>                                ⚠️ S6, A2 ya cubiertos por service
│   │   │   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ReportController.java">ReportController.java</a>                               ✅
│   │   │   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/LandingController.java">LandingController.java</a>                              ❌ C5 (código de debug commented in)
│   │   │   └── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/AuthSupport.java">AuthSupport.java</a>                                    ❌ S4 (session fixation en autoLogin)
│   │   ├── validation/
│   │   │   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/CurrentPasswordMatchesValidator.java">CurrentPasswordMatchesValidator.java</a>                ❌ L6 (usa SecurityContextHolder — violación strict placement)
│   │   │   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/NotSelfProviderValidator.java">NotSelfProviderValidator.java</a>                        ❌ L6
│   │   │   └── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/validation/DateRange.java">DateRange.java</a>                                      ⚠️ C9 (root level — debería estar en annotations/)
│   │   └── form/                                                ⚠️ C4 ChangePasswordForm + otros con messages literales
│   └── webapp/
│       ├── WEB-INF/views/
│       │   ├── <a href="../../../../webapp/src/main/webapp/WEB-INF/views/auth/verify-email-sent.jsp">auth/verify-email-sent.jsp</a>                          ❌ V1 (dead code ${_csrf.token} con CSRF off)
│       │   ├── <a href="../../../../webapp/src/main/webapp/WEB-INF/views/products/detail.jsp">products/detail.jsp</a>                                 ❌ V6 (specialPrices JSON sin <c:out>)
│       │   ├── <a href="../../../../webapp/src/main/webapp/WEB-INF/views/landing/landing.jsp">landing/landing.jsp</a>                                 ❌ V8 (slugs hardcoded magic strings)
│       │   ├── <a href="../../../../webapp/src/main/webapp/WEB-INF/views/layout/head.jsp">layout/head.jsp</a>                                     ❌ V7 (JS inline ~225 líneas)
│       │   └── admin/                                           ✅ <c:out> y <sec:authorize> correctos
│       ├── WEB-INF/tags/
│       │   ├── <a href="../../../../webapp/src/main/webapp/WEB-INF/tags/modal.tag">modal.tag</a>                                           ❌ V7 (JS inline ~187 líneas, duplica lógica de precio backend)
│       │   ├── <a href="../../../../webapp/src/main/webapp/WEB-INF/tags/lang-toggle.tag">lang-toggle.tag</a>                                     ❌ V7 (JS inline ~91 líneas)
│       │   ├── <a href="../../../../webapp/src/main/webapp/WEB-INF/tags/image-carousel.tag">image-carousel.tag</a>                                  ❌ V10 (${ctx}/images/ — no usa <c:url>)
│       │   ├── <a href="../../../../webapp/src/main/webapp/WEB-INF/tags/image-gallery.tag">image-gallery.tag</a>                                   ❌ V10
│       │   └── <a href="../../../../webapp/src/main/webapp/WEB-INF/tags/pagination.tag">pagination.tag</a>                                      ❌ V11 (concat ?/& sin URL building)
│       └── css/
│           ├── <a href="../../../../webapp/src/main/webapp/css/components.css">components.css</a>                                      ❌ C7 (7336 líneas, cientos de bloques comentados)
│           ├── <a href="../../../../webapp/src/main/webapp/css/styles.css">styles.css</a>                                          ⚠️ huérfano (no usado)
│           └── <a href="../../../../webapp/src/main/webapp/css/colors.css">colors.css</a>                                          ⚠️ C8 (tokens duplicados con buttons.css)
│
├── webapp/src/main/resources/
│   ├── <a href="../../../../webapp/src/main/resources/logback.xml">logback.xml</a>                                                     ✅ root WARN + ar.edu.itba INFO + additivity=false
│   ├── <a href="../../../../webapp/src/main/resources/logback-test.xml">logback-test.xml</a>                                                ✅ excluido del WAR vía maven-war-plugin
│   └── i18n/
│       ├── messages.properties                                          ✅
│       ├── messages_es.properties                                       ✅
│       ├── messages_en.properties                                       ⚠️ I2 (algunas keys faltan vs default)
│       └── messages_fr.properties                                       ⚠️ I2
│
└── webapp/src/main/webapp/WEB-INF/
    └── <a href="../../../../webapp/src/main/webapp/WEB-INF/web.xml">web.xml</a>                                                          ❌ A9 (sin <error-page> para 413)
</pre>

---

## TABLA DE HALLAZGOS

Ordenados por severidad. Detalle completo en las secciones que siguen.

### 🔴 CRÍTICOS (4)

| ID | Severidad | Área | Descripción corta | Archivo:línea |
|----|-----------|------|-------------------|---------------|
| S1 | CRÍTICA | Seguridad | CSRF deshabilitado globalmente sin justificación; JSPs intentan usar `${_csrf.token}` (implementación inconclusa) | `WebAuthConfig.java:122` |
| B1 | CRÍTICA | Build | Dos migraciones Flyway con versión V24 (y otras dos con V25) — Flyway aborta arranque en BD limpia | `db/migration/V24*.sql`, `V25*.sql` |
| B2 | CRÍTICA | Build | `CREATE TABLE IF NOT EXISTS reports` duplicado en HSQLDB test schema (líneas 188 + 227) | `persistence/src/test/resources/schema.sql:188,227` |
| B3 | CRÍTICA | Logging | `hibernate.show_sql=true` + `format_sql=true` en config de producción — error conceptual grave per docs/anti-patterns.md | `WebConfig.java:196-197` |

### 🟠 ALTOS (18)

| ID | Severidad | Área | Descripción corta | Archivo:línea |
|----|-----------|------|-------------------|---------------|
| S3 | ALTA | Seguridad | `AuthUser` conflaciona `verified && enabled` → mensaje "no verificada" para usuarios desactivados (UX confuso + disclosure) | `AuthUser.java:16` |
| S4 | ALTA | Seguridad | `AuthSupport.autoLogin` no invalida sesión antes de hidratar `SecurityContext` — session fixation | `AuthSupport.java:37-51` |
| S5 | ALTA | Privacy | `ReportServiceImpl.safeName()` deriva nombre del local-part del email → PII leak en mails masivos | `ReportServiceImpl.java` (safeName) |
| S6 | ALTA | Seguridad | `deactivateUser` impide self-deactivation pero NO impide desactivar a OTRO admin | `UserServiceImpl.java:358-383` |
| S7 | ALTA | Seguridad | `NewUserValidator` check fuera de TX + sin UNIQUE constraint en DB → race de emails duplicados | `NewUserValidator.java` |
| L1 | ALTA | Layering | **PATRÓN (10 instancias):** controllers usan `@AuthenticationPrincipal AuthUser` en lugar de `@ModelAttribute("loggedUser") User` | `RentRequestController.java` + `DashboardController.java` |
| L2 | ALTA | Layering | `EditProductController.updateStatus` acepta cualquier `ProductStatus` sin validar transición + descarta binding errors | `EditProductController.java:107` |
| L3 | ALTA | Layering | Doble régimen `permitAll()` + `@PreAuthorize` en `/images/**` — mezcla matchers con method security | `WebAuthConfig.java:71` + `ImageController.java:27` |
| L4 | ALTA | Layering | `RentServiceImpl.cancelRent` con lógica de ownership inline divergente del patrón `@PreAuthorize` del resto | `RentServiceImpl.java:212-227` |
| L5 | ALTA | Layering | `RentRequestController.respond` llama `findOwnedByProvider` y descarta resultado; `respondToRent` ya tiene `@PreAuthorize` → check duplicado | `RentRequestController.java:128` |
| L6 | ALTA | Layering | **PATRÓN (2 validators):** `NotSelfProviderValidator` y `CurrentPasswordMatchesValidator` usan `SecurityContextHolder` — viola strict placement | `NotSelfProviderValidator.java:51`, `CurrentPasswordMatchesValidator.java:24` |
| A1 | ALTA | Atomicidad | `RentServiceImpl.createRent` persiste el `Block` antes de validar conflicto en la misma TX → race de doble booking | `RentServiceImpl.java:79-90` |
| A2 | ALTA | Atomicidad | `ReportServiceImpl.submitReport` / `resolveReport` envían N emails **dentro** de `@Transactional` → race async vs commit, emails fantasma si rollback | `ReportServiceImpl.java` (métodos write) |
| A6 | ALTA | Atomicidad | Estado zombi en registro: `userService.create` + `issueToken` en TXs distintas; si falla el segundo, usuario queda creado sin token | `LoginController.java:76-85` |
| M3 | ALTA | Modelo | `ReviewJpaDao.findEligibleRentForReview` y `isEligibleForReview` usan criterios distintos — violación Single Source of Truth | `ReviewJpaDao.java:76-89, 91-111` |
| T1 | ALTA | Testing | Cero tests para `AdminActionServiceImpl`, `deactivateUser`/`reactivateUser`/`inviteAdmin`, `AdminActionJpaDao`, `ReportJpaDao` | `services/src/test/`, `persistence/src/test/` |
| V2 | ALTA | Performance | N+1 en dashboard: `Rent.product/block/renter` LAZY sin `JOIN FETCH` → ~48 queries extra por página de 12 rents | `RentJpaDao.java:393-397`, `Rent.java:28-38` |
| V3 | ALTA | Forms | `RentResponseForm` no se renderiza con `<form:form modelAttribute>`; los POST de respond se hacen con HTML plano sin Spring taglib — errores muertos | `rent-card.tag:169-178`, `rent-action-panel.tag:530-538` |
| V5 | ALTA | Vista | `CatalogController.appendParam` NO URL-encodea valores; query del usuario con `&` o `=` rompe paginación | `CatalogController.java:184, 195-198` |
| V7 | ALTA | Vista | **PATRÓN (3 archivos):** JS inline gigante en JSP/tags — `head.jsp` (~225 líneas), `modal.tag` (~187 líneas con lógica de precio duplicada), `lang-toggle.tag` (~91 líneas) | `head.jsp`, `modal.tag`, `lang-toggle.tag` |

### 🟡 MEDIOS (22)

| ID | Severidad | Área | Descripción corta | Archivo:línea |
|----|-----------|------|-------------------|---------------|
| A3 | MEDIA | Atomicidad | `EmailServiceImpl.sendEmailVerification`/`sendPasswordResetLink` sin try/catch en body builder → excepciones tragadas en thread `@Async` | `EmailServiceImpl.java` |
| A4 | MEDIA | Atomicidad | `ReviewServiceImpl` catchea `DuplicateKeyException` (Spring JDBC) sobre DAO JPA — nunca dispara | `ReviewServiceImpl.java` |
| A5 | MEDIA | Performance | Statistics over-fetch: `recordView` y `getStatistics` cargan producto entero solo para leer `providerId` / `title` | `ProductViewServiceImpl.java`, `ProductStatisticsServiceImpl.java` |
| A7 | MEDIA | Atomicidad | `ReportServiceImpl.resolveReport` sin lock optimista — 2 admins concurrentes generan duplicate audit entries | `ReportServiceImpl.java` |
| A8 | MEDIA | Atomicidad | `VerificationCooldownException` sin `@ExceptionHandler` para flujo `LoginController.register` → 500 en lugar de 429 | `LoginController.java`, `GlobalExceptionHandler.java` |
| A9 | MEDIA | Atomicidad | Falta `<error-page>` para 413 en `web.xml` | `web.xml` |
| M1 | MEDIA | Modelo | `Product` expone `@Transient` `effectivePrice`/`defaultPrice`/`effectiveSpecialPrices` hidratados por service → acoplamiento implícito modelo-service-view | `Product.java` |
| M2 | MEDIA | Modelo | `Rent` LAZY a Product/Block/Renter sin patron de fetch explícito (raíz del V2 N+1) | `Rent.java:28-38` |
| L7 | MEDIA | Layering | `DashboardController.computeReviewableRentIds` filter + collect + set-diff en el controller (pertenece al service) | `DashboardController.java:107-117` |
| L8 | MEDIA | Layering | `EditProductController` lanza `IllegalStateException` desde controller cuando falta default price | `EditProductController.java:107` |
| L9 | MEDIA | Layering | `EditProductForm extends PublishProductForm` con grupos de validación frágiles | `EditProductForm.java` |
| C2 | MEDIA | Calidad | **PATRÓN (4 excepciones):** `models/exception/` debería vivir en `service-contracts/.../exceptions/` | `EmailAlreadyUsed`, `InvalidEmail`, `InvalidSize`, `InvalidUser` |
| V4 | MEDIA | Vista | `CatalogController.normalizePageNumber` no clamp-ea cuando `page > totalPages` (mostraría página vacía) | `ProductServiceImpl.java:459-461` |
| V6 | MEDIA | Vista (XSS heurística) | `detail.jsp:72` ensambla JSON de specialPrices por concatenación EL sin `<c:out>` | `products/detail.jsp:72` |
| V9 | MEDIA | Vista | `pagination.tag` concatena `?` o `&page=N` asumiendo `baseUrl` siempre termina con `?` — feo, frágil | `pagination.tag:33,49,66,86,106,123` |
| V10 | MEDIA | Vista | **PATRÓN (2 tags):** `image-carousel.tag` y `image-gallery.tag` usan `${ctx}/images/...` en vez de `<c:url>` | `image-carousel.tag:29,37`, `image-gallery.tag:21` |
| T2 | MEDIA | Testing | **PATRÓN:** `Mockito.mock(Rent.class)` / `mock(Product.class)` — mockear entidades JPA esconde bugs de hidratación | `RentServiceImplTest.java`, `ReviewServiceImplTest.java`, etc. |
| T3 | MEDIA | Testing | `UserServiceImplTest` cubre ~12 passthroughs al DAO — viola docs/testing.md ("solo testear services con lógica") | `UserServiceImplTest.java` |
| T4 | MEDIA | Testing | `ProductStatisticsServiceImplTest.java:126-136` test comentado con `//TENGO QE PREGUNTAR SOBRE ESTE TEST` (unhappy path de ownership) | `ProductStatisticsServiceImplTest.java:126-136` |
| T5 | MEDIA | Testing | `RentJdbcDaoTest.java` y `ReviewJdbcDaoTest.java` vacíos (solo comments) — leftover del cambio de DAO | `RentJdbcDaoTest.java`, `ReviewJdbcDaoTest.java` |
| I1 | MEDIA | i18n | Labels hardcodeadas en español en `ProductStatisticsServiceImpl.java:167-170` (`DoughnutSlice.label` = "Activas", "Finalizadas", etc.) | `ProductStatisticsServiceImpl.java:167-170` |
| S8 | MEDIA | Seguridad | `sanitizeInternalUrl` no rechaza `javascript:` / `data:` / control chars — frágil (no explotable hoy con setup actual) | `WebAuthConfig.java:156-162` |

### ⚪ BAJOS (13)

| ID | Severidad | Área | Descripción corta | Archivo:línea |
|----|-----------|------|-------------------|---------------|
| B5 | BAJA | Calidad | **PATRÓN (5 archivos):** DAOs JDBC zombis con 100+ líneas commented (`ProductJdbcDao`, `PriceJdbcDao`, `RentJdbcDao`, `ReviewJdbcDao`, `FavoriteJdbcDao`) | `persistence/src/main/java/...JdbcDao.java` |
| C1 | BAJA | Calidad | `LandingController.landing()` deja código de debug commented in (`throw new RuntimeException("test")`) | `LandingController.java:13-14` |
| C3 | BAJA | Calidad | `@PathVariable` sin nombre explícito en varios endpoints | múltiples controllers |
| C4 | BAJA | Calidad | `LOGGER.debug` para state transitions importantes (registro, verify, reset) — deberían ser INFO | controllers de auth |
| C5 | BAJA | Calidad | `CurrentPasswordMatchesValidator` ya cubierto por L6 (señalar fuera de pattern adicionalmente) | (ver L6) |
| C6 | BAJA | Calidad | Magic strings: `'unverified'` duplicado en `login.jsp:57` y `WebAuthConfig:160`; slugs de Location duplicados en JSP | múltiples |
| C7 | BAJA | Calidad | `components.css` con 7336 líneas y cientos de bloques comentados; `styles.css` huérfano | `webapp/src/main/webapp/css/` |
| C8 | BAJA | Calidad | Tokens `--btn-cyan-*` duplicados entre `colors.css` y `buttons.css` | `css/colors.css`, `css/buttons.css` |
| C9 | BAJA | Calidad | `DateRange.java` en root de `webapp/validation/` (no en subpaquete `annotations/` o `validators/`) | `webapp/validation/DateRange.java` |
| C10 | BAJA | Calidad | `Currency.displayName` contiene símbolo `$` redundante con `Currency.symbol` | `Currency.java` |
| V1 | BAJA | Vista | `verify-email-sent.jsp:44` dead-code `${_csrf.token}` con CSRF off | `auth/verify-email-sent.jsp:44` |
| V8 | BAJA | Vista | `landing.jsp` hardcodea slugs de locations como strings literales (`bariloche`, `mendoza`, etc.) | `landing/landing.jsp:9-12,34-37` |
| V11 | BAJA | Vista | `LOGGER.debug` para state transitions importantes (ya consolidado en C4); `<%-- ... --%>` zombis con texto español | múltiples |

---

## SECCIONES DETALLADAS

### S1 — CSRF deshabilitado globalmente

**Severidad:** CRÍTICA · **Estado:** ⬜ pendiente

**Localización:** [`webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebAuthConfig.java:122`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebAuthConfig.java)

**Problema:**

Todos los POST de la app (login, register, publish, edit, delete, status change, rent request, payment, review, report, admin actions, deactivate, resolve report, favorites add/remove, profile updates) están expuestos a Cross-Site Request Forgery. Un atacante puede armar un HTML que el usuario logueado renderice (página externa) y forzarlo a ejecutar mutaciones. Evidencia de implementación inconclusa: `verify-email-sent.jsp:44` y `product-card.tag:102` imprimen `${_csrf.token}` / `${_csrf.parameterName}` como si el filter estuviera activo, sin que el filter chain valide nada.

**Código actual:**
```java
// WebAuthConfig.java:121-122
http
    .csrf(AbstractHttpConfigurer::disable)
```

**Fix propuesto:** Re-habilitar CSRF y propagar `${_csrf.token}` en todos los `<form:form>`. Si hay un motivo documentado para tenerlo off (e.g., REST API en construcción), dejar comentario explícito justo encima del `.csrf(::disable)` con la razón y el ticket que lo trackea.

```java
// WebAuthConfig.java (FIX)
http
    .csrf(csrf -> csrf
        .csrfTokenRepository(CookieCsrfTokenRepository.withHttpOnlyFalse())
    )
    // ...
```

**Archivos a modificar:**
- [`webapp/.../config/WebAuthConfig.java:122`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebAuthConfig.java)
- TODOS los `<form:form>` que ya no usen el token (debería propagarse automáticamente vía taglib si CSRF está on).

**Justificación:**
- **`docs/security.md`** — la configuración con `SecurityFilterChain` se documenta sin desactivar CSRF; ningún documento autoriza explícitamente disable.
- **`docs/anti-patterns.md`** §"Severidad: error conceptual grave" — *"Spring Security con orden de matchers incorrecto"* y otras vulnerabilidades de auth caen en esta categoría. CSRF disable de facto.
- **OWASP Top 10**: CSRF está en A8:2017 / A1:2021 (Broken Access Control).

---

### B1 — Migraciones Flyway V24 y V25 con número duplicado

**Severidad:** CRÍTICA · **Estado:** ⬜ pendiente

**Localización:** [`persistence/src/main/resources/db/migration/`](../../../../persistence/src/main/resources/db/migration/)

**Problema:**

Hay **dos** archivos con el prefijo `V24__` y **dos** con `V25__`:
```
V24__add_product_views.sql                  (feature: product-views, 2026-05-19 12:34)
V24__add_user_deactivation_columns.sql      (feature: moderation,    2026-05-19 19:02)
V25__add_return_statuses.sql                (feature: rents,         2026-05-19 12:34)
V25__create_admin_actions_table.sql         (feature: moderation,    2026-05-19 19:02)
```

Flyway **rechaza el arranque** contra Postgres con `FlywayException: Found more than one migration with version 24`. Imposible correr `mvn jetty:run` contra una BD limpia. Confirmado leyendo los archivos.

**Fix propuesto:** renumerar las migraciones del feature `moderation` (que se sumaron después) a V25/V26/V27:
```
V24__add_product_views.sql           ← queda
V25__add_return_statuses.sql         ← queda
V26__add_user_deactivation_columns.sql   ← era V24__add_user_deactivation_columns.sql
V27__create_admin_actions_table.sql      ← era V25__create_admin_actions_table.sql
V28__create_reports_table.sql            ← era V26__create_reports_table.sql
```
Y ajustar [`persistence/src/test/resources/schema.sql`](../../../../persistence/src/test/resources/schema.sql) si depende del orden.

**Archivos a modificar:**
- Renombrar 3 archivos en `persistence/src/main/resources/db/migration/`
- Verificar que en una BD postgres limpia, `mvn jetty:run` arranca sin error de Flyway.

**Justificación:**
- **`docs/setup.md`** §"Schema parity" — *"Every Flyway migration that changes structure or constraints must also update `persistence/src/test/resources/schema.sql` so HSQLDB matches PostgreSQL after the migration runs."* Implícito: las versiones son únicas.
- **Flyway docs**: versiones de migración son `UNIQUE`. Build-breaker.

---

### B2 — `CREATE TABLE IF NOT EXISTS reports` duplicado en HSQLDB test schema

**Severidad:** CRÍTICA · **Estado:** ⬜ pendiente

**Localización:** [`persistence/src/test/resources/schema.sql:188 y 227`](../../../../persistence/src/test/resources/schema.sql)

**Problema:**

El schema HSQLDB de tests tiene **el mismo `CREATE TABLE IF NOT EXISTS reports`** declarado dos veces. La segunda definición se ignora silenciosamente por `IF NOT EXISTS`, pero:
1. Si las dos definiciones divergen (columnas distintas), HSQLDB usa la primera, tests pueden romper en silencio.
2. Indica un merge mal resuelto entre la feature `moderation` y otra rama.
3. Viola schema parity con Flyway (V26 es la fuente canónica).

Confirmado con `grep -n "CREATE TABLE IF NOT EXISTS reports" persistence/src/test/resources/schema.sql` → líneas 188 y 227.

**Fix propuesto:** eliminar el bloque duplicado (líneas 227-249) y verificar que el bloque restante (188) refleja exactamente la migración `V26__create_reports_table.sql`.

**Justificación:**
- **`docs/testing.md`** §"Schema parity" — *"Every Flyway migration that changes structure or constraints must also update `persistence/src/test/resources/schema.sql` so HSQLDB matches PostgreSQL after the migration runs."*
- **`docs/anti-patterns.md`** §"Severidad: error grave" — schema duplicado es leftover de merge sin resolver.

---

### B3 — `hibernate.show_sql=true` + `format_sql=true` en config de producción

**Severidad:** CRÍTICA · **Estado:** ⬜ pendiente

**Localización:** [`webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java:196-197`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java)

**Problema:**

```java
// WebConfig.java:194-198
final Properties props = new Properties();
// ...
props.setProperty("hibernate.show_sql", "true");
props.setProperty("format_sql", "true");
```

Cada query SQL emitida por Hibernate sale por `System.out` (bypass total de Logback). Implicaciones:
- En producción los logs se llenan de SQL crudo sin estructura, sin rotation, sin niveles. Logback no lo controla.
- Performance: serializar cada query a string + flush a stdout costoso bajo carga.
- Disclosure: queries muestran parámetros (PII) que terminan en archivos genéricos del contenedor.

**Fix propuesto:** quitar ambas líneas. Si se necesita ver SQL en dev, agregarlo en `logback-test.xml` (Logger `org.hibernate.SQL` en DEBUG + `org.hibernate.orm.jdbc.bind` en TRACE) tal como sugiere `docs/logging.md`. El logback-test.xml ya está excluido del WAR de prod.

```java
// WebConfig.java (FIX)
// borrar las líneas 196-197
// props.setProperty("hibernate.show_sql", "true");
// props.setProperty("format_sql", "true");
```

**Justificación:**
- **`docs/logging.md`** §"Cátedra directives — logging checklist" — *"No loguear a nivel `DEBUG` en prod"* + *"Nunca usar salida estándar para loguear. Prohibido `System.out.println`..."* + *"No loguear a archivos genéricos del contenedor (ERROR CONCEPTUAL GRAVE)"*. `hibernate.show_sql=true` redirige a stdout/catalina.out.
- **`docs/anti-patterns.md`** §"Severidad: error conceptual grave" — *"Loguear a nivel DEBUG o INFO en producción"* + *"Loguear a archivos genéricos del contenedor"*.

---

### S3 — `AuthUser` conflaciona `verified && enabled` → UX confuso + posible disclosure

**Severidad:** ALTA · **Estado:** ⬜ pendiente

**Localización:** [`webapp/src/main/java/ar/edu/itba/paw/webapp/auth/AuthUser.java:13-16`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/auth/AuthUser.java)

**Problema:** el constructor empuja `verified && enabled` al flag `enabled` de `UserDetails`. Spring lanza `DisabledException` en ambos casos. El `?error=unverified` resultante (línea 160 de WebAuthConfig) le dice al usuario *"verifica tu email"* incluso si la cuenta fue **desactivada por un admin**. Disclosure menor y UX rota.

**Fix:** mapear `enabled=isVerified()` (DisabledException) + `accountNonLocked=isEnabled()` (LockedException) por separado, y agregar `?error=disabled` distinto a `?error=unverified` en formLogin.

**Justificación:**
- **`docs/security.md`** §"`accountNonLocked` — use it for soft account lock" — explícito sobre usar este flag para usuarios deshabilitados.

---

### S4 — Session fixation en `AuthSupport.autoLogin`

**Severidad:** ALTA · **Estado:** ⬜ pendiente

**Localización:** [`webapp/.../controller/AuthSupport.java:37-51`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/AuthSupport.java)

**Problema:** después de hidratar el `SecurityContext` con las credenciales nuevas, NO se invalida la sesión anterior. Vector clásico: el atacante setea el cookie de sesión en el navegador de la víctima antes del login, y tras el `autoLogin` esa misma sesión está autenticada.

**Fix:** `request.getSession(false).invalidate()` + crear nueva sesión + transferir el SecurityContext.

**Justificación:** **`docs/security.md`** §"Spring Security wiring" cubre la integración pero no menciona explícitamente session fixation. Sin embargo, **OWASP A07 (Identification & Authentication Failures)** lo lista como vector estándar; Spring Security's session fixation protection es la defensa canónica y se desactivó al manipular el SecurityContext manualmente.

---

### S5 — `ReportServiceImpl.safeName()` deriva nombre del local-part del email → PII leak

**Severidad:** ALTA · **Estado:** ⬜ pendiente

**Localización:** [`services/.../ReportServiceImpl.java`](../../../../services/src/main/java/ar/edu/itba/paw/services/ReportServiceImpl.java) (método `safeName`)

**Problema:** cuando el `User.name` está vacío/null, `safeName(user)` parsea el local-part del email para usarlo como "nombre" en los mails de notificación de report. Esto fuga PII (parte de un email puede contener nombre real) a otros usuarios que reciben la notificación.

**Fix:** usar un fallback genérico como `<spring:message code="report.notification.user-fallback"/>` (i18n) sin tocar el email.

**Justificación:**
- **`docs/logging.md`** §"What NEVER to log (PII)" — lista explícitamente *"User name, surname"* como PII prohibido de exponer. Aplica también a mails enviados a terceros, no solo a logs.

---

### S6 — `deactivateUser` impide self-deactivation pero NO impide desactivar otro admin

**Severidad:** ALTA · **Estado:** ⬜ pendiente

**Localización:** [`services/.../UserServiceImpl.java:358-383`](../../../../services/src/main/java/ar/edu/itba/paw/services/UserServiceImpl.java)

**Problema:** validé el código. Líneas 362-366 bloquean `actorAdminId.equals(targetUserId)` (self-deactivation). NO hay check de que `target.getRole() != ADMIN`. Un admin puede desactivar a otro admin. Combinado con la falta de "audit log requiere admin activo + verificación", abre el riesgo de un admin comprometido desactivando al resto. JSP esconde el botón visualmente, pero el endpoint POST acepta el target.

**Código actual:**
```java
// UserServiceImpl.java:358-383
public User deactivateUser(final Long actorAdminId, final Long targetUserId, final String reason) {
    if (actorAdminId == null || targetUserId == null) {
        throw new InvalidUserException("actorAdminId and targetUserId are required");
    }
    if (actorAdminId.equals(targetUserId)) {
        // ... self check OK
        throw new ForbiddenException("Admins cannot deactivate themselves");
    }
    final User target = userDao.findById(targetUserId)
            .orElseThrow(() -> new ResourceNotFoundException("user " + targetUserId + " not found"));
    if (!target.isEnabled()) { ... }
    // FALTA: if (target.getRole() == UserRole.ADMIN) throw new ForbiddenException(...)
```

**Fix:** agregar check `target.getRole() != UserRole.ADMIN` o requerir confirmación adicional para admin-on-admin.

**Justificación:**
- **`docs/security.md`** §"Ownership — service-level pattern" — el patrón canónico tira `ForbiddenException`. El espíritu de la regla es prevenir mutaciones cross-recurso no autorizadas; un admin sobre otro admin es escalación lateral.

---

### S7 — Race condition en `NewUserValidator` + sin UNIQUE constraint en DB

**Severidad:** ALTA · **Estado:** ⬜ pendiente

**Localización:** [`webapp/.../validation/validators/NewUserValidator.java`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/NewUserValidator.java)

**Problema:** el check `userService.findByEmail(email).isEmpty()` corre **fuera** de la TX de creación. Dos requests concurrentes pasan ambos, después uno tira `DataIntegrityViolationException` (si hay UNIQUE) o crea duplicados (si no hay). `UserJpaDao.findByEmail` usa `getResultList().stream().findFirst()` — si hay dos rows con el mismo email, el login resuelve uno indeterminadamente. Sin handler en `GlobalExceptionHandler`, la DIVE termina en 500.

**Fix:**
1. Confirmar / agregar UNIQUE constraint en `users.email` (verificar `V1__initial_schema.sql` + parity en `schema.sql`).
2. En `UserServiceImpl.createUser`, capturar `DataIntegrityViolationException` y mapear a `EmailAlreadyUsedException`.
3. Validator queda como UX-first-check; el service es la defense-in-depth.

**Justificación:**
- **`docs/forms-and-validation.md`** §"Validators that need database access" + §"Service-thrown business exceptions in lieu of validator" — la "race que no se puede expresar como constraint" se maneja con excepción de servicio.

---

### L1 — PATRÓN: Controllers usan `@AuthenticationPrincipal AuthUser` en lugar de `@ModelAttribute("loggedUser") User`

**Severidad:** ALTA · **Estado:** ⬜ pendiente

**Tipo:** PATRÓN (10 instancias confirmadas con `grep -rn "@AuthenticationPrincipal" webapp/src/main/java/` → 10 hits)

**Localización:**
- [`RentRequestController.java`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/RentRequestController.java) — 8 puntos (líneas 65, 87, 102, 122, 138, 156, 169, 176)
- [`DashboardController.java`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/DashboardController.java) — 2 puntos (líneas 41, 53)

**Problema:** el equipo fijó en `docs/security.md` el patrón canónico: el usuario logueado se inyecta como `@ModelAttribute("loggedUser") final User loggedUser` (resuelto en `CurrentUserAdvice`). El motivo es desacoplar controllers del wrapper `AuthUser` (detalle de implementación del paquete `webapp.auth`). Estos dos controllers violan el patrón sistemáticamente — el resto del proyecto cumple, dejando inconsistencia que confunde a futuros lectores y empuja a `webapp.auth` fuera de su responsabilidad.

**Fix sistémico:** reemplazar todos los `@AuthenticationPrincipal final AuthUser authUser` por `@ModelAttribute("loggedUser") final User loggedUser` y reemplazar `authUser.getUser()...` por `loggedUser...`.

**Justificación:**
- **`docs/security.md`** §"Accessing the logged-in user from controllers" — *"Convention: use `@ModelAttribute("loggedUser") final User loggedUser`. Do NOT use `@AuthenticationPrincipal`, do NOT call `SecurityContextHolder` from controllers"*.
- **`docs/security.md`** §"`UserDetailsService` + `AuthUser` (project pattern)" — *"Controllers MUST NOT depend on `AuthUser` directly."*

---

### L2 — `EditProductController.updateStatus` acepta cualquier `ProductStatus` sin validar transición

**Severidad:** ALTA · **Estado:** ⬜ pendiente

**Localización:** [`webapp/.../controller/EditProductController.java:107`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/EditProductController.java)

**Problema:** el endpoint POST recibe `ProductStatus newStatus` y delega a `productService.updateStatus(id, newStatus)`. No valida transiciones permitidas (e.g., `DELETED → ACTIVE` no debería ser posible). Además, descarta silenciosamente errores de binding (`if (errors.hasErrors()) return new ModelAndView("redirect:/my-listings")`).

**Fix:**
1. Validar transición permitida en service (`ProductStatus` debería tener tabla de `canTransitionTo`).
2. En binding error → renderizar form de edit, no redirect (PRG correcto preserva errores solo en éxito).

**Justificación:**
- **`docs/forms-and-validation.md`** §"Controller-side rules for forms" — *"On validation errors → return the form view (NOT redirect — a redirect drops the model, including the errors)."*
- **`docs/domain-and-layering.md`** §"Services" — *"All business logic belongs in services"* — las transiciones de estado son business logic.

---

### L3 — Doble régimen de autorización en `/images/**`: `permitAll()` + `@PreAuthorize`

**Severidad:** ALTA · **Estado:** ⬜ pendiente

**Localización:** [`webapp/.../config/WebAuthConfig.java:71`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebAuthConfig.java) + [`webapp/.../controller/ImageController.java:27`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ImageController.java)

**Problema:** `WebAuthConfig` declara `/images/**` como `permitAll()`. Pero `ImageController.serveImage` tiene `@PreAuthorize("@imageAccessHandler.canViewImage(authentication, #id)")`. Esto mezcla los dos regímenes y viola explícitamente la "single source of truth" del proyecto.

**Fix:** elegir uno:
- **Opción A** (recomendada): todas las rutas de imagen en `permitAll()`, ownership se valida en el service `ImageService.findAccessible(id, viewerId)` (patrón canónico).
- **Opción B**: declarar `/images/**` como `authenticated()` y NO usar `@PreAuthorize` en el controller.

**Justificación:**
- **`docs/security.md`** §"ACL — single source of truth" — *"Do NOT mix `requestMatchers` in `WebAuthConfig` with `@PreAuthorize` annotations on controllers/services. Pick one."*
- **`docs/security.md`** §"Anti-patterns flagged by the cátedra" — *"Mixed `@PreAuthorize` + `requestMatchers` — pick one."*

---

### L4 — `RentServiceImpl.cancelRent` con lógica de ownership inline divergente del patrón `@PreAuthorize`

**Severidad:** ALTA · **Estado:** ⬜ pendiente

**Localización:** [`services/.../RentServiceImpl.java:212-227`](../../../../services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java)

**Problema:** el resto de los métodos del service usa `@PreAuthorize("@rentAccessHandler...")`. `cancelRent` reimplementa la validación de participación a mano, con código divergente. Resultado: dos formas de chequear ownership en el mismo service → futuros bugs por divergencia.

**Fix:** convertir `cancelRent` al patrón estándar `@PreAuthorize("@rentAccessHandler.canCancelAsRenter(authentication, #rentId)")` (o equivalente).

**Justificación:**
- **`docs/security.md`** §"ACL — single source of truth"
- **`docs/domain-and-layering.md`** §"Single Source of Truth"

---

### L5 — `RentRequestController.respond` llama `findOwnedByProvider` y descarta el resultado (check duplicado)

**Severidad:** ALTA · **Estado:** ⬜ pendiente

**Localización:** [`webapp/.../controller/RentRequestController.java:128`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/RentRequestController.java)

**Problema:** el controller invoca `rentService.findOwnedByProvider(rentId, ...)` y descarta el `Rent` retornado. `respondToRent` (línea 148 del service) ya tiene `@PreAuthorize("@rentAccessHandler.canAccessAsProvider(authentication, #rentId)")`. Check duplicado, double cost de DB, dos lugares para mantener.

**Fix:** eliminar la línea 128 del controller. Si el `Rent` se necesita para construir la vista de error, llamarlo después del service.

**Justificación:** `docs/security.md` + `docs/domain-and-layering.md` §"Single Source of Truth". El plan [`0_Plans/rents/plan_rent-controller-preauthorize-cleanup.md`](../../../../0_Plans/rents/plan_rent-controller-preauthorize-cleanup.md) ya está registrado para este patrón.

---

### L6 — PATRÓN: Validators usan `SecurityContextHolder` (violación strict placement)

**Severidad:** ALTA · **Estado:** ⬜ pendiente

**Tipo:** PATRÓN (2 instancias)

**Localización:**
- [`webapp/.../validation/validators/CurrentPasswordMatchesValidator.java:24`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/CurrentPasswordMatchesValidator.java)
- [`webapp/.../validation/validators/NotSelfProviderValidator.java:51`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/NotSelfProviderValidator.java)

**Código actual (NotSelfProviderValidator:51):**
```java
import org.springframework.security.core.context.SecurityContextHolder;
// ...
final Authentication auth = SecurityContextHolder.getContext().getAuthentication();
```

**Problema:** `docs/security.md` define una "strict placement rule" para `SecurityContextHolder`: SOLO en `webapp.auth` o en `CurrentUserAdvice`. Validators deben inyectar **services** y recibir el contexto necesario por parámetro/atributo del form. La regla existe para que controllers/services/validators sean testeables sin Spring Security context.

**Fix:** ambos validators deben recibir el `userId` (o email) como un campo del form o como un atributo del request. El usuario logueado se inyecta vía controller → form → validator, no se "saca" del thread-local.

**Justificación:**
- **`docs/security.md`** §"`SecurityContextHolder` — strict placement rule" — tabla explícita:
  | Layer | Allowed? |
  |---|---|
  | Controllers | NO |
  | Services | NO |
  | `webapp.auth` | YES |
  | `@ControllerAdvice` (`CurrentUserAdvice`) | YES |
  — **Validators no están en la whitelist** → equivalen a "fuera del scope permitido".
- **`docs/forms-and-validation.md`** §"Validators that need database access" — *"If a validator must look up data (e.g. checking whether a `productId` exists), inject a **Service** into the validator — never inject a DAO directly."* La regla análoga aplica para el contexto de auth.

---

### A1 — Race de doble booking en `RentServiceImpl.createRent`

**Severidad:** ALTA · **Estado:** ⬜ pendiente

**Localización:** [`services/.../RentServiceImpl.java:79-90`](../../../../services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java)

**Problema:** `createRent` confía en que `RentAvailabilityValidator` ya validó conflict. Pero entre el validator (fuera de TX) y el `INSERT` puede haber otra TX concurrente que insertó el conflicto. El método persiste el `Block` antes de re-validar conflict dentro de la misma TX.

**Fix:**
1. **Defense-in-depth en service:** re-check de conflict como **primera operación** dentro de `@Transactional` de `createRent`.
2. **Constraint en DB (definitivo):** UNIQUE constraint sobre `(product_id, daterange)` para rents con `status NOT IN ('CANCELLED','PAYMENT_CANCELLED','REJECTED')`. Manejar `DataIntegrityViolationException` en service mapeándola a `RentConflictException`.

**Justificación:**
- **`docs/anti-patterns.md`** §"Severidad: error grave" — concurrencia y race conditions son flagged.
- **`docs/forms-and-validation.md`** §"Service-thrown business exceptions in lieu of validator" — el motivo exacto.

---

### A2 — Emails enviados **dentro** de `@Transactional` → race con commit / emails fantasma

**Severidad:** ALTA · **Estado:** ⬜ pendiente

**Localización:** [`services/.../ReportServiceImpl.java`](../../../../services/src/main/java/ar/edu/itba/paw/services/ReportServiceImpl.java) (métodos `submitReport`, `resolveReport`)

**Problema:** `submitReport` y `resolveReport` están anotados con `@Transactional` y dentro del método invocan `emailService.send*` (que es `@Async`). Dos riesgos:
1. **Emails fantasma:** si la TX rolbackea después del envío, el mail ya salió (no se puede des-enviar).
2. **`@Async` no propaga TX al thread async:** el async corre en otro hilo, sin transacción del caller — pero si la lógica de email requiere la entidad recién persistida y aún no commited, falla con `LazyInitializationException` u objetos stale.

**Fix:** dispatcher pattern — el service `@Transactional` solo persiste; un application event listener (post-commit) dispara los `@Async` de email. Spring soporta `@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)`.

**Justificación:**
- **`docs/architecture.md`** §"Transaction management" — *"Service methods invoked by `@Async` need to be aware that `@Transactional` does not propagate the active transaction to the async thread."*
- **`docs/architecture.md`** §"`@Async` and ThreadLocal pitfalls" — explícito sobre los problemas.

---

### A6 — Estado zombi en registro: `userService.create` + `issueToken` sin TX unificada

**Severidad:** ALTA · **Estado:** ⬜ pendiente

**Localización:** [`webapp/.../controller/LoginController.java:76-85`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/LoginController.java)

**Problema:** `registerOrLinkGuest` y `issueToken` viven en transacciones distintas. Si `issueToken` falla (BD caída, SMTP down, lo que sea), el usuario queda creado en DB con `verified=false` pero sin token, y la "Reenvíame el mail" tiene cooldown → cuenta inutilizable.

**Fix:** mover ambas operaciones a un método único del service con `@Transactional` (`registerAndIssueToken`).

**Justificación:**
- **`docs/architecture.md`** §"Transaction management" — atomicidad de operaciones de negocio.
- **`docs/anti-patterns.md`** §"Severidad: error grave" — estado inconsistente / zombie state.

---

### M3 — `ReviewJpaDao.findEligibleRentForReview` vs `isEligibleForReview` con criterios distintos (SSoT violado)

**Severidad:** ALTA · **Estado:** ⬜ pendiente

**Localización:**
- [`persistence/.../ReviewJpaDao.java:76-89`](../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/ReviewJpaDao.java) — `findEligibleRentForReview`
- [`persistence/.../ReviewJpaDao.java:91-111`](../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/ReviewJpaDao.java) — `isEligibleForReview`

**Problema:** los dos métodos chequean elegibilidad de un rent para review, pero con **criterios distintos** de RentStatus aceptados y de chequeo de `block_to`. Cualquier divergencia produce un caso donde uno dice "elegible" y el otro "no elegible" → bug latente.

**Fix:** extraer la lógica de elegibilidad a una constante de query (`@Query` reusable) o a un método helper `private`, e invocarlo desde ambos.

**Justificación:**
- **`docs/domain-and-layering.md`** §"Single Source of Truth" — *"Every business rule must have a single authoritative implementation."*

---

### T1 — Cero tests para AdminAction/Report services y DAOs nuevos

**Severidad:** ALTA · **Estado:** ⬜ pendiente

**Localización:** `services/src/test/java/`, `persistence/src/test/java/`

**Problema:** la feature `moderation` introdujo `AdminActionServiceImpl`, `ReportServiceImpl`, `AdminActionJpaDao`, `ReportJpaDao`. El plan original (`0_Plans/moderation/plan_admin-moderation-and-reports.md` Fases 1.5/3/4) pedía tests específicos para `deactivateUser`/`reactivateUser`/`inviteAdmin` (happy + unhappy paths de ownership). Ninguno existe.

**Fix:** crear:
- `services/src/test/java/.../AdminActionServiceImplTest.java`
- `services/src/test/java/.../ReportServiceImplTest.java`
- `persistence/src/test/java/.../AdminActionJpaDaoTest.java`
- `persistence/src/test/java/.../ReportJpaDaoTest.java`

Cubriendo:
- Happy path: deactivate, reactivate, invite admin, submit report, resolve report.
- Unhappy: self-deactivate (S6), already-deactivated, target inexistente, ownership violation.

**Justificación:**
- **`docs/testing.md`** §"Required test coverage" — *"All flows that touch the database must have tests — happy paths AND unhappy paths."*
- **`docs/anti-patterns.md`** §"Severidad: error conceptual grave" — *"No tener tests"*.

---

### V2 — N+1 en dashboard: Rent.product/block/renter LAZY sin JOIN FETCH

**Severidad:** ALTA · **Estado:** ⬜ pendiente

**Localización:** [`persistence/.../RentJpaDao.java:393-397`](../../../../persistence/.../RentJpaDao.java) (método `fetchByIds`) + [`models/.../Rent.java:28-38`](../../../../models/src/main/java/ar/edu/itba/paw/models/Rent.java) (FetchType.LAZY)

**Problema:** `Rent` tiene `@ManyToOne(fetch = LAZY)` a `Product`, `Block`, `Renter`. `fetchByIds` los carga sin `JOIN FETCH`. Después `assembleRentData` accede a `r.getProduct().getTitle()`, `r.getBlock().getBlockFrom()`, etc. → 1 query inicial + (12 rents × 3 lazy associations) = ~48 queries adicionales por página.

**Fix:** patrón 1+1 query (`docs/hibernate-migration.md` / `wiki/concepts/hibernate-jpa.md`):
- Native query de IDs paginados (1).
- JPQL `WHERE id IN :ids JOIN FETCH r.product JOIN FETCH r.block JOIN FETCH r.renter ORDER BY ...` (1).

**Justificación:**
- **`docs/guidelines.md`** §"Data Access & Performance" — *"Avoid N+1 query patterns... Prefer fetching all required data in a single query."*
- **`docs/anti-patterns.md`** §"Severidad: error conceptual grave" — *"N+1 queries / JOINs en Java"*.

---

### V3 — `RentResponseForm` no se renderiza con `<form:form modelAttribute>` (bypass del taglib + errors muertos)

**Severidad:** ALTA · **Estado:** ⬜ pendiente

**Localización:** [`webapp/.../tags/rent-card.tag:169-178`](../../../../webapp/src/main/webapp/WEB-INF/tags/rent-card.tag) + [`webapp/.../tags/rent-action-panel.tag:530-538`](../../../../webapp/src/main/webapp/WEB-INF/tags/rent-action-panel.tag)

**Problema:** los POST a `/rents/{id}/respond` se hacen con `<form action="..."> <input type="hidden" name="accepted">` plano, sin `<form:form modelAttribute="rentResponseForm">`. Si CSRF se activa (S1), todos esos forms rompen. Adicionalmente, los `BindingResult.hasErrors()` del controller setean `responseError` flash, pero ningún JSP lo lee → dead flow.

**Fix:** convertir los forms a `<form:form modelAttribute="rentResponseForm">` con `<form:hidden path="accepted">` y `<form:errors path="accepted">`.

**Justificación:**
- **`docs/forms-and-validation.md`** §"Forms con Spring Form Taglib" — patrón canónico.
- **`docs/views-and-jsp.md`** §"Forms con Spring Form Taglib"

---

### V5 — `CatalogController.appendParam` NO URL-encodea valores

**Severidad:** ALTA · **Estado:** ⬜ pendiente

**Localización:** [`webapp/.../controller/CatalogController.java:184, 195-198`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/CatalogController.java)

**Problema:** `appendParam` concatena `name=value` sin URL-encoding. Si el usuario busca `foo&page=99` o usa caracteres especiales (`&`, `=`, `+`, espacios, UTF-8), la `filterQueryString` resultante corrompe la URL de paginación.

**Fix:**
```java
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

private void appendParam(final StringBuilder sb, final String name, final String value) {
    if (sb.length() > 0) sb.append('&');
    sb.append(name).append('=')
      .append(URLEncoder.encode(value, StandardCharsets.UTF_8));
}
```
Mejor aún: delegar a `<c:url>` + `<c:param>` desde el JSP.

**Justificación:**
- **`docs/views-and-jsp.md`** §"`<c:url>` para todos los recursos y URLs" — *"`<c:url>` aplica el context path correcto y encoda parámetros."*

---

### V7 — PATRÓN: JS inline gigante en JSPs/tags

**Severidad:** ALTA · **Estado:** ⬜ pendiente

**Tipo:** PATRÓN (3 archivos)

**Localización:**
- [`webapp/.../views/layout/head.jsp`](../../../../webapp/src/main/webapp/WEB-INF/views/layout/head.jsp) — ~225 líneas de JS inline (init theme, viewport, etc.)
- [`webapp/.../tags/modal.tag`](../../../../webapp/src/main/webapp/WEB-INF/tags/modal.tag) — ~187 líneas con **lógica de quote/precio replicada del backend** (duplica cálculos)
- [`webapp/.../tags/lang-toggle.tag`](../../../../webapp/src/main/webapp/WEB-INF/tags/lang-toggle.tag) — ~91 líneas

**Problema:** la lógica JS inline es:
1. **Mantenibilidad pésima**: 500+ líneas de JS no testeadas, no minificables, no cacheables.
2. **Duplicación de business logic**: `modal.tag` calcula precios, replicando lógica que vive en `PriceService` (violación `docs/domain-and-layering.md` §"Views (JSP) & JavaScript: must NOT contain business logic").
3. **XSS surface**: cualquier `${...}` dentro de un bloque `<script>` debe ir como `data-*` escapado o JSON serializado, no concatenado.

**Fix:**
1. Extraer todo el JS a archivos `.js` separados en `webapp/css/` o `webapp/js/`.
2. La lógica de precio en `modal.tag` se reemplaza por una llamada al endpoint `GET /products/{id}/quote` (existe — ver `0_Plans/prices/plan_quote-endpoint.md`).
3. Pasar datos del JSP a JS vía `<script type="application/json" id="data">...</script>` y leerlos desde JS.

**Justificación:**
- **`docs/guidelines.md`** §"CSS Guidelines" — *"Do NOT write CSS inside JSP files"* (analógico para JS por el espíritu de separación de concerns).
- **`docs/domain-and-layering.md`** §"Views (JSP) & JavaScript" — *"Views and JavaScript must NOT contain business logic."*
- **`docs/views-and-jsp.md`** §"Antipatterns en JSP que el corrector castiga" — *"Filtrar / ordenar / deduplicar colecciones en el JSP — pertenece al service."*

---

### Hallazgos MEDIOS (resumen)

Cada uno se documenta con su archivo:línea y la regla violada. Para brevedad del DICTAMEN, se listan acá sin código actual/fix detallado (el detalle vive en `meta/raw-agent-outputs/`).

- **A3** [`services/.../EmailServiceImpl.java`](../../../../services/src/main/java/ar/edu/itba/paw/services/EmailServiceImpl.java) — `sendEmailVerification`/`sendPasswordResetLink` sin try/catch en body builder; comparar con `sendAdminInvite:781` que sí lo tiene. **`docs/logging.md`** §"Async methods".

- **A4** [`services/.../ReviewServiceImpl.java`](../../../../services/src/main/java/ar/edu/itba/paw/services/ReviewServiceImpl.java) — catch `DuplicateKeyException` (clase de Spring JDBC) sobre DAO JPA. Hibernate lanza `DataIntegrityViolationException`. El catch nunca dispara. **`docs/guidelines.md`** §"Exception handling".

- **A5** [`services/.../ProductViewServiceImpl.java`](../../../../services/src/main/java/ar/edu/itba/paw/services/ProductViewServiceImpl.java), [`ProductStatisticsServiceImpl.java`](../../../../services/src/main/java/ar/edu/itba/paw/services/ProductStatisticsServiceImpl.java) — over-fetch (~16 queries por `/products/{id}/stats`). **`docs/guidelines.md`** §"Data Access & Performance".

- **A7** [`services/.../ReportServiceImpl.java`](../../../../services/src/main/java/ar/edu/itba/paw/services/ReportServiceImpl.java) — `resolveReport` sin lock optimista. Si dos admins resuelven el mismo report al mismo tiempo, genera dos `AdminAction` entries. **`docs/architecture.md`** §"Transaction management".

- **A8** [`LoginController.java`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/LoginController.java) — `VerificationCooldownException` sin `@ExceptionHandler` para flujo `register`; se captura solo en `resendByEmail`. **`docs/architecture.md`** §"`@ControllerAdvice` pair".

- **A9** [`webapp/.../WEB-INF/web.xml`](../../../../webapp/src/main/webapp/WEB-INF/web.xml) — falta `<error-page>` para 413. **`docs/architecture.md`** (tabla de exception mapping).

- **M1** [`models/.../Product.java`](../../../../models/src/main/java/ar/edu/itba/paw/models/Product.java) — campos `@Transient` (`effectivePrice`, `defaultPrice`, `effectiveSpecialPrices`) poblados por service. Modelo acoplado a service. **`docs/domain-and-layering.md`** §"Rule of Thumb".

- **M2** [`models/.../Rent.java:28-38`](../../../../models/src/main/java/ar/edu/itba/paw/models/Rent.java) — raíz del V2 N+1.

- **L7** [`DashboardController.java:107-117`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/DashboardController.java) — `computeReviewableRentIds` filtra/colecta en controller. **`docs/domain-and-layering.md`** §"Controllers".

- **L8** [`EditProductController.java:107`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/EditProductController.java) — `IllegalStateException` desde controller cuando falta default price. **`docs/guidelines.md`** §"Error Handling".

- **L9** [`webapp/.../form/EditProductForm.java`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/form/EditProductForm.java) — `extends PublishProductForm` con grupos de validación frágiles. **`docs/forms-and-validation.md`**.

- **C2** PATRÓN — `models/exception/` (4 excepciones) deberían vivir en `service-contracts/.../exceptions/` (ya tiene 12 ahí). **`docs/architecture.md`** §"`@ControllerAdvice` pair" — *"They live in `service-contracts/...exceptions`"*.

- **V4** [`services/.../ProductServiceImpl.java:459-461`](../../../../services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java) — `normalizePageNumber` no clamp-ea cuando `page > totalPages`. **`docs/pagination-and-search.md`** §"Query parameter validation (GET)".

- **V6** [`webapp/.../views/products/detail.jsp:72`](../../../../webapp/src/main/webapp/WEB-INF/views/products/detail.jsp) — ensambla JSON de specialPrices por concatenación EL sin `<c:out>`. **`docs/views-and-jsp.md`** §"XSS".

- **V9** [`webapp/.../tags/pagination.tag`](../../../../webapp/src/main/webapp/WEB-INF/tags/pagination.tag) — concat `?`/`&` asumiendo `baseUrl` siempre termina con `?`. **`docs/pagination-and-search.md`**.

- **V10** PATRÓN (`image-carousel.tag:29,37` + `image-gallery.tag:21`) — usan `${ctx}/images/...` en vez de `<c:url>`. **`docs/views-and-jsp.md`** §"`<c:url>` para todos los recursos".

- **T2** Tests con `Mockito.mock(Rent.class)` / `mock(Product.class)` (entidades JPA). Esconde bugs de hidratación. **`docs/testing.md`**.

- **T3** [`services/src/test/java/.../UserServiceImplTest.java`](../../../../services/src/test/java/ar/edu/itba/paw/services/UserServiceImplTest.java) — cubre ~12 passthroughs al DAO. **`docs/testing.md`** §"What to test in services".

- **T4** [`services/src/test/.../ProductStatisticsServiceImplTest.java:126-136`](../../../../services/src/test/java/ar/edu/itba/paw/services/ProductStatisticsServiceImplTest.java) — test comentado `//TENGO QE PREGUNTAR SOBRE ESTE TEST` (unhappy de ownership). **`docs/testing.md`** §"Required test coverage".

- **T5** [`persistence/src/test/.../RentJdbcDaoTest.java`](../../../../persistence/src/test/java/ar/edu/itba/paw/persistence/RentJdbcDaoTest.java) y `ReviewJdbcDaoTest.java` vacíos. **`docs/guidelines.md`** §"Repository hygiene".

- **I1** [`services/.../ProductStatisticsServiceImpl.java:167-170`](../../../../services/src/main/java/ar/edu/itba/paw/services/ProductStatisticsServiceImpl.java) — `DoughnutSlice.label = "Activas"` (hardcoded español en service). **`docs/views-and-jsp.md`** §"i18n — `<spring:message>`" — *"NO dejar textos hardcodeados en controllers ni services."*

- **S8** [`webapp/.../config/WebAuthConfig.java:156-162`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebAuthConfig.java) — `sanitizeInternalUrl` no rechaza `javascript:`/`data:`/control chars. Frágil. **`docs/security.md`** §"Anti-patterns".

---

### Hallazgos BAJOS (resumen)

- **B5** PATRÓN: 5 DAOs JDBC zombis con 100-540 líneas comentadas (`ProductJdbcDao`, `PriceJdbcDao`, `RentJdbcDao`, `ReviewJdbcDao`, `FavoriteJdbcDao`). **`docs/anti-patterns.md`** §"Severidad: error grave".
- **C1** [`LandingController.java:13-14`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/LandingController.java) — código de debug commented in. **`docs/guidelines.md`** §"Repository hygiene".
- **C3** `@PathVariable` sin nombre explícito en varios controllers. **`docs/guidelines.md`** §"`@PathVariable` — name your parameters".
- **C4** `LOGGER.debug` para state transitions importantes (registro, verify, reset) en controllers de auth. Deberían ser INFO. **`docs/logging.md`** §"Log levels".
- **C6** Magic strings duplicados (`'unverified'` en `login.jsp:57` y `WebAuthConfig:160`; slugs de Location). **`docs/guidelines.md`** §"Magic Strings".
- **C7** [`components.css`](../../../../webapp/src/main/webapp/css/components.css) — 7336 líneas con cientos de bloques comentados; `styles.css` huérfano. **`docs/guidelines.md`** §"Repository hygiene".
- **C8** Tokens `--btn-cyan-*` duplicados entre `colors.css` y `buttons.css`. **`docs/design-system.md`**.
- **C9** [`webapp/.../validation/DateRange.java`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/validation/DateRange.java) — en root level. **`docs/forms-and-validation.md`** §"Folder layout".
- **C10** [`models/.../enums/Currency.java`](../../../../models/src/main/java/ar/edu/itba/paw/models/enums/Currency.java) — `displayName` contiene `$` redundante con `symbol`.
- **V1** [`verify-email-sent.jsp:44`](../../../../webapp/src/main/webapp/WEB-INF/views/auth/verify-email-sent.jsp) — dead code `${_csrf.parameterName}` con CSRF off (síntoma de S1 inconcluso).
- **V8** [`landing.jsp:9-12,34-37`](../../../../webapp/src/main/webapp/WEB-INF/views/landing/landing.jsp) — slugs de locations hardcoded. **`docs/guidelines.md`** §"Magic Strings".
- **V11** `<%-- ... --%>` zombis con texto en español en `landing.jsp:78` y `location-card.tag:32-46`. **`docs/guidelines.md`** §"Repository hygiene".

---

## Apéndice A — Hallazgos descartados durante la validación

| ID propuesto | Severidad inicial | Razón del descarte |
|---|---|---|
| SHARED-C1 | CRÍTICA (shared-infra agent) | Hallazgo originalmente referido al manejo de `application.properties`. **Excluido por skill rule §5**: el archivo está fuera de scope de la auditoría. |
| SHARED-C2 (parte hardcoded creds) | CRÍTICA (shared-infra agent) | El agente afirmó "credenciales hardcoded en `WebConfig`". **PARCIALMENTE FALSO**: validé con `grep -n "jdbc:postgresql\|password" WebConfig.java`. `db.username`, `db.password`, `mail.username`, `mail.password` están externalizados con `@Value("${...}")` (líneas 63-67, usadas en 125-127 y 144-145). La única parte CRÍTICA real es `hibernate.show_sql=true` (líneas 196-197) que se mantiene como **B3 CRÍTICA**. |
| B4 (original) | BAJA | Proponía crear `application.example.properties`. **Excluido por skill rule §5**: `webapp/src/main/resources/application.properties` está fuera de scope de la auditoría — el equipo gestiona ese archivo aparte. Removido del DICTAMEN. |

## Apéndice B — Verificación de build

Pendiente: correr `mvn clean compile` y `mvn test`. Los hallazgos B1 y B2 anticipan que `mvn jetty:run` contra una BD postgres limpia **fallará** con Flyway hasta resolver V24/V25.

```text
mvn clean compile → PENDIENTE
mvn test          → PENDIENTE
```

## Apéndice C — Glosario de referencias

- **`CLAUDE.md`** — `paw-2026a-10/CLAUDE.md` (entry point del repo, `@`-importa `docs/*.md`)
- **`docs/setup.md`** — Maven, dependencias, scopes, banned spring-boot · citado en B1
- **`docs/architecture.md`** — Spring config, transaction management, async, ControllerAdvice · citado en A2, A6, A8, A9, C2
- **`docs/testing.md`** — JUnit 5, Mockito, AAA, populator, schema parity · citado en B2, T1, T2, T3, T4
- **`docs/domain-and-layering.md`** — controllers/services/views/DTOs, business logic location · citado en L2, L4, L7, L8, M1, V7
- **`docs/forms-and-validation.md`** — JSR-303, validators, custom validators, validation groups · citado en L2, L6, S7, V3
- **`docs/guidelines.md`** — Data Access, error handling, CSS, code style, layer boundaries, optional rules, naming · citado en C1, C3, C5, C6, C7, C8, C9, C10, V2
- **`docs/logging.md`** — SLF4J, Logback dev/prod, PII, async logging · citado en B3, A3, C4, S5
- **`docs/views-and-jsp.md`** — JSP, JSTL, XSS, c:out, c:url, spring:message, sec:authorize · citado en I1, V3, V5, V6, V8, V10
- **`docs/security.md`** — Spring Security, ownership, SecurityContextHolder placement, exception convention · citado en L1, L3, L4, L5, L6, S3, S4, S6, S8
- **`docs/pagination-and-search.md`** — paginación + filtros + búsqueda · citado en V4, V9
- **`docs/anti-patterns.md`** — errores recurrentes castigados por el corrector · citado en B1, B3, B5, A1, A6, T1, V2, V7
- **`docs/design-system.md`** — variables CSS, dark mode · citado en C8
- **`PAW_Directives.md`** — reglas vigentes de la cátedra · citado en B1, B3, S1
- **Wiki:** `~/Desktop/ITBA/26-1C/PAW/PAW_Obsidian/wiki/` — `concepts/spring-security.md` (S3, L1), `concepts/hibernate-jpa.md` (V2, M2), `concepts/testing-practices.md` (T1-T5), `analyses/errores-comunes-tp1.md` (S1, B3, T2)
- **Raw outputs de agentes:** `0_Plans/audits/2daEntrega/V1/meta/raw-agent-outputs/vertical-*.md` (9 archivos, 351 KB)

---

*Última actualización: 2026-05-20*
