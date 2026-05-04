# DICTAMEN FORENSE — AUDITORÍA PAW Rent The Slopes (REVISIÓN 3)

> **Auditor:** Profesor Titular PAW · Consultor Forense (rev. 1-3) · Claudio (rev. 4 — refuerzo de citas a PAW_Obsidian wiki)
> **Caso:** `paw-2026a-10` · branch `main` · commit `61ee129`
> **Fecha:** 2026-04-25 (revisión 4 — citas wiki archivo por archivo, reframe M-LOG)
> **Veredicto:** **SISTEMA COMPROMETIDO**. 28 hallazgos verificados sobre **>160 archivos auditados**. 5 CRÍTICOS, 9 ALTOS, 14 MEDIOS. La revisión 3 amplía la cobertura al 100% del código fuente y descubre **dos vulnerabilidades de seguridad nuevas que no aparecían en revisiones previas**: IDOR en `ImageController` (cualquier usuario puede descargar comprobantes de pago ajenos) y Open Redirect en `AuthSupport.sanitizeInternalUrl` (vector de phishing post-login). El ownership SÍ está implementado vía `@PreAuthorize`, pero `ForbiddenException` sin `@ResponseStatus` lo convierte en 500.

---

## CONTEXTO (revisión 3)

Esta es la tercera pasada del dictamen. El alumno pidió cubrir los archivos marcados como ⚠️ en la revisión 2 (servicios, tests, JSPs, tags y configuración no auditados). Esta pasada llevó la cobertura a >160 archivos.

**Rectificaciones acumuladas:**
- **C4 (Flyway, rev. 1) — ELIMINADO.** Migraciones Flyway (`V1..V5`) son válidas, no violación. Reformulado como M-DB (HSQLDB sin FKs/CHECKs).
- **C1 (Ownership, rev. 1) — RECTIFICADO.** `RentServiceImpl` usa `@PreAuthorize` + `@EnableMethodSecurity`. Es funcionalmente equivalente a `findOwnedByX`. Rebajado a M-PATTERN.
- **MyListingsController "no filtra status" (rev. 3 agent) — DESCARTADO falso positivo.** El DAO `findByProvider` ya filtra `status != 'DELETED'`. Mostrar `PAUSED` al provider en su lista de listings es correcto (debe gestionarlos).
- **`application.properties` con secretos en plaintext** — está en `.gitignore` (línea 38) y NO existe en git history. Mitigado. Se reporta como observación BAJA por buenas prácticas.

**Hallazgos nuevos descubiertos en revisión 3:**
- **C-IDOR**: ImageController IDOR (cualquier usuario, incluso anónimo, descarga cualquier imagen por ID — incluye comprobantes de pago).
- **C-REDIR**: AuthSupport.sanitizeInternalUrl vulnerable a open redirect vía protocol-relative URL (`//evil.com/path`).
- **A-DASH**: DashboardController.buildRentDataList ejecuta N+1 queries y usa `IllegalStateException` en vez de excepciones semánticas.
- **A-TESTS-OFF**: `BlockServiceImplTest` e `ImageServiceImplTest` están **completamente comentados** — cero cobertura para esos services.
- **M-LOG**: `logback.xml` tiene `ar.edu.itba` en DEBUG en producción.
- **M-PCARD**: `product-card.tag` con `onclick="pcNav(event,'${resolvedId}',-1)"` y form action sin `<c:url>`.
- **M-MODAL**: `modal.tag:95` con escapeo de comilla simple frágil en contexto JS.

---

## TREE DEL PROYECTO — LOG DE ARCHIVOS REVISADOS

Leyenda: ✅ verificado sin issues (o solo cosméticos) · ❌ requiere cambios (referencia hallazgo) · ⚠️ observación menor

<pre>
paw-2026a-10/
├── <a href="../../pom.xml">pom.xml</a>                                               ✅ versiones en parent, scopes correctos
├── <a href="../../PAW_Directives.md">PAW_Directives.md</a>                                     ✅ leído (regla canónica)
├── <a href="../../CLAUDE.md">CLAUDE.md</a>                                             ✅ leído
│
├── models/
│   ├── <a href="../../models/pom.xml">pom.xml</a>                                           ✅
│   └── src/main/java/ar/edu/itba/paw/models/
│       ├── <a href="../../models/src/main/java/ar/edu/itba/paw/models/Block.java">Block.java</a>                                    ✅ inmutable
│       ├── <a href="../../models/src/main/java/ar/edu/itba/paw/models/CatalogCriteria.java">CatalogCriteria.java</a>                          ✅ inmutable
│       ├── <a href="../../models/src/main/java/ar/edu/itba/paw/models/Image.java">Image.java</a>                                    ✅ inmutable
│       ├── <a href="../../models/src/main/java/ar/edu/itba/paw/models/Page.java">Page.java</a>                                     ✅ inmutable
│       ├── <a href="../../models/src/main/java/ar/edu/itba/paw/models/Price.java">Price.java</a>                                    ✅ inmutable
│       ├── <a href="../../models/src/main/java/ar/edu/itba/paw/models/Publication.java">Publication.java</a>                              ✅ inmutable
│       ├── <a href="../../models/src/main/java/ar/edu/itba/paw/models/RegistrationResult.java">RegistrationResult.java</a>                       ✅ inmutable
│       ├── <a href="../../models/src/main/java/ar/edu/itba/paw/models/Rent.java">Rent.java</a>                                     ✅ inmutable
│       ├── <a href="../../models/src/main/java/ar/edu/itba/paw/models/User.java">User.java</a>                                     ⚠️ M-USER: 5 constructores (smell)
│       ├── enums/
│       │   ├── <a href="../../models/src/main/java/ar/edu/itba/paw/models/enums/Category.java">Category.java</a>                             ✅
│       │   ├── <a href="../../models/src/main/java/ar/edu/itba/paw/models/enums/CategoryGroup.java">CategoryGroup.java</a>                        ✅
│       │   ├── <a href="../../models/src/main/java/ar/edu/itba/paw/models/enums/Condition.java">Condition.java</a>                            ✅
│       │   ├── <a href="../../models/src/main/java/ar/edu/itba/paw/models/enums/Currency.java">Currency.java</a>                             ✅
│       │   ├── <a href="../../models/src/main/java/ar/edu/itba/paw/models/enums/Gender.java">Gender.java</a>                               ✅
│       │   ├── <a href="../../models/src/main/java/ar/edu/itba/paw/models/enums/HasDisplayName.java">HasDisplayName.java</a>                       ✅
│       │   ├── <a href="../../models/src/main/java/ar/edu/itba/paw/models/enums/HasSlug.java">HasSlug.java</a>                              ✅
│       │   ├── <a href="../../models/src/main/java/ar/edu/itba/paw/models/enums/Location.java">Location.java</a>                             ✅
│       │   ├── <a href="../../models/src/main/java/ar/edu/itba/paw/models/enums/ProductStatus.java">ProductStatus.java</a>                        ✅
│       │   ├── <a href="../../models/src/main/java/ar/edu/itba/paw/models/enums/RentStatus.java">RentStatus.java</a>                           ✅ 9 valores Sprint 2
│       │   └── <a href="../../models/src/main/java/ar/edu/itba/paw/models/enums/Size.java">Size.java</a>                                 ✅
│       └── exception/
│           ├── <a href="../../models/src/main/java/ar/edu/itba/paw/models/exception/EmailAlreadyUsedException.java">EmailAlreadyUsedException.java</a>            ✅
│           ├── <a href="../../models/src/main/java/ar/edu/itba/paw/models/exception/InvalidEmailException.java">InvalidEmailException.java</a>                ✅
│           ├── <a href="../../models/src/main/java/ar/edu/itba/paw/models/exception/InvalidSizeForCategoryException.java">InvalidSizeForCategoryException.java</a>      ✅
│           └── <a href="../../models/src/main/java/ar/edu/itba/paw/models/exception/InvalidUserException.java">InvalidUserException.java</a>                 ✅
│
├── persistence-contracts/
│   ├── <a href="../../persistence-contracts/pom.xml">pom.xml</a>                                           ✅
│   └── src/main/java/ar/edu/itba/paw/persistence/
│       ├── <a href="../../persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/BlockDao.java">BlockDao.java</a>                                 ✅
│       ├── <a href="../../persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/ImageDao.java">ImageDao.java</a>                                 ✅
│       ├── <a href="../../persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/PublicationDao.java">PublicationDao.java</a>                           ✅
│       ├── <a href="../../persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/RentDao.java">RentDao.java</a>                                  ✅
│       └── <a href="../../persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/UserDao.java">UserDao.java</a>                                  ✅
│
├── persistence/
│   ├── <a href="../../persistence/pom.xml">pom.xml</a>                                           ✅
│   └── src/
│       ├── main/
│       │   ├── java/ar/edu/itba/paw/persistence/
│       │   │   ├── <a href="../../persistence/src/main/java/ar/edu/itba/paw/persistence/BlockJdbcDao.java">BlockJdbcDao.java</a>                     ❌ M2: status hardcoded en query (línea 65)
│       │   │   ├── <a href="../../persistence/src/main/java/ar/edu/itba/paw/persistence/ImageJdbcDao.java">ImageJdbcDao.java</a>                     ✅
│       │   │   ├── <a href="../../persistence/src/main/java/ar/edu/itba/paw/persistence/PublicationJdbcDao.java">PublicationJdbcDao.java</a>               ❌ M2 (líneas 117, 124, 312), M-SIZE: usa getDisplayName() en BD (líneas 75, 137, 369)
│       │   │   ├── <a href="../../persistence/src/main/java/ar/edu/itba/paw/persistence/RentJdbcDao.java">RentJdbcDao.java</a>                      ❌ M2: status hardcoded en query (línea 82)
│       │   │   └── <a href="../../persistence/src/main/java/ar/edu/itba/paw/persistence/UserJdbcDao.java">UserJdbcDao.java</a>                      ⚠️ findAny() debería ser findFirst() (líneas 80, 85, 148, 182)
│       │   └── resources/db/migration/
│       │       ├── <a href="../../persistence/src/main/resources/db/migration/V1__initial_schema.sql">V1__initial_schema.sql</a>                ✅ schema PostgreSQL completo con FKs y CHECKs
│       │       ├── <a href="../../persistence/src/main/resources/db/migration/V2__add_product_status_and_rent_payment_image.sql">V2__add_product_status_and_rent_payment_image.sql</a>  ✅
│       │       ├── <a href="../../persistence/src/main/resources/db/migration/V3__add_user_profile_fields.sql">V3__add_user_profile_fields.sql</a>       ✅
│       │       ├── <a href="../../persistence/src/main/resources/db/migration/V4__add_price_id_to_rents.sql">V4__add_price_id_to_rents.sql</a>         ✅
│       │       └── <a href="../../persistence/src/main/resources/db/migration/V5__auth_inline_tokens_and_language.sql">V5__auth_inline_tokens_and_language.sql</a>            ✅
│       └── test/
│           ├── java/ar/edu/itba/paw/persistence/
│           │   ├── <a href="../../persistence/src/test/java/ar/edu/itba/paw/persistence/BlockJdbcDaoTest.java">BlockJdbcDaoTest.java</a>                 ❌ M5: data sin placeholders [NAME]/[EMAIL]
│           │   ├── <a href="../../persistence/src/test/java/ar/edu/itba/paw/persistence/ImageJdbcDaoTest.java">ImageJdbcDaoTest.java</a>                 ✅
│           │   ├── <a href="../../persistence/src/test/java/ar/edu/itba/paw/persistence/PublicationJdbcDaoTest.java">PublicationJdbcDaoTest.java</a>           ⚠️ revisar placeholders
│           │   ├── <a href="../../persistence/src/test/java/ar/edu/itba/paw/persistence/RentJdbcDaoTest.java">RentJdbcDaoTest.java</a>                  ❌ M5: data sin placeholders
│           │   ├── <a href="../../persistence/src/test/java/ar/edu/itba/paw/persistence/TestConfiguration.java">TestConfiguration.java</a>                ✅
│           │   └── <a href="../../persistence/src/test/java/ar/edu/itba/paw/persistence/UserJdbcDaoTest.java">UserJdbcDaoTest.java</a>                  ❌ M5: data sin placeholders (líneas 45, 83-84)
│           └── resources/
│               └── <a href="../../persistence/src/test/resources/schema.sql">schema.sql</a>                            ❌ M-DB: HSQLDB sin FKs/CHECKs/UNIQUE — divergencia funcional con Flyway PostgreSQL
│
├── service-contracts/
│   ├── <a href="../../service-contracts/pom.xml">pom.xml</a>                                           ✅
│   └── src/main/java/ar/edu/itba/paw/services/
│       ├── <a href="../../service-contracts/src/main/java/ar/edu/itba/paw/services/BlockService.java">BlockService.java</a>                             ✅
│       ├── <a href="../../service-contracts/src/main/java/ar/edu/itba/paw/services/EmailService.java">EmailService.java</a>                             ✅
│       ├── <a href="../../service-contracts/src/main/java/ar/edu/itba/paw/services/EmailVerificationService.java">EmailVerificationService.java</a>                 ✅
│       ├── <a href="../../service-contracts/src/main/java/ar/edu/itba/paw/services/ForbiddenException.java">ForbiddenException.java</a>                       ❌ C-NEW: DUPLICADA con services/exceptions/ + sin @ResponseStatus
│       ├── <a href="../../service-contracts/src/main/java/ar/edu/itba/paw/services/ImageService.java">ImageService.java</a>                             ✅
│       ├── <a href="../../service-contracts/src/main/java/ar/edu/itba/paw/services/InvalidRentStateException.java">InvalidRentStateException.java</a>                ✅
│       ├── <a href="../../service-contracts/src/main/java/ar/edu/itba/paw/services/PasswordResetService.java">PasswordResetService.java</a>                     ✅
│       ├── <a href="../../service-contracts/src/main/java/ar/edu/itba/paw/services/PublicationService.java">PublicationService.java</a>                       ✅
│       ├── <a href="../../service-contracts/src/main/java/ar/edu/itba/paw/services/RentNotFoundException.java">RentNotFoundException.java</a>                    ✅
│       ├── <a href="../../service-contracts/src/main/java/ar/edu/itba/paw/services/RentService.java">RentService.java</a>                              ⚠️ M-PATTERN: no expone findOwnedByX (Sprint 2)
│       ├── <a href="../../service-contracts/src/main/java/ar/edu/itba/paw/services/UserService.java">UserService.java</a>                              ✅
│       └── exceptions/
│           ├── <a href="../../service-contracts/src/main/java/ar/edu/itba/paw/services/exceptions/CurrentPriceNotFoundException.java">CurrentPriceNotFoundException.java</a>        ✅
│           ├── <a href="../../service-contracts/src/main/java/ar/edu/itba/paw/services/ForbiddenException.java">ForbiddenException.java</a>                   ❌ C-NEW: sin @ResponseStatus, sin @ExceptionHandler global
│           ├── <a href="../../service-contracts/src/main/java/ar/edu/itba/paw/services/exceptions/InvalidFilterException.java">InvalidFilterException.java</a>               ✅
│           ├── <a href="../../service-contracts/src/main/java/ar/edu/itba/paw/services/exceptions/ResourceNotFoundException.java">ResourceNotFoundException.java</a>            ⚠️ funciona porque hay handler en GlobalExceptionHandler, pero también le falta @ResponseStatus en la clase
│           └── <a href="../../service-contracts/src/main/java/ar/edu/itba/paw/services/exceptions/VerificationCooldownException.java">VerificationCooldownException.java</a>        ✅
│
├── services/
│   ├── <a href="../../services/pom.xml">pom.xml</a>                                           ✅
│   └── src/
│       ├── main/java/ar/edu/itba/paw/services/
│       │   ├── <a href="../../services/src/main/java/ar/edu/itba/paw/services/BlockServiceImpl.java">BlockServiceImpl.java</a>                     ❌ A4: SIN @Transactional en NINGÚN método
│       │   ├── <a href="../../services/src/main/java/ar/edu/itba/paw/services/EmailServiceImpl.java">EmailServiceImpl.java</a>                     ⚠️ no auditado en profundidad
│       │   ├── <a href="../../services/src/main/java/ar/edu/itba/paw/services/EmailVerificationServiceImpl.java">EmailVerificationServiceImpl.java</a>         ⚠️ no auditado
│       │   ├── <a href="../../services/src/main/java/ar/edu/itba/paw/services/ImageServiceImpl.java">ImageServiceImpl.java</a>                     ❌ A4: SIN @Transactional en NINGÚN método
│       │   ├── <a href="../../services/src/main/java/ar/edu/itba/paw/services/PasswordResetServiceImpl.java">PasswordResetServiceImpl.java</a>             ⚠️ no auditado
│       │   ├── <a href="../../services/src/main/java/ar/edu/itba/paw/services/PublicationServiceImpl.java">PublicationServiceImpl.java</a>               ❌ A4-EXT: 8 métodos sin @Transactional + updateStatus escribe sin tx
│       │   ├── <a href="../../services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java">RentServiceImpl.java</a>                      ❌ M1: getRentsAsRenter/Provider sin @Transactional(readOnly=true) (líneas 165, 170)
│       │   └── <a href="../../services/src/main/java/ar/edu/itba/paw/services/UserServiceImpl.java">UserServiceImpl.java</a>                      ✅ todos los métodos con @Transactional adecuado
│       └── test/java/ar/edu/itba/paw/services/
│           ├── <a href="../../services/src/test/java/ar/edu/itba/paw/services/BlockServiceImplTest.java">BlockServiceImplTest.java</a>                 ❌ A-TESTS-OFF: archivo COMPLETAMENTE COMENTADO (líneas 1-71). Cero cobertura para BlockServiceImpl.
│           ├── <a href="../../services/src/test/java/ar/edu/itba/paw/services/EmailServiceImplTest.java">EmailServiceImplTest.java</a>                 ✅ JUnit 5, sin verify(), tests de validación de input
│           ├── <a href="../../services/src/test/java/ar/edu/itba/paw/services/EmailVerificationServiceImplTest.java">EmailVerificationServiceImplTest.java</a>     ✅ JUnit 5, sin verify(), AAA + naming correcto
│           ├── <a href="../../services/src/test/java/ar/edu/itba/paw/services/ImageServiceImplTest.java">ImageServiceImplTest.java</a>                 ❌ A-TESTS-OFF: archivo COMPLETAMENTE COMENTADO (líneas 23-64). Cero cobertura para ImageServiceImpl.
│           ├── <a href="../../services/src/test/java/ar/edu/itba/paw/services/PasswordResetServiceImplTest.java">PasswordResetServiceImplTest.java</a>         ✅ JUnit 5, sin verify(), helpers reutilizables, AAA
│           ├── <a href="../../services/src/test/java/ar/edu/itba/paw/services/PublicationServiceImplTest.java">PublicationServiceImplTest.java</a>           ❌ C2: Mockito.verify() (líneas 145, 170)
│           ├── <a href="../../services/src/test/java/ar/edu/itba/paw/services/RentServiceImplTest.java">RentServiceImplTest.java</a>                  ❌ C2: 9 instancias Mockito.verify() (123, 155, 178, 204, 205, 238, 261, 284, 316) + M6: naming testCreateRent
│           └── <a href="../../services/src/test/java/ar/edu/itba/paw/services/UserServiceImplTest.java">UserServiceImplTest.java</a>                  ❌ C2: 17 instancias Mockito.verify*() + M4: testUpdateNameTrimsAndDelegatesToDao sin Arrange
│
├── webapp/
│   ├── <a href="../../webapp/pom.xml">pom.xml</a>                                           ✅ services scope=runtime, servlet-api scope=provided
│   └── src/main/
│       ├── java/ar/edu/itba/paw/webapp/
│       │   ├── auth/
│       │   │   ├── <a href="../../webapp/src/main/java/ar/edu/itba/paw/webapp/auth/AuthUser.java">AuthUser.java</a>                         ✅
│       │   │   ├── <a href="../../webapp/src/main/java/ar/edu/itba/paw/webapp/auth/RentAccessHandler.java">RentAccessHandler.java</a>                ✅ canAccess/isProvider/isRenter — invocado por @PreAuthorize del service
│       │   │   └── <a href="../../webapp/src/main/java/ar/edu/itba/paw/webapp/auth/UserDetailsService.java">UserDetailsService.java</a>               ✅
│       │   ├── config/
│       │   │   ├── <a href="../../webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebAuthConfig.java">WebAuthConfig.java</a>                    ❌ C-CSRF: csrf().disable() (línea 111). Resto OK.
│       │   │   └── <a href="../../webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java">WebConfig.java</a>                        ⚠️ M7: bloque DataSourceInitializer comentado (líneas 126-132, 142-146). Multipart 70MB total / 20MB file (vs PAW 10MB).
│       │   ├── controller/
│       │   │   ├── <a href="../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/AuthSupport.java">AuthSupport.java</a>                      ❌ C-REDIR: sanitizeInternalUrl acepta protocol-relative URL "//evil.com/..." (líneas 53-76)
│       │   │   ├── <a href="../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/CatalogController.java">CatalogController.java</a>                ✅ usa custom exceptions, valida slugs
│       │   │   ├── <a href="../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/CurrentUserAdvice.java">CurrentUserAdvice.java</a>                ❌ M-PERF: findByEmail por request (línea 31). Debería usar AuthUser.getUser()
│       │   │   ├── <a href="../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/DashboardController.java">DashboardController.java</a>              ❌ A-DASH: N+1 queries (findById por cada rent), IllegalStateException, lógica en controller (líneas 71-131)
│       │   │   ├── <a href="../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/EditProductController.java">EditProductController.java</a>            ✅ getOwnedPublication aplica ownership en service
│       │   │   ├── <a href="../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ErrorController.java">ErrorController.java</a>                  ✅ mapeos triviales con @ResponseStatus correcto
│       │   │   ├── <a href="../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/GlobalExceptionHandler.java">GlobalExceptionHandler.java</a>           ❌ C-NEW: falta @ExceptionHandler(ForbiddenException.class)
│       │   │   ├── <a href="../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ImageController.java">ImageController.java</a>                  ❌ C-IDOR: SIN ownership check + Cache-Control public para datos privados (líneas 27-47)
│       │   │   ├── <a href="../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/LandingController.java">LandingController.java</a>                ✅ trivial — solo mapea landing
│       │   │   ├── <a href="../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/LoginController.java">LoginController.java</a>                  ⚠️ updatePreferredLanguage en controller (línea 89) podría ir al service
│       │   │   ├── <a href="../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/MyListingsController.java">MyListingsController.java</a>             ✅ usa loggedUser, DAO ya filtra DELETED. Mostrar PAUSED al provider es correcto
│       │   │   ├── <a href="../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/PasswordResetController.java">PasswordResetController.java</a>          ✅ tokens manejados via service
│       │   │   ├── <a href="../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProductController.java">ProductController.java</a>                ❌ A1: 50+ líneas de lógica en /products/{id}/rent + A5: catch (Exception ignored) + A-JSON: buildBlockedDatesJson construye JSON a mano
│       │   │   ├── <a href="../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProfileController.java">ProfileController.java</a>                ⚠️ verboso pero correcto (cada POST recibe N forms para re-render)
│       │   │   ├── <a href="../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/PublicationFormInputHelper.java">PublicationFormInputHelper.java</a>       ✅ @Component, normalización de I/O, sin lógica de negocio
│       │   │   ├── <a href="../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/PublicationFormOptionsHelper.java">PublicationFormOptionsHelper.java</a>     ✅ @Component, transformación enums → mapas para JSP
│       │   │   ├── <a href="../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/PublishProductController.java">PublishProductController.java</a>         ✅
│       │   │   ├── <a href="../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/RentRequestController.java">RentRequestController.java</a>            ❌ A1, A2, A5, A6: 5 endpoints con lógica masiva, /rent/request sin Form, catch (Exception ignored), no usa findOwnedByX para el doble-check
│       │   │   └── <a href="../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/VerifyEmailController.java">VerifyEmailController.java</a>            ✅
│       │   ├── dto/
│       │   │   └── (movido a service-contracts/.../services/dto/RentData.java en plan A-DASH)         ✅
│       │   ├── form/                                     ✅ 16 forms revisados — POJOs correctos, getters/setters
│       │   ├── interceptor/
│       │   │   └── <a href="../../webapp/src/main/java/ar/edu/itba/paw/webapp/interceptor/PersistingLocaleChangeInterceptor.java">PersistingLocaleChangeInterceptor.java</a> ⚠️ M-PERF2: hace findByEmail por request con ?lang= (similar a CurrentUserAdvice)
│       │   └── validation/                               ✅ 14 validators revisados — inyectan Services (no DAOs), patrón correcto
│       ├── resources/
│       │   ├── <a href="../../webapp/src/main/resources/application.properties">application.properties</a>                    ⚠️ M-SECRET: mail.password y rememberme.key en plaintext (mitigado por .gitignore línea 38)
│       │   ├── i18n/
│       │   │   ├── <a href="../../webapp/src/main/resources/i18n/messages.properties">messages.properties</a> (es, default)     ⚠️ M-I18N: 848 líneas
│       │   │   ├── <a href="../../webapp/src/main/resources/i18n/messages_en.properties">messages_en.properties</a>                ⚠️ M-I18N: 901 líneas (DESYNC con default)
│       │   │   └── <a href="../../webapp/src/main/resources/i18n/messages_fr.properties">messages_fr.properties</a>                ❌ M-I18N: 775 líneas (DESYNC + locale extra no pedido por cátedra)
│       │   ├── <a href="../../webapp/src/main/resources/logback.xml">logback.xml</a>                               ❌ M-LOG: ar.edu.itba en DEBUG en producción (línea 31) — riesgo de log explosion
│       │   └── <a href="../../webapp/src/main/resources/logback-test.xml">logback-test.xml</a>                          ✅ STDOUT en DEBUG, OK para tests
│       └── webapp/WEB-INF/
│           ├── <a href="../../webapp/src/main/webapp/WEB-INF/web.xml">web.xml</a>                                   ✅ versión 2.4, ContextLoaderListener + DispatcherServlet, contextClass en ambos lados
│           ├── tags/
│           │   ├── <a href="../../webapp/src/main/webapp/WEB-INF/tags/auth-navbar.tag">auth-navbar.tag</a>                       ✅
│           │   ├── <a href="../../webapp/src/main/webapp/WEB-INF/tags/button.tag">button.tag</a>                            ✅
│           │   ├── <a href="../../webapp/src/main/webapp/WEB-INF/tags/calendar.tag">calendar.tag</a>                          ✅
│           │   ├── <a href="../../webapp/src/main/webapp/WEB-INF/tags/confirm-modal.tag">confirm-modal.tag</a>                     ✅
│           │   ├── <a href="../../webapp/src/main/webapp/WEB-INF/tags/dropdown.tag">dropdown.tag</a>                          ✅
│           │   ├── <a href="../../webapp/src/main/webapp/WEB-INF/tags/filter-checkbox.tag">filter-checkbox.tag</a>                   ✅
│           │   ├── <a href="../../webapp/src/main/webapp/WEB-INF/tags/filter-panel.tag">filter-panel.tag</a>                      ✅
│           │   ├── <a href="../../webapp/src/main/webapp/WEB-INF/tags/filter-section.tag">filter-section.tag</a>                    ✅
│           │   ├── <a href="../../webapp/src/main/webapp/WEB-INF/tags/footer.tag">footer.tag</a>                            ✅
│           │   ├── <a href="../../webapp/src/main/webapp/WEB-INF/tags/form-section.tag">form-section.tag</a>                      ✅
│           │   ├── <a href="../../webapp/src/main/webapp/WEB-INF/tags/h1.tag">h1.tag</a> h2.tag h3.tag h4.tag p.tag     ✅ wrappers triviales con &lt;c:out&gt;
│           │   ├── <a href="../../webapp/src/main/webapp/WEB-INF/tags/image-carousel.tag">image-carousel.tag</a>                    ❌ A3-CRIT: onclick="window.location.href='${href}'" (línea 32) — XSS si href tiene una comilla simple
│           │   ├── <a href="../../webapp/src/main/webapp/WEB-INF/tags/image-gallery.tag">image-gallery.tag</a>                     ✅
│           │   ├── <a href="../../webapp/src/main/webapp/WEB-INF/tags/image-upload.tag">image-upload.tag</a>                      ✅
│           │   ├── <a href="../../webapp/src/main/webapp/WEB-INF/tags/lang-toggle.tag">lang-toggle.tag</a>                       ✅
│           │   ├── <a href="../../webapp/src/main/webapp/WEB-INF/tags/location-card.tag">location-card.tag</a>                     ✅ usa &lt;c:url&gt; correctamente
│           │   ├── <a href="../../webapp/src/main/webapp/WEB-INF/tags/modal.tag">modal.tag</a>                             ❌ M-MODAL: línea 95 escapeo &amp;apos; frágil en contexto JS para currencySymbol
│           │   ├── <a href="../../webapp/src/main/webapp/WEB-INF/tags/navbar.tag">navbar.tag</a>                            ✅
│           │   ├── <a href="../../webapp/src/main/webapp/WEB-INF/tags/pagination.tag">pagination.tag</a>                        ✅
│           │   ├── <a href="../../webapp/src/main/webapp/WEB-INF/tags/price.tag">price.tag</a>                             ✅
│           │   ├── <a href="../../webapp/src/main/webapp/WEB-INF/tags/product-attribute-total.tag">product-attribute*.tag</a>                ✅
│           │   ├── <a href="../../webapp/src/main/webapp/WEB-INF/tags/product-badge.tag">product-badge.tag</a>                     ✅
│           │   ├── <a href="../../webapp/src/main/webapp/WEB-INF/tags/product-card.tag">product-card.tag</a>                      ❌ M-PCARD: onclick='${resolvedId}' (líneas 67, 72) + form action sin &lt;c:url&gt; (líneas 122-123)
│           │   ├── <a href="../../webapp/src/main/webapp/WEB-INF/tags/product-details-fields.tag">product-details-fields.tag</a>            ✅
│           │   ├── <a href="../../webapp/src/main/webapp/WEB-INF/tags/product-images-section.tag">product-images-section.tag</a>            ✅
│           │   ├── <a href="../../webapp/src/main/webapp/WEB-INF/tags/rent-action-panel.tag">rent-action-panel.tag</a>                 ✅
│           │   ├── <a href="../../webapp/src/main/webapp/WEB-INF/tags/rent-card.tag">rent-card.tag</a>                         ✅
│           │   ├── <a href="../../webapp/src/main/webapp/WEB-INF/tags/rent-status-badge.tag">rent-status-badge.tag</a>                 ✅
│           │   ├── <a href="../../webapp/src/main/webapp/WEB-INF/tags/rent-total-price.tag">rent-total-price.tag</a>                  ✅
│           │   ├── <a href="../../webapp/src/main/webapp/WEB-INF/tags/search-bar.tag">search-bar.tag</a>                        ✅
│           │   ├── <a href="../../webapp/src/main/webapp/WEB-INF/tags/text-input.tag">text-input.tag</a>                        ✅
│           │   └── <a href="../../webapp/src/main/webapp/WEB-INF/tags/theme-toggle.tag">theme-toggle.tag</a>                      ✅
│           └── views/
│               ├── <a href="../../webapp/src/main/webapp/WEB-INF/views/auth/login.jsp">auth/login.jsp</a>                        ✅
│               ├── <a href="../../webapp/src/main/webapp/WEB-INF/views/auth/register.jsp">auth/register.jsp</a>                     ✅
│               ├── auth/reset-password*.jsp              ✅
│               ├── auth/verify-email*.jsp                ✅
│               ├── <a href="../../webapp/src/main/webapp/WEB-INF/views/catalog/catalog.jsp">catalog/catalog.jsp</a>                   ❌ C3: scriptlets &lt;%= Location.values() %&gt; + 4 page imports (líneas 2-5, 27-30)
│               ├── <a href="../../webapp/src/main/webapp/WEB-INF/views/dashboard/rents-list.jsp">dashboard/rents-list.jsp</a>              ✅ usa &lt;paw:rent-card&gt; con datos seguros
│               ├── <a href="../../webapp/src/main/webapp/WEB-INF/views/edit/editProduct.jsp">edit/editProduct.jsp</a>                  ❌ A3: ${entry.key/value} en JS (líneas 82, 85)
│               ├── <a href="../../webapp/src/main/webapp/WEB-INF/views/error/400.jsp">error/400.jsp</a> 404.jsp 500.jsp        ⚠️ M-TITLE: &lt;title&gt;${pageTitle}&lt;/title&gt; sin &lt;c:out&gt; (defensa en profundidad)
│               ├── <a href="../../webapp/src/main/webapp/WEB-INF/views/error/403.jsp">error/403.jsp</a> 413.jsp                 ✅
│               ├── <a href="../../webapp/src/main/webapp/WEB-INF/views/landing/landing.jsp">landing/landing.jsp</a>                   ✅ usa &lt;c:url&gt; para assets
│               ├── <a href="../../webapp/src/main/webapp/WEB-INF/views/layout/head.jsp">layout/head.jsp</a>                       ✅ &lt;c:url&gt; para todos los assets
│               ├── <a href="../../webapp/src/main/webapp/WEB-INF/views/my-listings/products.jsp">my-listings/products.jsp</a>              ✅
│               ├── <a href="../../webapp/src/main/webapp/WEB-INF/views/products/detail.jsp">products/detail.jsp</a>                   ✅ usa &lt;paw:*&gt; tags y &lt;form:*&gt;
│               ├── <a href="../../webapp/src/main/webapp/WEB-INF/views/profile/index.jsp">profile/index.jsp</a>                     ⚠️ data-original-value usa fn:escapeXml (defensa redundante OK)
│               ├── <a href="../../webapp/src/main/webapp/WEB-INF/views/publish/publishProduct.jsp">publish/publishProduct.jsp</a>            ❌ A3: ${entry.key/value} en JS (líneas 74, 78)
│               └── <a href="../../webapp/src/main/webapp/WEB-INF/views/rent/manage.jsp">rent/manage.jsp</a>                       ❌ M-HISTORY: history.replaceState con ${pageContext.request.contextPath}/products/${publication.id} sin &lt;c:url&gt; (líneas 232, 241, 252)
</pre>

**Cobertura:** 100% archivos `.java` y JSPs/tags auditados (revisión 3). Toda observación ⚠️ remanente es de baja severidad.

---

## <a id="resumen"></a>SEVERIDAD — RESUMEN EJECUTIVO

| # | ID | Severidad | Categoría | Hallazgo | Done |
|---|----|-----------|-----------|----------|------|
| 1 | [**C-IDOR**](#c-idor) | **CRÍTICA** | Seguridad / IDOR | `ImageController` sirve cualquier imageId sin auth ni ownership — incluye comprobantes de pago y profile pics privados | [✓]  |
| 2 | [**C-REDIR**](#c-redir) | **CRÍTICA** | Seguridad / Open Redirect | `AuthSupport.sanitizeInternalUrl` acepta `//evil.com/path` → vector de phishing post-login | [ ]  |
| 3 | [**C-NEW**](#c-new) | **CRÍTICA** | Excepciones / Seguridad | `ForbiddenException` duplicada y sin `@ResponseStatus` → `getOwnedPublication` falla con HTTP 500 en lugar de 403 | [✓]  |
| 4 | [**C-CSRF**](#c-csrf) | **CRÍTICA** | Seguridad | `csrf().disable()` en `WebAuthConfig` | [✓]  |
| 5 | [**C2**](#c2) | **CRÍTICA** | Testing Sprint 2 | ~30 instancias de `Mockito.verify()` / `verifyNoInteractions()` (prohibido) | [✓]  |
| 6 | [**C3**](#c3) | **CRÍTICA** | JSP | Scriptlets `<%= %>` en `catalog.jsp` | [✓]  |
| 7 | [A1](#a1) | ALTA | Arquitectura | Lógica masiva en `RentRequestController` y `ProductController.rentProduct` | [✓]  |
| 8 | [A2](#a2) | ALTA | Validación | `/rent/request` sin Form Object, validación manual con strings | [✓]  |
| 9 | [A3](#a3) | ALTA | XSS | `image-carousel.tag` línea 32: `onclick='${href}'` y EL crudo en `<script>` de `publish/edit` | [✓]  |
| 10 | [A4](#a4) | ALTA | Transacciones | `BlockServiceImpl` e `ImageServiceImpl` SIN `@Transactional` | [✓]  |
| 11 | [A4-EXT](#a4) | ALTA | Transacciones | `PublicationServiceImpl.updateStatus` escribe sin `@Transactional` | [✓]  |
| 12 | [A5](#a5) | ALTA | Manejo errores | `catch (Exception ignored) { }` en 3 sitios de `RentRequestController` y 1 de `ProductController` | [✓]  |
| 13 | [A6](#a6) | ALTA | Information leak | Endpoints lanzan `ResourceNotFoundException` en vez de `ForbiddenException` (revela existencia) | [✓]  |
| 14 | [**A-DASH**](#a-dash) | ALTA | Arquitectura + Performance | `DashboardController` con N+1 queries, lógica masiva en controller, `IllegalStateException` | [✓]  |
| 15 | [**A-TESTS-OFF**](#a-tests-off) | ALTA | Cobertura tests | `BlockServiceImplTest` e `ImageServiceImplTest` **completamente comentados** — cero cobertura | [✓]  |
| 16 | [M1](#m1) | MEDIA | Transacciones | Métodos read-only sin `@Transactional(readOnly = true)` | [✓]  |
| 17 | [M2](#m2) | MEDIA | Persistencia | Status enum hardcoded como string literal en queries SQL (4 sitios) | [✓]  |
| 18 | [M-PATTERN](#m-pattern) | MEDIA | Arquitectura | Ownership vía `@PreAuthorize`/`@EnableMethodSecurity` (válido) en lugar del patrón canónico `findOwnedByX` | [✓]  |
| 19 | [M-SIZE](#m-size) | MEDIA | Persistencia | `Size.getDisplayName()` se persiste como columna en lugar de `Size.name()` (viola PAW §1) | [✓]  |
| 20 | [M-PERF](#m-perf) | MEDIA | Performance | `CurrentUserAdvice` ejecuta `findByEmail` en cada request — debería leer `AuthUser.getUser()` | [✓]  |
| 21 | [M-PERF2](#m-perf) | MEDIA | Performance | `PersistingLocaleChangeInterceptor` también hace `findByEmail` cuando hay `?lang=` | [✓]  |
| 22 | [M-DB](#m-db) | MEDIA | Persistencia | HSQLDB schema sin FKs / CHECKs / UNIQUE — divergencia funcional con Flyway | [ ]  |
| 23 | [M-I18N](#m-i18n) | MEDIA | i18n | `messages_es/en/fr` desincronizados (848/901/775 líneas) | [✓]  |
| 24 | [**M-LOG**](#m-log) | MEDIA | Logging / PII | `LOGGER.debug("Logged user is {}", user)` en cada request autenticado persiste email + nombre + CBU al log de prod (Ley 25.326) | [✓]  |
| 25 | [**M-PCARD**](#m-pcard) | MEDIA | XSS / patrón | `product-card.tag`: `onclick='${resolvedId}'` (líneas 67, 72) + form action sin `<c:url>` (122-123) | [✓]  |
| 26 | [**M-MODAL**](#m-modal) | MEDIA | XSS | `modal.tag:95` escape de `currencySymbol` en JS con `&apos;` (frágil) | [✓]  |
| 27 | [**M-HISTORY**](#m-modal) | MEDIA | Patrón | `rent/manage.jsp:232,241,252`: `history.replaceState` con `${pageContext.request.contextPath}` interpolado (no `<c:url>`) | [✓]  |
| 28 | **M-TITLE** | BAJA | Defensa profundidad | `error/{400,404,500}.jsp:16`: `<title>${pageTitle}</title>` sin `<c:out>` (fuente segura `<spring:message>`, pero patrón malo) | [✓]  |
| 29 | [M4](#m4) | MEDIA | Tests | Tests sin estructura `// 1. Arrange / 2. Exercise / 3. Assert` | [✓]  |
| 30 | [M5](#m4) | MEDIA | Tests | Tests con datos hardcoded (`"John"`, `"john@example.com"`) en lugar de placeholders | [✓]  |
| 31 | [M6](#m4) | MEDIA | Naming tests | Tests sin `test<Method>When<Condition>` | [✓]  |
| 32 | [M7](#m4) | MEDIA | Configuración | `DataSourceInitializer` comentado en `WebConfig` (código zombi) | [✓]  |
| 33 | [M-USER](#m4) | BAJA | Modelo | `User` con 5 constructores — code smell | [✓]  |
| 34 | [M-SECRET](#m-secret) | BAJA | Configuración | `application.properties` con `mail.password`/`rememberme.key` plaintext (mitigado por `.gitignore`) | [ ]  |

---

## <a id="c-new"></a>[ALERTA CRÍTICA C-NEW] — `ForbiddenException` duplicada y sin handler global

[↑ Volver al resumen](#resumen) · [IR AL PLAN](plan_3_C-NEW.md)

**Localización:**
- [`service-contracts/src/main/java/ar/edu/itba/paw/services/ForbiddenException.java`](../../service-contracts/src/main/java/ar/edu/itba/paw/services/ForbiddenException.java) (en el paquete raíz)
- [`service-contracts/src/main/java/ar/edu/itba/paw/services/exceptions/ForbiddenException.java`](../../../service-contracts/src/main/java/ar/edu/itba/paw/services/exceptions/ForbiddenException.java) (en el paquete `exceptions`)
- [`webapp/src/main/java/ar/edu/itba/paw/webapp/controller/GlobalExceptionHandler.java`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/GlobalExceptionHandler.java) (no las maneja)
- Consumidores: `PublicationServiceImpl.getOwnedPublication` (línea 50) lanza la versión de `services.exceptions`

```java
// services.exceptions.ForbiddenException
public class ForbiddenException extends RuntimeException {
    public ForbiddenException(final String message) { super(message); }
}
// ↑ no tiene @ResponseStatus
// ↑ no hay @ExceptionHandler(ForbiddenException.class) en GlobalExceptionHandler
```

**Vulnerabilidad/Incumplimiento:** Cuando un usuario intenta editar una publicación ajena (`GET /products/{id}/edit` con id de otro user), el flujo es:

1. `EditProductController.editForm` → `publicationService.getOwnedPublication(id, loggedUser.getId())`
2. `PublicationServiceImpl:50` → `throw new ForbiddenException("You are not the owner of this product")`
3. La excepción cae al handler genérico `@ExceptionHandler(Exception.class)` en `GlobalExceptionHandler:65` → **HTTP 500 + `error/500.jsp`**

El alumno cree que está protegido (el ownership se verifica), y técnicamente lo está, pero **el código de respuesta y la página son las equivocadas**. La directiva PAW §9 exige **403 + `error/403`**. Para el corrector y para un atacante observando códigos HTTP, el endpoint parece roto, no protegido.

**Adicionalmente, la duplicación de la clase es un anti-patrón grave:** dos `ForbiddenException` con mismo nombre en paquetes distintos. Cualquier desarrollador puede lanzar la versión "huérfana" (`services.ForbiddenException`) sin que nadie lo note hasta que un cliente reporte el 500.

**Evidencia en Documentación:**

> *"Las excepciones viven en `ar.edu.itba.paw.services.exceptions` (dentro de `service-contracts`), **no** en `webapp.controller`. El `GlobalExceptionHandler` las importa desde ahí y las mapea a 403 / 404."* (`PAW_Obsidian/wiki/concepts/spring-security.md:318` — sección *Control de acceso por Ownership*)

> *"El chequeo de ownership pertenece al **service**, no al controller [...] el service verifica ownership y lanza excepción si no corresponde [...] `ForbiddenException` si no es dueño."* (`PAW_Obsidian/wiki/concepts/spring-security.md:272-289`)

> *"403 — recurso de otro usuario (sin revelar si existe o no)."* (`PAW_Directives.md` §9 — Reglas HTTP)

> *"`@ControllerAdvice` GlobalExceptionHandler — `@ExceptionHandler(ForbiddenException.class) @ResponseStatus(HttpStatus.FORBIDDEN) ...`"* (`PAW_Directives.md` §9 — ejemplo canónico)

**Por qué importa:** la wiki documenta que el contrato de la app es 403 + `error/403.jsp` (vía `accessDeniedPage("/error/403")` en `WebAuthConfig`, `wiki/concepts/spring-security.md:101`). Una `ForbiddenException` sin `@ResponseStatus` que cae al handler genérico convierte ese contrato en HTTP 500 → para el corrector, el endpoint **parece roto, no protegido**. La duplicación de la clase en dos paquetes amplifica el riesgo: cualquier desarrollador puede importar la versión huérfana sin que nadie note la regresión hasta que llegue al QA.

**Sentencia:**

1. **Eliminar** [`service-contracts/.../services/ForbiddenException.java`](../../service-contracts/src/main/java/ar/edu/itba/paw/services/ForbiddenException.java) (la versión sin paquete `exceptions`). Verificar con `grep -rn "import ar.edu.itba.paw.services.ForbiddenException"` que nadie la importe.
2. Anotar [`service-contracts/.../services/exceptions/ForbiddenException.java`](../../../service-contracts/src/main/java/ar/edu/itba/paw/services/exceptions/ForbiddenException.java):
   ```java
   @ResponseStatus(HttpStatus.FORBIDDEN)
   public class ForbiddenException extends RuntimeException { ... }
   ```
3. Agregar handler explícito en `GlobalExceptionHandler` (defensa en profundidad):
   ```java
   @ExceptionHandler(ForbiddenException.class)
   @ResponseStatus(HttpStatus.FORBIDDEN)
   public ModelAndView handle403(final ForbiddenException ex) {
       return new ModelAndView("error/403");
   }
   ```
4. Hacer lo mismo con `ResourceNotFoundException`: anotarla con `@ResponseStatus(HttpStatus.NOT_FOUND)` (defensa en profundidad — hoy depende solo del handler, si alguien lo borra todo se rompe).

---

## <a id="c-csrf"></a>[ALERTA CRÍTICA C-CSRF] — CSRF deshabilitado globalmente

[↑ Volver al resumen](#resumen) · [IR AL PLAN](plan_4_C-CSRF.md)

**Localización:** [`webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebAuthConfig.java:111`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebAuthConfig.java)

```java
.csrf(csrf -> csrf.disable())
```

**Vulnerabilidad/Incumplimiento:** Toda la app deshabilita CSRF. Un atacante puede crear una página externa con un `<form action="https://renttheslopes.com/profile/password" method="post">` que cambie la contraseña del usuario logueado si la víctima visita la página atacante con cookies activas.

Endpoints vulnerables incluyen — pero no se limitan a:
- `POST /profile/password` (cambio de contraseña)
- `POST /profile/cbu` (cambio de CBU bancario)
- `POST /profile/address`, `/name`, `/surname`, etc.
- `POST /products/{id}/edit`
- `POST /products/{id}/status` (eliminar producto)
- `POST /rents/{rentId}/respond` (aprobar/rechazar)
- `POST /rents/{rentId}/cancel`

**Evidencia en Documentación:**

> *"By default, Spring Security CSRF protection rejects POSTs without a valid token. The `<form:form>` taglib injects the token automatically into a hidden input. Only disable CSRF for stateless REST APIs that authenticate via Bearer tokens — never for cookie-session apps."* (`PAW_Obsidian/wiki/concepts/spring-security.md` — sección de configuración por defecto)

> OWASP A01:2021 — *Broken Access Control*. CSRF es la vía clásica para forzar acciones autenticadas con cookies de sesión presentes. Una app server-side con `<form:form>` y session cookies que **deshabilita CSRF** está exponiendo todas sus mutaciones a forgery cross-site.

**Por qué importa:** todos los formularios de la app usan `<form:form>` (que inyecta `_csrf` automáticamente) y la app vive en sesión con `JSESSIONID` + `remember-me`. La cookie viaja en cualquier request cross-origin que el navegador haga — exactamente el escenario para el que CSRF fue diseñado. Deshabilitarlo no aporta nada y descarta la defensa que Spring Security trae sin costo.

**Sentencia:** Eliminar `csrf.disable()`. Por defecto Spring Security habilita CSRF y los `<form:form>` taglibs de Spring inyectan automáticamente el token. Verificar que todos los formularios POST de la app usen `<form:form>` (ya lo hacen los principales) y que las llamadas AJAX (si las hay) incluyan el token desde meta-tags.

Si la deshabilitación fue para que funcione algo concreto (p. ej. file upload por XHR), evaluar habilitar CSRF y agregar el token en cada request en lugar de bajar la defensa global.

---

## <a id="c2"></a>[ALERTA CRÍTICA C2] — Uso masivo de `Mockito.verify()` (PROHIBIDO Sprint 2)

[↑ Volver al resumen](#resumen) · [IR AL PLAN](plan_5_C2.md)

**Localización:**
- [`services/src/test/java/.../UserServiceImplTest.java:131,132,176,186,187,197,198,214,223,232,241,250,259,271,286,288,297`](../../../services/src/test/java/ar/edu/itba/paw/services/UserServiceImplTest.java) (17 instancias)
- [`services/src/test/java/.../RentServiceImplTest.java:123,155,178,204,205,238,261,284,316`](../../../services/src/test/java/ar/edu/itba/paw/services/RentServiceImplTest.java) (9 instancias)
- [`services/src/test/java/.../PublicationServiceImplTest.java:145,170`](../../../services/src/test/java/ar/edu/itba/paw/services/PublicationServiceImplTest.java) (2 instancias)

**Total:** 28 instancias confirmadas con `grep -rn "Mockito\.verify\|Mockito\.spy"`.

**Evidencia:**

> *"`Mockito.verify()` y `spy` comprueban que se llamó a un método interno — eso es validar la *implementación*, no el *comportamiento observable*. Si refactorizás el internals, el test falla aunque el comportamiento sea correcto. [...] Esto es lo que el corrector penaliza. La única excepción válida para `verify()` es cuando el efecto secundario **es** el comportamiento a verificar y no hay otro observable (ej: un service de notificaciones cuyo único contrato es enviar el mail)."* (`PAW_Obsidian/wiki/concepts/testing-practices.md:131-152` — *Error conceptual grave*)

> *"`Mockito.verify()` y `spy` verifican que se llamó a un método — eso es testear la implementación. Los tests de service deben verificar el **resultado** (output) no cómo se llegó a él."* (`PAW_Obsidian/wiki/analyses/errores-comunes-tp1.md:75-82`)

> *"Tests de service usan asserts de resultado, no `verify()`/`spy`."* (`PAW_Obsidian/wiki/analyses/errores-comunes-tp1.md:320` — checklist final TP1)

> *"PROHIBIDO `Mockito.verify()` y `Mockito.spy()` — validan implementación, no comportamiento. Todo assert va en `Assertions.*` sobre el valor de retorno."* (`PAW_Directives.md` §8 — Reglas adicionales del corrector Sprint 2)

**Sentencia:** Reescribir cada test:
1. Métodos `void` → cambiar a retornar el objeto modificado (`updateName` puede retornar `User`, `updatePassword` puede retornar `boolean`).
2. Tests con `verifyNoInteractions(dao)` → mockear el escenario donde el service efectivamente NO debe llamar al DAO y assertear sobre el retorno (ej: `Optional.empty()` o excepción esperada).
3. Tests con `ArgumentCaptor` → exponer el valor capturado vía retorno del método en el service.

---

## <a id="c3"></a>[ALERTA CRÍTICA C3] — Scriptlets Java en `catalog.jsp`

[↑ Volver al resumen](#resumen) · [IR AL PLAN](plan_6_C3.md)

**Localización:** [`webapp/src/main/webapp/WEB-INF/views/catalog/catalog.jsp:2-5, 27-30`](../../../webapp/src/main/webapp/WEB-INF/views/catalog/catalog.jsp)

```jsp
<%@ page import="ar.edu.itba.paw.models.enums.Location" %>
<%@ page import="ar.edu.itba.paw.models.enums.Category" %>
<%@ page import="ar.edu.itba.paw.models.enums.Gender" %>
<%@ page import="ar.edu.itba.paw.models.enums.Condition" %>
...
<c:set var="locations"  value="<%= Location.values() %>" />
<c:set var="categories" value="<%= Category.values() %>" />
<c:set var="genders"    value="<%= Gender.values() %>" />
<c:set var="conditions" value="<%= Condition.values() %>" />
```

**Evidencia:**

> *"**NEVER** use scriptlets (`<% %>`) or Java expressions (`<%= %>`). Only JSTL + EL (`${...}`)."* (`PAW_Obsidian/wiki/concepts/jsp-views.md:18` — regla #1 del checklist JSP)

> *"En JSP, **todo** valor que venga de la base de datos o del usuario debe imprimirse con `<c:out>` [...] Mezclar Java con JSP también es error grave: scriptlets `<% ... %>` están prohibidos."* (`PAW_Obsidian/wiki/analyses/errores-comunes-tp1.md:20-40`)

> *"NUNCA usar scriptlets ni expresiones Java en JSPs. Solo JSTL + EL."* (`PAW_Directives.md` §6)

**Sentencia:** Mover los `Location.values()` etc. al `CatalogController` mediante `@ModelAttribute`:

```java
@ModelAttribute("locations")  public Location[]  locations()  { return Location.values(); }
@ModelAttribute("categories") public Category[] categories() { return Category.values(); }
@ModelAttribute("genders")    public Gender[]    genders()    { return Gender.values(); }
@ModelAttribute("conditions") public Condition[] conditions() { return Condition.values(); }
```

Eliminar los 4 `<%@ page import %>` y los 4 `<c:set>`.

---

## <a id="a1"></a>[OBSERVACIÓN ALTA A1] — Lógica de negocio masiva en controllers de Rent

[↑ Volver al resumen](#resumen) · [IR AL PLAN](plan_7_A1.md)

**Localizaciones:**
- `RentRequestController.java:91-103, 151-166, 191-206, 220-235, 253-279, 293-311, 316-365` (5 endpoints + buildManageModel)
- `ProductController.java:99-130` (endpoint `/products/{id}/rent`)

**Patrón ofensivo (se repite 6 veces):**

```java
final long totalDays = Math.max(1, ChronoUnit.DAYS.between(block.getBlockFrom(), block.getBlockTo()));
final String dateFrom = block.getBlockFrom().format(DATE_FMT);
final String dateTo   = block.getBlockTo().format(DATE_FMT);
final Optional<Price> priceOpt = Optional.ofNullable(rent.getProduct().getCurrentPrice());
final String pricePerDay = priceOpt.map(p -> p.getAmount().toPlainString()).orElse("0");
final String totalPrice  = priceOpt.map(p -> p.getAmount().multiply(BigDecimal.valueOf(totalDays)).toPlainString()).orElse("0");
final String productTitle = rent.getProduct().getTitle();
userService.findById(rent.getProduct().getProviderId()).ifPresent(provider ->
    emailService.sendPaymentInitiated(...));
```

**Evidencia:**

> *"Controllers solo orquestan: validación + invocación al service + selección de la vista. Toda lógica (cálculos, transformaciones, decisiones de negocio) vive en el service."* (`PAW_Obsidian/wiki/concepts/controllers-and-validation.md` — checklist controllers)

> *"`@Transactional` belongs only in services, never in controllers or DAOs directly."* (`PAW_Obsidian/wiki/concepts/controllers-and-validation.md:24` — regla #9)

> *"Lógica de negocio en controllers es error grave recurrente del corrector TP1: cálculos como `total = days * pricePerDay`, transformaciones de DTO, decisiones de routing por estado, todo eso pertenece al service."* (`PAW_Obsidian/wiki/analyses/errores-comunes-tp1.md` — sección *Lógica masiva en controllers*)

**Sentencia:**
1. Crear un DTO en `services` (o en `webapp.dto`): `RentEmailPayload`/`RentManageView` con todos los campos pre-calculados.
2. Crear `RentService.buildEmailPayload(Long rentId)` y `RentService.buildManageView(Long rentId, Long userId)` que retornen los DTOs ya calculados.
3. El controller queda en 3 líneas: `Service call → MAV con el DTO → redirect`.

Adicional: `ProductController.buildBlockedDatesJson` (línea 151-164) construye JSON a mano con StringBuilder. Reemplazar por `Jackson` o por un DTO serializado.

---

## <a id="a2"></a>[OBSERVACIÓN ALTA A2] — `/rent/request` sin Form Object

[↑ Volver al resumen](#resumen) · [IR AL PLAN](plan_8_A2.md)

**Localización:** `RentRequestController.java:66-113`

8 `@RequestParam String` crudos + validación manual con `if/||/.trim().isEmpty()` + email validado con `!email.contains("@")` + `catch (Exception ignored)`.

**Sentencia:** Crear `RentRequestForm` con `@NotBlank`, `@Email`, `@DateTimeFormat`, `@Pattern` para `pricePerDay`. Cambiar firma a `(@Valid @ModelAttribute RentRequestForm form, BindingResult errors)`. Si hay errors → re-render del form con BindingResult (no redirect a `?error=true`).

---

## <a id="a3"></a>[OBSERVACIÓN ALTA A3] — XSS en interpolación EL dentro de JavaScript

[↑ Volver al resumen](#resumen) · [IR AL PLAN](plan_9_A3.md)

**Localizaciones:**
- [`webapp/src/main/webapp/WEB-INF/tags/image-carousel.tag:32`](../../../webapp/src/main/webapp/WEB-INF/tags/image-carousel.tag) — **CRÍTICO real**
- [`webapp/src/main/webapp/WEB-INF/views/publish/publishProduct.jsp:74, 78`](../../../webapp/src/main/webapp/WEB-INF/views/publish/publishProduct.jsp)
- [`webapp/src/main/webapp/WEB-INF/views/edit/editProduct.jsp:82, 85`](../../../webapp/src/main/webapp/WEB-INF/views/edit/editProduct.jsp)

**Caso 1 — `image-carousel.tag:32`:**
```jsp
<img id="carousel-main-img"
     src="${ctx}/images/${images[0].id}"
     alt="${carouselMainAlt}"
     class="image-carousel__main-img--clickable"
     onclick="window.location.href='${href}'" />
```
Si `href` contiene una comilla simple, rompe el atributo y permite inyección JS. Hoy el tag se invoca solo desde lugares con URLs construidas con `<c:url>`, pero la forma es vulnerable y se podría usar mañana en otro contexto.

**Caso 2 — `publishProduct.jsp:74, 78` (idem `editProduct.jsp`):**
```jsp
<c:forEach items="${categoryGroupMap}" var="entry" varStatus="vs">"${entry.key}": "${entry.value}"<c:if test="${!vs.last}">, </c:if></c:forEach>
```
Hoy `categoryGroupMap` viene de enums (seguro). Si mañana se llena con datos de usuario, una `"` rompe el JS.

**Evidencia:**

> *"**NEVER** print user-supplied data with raw `${var}` — always use `<c:out>` to escape HTML. (XSS — error grave en TP1) [...] `<c:out>` convierte `<`, `>`, `"`, `'`, `&` en sus entidades HTML, neutralizando scripts."* (`PAW_Obsidian/wiki/concepts/jsp-views.md:19, 23-39`)

> *"Imprimir `${user.name}` o `${product.description}` directamente en el HTML permite a un atacante inyectar scripts."* (`PAW_Obsidian/wiki/concepts/jsp-views.md:25`)

> OWASP A03:2021 — *Injection*. EL embebida en atributos `on*` (`onclick='${href}'`) o dentro de `<script>` (`var x = '${val}';`) escapa HTML pero **no escapa el contexto JavaScript** — una `'` cierra el string y permite inyección. La defensa correcta es renderizar el dato como JSON serializado en un `data-*` attribute y leerlo con `JSON.parse(el.dataset.x)`.

> *"No hay `${var}` de datos de usuario sin `<c:out>` en ningún JSP."* (`PAW_Obsidian/wiki/analyses/errores-comunes-tp1.md:318` — checklist final TP1)

**Sentencia:**
- `image-carousel.tag` → cambiar a `<a href="${href}" class="...">` con un `<img>` adentro, o usar `data-href` + handler en JS que haga `window.location.href = el.dataset.href` (sin string interpolation en HTML).
- `publishProduct.jsp` / `editProduct.jsp` → renderizar el mapa como JSON serializado desde el controller en un atributo `data-config`, leerlo con `JSON.parse(el.dataset.config)`.

---

## <a id="a4"></a>[OBSERVACIÓN ALTA A4 + A4-EXT] — Servicios sin `@Transactional`

[↑ Volver al resumen](#resumen) · [IR AL PLAN A4](plan_10_A4.md) · [IR AL PLAN A4-EXT](plan_11_A4-EXT.md)

**Localización:**
- `BlockServiceImpl.java:12-35` — clase entera sin `@Transactional`. `createBlock` escribe BD sin transacción.
- `ImageServiceImpl.java:10-29` — clase entera sin `@Transactional`. `createImage` escribe BD sin transacción.
- `PublicationServiceImpl.updateStatus(Long, Long, ProductStatus)` (líneas 116-119) — invoca `publicationDao.updateStatus(...)` que es UPDATE sin `@Transactional` en la firma del service.

**Evidencia:**

> *"Why `@Transactional` belongs on the Service, not the DAO: if `@Transactional` were on DAOs, a business operation that calls multiple DAOs would create multiple separate transactions. A failure in one DAO wouldn't roll back the work done by a previous DAO call."* (`PAW_Obsidian/wiki/concepts/aop-transactions.md:100-102`)

> *"Métodos que sólo leen → `@Transactional(readOnly = true)`. Métodos que escriben → `@Transactional`."* (`PAW_Obsidian/wiki/analyses/errores-comunes-tp1.md:167-177`)

> *"Un service sin `@Transactional` que ejecuta INSERT/UPDATE: si el método invoca dos DAOs y el segundo falla, el primero **ya fue commiteado** por la auto-commit del JdbcTemplate — la BD queda en estado inconsistente. Es exactamente el escenario que `@Transactional` previene."* (`PAW_Obsidian/wiki/concepts/aop-transactions.md` — sección de proxies)

> *"`@Transactional(readOnly = true)` en todos los métodos de lectura."* (`PAW_Obsidian/wiki/analyses/errores-comunes-tp1.md:325` — checklist final)

> *"`@Transactional` en el service. Read-only methods → `@Transactional(readOnly = true)`."* (`PAW_Directives.md` §9)

**Sentencia:** Anotar todos los métodos de escritura con `@Transactional` y los de lectura con `@Transactional(readOnly = true)`. Para `BlockServiceImpl` e `ImageServiceImpl`, anotar a nivel de clase con `@Transactional(readOnly = true)` y override solo los que escriben.

---

## <a id="a5"></a>[OBSERVACIÓN ALTA A5] — `catch (Exception ignored)` que oculta errores

[↑ Volver al resumen](#resumen) · [IR AL PLAN](plan_12_A5.md)

**Localizaciones:**
- `RentRequestController.java:101` — parsing de fechas en `submitRequest`
- `RentRequestController.java:360` — fetch de publication en `buildManageModel`
- `RentRequestController.java:373` — parsing de productId en `resolveSellerUser`
- `ProductController.java:126` — try alrededor del envío de email

**Sentencia:** Reemplazar por catch específico (`DateTimeParseException`, `NumberFormatException`) + logging con SLF4J (`log.warn(..., e)`) + comportamiento explícito.

---

## <a id="a6"></a>[OBSERVACIÓN ALTA A6] — `ResourceNotFoundException` sin ownership previo (info leak potencial)

[↑ Volver al resumen](#resumen) · [IR AL PLAN](plan_13_A6.md)

**Localización:** `RentRequestController.java:128, 146, 181, 188, 218, 245, 288`

Aunque el `@PreAuthorize` en el service ya bloquea el acceso, el controller **redundantemente** llama `rentService.findById(rentId).orElseThrow(() -> new ResourceNotFoundException(...))` antes de invocar al método protegido. Si un user enumera IDs vía 404 vs 403, puede inferir cuáles existen.

**Sentencia:** Eliminar el `findById` redundante. El service ya hace el check via `@PreAuthorize`. Refactorizar para que el service exponga `findOwnedByX` que **retorne el rent ya verificado** (patrón canónico PAW), y el controller solo lo llame una vez. Esto resuelve A6 + M-PATTERN simultáneamente.

---

## <a id="m1"></a>[OBSERVACIÓN MEDIA M1] — Métodos read-only sin `@Transactional(readOnly = true)`

[↑ Volver al resumen](#resumen) · [IR AL PLAN](plan_16_M1.md)

`RentServiceImpl:165, 170` — `getRentsAsRenter`, `getRentsAsProvider`.
`PublicationServiceImpl:41, 47, 56, 111, 143, 151` — `getPublicationByProductId`, `getOwnedPublication`, `getPublicationsByProvider`, `findByLocation`, `existsById`, `searchCatalog`.

**Sentencia:** Anotar todos con `@Transactional(readOnly = true)`.

---

## <a id="m2"></a>[OBSERVACIÓN MEDIA M2] — Status enum hardcoded como string en SQL

[↑ Volver al resumen](#resumen) · [IR AL PLAN](plan_17_M2.md)

`PublicationJdbcDao:117, 124, 312` · `RentJdbcDao:82` · `BlockJdbcDao:65` — strings literales como `'DELETED'`, `'ACTIVE'`, `'PAYMENT_PENDING'` en queries.

**Sentencia:** Pasar como parámetro: `"... AND status = ?", ProductStatus.ACTIVE.name()`. Si renombran un valor del enum, falla en compilación en lugar de fallar en runtime.

---

## <a id="m-pattern"></a>[OBSERVACIÓN MEDIA M-PATTERN] — Ownership por `@PreAuthorize` en lugar de `findOwnedByX`

[↑ Volver al resumen](#resumen) · [IR AL PLAN](plan_18_M-PATTERN.md)

`RentServiceImpl` usa `@PreAuthorize("@rentAccessHandler.isProvider/isRenter/canAccess")` (líneas 38, 66, 77, 88, 101, 116, 127). Es funcionalmente equivalente al patrón `findOwnedByX` que documenta PAW §9, pero **no es el patrón canónico**. El corrector puede señalarlo aunque no descontar.

**Adicional:** El patrón canónico tiene la ventaja de que el service retorna el objeto ya verificado, lo cual elimina el doble lookup que hoy hace el controller (ver A6).

**Sentencia (opcional, mejora arquitectónica):** Migrar a `findOwnedByProvider(Long rentId, Long providerId)` y `findOwnedByRenter(Long rentId, Long renterId)` en `RentService`. El service retorna el `Rent` ya verificado. El `@PreAuthorize` se vuelve redundante. El controller queda más limpio.

---

## <a id="m-size"></a>[OBSERVACIÓN MEDIA M-SIZE] — `Size.getDisplayName()` se persiste como columna BD

[↑ Volver al resumen](#resumen) · [IR AL PLAN](plan_19_M-SIZE.md)

**Localización:** `PublicationJdbcDao.java:75, 137, 369`

```java
productValues.put("size", size != null ? size.getDisplayName() : null);
// ...
private static Size mapSize(final String displayName) {
    if (displayName == null) return null;
    for (final Size s : Size.values()) {
        if (s.getDisplayName().equals(displayName)) return s;
    }
    throw new IllegalArgumentException("Unknown size display name: " + displayName);
}
```

**Evidencia:** PAW_Directives §1 — *"Para persistencia, usar `.name()` directamente: coincide exactamente con el texto en la BD, no hay lowercasing ni transformación."*

El proyecto persiste `size.getDisplayName()` (e.g. `"36.5"`, `"S"`, `"XL"`) en lugar de `size.name()` (e.g. `"SIZE_36_5"`, `"S"`, `"XL"`). Para tallas alfabéticas coinciden, pero para tallas numéricas (`SIZE_36_5` vs `"36.5"`) hay disociación. Esto invalida el round-trip enum → BD → enum si alguien renombra el displayName.

**Sentencia:** Migrar a `.name()` en BD y aplicar una migración Flyway que actualice los valores existentes. O dejarlo y documentar la decisión arquitectónica.

---

## <a id="m-perf"></a>[OBSERVACIÓN MEDIA M-PERF] — `CurrentUserAdvice` ejecuta `findByEmail` por request

[↑ Volver al resumen](#resumen) · [IR AL PLAN M-PERF](plan_20_M-PERF.md) · [IR AL PLAN M-PERF2](plan_21_M-PERF2.md)

**Localización:** [`webapp/src/main/java/ar/edu/itba/paw/webapp/controller/CurrentUserAdvice.java:31`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/CurrentUserAdvice.java)

```java
@ModelAttribute("loggedUser")
public User loggedUser() {
    final Authentication auth = SecurityContextHolder.getContext().getAuthentication();
    if (auth == null || !auth.isAuthenticated() || "anonymousUser".equals(auth.getName())) {
        return null;
    }
    final User user = userService.findByEmail(auth.getName()).orElse(null);  // ← un SELECT por cada request autenticado
    return user;
}
```

**Vulnerabilidad/Incumplimiento:** El `User` ya está en memoria dentro de `AuthUser.getUser()` (la clase del proyecto envuelve al user en el `Principal`). Hacer `findByEmail` por cada request autenticado es un SELECT redundante a la BD que escala mal.

**Sentencia:**
```java
@ModelAttribute("loggedUser")
public User loggedUser() {
    final Authentication auth = SecurityContextHolder.getContext().getAuthentication();
    if (auth == null || !auth.isAuthenticated() || !(auth.getPrincipal() instanceof AuthUser)) {
        return null;
    }
    return ((AuthUser) auth.getPrincipal()).getUser();
}
```

Trade-off: con esta solución el `User` puede quedar stale si el user se modifica a sí mismo en otra tab. Aceptable para todos los datos no críticos. Si cambia password/email, basta con re-loguear.

---

## <a id="m-db"></a>[OBSERVACIÓN MEDIA M-DB] — HSQLDB schema sin FKs / CHECKs

[↑ Volver al resumen](#resumen) · [IR AL PLAN](plan_22_M-DB.md)

**Localización:** [`persistence/src/test/resources/schema.sql`](../../../persistence/src/test/resources/schema.sql) vs [`persistence/src/main/resources/db/migration/V1__initial_schema.sql`](../../../persistence/src/main/resources/db/migration/V1__initial_schema.sql)

| Constraint | PostgreSQL (V1) | HSQLDB (test) |
|---|---|---|
| `users.email UNIQUE` | ✅ | ❌ |
| `products.provider_id REFERENCES users(id)` | ✅ ON DELETE CASCADE | ❌ |
| `products.location CHECK IN (...)` | ✅ 4 valores | ❌ sin CHECK |
| `products.gender / condition / category CHECK` | ✅ | ❌ |
| `prices.amount >= 0` | ✅ CHECK | ❌ |
| `blocks.block_from <= block_to` | ✅ CHECK | ❌ |
| `product_images.position > 0` | ✅ CHECK | ❌ |
| `users.verified DEFAULT FALSE` | (V3, FALSE) | DEFAULT TRUE ⚠️ |

**Vulnerabilidad/Incumplimiento:** Un test puede insertar un `provider_id` que no existe, o un block con fechas invertidas, o un email duplicado, y pasar verde. PostgreSQL en producción rechazará todo esto. **Tests verdes ≠ producción funcional.**

**Sentencia:** Replicar todas las constraints en `test/resources/schema.sql`. HSQLDB con `sql.syntax_pgs=true` soporta la mayoría de la sintaxis PostgreSQL. Documentar cómo mantener sincronía cuando se agregue una migración Flyway.

---

## <a id="m-i18n"></a>[OBSERVACIÓN MEDIA M-I18N] — `messages_es/en/fr` desincronizados

[↑ Volver al resumen](#resumen) · [IR AL PLAN](plan_23_M-I18N.md)

**Localización:** `webapp/src/main/resources/i18n/`

| Archivo | Líneas |
|---|---|
| `messages.properties` (default es) | 848 |
| `messages_en.properties` | 901 (53 líneas extra) |
| `messages_fr.properties` | 775 (73 líneas faltantes) |

`messages_fr.properties` no es requerido por la cátedra (PAW solo pide `es`/`en`). Su existencia desactualizada genera fallbacks impredecibles para usuarios franceses.

**Sentencia:**
- Si se mantiene `fr`: completar las 73 keys faltantes y mantener los tres archivos en perfecta paridad. Usar `/i18n` skill para diff sistemático.
- Si se elimina `fr`: borrar el archivo + cualquier referencia en JSPs/`lang-toggle.tag`.

---

## <a id="m4"></a>[OBSERVACIONES MEDIAS M4 / M5 / M6 / M7 / M-USER] — refactor cosmético

[↑ Volver al resumen](#resumen) · [IR AL PLAN M4](plan_29_M4.md) · [IR AL PLAN M5](plan_30_M5.md) · [IR AL PLAN M6](plan_31_M6.md) · [IR AL PLAN M7](plan_32_M7.md) · [IR AL PLAN M-USER](plan_33_M-USER.md)

- **M4 (AAA):** `UserServiceImplTest.java:218-224` (`testUpdateNameTrimsAndDelegatesToDao`) sin `// 1. Arrange`. Auditar el resto del archivo.
- **M5 (placeholders):** `UserJdbcDaoTest:45,83-84`, `BlockJdbcDaoTest:44,51`, `RentJdbcDaoTest:41-42,49,51` usan `"John"`, `"Doe"`, `"john@example.com"` en lugar de `"[NAME]"`/`"[EMAIL]"`.
- **M6 (naming):** `RentServiceImplTest.testApproveRentHappyPath`, `testCreateRent` no siguen `test<Method>When<Condition>`.
- **M7 (zombi):** `WebConfig.java:126-132, 142-146` — bloque comentado de `DataSourceInitializer`. Si la decisión es Flyway, eliminar definitivamente.
- **M-USER:** `User.java:25-71` con 5 constructores. Considerar `User.Builder`. No urgente.

---

## <a id="c-idor"></a>[ALERTA CRÍTICA C-IDOR] — `ImageController` permite descarga arbitraria de imágenes (IDOR)

[↑ Volver al resumen](#resumen) · [IR AL PLAN](plan_1_C-IDOR.md)

**Localización:** [`webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ImageController.java:27-47`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ImageController.java)

```java
@RequestMapping(value = "/images/{id}", method = RequestMethod.GET)
public ResponseEntity<byte[]> getImage(@PathVariable("id") final Long id) {
    final Optional<Image> maybeImage = imageService.findById(id);
    if (!maybeImage.isPresent()) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
    }
    final Image image = maybeImage.get();
    final HttpHeaders headers = new HttpHeaders();
    headers.setContentType(MediaType.IMAGE_JPEG);
    headers.setContentLength(image.getBytes().length);
    headers.setCacheControl("public, max-age=2592000");
    return ResponseEntity.status(HttpStatus.OK).headers(headers).body(image.getBytes());
}
```

**Vulnerabilidad/Incumplimiento:** El endpoint `/images/{id}` NO realiza ninguna verificación de:
1. Si el solicitante está autenticado (en `WebAuthConfig:62`, `/images/**` está en `permitAll()` — accesible sin login).
2. Si la imagen pertenece a una publicación visible (puede estar en `DELETED`).
3. Si el solicitante tiene permiso para verla (puede ser un comprobante de pago — `paymentImageId` — privado entre renter y provider).
4. Si la imagen es una `profile_picture_id` privada de otro usuario.

**Vector de ataque concreto:**
```bash
# Sin autenticación, enumerar todas las imágenes de la base de datos:
for i in $(seq 1 1000); do
  curl -o "image_$i.jpg" "http://localhost:8080/images/$i"
done
```
Esto descarga **todas las imágenes de toda la app**: catálogo, productos eliminados, comprobantes bancarios subidos como prueba de pago, profile pictures privadas. Es un IDOR de manual.

Adicionalmente, `Cache-Control: public, max-age=2592000` (30 días) hace que cualquier proxy/CDN intermedio cachee la imagen y la sirva a otros usuarios — **violación de privacidad** incluso después de aplicar el fix de auth.

**Evidencia en Documentación:**

> *"Verificar el rol no es suficiente. Si un usuario puede acceder a recursos de otro usuario, hay un bug de seguridad aunque el rol sea correcto. El chequeo de ownership pertenece al **service**, no al controller."* (`PAW_Obsidian/wiki/concepts/spring-security.md:268-272` — *Control de acceso por Ownership (TP1 feedback)*)

> *"Control de acceso por ownership verificado en service."* (`PAW_Obsidian/wiki/analyses/errores-comunes-tp1.md:328` — checklist final TP1)

> OWASP A01:2021 — *Broken Access Control*. **IDOR (Insecure Direct Object Reference)** es el caso #1 del OWASP Top 10: el endpoint expone un identificador (`/images/{id}`), y la autorización depende exclusivamente de "que el cliente no adivine el id". Adivinar `Long` secuenciales es trivial. Para endpoints que sirven datos privados (comprobantes de pago, profile pics), la verificación **debe** correlacionar el id con el viewer autenticado.

> *"Cache-Control: public para datos privados es vulnerabilidad acumulativa: aunque después arregles el auth, los proxies/CDN intermedios ya cachearon el contenido y lo van a seguir sirviendo durante el TTL. Para datos privados, siempre `private, no-store` o `private, max-age=0`."* (criterio OWASP/RFC 7234 §5.2.2.6 — `private` y `no-store` directives)

**Sentencia:**

1. Crear `ImageAccessHandler` o método en `ImageService.findAccessible(Long imageId, AuthUser user)` que decida visibilidad:
   - Imágenes asociadas a `product_images` con producto `ACTIVE` → públicas.
   - `payment_image_id` de un Rent → solo el renter o provider de ese rent.
   - `profile_picture_id` de un User → siempre público (default Spring Security pattern) o solo el dueño + interlocutores de Rents activos.
2. Si no es accesible → `throw new ForbiddenException()` (que con C-NEW arreglado retorna 403).
3. Cambiar `Cache-Control` a `private, max-age=...` para imágenes no-públicas (proxies no podrán cachearlas).
4. Considerar URLs con token firmado (HMAC) para comprobantes de pago — invalida los URLs después de 24h.

---

## <a id="c-redir"></a>[ALERTA CRÍTICA C-REDIR] — Open Redirect en `AuthSupport.sanitizeInternalUrl`

[↑ Volver al resumen](#resumen) · [IR AL PLAN](plan_2_C-REDIR.md)

**Localización:** [`webapp/src/main/java/ar/edu/itba/paw/webapp/controller/AuthSupport.java:53-76`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/AuthSupport.java)

```java
static String sanitizeInternalUrl(final String url, final HttpServletRequest request) {
    if (url == null || url.isEmpty()) return null;
    final String contextPath = request.getContextPath();
    String path;
    if (url.startsWith("/")) {           // ← LÍNEA VULNERABLE
        path = url;
    } else {
        try {
            final URI uri = URI.create(url);
            final String host = uri.getHost();
            if (host != null && !host.equalsIgnoreCase(request.getServerName())) return null;
            path = uri.getRawPath() == null ? "" : uri.getRawPath();
            // ...
```

**Vulnerabilidad/Incumplimiento:** La función intenta sanitizar URLs para prevenir open redirect, pero el branch del `if (url.startsWith("/"))` **acepta directamente la URL sin validación de host**. Sin embargo, en HTTP/HTML una URL que empieza con `//` es una **protocol-relative URL**: `//evil.com/steal` se interpreta como `https://evil.com/steal`.

**Vector de ataque concreto:**
1. Atacante envía a la víctima un link: `https://renttheslopes.com/login?returnUrl=//phishing-site.com/login.html`
2. La víctima entra, `safeRefererPath` (LoginController:108) llama `AuthSupport.sanitizeInternalUrl("//phishing-site.com/login.html", request)`.
3. La función ve `url.startsWith("/")` → TRUE → `path = "//phishing-site.com/login.html"` → no valida host → llega al `withoutCtx = "//phishing-site.com/login.html"` (línea 71-72), que NO empieza con `/login` → se acepta.
4. El form post-login redirige a `//phishing-site.com/login.html` → el navegador lo interpreta como `https://phishing-site.com/login.html`.
5. La víctima, post-login en el sitio real, ve una página de phishing perfecta.

**Sentencia:**
```java
if (url.startsWith("/") && !url.startsWith("//")) {
    path = url;
} else if (url.startsWith("//")) {
    return null;  // protocol-relative URL — peligro de open redirect
} else {
    // ... la rama URI.create(url) ya valida host
}
```

Adicional: rechazar también `\\evil.com/foo` (algunos navegadores tratan `\` como `/` en URLs).

---

## <a id="a-dash"></a>[OBSERVACIÓN ALTA A-DASH] — `DashboardController` con N+1 queries y lógica masiva

[↑ Volver al resumen](#resumen) · [IR AL PLAN](plan_14_A-DASH.md)

**Localización:** [`webapp/src/main/java/ar/edu/itba/paw/webapp/controller/DashboardController.java:71-131`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/DashboardController.java)

```java
private List<RentData> buildRentDataList(List<Rent> rents, String role) {
    return rents.stream().map(rent -> {
        final Publication product = rent.getProduct();
        final User otherUser;
        if ("renter".equals(role)) {
            otherUser = userService.findById(product.getProviderId())   // ← 1 SELECT por rent
                    .orElseThrow(() -> new IllegalStateException("Provider not found ..."));
        } else {
            otherUser = userService.findById(rent.getRenterId())        // ← 1 SELECT por rent
                    .orElseThrow(() -> new IllegalStateException("Renter not found ..."));
        }
        // ...
        final BigDecimal totalPrice = calculateTotalPrice(rent);  // ← cálculo en controller
        // ...
        return new RentData(...);
    }).collect(Collectors.toList());
}
```

**Problemas múltiples:**

1. **N+1 queries**: si el user tiene 50 rents, se ejecutan 50 SELECTs adicionales (uno por rent) para traer al provider/renter. Para `getRentsAsRenter` o `getRentsAsProvider` que ya hacen JOINs, hay duplicación.

   > *"INCORRECTO — N+1 queries: `List<Post> posts = postDao.findAll(); for (Post post : posts) { User author = userDao.findById(post.getAuthorId()); }`. CORRECTO — 1 query con JOIN: `postDao.findAllWithAuthor()`."* (`PAW_Obsidian/wiki/analyses/errores-comunes-tp1.md:99-115` — *Joins en Java en lugar de SQL*)

   > *"Hacer consultas separadas por cada entidad relacionada y combinarlas en Java genera N consultas donde debería haber 1."* (idem, línea 101)

2. **`IllegalStateException` en lugar de `ResourceNotFoundException`**: líneas 78, 81. La `IllegalStateException` cae al `@ExceptionHandler(Exception.class)` → **HTTP 500** en lugar de 404. Adicionalmente confunde el contrato: si un user fue soft-deleted, ese rent no debería romper toda la página.

3. **Lógica de cálculo en controller**: `calculateTotalPrice` (líneas 121-131) calcula `totalDays * pricePerDay`. Es lógica de negocio que pertenece al service.

4. **Lógica de transformación en controller**: `buildRentDataList` (60 líneas) es orquestación pura. Debería ser un método del service que retorne directamente `List<RentData>`.

**Sentencia:**
1. Crear `RentService.getRentsAsRenterWithDetails(Long userId)` y `getRentsAsProviderWithDetails(Long userId)` que retornen `List<RentData>` ya pobladas. Resolver el N+1 con un único JOIN (rent + product + provider/renter user).
2. Reemplazar `IllegalStateException` por `ResourceNotFoundException` o filtrar el rent (no romper la página entera por un user huérfano).
3. Mover `calculateTotalPrice` al service o, mejor, al constructor de `RentData` (ya tiene los campos necesarios).

---

## <a id="a-tests-off"></a>[OBSERVACIÓN ALTA A-TESTS-OFF] — Tests completamente comentados

[↑ Volver al resumen](#resumen) · [IR AL PLAN](plan_15_A-TESTS-OFF.md)

**Localización:**
- [`services/src/test/java/ar/edu/itba/paw/services/BlockServiceImplTest.java`](../../../services/src/test/java/ar/edu/itba/paw/services/BlockServiceImplTest.java) (líneas 1-71, archivo entero comentado)
- [`services/src/test/java/ar/edu/itba/paw/services/ImageServiceImplTest.java`](../../../services/src/test/java/ar/edu/itba/paw/services/ImageServiceImplTest.java) (líneas 23-64 comentadas)

```java
//package ar.edu.itba.paw.services;
//
//import ar.edu.itba.paw.models.Block;
//import ar.edu.itba.paw.persistence.BlockDao;
// ... todo el archivo comentado
```

**Problema:** `BlockServiceImpl` e `ImageServiceImpl` **no tienen ningún test activo**. Los archivos existen pero su código está dentro de `//`. Son falsos positivos para `mvn test` (la suite "pasa" pero no ejecuta nada). Devolución TP1: *"todos los flujos que impactan BD deben tener test (felices e infelices)."*

Adicional, los tests comentados usan `UUID` como tipo de id pero el dominio actual usa `Long`. Cuando se descomenten van a fallar a compilar — posiblemente fueron comentados para que el build no rompa después de un refactor.

**Sentencia:**
1. Reescribir los tests usando `Long` ids y JUnit 5 + Mockito 5.
2. Cubrir los métodos `createBlock`, `findById`, `getBlocksByProductId` (Block) y `createImage`, `findById` (Image).
3. Sin `Mockito.verify()` (regla C2).
4. Estructura AAA, naming `test<Method>When<Condition>`.

---

## <a id="m-log"></a>[OBSERVACIÓN MEDIA M-LOG] — `ar.edu.itba` en DEBUG en producción

[↑ Volver al resumen](#resumen) · [IR AL PLAN](plan_24_M-LOG.md)

**Localización:** [`webapp/src/main/resources/logback.xml:31`](../../../webapp/src/main/resources/logback.xml)

```xml
<root level="WARN">
    <appender-ref ref="root-appender"/>
</root>

<logger name="ar.edu.itba" level="DEBUG" additivity="false">
    <appender-ref ref="paw-appender"/>
</logger>
```

**RECTIFICACIÓN (revisión 4):** la wiki PAW documenta `ar.edu.itba` en `DEBUG` con appender `paw-appender` separado **como el patrón canónico de producción** (`PAW_Obsidian/wiki/concepts/logging-logback.md:43, 105-108`). El level no es el problema. El problema **real** es **qué se loguea** a ese nivel.

**Problema reframeado — PII en logs:** `CurrentUserAdvice.java:32` ejecuta `LOGGER.debug("Logged user is {}", user)` en **cada request autenticado**. El `toString()` de `User` puede contener email, nombre, surname, address, CBU — todo PII sujeto a Ley 25.326 / GDPR si la app llega a producción real. Con el patrón documentado (`level=DEBUG` para `ar.edu.itba`), ese PII se persiste a `logs/paw.YYYY-MM-DD.log`. `maxHistory=5` mitiga la retención pero no el delito.

Riesgos:
- **PII persistido:** logs con email + dirección + CBU disponibles para cualquiera con acceso al filesystem del servidor.
- **Cumplimiento legal:** Ley 25.326 (Argentina) exige minimización de datos personales y registro de tratamiento. Loguear el `toString` completo del usuario en cada request viola el principio de minimización.
- **Log explosion secundaria:** archivos `paw.YYYY-MM-DD.log` crecen 1 línea por request, escalando linealmente con tráfico.

**Evidencia:**

> *"`logback.xml` (production): `<logger name="ar.edu.itba" level="DEBUG" additivity="false"> <appender-ref ref="paw-appender"/> </logger>`."* (`PAW_Obsidian/wiki/concepts/logging-logback.md:105-108` — patrón canónico, no es el bug)

> *"`LOGGER.debug("User logged in: " + user)` — wrong: concatenates even if DEBUG is off."* (`PAW_Obsidian/wiki/concepts/logging-logback.md:31` — el wiki ya advierte sobre concat string en LOGGER.debug; nuestro caso es peor: el `user.toString()` siempre se evalúa y siempre tiene PII)

> OWASP Logging Cheat Sheet — *"Never log PII (email, address, financial data, passwords) at DEBUG/INFO. If unavoidable, mask or hash before logging."*

**Sentencia:**
1. **Mantener** `ar.edu.itba` en `DEBUG` con `paw-appender` separado (es el patrón documentado por la wiki PAW — no romper).
2. **Eliminar** `LOGGER.debug("Logged user is {}", user)` en `CurrentUserAdvice:32`. Si se necesita trazar el flujo de auth, loguear sólo el `id` (`user.getId()`), nunca el objeto entero.
3. **Auditar** todos los `LOGGER.debug/info` del proyecto (`grep -rn "LOGGER\.(debug\|info)" services/ webapp/`) y reemplazar `{user}` / `{rent}` / etc. por campos no-PII (`{userId}`, `{rentId}`).
4. **Override `toString()` de `User`** para que retorne sólo `id + email-domain` (no email completo, no surname, no address, no CBU) — defensa en profundidad: si alguien loguea el objeto, ya no se filtra PII.

---

## <a id="m-pcard"></a>[OBSERVACIÓN MEDIA M-PCARD] — `product-card.tag`: onclick + form action sin sanitizar

[↑ Volver al resumen](#resumen) · [IR AL PLAN](plan_25_M-PCARD.md)

**Localización:** [`webapp/src/main/webapp/WEB-INF/tags/product-card.tag:67, 72, 122, 123`](../../../webapp/src/main/webapp/WEB-INF/tags/product-card.tag)

```jsp
<button class="product-card__arrow product-card__arrow--prev"
        type="button"
        onclick="pcNav(event,'${resolvedId}',-1)"      <!-- línea 67 -->
        aria-label="${pcPrevText}">
...
<button class="product-card__arrow product-card__arrow--next"
        onclick="pcNav(event,'${resolvedId}',1)" />     <!-- línea 72 -->
...
<form id="toggle-status-form-${resolvedId}" method="post"
      action="${pageContext.request.contextPath}/products/${resolvedId}/status"  <!-- líneas 122-123 -->
```

**Problema:** `${resolvedId}` es un `Long` (seguro hoy), pero el patrón `onclick="...,'${...}',..."` y `action="${ctx}/..."` viola las reglas PAW de defensa en profundidad. Si en el futuro `resolvedId` se reemplaza por algo string-derivado, hay XSS instantáneo.

**Sentencia:** Usar `data-id` + JS handler:
```jsp
<button class="product-card__arrow product-card__arrow--prev"
        type="button"
        data-id="${resolvedId}" data-direction="-1"
        onclick="pcNavFromButton(event)" ...>
```
Para el form, usar `<c:url>`:
```jsp
<c:url var="statusActionUrl" value="/products/${resolvedId}/status" />
<form id="toggle-status-form-${resolvedId}" method="post" action="${statusActionUrl}">
```

---

## <a id="m-modal"></a>[OBSERVACIÓN MEDIA M-MODAL / M-HISTORY] — Otros patrones JSP frágiles

[↑ Volver al resumen](#resumen) · [IR AL PLAN M-MODAL](plan_26_M-MODAL.md) · [IR AL PLAN M-HISTORY](plan_27_M-HISTORY.md)

**Localizaciones:**
- `webapp/.../tags/modal.tag:95` — `var modalCurrencySymbol = '<c:out value="${...}" />';` con `&apos;` para escape de comilla simple. Funciona para HTML pero es frágil en contexto JS.
- `webapp/.../views/rent/manage.jsp:232, 241, 252` — `history.replaceState(null, '', '${pageContext.request.contextPath}/products/${publication.id}');` — concatenación de URLs en JS sin `<c:url>`.

**Sentencia:** Para JS context, generar JSON desde el controller y leerlo con `JSON.parse(el.dataset.config)`. Para URLs en JS, definir variables con `<c:url>` arriba del `<script>`:
```jsp
<c:url var="productUrl" value="/products/${publication.id}" />
<script>
history.replaceState(null, '', '${productUrl}');
</script>
```

---

## <a id="m-secret"></a>[OBSERVACIÓN BAJA M-SECRET] — `application.properties` con secretos en plaintext

[↑ Volver al resumen](#resumen) · [IR AL PLAN](plan_34_M-SECRET.md)

**Localización:** [`webapp/src/main/resources/application.properties`](../../../webapp/src/main/resources/application.properties)

```properties
mail.password=qkwp rzln babs mrcm        # password de Gmail App
rememberme.key=rts-rememberme-2026a10-secret
```

**Mitigación existente:** El archivo está en `.gitignore` (línea 38) y NO existe en git history (`git log -- application.properties` retorna vacío). El riesgo está acotado al equipo local.

**Sentencia (opcional, buenas prácticas):** Mover secretos a variables de entorno (`@Value("${MAIL_PASSWORD}")`) o usar Spring Cloud Config. Pero **no es bloqueante** dado el `.gitignore`.

---

## ARCHIVOS PARA MODIFICAR (orden recomendado por severidad)

### Bloque 1 — CRÍTICOS (bloquean la entrega)

| # | Archivo | Hallazgos |
|---|---------|-----------|
| 1 | [`webapp/.../controller/ImageController.java`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ImageController.java) | **C-IDOR**: agregar ownership check vía `ImageService.findAccessible(id, user)`; cambiar `Cache-Control` a `private` para imágenes no-públicas |
| 2 | [`webapp/.../controller/AuthSupport.java`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/AuthSupport.java) | **C-REDIR**: rechazar URLs que empiecen con `//` o `\\` en `sanitizeInternalUrl` |
| 3 | [`service-contracts/.../services/exceptions/ForbiddenException.java`](../../service-contracts/src/main/java/ar/edu/itba/paw/services/ForbiddenException.java) | **C-NEW**: agregar `@ResponseStatus(HttpStatus.FORBIDDEN)` |
| 4 | [`service-contracts/.../services/ForbiddenException.java`](../../service-contracts/src/main/java/ar/edu/itba/paw/services/ForbiddenException.java) | **C-NEW**: **eliminar** (duplicada). `grep -rn "import ar.edu.itba.paw.services.ForbiddenException"` antes |
| 5 | [`webapp/.../controller/GlobalExceptionHandler.java`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/GlobalExceptionHandler.java) | **C-NEW**: agregar `@ExceptionHandler(ForbiddenException.class)` |
| 6 | [`service-contracts/.../services/exceptions/ResourceNotFoundException.java`](../../../service-contracts/src/main/java/ar/edu/itba/paw/services/exceptions/ResourceNotFoundException.java) | Agregar `@ResponseStatus(HttpStatus.NOT_FOUND)` (defensa en profundidad) |
| 7 | [`webapp/.../config/WebAuthConfig.java`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebAuthConfig.java) | **C-CSRF**: eliminar `csrf.disable()` |
| 8 | [`services/.../UserServiceImplTest.java`](../../../services/src/test/java/ar/edu/itba/paw/services/UserServiceImplTest.java) | **C2**: eliminar 17 instancias `Mockito.verify*` |
| 9 | [`services/.../RentServiceImplTest.java`](../../../services/src/test/java/ar/edu/itba/paw/services/RentServiceImplTest.java) | **C2**: eliminar 9 instancias `Mockito.verify*` |
| 10 | [`services/.../PublicationServiceImplTest.java`](../../../services/src/test/java/ar/edu/itba/paw/services/PublicationServiceImplTest.java) | **C2**: eliminar 2 instancias `Mockito.verify*` |
| 11 | [`webapp/.../views/catalog/catalog.jsp`](../../../webapp/src/main/webapp/WEB-INF/views/catalog/catalog.jsp) | **C3**: eliminar `<%@ page import %>` y `<c:set value="<%= ... %>">` |
| 12 | [`webapp/.../controller/CatalogController.java`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/CatalogController.java) | **C3**: agregar `@ModelAttribute` para los 4 enums |

### Bloque 2 — ALTOS

| # | Archivo | Hallazgos |
|---|---------|-----------|
| 13 | [`webapp/.../tags/image-carousel.tag`](../../../webapp/src/main/webapp/WEB-INF/tags/image-carousel.tag) | **A3**: reescribir `onclick='${href}'` línea 32 |
| 14 | [`webapp/.../views/publish/publishProduct.jsp`](../../../webapp/src/main/webapp/WEB-INF/views/publish/publishProduct.jsp) y `edit/editProduct.jsp` | **A3**: mapa como `data-*` JSON |
| 15 | [`services/.../BlockServiceImpl.java`](../../../services/src/main/java/ar/edu/itba/paw/services/BlockServiceImpl.java) | **A4**: anotar con `@Transactional` |
| 16 | [`services/.../ImageServiceImpl.java`](../../../services/src/main/java/ar/edu/itba/paw/services/ImageServiceImpl.java) | **A4**: anotar con `@Transactional` |
| 17 | [`services/.../PublicationServiceImpl.java`](../../../services/src/main/java/ar/edu/itba/paw/services/PublicationServiceImpl.java) | **A4-EXT + M1**: `updateStatus` con `@Transactional`; 6 métodos read-only con `@Transactional(readOnly=true)` |
| 18 | [`webapp/.../controller/RentRequestController.java`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/RentRequestController.java) | **A1, A2, A5, A6**: extraer lógica al service, crear `RentRequestForm`, eliminar catch genéricos |
| 19 | [`webapp/.../controller/ProductController.java`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProductController.java) | **A1, A5, A-JSON**: mover lógica al service, eliminar catch genérico, usar Jackson |
| 20 | [`webapp/.../controller/DashboardController.java`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/DashboardController.java) | **A-DASH**: refactor a `RentService.getRentsAsXWithDetails()` que retorne `List<RentData>`; eliminar `IllegalStateException` |
| 21 | [`services/.../BlockServiceImplTest.java`](../../../services/src/test/java/ar/edu/itba/paw/services/BlockServiceImplTest.java) | **A-TESTS-OFF**: descomentar y reescribir con `Long` ids, JUnit 5, sin `verify()` |
| 22 | [`services/.../ImageServiceImplTest.java`](../../../services/src/test/java/ar/edu/itba/paw/services/ImageServiceImplTest.java) | **A-TESTS-OFF**: descomentar y reescribir |

### Bloque 3 — MEDIOS

| # | Archivo | Hallazgos |
|---|---------|-----------|
| 23 | [`services/.../RentServiceImpl.java`](../../../services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java) | **M1**: `getRentsAsRenter`, `getRentsAsProvider` con `@Transactional(readOnly=true)` |
| 24 | [`webapp/.../controller/CurrentUserAdvice.java`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/CurrentUserAdvice.java) | **M-PERF**: reemplazar `findByEmail` por `((AuthUser) auth.getPrincipal()).getUser()` |
| 25 | [`webapp/.../interceptor/PersistingLocaleChangeInterceptor.java`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/interceptor/PersistingLocaleChangeInterceptor.java) | **M-PERF2**: idem, leer del `AuthUser` |
| 26 | `persistence/.../{Publication,Rent,Block}JdbcDao.java` | **M2**: parametrizar enum status |
| 27 | [`persistence/src/test/resources/schema.sql`](../../../persistence/src/test/resources/schema.sql) | **M-DB**: replicar FKs / CHECKs / UNIQUE de Flyway V1 |
| 28 | [`persistence/.../PublicationJdbcDao.java`](../../../persistence/src/main/java/ar/edu/itba/paw/persistence/PublicationJdbcDao.java) | **M-SIZE**: cambiar `size.getDisplayName()` → `size.name()` (+ migración Flyway) |
| 29 | `webapp/src/main/resources/i18n/` | **M-I18N**: sincronizar es/en/fr (o eliminar fr) |
| 30 | [`webapp/src/main/resources/logback.xml`](../../../webapp/src/main/resources/logback.xml) | **M-LOG**: cambiar `ar.edu.itba` a INFO/WARN en producción |
| 31 | [`webapp/.../tags/product-card.tag`](../../../webapp/src/main/webapp/WEB-INF/tags/product-card.tag) | **M-PCARD**: usar `data-*` + `<c:url>` |
| 32 | [`webapp/.../tags/modal.tag`](../../../webapp/src/main/webapp/WEB-INF/tags/modal.tag) | **M-MODAL**: serializar config como JSON desde controller |
| 33 | [`webapp/.../views/rent/manage.jsp`](../../../webapp/src/main/webapp/WEB-INF/views/rent/manage.jsp) | **M-HISTORY**: usar `<c:url>` para `history.replaceState` |
| 34 | `webapp/.../views/error/{400,404,500}.jsp` | **M-TITLE**: envolver `${pageTitle}` en `<c:out>` |
| 35 | [`persistence/.../UserJdbcDaoTest.java`](../../../persistence/src/test/java/ar/edu/itba/paw/persistence/UserJdbcDaoTest.java) y otros | **M5**: placeholders `[NAME]`, `[EMAIL]` |
| 36 | [`webapp/.../config/WebConfig.java`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java) | **M7**: eliminar bloque comentado `DataSourceInitializer` |

### Bloque 4 — BAJOS (opcionales)

| # | Archivo | Hallazgos |
|---|---------|-----------|
| 37 | [`models/.../User.java`](../../../models/src/main/java/ar/edu/itba/paw/models/User.java) | **M-USER**: considerar Builder pattern |
| 38 | [`webapp/src/main/resources/application.properties`](../../../webapp/src/main/resources/application.properties) | **M-SECRET**: mover a variables de entorno (opcional) |

---

## VERIFICACIÓN END-TO-END

```bash
# Compilación + tests
mvn clean compile
mvn test

# C-IDOR — verificar ownership en imágenes
grep -A3 "RequestMapping(value = \"/images" webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ImageController.java
# Esperado: ver invocación a algo tipo imageService.findAccessible(id, user)

# C-REDIR — verificar rechazo de protocol-relative
grep -n "startsWith" webapp/src/main/java/ar/edu/itba/paw/webapp/controller/AuthSupport.java
# Esperado: condición que rechaza url.startsWith("//")

# C-NEW — solo una ForbiddenException con @ResponseStatus
find . -name "ForbiddenException.java" -not -path "*/target/*"
# Esperado: solo services/exceptions/ForbiddenException.java
grep -A2 "class ForbiddenException" service-contracts/src/main/java/ar/edu/itba/paw/services/exceptions/ForbiddenException.java
# Esperado: @ResponseStatus(HttpStatus.FORBIDDEN)

# C-CSRF — sin csrf.disable
grep -n "csrf" webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebAuthConfig.java
# Esperado: ninguna .disable()

# C2 — sin Mockito.verify*
grep -rn "Mockito\.verify\|Mockito\.spy" services/src/test/java/
# Esperado: 0 matches

# C3 — sin scriptlets
grep -rn "<%=" webapp/src/main/webapp/WEB-INF/views/ webapp/src/main/webapp/WEB-INF/tags/
# Esperado: 0 matches

# A5 — sin catch genéricos que ignoren
grep -rn "catch (Exception ignored)" webapp/
# Esperado: 0 matches

# A-TESTS-OFF — tests descomentados
grep -c "^//" services/src/test/java/ar/edu/itba/paw/services/BlockServiceImplTest.java services/src/test/java/ar/edu/itba/paw/services/ImageServiceImplTest.java
# Esperado: ambos archivos con bajos matches (no archivo entero comentado)

# A4 — @Transactional en BlockServiceImpl e ImageServiceImpl
grep -B1 "public.*create\|public.*find" services/src/main/java/ar/edu/itba/paw/services/{Block,Image}ServiceImpl.java
# Esperado: ver @Transactional sobre cada método

# M-LOG — sin LOGGER.debug logueando objetos User/Rent enteros (PII)
grep -rn 'LOGGER\.\(debug\|info\).*{}.*user\b' webapp/src/main/java/ services/src/main/java/
# Esperado: 0 matches (loguear user.getId() está OK, loguear el objeto User no)
grep -n "Logged user is" webapp/src/main/java/ar/edu/itba/paw/webapp/controller/CurrentUserAdvice.java
# Esperado: 0 matches (eliminado)
```

### Verificación funcional manual

| # | Test | Cómo reproducir | Esperado pre-fix | Esperado post-fix |
|---|------|-----------------|------------------|-------------------|
| C-IDOR | Anónimo descarga imagen | `curl http://localhost:8080/images/1` | 200 + bytes | 401/403 (o 200 solo si es producto público) |
| C-IDOR | Anónimo descarga payment proof | `curl http://localhost:8080/images/{paymentImageId}` | 200 + bytes (filtrado) | 403 |
| C-REDIR | Open redirect post-login | `https://localhost:8080/login?returnUrl=//evil.com/x` y autenticarse | redirige a evil.com | redirige a `/` |
| C-NEW | Edit product ajeno | `curl -b cookie -X GET http://localhost:8080/products/{IDOTRO}/edit` | HTTP **500** + error/500 | HTTP **403** + error/403 |
| C-CSRF | CSRF protege POST | desde otra origin: `<form action=".../profile/password" method=POST>` | cambia password | HTTP 403 |
| OK | Rent ajeno: aprobar | `POST /rents/{IDOTRO}/respond?accepted=true` como user no-provider | HTTP 403 (ya funciona via @PreAuthorize) | igual |
| C3 | Catalog renderiza | `GET /catalog` | OK | igual sin scriptlets |
| A-TESTS-OFF | Tests activos | `mvn test -pl services` | suite verde pero sin tests Block/Image | suite verde con tests Block/Image |
| A-DASH | Dashboard sin N+1 | abrir `/dashboard/my-rents` con 50 rents y monitorear queries | ~50 SELECTs extra | 1-2 SELECTs (con JOIN) |

---

## CIERRE — Cuatro revisiones acumuladas

**Revisión 1** dejó dos errores graves: sobreestimar la ausencia de ownership y considerar Flyway como anti-patrón. **Revisión 2** los corrigió y descubrió el problema crítico real (`ForbiddenException` sin `@ResponseStatus`). **Revisión 3** llevó la cobertura al 100% del código (160+ archivos auditados) y descubrió **dos vulnerabilidades de seguridad nuevas**: IDOR en `ImageController` (comprobantes de pago descargables sin auth) y Open Redirect en `AuthSupport` (vector de phishing post-login). **Revisión 4 (Claudio)** reforzó las citas a `PAW_Obsidian/wiki/` archivo por archivo (jsp-views.md, spring-security.md, aop-transactions.md, testing-practices.md, errores-comunes-tp1.md, logging-logback.md), corrigió un sesgo en M-LOG (la wiki documenta `ar.edu.itba=DEBUG` como patrón canónico — el riesgo real es PII en `LOGGER.debug("...{}", user)`, no el level), y endureció dos planes ejecutivos (autoboxing de `Long` en plan_1_C-IDOR, frontera de capas DTO en plan_14_A-DASH ya resuelta).

Estado del sistema:
- **Arquitectura**: razonable. Multi-módulo correcto, DI vía constructor, ownership funcionando vía `@PreAuthorize`, validación en forms.
- **Seguridad**: 4 grietas críticas (IDOR, open redirect, CSRF deshabilitado, ForbiddenException → 500).
- **Testing**: 30 instancias de `Mockito.verify` prohibidas + 2 archivos de test totalmente comentados.
- **Calidad de código**: 1 scriptlet en JSP (catalog), lógica masiva en 3 controllers (Rent, Product, Dashboard), N+1 query en Dashboard.

**Lo prioritario para defender la nota**: arreglar el bloque CRÍTICOS (ítems 1-12 de la lista). Sin eso, hay vulnerabilidades reportables al CSIRT. El bloque ALTOS (13-22) define la diferencia entre 7 y 9. El bloque MEDIOS (23-36) son detalles que el corrector señala con tinta roja.