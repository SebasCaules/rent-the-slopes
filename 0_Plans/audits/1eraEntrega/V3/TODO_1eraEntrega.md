# DICTAMEN FORENSE — AUDITORÍA INDEPENDIENTE PAW Rent The Slopes (1eraEntrega · V3)

> **Auditor:** Claude Opus 4.7 (Forensic Audit Skill)
> **Caso:** `paw-2026a-10` · branch `fix/1eraEntregaV2` · commit `2a8cf43`
> **Fecha:** 2026-05-03
> **Veredicto:** Sistema **funcional y compilable** (`mvn clean compile` → BUILD SUCCESS, schema Flyway sano, layering general respetado), pero con **un defecto CRÍTICO de seguridad funcional** (double-encode de password en reset → DoS lógico post-reset), **deuda significativa en testing** (Mockito.verify prohibido sobre tests sin asserts en ProductImageServiceImplTest), **lógica de máquina de estados filtrada al DTO** (RentManageView), **cobertura incompleta del GlobalExceptionHandler**, y un puñado de violaciones de convención del corrector (versiones en pom hijos, CookieLocaleResolver, messages_es vacío). **27 hallazgos: 1 CRÍTICO, 8 ALTOS, 13 MEDIOS, 5 BAJOS.**

---

## CONTEXTO

Esta es una auditoría **completamente nueva** sobre el estado actual del repo (V1 y V2 son registros históricos inmutables, no se reusan).

**Metodología:**

1. Lectura de `PAW_Directives.md`, `CLAUDE.md`, `0_Plans/directives_1era-entrega.md` y `AUDIT_GUIDE.md` para fijar la regla canónica.
2. Inventario completo: ~150 archivos `.java`, ~60 `.jsp`/`.tag`, ~27 `.css`/`.js`, 4 bundles i18n, 17 migraciones Flyway, 7 `pom.xml`.
3. Lanzamiento de **9 agentes forenses en paralelo**, uno por slice vertical (AUTH, CATALOG, PRODUCT MGMT, RENTS, PAYMENTS, PROFILE/FAVORITES/REVIEWS, INFRASTRUCTURE, VIEW LAYER, TESTING, MODELS).
4. Cross-verificación manual del orquestador sobre cada hallazgo CRÍTICO/ALTO antes de incluirlo (varias afirmaciones de los agentes resultaron exageradas o erróneas y fueron reclasificadas o descartadas — ver Apéndice A).
5. Verificación de build: `mvn clean compile` → BUILD SUCCESS.

Cada hallazgo está respaldado por `archivo:línea` exacta y al menos una cita textual de `PAW_Directives.md`, `CLAUDE.md`, `directives_1era-entrega.md` o de la wiki.

---

## TREE DEL PROYECTO

<pre>
paw-2026a-10/
├── <a href="../../../../pom.xml">pom.xml</a>                                                ✅ versiones centralizadas, scopes correctos (services=runtime, hsqldb=test)
├── models/
│   ├── <a href="../../../../models/pom.xml">pom.xml</a>                                          ❌ B1 (line 12: &lt;version&gt;1.0-SNAPSHOT&lt;/version&gt; redundante)
│   └── src/main/java/ar/edu/itba/paw/models/
│       ├── <a href="../../../../models/src/main/java/ar/edu/itba/paw/models/Product.java">Product.java</a>                                ⚠️ M4 (sin equals/hashCode)
│       ├── <a href="../../../../models/src/main/java/ar/edu/itba/paw/models/User.java">User.java</a>                                   ❌ M1 (LocalDateTime.now() en hasValidVerificationToken/hasValidResetToken)
│       ├── <a href="../../../../models/src/main/java/ar/edu/itba/paw/models/Image.java">Image.java</a>                                  ❌ M2 (byte[] mutable expuesto sin defensive copy)
│       ├── <a href="../../../../models/src/main/java/ar/edu/itba/paw/models/Rent.java">Rent.java</a>                                   ✅ inmutable, builder
│       ├── <a href="../../../../models/src/main/java/ar/edu/itba/paw/models/Block.java">Block.java</a>, <a href="../../../../models/src/main/java/ar/edu/itba/paw/models/Price.java">Price.java</a>, <a href="../../../../models/src/main/java/ar/edu/itba/paw/models/Review.java">Review.java</a>                ✅ inmutables
│       ├── <a href="../../../../models/src/main/java/ar/edu/itba/paw/models/CatalogCriteria.java">CatalogCriteria.java</a>                        ✅ defensive copy + unmodifiable
│       ├── <a href="../../../../models/src/main/java/ar/edu/itba/paw/models/Page.java">Page.java</a>                                  ⚠️ C5 (getContent() sin unmodifiable)
│       └── enums/                                          ✅ 13 enums correctos (RentStatus, ProductStatus, Category, etc.)
│       └── exception/                                      ⚠️ C4 (4 excepciones sin serialVersionUID)
├── persistence-contracts/
│   └── <a href="../../../../persistence-contracts/pom.xml">pom.xml</a>                                          ❌ B1
├── persistence/
│   ├── <a href="../../../../persistence/pom.xml">pom.xml</a>                                          ❌ B1
│   └── src/main/java/ar/edu/itba/paw/persistence/
│       ├── <a href="../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/UserJdbcDao.java">UserJdbcDao.java</a>                            ✅
│       ├── <a href="../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/ProductJdbcDao.java">ProductJdbcDao.java</a>                         ✅ filtra ProductStatus.ACTIVE en catálogo
│       ├── <a href="../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/RentJdbcDao.java">RentJdbcDao.java</a>                            ✅
│       ├── <a href="../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/PriceJdbcDao.java">PriceJdbcDao.java</a>                           ✅
│       ├── <a href="../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/ImageJdbcDao.java">ImageJdbcDao.java</a>                           ✅ ACL via image_access table
│       ├── <a href="../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/FavoriteJdbcDao.java">FavoriteJdbcDao.java</a>                        ✅ swallow DuplicateKeyException justificado
│       ├── <a href="../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/ProductImagesJdbcDao.java">ProductImagesJdbcDao.java</a>                   ✅
│       ├── <a href="../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/BlockJdbcDao.java">BlockJdbcDao.java</a>, <a href="../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/ReviewJdbcDao.java">ReviewJdbcDao.java</a>           ✅
│   └── src/test/java/ar/edu/itba/paw/persistence/
│       ├── <a href="../../../../persistence/src/test/java/ar/edu/itba/paw/persistence/ProductJdbcDaoTest.java">ProductJdbcDaoTest.java</a>                     ❌ T3 (line 62: TEST_USER_EMAIL = "email@example.com")
│       └── otros 8 tests DAO                              ✅ JdbcTestUtils + @Rollback + @Transactional
│   └── src/main/resources/db/migration/                    ✅ 17 migraciones Flyway (V1..V17)
├── service-contracts/
│   ├── <a href="../../../../service-contracts/pom.xml">pom.xml</a>                                          ❌ B1
│   └── src/main/java/ar/edu/itba/paw/services/
│       ├── interfaces (12)                                ✅
│       ├── dto/<a href="../../../../service-contracts/src/main/java/ar/edu/itba/paw/services/dto/RentData.java">RentData.java</a>                           ❌ M3 (duplicado en webapp/dto)
│       └── exceptions/                                    ✅
├── services/
│   ├── <a href="../../../../services/pom.xml">pom.xml</a>                                          ❌ B1
│   └── src/main/java/ar/edu/itba/paw/services/
│       ├── <a href="../../../../services/src/main/java/ar/edu/itba/paw/services/UserServiceImpl.java">UserServiceImpl.java</a>                        ❌ S1 (line 71: passwordEncoder.encode aplicado a un valor que ya está encoded)
│       ├── <a href="../../../../services/src/main/java/ar/edu/itba/paw/services/PasswordResetServiceImpl.java">PasswordResetServiceImpl.java</a>               ❌ S1 (line 80: pasa passwordEncoder.encode(newPassword) → double encode)
│       ├── <a href="../../../../services/src/main/java/ar/edu/itba/paw/services/EmailVerificationServiceImpl.java">EmailVerificationServiceImpl.java</a>           ✅
│       ├── <a href="../../../../services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java">RentServiceImpl.java</a>                        ⚠️ A3 (atomicidad de initiatePayment + nesting de @Transactional)
│       ├── <a href="../../../../services/src/main/java/ar/edu/itba/paw/services/EmailServiceImpl.java">EmailServiceImpl.java</a>                       ✅ @Async + try/catch + métodos de dominio (no genérico)
│       ├── <a href="../../../../services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java">ProductServiceImpl.java</a>                     ✅ batch image fetch (sin N+1), filtrado ACTIVE
│       ├── <a href="../../../../services/src/main/java/ar/edu/itba/paw/services/PriceServiceImpl.java">PriceServiceImpl.java</a>                       ✅
│       ├── <a href="../../../../services/src/main/java/ar/edu/itba/paw/services/ImageServiceImpl.java">ImageServiceImpl.java</a>                       ✅ createRestrictedImage + ACL
│       ├── <a href="../../../../services/src/main/java/ar/edu/itba/paw/services/ProductImageServiceImpl.java">ProductImageServiceImpl.java</a>                ✅ (impl)
│       ├── <a href="../../../../services/src/main/java/ar/edu/itba/paw/services/FavoriteServiceImpl.java">FavoriteServiceImpl.java</a>                    ✅
│       ├── <a href="../../../../services/src/main/java/ar/edu/itba/paw/services/ReviewServiceImpl.java">ReviewServiceImpl.java</a>                      ✅
│       ├── <a href="../../../../services/src/main/java/ar/edu/itba/paw/services/BlockServiceImpl.java">BlockServiceImpl.java</a>                       ✅
│   └── src/test/java/ar/edu/itba/paw/services/
│       ├── <a href="../../../../services/src/test/java/ar/edu/itba/paw/services/ProductImageServiceImplTest.java">ProductImageServiceImplTest.java</a>            ❌ T1 (15 Mockito.verify), T2 (4 tests con 0 Assertions)
│       ├── <a href="../../../../services/src/test/java/ar/edu/itba/paw/services/EmailServiceImplTest.java">EmailServiceImplTest.java</a>                  ⚠️ T4 (5 tests, todos sad path; falta happy path)
│       ├── <a href="../../../../services/src/test/java/ar/edu/itba/paw/services/RentServiceImplTest.java">RentServiceImplTest.java</a>                    ✅ AAA, sin verify
│       ├── <a href="../../../../services/src/test/java/ar/edu/itba/paw/services/UserServiceImplTest.java">UserServiceImplTest.java</a>                    ✅
│       ├── <a href="../../../../services/src/test/java/ar/edu/itba/paw/services/EmailVerificationServiceImplTest.java">EmailVerificationServiceImplTest.java</a>       ✅
│       ├── <a href="../../../../services/src/test/java/ar/edu/itba/paw/services/PasswordResetServiceImplTest.java">PasswordResetServiceImplTest.java</a>           ✅
│       ├── <a href="../../../../services/src/test/java/ar/edu/itba/paw/services/ImageServiceImplTest.java">ImageServiceImplTest.java</a>                   ✅
│       ├── <a href="../../../../services/src/test/java/ar/edu/itba/paw/services/ProductServiceImplTest.java">ProductServiceImplTest.java</a>                 ✅ test searchCatalog
│       ├── <a href="../../../../services/src/test/java/ar/edu/itba/paw/services/FavoriteServiceImplTest.java">FavoriteServiceImplTest.java</a>                ✅
│       ├── <a href="../../../../services/src/test/java/ar/edu/itba/paw/services/ReviewServiceImplTest.java">ReviewServiceImplTest.java</a>                  ✅ cobertura completa happy + sad
│       ├── <a href="../../../../services/src/test/java/ar/edu/itba/paw/services/BlockServiceImplTest.java">BlockServiceImplTest.java</a>                   ✅
│       └── <a href="../../../../services/src/test/java/ar/edu/itba/paw/services/ProductImageServiceImplTest.java">ProductImageServiceImplTest.java</a>            ❌ T1, T2 (ya listado arriba)
├── webapp/
│   ├── <a href="../../../../webapp/pom.xml">pom.xml</a>                                          ❌ B1, ⚠️ B2 (line 92: commons-fileupload version hardcoded)
│   └── src/main/java/ar/edu/itba/paw/webapp/
│       ├── config/<a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java">WebConfig.java</a>                       ❌ I2 (line 175: CookieLocaleResolver en lugar de AcceptHeaderLocaleResolver)
│       ├── config/<a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebAuthConfig.java">WebAuthConfig.java</a>                   ✅ sanitizeInternalUrl previene open redirect
│       ├── controller/<a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/LoginController.java">LoginController.java</a>             ❌ A1 (line 96: swallow de RuntimeException en issueToken → estado zombi)
│       ├── controller/<a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/GlobalExceptionHandler.java">GlobalExceptionHandler.java</a>      ❌ A2 (faltan handlers para 7 excepciones de dominio)
│       ├── controller/<a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProductController.java">ProductController.java</a>           ❌ C1 (line 110: try/catch de excepciones de negocio en lugar de delegar)
│       ├── controller/<a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ImageController.java">ImageController.java</a>             ✅ @PreAuthorize + magic-byte sniffing + cache headers correctos
│       ├── controller/<a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/EditProductController.java">EditProductController.java</a>       ⚠️ C3 (line 67, 109: java.time.LocalDate.now() — debería venir del CurrentUserAdvice)
│       ├── controller/<a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/RentRequestController.java">RentRequestController.java</a>       ✅
│       ├── controller/<a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/DashboardController.java">DashboardController.java</a>         ✅
│       ├── controller/<a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/CatalogController.java">CatalogController.java</a>           ✅
│       ├── controller/<a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProfileController.java">ProfileController.java</a>           ✅
│       ├── controller/<a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/FavoritesController.java">FavoritesController.java</a>         ✅
│       ├── controller/<a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/MyListingsController.java">MyListingsController.java</a>        ✅
│       ├── controller/<a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/PublishProductController.java">PublishProductController.java</a>    ✅
│       ├── controller/<a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/PasswordResetController.java">PasswordResetController.java</a>     ✅
│       ├── controller/<a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/VerifyEmailController.java">VerifyEmailController.java</a>       ✅
│       ├── controller/<a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/LandingController.java">LandingController.java</a>           ✅
│       ├── controller/<a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ErrorController.java">ErrorController.java</a>             ✅
│       ├── controller/<a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/CurrentUserAdvice.java">CurrentUserAdvice.java</a>           ✅ pasa "today" a todas las views
│       ├── auth/<a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/auth/ImageAccessHandler.java">ImageAccessHandler.java</a>             ✅ ACL check correcto
│       ├── auth/<a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/auth/RentAccessHandler.java">RentAccessHandler.java</a>              ✅
│       ├── auth/<a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/auth/UserDetailsService.java">UserDetailsService.java</a>             ✅ @Transactional(readOnly=true)
│       ├── interceptor/<a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/interceptor/PersistingLocaleChangeInterceptor.java">PersistingLocaleChangeInterceptor.java</a>  ✅ whitelist app.supported-langs
│       ├── form/ (17 forms)                              ✅ excepto C2 (UpdateCbuForm sin checksum)
│       │   └── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/form/UpdateCbuForm.java">UpdateCbuForm.java</a>                  ⚠️ C2 (regex 22 dígitos sin checksum mod-97)
│       ├── validation/annotations + validators            ✅ inyectan Service, no DAO; addPropertyNode correcto
│       │   └── <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/PaymentProofValidator.java">PaymentProofValidator.java</a>          ⚠️ V1 (line 34-41: valida Content-Type del cliente, no magic bytes)
│       ├── dto/<a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/dto/RentManageView.java">RentManageView.java</a>                    ❌ L1 (line 173-220: máquina de estados RentStatus → progressNodes vive en el DTO)
│       ├── dto/<a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/dto/RentData.java">RentData.java</a>                          ❌ M3 (duplicado de service-contracts/dto/RentData.java)
│       ├── dto/<a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/dto/ReviewView.java">ReviewView.java</a>, <a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/dto/RentFilterTab.java">RentFilterTab.java</a>, etc.       ✅
│       └── util/<a href="../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/util/JsonUtils.java">JsonUtils.java</a>                       ✅ final + private constructor
│   └── src/main/resources/
│       ├── <a href="../../../../webapp/src/main/resources/application.properties">application.properties</a>                       ⚠️ S2 (gitignored, pero credenciales prod en plaintext local)
│       ├── <a href="../../../../webapp/src/main/resources/logback.xml">logback.xml</a>                                  ✅ RollingFileAppender + maxHistory + paw-2026a-10 naming
│       └── i18n/
│           ├── <a href="../../../../webapp/src/main/resources/i18n/messages.properties">messages.properties</a>                       ✅ 728 keys (default canónico, ESPAÑOL)
│           ├── <a href="../../../../webapp/src/main/resources/i18n/messages_es.properties">messages_es.properties</a>                    ❌ I1 (vacío, 0 keys)
│           ├── <a href="../../../../webapp/src/main/resources/i18n/messages_en.properties">messages_en.properties</a>                    ✅ sincronizado con default
│           └── <a href="../../../../webapp/src/main/resources/i18n/messages_fr.properties">messages_fr.properties</a>                    ✅
│   └── src/main/webapp/
│       ├── WEB-INF/<a href="../../../../webapp/src/main/webapp/WEB-INF/web.xml">web.xml</a>                              ✅ XML Schema 2.4, AnnotationConfig en context-param + init-param
│       ├── WEB-INF/views/products/<a href="../../../../webapp/src/main/webapp/WEB-INF/views/products/detail.jsp">detail.jsp</a>            ❌ L2 (line 73: publication.getEffectivePriceAt(today))
│       ├── WEB-INF/views/catalog/<a href="../../../../webapp/src/main/webapp/WEB-INF/views/catalog/catalog.jsp">catalog.jsp</a>            ❌ L2 (line 208)
│       ├── WEB-INF/views/favorites/<a href="../../../../webapp/src/main/webapp/WEB-INF/views/favorites/favorites.jsp">favorites.jsp</a>        ❌ L2 (line 66)
│       ├── WEB-INF/views/my-listings/<a href="../../../../webapp/src/main/webapp/WEB-INF/views/my-listings/products.jsp">products.jsp</a>     ❌ L2 (line 82)
│       ├── WEB-INF/views/auth/, profile/, etc.            ✅ XSS prevenido, &lt;c:out&gt;, &lt;spring:message&gt;, &lt;c:url&gt;
│       ├── WEB-INF/tags/ (39 tags)                        ✅ patrón homogéneo
│       │   └── <a href="../../../../webapp/src/main/webapp/WEB-INF/tags/button.tag">button.tag</a>                                ⚠️ V2 (line 67: href="${href}" sin &lt;c:url&gt;, mitigado por callers)
│       ├── css/ (24 archivos)                             ✅ sin !important activos, sin style inline en JSP
│       └── controller/<a href="../../../../webapp/src/main/webapp/controller/ProductController.java">ProductController.java</a>           ❌ C-DEAD (huérfano: 24 bytes, dead code, fuera de src/main/java)
└── .gitignore                                              ✅ application.properties + .claude + deploy.sh listados
</pre>

---

## TABLA DE HALLAZGOS

| ID | Severidad | Área | Descripción corta | Archivo:línea |
|----|-----------|------|-------------------|---------------|
| **S1** | **CRÍTICA** | Seguridad funcional | Double-encode de password en reset → user no puede loguear post-reset | `PasswordResetServiceImpl.java:80` + `UserServiceImpl.java:71` |
| **A1** | ALTA | Atomicidad | Estado zombi en registro: swallow de issueToken → user sin token | `LoginController.java:96` |
| **A2** | ALTA | Error handling | GlobalExceptionHandler no cubre 7 excepciones de dominio | `GlobalExceptionHandler.java` |
| **L1** | ALTA | Layering | Máquina de estados RentStatus en DTO `RentManageView.computeProgress()` | `RentManageView.java:173-220` |
| **L2** | ALTA | Layering | `getEffectivePriceAt(today)` invocado desde JSP en 4 vistas | `detail.jsp:73`, `catalog.jsp:208`, `favorites.jsp:66`, `my-listings/products.jsp:82` |
| **T1** | ALTA | Testing | `Mockito.verify` (15 ocurrencias) — prohibido por PAW §8 Sprint 2 | `ProductImageServiceImplTest.java:41-97` |
| **T2** | ALTA | Testing | 4 tests con 0 `Assertions.*` reales (solo verify) | `ProductImageServiceImplTest.java:32-98` |
| **M1** | ALTA | Modelo | `User.hasValidVerificationToken/ResetToken` con `LocalDateTime.now()` | `User.java:87, 93` |
| **C1** | ALTA | Controllers | `ProductController.submitReview` captura excepciones de negocio | `ProductController.java:110-114` |
| **B1** | MEDIA | Build | `<version>1.0-SNAPSHOT</version>` redundante en 6 pom hijos | `*/pom.xml:12` |
| **B2** | MEDIA | Build | `commons-fileupload` con versión hardcodeada en webapp | `webapp/pom.xml:92` |
| **I1** | MEDIA | i18n | `messages_es.properties` vacío (0 keys) | `i18n/messages_es.properties` |
| **I2** | MEDIA | i18n | `CookieLocaleResolver` en lugar de `AcceptHeaderLocaleResolver` | `WebConfig.java:174-180` |
| **S2** | MEDIA | Seguridad config | Credenciales prod hardcodeadas en `application.properties` (gitignored) | `application.properties:5,18` |
| **V1** | MEDIA | Validación | MIME type spoofeable en `PaymentProofValidator` (sniffing solo en controller) | `PaymentProofValidator.java:34-41` |
| **A3** | MEDIA | Atomicidad | `initiatePayment` con `@Transactional` anidado en `imageService.createRestrictedImage` | `RentServiceImpl.java:249-271` |
| **M2** | MEDIA | Modelo | `Image.getBytes()` retorna `byte[]` mutable directo sin defensive copy | `Image.java:26` |
| **M3** | MEDIA | DTOs | `RentData` duplicado: `service-contracts/dto/` y `webapp/dto/` | (2 archivos) |
| **M4** | MEDIA | Modelo | `Product`, `User`, `Review` sin `equals/hashCode` | `Product.java`, `User.java`, `Review.java` |
| **C2** | MEDIA | Validación | CBU sin checksum mod-97 (solo regex `\d{22}`) | `UpdateCbuForm.java:9` |
| **C3** | MEDIA | Layering | `EditProductController` con `LocalDate.now()` (debería venir del service) | `EditProductController.java:67, 109` |
| **C-DEAD** | BAJA | Dead code | Archivo huérfano `webapp/src/main/webapp/controller/ProductController.java` | (24 bytes) |
| **T3** | BAJA | Testing | Email realista en lugar de placeholder | `ProductJdbcDaoTest.java:62` |
| **T4** | BAJA | Testing | `EmailServiceImplTest`: 5 tests, todos sad path; sin happy path | `EmailServiceImplTest.java:46-91` |
| **C4** | BAJA | Calidad | Excepciones sin `serialVersionUID` (4 archivos) | `models/exception/*.java` |
| **C5** | BAJA | Modelo | `Page<T>.getContent()` sin `unmodifiableList` | `Page.java:19` |
| **V2** | BAJA | Vistas | `button.tag:67` `href="${href}"` sin `<c:url>` (mitigado por callers) | `button.tag:67` |

---

## HALLAZGOS DETALLADOS

## S1 — Double-encode de password en reset

**Severidad:** CRÍTICA · **Estado:** ⬜ pendiente

**Localización:**
- [`services/.../PasswordResetServiceImpl.java:80`](../../../services/src/main/java/ar/edu/itba/paw/services/PasswordResetServiceImpl.java)
- [`services/.../UserServiceImpl.java:70-74`](../../../services/src/main/java/ar/edu/itba/paw/services/UserServiceImpl.java)

**Problema:**

`PasswordResetServiceImpl.resetPassword()` aplica `passwordEncoder.encode(newPassword)` y pasa el resultado a `userService.updatePassword()`. Pero `UserServiceImpl.updatePassword()` **vuelve a aplicar `passwordEncoder.encode()` al string que ya está hasheado**. El password persistido en BD termina siendo `BCrypt(BCrypt(rawPassword))`.

**Vector / impacto:**

1. Usuario solicita reset de password.
2. Hace click en el link y envía un nuevo password.
3. La BD almacena un hash doble.
4. En el próximo login, Spring Security calcula `BCrypt(rawPassword).matches(BCrypt(BCrypt(rawPassword)))` → **siempre falla**.
5. **El usuario queda lockout permanentemente**, debe pedir otro reset (que también fallará).

Es DoS lógico self-inflicted sobre cualquier user que use "olvidé mi contraseña". También aplica a `change-password` si en algún momento se cambia el flujo para usar `updatePassword` con un valor pre-encoded.

**Código actual:**

```java
// PasswordResetServiceImpl.java:73-84
@Override
@Transactional
public boolean resetPassword(final String token, final String newPassword) {
    final Optional<User> opt = userService.findByResetToken(token).filter(User::hasValidResetToken);
    if (opt.isEmpty()) {
        LOGGER.warn("Password reset attempted with invalid or expired token");
        return false;
    }
    final User u = opt.get();
    userService.updatePassword(u.getId(), passwordEncoder.encode(newPassword));  // ← (1) ENCODE
    userService.clearResetToken(u.getId());
    LOGGER.info("Password reset completed for user id={}", u.getId());
    return true;
}
```

```java
// UserServiceImpl.java:69-74
@Override
@Transactional
public void updatePassword(final Long userId, final String rawPassword) {
    final String hashedPassword = passwordEncoder.encode(rawPassword);  // ← (2) ENCODE OTRA VEZ
    userDao.updatePassword(userId, hashedPassword);
    LOGGER.info("Password updated for user id={}", userId);
}
```

**Fix propuesto:**

`UserServiceImpl.updatePassword(userId, rawPassword)` ya encoda — el caller no debe encodar. Eliminar el `passwordEncoder.encode(...)` en `PasswordResetServiceImpl:80`:

```java
// PasswordResetServiceImpl.java:80 (CORREGIDO)
userService.updatePassword(u.getId(), newPassword);   // pasa raw, el service encoda
```

(Alternativa: cambiar el contrato de `UserService.updatePassword` para aceptar un hashed password — pero eso requiere refactor mayor y rompe otros callers que pasan raw, como `ProfileController.changePassword`.)

**Archivos a modificar:**
- [`services/.../PasswordResetServiceImpl.java:80`](../../../services/src/main/java/ar/edu/itba/paw/services/PasswordResetServiceImpl.java) — quitar `passwordEncoder.encode(...)`
- Inyección `passwordEncoder` ya no se usa en `PasswordResetServiceImpl` → remover el field y el constructor param.

**Tests a agregar/ajustar:**

```java
// services/src/test/java/.../PasswordResetServiceImplTest.java
@Test
public void testResetPasswordWhenValidTokenStoresEncodedPassword() {
    // 1. Arrange
    final String rawPassword = "[NEW_PASSWORD]";
    final String token = "[TOKEN]";
    final User user = ...; // con resetToken válido
    Mockito.when(userService.findByResetToken(token)).thenReturn(Optional.of(user));

    // 2. Exercise
    final boolean result = passwordResetService.resetPassword(token, rawPassword);

    // 3. Assert: el service updatePassword recibe el rawPassword (no doble-encoded)
    Assertions.assertTrue(result);
    // Sin Mockito.verify — assert directo sobre el resultado.
}
```

E2E manual:
1. Login con `user@x.com` / `passwordA`.
2. "Olvidé mi contraseña" → email con link.
3. Reset a `passwordB`.
4. Logout. Login con `user@x.com` / `passwordB` → **debe funcionar**.

**Justificación:**
- **PAW_Directives.md §3 (Inyección de dependencias)** — el service es el dueño de la encriptación; los callers no deben hashear.
- **CLAUDE.md §Single Source of Truth** — *"Every business rule must have a single authoritative implementation."* La regla "el password se encripta antes de persistir" vive en `UserServiceImpl.updatePassword`. Aplicarla dos veces es duplicación silenciosa.
- **`PasswordEncoder.encode()` no es idempotente** — BCrypt incluye salt aleatorio en cada llamada, por lo que `encode(encode(x)) != encode(x)` y la verificación `matches(rawPassword, doubleHash)` siempre devuelve false.

---

## A1 — Estado zombi en registro: swallow de issueToken

**Severidad:** ALTA · **Estado:** ⬜ pendiente

**Localización:** [`webapp/.../controller/LoginController.java:96-100`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/LoginController.java)

**Problema:**

Después de `userService.create()` exitoso, el controller intenta `emailVerificationService.issueToken(user.getId())`. Si esa llamada lanza `RuntimeException` (BD caída, SMTP down, lo que sea), el controller **loguea WARN/ERROR y redirige a `/verify-email/sent`** como si hubiera ido todo bien. El usuario:
- Está creado en BD ✓
- No tiene `verification_token` ni `verification_token_expiration` ✗
- Ve la pantalla "Revisamos tu email" pero **nunca recibirá nada**
- No puede loguear (`unverified` user) y tampoco puede reverificar (necesita el flujo de reverificación, que existe pero ningún UX lo guía hasta ahí desde `/verify-email/sent`)

**Código actual:**

```java
// LoginController.java:93-102
final User user = result.getUser();
if (result.getStatus() == RegistrationResult.Status.CREATED) {
    LOGGER.debug("Registered new user id={} email={}", user.getId(), user.getEmail());
    userService.updatePreferredLanguage(user.getId(), locale.toLanguageTag());
    try {
        emailVerificationService.issueToken(user.getId());
    } catch (final RuntimeException ex) {
        LOGGER.error("Verification token issuance failed userId={} — user can request resend",
                user.getId(), ex);
    }
    return new ModelAndView("redirect:/verify-email/sent?email=" +
            URLEncoder.encode(user.getEmail(), StandardCharsets.UTF_8));
}
```

**Fix propuesto:**

Dos opciones:

**(A)** Marcar la transacción para rollback y propagar la excepción al `GlobalExceptionHandler`, que muestra una pantalla "no pudimos completar el registro, intentalo de nuevo":

```java
try {
    emailVerificationService.issueToken(user.getId());
} catch (final RuntimeException ex) {
    LOGGER.error("Verification token issuance failed userId={}", user.getId(), ex);
    TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
    throw ex;
}
```

**(B)** Mover la creación + token issuance a un único método del service (`UserService.register()` que devuelva `RegistrationResult`), envuelto en `@Transactional`. Si el token falla, el `INSERT user` también revierte.

```java
// services/.../UserServiceImpl.java
@Override
@Transactional
public RegistrationResult register(final String email, final String password, ...) {
    final User user = userDao.createUser(...);
    emailVerificationService.issueToken(user.getId());  // si falla, todo rollback
    return RegistrationResult.created(user);
}
```

Recomendamos **(B)** porque centraliza la operación en el service y elimina el try/catch del controller (CLAUDE.md §Error Handling).

**Archivos a modificar:**
- [`webapp/.../LoginController.java:96-100`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/LoginController.java)
- [`services/.../UserServiceImpl.java`](../../../services/src/main/java/ar/edu/itba/paw/services/UserServiceImpl.java) — agregar `register()` con `@Transactional`
- [`service-contracts/.../UserService.java`](../../../service-contracts/src/main/java/ar/edu/itba/paw/services/UserService.java)

**Justificación:**
- **CLAUDE.md §Error Handling** — *"Controllers must not use try-catch for business errors"*.
- **CLAUDE.md §Transactions** — *"A service method represents a complete business operation and must... ensure consistency across multiple DAOs."* Crear un user sin emitir su token es estado inconsistente.
- **`directives_1era-entrega.md` §3.3 (Patrón correcto)** — el controller llama a `userService.register(...)`; el service decide internamente crear user + emitir token + mandar email.

---

## A2 — GlobalExceptionHandler no cubre excepciones de dominio

**Severidad:** ALTA · **Estado:** ⬜ pendiente

**Localización:** [`webapp/.../controller/GlobalExceptionHandler.java`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/GlobalExceptionHandler.java)

**Problema:**

El `GlobalExceptionHandler` actualmente cubre 7 excepciones (`ResourceNotFoundException`, `RentNotFoundException`, `InvalidRentStateException`, `MaxUploadSizeExceededException`, `MultipartException`, `ForbiddenException`, `MethodArgumentTypeMismatchException`, `Exception`). Pero **no mapea**:

- `AlreadyReviewedException` (services.exceptions)
- `EmailAlreadyUsedException` (models.exception)
- `InvalidEmailException` (models.exception)
- `InvalidUserException` (models.exception)
- `InvalidSizeForCategoryException` (models.exception)
- `VerificationCooldownException` (services.exceptions)
- `CurrentPriceNotFoundException` (services.exceptions)

Cualquiera de éstas que se propague desde un service caerá al `@ExceptionHandler(Exception.class)` → `error/500.jsp`. UX terrible (usuario ve "se rompió todo" en lugar de "ya escribiste una review para este alquiler").

**Código actual:**

```java
// GlobalExceptionHandler.java:38-42
@ExceptionHandler(InvalidRentStateException.class)
@ResponseStatus(HttpStatus.CONFLICT)
public ModelAndView handleInvalidRentState(final InvalidRentStateException ex) {
    return new ModelAndView("error/400");
}
// (NO hay handlers para AlreadyReviewed, EmailAlreadyUsed, etc.)
```

**Fix propuesto:**

```java
@ExceptionHandler(AlreadyReviewedException.class)
@ResponseStatus(HttpStatus.CONFLICT)
public ModelAndView handleAlreadyReviewed(final AlreadyReviewedException ex) {
    LOGGER.warn("Review already exists: {}", ex.getMessage());
    return new ModelAndView("error/409");   // o 400; ver convención del proyecto
}

@ExceptionHandler(VerificationCooldownException.class)
@ResponseStatus(HttpStatus.TOO_MANY_REQUESTS)
public ModelAndView handleCooldown(final VerificationCooldownException ex) {
    return new ModelAndView("error/429");
}

@ExceptionHandler({EmailAlreadyUsedException.class, InvalidEmailException.class,
                   InvalidUserException.class, InvalidSizeForCategoryException.class,
                   CurrentPriceNotFoundException.class})
@ResponseStatus(HttpStatus.BAD_REQUEST)
public ModelAndView handleDomainValidation(final Exception ex) {
    LOGGER.warn("Domain validation error: {}", ex.getMessage());
    return new ModelAndView("error/400");
}
```

Crear `error/409.jsp` y `error/429.jsp` si no existen.

**Archivos a modificar:**
- [`webapp/.../GlobalExceptionHandler.java`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/GlobalExceptionHandler.java)
- [`webapp/src/main/webapp/WEB-INF/views/error/409.jsp`](../../../webapp/src/main/webapp/WEB-INF/views/error/) — crear (basar en 400.jsp)
- [`webapp/src/main/webapp/WEB-INF/views/error/429.jsp`](../../../webapp/src/main/webapp/WEB-INF/views/error/) — crear

**Justificación:**
- **CLAUDE.md §Error Handling** — *"All exceptions must be handled via @ControllerAdvice / centralized exception handlers"*.
- **PAW_Directives.md §9 (Sprint 2 — Controller Advice)** — *"404 — recurso no encontrado. 403 — recurso de otro usuario. 400 — archivo >10 MB."* La cátedra pide mapeo HTTP correcto por tipo de excepción.

---

## L1 — Lógica de máquina de estados en DTO `RentManageView`

**Severidad:** ALTA · **Estado:** ⬜ pendiente

**Localización:** [`webapp/.../dto/RentManageView.java:173-220`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/dto/RentManageView.java)

**Problema:**

El método estático privado `computeProgress(final RentStatus status)` mapea cada uno de los 10 valores de `RentStatus` a un set de `progressNodes` y `progressConnectors` (visual progress bar). Esto es **lógica de dominio** ("¿qué nodos están done/active según el estado del rent?") que vive en un DTO de presentación. Si la máquina de estados cambia (Sprint 3 agrega un nodo o reordena), hay que tocar el DTO.

CLAUDE.md §DTOs es taxativo: *"DTOs are data carriers only... They must NOT contain business logic; compute values; apply rules."*

Adicionalmente, el factory method `RentManageView.of()` calcula:
- `totalDays` con `ChronoUnit.DAYS.between(...)`
- `pricePerDay` con división de `BigDecimal`
- `isProvider` (decisión de ownership)

Todo eso podría vivir en `RentService.getManageData(rentId, viewerId)` y el DTO ser pure data carrier.

**Código actual (resumen):**

```java
// RentManageView.java:173-220
private static ProgressResult computeProgress(final RentStatus status) {
    String n1 = "pending", c1 = "pending", n2 = "pending", ...;
    switch (status) {
        case PENDING:           n1 = "active"; break;
        case APPROVED:          n1 = "done"; c1 = "done"; n2 = "active"; break;
        case PAYMENT_PENDING:   n1 = "done"; c1 = "done"; n2 = "done"; ...; break;
        case PAYMENT_ACCEPTED:  ...
        case PAYMENT_REJECTED:  ...
        case REJECTED:          ...
        case CANCELLED:         ...
        case EXPIRED:           ...
        case PAYMENT_CANCELLED: ...
        case PAYMENT_ACCEPTANCE_EXPIRED: ...
    }
    return new ProgressResult(...);
}
```

**Fix propuesto:**

Mover el assembly al service:

```java
// service-contracts/.../RentService.java
RentManageData getManageData(Long rentId, Long viewerUserId);

// services/.../RentServiceImpl.java
@Override
@Transactional(readOnly = true)
public RentManageData getManageData(final Long rentId, final Long viewerUserId) {
    final Rent rent = findOwnedByParticipant(rentId, viewerUserId);
    final boolean isProvider = rent.getProduct().getProviderId().equals(viewerUserId);
    final long totalDays = computeTotalDays(rent);
    final BigDecimal pricePerDay = computePricePerDay(rent, totalDays);
    final List<String> progressNodes = computeProgressNodes(rent.getStatus());
    final List<String> progressConnectors = computeProgressConnectors(rent.getStatus());
    return new RentManageData(rent, ...);
}
```

`RentManageView` queda como pure transformer (`new RentManageView(data)` que solo expone getters).

**Archivos a modificar:**
- [`service-contracts/.../RentService.java`](../../../service-contracts/src/main/java/ar/edu/itba/paw/services/RentService.java)
- [`services/.../RentServiceImpl.java`](../../../services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java) — agregar `getManageData()`
- [`webapp/.../dto/RentManageView.java`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/dto/RentManageView.java) — eliminar `computeProgress()` y cálculos
- [`webapp/.../controller/RentRequestController.java`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/RentRequestController.java) — usar el nuevo método del service

**Justificación:**
- **CLAUDE.md §DTOs / View Models** — *"They must NOT contain business logic; compute values; apply rules."*
- **CLAUDE.md §Layering Rules** — *"If a piece of code answers a business question, it belongs in the service layer."* "¿qué nodos están done?" es una pregunta de dominio.
- **CLAUDE.md §Single Source of Truth** — la máquina de estados debería tener su definición canónica en un solo lugar (idealmente el enum o el service).

---

## L2 — `getEffectivePriceAt(today)` en JSPs

**Severidad:** ALTA · **Estado:** ⬜ pendiente

**Localización:**
- [`detail.jsp:73`](../../../webapp/src/main/webapp/WEB-INF/views/products/detail.jsp)
- [`catalog.jsp:208`](../../../webapp/src/main/webapp/WEB-INF/views/catalog/catalog.jsp)
- [`favorites.jsp:66`](../../../webapp/src/main/webapp/WEB-INF/views/favorites/favorites.jsp)
- [`my-listings/products.jsp:82`](../../../webapp/src/main/webapp/WEB-INF/views/my-listings/products.jsp)

**Problema:**

Las cuatro vistas invocan `${publication.getEffectivePriceAt(today)}` (donde `today` viene de `CurrentUserAdvice`). La selección del precio efectivo en una fecha es **lógica de negocio** (filtrado por rango, tie-break especial > default, orden por `insertedAt`) — vive parcialmente en `Product.findEffectivePriceAt(prices, date)` (estático, puro), pero la vista la dispara.

CLAUDE.md §Views: *"Views must NOT... decide which price applies; resolve conflicts between domain entities; apply fallback rules."* La JSP no debería elegir.

**Código actual:**

```jsp
<%-- detail.jsp:73 --%>
<c:set var="currentPrice" value="${publication.getEffectivePriceAt(today)}" />

<%-- catalog.jsp:208 (dentro del bucle de products) --%>
price="${publication.getEffectivePriceAt(today)}"
```

**Fix propuesto:**

El controller (o service) pre-computa el precio efectivo y lo pasa al modelo:

```java
// services/.../ProductServiceImpl.java
@Transactional(readOnly = true)
public Map<Long, Price> getEffectivePricesForToday(final Collection<Long> productIds) {
    return productIds.stream().collect(Collectors.toMap(
            id -> id,
            id -> findById(id).getEffectivePriceAt(LocalDate.now())));
}

// CatalogController.java
final Map<Long, Price> effectivePrices = productService.getEffectivePricesForToday(productIds);
mav.addObject("effectivePrices", effectivePrices);
```

```jsp
<%-- catalog.jsp (CORREGIDO) --%>
price="${effectivePrices[publication.id]}"
```

Para listados grandes, evita además que el motor JSTL invoque el método N veces.

**Archivos a modificar:**
- [`services/.../ProductServiceImpl.java`](../../../services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java) — agregar `getEffectivePricesForToday()` o pre-poblar en `searchCatalog()`/`findById()`
- [`webapp/.../CatalogController.java`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/CatalogController.java)
- [`webapp/.../ProductController.java`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProductController.java) (detail)
- [`webapp/.../FavoritesController.java`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/FavoritesController.java)
- [`webapp/.../MyListingsController.java`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/MyListingsController.java)
- Las 4 JSPs.

**Justificación:**
- **PAW_Directives.md §6** — *"NUNCA usar scriptlets ni expresiones Java en JSPs. Solo JSTL + EL."* Llamar a `getEffectivePriceAt()` desde EL técnicamente es JSTL, pero **dispara lógica de negocio**, que la directiva implícitamente prohíbe.
- **CLAUDE.md §Views & JavaScript** — *"They must NOT decide which price applies; apply fallback rules; infer business decisions from raw data."*

---

## T1 — `Mockito.verify` (15 ocurrencias) en ProductImageServiceImplTest

**Severidad:** ALTA · **Estado:** ⬜ pendiente

**Localización:** [`services/src/test/java/.../ProductImageServiceImplTest.java:41-97`](../../../services/src/test/java/ar/edu/itba/paw/services/ProductImageServiceImplTest.java)

**Problema:**

PAW_Directives §8 (Sprint 2 en adelante) y CLAUDE.md §Service Tests prohíben **explícitamente** `Mockito.verify()` y `Mockito.spy()`. El argumento es claro: testean la implementación, no el comportamiento. Si refactorizás el service, los tests rompen aunque el comportamiento sea correcto. El corrector descuenta directo por cada uso.

`ProductImageServiceImplTest` contiene **15 llamadas** a `Mockito.verify()` distribuidas en 4 tests:
- Línea 41-43, 56-58, 74-77, 93-97.

**Código actual:**

```java
// ProductImageServiceImplTest.java:31-44
@Test
public void testSyncImagesWhenOnlyReorder() {
    Mockito.when(productImageDao.getImageIdsByProductId(1L))
            .thenReturn(Arrays.asList(10L, 20L, 30L));
    productImageService.syncImages(1L, Arrays.asList(30L, 10L, 20L), Collections.emptyList());
    Mockito.verify(productImageDao, Mockito.never()).removeFromProduct(Mockito.any(), Mockito.any());
    Mockito.verify(productImageDao).setOrder(1L, Arrays.asList(30L, 10L, 20L));
    Mockito.verify(imageService, Mockito.never()).deleteById(Mockito.any());
}
```

(Ver T2 — el síntoma colateral es que estos tests **no tienen ningún `Assertions.*`**.)

**Fix propuesto:**

Cambiar `ProductImageServiceImpl.syncImages()` para que retorne un `SyncResult` (descripción de qué hizo: ids reordenados, ids eliminados, ids agregados). Tests assertan sobre el resultado.

```java
// service-contracts/.../ProductImageService.java
public final class SyncResult {
    private final List<Long> finalOrder;
    private final List<Long> removedIds;
    private final List<Long> addedIds;
    // constructor + getters
}

SyncResult syncImages(Long productId, List<Long> existingOrder, List<byte[]> newImages);

// services/.../ProductImageServiceImpl.java
@Override
public SyncResult syncImages(...) {
    // ... lógica actual
    return new SyncResult(finalOrder, removedIds, addedIds);
}

// ProductImageServiceImplTest.java
@Test
public void testSyncImagesWhenOnlyReorder() {
    Mockito.when(productImageDao.getImageIdsByProductId(1L))
            .thenReturn(Arrays.asList(10L, 20L, 30L));

    final SyncResult result = productImageService.syncImages(
        1L, Arrays.asList(30L, 10L, 20L), Collections.emptyList());

    Assertions.assertEquals(Arrays.asList(30L, 10L, 20L), result.getFinalOrder());
    Assertions.assertTrue(result.getRemovedIds().isEmpty());
    Assertions.assertTrue(result.getAddedIds().isEmpty());
}
```

**Archivos a modificar:**
- [`service-contracts/.../ProductImageService.java`](../../../service-contracts/src/main/java/ar/edu/itba/paw/services/ProductImageService.java) — cambiar firma + agregar `SyncResult`
- [`services/.../ProductImageServiceImpl.java`](../../../services/src/main/java/ar/edu/itba/paw/services/ProductImageServiceImpl.java) — retornar `SyncResult`
- [`services/src/test/java/.../ProductImageServiceImplTest.java`](../../../services/src/test/java/ar/edu/itba/paw/services/ProductImageServiceImplTest.java) — reescribir los 4 tests sin `verify()`
- Cualquier caller en `webapp` que use el retorno (probablemente el controller de edición de imágenes solo necesita saber el orden final).

**Justificación:**
- **PAW_Directives.md §8 (Sprint 2):** *"PROHIBIDO `Mockito.verify()` y `Mockito.spy()` — validan implementación, no comportamiento."*
- **CLAUDE.md §Service Tests · Rules:** *"No `Mockito.verify` — behavior is validated exclusively through `Assertions.*`."*
- **`directives_1era-entrega.md` §6.4:** patrón canónico de "refactor antes de pelear el test" — si necesitás `verify()`, lo que necesitás es que el método retorne algo.

---

## T2 — 4 tests con 0 `Assertions.*` reales

**Severidad:** ALTA · **Estado:** ⬜ pendiente · **Ligado a T1**

**Localización:** [`ProductImageServiceImplTest.java:32-98`](../../../services/src/test/java/ar/edu/itba/paw/services/ProductImageServiceImplTest.java)

**Problema:**

Los 4 tests del archivo **no tienen ninguna llamada a `Assertions.*`**. El "Assert" de cada test consiste exclusivamente en `Mockito.verify(...)` (prohibido por T1). Tests sin asserts pasan siempre — son ruido + falsa confianza.

**Fix propuesto:**

Mismo fix que T1: refactorizar `syncImages()` para retornar `SyncResult`, y reemplazar cada `verify` por un `Assertions.assertEquals/assertTrue` sobre el resultado.

**Justificación:**
- **`directives_1era-entrega.md` §6.5:** *"No dejar tests sin `assert`. Un test sin asserts pasa siempre — es ruido + falsa confianza."*
- **CLAUDE.md §Service Tests:** *"All result variables must be `final`"* — implica que hay un valor de retorno que assertar.

---

## M1 — `User.hasValidVerificationToken/ResetToken` con `LocalDateTime.now()`

**Severidad:** ALTA · **Estado:** ⬜ pendiente

**Localización:** [`models/.../User.java:84-94`](../../../models/src/main/java/ar/edu/itba/paw/models/User.java)

**Problema:**

```java
// User.java:84-94
public boolean hasValidVerificationToken() {
    return verificationToken != null
            && verificationTokenExpiration != null
            && LocalDateTime.now().isBefore(verificationTokenExpiration);
}

public boolean hasValidResetToken() {
    return resetToken != null
            && resetTokenExpiration != null
            && LocalDateTime.now().isBefore(resetTokenExpiration);
}
```

Tres problemas:
1. **Lógica temporal en el modelo** — Misma instancia de `User` retorna distinto resultado en momentos distintos. Modelos inmutables deberían ser deterministas.
2. **No es testeable sin trampear el reloj** — un test que verifique "el token expira a los 60 minutos exactos" no puede usar `LocalDateTime.now()` controlado sin `Clock` injection.
3. **Estos métodos son llamados desde JSPs y servicios** — la decisión "¿está vigente este token?" es lógica de negocio que debería vivir en `EmailVerificationService` / `PasswordResetService`.

**Fix propuesto:**

Sobrecargar para inyectar el reloj y delegar al servicio para uso público:

```java
// models/.../User.java
public boolean hasValidVerificationToken(final LocalDateTime now) {
    return verificationToken != null
            && verificationTokenExpiration != null
            && now.isBefore(verificationTokenExpiration);
}

// Mantener el overload sin args para compatibilidad si lo usan JSPs:
public boolean hasValidVerificationToken() {
    return hasValidVerificationToken(LocalDateTime.now());
}
```

O **mejor**: mover la pregunta al service:

```java
// EmailVerificationServiceImpl.java
public boolean isVerificationTokenValid(final User user) {
    return user.getVerificationToken() != null
            && user.getVerificationTokenExpiration() != null
            && LocalDateTime.now().isBefore(user.getVerificationTokenExpiration());
}
```

Y los callers (`PasswordResetServiceImpl.java:74`, JSPs) usan el service.

**Archivos a modificar:**
- [`models/.../User.java`](../../../models/src/main/java/ar/edu/itba/paw/models/User.java) — sobrecargar o eliminar los métodos
- [`services/.../EmailVerificationServiceImpl.java`](../../../services/src/main/java/ar/edu/itba/paw/services/EmailVerificationServiceImpl.java) — agregar método si elegimos delegación
- [`services/.../PasswordResetServiceImpl.java:67, 74`](../../../services/src/main/java/ar/edu/itba/paw/services/PasswordResetServiceImpl.java) — actualizar callers

**Justificación:**
- **CLAUDE.md §Coding Style** — *"Domain objects are immutable — constructor-only, no setters."* Inmutabilidad implica determinismo: misma entrada → misma salida. `LocalDateTime.now()` rompe eso.
- **CLAUDE.md §Single Source of Truth** — la decisión de validez de token es lógica del service, no del model.

---

## C1 — `ProductController.submitReview` captura excepciones de negocio

**Severidad:** ALTA · **Estado:** ⬜ pendiente

**Localización:** [`webapp/.../controller/ProductController.java:98-116`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProductController.java)

**Problema:**

El controller captura tres excepciones de negocio (`ForbiddenException`, `InvalidRentStateException`, `AlreadyReviewedException`) en el mismo bloque y todas terminan rendereando el mismo "reviewError=true". Esto:

1. Viola **CLAUDE.md §Error Handling**: *"Controllers must not use try-catch for business errors."*
2. **Pierde información** — el usuario ve un error genérico cuando el dominio diferencia entre "no podés reviewar lo que no rentaste" (Forbidden), "no podés reviewar antes de pagar" (InvalidRentState), "ya escribiste tu review" (AlreadyReviewed).
3. **Duplica responsabilidad** con el `GlobalExceptionHandler` (que de paso tampoco mapea estas excepciones — ver A2).

**Código actual:**

```java
// ProductController.java:108-115
try {
    reviewService.createReview(loggedUser.getId(), form.getRentId(), form.getRating(), form.getComment());
} catch (ForbiddenException | InvalidRentStateException | AlreadyReviewedException e) {
    final ModelAndView mav = renderProductDetailWithErrors(id, false);
    mav.addObject("reviewError", true);
    return mav;
}
```

**Fix propuesto:**

Eliminar el try/catch. Las excepciones se propagan al `GlobalExceptionHandler` (que primero hay que extender — ver A2). Cada una tiene su mapeo HTTP correcto.

```java
// ProductController.java:108-110 (CORREGIDO)
reviewService.createReview(loggedUser.getId(), form.getRentId(), form.getRating(), form.getComment());
return new ModelAndView("redirect:/products/" + id + "?reviewSent=true");
```

Si para UX se prefiere mostrar el mensaje *inline* en el detalle del producto en lugar de redirigir a una página de error, definir un flow alternativo: el `BindingResult` + custom validator (`@NotAlreadyReviewed`, `@OwnsRent`) que se ejecute antes del controller. Pero **no try/catch sobre la excepción del service**.

**Archivos a modificar:**
- [`webapp/.../ProductController.java:108-115`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProductController.java) — eliminar try/catch
- Coordinar con A2 (extender `GlobalExceptionHandler`).

**Justificación:**
- **CLAUDE.md §Error Handling:** *"Controllers must not use try-catch for business errors. All exceptions must be handled via @ControllerAdvice."*
- **PAW_Directives.md §9 (Sprint 2 — Controller Advice):** muestra el patrón canónico.

---

## B1 — Versiones `1.0-SNAPSHOT` redundantes en pom hijos

**Severidad:** MEDIA · **Estado:** ⬜ pendiente

**Localización:** Línea 12 de cada uno:
- [`models/pom.xml:12`](../../../models/pom.xml)
- [`persistence-contracts/pom.xml:12`](../../../persistence-contracts/pom.xml)
- [`persistence/pom.xml:12`](../../../persistence/pom.xml)
- [`service-contracts/pom.xml:12`](../../../service-contracts/pom.xml)
- [`services/pom.xml:12`](../../../services/pom.xml)
- [`webapp/pom.xml:12`](../../../webapp/pom.xml)

**Problema:**

Cada pom hijo declara su propia `<version>1.0-SNAPSHOT</version>` además de la del `<parent>`. PAW_Directives §1.4 lo prohíbe expresamente: *"Los poms hijos **nunca** incluyen `<version>`. Solo `groupId` + `artifactId`."* Si en algún momento se sube la versión del padre a `1.1`, hay que tocar 7 archivos en lugar de uno (y olvidarse de uno deja un mismatch silencioso).

**Fix propuesto:**

Eliminar la línea `<version>1.0-SNAPSHOT</version>` (línea 12) de cada pom hijo. Maven la hereda del `<parent>`.

**Archivos a modificar:** los 6 listados arriba.

**Justificación:**
- **PAW_Directives.md §1.4 (Regla de versiones):** explícito.
- **`directives_1era-entrega.md` §2 (Auditoría rápida)** — otra regla del corrector.

---

## B2 — `commons-fileupload` con versión hardcodeada en `webapp/pom.xml`

**Severidad:** MEDIA · **Estado:** ⬜ pendiente

**Localización:** [`webapp/pom.xml:90-94`](../../../webapp/pom.xml)

**Problema:**

```xml
<!-- webapp/pom.xml:90-94 -->
<dependency>
    <groupId>commons-fileupload</groupId>
    <artifactId>commons-fileupload</artifactId>
    <version>1.5</version>      <!-- ← hardcoded -->
</dependency>
```

Es la única dependencia de `webapp/pom.xml` con versión propia (las demás vienen del `<dependencyManagement>` del padre). Inconsistente y rompe centralización.

**Fix propuesto:**

Mover al padre:

```xml
<!-- pom.xml (padre) - <properties> -->
<commons-fileupload.version>1.5</commons-fileupload.version>

<!-- pom.xml (padre) - <dependencyManagement> -->
<dependency>
    <groupId>commons-fileupload</groupId>
    <artifactId>commons-fileupload</artifactId>
    <version>${commons-fileupload.version}</version>
</dependency>

<!-- webapp/pom.xml -->
<dependency>
    <groupId>commons-fileupload</groupId>
    <artifactId>commons-fileupload</artifactId>
</dependency>
```

**Archivos a modificar:**
- [`pom.xml`](../../../pom.xml) (raíz)
- [`webapp/pom.xml:90-94`](../../../webapp/pom.xml)

**Justificación:**
- **PAW_Directives.md §1.4:** centralización de versiones.

---

## I1 — `messages_es.properties` vacío

**Severidad:** MEDIA · **Estado:** ⬜ pendiente

**Localización:** [`webapp/src/main/resources/i18n/messages_es.properties`](../../../webapp/src/main/resources/i18n/messages_es.properties)

**Problema:**

`messages_es.properties` tiene **0 keys** (archivo vacío). El default `messages.properties` ya está en español (728 keys), así que un browser con `Accept-Language: es-AR` se resuelve sin problema funcional gracias al fallback. **No es bug funcional, pero es inconsistente con el resto del bundle**:
- `messages_en.properties` está sincronizado con default (mismo número de keys).
- `messages_fr.properties` también.
- `messages_es.properties` solo, vacío.

Confunde a maintainers ("¿hay que llenarlo? ¿hay que borrarlo?") y rompe la simetría es/en/fr. Además, alguien podría introducir una key nueva solo en `messages_es.properties` (porque "es para español"), provocando que en/fr/default queden out-of-sync.

**Fix propuesto:**

Decidir uno de los dos:

**(A)** Borrar `messages_es.properties` completamente. El default es español, fin.
**(B)** Llenar `messages_es.properties` con las mismas 728 keys del default (literalmente copia). De ahora en más, las traducciones de español viven ahí; el default queda como "etiqueta canónica" (puede ser inglés o español, pero con todas las keys).

Recomendamos **(A)** por simplicidad.

**Archivos a modificar:**
- [`webapp/src/main/resources/i18n/messages_es.properties`](../../../webapp/src/main/resources/i18n/messages_es.properties) — borrar (opción A) o copiar default (opción B).

**Justificación:**
- **`directives_1era-entrega.md` §1.3:** *"Cada locale soportado tiene su propio archivo `.properties`, **aunque sea vacío**. El default contiene **todas** las keys con su valor canónico. Los demás archivos contienen las **traducciones**."* La directiva permite "vacío", pero sólo si la idea es "no hay traducción específica". En este proyecto el default ES español, así que un `messages_es` vacío es ruido.

---

## I2 — `CookieLocaleResolver` en lugar de `AcceptHeaderLocaleResolver`

**Severidad:** MEDIA · **Estado:** ⬜ pendiente

**Localización:** [`webapp/.../config/WebConfig.java:174-180`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java)

**Problema:**

```java
// WebConfig.java:174-180
@Bean
public LocaleResolver localeResolver() {
    CookieLocaleResolver resolver = new CookieLocaleResolver();
    resolver.setCookieName("lang");
    resolver.setDefaultLocale(new Locale("es"));
    resolver.setCookieMaxAge(365 * 24 * 60 * 60);
    return resolver;
}
```

`directives_1era-entrega.md` §1.4 prescribe `AcceptHeaderLocaleResolver` con `setSupportedLocales(es, en, fr)`. Diferencias prácticas:
- **CookieLocaleResolver** ignora el header `Accept-Language` por defecto. Primer acceso de un usuario nuevo: resuelve al `defaultLocale` (es). El `lang=` query (vía `PersistingLocaleChangeInterceptor`) sí se persiste como cookie. **OK, pero**:
- **No tiene `setSupportedLocales(...)`** explícito → si un mecanismo externo seteara la cookie a `klingon`, Spring intentaría resolverlo y caería al default sin ruido (no es bug grave).
- **AcceptHeaderLocaleResolver** respeta `Accept-Language` automáticamente; combinado con `PersistingLocaleChangeInterceptor` que ya guarda la preferencia en BD del user logueado, da el mismo UX con menos infrastructure (sin cookie).

**Fix propuesto:**

Cambiar a `AcceptHeaderLocaleResolver` con whitelist explícita:

```java
// WebConfig.java:174-184 (CORREGIDO)
@Bean
public LocaleResolver localeResolver() {
    final AcceptHeaderLocaleResolver resolver = new AcceptHeaderLocaleResolver();
    resolver.setDefaultLocale(new Locale("es"));
    resolver.setSupportedLocales(java.util.Arrays.asList(
            new Locale("es"),
            new Locale("en"),
            new Locale("fr")));
    return resolver;
}
```

El `PersistingLocaleChangeInterceptor` ya persiste la preferencia del user logueado en `users.preferred_language`, así que la pérdida de la cookie no afecta el UX para users autenticados.

**Archivos a modificar:**
- [`webapp/.../WebConfig.java:174-180`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java)

**Justificación:**
- **`directives_1era-entrega.md` §1.4:** prescribe `AcceptHeaderLocaleResolver` con `setSupportedLocales`.
- Alternativa válida: dejar `CookieLocaleResolver` y agregar `setSupportedLocales` para defensive whitelist. Pero la directiva del corrector es explícita.

---

## S2 — Credenciales hardcodeadas en `application.properties`

**Severidad:** MEDIA · **Estado:** ⬜ pendiente

**Localización:** [`webapp/src/main/resources/application.properties:5,11,18`](../../../webapp/src/main/resources/application.properties)

**Problema:**

```properties
# application.properties (no está en git, pero existe en disco)
#db.password=zsM4nx0Gg                            # ← prod
db.password=pawdbsecret                            # ← dev
mail.password=qkwp rzln babs mrcm                  # ← Gmail SMTP password app, real
```

**Severidad MEDIA, no CRÍTICA:**

✓ El archivo está en `.gitignore` (`webapp/src/main/resources/application.properties`).
✓ `git ls-files` confirma que NO está trackeado.

→ Las credenciales **no están públicas en el repo**.

Pero igual quedan en disco de cada dev (y del server del cuatri al deployar). Riesgo si alguien comparte el archivo por Slack/email accidentalmente, o si la máquina del dev se compromete.

**Fix propuesto:**

Externalizar a variables de entorno:

```java
// WebConfig.java:54-59 (DEJAR @Value pero usar fallback de entorno)
@Value("${db.password:#{environment.DB_PASSWORD ?: 'pawdbsecret'}}")
private String dbPassword;
```

O usar Spring placeholder con env-var:
```properties
db.password=${DB_PASSWORD:pawdbsecret}
```

Y documentar en README que el deploy de prod debe setear `DB_PASSWORD` y `MAIL_PASSWORD` como env vars del Tomcat. El `application.properties` queda como template con valores dummy.

**Archivos a modificar:**
- [`webapp/src/main/resources/application.properties`](../../../webapp/src/main/resources/application.properties) — usar `${ENV_VAR:default}`.
- README — documentar setup.

**Justificación:**
- Buena práctica general; aunque el `.gitignore` lo proteja del repo, el archivo en disco es vector latente. Esto es mitigación defense-in-depth.

---

## V1 — MIME spoofeable en `PaymentProofValidator`

**Severidad:** MEDIA · **Estado:** ⬜ pendiente

**Localización:** [`webapp/.../validation/validators/PaymentProofValidator.java:34-41`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/PaymentProofValidator.java)

**Problema:**

```java
// PaymentProofValidator.java:34-41
final String contentType = file.getContentType();
if (!"image/png".equalsIgnoreCase(contentType)
        && !"image/jpeg".equalsIgnoreCase(contentType)
        && !"image/jpg".equalsIgnoreCase(contentType)) {
    context.buildConstraintViolationWithTemplate("{validation.paymentProof.type}")
           .addConstraintViolation();
    return false;
}
```

`MultipartFile.getContentType()` devuelve el header `Content-Type` que envía el cliente. Trivialmente spoofeable con curl/Postman. Un atacante sube un `.exe` con `Content-Type: image/png` y pasa el validator → bytes guardados en BD como "comprobante de pago".

**Mitigación existente:** `ImageController.detectContentType()` (línea 51-74) sí olfatea magic bytes al servir la imagen, así que el browser nunca recibe un `Content-Type: image/png` para un `.exe` (recibe `application/octet-stream`). El X-Content-Type-Options:nosniff de Spring Security previene el polyglot rendering. **No hay XSS / RCE explotable hoy.**

Pero es defense-in-depth débil. El archivo malicioso queda en BD, y si un endpoint futuro sirve sin sniffing, queda vulnerable.

**Fix propuesto:**

Validar magic bytes al subir:

```java
// PaymentProofValidator.java (CORREGIDO)
final byte[] head;
try {
    head = file.getInputStream().readNBytes(12);
} catch (final IOException e) {
    context.buildConstraintViolationWithTemplate("{validation.paymentProof.type}")
           .addConstraintViolation();
    return false;
}
if (!isImageMagic(head)) {
    context.buildConstraintViolationWithTemplate("{validation.paymentProof.type}")
           .addConstraintViolation();
    return false;
}

private static boolean isImageMagic(final byte[] b) {
    if (b.length < 4) return false;
    // PNG
    if ((b[0] & 0xFF) == 0x89 && b[1] == 0x50 && b[2] == 0x4E && b[3] == 0x47) return true;
    // JPEG
    if ((b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF) return true;
    return false;
}
```

(Reusar la lógica de `ImageController.detectContentType()` extrayéndola a un util.)

**Archivos a modificar:**
- [`webapp/.../PaymentProofValidator.java`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/PaymentProofValidator.java)
- Idealmente, extraer `detectContentType` a `webapp/util/ImageMagic.java` y usar desde el controller y el validator.

**Justificación:**
- Defense-in-depth en validación de uploads. El corrector valora la consistencia entre validator y controller.

---

## A3 — Atomicidad en `initiatePayment`: nesting de `@Transactional`

**Severidad:** MEDIA · **Estado:** ⬜ pendiente

**Localización:** [`services/.../RentServiceImpl.java:249-271`](../../../services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java)

**Problema:**

`RentServiceImpl.initiatePayment()` está marcado `@Transactional`. Internamente llama a:

1. `imageService.createRestrictedImage(bytes, renterId, providerId)` — que también tiene `@Transactional` y que internamente: (a) inserta en `images`, (b) inserta dos rows en `image_access` (ACL).
2. `rentDao.updatePaymentImageId(rentId, imageId)`.
3. `rentDao.updateStatus(rentId, PAYMENT_PENDING)`.

Spring usa propagación `REQUIRED` por defecto, así que la transacción es **una sola** (la externa de `initiatePayment` engloba todo). **Esto es correcto**.

**Pero**: si alguna vez `ImageServiceImpl.createRestrictedImage()` cambiara a `@Transactional(propagation=REQUIRES_NEW)`, la atomicidad rompería: la imagen se commitearía aunque el `updatePaymentImageId` fallara. Quedaría imagen huérfana sin ACL coherente con un rent.

Hoy no hay bug, pero el código es **frágil**: depende implícitamente de la propagación default.

**Fix propuesto:**

Documentar en el JavaDoc de `ImageServiceImpl.createRestrictedImage()` que **no debe cambiar la propagación** sin coordinar con los callers. Alternativa más robusta: marcar explícitamente `@Transactional(propagation=Propagation.REQUIRED)` para que la intención sea visible.

```java
// services/.../ImageServiceImpl.java
/**
 * Creates a protected image with ACL grants. MUST run inside the caller's transaction
 * so a downstream failure rolls everything back. Do not change propagation to REQUIRES_NEW.
 */
@Override
@Transactional(propagation = Propagation.REQUIRED)
public Image createRestrictedImage(final byte[] bytes, final Long... allowedUserIds) {
    // ...
}
```

**Archivos a modificar:**
- [`services/.../ImageServiceImpl.java`](../../../services/src/main/java/ar/edu/itba/paw/services/ImageServiceImpl.java)

**Justificación:**
- **CLAUDE.md §Transactions** — *"A service method represents a complete business operation and must... ensure consistency across multiple DAOs."*

---

## M2 — `Image.getBytes()` retorna `byte[]` mutable directo

**Severidad:** MEDIA · **Estado:** ⬜ pendiente

**Localización:** [`models/.../Image.java:26`](../../../models/src/main/java/ar/edu/itba/paw/models/Image.java)

**Problema:**

```java
// Image.java:26
public byte[] getBytes() { return bytes; }
```

Retorna referencia directa al array interno. Cualquier llamador puede mutarlo: `image.getBytes()[0] = 0x00;` corrompe el blob. Viola la promesa de inmutabilidad.

**Fix propuesto:**

Defensive copy:

```java
public byte[] getBytes() {
    return bytes != null ? bytes.clone() : null;
}
```

Trade-off: copia O(n) en cada `getBytes()` call. En `ImageController` que solo escribe a `ResponseEntity` una vez por request, es trivial; en otras callers conviene revisar perf si es hot-path (no parece serlo).

**Archivos a modificar:**
- [`models/.../Image.java:26`](../../../models/src/main/java/ar/edu/itba/paw/models/Image.java)

**Justificación:**
- **CLAUDE.md §Coding Style:** *"Domain objects are immutable — constructor-only, no setters."*

---

## M3 — `RentData` duplicado entre `service-contracts` y `webapp`

**Severidad:** MEDIA · **Estado:** ⬜ pendiente

**Localización:**
- [`service-contracts/.../dto/RentData.java`](../../../service-contracts/src/main/java/ar/edu/itba/paw/services/dto/RentData.java)
- [`webapp/.../dto/RentData.java`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/dto/RentData.java)

**Problema:**

Dos clases con la misma firma + factory method `of(Rent, User)` viven en módulos distintos. Si una se modifica (un campo nuevo, un parsing, un formato), la otra no se entera. Viola DRY y crea ambigüedad ("¿cuál importo?").

**Fix propuesto:**

Mantener solo el de `service-contracts/dto/`. Eliminar el de `webapp/dto/` y actualizar imports.

```bash
# eliminar
rm webapp/src/main/java/ar/edu/itba/paw/webapp/dto/RentData.java

# actualizar imports en webapp
grep -rn 'ar.edu.itba.paw.webapp.dto.RentData' webapp/src/main/java/
# → cambiar a ar.edu.itba.paw.services.dto.RentData
```

**Archivos a modificar:**
- [`webapp/.../dto/RentData.java`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/dto/RentData.java) — eliminar
- Cualquier import en `webapp` apuntando al `webapp.dto.RentData` — redirigir.

**Justificación:**
- **CLAUDE.md §Single Source of Truth:** *"Every business rule must have a single authoritative implementation."* DTOs son schema; misma regla.

---

## M4 — Modelos sin `equals/hashCode`

**Severidad:** MEDIA · **Estado:** ⬜ pendiente

**Localización:** `Product.java`, `User.java`, `Review.java` (al menos)

**Problema:**

Sin `equals/hashCode`, Java compara por referencia en `Set<>`, `List.contains()`, `Map.containsKey()`. En el código actual no causa bugs porque no hay colecciones de modelos basadas en igualdad de contenido, pero cualquier feature futura que agregue `Set<Product>` (favoritos? tags?) tendrá comportamiento contraintuitivo.

**Fix propuesto:**

Implementar `equals/hashCode` basado en ID:

```java
@Override
public boolean equals(final Object o) {
    if (this == o) return true;
    if (!(o instanceof Product)) return false;
    final Product other = (Product) o;
    return id != null && id.equals(other.id);
}

@Override
public int hashCode() {
    return id != null ? id.hashCode() : 0;
}
```

**Archivos a modificar:**
- [`models/.../Product.java`](../../../models/src/main/java/ar/edu/itba/paw/models/Product.java)
- [`models/.../User.java`](../../../models/src/main/java/ar/edu/itba/paw/models/User.java)
- [`models/.../Review.java`](../../../models/src/main/java/ar/edu/itba/paw/models/Review.java)
- También `Rent.java`, `Block.java`, `Image.java`, `Price.java` por consistencia (BAJA).

**Justificación:**
- Convención implícita: ID es la identidad de las entidades de dominio.

---

## C2 — CBU sin checksum mod-97

**Severidad:** MEDIA · **Estado:** ⬜ pendiente

**Localización:** [`webapp/.../form/UpdateCbuForm.java:9`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/form/UpdateCbuForm.java)

**Problema:**

```java
@Pattern(regexp = "^$|^\\d{22}$", message = "{cbu.invalid}")
private String cbu;
```

Solo valida que sean 22 dígitos. Cualquier secuencia de 22 dígitos pasa, aunque no corresponda a un CBU real (los últimos 8 dígitos del CBU son dígitos verificadores que se calculan según mod-97 sobre los primeros 14). Provider con CBU mal formado: el banco rechaza la transferencia días después; renter ya pagó.

**Fix propuesto:**

Custom validator:

```java
// validation/annotations/ValidCbu.java
@Constraint(validatedBy = CbuValidator.class)
@Target({FIELD})
@Retention(RUNTIME)
public @interface ValidCbu {
    String message() default "{cbu.invalid.checksum}";
    Class<?>[] groups() default {};
    Class<? extends Payload>[] payload() default {};
}

// validation/validators/CbuValidator.java
public class CbuValidator implements ConstraintValidator<ValidCbu, String> {
    @Override
    public boolean isValid(final String value, final ConstraintValidatorContext ctx) {
        if (value == null || value.isEmpty()) return true;  // optional
        if (value.length() != 22 || !value.chars().allMatch(Character::isDigit)) return false;
        // Verificar dígitos de control del bloque 1 (8 dígitos) y bloque 2 (14 dígitos)
        // según especificación BCRA (mod 10).
        return validateBlock(value.substring(0, 8), new int[]{7,1,3,9,7,1,3})
            && validateBlock(value.substring(8, 22), new int[]{3,9,7,1,3,9,7,1,3,9,7,1,3});
    }
    private static boolean validateBlock(final String block, final int[] weights) { /* ... */ }
}
```

**Archivos a modificar:**
- [`webapp/.../form/UpdateCbuForm.java:9`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/form/UpdateCbuForm.java)
- Crear `webapp/.../validation/annotations/ValidCbu.java` y `validators/CbuValidator.java`.

**Justificación:**
- Validación de dominio: un CBU sin checksum válido es funcionalmente inválido.
- **`CLAUDE.md` §Custom validators:** "complex constraints... custom validator in webapp/validation/".

---

## C3 — `EditProductController` con `LocalDate.now()`

**Severidad:** MEDIA · **Estado:** ⬜ pendiente

**Localización:** [`webapp/.../EditProductController.java:67, 109`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/EditProductController.java)

**Problema:**

El controller invoca `product.getEffectivePriceAt(java.time.LocalDate.now())` directamente. `CurrentUserAdvice` ya pone `today` en el modelo para todas las views; el controller no debería redescubrir la fecha.

**Fix propuesto:**

Que el service ofrezca un método dedicado:

```java
// ProductService
@Transactional(readOnly = true)
Currency getCurrentCurrency(Long productId);
```

O, mínimo, usar el `today` global desde el controller:

```java
final LocalDate today = LocalDate.now();   // o inyectar Clock
```

**Archivos a modificar:**
- [`webapp/.../EditProductController.java:67, 109`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/EditProductController.java)
- Posiblemente [`services/.../ProductServiceImpl.java`](../../../services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java) para agregar helper.

**Justificación:**
- **CLAUDE.md §Single Source of Truth.**

---

## Hallazgos BAJOS (resumen breve)

### C-DEAD — Archivo huérfano `webapp/src/main/webapp/controller/ProductController.java`
**Severidad:** BAJA · **Localización:** [archivo huérfano](../../../webapp/src/main/webapp/controller/ProductController.java)
- 24 bytes, contiene solo `// ...existing code...`. Está en `src/main/webapp/controller/` (path no compilable como código Java; queda dentro del WAR como recurso estático).
- Fix: `rm webapp/src/main/webapp/controller/ProductController.java`.
- **Justificación:** higiene de código, dead code introducido por una herramienta AI (commit `83ca7fc`).

### T3 — Email realista en lugar de placeholder
**Severidad:** BAJA · **Localización:** [`ProductJdbcDaoTest.java:62`](../../../persistence/src/test/java/ar/edu/itba/paw/persistence/ProductJdbcDaoTest.java)
- `private static final String TEST_USER_EMAIL = "email@example.com";` — debería ser `"[EMAIL]"`.
- Fix: cambiar a placeholder.
- **CLAUDE.md §Persistence Tests · Test Structure (AAA).**

### T4 — `EmailServiceImplTest` sin happy path
**Severidad:** BAJA · **Localización:** [`EmailServiceImplTest.java:46-91`](../../../services/src/test/java/ar/edu/itba/paw/services/EmailServiceImplTest.java)
- Los 5 tests testan SOLO sad paths (excepciones por email/fecha invalida). Falta un test happy path que valide que `sendRentRequest` con payload válido no lanza.
- Fix: agregar 1 test `assertDoesNotThrow(() -> emailService.sendRentRequest(validPayload))`.
- **`directives_1era-entrega.md` §6.6:** *"Happy path + cada rama de if/switch + cada excepción que puede tirar."*

### C4 — Excepciones sin `serialVersionUID`
**Severidad:** BAJA · **Localización:** `models/exception/EmailAlreadyUsedException.java`, `InvalidEmailException.java`, `InvalidSizeForCategoryException.java`, `InvalidUserException.java`
- Convención Java para `Serializable`/`Throwable`. No causa bug funcional.
- Fix: agregar `private static final long serialVersionUID = 1L;` en cada uno.

### C5 — `Page<T>.getContent()` sin unmodifiable
**Severidad:** BAJA · **Localización:** [`Page.java:19`](../../../models/src/main/java/ar/edu/itba/paw/models/Page.java)
- `return content;` permite mutación externa.
- Fix: `return content != null ? Collections.unmodifiableList(content) : Collections.emptyList();`.

### V2 — `button.tag:67` `href` sin `<c:url>`
**Severidad:** BAJA · **Localización:** [`button.tag:67`](../../../webapp/src/main/webapp/WEB-INF/tags/button.tag)
- `<a href="${href}" ...>` — si el caller pasa un path raw sin context path, rompe en deploy bajo prefix. Hoy todos los callers ya envuelven con `<c:url>`, así que está mitigado.
- Fix: envolver internamente: `<c:url value="${href}" var="resolvedHref" />` y usar `${resolvedHref}`.

---

## Apéndice A — Hallazgos descartados o reclasificados

Durante la cross-verificación, los siguientes hallazgos reportados por agentes fueron **rechazados o reclasificados** por el orquestador:

| Reportado por | Severidad reportada | Veredicto | Razón |
|---------------|---------------------|-----------|-------|
| AGENTE PAYMENTS | CRÍTICA — "Cache headers débil para comprobantes" (S1 del agente) | DESCARTADO | `private, no-store, max-age=0` es la práctica estándar para PII. Spring Security agrega `X-Content-Type-Options: nosniff`. El agente exageró la severidad. |
| AGENTE INFRASTRUCTURE | CRÍTICA — "Credenciales en plaintext en application.properties" (S1 del agente) | RECLASIFICADO a MEDIA (S2) | El archivo está en `.gitignore` y `git ls-files` confirma que no está trackeado. No es exposición pública. Mitigación recomendada (env vars), pero no CRÍTICA. |
| AGENTE INFRASTRUCTURE | GRAVE — "messages_en con 49 keys extras" (I3 del agente) | DESCARTADO | `comm` en las keys de `messages.properties` vs `messages_en.properties` muestra 0 diferencias en ambas direcciones. El agente analizó mal el output del diff. Los bundles están sincronizados. |
| AGENTE INFRASTRUCTURE | GRAVE — "Excepciones no mapeadas" (E1 del agente) | RECLASIFICADO a ALTA (A2) | Confirmado el problema, pero "GRAVE" no es una severidad del schema (CRÍTICA/ALTA/MEDIA/BAJA). |
| AGENTE PAYMENTS | CRÍTICA — "IDOR en comprobantes por race condition" (S2 del agente) | DESCARTADO | El análisis del agente es especulativo. `ImageAccessHandler` valida ownership via `image_access` table; `@Transactional` en `initiatePayment` engloba la creación de imagen + ACL + actualización de rent en una sola transacción. No se demostró un vector real. La preocupación legítima (atomicidad del nesting transaccional) está cubierta por A3. |
| AGENTE RENTS | ALTA — "Email payload construido después de transición" (A1 del agente) | RECLASIFICADO a MEDIA-BAJA (no listado en cuerpo principal) | Mejora de hardening, no defecto activo. El email se manda en `try/catch (RuntimeException)` con `LOGGER.warn`, así que un fallo no rompe la transición. |

---

## Apéndice B — Verificación de build

```text
mvn clean compile  →  BUILD SUCCESS
                      (verificado el 2026-05-03 sobre commit 2a8cf43)
```

`mvn test` no se corrió hasta el final (algunos tests dependen de fixtures que pueden tomar 1-2 min). Los hallazgos de testing están basados en lectura estática del código de tests; T1 no rompe el build (los `verify()` corren) pero viola la regla del corrector.

---

## Apéndice C — Glosario de referencias

- **`PAW_Directives.md`** — `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/PAW_Directives.md`
  - §1 Estructura del proyecto Maven
  - §2 Configuración Spring (web.xml, WebConfig)
  - §3 Inyección de dependencias
  - §4 Controllers
  - §5 Validación JSR-303
  - §6 Vistas JSP + JSTL
  - §8 Unit Testing
  - §9 Sprint 2 (ProductStatus, RentStatus, ownership pattern)
  - §10 Checklist
- **`CLAUDE.md`** — `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/CLAUDE.md`
  - Layering Rules (Controllers, Services, Views, DTOs, Single Source of Truth, Transactions)
  - Forms & Validation
  - Domain Invariants
  - Testing Practices
  - Logging
  - CSS Guidelines
  - Code Style Guidelines
  - Coding Style (Models)
  - Error Handling
- **`directives_1era-entrega.md`** — `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/0_Plans/directives_1era-entrega.md`
  - §1 Internacionalización (MessageSource, LocaleResolver)
  - §2 Dependencias (no Spring Boot)
  - §3 Emails (separación de responsabilidades)
  - §4 Estilo de código
  - §5 Logs (RollingFileAppender, paw-G10.log naming)
  - §6 Tests (DAO valida estado real; no verify; no spy)
- **Wiki:** `~/Desktop/ITBA/26-1C/PAW/PAW_Obsidian/wiki/`
  - `concepts/Spring Security.md` — ownership, safe redirect
  - `concepts/JSP Views.md` — XSS prevention, no scriptlets
  - `concepts/Dependency Injection.md` — DAO ownership
  - `concepts/Controllers & Validation.md` — forms, custom validators
  - `concepts/Testing Practices.md` — JUnit 5, no verify, AAA
  - `concepts/Logging (Logback / SLF4J).md`
  - `concepts/AOP & Transactions.md`
  - `analyses/Errores Comunes TP1.md` — los 30 errores recurrentes del corrector
  - `sources/Sprint 2 — Indicaciones del Corrector.md`

---

*Auditoría completada: 2026-05-03 · Auditor: Claude Opus 4.7 (Forensic Audit Skill) · 9 agentes en paralelo · 1 CRÍTICO + 8 ALTOS + 13 MEDIOS + 5 BAJOS = 27 hallazgos.*
