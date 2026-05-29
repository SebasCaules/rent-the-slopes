# TODO consolidado — Fixes 2daEntrega (V3 + V4)

> **Proyecto:** Rent The Slopes · `paw-2026a-10` · branch `main` · commit actual `0eb88155`
> **Consolida:** [`V3/TODO_2daEntrega.md`](V3/TODO_2daEntrega.md) (commit `48c0b02`, 47 hallazgos) + [`V4/TODO_2daEntrega.md`](V4/TODO_2daEntrega.md) (commit `0eb88155`, 41 hallazgos) + [re-verificación V2](V2/meta/reverificacion-vs-codigo-actual.md).
> **Última actualización:** 2026-05-28
> **Cómo usar:** la columna **☐** es el check de cada fix — cambiá `☐` por `☑` (o `✅`) a medida que cerrás cada uno. La columna **Plan** linkea al plan individual paso-a-paso cuando existe; si no, linkea a la sección detallada del dictamen. La columna **Fuente** indica en qué auditoría(s) apareció. **Reinc.** = reincidencia de un finding nominal de la devolución TP1 (penalización doble de la cátedra).

**El estado se calculó contra el commit actual `0eb88155`** (V4 + greps de verificación). Los hallazgos que V3 reportó y ya se cerraron están en [§4](#4-cerrados-verificados-v3--v4) con el check marcado, solo como registro.

---

## Resumen

| Bloque | Pendientes | Estado |
|---|---|---|
| [§1 CRÍTICOS](#1-críticos) | 0 | ☑ |
| [§2 ALTOS](#2-altos) | 3 | ☐ |
| [§3 MEDIOS](#3-medios) | 34 | ☐ |
| [§3b BAJOS](#3b-bajos) | 13 | ☐ |
| [§4 Cerrados V3→V4](#4-cerrados-verificados-v3--v4) | 7 (registro) | ☑ |

**Total pendiente: 50 fixes** (0 crítico · 3 altos · 34 medios · 13 bajos). Altos pendientes: A-14 / A-15 / A-17 (diferidos). Prioridad de ataque: reincidentes TP1 ya cerrados → resto de §2 → §3.

---

## 1. CRÍTICOS

| ☐ | ID | Descripción | Archivo:línea | Plan / Sección | Fuente | Reinc. |
|---|----|-------------|---------------|----------------|--------|--------|
| ☑ | C-01 | Catálogo no filtra `provider.enabled` → productos de usuarios desactivados por moderación siguen visibles y reservables | `ProductJpaDao.java:346-385` | [plan_1_S1](V4/critica/plan_1_S1.md) | V4 | — |

---

## 2. ALTOS

| ☐ | ID | Descripción | Archivo:línea | Plan / Sección | Fuente | Reinc. |
|---|----|-------------|---------------|----------------|--------|--------|
| ☑ | A-01 | `detectContentType` (magic bytes) en `ImageController` — debe ir a `ImageService`/util | `ImageController.java:55-82` | [V4 #L3](V4/TODO_2daEntrega.md#L3) | V3+V4 | **Sí** |
| ☑ | A-02 | `ErrorController` con `@RequestMapping` sin `method=` (acepta todos los verbos) | `ErrorController.java:12,18,24` | [V4 #C7](V4/TODO_2daEntrega.md#C7) | V3+V4 | **Sí** |
| ☑ | A-03 | `aria-label`/`alt` hardcodeados (inglés/español) sin `<spring:message>` | `product-card.tag:77`, `admin-tabs.tag:31`, `admin/reports.jsp:63`, `reports-repeated.jsp:49`, `products.jsp:97` | [V4 #I1](V4/TODO_2daEntrega.md#I1) | V3+V4 | **Sí** |
| ☑ | A-04 | `AtomicReference`/`AtomicInteger` + `doAnswer/thenAnswer` = `Mockito.verify` encubierto | `ReportServiceImplTest.java:188-533`, `ProductServiceImplTest.java` (varios) | [V4 plan_5](V4/alta/plan_5_T1-T4_testing.md) · [V3 plan_4](V3/critica/plan_4_T1-AtomicReference-tests.md) | V3+V4 | **Sí** |
| ☑ | A-05 | `EmailServiceImpl`: ~16/30 métodos `@Async` sin `try/catch(RuntimeException)` + `LOGGER.error` → fallos SMTP silenciosos | `EmailServiceImpl.java` | [plan_3_A1](V4/alta/plan_3_A1_emailservice-async.md) | V3+V4 | — |
| ☑ | A-06 | `@ResponseStatus` en `ResourceNotFoundException`/`ForbiddenException` (service-contracts) + dep `spring-web` → short-circuit `GlobalExceptionHandler` | `ResourceNotFoundException.java:6`, `ForbiddenException.java:6`, `service-contracts/pom.xml:24-27` | [V4 #L1](V4/TODO_2daEntrega.md#L1) | V4 | — |
| ☑ | A-07 | `hibernate.show_sql=true` en `WebConfig` (prod) → SQL a stdout/catalina.out | `WebConfig.java:196-197` | [V4 #S5](V4/TODO_2daEntrega.md#S5) | V3+V4 | — |
| ☑ | A-08 | `services/pom.xml` depende de `persistence` (impl) en scope `compile` (debe ser `runtime`/quitarse) — **falso positivo del audit:** ya estaba en `runtime` vía `<dependencyManagement>` del padre (pom.xml:287-292). Verificado con `mvn dependency:tree` → `persistence:jar:1.0-SNAPSHOT:runtime`. Hijo sigue declarando solo groupId+artifactId (regla docs/setup.md). Cero imports de impls (`*JpaDao`/`*JdbcDao`) en `services/src/main` — solo interfaces (`*Dao`) de `persistence-contracts`. | `services/pom.xml:45-48` | [V4 #L2](V4/TODO_2daEntrega.md#L2) | V4 | — |
| ☑ | A-09 | `SecurityContextHolder` fuera de `webapp.auth` (interceptor + 2 validators) — **fix:** nuevo `AuthenticationFacade` (`@Component` en `webapp.auth`) como único choke-point del holder; interceptor + 2 validators lo inyectan. Validators sin DAOs. | `PersistingLocaleChangeInterceptor.java:60`, `NotSelfProviderValidator.java:50`, `CurrentPasswordMatchesValidator.java:24` | [V4 #S2](V4/TODO_2daEntrega.md#S2) | V3+V4 | — |
| ☑ | A-10 | PII (nombre+apellido) logueada en `LoginControllerAdvice` — **fix:** removidos name/surname del log; solo `email` para trazabilidad. | `LoginControllerAdvice.java:23-24` | [V4 #S3](V4/TODO_2daEntrega.md#S3) | V4 | — |
| ☑ | A-11 | `@PreAuthorize` mezclado con matchers de `WebAuthConfig` (ACL no single-source) — **migrado a `ImageService.findViewableById(imageId, viewerUserId)`:** el service mapea imagen-no-existe → `ResourceNotFoundException` (404) y protegida-sin-acceso → `ForbiddenException` (403), preservando exactamente la semántica HTTP previa. Removidos `@PreAuthorize`, `ImageAccessHandler` y `@EnableMethodSecurity`; el controller queda como orquestación pura recibiendo `loggedUser` vía `@ModelAttribute`. Cero `@PreAuthorize` en el repo. | `ImageController.java`, `ImageService.java`, `ImageServiceImpl.java`, `WebAuthConfig.java` | [V4 #S4](V4/TODO_2daEntrega.md#S4) | V3+V4 | — |
| ☑ | A-12 | `IllegalArgumentException`/`IllegalStateException` × 15 como business exception en services → 500 | `ReportServiceImpl`, `BlockServiceImpl:78`, `AdminActionServiceImpl:36`, `ProductServiceImpl:197`, `RentServiceImpl`, `EmailServiceImpl` | [V3 plan_3](V3/critica/plan_3_L1-IllegalArgumentException.md) | V3 *(persiste)* | — |
| ☑ | A-13 | Review: `catch (DuplicateKeyException)` nunca se dispara con JPA + `AlreadyReviewedException` sin handler global → 500 | `ReviewServiceImpl.java:97-103`, `GlobalExceptionHandler.java` | [plan_2_A2](V4/alta/plan_2_A2_review-exception.md) | V3+V4 | — |
| ☐ | A-14 | `product_images` con doble propietario: `@ManyToMany @OrderColumn` + writes raw-JDBC | `Product.java:79-86`, `ProductImagesJdbcDao.java` | [plan_4_A3](V4/alta/plan_4_A3_product-images-ownership.md) | V4 | — |
| ☐ | A-15 | 5 `*JdbcDao` zombi (archivos enteros comentados, ~786 líneas dead code) | `Product/Rent/Review/Price/FavoriteJdbcDao.java` | [V4 #C1](V4/TODO_2daEntrega.md#C1) | V3+V4 | — |
| ☑ | A-16 | Tests faltantes: `ReportJpaDao`, `AdminActionJpaDao`, `LocationJpaDao` + paths de `LocationServiceImpl` | persistencia + servicios | [plan_5_T1-T4](V4/alta/plan_5_T1-T4_testing.md) | V4 | — |
| ☐ | A-17 | N+1 en `ImageJpaDao.grantAccess(Collection)` — INSERT individual en loop | `ImageJpaDao.java:68-72` | [V3 #A6](V3/TODO_2daEntrega.md) | V3 *(persiste)* | — |

---

## 3. MEDIOS

| ☐ | ID | Descripción | Archivo:línea | Plan / Sección | Fuente | Reinc. |
|---|----|-------------|---------------|----------------|--------|--------|
| ☐ | M-01 | `product_views` sin UNIQUE `(user_id,product_id)` → upsert racy | `V27__add_product_views.sql` | [V4 #A4](V4/TODO_2daEntrega.md#A4) | V4 | — |
| ☐ | M-02 | `reports` sin UNIQUE `(product_id,reporter_user_id)` → reports duplicados | `V26__create_reports_table.sql` | [V4 #A5](V4/TODO_2daEntrega.md#A5) | V4 | — |
| ☐ | M-03 | N+1: `adminActionService.findByTarget` en loop por report | `MyListingsProductReportsController.java:62-66` | [V4 #A6](V4/TODO_2daEntrega.md#A6) | V4 | — |
| ☐ | M-04 | `NoPriceForRentRangeException` → HTTP 500 disfraza estado de negocio | `GlobalExceptionHandler.java:75-80` | [V4 #A7](V4/TODO_2daEntrega.md#A7) | V4 | — |
| ☐ | M-05 | `CatalogController`/`HistoryController` no clampean `page > totalPages` | `ProductServiceImpl.java:681` + 2 controllers | [V4 #A8](V4/TODO_2daEntrega.md#A8) | V3+V4 | — |
| ☐ | M-06 | TOCTOU race en `createRent` (overlap solo en validator fuera de tx) | `RentServiceImpl.java:90-101` | [V4 #A9](V4/TODO_2daEntrega.md#A9) | V4 | — |
| ☐ | M-07 | Cron reminder: `markReminderSent` antes de que el mail `@Async` salga | `RentServiceImpl.java:340-352` | [V4 #A10](V4/TODO_2daEntrega.md#A10) | V4 | — |
| ☐ | M-08 | `totalDays` calculado distinto en manage view vs email payload | `RentServiceImpl.java` | [V4 #A11](V4/TODO_2daEntrega.md#A11) | V4 | — |
| ☐ | M-09 | `HistoryController` decide "precio vigente" con `LocalDate.now()` (lógica de dominio) | `HistoryController.java:38-45` | [V4 #L4](V4/TODO_2daEntrega.md#L4) | V4 | — |
| ☐ | M-10 | 4 excepciones de dominio en `models/exception` (deberían ir en `service-contracts`) | `models/exception/*.java` | [V4 #L5](V4/TODO_2daEntrega.md#L5) | V4 | — |
| ☐ | M-11 | `User.deactivatedByUserId` como `Long` pelado, no `@ManyToOne` (trampa TP2) | `User.java:96-97` | [V4 #M1](V4/TODO_2daEntrega.md#M1) | V4 | — |
| ☐ | M-12 | `Report` con 9 setters formando cadena de transición de estado | `Report.java:105-120` | [V4 #M2](V4/TODO_2daEntrega.md#M2) | V4 | — |
| ☐ | M-13 | `User` con 20+ setters públicos sobre datos sensibles | `User.java:200-222` | [V4 #M3](V4/TODO_2daEntrega.md#M3) | V4 | — |
| ☐ | M-14 | `LocalDateTime.now()` en constructores (Report/AdminAction/Location) → testabilidad | `Report.java:91`, `AdminAction.java:62`, `Location.java:54,62` | [V4 #M4](V4/TODO_2daEntrega.md#M4) | V4 | — |
| ☐ | M-15 | `ImageJdbcDao` bean `@Repository` muerto (duplica `ImageDao`) | `ImageJdbcDao.java:23` | [V4 #C2](V4/TODO_2daEntrega.md#C2) | V4 | — |
| ☐ | M-16 | Strings UI español en `DoughnutSlice.label` (dead code — la vista no lo lee) | `ProductStatisticsServiceImpl.java:167-170` | [V4 #C3](V4/TODO_2daEntrega.md#C3) | V4 | — |
| ☐ | M-17 | Javadoc de `LocationService` promete `@PreAuthorize` inexistente | `LocationService.java:15-22` | [V4 #C4](V4/TODO_2daEntrega.md#C4) | V4 | — |
| ☐ | M-18 | `FEATURED_IDS={1L..4L}` magic + filtrado en memoria | `LocationServiceImpl.java:107-122` | [V4 #C5](V4/TODO_2daEntrega.md#C5) | V4 | — |
| ☐ | M-19 | `parseLocale` con fallback `"es"`/`"en"` duplicado/hardcodeado en 7 servicios | `Location/Report/EmailVerification/Rent/User/PasswordReset/ProductServiceImpl` | [V4 #C6](V4/TODO_2daEntrega.md#C6) | V3+V4 | — |
| ☐ | M-20 | `CommaDecimalEditor` dead code (nunca registrado vía `@InitBinder`) → validación coma no corre | `CommaDecimalEditor.java` | [V4 #C8](V4/TODO_2daEntrega.md#C8) | V4 | — |
| ☐ | M-21 | `<html>` sin `lang` dinámico en 38/40 vistas | 38 JSPs | [V4 #V1](V4/TODO_2daEntrega.md#V1) | V4 | — |
| ☐ | M-22 | Search form no preserva `orderBy`/`direction`/`dateFrom`/`dateTo` | `catalog.jsp:161-182` | [V4 #V2](V4/TODO_2daEntrega.md#V2) | V4 | — |
| ☐ | M-23 | Forms de moderación sin `@NotBlank`/`@Pattern` en `reason`/`comments` | `ResolveReportForm`, `BulkResolveReportsForm`, `DeactivateUserForm`, `ReportProductForm` | [V4 #V3](V4/TODO_2daEntrega.md#V3) | V4 | — |
| ☐ | M-24 | Textos visibles + `aria-label` hardcodeados en español dentro de JS | `publish-form.js`, `edit-images.js` | [V4 #I2](V4/TODO_2daEntrega.md#I2) | V4 | — |
| ☐ | M-25 | Pluralización manual singular/plural en lugar de ICU | `messages.properties:144-145` + 6 vistas/tags | [V4 #I3](V4/TODO_2daEntrega.md#I3) | V4 | — |
| ☐ | M-26 | Chip filtro admin renderiza `report.status.${param}` sin validar → `???key???` | `AdminController.java:245-246`, `reports.jsp:166-174` | [V4 #I4](V4/TODO_2daEntrega.md#I4) | V4 | — |
| ☐ | M-27 | `lenient().doThrow("should not be used")` = verify encubierto | `ImageServiceImplTest.java:51,77,193`, `ProductImageServiceImplTest.java:70,131,149` | [V4 #T2](V4/TODO_2daEntrega.md#T2) | V3+V4 | — |
| ☐ | M-28 | Tests passthrough con solo `assertDoesNotThrow` | `ImageServiceImplTest.java:174,190`, `FavoriteServiceImplTest.java:213` | [V4 #T3](V4/TODO_2daEntrega.md#T3) | V3+V4 | **Sí** |
| ☐ | M-29 | Read tests mutan tabla en Arrange (insert + queryForObject) | `ImageJpaDaoTest.java:60`, `UserJpaDaoTest.java:773` | [V4 #T5](V4/TODO_2daEntrega.md#T5) | V4 | — |
| ☐ | M-30 | Test de ownership comentado con `//TENGO QE PREGUNTAR` | `ProductStatisticsServiceImplTest.java:126-136` | [V4 #T6](V4/TODO_2daEntrega.md#T6) | V3+V4 | — |
| ☐ | M-31 | Bug demo TP1: precio especial pisa default por empate en `Price.EFFECTIVE_ORDER` | `PriceServiceImpl.java:64-99`, `Price.java`, `PriceJpaDao.java:35-57` | [V3 #A3](V3/TODO_2daEntrega.md) | V3 *(persiste)* | **Sí** |
| ☐ | M-32 | `findOwnedByProvider`/`findOwnedByRenter` retornan `Optional` (inconsistente con patrón `orElseThrow`) | `RentServiceImpl.java:117-134` | [V3 #A5](V3/TODO_2daEntrega.md) | V3 *(persiste)* | — |
| ☐ | M-33 | `AdminActionTargetType` sin `getDisplayName()`/`HasDisplayName` | `models/enums/AdminActionTargetType.java` | [V3 #M1](V3/TODO_2daEntrega.md) | V3 *(persiste)* | — |
| ☐ | M-34 | JSON inline en `detail.jsp` concatena `${sp.priceFrom}`/`amount` crudos (ISO/numérico → safe pero frágil) | `views/products/detail.jsp:72`, `availability.jsp:50` | [V3 #V3](V3/TODO_2daEntrega.md) | V3+V4 | — |

---

## 3b. BAJOS

| ☐ | ID | Descripción | Archivo:línea | Plan / Sección | Fuente | Reinc. |
|---|----|-------------|---------------|----------------|--------|--------|
| ☐ | B-01 | `RentJpaDao.fetchByIds` sin JOIN FETCH `p.images` (N+1 latente, hoy no se renderiza) | `RentJpaDao.java:441-454` | [V4 #A12](V4/TODO_2daEntrega.md#A12) | V4 | — |
| ☐ | B-02 | `.gitignore` no cubre `*.iml`, `.vscode/`, `bin/`, `out/` | `.gitignore` | [V4 #B3](V4/TODO_2daEntrega.md#B3) | V4 | — |
| ☐ | B-03 | `AGENTS.md` + `CLAUDE.md` ambos versionados (pick one) | raíz: `AGENTS.md` | [V3 #B1](V3/TODO_2daEntrega.md) | V3 *(persiste)* | — |
| ☐ | B-04 | V27 usa sintaxis HSQLDB (`GENERATED BY DEFAULT AS IDENTITY`) en migración Flyway | `V27:2` | [V4 #B6](V4/TODO_2daEntrega.md#B6) | V4 | — |
| ☐ | B-05 | Jackson usado en `WebConfig` pero no declarado en ningún pom | `WebConfig.java:161-163` | [V4 #B7](V4/TODO_2daEntrega.md#B7) | V4 | — |
| ☐ | B-06 | `@PathVariable` sin nombre en `FavoritesController` | `FavoritesController.java:45,56` | [V4 #C9](V4/TODO_2daEntrega.md#C9) | V3+V4 | — |
| ☐ | B-07 | `dto/TotalPriceSummary` dead code + `final` inconsistente en interfaces DAO | `persistence-contracts/` | [V4 #C9b](V4/TODO_2daEntrega.md#C9b) | V4 | — |
| ☐ | B-08 | Color hex `#ffffff` en atributo de tag → clase CSS muerta `text-color-#ffffff` | `landing.jsp:32`, `h1.tag:13` | [V4 #V4](V4/TODO_2daEntrega.md#V4) | V4 | — |
| ☐ | B-09 | Claves duplicadas en `messages_fr.properties` (currency + manage.confirm.reset) | `messages_fr.properties:982-984,394/1017` | [V4 #I5](V4/TODO_2daEntrega.md#I5) | V4 | — |
| ☐ | B-10 | Creates JPA sin `em.flush()` explícito (mitigado por IDENTITY, frágil) | `RentJpaDaoTest:108`, `BlockJpaDaoTest:73`, `ImageJpaDaoTest:46` | [V4 #T7](V4/TODO_2daEntrega.md#T7) | V4 | — |
| ☐ | B-11 | Jetty plugin `<path>8080</path>` inválido (debe ser `<httpConnector><port>`) | `webapp/pom.xml:213` | [V3 #B4](V3/TODO_2daEntrega.md) | V3 *(persiste)* | — |
| ☐ | B-12 | `Mockito.lenient()` × 10 como default (oculta stubs no usados) | `Report/ProductImage/Image/ProductServiceImplTest` | [V3 #T4](V3/TODO_2daEntrega.md) | V3 *(persiste)* | — |
| ☐ | B-13 | `messages_es.properties` con 1 sola key (debe estar vacío o pleno) | `messages_es.properties` | [V3 #V1](V3/TODO_2daEntrega.md) | V3+V4 | — |

---

## 4. Cerrados verificados (V3 → V4)

Registro de los hallazgos de V3 que **ya se cerraron** en el commit actual `0eb88155` (verificado con grep / V4). No requieren acción — el check está marcado solo como historial.

| ☑ | ID V3 | Descripción | Evidencia de cierre |
|---|-------|-------------|---------------------|
| ☑ | V3:S1 | `@PreAuthorize` × 9 en `RentServiceImpl` | `grep -c @PreAuthorize RentServiceImpl.java` → **0** · [plan_1](V3/critica/plan_1_S1-PreAuthorize-RentService.md) |
| ☑ | V3:S2 | `@AuthenticationPrincipal AuthUser` × 10 en controllers | `grep @AuthenticationPrincipal` en controllers → **0**; migrado a `@ModelAttribute("loggedUser")` · [plan_2](V3/critica/plan_2_S2-AuthenticationPrincipal.md) |
| ☑ | V3:L2 | `CatalogController.parseCategoryFilters` (dominio en controller) | migrado a `productService.buildCategorySizeFilters` (V4 H4) |
| ☑ | V3:L4 | `DashboardController.computeReviewableRentIds` | movido a `ReviewService.findReviewableRentIds` |
| ☑ | V3:L5 | `CatalogController.buildFilterQueryString` sin URLEncoder | reemplazado por `<form method=get>` / `MultiValueMap` |
| ☑ | V3:I2 | 51 keys faltantes en `messages_fr.properties` | V4 H8: 1524 claves × 3 bundles, **cero desync** |
| ☑ | V3:T3 | `CurrencyTest` no parametrizado | el archivo `CurrencyTest.java` ya no existe |

**Además, cerrados de la auditoría V2** (ver [re-verificación](V2/meta/reverificacion-vs-codigo-actual.md)): escalación de privilegios admin (token de un solo uso), tabla `reports` duplicada en `schema.sql`, N+1 dashboard de rents (`JOIN FETCH`), `chk_product_status` con `PENDING_LOCATION`.

---

## 5. Planes individuales paso-a-paso

Para ejecutar cualquiera con `/implementation`, pasá el path del plan.

**V4 (estado actual):**
- 🔴 [`V4/critica/plan_1_S1.md`](V4/critica/plan_1_S1.md) — catálogo `provider.enabled` (C-01)
- 🟠 [`V4/alta/plan_2_A2_review-exception.md`](V4/alta/plan_2_A2_review-exception.md) — Review `DuplicateKeyException` + handler (A-13)
- 🟠 [`V4/alta/plan_3_A1_emailservice-async.md`](V4/alta/plan_3_A1_emailservice-async.md) — `@Async` email try/catch (A-05)
- 🟠 [`V4/alta/plan_4_A3_product-images-ownership.md`](V4/alta/plan_4_A3_product-images-ownership.md) — `product_images` doble propietario (A-14)
- 🟠 [`V4/alta/plan_5_T1-T4_testing.md`](V4/alta/plan_5_T1-T4_testing.md) — verify encubierto + tests faltantes (A-04, A-16)

**V3 (siguen vigentes porque el hallazgo persiste):**
- 🟠 [`V3/critica/plan_3_L1-IllegalArgumentException.md`](V3/critica/plan_3_L1-IllegalArgumentException.md) — `IllegalArgumentException` × 15 (A-12)
- 🟠 [`V3/critica/plan_4_T1-AtomicReference-tests.md`](V3/critica/plan_4_T1-AtomicReference-tests.md) — `AtomicReference` tests (A-04, complementa el plan V4)
- ⚪ [`V3/critica/plan_1_S1-PreAuthorize-RentService.md`](V3/critica/plan_1_S1-PreAuthorize-RentService.md) — **cerrado** (registro)
- ⚪ [`V3/critica/plan_2_S2-AuthenticationPrincipal.md`](V3/critica/plan_2_S2-AuthenticationPrincipal.md) — **cerrado** (registro)
