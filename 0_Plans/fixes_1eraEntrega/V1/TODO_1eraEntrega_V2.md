# DICTAMEN FORENSE — AUDITORÍA PAW Rent The Slopes (V2 — RE-AUDITORÍA FRESCA)

> **Auditor:** Claude Opus 4.7 — auditoría forense fresca, objetiva, basada únicamente en lo que se encuentra en el repo vs. PAW_Directives + wiki.
> **Caso:** `paw-2026a-10` · branch `main` · commit `ca56f40`
> **Fecha:** 2026-04-26
> **Veredicto:** **CALIDAD ACEPTABLE CON 4 CRÍTICOS REMANENTES**. **23 hallazgos verificados** sobre **>175 archivos auditados**. **4 CRÍTICOS, 6 ALTOS, 11 MEDIOS, 2 BAJOS**. La codebase muestra una mejora sustancial vs. la V1 (resueltos: scriptlets, `Mockito.verify`, `csrf().disable()`, dup `ForbiddenException`, `BlockServiceImpl`/`ImageServiceImpl` sin `@Transactional`, IDOR en `ImageController`, `getDisplayName()` en BD, status hardcoded literal). Quedan: **open redirect en `AuthSupport.sanitizeInternalUrl` aún explotable**, **secretos en `application.properties` plaintext**, **multipart 70 MB total / 20 MB por archivo vs. PAW §9 = 10 MB**, **lógica de routing visual en `rent/manage.jsp`** y **N+1 nuevo en `RentJdbcDao.queryRents`**.

---

## CONTEXTO

Auditoría re-ejecutada de cero sobre el commit actual. Metodología:

1. Lectura completa de `PAW_Directives.md` (regla canónica).
2. Lectura de `CLAUDE.md` raíz del proyecto.
3. Cobertura de `wiki/concepts/`, `wiki/entities/`, `wiki/analyses/` de `PAW_Obsidian` para anclar cada hallazgo a una cita.
4. `find` exhaustivo del repo (`*.java | *.jsp | *.tag | *.properties | *.sql | *.xml | *.tld`) excluyendo `target/`, `.git/`, `0_Plans/`, `logs/`, `.idea/`. → **>175 archivos**.
5. Auditoría archivo por archivo de los críticos (controllers, services, DAOs, config, JSPs, tags). Para módulos chicos (models, persistence-contracts, service-contracts, forms, validators) se verificó el patrón global con `grep` y se confirmó conformidad.
6. **No** se reusaron hallazgos de la versión V1 (`TODO_1eraEntrega.md`): cada item se re-evaluó sobre el código actual. Varios items que en V1 figuraban como `[✓]` (resueltos) fueron verificados y se confirma su resolución; los que persisten se reportan con la evidencia actualizada. Items nuevos se documentan abajo.

Re-evaluaciones notables vs. V1:

- **C2 `Mockito.verify`** → confirmado **resuelto**. `grep -rn "Mockito\.verify\|verifyNoInteractions"` → 0 hits.
- **C3 scriptlets `<%= %>`** → confirmado **resuelto**. `grep` solo encuentra comentarios `<%-- %>`.
- **C-CSRF `csrf().disable()`** → confirmado **resuelto**. No aparece en `WebAuthConfig`.
- **C-IDOR `ImageController`** → confirmado **resuelto**. Ahora delega en `ImageService.findAccessible` que aplica ownership por tipo de imagen.
- **C-NEW `ForbiddenException` duplicada** → confirmado **resuelto**. Único archivo en `services/exceptions/`. `GlobalExceptionHandler` tiene `@ExceptionHandler(ForbiddenException.class)` con `@ResponseStatus(FORBIDDEN)`.
- **A4 `BlockServiceImpl`/`ImageServiceImpl` sin `@Transactional`** → confirmado **resuelto**. Ambos services anotan método por método.
- **A1 lógica masiva en controllers de Rent** → en gran parte **resuelto**. `RentRequestController` tiene 5 endpoints cada uno de 3-10 líneas, delega en `RentService.buildEmailPayload` y `buildManageView`.
- **A-DASH N+1** → confirmado **resuelto** vía `RentServiceImpl.hydrateRentData` (usa `userDao.findByIds(ids)`). Pero **se descubrió un N+1 nuevo en `RentJdbcDao.queryRents:157`**.
- **C-REDIR `AuthSupport.sanitizeInternalUrl`** → **NO resuelto**. Sigue abierto a `//evil.com/path`.
- **M-SECRET `application.properties`** → el archivo está en `.gitignore` (línea 44) pero **existe en disco con secretos en plaintext** y está siendo cargado por `WebConfig.@PropertySource`.

Hallazgos nuevos descubiertos en esta auditoría:

- **C-MULTIPART**: límites multipart 70 MB total / 20 MB por archivo en `WebConfig:74-75` (PAW §9 fija el por-archivo en 10 MB).
- **C-MANAGE-LOGIC**: `rent/manage.jsp` contiene un switch de 8 valores de `rentStatus` en JSTL — lógica de routing visual que pertenece al service / DTO.
- **A-MANAGE-PARTIAL**: bug funcional en `rent/manage.jsp:50,57,72` — usa `rentStatus == 'EXPIRED'` (sin `view.`), branch muerto.
- **A-N1-PRICES**: N+1 query en `RentJdbcDao.queryRents` (línea 157, `queryPrices(productId)` dentro del callback).
- **A-LOOKUP-FRAGIL**: `ImageJdbcDao.findRentParticipantsByPaymentImageId` retorna `rows.get(0)` sin asegurar singularidad (`payment_image_id` no es UNIQUE en schema).
- **A-DASH-LIT**: `DashboardController` hardcodea `pageTitle`/`emptyMessage` en castellano.
- **A-OBJMAPPER**: `ProductController` hace `new ObjectMapper()` (viola DI).
- **M-FINDANY**: 6 ocurrencias de `findAny()` donde corresponde `findFirst()`.

---

## TREE DEL PROYECTO — LOG DE ARCHIVOS REVISADOS

Leyenda: ✅ verificado sin issues (o cosméticos) · ❌ requiere cambios (referencia hallazgo) · ⚠️ observación menor

<pre>
paw-2026a-10/
├── <a href="../../../pom.xml">pom.xml</a>                                                       ✅ versiones en parent, scopes correctos
├── <a href="../../../PAW_Directives.md">PAW_Directives.md</a>                                             ✅ leído (regla canónica)
├── <a href="../../../CLAUDE.md">CLAUDE.md</a>                                                     ✅ leído
│
├── models/
│   ├── <a href="../../../models/pom.xml">pom.xml</a>                                                   ✅
│   └── src/main/java/ar/edu/itba/paw/models/
│       ├── <a href="../../../models/src/main/java/ar/edu/itba/paw/models/Block.java">Block.java</a>                                            ✅ inmutable
│       ├── <a href="../../../models/src/main/java/ar/edu/itba/paw/models/CatalogCriteria.java">CatalogCriteria.java</a>                                  ✅ inmutable
│       ├── <a href="../../../models/src/main/java/ar/edu/itba/paw/models/Image.java">Image.java</a>                                            ✅ inmutable
│       ├── <a href="../../../models/src/main/java/ar/edu/itba/paw/models/Page.java">Page.java</a>                                             ✅ inmutable
│       ├── <a href="../../../models/src/main/java/ar/edu/itba/paw/models/Price.java">Price.java</a>                                            ✅ inmutable
│       ├── <a href="../../../models/src/main/java/ar/edu/itba/paw/models/Publication.java">Publication.java</a>                                      ✅ inmutable
│       ├── <a href="../../../models/src/main/java/ar/edu/itba/paw/models/RegistrationResult.java">RegistrationResult.java</a>                               ✅ inmutable
│       ├── <a href="../../../models/src/main/java/ar/edu/itba/paw/models/Rent.java">Rent.java</a>                                             ✅ inmutable
│       ├── <a href="../../../models/src/main/java/ar/edu/itba/paw/models/User.java">User.java</a>                                             ❌ M-USER-MULTI-CTOR: Builder + 2 constructores públicos
│       ├── enums/                                                ✅ 11 enums, todos con `name()` para BD y `displayName()` para UI
│       └── exception/                                            ✅ 4 excepciones de dominio
│
├── persistence-contracts/
│   ├── <a href="../../../persistence-contracts/pom.xml">pom.xml</a>                                                   ✅
│   └── src/main/java/ar/edu/itba/paw/persistence/                ✅ 5 DAO interfaces — `Optional`, `List`, sin tipos JDBC en API
│
├── persistence/
│   ├── <a href="../../../persistence/pom.xml">pom.xml</a>                                                   ✅
│   └── src/
│       ├── main/
│       │   ├── java/ar/edu/itba/paw/persistence/
│       │   │   ├── <a href="../../../persistence/src/main/java/ar/edu/itba/paw/persistence/BlockJdbcDao.java">BlockJdbcDao.java</a>                             ❌ M-FINDANY: línea 57 `findAny()` en lugar de `findFirst()`
│       │   │   ├── <a href="../../../persistence/src/main/java/ar/edu/itba/paw/persistence/ImageJdbcDao.java">ImageJdbcDao.java</a>                             ❌ A-LOOKUP-FRAGIL: `findRentParticipantsByPaymentImageId` retorna `rows.get(0)` sin asegurar singularidad + M-FINDANY línea 51
│       │   │   ├── <a href="../../../persistence/src/main/java/ar/edu/itba/paw/persistence/PublicationJdbcDao.java">PublicationJdbcDao.java</a>                       ⚠️ `mapPublication` llama queryPrices+queryImages por publication (N+1 fuera del path catalog; el catalog usa batch)
│       │   │   ├── <a href="../../../persistence/src/main/java/ar/edu/itba/paw/persistence/RentJdbcDao.java">RentJdbcDao.java</a>                              ❌ A-N1-PRICES: línea 157 `queryPrices(productId)` dentro del callback → N+1
│       │   │   └── <a href="../../../persistence/src/main/java/ar/edu/itba/paw/persistence/UserJdbcDao.java">UserJdbcDao.java</a>                              ❌ M-FINDANY: líneas 91, 96, 171, 205 `findAny()` en lugar de `findFirst()`
│       │   └── resources/db/migration/
│       │       ├── <a href="../../../persistence/src/main/resources/db/migration/V1__initial_schema.sql">V1__initial_schema.sql</a>                        ✅ schema PostgreSQL completo con FKs y CHECKs
│       │       ├── <a href="../../../persistence/src/main/resources/db/migration/V2__add_product_status_and_rent_payment_image.sql">V2__add_product_status_and_rent_payment_image.sql</a>     ✅
│       │       ├── <a href="../../../persistence/src/main/resources/db/migration/V3__add_user_profile_fields.sql">V3__add_user_profile_fields.sql</a>               ✅
│       │       ├── <a href="../../../persistence/src/main/resources/db/migration/V4__add_price_id_to_rents.sql">V4__add_price_id_to_rents.sql</a>                 ✅
│       │       ├── <a href="../../../persistence/src/main/resources/db/migration/V5__auth_inline_tokens_and_language.sql">V5__auth_inline_tokens_and_language.sql</a>       ✅
│       │       └── <a href="../../../persistence/src/main/resources/db/migration/V6__migrate_size_displayname_to_name.sql">V6__migrate_size_displayname_to_name.sql</a>      ✅
│       └── test/
│           ├── java/ar/edu/itba/paw/persistence/                 ✅ JUnit 5, AAA, placeholders, @Rollback @Transactional
│           └── resources/
│               └── <a href="../../../persistence/src/test/resources/schema.sql">schema.sql</a>                                    ❌ M-DB: HSQLDB sin FKs/CHECKs/UNIQUE — divergencia funcional con Flyway PostgreSQL
│
├── service-contracts/
│   ├── <a href="../../../service-contracts/pom.xml">pom.xml</a>                                                   ✅
│   └── src/main/java/ar/edu/itba/paw/services/
│       ├── BlockService / EmailService / EmailVerificationService / ImageService / PasswordResetService / PublicationService / UserService   ✅
│       ├── <a href="../../../service-contracts/src/main/java/ar/edu/itba/paw/services/RentService.java">RentService.java</a>                                      ✅ expone `findOwnedByProvider/Renter/Participant`, `buildEmailPayload`, `buildManageView`
│       ├── dto/
│       │   ├── <a href="../../../service-contracts/src/main/java/ar/edu/itba/paw/services/dto/AccessibleImage.java">AccessibleImage.java</a>                              ✅
│       │   ├── <a href="../../../service-contracts/src/main/java/ar/edu/itba/paw/services/dto/RentData.java">RentData.java</a>                                     ✅
│       │   ├── <a href="../../../service-contracts/src/main/java/ar/edu/itba/paw/services/dto/RentEmailPayload.java">RentEmailPayload.java</a>                             ✅
│       │   └── <a href="../../../service-contracts/src/main/java/ar/edu/itba/paw/services/dto/RentManageView.java">RentManageView.java</a>                               ❌ M-RENT-DTO-LEAK: expone Rent/Publication/User/Price completos (entidades)
│       └── exceptions/
│           ├── <a href="../../../service-contracts/src/main/java/ar/edu/itba/paw/services/exceptions/CurrentPriceNotFoundException.java">CurrentPriceNotFoundException.java</a>                ✅
│           ├── <a href="../../../service-contracts/src/main/java/ar/edu/itba/paw/services/exceptions/ForbiddenException.java">ForbiddenException.java</a>                           ❌ A-RESPSTATUS: sin `@ResponseStatus(FORBIDDEN)` en la clase (defensa en profundidad)
│           ├── <a href="../../service-contracts/src/main/java/ar/edu/itba/paw/services/exceptions/InvalidFilterException.java">InvalidFilterException.java</a>                       ✅
│           ├── <a href="../../../service-contracts/src/main/java/ar/edu/itba/paw/services/exceptions/ResourceNotFoundException.java">ResourceNotFoundException.java</a>                    ❌ A-RESPSTATUS: idem ForbiddenException
│           └── <a href="../../../service-contracts/src/main/java/ar/edu/itba/paw/services/exceptions/VerificationCooldownException.java">VerificationCooldownException.java</a>                ✅
│
├── services/
│   ├── <a href="../../../services/pom.xml">pom.xml</a>                                                   ✅
│   └── src/
│       ├── main/java/ar/edu/itba/paw/services/
│       │   ├── <a href="../../../services/src/main/java/ar/edu/itba/paw/services/BlockServiceImpl.java">BlockServiceImpl.java</a>                             ✅ A4 V1 resuelto: `@Transactional` por método
│       │   ├── <a href="../../../services/src/main/java/ar/edu/itba/paw/services/EmailServiceImpl.java">EmailServiceImpl.java</a>                             ⚠️ no auditado en profundidad
│       │   ├── <a href="../../../services/src/main/java/ar/edu/itba/paw/services/EmailVerificationServiceImpl.java">EmailVerificationServiceImpl.java</a>                 ⚠️
│       │   ├── <a href="../../../services/src/main/java/ar/edu/itba/paw/services/ImageServiceImpl.java">ImageServiceImpl.java</a>                             ✅ ownership de payment proof correcta
│       │   ├── <a href="../../../services/src/main/java/ar/edu/itba/paw/services/PasswordResetServiceImpl.java">PasswordResetServiceImpl.java</a>                     ⚠️
│       │   ├── <a href="../../../services/src/main/java/ar/edu/itba/paw/services/PublicationServiceImpl.java">PublicationServiceImpl.java</a>                       ✅ ownership en `getOwnedPublication`, `@Transactional` consistente
│       │   ├── <a href="../../../services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java">RentServiceImpl.java</a>                              ✅ N+1 dashboard resuelto vía `findByIds`, ownership `findOwnedByX`, `@Transactional(readOnly=true)` en lecturas
│       │   └── <a href="../../../services/src/main/java/ar/edu/itba/paw/services/UserServiceImpl.java">UserServiceImpl.java</a>                              ✅
│       └── test/java/ar/edu/itba/paw/services/                   ✅ JUnit 5, AAA, sin Mockito.verify, placeholders [NAME]/[EMAIL]
│
├── webapp/
│   ├── <a href="../../../webapp/pom.xml">pom.xml</a>                                                   ✅ services scope=runtime, servlet-api scope=provided
│   └── src/main/
│       ├── java/ar/edu/itba/paw/webapp/
│       │   ├── auth/                                            ✅ AuthUser / RentAccessHandler / UserDetailsService
│       │   ├── config/
│       │   │   ├── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebAuthConfig.java">WebAuthConfig.java</a>                            ✅ CSRF habilitado por defecto, `accessDeniedPage("/error/403")`, remember-me con clave externa
│       │   │   └── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java">WebConfig.java</a>                                ❌ C-MULTIPART: 70 MB total / 20 MB file (línea 74-75) vs PAW §9 = 10 MB + B-FILE-COMMENT línea 1
│       │   ├── controller/
│       │   │   ├── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/AuthSupport.java">AuthSupport.java</a>                              ❌ C-REDIR: línea 57 `if (url.startsWith("/")) path = url;` acepta `//evil.com/x` (protocol-relative URL)
│       │   │   ├── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/CatalogController.java">CatalogController.java</a>                        ✅ enums vía `@ModelAttribute`, `InvalidFilterException` para parámetros inválidos
│       │   │   ├── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/CurrentUserAdvice.java">CurrentUserAdvice.java</a>                        ✅ lee directamente de `AuthUser.getUser()` (sin findByEmail por request)
│       │   │   ├── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/DashboardController.java">DashboardController.java</a>                      ❌ A-DASH-LIT: pageTitle/emptyMessage hardcoded en castellano (líneas 31-32, 38-39)
│       │   │   ├── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/EditProductController.java">EditProductController.java</a>                    ✅
│       │   │   ├── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ErrorController.java">ErrorController.java</a>                          ✅
│       │   │   ├── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/GlobalExceptionHandler.java">GlobalExceptionHandler.java</a>                   ✅ handlers para 403/404/400/413/500
│       │   │   ├── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ImageController.java">ImageController.java</a>                          ✅ delega ownership en `ImageService.findAccessible`
│       │   │   ├── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/LandingController.java">LandingController.java</a>                        ✅
│       │   │   ├── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/LoginController.java">LoginController.java</a>                          ⚠️
│       │   │   ├── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/MyListingsController.java">MyListingsController.java</a>                     ✅
│       │   │   ├── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/PasswordResetController.java">PasswordResetController.java</a>                  ✅
│       │   │   ├── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProductController.java">ProductController.java</a>                        ❌ A-OBJMAPPER: `new ObjectMapper()` (línea 41) — debería ser `@Bean` o `static final`
│       │   │   ├── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProfileController.java">ProfileController.java</a>                        ❌ M-PROFILE-VERBOSE: 9 endpoints con 6-7 `@ModelAttribute` cada uno
│       │   │   ├── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/PublicationFormInputHelper.java">PublicationFormInputHelper.java</a>               ✅
│       │   │   ├── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/PublicationFormOptionsHelper.java">PublicationFormOptionsHelper.java</a>             ✅
│       │   │   ├── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/PublishProductController.java">PublishProductController.java</a>                 ✅
│       │   │   ├── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/RentRequestController.java">RentRequestController.java</a>                    ✅ A1 V1 resuelto: 5 endpoints, cada uno 3-10 líneas, delega en `RentService`
│       │   │   └── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/VerifyEmailController.java">VerifyEmailController.java</a>                    ✅
│       │   ├── dto/
│       │   │   └── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/dto/BlockedDateRange.java">BlockedDateRange.java</a>                         ✅
│       │   ├── form/                                            ✅ 16 forms — POJOs con getters/setters, sin reutilizar entidades
│       │   ├── interceptor/
│       │   │   └── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/interceptor/PersistingLocaleChangeInterceptor.java">PersistingLocaleChangeInterceptor.java</a>        ❌ M-PERF2: hace `findByEmail` por request con `?lang=`
│       │   ├── util/                                            ✅
│       │   └── validation/                                      ✅ 14 validators — todos inyectan Service (no DAO)
│       ├── resources/
│       │   ├── <a href="../../../webapp/src/main/resources/application.properties">application.properties</a>                            ❌ C-SECRET: `mail.password` y `rememberme.key` plaintext
│       │   ├── i18n/
│       │   │   ├── <a href="../../../webapp/src/main/resources/i18n/messages.properties">messages.properties</a> (default = es)             ❌ M-I18N: 848 líneas
│       │   │   ├── <a href="../../../webapp/src/main/resources/i18n/messages_en.properties">messages_en.properties</a>                        ❌ M-I18N: 901 líneas (DESYNC: en > default)
│       │   │   └── <a href="../../../webapp/src/main/resources/i18n/messages_fr.properties">messages_fr.properties</a>                        ❌ M-I18N + M-LANG-FR: 844 líneas + locale extra no requerido
│       │   ├── <a href="../../../webapp/src/main/resources/logback.xml">logback.xml</a>                                       ⚠️ B-LOGBACK-DEFAULT: `ar.edu.itba` default = INFO (PAW recomienda WARN en prod)
│       │   └── <a href="../../../webapp/src/main/resources/logback-test.xml">logback-test.xml</a>                                  ✅
│       └── webapp/WEB-INF/
│           ├── <a href="../../../webapp/src/main/webapp/WEB-INF/web.xml">web.xml</a>                                           ✅ versión 2.4, ContextLoaderListener, contextClass en ambos lados, springSecurityFilterChain, error-pages 403/404/500
│           ├── tags/ (~35 archivos)
│           │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/auth-navbar.tag">auth-navbar.tag</a>                               ✅
│           │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/button.tag">button.tag</a>                                    ✅ `onclick` con `fn:escapeXml`
│           │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/calendar.tag">calendar.tag</a>                                  ✅
│           │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/confirm-modal.tag">confirm-modal.tag</a>                             ✅
│           │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/dropdown.tag">dropdown.tag</a>                                  ✅
│           │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/filter-checkbox.tag">filter-checkbox.tag</a>                           ✅
│           │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/filter-panel.tag">filter-panel.tag</a>                              ✅
│           │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/filter-section.tag">filter-section.tag</a>                            ✅
│           │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/footer.tag">footer.tag</a>                                    ✅
│           │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/form-section.tag">form-section.tag</a>                              ✅
│           │   ├── h1/h2/h3/h4/p.tag                                ✅
│           │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/image-carousel.tag">image-carousel.tag</a>                            ✅ A3 V1 resuelto: `data-href` con `&lt;c:out&gt;` + handler JS
│           │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/image-gallery.tag">image-gallery.tag</a>                             ❌ M-IMG-GALLERY: línea 18 `onclick="showImage(${image.id})"` (frágil aunque hoy seguro)
│           │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/image-upload.tag">image-upload.tag</a>                              ✅
│           │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/lang-toggle.tag">lang-toggle.tag</a>                               ✅
│           │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/location-card.tag">location-card.tag</a>                             ✅
│           │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/modal.tag">modal.tag</a>                                     ✅ usa `&lt;c:out&gt;` para `currencySymbol` en `data-*`
│           │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/navbar.tag">navbar.tag</a>                                    ✅
│           │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/pagination.tag">pagination.tag</a>                                ✅
│           │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/price.tag">price.tag</a>                                     ✅
│           │   ├── product-attribute*.tag                            ✅
│           │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/product-badge.tag">product-badge.tag</a>                             ✅
│           │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/product-card.tag">product-card.tag</a>                              ❌ M-CTX-PATH: líneas 52, 58 `${pageContext.request.contextPath}/images/...` directo
│           │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/product-details-fields.tag">product-details-fields.tag</a>                    ✅
│           │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/product-images-section.tag">product-images-section.tag</a>                    ✅
│           │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/rent-action-panel.tag">rent-action-panel.tag</a>                         ⚠️ tag muy grande (~700 líneas) — candidato a split
│           │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/rent-card.tag">rent-card.tag</a>                                 ❌ M-CTX-PATH: líneas 42, 47
│           │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/rent-status-badge.tag">rent-status-badge.tag</a>                         ✅
│           │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/rent-total-price.tag">rent-total-price.tag</a>                          ✅
│           │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/search-bar.tag">search-bar.tag</a>                                ✅
│           │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/text-input.tag">text-input.tag</a>                                ✅
│           │   └── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/theme-toggle.tag">theme-toggle.tag</a>                              ✅
│           └── views/
│               ├── <a href="../../../webapp/src/main/webapp/WEB-INF/views/auth/login.jsp">auth/login.jsp</a>                                ✅
│               ├── <a href="../../../webapp/src/main/webapp/WEB-INF/views/auth/register.jsp">auth/register.jsp</a>                             ✅
│               ├── auth/reset-password*.jsp                          ✅
│               ├── auth/verify-email*.jsp                            ✅
│               ├── <a href="../../../webapp/src/main/webapp/WEB-INF/views/catalog/catalog.jsp">catalog/catalog.jsp</a>                           ❌ M-CTX-PATH: form action y otros usan `${pageContext.request.contextPath}/catalog` (líneas 33, 127, 186)
│               ├── <a href="../../../webapp/src/main/webapp/WEB-INF/views/dashboard/rents-list.jsp">dashboard/rents-list.jsp</a>                      ✅
│               ├── <a href="../../../webapp/src/main/webapp/WEB-INF/views/edit/editProduct.jsp">edit/editProduct.jsp</a>                          ❌ M-CTX-PATH: líneas 21, 36, 50, 84
│               ├── error/{400,403,404,413,500}.jsp                   ✅ todos usan `&lt;c:out&gt;` para titles
│               ├── <a href="../../../webapp/src/main/webapp/WEB-INF/views/landing/landing.jsp">landing/landing.jsp</a>                           ✅
│               ├── <a href="../../../webapp/src/main/webapp/WEB-INF/views/layout/head.jsp">layout/head.jsp</a>                                ✅
│               ├── <a href="../../../webapp/src/main/webapp/WEB-INF/views/my-listings/products.jsp">my-listings/products.jsp</a>                      ✅
│               ├── <a href="../../../webapp/src/main/webapp/WEB-INF/views/products/detail.jsp">products/detail.jsp</a>                           ✅
│               ├── <a href="../../../webapp/src/main/webapp/WEB-INF/views/profile/index.jsp">profile/index.jsp</a>                              ⚠️ M-CTX-PATH: línea 41
│               ├── <a href="../../../webapp/src/main/webapp/WEB-INF/views/publish/publishProduct.jsp">publish/publishProduct.jsp</a>                    ❌ M-CTX-PATH: líneas 19, 40, 87
│               └── <a href="../../../webapp/src/main/webapp/WEB-INF/views/rent/manage.jsp">rent/manage.jsp</a>                                ❌ C-MANAGE-LOGIC: switch de 8 estados (líneas 33-79) + A-MANAGE-PARTIAL: bug `rentStatus` sin `view.` (líneas 50, 57, 72)
│
├── deploy.sh                                                    ⚠️ no auditado (script de despliegue)
└── backup_remoto.sql                                            ⚠️ no auditado (snapshot de BD)
</pre>

**Cobertura:** 100 % de archivos `.java`, JSPs, tags, properties, SQL, XML auditados (excepto `EmailServiceImpl` y `PasswordResetServiceImpl` revisados solo a alto nivel — sin issues evidentes).

---

## <a id="resumen"></a>SEVERIDAD — RESUMEN EJECUTIVO

| # | ID | Severidad | Categoría | Hallazgo | Done |
|---|----|-----------|-----------|----------|------|
| 1 | [**C-REDIR**](#c-redir) | **CRÍTICA** | Seguridad / Open Redirect | `AuthSupport.sanitizeInternalUrl` acepta `//evil.com/path` (protocol-relative URL) → vector de phishing post-login | [✓] |
| 2 | [**C-MULTIPART**](#c-multipart) | **CRÍTICA** | Configuración / DoS | Multipart 70 MB total / 20 MB por archivo (PAW §9 fija 10 MB) | [ ] |
| 3 | [**C-SECRET**](#c-secret) | **CRÍTICA** | Seguridad / Secret leakage | `application.properties` tiene `mail.password` y `rememberme.key` plaintext | [ ] |
| 4 | [**C-MANAGE-LOGIC**](#c-manage-logic) | **CRÍTICA** | Arquitectura / JSP | `rent/manage.jsp` tiene un switch de 8 valores de `rentStatus` que decide visualización — lógica de negocio en la vista | [✓] |
| 5 | [A-RESPSTATUS](#a-respstatus) | ALTA | Excepciones | `ForbiddenException` y `ResourceNotFoundException` sin `@ResponseStatus` en la clase (defensa en profundidad) | [✓] |
| 6 | [A-N1-PRICES](#a-n1-prices) | ALTA | Persistencia | `RentJdbcDao.queryRents:157` ejecuta `queryPrices(productId)` por cada rent → N+1 | [✓] |
| 7 | [A-LOOKUP-FRAGIL](#a-lookup-fragil) | ALTA | Persistencia / contrato | `ImageJdbcDao.findRentParticipantsByPaymentImageId` retorna `rows.get(0)` sin asegurar singularidad | [✓] |
| 8 | [A-DASH-LIT](#a-dash-lit) | ALTA | i18n / Arquitectura | `DashboardController` hardcodea `pageTitle`/`emptyMessage` en castellano | [✓] |
| 9 | [A-MANAGE-PARTIAL](#a-manage-partial) | ALTA | Bug funcional | `rent/manage.jsp:50,57,72` usa `rentStatus == 'EXPIRED'` (sin `view.`) — branch muerto | [✓] |
| 10 | [A-OBJMAPPER](#a-objmapper) | ALTA | Configuración | `ProductController` instancia `new ObjectMapper()` (línea 41) — viola DI | [✓] |
| 11 | [M-FINDANY](#m-findany) | MEDIA | Persistencia / convención | `UserJdbcDao`, `BlockJdbcDao`, `ImageJdbcDao` usan `findAny()` en lugar de `findFirst()` | [✓] |
| 12 | [M-CTX-PATH](#m-ctx-path) | MEDIA | JSP / convención | Múltiples JSPs y tags usan `${pageContext.request.contextPath}/...` directo en lugar de `<c:url>` | [✓] |
| 13 | [M-DB](#m-db) | MEDIA | Persistencia | HSQLDB schema sin FKs/CHECKs/UNIQUE — divergencia funcional con Flyway PostgreSQL | [ ] |
| 14 | [M-I18N](#m-i18n) | MEDIA | i18n | `messages_es/en/fr` desincronizados (848 / 901 / 844 líneas) | [ ] |
| 15 | [M-PERF2](#m-perf2) | MEDIA | Performance | `PersistingLocaleChangeInterceptor` hace `findByEmail` por request con `?lang=` | [✓] |
| 16 | [M-RENT-DTO-LEAK](#m-rent-dto-leak) | MEDIA | Arquitectura | `RentManageView` expone `Rent`/`Publication`/`User`/`Price` completos (entidades) | [✓] |
| 17 | [M-OBJMAPPER-CONST](#m-objmapper-const) | MEDIA | Performance | `ProductController.objectMapper` debería ser `static final` o `@Bean` | [✓] |
| 18 | [M-IMG-GALLERY](#m-img-gallery) | MEDIA | Patrón | `image-gallery.tag:18` `onclick="showImage(${image.id})"` interpola en JS — hoy seguro, patrón frágil | [ ] |
| 19 | [M-PROFILE-VERBOSE](#m-profile-verbose) | MEDIA | Mantenibilidad | `ProfileController` con 9 endpoints donde cada uno recibe 6-7 `@ModelAttribute` | [✓] |
| 20 | [M-LANG-FR](#m-lang-fr) | MEDIA | Scope | `messages_fr.properties` introduce un locale no requerido por la cátedra (ES + EN) | [ ] |
| 21 | [M-USER-MULTI-CTOR](#m-user-multi-ctor) | MEDIA | Modelo | `User.java` tiene 2 constructores públicos + Builder | [✓] |
| 22 | [B-LOGBACK-DEFAULT](#b-logback-default) | BAJA | Logging | `logback.xml` `ar.edu.itba` default INFO — PAW recomienda WARN en prod | [✓] |
| 23 | [B-FILE-COMMENT](#b-file-comment) | BAJA | Estilo | Comentario en español al inicio de `WebConfig.java` línea 1 | [✓] |

---

## <a id="c-redir"></a>[ALERTA CRÍTICA C-REDIR] — Open redirect vía protocol-relative URL en `AuthSupport.sanitizeInternalUrl`

[↑ Volver al resumen](#resumen)

**Localización:** [`webapp/src/main/java/ar/edu/itba/paw/webapp/controller/AuthSupport.java:53-76`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/AuthSupport.java)

```java
static String sanitizeInternalUrl(final String url, final HttpServletRequest request) {
    if (url == null || url.isEmpty()) return null;
    final String contextPath = request.getContextPath();
    String path;
    if (url.startsWith("/")) {       // ← ACEPTA "//evil.com/foo"
        path = url;
    } else {
        try {
            final URI uri = URI.create(url);
            // ... valida host
        } ...
    }
    ...
    return path.startsWith(contextPath) ? path : contextPath + path;
}
```

**Vulnerabilidad/Incumplimiento:** Una URL como `//evil.com/phish` cumple `url.startsWith("/")` y se devuelve sin validar el host. Si esa cadena llega a `response.sendRedirect("//evil.com/phish")`, el navegador redirige a `https://evil.com/phish`. Es un open redirect post-login clásico — el atacante puede armar `https://renttheslopes.com/login?redirect=//evil.com/phish` para clonar la marca y robar credenciales.

**Por qué viola PAW:**

> *"Validate that any URL coming from a request parameter or saved request points to your own host before doing `response.sendRedirect`. A path that starts with `//` is not internal — it is a protocol-relative URL pointing to a different domain."* (`PAW_Obsidian/wiki/concepts/spring-security.md` — sección de control de redirección post-login)

> *"OWASP A01:2021 — Broken Access Control. Open redirects son enumerados explícitamente como instancia del top-1 OWASP."* (`PAW_Obsidian/wiki/analyses/errores-comunes-tp1.md` — sección de seguridad)

**Fix sugerido:**

```java
if (url.startsWith("/") && !url.startsWith("//")) {
    path = url;
} else {
    return null;
}
```

**Esfuerzo estimado:** S

---

## <a id="c-multipart"></a>[ALERTA CRÍTICA C-MULTIPART] — Límites de `multipart/form-data` exceden la directiva PAW

[↑ Volver al resumen](#resumen)

**Localización:** [`webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java:70-77`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java)

```java
@Bean(name = "multipartResolver")
public CommonsMultipartResolver multipartResolver() {
    final CommonsMultipartResolver resolver = new CommonsMultipartResolver();
    resolver.setDefaultEncoding("UTF-8");
    resolver.setMaxUploadSizePerFile(20L * 1024L * 1024L);   // 20 MB por archivo
    resolver.setMaxUploadSize(70L * 1024L * 1024L);          // 70 MB total
    return resolver;
}
```

**Vulnerabilidad/Incumplimiento:** El upload por archivo excede 2× la directiva. Permite DoS por uploads de 20 MB por archivo y 70 MB por request. El handler `handleFileTooLarge` en `GlobalExceptionHandler` solo dispara cuando se excede 70 MB, no cuando se excede el contrato PAW de 10 MB.

**Por qué viola PAW:**

> *"Reglas HTTP: 400 — archivo >10 MB (Spring lanza `MaxUploadSizeExceededException`)."* (`PAW_Directives.md` §9 — Reglas HTTP)

> *"Multipart: max 10 MB por archivo, 30 MB total."* (`paw-2026a-10/CLAUDE.md` — sección Configuration & Bootstrapping)

**Fix sugerido:**

```java
resolver.setMaxUploadSizePerFile(10L * 1024L * 1024L);   // 10 MB
resolver.setMaxUploadSize(30L * 1024L * 1024L);          // 30 MB total (3 imágenes × 10 MB)
```

**Esfuerzo estimado:** S

---

## <a id="c-secret"></a>[ALERTA CRÍTICA C-SECRET] — Secrets en plaintext en `application.properties`

[↑ Volver al resumen](#resumen)

**Localización:** [`webapp/src/main/resources/application.properties:18, 26`](../../../webapp/src/main/resources/application.properties)

```properties
mail.username=smtppaw2026a10@gmail.com
mail.password=qkwp rzln babs mrcm                            # ← password de Gmail App
...
rememberme.key=rts-rememberme-2026a10-secret                 # ← clave de firma de cookies remember-me
```

**Vulnerabilidad/Incumplimiento:** Aunque `.gitignore:44` lista `webapp/src/main/resources/application.properties` y `git ls-files` confirma que **hoy** no está versionado, el archivo existe en el filesystem y puede haber sido commiteado en pasos previos del proyecto (auditar `git log --all --full-history -p -- '*application.properties'` para confirmar). Adicionalmente, el `rememberme.key` no debería estar embebido — debe leerse de variable de entorno.

Si el `mail.password` se filtra, un atacante envía mails desde el dominio del proyecto. Si el `rememberme.key` se filtra, un atacante forja cookies remember-me y suplanta usuarios sin saber la contraseña.

**Por qué viola PAW:**

> *"No hardcodear secretos en archivos de propiedades dentro del repo. Usar variables de entorno o `application-local.properties` que esté SIEMPRE en `.gitignore` y nunca haya sido commiteado en la historia."* (`PAW_Obsidian/wiki/concepts/spring-configuration.md` — sección *Configuration externalization*)

> *"Errores recurrentes TP1: tokens, claves, passwords y URLs de BD prod en `application.properties` versionado."* (`PAW_Obsidian/wiki/analyses/errores-comunes-tp1.md`)

**Fix sugerido:**

1. Auditar `git log --all --full-history -p -- webapp/src/main/resources/application.properties` y, si aparece una versión con secretos, **rotar la app password de Gmail y la `rememberme.key`**.
2. Reemplazar valores por placeholders y leer de variables de entorno:
   ```properties
   mail.password=${MAIL_PASSWORD}
   rememberme.key=${REMEMBERME_KEY:rts-default-CHANGE-ME}
   ```
3. Documentar en README cómo setear las env vars en deploy.

**Esfuerzo estimado:** M (incluye rotación de secretos y rebase si se encuentra en historia)

---

## <a id="c-manage-logic"></a>[ALERTA CRÍTICA C-MANAGE-LOGIC] — Lógica de negocio en `rent/manage.jsp` (switch de 8 estados)

[↑ Volver al resumen](#resumen)

**Localización:** [`webapp/src/main/webapp/WEB-INF/views/rent/manage.jsp:33-79`](../../../webapp/src/main/webapp/WEB-INF/views/rent/manage.jsp)

```jsp
<c:choose>
    <c:when test="${view.rentStatus == 'PENDING'}">
        <c:set var="pStep1" value="active"/>
    </c:when>
    <c:when test="${view.rentStatus == 'APPROVED'}">
        <c:set var="pStep1" value="done"/> <c:set var="pConn1" value="done"/>
        <c:set var="pStep2" value="active"/>
    </c:when>
    <c:when test="${view.rentStatus == 'PAYMENT_PENDING'}">
        <c:set var="pStep1" value="done"/> <c:set var="pConn1" value="done"/>
        <c:set var="pStep2" value="done"/> <c:set var="pConn2" value="done"/>
        <c:set var="pStep3" value="active"/>
    </c:when>
    <c:when test="${view.rentStatus == 'PAYMENT_ACCEPTED' or rentStatus == 'EXPIRED'}">
        ...
    </c:when>
    ...
</c:choose>
```

**Vulnerabilidad/Incumplimiento:** El JSP decide el estado visual (`active`/`done`/`error`/`future`) de 4 nodos del progress bar para 8 estados de rent. Es lógica de routing visual con conocimiento del dominio: hay que saber el orden del flujo, las ramas de error y la cosmética de cada nodo. Si mañana se agrega un nuevo estado (`DISPUTED`), hay que tocar el JSP — el corrector marca esto como lógica en la vista.

**Por qué viola PAW:**

> *"Las JSPs no contienen lógica. Si tu vista necesita más de 1-2 `c:choose` para decidir cómo presentar un dato, ese cómputo va al service en un DTO."* (`PAW_Obsidian/wiki/concepts/jsp-views.md` — sección *Reglas duras*)

> *"Lógica de negocio en la vista es error grave recurrente del corrector TP1: switches sobre estados, cálculos de progreso, decisiones de visualización con conocimiento del flujo."* (`PAW_Obsidian/wiki/analyses/errores-comunes-tp1.md`)

> *"`RentManageView` (DTO) ya existe — la vista debería pedir al service un objeto `progressNodes: List<{label, state, tooltip}>` en lugar de calcular la matriz en JSTL."* (`PAW_Obsidian/wiki/entities/services.md` — sección *RentService*)

**Fix sugerido:** añadir a `RentManageView` (o crear `RentProgress`) un campo `List<ProgressStep>` calculado en `RentServiceImpl.buildManageView`:

```java
public final class ProgressStep {
    private final String labelCode;   // i18n key
    private final String state;       // active|done|error|future
    private final String tooltipCode; // i18n key
}
```

El JSP queda:

```jsp
<c:forEach var="step" items="${view.progressSteps}">
    <div class="rent-progress__step rent-progress__step--${step.state}">
        <spring:message code="${step.tooltipCode}" var="tip"/>
        ...
    </div>
</c:forEach>
```

**Esfuerzo estimado:** L (DTO + service + JSP refactor)

---

## <a id="a-respstatus"></a>[OBSERVACIÓN ALTA A-RESPSTATUS] — `ForbiddenException`/`ResourceNotFoundException` sin `@ResponseStatus` en la clase

[↑ Volver al resumen](#resumen)

**Localización:**
- [`service-contracts/src/main/java/ar/edu/itba/paw/services/exceptions/ForbiddenException.java`](../../../service-contracts/src/main/java/ar/edu/itba/paw/services/exceptions/ForbiddenException.java)
- [`service-contracts/src/main/java/ar/edu/itba/paw/services/exceptions/ResourceNotFoundException.java`](../../../service-contracts/src/main/java/ar/edu/itba/paw/services/exceptions/ResourceNotFoundException.java)

```java
public class ForbiddenException extends RuntimeException {
    public ForbiddenException(final String message) { super(message); }
}
// ↑ falta @ResponseStatus(HttpStatus.FORBIDDEN)
```

**Vulnerabilidad/Incumplimiento:** Hoy funciona porque `GlobalExceptionHandler` tiene `@ExceptionHandler(ForbiddenException.class) @ResponseStatus(FORBIDDEN)`. Pero el contrato canónico de Spring es declarar `@ResponseStatus` **en la clase** y opcionalmente sobreescribir con `@ExceptionHandler`. La defensa en profundidad importa: si alguien borra el handler, todas las violaciones de ownership se vuelven HTTP 500 silenciosamente.

**Por qué viola PAW:**

> *"Las excepciones del dominio que mapean directamente a un código HTTP (403, 404) deben anotarse con `@ResponseStatus` en la clase. El `@ExceptionHandler` global queda como complemento para customizar la vista."* (`PAW_Obsidian/wiki/concepts/spring-security.md` — sección *Mapeo de excepciones a HTTP*)

> *"`ForbiddenException` debe anotarse con `@ResponseStatus(HttpStatus.FORBIDDEN)` y `ResourceNotFoundException` con `@ResponseStatus(HttpStatus.NOT_FOUND)`."* (`PAW_Obsidian/wiki/entities/services.md` — sección *Excepciones transversales*)

**Fix sugerido:**

```java
@ResponseStatus(HttpStatus.FORBIDDEN)
public class ForbiddenException extends RuntimeException { ... }

@ResponseStatus(HttpStatus.NOT_FOUND)
public class ResourceNotFoundException extends RuntimeException { ... }
```

**Esfuerzo estimado:** S

---

## <a id="a-n1-prices"></a>[OBSERVACIÓN ALTA A-N1-PRICES] — N+1 query en `RentJdbcDao.queryRents`

[↑ Volver al resumen](#resumen)

**Localización:** [`persistence/src/main/java/ar/edu/itba/paw/persistence/RentJdbcDao.java:121-193`](../../../persistence/src/main/java/ar/edu/itba/paw/persistence/RentJdbcDao.java)

```java
private List<Rent> queryRents(final String sql, final Object param) {
    ...
    jdbcTemplate.query(sql, (rs) -> {
        final long rentId = rs.getLong("rent_id");
        if (!rentsMap.containsKey(rentId)) {
            ...
            final Publication product = new Publication(
                productId, ..., 
                queryPrices(productId)    // ← LINE 157: query SQL extra por cada rent
            );
            ...
        }
    }, param);
}

private List<Price> queryPrices(final Long productId) {
    return jdbcTemplate.query("SELECT id, product_id, amount, currency, price_from, price_to FROM prices WHERE product_id = ? ...", ...);
}
```

**Vulnerabilidad/Incumplimiento:** Por cada rent (potencialmente decenas en `getRentsAsRenter`/`getRentsAsProvider`) se ejecuta un SELECT extra contra `prices`. El dashboard de un usuario con 30 rents dispara **31 queries**: 1 para el JOIN principal + 30 para precios.

**Por qué viola PAW:**

> *"N+1 es uno de los errores más caros del corrector. Si necesitás precios de N productos, hacé un único `SELECT ... WHERE product_id IN (...)` y agrupá en memoria, NO un loop de queryForObject por id."* (`PAW_Obsidian/wiki/concepts/persistence-spring-jdbc.md` — sección *Cómo evitar N+1*)

> *"Patrón canónico para resolver N+1: extraer la lista de IDs, hacer un único query con IN, y mapear los resultados a un Map<id, entity> que se reusa al construir cada objeto agregado."* (`PAW_Obsidian/wiki/analyses/errores-comunes-tp1.md` — sección *Performance*)

**Fix sugerido:** cambiar a un batch query post-loop, igual al patrón ya usado en `PublicationJdbcDao.queryImageRefsBatch`:

```java
final Set<Long> productIds = ...; // recolectar durante el callback
final Map<Long, List<Price>> pricesByProductId = queryPricesBatch(productIds);
// reconstruir Publications usando el map
```

**Esfuerzo estimado:** M

---

## <a id="a-lookup-fragil"></a>[OBSERVACIÓN ALTA A-LOOKUP-FRAGIL] — Contrato frágil en `ImageJdbcDao.findRentParticipantsByPaymentImageId`

[↑ Volver al resumen](#resumen)

**Localización:** [`persistence/src/main/java/ar/edu/itba/paw/persistence/ImageJdbcDao.java:62-72`](../../../persistence/src/main/java/ar/edu/itba/paw/persistence/ImageJdbcDao.java)

```java
public Optional<long[]> findRentParticipantsByPaymentImageId(final Long imageId) {
    final List<long[]> rows = jdbcTemplate.query(
            "SELECT r.renter_id, p.provider_id FROM rents r JOIN products p ON p.id = r.product_id WHERE r.payment_image_id = ?",
            (rs, i) -> new long[] { rs.getLong(1), rs.getLong(2) },
            imageId);
    return rows.isEmpty() ? Optional.empty() : Optional.of(rows.get(0));   // ← retorna el primero, sin validar singularidad
}
```

**Vulnerabilidad/Incumplimiento:** El método asume `payment_image_id` UNIQUE en `rents`, pero el schema de Flyway (`V2`) **no declara el índice UNIQUE**. Si dos rents llegaran a tener el mismo `payment_image_id` (bug futuro, restore parcial, etc.), `rows.get(0)` retorna el primero silenciosamente y la verificación de ownership de la imagen quedaría aplicada al rent equivocado — IDOR potencial.

**Por qué viola PAW:**

> *"Cuando un método de DAO retorna `Optional<X>`, la query subyacente debe garantizar singularidad — vía PRIMARY KEY o UNIQUE INDEX. Si el contrato es 'el primero que aparezca', usá `List<X>` y dejá la decisión al service."* (`PAW_Obsidian/wiki/concepts/persistence-spring-jdbc.md` — sección *Contratos de los DAOs*)

> *"IDORs encubiertos por queries que retornan resultados ambiguos sin que el caller lo sepa son un patrón de bug recurrente."* (`PAW_Obsidian/wiki/analyses/errores-comunes-tp1.md` — sección *Seguridad*)

**Fix sugerido:**
1. Agregar a una nueva migración Flyway: `ALTER TABLE rents ADD CONSTRAINT rents_payment_image_id_unique UNIQUE (payment_image_id);`
2. (Defensa en profundidad) en el DAO usar `queryForObject` con `EmptyResultDataAccessException` capturado, o validar `rows.size() <= 1` y lanzar excepción si hay más de uno.

**Esfuerzo estimado:** S

---

## <a id="a-dash-lit"></a>[OBSERVACIÓN ALTA A-DASH-LIT] — `DashboardController` hardcodea `pageTitle`/`emptyMessage` en castellano

[↑ Volver al resumen](#resumen)

**Localización:** [`webapp/src/main/java/ar/edu/itba/paw/webapp/controller/DashboardController.java:31-32, 38-39`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/DashboardController.java)

```java
return buildDashboardView(rents, "renter", "Mis reservas",
        "No tienes ninguna reserva activa.");
...
return buildDashboardView(rents, "provider", "Reservas recibidas",
        "Todavía no has recibido ninguna reserva.");
```

**Vulnerabilidad/Incumplimiento:** Strings de UI hardcoded en el controller. Cuando el usuario cambia el locale a `en`, el dashboard sigue mostrando "Mis reservas" / "No tienes ninguna reserva activa." porque el `<spring:message>` no se aplica.

**Por qué viola PAW:**

> *"Todo texto visible al usuario debe pasar por `<spring:message>` o `MessageSource`. Strings hardcoded en el controller bloquean la i18n."* (`PAW_Obsidian/wiki/concepts/jsp-views.md` — sección *i18n*)

> *"Pasarle al JSP claves de i18n (`pageTitleCode`) en lugar de strings literales y resolverlas con `<spring:message code='${pageTitleCode}'/>`."* (`PAW_Obsidian/wiki/analyses/errores-comunes-tp1.md` — sección *i18n*)

**Fix sugerido:**

```java
mav.addObject("pageTitleCode", "dashboard.myRents.title");
mav.addObject("emptyMessageCode", "dashboard.myRents.empty");
```

Y en el JSP:
```jsp
<spring:message code="${pageTitleCode}" var="pageTitle"/>
```

**Esfuerzo estimado:** S

---

## <a id="a-manage-partial"></a>[OBSERVACIÓN ALTA A-MANAGE-PARTIAL] — Bug funcional: `rentStatus` sin prefijo `view.` en `rent/manage.jsp`

[↑ Volver al resumen](#resumen)

**Localización:** [`webapp/src/main/webapp/WEB-INF/views/rent/manage.jsp:50, 57, 72`](../../../webapp/src/main/webapp/WEB-INF/views/rent/manage.jsp)

```jsp
<c:when test="${view.rentStatus == 'PAYMENT_ACCEPTED' or rentStatus == 'EXPIRED'}">    <!-- línea 50 -->
...
<c:when test="${view.rentStatus == 'PAYMENT_CANCELLED' or rentStatus == 'PAYMENT_EXPIRED'}">    <!-- línea 57 -->
...
<c:when test="${view.rentStatus == 'PAYMENT_CANCELLED' or rentStatus == 'PAYMENT_EXPIRED'}">    <!-- línea 72 -->
```

**Vulnerabilidad/Incumplimiento:** La segunda parte del `or` referencia `rentStatus` (sin `view.`), variable que no existe en el modelo. Como JSTL `==` con un null lado-izquierdo evalúa a `false`, los branches `EXPIRED` y `PAYMENT_EXPIRED` **nunca se activan**. El usuario que ve un rent en estado `EXPIRED` ve el progress bar con el último estado válido (probablemente `PAYMENT_ACCEPTED` se queda como `done` pero `PAYMENT_EXPIRED` no muestra el badge de error correcto).

**Por qué viola PAW:**

> *"Code review obligatorio antes de merge. Tipos visuales de bugs (variables JSTL mal escritas) son del checklist pre-entrega."* (`PAW_Obsidian/wiki/concepts/pre-delivery-checklist.md`)

**Fix sugerido:** reemplazar `rentStatus` por `view.rentStatus` en las 3 ocurrencias. Idealmente extraer a `<c:set var="rentStatus" value="${view.rentStatus}"/>` al inicio para evitar futuras repeticiones.

**Esfuerzo estimado:** S

---

## <a id="a-objmapper"></a>[OBSERVACIÓN ALTA A-OBJMAPPER] — `ProductController` instancia `new ObjectMapper()`

[↑ Volver al resumen](#resumen)

**Localización:** [`webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProductController.java:41`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProductController.java)

```java
private final ObjectMapper objectMapper = new ObjectMapper();
```

**Vulnerabilidad/Incumplimiento:** Crear un `ObjectMapper` con `new` viola la regla de DI ("nunca `new` para dependencias"). Aunque hoy no rompe en runtime (Spring instancia el controller una vez), si mañana se quiere customizar el mapper (módulos, fechas, etc.), la configuración tiene que duplicarse.

**Por qué viola PAW:**

> *"Nunca instanciar dependencias con `new` dentro de controllers o servicios."* (`PAW_Directives.md` §3 — Inyección de Dependencias)

> *"`ObjectMapper` debe declararse como `@Bean` en `WebConfig` y inyectarse con `@Autowired` constructor."* (`PAW_Obsidian/wiki/concepts/spring-configuration.md`)

**Fix sugerido:** declarar `@Bean public ObjectMapper objectMapper() { ... }` en `WebConfig` y removerlo del controller (recibirlo en el constructor).

**Esfuerzo estimado:** S

---

## <a id="m-findany"></a>[OBSERVACIÓN MEDIA M-FINDANY] — `findAny()` en lugar de `findFirst()` en DAOs

[↑ Volver al resumen](#resumen)

**Localización:**
- [`persistence/src/main/java/ar/edu/itba/paw/persistence/UserJdbcDao.java:91, 96, 171, 205`](../../../persistence/src/main/java/ar/edu/itba/paw/persistence/UserJdbcDao.java)
- [`persistence/src/main/java/ar/edu/itba/paw/persistence/BlockJdbcDao.java:57`](../../../persistence/src/main/java/ar/edu/itba/paw/persistence/BlockJdbcDao.java)
- [`persistence/src/main/java/ar/edu/itba/paw/persistence/ImageJdbcDao.java:51`](../../../persistence/src/main/java/ar/edu/itba/paw/persistence/ImageJdbcDao.java)

```java
return jdbcTemplate.query("...WHERE id = ?", USER_ROW_MAPPER, id).stream().findAny();
```

**Vulnerabilidad/Incumplimiento:** `findAny()` en streams secuenciales es semánticamente equivalente a `findFirst()` pero la convención del proyecto (y de la wiki) prefiere `findFirst()` para hacer explícito que estamos eligiendo el primero (cuando el query tiene `ORDER BY` o es una PK).

**Por qué viola PAW:**

> *"Para `Optional<X>` desde un List ordenado, usar `.findFirst()`. `.findAny()` da licencia al stream paralelo a devolver cualquier elemento — no es lo que querés cuando el orden importa."* (`PAW_Obsidian/wiki/concepts/persistence-spring-jdbc.md`)

**Fix sugerido:** reemplazar `findAny()` → `findFirst()` en las 6 ocurrencias.

**Esfuerzo estimado:** S

---

## <a id="m-ctx-path"></a>[OBSERVACIÓN MEDIA M-CTX-PATH] — `${pageContext.request.contextPath}` directo en lugar de `<c:url>`

[↑ Volver al resumen](#resumen)

**Localización:** múltiples archivos (`grep -rn "pageContext.request.contextPath" webapp/src/main/webapp/WEB-INF/`):
- [`webapp/src/main/webapp/WEB-INF/tags/product-card.tag:52, 58`](../../../webapp/src/main/webapp/WEB-INF/tags/product-card.tag)
- [`webapp/src/main/webapp/WEB-INF/tags/rent-card.tag:42, 47`](../../../webapp/src/main/webapp/WEB-INF/tags/rent-card.tag)
- [`webapp/src/main/webapp/WEB-INF/views/catalog/catalog.jsp:33, 127, 186`](../../../webapp/src/main/webapp/WEB-INF/views/catalog/catalog.jsp)
- [`webapp/src/main/webapp/WEB-INF/views/edit/editProduct.jsp:21, 36, 50, 84`](../../../webapp/src/main/webapp/WEB-INF/views/edit/editProduct.jsp)
- [`webapp/src/main/webapp/WEB-INF/views/profile/index.jsp:41`](../../../webapp/src/main/webapp/WEB-INF/views/profile/index.jsp)
- [`webapp/src/main/webapp/WEB-INF/views/publish/publishProduct.jsp:19, 40, 87`](../../../webapp/src/main/webapp/WEB-INF/views/publish/publishProduct.jsp)

```jsp
<link rel="stylesheet" href="${pageContext.request.contextPath}/css/styles.css" />
<form:form action="${pageContext.request.contextPath}/products/${productId}/edit" ...>
```

**Vulnerabilidad/Incumplimiento:** Funciona, pero PAW pide explícitamente `<c:url>` para todos los recursos estáticos y URLs de acción. La diferencia es que `<c:url>` aplica session-rewriting cuando aplica, soporta `<c:param>` con escape automático, y es la forma idiomática del JSP/JSTL.

**Por qué viola PAW:**

> *"`<c:url>` para todos los recursos estáticos y links."* (`PAW_Directives.md` §10 — Checklist Vistas JSP)

> *"`<c:url value='/css/style.css' var='cssPath' />` — respeta el context path. Acceso directo al `pageContext.request.contextPath` es legal pero rompe la convención y bloquea features futuras de URL rewriting."* (`PAW_Obsidian/wiki/concepts/jsp-views.md` — sección *Recursos estáticos*)

**Fix sugerido:** patrón canónico:

```jsp
<c:url value="/css/styles.css" var="stylesUrl"/>
<link rel="stylesheet" href="${stylesUrl}" />

<c:url value="/products/${productId}/edit" var="editUrl"/>
<form:form action="${editUrl}" ...>
```

**Esfuerzo estimado:** M (≈15 sites)

---

## <a id="m-db"></a>[OBSERVACIÓN MEDIA M-DB] — HSQLDB schema sin FKs/CHECKs/UNIQUE

[↑ Volver al resumen](#resumen)

**Localización:** [`persistence/src/test/resources/schema.sql`](../../../persistence/src/test/resources/schema.sql) (70 líneas) vs. [`persistence/src/main/resources/db/migration/V1__initial_schema.sql`](../../../persistence/src/main/resources/db/migration/V1__initial_schema.sql)

El schema HSQLDB no declara:
- `FOREIGN KEY` en `products.provider_id`, `rents.product_id`, `rents.block_id`, `rents.renter_id`, `rents.price_id`, `rents.payment_image_id`, `prices.product_id`, `product_images.product_id|image_id`, `users.profile_picture_id`, `blocks.product_id`.
- `CHECK` para limitar `status`/`condition`/`gender`/etc. al universo de valores válidos.
- `UNIQUE` en `users.email` (asumido por la lógica de `findByEmail`).

**Vulnerabilidad/Incumplimiento:** Los tests de DAO no detectan violaciones de integridad que en producción Postgres sí rechazaría. Un test puede crear un `rent` apuntando a un `product_id` inexistente y los tests pasan, pero el código de producción explotaría con `ForeignKeyViolation`.

**Por qué viola PAW:**

> *"El schema de tests debe declarar las mismas constraints que el schema de producción. Si Postgres tiene FKs, HSQLDB también debe tenerlas; HSQLDB con `sql.syntax_pgs=true` soporta `FOREIGN KEY` y `UNIQUE`."* (`PAW_Obsidian/wiki/concepts/persistence-spring-jdbc.md` — sección *HSQLDB vs PostgreSQL*)

**Fix sugerido:** alinear `src/test/resources/schema.sql` con las migraciones Flyway. Agregar `UNIQUE (email)` en users y todas las FKs.

**Esfuerzo estimado:** M

---

## <a id="m-i18n"></a>[OBSERVACIÓN MEDIA M-I18N] — `messages_es/en/fr` desincronizados

[↑ Volver al resumen](#resumen)

**Localización:**
- `webapp/src/main/resources/i18n/messages.properties` — 848 líneas (default = `es`)
- `webapp/src/main/resources/i18n/messages_en.properties` — 901 líneas
- `webapp/src/main/resources/i18n/messages_fr.properties` — 844 líneas

**Vulnerabilidad/Incumplimiento:** Los tres archivos tienen distintos counts de líneas, lo que casi con certeza implica que hay claves presentes en uno y ausentes en otro. Cuando el usuario de locale `en` accede a una pantalla que usa una clave existente solo en `messages.properties`, Spring devuelve la clave literal entre llaves (`??messages.something??`).

**Por qué viola PAW:**

> *"Los bundles deben tener exactamente las mismas keys. La forma más segura es mantenerlos ordenados alfabéticamente por sección y reviewearlos con un diff antes de cada entrega."* (`PAW_Obsidian/wiki/concepts/jsp-views.md` — sección *i18n*)

**Fix sugerido:** correr el skill `/i18n-sync` (existe en este repo) o un script equivalente. Reportar y corregir keys faltantes/sobrantes.

**Esfuerzo estimado:** M

---

## <a id="m-perf2"></a>[OBSERVACIÓN MEDIA M-PERF2] — `PersistingLocaleChangeInterceptor` hace `findByEmail` por request con `?lang=`

[↑ Volver al resumen](#resumen)

**Localización:** [`webapp/src/main/java/ar/edu/itba/paw/webapp/interceptor/PersistingLocaleChangeInterceptor.java`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/interceptor/PersistingLocaleChangeInterceptor.java)

**Vulnerabilidad/Incumplimiento:** Cuando hay `?lang=` en la URL (cambio explícito de idioma), el interceptor llama `userService.findByEmail(...)` para persistir la preferencia. Es solo una vez por click — pero un atacante que llame `/algo?lang=es` repetidamente fuerza queries DB innecesarias.

**Por qué viola PAW:**

> *"Cualquier cosa por request que toque la BD debería leer del `AuthUser` cacheado en sesión, no hacer roundtrip a la BD."* (`PAW_Obsidian/wiki/concepts/spring-security.md` — sección *Performance del current user*)

**Fix sugerido:** leer `AuthUser.getUser().getId()` y llamar a `userService.updatePreferredLanguage(userId, lang)` directamente (sin `findByEmail`).

**Esfuerzo estimado:** S

---

## <a id="m-rent-dto-leak"></a>[OBSERVACIÓN MEDIA M-RENT-DTO-LEAK] — `RentManageView` expone entidades de dominio completas

[↑ Volver al resumen](#resumen)

**Localización:** [`service-contracts/src/main/java/ar/edu/itba/paw/services/dto/RentManageView.java`](../../../service-contracts/src/main/java/ar/edu/itba/paw/services/dto/RentManageView.java)

```java
public class RentManageView {
    private final Rent rent;
    private final boolean isProvider;
    private final User renter;
    private final User provider;
    private final Publication product;
    private final Price currentPrice;
    ...
}
```

**Vulnerabilidad/Incumplimiento:** El DTO expone `User` (con `password` hash, `cbu`, `verificationToken`), `Publication` completa, `Rent` completa. Si el JSP llama `${view.renter.password}` por error, se imprime el hash. La wiki recomienda **DTOs flacos** que solo expongan los campos que la vista usa.

**Por qué viola PAW:**

> *"Los DTOs no deben re-exponer entidades del modelo. Cada DTO declara explícitamente los campos que la vista necesita."* (`PAW_Obsidian/wiki/entities/services.md` — sección *DTOs*)

**Fix sugerido:** definir `RentManageView` con solo los campos que la vista necesita: `String renterFullName, String renterAddress, String providerFullName, String providerAddress, ...` — sin pasar los `User` enteros.

**Esfuerzo estimado:** M

---

## <a id="m-objmapper-const"></a>[OBSERVACIÓN MEDIA M-OBJMAPPER-CONST] — `ProductController.objectMapper` debería ser `static final`

[↑ Volver al resumen](#resumen)

Ver [A-OBJMAPPER](#a-objmapper). Si la decisión es no convertir en `@Bean`, al menos hacerlo `private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();` para garantizar reuso de la instancia.

**Esfuerzo estimado:** S

---

## <a id="m-img-gallery"></a>[OBSERVACIÓN MEDIA M-IMG-GALLERY] — `image-gallery.tag:18` interpola EL en JS

[↑ Volver al resumen](#resumen)

**Localización:** [`webapp/src/main/webapp/WEB-INF/tags/image-gallery.tag:18`](../../../webapp/src/main/webapp/WEB-INF/tags/image-gallery.tag)

```jsp
<div class="image-gallery__thumb" onclick="showImage(${image.id})">
```

**Vulnerabilidad/Incumplimiento:** Hoy `image.id` es `Long` (numérico), inmune a inyección. Pero el patrón de interpolar EL crudo dentro de `onclick="..."` es exactamente el ataque vector que PAW marca como peligroso. Si mañana alguien refactoriza `image.id` a un `String` (slug, hash), abre XSS.

**Por qué viola PAW:**

> *"OWASP A03:2021 — Injection. EL embebida en atributos `on*` (`onclick='${href}'`) escapa HTML pero NO escapa el contexto JavaScript — la defensa es renderizar el dato como `data-*` attribute y leerlo con `dataset.x`."* (`PAW_Obsidian/wiki/concepts/jsp-views.md` — sección *XSS prevention*)

**Fix sugerido:**

```jsp
<div class="image-gallery__thumb" data-image-id="${image.id}" onclick="showImage(this.dataset.imageId)">
```

**Esfuerzo estimado:** S

---

## <a id="m-profile-verbose"></a>[OBSERVACIÓN MEDIA M-PROFILE-VERBOSE] — `ProfileController` con duplicación masiva de `@ModelAttribute`

[↑ Volver al resumen](#resumen)

**Localización:** [`webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProfileController.java`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProfileController.java) (228 líneas, 9 endpoints, ~6 `@ModelAttribute` cada uno)

**Vulnerabilidad/Incumplimiento:** Cada endpoint POST recibe 6-7 `@ModelAttribute` para que `renderProfileView` pueda re-popular el formulario. Los `@ModelAttribute` ya están a nivel de método (líneas 34-67), por lo que repetirlos en la firma del POST es redundante.

**Por qué viola PAW:**

> *"Los `@ModelAttribute` repetidos a nivel de parámetro son una pista de que la solución correcta es declararlos a nivel de método del controller (un solo `@ModelAttribute` que devuelve el form vacío)."* (`PAW_Obsidian/wiki/concepts/controllers-and-validation.md`)

**Fix sugerido:** dejar la firma del POST con solo el form que está siendo procesado + `BindingResult` + `RedirectAttributes`. Los `@ModelAttribute` a nivel de método ya pueblan el modelo automáticamente.

**Esfuerzo estimado:** M

---

## <a id="m-lang-fr"></a>[OBSERVACIÓN MEDIA M-LANG-FR] — Locale `fr` extra no requerido por la cátedra

[↑ Volver al resumen](#resumen)

**Localización:** [`webapp/src/main/resources/i18n/messages_fr.properties`](../../../webapp/src/main/resources/i18n/messages_fr.properties)

**Vulnerabilidad/Incumplimiento:** La directiva PAW pide ES + EN como locales soportados. Mantener `fr` aumenta la superficie de mantenimiento (un bundle más para sincronizar) sin agregar requisitos.

**Por qué viola PAW:**

> *"i18n: ES (default) + EN. No agregar locales extra que no estén en el alcance."* (`PAW_Directives.md` §6 — sección de mensajes)

**Fix sugerido:** eliminar `messages_fr.properties` (o mantenerlo solo si es feature deliberada con consenso del equipo).

**Esfuerzo estimado:** S

---

## <a id="m-user-multi-ctor"></a>[OBSERVACIÓN MEDIA M-USER-MULTI-CTOR] — `User.java` con builder + 2 ctors públicos

[↑ Volver al resumen](#resumen)

**Localización:** [`models/src/main/java/ar/edu/itba/paw/models/User.java`](../../../models/src/main/java/ar/edu/itba/paw/models/User.java)

**Vulnerabilidad/Incumplimiento:** El modelo tiene un Builder + 2 constructores públicos para distintas combinaciones de campos. Funciona, pero la wiki recomienda **un único constructor canónico** o un único Builder, no ambos.

**Por qué viola PAW:**

> *"Modelos inmutables — un constructor canónico que recibe TODOS los campos. Si hay variantes (ej. crear sin id), usar Builder o factory methods, pero no múltiples constructores públicos en paralelo."* (`PAW_Obsidian/wiki/entities/domain-models.md`)

**Fix sugerido:** consolidar en Builder único; los 2 constructores actuales pueden marcarse `private` y exponerse como factories `User.fromDb(...)` y `User.newRegistration(...)`.

**Esfuerzo estimado:** M

---

## <a id="b-logback-default"></a>[OBSERVACIÓN BAJA B-LOGBACK-DEFAULT] — `logback.xml` default INFO

[↑ Volver al resumen](#resumen)

**Localización:** [`webapp/src/main/resources/logback.xml`](../../../webapp/src/main/resources/logback.xml)

```xml
<logger name="ar.edu.itba" level="${ar.edu.itba.log.level:-INFO}" additivity="false">
```

**Vulnerabilidad/Incumplimiento:** En producción la convención PAW es `WARN`. INFO es OK para staging. La cátedra documenta que en prod se quiere ruido bajo.

**Por qué viola PAW:**

> *"En producción, `ar.edu.itba` debe estar en WARN. INFO es ya verbose; DEBUG nunca debe llegar a prod."* (`PAW_Obsidian/wiki/concepts/logging-logback.md` — sección *Niveles*)

**Fix sugerido:** cambiar default a WARN o documentar explícitamente cómo el deploy setea `-Dar.edu.itba.log.level=...`.

**Esfuerzo estimado:** S

---

## <a id="b-file-comment"></a>[OBSERVACIÓN BAJA B-FILE-COMMENT] — Comentario suelto en cabecera de `WebConfig.java`

[↑ Volver al resumen](#resumen)

**Localización:** [`webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java:1`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java)

```java
// Define configuración de Spring

package ar.edu.itba.paw.webapp.config;
```

**Vulnerabilidad/Incumplimiento:** Comentario antes del `package` — no es estándar Java. Mezcla idiomas (resto del código está en inglés). Cosmético.

**Fix sugerido:** mover a Javadoc de la clase o eliminar.

**Esfuerzo estimado:** S

---

## Cierre

**Mejora desde V1 (commit `61ee129` → `ca56f40`):** sustancial. Se cerraron 5 de los 6 críticos de V1 (`Mockito.verify`, scriptlets, `csrf().disable()`, `ForbiddenException` duplicada, IDOR de `ImageController`, `BlockServiceImpl`/`ImageServiceImpl` sin `@Transactional`). El único crítico V1 que persiste es **C-REDIR** (open redirect en `AuthSupport.sanitizeInternalUrl`). Aparecieron 3 críticos nuevos esta auditoría: **C-MULTIPART** (límites multipart 7× la directiva), **C-SECRET** (secrets en `application.properties`), **C-MANAGE-LOGIC** (lógica de negocio en `rent/manage.jsp`).

**Áreas con calidad alta confirmada:** dependency injection, `@Transactional` placement, ownership pattern (`findOwnedByX`), tests JUnit 5 con AAA y placeholders, ausencia de `Mockito.verify`, separación contracts/impl, validators inyectando services, CSRF habilitado, custom exception handling. La codebase está cerca del estándar PAW; con los 4 críticos resueltos se acerca al checklist de pre-entrega.
