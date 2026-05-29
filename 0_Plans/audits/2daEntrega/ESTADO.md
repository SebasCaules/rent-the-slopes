# AUDIT GENERAL — Estado de la 2da Entrega

> **Proyecto:** Rent The Slopes · `paw-2026a-10` · branch `main`
> **Última actualización:** 2026-05-29
> **Veredicto:** sistema funcional. De los **65 hallazgos** consolidados de las pasadas V1→V4, quedan **50 pendientes** (0 críticos · 3 altos · 34 medios · 13 bajos). El único crítico (C-01) y los 4 reincidentes nominales del TP1 ya están cerrados.

Este documento es la **fuente única** del estado de la 2da entrega: qué falta arreglar y qué ya se cerró. Consolida las 4 pasadas de auditoría (V1–V4), ahora archivadas en [`archive/`](archive/). Para el detalle forense de cada hallazgo, los links de la columna **Detalle** apuntan al dictamen de versión correspondiente en `archive/`.

> **Cómo usar:** cambiá `☐` por `☑` a medida que cerrás cada fix. **Reinc.** = reincidencia de un finding nominal de la devolución TP1 (penalización doble de la cátedra).

---

## Resumen

| Bloque | Pendientes | Estado |
|---|---|---|
| [§1 ALTOS](#1-altos-pendientes) | 3 | ☐ |
| [§2 MEDIOS](#2-medios-pendientes) | 34 | ☐ |
| [§3 BAJOS](#3-bajos-pendientes) | 13 | ☐ |
| [§4 Cerrados](#4-cerrados-registro) | 15 (registro) | ☑ |

**Total pendiente: 50 fixes** (0 crítico · 3 altos · 34 medios · 13 bajos). Prioridad: §1 → §2 (priorizar reincidentes TP1) → §3.

---

## 1. ALTOS pendientes

| ☐ | ID | Descripción | Archivo:línea | Plan / Detalle | Fuente | Reinc. |
|---|----|-------------|---------------|----------------|--------|--------|
| ☐ | A-14 | `product_images` con doble propietario: `@ManyToMany @OrderColumn` (lazy, lectura) + writes raw-JDBC en `ProductImagesJdbcDao` (1 tabla = 2 dueños) | `Product.java:79-86`, `ProductImagesJdbcDao.java` | [plan A-14](plans/plan_A14_product-images-ownership.md) | V4 | — |
| ☐ | A-15 | 5 `*JdbcDao` zombi (archivos enteros comentados, ~786 líneas dead code) | `Product/Rent/Review/Price/FavoriteJdbcDao.java` | [archive V4 #C1](archive/V4_TODO_2daEntrega.md#C1) | V3+V4 | — |
| ☐ | A-17 | N+1 en `ImageJpaDao.grantAccess(Collection)` — INSERT individual en loop | `ImageJpaDao.java:68-72` | [archive V3](archive/V3_TODO_2daEntrega.md) | V3 | — |

### Notas de los altos pendientes (verificado contra código + cátedra)

- **A-14 — decisión de diseño (no aplicar a ciegas).** El finding es válido ("1 tabla, 1 DAO" es error grave TP1/TP2). El mapeo real es `@ManyToMany` lazy (solo lectura vía `getImages()`) + `ProductImagesJdbcDao` que hace todos los writes (`addImages`/`removeFromProduct`/`setOrder`). `docs/architecture.md` dice que `Product.images` *debería* ser `@Transient` hidratado por el service. **Opción preferida:** quitar el `@ManyToMany`, dejar `images` como `@Transient` hidratado por el service, y `ProductImagesJdbcDao` como único dueño. Antes de mover, revisar cómo se consume `getImages()` en queries. Plan: [`plans/plan_A14_product-images-ownership.md`](plans/plan_A14_product-images-ownership.md).
- **A-15 — VERIFICADO seguro.** Los 5 archivos están totalmente comentados (`// public class ...`) y tienen reemplazo JPA activo. **OJO:** `ImageJdbcDao` NO está en esta lista — está activo (`@Repository` real); ese es otro finding ([M-15](#2-medios-pendientes)). Borrar los 5 es trivial y seguro.
- **A-17 — recomendación: diferir.** El N real es ~1-2 users (se llama una vez desde `ImageServiceImpl`) y el propio código tiene `// TODO: once User is a Hibernate entity, replace grantAccess... native queries`. Batchear ahora agrega SQL nativo que se descarta al migrar `User`. Bajo impacto real.

---

## 2. MEDIOS pendientes

| ☐ | ID | Descripción | Archivo:línea | Detalle | Fuente | Reinc. |
|---|----|-------------|---------------|---------|--------|--------|
| ☐ | M-01 | `product_views` sin UNIQUE `(user_id,product_id)` → upsert racy | `V27__add_product_views.sql` | [archive V4 #A4](archive/V4_TODO_2daEntrega.md#A4) | V4 | — |
| ☐ | M-02 | `reports` sin UNIQUE `(product_id,reporter_user_id)` → reports duplicados | `V26__create_reports_table.sql` | [archive V4 #A5](archive/V4_TODO_2daEntrega.md#A5) | V4 | — |
| ☐ | M-03 | N+1: `adminActionService.findByTarget` en loop por report | `MyListingsProductReportsController.java:62-66` | [archive V4 #A6](archive/V4_TODO_2daEntrega.md#A6) | V4 | — |
| ☐ | M-04 | `NoPriceForRentRangeException` → HTTP 500 disfraza estado de negocio | `GlobalExceptionHandler.java:75-80` | [archive V4 #A7](archive/V4_TODO_2daEntrega.md#A7) | V4 | — |
| ☐ | M-05 | `CatalogController`/`HistoryController` no clampean `page > totalPages` | `ProductServiceImpl.java:681` + 2 controllers | [archive V4 #A8](archive/V4_TODO_2daEntrega.md#A8) | V3+V4 | — |
| ☐ | M-06 | TOCTOU race en `createRent` (overlap solo en validator fuera de tx) | `RentServiceImpl.java:90-101` | [archive V4 #A9](archive/V4_TODO_2daEntrega.md#A9) | V4 | — |
| ☐ | M-07 | Cron reminder: `markReminderSent` antes de que el mail `@Async` salga | `RentServiceImpl.java:340-352` | [archive V4 #A10](archive/V4_TODO_2daEntrega.md#A10) | V4 | — |
| ☐ | M-08 | `totalDays` calculado distinto en manage view vs email payload | `RentServiceImpl.java` | [archive V4 #A11](archive/V4_TODO_2daEntrega.md#A11) | V4 | — |
| ☐ | M-09 | `HistoryController` decide "precio vigente" con `LocalDate.now()` (lógica de dominio) | `HistoryController.java:38-45` | [archive V4 #L4](archive/V4_TODO_2daEntrega.md#L4) | V4 | — |
| ☐ | M-10 | 4 excepciones de dominio en `models/exception` (deberían ir en `service-contracts`) | `models/exception/*.java` | [archive V4 #L5](archive/V4_TODO_2daEntrega.md#L5) | V4 | — |
| ☐ | M-11 | `User.deactivatedByUserId` como `Long` pelado, no `@ManyToOne` (trampa TP2) | `User.java:96-97` | [archive V4 #M1](archive/V4_TODO_2daEntrega.md#M1) | V4 | — |
| ☐ | M-12 | `Report` con 9 setters formando cadena de transición de estado | `Report.java:105-120` | [archive V4 #M2](archive/V4_TODO_2daEntrega.md#M2) | V4 | — |
| ☐ | M-13 | `User` con 20+ setters públicos sobre datos sensibles | `User.java:200-222` | [archive V4 #M3](archive/V4_TODO_2daEntrega.md#M3) | V4 | — |
| ☐ | M-14 | `LocalDateTime.now()` en constructores (Report/AdminAction/Location) → testabilidad | `Report.java:91`, `AdminAction.java:62`, `Location.java:54,62` | [archive V4 #M4](archive/V4_TODO_2daEntrega.md#M4) | V4 | — |
| ☐ | M-15 | `ImageJdbcDao` bean `@Repository` muerto (duplica `ImageDao`) | `ImageJdbcDao.java:23` | [archive V4 #C2](archive/V4_TODO_2daEntrega.md#C2) | V4 | — |
| ☐ | M-16 | Strings UI español en `DoughnutSlice.label` (dead code — la vista no lo lee) | `ProductStatisticsServiceImpl.java:167-170` | [archive V4 #C3](archive/V4_TODO_2daEntrega.md#C3) | V4 | — |
| ☐ | M-17 | Javadoc de `LocationService` promete `@PreAuthorize` inexistente (más notorio tras migrar A-11) | `LocationService.java:15-22` | [archive V4 #C4](archive/V4_TODO_2daEntrega.md#C4) | V4 | — |
| ☐ | M-18 | `FEATURED_IDS={1L..4L}` magic + filtrado en memoria | `LocationServiceImpl.java:107-122` | [archive V4 #C5](archive/V4_TODO_2daEntrega.md#C5) | V4 | — |
| ☐ | M-19 | `parseLocale` con fallback `"es"`/`"en"` duplicado/hardcodeado en 7 servicios | `Location/Report/EmailVerification/Rent/User/PasswordReset/ProductServiceImpl` | [archive V4 #C6](archive/V4_TODO_2daEntrega.md#C6) | V3+V4 | — |
| ☐ | M-20 | `CommaDecimalEditor` dead code (nunca registrado vía `@InitBinder`) → validación coma no corre | `CommaDecimalEditor.java` | [archive V4 #C8](archive/V4_TODO_2daEntrega.md#C8) | V4 | — |
| ☐ | M-21 | `<html>` sin `lang` dinámico en 38/40 vistas | 38 JSPs | [archive V4 #V1](archive/V4_TODO_2daEntrega.md#V1) | V4 | — |
| ☐ | M-22 | Search form no preserva `orderBy`/`direction`/`dateFrom`/`dateTo` | `catalog.jsp:161-182` | [archive V4 #V2](archive/V4_TODO_2daEntrega.md#V2) | V4 | — |
| ☐ | M-23 | Forms de moderación sin `@NotBlank`/`@Pattern` en `reason`/`comments` | `ResolveReportForm`, `BulkResolveReportsForm`, `DeactivateUserForm`, `ReportProductForm` | [archive V4 #V3](archive/V4_TODO_2daEntrega.md#V3) | V4 | — |
| ☐ | M-24 | Textos visibles + `aria-label` hardcodeados en español dentro de JS | `publish-form.js`, `edit-images.js` | [archive V4 #I2](archive/V4_TODO_2daEntrega.md#I2) | V4 | — |
| ☐ | M-25 | Pluralización manual singular/plural en lugar de ICU | `messages.properties:144-145` + 6 vistas/tags | [archive V4 #I3](archive/V4_TODO_2daEntrega.md#I3) | V4 | — |
| ☐ | M-26 | Chip filtro admin renderiza `report.status.${param}` sin validar → `???key???` | `AdminController.java:245-246`, `reports.jsp:166-174` | [archive V4 #I4](archive/V4_TODO_2daEntrega.md#I4) | V4 | — |
| ☐ | M-27 | `lenient().doThrow("should not be used")` = verify encubierto | `ImageServiceImplTest.java:51,77,193`, `ProductImageServiceImplTest.java:70,131,149` | [archive V4 #T2](archive/V4_TODO_2daEntrega.md#T2) | V3+V4 | — |
| ☐ | M-28 | Tests passthrough con solo `assertDoesNotThrow` | `ImageServiceImplTest.java:174,190`, `FavoriteServiceImplTest.java:213` | [archive V4 #T3](archive/V4_TODO_2daEntrega.md#T3) | V3+V4 | **Sí** |
| ☐ | M-29 | Read tests mutan tabla en Arrange (insert + queryForObject) | `ImageJpaDaoTest.java:60`, `UserJpaDaoTest.java:773` | [archive V4 #T5](archive/V4_TODO_2daEntrega.md#T5) | V4 | — |
| ☐ | M-30 | Test de ownership comentado con `//TENGO QE PREGUNTAR` | `ProductStatisticsServiceImplTest.java:126-136` | [archive V4 #T6](archive/V4_TODO_2daEntrega.md#T6) | V3+V4 | — |
| ☐ | M-31 | Bug demo TP1: precio especial pisa default por empate en `Price.EFFECTIVE_ORDER` | `PriceServiceImpl.java:64-99`, `Price.java`, `PriceJpaDao.java:35-57` | [archive V3](archive/V3_TODO_2daEntrega.md) | V3 | **Sí** |
| ☐ | M-32 | `findOwnedByProvider`/`findOwnedByRenter` retornan `Optional` (inconsistente con patrón `orElseThrow`) | `RentServiceImpl.java:117-134` | [archive V3](archive/V3_TODO_2daEntrega.md) | V3 | — |
| ☐ | M-33 | `AdminActionTargetType` sin `getDisplayName()`/`HasDisplayName` | `models/enums/AdminActionTargetType.java` | [archive V3](archive/V3_TODO_2daEntrega.md) | V3 | — |
| ☐ | M-34 | JSON inline en `detail.jsp` concatena `${sp.priceFrom}`/`amount` crudos (ISO/numérico → safe pero frágil) | `views/products/detail.jsp:72`, `availability.jsp:50` | [archive V3](archive/V3_TODO_2daEntrega.md) | V3+V4 | — |

---

## 3. BAJOS pendientes

| ☐ | ID | Descripción | Archivo:línea | Detalle | Fuente | Reinc. |
|---|----|-------------|---------------|---------|--------|--------|
| ☐ | B-01 | `RentJpaDao.fetchByIds` sin JOIN FETCH `p.images` (N+1 latente, hoy no se renderiza) | `RentJpaDao.java:441-454` | [archive V4 #A12](archive/V4_TODO_2daEntrega.md#A12) | V4 | — |
| ☐ | B-02 | `.gitignore` no cubre `*.iml`, `.vscode/`, `bin/`, `out/` | `.gitignore` | [archive V4 #B3](archive/V4_TODO_2daEntrega.md#B3) | V4 | — |
| ☐ | B-03 | `AGENTS.md` + `CLAUDE.md` ambos versionados (pick one) | raíz: `AGENTS.md` | [archive V3](archive/V3_TODO_2daEntrega.md) | V3 | — |
| ☐ | B-04 | V27 usa sintaxis HSQLDB (`GENERATED BY DEFAULT AS IDENTITY`) en migración Flyway | `V27:2` | [archive V4 #B6](archive/V4_TODO_2daEntrega.md#B6) | V4 | — |
| ☐ | B-05 | Jackson usado en `WebConfig` pero no declarado en ningún pom | `WebConfig.java:161-163` | [archive V4 #B7](archive/V4_TODO_2daEntrega.md#B7) | V4 | — |
| ☐ | B-06 | `@PathVariable` sin nombre en `FavoritesController` | `FavoritesController.java:45,56` | [archive V4 #C9](archive/V4_TODO_2daEntrega.md#C9) | V3+V4 | — |
| ☐ | B-07 | `dto/TotalPriceSummary` dead code + `final` inconsistente en interfaces DAO | `persistence-contracts/` | [archive V4 #C9b](archive/V4_TODO_2daEntrega.md#C9b) | V4 | — |
| ☐ | B-08 | Color hex `#ffffff` en atributo de tag → clase CSS muerta `text-color-#ffffff` | `landing.jsp:32`, `h1.tag:13` | [archive V4 #V4](archive/V4_TODO_2daEntrega.md#V4) | V4 | — |
| ☐ | B-09 | Claves duplicadas en `messages_fr.properties` (currency + manage.confirm.reset) | `messages_fr.properties:982-984,394/1017` | [archive V4 #I5](archive/V4_TODO_2daEntrega.md#I5) | V4 | — |
| ☐ | B-10 | Creates JPA sin `em.flush()` explícito (mitigado por IDENTITY, frágil) | `RentJpaDaoTest:108`, `BlockJpaDaoTest:73`, `ImageJpaDaoTest:46` | [archive V4 #T7](archive/V4_TODO_2daEntrega.md#T7) | V4 | — |
| ☐ | B-11 | Jetty plugin `<path>8080</path>` inválido (debe ser `<httpConnector><port>`) | `webapp/pom.xml:213` | [archive V3](archive/V3_TODO_2daEntrega.md) | V3 | — |
| ☐ | B-12 | `Mockito.lenient()` × 10 como default (oculta stubs no usados) | `Report/ProductImage/Image/ProductServiceImplTest` | [archive V3](archive/V3_TODO_2daEntrega.md) | V3 | — |
| ☐ | B-13 | `messages_es.properties` con 1 sola key (debe estar vacío o pleno) | `messages_es.properties` | [archive V3](archive/V3_TODO_2daEntrega.md) | V3+V4 | — |

---

## 4. Cerrados (registro)

15 hallazgos cerrados en esta ronda de fixes (1 crítico + 14 altos). Quedan acá como registro; el detalle de cada fix está en los mensajes de commit.

| ☑ | ID | Descripción | Fix aplicado |
|---|----|-------------|--------------|
| ☑ | C-01 | Catálogo no filtra `provider.enabled` (productos de users desactivados visibles/reservables) | **hybrid**: filtro en `ProductJpaDao.buildWhereClause` (catálogo) + guard `ResourceNotFoundException` en `getProductDetailAndRecordView` (detalle 404) + guard `ConflictException` en `createRent` (409) |
| ☑ | A-01 | `detectContentType` (magic bytes) en `ImageController` | movido a `ImageService.detectContentType(byte[])` — **reinc. TP1** |
| ☑ | A-02 | `ErrorController` con `@RequestMapping` sin `method=` | migrado a `@GetMapping` — **reinc. TP1** |
| ☑ | A-03 | `aria-label`/`alt` hardcodeados sin `<spring:message>` | i18n en 5 vistas + 3 keys nuevas (es/en/fr) — **reinc. TP1** |
| ☑ | A-04 | `AtomicReference`+`thenAnswer` = `Mockito.verify` encubierto | 5 tests de `ReportServiceImplTest` reescritos a asserts de comportamiento — **reinc. TP1** |
| ☑ | A-05 | `EmailServiceImpl` `@Async` sin try/catch → fallos SMTP silenciosos | 16 métodos envueltos en `try/catch(RuntimeException)+LOGGER.error`, sin PII |
| ☑ | A-06 | `@ResponseStatus` en excepciones + `spring-web` en `service-contracts` | quitada anotación + dep; mapeo HTTP solo en `GlobalExceptionHandler` |
| ☑ | A-07 | `hibernate.show_sql=true` en prod | removido de `WebConfig`; logger `org.hibernate.SQL` en `logback-test.xml` (dev), prod en WARN |
| ☑ | A-08 | `services` depende de `persistence` en scope compile | **falso positivo**: ya estaba en `runtime` vía `<dependencyManagement>` del padre |
| ☑ | A-09 | `SecurityContextHolder` fuera de `webapp.auth` | nuevo `AuthenticationFacade` (`@Component`); interceptor + 2 validators lo inyectan |
| ☑ | A-10 | PII (nombre+apellido) logueada en `LoginControllerAdvice` | removidos del log; solo `email` |
| ☑ | A-11 | `@PreAuthorize` mezclado con matchers de `WebAuthConfig` | migrado a `ImageService.findViewableById` (404/403 preservados); `@PreAuthorize`/`ImageAccessHandler`/`@EnableMethodSecurity` eliminados → cero `@PreAuthorize` en el repo |
| ☑ | A-12 | `IllegalArgumentException`/`IllegalStateException` × 15 como business exception → 500 | reemplazadas por 4 excepciones de dominio mapeadas (400/500 según corresponda) |
| ☑ | A-13 | Review: `catch (DuplicateKeyException)` muerto + `AlreadyReviewedException` sin handler → 500 | pre-check transaccional + `catch(DataIntegrityViolationException)` + `@ExceptionHandler` → 409 |
| ☑ | A-16 | Tests faltantes: `ReportJpaDao`, `AdminActionJpaDao`, `LocationJpaDao`, `LocationServiceImpl` | 79 tests nuevos (50+14+15 persistencia, +11 servicio) |

**Cerrados en pasadas previas (V2/V3 — registro histórico):** escalación de privilegios admin (token de un solo uso), tabla `reports` duplicada en `schema.sql`, N+1 dashboard de rents (`JOIN FETCH`), `chk_product_status` con `PENDING_LOCATION`, `@PreAuthorize`×9 en `RentServiceImpl`, `@AuthenticationPrincipal`×10 en controllers, lógica de dominio en `CatalogController`/`DashboardController`, 51 keys faltantes en `messages_fr.properties`, `CurrencyTest` no parametrizado. Detalle en [`archive/V2_reverificacion-vs-codigo-actual.md`](archive/V2_reverificacion-vs-codigo-actual.md) y [`archive/V3_TODO_2daEntrega.md`](archive/V3_TODO_2daEntrega.md).

---

## 5. Navegación

| Querés... | Mirá... |
|---|---|
| El estado vivo de pendientes (este doc) | `ESTADO.md` |
| El plan paso-a-paso de un fix pendiente con plan propio | [`plans/`](plans/) (hoy: solo A-14) |
| El dictamen forense completo de una pasada (detalle por hallazgo) | [`archive/`](archive/) — `V1_`/`V2_`/`V3_`/`V4_TODO_2daEntrega.md` |
| Cómo se planificó un fix ya cerrado | [`archive/plans-closed/`](archive/plans-closed/) (prefijo de versión) |
| Análisis meta (inventario, re-verificación) | [`archive/V3_inventario.md`](archive/V3_inventario.md), [`archive/V2_reverificacion-vs-codigo-actual.md`](archive/V2_reverificacion-vs-codigo-actual.md) |
| Cómo escribir/leer una auditoría (formato canónico) | [`../AUDIT_GUIDE.md`](../AUDIT_GUIDE.md) |

> Las pasadas V1–V4 fueron **colapsadas**: los `raw-agent-outputs/` (dumps intermedios de los agentes) se eliminaron y los dictámenes de versión se movieron a `archive/`. Recuperables desde el historial de git si hicieran falta.
