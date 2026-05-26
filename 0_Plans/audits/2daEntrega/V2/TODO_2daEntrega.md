# DICTAMEN FORENSE — AUDITORÍA GENERAL PAW Rent The Slopes (2daEntrega V2)

> **Auditor:** General Audit (vertical + horizontal en paralelo, con pasada de cobertura V2.1)
> **Caso:** `paw-2026a-10` · branch `main` · commit `38f6d5f`
> **Fecha:** 2026-05-25
> **Metodología:** doble pasada paralela — 8 agentes verticales por feature (AUTH, CATALOG, PRODUCT MGMT, RENTS, REVIEWS, MODERATION, PROFILE & FAVORITES, STATS & HISTORY) + 8 agentes horizontales por capa (MODELS, PERSISTENCE, SERVICES, CONTROLLERS, VIEWS, INFRA, TESTING, I18N), seguidas de **una tercera pasada de cobertura webapp (V2.1)** con 4 agentes paralelos sobre los archivos no alcanzados (17 controllers/advices, 23 forms, 30 validators+anotaciones, 23 JSPs adicionales, 30+ tags, y los paquetes `webapp.auth/binding/dto/exception/util`). 16+4 agentes en paralelo, deduplicación cruzada, validación anti-alucinación re-leyendo el código antes de cada cita.
> **Veredicto:** **SISTEMA FUNCIONAL CON 7 HALLAZGOS BLOQUEANTES.** El branch `main` (post-merge `moderation`) introduce admin panel, sistema de reports, deactivation de usuarios, audit log y locations dinámicas. La feature está bien diseñada pero esconde **7 hallazgos CRÍTICOS**, todos confirmados leyendo el código: (1) **escalación de privilegios remota** — cualquiera que conozca el email invitado se auto-promueve a `ROLE_ADMIN` vía `/register`; (2) `hibernate.show_sql=true` cableado en `WebConfig`; (3) `@ResponseStatus` en exception types de `service-contracts` short-circuiteando `GlobalExceptionHandler`; (4) `services/pom.xml` dependiendo directamente de `persistence` (debería ser `persistence-contracts`); (5) tabla `reports` declarada **dos veces** en `test/schema.sql` (merge sin revisión); (6) productos de usuarios desactivados siguen siendo públicamente visibles porque el catálogo no filtra por `provider.enabled`; (7) `EmailServiceImpl` tiene 20 métodos `@Async` con `try/catch` apenas al `send()` interno, dejando SMTP failures silenciosos cuando `messages_*.properties` falta una key o el payload está malformado antes del send. **Total post-V2.1: 223 hallazgos consolidados — 7 CRÍTICOS · 72 ALTOS · 92 MEDIOS · 52 BAJOS · 5 descartados en validación (Apéndice A).** La pasada V2.1 cerró el hueco de cobertura en `webapp/` reportado durante la validación (ver sección [ADENDA — Cobertura webapp completa (V2.1)](#adenda) al final del documento).

---

## CONTEXTO Y METODOLOGÍA

Esta es una **auditoría completamente nueva** sobre el branch `main` (segunda entrega). La auditoría previa V1 (mismo `2daEntrega/V1/`) se usó **solo como referencia de formato** (estructura TREE, tabla, secciones). El contenido es 100% original y verificado contra el estado actual del código en commit `38f6d5f`.

**Pasada vertical (completada):** 8 agentes paralelos cubrieron cada feature de raíz a punta (model → DAO → service → controller → JSP/tags → forms → validators → tests). Cada agente leyó toda la cadena, corrió ~10 búsquedas dirigidas (grep) y produjo hallazgos con archivo:línea + justificación contra `docs/<archivo>.md` / `wiki/` / `PAW_Directives.md`.

**Pasada horizontal (completada):** 8 agentes paralelos cubrieron cada capa cross-feature, especialmente buscando patrones repetidos (≥ 3 archivos con el mismo issue).

**Deduplicación:** los hallazgos solapados entre vertical y horizontal se consolidaron en una sola entrada; los PATRONES horizontales con instancias verticales se mergearon como entradas únicas con tabla de instancias.

**Validación anti-alucinación:** todo hallazgo CRÍTICO se re-leyó con `Read` antes de incluirse — confirmé las líneas 196 de `WebConfig.java` (hibernate.show_sql), 6 de `ForbiddenException.java/ResourceNotFoundException.java` (`@ResponseStatus`), 44-55 de `UserJpaDao.java` (createInvitedAdmin stub), 213-244 de `UserServiceImpl.java` (registerOrLinkGuest auto-completa al admin invited y lo auto-verifica), 80-89 de `LoginController.java` (auto-login post-register), 201/240 de `test/schema.sql` (tabla `reports` doble), 42-48 de `services/pom.xml` (dep directa a `persistence`), 250-280 de `ProductJpaDao.java` (sin filtro por provider.enabled).

**Inventario revisado:** 276 `.java`, 78 `.jsp`/`.tag`, 27 `.css`, 5 `.js`, 30 migraciones Flyway (V1–V30), 4 bundles i18n, `logback.xml` + `logback-test.xml` ×3, `web.xml`, `pom.xml` raíz + 6 hijos.

---

## TREE DEL PROYECTO

Leyenda: ✅ verificado sin issues (o solo cosméticos) · ❌ requiere cambios (referencia hallazgo) · ⚠️ observación menor

<pre>
paw-2026a-10/
├── <a href="../../../../pom.xml">pom.xml</a>                                                       ✅ versiones centralizadas, scopes correctos
├── <a href="../../../../CLAUDE.md">CLAUDE.md</a>                                                     ✅
├── <a href="../../../../PAW_Directives.md">PAW_Directives.md</a>                                             ✅
├── <a href="../../../../.gitignore">.gitignore</a>                                                    ❌ <a href="#B2">B2</a> (laxo: falta *.iml, .vscode/, bin/, out/, webapp/logs/)
│
├── models/
│   ├── pom.xml                                                  ✅
│   └── src/main/java/ar/edu/itba/paw/models/
│       ├── <a href="../../../../models/src/main/java/ar/edu/itba/paw/models/AdminAction.java">AdminAction.java</a>                                        ⚠️ LocalDateTime.now() en constructor (testabilidad)
│       ├── <a href="../../../../models/src/main/java/ar/edu/itba/paw/models/Block.java">Block.java</a>                                              ✅
│       ├── <a href="../../../../models/src/main/java/ar/edu/itba/paw/models/BlockedDateRange.java">BlockedDateRange.java</a>                                   ✅ (DTO interno, usado por PausesController — ver <a href="#CTRL-8">CTRL-8</a>)
│       ├── <a href="../../../../models/src/main/java/ar/edu/itba/paw/models/CatalogCriteria.java">CatalogCriteria.java</a>                                    ✅
│       ├── <a href="../../../../models/src/main/java/ar/edu/itba/paw/models/Image.java">Image.java</a>                                              ✅ (expuesta inadvertidamente por RentData — ver <a href="#DTO-1">DTO-1</a>)
│       ├── <a href="../../../../models/src/main/java/ar/edu/itba/paw/models/Location.java">Location.java</a>                                           ❌ <a href="#M5">M5</a> (setSlug/setStatus deberían ser approve()/reject())
│       ├── <a href="../../../../models/src/main/java/ar/edu/itba/paw/models/Page.java">Page.java</a>                                               ✅
│       ├── <a href="../../../../models/src/main/java/ar/edu/itba/paw/models/Price.java">Price.java</a>                                              ✅ (expuesta por RentManageView — ver <a href="#DTO-1">DTO-1</a>)
│       ├── <a href="../../../../models/src/main/java/ar/edu/itba/paw/models/Product.java">Product.java</a>                                            ❌ <a href="#M3">M3</a> (@Transient effectivePrice/defaultPrice/effectiveSpecialPrices hidratado out-of-band)
│       ├── <a href="../../../../models/src/main/java/ar/edu/itba/paw/models/ProductReportCount.java">ProductReportCount.java</a>                                 ✅
│       ├── <a href="../../../../models/src/main/java/ar/edu/itba/paw/models/ProductView.java">ProductView.java</a>                                        ✅
│       ├── <a href="../../../../models/src/main/java/ar/edu/itba/paw/models/ProviderReportCount.java">ProviderReportCount.java</a>                                ✅
│       ├── <a href="../../../../models/src/main/java/ar/edu/itba/paw/models/Rent.java">Rent.java</a>                                               ❌ <a href="#M4">M4</a> (LAZY a product/block/renter sin JOIN FETCH), <a href="#C15">C15</a> (Rent.price mapeado con @JoinColumn pero nunca seteado en createRent)
│       ├── <a href="../../../../models/src/main/java/ar/edu/itba/paw/models/Report.java">Report.java</a>                                             ❌ <a href="#M6">M6</a> (4 setters consecutivos para resolver/rechazar)
│       ├── <a href="../../../../models/src/main/java/ar/edu/itba/paw/models/Review.java">Review.java</a>                                             ✅
│       ├── <a href="../../../../models/src/main/java/ar/edu/itba/paw/models/ReviewView.java">ReviewView.java</a>                                         ✅
│       ├── <a href="../../../../models/src/main/java/ar/edu/itba/paw/models/SpecialPriceView.java">SpecialPriceView.java</a>                                   ✅
│       ├── <a href="../../../../models/src/main/java/ar/edu/itba/paw/models/User.java">User.java</a>                                               ❌ <a href="#M1">M1</a> (20+ setters públicos incl. setRole/setEnabled), <a href="#M2">M2</a> (boolean enabled init en declaración), <a href="#C14">C14</a> (deactivatedByUserId como Long crudo en lugar de @ManyToOne User), <a href="#C21">C21</a> (getFavorites materializa lazy sin uso)
│       ├── enums/
│       │   ├── AdminActionTargetType.java, AdminActionType.java         ✅
│       │   ├── CatalogOrderBy.java, OrderDirection.java                 ✅
│       │   ├── Category.java, CategoryGroup.java                        ✅
│       │   ├── Condition.java, Gender.java, Size.java                   ✅
│       │   ├── Currency.java                                            ⚠️ relacionado con <a href="#VW-22">VW-22</a> ('$' fallback hardcoded en 5+ JSPs)
│       │   ├── FinishedDashboardRow.java                                ✅
│       │   ├── HasDisplayName.java, HasSlug.java                        ✅
│       │   ├── IdentityChoice.java                                      ✅
│       │   ├── LocationStatus.java                                      ✅
│       │   ├── ProductStatus.java                                       ⚠️ ACTIVE/PAUSED/DELETED/PENDING_LOCATION — transiciones no validadas (ver <a href="#A20">A20</a>)
│       │   ├── RentDashboardCategory.java                               ✅
│       │   ├── RentStatus.java                                          ⚠️ EXPIRED ambiguo (caducada vs completada) — disambiguado en `plan_disambiguate-expired-rent-status.md`
│       │   ├── ReportReason.java, ReportResolution.java, ReportStatus.java  ✅
│       │   ├── UserRole.java                                            ✅
│       │   └── UserRoleAttributeConverter.java                          ✅
│       └── exception/
│           ├── <a href="../../../../models/src/main/java/ar/edu/itba/paw/models/exception/EmailAlreadyUsedException.java">EmailAlreadyUsedException.java</a>                          ❌ <a href="#M7">M7</a> (dead code — debería estar en service-contracts/exceptions/)
│           ├── <a href="../../../../models/src/main/java/ar/edu/itba/paw/models/exception/InvalidEmailException.java">InvalidEmailException.java</a>                              ❌ <a href="#M7">M7</a>
│           ├── <a href="../../../../models/src/main/java/ar/edu/itba/paw/models/exception/InvalidSizeForCategoryException.java">InvalidSizeForCategoryException.java</a>                    ❌ <a href="#M7">M7</a> (capturada por ProductSizeForCategoryValidator — ver <a href="#VAL-1">VAL-1</a>)
│           └── <a href="../../../../models/src/main/java/ar/edu/itba/paw/models/exception/InvalidUserException.java">InvalidUserException.java</a>                               ❌ <a href="#M7">M7</a>
│
├── persistence-contracts/
│   ├── pom.xml                                                  ✅
│   └── src/main/java/ar/edu/itba/paw/persistence/
│       ├── <a href="../../../../persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/AdminActionDao.java">AdminActionDao.java</a>                                     ✅
│       ├── <a href="../../../../persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/BlockDao.java">BlockDao.java</a>                                           ✅
│       ├── <a href="../../../../persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/FavoriteDao.java">FavoriteDao.java</a>                                        ✅
│       ├── <a href="../../../../persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/ImageDao.java">ImageDao.java</a>                                           ✅
│       ├── <a href="../../../../persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/LocationDao.java">LocationDao.java</a>                                        ✅
│       ├── <a href="../../../../persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/PriceDao.java">PriceDao.java</a>                                           ✅
│       ├── <a href="../../../../persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/ProductDao.java">ProductDao.java</a>                                         ✅
│       ├── <a href="../../../../persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/ProductImageDao.java">ProductImageDao.java</a>                                    ✅
│       ├── <a href="../../../../persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/ProductViewDao.java">ProductViewDao.java</a>                                     ✅
│       ├── <a href="../../../../persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/RentDao.java">RentDao.java</a>                                            ✅
│       ├── <a href="../../../../persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/ReportDao.java">ReportDao.java</a>                                          ✅
│       ├── <a href="../../../../persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/ReviewDao.java">ReviewDao.java</a>                                          ✅
│       └── <a href="../../../../persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/UserDao.java">UserDao.java</a>                                            ✅
│
├── persistence/
│   ├── pom.xml                                                  ✅
│   ├── src/main/java/ar/edu/itba/paw/persistence/
│   │   ├── <a href="../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/AdminActionJpaDao.java">AdminActionJpaDao.java</a>                                  ❌ <a href="#T2">T2</a> (sin tests)
│   │   ├── <a href="../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/BlockJpaDao.java">BlockJpaDao.java</a>                                        ✅
│   │   ├── <a href="../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/FavoriteJdbcDao.java">FavoriteJdbcDao.java</a>                                    ❌ <a href="#C3">C3</a> (zombi — comentado)
│   │   ├── <a href="../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/FavoriteJpaDao.java">FavoriteJpaDao.java</a>                                     ⚠️ <a href="#C16">C16</a> (SQL no-portable: `SELECT ... FROM (VALUES(0)) AS dual(x) WHERE NOT EXISTS ...`)
│   │   ├── <a href="../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/ImageJdbcDao.java">ImageJdbcDao.java</a>                                       ❌ <a href="#A9">A9</a>/C1 (zombi @Repository activo paralelo a ImageJpaDao @Primary)
│   │   ├── <a href="../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/ImageJpaDao.java">ImageJpaDao.java</a>                                        ⚠️ <a href="#C18">C18</a> (grantAccess(imageId, Collection<userIds>) ejecuta INSERT por usuario en loop)
│   │   ├── <a href="../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/LocationJpaDao.java">LocationJpaDao.java</a>                                     ❌ <a href="#T2">T2</a> (sin tests)
│   │   ├── <a href="../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/PriceJdbcDao.java">PriceJdbcDao.java</a>                                       ❌ <a href="#C3">C3</a> (zombi — comentado)
│   │   ├── <a href="../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/PriceJpaDao.java">PriceJpaDao.java</a>                                        ✅
│   │   ├── <a href="../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/ProductImagesJdbcDao.java">ProductImagesJdbcDao.java</a>                               ❌ <a href="#C2">C2</a> (RowMapper inline lines 48-51, 89-103, no `private static final`), <a href="#C17">C17</a> (SELECTs `i.bytes` pero el RowMapper no lo usa — carga blobs en vano)
│   │   ├── <a href="../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/ProductJdbcDao.java">ProductJdbcDao.java</a>                                     ❌ <a href="#C3">C3</a> (zombi — comentado)
│   │   ├── <a href="../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/ProductJpaDao.java">ProductJpaDao.java</a>                                      ❌ <a href="#S5">S5</a> (catálogo no filtra por provider.enabled), <a href="#B6">B6</a> (existsById incluye DELETED)
│   │   ├── <a href="../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/ProductViewJpaDao.java">ProductViewJpaDao.java</a>                                  ❌ <a href="#A8">A8</a> (sin UNIQUE constraint en (product_id, user_id))
│   │   ├── <a href="../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/RentJdbcDao.java">RentJdbcDao.java</a>                                        ❌ <a href="#C3">C3</a> (786 líneas comentadas — zombi)
│   │   ├── <a href="../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/RentJpaDao.java">RentJpaDao.java</a>                                         ❌ <a href="#A1">A1</a> (fetchByIds sin JOIN FETCH → N+1)
│   │   ├── <a href="../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/ReportJpaDao.java">ReportJpaDao.java</a>                                       ❌ <a href="#T2">T2</a> (sin tests)
│   │   ├── <a href="../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/ReviewJdbcDao.java">ReviewJdbcDao.java</a>                                      ❌ <a href="#C3">C3</a> (166 líneas comentadas)
│   │   ├── <a href="../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/ReviewJpaDao.java">ReviewJpaDao.java</a>                                       ✅
│   │   └── <a href="../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/UserJpaDao.java">UserJpaDao.java</a>                                         ❌ <a href="#S1">S1</a> (createInvitedAdmin stub permite escalation)
│   ├── src/main/resources/db/migration/                         ✅ 30 migraciones (<a href="#V1">V1</a> → V30, todas aplicadas)
│   │   ├── V1__initial_schema.sql, <a href="#V2">V2</a>..<a href="#V10">V10</a> (initial features)
│   │   ├── V11__add_reminder_sent_to_rents, V12__add_exchange_rates, V13__add_fluctuating_prices
│   │   ├── V14__prices_nullable_price_to, <a href="#V15">V15</a>..<a href="#V17">V17</a> (image access, reviews)
│   │   ├── V18__add_user_roles, V19__replace_user_roles_table_with_users_role_column
│   │   ├── <a href="#V20">V20</a>..<a href="#V22">V22</a> (widen IDs to bigint)
│   │   ├── V23__remove_redundant_reviews_columns
│   │   ├── V24__add_user_deactivation_columns
│   │   ├── V25__create_admin_actions_table
│   │   ├── V26__create_reports_table.sql                        ❌ <a href="#A21">A21</a> (sin UNIQUE(product_id, reporter_user_id) → duplicate reports posibles)
│   │   ├── V27__add_product_views.sql                           ❌ <a href="#A8">A8</a> (sin UNIQUE(product_id, user_id))
│   │   ├── V28__add_return_statuses
│   │   ├── V29__dynamic_locations.sql                           ⚠️ <a href="#B1">B1</a> (introduce PENDING_LOCATION pero test/schema.sql no actualiza chk_product_status)
│   │   └── V30__add_location_slug.sql                           ✅
│   └── src/test/
│       ├── resources/
│       │   ├── <a href="../../../../persistence/src/test/resources/schema.sql">schema.sql</a>                                          ❌ <a href="#B3">B3</a> (`reports` declarada 2× líneas 201/240), <a href="#B1">B1</a> (chk_product_status sin PENDING_LOCATION)
│       │   ├── <a href="../../../../persistence/src/test/resources/populator.sql">populator.sql</a>                                       ✅
│       │   └── logback-test.xml                                 ✅
│       └── java/ar/edu/itba/paw/persistence/
│           ├── <a href="../../../../persistence/src/test/java/ar/edu/itba/paw/persistence/BlockJpaDaoTest.java">BlockJpaDaoTest.java</a>                                ❌ <a href="#T5">T5</a> (deleteBlock sin `countRowsInTableWhere` — error grave del corrector)
│           ├── <a href="../../../../persistence/src/test/java/ar/edu/itba/paw/persistence/FavoriteJpaDaoTest.java">FavoriteJpaDaoTest.java</a>                             ✅
│           ├── <a href="../../../../persistence/src/test/java/ar/edu/itba/paw/persistence/ImageJpaDaoTest.java">ImageJpaDaoTest.java</a>                                ❌ <a href="#T3">T3</a> (read test usa `jdbcTemplate.update("INSERT...")` + `SELECT MAX(id)` en Assert — doble violación)
│           ├── <a href="../../../../persistence/src/test/java/ar/edu/itba/paw/persistence/PriceJpaDaoTest.java">PriceJpaDaoTest.java</a>                                ✅
│           ├── <a href="../../../../persistence/src/test/java/ar/edu/itba/paw/persistence/ProductImagesJpaDaoTest.java">ProductImagesJpaDaoTest.java</a>                        ✅
│           ├── <a href="../../../../persistence/src/test/java/ar/edu/itba/paw/persistence/ProductJpaDaoTest.java">ProductJpaDaoTest.java</a>                              ❌ <a href="#T4">T4</a> (2 llamadas al método bajo test en Exercise — :843-879), <a href="#T12">T12</a> (~10 tests de pagination asertan solo `totalCount` sin content)
│           ├── <a href="../../../../persistence/src/test/java/ar/edu/itba/paw/persistence/ProductViewJpaDaoTest.java">ProductViewJpaDaoTest.java</a>                          ❌ <a href="#T4">T4</a> (2 llamadas en Exercise :317-328 + Arrange usa otro método del DAO)
│           ├── <a href="../../../../persistence/src/test/java/ar/edu/itba/paw/persistence/RentJdbcDaoTest.java">RentJdbcDaoTest.java</a>                                ❌ <a href="#C3">C3</a>/C20 (zombi — 4 líneas comentadas, borrar junto con DAO)
│           ├── <a href="../../../../persistence/src/test/java/ar/edu/itba/paw/persistence/RentJpaDaoTest.java">RentJpaDaoTest.java</a>                                 ✅
│           ├── <a href="../../../../persistence/src/test/java/ar/edu/itba/paw/persistence/ReviewJpaDaoTest.java">ReviewJpaDaoTest.java</a>                               ✅
│           ├── <a href="../../../../persistence/src/test/java/ar/edu/itba/paw/persistence/TestConfiguration.java">TestConfiguration.java</a>                              ✅
│           ├── <a href="../../../../persistence/src/test/java/ar/edu/itba/paw/persistence/UserJpaDaoTest.java">UserJpaDaoTest.java</a>                                 ✅
│           └── (faltan) AdminActionJpaDaoTest, LocationJpaDaoTest, ReportJpaDaoTest    ❌ <a href="#T2">T2</a>
│
├── service-contracts/
│   ├── pom.xml                                                  ❌ <a href="#B4">B4</a> (declara spring-web — debería ser technology-agnostic)
│   └── src/main/java/ar/edu/itba/paw/services/
│       ├── interfaces (17 servicios)
│       │   ├── AdminActionService.java, BlockService.java, EmailService.java                     ✅
│       │   ├── EmailVerificationService.java, FavoriteService.java, ImageService.java            ✅
│       │   ├── LocationService.java, PasswordResetService.java, PriceService.java                ✅
│       │   ├── ProductImageService.java, ProductService.java                                     ✅
│       │   ├── ProductStatisticsService.java, ProductViewService.java                            ✅
│       │   ├── RentService.java, ReportService.java                                              ✅
│       │   ├── ReviewService.java                                                                 ✅
│       │   ├── UserService.java                                                                   ✅
│       │   └── AdminInviteResult.java                                                             ⚠️ relacionado con <a href="#S1">S1</a> (admin invite flow)
│       ├── dto/ (10 DTOs)
│       │   ├── DoughnutSlice.java, MonthlyValue.java                                              ✅
│       │   ├── PriceSegment.java, ProductPriceBundle.java                                         ✅
│       │   ├── ProductStatistics.java                                                             ✅
│       │   ├── <a href="../../../../service-contracts/src/main/java/ar/edu/itba/paw/services/dto/RentData.java">RentData.java</a>                                              ✅ (servicio-side, distinto del webapp/dto/RentData)
│       │   ├── RentEmailPayload.java, RentPriceResult.java                                        ✅
│       │   └── SpecialPriceDto.java                                                               ✅
│       └── exceptions/ (13 exceptions)
│           ├── <a href="../../../../service-contracts/src/main/java/ar/edu/itba/paw/services/exceptions/ResourceNotFoundException.java">ResourceNotFoundException.java</a>                             ❌ <a href="#S3">S3</a> (`@ResponseStatus` short-circuitea GlobalExceptionHandler)
│           ├── <a href="../../../../service-contracts/src/main/java/ar/edu/itba/paw/services/exceptions/ForbiddenException.java">ForbiddenException.java</a>                                    ❌ <a href="#S3">S3</a>
│           ├── AlreadyReviewedException.java                                                     ⚠️ relacionado con <a href="#A11">A11</a> (inalcanzable porque JPA no tira DuplicateKeyException)
│           ├── ConflictException.java, CurrentPriceNotFoundException.java                        ✅
│           ├── IdentityConflictException.java                                                    ✅
│           ├── InvalidPasswordResetTokenException.java                                           ✅
│           ├── InvalidRentStateException.java, RentPeriodNotEndedException.java                  ✅
│           ├── InvalidVerificationTokenException.java                                            ✅
│           ├── <a href="../../../../service-contracts/src/main/java/ar/edu/itba/paw/services/exceptions/NoPriceForRentRangeException.java">NoPriceForRentRangeException.java</a>                          ⚠️ <a href="#CTRL-22">CTRL-22</a> (mapeada a 500 — disfraza invariante de dominio)
│           ├── <a href="../../../../service-contracts/src/main/java/ar/edu/itba/paw/services/exceptions/RentNotFoundException.java">RentNotFoundException.java</a>                                 ⚠️ <a href="#CTRL-21">CTRL-21</a> (jerarquía paralela a ResourceNotFoundException — unificar)
│           └── VerificationCooldownException.java                                                ✅
│
├── services/
│   ├── <a href="../../../../services/pom.xml">pom.xml</a>                                                  ❌ <a href="#S4">S4</a> (depende de `persistence` directo — debería ser `persistence-contracts`)
│   ├── src/main/java/ar/edu/itba/paw/services/
│   │   ├── <a href="../../../../services/src/main/java/ar/edu/itba/paw/services/AdminActionServiceImpl.java">AdminActionServiceImpl.java</a>                              ❌ <a href="#T2">T2</a> (sin tests)
│   │   ├── <a href="../../../../services/src/main/java/ar/edu/itba/paw/services/AdminBootstrap.java">AdminBootstrap.java</a>                                      ⚠️ loggea promoted aunque promoteToAdmin retorne false; <a href="#C25">C25</a> (actor ID 0L sin constante)
│   │   ├── <a href="../../../../services/src/main/java/ar/edu/itba/paw/services/BlockServiceImpl.java">BlockServiceImpl.java</a>                                    ✅
│   │   ├── <a href="../../../../services/src/main/java/ar/edu/itba/paw/services/EmailServiceImpl.java">EmailServiceImpl.java</a>                                    ❌ <a href="#S7">S7</a> (20 métodos @Async sin try/catch a nivel método), <a href="#L3">L3</a> (@Lazy UserService — ciclo bi), <a href="#L5">L5</a> (~30 `Locale.forLanguageTag("es")` inline), <a href="#L7">L7</a> (send() traga MessagingException con return)
│   │   ├── <a href="../../../../services/src/main/java/ar/edu/itba/paw/services/EmailVerificationServiceImpl.java">EmailVerificationServiceImpl.java</a>                        ✅
│   │   ├── <a href="../../../../services/src/main/java/ar/edu/itba/paw/services/FavoriteServiceImpl.java">FavoriteServiceImpl.java</a>                                 ✅
│   │   ├── <a href="../../../../services/src/main/java/ar/edu/itba/paw/services/ImageServiceImpl.java">ImageServiceImpl.java</a>                                    ✅
│   │   ├── <a href="../../../../services/src/main/java/ar/edu/itba/paw/services/LocationServiceImpl.java">LocationServiceImpl.java</a>                                 ❌ <a href="#A12">A12</a> (sin @PreAuthorize en approve/reject), <a href="#C4">C4</a> (FEATURED_IDS hardcoded {1L,2L,3L,4L}), <a href="#C5">C5</a> (lazy load .getRequester() + email pre-commit), <a href="#L6">L6</a> (loggea name del user antes de moderación)
│   │   ├── <a href="../../../../services/src/main/java/ar/edu/itba/paw/services/PasswordResetServiceImpl.java">PasswordResetServiceImpl.java</a>                            ✅
│   │   ├── <a href="../../../../services/src/main/java/ar/edu/itba/paw/services/PriceServiceImpl.java">PriceServiceImpl.java</a>                                    ✅
│   │   ├── <a href="../../../../services/src/main/java/ar/edu/itba/paw/services/ProductImageServiceImpl.java">ProductImageServiceImpl.java</a>                             ❌ <a href="#L2">L2</a> (sin LOGGER en métodos que mutan)
│   │   ├── <a href="../../../../services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java">ProductServiceImpl.java</a>                                  ❌ <a href="#A20">A20</a> (updateStatus sin validar transitions), <a href="#C26">C26</a> (PAGE_SIZE duplicado :131,148)
│   │   ├── <a href="../../../../services/src/main/java/ar/edu/itba/paw/services/ProductStatisticsServiceImpl.java">ProductStatisticsServiceImpl.java</a>                        ❌ <a href="#L1">L1</a> (strings UI hardcoded "Activas"/"Finalizadas"/"Expiradas"/"Rechazadas"), <a href="#L2">L2</a> (sin LOGGER)
│   │   ├── <a href="../../../../services/src/main/java/ar/edu/itba/paw/services/ProductViewServiceImpl.java">ProductViewServiceImpl.java</a>                              ✅
│   │   ├── <a href="../../../../services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java">RentServiceImpl.java</a>                                     ❌ <a href="#A1">A1</a> (N+1 dashboard), <a href="#A2">A2</a> (cancelRent rompe @PreAuthorize), <a href="#A3">A3</a> (emails @Async pre-commit), <a href="#A4">A4</a> (race condition createRent), <a href="#A5">A5</a> (findOwnedByX retorna Optional), <a href="#A7">A7</a> (@PreAuthorize duplicado con WebAuthConfig)
│   │   ├── <a href="../../../../services/src/main/java/ar/edu/itba/paw/services/ReportServiceImpl.java">ReportServiceImpl.java</a>                                   ❌ <a href="#A12">A12</a> (sin @PreAuthorize), <a href="#A21">A21</a> (sin uniqueness reports duplicados), <a href="#L8">L8</a>/C5 (catch-and-rethrow ResourceNotFoundException ruido), <a href="#V6">V6</a> (resolveReport redirige a rejectReport para NO_ACTION)
│   │   ├── <a href="../../../../services/src/main/java/ar/edu/itba/paw/services/ReviewServiceImpl.java">ReviewServiceImpl.java</a>                                   ❌ <a href="#A10">A10</a> (3 definiciones de eligibility incoherentes), <a href="#A11">A11</a> (DuplicateKeyException JDBC no se tira desde JPA → AlreadyReviewedException unreachable)
│   │   └── <a href="../../../../services/src/main/java/ar/edu/itba/paw/services/UserServiceImpl.java">UserServiceImpl.java</a>                                     ❌ <a href="#S1">S1</a> (registerOrLinkGuest auto-completa admin invited), <a href="#A12">A12</a> (promoteToAdmin/deactivate sin @PreAuthorize), <a href="#S6">S6</a> (createUser sin trim+lowercase del email)
│   └── src/test/java/ar/edu/itba/paw/services/
│       ├── <a href="../../../../services/src/test/java/ar/edu/itba/paw/services/BlockServiceImplTest.java">BlockServiceImplTest.java</a>                                ✅
│       ├── <a href="../../../../services/src/test/java/ar/edu/itba/paw/services/EmailServiceImplTest.java">EmailServiceImplTest.java</a>                                ❌ <a href="#T11">T11</a> (solo exception path, cero happy)
│       ├── <a href="../../../../services/src/test/java/ar/edu/itba/paw/services/EmailVerificationServiceImplTest.java">EmailVerificationServiceImplTest.java</a>                    ✅
│       ├── <a href="../../../../services/src/test/java/ar/edu/itba/paw/services/FavoriteServiceImplTest.java">FavoriteServiceImplTest.java</a>                             ❌ <a href="#T6">T6</a> (passthrough tests con comentario explícito), <a href="#T8">T8</a> (faltan ForbiddenException/ResourceNotFoundException tests)
│       ├── <a href="../../../../services/src/test/java/ar/edu/itba/paw/services/ImageServiceImplTest.java">ImageServiceImplTest.java</a>                                ❌ <a href="#T6">T6</a> (passthrough), <a href="#T7">T7</a> (lenient+doThrow como verify encubierto :51,77,193)
│       ├── <a href="../../../../services/src/test/java/ar/edu/itba/paw/services/PasswordResetServiceImplTest.java">PasswordResetServiceImplTest.java</a>                        ✅
│       ├── <a href="../../../../services/src/test/java/ar/edu/itba/paw/services/PriceServiceImplTest.java">PriceServiceImplTest.java</a>                                ❌ <a href="#T6">T6</a> (passthrough)
│       ├── <a href="../../../../services/src/test/java/ar/edu/itba/paw/services/ProductImageServiceImplTest.java">ProductImageServiceImplTest.java</a>                         ❌ <a href="#T7">T7</a> (lenient+doThrow :70,131,149)
│       ├── <a href="../../../../services/src/test/java/ar/edu/itba/paw/services/ProductServiceImplTest.java">ProductServiceImplTest.java</a>                              ❌ <a href="#T9">T9</a> (cero cobertura business logic createProduct/updateProduct/updateStatus/computeRentPrice)
│       ├── <a href="../../../../services/src/test/java/ar/edu/itba/paw/services/ProductStatisticsServiceImplTest.java">ProductStatisticsServiceImplTest.java</a>                    ❌ <a href="#T10">T10</a> (test comentado :126-136, ForbiddenException sin cobertura)
│       ├── <a href="../../../../services/src/test/java/ar/edu/itba/paw/services/ProductViewServiceImplTest.java">ProductViewServiceImplTest.java</a>                          ✅
│       ├── <a href="../../../../services/src/test/java/ar/edu/itba/paw/services/RentServiceImplTest.java">RentServiceImplTest.java</a>                                 ✅
│       ├── <a href="../../../../services/src/test/java/ar/edu/itba/paw/services/ReportServiceImplTest.java">ReportServiceImplTest.java</a>                               ❌ <a href="#T2">T2</a> (sin tests del flujo nuevo)
│       ├── <a href="../../../../services/src/test/java/ar/edu/itba/paw/services/ReviewServiceImplTest.java">ReviewServiceImplTest.java</a>                               ✅
│       ├── <a href="../../../../services/src/test/java/ar/edu/itba/paw/services/UserServiceImplTest.java">UserServiceImplTest.java</a>                                 ⚠️ <a href="#T6">T6</a> (algunos passthroughs)
│       ├── resources/logback-test.xml                                                            ✅
│       └── (faltan) AdminActionServiceImplTest, LocationServiceImplTest    ❌ <a href="#T2">T2</a>
│
├── webapp/
│   ├── <a href="../../../../webapp/pom.xml">pom.xml</a>                                                  ❌ <a href="#B7">B7</a> (Jackson sin declarar — usado en WebConfig)
│   ├── src/main/java/ar/edu/itba/paw/webapp/
│   │   ├── auth/
│   │   │   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/auth/AuthUser.java">AuthUser.java</a>                                         ❌ <a href="#AUTH-4">AUTH-4</a> (getUser() expone domain User con CBU/name/address)
│   │   │   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/auth/ImageAccessHandler.java">ImageAccessHandler.java</a>                               ✅
│   │   │   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/auth/RentAccessHandler.java">RentAccessHandler.java</a>                                ❌ <a href="#AUTH-1">AUTH-1</a> (regla renter≠provider duplicada con RentService), <a href="#AUTH-2">AUTH-2</a> (parsea String IDs + catch NumberFormatException), <a href="#AUTH-3">AUTH-3</a> (null-check asimétrico)
│   │   │   └── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/auth/UserDetailsService.java">UserDetailsService.java</a>                               ❌ <a href="#C19">C19</a> (mismo nombre simple que Spring's UserDetailsService)
│   │   ├── binding/
│   │   │   └── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/binding/CommaDecimalEditor.java">CommaDecimalEditor.java</a>                              ❌ <a href="#BIND-2">BIND-2</a> (mensaje "El precio debe usar coma..." hardcoded sin i18n), <a href="#BIND-1">BIND-1</a> (verificar registro con @InitBinder)
│   │   ├── config/
│   │   │   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java">WebConfig.java</a>                                       ❌ <a href="#S2">S2</a> (hibernate.show_sql=true en prod)
│   │   │   └── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebAuthConfig.java">WebAuthConfig.java</a>                                   ⚠️ <a href="#L4">L4</a> (SecurityContextHolder en line 115 — aceptable, webapp.auth-ish)
│   │   ├── interceptor/
│   │   │   └── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/interceptor/PersistingLocaleChangeInterceptor.java">PersistingLocaleChangeInterceptor.java</a>               ❌ <a href="#S8">S8</a> (SecurityContextHolder fuera de webapp.auth/CurrentUserAdvice)
│   │   ├── controller/
│   │   │   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/AdminController.java">AdminController.java</a>                                 ❌ <a href="#A18">A18</a> (reportDetail try/catch ResourceNotFoundException + orquesta 6 fuentes)
│   │   │   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/AdminLocationController.java">AdminLocationController.java</a>                         ❌ <a href="#CTRL-1">CTRL-1</a> (view paths repetidos), <a href="#CTRL-2">CTRL-2</a> (redirect URLs)
│   │   │   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/AuthSupport.java">AuthSupport.java</a>                                     ❌ <a href="#C8">C8</a> (vive en `controller` pero es de `webapp.auth`)
│   │   │   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/CatalogController.java">CatalogController.java</a>                               ❌ <a href="#A15">A15</a> (no clampea page), <a href="#A16">A16</a> (N+1 resolveLocationSlugs), <a href="#C7">C7</a> (query sin URL-encoding)
│   │   │   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/CurrentUserAdvice.java">CurrentUserAdvice.java</a>                               ❌ <a href="#CTRL-25">CTRL-25</a> (navbarCounters 3-5 queries/request), <a href="#CTRL-26">CTRL-26</a> (findById en cada request), <a href="#CTRL-27">CTRL-27</a> (check anonymous divergente de docs)
│   │   │   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/DashboardController.java">DashboardController.java</a>                             ❌ <a href="#A6">A6</a> (2 handlers @AuthenticationPrincipal), <a href="#A13">A13</a> (computeReviewableRentIds business logic en controller)
│   │   │   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/EditProductController.java">EditProductController.java</a>                           ❌ <a href="#A22">A22</a> (doble getOwnedProduct redundante)
│   │   │   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ErrorController.java">ErrorController.java</a>                                 ✅
│   │   │   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/FavoritesController.java">FavoritesController.java</a>                             ❌ <a href="#A24">A24</a> (safeRedirect duplica AuthSupport), <a href="#A25">A25</a> (@PathVariable sin nombre), <a href="#V12">V12</a> (404 vs no-op inconsistente)
│   │   │   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/GlobalExceptionHandler.java">GlobalExceptionHandler.java</a>                          ❌ <a href="#CTRL-21">CTRL-21</a> (RentNotFoundException paralelo a ResourceNotFoundException), <a href="#CTRL-22">CTRL-22</a> (NoPriceForRentRange → 500 disfraza invariante), <a href="#CTRL-23">CTRL-23</a>/24 (re-throw + sin log)
│   │   │   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/HistoryController.java">HistoryController.java</a>                               ❌ <a href="#A17">A17</a> (no clampea page > totalPages)
│   │   │   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ImageController.java">ImageController.java</a>                                 ❌ <a href="#CTRL-4">CTRL-4</a> (@PreAuthorize mezclado con WebAuthConfig)
│   │   │   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/LandingController.java">LandingController.java</a>                               ✅
│   │   │   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/LoginController.java">LoginController.java</a>                                 ❌ <a href="#S1">S1</a> (auto-login post-register), <a href="#C6">C6</a> (DEBUG en eventos que deberían INFO)
│   │   │   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/LoginControllerAdvice.java">LoginControllerAdvice.java</a>                           ❌ <a href="#CTRL-5">CTRL-5</a> (DEBUG donde debería ser WARN)
│   │   │   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/MyListingsController.java">MyListingsController.java</a>                            ❌ <a href="#CTRL-6">CTRL-6</a> (no clampea page > totalPages), <a href="#CTRL-7">CTRL-7</a> (page+publications redundante)
│   │   │   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/PasswordResetController.java">PasswordResetController.java</a>                         ❌ <a href="#C6">C6</a> (DEBUG donde debería ser INFO)
│   │   │   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/PausesController.java">PausesController.java</a>                                ❌ <a href="#CTRL-8">CTRL-8</a> (DTO mapping Block→BlockedDateRange en controller), <a href="#CTRL-9">CTRL-9</a> (redirect URL repetido)
│   │   │   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProductController.java">ProductController.java</a>                               ❌ <a href="#A23">A23</a> (try/catch NoPriceForRentRangeException pisa GlobalExceptionHandler)
│   │   │   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProductControllerAdvice.java">ProductControllerAdvice.java</a>                         ❌ <a href="#A11">A11</a> (scope erróneo no cubre RentRequestController)
│   │   │   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProductStatisticsController.java">ProductStatisticsController.java</a>                     ❌ <a href="#CTRL-10">CTRL-10</a> (Month.values() pasado a view — presentación en controller)
│   │   │   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProfileController.java">ProfileController.java</a>                               ❌ <a href="#CTRL-11">CTRL-11</a> (renderProfileView con casts + form pre-population), <a href="#CTRL-12">CTRL-12</a> (8 magic strings de flashAttribute keys), <a href="#CTRL-13">CTRL-13</a> (sin logger)
│   │   │   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/PublishProductController.java">PublishProductController.java</a>                        ⚠️ <a href="#CTRL-14">CTRL-14</a> (model.addObject redundante), <a href="#CTRL-15">CTRL-15</a> (redirect concat)
│   │   │   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/RentRequestController.java">RentRequestController.java</a>                           ❌ <a href="#A6">A6</a> (8 handlers @AuthenticationPrincipal AuthUser), <a href="#A14">A14</a> (respond ownership duplicado), <a href="#V11">V11</a> (redirect en BindingResult error)
│   │   │   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/RentRequestControllerAdvice.java">RentRequestControllerAdvice.java</a>                     ✅
│   │   │   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ReportController.java">ReportController.java</a>                                ❌ <a href="#CTRL-16">CTRL-16</a> (magic string "invalid"), <a href="#CTRL-17">CTRL-17</a> (redirect repetido)
│   │   │   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/RequestLocationController.java">RequestLocationController.java</a>                       ⚠️ <a href="#CTRL-18">CTRL-18</a> (view path repetido)
│   │   │   └── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/VerifyEmailController.java">VerifyEmailController.java</a>                           ❌ <a href="#CTRL-19">CTRL-19</a> (autoLogin post-verify mismo riesgo que <a href="#S1">S1</a>), <a href="#CTRL-20">CTRL-20</a> (DEBUG donde debería ser INFO), <a href="#C6">C6</a>
│   │   ├── dto/
│   │   │   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/dto/NavbarCounters.java">NavbarCounters.java</a>                                  ❌ <a href="#DTO-5">DTO-5</a> (isProfilePending() ignora 2 flags — bug funcional)
│   │   │   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/dto/QuoteResponse.java">QuoteResponse.java</a>                                   ✅
│   │   │   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/dto/RentData.java">RentData.java</a>                                        ❌ <a href="#DTO-1">DTO-1</a> (List&lt;Image&gt; entidad JPA en DTO), <a href="#DTO-3">DTO-3</a> (null-handling diferente a RentManageView)
│   │   │   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/dto/RentFilterTab.java">RentFilterTab.java</a>                                   ⚠️ <a href="#DTO-4">DTO-4</a> (slugs en español acoplados a URLs)
│   │   │   └── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/dto/RentManageView.java">RentManageView.java</a>                                  ❌ <a href="#DTO-1">DTO-1</a> (Product/Price JPA expuestos), <a href="#DTO-2">DTO-2</a> (DateTimeFormatter hardcoded sin locale "dd/MM/yyyy"+"hh:mm a")
│   │   ├── exception/
│   │   │   └── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/exception/ImageProcessingException.java">ImageProcessingException.java</a>                        ❌ <a href="#EXC-1">EXC-1</a> (sin @ExceptionHandler → catch-all 500), <a href="#EXC-2">EXC-2</a> (location convention drift — debería estar en service-contracts), <a href="#EXC-3">EXC-3</a> (non-final + 1 constructor)
│   │   ├── form/
│   │   │   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/form/ApproveLocationForm.java">ApproveLocationForm.java</a>                              ⚠️ <a href="#FORM-5">FORM-5</a> (regex slug permite vacío con `?` final)
│   │   │   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/form/ChangePasswordForm.java">ChangePasswordForm.java</a>                               ⚠️ usa @NewPasswordMatch (duplicado de @PasswordsMatch — <a href="#CC-2">CC-2</a>)
│   │   │   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/form/CreateLocationForm.java">CreateLocationForm.java</a>                               ❌ <a href="#FORM-4">FORM-4</a> (cityName/countryRegion sin @Pattern), <a href="#FORM-5">FORM-5</a>
│   │   │   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/form/DeactivateUserForm.java">DeactivateUserForm.java</a>                               ❌ <a href="#FORM-3">FORM-3</a> (reason sin @NotBlank ni @Pattern — admin moderation)
│   │   │   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/form/EditProductForm.java">EditProductForm.java</a>                                  ⚠️ FORM-14 (hereda PublishProductForm + grupos pelean)
│   │   │   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/form/ForgotPasswordForm.java">ForgotPasswordForm.java</a>                               ✅
│   │   │   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/form/InitiatePaymentForm.java">InitiatePaymentForm.java</a>                              ✅
│   │   │   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/form/InviteAdminForm.java">InviteAdminForm.java</a>                                  ⚠️ relacionado con <a href="#S1">S1</a> (admin invite flow)
│   │   │   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/form/LoginForm.java">LoginForm.java</a>                                        ✅
│   │   │   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/form/PauseForm.java">PauseForm.java</a>                                        ⚠️ <a href="#CC-1">CC-1</a> (pauseTo sin sanity check de máximo)
│   │   │   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/form/PublishProductForm.java">PublishProductForm.java</a>                               ❌ <a href="#FORM-6">FORM-6</a> (title/description/brand sin @Pattern), <a href="#FORM-7">FORM-7</a> (locationId sin existence validator), <a href="#FORM-12">FORM-12</a> (SpecialPrice inner class con toDto reverso), <a href="#FORM-13">FORM-13</a> (getImageBytes() hace I/O y tira en getter)
│   │   │   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/form/RegisterForm.java">RegisterForm.java</a>                                     ❌ <a href="#CC-5">CC-5</a> (returnUrl sin @Pattern — defense-in-depth)
│   │   │   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/form/RentForm.java">RentForm.java</a>                                         ✅
│   │   │   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/form/RentResponseForm.java">RentResponseForm.java</a>                                 ⚠️ <a href="#FORM-8">FORM-8</a> (Boolean accepted boxed sin necesidad)
│   │   │   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/form/ReportProductForm.java">ReportProductForm.java</a>                                ❌ <a href="#FORM-1">FORM-1</a> (comments sin @NotBlank ni @Pattern — moderation)
│   │   │   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/form/RequestLocationForm.java">RequestLocationForm.java</a>                              ⚠️ <a href="#FORM-4">FORM-4</a>
│   │   │   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/form/ResendVerifyEmailForm.java">ResendVerifyEmailForm.java</a>                            ❌ <a href="#C11">C11</a> (sin @NotBlank/@Email)
│   │   │   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/form/ResetPasswordForm.java">ResetPasswordForm.java</a>                                ✅
│   │   │   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/form/ResolveReportForm.java">ResolveReportForm.java</a>                                ❌ <a href="#FORM-2">FORM-2</a> (reason sin @NotBlank ni @Pattern — admin moderation)
│   │   │   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/form/ReviewForm.java">ReviewForm.java</a>                                       ⚠️ <a href="#FORM-9">FORM-9</a> (rentId sin @NotNull)
│   │   │   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/form/UpdateAddressForm.java">UpdateAddressForm.java</a>                                ❌ <a href="#V13">V13</a> (sin @Pattern)
│   │   │   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/form/UpdateAvailabilityForm.java">UpdateAvailabilityForm.java</a>                           ❌ <a href="#FORM-11">FORM-11</a> (populateDefaultsFor business logic en form)
│   │   │   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/form/UpdateCbuForm.java">UpdateCbuForm.java</a>                                    ⚠️ <a href="#FORM-10">FORM-10</a> (regex + @Size redundantes)
│   │   │   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/form/UpdateNameForm.java">UpdateNameForm.java</a>                                   ❌ <a href="#V13">V13</a>
│   │   │   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/form/UpdateProductStatusForm.java">UpdateProductStatusForm.java</a>                          ✅
│   │   │   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/form/UpdateProfilePictureForm.java">UpdateProfilePictureForm.java</a>                         ✅
│   │   │   └── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/form/UpdateSurnameForm.java">UpdateSurnameForm.java</a>                                ❌ <a href="#V13">V13</a>
│   │   ├── util/
│   │   │   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/util/JsonUtils.java">JsonUtils.java</a>                                        ✅
│   │   │   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/util/PublicationFormOptionsHelper.java">PublicationFormOptionsHelper.java</a>                     ❌ <a href="#UTIL-1">UTIL-1</a> (naming "Helper" engañoso), <a href="#UTIL-2">UTIL-2</a> (maxMb=10/maxFiles=7 duplicados con validator y WebConfig)
│   │   │   └── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/util/RentProgressHelper.java">RentProgressHelper.java</a>                               ❌ <a href="#C24">C24</a> (4 magic strings), <a href="#UTIL-3">UTIL-3</a> (@Component stateless puro debería ser utility class o método del enum), <a href="#UTIL-4">UTIL-4</a> (ProgressData nested debería estar en dto/), <a href="#UTIL-5">UTIL-5</a> (default branch sin LOGGER.warn)
│   │   ├── validation/
│   │   │   ├── DateRange.java                                       ✅
│   │   │   ├── annotations/
│   │   │   │   ├── AtLeastOneImage.java + RequiredNewImages.java   ⚠️ ANN-2 (dos anotaciones para misma "hay imágenes" con keys i18n diferentes)
│   │   │   │   ├── AvailabilityRange.java                          ✅
│   │   │   │   ├── CurrentPasswordMatches.java                     ✅ (validator es <a href="#S8">S8</a>)
│   │   │   │   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/validation/annotations/ExistingProductId.java">ExistingProductId.java</a>                          ❌ <a href="#C12">C12</a> (declarado, no usado)
│   │   │   │   ├── FutureOrPresentDate.java                        ✅
│   │   │   │   ├── NewPasswordMatch.java                           ❌ <a href="#CC-2">CC-2</a> (duplicado de @PasswordsMatch — borrar)
│   │   │   │   ├── NewUser.java                                    ✅
│   │   │   │   ├── NoOverlappingSpecialPrices.java                 ✅ (validator es <a href="#VAL-6">VAL-6</a>)
│   │   │   │   ├── NoSpecialMatchingDefault.java                   ✅ (validator es <a href="#VAL-6">VAL-6</a>)
│   │   │   │   ├── NotSelfProvider.java                            ✅ (validator es <a href="#S8">S8</a>/C9)
│   │   │   │   ├── PasswordMatch.java                              ❌ <a href="#CC-2">CC-2</a> / <a href="#C10">C10</a> (duplicado de @PasswordsMatch — borrar)
│   │   │   │   ├── PasswordsMatch.java                             ✅ (único validator bien diseñado)
│   │   │   │   ├── ProductSizeForCategory.java                     ✅ (validator es <a href="#VAL-1">VAL-1</a>)
│   │   │   │   ├── RequiredNewImages.java                          ⚠️ ANN-2
│   │   │   │   ├── ValidDateRange.java                             ✅
│   │   │   │   ├── ValidPaymentProof.java                          ⚠️ <a href="#ANN-1">ANN-1</a> (message() default "" sin clave i18n)
│   │   │   │   ├── ValidProductImages.java                         ⚠️ <a href="#ANN-1">ANN-1</a>
│   │   │   │   ├── ValidProfilePicture.java                        ⚠️ <a href="#ANN-1">ANN-1</a>
│   │   │   │   └── ValidRentAvailability.java                      ✅ (validator es <a href="#VAL-6">VAL-6</a>)
│   │   │   ├── groups/
│   │   │   │   ├── EditGroup.java                                  ⚠️ <a href="#CC-4">CC-4</a> (extends Default sin documentar)
│   │   │   │   └── PublishGroup.java                               ⚠️ <a href="#CC-4">CC-4</a>
│   │   │   └── validators/
│   │   │       ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/AtLeastOneImageValidator.java">AtLeastOneImageValidator.java</a>                    ❌ <a href="#VAL-6">VAL-6</a> (hardcoded a EditProductForm)
│   │   │       ├── AvailabilityRangeValidator.java                 ✅
│   │   │       ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/CurrentPasswordMatchesValidator.java">CurrentPasswordMatchesValidator.java</a>             ❌ <a href="#S8">S8</a> (SecurityContextHolder en validator), <a href="#VAL-9">VAL-9</a> (mensaje engañoso si no hay auth)
│   │   │       ├── DateRangeValidator.java                         ✅
│   │   │       ├── ExistingProductIdValidator.java                 ❌ <a href="#C12">C12</a> (declarado, no usado)
│   │   │       ├── FutureOrPresentDateValidator.java               ⚠️ <a href="#VAL-12">VAL-12</a> (`!isBefore` menos legible que `isEqual||isAfter`)
│   │   │       ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/NewPasswordMatchValidator.java">NewPasswordMatchValidator.java</a>                   ❌ <a href="#VAL-5">VAL-5</a> (hardcoded a ChangePasswordForm, duplicado de PasswordsMatchValidator)
│   │   │       ├── NewUserValidator.java                           ⚠️ <a href="#VAL-8">VAL-8</a> (sin null-guard explícito)
│   │   │       ├── NoOverlappingSpecialPricesValidator.java        ❌ <a href="#VAL-6">VAL-6</a> (hardcoded a PublishProductForm)
│   │   │       ├── NoSpecialMatchingDefaultValidator.java          ❌ <a href="#VAL-6">VAL-6</a> (hardcoded a PublishProductForm)
│   │   │       ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/NotSelfProviderValidator.java">NotSelfProviderValidator.java</a>                    ❌ <a href="#S8">S8</a> (SecurityContextHolder en validator), <a href="#C9">C9</a> (regla duplicada en RentAccessHandler), <a href="#VAL-3">VAL-3</a> (2 queries DB para 1 check)
│   │   │       ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/PasswordMatchValidator.java">PasswordMatchValidator.java</a>                      ❌ <a href="#VAL-4">VAL-4</a> (hardcoded a RegisterForm — <a href="#C10">C10</a>)
│   │   │       ├── PasswordsMatchValidator.java                    ✅ único validator bien diseñado (BeanWrapperImpl + field-name params)
│   │   │       ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/PaymentProofValidator.java">PaymentProofValidator.java</a>                       ❌ <a href="#VAL-11">VAL-11</a> (MIME del cliente sin byte-sniff), <a href="#VAL-10">VAL-10</a> (MIME magic strings)
│   │   │       ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/ProductImagesValidator.java">ProductImagesValidator.java</a>                      ❌ <a href="#VAL-11">VAL-11</a>, <a href="#VAL-10">VAL-10</a>
│   │   │       ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/ProductSizeForCategoryValidator.java">ProductSizeForCategoryValidator.java</a>             ❌ <a href="#VAL-1">VAL-1</a> (try/catch InvalidSizeForCategoryException para flow control — debería ser predicado)
│   │   │       ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/ProfilePictureValidator.java">ProfilePictureValidator.java</a>                     ❌ <a href="#VAL-11">VAL-11</a>, <a href="#VAL-10">VAL-10</a>
│   │   │       ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/RentAvailabilityValidator.java">RentAvailabilityValidator.java</a>                   ❌ <a href="#VAL-6">VAL-6</a> (hardcoded a RentForm)
│   │   │       └── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/RequiredNewImagesValidator.java">RequiredNewImagesValidator.java</a>                  ❌ <a href="#VAL-6">VAL-6</a> (hardcoded a PublishProductForm)
│   │
│   ├── src/main/resources/
│   │   ├── logback.xml                                           ✅ prod root WARN, ar.edu.itba INFO, additivity=false, rolling
│   │   ├── i18n/
│   │   │   ├── messages.properties (1300 keys)                  ✅
│   │   │   ├── messages_es.properties (vacío, hereda)           ✅
│   │   │   ├── messages_en.properties                           ❌ <a href="#I1">I1</a> (28 keys faltantes), <a href="#I2">I2</a> (11 email.location-* faltantes)
│   │   │   └── messages_fr.properties                           ❌ <a href="#I3">I3</a> (13 keys faltantes incluyendo myHistory.* y navbar.notification)
│   │   └── application.properties                                ⛔ FUERA DE SCOPE (skill rule §5)
│   │
│   └── src/main/webapp/
│       ├── WEB-INF/web.xml                                       ⚠️ MultipartFilter con justificación CSRF (dead config — CSRF disabled by team decision)
│       ├── WEB-INF/views/
│       │   ├── admin/
│       │   │   ├── actions.jsp                                   ✅
│       │   │   ├── locations.jsp                                 ✅
│       │   │   ├── products.jsp                                  ❌ <a href="#V1">V1</a> (HEX color en JS inline)
│       │   │   ├── report-detail.jsp                             ✅
│       │   │   ├── <a href="../../../../webapp/src/main/webapp/WEB-INF/views/admin/reports.jsp">reports.jsp</a>                                    ❌ <a href="#VW-4">VW-4</a> (aria-label hardcoded inglés)
│       │   │   ├── <a href="../../../../webapp/src/main/webapp/WEB-INF/views/admin/reports-repeated.jsp">reports-repeated.jsp</a>                           ❌ <a href="#VW-4">VW-4</a> (aria-label hardcoded inglés)
│       │   │   └── <a href="../../../../webapp/src/main/webapp/WEB-INF/views/admin/users.jsp">users.jsp</a>                                      ❌ <a href="#V3">V3</a> (&lt;c:out&gt; en JS string literal), <a href="#V5">V5</a>/V17 (XSS posible en alt de imágenes)
│       │   ├── auth/
│       │   │   ├── <a href="../../../../webapp/src/main/webapp/WEB-INF/views/auth/login.jsp">login.jsp</a>                                      ⚠️ relacionado con <a href="#S9">S9</a> (DisabledException routing)
│       │   │   ├── <a href="../../../../webapp/src/main/webapp/WEB-INF/views/auth/register.jsp">register.jsp</a>                                   ⚠️ identityChoice* literal en JS (enum-controlled)
│       │   │   ├── reset-password-invalid.jsp                    ✅
│       │   │   ├── reset-password.jsp                            ✅
│       │   │   ├── verify-email-invalid.jsp                      ✅
│       │   │   └── <a href="../../../../webapp/src/main/webapp/WEB-INF/views/auth/verify-email-sent.jsp">verify-email-sent.jsp</a>                          ⚠️ <a href="#VW-3">VW-3</a>' (CSRF tokens sin `&lt;c:out&gt;` — convención uniforme)
│       │   ├── catalog/catalog.jsp                               ✅
│       │   ├── dashboard/<a href="../../../../webapp/src/main/webapp/WEB-INF/views/dashboard/rents-list.jsp">rents-list.jsp</a>                       ⚠️ rentStateError vs responseError mismatch reportado por <a href="#A19">A19</a>; <a href="#VW-19">VW-19</a> (pageTitleCode con EL injection)
│       │   ├── edit/<a href="../../../../webapp/src/main/webapp/WEB-INF/views/edit/editProduct.jsp">editProduct.jsp</a>                           ❌ <a href="#VW-2">VW-2</a> (JSON con EL crudo en `&lt;script type="application/json"&gt;`), <a href="#VW-3">VW-3</a> (data-context-path con EL raw — `&lt;c:url&gt;` ausente), <a href="#VW-23">VW-23</a> ('$' hardcoded en modal)
│       │   ├── error/{400,403,404,413,500}.jsp                   ✅
│       │   ├── favorites/favorites.jsp                           ✅
│       │   ├── history/<a href="../../../../webapp/src/main/webapp/WEB-INF/views/history/list.jsp">list.jsp</a>                                ⚠️ <a href="#VW-10">VW-10</a> (fmt:formatDate pattern hardcoded — locale-fragile)
│       │   ├── landing/<a href="../../../../webapp/src/main/webapp/WEB-INF/views/landing/landing.jsp">landing.jsp</a>                              ❌ <a href="#V18">V18</a> (magic strings 'bariloche'/etc en c:choose), <a href="#V19">V19</a> (HEX literal en `&lt;paw:h1&gt;`), <a href="#VW-5">VW-5</a> (title hardcoded)
│       │   ├── layout/<a href="../../../../webapp/src/main/webapp/WEB-INF/views/layout/head.jsp">head.jsp</a>                                  ❌ <a href="#V2">V2</a> (~220 LOC inline script), <a href="#V21">V21</a> (CDN sin integrity en CSS), <a href="#VW-1">VW-1</a> (Bootstrap CSS link malformado `...&gt;` literal + sin integrity)
│       │   ├── location/<a href="../../../../webapp/src/main/webapp/WEB-INF/views/location/requestLocation.jsp">requestLocation.jsp</a>                   ❌ <a href="#VW-6">VW-6</a> (onclick="history.back()" inline)
│       │   ├── my-listings/products.jsp                          ❌ <a href="#V1">V1</a> (HEX color en JS inline)
│       │   ├── pauses/manage.jsp                                 ✅
│       │   ├── products/<a href="../../../../webapp/src/main/webapp/WEB-INF/views/products/detail.jsp">detail.jsp</a>                              ❌ <a href="#V1">V1</a> (HEX color en JS inline #fef3c7), <a href="#V2">V2</a> (script inline >100 LOC), <a href="#V16">V16</a> (JSON por concat EL), <a href="#C13">C13</a> (productDefaultAmount en string JS)
│       │   ├── profile/<a href="../../../../webapp/src/main/webapp/WEB-INF/views/profile/index.jsp">index.jsp</a>                                ❌ <a href="#V14">V14</a> (placeholder con EL crudo), <a href="#V15">V15</a> (CBU en data-original-value 2×)
│       │   ├── publish/<a href="../../../../webapp/src/main/webapp/WEB-INF/views/publish/publishProduct.jsp">publishProduct.jsp</a>                       ❌ <a href="#VW-7">VW-7</a> (onclick="goBackOrHome()" inline + ~22 LOC `&lt;script&gt;` inline)
│       │   ├── rent/
│       │   │   ├── <a href="../../../../webapp/src/main/webapp/WEB-INF/views/rent/manage.jsp">manage.jsp</a>                                     ❌ <a href="#VW-8">VW-8</a> (`&lt;html lang="es"&gt;` hardcoded), <a href="#VW-9">VW-9</a> (4 onclick para payment lightbox), <a href="#VW-22">VW-22</a> ('$' fallback hardcoded en :386)
│       │   │   └── <a href="../../../../webapp/src/main/webapp/WEB-INF/views/rent/review.jsp">review.jsp</a>                                     ⚠️ <a href="#VW-8">VW-8</a> (lang hardcoded), <a href="#V17">V17</a> (maxlength 500 duplicado)
│       │   └── statistics/<a href="../../../../webapp/src/main/webapp/WEB-INF/views/statistics/product.jsp">product.jsp</a>                            ❌ <a href="#V8">V8</a>/V9/V20 (geometría SVG en JSP, `Month.toString()` sin locale), <a href="#VW-11">VW-11</a> (fn:substring(monthName,0,3) locale-fragile)
│       └── WEB-INF/tags/
│           ├── admin-reports-list-modal.tag                      ✅
│           ├── <a href="../../../../webapp/src/main/webapp/WEB-INF/tags/admin-tabs.tag">admin-tabs.tag</a>                                 ❌ <a href="#I5">I5</a> (aria-label inglés), <a href="#VW-12">VW-12</a> (mismo issue)
│           ├── auth-navbar.tag                                   ❌ <a href="#C22">C22</a> ("RENT THE SLOPES" hardcoded)
│           ├── <a href="../../../../webapp/src/main/webapp/WEB-INF/tags/button.tag">button.tag</a>                                     ❌ <a href="#VW-13">VW-13</a> (expone atributo `onclick` — causa raíz de inline handlers en todo el codebase)
│           ├── <a href="../../../../webapp/src/main/webapp/WEB-INF/tags/calendar.tag">calendar.tag</a>                                   ❌ <a href="#V2">V2</a> (556 LOC inline script)
│           ├── confirm-modal.tag, feedback-modal.tag             ✅
│           ├── dropdown.tag, filter-*.tag, form-section.tag      ✅
│           ├── footer.tag                                        ❌ <a href="#C22">C22</a> (brand hardcoded)
│           ├── h1.tag                                            ❌ <a href="#V19">V19</a> (acepta atributo `color` HEX en lugar de design tokens)
│           ├── h2.tag, h3.tag, h4.tag, p.tag                     ✅
│           ├── <a href="../../../../webapp/src/main/webapp/WEB-INF/tags/image-carousel.tag">image-carousel.tag</a>                             ❌ <a href="#VW-14">VW-14</a> (9 onclick handlers en ~50 LOC), <a href="#VW-15">VW-15</a> (60 LOC inline `&lt;script&gt;`), <a href="#VW-16">VW-16</a> (`${ctx}/images/...` en lugar de `&lt;c:url&gt;`)
│           ├── <a href="../../../../webapp/src/main/webapp/WEB-INF/tags/image-gallery.tag">image-gallery.tag</a>                              ❌ <a href="#VW-17">VW-17</a> (onclick="showImage(${image.id})" inline + dependencia global con image-carousel)
│           ├── image-upload.tag                                  ✅
│           ├── <a href="../../../../webapp/src/main/webapp/WEB-INF/tags/lang-toggle.tag">lang-toggle.tag</a>                                ❌ <a href="#C23">C23</a>/V22 (emoji flag switch en JSP)
│           ├── location-card.tag                                 ⚠️ comentarios y placeholders hardcoded
│           ├── <a href="../../../../webapp/src/main/webapp/WEB-INF/tags/modal.tag">modal.tag</a>                                      ❌ <a href="#V2">V2</a> (188 LOC inline script)
│           ├── <a href="../../../../webapp/src/main/webapp/WEB-INF/tags/navbar.tag">navbar.tag</a>                                     ❌ <a href="#C22">C22</a> (brand hardcoded)
│           ├── notification-dot.tag                              ✅
│           ├── <a href="../../../../webapp/src/main/webapp/WEB-INF/tags/pagination.tag">pagination.tag</a>                                 ❌ <a href="#VW-18">VW-18</a> (URLs concatenadas con `${baseUrl}&amp;page=${i}` — `&lt;c:url&gt;+&lt;c:param&gt;` ausente)
│           ├── <a href="../../../../webapp/src/main/webapp/WEB-INF/tags/price.tag">price.tag</a>                                      ⚠️ <a href="#VW-22">VW-22</a> ('$' fallback hardcoded en :13)
│           ├── <a href="../../../../webapp/src/main/webapp/WEB-INF/tags/product-attribute-total.tag">product-attribute-total.tag</a>                    ⚠️ <a href="#VW-22">VW-22</a> ('$' hardcoded en :22)
│           ├── product-attribute.tag, product-attributes-grid.tag ✅
│           ├── product-badge.tag                                 ✅
│           ├── <a href="../../../../webapp/src/main/webapp/WEB-INF/tags/product-card.tag">product-card.tag</a>                               ❌ <a href="#V17">V17</a> (alt hardcoded), <a href="#VW-19">VW-19</a> (6 inline handlers), <a href="#VW-19">VW-19</a>' (45 LOC inline `&lt;script&gt;`), V32 (alt fallback Spanish-only)
│           ├── <a href="../../../../webapp/src/main/webapp/WEB-INF/tags/product-details-fields.tag">product-details-fields.tag</a>                     ❌ <a href="#VW-20">VW-20</a> (~100 LOC inline `&lt;script&gt;` para special prices)
│           ├── product-images-section.tag                        ✅
│           ├── <a href="../../../../webapp/src/main/webapp/WEB-INF/tags/rent-action-panel.tag">rent-action-panel.tag</a>                          ❌ <a href="#V2">V2</a> (259 LOC inline script)
│           ├── <a href="../../../../webapp/src/main/webapp/WEB-INF/tags/rent-card.tag">rent-card.tag</a>                                  ❌ <a href="#VW-21">VW-21</a> (4 inline handlers + 18 LOC `&lt;script&gt;` con flag global `__pcNavInit`), <a href="#VW-22">VW-22</a> (date pattern hardcoded)
│           ├── rent-status-badge.tag                             ✅
│           ├── <a href="../../../../webapp/src/main/webapp/WEB-INF/tags/rent-tabs.tag">rent-tabs.tag</a>                                  ⚠️ <a href="#VW-24">VW-24</a> (10 LOC inline `&lt;script&gt;` — pequeño)
│           ├── <a href="../../../../webapp/src/main/webapp/WEB-INF/tags/rent-total-price.tag">rent-total-price.tag</a>                           ⚠️ <a href="#VW-22">VW-22</a> ('$' fallback hardcoded en :11)
│           ├── search-bar.tag                                    ✅
│           ├── stat-card.tag                                     ✅
│           ├── text-input.tag                                    ✅
│           └── theme-toggle.tag                                  ✅
│
└── tests/
    ├── persistence/src/test/java/.../persistence/
    │   ├── ImageJpaDaoTest.java                                  ❌ <a href="#T3">T3</a> (Arrange usa JdbcTemplate.update + queryForObject en Assert)
    │   ├── ProductViewJpaDaoTest.java                            ❌ <a href="#T4">T4</a> (2 llamadas en Exercise; Arrange usa otro método del DAO)
    │   ├── ProductJpaDaoTest.java                                ❌ <a href="#T4">T4</a> (2 llamadas en Exercise)
    │   ├── BlockJpaDaoTest.java                                  ❌ <a href="#T5">T5</a> (deleteBlock sin countRowsInTableWhere)
    │   ├── RentJdbcDaoTest.java                                  ❌ <a href="#C3">C3</a> (zombi — 4 líneas)
    │   └── (faltan) AdminActionJpaDaoTest, LocationJpaDaoTest, ReportJpaDaoTest    ❌ <a href="#T2">T2</a>
    └── services/src/test/java/.../services/
        ├── ImageServiceImplTest.java                             ❌ <a href="#T6">T6</a> (tests de passthrough), <a href="#T7">T7</a> (lenient+doThrow como verify encubierto)
        ├── FavoriteServiceImplTest.java                          ❌ <a href="#T6">T6</a> (passthrough tests con comentario explícito), <a href="#T8">T8</a> (faltan ForbiddenException/ResourceNotFoundException tests)
        ├── ProductImageServiceImplTest.java                      ❌ <a href="#T7">T7</a>
        ├── PriceServiceImplTest.java                             ❌ <a href="#T6">T6</a>
        ├── ProductServiceImplTest.java                           ❌ <a href="#T9">T9</a> (cero cobertura business logic createProduct/updateProduct/updateStatus)
        ├── ProductStatisticsServiceImplTest.java                 ❌ <a href="#T10">T10</a> (test comentado, ForbiddenException sin cobertura)
        ├── EmailServiceImplTest.java                             ❌ <a href="#T11">T11</a> (solo exception path, cero happy)
        └── (faltan) AdminActionServiceImplTest, LocationServiceImplTest, ReportServiceImplTest    ❌ <a href="#T2">T2</a>

</pre>

---

## OVERVIEW — Cómo navegar este documento

Cada ❌ / ⚠️ del TREE arriba es un **intralink clickable**: al hacer click en el ID (ej. `S1`, `CTRL-25`, `VW-14`) saltás a la fila correspondiente en la tabla.

Estructura del resto del documento:

| Sección | Contenido | Saltar a |
|---|---|---|
| **TABLA DE HALLAZGOS** | Las 79 entradas de la pasada V2: ID, severidad, área, descripción corta, archivo:línea y **link al plan individual** (cuando existe) o `_(inline)_` si el fix es trivial. Cada fila tiene un `<a id="ID">` que recibe los intralinks del TREE. | [↓ Tabla V2](#tabla-hallazgos) |
| **SECCIONES DETALLADAS — CRÍTICOS** | Detalle expandido de los 7 hallazgos bloqueantes (S1, S2, S3, S4, S5, S7, B3): código actual, exploit/cadena, justificación contra `docs/<archivo>.md`, fix recomendado, link al plan en `critica/`. | [↓ Críticos](#criticos) |
| **SECCIONES DETALLADAS — ALTOS** | Resumen + link al plan dedicado para cada ALTA con plan en `alta/` (A1, A3, A6, A8, A10, A12, A15/A17, A16, A20, B1, I1-I3, V1/V2, T2, S8, CTRL-25, VAL-4-6, VW-13-21). | [↓ Altos](#altos) |
| **SECCIONES DETALLADAS — MEDIOS / BAJOS** | Listado con highlights — fixes triviales de 1-5 líneas; la descripción en la tabla alcanza para resolverlos. | [↓ Medios/Bajos](#medios-bajos) |
| **Apéndice A — Descartados** | 5 hallazgos rechazados durante validación (CSRF, falsos positivos i18n, observaciones no bloqueantes). | [↓ A](#apendice-a) |
| **Apéndice B — Verificación de build** | `mvn clean compile` + `mvn test` post-fixes, con checks específicos para los hallazgos V2.1. | [↓ B](#apendice-b) |
| **Apéndice C — Glosario** | Mapping de cada finding a su `docs/<archivo>.md` de referencia. | [↓ C](#apendice-c) |
| **ADENDA V2.1** | 144 hallazgos adicionales sobre `webapp/` (controllers, forms, validators, JSPs, tags, auth/dto/util). Incluye su propio TREE expandido, tabla con Plan column y secciones detalladas para los 13 ALTOS nuevos (CTRL-11, CTRL-22, CTRL-25/26, AUTH-1, AUTH-4, EXC-1, DTO-1/2, VAL-1/4-6/11, FORM-1/2/3/6/13, VW-1/13-21). | [↓ Adenda](#adenda) |

**Severidad consolidada post-V2.1: 223 hallazgos** → 🔴 7 CRÍTICOS · 🟠 72 ALTOS · 🟡 92 MEDIOS · ⚪ 52 BAJOS · ⛔ 5 descartados.

**Planes existentes** (24 archivos en `critica/` + `alta/`): 7 para CRÍTICOS (S1, S2, S3, S4, S5, S7, B3) y 17 para ALTOS (A1, A3, A6, A8, S8, A10, A12, A15/A17, A16, A20, B1, I1-I3, V1/V2, T2, CTRL-25/26, VAL-4/5/6, VW-13-21). El resto de ALTOS/MEDIOS/BAJOS tiene la descripción y el fix recomendado **inline** en la tabla.

---

<a id="tabla-hallazgos"></a>
## TABLA DE HALLAZGOS

| ID | Sev | Área | Descripción corta | Archivo:línea | Plan |
|----|-----|------|-------------------|---------------|------|
| <a id="S1"></a>**S1** | CRÍTICA | Seguridad | Escalación a `ROLE_ADMIN` vía `/register` con email invitado | `UserJpaDao.java:44-55` + `UserServiceImpl.java:213-244` + `LoginController.java:80-89` | [`01_S1_admin-invite-hijack`](critica/plan_01_S1_admin-invite-hijack.md) |
| <a id="S2"></a>**S2** | CRÍTICA | Build/Config | `hibernate.show_sql=true` cableado en `WebConfig` (prod) | `WebConfig.java:196-197` | [`02_S2_hibernate-show-sql`](critica/plan_02_S2_hibernate-show-sql.md) |
| <a id="S3"></a>**S3** | CRÍTICA | Layering | `@ResponseStatus` en exception types short-circuitea `GlobalExceptionHandler` | `ResourceNotFoundException.java:6` + `ForbiddenException.java:6` | [`03_S3_response-status-exceptions`](critica/plan_03_S3_response-status-exceptions.md) |
| <a id="S4"></a>**S4** | CRÍTICA | Layering | `services/pom.xml` depende de `persistence` directo (no `persistence-contracts`) | `services/pom.xml:42-48` | [`04_S4_services-pom-persistence-dep`](critica/plan_04_S4_services-pom-persistence-dep.md) |
| <a id="S5"></a>**S5** | CRÍTICA | Seguridad | Catálogo no filtra por `provider.enabled` → productos de deactivated quedan visibles | `ProductJpaDao.java:250-280` | [`05_S5_catalog-deactivated-providers`](critica/plan_05_S5_catalog-deactivated-providers.md) |
| <a id="S7"></a>**S7** | CRÍTICA | Robustez | `EmailServiceImpl`: 20 métodos `@Async` con `try/catch` solo al `send()` interno; payload pre-send malformado pierde el mail silenciosamente | `EmailServiceImpl.java:125-700` | [`06_S7_email-async-error-swallow`](critica/plan_06_S7_email-async-error-swallow.md) |
| <a id="B3"></a>**B3** | CRÍTICA | Build/Config | Tabla `reports` declarada **dos veces** en `test/schema.sql` | `test/schema.sql:201,240` | [`07_B3_reports-table-duplicated`](critica/plan_07_B3_reports-table-duplicated.md) |
| <a id="S6"></a>**S6** | ALTA | Seguridad | `createUser` persiste email sin `trim().toLowerCase()`; `findByEmail` sí normaliza → usuario en mayúsculas no puede loguear | `UserServiceImpl.java:63` | _(inline)_ |
| <a id="S8"></a>**S8** | ALTA | Seguridad | `SecurityContextHolder` fuera de `webapp.auth`/`CurrentUserAdvice` (3 archivos) | `CurrentPasswordMatchesValidator.java:24`, `NotSelfProviderValidator.java:51`, `PersistingLocaleChangeInterceptor.java:60` | [`05_S8_security-context-validators`](alta/plan_05_S8_security-context-validators.md) |
| <a id="S9"></a>**S9** | ALTA | Seguridad | `DisabledException` mapeada a `/login?error=unverified` mezcla "no verificó email" con "deactivated por admin" | `WebAuthConfig.java:auth handlers` + `auth/login.jsp` | _(inline)_ |
| <a id="A1"></a>**A1** | ALTA | Performance | N+1 en dashboard: `RentJpaDao.fetchByIds` sin `JOIN FETCH` + lazy `product/block/renter` en `RentData.of` | `RentJpaDao.java:417-421` + `RentServiceImpl.java:411-431` | [`01_A1_rent-dashboard-n1`](alta/plan_01_A1_rent-dashboard-n1.md) |
| <a id="A2"></a>**A2** | ALTA | Layering | `cancelRent` rompe patrón uniforme `@PreAuthorize("@rentAccessHandler...")` | `RentServiceImpl.java:211-227` | _(inline)_ |
| <a id="A3"></a>**A3** | ALTA | Atomicidad | Emails `@Async` disparados desde dentro de `@Transactional` (10+ sitios) → race contra commit | `RentServiceImpl.java:88,151,160,185,196,205,225,234` + `ReportServiceImpl.java:89,103` | [`02_A3_emails-pre-commit`](alta/plan_02_A3_emails-pre-commit.md) |
| <a id="A4"></a>**A4** | ALTA | Atomicidad | Race condition en `createRent`: check de overlap solo en validator, no en service dentro de transacción | `RentServiceImpl.java:79-90` + `RentAvailabilityValidator.java:24` | _(inline)_ |
| <a id="A5"></a>**A5** | ALTA | Layering | `RentServiceImpl.findOwnedByX` retorna `Optional` y no tira `ForbiddenException` — inconsistente con `ProductServiceImpl.getOwnedProduct` | `RentServiceImpl.java:106-123` | _(inline)_ |
| <a id="A6"></a>**A6** | ALTA | Layering | 10 handlers usan `@AuthenticationPrincipal AuthUser` en vez de `@ModelAttribute("loggedUser") User` | `RentRequestController.java:65,87,102,122,138,156,169,176` + `DashboardController.java:41,53` | [`03_A6_logged-user-modelattribute`](alta/plan_03_A6_logged-user-modelattribute.md) |
| <a id="A7"></a>**A7** | ALTA | Servicios | `@PreAuthorize` en `RentServiceImpl` (9 ocurrencias) duplica reglas que ya están en `WebAuthConfig` | `RentServiceImpl.java:78-231` | _(inline)_ |
| <a id="A8"></a>**A8** | ALTA | Persistencia | `product_views` sin `UNIQUE(product_id, user_id)` → race condition latente al recordView concurrente | `V27__add_product_views.sql` + `test/schema.sql` | [`04_A8_product-views-unique`](alta/plan_04_A8_product-views-unique.md) |
| <a id="A9"></a>**A9** | ALTA | Persistencia | `ImageJdbcDao` sigue siendo `@Repository` activo (paralelo a `ImageJpaDao @Primary`) | `ImageJdbcDao.java` | _(inline)_ |
| <a id="A10"></a>**A10** | ALTA | Modelo | 3 definiciones de eligibility para review incoherentes; renter en `RETURN_PENDING` ve CTA, postea → 400 | `ReviewServiceImpl.java` (3 métodos) + `RentData.isFinished` | [`06_A10_review-eligibility-coherence`](alta/plan_06_A10_review-eligibility-coherence.md) |
| <a id="A11"></a>**A11** | ALTA | Atomicidad | `AlreadyReviewedException` inalcanzable: catch de `DuplicateKeyException` (JDBC) sobre DAO JPA; `ProductControllerAdvice` scope no cubre `RentRequestController` | `ReviewServiceImpl.java:99-100` + `ProductControllerAdvice.java:25` | _(inline)_ |
| <a id="A12"></a>**A12** | ALTA | Seguridad | Servicios admin (`promoteToAdmin`, `adminForcePause/Delete/Resume`, `resolveReport`, `LocationService.approve/reject`) sin `@PreAuthorize` defensivo | `UserServiceImpl.java`, `ProductServiceImpl.java`, `ReportServiceImpl.java`, `LocationServiceImpl.java` | [`07_A12_admin-services-preauthorize`](alta/plan_07_A12_admin-services-preauthorize.md) |
| <a id="A13"></a>**A13** | ALTA | Layering | `DashboardController.computeReviewableRentIds` business logic en controller | `DashboardController.java:107-117` | _(inline)_ |
| <a id="A14"></a>**A14** | ALTA | Layering | `RentRequestController.respond` invoca `findOwnedByProvider` (descarta result) + `respondToRent` → ownership duplicado | `RentRequestController.java:122-132` | _(inline)_ |
| <a id="A15"></a>**A15** | ALTA | Pag/Search | `CatalogController` no clampea `page > totalPages` → muestra empty state aunque haya productos | `CatalogController.java:99,124` | [`08_A15-A17_page-clamping`](alta/plan_08_A15-A17_page-clamping.md) |
| <a id="A16"></a>**A16** | ALTA | Performance | N+1 en `CatalogController.resolveLocationSlugs`: invoca `locationService.findBySlug` 1× por slug en loop | `CatalogController.java:145-153` | [`09_A16_location-slugs-batch`](alta/plan_09_A16_location-slugs-batch.md) |
| <a id="A17"></a>**A17** | ALTA | Pag/Search | `HistoryController` no clampea `page > totalPages` (mismo anti-pattern que A15) | `HistoryController.java` | [`08_A15-A17_page-clamping`](alta/plan_08_A15-A17_page-clamping.md) |
| <a id="A18"></a>**A18** | ALTA | Layering | `AdminController.reportDetail` orquesta 6 fuentes + `try/catch (ResourceNotFoundException)` → debería ser `ReportService.getReportDetail` | `AdminController.java:321-359` | _(inline)_ |
| <a id="A19"></a>**A19** | ALTA | Vista | Flash attribute mismatch: controller setea `responseError` pero JSP lee `rentStateError` | `RentRequestController.java:124` + `dashboard/rents-list.jsp:37` | _(inline)_ |
| <a id="A20"></a>**A20** | ALTA | Servicios | `updateStatus` sin validar transitions: POST manual a `/products/{id}/status` con `ACTIVE` revive producto DELETED | `ProductServiceImpl.java:276-281` | [`10_A20_product-status-transitions`](alta/plan_10_A20_product-status-transitions.md) |
| <a id="A21"></a>**A21** | ALTA | Persistencia | Reports duplicados no se previenen: sin `UNIQUE(product_id, reporter_user_id)`; `findProductReportCounts` cuenta repeticiones | `V26__create_reports_table.sql` | _(inline)_ |
| <a id="A22"></a>**A22** | ALTA | Performance | `EditProductController.java:57` invoca `getOwnedProduct` y luego `ProductServiceImpl.updateProduct:219` lo invoca otra vez → 2 queries por edit | `EditProductController.java:57` + `ProductServiceImpl.java:219` | _(inline)_ |
| <a id="A23"></a>**A23** | ALTA | Layering | `try/catch (NoPriceForRentRangeException)` pisa `GlobalExceptionHandler` que mapea a 500 | `ProductController.java:116-121` | _(inline)_ |
| <a id="A24"></a>**A24** | ALTA | Seguridad | `FavoritesController.safeRedirect` duplica `AuthSupport.sanitizeInternalUrl` (sin sanitizar CRLF/`..`) | `FavoritesController.java:66-92` | _(inline)_ |
| <a id="A25"></a>**A25** | ALTA | Calidad | `FavoritesController` único controller con `@PathVariable final Long productId` sin nombre explícito | `FavoritesController.java:45,56` | _(inline)_ |
| <a id="B1"></a>**B1** | ALTA | Atomicidad | Schema drift: `chk_product_status` no incluye `PENDING_LOCATION` (introducido por V29) | `test/schema.sql:87` | [`11_B1_schema-drift-pending-location`](alta/plan_11_B1_schema-drift-pending-location.md) |
| <a id="B2"></a>**B2** | ALTA | Build/Config | `.gitignore` raíz no ignora `*.iml`, `.vscode/`, `bin/`, `out/`, `webapp/logs/`, `PVS-Studio/` | `.gitignore` | _(inline)_ |
| <a id="B7"></a>**B7** | ALTA | Build/Config | Jackson usado en `WebConfig.java:49,161` pero no declarado en ningún pom → confía en transitiva | `webapp/pom.xml` | _(inline)_ |
| <a id="I1"></a>**I1** | ALTA | i18n | 10 keys de `admin/locations` ausentes en EN y FR (UI rota) | `messages_en.properties`, `messages_fr.properties` | [`12_I1-I3_i18n-drift`](alta/plan_12_I1-I3_i18n-drift.md) |
| <a id="I2"></a>**I2** | ALTA | i18n | 11 keys `email.location-approved/rejected.*` ausentes en EN y FR → emails fallan dentro de `@Async` | `messages_en/fr.properties` | [`12_I1-I3_i18n-drift`](alta/plan_12_I1-I3_i18n-drift.md) |
| <a id="I3"></a>**I3** | ALTA | i18n | 13 keys ausentes en FR (incluye `myHistory.*` + `navbar.notification` + `admin.tabs.notification`) | `messages_fr.properties` | [`12_I1-I3_i18n-drift`](alta/plan_12_I1-I3_i18n-drift.md) |
| <a id="M1"></a>**M1** | ALTA | Modelo | `User.java` 20+ setters públicos incluyendo `setRole`/`setEnabled` (vector privilege escalation por convención) | `User.java:178-197` | _(inline)_ |
| <a id="T2"></a>**T2** | ALTA | Testing | Beans activos sin tests: `AdminActionJpaDao`, `LocationJpaDao`, `ReportJpaDao`, `AdminActionServiceImpl`, `LocationServiceImpl.approve/reject`, `ReportServiceImpl` | `persistence/src/test/`, `services/src/test/` | [`14_T2_admin-layer-tests`](alta/plan_14_T2_admin-layer-tests.md) |
| <a id="T3"></a>**T3** | ALTA | Testing | `ImageJpaDaoTest:60-61`: read test usa `jdbcTemplate.update("INSERT...")` + `SELECT MAX(id)` en Assert (doble violación) | `ImageJpaDaoTest.java:60-61` | _(inline)_ |
| <a id="T4"></a>**T4** | ALTA | Testing | Dos llamadas al método bajo test en Exercise (`ProductViewJpaDaoTest:317-328`, `ProductJpaDaoTest:843-879`) | varios | _(inline)_ |
| <a id="T5"></a>**T5** | ALTA | Testing | `BlockJpaDao.deleteBlock` sin test con `countRowsInTableWhere` (error grave según corrector) | `BlockJpaDaoTest.java` | _(inline)_ |
| <a id="T9"></a>**T9** | ALTA | Testing | `ProductServiceImplTest` cero cobertura business logic (`createProduct`/`updateProduct`/`updateStatus`/`computeRentPrice`) | `ProductServiceImplTest.java` | _(inline)_ |
| <a id="V1"></a>**V1** | ALTA | Vista | HEX colors y `style.fontSize` cableados en JS inline de 4 JSPs (rompe design tokens + dark mode) | `products/detail.jsp:530,553`, `admin/products.jsp:214,243`, `my-listings/products.jsp:120,153` | [`13_V1-V2_jsp-inline-scripts`](alta/plan_13_V1-V2_jsp-inline-scripts.md) |
| <a id="V2"></a>**V2** | ALTA | Vista | `<script>` inline masivo: `calendar.tag` 556 LOC + `rent-action-panel.tag` 259 LOC + `head.jsp` ~220 LOC + `modal.tag` 188 LOC | `tags/calendar.tag`, `tags/rent-action-panel.tag`, `tags/modal.tag`, `WEB-INF/views/head.jsp` | [`13_V1-V2_jsp-inline-scripts`](alta/plan_13_V1-V2_jsp-inline-scripts.md) |
| <a id="V3"></a>**V3** | ALTA | Vista | `<c:out>` en JS string literal (`admin/users.jsp:411-412`) — i18n con apostrofe rompe el JS | `admin/users.jsp:411-412` | _(inline)_ |
| <a id="V13"></a>**V13** | ALTA | Vista | `UpdateAddressForm`, `UpdateNameForm`, `UpdateSurnameForm` sin `@Pattern` → payload `<script>` aceptable | `UpdateAddressForm.java`, `UpdateNameForm.java`, `UpdateSurnameForm.java` | _(inline)_ |
| <a id="V14"></a>**V14** | ALTA | Vista | `profile/index.jsp:191,370` placeholder con EL crudo en atributo HTML (sin `<c:out>` / `fn:escapeXml`) | `profile/index.jsp:191,370` | _(inline)_ |
| <a id="V15"></a>**V15** | ALTA | Vista | CBU del usuario aparece **dos veces** en HTML rendered (`<form:input value>` + `data-original-value`) | `profile/index.jsp:369` | _(inline)_ |
| <a id="M2"></a>**M2** | MEDIA | Modelo | `User.java:88` `boolean enabled = true` inicializado en declaración + ausencia en `Builder` (orden de Hibernate gana, frágil) | `User.java:88` | _(inline)_ |
| <a id="M3"></a>**M3** | MEDIA | Modelo | `Product.java:84-92` `@Transient effectivePrice/defaultPrice/effectiveSpecialPrices` hidratados out-of-band | `Product.java:84-92` | _(inline)_ |
| <a id="M4"></a>**M4** | MEDIA | Modelo | `Rent.java:28-38` LAZY `product/block/renter` sin estrategia de fetch → N+1 (relacionado con A1) | `Rent.java:28-38` | _(inline)_ |
| <a id="M5"></a>**M5** | MEDIA | Modelo | `Location.setSlug/setStatus` debería ser `approve()/reject()` (transición de estado, no setter individual) | `Location.java:74-75` | _(inline)_ |
| <a id="M6"></a>**M6** | MEDIA | Modelo | `Report` 4 setters consecutivos para resolver/rechazar → debería ser `resolve(...)`/`reject(...)` | `Report.java:87-90` | _(inline)_ |
| <a id="M7"></a>**M7** | MEDIA | Layering | 4 exceptions en `models/exception/` lanzadas solo desde services — deberían vivir en `service-contracts/exceptions/` | `models/exception/*.java` | _(inline)_ |
| <a id="L1"></a>**L1** | MEDIA | Vista | `ProductStatisticsServiceImpl.java:167-170` strings UI hardcoded ("Activas"/"Finalizadas"/"Expiradas"/"Rechazadas") | `ProductStatisticsServiceImpl.java:167-170` | _(inline)_ |
| <a id="L2"></a>**L2** | MEDIA | Layering | `ProductImageServiceImpl` y `ProductStatisticsServiceImpl` sin SLF4J logger | varios | _(inline)_ |
| <a id="L3"></a>**L3** | MEDIA | Layering | `EmailServiceImpl` constructor con `@Lazy UserService` — ciclo bidireccional (limpio sería que los 4 métodos reciban email/name/locale resueltos) | `EmailServiceImpl.java:73` | _(inline)_ |
| <a id="L4"></a>**L4** | MEDIA | Vista | `WebAuthConfig.java:115` `SecurityContextHolder.getContext()` en authenticationEntryPoint — aceptable pero podría moverse a `webapp.auth` | `WebAuthConfig.java:115` | _(inline)_ |
| <a id="L5"></a>**L5** | MEDIA | Layering | `parseLocale` duplicado en 6 services + ~30 inline `Locale.forLanguageTag("es")` en EmailServiceImpl | varios | _(inline)_ |
| <a id="L6"></a>**L6** | MEDIA | Layering | `LocationServiceImpl.requestLocation` loggea `name='{}'` con input del user antes de moderación | `LocationServiceImpl.java:47` | _(inline)_ |
| <a id="L7"></a>**L7** | MEDIA | Atomicidad | `EmailServiceImpl.send()` traga `MessagingException` con `return` (anti-pattern void que silencia errores) | `EmailServiceImpl.java:1102` | _(inline)_ |
| <a id="L8"></a>**L8** | MEDIA | Layering | `ReportServiceImpl:68-73` catch-and-rethrow ruido (catch `ResourceNotFoundException` para retirar mismo exception) | `ReportServiceImpl.java:68-73` | _(inline)_ |
| <a id="C1"></a>**C1** | MEDIA | Persistencia | `ImageJdbcDao` zombi `@Repository` activo paralelo a `ImageJpaDao @Primary` | `ImageJdbcDao.java` | _(inline)_ |
| <a id="C2"></a>**C2** | MEDIA | Persistencia | `ProductImagesJdbcDao` RowMapper inline (líneas 48-51, 89-103), no `private static final` | `ProductImagesJdbcDao.java` | _(inline)_ |
| <a id="C3"></a>**C3** | MEDIA | Calidad | 5 DAOs JDBC completamente comentados (~786 líneas Java muerta): `RentJdbcDao`, `FavoriteJdbcDao`, `PriceJdbcDao`, `ProductJdbcDao`, `ReviewJdbcDao` | varios | _(inline)_ |
| <a id="C4"></a>**C4** | MEDIA | Calidad | `LocationServiceImpl.FEATURED_IDS = {1L,2L,3L,4L}` hardcoded — debe ser columna `is_featured` | `LocationServiceImpl.java:104-105` | _(inline)_ |
| <a id="C5"></a>**C5** | MEDIA | Calidad | `LocationServiceImpl.approve/reject` con accesos lazy load `location.getRequester()` + email pre-commit | `LocationServiceImpl.java:75-79` | _(inline)_ |
| <a id="C6"></a>**C6** | MEDIA | Calidad | Loggers en `LoginController`/`VerifyEmailController`/`PasswordResetController` usan DEBUG para eventos que deberían INFO | varios | _(inline)_ |
| <a id="C7"></a>**C7** | MEDIA | Calidad | `CatalogController.filterQueryString` sin URL-encoding (un `&` en la búsqueda rompe paginación) | `CatalogController.java:207,218-220` | _(inline)_ |
| <a id="C8"></a>**C8** | MEDIA | Calidad | `AuthSupport` vive en `webapp.controller` pero manipula `SecurityContextHolder` — pertenece a `webapp.auth` | `AuthSupport.java` | _(inline)_ |
| <a id="C9"></a>**C9** | MEDIA | Layering | `NotSelfProviderValidator` duplica regla de `RentAccessHandler.canCreateRent` | `NotSelfProviderValidator.java` | _(inline)_ |
| <a id="C10"></a>**C10** | MEDIA | Calidad | `@PasswordMatch` y `@PasswordsMatch` duplicados (uno hardcoded a `RegisterForm`, otro genérico) | `PasswordMatch.java` + `PasswordsMatch.java` | _(inline)_ |
| <a id="C11"></a>**C11** | MEDIA | Calidad | `ResendVerifyEmailForm` sin `@NotBlank`/`@Email`; `VerifyEmailController.resend` sin `@Valid+BindingResult` | `ResendVerifyEmailForm.java` + `VerifyEmailController.java` | _(inline)_ |
| <a id="C12"></a>**C12** | MEDIA | Calidad | `@ExistingProductId` declarado pero no usado | `ExistingProductId.java` + Validator | _(inline)_ |
| <a id="C13"></a>**C13** | MEDIA | Vista | `productCanonicalUrl`/`productDefaultAmount`/`currencySymbol` como strings JS literales en lugar de `data-*` escapados | `products/detail.jsp` | _(inline)_ |
| <a id="C14"></a>**C14** | MEDIA | Persistencia | `User.deactivatedByUserId` es `Long` crudo en lugar de `@ManyToOne User` | `User.java` | _(inline)_ |
| <a id="C15"></a>**C15** | MEDIA | Persistencia | `Rent.price` mapeado con `@JoinColumn(name="price_id")` pero nunca seteado en `RentJpaDao.createRent` | `Rent.java` + `RentJpaDao.java` | _(inline)_ |
| <a id="C16"></a>**C16** | MEDIA | Persistencia | `FavoriteJpaDao.addFavorite` SQL no-portable (`SELECT ... FROM (VALUES(0)) AS dual(x) WHERE NOT EXISTS ...`) | `FavoriteJpaDao.java` | _(inline)_ |
| <a id="C17"></a>**C17** | MEDIA | Persistencia | `ProductImagesJdbcDao.findByProductId` SELECTs `i.bytes` pero el RowMapper no usa la columna (carga blobs en vano) | `ProductImagesJdbcDao.java` | _(inline)_ |
| <a id="C18"></a>**C18** | MEDIA | Persistencia | `ImageJpaDao.grantAccess(imageId, Collection<userIds>)` ejecuta un INSERT por usuario en loop | `ImageJpaDao.java` | _(inline)_ |
| <a id="V4"></a>**V4** | MEDIA | Vista | ~30 inline event handlers (`onclick=`, `onchange=`, `onsubmit=`, `oninput=`) en 14+ archivos JSP/tag | varios | _(inline)_ |
| <a id="V5"></a>**V5** | MEDIA | Vista | XSS posible en `admin/users.jsp:260-261` `<img alt="${userAvatarAlt}">` donde alt viene de `<spring:message arguments="${u.email}">` sin escape | `admin/users.jsp:260-261` | _(inline)_ |
| <a id="V6"></a>**V6** | MEDIA | Vista | `ReportServiceImpl.resolveReport` redirige a `rejectReport` cuando `NO_ACTION` — rompe su propio contrato | `ReportServiceImpl.java:215-218` | _(inline)_ |
| <a id="V7"></a>**V7** | MEDIA | Vista | `components.css` (7336 LOC) marcado `/*DEPRECATED*/` con ~50 `!important` commented | `components.css` | _(inline)_ |
| <a id="V8"></a>**V8** | MEDIA | Vista | Geometría SVG calculada en JSP (`${251.33 - slice.dashLength}`); `Month.toString()` JAN/FEB sin locale | `stats/*.jsp` | _(inline)_ |
| <a id="V9"></a>**V9** | MEDIA | Vista | `${slice.cssClass}`/`${swatchClass}`/`${cellClass}` en atributos HTML sin `<c:out>` | `stats/*.jsp` | _(inline)_ |
| <a id="V10"></a>**V10** | MEDIA | Vista | Pattern `'<c:out value="${x}"/>'` en `<script>` no JS-escapa (admin/users.jsp:411-412) — duplicado con V3 | `admin/users.jsp` | _(inline)_ |
| <a id="V11"></a>**V11** | MEDIA | Vista | `RentRequestController.respond:123-126` redirect en BindingResult error (debería render view) | `RentRequestController.java:123-126` | _(inline)_ |
| <a id="V12"></a>**V12** | MEDIA | Pag/Search | `FavoritesController.addFavorite` con productId inexistente → 404; `removeFavorite` → DELETE no-op silencioso (inconsistente) | `FavoritesController.java:50,61` | _(inline)_ |
| <a id="V16"></a>**V16** | MEDIA | Vista | `detail.jsp:72` JSON construido por concatenación EL en lugar de `ObjectMapper` | `products/detail.jsp:72` | _(inline)_ |
| <a id="V17"></a>**V17** | MEDIA | Vista | Texto hardcodeado en `alt` del fallback de imagen ("Imagen del producto:") en `product-card.tag:70` | `product-card.tag:70` | _(inline)_ |
| <a id="V18"></a>**V18** | MEDIA | Vista | Magic strings `'bariloche'/'san-martin'/'mendoza'/'ushuaia'` en `c:choose` de `landing.jsp:48-64` | `landing/landing.jsp:48-64` | _(inline)_ |
| <a id="V19"></a>**V19** | MEDIA | Vista | `<paw:h1 color="#ffffff" />` literal HEX en lugar de design token | `landing/landing.jsp:32` | _(inline)_ |
| <a id="V20"></a>**V20** | MEDIA | Vista | Charts svg JSP-aritmética + `Month.toString()` sin locale + fallback logic en JSP | `stats/*.jsp` | _(inline)_ |
| <a id="V21"></a>**V21** | MEDIA | Vista | CDN Bootstrap CSS sin `integrity=` (solo el JS lo tiene) | `head.jsp:40-41` | _(inline)_ |
| <a id="B4"></a>**B4** | MEDIA | Build/Config | `service-contracts/pom.xml` declara `spring-web` — debería ser technology-agnostic | `service-contracts/pom.xml:24-27` | _(inline)_ |
| <a id="B5"></a>**B5** | MEDIA | Build/Config | `web.xml:64-81` `MultipartFilter` con justificación CSRF; CSRF está disabled — dead config con comentario engañoso | `web.xml:64-81` | _(inline)_ |
| <a id="B6"></a>**B6** | MEDIA | Build/Config | `<url>http://www.example.com</url>` con FIXME en TODOS los hijos pom | `*/pom.xml` | _(inline)_ |
| <a id="T1"></a>**T1** | MEDIA | Testing | `mockito-extensions/org.mockito.plugins.MockMaker = mock-maker-subclass` aceptable pero documentar (mockea finals) | `services/src/test/resources/` | _(inline)_ |
| <a id="T6"></a>**T6** | MEDIA | Testing | Service tests de passthrough al DAO (ImageServiceImplTest, FavoriteServiceImplTest×2, PriceServiceImplTest, UserServiceImplTest passthroughs) | varios | _(inline)_ |
| <a id="T7"></a>**T7** | MEDIA | Testing | `Mockito.lenient().doThrow(...)` como verify encubierto en ImageServiceImplTest:51,77,193; ProductImageServiceImplTest:70,131,149 | varios | _(inline)_ |
| <a id="T8"></a>**T8** | MEDIA | Testing | `FavoriteServiceImplTest` faltan tests de `ForbiddenException` (owner favoritea suyo), `ResourceNotFoundException`, normalization de address/cbu | `FavoriteServiceImplTest.java` | _(inline)_ |
| <a id="T10"></a>**T10** | MEDIA | Testing | `ProductStatisticsServiceImplTest:126-136` test comentado con TODO sin resolver — `ForbiddenException` sin cobertura | `ProductStatisticsServiceImplTest.java:126-136` | _(inline)_ |
| <a id="T11"></a>**T11** | MEDIA | Testing | `EmailServiceImplTest` solo exception paths; cero happy paths | `EmailServiceImplTest.java` | _(inline)_ |
| <a id="T12"></a>**T12** | MEDIA | Testing | ~10 tests de pagination en `ProductJpaDaoTest` asertan solo `totalCount` sin content ni metadata exacta | `ProductJpaDaoTest.java:511,525,540,555,664,676,691,706` | _(inline)_ |
| <a id="B8"></a>**B8** | BAJA | Build/Config | `logback-ext-spring:0.1.1` (2015) sin uso en `web.xml` | parent + webapp pom | _(inline)_ |
| <a id="B9"></a>**B9** | BAJA | Build/Config | `<finalName>webapp</finalName>` deliberado — no requiere fix | `webapp/pom.xml:164` | _(inline)_ |
| <a id="B10"></a>**B10** | BAJA | Build/Config | `webapp/pom.xml:213` `<path>8080</path>` en jetty-plugin 10.0.24 — opción inválida | `webapp/pom.xml:213` | _(inline)_ |
| <a id="C19"></a>**C19** | BAJA | Calidad | `UserDetailsService` (clase) tiene mismo nombre simple que la interfaz de Spring | `webapp/auth/UserDetailsService.java` | _(inline)_ |
| <a id="C20"></a>**C20** | BAJA | Calidad | `RentJdbcDaoTest.java` zombi (4 líneas comentadas — borrar junto con DAO) | `RentJdbcDaoTest.java` | _(inline)_ |
| <a id="C21"></a>**C21** | BAJA | Calidad | `User.getFavorites()` materializa lazy collection; ningún flujo lo usa | `User.java:99-105,174-176` | _(inline)_ |
| <a id="C22"></a>**C22** | BAJA | Calidad | Brand "RENT THE SLOPES" hardcoded en 3 tags (`footer.tag:31`, `navbar.tag:48`, `auth-navbar.tag:18`) | varios | _(inline)_ |
| <a id="C23"></a>**C23** | BAJA | Calidad | `lang-toggle.tag:31-34` emoji flag switch en JSP | `lang-toggle.tag:31-34` | _(inline)_ |
| <a id="C24"></a>**C24** | BAJA | Calidad | `RentProgressHelper:13-14` magic strings (`"future"`, `"active"`, `"done"`, `"error"`) | `RentProgressHelper.java:13-14` | _(inline)_ |
| <a id="C25"></a>**C25** | BAJA | Calidad | `AdminBootstrap.java:40` actor ID `0L` sin constante declarada | `AdminBootstrap.java:40` | _(inline)_ |
| <a id="C26"></a>**C26** | BAJA | Calidad | Magic numbers `FEATURED_IDS` (relacionado con C4) y `PAGE_SIZE` duplicado en 3 lugares | `LocationServiceImpl.java`, `ProductServiceImpl.java:131,148` | _(inline)_ |
| <a id="I4"></a>**I4** | BAJA | i18n | 19 keys huérfanas en `messages_fr.properties` (footer.howToPublish/howToRent, manage.status.payment_*, etc.) | `messages_fr.properties` | _(inline)_ |
| <a id="I5"></a>**I5** | BAJA | i18n | 3 `aria-label` hardcoded en inglés: `admin-tabs.tag:31`, `reports.jsp:63`, `reports-repeated.jsp:49` | varios | _(inline)_ |
| <a id="I6"></a>**I6** | BAJA | i18n | Anti-pattern `reviews.count.single` + `reviews.count.many` en lugar de ICU plural format | `messages*.properties` | _(inline)_ |
| <a id="V22"></a>**V22** | BAJA | Vista | `lang-toggle.tag` con emoji flag switch (mover a messages.properties) | `lang-toggle.tag:31-34` | _(inline)_ |

**Total V2 (pasada principal): 79 hallazgos** — **7 CRÍTICOS · 28 ALTOS · 30 MEDIOS · 14 BAJOS**
**Total post-V2.1 (con adenda webapp): 223 hallazgos** — **7 CRÍTICOS · 72 ALTOS · 92 MEDIOS · 52 BAJOS** (ver [ADENDA al final del documento](#adenda))

---

<a id="criticos"></a>
## SECCIONES DETALLADAS — CRÍTICOS

## S1 — Escalación a `ROLE_ADMIN` vía `/register` con email invitado

**Severidad:** CRÍTICA
**Estado:** ⬜ pendiente

**Localización:**
- [`persistence/.../UserJpaDao.java:44-55`](../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/UserJpaDao.java) — crea el stub admin
- [`services/.../UserServiceImpl.java:213-244`](../../../../services/src/main/java/ar/edu/itba/paw/services/UserServiceImpl.java) — `registerOrLinkGuest` auto-completa al stub
- [`webapp/.../LoginController.java:80-89`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/LoginController.java) — auto-login post-register

**Problema:**
Cualquier usuario externo que conozca el email de un admin invitado (vía email leak, OSINT, social engineering, o adivinando emails comunes en el dominio del equipo) puede registrarse vía `POST /register` y queda **logueado como `ROLE_ADMIN` automáticamente**, sin haber recibido jamás el correo de invitación.

Cadena de exploit:
1. Admin actual llama `inviteAdmin(actor, "victim@itba.edu.ar")` → `UserJpaDao.createInvitedAdmin` persiste un user stub con `role=ADMIN, verified=false, password=null` (líneas 44-55).
2. Spring envía el email de invitación (en otro `@Async`), pero ese email **no contiene token de un solo uso**. La protección es "solo este email puede registrarse".
3. Atacante hace `POST /register` con `email=victim@itba.edu.ar` + password.
4. `UserServiceImpl.registerOrLinkGuest` (línea 217) encuentra el stub → entra a la rama "linkear guest" (línea 222+).
5. `completeGuestRegistration(user.getId(), name, surname, rawPassword)` setea el password (línea 241).
6. **`userDao.markVerified(user.getId())`** se llama incondicionalmente (línea 242).
7. `LoginController.register` (línea 80) ve `user.isVerified() == true` → `AuthSupport.autoLogin(...)` autentica.
8. Atacante queda como `ROLE_ADMIN` en `SecurityContext` → acceso completo a `/admin/**`.

**Código actual:**
```java
// UserJpaDao.java:44-55
public User createInvitedAdmin(final String email) {
    final User user = User.builder()
            .name("").surname("").email(email)
            .password(null).verified(false)
            .role(UserRole.ADMIN)              // ← Admin desde el stub
            .build();
    em.persist(user);
    return user;
}

// UserServiceImpl.java:213-244 (registerOrLinkGuest)
final Optional<User> existing = findByEmail(email);
if (existing.isEmpty()) {
    return createUser(...);
}
// ← entra acá si el atacante adivinó el email del invitado
completeGuestRegistration(user.getId(), finalName, finalSurname, rawPassword);
final User completed = requireFound(userDao.markVerified(user.getId()), user.getId());
return completed;

// LoginController.java:80-89
if (!user.isVerified()) {
    userService.updatePreferredLanguage(...);
    emailVerificationService.issueToken(user.getId());
    return new ModelAndView("redirect:/verify-email/sent?email=...");
}
AuthSupport.autoLogin(userDetailsService, user.getEmail(), request, response);  // ← admin logged in
return new ModelAndView("redirect:/");
```

**Fix propuesto:**
1. **No marcar verified automáticamente cuando el user existente tiene `role=ADMIN`.** El admin invited debe completar verificación via token de invitación con TTL.
2. **El stub admin debe persistirse con `role=USER`** y promoverse a ADMIN solo cuando se acepta la invitación (vía `acceptInvitation(token, password)`), no en el `createInvitedAdmin`.
3. **Email de invitación debe tener token de un solo uso** con expiración (24h). El registro normal por email no debe completar la invitación.

```java
// Opción canónica: separar el flujo
public User createInvitedAdmin(final String email, final String inviteToken,
                               final LocalDateTime expiresAt) {
    final User user = User.builder()
            .email(email).password(null).verified(false)
            .role(UserRole.USER)               // ← NO admin todavía
            .invitedAsAdmin(true)
            .inviteToken(inviteToken)
            .inviteExpiresAt(expiresAt)
            .build();
    em.persist(user);
    return user;
}

// Endpoint nuevo: GET /admin-invite/accept?token=...
// Solo si token válido y no expirado:
//   - setea password
//   - promueve a ADMIN
//   - markVerified
//   - consume el token

// registerOrLinkGuest debe rechazar si user.invitedAsAdmin == true && !token-flow
```

**Archivos a modificar:**
- [`persistence/.../UserJpaDao.java`](../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/UserJpaDao.java) — `createInvitedAdmin` con USER role + invite token
- [`services/.../UserServiceImpl.java`](../../../../services/src/main/java/ar/edu/itba/paw/services/UserServiceImpl.java) — `registerOrLinkGuest` rechaza si invitedAsAdmin
- [`webapp/.../controller/`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/) — `AdminInviteController` con endpoints `GET /admin-invite/accept`, `POST /admin-invite/accept`
- [`models/.../User.java`](../../../../models/src/main/java/ar/edu/itba/paw/models/User.java) — fields `invitedAsAdmin`, `inviteToken`, `inviteExpiresAt`
- migration `V31__admin_invite_token.sql`

**Justificación:**
- **`docs/security.md` §"Spring Security & Ownership"** — *"Verifying the role is not enough. If a user can access a resource that belongs to another user, that's a security bug even if the role is correct."* Acá el flujo entrega el rol con base en un email predictible.
- **`docs/anti-patterns.md` §"Errores conceptuales graves"** — escalación de privilegios remota es CRÍTICA por definición; el corrector la marca como bloqueante.
- **wiki/concepts/spring-security.md** — el patrón canónico para invitaciones es token-based, no email-based.

> Plan detallado: [`critica/plan_01_S1_admin-invite-hijack.md`](critica/plan_01_S1_admin-invite-hijack.md)

---

## S2 — `hibernate.show_sql=true` cableado en `WebConfig` (prod)

**Severidad:** CRÍTICA
**Estado:** ⬜ pendiente

**Localización:** [`webapp/.../WebConfig.java:196-197`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java)

**Problema:**
La configuración de Hibernate en producción incluye:
```java
props.setProperty("hibernate.show_sql", "true");
props.setProperty("hibernate.format_sql", "true");
```
Esto vuelca **todas** las queries SQL a stdout en producción. Hace 3 cosas malas:
1. **Performance** — formatear y serializar cada query es overhead constante.
2. **Logging contamina catalina.out** — los logs van a stdout, no al `RollingFileAppender` configurado en `logback.xml` (que está limpio).
3. **Disclosure** — las queries pueden contener identifiers, IDs internos, fragmentos de WHERE que sirven a un atacante con acceso a logs.

V1 ya marcó esto como CRÍTICO y no se cerró.

**Código actual:**
```java
// WebConfig.java:194-198
props.setProperty("hibernate.hbm2ddl.auto", "validate");
props.setProperty("hibernate.dialect", "org.hibernate.dialect.PostgreSQLDialect");
props.setProperty("hibernate.show_sql", "true");          // ← QUITAR
props.setProperty("hibernate.format_sql", "true");        // ← QUITAR
```

**Fix propuesto:**
```java
// Borrar ambas líneas. Para debuggear queries en dev usar logback-test.xml:
//   <logger name="org.hibernate.SQL" level="DEBUG"/>
//   <logger name="org.hibernate.orm.jdbc.bind" level="TRACE"/>
```

**Justificación:**
- **`docs/anti-patterns.md` §"Severidad: error conceptual grave"** — *"Loguear a nivel DEBUG o INFO en producción. Si `logback.xml` (prod) está en DEBUG/INFO, los logs explotan en volumen."*
- **`docs/logging.md` §"Anti-patterns flagged by the cátedra"** — *"Logging at DEBUG or INFO in `logback.xml` (prod). Root must be WARN; `ar.edu.itba` may be INFO."*
- **wiki/concepts/logging-logback.md** — *"Hibernate emite queries con `show_sql=true` por stdout, fuera del control de Logback. Para ver queries en dev usar loggers de SLF4J (`org.hibernate.SQL`)."*

> Plan detallado: [`critica/plan_02_S2_hibernate-show-sql.md`](critica/plan_02_S2_hibernate-show-sql.md)

---

## S3 — `@ResponseStatus` en exception types short-circuitea `GlobalExceptionHandler`

**Severidad:** CRÍTICA
**Estado:** ⬜ pendiente

**Localización:**
- [`service-contracts/.../ResourceNotFoundException.java:6`](../../../../service-contracts/src/main/java/ar/edu/itba/paw/services/exceptions/ResourceNotFoundException.java)
- [`service-contracts/.../ForbiddenException.java:6`](../../../../service-contracts/src/main/java/ar/edu/itba/paw/services/exceptions/ForbiddenException.java)

**Problema:**
Ambas exceptions de dominio están anotadas con `@ResponseStatus(...)`:
```java
@ResponseStatus(HttpStatus.NOT_FOUND)
public class ResourceNotFoundException extends RuntimeException { ... }

@ResponseStatus(HttpStatus.FORBIDDEN)
public class ForbiddenException extends RuntimeException { ... }
```

Esto rompe dos invariantes documentadas:
1. **`@ResponseStatus` en la clase short-circuitea el `@ExceptionHandler` del `GlobalExceptionHandler`.** Spring resuelve la excepción a su HTTP status antes de llegar al handler, así que la vista de error (`error/404.jsp`, `error/403.jsp`) **no se renderiza** — el usuario ve una página de Tomcat default.
2. **`service-contracts` queda contaminado de Spring Web** (import `org.springframework.http.HttpStatus`, `@ResponseStatus`). Eso bleeds Spring web a una capa que debería ser technology-agnostic, contradiciendo `docs/guidelines.md` §"Layer Boundaries" (table: `service-contracts` → no Spring infrastructure).

**Código actual:**
```java
// ResourceNotFoundException.java
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.NOT_FOUND)
public class ResourceNotFoundException extends RuntimeException {
    public ResourceNotFoundException(final String message) { super(message); }
}

// ForbiddenException.java
@ResponseStatus(HttpStatus.FORBIDDEN)
public class ForbiddenException extends RuntimeException { ... }
```

**Fix propuesto:**
```java
// ResourceNotFoundException.java — plain RuntimeException
package ar.edu.itba.paw.services.exceptions;

public class ResourceNotFoundException extends RuntimeException {
    public ResourceNotFoundException(final String message) { super(message); }
}

// ForbiddenException.java — plain RuntimeException
package ar.edu.itba.paw.services.exceptions;

public class ForbiddenException extends RuntimeException {
    public ForbiddenException(final String message) { super(message); }
}

// GlobalExceptionHandler (webapp) ya tiene los handlers:
// @ExceptionHandler(ResourceNotFoundException.class) → error/404
// @ExceptionHandler(ForbiddenException.class)       → error/403
```

**Justificación:**
- **`docs/architecture.md` §"@ControllerAdvice pair"** — *"`ResourceNotFoundException` and `ForbiddenException` live in `service-contracts` under `ar.edu.itba.paw.services.exceptions`. They are plain `RuntimeException`s — the HTTP mapping lives in `GlobalExceptionHandler`, **not** as `@ResponseStatus` on the exception class."*
- **`docs/guidelines.md` §"Layer Boundaries"** — table dice `service-contracts → must NOT import Spring infrastructure (spring-web)`.
- **wiki/entities/services.md** — el patrón canónico es exception type plain + handler centralizado.

> Plan detallado: [`critica/plan_03_S3_response-status-exceptions.md`](critica/plan_03_S3_response-status-exceptions.md)

---

## S4 — `services/pom.xml` depende de `persistence` directo (debe ser `persistence-contracts`)

**Severidad:** CRÍTICA
**Estado:** ⬜ pendiente

**Localización:** [`services/pom.xml:42-48`](../../../../services/pom.xml)

**Problema:**
`services/pom.xml` declara **dos** dependencias del módulo de persistencia:
```xml
<dependency>
    <groupId>ar.edu.itba.paw</groupId>
    <artifactId>persistence-contracts</artifactId>     <!-- línea 42 -->
</dependency>
<dependency>
    <groupId>ar.edu.itba.paw</groupId>
    <artifactId>persistence</artifactId>               <!-- línea 47 — VIOLACIÓN -->
</dependency>
```

Esto viola el flujo de dependencias documentado en `docs/setup.md` y `docs/guidelines.md`:
> `services` may import: `service-contracts`, **`persistence-contracts`**, `models`. Must NOT import: persistence implementations.

El propósito del split `persistence-contracts` ↔ `persistence` es exactamente prevenir que `services` referencie un DAO concreto. Hoy esto compila — y un `@Autowired` directo de `UserJpaDao` (no la interfaz) en un service compilaría también. El daño no se materializa en runtime hoy porque los services usan las interfaces; pero el pom rompe la garantía estructural.

**Código actual:**
```xml
<!-- services/pom.xml -->
<dependency>
    <groupId>ar.edu.itba.paw</groupId>
    <artifactId>persistence-contracts</artifactId>
</dependency>

<dependency>
    <groupId>ar.edu.itba.paw</groupId>
    <artifactId>persistence</artifactId>
</dependency>
```

**Fix propuesto:**
```xml
<!-- services/pom.xml — borrar la dep de persistence -->
<dependency>
    <groupId>ar.edu.itba.paw</groupId>
    <artifactId>persistence-contracts</artifactId>
</dependency>
<!-- (sin <dependency> de persistence) -->
```

Después, `mvn clean compile` desde la raíz. Si hay imports rotos en `services/src/main/java/.../services/*Impl.java`, son violaciones de capa que hay que corregir.

**Archivos a modificar:**
- [`services/pom.xml`](../../../../services/pom.xml) — borrar el `<dependency>` de `persistence`

**Justificación:**
- **`docs/setup.md` §"Maven Module Structure"** — *"Dependency direction: `webapp` → `service-contracts` (compile) + `services` (runtime) → `persistence-contracts` (compile) + `persistence` (runtime) → `models`"*. La compile-edge desde `services` es solo `persistence-contracts`.
- **`docs/guidelines.md` §"Layer Boundaries"** — tabla: `services → May import: persistence-contracts, models. Must NOT import: persistence implementations`.

> Plan detallado: [`critica/plan_04_S4_services-pom-persistence-dep.md`](critica/plan_04_S4_services-pom-persistence-dep.md)

---

## S5 — Catálogo no filtra por `provider.enabled`: productos de usuarios deactivated quedan públicamente visibles

**Severidad:** CRÍTICA
**Estado:** ⬜ pendiente

**Localización:** [`persistence/.../ProductJpaDao.java:250-280`](../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/ProductJpaDao.java)

**Problema:**
El query del catálogo público filtra `WHERE p.status = 'ACTIVE'` pero **no** filtra por `provider.enabled`. La feature de moderación V24 introdujo `users.enabled = false` para usuarios desactivados por admin, pero la promesa funcional "deactivar al user oculta sus productos del catálogo" no se cumple:
- `/catalog` sigue listando productos del provider.
- `/products/{id}` sigue accesible.
- Reviews del provider siguen visibles.
- Stats sin gate.

**Código actual:**
```java
// ProductJpaDao.java:250-280 (buildWhereClause)
final StringBuilder where = new StringBuilder(" WHERE p.status = ?");
// ... (location, category, gender, condition, currency, query)
// NO joiner ON users + WHERE u.enabled
```

**Fix propuesto:**
```java
// El catálogo público debe JOIN provider y filtrar enabled:
final String sql = "SELECT p.id FROM products p " +
                   " JOIN users u ON p.provider_id = u.id " +
                   " WHERE p.status = ? AND u.enabled = TRUE " +
                   filterFragment;
```

Aplicar lo mismo a `findById` cuando se sirve el detalle público (`/products/{id}`); el provider puede acceder a sus propios productos siempre, pero el público y otros users no deberían ver productos de deactivated users. El admin sí puede (vía `adminForce*` paths).

**Archivos a modificar:**
- [`persistence/.../ProductJpaDao.java`](../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/ProductJpaDao.java) — agregar JOIN+filter en queries de catálogo y detail
- [`services/.../ProductServiceImpl.java`](../../../../services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java) — exponer flag para que admin/provider bypaseen el filtro

**Justificación:**
- **Plan moderation/plan_admin-moderation-and-reports.md** — *"deactivated providers' products hidden from catalog and detail"*. La promesa funcional está documentada y no se cumple.
- **`docs/security.md` §"Ownership"** — exposición de recursos de usuarios desactivados es un data-leak de moderación.

> Plan detallado: [`critica/plan_05_S5_catalog-deactivated-providers.md`](critica/plan_05_S5_catalog-deactivated-providers.md)

---

## S7 — `EmailServiceImpl`: 20 métodos `@Async` con `try/catch` solo en `send()` interno

**Severidad:** CRÍTICA
**Estado:** ⬜ pendiente

**Localización:** [`services/.../EmailServiceImpl.java:125-700`](../../../../services/src/main/java/ar/edu/itba/paw/services/EmailServiceImpl.java)

**Problema:**
La gran mayoría de los métodos `@Async` del email service tienen este patrón:
```java
@Async
public void sendXxx(RentEmailPayload payload, Locale renterLocale, Locale providerLocale) {
    final String renterName = requireText(payload.getRenter().getName(), "renterName");
    final String productTitle = requireText(payload.getProduct().getTitle(), "title");
    final String subject = t("email.xxx.subject", renterLocale);
    final String body = buildBody(...);

    send(payload.getRenter().getEmail(), subject, body);   // ← este sí tiene try/catch
}
```

Solo el `send()` interno (línea ~1100) tiene `try/catch (MessagingException)`. Todo lo previo:
- `payload.getRenter()` / `payload.getProduct()` — pueden disparar `LazyInitializationException` en el thread async (sin sesión Hibernate).
- `requireText` — puede tirar `IllegalArgumentException` si el campo está nulo (después de proxy unboxing).
- `t(code, locale, args)` — puede tirar `NoSuchMessageException` si la key falta en el bundle (ver I1, I2, I3).
- `payload.getRenter().getName()` — accedo lazy.

Cualquiera de estas excepciones se propaga al thread executor de `@Async`, donde **no hay nadie** observándolas. El mail no se envía, y la única señal es… nada.

Solo 8 métodos (admin-invite, location-approved/rejected, los 4 de report + product-moderated) wrappean el cuerpo entero.

**Código actual:**
```java
@Async
public void sendRentRequestEmail(RentEmailPayload payload, Locale renterLocale, Locale providerLocale) {
    final String renterName = requireText(payload.getRenter().getName(), "renterName");
    // ... 20 líneas de payload-prep
    send(payload.getProvider().getEmail(), subject, body);
}

private void send(String to, String subject, String body) {
    try {
        final MimeMessage mm = mailSender.createMimeMessage();
        // ...
        mailSender.send(mm);
    } catch (MessagingException e) {
        LOGGER.error("SMTP send failed to={} subject=\"{}\"", to, subject, e);
        return;                           // ← Solo este path se loggea
    }
}
```

**Fix propuesto:**
```java
@Async
public void sendRentRequestEmail(RentEmailPayload payload, Locale renterLocale, Locale providerLocale) {
    try {
        final String renterName = requireText(payload.getRenter().getName(), "renterName");
        // ... prep
        send(payload.getProvider().getEmail(), subject, body);
    } catch (final RuntimeException e) {
        LOGGER.error("sendRentRequestEmail failed rentId={} renterId={} providerId={}",
                payload.getRentId(), payload.getRenter().getId(), payload.getProvider().getId(), e);
    }
}
```

O preferiblemente, extraer un helper:
```java
private void runAsyncSend(String label, Long rentId, Runnable work) {
    try {
        work.run();
    } catch (final RuntimeException e) {
        LOGGER.error("{} failed rentId={}", label, rentId, e);
    }
}

@Async
public void sendRentRequestEmail(...) {
    runAsyncSend("sendRentRequestEmail", payload.getRentId(), () -> {
        // ... toda la prep + send
    });
}
```

**Archivos a modificar:**
- [`services/.../EmailServiceImpl.java`](../../../../services/src/main/java/ar/edu/itba/paw/services/EmailServiceImpl.java) — wrappear cada uno de los 20 métodos `@Async` afectados

**Justificación:**
- **`docs/architecture.md` §"@Async and ThreadLocal pitfalls"** — *"Exceptions thrown from `@Async` methods vanish silently unless you wrap the body in `try { ... } catch (RuntimeException e) { LOGGER.error(...); }`. Especially important for SMTP / IO calls."*
- **`docs/logging.md` §"Async methods — exceptions vanish silently"** — mismo patrón documentado.
- **`docs/anti-patterns.md` §"@Async methods sin try/catch + ERROR log — silent SMTP failures"** — listado explícito como anti-pattern.

> Plan detallado: [`critica/plan_06_S7_email-async-error-swallow.md`](critica/plan_06_S7_email-async-error-swallow.md)

---

## B3 — Tabla `reports` declarada **dos veces** en `test/schema.sql`

**Severidad:** CRÍTICA
**Estado:** ⬜ pendiente

**Localización:** [`persistence/src/test/resources/schema.sql:201,240`](../../../../persistence/src/test/resources/schema.sql)

**Problema:**
El `schema.sql` de HSQLDB declara `CREATE TABLE IF NOT EXISTS reports (...)` dos veces (líneas 201-223 y 240-262). HSQLDB ignora la segunda por el `IF NOT EXISTS`, pero:
- Es un marker inequívoco de merge sin revisión.
- Bloquea drift detection: si las dos definiciones divergen, ningún linter las compara.
- Si alguien cambia la primera (correcta) pero no la segunda (obsoleta), nadie nota.
- Más importante: rompe la **schema parity** con Flyway exigida por `docs/setup.md`.

**Código actual:**
```sql
-- líneas 201-223 (primera declaración)
CREATE TABLE IF NOT EXISTS reports (
    id BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    product_id BIGINT NOT NULL REFERENCES products(id),
    ...
);

-- líneas 240-262 (segunda declaración — duplicado)
CREATE TABLE IF NOT EXISTS reports (
    id BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    product_id BIGINT NOT NULL REFERENCES products(id),
    ...
);
```

**Fix propuesto:**
1. Diff las dos definiciones. Quedarse con la que coincide con `V26__create_reports_table.sql`.
2. Borrar la otra.
3. Correr `mvn test -pl persistence` para verificar.
4. Agregar test que detecte duplicados en `schema.sql` (opcional pero útil).

**Justificación:**
- **`docs/setup.md` §"Database"** — *"Every Flyway migration that changes database structure or constraints must also update `persistence/src/test/resources/schema.sql` so the HSQLDB test schema matches the final migrated schema."* — single source of truth, no duplicados.
- **`docs/testing.md` §"Schema parity"** — *"The two files are not the same syntax... but the resulting schemas must be functionally equivalent."* Una definición duplicada bloquea esa equivalencia funcional.

> Plan detallado: [`critica/plan_07_B3_reports-table-duplicated.md`](critica/plan_07_B3_reports-table-duplicated.md)

---

<a id="altos"></a>
## SECCIONES DETALLADAS — ALTOS (resumido)

Para cada ALTA, ver tabla de hallazgos y archivo:línea. Las que requieren > 1 h de implementación tienen plan en [`alta/`](alta/). Detalle abajo de las más importantes.

### A1 — N+1 en dashboard de rents

**Localización:** [`RentServiceImpl.java:411-431`](../../../../services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java) + [`RentJpaDao.java:417-421`](../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/RentJpaDao.java)

`Rent` declara `product`, `block`, `renter` como `@ManyToOne(LAZY)`. `fetchByIds` los carga sin `JOIN FETCH`. `RentData.of` accede a `rent.getProduct()`, `product.getImages()`, `rent.getBlock().getBlockFrom()` → 3*N selects por página del dashboard.

**Fix:** agregar `JOIN FETCH` en `fetchByIds`; verificar que `OpenEntityManagerInViewFilter` no enmascare el problema en producción.

**Justificación:** `docs/anti-patterns.md` §"N+1 queries", `wiki/concepts/hibernate-jpa.md` §"Pagination 1+1 queries".

> Plan: [`alta/plan_01_A1_rent-dashboard-n1.md`](alta/plan_01_A1_rent-dashboard-n1.md)

### A3 — Emails `@Async` disparados antes del commit

Patrón presente en 10+ sitios (`RentServiceImpl.java:88,151,160,185,196,205,225,234` y `ReportServiceImpl.java:89,103`). El método `@Async` corre en otro thread; si el commit del `@Transactional` aún no ocurrió, el destinatario recibe "approved" cuando el estado quedó en `PENDING`. Si el commit falla, el mail ya salió.

**Fix:** usar `@TransactionalEventListener(phase = AFTER_COMMIT)` con un Spring event, en lugar de invocar `emailService.sendXxx()` desde dentro del `@Transactional`.

**Justificación:** `docs/architecture.md` §"Transaction management", `wiki/concepts/aop-transactions.md`.

> Plan: [`alta/plan_02_A3_emails-pre-commit.md`](alta/plan_02_A3_emails-pre-commit.md)

### A6 — 10 handlers con `@AuthenticationPrincipal AuthUser`

`RentRequestController` (8 handlers) y `DashboardController` (2 handlers) consumen `@AuthenticationPrincipal final AuthUser authUser` cuando la convención del proyecto (definida en `docs/security.md`) es `@ModelAttribute("loggedUser") final User loggedUser`. El V1 marcó 10 controllers con este patrón; quedan 2 archivos sin migrar (10 handlers).

**Fix:** reemplazar el parámetro en cada handler. Actualizar imports.

**Justificación:** `docs/security.md` §"Accessing the logged-in user from controllers", `wiki/concepts/spring-security.md`.

> Plan: [`alta/plan_03_A6_logged-user-modelattribute.md`](alta/plan_03_A6_logged-user-modelattribute.md)

### A8 — `product_views` sin `UNIQUE(product_id, user_id)`

Race condition latente: dos `recordView` concurrentes del mismo (user, product) generan dos rows. El plan de la feature decía "upsert" pero no se materializó como constraint.

**Fix:** migration `V31__product_views_unique.sql` con `ALTER TABLE product_views ADD CONSTRAINT uk_product_views UNIQUE (product_id, user_id)`. Actualizar `test/schema.sql`.

> Plan: [`alta/plan_04_A8_product-views-unique.md`](alta/plan_04_A8_product-views-unique.md)

### S8 — `SecurityContextHolder` fuera de `webapp.auth`/`CurrentUserAdvice`

3 archivos violan la regla "strict placement" de `docs/security.md`:
- `CurrentPasswordMatchesValidator.java:24` — validator accede a auth para leer current user
- `NotSelfProviderValidator.java:51` — validator duplica la regla de `RentAccessHandler.canCreateRent`
- `PersistingLocaleChangeInterceptor.java:60` — interceptor accede a auth

**Fix:** los validators reciben el `userId` vía un service que les provee el contexto; el interceptor debe poder leer el principal pero canonical es vía `Authentication` parameter (Spring lo inyecta) o vía un helper del paquete `webapp.auth`.

**Justificación:** `docs/security.md` §"SecurityContextHolder — strict placement rule" (table: validators → NO).

> Plan: [`alta/plan_05_S8_security-context-validators.md`](alta/plan_05_S8_security-context-validators.md)

### A10 — Eligibility de review incoherente (3 definiciones)

`ReviewServiceImpl.createReview` valida con `(status.isCompleted + block_to<today)`, `isEligibleForReview` con `(PAYMENT_ACCEPTED+block_to OR RETURN_PENDING OR RETURNED)`, `findEligibleRentForReview` con `(PAYMENT_ACCEPTED sin block_to)`, y `RentData.isFinished` es una cuarta variante. Reproducible: renter en `RETURN_PENDING` ve CTA, postea, recibe 400.

**Fix:** extraer la regla a `RentService.isReviewable(rent)` o a `Rent.isReviewable()` y consumirla desde los 4 callers. Borrar `findEligibleRentForReview` (dead code según A2/A4).

> Plan: [`alta/plan_06_A10_review-eligibility-coherence.md`](alta/plan_06_A10_review-eligibility-coherence.md)

### A12 — Servicios admin sin `@PreAuthorize` defensivo

`promoteToAdmin`, `adminForcePause/Delete/Resume`, `resolveReport`, `LocationService.approve/reject/createByAdmin` — la única defensa es el matcher `/admin/**` en `WebAuthConfig`. Si alguien introduce un controller no-admin que llame estos services (por error o por nuevo endpoint), no hay segundo gate.

**Fix:** agregar `@PreAuthorize("hasRole('ADMIN')")` a esos métodos. Documentar la excepción al patrón "ACL — single source of truth" (el equipo escogió `WebAuthConfig` como verdad, pero defense-in-depth en admin es razonable).

> Plan: [`alta/plan_07_A12_admin-services-preauthorize.md`](alta/plan_07_A12_admin-services-preauthorize.md)

### A15 / A17 — Controllers no clampean `page > totalPages`

`CatalogController:99,124` y `HistoryController` permiten `page=999` y muestran empty state aunque haya productos. La regla del corrector es clampear, no mostrar vacío.

**Fix:** después de calcular `totalPages` en el service, clampear `page` en el controller (`if (page > totalPages && totalPages > 0) page = totalPages`).

**Justificación:** `docs/pagination-and-search.md` §"Query parameter validation (GET)" y §"Anti-patterns flagged by the cátedra".

> Plan: [`alta/plan_08_A15-A17_page-clamping.md`](alta/plan_08_A15-A17_page-clamping.md)

### A16 — N+1 en `CatalogController.resolveLocationSlugs`

Loop invocando `locationService.findBySlug` 1 vez por slug.

**Fix:** `locationService.findBySlugs(Set<String>)` batch.

> Plan: [`alta/plan_09_A16_location-slugs-batch.md`](alta/plan_09_A16_location-slugs-batch.md)

### A20 — `updateStatus` sin validar transitions

POST manual a `/products/{id}/status` con `status=ACTIVE` revive producto `DELETED`. El form `UpdateProductStatusForm` solo valida `@NotNull`. La UI oculta el toggle pero el endpoint queda abierto.

**Fix:** validar transitions en `ProductServiceImpl.updateStatus(id, userId, newStatus)`: `DELETED → *` debe tirar `InvalidStateTransitionException`.

> Plan: [`alta/plan_10_A20_product-status-transitions.md`](alta/plan_10_A20_product-status-transitions.md)

### B1 — Schema drift `chk_product_status` sin `PENDING_LOCATION`

`test/schema.sql:87` no incluye `PENDING_LOCATION` (introducido por V29). Si un test inserta un producto en ese estado, falla con check constraint violation.

**Fix:** actualizar `test/schema.sql` para que el `CHECK` matchee V29.

> Plan: [`alta/plan_11_B1_schema-drift-pending-location.md`](alta/plan_11_B1_schema-drift-pending-location.md)

### B2 — `.gitignore` laxo

Falta ignorar: `*.iml`, `.vscode/`, `bin/`, `out/`, `webapp/logs/`, `PVS-Studio/`.

**Fix trivial:** agregar las líneas.

### I1-I3 — Drift de bundles i18n

10 keys de `admin/locations` ausentes en EN/FR; 11 keys `email.location-*` ausentes en EN/FR (emails fallan dentro de `@Async`); 13 keys ausentes en FR.

**Fix:** completar las traducciones. Para los emails es prioritario porque interactúa con S7 (silent failures).

> Plan: [`alta/plan_12_I1-I3_i18n-drift.md`](alta/plan_12_I1-I3_i18n-drift.md)

### V1 / V2 — HEX colors en JS inline + scripts inline masivos

V1: 4 JSPs con `iconBg.style.background = '#fef3c7'` (rompe design tokens + dark mode). V2: `calendar.tag` 556 LOC, `rent-action-panel.tag` 259 LOC, `head.jsp` ~220 LOC, `modal.tag` 188 LOC — total >15 KB de JS inline.

**Fix:** mover JS a `assets/js/*.js`, pasar parámetros con `data-*` escapados. Reemplazar HEX por CSS variables del design system.

> Plan: [`alta/plan_13_V1-V2_jsp-inline-scripts.md`](alta/plan_13_V1-V2_jsp-inline-scripts.md)

### T2 — Beans activos sin tests (Admin, Location, Report layer)

`AdminActionJpaDao`, `LocationJpaDao`, `ReportJpaDao`, `AdminActionServiceImpl`, `LocationServiceImpl.approve/reject`, `ReportServiceImpl` — código nuevo, sin un solo test. `ProductStatisticsServiceImplTest:126-136` tiene un test comentado de `ForbiddenException` sin resolver.

**Fix:** escribir DAO tests (happy + unhappy) y service tests (Mockito) para cada bean. Cobertura mínima: cada método con lógica de negocio.

> Plan: [`alta/plan_14_T2_admin-layer-tests.md`](alta/plan_14_T2_admin-layer-tests.md)

---

<a id="medios-bajos"></a>
## SECCIONES DETALLADAS — MEDIOS / BAJOS

Por brevedad y por la severidad declarada (no bloqueantes para entrega), los hallazgos MEDIOS y BAJOS están listados en la **Tabla de Hallazgos** arriba con archivo:línea y descripción corta. Cada uno tiene un fix trivial (1-5 líneas de cambio) que el equipo puede atacar después de cerrar CRÍTICOS y ALTOS.

Highlights V2:
- **C3** — 5 DAOs JDBC comentados (786 líneas). Borrar archivos.
- **C10 / CC-2** — `@PasswordMatch` vs `@PasswordsMatch` vs `@NewPasswordMatch` triplicados — borrar las dos primeras, migrar `RegisterForm` y `ChangePasswordForm` a `@PasswordsMatch`.
- **C12** — `@ExistingProductId` declarado y no usado — borrar.
- **C16** — `FavoriteJpaDao.addFavorite` SQL no-portable — reemplazar por `INSERT ... ON CONFLICT DO NOTHING` o catch `PersistenceException`.
- **M7** — 4 exceptions en `models/exception/` mover a `service-contracts/exceptions/`.
- **L1** — strings `"Activas"`/etc. en `ProductStatisticsServiceImpl` → i18n.
- **V8** — geometría SVG pre-computada en service, `Month.toString()` localizado.
- **T1-T11** — limpieza de tests (passthrough delete, lenient+doThrow refactor, EmailServiceImplTest happy paths).

Highlights V2.1 (adenda):
- **CTRL-1/2/9/15/16/17/18 / CTRL-12** — view paths y flashAttribute keys repetidos en 6 controllers → extraer a `private static final String`.
- **CTRL-21** — `RentNotFoundException` vs `ResourceNotFoundException` jerarquías paralelas → unificar.
- **CTRL-23/24** — `GlobalExceptionHandler` re-throw desde catch-all + 404 sin logs.
- **AUTH-2/3** — `RentAccessHandler` parsea String IDs + asimetría null-check renter/product.
- **BIND-1/2** — `CommaDecimalEditor` posiblemente unregistered + mensaje hardcoded en español.
- **DTO-3/4/5** — convención de "ausencia" inconsistente entre `RentData`/`RentManageView`, slugs español-only en `RentFilterTab`, `NavbarCounters.isProfilePending()` no respeta su javadoc.
- **EXC-2/3** — `ImageProcessingException` en `webapp/exception/` (convention drift) + non-final.
- **UTIL-1/2/3/4/5** — `PublicationFormOptionsHelper` magic numbers + `RentProgressHelper @Component` debería ser utility class o método del enum.
- **VAL-3/8/9/10/12** — performance (double-query NotSelfProvider), null-guards faltantes, MIME magic strings ×3, regex menos legible.
- **FORM-5/7/8/9/10/11** — regex slug permite vacío, `locationId` sin existence validator, boxed `Boolean` innecesario, `ReviewForm.rentId` sin `@NotNull`, `UpdateAvailabilityForm` con business logic dentro del form.
- **VW-2/3/4/5/6/7/8/9/10/11/12/16/17/18/22/23/24** — i18n incompleto (aria-label inglés, `<html lang="es">` hardcoded, `pattern="dd/MM/yyyy"` locale-fragile, `fn:substring(monthName,0,3)` por 3 chars en español), `<c:url>` ausente (`${ctx}/images/...`, `${pageContext.request.contextPath}`), `pagination.tag` concatenando `?`/`&` a mano, fallback `'$'` de currency hardcoded en 5+ archivos.

---

<a id="apendice-a"></a>
## Apéndice A — Hallazgos descartados durante la validación

| ID propuesto | Severidad inicial | Razón del descarte |
|---|---|---|
| (moderation) C-15 | CRÍTICA inicial del agente | CSRF disabled. Excluido por skill rule §5 (decisión del equipo). |
| (auth) S-10 | ALTA inicial | `/verify-email/resend` permite enumerar — cooldown por user no por IP. Marcado como `⚠️` observación: el cooldown ya mitiga spam parcialmente, refactor a IP-based requiere infra extra (Redis/cache). |
| (catalog) OBS adminForce* | ALTA inicial | El comentario "ownership intentionally NOT checked" es deliberado (path admin). No es bug. |
| (rents) A33 | ALTA inicial | `RentManageView` contiene entidades JPA en lugar de scalars. Funciona porque `OpenEntityManagerInViewFilter` está activo. Se degrada a MEDIA y ya está cubierto por M4 en la tabla. |
| (i18n) 491 keys huérfanas | ALTA inicial | Falso positivo: keys construidas dinámicamente con `${...}` en `<spring:message code="...">`. Verificación por re-lectura: las keys están en el bundle, no en el grep. |

---

<a id="apendice-b"></a>
## Apéndice B — Verificación de build

Pendiente: correr `mvn clean compile` y `mvn test` después de los fixes CRÍTICOS y ALTOS (V2 + V2.1). El estado actual del commit `38f6d5f` (pre-fixes) no se corrió como parte del audit; los fixes deberían arrojar:

```text
mvn clean compile → BUILD SUCCESS
mvn test          → N tests, X failures, Y errors
```

Recomendación: una vez aplicado S4 (services pom no debe depender de persistence directo) y S3 (`@ResponseStatus` removido), correr `mvn clean install` desde el root y validar que no haya imports rotos.

Verificaciones específicas para hallazgos V2.1:
- Después de **VAL-4/5/6** (generalizar validators): re-validar manualmente cada form que usaba `@PasswordMatch`/`@NewPasswordMatch`/`@AtLeastOneImage`/`@RequiredNewImages`/`@RentAvailability` — el `@Valid + BindingResult` debe seguir produciendo los mismos errores.
- Después de **CTRL-25/26** (consolidar navbar queries): abrir devtools → Network al cargar `/catalog` debe disparar ≤2 queries a `users`/`navbar` (vs 4-5 pre-fix).
- Después de **VW-13/14/15/19/20/21** (mover JS inline): `grep -r 'onclick=' webapp/src/main/webapp/WEB-INF/` debe bajar de 30+ a 0.
- Después de **AUTH-4** (capar `AuthUser.getUser()`): grep en JSPs por `principal.user` no debe encontrar coincidencias.

---

<a id="apendice-c"></a>
## Apéndice C — Glosario de referencias

- **`CLAUDE.md`** — instrucciones top-level del repo
- **`docs/architecture.md`** — citado en S3, A1, A3, S7, M3, EXC-1
- **`docs/security.md`** — citado en S1, S5, S8, A6, A12, A14, AUTH-1, AUTH-4, CTRL-19, CTRL-27, CC-5
- **`docs/setup.md`** — citado en S4, B3, B1
- **`docs/testing.md`** — citado en T2-T11, B1, B3
- **`docs/views-and-jsp.md`** — citado en V1-V19, VW-1..VW-24
- **`docs/pagination-and-search.md`** — citado en A15, A17, CTRL-6, VW-18
- **`docs/forms-and-validation.md`** — citado en C10, C11, V11, V13, V14, FORM-1..FORM-13, VAL-1, VAL-4..VAL-7, ANN-1, CC-2, EXC-1
- **`docs/guidelines.md`** — citado en S3, S4, C3, C8, C26, CTRL-1/2/9/15/16/17/18, AUTH-2, UTIL-2, UTIL-3, VAL-3, VAL-10
- **`docs/anti-patterns.md`** — citado en S1, S2, A3, A11, A15, B7, V1, V2, FORM-1/2/3/6, VW-6/7/9/13/14/15/17/19/20/21, AUTH-2, DTO-2, CTRL-22
- **`docs/logging.md`** — citado en S2, S7, L2, L6, L7, AUTH-4, CTRL-5, CTRL-13, CTRL-20, CTRL-24, UTIL-5
- **`docs/domain-and-layering.md`** — citado en S5, A20, M3, CTRL-8, CTRL-10, CTRL-11, CTRL-22, AUTH-1, DTO-1, FORM-11, FORM-12
- **`docs/hibernate-migration.md`** — citado en A1, A8, M4, DTO-1
- **`PAW_Directives.md`** — citado en T2-T11
- **Wiki:** `~/Desktop/ITBA/26-1C/PAW/PAW_Obsidian/wiki/`
  - [`concepts/spring-security.md`](../../../../PAW_Obsidian/wiki/concepts/spring-security.md) — S1, S5, S8, A6, A12
  - [`concepts/logging-logback.md`](../../../../PAW_Obsidian/wiki/concepts/logging-logback.md) — S2, S7
  - [`concepts/hibernate-jpa.md`](../../../../PAW_Obsidian/wiki/concepts/hibernate-jpa.md) — A1, A8, M3, M4
  - [`concepts/aop-transactions.md`](../../../../PAW_Obsidian/wiki/concepts/aop-transactions.md) — A3, A11
  - [`concepts/controllers-and-validation.md`](../../../../PAW_Obsidian/wiki/concepts/controllers-and-validation.md) — A6, A13, A14, A18, V11, V13
  - [`concepts/testing-practices.md`](../../../../PAW_Obsidian/wiki/concepts/testing-practices.md) — T2-T11
  - [`concepts/jsp-views.md`](../../../../PAW_Obsidian/wiki/concepts/jsp-views.md) — V1-V21
  - [`concepts/pagination-search-filters.md`](../../../../PAW_Obsidian/wiki/concepts/pagination-search-filters.md) — A15, A17
  - [`analyses/errores-comunes-tp1.md`](../../../../PAW_Obsidian/wiki/analyses/errores-comunes-tp1.md) — S1, A3, V1
  - [`sources/correcciones-segunda-entrega.md`](../../../../PAW_Obsidian/wiki/sources/correcciones-segunda-entrega.md) — A3 (Async + Transactional + lazy), patrón TP2 nuevo

---

*Auditoría realizada con metodología vertical+horizontal en paralelo (16 agentes), deduplicación cruzada y validación anti-alucinación por re-lectura. Pasada V2.1 (4 agentes adicionales) agregada para cerrar hueco de cobertura en `webapp/`. Última actualización: 2026-05-25.*

---

<a id="adenda"></a>
## ADENDA — Cobertura webapp completa (V2.1)

Durante la validación post-V2 se detectó que la pasada principal no había incluido en el TREE ni en la tabla de hallazgos varios archivos del módulo `webapp/`:

- **17 controllers/advices** no inspeccionados (AdminLocationController, ErrorController, ImageController, LandingController, LoginControllerAdvice, MyListingsController, PasswordResetController, PausesController, ProductStatisticsController, ProfileController, PublishProductController, ReportController, RentRequestControllerAdvice, RequestLocationController, VerifyEmailController, GlobalExceptionHandler, CurrentUserAdvice).
- **23 forms** sin auditar (ApproveLocation, ChangePassword, CreateLocation, DeactivateUser, EditProduct, ForgotPassword, InitiatePayment, InviteAdmin, Login, Pause, PublishProduct, Register, Rent, RentResponse, ReportProduct, RequestLocation, ResetPassword, ResolveReport, Review, UpdateAvailability, UpdateCbu, UpdateProductStatus, UpdateProfilePicture).
- **15 validators + 15 anotaciones JSR-303** sin auditar (`webapp/validation/*`).
- **23 JSPs** y **30+ tags** sin inspeccionar (admin/actions, admin/locations, admin/report-detail, admin/reports, admin/reports-repeated, auth/*, edit/editProduct, error/*, favorites, history, layout/head, location, pauses, publish, rent/manage, rent/review, statistics/product; tags admin-reports-list-modal, admin-tabs, button, confirm-modal, dropdown, feedback-modal, filter-*, form-section, h2-h4, image-carousel, image-gallery, image-upload, notification-dot, p, pagination, price, product-attribute*, product-badge, product-card, product-details-fields, product-images-section, rent-card, rent-status-badge, rent-tabs, rent-total-price, search-bar, stat-card, text-input, theme-toggle).
- **Paquetes completos** sin tocar: `webapp/auth/` (AuthUser, ImageAccessHandler, RentAccessHandler, UserDetailsService), `webapp/binding/`, `webapp/dto/` (NavbarCounters, QuoteResponse, RentData, RentFilterTab, RentManageView), `webapp/exception/` (ImageProcessingException), `webapp/util/` (JsonUtils, PublicationFormOptionsHelper, RentProgressHelper).

La pasada V2.1 corrió **4 agentes paralelos** sobre estos archivos y produjo **80 hallazgos adicionales** (validados re-leyendo el código). Los raw outputs viven en [`meta/raw-agent-outputs-v2.1/`](meta/raw-agent-outputs-v2.1/).

### TREE — Archivos adicionales cubiertos

<pre>
webapp/src/main/java/ar/edu/itba/paw/webapp/
├── auth/
│   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/auth/AuthUser.java">AuthUser.java</a>                                                 ❌ <a href="#AUTH-4">AUTH-4</a> (getUser() expone domain User completo → PII surface)
│   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/auth/ImageAccessHandler.java">ImageAccessHandler.java</a>                                       ✅
│   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/auth/RentAccessHandler.java">RentAccessHandler.java</a>                                        ❌ <a href="#AUTH-1">AUTH-1</a> (regla "renter ≠ provider" duplicada con RentService), <a href="#AUTH-2">AUTH-2</a> (parsea String IDs + catch NumberFormatException), <a href="#AUTH-3">AUTH-3</a> (asimetría null-check renter/product)
│   └── UserDetailsService.java                                       ⚠️ ya cubierto por <a href="#C19">C19</a>
├── binding/
│   └── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/binding/CommaDecimalEditor.java">CommaDecimalEditor.java</a>                                       ❌ <a href="#BIND-2">BIND-2</a> (mensaje hardcoded en español sin i18n)
├── controller/                                                       (archivos faltantes en <a href="#V2">V2</a>:)
│   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/AdminLocationController.java">AdminLocationController.java</a>                                  ❌ <a href="#CTRL-1">CTRL-1</a>,2 (view paths/redirects hardcoded)
│   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/CurrentUserAdvice.java">CurrentUserAdvice.java</a>                                        ❌ <a href="#CTRL-25">CTRL-25</a> (navbarCounters: 3-5 service calls por cada request), <a href="#CTRL-26">CTRL-26</a> (findById en cada request), <a href="#CTRL-27">CTRL-27</a> (check anonymous divergente de docs/security.md)
│   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ErrorController.java">ErrorController.java</a>                                          ✅
│   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/GlobalExceptionHandler.java">GlobalExceptionHandler.java</a>                                   ❌ <a href="#CTRL-21">CTRL-21</a> (RentNotFoundException paralelo a ResourceNotFoundException), <a href="#CTRL-22">CTRL-22</a> (NoPriceForRentRangeException → 500 disfraza invariante), <a href="#CTRL-23">CTRL-23</a>/24 (re-throw + sin log)
│   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ImageController.java">ImageController.java</a>                                          ❌ <a href="#CTRL-4">CTRL-4</a> (@PreAuthorize mezclado con WebAuthConfig matchers)
│   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/LandingController.java">LandingController.java</a>                                        ✅
│   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/LoginControllerAdvice.java">LoginControllerAdvice.java</a>                                    ❌ <a href="#CTRL-5">CTRL-5</a> (DEBUG para evento que debería ser WARN según docs/logging.md)
│   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/MyListingsController.java">MyListingsController.java</a>                                     ❌ <a href="#CTRL-6">CTRL-6</a> (no clampea page > totalPages — mismo patrón que <a href="#A15">A15</a>)
│   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/PausesController.java">PausesController.java</a>                                         ❌ <a href="#CTRL-8">CTRL-8</a> (DTO mapping Block→BlockedDateRange en controller, debería estar en service)
│   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProductStatisticsController.java">ProductStatisticsController.java</a>                              ❌ <a href="#CTRL-10">CTRL-10</a> (`Month.values()` pasado a la view — presentación en controller)
│   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProfileController.java">ProfileController.java</a>                                        ❌ <a href="#CTRL-11">CTRL-11</a> (renderProfileView con casts + form pre-population), <a href="#CTRL-12">CTRL-12</a> (magic strings de flashAttribute keys)
│   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/PublishProductController.java">PublishProductController.java</a>                                 ⚠️ <a href="#CTRL-14">CTRL-14</a> (model.addObject redundante)
│   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ReportController.java">ReportController.java</a>                                         ❌ <a href="#CTRL-16">CTRL-16</a>,17 (magic strings + redirect URLs)
│   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/RentRequestControllerAdvice.java">RentRequestControllerAdvice.java</a>                              ✅
│   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/RequestLocationController.java">RequestLocationController.java</a>                                ⚠️ <a href="#CTRL-18">CTRL-18</a> (view path repetido)
│   └── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/VerifyEmailController.java">VerifyEmailController.java</a>                                    ❌ <a href="#CTRL-19">CTRL-19</a> (autoLogin post-verify, mismo riesgo de bypass que <a href="#S1">S1</a>), <a href="#CTRL-20">CTRL-20</a> (DEBUG donde debería ser INFO)
├── dto/
│   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/dto/NavbarCounters.java">NavbarCounters.java</a>                                           ❌ <a href="#DTO-5">DTO-5</a> (isProfilePending() no respeta el javadoc — bug funcional)
│   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/dto/QuoteResponse.java">QuoteResponse.java</a>                                            ✅
│   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/dto/RentData.java">RentData.java</a>                                                 ❌ <a href="#DTO-1">DTO-1</a> (List&lt;Image&gt; entidad JPA expuesta a view), <a href="#DTO-3">DTO-3</a> (null-handling diferente a RentManageView)
│   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/dto/RentFilterTab.java">RentFilterTab.java</a>                                            ⚠️ <a href="#DTO-4">DTO-4</a> (slugs en español acoplados a URLs)
│   └── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/dto/RentManageView.java">RentManageView.java</a>                                           ❌ <a href="#DTO-1">DTO-1</a> (Product/Price JPA expuestos), <a href="#DTO-2">DTO-2</a> (DateTimeFormatter hardcoded locale-blind dd/MM/yyyy + hh:mm a)
├── exception/
│   └── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/exception/ImageProcessingException.java">ImageProcessingException.java</a>                                 ❌ <a href="#EXC-1">EXC-1</a> (sin @ExceptionHandler → catch-all 500 en lugar de BindingResult), <a href="#EXC-2">EXC-2</a> (location convention drift)
├── form/                                                             (forms faltantes en <a href="#V2">V2</a>:)
│   ├── ApproveLocationForm.java, CreateLocationForm.java             ⚠️ <a href="#FORM-5">FORM-5</a> (regex slug permite vacío con `?` final)
│   ├── ChangePasswordForm.java                                       ⚠️ usa @NewPasswordMatch (duplicado de @PasswordsMatch — ver <a href="#CC-2">CC-2</a>)
│   ├── DeactivateUserForm.java                                       ❌ <a href="#FORM-3">FORM-3</a> (reason sin @NotBlank ni @Pattern)
│   ├── PublishProductForm.java                                       ❌ <a href="#FORM-6">FORM-6</a> (title/description/brand sin @Pattern), <a href="#FORM-7">FORM-7</a> (locationId sin existence validator), <a href="#FORM-12">FORM-12</a> (SpecialPrice inner class con toDto reverso), <a href="#FORM-13">FORM-13</a> (getImageBytes() hace I/O y tira ImageProcessingException — viola contrato JavaBean)
│   ├── RegisterForm.java                                             ❌ <a href="#CC-5">CC-5</a> (returnUrl sin @Pattern — defense-in-depth contra open-redirect; LoginController.safeRefererPath ya sanitiza, pero el form no protege)
│   ├── RentResponseForm.java                                         ⚠️ <a href="#FORM-8">FORM-8</a> (Boolean accepted boxed sin necesidad)
│   ├── ReportProductForm.java                                        ❌ <a href="#FORM-1">FORM-1</a> (comments libre sin @Pattern)
│   ├── ResolveReportForm.java                                        ❌ <a href="#FORM-2">FORM-2</a> (reason libre sin @NotBlank/@Pattern)
│   ├── ReviewForm.java                                               ⚠️ <a href="#FORM-9">FORM-9</a> (rentId sin @NotNull)
│   ├── RequestLocationForm.java                                      ⚠️ <a href="#FORM-4">FORM-4</a> (cityName/countryRegion sin @Pattern)
│   ├── UpdateAvailabilityForm.java                                   ❌ <a href="#FORM-11">FORM-11</a> (populateDefaultsFor business logic en form)
│   └── UpdateCbuForm.java                                            ⚠️ <a href="#FORM-10">FORM-10</a> (regex + @Size redundantes)
├── util/
│   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/util/JsonUtils.java">JsonUtils.java</a>                                                ✅
│   ├── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/util/PublicationFormOptionsHelper.java">PublicationFormOptionsHelper.java</a>                             ❌ <a href="#UTIL-2">UTIL-2</a> (maxMb=10, maxFiles=7 duplicados con @ValidProductImages y WebConfig)
│   └── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/util/RentProgressHelper.java">RentProgressHelper.java</a>                                      ❌ <a href="#UTIL-3">UTIL-3</a> (@Component sin estado, debería ser utility class o método del enum), <a href="#UTIL-5">UTIL-5</a> (default branch sin LOGGER.warn)
├── validation/annotations/                                            ❌ <a href="#ANN-1">ANN-1</a> (3 anotaciones con message() default "")
├── validation/validators/                                             ❌ <a href="#VAL-1">VAL-1</a> (ProductSizeForCategoryValidator throws-based en lugar de predicado), <a href="#VAL-3">VAL-3</a> (NotSelfProviderValidator hace 2 queries), <a href="#VAL-4">VAL-4</a>..VAL-7 (6 validators hardcoded a forms específicos), <a href="#VAL-10">VAL-10</a> (MIME magic strings ×3), <a href="#VAL-11">VAL-11</a> (MIME type del cliente sin sniff de bytes — upload-XSS vector)
│
└── src/main/webapp/WEB-INF/                                          (faltantes <a href="#V2">V2</a>:)
    ├── views/layout/head.jsp                                          ❌ <a href="#VW-1">VW-1</a> (CDN bootstrap CSS con `...&gt;` literal malformado + sin integrity)
    ├── views/edit/editProduct.jsp                                     ❌ <a href="#VW-2">VW-2</a> (JSON con EL crudo en `&lt;script type="application/json"&gt;`), <a href="#VW-3">VW-3</a> (data-context-path con EL raw — `&lt;c:url&gt;` ausente)
    ├── views/admin/reports.jsp, reports-repeated.jsp                  ❌ <a href="#VW-4">VW-4</a> (aria-label hardcoded en inglés)
    ├── views/landing/landing.jsp                                      ⚠️ <a href="#VW-5">VW-5</a> (title hardcoded)
    ├── views/location/requestLocation.jsp                             ❌ <a href="#VW-6">VW-6</a> (onclick="history.back()" inline)
    ├── views/publish/publishProduct.jsp                               ❌ <a href="#VW-7">VW-7</a> (onclick="goBackOrHome()" inline + ~22 LOC `&lt;script&gt;` inline)
    ├── views/rent/manage.jsp, review.jsp                              ❌ <a href="#VW-8">VW-8</a> (`&lt;html lang="es"&gt;` hardcoded en lugar de respetar locale), <a href="#VW-9">VW-9</a> (onclick handlers para lightbox)
    ├── views/history/list.jsp                                         ⚠️ <a href="#VW-10">VW-10</a> (`&lt;fmt:formatDate pattern="dd/MM/yyyy HH:mm"/&gt;` locale-fragile)
    ├── views/statistics/product.jsp                                   ⚠️ <a href="#VW-11">VW-11</a> (fn:substring(monthName,0,3) — locale-fragile)
    ├── tags/admin-tabs.tag                                            ⚠️ <a href="#VW-12">VW-12</a> (aria-label en inglés — mismo issue <a href="#VW-4">VW-4</a>)
    ├── tags/button.tag                                                ❌ <a href="#VW-13">VW-13</a> (expone atributo `onclick` — habilita y normaliza el patrón inline en todo el codebase)
    ├── tags/image-carousel.tag                                        ❌ <a href="#VW-14">VW-14</a> (9 onclick handlers inline en ~50 LOC) + <a href="#VW-15">VW-15</a> (60 LOC inline `&lt;script&gt;`) + <a href="#VW-16">VW-16</a> (`${ctx}/images/...` en lugar de `&lt;c:url&gt;`)
    ├── tags/image-gallery.tag                                         ❌ <a href="#VW-17">VW-17</a> (onclick="showImage(${image.id})" + dependencia global por nombre con image-carousel.tag)
    ├── tags/pagination.tag                                            ❌ <a href="#VW-18">VW-18</a> (URLs concatenadas con `${baseUrl}&amp;page=${i}` — `&lt;c:url&gt;+&lt;c:param&gt;` ausente, frágil ante doble `?`)
    ├── tags/product-card.tag                                          ❌ <a href="#VW-19">VW-19</a> (6 onclick handlers + 45 LOC inline `&lt;script&gt;`)
    ├── tags/product-details-fields.tag                                ❌ <a href="#VW-20">VW-20</a> (~100 LOC inline `&lt;script&gt;` para special prices)
    ├── tags/rent-card.tag                                             ❌ <a href="#VW-21">VW-21</a> (onclick="pcNav(...)" + ~18 LOC inline `&lt;script&gt;` con flag global `__pcNavInit`)
    └── tags/{price,product-attribute-total,rent-total-price}.tag      ⚠️ <a href="#VW-22">VW-22</a> ('$' fallback hardcoded en 4 tags — duplicado del problema de currency)
</pre>

### TABLA ADICIONAL — Hallazgos V2.1

| ID | Sev | Área | Descripción corta | Archivo:línea | Plan |
|----|-----|------|-------------------|---------------|------|
| <a id="CTRL-11"></a>**CTRL-11** | ALTA | Layering | `ProfileController.renderProfileView` hace casts `(UpdateNameForm) model.asMap().get(...)` + pre-population de 5 forms desde `loggedUser` — presentación en controller | `ProfileController.java:177-203` | _(inline)_ |
| <a id="CTRL-22"></a>**CTRL-22** | ALTA | Layering | `NoPriceForRentRangeException` mapeada a 500 con comentario "domain invariant" — si es invariante no se tira; si se tira debe ser 4xx | `GlobalExceptionHandler.java:68-70` | _(inline)_ |
| <a id="CTRL-25"></a>**CTRL-25** | ALTA | Performance | `CurrentUserAdvice.navbarCounters` ejecuta 3-5 service calls (queries DB) en **cada request** del package controller → hot path multiplicado por tabla | `CurrentUserAdvice.java:50-67` | [`15_CTRL25_navbar-hot-path`](alta/plan_15_CTRL25_navbar-hot-path.md) |
| <a id="CTRL-26"></a>**CTRL-26** | ALTA | Performance | `loggedUser` resuelto con `userService.findById` en **cada request** además de los counters → 1 query extra global | `CurrentUserAdvice.java:47` | [`15_CTRL25_navbar-hot-path`](alta/plan_15_CTRL25_navbar-hot-path.md) |
| <a id="AUTH-1"></a>**AUTH-1** | ALTA | Layering | `RentAccessHandler.canCreateRent` re-implementa regla "renter ≠ provider" — debe vivir solo en `RentService.createRent` | `RentAccessHandler.java:31-42` | _(inline)_ |
| <a id="AUTH-4"></a>**AUTH-4** | ALTA | Seguridad | `AuthUser.getUser()` expone el domain `User` completo (CBU, name, address) al principal → accesible vía `<sec:authentication property="principal.user.cbu"/>` en JSPs | `AuthUser.java:21-23` | _(inline)_ |
| <a id="EXC-1"></a>**EXC-1** | ALTA | Robustez | `ImageProcessingException` no tiene `@ExceptionHandler` → cae en catch-all 500 cuando lo correcto es renderizar form con `BindingResult` | `ImageProcessingException.java` + `GlobalExceptionHandler.java` | _(inline)_ |
| <a id="DTO-1"></a>**DTO-1** | ALTA | Layering | `RentData.productImages` (`List<Image>`) y `RentManageView.product`/`currentPrice` exponen entidades JPA con `@Transient` derivado a la view (extiende M4) | `RentData.java:3-7,21,69` + `RentManageView.java:33-34,168-169` | _(inline)_ |
| <a id="DTO-2"></a>**DTO-2** | ALTA | Vista/i18n | `RentManageView` define `DateTimeFormatter.ofPattern("dd/MM/yyyy")` y `"hh:mm a"` **hardcoded sin locale** → usuarios EN/FR ven formato es-AR | `RentManageView.java:17-18,98-115` | _(inline)_ |
| <a id="VAL-1"></a>**VAL-1** | ALTA | Layering | `ProductSizeForCategoryValidator` hace `try/catch (InvalidSizeForCategoryException)` para controlar flow + usa `ex.getMessage()` como template (con clave `{...}` adentro) | `ProductSizeForCategoryValidator.java:34-43` | _(inline)_ |
| <a id="VAL-4"></a>**VAL-4** | ALTA | Calidad | `PasswordMatchValidator implements ConstraintValidator<PasswordMatch, RegisterForm>` — hardcoded a `RegisterForm`, contradice doc "Decoupling validators from specific forms" | `PasswordMatchValidator.java:9` | [`16_VAL456_validators-hardcoded-forms`](alta/plan_16_VAL456_validators-hardcoded-forms.md) |
| <a id="VAL-5"></a>**VAL-5** | ALTA | Calidad | `NewPasswordMatchValidator` hardcoded a `ChangePasswordForm` (mismo issue que VAL-4) | `NewPasswordMatchValidator.java:9` | [`16_VAL456_validators-hardcoded-forms`](alta/plan_16_VAL456_validators-hardcoded-forms.md) |
| <a id="VAL-6"></a>**VAL-6** | ALTA | Calidad | `AtLeastOneImageValidator` hardcoded a `EditProductForm`; `RequiredNewImagesValidator`/`NoOverlapping*Validator`/`NoSpecialMatchingDefaultValidator` hardcoded a `PublishProductForm`; `RentAvailabilityValidator` hardcoded a `RentForm` | varios validators | [`16_VAL456_validators-hardcoded-forms`](alta/plan_16_VAL456_validators-hardcoded-forms.md) |
| <a id="VAL-11"></a>**VAL-11** | ALTA | Seguridad | MIME type validado desde `Content-Type` del cliente (no bytes-sniff) en `PaymentProofValidator`/`ProductImagesValidator`/`ProfilePictureValidator` → upload-XSS / RCE | varios validators | _(inline)_ |
| <a id="FORM-1"></a>**FORM-1** | ALTA | Seguridad | `ReportProductForm.comments` solo `@Size(max=1000)` — sin `@NotBlank` ni `@Pattern` → reports vacíos + stored-XSS-by-content si la vista admin no escapa | `ReportProductForm.java:14` | _(inline)_ |
| <a id="FORM-2"></a>**FORM-2** | ALTA | Seguridad | `ResolveReportForm.reason` sin `@NotBlank` ni `@Pattern` — texto del admin que persiste en audit log y se envía al reportante | `ResolveReportForm.java:14` | _(inline)_ |
| <a id="FORM-3"></a>**FORM-3** | ALTA | Seguridad | `DeactivateUserForm.reason` sin `@NotBlank` (la cátedra exige razón de auditoría no vacía) | `DeactivateUserForm.java:7-8` | _(inline)_ |
| <a id="FORM-6"></a>**FORM-6** | ALTA | Seguridad | `PublishProductForm.title/description/brand` sin `@Pattern` — campos públicos del catálogo (XSS-by-content) | `PublishProductForm.java:39-69` | _(inline)_ |
| <a id="FORM-13"></a>**FORM-13** | ALTA | Calidad | `PublishProductForm.getImageBytes()` hace I/O dentro del getter y tira `ImageProcessingException` — viola contrato JavaBean (getters puros) | `PublishProductForm.java:167-177` | _(inline)_ |
| <a id="VW-1"></a>**VW-1** | ALTA | Vista | `head.jsp:40` `<link href="..." rel="stylesheet" ...>` — `...>` literal en source (sintaxis HTML inválida) y sin `integrity=`/`crossorigin=` (las otras dos CDN sí los tienen) | `webapp/WEB-INF/views/layout/head.jsp:40` | _(inline)_ |
| <a id="VW-13"></a>**VW-13** | ALTA | Vista | `button.tag:82` expone el atributo `onclick` y lo emite en el HTML → habilita y normaliza inline event handlers en todo el codebase (causa raíz de VW-6/VW-7/VW-9/VW-14/VW-17/VW-19/VW-21) | `tags/button.tag:82` | [`17_VW_jsp-inline-events-pass2`](alta/plan_17_VW_jsp-inline-events-pass2.md) |
| <a id="VW-14"></a>**VW-14** | ALTA | Vista | `image-carousel.tag` 9 `onclick=` inline en ~50 LOC (lightbox + carousel arrows) | `tags/image-carousel.tag:24,33,40,44,56,57,59,61,63` | [`17_VW_jsp-inline-events-pass2`](alta/plan_17_VW_jsp-inline-events-pass2.md) |
| <a id="VW-15"></a>**VW-15** | ALTA | Vista | `image-carousel.tag:68-128` 60 LOC `<script>` inline (extiende V2) | `tags/image-carousel.tag:68-128` | [`17_VW_jsp-inline-events-pass2`](alta/plan_17_VW_jsp-inline-events-pass2.md) |
| <a id="VW-19"></a>**VW-19** | ALTA | Vista | `product-card.tag` 6 `onclick=`/`onchange=` + 45 LOC inline `<script>` con `pcNavFromButton`/`pcSubmitToggleForm` | `tags/product-card.tag:78,85,101,197,208,243,253-297` | [`17_VW_jsp-inline-events-pass2`](alta/plan_17_VW_jsp-inline-events-pass2.md) |
| <a id="VW-20"></a>**VW-20** | ALTA | Vista | `product-details-fields.tag` ~100 LOC inline `<script>` para gestión dinámica de special prices | `tags/product-details-fields.tag:191-292` | [`17_VW_jsp-inline-events-pass2`](alta/plan_17_VW_jsp-inline-events-pass2.md) |
| <a id="VW-21"></a>**VW-21** | ALTA | Vista | `rent-card.tag` `onclick="pcNav(event,...)"` + `<script>` con flag global `window.__pcNavInit` (coordinación entre tags por nombres globales) | `tags/rent-card.tag:76,82,170,175,280-298` | [`17_VW_jsp-inline-events-pass2`](alta/plan_17_VW_jsp-inline-events-pass2.md) |
| <a id="CTRL-1"></a>**CTRL-1** | MEDIA | Calidad | `AdminLocationController` view paths "admin/locations" repetidos sin constante | `AdminLocationController.java:46,57,81` | _(inline)_ |
| <a id="CTRL-4"></a>**CTRL-4** | MEDIA | Layering | `ImageController:27` usa `@PreAuthorize` mezclando con la ACL de `WebAuthConfig` — pick one | `ImageController.java:27` | _(inline)_ |
| <a id="CTRL-5"></a>**CTRL-5** | MEDIA | Logging | `LoginControllerAdvice:22` log DEBUG para identity conflict — debería ser WARN ("business rules rejected") | `LoginControllerAdvice.java:22` | _(inline)_ |
| <a id="CTRL-6"></a>**CTRL-6** | MEDIA | Pag/Search | `MyListingsController` no clampea `page > totalPages` (mismo patrón que A15/A17) | `MyListingsController.java:30-31` | _(inline)_ |
| <a id="CTRL-8"></a>**CTRL-8** | MEDIA | Layering | `PausesController.buildManageView` transforma `List<Block>` → `List<BlockedDateRange>` en el controller (DTO mapping debería estar en el service) | `PausesController.java:74-76` | _(inline)_ |
| <a id="CTRL-10"></a>**CTRL-10** | MEDIA | Layering | `ProductStatisticsController:34` `mav.addObject("months", Month.values())` — presentación tied to `java.time.Month` desde controller | `ProductStatisticsController.java:34` | _(inline)_ |
| <a id="CTRL-12"></a>**CTRL-12** | MEDIA | Calidad | `ProfileController` flashAttribute keys (`"photoSuccess"`, `"passwordSuccess"`, etc.) sin constantes — 8 magic strings | `ProfileController.java:74-175` | _(inline)_ |
| <a id="CTRL-19"></a>**CTRL-19** | MEDIA | Seguridad | `VerifyEmailController:52` `AuthSupport.autoLogin(...)` post-verify (mismo patrón que S1 / C8) — bypass del flujo de Spring Security | `VerifyEmailController.java:52` | _(inline)_ |
| <a id="CTRL-21"></a>**CTRL-21** | MEDIA | Calidad | `RentNotFoundException` y `ResourceNotFoundException` son dos jerarquías paralelas de "not found" — pick one | `GlobalExceptionHandler.java:38-42` | _(inline)_ |
| <a id="AUTH-2"></a>**AUTH-2** | MEDIA | Calidad | `RentAccessHandler` recibe `String rentIdStr` y hace `Long.parseLong` con catch — debería recibir `Long` (Spring ya mapea 404 vía `MethodArgumentTypeMismatchException`) | `RentAccessHandler.java:31,45,55,65,82-89` | _(inline)_ |
| <a id="BIND-2"></a>**BIND-2** | MEDIA | i18n | `CommaDecimalEditor` con mensaje literal "El precio debe usar coma..." sin clave `messages*.properties` | `CommaDecimalEditor.java:20-21,27-28` | _(inline)_ |
| <a id="DTO-5"></a>**DTO-5** | MEDIA | Calidad | `NavbarCounters.isProfilePending()` devuelve solo `emailUnverified` pero el javadoc dice "any user-level signal" — bug funcional / doc-divergencia | `NavbarCounters.java:38-41` | _(inline)_ |
| <a id="EXC-2"></a>**EXC-2** | MEDIA | Layering | `ImageProcessingException` vive en `webapp/exception/` cuando la convención es `service-contracts/exceptions/` (1 lone divergencia) | `webapp/exception/ImageProcessingException.java` | _(inline)_ |
| <a id="UTIL-2"></a>**UTIL-2** | MEDIA | Calidad | `PublicationFormOptionsHelper.buildPublishFormConfigJson` `maxMb=10`/`maxFiles=7` hardcoded — duplicado con `@ValidProductImages` validator y `WebConfig` (Single Source of Truth violation) | `PublicationFormOptionsHelper.java:32-33` | _(inline)_ |
| <a id="UTIL-3"></a>**UTIL-3** | MEDIA | Calidad | `RentProgressHelper` `@Component` stateless puro — debería ser utility class (`final` + `private` constructor) o método del enum `RentStatus` | `RentProgressHelper.java:9-10` | _(inline)_ |
| <a id="VAL-3"></a>**VAL-3** | MEDIA | Performance | `NotSelfProviderValidator:33-37` hace `existsById(id)` y luego `getProductById(id)` — 2 queries para 1 check | `NotSelfProviderValidator.java:33-37` | _(inline)_ |
| <a id="VAL-10"></a>**VAL-10** | MEDIA | Calidad | MIME types `"image/png"`/`"image/jpeg"`/`"image/jpg"` magic strings duplicados en 3 validators (`PaymentProof`, `ProductImages`, `ProfilePicture`) | varios validators | _(inline)_ |
| <a id="FORM-4"></a>**FORM-4** | MEDIA | Seguridad | `CreateLocationForm`/`RequestLocationForm.cityName/countryRegion` sin `@Pattern` — campos públicos | `CreateLocationForm.java:11,15`, `RequestLocationForm.java:10,14` | _(inline)_ |
| <a id="FORM-11"></a>**FORM-11** | MEDIA | Layering | `UpdateAvailabilityForm.populateDefaultsFor` (lines 118-139) — lógica de "shift to one hour past from" en el form en lugar del service | `UpdateAvailabilityForm.java:118-139` | _(inline)_ |
| <a id="FORM-12"></a>**FORM-12** | MEDIA | Layering | `PublishProductForm$SpecialPrice` constructor `(SpecialPriceDto)` y `getSpecialPriceDtos()` — domain-translation reverso dentro del form | `PublishProductForm.java:80-118` | _(inline)_ |
| <a id="CC-2"></a>**CC-2** | MEDIA | Calidad | `@PasswordMatch` + `@PasswordsMatch` + `@NewPasswordMatch` — tres anotaciones para la misma regla; solo `PasswordsMatch` está bien diseñada (las otras dos hardcoded a forms) | varios | [`16_VAL456_validators-hardcoded-forms`](alta/plan_16_VAL456_validators-hardcoded-forms.md) |
| <a id="CC-5"></a>**CC-5** | MEDIA | Seguridad | `RegisterForm.returnUrl` sin `@Pattern` — defense-in-depth contra open-redirect (mitigado por `AuthSupport.sanitizeInternalUrl` en LoginController) | `RegisterForm.java:37` | _(inline)_ |
| <a id="VW-2"></a>**VW-2** | MEDIA | Vista | `editProduct.jsp:59` `<script type="application/json">` con `${img.id}` interpolado sin `<c:out>` (img.id es Long → seguro, pero rompe convención) | `views/edit/editProduct.jsp:59` | _(inline)_ |
| <a id="VW-3"></a>**VW-3** | MEDIA | Vista | `editProduct.jsp:58` `data-context-path="${pageContext.request.contextPath}"` — `<c:url>` ausente | `views/edit/editProduct.jsp:58` | _(inline)_ |
| <a id="VW-4"></a>**VW-4** | MEDIA | i18n | `admin/reports.jsp:63` + `admin/reports-repeated.jsp:49` + `admin-tabs.tag:31` `aria-label="..."` hardcoded en inglés (i18n alcanza aria-label) | varios | _(inline)_ |
| <a id="VW-6"></a>**VW-6** | MEDIA | Vista | `requestLocation.jsp:78` `onclick="history.back(); return false;"` inline | `views/location/requestLocation.jsp:78` | [`17_VW_jsp-inline-events-pass2`](alta/plan_17_VW_jsp-inline-events-pass2.md) |
| <a id="VW-7"></a>**VW-7** | MEDIA | Vista | `publishProduct.jsp:60` `onclick="goBackOrHome(); return false;"` inline + `:74-96` `<script>` ~22 LOC | `views/publish/publishProduct.jsp:60,74-96` | [`17_VW_jsp-inline-events-pass2`](alta/plan_17_VW_jsp-inline-events-pass2.md) |
| <a id="VW-8"></a>**VW-8** | MEDIA | i18n | `rent/manage.jsp:8` + `rent/review.jsp:10` `<html lang="es">` hardcoded — no respeta locale | varios | _(inline)_ |
| <a id="VW-9"></a>**VW-9** | MEDIA | Vista | `rent/manage.jsp:522,910,911,912` `onclick=` para lightbox de payment proof | `views/rent/manage.jsp:522,910-912` | [`17_VW_jsp-inline-events-pass2`](alta/plan_17_VW_jsp-inline-events-pass2.md) |
| <a id="VW-10"></a>**VW-10** | MEDIA | Vista/i18n | `history/list.jsp:65` `<fmt:formatDate pattern="dd/MM/yyyy HH:mm"/>` — locale-fragile | `views/history/list.jsp:65` | _(inline)_ |
| <a id="VW-11"></a>**VW-11** | MEDIA | Vista/i18n | `statistics/product.jsp:231,245,280,295,316` `${fn:substring(mv.month.month, 0, 3)}` — abreviar nombre del mes por cortar 3 chars no funciona uniforme en es/en/fr | `views/statistics/product.jsp` | _(inline)_ |
| <a id="VW-16"></a>**VW-16** | MEDIA | Vista | `image-carousel.tag:29,37` + `image-gallery.tag:21` `src="${ctx}/images/..."` concat de context path — `<c:url>` ausente | varios tags | _(inline)_ |
| <a id="VW-17"></a>**VW-17** | MEDIA | Vista | `image-gallery.tag:18` `onclick="showImage(${image.id})"` inline + acoplamiento por nombre global con `image-carousel.tag` | `tags/image-gallery.tag:18,21` | [`17_VW_jsp-inline-events-pass2`](alta/plan_17_VW_jsp-inline-events-pass2.md) |
| <a id="VW-18"></a>**VW-18** | MEDIA | Pag/Search | `pagination.tag` URLs concatenando `${fn:escapeXml(baseUrl)}&amp;page=${i}` — frágil ante doble `?`/`&`; debería usar `<c:url>` + `<c:param>` | `tags/pagination.tag:33,49,66,86,106,123` | _(inline)_ |
| <a id="VW-22"></a>**VW-22** | MEDIA | Vista/i18n | Fallback de moneda `'$'` hardcoded en `price.tag:13`, `product-attribute-total.tag:22`, `rent-total-price.tag:11`, `editProduct.jsp:132,176`, `rent/manage.jsp:386` — debe venir del enum `Currency` o `messages*.properties` | varios | _(inline)_ |
| <a id="CTRL-2"></a>**CTRL-2** | BAJA | Calidad | `AdminLocationController` redirects `"redirect:/admin/locations"` repetidos | `AdminLocationController.java:59,68` | _(inline)_ |
| <a id="CTRL-7"></a>**CTRL-7** | BAJA | Calidad | `MyListingsController` agrega tanto `page` (objeto Page) como `publications` (su .content) al model — redundante | `MyListingsController.java:32,35` | _(inline)_ |
| <a id="CTRL-9"></a>**CTRL-9** | BAJA | Calidad | `PausesController` redirect `"redirect:/products/" + id + "/pauses"` repetido | `PausesController.java:59,68` | _(inline)_ |
| <a id="CTRL-13"></a>**CTRL-13** | BAJA | Logging | `ProfileController` sin SLF4J logger declarado | `ProfileController.java` | _(inline)_ |
| <a id="CTRL-14"></a>**CTRL-14** | BAJA | Calidad | `PublishProductController:34-37` re-agrega `publishForm` al model (cosmético) | `PublishProductController.java:34-37` | _(inline)_ |
| <a id="CTRL-15"></a>**CTRL-15** | BAJA | Calidad | `PublishProductController:68` redirect URL por concat | `PublishProductController.java:68` | _(inline)_ |
| <a id="CTRL-16"></a>**CTRL-16** | BAJA | Calidad | `ReportController:44` magic string `"invalid"` como flash error value | `ReportController.java:44` | _(inline)_ |
| <a id="CTRL-17"></a>**CTRL-17** | BAJA | Calidad | `ReportController:45,49` redirect URLs repetidos | `ReportController.java:45,49` | _(inline)_ |
| <a id="CTRL-18"></a>**CTRL-18** | BAJA | Calidad | `RequestLocationController:30,40` view path repetido | `RequestLocationController.java:30,40` | _(inline)_ |
| <a id="CTRL-20"></a>**CTRL-20** | BAJA | Logging | `VerifyEmailController:51,61` log DEBUG donde debería ser INFO (email verified / token issued) | `VerifyEmailController.java:51,61` | _(inline)_ |
| <a id="CTRL-23"></a>**CTRL-23** | BAJA | Calidad | `GlobalExceptionHandler:109-113` re-throw de `AccessDeniedException` desde catch-all — debería ser handler dedicado | `GlobalExceptionHandler.java:109-113` | _(inline)_ |
| <a id="CTRL-24"></a>**CTRL-24** | BAJA | Logging | Handlers de 404 en `GlobalExceptionHandler` sin log line (info de traceability) | varios | _(inline)_ |
| <a id="CTRL-27"></a>**CTRL-27** | BAJA | Calidad | `CurrentUserAdvice:39` check `!auth.isAuthenticated()` divergente del pattern canónico en `docs/security.md` (falta `|| "anonymousUser".equals(auth.getName())`) | `CurrentUserAdvice.java:39` |
| <a id="AUTH-3"></a>**AUTH-3** | BAJA | Robustez | `RentAccessHandler.canAccessAsRenter:61,93` `rent.getRenter().getId()` sin null-check (asimetría con `rent.getProduct()` que sí null-checkea) | `RentAccessHandler.java:61,93` | _(inline)_ |
| <a id="BIND-1"></a>**BIND-1** | BAJA | Calidad | `CommaDecimalEditor` posiblemente no registrado con `@InitBinder` — verificar si es dead code | `CommaDecimalEditor.java` | _(inline)_ |
| <a id="DTO-3"></a>**DTO-3** | BAJA | Calidad | Convención inconsistente para "missing user → display name" entre `RentData.of:56-58` y `RentManageView.of:117-126,148-156` | varios DTOs | _(inline)_ |
| <a id="DTO-4"></a>**DTO-4** | BAJA | i18n | `RentFilterTab` slugs en español en URL surface (`activas`/`finalizadas`/etc.) — acoplado a un locale | `RentFilterTab.java:6-9` | _(inline)_ |
| <a id="EXC-3"></a>**EXC-3** | BAJA | Calidad | `ImageProcessingException` no-`final` + solo constructor (message, cause) — sin overload | `ImageProcessingException.java` | _(inline)_ |
| <a id="UTIL-1"></a>**UTIL-1** | BAJA | Calidad | `PublicationFormOptionsHelper` no `final` ni es utility class (es `@Component` stateful) — naming "Helper" engañoso | `PublicationFormOptionsHelper.java:18` | _(inline)_ |
| <a id="UTIL-4"></a>**UTIL-4** | BAJA | Calidad | `RentProgressHelper.ProgressData` (lines 82-93) — debería vivir en `webapp/dto/` | `RentProgressHelper.java:82-93` | _(inline)_ |
| <a id="UTIL-5"></a>**UTIL-5** | BAJA | Logging | `RentProgressHelper:74-76` default branch silently returns all-`"future"` sin LOGGER.warn | `RentProgressHelper.java:74-76` | _(inline)_ |
| <a id="FORM-5"></a>**FORM-5** | BAJA | Calidad | `ApproveLocationForm:12` regex slug con `?` final que permite vacío (con `@NotBlank` no es bug pero la regex es semánticamente débil) | `ApproveLocationForm.java:12`, `CreateLocationForm.java:19` | _(inline)_ |
| <a id="FORM-7"></a>**FORM-7** | BAJA | Calidad | `PublishProductForm.locationId` sin existence-validator (similar a `@ExistingProductId`) | `PublishProductForm.java:55` | _(inline)_ |
| <a id="FORM-8"></a>**FORM-8** | BAJA | Calidad | `RentResponseForm.accepted` `Boolean` boxed sin necesidad (`boolean` primitivo alcanza) | `RentResponseForm.java:8` | _(inline)_ |
| <a id="FORM-9"></a>**FORM-9** | BAJA | Calidad | `ReviewForm.rentId` sin `@NotNull` (controller hace ownership check después, pero convención exige validación de presencia) | `ReviewForm.java:18` | _(inline)_ |
| <a id="FORM-10"></a>**FORM-10** | BAJA | Calidad | `UpdateCbuForm:9` regex `^$|^\d{22}$` + `@Size(max=22)` redundantes | `UpdateCbuForm.java:9` |
| <a id="VAL-8"></a>**VAL-8** | BAJA | Calidad | `NewUserValidator:18-22` sin null-guard explícito en `email` (relies on combinar con @NotBlank) | `NewUserValidator.java:18-22` | _(inline)_ |
| <a id="VAL-9"></a>**VAL-9** | BAJA | Calidad | `CurrentPasswordMatchesValidator:26` retorna `false` con mensaje `"currentIncorrect"` cuando no hay auth — engañoso | `CurrentPasswordMatchesValidator.java:26` | _(inline)_ |
| <a id="VAL-12"></a>**VAL-12** | BAJA | Calidad | `FutureOrPresentDateValidator:17` `!value.isBefore(today)` — más legible como `isEqual(today) || isAfter(today)` | `FutureOrPresentDateValidator.java:17` |
| <a id="ANN-1"></a>**ANN-1** | BAJA | Calidad | `ValidPaymentProof`/`ValidProductImages`/`ValidProfilePicture` `message() default ""` — sin clave i18n fallback | varios annotations | _(inline)_ |
| <a id="CC-1"></a>**CC-1** | BAJA | Calidad | `PauseForm.pauseTo` sin sanity check de máximo razonable (años en el futuro arbitrarios) | `PauseForm.java` | _(inline)_ |
| <a id="CC-3"></a>**CC-3** | BAJA | Calidad | `PasswordsMatch` con `password="password"`/`confirmPassword="confirmPassword"` defaults — `ChangePasswordForm` podría reutilizarlo en lugar de duplicar con `@NewPasswordMatch` | `PasswordsMatch.java:21-23` | _(inline)_ |
| <a id="CC-4"></a>**CC-4** | BAJA | Calidad | `EditGroup`/`PublishGroup extends Default` no documentado — comportamiento non-obvious | `validation/groups/*.java` | _(inline)_ |
| <a id="VW-5"></a>**VW-5** | BAJA | i18n | `landing.jsp:15` `<title>Rent The Slopes</title>` hardcoded (otras vistas usan composición i18n) | `views/landing/landing.jsp:15` | _(inline)_ |
| <a id="VW-12"></a>**VW-12** | BAJA | Vista | `admin-tabs.tag:31` aria-label inglés — duplicado con VW-4 | `tags/admin-tabs.tag:31` | _(inline)_ |
| <a id="VW-23"></a>**VW-23** | BAJA | Vista | `editProduct.jsp:132,176`: símbolo `$` hardcoded en modal price-conflict (cuando `publishForm.currency.symbol` ya está cargado en :101) | `views/edit/editProduct.jsp:132,176` | _(inline)_ |
| <a id="VW-24"></a>**VW-24** | BAJA | Vista | `rent-tabs.tag:42-52` 10 LOC inline `<script>` (pequeño pero candidato a externalizar) | `tags/rent-tabs.tag:42-52` | _(inline)_ |

**Total adenda V2.1: 144 hallazgos nuevos** (0 críticos, 44 altos, 62 medios, 38 bajos)

**Total post-V2.1: 223 hallazgos consolidados** (7 críticos · 72 altos · 92 medios · 52 bajos · 5 descartados)

### SECCIONES DETALLADAS — Adenda ALTAS (los más graves)

A continuación se detallan los 13 hallazgos ALTOS nuevos. Los MEDIOS/BAJOS están listados en la tabla con archivo:línea y fix trivial.

#### CTRL-11 — `ProfileController.renderProfileView` con casts y form pre-population

**Severidad:** ALTA · **Estado:** ⬜ pendiente · **Archivo:** `webapp/.../controller/ProfileController.java:177-203`

**Problema:** El método privado `renderProfileView` hace 5 casts inseguros `(UpdateNameForm) model.asMap().get("updateNameForm")` y luego pre-popula manualmente cada form con valores del `loggedUser`. La lógica de "si el form no fue tocado, pre-popular con los valores actuales del usuario" es presentación de bajo nivel mezclada con coerciones que delegan al modelo de Spring.

**Justificación:** `docs/domain-and-layering.md` § Controllers: *"Controllers must NOT contain business logic … must not: filter collections; sort domain data; deduplicate entities; resolve conflicts"*. El pre-population pertenece a factories `@ModelAttribute` que reciben `loggedUser` como parámetro, o a un service-level mapper.

**Fix:** convertir cada bloque a un `@ModelAttribute("updateNameForm")` method que recibe `@ModelAttribute("loggedUser") User loggedUser` y construye el form completo (o vacío) sin necesidad de casts.

---

#### CTRL-22 — `NoPriceForRentRangeException` mapeada a 500

**Severidad:** ALTA · **Estado:** ⬜ pendiente · **Archivo:** `webapp/.../controller/GlobalExceptionHandler.java:68-70`

**Problema:** El handler tiene `@ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)` con comentario "Domain invariant violated." Pero `docs/domain-and-layering.md` declara que *"Every Product always has a current Price"* es un invariante — si lo es, no puede tirarse; si puede tirarse (gap en special-prices), es business error 4xx.

**Justificación:** `docs/domain-and-layering.md` § Domain Invariants + `docs/anti-patterns.md` ("Errores de tipo de excepción"). Una excepción de dominio nunca debe mapearse a 500 — eso es exclusivo del catch-all `Exception`.

**Fix:** decidir si `NoPriceForRentRangeException` es invariante (entonces eliminar todos los lugares que la tiran) o business error (entonces mapear a 422/409 + view dedicada).

---

#### CTRL-25 / CTRL-26 — `CurrentUserAdvice` hace 4-6 queries DB por request

**Severidad:** ALTA · **Estado:** ⬜ pendiente · **Archivo:** `webapp/.../controller/CurrentUserAdvice.java:47,50-67`

**Problema:** Cada request handled by un controller dispara `loggedUser()` (1 query a `users`) + `navbarCounters(...)` que llama a `hasRenterPendingAction` + `hasProviderPendingAction` + (si admin) `hasPendingReports` + `hasPendingLocations`. Eso son **3-5 queries DB por cada pageview**. Multiplicado por todas las páginas del sitio, es un hot-path que satura la BD bajo cualquier carga real.

**Justificación:** `docs/guidelines.md` § Data Access & Performance + `docs/anti-patterns.md` § N+1 / hot paths. Aunque no es N+1 técnicamente, es multiplicación lineal por request.

**Fix:** consolidar los 4 booleans en un único método de service que devuelve `NavbarCounters` con una sola query (`SELECT EXISTS(...) AS renter, EXISTS(...) AS provider, ...`). Opcionalmente cache de 30s por user (suficiente para badges en navbar).

---

#### AUTH-1 — `RentAccessHandler.canCreateRent` duplica regla de negocio del service

**Severidad:** ALTA · **Estado:** ⬜ pendiente · **Archivo:** `webapp/.../auth/RentAccessHandler.java:31-42`

**Problema:** El SPEL handler de `@PreAuthorize` hace `!product.getProviderId().equals(userId)` — esa es la regla "renter ≠ provider" que `RentService.createRent` debe enforcear como invariante de negocio. La duplicación significa que si la regla cambia (e.g., para permitir auto-rents en testing), hay dos lugares que actualizar; y la inconsistencia entre ellos es un bug latente.

**Justificación:** `docs/domain-and-layering.md` § Layering Rules + `docs/security.md` § Ownership — service-level pattern: *"Ownership checks live in services, not controllers"* — el auth handler es parte del controller boundary.

**Fix:** dejar `canCreateRent` haciendo solo el load del product + check de "exists"; dejar la regla de provider≠renter al service (`createRent` ya tira `ForbiddenException` correctamente).

---

#### AUTH-4 — `AuthUser.getUser()` expone domain User con CBU, name, address

**Severidad:** ALTA · **Estado:** ⬜ pendiente · **Archivo:** `webapp/.../auth/AuthUser.java:21-23`

**Problema:** El principal Spring Security es `AuthUser` y desde una JSP se puede acceder a `<sec:authentication property="principal.user.cbu"/>` (porque `AuthUser.getUser()` expone el `User` JPA completo). El CBU es PII según `docs/logging.md` ("Sin tokens, CBU, contraseñas") — exponerlo en el principal lo hace alcanzable desde cualquier vista por mistake.

**Justificación:** `docs/security.md` § AuthUser: *"Controllers MUST NOT depend on AuthUser directly. AuthUser is an implementation detail of the auth package."* El getter `getUser()` rompe esa intención.

**Fix:** `AuthUser` debe exponer solo `getUserId()`, `getEmail()`, `getRole()`/`getAuthorities()`. El `getUser()` getter no debería existir — los pocos call-sites que lo usan hoy (`CurrentUserAdvice` y un `@AuthenticationPrincipal` legacy) deberían pedir el User por ID al `UserService`.

---

#### EXC-1 — `ImageProcessingException` sin `@ExceptionHandler`

**Severidad:** ALTA · **Estado:** ⬜ pendiente · **Archivo:** `webapp/.../exception/ImageProcessingException.java` + `GlobalExceptionHandler.java`

**Problema:** La excepción se tira desde `PublishProductForm.extractImages()` cuando una imagen no se puede decodificar/redimensionar. No tiene handler en `GlobalExceptionHandler`, así que cae al catch-all que mapea a 500. Pero el problema es recoverable (el user reupload con otra imagen) — debería renderizar el form con un `BindingResult` error.

**Justificación:** `docs/architecture.md` § @ControllerAdvice pair (tabla de mapping) + `docs/forms-and-validation.md` § Service-thrown business exceptions in lieu of validator.

**Fix:** o (a) agregar handler dedicado que renderiza el form con error de upload, o (b) mover la decodificación al validator (donde puede agregar el error al `BindingResult` directamente) — opción (b) es la canónica.

---

#### DTO-1 — `RentData`/`RentManageView` exponen entidades JPA a la view

**Severidad:** ALTA · **Estado:** ⬜ pendiente · **Archivo:** `webapp/.../dto/RentData.java:3-7,21,69` + `webapp/.../dto/RentManageView.java:33-34,168-169`

**Problema:** `RentData.productImages` es `List<Image>` (entidad JPA). `RentManageView.product` es `Product` y `currentPrice` es `Price` — ambas entidades. La JSP traversa `view.product.title`, `view.currentPrice.currency.symbol`, etc. Como `OpenEntityManagerInViewFilter` está activo, la sesión Hibernate sigue abierta durante el render → lazy loading durante el render → N+1 latente y acoplamiento entre vista y modelo JPA.

**Justificación:** `docs/domain-and-layering.md` § DTOs / View Models: *"DTOs and view models are data carriers only. DTOs must be fully ready to be consumed by the view."* Extiende M4 (que cubría `Product` en `Rent`).

**Fix:** los DTOs deben tener scalars (`String productTitle`, `String currencySymbol`, `List<Long> imageIds`) en lugar de entidades. Service materializa todo antes de devolver el DTO.

---

#### DTO-2 — `RentManageView` `DateTimeFormatter` hardcoded sin locale

**Severidad:** ALTA · **Estado:** ⬜ pendiente · **Archivo:** `webapp/.../dto/RentManageView.java:17-18,98-115`

**Problema:** El DTO define `DateTimeFormatter.ofPattern("dd/MM/yyyy")` y `"hh:mm a"` (AM/PM) y pre-formatea fechas/horas como `String`. Un usuario con locale `fr_FR` ve `01/05/2026 03:00 PM` en lugar de `01/05/2026 15:00`; uno con `en_US` ve `01/05/2026` en lugar de `05/01/2026`.

**Justificación:** `docs/anti-patterns.md`: *"Modelos del dominio con fechas formateadas como String — el formateo es responsabilidad de la vista, no del modelo."* Aplica a DTOs también.

**Fix:** dejar `LocalDate`/`LocalDateTime` en el DTO; formatear en la JSP con `<fmt:formatDate>` o con un message ICU.

---

#### VAL-1 — `ProductSizeForCategoryValidator` con try/catch throws-based

**Severidad:** ALTA · **Estado:** ⬜ pendiente · **Archivo:** `webapp/.../validation/validators/ProductSizeForCategoryValidator.java:34-43`

**Problema:** El validator llama `productService.validateSizeForCategory(...)` que tira `InvalidSizeForCategoryException`; captura la excepción para flow control y usa `ex.getMessage()` como template del violation. Esto es double-anti-pattern: (1) control de flujo por excepción, (2) el mensaje es una clave i18n `{...}` que Hibernate Validator puede no procesar como template dinámico.

**Justificación:** `docs/forms-and-validation.md` § "When validation encodes a business rule, the logic belongs in the Service as a dedicated method": pero el método debe ser **predicado** (`boolean isValidSize(...)`) no throw-based.

**Fix:** refactorizar `ProductService.validateSizeForCategory` para devolver `boolean`; el validator hace `if (!productService.isValidSize(...)) { addViolation }` con un mensaje estático i18n.

---

#### VAL-4 / VAL-5 / VAL-6 — 6 validators hardcoded a forms específicos

**Severidad:** ALTA · **Estado:** ⬜ pendiente · **Archivos:**
- `PasswordMatchValidator.java:9` — `ConstraintValidator<PasswordMatch, RegisterForm>`
- `NewPasswordMatchValidator.java:9` — `<NewPasswordMatch, ChangePasswordForm>`
- `AtLeastOneImageValidator.java:11` — `<AtLeastOneImage, EditProductForm>`
- `RequiredNewImagesValidator.java:11` — `<RequiredNewImages, PublishProductForm>`
- `NoOverlappingSpecialPricesValidator.java:11` — `<…, PublishProductForm>`
- `NoSpecialMatchingDefaultValidator.java:9` — `<…, PublishProductForm>`
- `RentAvailabilityValidator.java:13` — `<…, RentForm>`
- `ProductSizeForCategoryValidator.java:16` — `<…, PublishProductForm>`

**Problema:** Cada validator está acoplado al tipo concreto del form. Si una segunda form quiere reutilizar la anotación, hay que duplicar el validator. Solo `PasswordsMatchValidator` está bien diseñada con `BeanWrapperImpl`.

**Justificación:** `docs/forms-and-validation.md` § "Decoupling validators from specific forms" (verbatim): *"A validator like @PasswordMatch should not assume it is validating exactly RegisterForm. Use reflection / a contract interface so the same constraint can be reused on ResetPasswordForm, ChangePasswordForm, etc."*

**Fix:** o (a) generalizar el validator a un contract interface (`PasswordsHolder { getPassword(); getConfirmPassword(); }`), o (b) usar `BeanWrapperImpl` con field names parametrizados (como hace `PasswordsMatchValidator`). En particular `@PasswordMatch` y `@NewPasswordMatch` deben eliminarse y reemplazarse por `@PasswordsMatch(password=…, confirmPassword=…)`.

---

#### VAL-11 — MIME type de uploads tomado del cliente sin byte-sniff

**Severidad:** ALTA · **Estado:** ⬜ pendiente · **Archivos:**
- `PaymentProofValidator.java:35-37`
- `ProductImagesValidator.java:43-45`
- `ProfilePictureValidator.java:35-37`

**Problema:** Los validators chequean `file.getContentType()` contra una whitelist (`"image/png"`, `"image/jpeg"`, `"image/jpg"`). El `Content-Type` viene del cliente — un atacante envía `Content-Type: image/png` con payload arbitrario (HTML/JS/binario) y el archivo se guarda. Para `paymentProof` (admin lo descarga después) y `profilePicture` (se sirve via `/images/:id` a otros usuarios), esto es upload-XSS / stored-MIME-confusion.

**Justificación:** `docs/forms-and-validation.md` § "File upload — two layers of size limits" + principio defensivo de uploads (OWASP A03/A04). El proyecto ya valida tamaño en dos capas — falta la capa de byte-sniffing del MIME real.

**Fix:** detectar el MIME real leyendo el magic header del archivo (Apache Tika o `MimetypesFileTypeMap` o lectura manual del header de JPEG/PNG) y compararlo con la whitelist, en lugar del header HTTP. Adicionalmente, normalizar el filename para evitar `..` y path traversal.

---

#### FORM-1 / FORM-2 / FORM-3 / FORM-6 — Free-text fields sin `@Pattern`

**Severidad:** ALTA · **Estado:** ⬜ pendiente · **Archivos:**
- `ReportProductForm.comments` (FORM-1)
- `ResolveReportForm.reason` (FORM-2)
- `DeactivateUserForm.reason` (FORM-3)
- `PublishProductForm.title/description/brand` (FORM-6)

**Problema:** Campos de texto libre, todos rendereados después al admin (audit log) o al público (catálogo). Sin `@Pattern` ni sanitización un user/admin puede inyectar payloads. La vista los escapa con `<c:out>` (defense-in-depth), pero la regla del corrector (`docs/anti-patterns.md`) exige validación a nivel form también. Además `FORM-1/2/3` faltan `@NotBlank` (acepta strings vacíos como justificación de moderación).

**Justificación:** `docs/forms-and-validation.md` § Bean Validation + `docs/anti-patterns.md` (forms sin `@Pattern` aceptan `<script>`).

**Fix:** agregar `@NotBlank` donde corresponda + `@Pattern("[\\p{L}\\p{N}\\s.,;:?!'\"()-]+")` (o similar) que rechace HTML tags y caracteres de control. Documentar la decisión en el form.

---

#### FORM-13 — `PublishProductForm.getImageBytes()` hace I/O en el getter

**Severidad:** ALTA · **Estado:** ⬜ pendiente · **Archivo:** `webapp/.../form/PublishProductForm.java:156,167-177`

**Problema:** El getter `getImageBytes()` invoca `extractImages()` que hace I/O (lee bytes del `MultipartFile`) y puede tirar `ImageProcessingException` (RuntimeException) durante el getter. Esto rompe el contrato JavaBean (getters deben ser puros, idempotentes, sin side effects). Spring puede llamar al getter en muchos contextos (model exposure, JSP rendering, logging), y un throw inesperado en alguno de ellos producirá comportamientos extraños.

**Justificación:** `docs/forms-and-validation.md` § Forms are data carriers. Convención JavaBean estándar.

**Fix:** renombrar a `extractImages()` (no getter) y llamarlo explícitamente desde el controller cuando es necesario. La excepción se captura en el controller y se mapea a un error de form.

---

#### VW-1 — `head.jsp:40` link CDN malformado + sin integrity

**Severidad:** ALTA · **Estado:** ⬜ pendiente · **Archivo:** `webapp/src/main/webapp/WEB-INF/views/layout/head.jsp:40`

**Problema:** `<link href="https://cdn.jsdelivr.net/npm/bootstrap@5.3.8/dist/css/bootstrap.min.css" rel="stylesheet" ...>` — el `...>` literal es texto basura (parser HTML lo ignora en la mayoría de browsers, pero es sintaxis inválida). Además este link no tiene `integrity=` ni `crossorigin=`, mientras las otras dos referencias a la CDN sí los tienen. Sin integrity, una compromise de la CDN inyecta CSS arbitrario en todas las páginas del sitio.

**Justificación:** `docs/views-and-jsp.md` § XSS/security; supply-chain attack vector (OWASP A06).

**Fix:** quitar `...>` y agregar `integrity="sha384-…" crossorigin="anonymous"` (SHA-384 oficial de Bootstrap 5.3.8 en jsdelivr).

---

#### VW-13 / VW-14 / VW-15 / VW-19 / VW-20 / VW-21 — Inline event handlers + `<script>` masivo en tags

**Severidad:** ALTA · **Estado:** ⬜ pendiente · **Archivos:**
- `tags/button.tag:82` — expone `onclick` como atributo (causa raíz)
- `tags/image-carousel.tag:24-63` — 9 `onclick=` + `tags/image-carousel.tag:68-128` — 60 LOC `<script>`
- `tags/product-card.tag:78-243` — 6 handlers + `:253-297` — 45 LOC `<script>` (`pcNavFromButton`, `pcSubmitToggleForm`)
- `tags/product-details-fields.tag:191-292` — ~100 LOC `<script>` para special prices
- `tags/rent-card.tag:76-175` — handlers + `:280-298` — 18 LOC `<script>` con flag global `__pcNavInit`
- `tags/image-gallery.tag:18` — `onclick="showImage(${image.id})"`
- (y los JSPs `requestLocation.jsp:78`, `publishProduct.jsp:60`, `rent/manage.jsp:522,910-912` que VW-6/VW-7/VW-9 consumen este patrón)

**Problema:** Más de 30 inline event handlers y >200 LOC de `<script>` inline distribuidos entre tags y JSPs. El patrón se origina en `button.tag` que expone `onclick` como atributo público — cualquier consumidor del tag puede inyectar JS arbitrario en su HTML. Los `<script>` inline acumulan globales (`pcNav`, `__pcNavInit`, `carouselPrev`, `lightboxNext`, ...) acoplando los tags por nombres en `window`.

**Justificación:** `docs/anti-patterns.md` "Antipatterns en JSP que el corrector castiga" — inline event handlers + JS de esta escala debe vivir en `/assets/js/*.js`. Extiende V1/V2 que ya cubrían `calendar.tag`/`rent-action-panel.tag`/`head.jsp`/`modal.tag`.

**Fix:** mover todo el JS a `webapp/src/main/webapp/assets/js/` (uno por concern: `carousel.js`, `product-card.js`, `special-prices.js`, `rent-card.js`); usar `data-*` attributes para pasar parámetros (escapados con `<c:out>`); registrar event listeners en JS por delegación; quitar `onclick` del `button.tag` y deprecar el atributo. El extending plan en `alta/plan_13_V1-V2_jsp-inline-scripts.md` debe actualizarse para incluir estos 6 tags adicionales.

---

### Apéndice — Notas de cobertura

- Esta pasada V2.1 cierra el hueco identificado durante la auto-revisión del DICTAMEN. Los archivos del proyecto (`webapp/src/main/java`, `WEB-INF/views`, `WEB-INF/tags`) están ahora cubiertos al 100%. Quedan fuera de scope (por skill rules): `application.properties` (§5) y CSRF disable (§5 — decisión consciente del equipo).
- Los plans existentes para V2 ALTAS no se modifican; este addendum agrega 13 nuevas ALTAS que merecen sus propios plans (recomendable que se cree al menos uno para los grupos más voluminosos: `plan_15_navbar-hot-path.md` para CTRL-25/26, `plan_16_validators-hardcoded-forms.md` para VAL-4/5/6, `plan_17_jsp-inline-events-pass-2.md` para VW-13..VW-21 ampliando el plan_13).
- Severidad consolidada post-V2.1: **223 hallazgos (7C / 72A / 92M / 52B)** — el incremento sobre V2 son hallazgos de **layering finísimo (ProfileController, AuthHandlers, DTOs con entidades), validators acoplados a forms y patrones JS inline masivos**. Ninguno es bloqueante por sí solo, pero el conjunto refleja deuda técnica acumulada en el módulo `webapp/`.

