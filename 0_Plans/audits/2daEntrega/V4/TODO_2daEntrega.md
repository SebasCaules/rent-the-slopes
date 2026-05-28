# DICTAMEN FORENSE — AUDITORÍA GENERAL PAW Rent The Slopes (2daEntrega V4)

> **Auditor:** General Audit (doble pasada: vertical + horizontal, en paralelo)
> **Caso:** `paw-2026a-10` · branch `main` · commit `0eb88155`
> **Fecha:** 2026-05-28
> **Metodología:** doble pasada paralela — 8 agentes verticales por feature (AUTH, CATALOG, PRODUCT MGMT, RENTS, REVIEWS, MODERATION/ADMIN, PROFILE & FAVORITES, STATISTICS) + 8 agentes horizontales por capa (MODELS, PERSISTENCE, SERVICES, CONTROLLERS, VIEWS, INFRA, TESTING, I18N), + 1 agente de re-verificación del dictamen V2 contra el código actual. Deduplicación cruzada, validación anti-alucinación re-leyendo cada cita CRÍTICO/ALTO antes de incluirla.
> **Veredicto:** **SISTEMA SÓLIDO CON 1 CRÍTICO Y DEUDA TRANSVERSAL ACOTADA.** El código mejoró de forma medible desde V2 (commit `38f6d5f`): se cerró la **escalación de privilegios admin** (token de un solo uso), la tabla `reports` duplicada en el schema de test, el N+1 del dashboard de rents (JOIN FETCH), la migración de `@AuthenticationPrincipal` a `@ModelAttribute("loggedUser")`, y `computeReviewableRentIds` movido al service. La capa **persistencia es ejemplar** (paginación 1+1, LIKE escapado, todo LAZY, FKs como entidad, cero `@Transactional` en DAOs) y la **i18n está perfectamente sincronizada** (1524 claves × 3 bundles, cero desync). El **único CRÍTICO** es que el catálogo no filtra por `provider.enabled`, dejando productos de usuarios desactivados por moderación públicamente visibles y reservables. El resto son **ALTOS reincidentes del TP1** (que la cátedra penaliza doble: `ImageController.detectContentType`, `ErrorController` sin `method=`, `aria-label` hardcodeado, `Mockito.verify` encubierto con `AtomicInteger+thenAnswer`) y deuda de configuración (`hibernate.show_sql=true` en prod, `@ResponseStatus` en excepciones de `service-contracts`). **Total: 41 hallazgos consolidados — 1 CRÍTICO · 14 ALTOS · 18 MEDIOS · 8 BAJOS.** Re-verificación V2: de 7 CRÍTICOS, 2 cerrados y 5 persisten; 113 hallazgos de V2 siguen abiertos (ver [`../V2/meta/reverificacion-vs-codigo-actual.md`](../V2/meta/reverificacion-vs-codigo-actual.md)).

---

## CONTEXTO Y METODOLOGÍA

Auditoría **completamente nueva** sobre el branch `main` (commit `0eb88155`). Las auditorías previas (V1/V2/V3 de `2daEntrega/`) se usaron **solo como referencia de formato**; el contenido es 100% re-verificado contra el código actual.

**Pasada vertical (8 agentes):** cada uno cubrió una feature de raíz a punta (model → DAO → service → controller → JSP/tags → forms → validators → tests), con búsquedas dirigidas (grep) + lectura de archivos.

**Pasada horizontal (8 agentes):** cada uno cubrió una capa cross-feature buscando patrones repetidos (≥3 archivos).

**Re-verificación V2 (1 agente):** leyó el dictamen V2 completo (223 hallazgos) y verificó hallazgo por hallazgo contra el commit actual. Resultado: 12 cerrados, 113 persisten, 6 parciales, 2 no-aplicables, 90 desconocidos (inline triviales no re-chequeados).

**Deduplicación:** los hallazgos solapados entre verticales y horizontales se consolidaron en una entrada única. Ejemplo: `show_sql=true` lo reportaron AUTH, H4 y H6 → un solo hallazgo. Los patrones cross-feature (5 DAOs zombi, SecurityContextHolder en validators) se mergearon con tabla de instancias.

**Validación anti-alucinación:** todo CRÍTICO/ALTO se re-leyó con `Read` antes de incluirse. Confirmé: `WebConfig.java:196` (show_sql), `ResourceNotFoundException.java:6`/`ForbiddenException.java:6` (@ResponseStatus), `services/pom.xml:45-48`, `ProductJpaDao.java:346-385` (sin filtro enabled), `ReviewServiceImpl.java:97-103` (catch DuplicateKeyException), `ImageController.java:55-82` (detectContentType), `LoginControllerAdvice.java:23-24` (PII), `ProductStatisticsServiceImpl.java:167-170` (strings UI), y verifiqué con grep que `services` solo importa interfaces y que `service-contracts` usa spring-web solo para `@ResponseStatus`.

**Recalibración de severidad respecto a V2:** V2 marcó 7 CRÍTICOS. Aplicando estrictamente `AUDIT_GUIDE §7` (CRÍTICA = vulnerabilidad explotable / pérdida de datos / crash en flujo principal), la mayoría son "error conceptual grave" que el corrector descuenta pero no vulnerabilidades → recalibrados a ALTO. Solo el catálogo sin filtro `provider.enabled` se mantiene CRÍTICO.

**Inventario revisado:** 298 `.java`, 88 `.jsp`/`.tag`, 27 `.css`, 6 `.js`, 35 migraciones Flyway (V1–V35), 4 bundles i18n, `logback.xml` + 3× `logback-test.xml`, `web.xml`, `pom.xml` raíz + 6 hijos.

**Reglas de exclusión aplicadas:** CSRF disabled (`WebAuthConfig`) y `application.properties` quedaron fuera de scope por decisión del equipo / contenido sensible.

---

## TREE DEL PROYECTO

Leyenda: ✅ verificado sin issues (o solo cosméticos) · ❌ requiere cambios (referencia hallazgo) · ⚠️ observación menor

<pre>
paw-2026a-10/
├── <a href="../../../../pom.xml">pom.xml</a>                                          ✅ versiones centralizadas, fileupload/servlet-api fix TP1 OK
├── <a href="../../../../.gitignore">.gitignore</a>                                       ❌ <a href="#B3">B3</a> (no cubre *.iml, .vscode/, bin/, out/)
│
├── models/
│   └── src/main/java/.../models/
│       ├── <a href="../../../../models/src/main/java/ar/edu/itba/paw/models/User.java">User.java</a>                                ❌ <a href="#M1">M1</a> (deactivatedByUserId Long pelado), <a href="#M3">M3</a> (20+ setters)
│       ├── <a href="../../../../models/src/main/java/ar/edu/itba/paw/models/Report.java">Report.java</a>                              ❌ <a href="#M2">M2</a> (9 setters cadena de transición), <a href="#M4">M4</a> (now() en ctor)
│       ├── <a href="../../../../models/src/main/java/ar/edu/itba/paw/models/AdminAction.java">AdminAction.java</a>                         ⚠️ <a href="#M4">M4</a> (now() en ctor), targetId Long polimórfico (legítimo)
│       ├── <a href="../../../../models/src/main/java/ar/edu/itba/paw/models/Location.java">Location.java</a>                            ⚠️ <a href="#M4">M4</a> (now() en ctor)
│       ├── <a href="../../../../models/src/main/java/ar/edu/itba/paw/models/Product.java">Product.java</a>                             ⚠️ <a href="#A3">A3</a> (@ManyToMany product_images vs JDBC), @Transient hidratado (bendecido)
│       ├── <a href="../../../../models/src/main/java/ar/edu/itba/paw/models/Image.java">Image.java</a>                               ⚠️ getBytes() expone array sin clone (blobs grandes)
│       ├── <a href="../../../../models/src/main/java/ar/edu/itba/paw/models/Block.java">Block.java</a>                               ⚠️ ctor sin final, toString sin null-check (BAJO)
│       └── exception/ (4 archivos)                       ❌ <a href="#L5">L5</a> (deberían estar en service-contracts/exceptions)
│
├── persistence-contracts/  ✅ (13 interfaces) · ⚠️ <a href="#C9b">C9b</a> dto/TotalPriceSummary dead code, final inconsistente
│
├── persistence/
│   ├── src/main/java/.../
│   │   ├── <a href="../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/ProductJpaDao.java">ProductJpaDao.java</a>                      ❌ <a href="#S1">S1</a> (catálogo no filtra provider.enabled)
│   │   ├── <a href="../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/ProductJdbcDao.java">ProductJdbcDao.java</a>                     ❌ <a href="#C1">C1</a> (350 líneas comentadas — zombi)
│   │   ├── <a href="../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/RentJdbcDao.java">RentJdbcDao.java</a>                        ❌ <a href="#C1">C1</a> (zombi)
│   │   ├── <a href="../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/ReviewJdbcDao.java">ReviewJdbcDao.java</a>                      ❌ <a href="#C1">C1</a> (166 líneas comentadas)
│   │   ├── <a href="../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/PriceJdbcDao.java">PriceJdbcDao.java</a>                       ❌ <a href="#C1">C1</a> (zombi)
│   │   ├── <a href="../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/FavoriteJdbcDao.java">FavoriteJdbcDao.java</a>                    ❌ <a href="#C1">C1</a> (zombi)
│   │   ├── <a href="../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/ImageJdbcDao.java">ImageJdbcDao.java</a>                       ❌ <a href="#C2">C2</a> (bean @Repository muerto paralelo a ImageJpaDao @Primary)
│   │   ├── <a href="../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/ProductImagesJdbcDao.java">ProductImagesJdbcDao.java</a>               ❌ <a href="#A3">A3</a> (doble propietario de product_images)
│   │   └── <a href="../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/RentJpaDao.java">RentJpaDao.java</a>                         ⚠️ <a href="#A12">A12</a> (fetchByIds sin JOIN FETCH p.images — N+1 latente)
│   └── src/main/resources/db/migration/
│       ├── <a href="../../../../persistence/src/main/resources/db/migration/V26__create_reports_table.sql">V26__create_reports_table.sql</a>           ❌ <a href="#A5">A5</a> (sin UNIQUE product_id+reporter_user_id)
│       └── <a href="../../../../persistence/src/main/resources/db/migration/V27__add_product_views.sql">V27__add_product_views.sql</a>              ❌ <a href="#A4">A4</a> (sin UNIQUE user_id+product_id), <a href="#B6">B6</a> (sintaxis IDENTITY HSQLDB)
│
├── service-contracts/
│   ├── <a href="../../../../service-contracts/pom.xml">pom.xml</a>                                     ❌ <a href="#L1">L1</a> (declara spring-web)
│   └── src/main/java/.../
│       ├── exceptions/<a href="../../../../service-contracts/src/main/java/ar/edu/itba/paw/services/exceptions/ResourceNotFoundException.java">ResourceNotFoundException.java</a>   ❌ <a href="#L1">L1</a> (@ResponseStatus)
│       ├── exceptions/<a href="../../../../service-contracts/src/main/java/ar/edu/itba/paw/services/exceptions/ForbiddenException.java">ForbiddenException.java</a>          ❌ <a href="#L1">L1</a> (@ResponseStatus)
│       └── <a href="../../../../service-contracts/src/main/java/ar/edu/itba/paw/services/LocationService.java">LocationService.java</a>                     ❌ <a href="#C4">C4</a> (javadoc promete @PreAuthorize inexistente)
│
├── services/
│   ├── <a href="../../../../services/pom.xml">pom.xml</a>                                     ❌ <a href="#L2">L2</a> (depende de persistence en compile)
│   └── src/main/java/.../
│       ├── <a href="../../../../services/src/main/java/ar/edu/itba/paw/services/EmailServiceImpl.java">EmailServiceImpl.java</a>                    ❌ <a href="#A1">A1</a> (16/30 @Async sin try/catch cuerpo completo), <a href="#C6">C6</a> (parseLocale dup)
│       ├── <a href="../../../../services/src/main/java/ar/edu/itba/paw/services/ReviewServiceImpl.java">ReviewServiceImpl.java</a>                   ❌ <a href="#A2">A2</a> (catch DuplicateKeyException nunca lanzada por JPA)
│       ├── <a href="../../../../services/src/main/java/ar/edu/itba/paw/services/ProductStatisticsServiceImpl.java">ProductStatisticsServiceImpl.java</a>        ❌ <a href="#C3">C3</a> (strings UI español en DoughnutSlice.label dead)
│       ├── <a href="../../../../services/src/main/java/ar/edu/itba/paw/services/LocationServiceImpl.java">LocationServiceImpl.java</a>                 ❌ <a href="#C5">C5</a> (FEATURED_IDS {1L..4L} + filtrado memoria)
│       ├── <a href="../../../../services/src/main/java/ar/edu/itba/paw/services/AdminBootstrap.java">AdminBootstrap.java</a>                      ⚠️ sentinel 0L actor sistema (BAJO)
│       └── <a href="../../../../services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java">RentServiceImpl.java</a>                     ❌ <a href="#A9">A9</a> (TOCTOU createRent), <a href="#A10">A10</a> (reminder flag pre-send), <a href="#A11">A11</a> (totalDays inconsistente)
│
├── webapp/
│   ├── src/main/java/.../config/<a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java">WebConfig.java</a>     ❌ <a href="#S5">S5</a> (hibernate.show_sql=true en prod)
│   ├── src/main/java/.../interceptor/<a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/interceptor/PersistingLocaleChangeInterceptor.java">PersistingLocaleChangeInterceptor.java</a>  ❌ <a href="#S2">S2</a> (SecurityContextHolder)
│   ├── src/main/java/.../controller/
│   │   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ImageController.java">ImageController.java</a>                     ❌ <a href="#L3">L3</a> (detectContentType magic bytes — TP1), <a href="#S4">S4</a> (@PreAuthorize mezclado)
│   │   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ErrorController.java">ErrorController.java</a>                     ❌ <a href="#C7">C7</a> (@RequestMapping sin method= — TP1)
│   │   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/LoginControllerAdvice.java">LoginControllerAdvice.java</a>               ❌ <a href="#S3">S3</a> (PII nombre+apellido en log)
│   │   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/HistoryController.java">HistoryController.java</a>                   ❌ <a href="#L4">L4</a> (decide precio vigente con now()), <a href="#A8">A8</a> (no clampea page)
│   │   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/CatalogController.java">CatalogController.java</a>                   ❌ <a href="#A8">A8</a> (no clampea page)
│   │   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/MyListingsProductReportsController.java">MyListingsProductReportsController.java</a>  ❌ <a href="#A6">A6</a> (N+1 findByTarget en loop)
│   │   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/GlobalExceptionHandler.java">GlobalExceptionHandler.java</a>              ❌ <a href="#A2">A2</a> (AlreadyReviewedException sin handler), <a href="#A7">A7</a> (NoPriceForRentRange→500)
│   │   └── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/FavoritesController.java">FavoritesController.java</a>                 ❌ <a href="#C9">C9</a> (@PathVariable sin nombre)
│   ├── src/main/java/.../binding/<a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/binding/CommaDecimalEditor.java">CommaDecimalEditor.java</a>  ❌ <a href="#C8">C8</a> (dead code — nunca registrado)
│   ├── src/main/java/.../validation/validators/             ❌ <a href="#S2">S2</a> (NotSelfProviderValidator, CurrentPasswordMatchesValidator usan SecurityContextHolder)
│   ├── src/main/java/.../form/                              ❌ <a href="#V3">V3</a> (Report/Resolve/Deactivate/Bulk reason sin @NotBlank/@Pattern)
│   └── src/main/webapp/WEB-INF/
│       ├── views/ (38/40 con &lt;html&gt; pelado)                  ❌ <a href="#V1">V1</a> (sin lang dinámico)
│       ├── views/admin/, tags/                              ❌ <a href="#I1">I1</a> (aria-label/alt hardcodeado — TP1)
│       └── views/catalog/catalog.jsp                        ❌ <a href="#V2">V2</a> (search form no preserva sort/fecha), <a href="#I3">I3</a> (pluralización manual)
│
└── src/test/ (persistence + services)
    ├── <a href="../../../../services/src/test/java/ar/edu/itba/paw/services/ReportServiceImplTest.java">ReportServiceImplTest.java</a>                  ❌ <a href="#T1">T1</a> (AtomicInteger+thenAnswer = verify encubierto — TP1)
    ├── <a href="../../../../services/src/test/java/ar/edu/itba/paw/services/ImageServiceImplTest.java">ImageServiceImplTest.java</a>                   ❌ <a href="#T2">T2</a> (lenient+doThrow), <a href="#T3">T3</a> (assertDoesNotThrow passthrough — TP1)
    ├── <a href="../../../../persistence/src/test/java/ar/edu/itba/paw/persistence/ImageJpaDaoTest.java">ImageJpaDaoTest.java</a>                        ❌ <a href="#T5">T5</a> (read test muta tabla en Arrange)
    ├── <a href="../../../../persistence/src/test/java/ar/edu/itba/paw/persistence/UserJpaDaoTest.java">UserJpaDaoTest.java</a>                         ❌ <a href="#T5">T5</a> (read tests insertan admin-invite-token)
    ├── <a href="../../../../services/src/test/java/ar/edu/itba/paw/services/ProductStatisticsServiceImplTest.java">ProductStatisticsServiceImplTest.java</a>       ❌ <a href="#T6">T6</a> (test ownership comentado)
    └── (faltan) ReportJpaDaoTest, AdminActionJpaDaoTest, LocationJpaDaoTest  ❌ <a href="#T4">T4</a>
</pre>

---

## TABLA DE HALLAZGOS

| ID | Severidad | Área | Descripción corta | Archivo:línea |
|----|-----------|------|-------------------|---------------|
| [S1](#S1) | **CRÍTICA** | Seguridad | Catálogo no filtra `provider.enabled` → productos de usuarios desactivados visibles y reservables | `ProductJpaDao.java:346-385` |
| [S2](#S2) | ALTA | Seguridad | `SecurityContextHolder` fuera de `webapp.auth` (interceptor + 2 validators) | `PersistingLocaleChangeInterceptor.java:60` +2 |
| [S3](#S3) | ALTA | Seguridad | PII (nombre+apellido) logueada en `LoginControllerAdvice` | `LoginControllerAdvice.java:23-24` |
| [S4](#S4) | ALTA | Seguridad | `@PreAuthorize` mezclado con matchers de `WebAuthConfig` (ACL no single-source) | `ImageController.java:27` |
| [S5](#S5) | ALTA | Build/Log | `hibernate.show_sql=true` en config de producción → SQL a stdout/catalina.out | `WebConfig.java:196-197` |
| [L1](#L1) | ALTA | Layering | `@ResponseStatus` en excepciones de `service-contracts` + dep `spring-web` | `ResourceNotFoundException.java:6` +2 |
| [L2](#L2) | ALTA | Layering | `services` depende de `persistence` (impl) en scope `compile` | `services/pom.xml:45-48` |
| [L3](#L3) | ALTA | Layering | `detectContentType` (magic bytes) en controller — reincidente nominal TP1 | `ImageController.java:55-82` |
| [A1](#A1) | ALTA | Atomicidad | 16/30 métodos `@Async` de email sin try/catch de cuerpo completo | `EmailServiceImpl.java` |
| [A2](#A2) | ALTA | Atomicidad | `catch (DuplicateKeyException)` nunca se dispara con JPA + `AlreadyReviewedException` sin handler → 500 | `ReviewServiceImpl.java:97-103` |
| [A3](#A3) | ALTA | Atomicidad | `product_images` con doble propietario: `@ManyToMany @OrderColumn` + writes raw-JDBC | `Product.java:79-86` |
| [C1](#C1) | ALTA | Calidad | 5 `*JdbcDao` zombi (archivos enteros comentados) | `ProductJdbcDao.java` +4 |
| [T1](#T1) | ALTA | Testing | `AtomicInteger+thenAnswer` = `Mockito.verify` encubierto — reincidente nominal TP1 | `ReportServiceImplTest.java:188-533` |
| [T4](#T4) | ALTA | Testing | Faltan tests: `ReportJpaDao`, `AdminActionJpaDao`, `LocationJpaDao`, paths de service | (varios) |
| [A4](#A4) | MEDIA | Atomicidad | `product_views` sin UNIQUE `(user_id,product_id)` → upsert racy | `V27__add_product_views.sql` |
| [A5](#A5) | MEDIA | Atomicidad | `reports` sin UNIQUE `(product_id,reporter_user_id)` → reports duplicados | `V26__create_reports_table.sql` |
| [A6](#A6) | MEDIA | Performance | N+1: `adminActionService.findByTarget` en loop por report | `MyListingsProductReportsController.java:62-66` |
| [A7](#A7) | MEDIA | Errores | `NoPriceForRentRangeException` → HTTP 500 disfraza estado de negocio | `GlobalExceptionHandler.java:75-80` |
| [A8](#A8) | MEDIA | Paginación | `CatalogController`/`HistoryController` no clampean `page > totalPages` | `ProductServiceImpl.java:681` +2 |
| [A9](#A9) | MEDIA | Atomicidad | TOCTOU race en `createRent` (overlap solo en validator fuera de tx) | `RentServiceImpl.java:90-101` |
| [A10](#A10) | MEDIA | Atomicidad | Cron reminder: `markReminderSent` antes de que el mail `@Async` salga | `RentServiceImpl.java:340-352` |
| [A11](#A11) | MEDIA | Calidad | `totalDays` calculado distinto en manage view vs email payload | `RentServiceImpl.java` |
| [L4](#L4) | MEDIA | Layering | `HistoryController` decide "precio vigente" con `LocalDate.now()` | `HistoryController.java:38-45` |
| [L5](#L5) | MEDIA | Layering | 4 excepciones de dominio en `models/exception` (deberían ir en `service-contracts`) | `models/exception/*.java` |
| [M1](#M1) | MEDIA | Modelo | `User.deactivatedByUserId` como `Long` pelado, no `@ManyToOne` — trampa TP2 | `User.java:96-97` |
| [M2](#M2) | MEDIA | Modelo | `Report` con 9 setters formando cadena de transición de estado | `Report.java:105-120` |
| [M3](#M3) | MEDIA | Modelo | `User` con 20+ setters públicos sobre datos sensibles | `User.java:200-222` |
| [M4](#M4) | MEDIA | Modelo | `LocalDateTime.now()` en constructores (Report/AdminAction/Location) → testabilidad | `Report.java:91` +2 |
| [C2](#C2) | MEDIA | Calidad | `ImageJdbcDao` bean `@Repository` muerto (duplica `ImageDao`) | `ImageJdbcDao.java:23` |
| [C3](#C3) | MEDIA | Calidad | Strings UI español en `DoughnutSlice.label` (dead code — la vista no lo lee) | `ProductStatisticsServiceImpl.java:167-170` |
| [C4](#C4) | MEDIA | Calidad | Javadoc de `LocationService` promete `@PreAuthorize` inexistente | `LocationService.java:15-22` |
| [C5](#C5) | MEDIA | Calidad | `FEATURED_IDS={1L,2L,3L,4L}` magic + filtrado en memoria | `LocationServiceImpl.java:107-122` |
| [C6](#C6) | MEDIA | Calidad | `parseLocale` con fallback `"es"` duplicado en 7 servicios | (7 archivos) |
| [C7](#C7) | MEDIA | Calidad | `ErrorController` con `@RequestMapping` sin `method=` — reincidente nominal TP1 | `ErrorController.java:12,18,24` |
| [C8](#C8) | MEDIA | Calidad | `CommaDecimalEditor` dead code (nunca registrado vía `@InitBinder`) | `CommaDecimalEditor.java` |
| [V1](#V1) | MEDIA | Vista | `<html>` sin `lang` dinámico en 38/40 vistas | (38 JSPs) |
| [V2](#V2) | MEDIA | Vista | Search form no preserva `orderBy`/`direction`/`dateFrom`/`dateTo` | `catalog.jsp:161-182` |
| [V3](#V3) | MEDIA | Vista | Forms de moderación sin `@NotBlank`/`@Pattern` en `reason`/`comments` | `ResolveReportForm.java` +3 |
| [I1](#I1) | MEDIA | i18n | `aria-label`/`alt` hardcodeados — reincidente nominal TP1 | `product-card.tag:77` +4 |
| [I2](#I2) | MEDIA | i18n | Textos visibles + `aria-label` hardcodeados en español dentro de JS | `publish-form.js`, `edit-images.js` |
| [I3](#I3) | MEDIA | i18n | Pluralización manual singular/plural en lugar de ICU | `messages.properties:144-145` +6 |
| [I4](#I4) | MEDIA | i18n | Chip filtro admin renderiza `report.status.${param}` sin validar → `???key???` | `AdminController.java:245-246` |
| [T2](#T2) | MEDIA | Testing | `lenient().doThrow("should not be used")` = verify encubierto | `ImageServiceImplTest.java:51` +5 |
| [T3](#T3) | MEDIA | Testing | Tests passthrough con solo `assertDoesNotThrow` — reincidente nominal TP1 | `ImageServiceImplTest.java:174` +2 |
| [T5](#T5) | MEDIA | Testing | Read tests mutan tabla en Arrange (insert + queryForObject) | `ImageJpaDaoTest.java:60`, `UserJpaDaoTest.java:773` |
| [T6](#T6) | MEDIA | Testing | Test de ownership comentado con `//TENGO QE PREGUNTAR` | `ProductStatisticsServiceImplTest.java:126-136` |
| [A12](#A12) | BAJA | Performance | `RentJpaDao.fetchByIds` sin JOIN FETCH `p.images` (N+1 latente, hoy no se renderiza) | `RentJpaDao.java:441-454` |
| [B3](#B3) | BAJA | Build | `.gitignore` no cubre `*.iml`, `.vscode/`, `bin/`, `out/` | `.gitignore` |
| [B6](#B6) | BAJA | Build | V27 usa sintaxis HSQLDB (`GENERATED BY DEFAULT AS IDENTITY`) en migración Flyway | `V27:2` |
| [B7](#B7) | BAJA | Build | Jackson usado en `WebConfig` pero no declarado en ningún pom | `WebConfig.java:161-163` |
| [C9](#C9) | BAJA | Calidad | `@PathVariable` sin nombre en `FavoritesController` (únicos del proyecto) | `FavoritesController.java:45,56` |
| [C9b](#C9b) | BAJA | Calidad | `dto/TotalPriceSummary` dead code + `final` inconsistente en interfaces DAO | `persistence-contracts/` |
| [V4](#V4) | BAJA | Vista | Color hex `#ffffff` en atributo de tag → clase CSS muerta `text-color-#ffffff` | `landing.jsp:32` |
| [I5](#I5) | BAJA | i18n | Claves duplicadas en `messages_fr.properties` (currency + manage.confirm.reset) | `messages_fr.properties:982-984` |
| [T7](#T7) | BAJA | Testing | Creates JPA sin `em.flush()` explícito (mitigado por IDENTITY) | `RentJpaDaoTest.java:108` +3 |

---

## CERRADO DESDE V2 (progreso verificado)

| ID V2 | Hallazgo | Evidencia de cierre |
|---|---|---|
| S1 (CRÍTICO) | Escalación a `ROLE_ADMIN` vía `/register` | `acceptAdminInvite` valida token de un solo uso con TTL; stub se persiste con `role=USER` |
| B3 (CRÍTICO) | Tabla `reports` duplicada en `test/schema.sql` | Una sola `CREATE TABLE reports` |
| B1 | `chk_product_status` sin `PENDING_LOCATION` | Incluye `PENDING_LOCATION`/`UNDER_REVIEW` |
| A1 | N+1 en dashboard de rents | `RentJpaDao.fetchByIds` con `JOIN FETCH` product/block/renter/provider |
| A6 | 10 handlers con `@AuthenticationPrincipal AuthUser` | Migrados a `@ModelAttribute("loggedUser")` |
| A13 | `computeReviewableRentIds` business logic en controller | Movido a `ReviewService.findReviewableRentIds` |

Findings nominales TP1 (G10) también corregidos: `buildFilterQueryString` → `<c:url>/<c:param>`; `parseCategoryFilters` → `productService.buildCategorySizeFilters`; `commons-fileupload`/`javax.servlet-api` en pom padre; WF3 product detail → data-attributes.

---

## SECCIONES DETALLADAS

<a id="S1"></a>
## S1 — Catálogo no filtra por `provider.enabled` → productos de usuarios desactivados públicamente visibles y reservables

**Severidad:** CRÍTICA · **Estado:** ⬜ pendiente

**Localización:** [`ProductJpaDao.java:346-385`](../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/ProductJpaDao.java)

**Problema:** El proyecto tiene un flujo de **desactivación de usuarios por moderación** (`UserServiceImpl.deactivateUser`, invocado desde `ReportServiceImpl:260,:554` cuando un admin resuelve un reporte). `deactivateUser` pone `User.enabled = false`. Pero el catálogo público (`buildWhereClause`) solo filtra `WHERE p.status = 'ACTIVE'` — **no hay JOIN ni filtro a `users.enabled`**. Tampoco la vista de detalle ni `createRent` chequean `provider.enabled`. Consecuencia: cuando un admin desactiva a un usuario (p. ej. un estafador reportado), **sus productos siguen apareciendo en el catálogo y pueden seguir siendo reservados**. La desactivación por moderación queda funcionalmente evadida — un agujero de seguridad/abuse.

**Código actual:**
```java
// ProductJpaDao.java:346-348
private static String buildWhereClause(final CatalogCriteria criteria, final List<Object> params) {
    final StringBuilder where = new StringBuilder(" WHERE p.status = ?");
    params.add(ProductStatus.ACTIVE.name());
    // ... resto de filtros: location, category, gender, condition, currency, query, fechas
    // NUNCA filtra por el estado enabled del provider
```

**Fix propuesto (opción A — filtro en query):**
```java
final StringBuilder where = new StringBuilder(
      " WHERE p.status = ?"
    + " AND EXISTS (SELECT 1 FROM users u WHERE u.id = p.provider_id AND u.enabled = TRUE)");
params.add(ProductStatus.ACTIVE.name());
```
**Opción B (más robusta — cascada en moderación):** que `deactivateUser` cascadee los productos del usuario a `PAUSED` (con snapshot del status previo, como ya hace `UNDER_REVIEW`), y los reactive en `reactivateUser`. Esto cubre además detalle directo y `createRent`. Recomendada porque cierra el agujero en todos los flujos, no solo el catálogo.

**Archivos a modificar:**
- [`ProductJpaDao.java`](../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/ProductJpaDao.java) — agregar filtro `users.enabled` al `buildWhereClause` (y al count query — ver consistencia con `idsQuery`).
- [`UserServiceImpl.java`](../../../../services/src/main/java/ar/edu/itba/paw/services/UserServiceImpl.java) — (opción B) cascadear productos en `deactivateUser`/`reactivateUser`.

**Justificación:**
- **docs/security.md §Ownership** — un recurso cuyo dueño fue moderado/deshabilitado no debe seguir operable; la visibilidad debe ser consistente con el estado de la cuenta.
- **docs/pagination-and-search.md §"Catalog visibility — only ACTIVE products"** — el catálogo es la superficie pública; lo no-público (incluido lo de cuentas deshabilitadas) no debe listarse.
- **docs/correcciones-cohorte.md §3.1 (Top 10 #2)** — la validación de ownership/visibilidad es finding recurrente que la cátedra penaliza.

---

<a id="S2"></a>
## S2 — `SecurityContextHolder` fuera de `webapp.auth`/`CurrentUserAdvice` (PATRÓN, 3 archivos)

**Severidad:** ALTA · **Estado:** ⬜ pendiente

**Tipo:** PATRÓN (3 instancias)

**Localización:**
- [`PersistingLocaleChangeInterceptor.java:60`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/interceptor/PersistingLocaleChangeInterceptor.java) — interceptor
- [`NotSelfProviderValidator.java:50-56`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/NotSelfProviderValidator.java) — validator (además referencia `AuthUser` directo)
- [`CurrentPasswordMatchesValidator.java:24-28`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/CurrentPasswordMatchesValidator.java) — validator

**Problema:** `docs/security.md` define una tabla taxativa de dónde se permite `SecurityContextHolder`: solo en el paquete `webapp.auth` y en `CurrentUserAdvice`. Ni los interceptors ni los validators están en esa lista. Los validators deberían operar sobre los campos del form (con el usuario inyectado por el controller vía campo oculto / `@ModelAttribute`), no leer el `ThreadLocal` de seguridad directamente. `NotSelfProviderValidator` agrava al referenciar `AuthUser` (detalle de implementación del paquete `auth`).

**Fix propuesto:** Para los validators, subir a class-level y exponer el `userEmail`/`userId` como campo del form (poblado por el controller desde `@ModelAttribute("loggedUser")`); el validator opera sobre el form. Para el interceptor, mover la resolución a `AuthSupport` (que sí vive en `webapp.auth`).

**Justificación:**
- **docs/security.md §"SecurityContextHolder — strict placement rule"** — tabla: Controllers NO, Services NO, validators/interceptors no listados; solo `webapp.auth` + `CurrentUserAdvice`.
- **docs/forms-and-validation.md §"Validators that need database access"** — los validators inyectan services y operan sobre el form, no sobre el `ThreadLocal`.

---

<a id="S3"></a>
## S3 — PII (nombre + apellido) logueada en `LoginControllerAdvice`

**Severidad:** ALTA · **Estado:** ⬜ pendiente

**Localización:** [`LoginControllerAdvice.java:23-24`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/LoginControllerAdvice.java)

**Problema:** El handler loguea nombre y apellido del usuario existente y del nuevo — exactamente los campos que `docs/logging.md §"What NEVER to log (PII)"` prohíbe *even partially*. El nivel `DEBUG` lo mitiga en prod (root `WARN`), pero la regla es absoluta: el mensaje no debe contener nombre/apellido en ningún nivel.

**Código actual:**
```java
// LoginControllerAdvice.java:23-24
LOGGER.debug("Registration identity conflict: existing names=[{} {}] new names=[{} {}]",
        ex.getExistingName(), ex.getExistingSurname(), ex.getNewName(), ex.getNewSurname());
```

**Fix propuesto:**
```java
LOGGER.warn("Registration identity conflict for email={}", ex.getEmail());
```
(loguear solo identificadores/email, nunca name/surname).

**Justificación:**
- **docs/logging.md §"What NEVER to log (PII)"** — *"User name, surname, address ... must never appear in any log message, even partially."*
- **docs/anti-patterns.md** — "PII en logs (name, surname, address, CBU, tokens, passwords)".

---

<a id="S4"></a>
## S4 — `@PreAuthorize` mezclado con matchers de `WebAuthConfig` (ACL no single-source)

**Severidad:** ALTA · **Estado:** ⬜ pendiente

**Localización:** [`ImageController.java:27`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ImageController.java) + [`WebAuthConfig.java`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebAuthConfig.java)

**Problema:** `WebAuthConfig` resuelve toda la autorización vía `requestMatchers(...).access(...)`, pero `ImageController` usa `@PreAuthorize("@imageAccessHandler.canViewImage(...)")`, lo que obliga a tener `@EnableMethodSecurity` activo solo para sostener este único uso. `docs/security.md §"ACL — single source of truth"` dice textual: *"Do NOT mix requestMatchers in WebAuthConfig with @PreAuthorize annotations. Pick one."* Riesgo concreto: `/images/**` no está protegido en los matchers; la única barrera es el `@PreAuthorize`. Si alguien refactoriza/quita `@EnableMethodSecurity`, las imágenes protegidas quedan expuestas.

**Fix propuesto:** Mover la regla a `WebAuthConfig`:
```java
.requestMatchers(HttpMethod.GET, "/images/{id}")
    .access((auth, ctx) -> new AuthorizationDecision(
        imageAccessHandler.canViewImage(auth.get(), ctx.getVariables().get("id"))))
```
y quitar `@PreAuthorize` + `@EnableMethodSecurity`.

**Justificación:**
- **docs/security.md §"ACL — single source of truth"** + §"Anti-patterns" (Mixed @PreAuthorize + requestMatchers).
- **docs/correcciones-cohorte.md §4.3 (patrón #11)** — `@PreAuthorize` fuera del único lugar de ACL, reincidente TP2.

---

<a id="S5"></a>
## S5 — `hibernate.show_sql=true` en configuración de producción

**Severidad:** ALTA · **Estado:** ⬜ pendiente

**Localización:** [`WebConfig.java:196-197`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java)

**Problema:** `WebConfig` es la configuración única del proyecto (el WAR desplegado usa este mismo bean). `hibernate.show_sql=true` imprime **cada sentencia SQL a `System.out`** — no al `LOGGER`, no al `RollingFileAppender`. En prod (Tomcat) eso cae en `catalina.out`/`localhost.log`, mezclado con todas las apps, que `docs/logging.md` marca como **error conceptual grave**. Equivale a loguear en DEBUG en prod. Nota adicional: la línea 197 `format_sql` está mal escrita (debe ser `hibernate.format_sql`), así que es config muerta.

**Código actual:**
```java
// WebConfig.java:196-197
props.setProperty("hibernate.show_sql", "true");
props.setProperty("format_sql", "true");
```

**Fix propuesto:** Eliminar ambas líneas. Para ver SQL en dev, usar los loggers `org.hibernate.SQL` en `logback-test.xml` (que ya existen y se excluyen del WAR).

**Justificación:**
- **docs/logging.md §"Anti-patterns flagged by the cátedra"** — "Logging at DEBUG/INFO en prod" + "No loguear a archivos genéricos del contenedor (catalina.out)".
- **docs/anti-patterns.md** — "Loguear a nivel DEBUG o INFO en producción → error conceptual grave"; "System.out para loguear".
- (= V2 S2, **persiste**)

---

<a id="L1"></a>
## L1 — `@ResponseStatus` en excepciones de `service-contracts` + dependencia `spring-web`

**Severidad:** ALTA · **Estado:** ⬜ pendiente

**Tipo:** PATRÓN (2 archivos + 1 pom) — misma causa raíz

**Localización:**
- [`ResourceNotFoundException.java:6`](../../../../service-contracts/src/main/java/ar/edu/itba/paw/services/exceptions/ResourceNotFoundException.java) — `@ResponseStatus(HttpStatus.NOT_FOUND)`
- [`ForbiddenException.java:6`](../../../../service-contracts/src/main/java/ar/edu/itba/paw/services/exceptions/ForbiddenException.java) — `@ResponseStatus(HttpStatus.FORBIDDEN)`
- [`service-contracts/pom.xml:24-27`](../../../../service-contracts/pom.xml) — declara `spring-web`

**Problema:** Dos problemas con una sola raíz. (1) **Layer leak:** `service-contracts` debe importar solo `models` + tipos JDK; importar `spring-web` (necesario solo para `@ResponseStatus`) viola la matriz de `docs/guidelines.md §Layer Boundaries`. Verifiqué con grep: el único uso de spring-web en `service-contracts` son estas 2 anotaciones. (2) **Short-circuit del handler:** `docs/architecture.md` y `docs/security.md` dicen literalmente *"no `@ResponseStatus` on the exception class — the mapping lives in `GlobalExceptionHandler`"*. El `GlobalExceptionHandler` ya mapea ambas a `error/404`/`error/403`; con `@ResponseStatus` presente, si la excepción se lanza fuera del flujo del `DispatcherServlet` (filtro de seguridad, `CurrentUserAdvice`), Spring sirve la página de error genérica del contenedor en vez de la vista custom.

**Código actual:**
```java
// ResourceNotFoundException.java:3-7
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.NOT_FOUND)
public class ResourceNotFoundException extends RuntimeException {
```

**Fix propuesto:** Borrar las 2 líneas de import + la anotación `@ResponseStatus` en ambas excepciones. Luego eliminar la dependencia `spring-web` de `service-contracts/pom.xml` (queda sin uso). El mapeo HTTP ya vive en `GlobalExceptionHandler`.

**Justificación:**
- **docs/security.md §"Exception convention"** — *"Both are plain RuntimeExceptions (no @ResponseStatus on the exception class)."*
- **docs/guidelines.md §Layer Boundaries** — `service-contracts` Must NOT import Spring infrastructure.
- **docs/correcciones-cohorte.md §3.2/§4.2** — "spring-web en módulo de interfaces" (reincidente B6 TP2). (= V2 S3 + B4, **persiste**)

---

<a id="L2"></a>
## L2 — `services` depende de `persistence` (impl) en scope `compile`

**Severidad:** ALTA · **Estado:** ⬜ pendiente

**Localización:** [`services/pom.xml:45-48`](../../../../services/pom.xml)

**Problema:** `services` debe compilar contra `persistence-contracts` (interfaces) y solo necesitar la implementación `persistence` en **runtime** (la aporta `webapp`). Acá está en scope `compile` (default). Verifiqué con grep que hoy `services` importa **solo interfaces** (`ProductDao`, `RentDao`, etc., que viven en `persistence-contracts`), así que no hay leak real de clases concretas — pero el scope `compile` lo permitiría y rompe la dirección de dependencias documentada. Es la regla que el corrector revisa en los poms.

**Código actual:**
```xml
<!-- services/pom.xml:45-48 -->
<dependency>
  <groupId>ar.edu.itba.paw</groupId>
  <artifactId>persistence</artifactId>
</dependency>
```

**Fix propuesto:** Eliminar la dependencia `persistence` de `services/pom.xml` (deja solo `persistence-contracts`), o declararla con `<scope>runtime</scope>` en el `<dependencyManagement>` del padre para `services`. El classpath de runtime de `webapp` ya aporta la impl.

**Justificación:**
- **docs/setup.md** — *"The `services` module depends only on persistence interfaces, not on the concrete DAO classes."*
- **docs/guidelines.md §Layer Boundaries** — `services` Must NOT import persistence implementations. (= V2 S4, **persiste**)

---

<a id="L3"></a>
## L3 — `detectContentType` (parseo de magic bytes) en el controller — reincidente nominal TP1

**Severidad:** ALTA · **Estado:** ⬜ pendiente

**Localización:** [`ImageController.java:55-82`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ImageController.java)

**Problema:** `ImageController` inspecciona magic bytes (PNG `89 50 4E 47`, JPEG, GIF, WebP, PDF) para devolver el `MediaType`. Es procesamiento binario / lógica de dominio en el controller, que debe solo orquestar el flujo HTTP. **Es exactamente el finding nominal del Grupo 10 en TP1** (`docs/correcciones-cohorte.md §2.1`, fila `ImageController.detectContentType`, con el checklist §5 pidiendo "movido a ImageService o componente especializado"). Reaparece en TP2 → **penalización doble**. (El comentario en el código justifica el *qué* — el header `nosniff` exige content-type correcto — pero no el *dónde*: debe vivir en el service.)

**Código actual:**
```java
// ImageController.java:55-82
private static MediaType detectContentType(final byte[] bytes) {
    if (bytes == null || bytes.length < 4) { return MediaType.APPLICATION_OCTET_STREAM; }
    if ((bytes[0] & 0xFF) == 0x89 && bytes[1] == 0x50 && bytes[2] == 0x4E && bytes[3] == 0x47) {
        return MediaType.IMAGE_PNG;
    }
    // ... JPEG, GIF, WebP, PDF
}
```

**Fix propuesto:** Mover `detectContentType(byte[])` a `ImageService` (o a un `ImageContentTypeDetector` utilitario no instanciable). El controller queda: `headers.setContentType(imageService.detectContentType(bytes));`. Alternativa más limpia: persistir el content-type en una columna de `images` al subir.

**Justificación:**
- **docs/correcciones-cohorte.md §2.1 + §5** — finding nominal G10 + item literal del checklist de pre-entrega.
- **docs/domain-and-layering.md §Controllers** — *"Controllers must not perform complex data transformations."*

---

<a id="A1"></a>
## A1 — 16/30 métodos `@Async` de `EmailServiceImpl` sin try/catch de cuerpo completo

**Severidad:** ALTA · **Estado:** ⬜ pendiente

**Localización:** [`EmailServiceImpl.java`](../../../../services/src/main/java/ar/edu/itba/paw/services/EmailServiceImpl.java) (≈16 de 30 métodos `@Async`)

**Problema:** Los métodos `@Async` corren en otro thread; las excepciones que lanzan se pierden silenciosamente salvo que el cuerpo completo se envuelva en `try/catch (RuntimeException) { LOGGER.error(...) }`. Solo 14 de 30 lo hacen. El resto (`sendRentRequest:137`, `sendAdminPromoted:756`, `sendProductRemovedByAdmin:802`, etc.) solo protegen el `send()` interno (línea ~1248); el cuerpo previo (`requireText`, `validateDateFormat`, `findUserById` que pega a la BD) corre fuera del try → un `InvalidEmailException` o `ResourceNotFoundException` desaparece sin log. `sendAdminInvite:783-797` lo hace bien (envuelve todo) — la inconsistencia confirma el descuido.

**Fix propuesto:** Uniformar: envolver el cuerpo completo de cada método `@Async` en `try/catch (final RuntimeException e) { LOGGER.error("...", e); }`, como ya hace `sendAdminInvite`.

**Justificación:**
- **docs/logging.md §"Async methods"** + **docs/architecture.md §"@Async and ThreadLocal pitfalls"** — *"Exceptions thrown from @Async methods vanish silently unless you wrap the body in try/catch."*
- (= V2 S7, **persiste**)

---

<a id="A2"></a>
## A2 — `catch (DuplicateKeyException)` nunca se dispara con JPA + `AlreadyReviewedException` sin handler → 500

**Severidad:** ALTA · **Estado:** ⬜ pendiente

**Localización:** [`ReviewServiceImpl.java:97-103`](../../../../services/src/main/java/ar/edu/itba/paw/services/ReviewServiceImpl.java) + [`GlobalExceptionHandler.java`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/GlobalExceptionHandler.java)

**Problema:** Trampa TP2 exacta de migración JDBC→JPA. `ReviewServiceImpl.createReview` atrapa `org.springframework.dao.DuplicateKeyException`, pero `reviewDao.save` usa `em.persist + em.flush` (JPA). Al violar el UNIQUE de `reviews.rent_id`, Hibernate lanza `ConstraintViolationException` que Spring traduce a `DataIntegrityViolationException`, **no** `DuplicateKeyException`. Por lo tanto `AlreadyReviewedException` nunca se lanza en producción y la excepción real se propaga. Combinado: `AlreadyReviewedException` solo está manejada en `ProductControllerAdvice` (scope `ProductController`), pero quien invoca `createReview` es `RentRequestController` → sin handler aplicable → catch-all `RuntimeException` → **HTTP 500**. El test `testCreateReviewWhenAlreadyReviewed` enmascara el bug porque mockea `thenThrow(new DuplicateKeyException(...))` artificialmente.

**Código actual:**
```java
// ReviewServiceImpl.java:97-103
try {
    final Review review = reviewDao.save(rentId, rating, comment);
    return review;
} catch (DuplicateKeyException e) {     // JPA nunca lanza esto
    throw new AlreadyReviewedException();
}
```

**Fix propuesto:**
```java
} catch (DataIntegrityViolationException e) {   // import org.springframework.dao.DataIntegrityViolationException
    throw new AlreadyReviewedException();
}
```
Y agregar `@ExceptionHandler(AlreadyReviewedException.class)` con `@ResponseStatus(HttpStatus.CONFLICT)` en `GlobalExceptionHandler` (no en el advice scoped a `ProductController`).

**Justificación:**
- **docs/architecture.md §Transaction management** — la traducción de excepciones la hace `HibernateJpaDialect`, que produce `DataIntegrityViolationException`.
- **docs/correcciones-cohorte.md §4.1** — DAOs migrados a JPA que conservan catches JDBC obsoletos (trampa TP2). (Ya reportado en V3, sin fix.)

---

<a id="A3"></a>
## A3 — `product_images` con doble propietario: `@ManyToMany @OrderColumn` + writes raw-JDBC

**Severidad:** ALTA · **Estado:** ⬜ pendiente

**Localización:** [`Product.java:79-86`](../../../../models/src/main/java/ar/edu/itba/paw/models/Product.java) + [`ProductImagesJdbcDao.java`](../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/ProductImagesJdbcDao.java)

**Problema:** `Product.images` está mapeado como `@ManyToMany @JoinTable(name="product_images") @OrderColumn(name="position")` (Hibernate gestiona la tabla y la columna `position`), pero **toda** lectura/escritura real de `product_images` pasa por `ProductImagesJdbcDao` (JDBC raw, con su propio contador de `position`). El service rehidrata `images` por una vía paralela (`ProductImagesJdbcDao.findByProductIds` + `rebuild`), nunca vía la colección JPA. Hay dos fuentes de verdad sobre la misma tabla y la misma columna `position`. El `@OrderColumn` con writes externos es frágil: hoy `@ListIndexBase(1)` y el `position` JDBC arrancando en 1 se alinean por casualidad; un remove sin reindexar dejaría huecos que `@OrderColumn` interpretaría como `null`. Viola "cada tabla tiene un único DAO".

**Fix propuesto:** Elegir un dueño. **Opción A** (recomendada, alineada con la migración a Hibernate): eliminar `ProductImagesJdbcDao`, gestionar la colección vía `product.getImages().add/remove/clear` dejando que Hibernate sincronice `position`, cargar con `JOIN FETCH p.images` en patrón 1+1. **Opción B:** quitar el `@ManyToMany` de `Product` y dejar `images` como `@Transient` (siempre hidratado por el JDBC dao), así `product_images` tiene un único escritor.

**Justificación:**
- **docs/guidelines.md** — *"Each table has exactly one DAO."*
- **docs/anti-patterns.md** — "Una tabla modificada por más de un DAO ... viola SRP y causa bugs cuando la lógica de update se duplica."
- **docs/correcciones-cohorte.md §4.1 #6** — consistencia manual entre escritores de una misma tabla. (Nota: `user_favorites` tiene un split similar pero **documentado e intencional** — ese no es hallazgo.)

---

<a id="C1"></a>
## C1 — 5 `*JdbcDao` zombi (archivos enteros comentados) — PATRÓN

**Severidad:** ALTA · **Estado:** ⬜ pendiente

**Tipo:** PATRÓN (5 archivos)

**Localización:**
- [`ProductJdbcDao.java`](../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/ProductJdbcDao.java) — 350 líneas comentadas
- [`RentJdbcDao.java`](../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/RentJdbcDao.java) — solo `package` activo
- [`ReviewJdbcDao.java`](../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/ReviewJdbcDao.java) — 166 líneas comentadas
- [`PriceJdbcDao.java`](../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/PriceJdbcDao.java) — 154 líneas comentadas
- [`FavoriteJdbcDao.java`](../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/FavoriteJdbcDao.java) — solo `package` activo

**Problema:** 5 archivos en `src/main/java` con su contenido enteramente comentado, "conservados para referencia histórica". El historial vive en git. Es el anti-patrón "código/tests comentados" que el corrector marca; 5 instancias = señal sistémica. Además `ReviewJdbcDao` usa columnas (`product_id`, `reviewer_id`) que `V23` ya eliminó — si se descomentara, no compilaría. Va con `RentJdbcDaoTest.java` (stub vacío de 5 líneas) que también debe borrarse.

**Fix sistémico:** `git rm` de los 5 archivos + `RentJdbcDaoTest.java`.

**Justificación:**
- **docs/guidelines.md §"Repository hygiene"** — "Tests commented out (delete them or fix them)".
- **docs/anti-patterns.md** — "Pushear ... tests comentados". (= V2 C3, **persiste**)

---

<a id="T1"></a>
## T1 — `AtomicInteger + thenAnswer` = `Mockito.verify` encubierto — reincidente nominal TP1

**Severidad:** ALTA · **Estado:** ⬜ pendiente

**Tipo:** PATRÓN (5 ocurrencias)

**Localización:** [`ReportServiceImplTest.java`](../../../../services/src/test/java/ar/edu/itba/paw/services/ReportServiceImplTest.java) líneas 188-191, 215-233, 443-456, 479-500, 518-533

**Problema:** El test usa un contador manual (`AtomicInteger` incrementado dentro de `thenAnswer`) para assertar "el método X se llamó N veces" — es reimplementar `Mockito.verify`, prohibido por la cátedra. El comentario de línea 187 (`// ...no Mockito.verify`) es autoincriminatorio. **Es el mismo patrón que la cátedra nos marcó nominalmente en TP1** (`ProductServiceImplTest` con `AtomicReference + doAnswer`) → reincidencia = **penalización doble**.

**Código actual:**
```java
// ReportServiceImplTest.java (patrón repetido)
final AtomicInteger endReviewCalls = new AtomicInteger(0);
Mockito.when(productService.adminEndReview(adminId, productId))
        .thenAnswer(inv -> { endReviewCalls.incrementAndGet(); return product; });
// ...
Assertions.assertEquals(1, endReviewCalls.get(), "rejectReport must end the preventive review...");
```

**Fix propuesto:** Borrar los contadores y assertar el **estado observable** del `Report` devuelto (`getStatus()`, `getResolution()`, `getResolvedAt()`, `getResolvedBy()`), que ya se assertan en paralelo. Si el contrato es "se ejecutó la acción terminal", verificarlo por su efecto observable, no contando invocaciones.

**Justificación:**
- **docs/testing.md §"Why no Mockito.verify / Mockito.spy"** — validar comportamiento, no implementación.
- **docs/correcciones-cohorte.md §2.1 + §5** — finding nominal G10 ("ProductServiceImplTest captura args con AtomicReference + doAnswer"). (Reincidencia → doble penalización.)

---

<a id="T4"></a>
## T4 — Tests faltantes: DAOs y paths de service sin cobertura

**Severidad:** ALTA · **Estado:** ⬜ pendiente

**Localización:** persistencia + servicios

**Problema:** Flujos que tocan la BD sin tests. Confirmado:
- **`ReportJpaDaoTest`** ausente — `ReportJpaDao` tiene write `create` (persist), paginación 1+1 (`findAll`/`findByProductId`), `countByProductId`/`countByStatus`, `findProductReportCounts`. Feature completa (V26/V32/V33) sin cobertura de persistencia.
- **`AdminActionJpaDaoTest`** ausente — write `log` + reads paginados.
- **`LocationJpaDaoTest`** ausente — writes (request/approve/reject) + reads.
- **`LocationServiceImplTest`** cubre solo `approve` (3 tests); faltan `requestLocation`, `reject`, `createByAdmin` (lógica + emails).

**Fix propuesto:** Crear los 3 DAO tests (writes con `JdbcTestUtils.countRowsInTableWhere`, paginación con 8 escenarios y content ordenado exacto, reads desde `populator.sql`) y los tests de service faltantes (happy + unhappy con `assertThrows`). `AdminActionServiceImplTest` no es necesario (passthrough → cubre el DAO test).

**Justificación:**
- **docs/testing.md** — "All flows that touch the database must have tests"; "Hay que tener tests unitarios en services y DAOs. Ambas capas".
- **docs/anti-patterns.md** — "No tener tests → error conceptual grave".

---

<a id="A4"></a>
## A4 — `product_views` sin UNIQUE `(user_id, product_id)` → upsert racy

**Severidad:** MEDIA · **Estado:** ⬜ pendiente

**Localización:** [`V27__add_product_views.sql`](../../../../persistence/src/main/resources/db/migration/V27__add_product_views.sql) + [`ProductViewServiceImpl.java:54-62`](../../../../services/src/main/java/ar/edu/itba/paw/services/ProductViewServiceImpl.java)

**Problema:** `V27` crea solo índices, no `UNIQUE (user_id, product_id)`. `recordView` hace find-then-insert/update sin lock → dos requests concurrentes del mismo usuario sobre el mismo producto pueden ambos no encontrar fila y crear duplicados, rompiendo el invariante que `sumViewCountByProduct`/`countIdentifiedViewers` asumen. `findByUserAndProduct` además no tiene `ORDER BY` con `setMaxResults(1)` → tomaría uno arbitrario.

**Fix propuesto:** Índice único parcial (`user_id` es nullable para vistas anónimas): `CREATE UNIQUE INDEX uq_product_views_user_product ON product_views(user_id, product_id) WHERE user_id IS NOT NULL;`, reflejar en `schema.sql`, y convertir el upsert a `INSERT ... ON CONFLICT DO UPDATE`.

**Justificación:**
- **docs/correcciones-cohorte.md §4.1 #9** — idempotencia a nivel BD para evitar duplicados por race.
- **docs/guidelines.md §"Single Source of Truth"**. (= V2 A8, **persiste**)

---

<a id="A5"></a>
## A5 — `reports` sin UNIQUE `(product_id, reporter_user_id)` → reports duplicados

**Severidad:** MEDIA · **Estado:** ⬜ pendiente

**Localización:** [`V26__create_reports_table.sql`](../../../../persistence/src/main/resources/db/migration/V26__create_reports_table.sql) + [`ReportServiceImpl.java:69-117`](../../../../services/src/main/java/ar/edu/itba/paw/services/ReportServiceImpl.java)

**Problema:** No hay garantía a nivel BD de que un usuario reporte un producto una sola vez, y el service tampoco lo chequea. Cada click crea un report + emails (al reporter + a cada admin). Si la regla de negocio es "1 reporte por (usuario, producto)" (habitual en moderación, y el plan habla de "repeated reports" como caso especial), un doble-submit/race genera duplicados y spam de emails.

**Fix propuesto:** Si la regla es 1-por-par: `ALTER TABLE reports ADD CONSTRAINT uq_reports_product_reporter UNIQUE (product_id, reporter_user_id);` + reflejar en `schema.sql` + manejar el `DataIntegrityViolationException` en el service. Si se permiten repetidos, dejarlo explícito en el plan.

**Justificación:**
- **docs/correcciones-cohorte.md §4.1 #9** — idempotencia/dedup a nivel BD.
- **docs/guidelines.md §"Single Source of Truth"**. (= V2 A21, **persiste**)

---

<a id="A6"></a>
## A6 — N+1: `adminActionService.findByTarget` en loop por report

**Severidad:** MEDIA · **Estado:** ⬜ pendiente

**Localización:** [`MyListingsProductReportsController.java:62-66`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/MyListingsProductReportsController.java)

**Problema:** Loop sobre los reports de la página llamando `adminActionService.findByTarget(REPORT, report.getId())` por iteración = 21+ queries/página. El propio comentario admite el problema. Acotado por paginación (de ahí MEDIA), pero es el patrón N+1 que el corrector busca.

**Fix propuesto:** Método batch `adminActionService.findByTargets(REPORT, reportIds)` que devuelva `Map<Long, List<AdminAction>>` en un solo query (`WHERE target_id IN (...)`).

**Justificación:**
- **docs/guidelines.md §"Data Access & Performance"** — evitar N+1.
- **docs/anti-patterns.md** — "N+1 queries / JOINs en Java".

---

<a id="A7"></a>
## A7 — `NoPriceForRentRangeException` → HTTP 500 disfraza estado de negocio

**Severidad:** MEDIA · **Estado:** ⬜ pendiente

**Localización:** [`GlobalExceptionHandler.java:75-80`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/GlobalExceptionHandler.java)

**Problema:** El handler trata `NoPriceForRentRangeException` como invariante de dominio violada → 500. Pero el endpoint `quote` (`ProductController:119-120`) ya la maneja devolviendo 422. Si la excepción llega al POST `/rent` por una carrera de fechas, el usuario ve "error interno" cuando es un estado de negocio. Inconsistencia: dos tratamientos para la misma excepción.

**Fix propuesto:** Decidir: si es realmente imposible (invariante "Every Product always has a current Price" garantizada por el form), eliminar el handler y dejar el catch-all; si puede ocurrir, mapear a `error/422` (o `error/400`), coherente con `quote`.

**Justificación:**
- **docs/domain-and-layering.md §"Domain Invariants"** — Product always has Price.
- **docs/guidelines.md §"Error Handling"**.

---

<a id="A8"></a>
## A8 — `CatalogController`/`HistoryController` no clampean `page > totalPages`

**Severidad:** MEDIA · **Estado:** ⬜ pendiente

**Localización:** [`ProductServiceImpl.java:681-683`](../../../../services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java) (`normalizePageNumber`) + `CatalogController.java:105` + `HistoryController`

**Problema:** `normalizePageNumber` solo clampea hacia abajo (`>= 1 ? n : 1`). `?page=999` produce página vacía + paginador que pinta una página "activa 999" fuera de rango. `docs/pagination-and-search.md` exige clampear a la página válida más cercana (1 o `totalPages`); el anti-patrón explícito es "`pag=999` muestra página vacía en vez de clampear".

**Fix propuesto:** Clampear hacia arriba en el service/controller cuando `pageNumber > totalPages && totalPages > 0`.

**Justificación:**
- **docs/pagination-and-search.md §"Query parameter validation"** + §"Anti-patterns". (= V2 A15/A17, **persisten**)

---

<a id="A9"></a>
## A9 — TOCTOU race en `createRent`

**Severidad:** MEDIA · **Estado:** ⬜ pendiente

**Localización:** [`RentServiceImpl.java:90-101`](../../../../services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java)

**Problema:** El chequeo de solapamiento (`hasConflictingRent`) vive solo en `RentAvailabilityValidator` (fuera de transacción). El service no re-chequea dentro de `@Transactional`. Dos POST concurrentes para el mismo producto/fechas pueden ambos pasar la validación y crear rents superpuestos.

**Fix propuesto:** Re-chequear el overlap dentro de `createRent` (`@Transactional`), o usar un constraint de exclusión / lock pesimista sobre el rango de fechas del producto.

**Justificación:**
- **docs/forms-and-validation.md §"Service-thrown business exceptions"** — race state-machine debe resolverse en el service.
- **docs/correcciones-cohorte.md §4.1 #9** (idempotencia/concurrencia). (= V2 A4, **persiste**)

---

<a id="A10"></a>
## A10 — Cron reminder: `markReminderSent` antes de que el mail `@Async` salga

**Severidad:** MEDIA · **Estado:** ⬜ pendiente

**Localización:** [`RentServiceImpl.java:340-352`](../../../../services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java)

**Problema:** El cron `sendUpcomingRentReminders` llama `emailService.sendRentReminder` (`@Async`, retorna inmediato) y después `rentDao.markReminderSent`. El flag se setea antes de que el mail realmente salga. Si el SMTP falla (especialmente con A1 — excepción async silenciosa), el reminder se pierde para siempre (queda `reminderSent=true` sin haber enviado). El cron en sí es idempotente per-flag (resuelve la trampa de loop infinito), pero el orden flag-antes-de-envío es frágil.

**Fix propuesto:** Marcar el flag solo tras confirmación de envío (hacer `sendRentReminder` síncrono dentro del cron y marcar después, o usar un callback/resultado de envío). Combinar con el fix de A1 para que los fallos SMTP se logueen.

**Justificación:**
- **docs/correcciones-cohorte.md §4.1 #9** — cron idempotente con flag en la misma transacción que el envío efectivo.
- **docs/logging.md §"Async methods"**.

---

<a id="A11"></a>
## A11 — `totalDays` calculado distinto en manage view vs email payload

**Severidad:** MEDIA · **Estado:** ⬜ pendiente

**Localización:** [`RentServiceImpl.java`](../../../../services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java) (`buildRentManageView`/`computePricePerDay` vs `buildEmailPayload`)

**Problema:** `buildRentManageView`/`computePricePerDay` calculan los días como `... + 1` (inclusive), mientras `buildEmailPayload` usa `Math.max(1, n)`. El email muestra menos días y un precio/día distinto que el manage view para la misma reserva. Misma regla de negocio con dos implementaciones → viola Single Source of Truth.

**Fix propuesto:** Extraer el cálculo de días a un único método (`computeRentDays(from, to)`) y usarlo en ambos lugares.

**Justificación:**
- **docs/domain-and-layering.md §"Single Source of Truth"** — toda regla de negocio con una sola implementación autoritativa.

---

<a id="L4"></a>
## L4 — `HistoryController` decide "precio vigente" con `LocalDate.now()`

**Severidad:** MEDIA · **Estado:** ⬜ pendiente

**Localización:** [`HistoryController.java:38-45`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/HistoryController.java)

**Problema:** El controller inyecta `PriceService` directamente, arma la lista de IDs y le pasa `LocalDate.now()` — está decidiendo "qué precio aplica hoy", que es una decisión de dominio. `docs/domain-and-layering.md §Controllers` lista "deciding which price is effective for a date" como ejemplo explícito de lo prohibido en controllers.

**Fix propuesto:** Exponer un método en `ProductViewService` que devuelva el view-model ya hidratado con el precio vigente (resolviendo `now()` y `PriceService` adentro del service).

**Justificación:**
- **docs/domain-and-layering.md §Controllers** ("deciding which price is effective for a date") + §Services.
- **docs/anti-patterns.md** — "Lógica de negocio en controllers".

---

<a id="L5"></a>
## L5 — 4 excepciones de dominio en `models/exception` en lugar de `service-contracts`

**Severidad:** MEDIA · **Estado:** ⬜ pendiente

**Localización:** [`models/exception/`](../../../../models/src/main/java/ar/edu/itba/paw/models/exception/) — `EmailAlreadyUsedException`, `InvalidEmailException`, `InvalidSizeForCategoryException`, `InvalidUserException`

**Problema:** Las excepciones canónicas (`ResourceNotFoundException`, `ForbiddenException`) viven en `service-contracts/.../exceptions`. Estas 4 viven en `models`, que según la matriz de layer boundaries debe importar "JDK only". Además `EmailAlreadyUsedException.MESSAGE_KEY` embebe una clave i18n de la capa web dentro de `models` (acoplamiento webapp→models invertido).

**Fix propuesto:** Mover las 4 a `service-contracts/.../exceptions/` y actualizar imports. Quitar la `MESSAGE_KEY` del modelo (resolver el mensaje en `GlobalExceptionHandler` vía `MessageSource`).

**Justificación:**
- **docs/security.md §"Exception convention"** — viven en `service-contracts` para no violar la dirección de dependencias.
- **docs/guidelines.md §Layer Boundaries** — `models` May import: JDK only.

---

<a id="M1"></a>
## M1 — `User.deactivatedByUserId` como `Long` pelado, no `@ManyToOne` (trampa TP2)

**Severidad:** MEDIA · **Estado:** ⬜ pendiente

**Localización:** [`User.java:96-97`](../../../../models/src/main/java/ar/edu/itba/paw/models/User.java)

**Problema:** `deactivated_by_user_id` es una FK a `users(id)` mapeada como `Long` pelado, mientras que `Report.resolvedBy` (`Report.java:59-61`) sí es `@ManyToOne User`. Es la trampa TP2 §4.1 #4: sin `@ManyToOne` Hibernate no genera el JOIN ni navega la relación en JPQL, y para mostrar "desactivado por X" hay un `findById` extra (N+1). Inconsistente con el resto del modelo.

**Fix propuesto:**
```java
@ManyToOne(fetch = FetchType.LAZY)
@JoinColumn(name = "deactivated_by_user_id")
private User deactivatedBy;
```
(auto-referencia; cuidar el ciclo en `equals`/`toString`).

**Justificación:**
- **docs/correcciones-cohorte.md §4.1 #4** — FK como `Long xId` en vez de la entidad (error conceptual grave, grupos 3-A/6-B).
- **docs/anti-patterns.md** — "Foreign keys mapeadas con `Long xId`". (= V2 C14, **persiste**)

---

<a id="M2"></a>
## M2 — `Report` con 9 setters formando cadena de transición de estado

**Severidad:** MEDIA · **Estado:** ⬜ pendiente

**Localización:** [`Report.java:105-120`](../../../../models/src/main/java/ar/edu/itba/paw/models/Report.java)

**Problema:** La transición de estado de un report (resolver, preguntar al provider, recibir respuesta) se hace seteando 3-4 campos sueltos en secuencia desde el service (`ReportServiceImpl.resolveReport`/`rejectReport`/`bulkResolveProductReports` repiten `setStatus + setResolution + setResolvedAt + setResolvedBy`). La transición (regla de dominio) queda implícita en el orden de llamadas; si el service olvida un setter, queda un estado inconsistente que ningún invariante atrapa.

**Fix propuesto:** Métodos de transición atómicos en el modelo: `resolve(ReportResolution res, User admin, LocalDateTime at)`, `askProvider(...)`, `respondAsProvider(...)`. Los `hasAdminQuestion()`/`isAwaitingProviderResponse()` ya existentes van en esa dirección.

**Justificación:**
- **docs/domain-and-layering.md §"Single Source of Truth"** — la transición de estado es regla de negocio.
- **docs/architecture.md §Models** — superficie de mutación mínima.

---

<a id="M3"></a>
## M3 — `User` con 20+ setters públicos sobre datos sensibles

**Severidad:** MEDIA · **Estado:** ⬜ pendiente

**Localización:** [`User.java:200-222`](../../../../models/src/main/java/ar/edu/itba/paw/models/User.java)

**Problema:** 23 setters públicos, incluyendo `setPassword`, `setRole`, `setEnabled`, `setCbu`, `setResetToken`, `setVerificationToken`. JPA obliga a setters donde el service muta, pero la superficie debe ser mínima y la mutación vivir en el service. Una superficie tan amplia sobre campos sensibles permite que cualquier capa (incluido un controller) invoque `user.setRole(ADMIN)`.

**Fix propuesto:** Agrupar mutaciones cohesivas en métodos de dominio (`verify()`, `applyPasswordReset(token, exp)`, `deactivate(by, reason, at)`); mantener setters individuales solo donde el service realmente los necesita uno a uno.

**Justificación:**
- **docs/architecture.md §Models** — *"The mutation surface should stay in the service layer; controllers and views must not modify entity state directly."*
- **docs/anti-patterns.md** — "Modelos del dominio mutables / con setters". (= V2 M1, **persiste**)

---

<a id="M4"></a>
## M4 — `LocalDateTime.now()` en constructores (Report/AdminAction/Location) → testabilidad

**Severidad:** MEDIA · **Estado:** ⬜ pendiente

**Localización:** [`Report.java:91`](../../../../models/src/main/java/ar/edu/itba/paw/models/Report.java), [`AdminAction.java:62`](../../../../models/src/main/java/ar/edu/itba/paw/models/AdminAction.java), [`Location.java:54,62`](../../../../models/src/main/java/ar/edu/itba/paw/models/Location.java)

**Problema:** El modelo captura el reloj del sistema en su constructor. Esto introduce lógica no determinística en `models` y rompe la testabilidad: un test de DAO no puede fijar `createdAt`/`requestedAt`, así que debe debilitar el assert a `IS NOT NULL` (que la cátedra penaliza). `Review` ya lo hace bien (recibe `createdAt` por parámetro) — la inconsistencia confirma el descuido.

**Fix propuesto:** Recibir el timestamp como parámetro del constructor (como `Review`), y que el service lo provea.

**Justificación:**
- **docs/domain-and-layering.md §"Rule of Thumb"** — el instante de creación es decisión de la operación de negocio.
- **docs/testing.md** — los asserts de write deben comparar valores exactos, no `IS NOT NULL`.

---

<a id="C2"></a>
## C2 — `ImageJdbcDao` bean `@Repository` muerto (duplica `ImageDao`)

**Severidad:** MEDIA · **Estado:** ⬜ pendiente

**Localización:** [`ImageJdbcDao.java:23`](../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/ImageJdbcDao.java)

**Problema:** Tanto `ImageJdbcDao` (`@Repository`) como `ImageJpaDao` (`@Primary @Repository`) implementan `ImageDao` y ambos se registran como beans (`@ComponentScan` cubre el package). Ningún consumidor inyecta `ImageJdbcDao` por `@Qualifier`. Es código vivo (149 líneas) pero inalcanzable; el `@Primary` es un parche que oculta que sobra una implementación. Es además un segundo escritor latente de la tabla `images`.

**Fix propuesto:** Borrar `ImageJdbcDao.java` y quitar el `@Primary` de `ImageJpaDao` (ya no hay ambigüedad).

**Justificación:**
- **docs/anti-patterns.md** — "Una tabla modificada por más de un DAO" + dead code.
- **docs/architecture.md** — la migración JDBC→JPA reemplaza, no duplica vivo. (= V2 A9/C1, **persiste**)

---

<a id="C3"></a>
## C3 — Strings UI español en `DoughnutSlice.label` (dead code — la vista no lo lee)

**Severidad:** MEDIA · **Estado:** ⬜ pendiente

**Localización:** [`ProductStatisticsServiceImpl.java:167-170`](../../../../services/src/main/java/ar/edu/itba/paw/services/ProductStatisticsServiceImpl.java)

**Problema:** `addSlice` pasa `"Activas"`/`"Finalizadas"`/`"Expiradas"`/`"Rechazadas"` como `label` al DTO `DoughnutSlice`. Dos problemas: (1) texto de UI en español dentro del service (layering); (2) **la JSP de estadísticas resuelve la etiqueta por `cssClass` con `<spring:message>` y nunca lee `DoughnutSlice.label`** (confirmado por los agentes de views y statistics) → `label` es **dead code**. El impacto i18n real es nulo (FR/EN no ven español porque la string no se renderiza), pero el código es engañoso: parece un bug de i18n y arrastra texto UI a la capa de servicio.

**Fix propuesto:** Eliminar el parámetro `label` de `DoughnutSlice` y de `addSlice` (la vista ya resuelve por `cssClass`), o si se quiere conservar, pasar una clave i18n.

**Justificación:**
- **docs/views-and-jsp.md §i18n** — textos visibles van por `MessageSource` (aquí el verdadero problema es dead code + layering).
- **docs/domain-and-layering.md §DTOs** — el DTO no debería cargar texto presentacional. (Nota: V2/L1 lo reportó como i18n roto; la evidencia cruzada muestra que la vista no lo usa → recalibrado a dead code/layering.)

---

<a id="C4"></a>
## C4 — Javadoc de `LocationService` promete `@PreAuthorize` inexistente

**Severidad:** MEDIA · **Estado:** ⬜ pendiente

**Localización:** [`LocationService.java:15-22`](../../../../service-contracts/src/main/java/ar/edu/itba/paw/services/LocationService.java)

**Problema:** El javadoc de `createByAdmin`/`approve`/`reject` afirma que están "enforced as ADMIN via `@PreAuthorize` in the impl", pero `LocationServiceImpl` no tiene ningún `@PreAuthorize` (grep = 0). El control real es correcto (matcher `/admin/**` en `WebAuthConfig` + `adminId` como parámetro), pero el javadoc engaña sobre una garantía de seguridad inexistente (y que, de existir, estaría prohibida en services).

**Fix propuesto:** Corregir el javadoc para reflejar que la autorización vive en `WebAuthConfig` (matcher `/admin/**`), no en `@PreAuthorize`.

**Justificación:**
- **docs/security.md §"ACL — single source of truth"** — no `@PreAuthorize` en services.
- **docs/correcciones-cohorte.md §4.1 #11**.

---

<a id="C5"></a>
## C5 — `FEATURED_IDS={1L,2L,3L,4L}` magic + filtrado en memoria

**Severidad:** MEDIA · **Estado:** ⬜ pendiente

**Localización:** [`LocationServiceImpl.java:107-122`](../../../../services/src/main/java/ar/edu/itba/paw/services/LocationServiceImpl.java)

**Problema:** Las locations destacadas están hardcodeadas como ids de BD (`{1L,2L,3L,4L}`) — magic numbers acoplados al seed. Si cambian los ids, el landing rompe en silencio. Además `findFeatured()` trae todas las ACTIVE y filtra en memoria en vez de en SQL.

**Fix propuesto:** Columna `featured BOOLEAN NOT NULL DEFAULT false` en `locations` + `LocationDao.findFeatured()` con `WHERE featured = TRUE AND status = 'ACTIVE'`.

**Justificación:**
- **docs/guidelines.md §"Magic Strings & Magic Numbers"** + §"Representing absence" (never use `id = -1`/sentinels).
- **docs/anti-patterns.md** — magic numbers + filtrado en Java en vez de SQL.

---

<a id="C6"></a>
## C6 — `parseLocale` con fallback `"es"` duplicado en 7 servicios

**Severidad:** MEDIA · **Estado:** ⬜ pendiente

**Tipo:** PATRÓN (7 archivos)

**Localización:** `LocationServiceImpl:148`, `ReportServiceImpl:699`, `EmailVerificationServiceImpl:107`, `RentServiceImpl:686`, `UserServiceImpl:509`, `PasswordResetServiceImpl:99`, `ProductServiceImpl:457`

**Problema:** El mismo bloque `if (tag == null || tag.trim().isEmpty()) return Locale.forLanguageTag("es"); return Locale.forLanguageTag(tag);` copy-pasteado en 7 servicios. El default-locale es una regla transversal que debe tener una sola implementación.

**Fix propuesto:** Extraer a un util compartido (`LocaleResolver.fromTag(String)`) en `services` o `models`.

**Justificación:**
- **docs/domain-and-layering.md §"Single Source of Truth"** — regla no duplicada entre servicios.

---

<a id="C7"></a>
## C7 — `ErrorController` con `@RequestMapping` sin `method=` — reincidente nominal TP1

**Severidad:** MEDIA · **Estado:** ⬜ pendiente

**Localización:** [`ErrorController.java:12,18,24`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ErrorController.java)

**Problema:** Los 3 mapeos (`/error/403`, `/error/404`, `/error/500`) usan `@RequestMapping(...)` sin `method=`, por lo que aceptan todos los verbos. **Es el finding nominal del Grupo 10 en TP1** (`docs/correcciones-cohorte.md §2.1` "ErrorController ... sin declarar method=") con item literal en el checklist §5 → reincidencia.

**Fix propuesto:** `@GetMapping("/error/403")`, etc.

**Justificación:**
- **docs/correcciones-cohorte.md §2.1 + §5** — finding nominal G10.
- **docs/guidelines.md §"@PathVariable / @RequestParam"** (declarar el verbo explícitamente).

---

<a id="C8"></a>
## C8 — `CommaDecimalEditor` dead code (nunca registrado vía `@InitBinder`)

**Severidad:** MEDIA · **Estado:** ⬜ pendiente

**Localización:** [`CommaDecimalEditor.java`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/binding/CommaDecimalEditor.java)

**Problema:** El editor que fuerza coma decimal y rechaza puntos no está registrado en ningún `@InitBinder` ni en `WebConfig`; solo lo referencia su test. El binding de `BigDecimal price` usa el editor default de Spring → la regla "el precio debe usar coma" **jamás se aplica en producción**. Es dead code + bug funcional silencioso (el test pasa pero el comportamiento no existe). Además los mensajes del editor están hardcodeados en español.

**Fix propuesto:** Registrarlo con `@InitBinder` en los controllers de publish/edit/replicate (e i18n de los mensajes), o eliminar la clase + su test si la regla ya no aplica.

**Justificación:**
- **docs/anti-patterns.md §"Repository hygiene"** — dead code.
- **docs/forms-and-validation.md** — la validación de formato de campo debe ejecutarse efectivamente.

---

<a id="V1"></a>
## V1 — `<html>` sin `lang` dinámico en 38/40 vistas

**Severidad:** MEDIA · **Estado:** ⬜ pendiente

**Localización:** 38 JSPs (solo `rent/manage.jsp:8` y `rent/review.jsp:10` lo hacen bien)

**Problema:** La app soporta es/en/fr con toggle de idioma, pero 38 de 40 vistas abren con `<html>` pelado (sin `lang`). El lector de pantalla usa el idioma por defecto del documento aunque el usuario haya cambiado a francés. Es la clase del finding TP1/TP2 sobre `lang` (`docs/correcciones-cohorte.md §4.1 #13`); acá falta por completo en vez de estar hardcodeado.

**Fix propuesto:** Estandarizar las 38 vistas a `<html lang="${pageContext.response.locale}">` (idealmente extraer la apertura `<html>` a un include/tag compartido).

**Justificación:**
- **docs/anti-patterns.md** — "`lang="es"` hardcodeado en `<html>` — debe respetar el locale activo".
- **docs/correcciones-cohorte.md §4.1 #13** — TP2 G7 corrector B.

---

<a id="V2"></a>
## V2 — Search form no preserva `orderBy`/`direction`/`dateFrom`/`dateTo`

**Severidad:** MEDIA · **Estado:** ⬜ pendiente

**Localización:** [`catalog.jsp:161-182`](../../../../webapp/src/main/webapp/WEB-INF/views/catalog/catalog.jsp)

**Problema:** El search form preserva `location`/`category`/`gender`/`condition`/`currency`/`size` vía hidden inputs, pero NO `orderBy`, `direction`, `dateFrom`, `dateTo`. Al refinar la búsqueda, el usuario pierde el sort y el rango de fechas seleccionados.

**Fix propuesto:** Agregar hidden inputs para sort y fechas dentro del search form (idealmente extraer un tag `<paw:catalog-state-hidden-inputs exclude="search"/>` para no duplicar entre los forms de filtro y search).

**Justificación:**
- **docs/pagination-and-search.md §"State rules"** — "Changes the search → keep filters" (sort y fecha son filtros seleccionados).
- **docs/pagination-and-search.md §"hidden fields in each form"** — cada form preserva el estado de los otros dos.

---

<a id="V3"></a>
## V3 — Forms de moderación sin `@NotBlank`/`@Pattern` en `reason`/`comments`

**Severidad:** MEDIA · **Estado:** ⬜ pendiente

**Localización:** [`ResolveReportForm.java`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/form/ResolveReportForm.java), `BulkResolveReportsForm.java`, `DeactivateUserForm.java`, `ReportProductForm.java`

**Problema:** `ResolveReportForm.reason`, `BulkResolveReportsForm.reason`, `DeactivateUserForm.reason` solo tienen `@Size(max=500)`; `ReportProductForm.comments` solo `@Size(max=1000)`. Cuando la resolución es `USER_DEACTIVATED`, el audit log queda sin justificación si el reason viene vacío. Falta defensa-en-profundidad (`@Pattern`) sobre input que termina en el audit log y se muestra a otros usuarios.

**Fix propuesto:** Agregar `@NotBlank` donde el campo es obligatorio para la acción, y `@Pattern` razonable para limitar caracteres peligrosos.

**Justificación:**
- **docs/forms-and-validation.md §"Where to validate"** — validación en el form.
- **docs/anti-patterns.md** — defensa-en-profundidad de input que llega a UI. (= V2 FORM-1/2/3, **persisten**)

---

<a id="I1"></a>
## I1 — `aria-label`/`alt` hardcodeados — reincidente nominal TP1

**Severidad:** MEDIA · **Estado:** ⬜ pendiente

**Localización:** `product-card.tag:77` (alt español), `admin-tabs.tag:31`, `admin/reports.jsp:63`, `admin/reports-repeated.jsp:49`, `admin/products.jsp:97` (aria-label)

**Problema:** `aria-label` hardcodeados en inglés y un `alt` en español. El `alt` de `product-card.tag:77` es especialmente claro: la rama de imagen real (`:70`) usa `<spring:message code='productCard.imageAlt'>` correctamente, pero la rama placeholder dejó el texto hardcodeado. **Es el finding nominal del Grupo 10 en TP1** ("aria-label hardcodeados en inglés ... internacionalizar con `<spring:message>`") → reincidencia.

**Fix propuesto:** Resolver cada uno con `<spring:message var="x"/>` + `aria-label="${x}"`; reusar `productCard.imageAlt` en `product-card.tag:77`.

**Justificación:**
- **docs/views-and-jsp.md §i18n** — "alt/title/aria-label también requieren clave de mensaje".
- **docs/correcciones-cohorte.md §2.1 + §5** — finding nominal G10.

---

<a id="I2"></a>
## I2 — Textos visibles + `aria-label` hardcodeados en español dentro de JS

**Severidad:** MEDIA · **Estado:** ⬜ pendiente

**Localización:** [`publish-form.js:47,50,54-55,103,114,127`](../../../../webapp/src/main/webapp/assets/js/publish-form.js), [`edit-images.js:63,75`](../../../../webapp/src/main/webapp/assets/js/edit-images.js)

**Problema:** El JS inyecta textos visibles en español (`'No seleccionaste imágenes todavía.'`, `'Portada'`) y `aria-label` (`'Arrastrar para reordenar'`, `'Eliminar imagen'`) como literales. La app es trilingüe; un usuario en en/fr ve estos textos en español. El archivo ya tiene mecanismo (`window.__publishFormConfig` + data-attributes) para recibir i18n.

**Fix propuesto:** Pasar las cadenas resueltas con `<spring:message>` por `data-*` attributes o por el objeto de config, y que el JS las consuma.

**Justificación:**
- **docs/views-and-jsp.md §i18n** — textos visibles van por `MessageSource` (extensible a los que el JS inyecta).
- **docs/anti-patterns.md** — "hardcodear textos visibles".

---

<a id="I3"></a>
## I3 — Pluralización manual singular/plural en lugar de ICU

**Severidad:** MEDIA · **Estado:** ⬜ pendiente

**Localización:** [`messages.properties:144-145`](../../../../webapp/src/main/resources/i18n/messages.properties) + selección manual en `catalog.jsp:196-200`, `favorites.jsp:32-33`, `history/list.jsp:27-28`, `my-listings/products.jsp:37-38`, `product-card.tag:171`

**Problema:** `catalog.count.single`/`catalog.count.many` + `catalog.day.singular`/`catalog.day.plural` con selección manual vía `c:choose`/ternario en 6 lugares. El `MessageSource` es `ReloadableResourceBundleMessageSource` (soporta ICU). Además `catalog.count.single=1 producto encontrado` hardcodea el "1". Es el finding del Grupo 12 TP1.

**Fix propuesto:** Una sola clave ICU: `catalog.count={0, plural, one{1 producto encontrado} other{# productos encontrados}}` y `productCard.totalDays=total · {0, plural, one{día} other{días}}`, eliminando los `c:choose`/ternarios.

**Justificación:**
- **docs/views-and-jsp.md §"Pluralización (formato ICU)"** — evitar dos claves singular/plural.
- **docs/correcciones-cohorte.md §3.2** — finding G12 TP1.

---

<a id="I4"></a>
## I4 — Chip de filtro admin renderiza `report.status.${param}` sin validar → `???key???`

**Severidad:** MEDIA · **Estado:** ⬜ pendiente

**Localización:** [`AdminController.java:245-246`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/AdminController.java) + [`reports.jsp:166-174`](../../../../webapp/src/main/webapp/WEB-INF/views/admin/reports.jsp)

**Problema:** El controller valida los params a enum para la query (`parseEnumOrNull` → `null` si inválido), pero pasa a la vista los **strings crudos** (`filterStatus`, `filterReason`). El chip arma la clave `report.status.${filterStatus}`; con `?status=garbage` la condición `not empty` es verdadera y `<spring:message>` produce `???report.status.garbage???`. `docs/pagination-and-search.md` exige ignorar el filtro inválido (no romper).

**Fix propuesto:** Pasar a la vista los enums normalizados (ya parseados) o su `.name()`, para que un valor inválido sea `null` y el chip no se renderice. Alternativa: `<spring:message code="report.status.${filterStatus}" text="${filterStatus}">` como fallback.

**Justificación:**
- **docs/pagination-and-search.md §"Query parameter validation"** — "Filter value not in the enum → ignore the filter (do not 500)".

---

<a id="T2"></a>
## T2 — `lenient().doThrow("should not be used")` = verify encubierto

**Severidad:** MEDIA · **Estado:** ⬜ pendiente

**Localización:** [`ImageServiceImplTest.java:51,77,193`](../../../../services/src/test/java/ar/edu/itba/paw/services/ImageServiceImplTest.java), [`ProductImageServiceImplTest.java:70,131,149`](../../../../services/src/test/java/ar/edu/itba/paw/services/ProductImageServiceImplTest.java)

**Problema:** Hacer que un mock lance si se invoca el método "equivocado" (`single` en vez de `batch`) verifica que la implementación usa la API batch — es la misma falacia que `verify(dao, never()).createImage(...)`: testea cómo el service llama al DAO, no qué devuelve. Si el service cambia a otra API con el mismo resultado observable, el test rompe sin que cambie el comportamiento.

**Fix propuesto:** Borrar los stubs `lenient()...should not be used`; el assert de la colección devuelta ya valida el comportamiento.

**Justificación:**
- **docs/testing.md §"Why no Mockito.verify / Mockito.spy"** — validar comportamiento, no implementación. (= V2 T7, **persiste**)

---

<a id="T3"></a>
## T3 — Tests passthrough con solo `assertDoesNotThrow` — reincidente nominal TP1

**Severidad:** MEDIA · **Estado:** ⬜ pendiente

**Localización:** [`ImageServiceImplTest.java:174-178,190-198`](../../../../services/src/test/java/ar/edu/itba/paw/services/ImageServiceImplTest.java), [`FavoriteServiceImplTest.java:213-217`](../../../../services/src/test/java/ar/edu/itba/paw/services/FavoriteServiceImplTest.java)

**Problema:** `testDeleteByIdReturnsNormally`/`testRemoveFavoriteReturnsNormally` tienen como único assert `assertDoesNotThrow` sobre métodos que son passthrough literal al DAO. `docs/testing.md`: passthroughs no se testean (el test del DAO los cubre). Es el finding nominal del TP1 (G10): "tests del service que solo validan `assertDoesNotThrow` sin validar el comportamiento prometido".

**Fix propuesto:** Borrar estos tests (los passthrough no requieren test de service). (Nota: los `assertDoesNotThrow` de `validateSizeForCategory` y `EmailServiceImplTest` SÍ son válidos — ahí hay lógica real detrás.)

**Justificación:**
- **docs/testing.md §"What to test in services"** — passthrough → no test.
- **docs/correcciones-cohorte.md §2.1** — finding nominal G10.

---

<a id="T5"></a>
## T5 — Read tests mutan tabla en Arrange (insert + queryForObject)

**Severidad:** MEDIA · **Estado:** ⬜ pendiente

**Localización:** [`ImageJpaDaoTest.java:60-61`](../../../../persistence/src/test/java/ar/edu/itba/paw/persistence/ImageJpaDaoTest.java), [`UserJpaDaoTest.java:773-776,793-796`](../../../../persistence/src/test/java/ar/edu/itba/paw/persistence/UserJpaDaoTest.java)

**Problema:** `ImageJpaDaoTest.testFindByIdWhenExists` (read) hace `jdbcTemplate.update("INSERT...")` + `queryForObject("SELECT MAX(id)...")` en el Arrange. `UserJpaDaoTest.testFindByAdminInviteToken*` (reads) insertan usuarios con token vía `jdbcTemplate.update`. `docs/testing.md` prohíbe inserts en el Arrange de read tests (deben usar `populator.sql`) y prohíbe `queryForObject` para verificar estado. Las fixtures de admin-invite-token (V35) no están en `populator.sql` (grep = 0).

**Fix propuesto:** Mover las fixtures (imagen + token válido con expiración futura + token expirado) a `populator.sql` con constantes en la clase, y limpiar los Arrange.

**Justificación:**
- **docs/testing.md §"Read Operations"** — "no inserts in Arrange of read tests; rely on populator.sql".
- **docs/anti-patterns.md** — preconditions vía `update` cuando hay populator.

---

<a id="T6"></a>
## T6 — Test de ownership comentado con `//TENGO QE PREGUNTAR`

**Severidad:** MEDIA · **Estado:** ⬜ pendiente

**Localización:** [`ProductStatisticsServiceImplTest.java:126-136`](../../../../services/src/test/java/ar/edu/itba/paw/services/ProductStatisticsServiceImplTest.java)

**Problema:** `testGetStatisticsWhenViewerIsNotOwnerThrowsForbidden` está comentado completo, precedido por `//TENGO QE PREGUNTAR SOBRE ESTE TEST`. El path de ownership (`ForbiddenException`) queda sin cobertura, y el comentario informal es ruido que la cátedra penaliza. El setup ya está escrito.

**Fix propuesto:** Descomentar y hacer pasar el test (o borrarlo si la lógica cambió).

**Justificación:**
- **docs/guidelines.md §"Repository hygiene"** — "Tests commented out: delete them or fix them".
- **docs/testing.md** — un test por regla de negocio que rechaza input (ownership). (= V2 T10, **persiste**)

---

<a id="A12"></a>
## A12 — `RentJpaDao.fetchByIds` sin JOIN FETCH `p.images` (N+1 latente)

**Severidad:** BAJA · **Estado:** ⬜ pendiente

**Localización:** [`RentJpaDao.java:441-454`](../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/RentJpaDao.java)

**Problema:** `fetchByIds` hace JOIN FETCH de product/provider/block/renter pero no de `p.images`. Hoy las vistas de rents **no** acceden a `rent.product.images` (grep = 0), así que **no hay bug activo** — es riesgo latente. Si una vista de listado de rents renderizara la imagen del producto, cada rent dispararía un lazy-load → N+1.

**Fix propuesto:** Documentar en `fetchByIds` que las imágenes no se cargan y que las vistas de rent no deben acceder a `rent.product.images`; si una vista lo necesita, hidratar en batch vía `ProductImageService.findByProductIds` (como el catálogo).

**Justificación:**
- **docs/correcciones-cohorte.md §4.1 #3** — N+1 al paginar con relaciones.
- **docs/guidelines.md §"Data Access & Performance"**.

---

<a id="B3"></a>
## B3 — `.gitignore` no cubre `*.iml`, `.vscode/`, `bin/`, `out/`

**Severidad:** BAJA · **Estado:** ⬜ pendiente

**Localización:** [`.gitignore`](../../../../.gitignore)

**Problema:** El `.gitignore` cubre `.idea/` y `target/` pero no `*.iml`, `.vscode/`, `bin/`, `out/`. Hoy no hay archivos basura tracked (limpio), pero no los protege a futuro.

**Fix propuesto:** Agregar `*.iml`, `.vscode/`, `bin/`, `out/`.

**Justificación:**
- **docs/guidelines.md §"Repository hygiene"** — lista explícita de qué nunca commitear. (= V2 B2, **persiste**)

---

<a id="B6"></a>
## B6 — V27 usa sintaxis HSQLDB (`GENERATED BY DEFAULT AS IDENTITY`) en migración Flyway

**Severidad:** BAJA · **Estado:** ⬜ pendiente

**Localización:** [`V27__add_product_views.sql:2`](../../../../persistence/src/main/resources/db/migration/V27__add_product_views.sql)

**Problema:** Todas las migraciones de prod usan `BIGSERIAL`, pero V27 usa `BIGINT GENERATED BY DEFAULT AS IDENTITY` (la sintaxis de `schema.sql` HSQLDB), revelando copy-paste. PostgreSQL 10+ lo soporta (no falla), pero rompe la convención e invierte la regla de schema parity.

**Fix propuesto:** Cambiar V27 a `id BIGSERIAL PRIMARY KEY` (no tocar `schema.sql`).

**Justificación:**
- **docs/testing.md §"Schema parity"** — HSQLDB usa `GENERATED BY DEFAULT AS IDENTITY`, PostgreSQL usa `SERIAL`.

---

<a id="B7"></a>
## B7 — Jackson usado en `WebConfig` pero no declarado en ningún pom

**Severidad:** BAJA · **Estado:** ⬜ pendiente

**Localización:** [`WebConfig.java:161-163`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java)

**Problema:** `WebConfig` declara un bean `ObjectMapper` (Jackson) pero Jackson no está declarado en ningún pom — entra transitivo de `spring-webmvc`. Depender de un transitivo para una API usada directamente es frágil.

**Fix propuesto:** Declarar `com.fasterxml.jackson.core:jackson-databind` en `<dependencyManagement>` (versión por property) y referenciarla en `webapp/pom.xml`.

**Justificación:**
- **docs/setup.md §"Dependency Management"** — una API consumida directamente debe ser dependencia directa. (= V2 B7, **persiste**)

---

<a id="C9"></a>
## C9 — `@PathVariable` sin nombre en `FavoritesController`

**Severidad:** BAJA · **Estado:** ⬜ pendiente

**Localización:** [`FavoritesController.java:45,56`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/FavoritesController.java)

**Problema:** `addFavorite`/`removeFavorite` usan `@PathVariable final Long productId` sin nombre explícito — los únicos del proyecto (el resto usa `@PathVariable("...")`). Depende del flag de compilación `-parameters`.

**Fix propuesto:** `@PathVariable("productId") final Long productId`.

**Justificación:**
- **docs/guidelines.md §"@PathVariable / @RequestParam — name your parameters"**. (= V2 A25, **persiste**)

---

<a id="C9b"></a>
## C9b — `dto/TotalPriceSummary` dead code + `final` inconsistente en interfaces DAO

**Severidad:** BAJA · **Estado:** ⬜ pendiente

**Localización:** [`persistence-contracts/.../dto/TotalPriceSummary.java`](../../../../persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/dto/TotalPriceSummary.java) + interfaces DAO

**Problema:** `TotalPriceSummary` no tiene referencias en todo el proyecto (dead code). Además, `final` en params de interfaz es inconsistente: `RentDao`/`UserDao`/`ImageDao`/`BlockDao` lo usan, el resto no.

**Fix propuesto:** Eliminar `TotalPriceSummary`. Unificar el uso de `final` en params de las interfaces DAO (el proyecto prefiere `final`).

**Justificación:**
- **docs/guidelines.md §"Repository hygiene"** + §"Naming/Code Style".

---

<a id="V4"></a>
## V4 — Color hex `#ffffff` en atributo de tag → clase CSS muerta

**Severidad:** BAJA · **Estado:** ⬜ pendiente

**Localización:** [`landing.jsp:32`](../../../../webapp/src/main/webapp/WEB-INF/views/landing/landing.jsp) + [`h1.tag:13`](../../../../webapp/src/main/webapp/WEB-INF/tags/h1.tag)

**Problema:** `<paw:h1 color="#ffffff">` genera la clase `text-color-#ffffff`, que no existe en ningún CSS (clase muerta). El título se ve blanco por la clase Bootstrap `text-white` del div padre. Es código muerto + hex hardcodeado en atributo. (`landing.jsp:33` tiene el caso análogo con `color="cyan-100"`.)

**Fix propuesto:** Quitar `color="#ffffff"` (el `text-white` del padre ya aplica el color) o usar un token de color con regla CSS real.

**Justificación:**
- **docs/guidelines.md §"CSS Guidelines"** — JSP estructura, CSS estilo; no literales de color sueltos.

---

<a id="I5"></a>
## I5 — Claves duplicadas en `messages_fr.properties`

**Severidad:** BAJA · **Estado:** ⬜ pendiente

**Localización:** [`messages_fr.properties:982-984/1049-1051, 394/1017`](../../../../webapp/src/main/resources/i18n/messages_fr.properties)

**Problema:** `enum.currency.{ars,eur,usd}` están definidas dos veces (la segunda gana), y `manage.confirm.reset` también (idénticas). Las primeras definiciones (`Dollar (USD)`, etc.) son código muerto. Default y `_en` tienen una sola definición de cada clave.

**Fix propuesto:** Eliminar las definiciones duplicadas (las de formato `Nombre (CÓDIGO)`) dejando una sola por clave, alineada con default/`_en`.

**Justificación:**
- **docs/anti-patterns.md** — inconsistencias de bundle.

---

<a id="T7"></a>
## T7 — Creates JPA sin `em.flush()` explícito (mitigado por IDENTITY)

**Severidad:** BAJA · **Estado:** ⬜ pendiente

**Localización:** [`RentJpaDaoTest.java:108`](../../../../persistence/src/test/java/ar/edu/itba/paw/persistence/RentJpaDaoTest.java), `BlockJpaDaoTest.java:73`, `ImageJpaDaoTest.java:46`, `ProductViewJpaDaoTest.java:95`

**Problema:** Los tests de create hacen `dao.createX(...)` + `JdbcTestUtils.countRowsInTableWhere` sin `em.flush()` explícito. **No es bug** porque las entidades usan `@GeneratedValue(IDENTITY)`, que fuerza el INSERT inmediato en `persist`. Pero la correctitud depende de ese detalle implícito (trampa TP2 §4.1 #8): si algún modelo migrara a `SEQUENCE`/`TABLE`, estos tests pasarían con BD vacía.

**Fix propuesto:** Agregar `em.flush()` explícito antes del assert en los tests de create (requiere exponer `EntityManager` con `@PersistenceContext` en el test).

**Justificación:**
- **docs/correcciones-cohorte.md §4.1 #8 + §5** — "Tests de Hibernate hacen `em.flush()` antes del assert".

---

## Apéndice A — Hallazgos descartados durante la validación

| ID propuesto | Severidad inicial | Razón del descarte |
|---|---|---|
| (CATALOG) S5 provider.enabled como CRÍTICA con vector IDOR | CRÍTICA | Mantenido como CRÍTICA pero re-descrito: no es IDOR (no hay acceso a recurso ajeno por id), es fuga de visibilidad/abuse de moderación. Severidad correcta, framing ajustado. |
| (H3) A2 strings UI = ALTO de i18n ("FR/EN ven español") | ALTA | Degradado a MEDIA (C3): la evidencia cruzada de los agentes de views y statistics confirma que la JSP resuelve la etiqueta por `cssClass` con `<spring:message>` y **nunca lee `DoughnutSlice.label`** → impacto i18n nulo; es dead code + layering. |
| (varios) show_sql, @ResponseStatus, pom services→persistence, @Async email como CRÍTICOS (heredados de V2) | CRÍTICA | Recalibrados a ALTA: son "error conceptual grave" que el corrector descuenta, pero no vulnerabilidades explotables / pérdida de datos / crash en flujo principal (AUDIT_GUIDE §7). |
| (H6) B5 spring-web en service-contracts como hallazgo independiente | MEDIA | Fusionado con L1: la dep `spring-web` existe **solo** por `@ResponseStatus` (verificado con grep). Misma causa raíz, una sola entrada. |
| CSRF disabled en `WebAuthConfig` | — | Excluido por skill rule §5 (decisión del equipo). |
| Hallazgos sobre `application.properties` | — | Excluido por skill rule §6 (fuera de scope). |

---

## Apéndice B — Verificación de build

```text
mvn clean test → BUILD SUCCESS (exit code 0)
```

El build compila y la suite de tests pasa en su totalidad (exit code 0; un exit ≠ 0 indicaría failures/errors). El output de surefire mostró un stacktrace de un test que ejercita deliberadamente un path de excepción y lo loguea — esperado, no es un fallo. El código **no fue modificado** por esta auditoría: es un dictamen, no una implementación. La línea de base verde confirma que los fixes propuestos parten de un build sano.

---

## Apéndice C — Glosario de referencias

- **`CLAUDE.md`** — instrucciones top-level del repo.
- **`docs/architecture.md`** — citado en S5, L1, A2, M3, M4 (Transaction management, @Async, ControllerAdvice pair, Models).
- **`docs/security.md`** — citado en S1, S2, S4, L1, C4 (SecurityContextHolder placement, ACL single source, Exception convention, Ownership).
- **`docs/logging.md`** — citado en S3, S5, A1, A10 (PII, async, prod logging, archivos genéricos).
- **`docs/domain-and-layering.md`** — citado en L3, L4, A11, M2, M4, C3 (Controllers, Single Source of Truth, Domain Invariants, DTOs).
- **`docs/guidelines.md`** — citado en L2, A6, C5, C9, C9b, V4, B3 (Layer Boundaries, Data Access, Magic Numbers, CSS, Repository hygiene).
- **`docs/testing.md`** — citado en T1-T7, T4 (Mockito.verify, passthrough, read tests, schema parity, em.flush).
- **`docs/views-and-jsp.md`** — citado en V1-V4, I1-I4 (i18n, XSS, pluralización ICU).
- **`docs/forms-and-validation.md`** — citado en S2, V3, C8 (validators, where to validate).
- **`docs/pagination-and-search.md`** — citado en S1, A8, I4, V2 (catalog visibility, page clamp, query param validation, state rules).
- **`docs/setup.md`** — citado en L2, B7 (Dependency Management).
- **`docs/correcciones-cohorte.md`** — citado en S5, L1, L3, A4, A5, C7, I1, I3, M1, T1, T3, T6, T7 (findings nominales G10 + trampas TP2 + reincidencias).
- **`docs/anti-patterns.md`** — citado transversalmente.
- **Re-verificación V2:** [`../V2/meta/reverificacion-vs-codigo-actual.md`](../V2/meta/reverificacion-vs-codigo-actual.md).
- **Raw outputs de agentes:** [`meta/raw-agent-outputs/`](meta/raw-agent-outputs/).
