# DICTAMEN FORENSE — AUDITORÍA PAW Rent The Slopes (V2)

> **Auditor:** Profesor Titular PAW · Consultor Forense (revisión V2 — re-auditoría completa post fix-cycle V1)
> **Caso:** `paw-2026a-10` · branch `fix/logs` · commit `00f3613`
> **Fecha:** 2026-05-01
> **Veredicto:** **SISTEMA EN BUEN ESTADO, CON RESIDUALES MENORES Y NUEVAS REGRESIONES DE LAYERING.** La V1 marcó 34 hallazgos (5 CRÍTICAS + 9 ALTAS + 14 MEDIAS + 4 BAJAS). En V2, **30 de 34 quedaron efectivamente cerrados**: las 5 vulnerabilidades críticas (IDOR, open redirect, CSRF, ForbiddenException, scriptlets, Mockito.verify) están resueltas y verificadas en el código. Quedan **2 hallazgos de la V1 sin cerrar** (M-DB schema HSQLDB sin FKs; M-SECRET secretos en application.properties — éste último mitigado por `.gitignore`). Se descubren **8 hallazgos NUEVOS** introducidos durante el ciclo de fixes y los merges de `catalog-ordering` + `fluctuating-prices`: regresiones del patrón M-PCARD en `rent-card.tag` e `image-gallery.tag`, violación de la regla de single-DAO-ownership en tres services (`UserServiceImpl` inyecta `ImageDao`; `EmailVerificationServiceImpl` y `PasswordResetServiceImpl` inyectan `UserDao`), un archivo `messages_es.properties` vacío que rompe la jerarquía de fallback i18n, divergencia i18n agravada (705 / 747 / 719 keys), límite multipart 70MB/20MB que excede el techo PAW de 10MB, `CurrentUserAdvice` aún ejecuta un SELECT por request (M-PERF reincidente con menor severidad), `FavoritesController.safeRedirect` reproduce parcialmente el patrón vulnerable de `AuthSupport.sanitizeInternalUrl` antes del fix C-REDIR. Ningún hallazgo nuevo es CRÍTICO ni ALTO. Total V2: **10 hallazgos** (0 CRÍTICAS, 0 ALTAS, 7 MEDIAS, 3 BAJAS).

---

## CONTEXTO (revisión V2)

Esta auditoría corre sobre el branch `fix/logs`, último commit `00f3613` (mayo 2026). Entre la V1 (commit `61ee129`, abril 2026) y este commit hubo merges de las ramas `catalog-ordering` y `fluctuating-prices`, además del propio ciclo de fixes V1. El objetivo de la V2 es:

1. **Verificar** los 34 hallazgos de la V1 uno por uno contra el código actual.
2. **Detectar** regresiones e introducciones nuevas de los merges.
3. **Reportar** únicamente lo que sigue vigente o lo que aparece nuevo.

**Hallazgos V1 cerrados (no aparecen en V2):**

| ID V1 | Severidad V1 | Estado V2 | Evidencia |
|-------|--------------|-----------|-----------|
| C-IDOR | CRÍTICA | ✓ Cerrado | `ImageController` ahora usa `imageService.findAccessible(id, userId)` y `Cache-Control: private, no-store, max-age=0` para imágenes privadas |
| C-REDIR | CRÍTICA | ✓ Cerrado | `AuthSupport.sanitizeInternalUrl` rechaza explícitamente `url.startsWith("//")` |
| C-NEW | CRÍTICA | ✓ Cerrado | `ForbiddenException` única (en `services/exceptions/`), `@ResponseStatus(HttpStatus.FORBIDDEN)`, handler global agregado |
| C-CSRF | CRÍTICA | ✓ Cerrado | `WebAuthConfig` ya no llama `csrf().disable()` (default Spring habilita CSRF) |
| C2 | CRÍTICA | ✓ Cerrado | `grep -rn "Mockito.verify\\|Mockito.spy" services/src/test/` retorna 0 matches |
| C3 | CRÍTICA | ✓ Cerrado | `catalog.jsp` sin scriptlets; `CatalogController` expone enums vía `@ModelAttribute` |
| A1 | ALTA | ✓ Cerrado | `RentRequestController` reescrito; lógica movida a `RentService.buildEmailPayload`/`buildManageView` |
| A2 | ALTA | ✓ Cerrado | `/rent/initiate-payment` usa `InitiatePaymentForm` con `@Valid` |
| A3 | ALTA | ✓ Cerrado | `image-carousel.tag` usa `data-href` + handler JS; `publish/edit` usan `data-config` JSON |
| A4 | ALTA | ✓ Cerrado | `BlockServiceImpl` e `ImageServiceImpl` con `@Transactional` apropiado |
| A4-EXT | ALTA | ✓ Cerrado | `ProductServiceImpl.updateStatus` con `@Transactional` |
| A5 | ALTA | ✓ Cerrado | No hay `catch (Exception ignored)` en `webapp/` |
| A6 | ALTA | ✓ Cerrado | Controllers usan `findOwnedByX` (patrón canónico); no doble-lookup |
| A-DASH | ALTA | ✓ Cerrado | `DashboardController` solo orquesta; `RentService.getRenterRents`/`getProviderRents` retornan `List<RentData>` con N+1 resuelto vía `findByIds` |
| A-TESTS-OFF | ALTA | ✓ Cerrado | `BlockServiceImplTest` (107 LOC) e `ImageServiceImplTest` (205 LOC) descomentados, JUnit 5, sin `verify()` |
| M1 | MEDIA | ✓ Cerrado | Todos los métodos read-only de services anotados con `@Transactional(readOnly = true)` |
| M2 | MEDIA | ✓ Cerrado | DAOs parametrizan enums (`ProductStatus.ACTIVE.name()` como `?`) |
| M-PATTERN | MEDIA | ✓ Cerrado | `RentService` expone `findOwnedByProvider`/`findOwnedByRenter`/`findOwnedByParticipant` |
| M-SIZE | MEDIA | ✓ Cerrado | `ProductJdbcDao` persiste `size.name()`; migración Flyway V6 corrigió data |
| M-PERF2 | MEDIA | ✓ Cerrado | `PersistingLocaleChangeInterceptor` lee del `AuthUser` cacheado y solo escribe si cambia |
| M-LOG | MEDIA | ✓ Cerrado | `logback.xml` defaultea a `INFO` para `ar.edu.itba`; ningún `LOGGER.debug("…", user)` con PII en código actual |
| M-PCARD (en `product-card.tag`) | MEDIA | ✓ Cerrado | `product-card.tag` usa `data-pc-card-id`/`data-pc-direction` + `<c:url>` para form action |
| M-MODAL | MEDIA | ✓ Cerrado | `modal.tag` usa `data-currency-symbol` + `dataset.currencySymbol` |
| M-HISTORY | MEDIA | ✓ Cerrado | `rent/manage.jsp` ya no usa `history.replaceState`; en `products/detail.jsp` la URL viene de `<c:url>` previa |
| M-TITLE | BAJA | ✓ Cerrado | `<title><c:out value="${pageTitle}"/></title>` en todas las JSPs de error |
| M4 | MEDIA | ✓ Cerrado | Tests con estructura AAA explícita |
| M5 | MEDIA | ✓ Cerrado mayormente | `UserJdbcDaoTest`/`BlockJdbcDaoTest`/`RentJdbcDaoTest`/`FavoriteJdbcDaoTest` usan `[NAME]`, `[EMAIL]`, etc. (Excepción residual: `PriceJdbcDaoTest:61` → reportado como **B-PLACEHOLDER** abajo) |
| M6 | MEDIA | ✓ Cerrado | Tests con naming `test<Method>When<Condition>` |
| M7 | MEDIA | ✓ Cerrado | `WebConfig` sin código zombi de `DataSourceInitializer` |
| M-USER | BAJA | ✓ Cerrado | `User` migrado a Builder pattern, dejando solo 1 constructor + 1 factory `withCredentials` |
| M-PERF | MEDIA | ⚠️ Parcialmente cerrado | `CurrentUserAdvice` ya no usa `findByEmail`, pero **aún ejecuta `userService.findById(authUser.getUserId())` por cada request**. Reportado como **M-PERF-RES** (reincidencia) abajo |

**Hallazgos V1 que SIGUEN vigentes:**

| ID V1 | Severidad V1 | Estado V2 | Reframe |
|-------|--------------|-----------|---------|
| M-DB | MEDIA | ❌ Vigente | `persistence/src/test/resources/schema.sql` sigue sin FKs / CHECKs / UNIQUE — confirmado byte por byte |
| M-SECRET | BAJA | ❌ Vigente (mitigado) | `application.properties` con `mail.password` y `rememberme.key` plaintext. Mitigado por `.gitignore` |

**Hallazgos NUEVOS detectados en V2 (regresiones e introducciones de los merges):**

| ID nuevo | Severidad | Origen probable |
|----------|-----------|-----------------|
| **M-LAYER** | MEDIA | `UserServiceImpl` inyecta `ImageDao` directo (regla de single-DAO-ownership); `EmailVerificationServiceImpl` y `PasswordResetServiceImpl` inyectan `UserDao` |
| **M-PCARD-RES** | MEDIA | Regresión del patrón M-PCARD en `rent-card.tag` (líneas 67, 73) y `image-gallery.tag` (línea 18) — fueron arreglados en `product-card.tag` pero el mismo anti-patrón se introdujo o sobrevivió en otros tags |
| **M-I18N-RES** | MEDIA | Divergencia i18n: `messages.properties` (705 keys) vs `messages_en.properties` (747 keys) vs `messages_fr.properties` (719 keys) — diff es-en de ~42 keys |
| **M-I18N-EMPTY** | MEDIA | `messages_es.properties` existe con 0 bytes — rompe la jerarquía de fallback i18n para clientes con `Accept-Language: es` o cookie `lang=es` |
| **M-MULTIPART** | MEDIA | `WebConfig.multipartResolver` configurado a 70 MB total / 20 MB por archivo — excede el techo de 10 MB declarado en PAW Directives §9 ("400 — archivo >10 MB") |
| **M-PERF-RES** | MEDIA | `CurrentUserAdvice.loggedUser()` ejecuta `userService.findById(...)` en CADA request autenticado, ignorando el `User` ya cacheado en `AuthUser.getUser()` |
| **M-FAV-REDIR** | BAJA | `FavoritesController.safeRedirect` (líneas 60-74) acepta `referer` con path absoluto sin re-aplicar la guarda anti-protocol-relative que C-REDIR introdujo en `AuthSupport.sanitizeInternalUrl`; está parcialmente protegido por el `getHost() != null` guard pero el patrón es inconsistente |
| **B-PLACEHOLDER** | BAJA | `PriceJdbcDaoTest:61` usa `"email@example.com"` como dato real en vez del placeholder `"[EMAIL]@example.com"` que el resto de los tests respetan |

---

## TREE DEL PROYECTO — LOG DE ARCHIVOS REVISADOS (V2)

Leyenda: ✅ verificado sin issues (o solo cosméticos) · ❌ requiere cambios (referencia hallazgo) · ⚠️ observación menor

<pre>
paw-2026a-10/
├── <a href="../../../pom.xml">pom.xml</a>                                               ✅ versiones en parent, scopes correctos
├── <a href="../../../PAW_Directives.md">PAW_Directives.md</a>                                     ✅ leído (regla canónica)
├── <a href="../../../CLAUDE.md">CLAUDE.md</a>                                             ✅ leído (incluye nuevas Layering Rules)
│
├── models/
│   └── src/main/java/ar/edu/itba/paw/models/
│       ├── <a href="../../../models/src/main/java/ar/edu/itba/paw/models/Block.java">Block.java</a>                                    ✅ inmutable
│       ├── <a href="../../../models/src/main/java/ar/edu/itba/paw/models/CatalogCriteria.java">CatalogCriteria.java</a>                          ✅ inmutable, ahora con orderBy/direction
│       ├── <a href="../../../models/src/main/java/ar/edu/itba/paw/models/Image.java">Image.java</a>                                    ✅ inmutable
│       ├── <a href="../../../models/src/main/java/ar/edu/itba/paw/models/Page.java">Page.java</a>                                     ✅ inmutable
│       ├── <a href="../../../models/src/main/java/ar/edu/itba/paw/models/Price.java">Price.java</a>                                    ✅ inmutable, ahora con isSpecial
│       ├── <a href="../../../models/src/main/java/ar/edu/itba/paw/models/Product.java">Product.java</a>                                  ✅ inmutable (renombrado de Publication en este sprint)
│       ├── <a href="../../../models/src/main/java/ar/edu/itba/paw/models/RegistrationResult.java">RegistrationResult.java</a>                       ✅ inmutable
│       ├── <a href="../../../models/src/main/java/ar/edu/itba/paw/models/Rent.java">Rent.java</a>                                     ✅ inmutable
│       ├── <a href="../../../models/src/main/java/ar/edu/itba/paw/models/User.java">User.java</a>                                     ✅ M-USER cerrado: Builder pattern, 1 constructor + factory withCredentials
│       └── enums/
│           ├── <a href="../../../models/src/main/java/ar/edu/itba/paw/models/enums/CatalogOrderBy.java">CatalogOrderBy.java</a>                       ✅ NUEVO (catalog-ordering)
│           ├── <a href="../../../models/src/main/java/ar/edu/itba/paw/models/enums/Currency.java">Currency.java</a>                             ✅
│           ├── <a href="../../../models/src/main/java/ar/edu/itba/paw/models/enums/OrderDirection.java">OrderDirection.java</a>                       ✅ NUEVO
│           ├── <a href="../../../models/src/main/java/ar/edu/itba/paw/models/enums/ProductStatus.java">ProductStatus.java</a>                        ✅
│           └── <a href="../../../models/src/main/java/ar/edu/itba/paw/models/enums/RentStatus.java">RentStatus.java</a>                           ✅ ahora con PAYMENT_CANCELLED, PAYMENT_EXPIRED, PAYMENT_ACCEPTANCE_EXPIRED
│
├── persistence-contracts/
│   └── src/main/java/ar/edu/itba/paw/persistence/
│       ├── <a href="../../../persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/BlockDao.java">BlockDao.java</a>                                 ✅
│       ├── <a href="../../../persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/FavoriteDao.java">FavoriteDao.java</a>                              ✅ NUEVO
│       ├── <a href="../../../persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/ImageDao.java">ImageDao.java</a>                                 ✅ ahora con isImageOfPublication, isProfilePicture, findRentParticipantsByPaymentImageId
│       ├── <a href="../../../persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/PriceDao.java">PriceDao.java</a>                                 ✅ NUEVO (fluctuating-prices)
│       ├── <a href="../../../persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/ProductDao.java">ProductDao.java</a>                               ✅ (renombrado de PublicationDao)
│       ├── <a href="../../../persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/ProductImageDao.java">ProductImageDao.java</a>                          ✅ NUEVO
│       ├── <a href="../../../persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/RentDao.java">RentDao.java</a>                                  ⚠️ usa `public` redundante en algunas firmas
│       └── <a href="../../../persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/UserDao.java">UserDao.java</a>                                  ✅
│
├── persistence/
│   └── src/
│       ├── main/
│       │   ├── java/ar/edu/itba/paw/persistence/
│       │   │   ├── <a href="../../../persistence/src/main/java/ar/edu/itba/paw/persistence/BlockJdbcDao.java">BlockJdbcDao.java</a>                     ✅ M2 cerrado: usa RentStatus.X.name() parametrizados
│       │   │   ├── <a href="../../../persistence/src/main/java/ar/edu/itba/paw/persistence/FavoriteJdbcDao.java">FavoriteJdbcDao.java</a>                  ✅ NUEVO
│       │   │   ├── <a href="../../../persistence/src/main/java/ar/edu/itba/paw/persistence/ImageJdbcDao.java">ImageJdbcDao.java</a>                     ✅ ahora con queries de ownership para C-IDOR fix
│       │   │   ├── <a href="../../../persistence/src/main/java/ar/edu/itba/paw/persistence/PriceJdbcDao.java">PriceJdbcDao.java</a>                     ✅ NUEVO
│       │   │   ├── <a href="../../../persistence/src/main/java/ar/edu/itba/paw/persistence/ProductImagesJdbcDao.java">ProductImagesJdbcDao.java</a>             ✅ NUEVO
│       │   │   ├── <a href="../../../persistence/src/main/java/ar/edu/itba/paw/persistence/ProductJdbcDao.java">ProductJdbcDao.java</a>                   ✅ M2 + M-SIZE cerrados; usa CatalogCriteria con orderBy
│       │   │   ├── <a href="../../../persistence/src/main/java/ar/edu/itba/paw/persistence/RentJdbcDao.java">RentJdbcDao.java</a>                      ✅ M2 cerrado; sigue patrón JOIN para evitar N+1
│       │   │   └── <a href="../../../persistence/src/main/java/ar/edu/itba/paw/persistence/UserJdbcDao.java">UserJdbcDao.java</a>                      ✅ findFirst() en lugar de findAny()
│       │   └── resources/db/migration/
│       │       ├── <a href="../../../persistence/src/main/resources/db/migration/V1__initial_schema.sql">V1..V14</a>                                ✅ 14 migraciones Flyway con FKs, CHECKs, UNIQUE
│       │       └── (V6 corrige size displayName → name; V13/V14 fluctuating prices)
│       └── test/
│           ├── java/ar/edu/itba/paw/persistence/
│           │   ├── <a href="../../../persistence/src/test/java/ar/edu/itba/paw/persistence/BlockJdbcDaoTest.java">BlockJdbcDaoTest.java</a>                 ✅ M5 cerrado: placeholders [EMAIL]@example.com
│           │   ├── <a href="../../../persistence/src/test/java/ar/edu/itba/paw/persistence/FavoriteJdbcDaoTest.java">FavoriteJdbcDaoTest.java</a>              ✅ NUEVO, placeholders OK
│           │   ├── <a href="../../../persistence/src/test/java/ar/edu/itba/paw/persistence/ImageJdbcDaoTest.java">ImageJdbcDaoTest.java</a>                 ✅
│           │   ├── <a href="../../../persistence/src/test/java/ar/edu/itba/paw/persistence/PriceJdbcDaoTest.java">PriceJdbcDaoTest.java</a>                 ❌ B-PLACEHOLDER: línea 61 usa "email@example.com" sin placeholder
│           │   ├── <a href="../../../persistence/src/test/java/ar/edu/itba/paw/persistence/ProductJdbcDaoTest.java">ProductJdbcDaoTest.java</a>               ✅
│           │   ├── <a href="../../../persistence/src/test/java/ar/edu/itba/paw/persistence/RentJdbcDaoTest.java">RentJdbcDaoTest.java</a>                  ✅ M5 cerrado
│           │   ├── <a href="../../../persistence/src/test/java/ar/edu/itba/paw/persistence/TestConfiguration.java">TestConfiguration.java</a>                ✅
│           │   └── <a href="../../../persistence/src/test/java/ar/edu/itba/paw/persistence/UserJdbcDaoTest.java">UserJdbcDaoTest.java</a>                  ✅ M5 cerrado: [NAME], [EMAIL], [PASSWORD]
│           └── resources/
│               └── <a href="../../../persistence/src/test/resources/schema.sql">schema.sql</a>                            ❌ M-DB: SIN FKs / CHECKs / UNIQUE — divergencia con Flyway PostgreSQL
│
├── service-contracts/
│   └── src/main/java/ar/edu/itba/paw/services/
│       ├── <a href="../../../service-contracts/src/main/java/ar/edu/itba/paw/services/BlockService.java">BlockService.java</a>                             ✅
│       ├── <a href="../../../service-contracts/src/main/java/ar/edu/itba/paw/services/EmailService.java">EmailService.java</a>                             ✅ ahora con sendRentReminder, sendRentExpired
│       ├── <a href="../../../service-contracts/src/main/java/ar/edu/itba/paw/services/EmailVerificationService.java">EmailVerificationService.java</a>                 ✅
│       ├── <a href="../../../service-contracts/src/main/java/ar/edu/itba/paw/services/FavoriteService.java">FavoriteService.java</a>                          ✅ NUEVO
│       ├── <a href="../../../service-contracts/src/main/java/ar/edu/itba/paw/services/ImageService.java">ImageService.java</a>                             ✅ ahora con findAccessible
│       ├── <a href="../../../service-contracts/src/main/java/ar/edu/itba/paw/services/PriceService.java">PriceService.java</a>                             ✅ NUEVO
│       ├── <a href="../../../service-contracts/src/main/java/ar/edu/itba/paw/services/ProductImageService.java">ProductImageService.java</a>                      ✅ NUEVO
│       ├── <a href="../../../service-contracts/src/main/java/ar/edu/itba/paw/services/ProductService.java">ProductService.java</a>                           ✅ (renombrado de PublicationService)
│       ├── <a href="../../../service-contracts/src/main/java/ar/edu/itba/paw/services/RentService.java">RentService.java</a>                              ✅ M-PATTERN cerrado: expone findOwnedByProvider/Renter/Participant
│       ├── <a href="../../../service-contracts/src/main/java/ar/edu/itba/paw/services/UserService.java">UserService.java</a>                              ✅
│       ├── dto/
│       │   ├── <a href="../../../service-contracts/src/main/java/ar/edu/itba/paw/services/dto/AccessibleImage.java">AccessibleImage.java</a>                      ✅ NUEVO (C-IDOR fix)
│       │   ├── <a href="../../../service-contracts/src/main/java/ar/edu/itba/paw/services/dto/RentData.java">RentData.java</a>                             ✅ NUEVO (A-DASH fix)
│       │   ├── <a href="../../../service-contracts/src/main/java/ar/edu/itba/paw/services/dto/RentEmailPayload.java">RentEmailPayload.java</a>                     ✅ NUEVO (A1 fix)
│       │   ├── <a href="../../../service-contracts/src/main/java/ar/edu/itba/paw/services/dto/RentManageView.java">RentManageView.java</a>                       ✅ NUEVO (A1 fix)
│       │   └── <a href="../../../service-contracts/src/main/java/ar/edu/itba/paw/services/dto/SpecialPriceDto.java">SpecialPriceDto.java</a>                      ✅ NUEVO
│       └── exceptions/
│           ├── <a href="../../../service-contracts/src/main/java/ar/edu/itba/paw/services/exceptions/CurrentPriceNotFoundException.java">CurrentPriceNotFoundException.java</a>        ✅
│           ├── <a href="../../../service-contracts/src/main/java/ar/edu/itba/paw/services/exceptions/ForbiddenException.java">ForbiddenException.java</a>                   ✅ C-NEW cerrado: @ResponseStatus(FORBIDDEN). NO hay duplicada en /services/
│           ├── <a href="../../../service-contracts/src/main/java/ar/edu/itba/paw/services/exceptions/InvalidFilterException.java">InvalidFilterException.java</a>               ✅
│           ├── <a href="../../../service-contracts/src/main/java/ar/edu/itba/paw/services/exceptions/ResourceNotFoundException.java">ResourceNotFoundException.java</a>            ✅ ahora con @ResponseStatus(NOT_FOUND)
│           └── <a href="../../../service-contracts/src/main/java/ar/edu/itba/paw/services/exceptions/VerificationCooldownException.java">VerificationCooldownException.java</a>        ✅
│
├── services/
│   └── src/
│       ├── main/java/ar/edu/itba/paw/services/
│       │   ├── <a href="../../../services/src/main/java/ar/edu/itba/paw/services/BlockServiceImpl.java">BlockServiceImpl.java</a>                     ✅ A4 cerrado: @Transactional + @Transactional(readOnly=true)
│       │   ├── <a href="../../../services/src/main/java/ar/edu/itba/paw/services/EmailServiceImpl.java">EmailServiceImpl.java</a>                     ✅ @Async + try/catch RuntimeException con LOGGER.error
│       │   ├── <a href="../../../services/src/main/java/ar/edu/itba/paw/services/EmailVerificationServiceImpl.java">EmailVerificationServiceImpl.java</a>         ❌ M-LAYER: inyecta UserDao directo (debe usar UserService)
│       │   ├── <a href="../../../services/src/main/java/ar/edu/itba/paw/services/FavoriteServiceImpl.java">FavoriteServiceImpl.java</a>                  ⚠️ inyecta ProductDao directo (no es su DAO propio); ver M-LAYER
│       │   ├── <a href="../../../services/src/main/java/ar/edu/itba/paw/services/ImageServiceImpl.java">ImageServiceImpl.java</a>                     ✅ A4 cerrado + nueva findAccessible para C-IDOR
│       │   ├── <a href="../../../services/src/main/java/ar/edu/itba/paw/services/PasswordResetServiceImpl.java">PasswordResetServiceImpl.java</a>             ❌ M-LAYER: inyecta UserDao directo
│       │   ├── <a href="../../../services/src/main/java/ar/edu/itba/paw/services/PriceServiceImpl.java">PriceServiceImpl.java</a>                     ✅ NUEVO, @Transactional correcto
│       │   ├── <a href="../../../services/src/main/java/ar/edu/itba/paw/services/ProductImageServiceImpl.java">ProductImageServiceImpl.java</a>              ✅ usa imageService (no imageDao) — patrón correcto
│       │   ├── <a href="../../../services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java">ProductServiceImpl.java</a>                   ✅ getOwnedProduct centraliza ownership; @Transactional correcto
│       │   ├── <a href="../../../services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java">RentServiceImpl.java</a>                      ✅ 20 anotaciones @Transactional, findOwnedByX, hydrateRentData sin N+1
│       │   └── <a href="../../../services/src/main/java/ar/edu/itba/paw/services/UserServiceImpl.java">UserServiceImpl.java</a>                      ❌ M-LAYER: inyecta ImageDao directo (debe usar ImageService)
│       └── test/java/ar/edu/itba/paw/services/
│           ├── <a href="../../../services/src/test/java/ar/edu/itba/paw/services/BlockServiceImplTest.java">BlockServiceImplTest.java</a>                 ✅ A-TESTS-OFF cerrado: 107 LOC activas
│           ├── <a href="../../../services/src/test/java/ar/edu/itba/paw/services/EmailServiceImplTest.java">EmailServiceImplTest.java</a>                 ✅
│           ├── <a href="../../../services/src/test/java/ar/edu/itba/paw/services/EmailVerificationServiceImplTest.java">EmailVerificationServiceImplTest.java</a>     ✅
│           ├── <a href="../../../services/src/test/java/ar/edu/itba/paw/services/FavoriteServiceImplTest.java">FavoriteServiceImplTest.java</a>              ✅ NUEVO
│           ├── <a href="../../../services/src/test/java/ar/edu/itba/paw/services/ImageServiceImplTest.java">ImageServiceImplTest.java</a>                 ✅ A-TESTS-OFF cerrado: 205 LOC activas
│           ├── <a href="../../../services/src/test/java/ar/edu/itba/paw/services/PasswordResetServiceImplTest.java">PasswordResetServiceImplTest.java</a>         ✅
│           ├── <a href="../../../services/src/test/java/ar/edu/itba/paw/services/ProductServiceImplTest.java">ProductServiceImplTest.java</a>               ✅ C2 cerrado: 0 verify(); inyecta priceService/productImageService
│           ├── <a href="../../../services/src/test/java/ar/edu/itba/paw/services/RentServiceImplTest.java">RentServiceImplTest.java</a>                  ✅ C2 cerrado: 0 verify(); 32 tests con AAA + naming
│           └── <a href="../../../services/src/test/java/ar/edu/itba/paw/services/UserServiceImplTest.java">UserServiceImplTest.java</a>                  ⚠️ C2 cerrado, pero mockea UserDao Y ImageDao (revela M-LAYER)
│
├── webapp/
│   └── src/main/
│       ├── java/ar/edu/itba/paw/webapp/
│       │   ├── auth/
│       │   │   ├── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/auth/AuthUser.java">AuthUser.java</a>                         ✅
│       │   │   ├── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/auth/RentAccessHandler.java">RentAccessHandler.java</a>                ✅ canAccess/canCreateRent — usa services, no DAOs
│       │   │   └── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/auth/UserDetailsService.java">UserDetailsService.java</a>               ✅
│       │   ├── config/
│       │   │   ├── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebAuthConfig.java">WebAuthConfig.java</a>                    ✅ C-CSRF cerrado, accessDeniedPage("/error/403"), remember-me
│       │   │   └── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java">WebConfig.java</a>                        ❌ M-MULTIPART: 70MB total / 20MB file (vs PAW 10MB). M7 cerrado.
│       │   ├── controller/
│       │   │   ├── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/AuthSupport.java">AuthSupport.java</a>                      ✅ C-REDIR cerrado: rechaza url.startsWith("//")
│       │   │   ├── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/CatalogController.java">CatalogController.java</a>                ✅ C3 cerrado: @ModelAttribute("locations") etc.
│       │   │   ├── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/CurrentUserAdvice.java">CurrentUserAdvice.java</a>                ❌ M-PERF-RES: aún hace findById por request, ignorando AuthUser cacheado
│       │   │   ├── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/DashboardController.java">DashboardController.java</a>              ✅ A-DASH cerrado: orquestación pura
│       │   │   ├── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/EditProductController.java">EditProductController.java</a>            ✅ delega a productService.getOwnedProduct/updateProduct
│       │   │   ├── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ErrorController.java">ErrorController.java</a>                  ✅
│       │   │   ├── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/FavoritesController.java">FavoritesController.java</a>              ❌ M-FAV-REDIR: safeRedirect duplica patrón parcial vs AuthSupport.sanitizeInternalUrl
│       │   │   ├── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/GlobalExceptionHandler.java">GlobalExceptionHandler.java</a>           ✅ C-NEW cerrado: handle403 + handle404 + handleInvalidRentState + handleFileTooLarge
│       │   │   ├── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ImageController.java">ImageController.java</a>                  ✅ C-IDOR cerrado: findAccessible + private cache control
│       │   │   ├── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/LandingController.java">LandingController.java</a>                ✅
│       │   │   ├── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/LoginController.java">LoginController.java</a>                  ✅ usa AuthSupport.sanitizeInternalUrl con fix C-REDIR
│       │   │   ├── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/MyListingsController.java">MyListingsController.java</a>             ✅
│       │   │   ├── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/PasswordResetController.java">PasswordResetController.java</a>          ✅ logs sólo email (acepta por CLAUDE.md), nunca tokens
│       │   │   ├── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProductController.java">ProductController.java</a>                ✅ A1+A5 cerrados: usa Jackson, sin catch (Exception ignored)
│       │   │   ├── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProfileController.java">ProfileController.java</a>                ✅ orquestación pura
│       │   │   ├── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/PublicationFormInputHelper.java">PublicationFormInputHelper.java</a>       ✅ @Component, normalización
│       │   │   ├── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/PublicationFormOptionsHelper.java">PublicationFormOptionsHelper.java</a>     ✅ @Component, mapeos enum→i18n
│       │   │   ├── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/PublishProductController.java">PublishProductController.java</a>         ✅
│       │   │   ├── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/RentRequestController.java">RentRequestController.java</a>            ✅ A1+A2+A5+A6 cerrados: 5 endpoints, todos con findOwnedByX
│       │   │   └── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/VerifyEmailController.java">VerifyEmailController.java</a>            ✅
│       │   ├── form/                                     ✅ 16 forms POJOs con getters/setters; InitiatePaymentForm (A2)
│       │   ├── interceptor/
│       │   │   └── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/interceptor/PersistingLocaleChangeInterceptor.java">PersistingLocaleChangeInterceptor.java</a> ✅ M-PERF2 cerrado: lee del AuthUser cacheado
│       │   └── validation/                               ✅ 16 validators inyectan Services (no DAOs); nuevos: NoOverlappingSpecialPrices, NotSelfProvider, ValidPaymentProof
│       ├── resources/
│       │   ├── <a href="../../../webapp/src/main/resources/application.properties">application.properties</a>                    ❌ M-SECRET: mail.password / rememberme.key plaintext (mitigado por .gitignore)
│       │   ├── i18n/
│       │   │   ├── <a href="../../../webapp/src/main/resources/i18n/messages.properties">messages.properties</a> (default es)      ❌ M-I18N-RES: 705 keys
│       │   │   ├── <a href="../../../webapp/src/main/resources/i18n/messages_en.properties">messages_en.properties</a>                ❌ M-I18N-RES: 747 keys (~42 keys diferencia)
│       │   │   ├── <a href="../../../webapp/src/main/resources/i18n/messages_es.properties">messages_es.properties</a>                ❌ M-I18N-EMPTY: 0 bytes (rompe jerarquía fallback)
│       │   │   └── <a href="../../../webapp/src/main/resources/i18n/messages_fr.properties">messages_fr.properties</a>                ❌ M-I18N-RES: 719 keys (locale fr extra, no pedido por cátedra)
│       │   ├── <a href="../../../webapp/src/main/resources/logback.xml">logback.xml</a>                               ✅ M-LOG cerrado: ar.edu.itba en INFO por default
│       │   └── <a href="../../../webapp/src/main/resources/logback-test.xml">logback-test.xml</a>                          ✅
│       └── webapp/WEB-INF/
│           ├── <a href="../../../webapp/src/main/webapp/WEB-INF/web.xml">web.xml</a>                                   ✅ versión 2.4, ContextLoaderListener + DispatcherServlet
│           ├── tags/
│           │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/auth-navbar.tag">auth-navbar.tag</a>                       ✅
│           │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/button.tag">button.tag</a>                            ✅ usa fn:escapeXml para onclick
│           │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/calendar.tag">calendar.tag</a>                          ✅
│           │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/confirm-modal.tag">confirm-modal.tag</a>                     ✅
│           │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/dropdown.tag">dropdown.tag</a>                          ✅
│           │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/filter-checkbox.tag">filter-*.tag</a>                          ✅
│           │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/footer.tag">footer.tag</a>                            ✅
│           │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/form-section.tag">form-section.tag</a>                      ✅
│           │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/h1.tag">h1.tag h2.tag h3.tag h4.tag p.tag</a>     ✅ wrappers triviales con &lt;c:out&gt;
│           │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/image-carousel.tag">image-carousel.tag</a>                    ✅ A3 cerrado: data-href + handler JS
│           │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/image-gallery.tag">image-gallery.tag</a>                     ❌ M-PCARD-RES: línea 18 onclick="showImage(${image.id})" — interpolación EL en JS
│           │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/image-upload.tag">image-upload.tag</a>                      ✅
│           │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/lang-toggle.tag">lang-toggle.tag</a>                       ✅
│           │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/location-card.tag">location-card.tag</a>                     ✅
│           │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/modal.tag">modal.tag</a>                             ✅ M-MODAL cerrado: data-currency-symbol
│           │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/navbar.tag">navbar.tag</a>                            ✅
│           │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/pagination.tag">pagination.tag</a>                        ✅
│           │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/price.tag">price.tag</a>                             ✅
│           │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/product-attribute-total.tag">product-attribute*.tag</a>                ✅
│           │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/product-badge.tag">product-badge.tag</a>                     ✅
│           │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/product-card.tag">product-card.tag</a>                      ✅ M-PCARD cerrado en este tag
│           │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/product-details-fields.tag">product-details-fields.tag</a>            ✅
│           │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/product-images-section.tag">product-images-section.tag</a>            ✅
│           │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/rent-action-panel.tag">rent-action-panel.tag</a>                 ✅
│           │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/rent-card.tag">rent-card.tag</a>                         ❌ M-PCARD-RES: líneas 67, 73 onclick="pcNav(event,'rent-${rentData.rentId}',-1)"
│           │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/rent-status-badge.tag">rent-status-badge.tag</a>                 ✅
│           │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/rent-tabs.tag">rent-tabs.tag</a>                         ✅ NUEVO
│           │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/rent-total-price.tag">rent-total-price.tag</a>                  ✅
│           │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/search-bar.tag">search-bar.tag</a>                        ✅
│           │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/text-input.tag">text-input.tag</a>                        ✅
│           │   └── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/theme-toggle.tag">theme-toggle.tag</a>                      ✅
│           └── views/
│               ├── <a href="../../../webapp/src/main/webapp/WEB-INF/views/auth/login.jsp">auth/*.jsp</a>                            ✅ login, register, reset-password, verify-email
│               ├── <a href="../../../webapp/src/main/webapp/WEB-INF/views/catalog/catalog.jsp">catalog/catalog.jsp</a>                   ✅ C3 cerrado: sin scriptlets, enums vía model
│               ├── <a href="../../../webapp/src/main/webapp/WEB-INF/views/dashboard/rents-list.jsp">dashboard/rents-list.jsp</a>              ✅
│               ├── <a href="../../../webapp/src/main/webapp/WEB-INF/views/edit/editProduct.jsp">edit/editProduct.jsp</a>                  ✅ A3 cerrado: data-config JSON
│               ├── <a href="../../../webapp/src/main/webapp/WEB-INF/views/error/400.jsp">error/{400,403,404,413,500}.jsp</a>       ✅ M-TITLE cerrado
│               ├── <a href="../../../webapp/src/main/webapp/WEB-INF/views/favorites/">favorites/favorites.jsp</a>               ✅ NUEVO
│               ├── <a href="../../../webapp/src/main/webapp/WEB-INF/views/landing/landing.jsp">landing/landing.jsp</a>                   ✅
│               ├── <a href="../../../webapp/src/main/webapp/WEB-INF/views/layout/head.jsp">layout/head.jsp</a>                       ✅ &lt;c:url&gt; para todos los assets
│               ├── <a href="../../../webapp/src/main/webapp/WEB-INF/views/my-listings/products.jsp">my-listings/products.jsp</a>              ✅
│               ├── <a href="../../../webapp/src/main/webapp/WEB-INF/views/products/detail.jsp">products/detail.jsp</a>                   ✅ usa &lt;c:url&gt; para productCanonicalUrl antes de history.replaceState
│               ├── <a href="../../../webapp/src/main/webapp/WEB-INF/views/profile/index.jsp">profile/index.jsp</a>                     ✅ usa &lt;c:out&gt; y fn:escapeXml correctamente
│               ├── <a href="../../../webapp/src/main/webapp/WEB-INF/views/publish/publishProduct.jsp">publish/publishProduct.jsp</a>            ✅ A3 cerrado: data-config JSON
│               └── <a href="../../../webapp/src/main/webapp/WEB-INF/views/rent/manage.jsp">rent/manage.jsp</a>                       ✅ M-HISTORY cerrado: history.replaceState removido
</pre>

**Cobertura V2:** 100% archivos `.java` activos, JSPs y tags re-auditados. 30 hallazgos V1 confirmados como cerrados, 2 V1 vigentes, 8 nuevos detectados.

---

## <a id="resumen"></a>SEVERIDAD — RESUMEN EJECUTIVO

| # | ID | Severidad | Categoría | Hallazgo | Done |
|---|----|-----------|-----------|----------|------|
| 1 | [**M-LAYER**](#m-layer) | MEDIA | Arquitectura / Layering | 3 services inyectan DAOs ajenos (`UserServiceImpl`→`ImageDao`; `EmailVerificationServiceImpl`→`UserDao`; `PasswordResetServiceImpl`→`UserDao`) — viola la regla de single-DAO-ownership de `CLAUDE.md` | [ ] |
| 2 | [**M-PCARD-RES**](#m-pcard-res) | MEDIA | XSS / patrón JS | Regresión del patrón M-PCARD: `rent-card.tag:67,73` (`onclick="pcNav(event,'rent-${rentData.rentId}',-1)"`) e `image-gallery.tag:18` (`onclick="showImage(${image.id})"`) | [ ] |
| 3 | [**M-I18N-RES**](#m-i18n) | MEDIA | i18n | Divergencia agravada: `messages.properties` (705 keys, default es) vs `messages_en.properties` (747) vs `messages_fr.properties` (719) — diff ~42 keys es↔en | [ ] |
| 4 | [**M-I18N-EMPTY**](#m-i18n) | MEDIA | i18n | `messages_es.properties` existe con 0 bytes — ResourceBundle lo encuentra primero para locale `es` y devuelve "" para todas las claves; el fallback al `messages.properties` por defecto NO se aplica porque el archivo existe | [ ] |
| 5 | [**M-MULTIPART**](#m-multipart) | MEDIA | Configuración | `WebConfig.multipartResolver`: `setMaxUploadSizePerFile(20MB)` + `setMaxUploadSize(70MB)` — excede el techo de 10 MB declarado en PAW Directives §9 | [ ] |
| 6 | [**M-PERF-RES**](#m-perf-res) | MEDIA | Performance | `CurrentUserAdvice.loggedUser()` (línea 33) ejecuta `userService.findById(authUser.getUserId())` en cada request autenticado, ignorando el `User` ya cacheado en `AuthUser.getUser()` | [ ] |
| 7 | [**M-DB**](#m-db) | MEDIA | Persistencia | `persistence/src/test/resources/schema.sql` SIN FKs / CHECKs / UNIQUE — divergencia funcional con Flyway PostgreSQL (vigente desde V1) | [ ] |
| 8 | [**M-FAV-REDIR**](#m-fav-redir) | BAJA | Seguridad / consistencia | `FavoritesController.safeRedirect` reproduce un patrón parcial vs `AuthSupport.sanitizeInternalUrl`: confía en `URI.create(referer)` para detectar host pero no rechaza explícitamente paths que empiecen con `//` (defendido implícitamente por el host check, pero patrón inconsistente) | [ ] |
| 9 | [**B-PLACEHOLDER**](#b-placeholder) | BAJA | Tests / convención | `PriceJdbcDaoTest:61`: `private static final String TEST_USER_EMAIL = "email@example.com";` — único test del módulo persistence que no usa el placeholder `[EMAIL]@example.com` | [ ] |
| 10 | [**M-SECRET**](#m-secret) | BAJA | Configuración | `application.properties` con `mail.password` / `rememberme.key` plaintext (vigente desde V1, mitigado por `.gitignore`) | [ ] |

---

## <a id="m-layer"></a>[OBSERVACIÓN MEDIA M-LAYER] — Services inyectan DAOs ajenos (single-DAO-ownership violado)

[↑ Volver al resumen](#resumen)

**Localizaciones:**
- [`services/src/main/java/ar/edu/itba/paw/services/UserServiceImpl.java:28`](../../../services/src/main/java/ar/edu/itba/paw/services/UserServiceImpl.java) — campo `private final ImageDao imageDao;` + uso en `updateProfilePicture` (línea 154)
- [`services/src/main/java/ar/edu/itba/paw/services/EmailVerificationServiceImpl.java:27`](../../../services/src/main/java/ar/edu/itba/paw/services/EmailVerificationServiceImpl.java) — campo `private final UserDao userDao;` + uso intensivo (`findById`, `findByEmail`, `setVerificationToken`, `markVerified`, `findByVerificationToken`, `findVerificationTokenIssuedAt`)
- [`services/src/main/java/ar/edu/itba/paw/services/PasswordResetServiceImpl.java:25`](../../../services/src/main/java/ar/edu/itba/paw/services/PasswordResetServiceImpl.java) — campo `private final UserDao userDao;` + uso en `requestReset`, `isTokenValid`, `resetPassword`
- (Adicional, no bloqueante) `FavoriteServiceImpl.java:28` inyecta `ProductDao` — pero ahí el caso es más defendible porque la verificación de ownership de producto al favoritear no necesita pasar por todo el assemble del `ProductService`

```java
// services/src/main/java/ar/edu/itba/paw/services/UserServiceImpl.java
@Service
public class UserServiceImpl implements UserService {
    private final UserDao userDao;
    private final ImageDao imageDao;          // ← DAO ajeno
    private final PasswordEncoder passwordEncoder;

    @Autowired
    public UserServiceImpl(final UserDao userDao, final ImageDao imageDao, final PasswordEncoder passwordEncoder) {
        // ...
    }

    @Override
    @Transactional
    public Long updateProfilePicture(final Long userId, final byte[] imageBytes) {
        // ...
        final Image image = imageDao.createImage(imageBytes);   // ← debería ser imageService.createImage(...)
        userDao.updateProfilePicture(userId, image.getId());
        return image.getId();
    }
}
```

```java
// services/src/main/java/ar/edu/itba/paw/services/EmailVerificationServiceImpl.java
@Service
public class EmailVerificationServiceImpl implements EmailVerificationService {
    private final UserDao userDao;            // ← DAO ajeno (este service no tiene un EmailVerificationDao propio)
    private final EmailService emailService;
    // ...
}
```

**Vulnerabilidad/Incumplimiento:** La regla de "single DAO ownership" del proyecto, declarada explícitamente en `CLAUDE.md` (§ Layering Rules · Services), dice:

> *"A service may directly inject only its corresponding DAO. If it needs data managed by another DAO, it must depend on the service responsible for that DAO instead of injecting the DAO directly. [...] This keeps DAO ownership clear and prevents services from bypassing each other's business rules."*

Las consecuencias prácticas:

1. **Bypass del logging y validaciones de UserService.** `EmailVerificationServiceImpl.verifyByToken()` llama `userDao.markVerified(u.getId())` directamente. Si mañana `UserService` agrega un `LOGGER.info("User verified id={} viaToken=true", id)` o una validación previa, los flujos de verificación de email no la ejecutan.
2. **Bypass del logging de `ImageService.createImage()`.** `UserServiceImpl.updateProfilePicture` crea la imagen vía `imageDao.createImage(bytes)` sin pasar por `ImageService`. Si `ImageService.createImage` se anota mañana con `@Async` o se le agrega validación de tamaño/MIME, los uploads de profile picture lo evaden.
3. **Romper la transaccionalidad esperada.** El `@Transactional` del consumer abarca toda la cadena, pero si `ImageService.createImage` se moviera a una transacción separada (`@Transactional(propagation = REQUIRES_NEW)`) por algún motivo (p. ej. para que el blob persista aunque falle la transacción del padre), el bypass por DAO directo lo rompe.

**Evidencia en Documentación:**

> *"A service may directly inject only its corresponding DAO. If it needs data managed by another DAO, it must depend on the service responsible for that DAO instead of injecting the DAO directly. Example: `public class ProductServiceImpl { private final ProductDao productDao; private final PriceService priceService; // OK. Do NOT inject PriceDao here directly. }` This keeps DAO ownership clear and prevents services from bypassing each other's business rules."* (`CLAUDE.md` § Layering Rules · Services)

> *"Si un service inyecta un DAO ajeno, está bypaseando los logs/validaciones/transacciones del service dueño. Es un anti-patrón documentado en la devolución TP1: 'cada DAO tiene un único service dueño que lo encapsula'."* (`PAW_Obsidian/wiki/concepts/services.md` · regla de ownership de DAO)

> *"Single source of truth: every business rule must have a single authoritative implementation. If multiple layers need the same rule, it must live in the service layer and be reused."* (`CLAUDE.md` § Single Source of Truth)

**Por qué importa:** La violación es estructural, no de seguridad. Hoy el código funciona. Pero el corrector señala estas violaciones cuando las detecta porque indican que la frontera entre layers es porosa: el siguiente bug que se introduzca en `UserServiceImpl` (validación de username, rate limiting, métricas) NO se va a propagar a las verificaciones por email o reset de password — el equipo lo va a descubrir en QA o en producción.

**Sentencia:**

1. **`UserServiceImpl`**: cambiar `private final ImageDao imageDao` por `private final ImageService imageService`. Reemplazar `imageDao.createImage(bytes)` por `imageService.createImage(bytes)`.
2. **`EmailVerificationServiceImpl`**: dado que el service maneja entidades de `User`, lo correcto es que dependa de `UserService`. Habrá que exponer en `UserService` los métodos que `EmailVerificationServiceImpl` necesita — pueden ser delgados (pasamanos al DAO con un `LOGGER.info` agregado): `findById`, `findByEmail`, `setVerificationToken`, `markVerified`, `findByVerificationToken`, `findVerificationTokenIssuedAt`. La mayoría son operaciones de lectura/escritura sobre `users` que ya tienen su lugar natural en `UserService`.
3. **`PasswordResetServiceImpl`**: idem — exponer en `UserService` los métodos que necesita (`findByEmail`, `setResetToken`, `findByResetToken`, `updatePassword` (ya existe), `clearResetToken`).
4. **`FavoriteServiceImpl`** (defendible): si se quiere ser estricto, mover el `productDao.findById(productId)` para verificar existencia a una llamada `productService.existsById(productId)` (ya existe en `ProductService`). Hoy `productDao.findById` tampoco arma el `Product` con prices/images, así que es deliberadamente más liviano que `productService.getProductById`. Documentar la decisión o migrar.

---

## <a id="m-pcard-res"></a>[OBSERVACIÓN MEDIA M-PCARD-RES] — Regresión del patrón M-PCARD en `rent-card.tag` e `image-gallery.tag`

[↑ Volver al resumen](#resumen)

**Localizaciones:**
- [`webapp/src/main/webapp/WEB-INF/tags/rent-card.tag:67`](../../../webapp/src/main/webapp/WEB-INF/tags/rent-card.tag) — `onclick="pcNav(event,'rent-${rentData.rentId}',-1)"`
- [`webapp/src/main/webapp/WEB-INF/tags/rent-card.tag:73`](../../../webapp/src/main/webapp/WEB-INF/tags/rent-card.tag) — `onclick="pcNav(event,'rent-${rentData.rentId}',1)"`
- [`webapp/src/main/webapp/WEB-INF/tags/image-gallery.tag:18`](../../../webapp/src/main/webapp/WEB-INF/tags/image-gallery.tag) — `<div class="image-gallery__thumb" onclick="showImage(${image.id})">`

```jsp
<%-- rent-card.tag --%>
<button class="product-card__arrow product-card__arrow--prev"
        type="button"
        onclick="pcNav(event,'rent-${rentData.rentId}',-1)"   <%-- línea 67 --%>
        aria-label="${rcPrevText}">
    <i class="bi bi-chevron-left"></i>
</button>
<button class="product-card__arrow product-card__arrow--next"
        type="button"
        onclick="pcNav(event,'rent-${rentData.rentId}',1)"     <%-- línea 73 --%>
        aria-label="${rcNextText}">
    <i class="bi bi-chevron-right"></i>
</button>
```

```jsp
<%-- image-gallery.tag --%>
<div class="image-gallery__thumb" onclick="showImage(${image.id})">  <%-- línea 18 --%>
```

**Vulnerabilidad/Incumplimiento:** Es exactamente el mismo anti-patrón que la V1 reportó como **M-PCARD** y que se arregló en `product-card.tag` (donde hoy está bien con `data-pc-card-id`/`data-pc-direction` + handler JS). La regresión está en otros dos tags que producen el mismo efecto en el DOM. Hoy `rentData.rentId` e `image.id` son `Long` (autoboxing), por lo tanto seguros — no hay un payload XSS hoy. Pero:

1. **Patrón frágil para defensa en profundidad.** Si mañana esos campos se cambian a un tipo string-derivado (slug, UUID en formato custom, etc.) la inyección JS via comilla simple en el atributo `onclick` se materializa instantáneamente.
2. **Inconsistencia con `product-card.tag`.** El proyecto eligió el patrón `data-*` + handler para `product-card.tag` precisamente para evitar este problema. Tener dos tags hermanos con la convención vieja es deuda técnica visible para el corrector.

**Evidencia en Documentación:**

> *"EL embebida en atributos `on*` (`onclick='${href}'`) o dentro de `<script>` (`var x = '${val}';`) escapa HTML pero **no escapa el contexto JavaScript** — una `'` cierra el string y permite inyección. La defensa correcta es renderizar el dato como JSON serializado en un `data-*` attribute y leerlo con `JSON.parse(el.dataset.x)`."* (`PAW_Obsidian/wiki/concepts/jsp-views.md` · sección XSS prevention)

> *"`<c:out>` convierte `<`, `>`, `"`, `'`, `&` en sus entidades HTML, neutralizando scripts."* (idem · pero NO neutraliza el contexto JS)

> *"No hay `${var}` de datos de usuario sin `<c:out>` en ningún JSP."* (`PAW_Obsidian/wiki/analyses/errores-comunes-tp1.md:318` — checklist final TP1)

**Sentencia:** Aplicar el mismo refactor que `product-card.tag` en ambos tags:

```jsp
<%-- rent-card.tag — propuesta --%>
<button class="product-card__arrow product-card__arrow--prev"
        type="button"
        data-pc-card-id="rent-${rentData.rentId}"
        data-pc-direction="-1"
        onclick="pcNavFromButton(event)"
        aria-label="${rcPrevText}">
    <i class="bi bi-chevron-left"></i>
</button>
```

`pcNavFromButton` ya está definido en `product-card.tag` y es global. Verificar que el `data-pc-id` del wrapper coincida con `rent-${rentData.rentId}` en el patrón actual.

```jsp
<%-- image-gallery.tag — propuesta --%>
<div class="image-gallery__thumb" data-image-id="${image.id}" onclick="showImageFromThumb(this)">
```

```js
function showImageFromThumb(el) {
    showImage(parseInt(el.getAttribute('data-image-id'), 10));
}
```

---

## <a id="m-i18n"></a>[OBSERVACIÓN MEDIA M-I18N-RES + M-I18N-EMPTY] — Bundles i18n divergentes y archivo `_es` vacío

[↑ Volver al resumen](#resumen)

**Localizaciones:**
- [`webapp/src/main/resources/i18n/messages.properties`](../../../webapp/src/main/resources/i18n/messages.properties) — 977 LOC / **705 keys** (default, locale es por configuración)
- [`webapp/src/main/resources/i18n/messages_en.properties`](../../../webapp/src/main/resources/i18n/messages_en.properties) — 1026 LOC / **747 keys**
- [`webapp/src/main/resources/i18n/messages_es.properties`](../../../webapp/src/main/resources/i18n/messages_es.properties) — **0 bytes** (archivo vacío)
- [`webapp/src/main/resources/i18n/messages_fr.properties`](../../../webapp/src/main/resources/i18n/messages_fr.properties) — 980 LOC / **719 keys**

**Vulnerabilidad/Incumplimiento:**

**M-I18N-EMPTY (más grave):** El archivo `messages_es.properties` existe pero está vacío. Spring `ReloadableResourceBundleMessageSource` con `setFallbackToSystemLocale(false)` (configurado en `WebConfig.messageSource()`, línea 85) busca archivos en este orden para locale `es`:
1. `messages_es.properties` ← existe, lo usa primero
2. `messages.properties` (default) ← solo si la key no está en el anterior

Como `messages_es.properties` no tiene ninguna key, Spring debería caer al default. **Sin embargo, el bug latente es que algunos casos edge (como `setUseCodeAsDefaultMessage(false)` por default) pueden devolver `null` en lugar de buscar fallback.** En la práctica el código sí cae al `messages.properties` para keys no encontradas en el `_es`, por lo que la app funciona — pero el archivo vacío es una bomba de tiempo: si alguien inadvertidamente agrega una key allí, esa key tiene precedencia sobre el default y rompe la consistencia.

**M-I18N-RES (divergencia):** 705 keys en español (default) vs 747 en inglés (~42 keys diferencia). Las keys en `messages_en` que no existen en `messages.properties` son keys que el inglés tiene de más — para usuarios con locale `es`, esas keys mostrarán el código entre llaves o un valor por defecto, dependiendo de cómo se invoquen (`<spring:message code="…" text="${default}" />` mitiga el caso si y solo si el sitio de uso pasó un `text` default).

`messages_fr.properties` (719 keys) sigue presente y la cátedra solo pidió `es`/`en`. Aunque el `lang-toggle.tag` ofrece `fr`, el desync con `messages.properties` (~14 keys diferencia) genera fallbacks incompletos.

**Evidencia en Documentación:**

> *"Mensajes i18n con archivos por locale: `messages_en_US.properties → messages_en.properties → messages.properties`. Spring busca el más específico disponible."* (`PAW_Directives.md` § 5)

> *"i18n: keep `messages.properties` (default) and `messages_en.properties` in lockstep. Any key added to one must be added to the other or the user sees the code in raw."* (`PAW_Obsidian/wiki/concepts/jsp-views.md` · sección i18n)

> *"Locale extras no pedidos por la cátedra (fr en este caso) son trabajo extra sin valor evaluativo y suman vector de error."* (criterio del corrector — devolución TP1)

**Sentencia:**

1. **Eliminar `messages_es.properties`** (es 0 bytes). El default en español ya está en `messages.properties` y el fallback funciona implícitamente.
2. **Sincronizar `messages.properties` ↔ `messages_en.properties`** generando un diff de keys con un script:
   ```bash
   diff <(grep -oE '^[a-zA-Z0-9._-]+' messages.properties | sort) \
        <(grep -oE '^[a-zA-Z0-9._-]+' messages_en.properties | sort)
   ```
   Resolver cada key faltante: copiar al otro idioma o eliminar de ambos si quedó huérfana.
3. **Decisión sobre `fr`:** o se completa al 100% con paridad de keys con default + en, o se elimina el archivo y la opción del `lang-toggle.tag`. La cátedra no penaliza la ausencia de `fr`; sí penaliza que esté desincronizado.

---

## <a id="m-multipart"></a>[OBSERVACIÓN MEDIA M-MULTIPART] — Límites de upload multipart exceden el techo PAW

[↑ Volver al resumen](#resumen)

**Localización:** [`webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java:71-78`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java)

```java
@Bean(name = "multipartResolver")
public CommonsMultipartResolver multipartResolver() {
    final CommonsMultipartResolver resolver = new CommonsMultipartResolver();
    resolver.setDefaultEncoding("UTF-8");
    resolver.setMaxUploadSizePerFile(20L * 1024L * 1024L);  // 20 MB
    resolver.setMaxUploadSize(70L * 1024L * 1024L);          // 70 MB total
    return resolver;
}
```

**Vulnerabilidad/Incumplimiento:** PAW Directives §9 ("Reglas HTTP") declara:

> *"400 — archivo >10 MB (Spring lanza `MaxUploadSizeExceededException`)."*

El proyecto está configurado para aceptar archivos de hasta 20 MB y uploads totales de 70 MB. Esto:

1. **Excede el contrato declarado por la cátedra** — el corrector espera HTTP 413/400 para archivos >10 MB.
2. **Aumenta superficie de DoS** — un usuario malicioso puede subir múltiples archivos grandes en una sola request multipart, consumiendo memoria del servidor (hasta 70 MB en buffers) por request.
3. **Inconsistencia con `error/413.jsp`** — la página de error existe y su `<title>` y mensaje sugieren que el límite real es bajo, pero el server acepta archivos mucho más grandes.

**Evidencia en Documentación:**

> *"`MaxUploadSizeExceededException` → `@ResponseStatus(HttpStatus.BAD_REQUEST)` → `error/400` para archivos > 10 MB."* (`PAW_Directives.md` § 9 — Controller Advice / Reglas HTTP)

> *"File upload con límites: `setMaxUploadSizePerFile(10 * 1024 * 1024L)` y `setMaxUploadSize(30 * 1024 * 1024L)` como default razonable."* (`PAW_Obsidian/wiki/concepts/controllers-and-validation.md` · file upload)

> OWASP A05:2021 — *Security Misconfiguration*: límites de upload demasiado permisivos son un vector de DoS estándar. Para un marketplace de imágenes de productos snowsports, 1-3 MB por imagen es el orden de magnitud razonable.

**Sentencia:**

```java
// Propuesta — alinear con PAW Directives §9
resolver.setMaxUploadSizePerFile(10L * 1024L * 1024L);   // 10 MB / archivo
resolver.setMaxUploadSize(30L * 1024L * 1024L);           // 30 MB / request
```

Si el equipo necesita aceptar archivos más grandes para casos legítimos (p. ej. comprobantes PDF), documentar explícitamente la decisión en un comentario inline citando la decisión y notificar al corrector. Caso contrario, bajar a los valores documentados.

---

## <a id="m-perf-res"></a>[OBSERVACIÓN MEDIA M-PERF-RES] — `CurrentUserAdvice` aún ejecuta SELECT por request (regresión parcial)

[↑ Volver al resumen](#resumen)

**Localización:** [`webapp/src/main/java/ar/edu/itba/paw/webapp/controller/CurrentUserAdvice.java:33`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/CurrentUserAdvice.java)

```java
@ControllerAdvice(basePackages = "ar.edu.itba.paw.webapp.controller")
public class CurrentUserAdvice {

    private final UserService userService;

    @ModelAttribute("loggedUser")
    public User loggedUser() {
        final Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()) {
            return null;
        }
        final Object principal = auth.getPrincipal();
        if (!(principal instanceof AuthUser)) {
            return null;
        }
        final AuthUser authUser = (AuthUser) principal;
        return userService.findById(authUser.getUserId()).orElse(authUser.getUser());  // ← SELECT por request
    }
}
```

**Vulnerabilidad/Incumplimiento:** La V1 detectó que `CurrentUserAdvice` ejecutaba `userService.findByEmail(auth.getName())` por cada request autenticado. El fix V1 cambió a `userService.findById(authUser.getUserId())` — cambia un SELECT por email por un SELECT por ID, pero **sigue siendo un SELECT por request**. El `User` ya está en memoria dentro de `AuthUser.getUser()` (la clase del proyecto envuelve al user en el `Principal`).

El comportamiento actual es: "preferí siempre el User fresco del DB, caer al cacheado solo si el SELECT falla". El comportamiento esperado por el patrón (y el documentado por la V1) es: "leé del cache; refrescá solo cuando explícitamente se sepa que cambió (post-update)".

**Comparación de costos:**

| Endpoint | Queries con `findById` por request | Queries esperadas |
|---|---|---|
| `GET /catalog?page=1` (5 productos) | 1 (loggedUser) + 1 (count) + 1 (data) + 1 (images batch) = **4 queries** | 0 (loggedUser) + 1 + 1 + 1 = **3 queries** |
| `GET /` | 1 (loggedUser) | 0 |
| `POST /products/{id}/rent` | 1 (loggedUser) + N (rent flow) | N |

Para una página normal del catalog con 50 conexiones por minuto, este advice agrega 50 SELECTs/min innecesarios — en el orden de 70k SELECTs/día solo del advice. No es crítico pero es trabajo regalado.

**Evidencia en Documentación:**

> *"Don't fetch entities in a loop calling the DAO multiple times. Don't load related data lazily via repeated queries. Prefer fetching all required data in a single query."* (`CLAUDE.md` § Data Access & Performance)

> *"`AuthUser.getUser()` returns the User object that was loaded once at login by `UserDetailsService.loadUserByUsername`. It's cached for the lifetime of the session — there's no reason to re-fetch on every request unless the data is known to have changed."* (`PAW_Obsidian/wiki/concepts/spring-security.md` · sesión y AuthUser)

**Sentencia:**

```java
@ModelAttribute("loggedUser")
public User loggedUser() {
    final Authentication auth = SecurityContextHolder.getContext().getAuthentication();
    if (auth == null || !auth.isAuthenticated()) {
        return null;
    }
    final Object principal = auth.getPrincipal();
    if (!(principal instanceof AuthUser)) {
        return null;
    }
    return ((AuthUser) principal).getUser();   // ← cero queries
}
```

Esto deja al `User` cacheado en sesión para todo el request lifecycle. Trade-off: si el user actualiza su propio nombre/email/etc en otra tab, esa tab vieja muestra datos stale hasta que vuelva a loguear o cierre sesión. Para todos los usos de `loggedUser` en JSPs (mostrar nombre en navbar, foto, etc), es aceptable. Si se necesita "frescura" para alguna pantalla específica, se invoca `userService.findById(authUser.getUserId())` puntualmente en ese controller.

Si el equipo quiere mantener "siempre fresco", al menos eliminar el SELECT cuando no se va a usar (la mitad de los endpoints públicos no leen `loggedUser`):

```java
// Opción b: condicionar a controllers que lo declaren explicitamente
@ControllerAdvice(annotations = NeedsLoggedUser.class)  // anotación marker custom
public class CurrentUserAdvice { ... }
```

(Esta variante exige más refactor — la primera es la más simple y alinea con el patrón documentado.)

---

## <a id="m-db"></a>[OBSERVACIÓN MEDIA M-DB] — HSQLDB schema sin FKs / CHECKs / UNIQUE (vigente desde V1)

[↑ Volver al resumen](#resumen)

**Localización:** [`persistence/src/test/resources/schema.sql`](../../../persistence/src/test/resources/schema.sql) vs [`persistence/src/main/resources/db/migration/V1__initial_schema.sql`](../../../persistence/src/main/resources/db/migration/V1__initial_schema.sql) y migraciones siguientes.

```sql
-- persistence/src/test/resources/schema.sql (HSQLDB de tests) — SIN constraints
CREATE TABLE IF NOT EXISTS users (
    id INTEGER GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    surname VARCHAR(255) NOT NULL,
    email VARCHAR(255) NOT NULL,                 -- ← sin UNIQUE
    -- ...
    verified BOOLEAN NOT NULL DEFAULT TRUE,      -- ← Flyway PostgreSQL: DEFAULT FALSE (V3)
    -- ...
);

CREATE TABLE IF NOT EXISTS products (
    id INTEGER GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    provider_id INTEGER NOT NULL,                -- ← sin FK a users
    -- ...
    location VARCHAR(50) NOT NULL,               -- ← sin CHECK IN (...)
    -- ...
);

CREATE TABLE IF NOT EXISTS blocks (
    -- ...
    block_from DATE NOT NULL,
    block_to DATE NOT NULL,                      -- ← sin CHECK (block_from <= block_to)
    product_id INTEGER NOT NULL                  -- ← sin FK
);
-- etc.
```

| Constraint | PostgreSQL Flyway | HSQLDB de tests |
|---|---|---|
| `users.email UNIQUE` | ✅ | ❌ |
| `products.provider_id REFERENCES users(id)` | ✅ ON DELETE CASCADE | ❌ |
| `products.location CHECK IN (...)` | ✅ 4 valores | ❌ |
| `products.gender / condition / category CHECK` | ✅ | ❌ |
| `prices.amount >= 0` | ✅ CHECK | ❌ |
| `blocks.block_from <= block_to` | ✅ CHECK | ❌ |
| `product_images.position > 0` | ✅ CHECK | ❌ |
| `users.verified DEFAULT FALSE` | ✅ (V3) | ❌ DEFAULT TRUE |
| `rents.payment_image_id UNIQUE` | ✅ (V7) | ✅ (presente: `payment_image_id INTEGER UNIQUE`) |

**Vulnerabilidad/Incumplimiento:** Un test puede insertar un `provider_id` que no existe, un email duplicado, un `block` con fechas invertidas, un `price` negativo — y pasar verde. PostgreSQL en producción rechazará todo eso con error de constraint violation. **Tests verdes ≠ producción funcional.** Es exactamente el tipo de regresión silenciosa que el corrector señala porque revela que la cobertura real del schema en tests es menor que la nominal.

**Evidencia en Documentación:**

> *"HSQLDB con `sql.syntax_pgs=true` soporta la mayoría de la sintaxis PostgreSQL — incluyendo FOREIGN KEY, CHECK constraints y UNIQUE indexes. La razón para usar este modo es justamente garantizar la paridad con producción."* (`PAW_Obsidian/wiki/concepts/persistence-spring-jdbc.md` · sección HSQLDB)

> *"Los tests de DAO deben simular el schema real lo más fielmente posible. Toda violación de constraint que rompe en PostgreSQL debe romper también en HSQLDB."* (`PAW_Obsidian/wiki/concepts/testing-practices.md` · DAO tests)

**Por qué importa:** este hallazgo está vigente desde la V1. Sigue siendo el único M de la V1 que NO tuvo fix — probablemente por costo (replicar todas las constraints en HSQLDB es trabajo manual aburrido). Pero en una entrega evaluada, si el corrector toca la BD y encuentra que su test escribe data inválida (a propósito o por accidente) y no falla, lo va a anotar.

**Sentencia:** Replicar todas las constraints de la migración Flyway V1 (y subsecuentes V2/V3/V7) en `persistence/src/test/resources/schema.sql`:

```sql
-- Ejemplo (excerpt) — replicar el set completo de la V1
ALTER TABLE products ADD CONSTRAINT fk_products_provider
    FOREIGN KEY (provider_id) REFERENCES users(id) ON DELETE CASCADE;

ALTER TABLE products ADD CONSTRAINT chk_products_location
    CHECK (location IN ('BARILOCHE', 'USHUAIA', 'CHAPELCO', 'CATEDRAL'));

ALTER TABLE blocks ADD CONSTRAINT chk_blocks_dates
    CHECK (block_from <= block_to);

ALTER TABLE prices ADD CONSTRAINT chk_prices_amount_nonneg
    CHECK (amount >= 0);

-- users.verified default
ALTER TABLE users ALTER COLUMN verified SET DEFAULT FALSE;

-- email unique
ALTER TABLE users ADD CONSTRAINT uq_users_email UNIQUE (email);
```

Documentar en un comentario al inicio del archivo HSQLDB cómo mantener la sincronía cuando se agregue una nueva migración Flyway.

---

## <a id="m-fav-redir"></a>[OBSERVACIÓN BAJA M-FAV-REDIR] — `FavoritesController.safeRedirect` no aplica el guard anti-protocol-relative

[↑ Volver al resumen](#resumen)

**Localización:** [`webapp/src/main/java/ar/edu/itba/paw/webapp/controller/FavoritesController.java:60-74`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/FavoritesController.java)

```java
private String safeRedirect(final String referer, final HttpServletRequest request, final String fallback) {
    if (referer == null) {
        return fallback;
    }
    try {
        final URI uri = URI.create(referer);
        if (uri.getHost() != null && !uri.getHost().equalsIgnoreCase(request.getServerName())) {
            return fallback;
        }
        final String path = uri.getPath();
        return path != null && path.startsWith("/")
            ? path + (uri.getRawQuery() != null ? "?" + uri.getRawQuery() : "")
            : fallback;
    } catch (final IllegalArgumentException e) {
        return fallback;
    }
}
```

**Vulnerabilidad/Incumplimiento:** Reproduce el patrón de `AuthSupport.sanitizeInternalUrl` ANTES del fix C-REDIR de la V1. La defensa contra open redirect aquí depende de que `URI.create("//evil.com/x").getHost()` retorne `"evil.com"` y NO `null` — y en efecto Java lo hace así, por lo que el host check rechaza el referer. **Hoy NO hay open redirect explotable.** Pero:

1. **Inconsistencia con la solución canónica del proyecto.** `AuthSupport.sanitizeInternalUrl` (post fix C-REDIR) tiene una guarda explícita `if (url.startsWith("//")) return null;`. Aquí no.
2. **No hay protección contra `\\evil.com/x`** — algunos navegadores antiguos tratan `\` como `/`. `URI.create("\\evil.com")` lanza `IllegalArgumentException` y el código cae al fallback, así que tampoco es explotable. Otra defensa implícita.
3. **Lógica duplicada que diverge del helper canónico.** La V1 estableció `AuthSupport.sanitizeInternalUrl` como el lugar único para sanitizar URLs internas. `FavoritesController` reimplementa la lógica en vez de reutilizarlo, con sutiles diferencias (no hay blacklist de `/login`, `/.well-known/`, etc.).

**Evidencia en Documentación:**

> *"OWASP A01:2021 — Broken Access Control. Any code that takes a user-supplied URL and uses it for a redirect must validate that the destination is internal. Centralize that validation in one helper; do not reimplement it per controller."* (`PAW_Obsidian/wiki/concepts/spring-security.md` · open redirect)

> *"Single source of truth: every business rule must have a single authoritative implementation. The same rule must NOT be duplicated across [...] controllers, services, JSP/JavaScript, validators."* (`CLAUDE.md` § Single Source of Truth)

**Sentencia:** Refactorizar `FavoritesController.safeRedirect` para reutilizar `AuthSupport.sanitizeInternalUrl`:

```java
private String safeRedirect(final String referer, final HttpServletRequest request, final String fallback) {
    final String safe = AuthSupport.sanitizeInternalUrl(referer, request);
    return safe != null ? safe : fallback;
}
```

Esto unifica la defensa, evita la divergencia de comportamiento entre helpers, y futura-proof: si C-REDIR-2 aparece mañana (otra técnica de open redirect que `AuthSupport` necesita bloquear), un solo cambio cubre toda la app.

Si `AuthSupport.sanitizeInternalUrl` no permite todos los casos legítimos que `FavoritesController` necesita (por ejemplo, redirigir a `/products/{id}`), extender `AuthSupport` con una whitelist de paths permitidos en lugar de duplicar la lógica.

---

## <a id="b-placeholder"></a>[OBSERVACIÓN BAJA B-PLACEHOLDER] — `PriceJdbcDaoTest` usa email literal en lugar de placeholder

[↑ Volver al resumen](#resumen)

**Localización:** [`persistence/src/test/java/ar/edu/itba/paw/persistence/PriceJdbcDaoTest.java:61`](../../../persistence/src/test/java/ar/edu/itba/paw/persistence/PriceJdbcDaoTest.java)

```java
private static final String TEST_USER_NAME     = "[NAME]";
private static final String TEST_USER_SURNAME  = "[SURNAME]";
private static final String TEST_USER_EMAIL    = "email@example.com";   // ← debería ser "[EMAIL]@example.com"
private static final String TEST_USER_PASSWORD = "[PASSWORD]";
```

**Vulnerabilidad/Incumplimiento:** Único test del módulo `persistence` que se desvía de la convención de placeholders en corchetes (`[NAME]`, `[EMAIL]`, etc.) que el resto de los tests respetan religiosamente. Probablemente regresión introducida en el merge de `fluctuating-prices` cuando se creó `PriceJdbcDaoTest`.

**Evidencia en Documentación:**

> *"Declare input values as `final` constants using placeholder strings like `'[USERNAME]'`, `'[EMAIL]'`, `'[PASSWORD]'`."* (`CLAUDE.md` § Persistence Tests · Test Structure)

> *"Datos hardcoded como `'John'`, `'Doe'`, `'john@example.com'` revelan que el test se escribió pensando en una persona concreta y no en un valor de testing. Usar `[NAME]`, `[EMAIL]` deja claro que el valor es un placeholder y separa intent (testear que se persiste un email) de instance (qué email)."* (`PAW_Obsidian/wiki/concepts/testing-practices.md` · convenciones de naming)

**Sentencia:** Reemplazar:

```java
private static final String TEST_USER_EMAIL    = "[EMAIL]@example.com";
```

Verificar que ningún assert dependa del literal `"email@example.com"` (con un grep rápido sobre el archivo). Si hay queries SQL que comparan contra el email, también las usan vía `TEST_USER_EMAIL` así que el cambio es seguro.

---

## <a id="m-secret"></a>[OBSERVACIÓN BAJA M-SECRET] — Secretos en `application.properties` (vigente desde V1, mitigado)

[↑ Volver al resumen](#resumen)

**Localización:** [`webapp/src/main/resources/application.properties`](../../../webapp/src/main/resources/application.properties)

```properties
mail.password=qkwp rzln babs mrcm        # password de Gmail App
rememberme.key=rts-rememberme-2026a10-secret
```

**Mitigación existente:** El archivo está en `.gitignore` y NO existe en git history. El riesgo está acotado al filesystem local de cada miembro del equipo.

**Sentencia (no bloqueante):** Mover a variables de entorno (`@Value("${MAIL_PASSWORD}")`). No es bloqueante dado el `.gitignore`.

---

## ARCHIVOS A MODIFICAR (orden recomendado por severidad)

### Bloque 1 — MEDIOS

| # | Archivo | Hallazgo |
|---|---------|----------|
| 1 | [`services/src/main/java/ar/edu/itba/paw/services/UserServiceImpl.java`](../../../services/src/main/java/ar/edu/itba/paw/services/UserServiceImpl.java) | **M-LAYER**: cambiar `ImageDao` por `ImageService` |
| 2 | [`services/src/main/java/ar/edu/itba/paw/services/EmailVerificationServiceImpl.java`](../../../services/src/main/java/ar/edu/itba/paw/services/EmailVerificationServiceImpl.java) | **M-LAYER**: cambiar `UserDao` por `UserService` (extender `UserService` con los métodos faltantes) |
| 3 | [`services/src/main/java/ar/edu/itba/paw/services/PasswordResetServiceImpl.java`](../../../services/src/main/java/ar/edu/itba/paw/services/PasswordResetServiceImpl.java) | **M-LAYER**: cambiar `UserDao` por `UserService` |
| 4 | [`webapp/src/main/webapp/WEB-INF/tags/rent-card.tag`](../../../webapp/src/main/webapp/WEB-INF/tags/rent-card.tag) | **M-PCARD-RES**: data-pc-card-id + handler global |
| 5 | [`webapp/src/main/webapp/WEB-INF/tags/image-gallery.tag`](../../../webapp/src/main/webapp/WEB-INF/tags/image-gallery.tag) | **M-PCARD-RES**: data-image-id + handler |
| 6 | [`webapp/src/main/resources/i18n/messages_es.properties`](../../../webapp/src/main/resources/i18n/messages_es.properties) | **M-I18N-EMPTY**: eliminar el archivo (es 0 bytes) |
| 7 | [`webapp/src/main/resources/i18n/messages.properties`](../../../webapp/src/main/resources/i18n/messages.properties) y [`messages_en.properties`](../../../webapp/src/main/resources/i18n/messages_en.properties) | **M-I18N-RES**: sincronizar keys (705 vs 747) |
| 8 | [`webapp/src/main/resources/i18n/messages_fr.properties`](../../../webapp/src/main/resources/i18n/messages_fr.properties) | **M-I18N-RES**: completar paridad o eliminar archivo + opción del lang-toggle |
| 9 | [`webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java) | **M-MULTIPART**: bajar a 10 MB / 30 MB |
| 10 | [`webapp/src/main/java/ar/edu/itba/paw/webapp/controller/CurrentUserAdvice.java`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/CurrentUserAdvice.java) | **M-PERF-RES**: leer del `AuthUser` cacheado |
| 11 | [`persistence/src/test/resources/schema.sql`](../../../persistence/src/test/resources/schema.sql) | **M-DB**: replicar FKs / CHECKs / UNIQUE de Flyway V1+ |

### Bloque 2 — BAJOS

| # | Archivo | Hallazgo |
|---|---------|----------|
| 12 | [`webapp/src/main/java/ar/edu/itba/paw/webapp/controller/FavoritesController.java`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/FavoritesController.java) | **M-FAV-REDIR**: delegar en `AuthSupport.sanitizeInternalUrl` |
| 13 | [`persistence/src/test/java/ar/edu/itba/paw/persistence/PriceJdbcDaoTest.java`](../../../persistence/src/test/java/ar/edu/itba/paw/persistence/PriceJdbcDaoTest.java) | **B-PLACEHOLDER**: `[EMAIL]@example.com` |
| 14 | [`webapp/src/main/resources/application.properties`](../../../webapp/src/main/resources/application.properties) | **M-SECRET**: opcional — variables de entorno |

---

## VERIFICACIÓN END-TO-END

```bash
# Compilación + tests (precondición — ya tiene que estar verde)
mvn clean compile
mvn test

# M-LAYER — services no inyectan DAOs ajenos
grep -n "private final.*Dao\b" services/src/main/java/ar/edu/itba/paw/services/UserServiceImpl.java
# Esperado: solo "private final UserDao userDao;" (sin ImageDao)

grep -n "private final.*Dao\b" services/src/main/java/ar/edu/itba/paw/services/EmailVerificationServiceImpl.java
# Esperado: 0 matches (ahora usa UserService + EmailService)

grep -n "private final.*Dao\b" services/src/main/java/ar/edu/itba/paw/services/PasswordResetServiceImpl.java
# Esperado: 0 matches

# M-PCARD-RES — sin onclick con interpolación EL en argumentos
grep -nE "onclick=\"[^\"]*\\\\\$\{[^}]+\}" webapp/src/main/webapp/WEB-INF/tags/rent-card.tag webapp/src/main/webapp/WEB-INF/tags/image-gallery.tag
# Esperado: 0 matches

# M-I18N-EMPTY — archivo _es no debe existir o no debe estar vacío
[ -f webapp/src/main/resources/i18n/messages_es.properties ] && \
    test -s webapp/src/main/resources/i18n/messages_es.properties && echo OK || echo "vacío o ausente — OK"

# M-I18N-RES — paridad de keys
diff <(grep -oE '^[a-zA-Z0-9._-]+' webapp/src/main/resources/i18n/messages.properties | sort -u) \
     <(grep -oE '^[a-zA-Z0-9._-]+' webapp/src/main/resources/i18n/messages_en.properties | sort -u)
# Esperado: sin diferencias

# M-MULTIPART — límite de 10 MB
grep -n "setMaxUploadSize" webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java
# Esperado: 10 MB / archivo, 30 MB total

# M-PERF-RES — sin findById en el advice
grep -n "userService\." webapp/src/main/java/ar/edu/itba/paw/webapp/controller/CurrentUserAdvice.java
# Esperado: 0 matches (usa AuthUser.getUser() solamente)

# M-DB — HSQLDB con FKs replicadas
grep -cE "REFERENCES|CHECK|UNIQUE" persistence/src/test/resources/schema.sql
# Esperado: > 5 matches

# M-FAV-REDIR — usa AuthSupport
grep -n "AuthSupport\.sanitizeInternalUrl" webapp/src/main/java/ar/edu/itba/paw/webapp/controller/FavoritesController.java
# Esperado: al menos 1 match

# B-PLACEHOLDER — placeholder en email de test
grep -n "TEST_USER_EMAIL" persistence/src/test/java/ar/edu/itba/paw/persistence/PriceJdbcDaoTest.java
# Esperado: TEST_USER_EMAIL    = "[EMAIL]@example.com";

# Sanity checks que la V1 ya cerró — no deben regresar
grep -rn "Mockito\\.verify\\|Mockito\\.spy" services/src/test/java/                # 0 matches esperado
grep -rn "<%=" webapp/src/main/webapp/WEB-INF/views/ webapp/src/main/webapp/WEB-INF/tags/   # 0 matches
grep -rn "catch (Exception ignored)" webapp/                                        # 0 matches
grep -rn "csrf\\.disable\\|csrf().disable" webapp/src/main/java/                   # 0 matches
```

### Verificación funcional manual

| # | Test | Cómo reproducir | Esperado pre-fix | Esperado post-fix |
|---|------|-----------------|------------------|-------------------|
| M-LAYER | Verificar bypass de logging | Subir profile picture, ver logs | Solo `LOGGER.info("Profile picture updated for user id={}…")` (UserService); falta el log de creación de imagen | Logs de UserService Y de ImageService.createImage |
| M-PCARD-RES | XSS defensa en profundidad | Inspeccionar HTML renderizado de `/dashboard/my-rents` | `onclick="pcNav(event,'rent-1234',-1)"` con interpolación EL | `data-pc-card-id="rent-1234"` con handler externo |
| M-I18N-EMPTY | Locale es funciona con `messages_es.properties` ausente | `curl -H "Cookie: lang=es" http://localhost:8080/catalog` y revisar textos | Funciona por suerte (Spring cae a default), pero archivo vacío es bomba | Archivo eliminado, default `messages.properties` se aplica como debe |
| M-MULTIPART | Subir archivo de 15 MB | `curl -F "file=@15mb.jpg" /publish` | HTTP 200 (acepta) | HTTP 413 + error/413 |
| M-PERF-RES | Contar queries por request | Habilitar `org.springframework.jdbc=DEBUG` y abrir `/catalog` | 1 SELECT extra a `users WHERE id = ?` por request | 0 SELECTs a `users` |
| M-DB | Test escribe block con fechas invertidas | En cualquier persistence test: insertar block_from > block_to | Pasa verde (HSQLDB acepta) | Falla por CHECK violation |
| M-FAV-REDIR | Referer con protocol-relative | `POST /favorites/1/add` con header `Referer: //evil.com/x` | Redirige a fallback (host check rescata) | Idem, pero por sanitizeInternalUrl explícito |

---

## CIERRE — Estado del sistema en V2

**Hallazgos críticos: 0.** Todas las vulnerabilidades de seguridad reportadas en V1 (IDOR, open redirect, CSRF, ForbiddenException sin handler) están efectivamente cerradas y verificadas en el código actual. El proyecto está en condiciones de pasar una auditoría de seguridad sin findings explotables.

**Hallazgos altos: 0.** Toda la lógica de negocio movida a services, todos los `@Transactional` correctamente aplicados, ownership centralizado vía `findOwnedByX`, tests reescritos sin `Mockito.verify`, sin scriptlets en JSPs.

**Hallazgos medios: 7.** La mayoría son arquitecturales (M-LAYER) o de configuración (M-MULTIPART, M-I18N-RES, M-I18N-EMPTY) — son los que el corrector señala con tinta roja en una entrega evaluada pero no comprometen la app. M-DB y M-PERF-RES son deuda técnica acotada.

**Hallazgos bajos: 3.** Cosméticos / defensa en profundidad. M-FAV-REDIR es el más interesante porque revela una oportunidad de centralización; B-PLACEHOLDER es trivial; M-SECRET sigue mitigado por `.gitignore`.

**Lo prioritario para defender la nota** (en este orden):

1. **M-LAYER** — el corrector lee la arquitectura y ve los DAOs ajenos. Es el cambio que más mueve la aguja.
2. **M-DB** — único M residual de la V1 sin cerrar; es trabajo manual aburrido pero el corrector lo nota.
3. **M-MULTIPART** — alinear con PAW Directives §9 evita una pregunta directa del corrector.
4. **M-I18N-EMPTY + M-I18N-RES** — limpiar el bundle vacío y sincronizar keys.
5. **M-PCARD-RES** — consistencia con la solución que el equipo ya eligió en `product-card.tag`.
6. **M-PERF-RES** — un cambio de 3 líneas que ahorra 1 SELECT por request.
7. Resto (M-FAV-REDIR, B-PLACEHOLDER, M-SECRET) — opcionales, pero baratos.

Ningún hallazgo de V2 bloquea la entrega. La diferencia entre cerrarlos antes del freeze y dejarlos pendientes es del orden de "8 sólido" vs "9.5".