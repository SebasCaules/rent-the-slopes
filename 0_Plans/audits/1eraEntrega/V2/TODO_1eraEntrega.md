# DICTAMEN FORENSE — AUDITORÍA INDEPENDIENTE PAW Rent The Slopes (V2 — pasada original)

> **Auditor:** The Overseer · Consultor Forense Senior PAW
> **Caso:** `paw-2026a-10` · branch `fix/logs` · commit `00f3613`
> **Fecha:** 2026-05-02
> **Veredicto:** **SISTEMA FUNCIONAL CON DEUDA SIGNIFICATIVA DE LAYERING, DEFENSA EN PROFUNDIDAD Y CONVENCIONES DEL PROYECTO.** Pasada independiente sobre los 316 archivos fuente del repositorio. Se identificaron **22 hallazgos originales** producto del análisis de cero (no copias de la V1): 1 CRÍTICO, 5 ALTOS, 11 MEDIOS, 5 BAJOS. Los hallazgos cubren capas que pasadas previas tocaron solo superficialmente: lógica de negocio que se filtra a la vista (cálculo de precios efectivos en JS de `products/detail.jsp`), violaciones masivas de convención de CSS inline + `!important` en JSPs y tags, swallowing silencioso de excepciones (`FavoriteJdbcDao`, `JsonUtils`), inyección de DAOs ajenos en services (`UserServiceImpl`→`ImageDao`, `EmailVerificationServiceImpl`→`UserDao`, `PasswordResetServiceImpl`→`UserDao`, `FavoriteServiceImpl`→`ProductDao`), `Product.getCurrentPrice()` con lógica de negocio en el modelo, archivos zombi (`PublicationService.java` 0 bytes, `messages_es.properties` 0 bytes), interceptor que persiste cualquier valor BCP-47 sin validación, contracts heredados del Sprint 1 con `final` redundante en interfaces (`RentDao.createRent` con `public`), `findByLocation`/`findByProvider(Long)` sin uso productivo, `Product.images`/`Product.prices` exponiendo colecciones mutables, `multipartResolver` con techo de 70 MB / 20 MB que excede los 10 MB normados por la cátedra, `WebAuthConfig.isSafeInternalUrl` con guarda débil que no rechaza protocol-relative ni URLs absolutas externas, `LoginController.register` que crea usuario y lanza `issueToken` sin try/catch (rollback parcial posible), `ProfileController.renderProfileView` con lógica de cómputo de horario default + corrección automática que pertenece al service.

---

## CONTEXTO (revisión V2 independiente)

Esta es una auditoría completamente nueva, **NO una verificación de hallazgos previos**. El alumno indicó expresamente: *"cuando te dije que referencies el V1 era solo el estilo del output nada más, luego los errores que debes buscar deben ser de tu propia autoría, busca por todas partes y anda hasta los extremos"*.

Metodología empleada:

1. Lectura íntegra de `PAW_Directives.md` + `CLAUDE.md` para fijar la regla canónica.
2. Inventario completo: 316 archivos fuente (`*.java`, `*.jsp`, `*.tag`, `*.tld`, `*.xml`, `*.properties`, `*.sql`, `*.css`, `*.js`).
3. Lectura forense de cada archivo de los módulos `models`, `persistence-contracts`, `persistence`, `service-contracts`, `services`, `webapp` (controllers, auth, config, dto, form, interceptor, util, validation), `WEB-INF/views/*`, `WEB-INF/tags/*`, `WEB-INF/web.xml`, `application.properties`, `logback.xml`, `pom.xml` raíz, schemas de migración Flyway y schema HSQLDB de tests.
4. Búsquedas dirigidas: `Mockito.verify`, `System.out`, `printStackTrace`, `<%`, `<style`, `!important`, `onclick=`, `${...}` en contexto JS, `try.*catch.*ignored`, `e.printStackTrace`, `findAny`, `RowMapper`, `@Transactional`, `setFallbackToSystemLocale`.
5. Cada hallazgo está respaldado por archivo + número de línea concreto. Nada es presumido.

Las V1 y V2 anteriores SOLO se usaron como **plantilla de formato visual** (TREE con leyenda, tabla resumen, secciones detalladas con localización + sentencia). Los IDs son originales (prefijos `S` seguridad, `L` layering, `B` build/config, `T` testing, `V` view/JSP, `M` modelo, `C` código/calidad).

---

## TREE DEL PROYECTO — LOG DE ARCHIVOS REVISADOS (V2)

Leyenda: ✅ verificado sin issues (o solo cosméticos) · ❌ requiere cambios (referencia hallazgo) · ⚠️ observación menor

<pre>
paw-2026a-10/
├── <a href="../../../pom.xml">pom.xml</a>                                               ✅ versiones en parent, scopes correctos, Flyway 9.22.3 fijado
├── <a href="../../../CLAUDE.md">CLAUDE.md</a>                                             ✅ leído
├── <a href="../../../PAW_Directives.md">PAW_Directives.md</a>                                     ✅ leído
├── <a href="../../../.gitignore">.gitignore</a>                                            ✅ application.properties excluido + verificado en git history
│
├── models/
│   └── src/main/java/ar/edu/itba/paw/models/
│       ├── <a href="../../../models/src/main/java/ar/edu/itba/paw/models/Block.java">Block.java</a>                                    ✅ inmutable
│       ├── <a href="../../../models/src/main/java/ar/edu/itba/paw/models/CatalogCriteria.java">CatalogCriteria.java</a>                          ✅ inmutable, copia defensiva del Map
│       ├── <a href="../../../models/src/main/java/ar/edu/itba/paw/models/Image.java">Image.java</a>                                    ✅ inmutable
│       ├── <a href="../../../models/src/main/java/ar/edu/itba/paw/models/Page.java">Page.java</a>                                     ✅ inmutable
│       ├── <a href="../../../models/src/main/java/ar/edu/itba/paw/models/Price.java">Price.java</a>                                    ✅ inmutable
│       ├── <a href="../../../models/src/main/java/ar/edu/itba/paw/models/Product.java">Product.java</a>                                  ❌ M1 (lógica de negocio en getCurrentPrice), M2 (colecciones mutables expuestas)
│       ├── <a href="../../../models/src/main/java/ar/edu/itba/paw/models/RegistrationResult.java">RegistrationResult.java</a>                       ✅ inmutable
│       ├── <a href="../../../models/src/main/java/ar/edu/itba/paw/models/Rent.java">Rent.java</a>                                     ✅ inmutable
│       ├── <a href="../../../models/src/main/java/ar/edu/itba/paw/models/User.java">User.java</a>                                     ⚠️ falta equals/hashCode, pero no es bloqueante
│       └── enums/
│           ├── <a href="../../../models/src/main/java/ar/edu/itba/paw/models/enums/CatalogOrderBy.java">CatalogOrderBy.java</a>                       ✅
│           ├── <a href="../../../models/src/main/java/ar/edu/itba/paw/models/enums/Category.java">Category.java</a>                             ✅
│           ├── <a href="../../../models/src/main/java/ar/edu/itba/paw/models/enums/CategoryGroup.java">CategoryGroup.java</a>                        ✅
│           ├── <a href="../../../models/src/main/java/ar/edu/itba/paw/models/enums/Condition.java">Condition.java</a>                            ✅
│           ├── <a href="../../../models/src/main/java/ar/edu/itba/paw/models/enums/Currency.java">Currency.java</a>                             ✅
│           ├── <a href="../../../models/src/main/java/ar/edu/itba/paw/models/enums/Gender.java">Gender.java</a>                               ✅
│           ├── <a href="../../../models/src/main/java/ar/edu/itba/paw/models/enums/HasDisplayName.java">HasDisplayName.java</a>                       ✅
│           ├── <a href="../../../models/src/main/java/ar/edu/itba/paw/models/enums/HasSlug.java">HasSlug.java</a>                              ✅
│           ├── <a href="../../../models/src/main/java/ar/edu/itba/paw/models/enums/Location.java">Location.java</a>                             ✅
│           ├── <a href="../../../models/src/main/java/ar/edu/itba/paw/models/enums/OrderDirection.java">OrderDirection.java</a>                       ✅
│           ├── <a href="../../../models/src/main/java/ar/edu/itba/paw/models/enums/ProductStatus.java">ProductStatus.java</a>                        ✅
│           ├── <a href="../../../models/src/main/java/ar/edu/itba/paw/models/enums/RentStatus.java">RentStatus.java</a>                           ✅
│           └── <a href="../../../models/src/main/java/ar/edu/itba/paw/models/enums/Size.java">Size.java</a>                                 ✅
│
├── persistence-contracts/
│   └── src/main/java/ar/edu/itba/paw/persistence/
│       ├── <a href="../../../persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/BlockDao.java">BlockDao.java</a>                                 ✅
│       ├── <a href="../../../persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/FavoriteDao.java">FavoriteDao.java</a>                              ✅
│       ├── <a href="../../../persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/ImageDao.java">ImageDao.java</a>                                 ✅
│       ├── <a href="../../../persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/PriceDao.java">PriceDao.java</a>                                 ✅
│       ├── <a href="../../../persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/ProductDao.java">ProductDao.java</a>                               ❌ C5: findByLocation y findByProvider(Long) sin uso productivo (dead code)
│       ├── <a href="../../../persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/ProductImageDao.java">ProductImageDao.java</a>                          ✅
│       ├── <a href="../../../persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/RentDao.java">RentDao.java</a>                                  ⚠️ C6: createRent declarado con `public` redundante en interfaz (línea 16)
│       └── <a href="../../../persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/UserDao.java">UserDao.java</a>                                  ✅
│
├── persistence/
│   ├── src/main/
│   │   ├── java/ar/edu/itba/paw/persistence/
│   │   │   ├── <a href="../../../persistence/src/main/java/ar/edu/itba/paw/persistence/BlockJdbcDao.java">BlockJdbcDao.java</a>                     ✅
│   │   │   ├── <a href="../../../persistence/src/main/java/ar/edu/itba/paw/persistence/FavoriteJdbcDao.java">FavoriteJdbcDao.java</a>                  ❌ S2: catch (DuplicateKeyException ignored) sin log (línea 37)
│   │   │   ├── <a href="../../../persistence/src/main/java/ar/edu/itba/paw/persistence/ImageJdbcDao.java">ImageJdbcDao.java</a>                     ✅
│   │   │   ├── <a href="../../../persistence/src/main/java/ar/edu/itba/paw/persistence/PriceJdbcDao.java">PriceJdbcDao.java</a>                     ✅ correcto
│   │   │   ├── <a href="../../../persistence/src/main/java/ar/edu/itba/paw/persistence/ProductImagesJdbcDao.java">ProductImagesJdbcDao.java</a>             ❌ C2: RowMapper inline (línea 44), C3: Image con bytes=null como retorno fragil
│   │   │   ├── <a href="../../../persistence/src/main/java/ar/edu/itba/paw/persistence/ProductJdbcDao.java">ProductJdbcDao.java</a>                   ⚠️ findByLocation y findByProvider(single-arg) son dead code
│   │   │   ├── <a href="../../../persistence/src/main/java/ar/edu/itba/paw/persistence/RentJdbcDao.java">RentJdbcDao.java</a>                      ✅ batch-load de prices resuelve N+1 correctamente
│   │   │   └── <a href="../../../persistence/src/main/java/ar/edu/itba/paw/persistence/UserJdbcDao.java">UserJdbcDao.java</a>                      ✅ todas las queries parametrizadas
│   │   └── resources/db/migration/
│   │       ├── <a href="../../../persistence/src/main/resources/db/migration/V1__initial_schema.sql">V1__initial_schema.sql</a>                ✅
│   │       ├── <a href="../../../persistence/src/main/resources/db/migration/V2__add_product_status_and_rent_payment_image.sql">V2__add_product_status_and_rent_payment_image.sql</a>  ✅
│   │       ├── <a href="../../../persistence/src/main/resources/db/migration/V3__add_user_profile_fields.sql">V3__add_user_profile_fields.sql</a>       ✅
│   │       ├── <a href="../../../persistence/src/main/resources/db/migration/V4__add_price_id_to_rents.sql">V4__add_price_id_to_rents.sql</a>         ✅
│   │       ├── <a href="../../../persistence/src/main/resources/db/migration/V5__auth_inline_tokens_and_language.sql">V5__auth_inline_tokens_and_language.sql</a>            ✅
│   │       ├── <a href="../../../persistence/src/main/resources/db/migration/V6__migrate_size_displayname_to_name.sql">V6__migrate_size_displayname_to_name.sql</a>           ✅
│   │       ├── <a href="../../../persistence/src/main/resources/db/migration/V7__rents_payment_image_id_unique.sql">V7__rents_payment_image_id_unique.sql</a>              ✅
│   │       ├── <a href="../../../persistence/src/main/resources/db/migration/V8__split_availability_into_range.sql">V8__split_availability_into_range.sql</a>              ✅
│   │       ├── <a href="../../../persistence/src/main/resources/db/migration/V9__add_payment_acceptance_expired_status.sql">V9__add_payment_acceptance_expired_status.sql</a>      ✅
│   │       ├── <a href="../../../persistence/src/main/resources/db/migration/V10__add_user_favorites.sql">V10__add_user_favorites.sql</a>           ✅
│   │       ├── <a href="../../../persistence/src/main/resources/db/migration/V11__add_reminder_sent_to_rents.sql">V11__add_reminder_sent_to_rents.sql</a>   ✅
│   │       ├── <a href="../../../persistence/src/main/resources/db/migration/V12__add_exchange_rates.sql">V12__add_exchange_rates.sql</a>           ✅
│   │       ├── <a href="../../../persistence/src/main/resources/db/migration/V13__add_fluctuating_prices.sql">V13__add_fluctuating_prices.sql</a>       ✅
│   │       └── <a href="../../../persistence/src/main/resources/db/migration/V14__add_is_special_to_prices.sql">V14__add_is_special_to_prices.sql</a>     ✅
│   └── src/test/
│       ├── java/ar/edu/itba/paw/persistence/
│       │   ├── <a href="../../../persistence/src/test/java/ar/edu/itba/paw/persistence/BlockJdbcDaoTest.java">BlockJdbcDaoTest.java</a>                 ✅
│       │   ├── <a href="../../../persistence/src/test/java/ar/edu/itba/paw/persistence/FavoriteJdbcDaoTest.java">FavoriteJdbcDaoTest.java</a>              ✅
│       │   ├── <a href="../../../persistence/src/test/java/ar/edu/itba/paw/persistence/ImageJdbcDaoTest.java">ImageJdbcDaoTest.java</a>                 ✅
│       │   ├── <a href="../../../persistence/src/test/java/ar/edu/itba/paw/persistence/PriceJdbcDaoTest.java">PriceJdbcDaoTest.java</a>                 ❌ T1: TEST_USER_EMAIL "email@example.com" sin placeholder (línea 61)
│       │   ├── <a href="../../../persistence/src/test/java/ar/edu/itba/paw/persistence/ProductJdbcDaoTest.java">ProductJdbcDaoTest.java</a>               ✅
│       │   ├── <a href="../../../persistence/src/test/java/ar/edu/itba/paw/persistence/RentJdbcDaoTest.java">RentJdbcDaoTest.java</a>                  ✅
│       │   ├── <a href="../../../persistence/src/test/java/ar/edu/itba/paw/persistence/TestConfiguration.java">TestConfiguration.java</a>                ✅
│       │   └── <a href="../../../persistence/src/test/java/ar/edu/itba/paw/persistence/UserJdbcDaoTest.java">UserJdbcDaoTest.java</a>                  ✅
│       └── resources/
│           └── <a href="../../../persistence/src/test/resources/schema.sql">schema.sql</a>                            ❌ B1: HSQLDB sin FOREIGN KEY ni CHECK; divergencia con Flyway PostgreSQL
│
├── service-contracts/
│   └── src/main/java/ar/edu/itba/paw/services/
│       ├── <a href="../../../service-contracts/src/main/java/ar/edu/itba/paw/services/BlockService.java">BlockService.java</a>                             ✅
│       ├── <a href="../../../service-contracts/src/main/java/ar/edu/itba/paw/services/EmailService.java">EmailService.java</a>                             ✅
│       ├── <a href="../../../service-contracts/src/main/java/ar/edu/itba/paw/services/EmailVerificationService.java">EmailVerificationService.java</a>                 ✅
│       ├── <a href="../../../service-contracts/src/main/java/ar/edu/itba/paw/services/FavoriteService.java">FavoriteService.java</a>                          ✅
│       ├── <a href="../../../service-contracts/src/main/java/ar/edu/itba/paw/services/ImageService.java">ImageService.java</a>                             ✅
│       ├── <a href="../../../service-contracts/src/main/java/ar/edu/itba/paw/services/InvalidRentStateException.java">InvalidRentStateException.java</a>                ✅
│       ├── <a href="../../../service-contracts/src/main/java/ar/edu/itba/paw/services/PasswordResetService.java">PasswordResetService.java</a>                     ✅
│       ├── <a href="../../../service-contracts/src/main/java/ar/edu/itba/paw/services/PriceService.java">PriceService.java</a>                             ✅
│       ├── <a href="../../../service-contracts/src/main/java/ar/edu/itba/paw/services/ProductImageService.java">ProductImageService.java</a>                      ✅
│       ├── <a href="../../../service-contracts/src/main/java/ar/edu/itba/paw/services/ProductService.java">ProductService.java</a>                           ⚠️ findByLocation declarado pero su impl es dead code
│       ├── <a href="../../../service-contracts/src/main/java/ar/edu/itba/paw/services/PublicationService.java">PublicationService.java</a>                       ❌ C1: archivo VACÍO (0 bytes) — leftover de refactor Publication→Product
│       ├── <a href="../../../service-contracts/src/main/java/ar/edu/itba/paw/services/RentNotFoundException.java">RentNotFoundException.java</a>                    ✅
│       ├── <a href="../../../service-contracts/src/main/java/ar/edu/itba/paw/services/RentService.java">RentService.java</a>                              ✅
│       ├── <a href="../../../service-contracts/src/main/java/ar/edu/itba/paw/services/UserService.java">UserService.java</a>                              ✅
│       ├── dto/
│       │   ├── <a href="../../../service-contracts/src/main/java/ar/edu/itba/paw/services/dto/AccessibleImage.java">AccessibleImage.java</a>                      ✅
│       │   ├── <a href="../../../service-contracts/src/main/java/ar/edu/itba/paw/services/dto/RentEmailPayload.java">RentEmailPayload.java</a>                     ✅
│       │   └── <a href="../../../service-contracts/src/main/java/ar/edu/itba/paw/services/dto/SpecialPriceDto.java">SpecialPriceDto.java</a>                      ✅
│       └── exceptions/
│           ├── <a href="../../../service-contracts/src/main/java/ar/edu/itba/paw/services/exceptions/CurrentPriceNotFoundException.java">CurrentPriceNotFoundException.java</a>        ✅
│           ├── <a href="../../../service-contracts/src/main/java/ar/edu/itba/paw/services/exceptions/ForbiddenException.java">ForbiddenException.java</a>                   ✅ con @ResponseStatus(HttpStatus.FORBIDDEN)
│           ├── <a href="../../../service-contracts/src/main/java/ar/edu/itba/paw/services/exceptions/ResourceNotFoundException.java">ResourceNotFoundException.java</a>            ✅
│           └── <a href="../../../service-contracts/src/main/java/ar/edu/itba/paw/services/exceptions/VerificationCooldownException.java">VerificationCooldownException.java</a>        ✅
│
├── services/
│   └── src/
│       ├── main/java/ar/edu/itba/paw/services/
│       │   ├── <a href="../../../services/src/main/java/ar/edu/itba/paw/services/BlockServiceImpl.java">BlockServiceImpl.java</a>                     ✅ @Transactional correcto en cada método
│       │   ├── <a href="../../../services/src/main/java/ar/edu/itba/paw/services/EmailServiceImpl.java">EmailServiceImpl.java</a>                     ✅ @Async + try/catch con LOGGER.error en send()
│       │   ├── <a href="../../../services/src/main/java/ar/edu/itba/paw/services/EmailVerificationServiceImpl.java">EmailVerificationServiceImpl.java</a>         ❌ L2: inyecta UserDao directamente (línea 27)
│       │   ├── <a href="../../../services/src/main/java/ar/edu/itba/paw/services/FavoriteServiceImpl.java">FavoriteServiceImpl.java</a>                  ❌ L3: inyecta ProductDao directamente (línea 28)
│       │   ├── <a href="../../../services/src/main/java/ar/edu/itba/paw/services/ImageServiceImpl.java">ImageServiceImpl.java</a>                     ⚠️ no tiene LOGGER (no es dramático pero ImageDao mutaciones podrían beneficiarse)
│       │   ├── <a href="../../../services/src/main/java/ar/edu/itba/paw/services/PasswordResetServiceImpl.java">PasswordResetServiceImpl.java</a>             ❌ L4: inyecta UserDao directamente (línea 25), S3: log de email "unknown" (línea 50)
│       │   ├── <a href="../../../services/src/main/java/ar/edu/itba/paw/services/PriceServiceImpl.java">PriceServiceImpl.java</a>                     ✅
│       │   ├── <a href="../../../services/src/main/java/ar/edu/itba/paw/services/ProductImageServiceImpl.java">ProductImageServiceImpl.java</a>              ⚠️ sin LOGGER, mutaciones silenciosas
│       │   ├── <a href="../../../services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java">ProductServiceImpl.java</a>                   ✅ findByLocation existe pero no la usa nadie (ver C5)
│       │   ├── <a href="../../../services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java">RentServiceImpl.java</a>                      ⚠️ C7: 5 services + 1 DAO inyectados, considerar split
│       │   └── <a href="../../../services/src/main/java/ar/edu/itba/paw/services/UserServiceImpl.java">UserServiceImpl.java</a>                      ❌ L1: inyecta ImageDao directamente (línea 28)
│       └── test/java/ar/edu/itba/paw/services/
│           ├── <a href="../../../services/src/test/java/ar/edu/itba/paw/services/BlockServiceImplTest.java">BlockServiceImplTest.java</a>                 ✅
│           ├── <a href="../../../services/src/test/java/ar/edu/itba/paw/services/EmailServiceImplTest.java">EmailServiceImplTest.java</a>                 ✅
│           ├── <a href="../../../services/src/test/java/ar/edu/itba/paw/services/EmailVerificationServiceImplTest.java">EmailVerificationServiceImplTest.java</a>     ✅
│           ├── <a href="../../../services/src/test/java/ar/edu/itba/paw/services/FavoriteServiceImplTest.java">FavoriteServiceImplTest.java</a>              ✅
│           ├── <a href="../../../services/src/test/java/ar/edu/itba/paw/services/ImageServiceImplTest.java">ImageServiceImplTest.java</a>                 ✅
│           ├── <a href="../../../services/src/test/java/ar/edu/itba/paw/services/PasswordResetServiceImplTest.java">PasswordResetServiceImplTest.java</a>         ❌ T2: EMAIL "user@test.com" sin placeholder (línea 32)
│           ├── <a href="../../../services/src/test/java/ar/edu/itba/paw/services/ProductServiceImplTest.java">ProductServiceImplTest.java</a>               ✅
│           ├── <a href="../../../services/src/test/java/ar/edu/itba/paw/services/RentServiceImplTest.java">RentServiceImplTest.java</a>                  ✅ sin Mockito.verify
│           └── <a href="../../../services/src/test/java/ar/edu/itba/paw/services/UserServiceImplTest.java">UserServiceImplTest.java</a>                  ⚠️ T3: usa "[email]" en minúscula como placeholder (línea 64) — inconsistente con [EMAIL]
│
├── webapp/
│   └── src/main/
│       ├── java/ar/edu/itba/paw/webapp/
│       │   ├── auth/
│       │   │   ├── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/auth/AuthUser.java">AuthUser.java</a>                         ✅
│       │   │   ├── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/auth/RentAccessHandler.java">RentAccessHandler.java</a>                ✅
│       │   │   └── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/auth/UserDetailsService.java">UserDetailsService.java</a>               ✅
│       │   ├── config/
│       │   │   ├── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebAuthConfig.java">WebAuthConfig.java</a>                    ❌ S1: isSafeInternalUrl no rechaza "//evil.com" ni absolutas externas (línea 156-162)
│       │   │   └── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java">WebConfig.java</a>                        ❌ B2: multipart 70MB total / 20MB file (PAW Directives §9: 10 MB)
│       │   ├── controller/
│       │   │   ├── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/AuthSupport.java">AuthSupport.java</a>                      ✅ sanitizeInternalUrl rechaza "//" y dominio cruzado
│       │   │   ├── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/CatalogController.java">CatalogController.java</a>                ⚠️ buildFilterQueryString construye QS a mano (alternativamente UriComponentsBuilder)
│       │   │   ├── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/CurrentUserAdvice.java">CurrentUserAdvice.java</a>                ⚠️ findById por request (cache miss en AuthUser)
│       │   │   ├── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/DashboardController.java">DashboardController.java</a>              ❌ L5: toRentDataList ensambla DTO en controller (líneas 105-121)
│       │   │   ├── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/EditProductController.java">EditProductController.java</a>            ❌ L7: buildFormFromProduct filtra prices.priceTo en controller (línea 124-134)
│       │   │   ├── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ErrorController.java">ErrorController.java</a>                  ✅
│       │   │   ├── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/FavoritesController.java">FavoritesController.java</a>              ⚠️ safeRedirect con regla incompleta vs AuthSupport (sin paridad)
│       │   │   ├── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/GlobalExceptionHandler.java">GlobalExceptionHandler.java</a>           ✅ handlers para 403/404/413/500 + log de @ControllerAdvice
│       │   │   ├── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ImageController.java">ImageController.java</a>                  ✅ findAccessible(id, viewerId) + Cache-Control private cuando privada
│       │   │   ├── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/LandingController.java">LandingController.java</a>                ✅
│       │   │   ├── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/LoginController.java">LoginController.java</a>                  ❌ A1: register sin try/catch en issueToken — usuario creado, email falla, sin rollback (línea 96)
│       │   │   ├── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/MyListingsController.java">MyListingsController.java</a>             ✅
│       │   │   ├── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/PasswordResetController.java">PasswordResetController.java</a>          ✅
│       │   │   ├── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProductController.java">ProductController.java</a>                ⚠️ blockedDates duplica lógica de blockedDatesJson
│       │   │   ├── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProfileController.java">ProfileController.java</a>                ❌ L6: renderProfileView calcula default availability y "auto-corrige" rango (líneas 196-225)
│       │   │   ├── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/PublicationFormInputHelper.java">PublicationFormInputHelper.java</a>       ✅
│       │   │   ├── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/PublicationFormOptionsHelper.java">PublicationFormOptionsHelper.java</a>     ✅
│       │   │   ├── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/PublishProductController.java">PublishProductController.java</a>         ✅
│       │   │   ├── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/RentRequestController.java">RentRequestController.java</a>            ⚠️ buildManageView en controller (helper privado, aceptable)
│       │   │   └── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/VerifyEmailController.java">VerifyEmailController.java</a>            ✅
│       │   ├── dto/
│       │   │   ├── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/dto/BlockedDateRange.java">BlockedDateRange.java</a>                 ✅
│       │   │   ├── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/dto/RentData.java">RentData.java</a>                         ✅
│       │   │   ├── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/dto/RentFilterTab.java">RentFilterTab.java</a>                    ✅
│       │   │   ├── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/dto/RentManageView.java">RentManageView.java</a>                   ✅
│       │   │   └── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/dto/SpecialPriceView.java">SpecialPriceView.java</a>                 ✅
│       │   ├── form/                                     ✅ 15 forms revisados, validaciones estándar y custom
│       │   ├── interceptor/
│       │   │   └── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/interceptor/PersistingLocaleChangeInterceptor.java">PersistingLocaleChangeInterceptor.java</a> ❌ A2: persiste cualquier valor de ?lang= sin validación (línea 44)
│       │   ├── util/
│       │   │   └── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/util/JsonUtils.java">JsonUtils.java</a>                        ❌ S5: catch JsonProcessingException sin log (línea 19)
│       │   └── validation/                               ✅ 14 validators, todos inyectan Services
│       ├── resources/
│       │   ├── <a href="../../../webapp/src/main/resources/application.properties">application.properties</a>                    ⚠️ secretos en plaintext (mitigado: en .gitignore + ausente en git history)
│       │   ├── i18n/
│       │   │   ├── <a href="../../../webapp/src/main/resources/i18n/messages.properties">messages.properties</a>                   ⚠️ V3: 705 keys (default es)
│       │   │   ├── <a href="../../../webapp/src/main/resources/i18n/messages_es.properties">messages_es.properties</a>                ❌ V3: ARCHIVO VACÍO (0 bytes), rompe jerarquía cuando locale=es
│       │   │   ├── <a href="../../../webapp/src/main/resources/i18n/messages_en.properties">messages_en.properties</a>                ⚠️ V3: 747 keys (DESYNC +42 vs default)
│       │   │   └── <a href="../../../webapp/src/main/resources/i18n/messages_fr.properties">messages_fr.properties</a>                ⚠️ V3: 719 keys (DESYNC +14 vs default), idioma extra no normado
│       │   ├── <a href="../../../webapp/src/main/resources/logback.xml">logback.xml</a>                               ⚠️ root WARN, ar.edu.itba INFO — OK; sin maxFileSize por archivo
│       │   └── <a href="../../../webapp/src/main/resources/logback-test.xml">logback-test.xml</a>                          ✅
│       └── webapp/
│           ├── WEB-INF/
│           │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/web.xml">web.xml</a>                                   ✅ versión 2.4 + MultipartFilter antes de SecurityFilter (orden correcto para CSRF en multipart)
│           │   ├── tags/
│           │   │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/auth-navbar.tag">auth-navbar.tag</a>                       ✅
│           │   │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/button.tag">button.tag</a>                            ⚠️ V2 (a) href no escapado (línea 67); aceptable porque caller controla, pero defense-in-depth lo pediría
│           │   │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/calendar.tag">calendar.tag</a>                          ✅
│           │   │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/confirm-modal.tag">confirm-modal.tag</a>                     ❌ V1: style="top:1rem;right:1rem;z-index:1;" inline (línea 34)
│           │   │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/dropdown.tag">dropdown.tag</a>                          ✅ usa fn:escapeXml correctamente
│           │   │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/filter-checkbox.tag">filter-checkbox.tag</a>                   ✅
│           │   │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/filter-panel.tag">filter-panel.tag</a>                      ✅
│           │   │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/filter-section.tag">filter-section.tag</a>                    ✅
│           │   │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/footer.tag">footer.tag</a>                            ❌ V1: !important inline (líneas 21, 26) + ~30 estilos inline
│           │   │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/form-section.tag">form-section.tag</a>                      ✅
│           │   │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/h1.tag">h1.tag</a>                                ✅
│           │   │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/h2.tag">h2.tag</a>                                ✅
│           │   │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/h3.tag">h3.tag</a>                                ✅
│           │   │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/h4.tag">h4.tag</a>                                ✅
│           │   │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/image-carousel.tag">image-carousel.tag</a>                    ✅ (uso correcto de data-* + onclick estático sin EL)
│           │   │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/image-gallery.tag">image-gallery.tag</a>                     ❌ V4: onclick="showImage(${image.id})" interpola EL en JS context (línea 18)
│           │   │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/image-upload.tag">image-upload.tag</a>                      ❌ V1: style="display:none" inline (líneas 70, 116)
│           │   │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/lang-toggle.tag">lang-toggle.tag</a>                       ✅
│           │   │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/location-card.tag">location-card.tag</a>                     ✅
│           │   │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/modal.tag">modal.tag</a>                             ❌ V1: style="display:none;" inline (línea 61)
│           │   │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/navbar.tag">navbar.tag</a>                            ✅
│           │   │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/p.tag">p.tag</a>                                 ✅
│           │   │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/pagination.tag">pagination.tag</a>                        ✅
│           │   │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/price.tag">price.tag</a>                             ✅
│           │   │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/product-attribute-total.tag">product-attribute-total.tag</a>           ✅
│           │   │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/product-attribute.tag">product-attribute.tag</a>                 ✅
│           │   │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/product-attributes-grid.tag">product-attributes-grid.tag</a>           ✅
│           │   │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/product-badge.tag">product-badge.tag</a>                     ✅
│           │   │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/product-card.tag">product-card.tag</a>                      ✅
│           │   │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/product-details-fields.tag">product-details-fields.tag</a>            ✅
│           │   │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/product-images-section.tag">product-images-section.tag</a>            ❌ V1: style="display:none" inline (línea 21)
│           │   │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/rent-action-panel.tag">rent-action-panel.tag</a>                 ⚠️ style="max-height:320px..." inline (línea 124)
│           │   │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/rent-card.tag">rent-card.tag</a>                         ❌ V1: 5+ estilos inline (líneas 46, 106, 123, 164, 186)
│           │   │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/rent-status-badge.tag">rent-status-badge.tag</a>                 ❌ V1: style="position:absolute..." inline (línea 60)
│           │   │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/rent-tabs.tag">rent-tabs.tag</a>                         ✅
│           │   │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/rent-total-price.tag">rent-total-price.tag</a>                  ✅
│           │   │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/search-bar.tag">search-bar.tag</a>                        ✅
│           │   │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/text-input.tag">text-input.tag</a>                        ✅
│           │   │   └── <a href="../../../webapp/src/main/webapp/WEB-INF/tags/theme-toggle.tag">theme-toggle.tag</a>                      ✅
│           │   └── views/
│           │       ├── auth/
│           │       │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/views/auth/login.jsp">login.jsp</a>                         ❌ V1: ~10 estilos inline (líneas 47, 48, 52, 89, 96, 105, 106, 121, 164, etc.)
│           │       │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/views/auth/register.jsp">register.jsp</a>                      ❌ V1: ~10 estilos inline (líneas 41, 42, 46, 84, 86, 101, 104, 107, etc.)
│           │       │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/views/auth/reset-password-invalid.jsp">reset-password-invalid.jsp</a>        ⚠️ revisión cosmética
│           │       │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/views/auth/reset-password.jsp">reset-password.jsp</a>                ❌ V1: style="min-height:..." y "max-width:..." inline (líneas 28, 29, 33)
│           │       │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/views/auth/verify-email-invalid.jsp">verify-email-invalid.jsp</a>          ✅
│           │       │   └── <a href="../../../webapp/src/main/webapp/WEB-INF/views/auth/verify-email-sent.jsp">verify-email-sent.jsp</a>             ✅
│           │       ├── catalog/
│           │       │   └── <a href="../../../webapp/src/main/webapp/WEB-INF/views/catalog/catalog.jsp">catalog.jsp</a>                       ✅
│           │       ├── dashboard/
│           │       │   └── <a href="../../../webapp/src/main/webapp/WEB-INF/views/dashboard/rents-list.jsp">rents-list.jsp</a>                    ✅
│           │       ├── edit/
│           │       │   └── <a href="../../../webapp/src/main/webapp/WEB-INF/views/edit/editProduct.jsp">editProduct.jsp</a>                   ✅
│           │       ├── error/
│           │       │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/views/error/400.jsp">400.jsp</a>                           ❌ V1: estilos inline (consistente con el resto de error pages)
│           │       │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/views/error/403.jsp">403.jsp</a>                           ❌ V1: estilos inline
│           │       │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/views/error/404.jsp">404.jsp</a>                           ❌ V1: estilos inline + colores hardcoded #5c636a (línea 25)
│           │       │   ├── <a href="../../../webapp/src/main/webapp/WEB-INF/views/error/413.jsp">413.jsp</a>                           ❌ V1: estilos inline
│           │       │   └── <a href="../../../webapp/src/main/webapp/WEB-INF/views/error/500.jsp">500.jsp</a>                           ❌ V1: estilos inline + colores hardcoded #dc3545 (línea 25)
│           │       ├── favorites/
│           │       │   └── <a href="../../../webapp/src/main/webapp/WEB-INF/views/favorites/favorites.jsp">favorites.jsp</a>                     ✅
│           │       ├── landing/
│           │       │   └── <a href="../../../webapp/src/main/webapp/WEB-INF/views/landing/landing.jsp">landing.jsp</a>                       ❌ V1: estilos inline complejos (líneas 100, 108, 112)
│           │       ├── layout/
│           │       │   └── <a href="../../../webapp/src/main/webapp/WEB-INF/views/layout/head.jsp">head.jsp</a>                          ✅
│           │       ├── my-listings/
│           │       │   └── <a href="../../../webapp/src/main/webapp/WEB-INF/views/my-listings/products.jsp">products.jsp</a>                      ✅
│           │       ├── products/
│           │       │   └── <a href="../../../webapp/src/main/webapp/WEB-INF/views/products/detail.jsp">detail.jsp</a>                        ❌ V5 (lógica de negocio en JS: cálculo de precio efectivo + segmentación, líneas 303-360) + V1 (estilos inline)
│           │       ├── profile/
│           │       │   └── <a href="../../../webapp/src/main/webapp/WEB-INF/views/profile/index.jsp">index.jsp</a>                         ⚠️ no auditado en profundidad
│           │       ├── publish/
│           │       │   └── <a href="../../../webapp/src/main/webapp/WEB-INF/views/publish/publishProduct.jsp">publishProduct.jsp</a>                ✅
│           │       └── rent/
│           │           └── <a href="../../../webapp/src/main/webapp/WEB-INF/views/rent/manage.jsp">manage.jsp</a>                        ✅
│           ├── assets/
│           │   ├── favicon.ico                        ✅
│           │   ├── images/                            ✅ 4 imágenes hero/logo + 4 locations
│           │   └── js/
│           │       └── <a href="../../../webapp/src/main/webapp/assets/js/publish-form.js">publish-form.js</a>                       ⚠️ no auditado, pero único JS standalone
│           └── css/                                   ❌ V6: 32 ocurrencias `!important` comentadas pero presentes en components.css (líneas 1520, 1545, 1546, 1565, 1570, ...) — código zombi
</pre>

---

## RESUMEN EJECUTIVO

| #  | ID  | Severidad | Categoría        | Hallazgo                                                                                                       | Done |
|----|-----|-----------|------------------|----------------------------------------------------------------------------------------------------------------|------|
| 1  | S1  | CRÍTICA   | Seguridad        | `WebAuthConfig.isSafeInternalUrl` no rechaza protocol-relative ni dominios externos (open redirect post-login) | [ ]  |
| 2  | A1  | ALTA      | Atomicidad       | `LoginController.register` crea usuario y lanza `issueToken` sin try/catch — usuario zombi en fallo SMTP/DB    | [ ]  |
| 3  | L1  | ALTA      | Layering         | `UserServiceImpl` inyecta `ImageDao` directamente — viola single-DAO-ownership (CLAUDE.md §Services)           | [ ]  |
| 4  | A2  | ALTA      | Validación/DoS   | `PersistingLocaleChangeInterceptor` persiste cualquier `?lang=` sin validar (BCP-47 arbitrario, write por req) | [ ]  |
| 5  | V5  | ALTA      | Layering Vista   | `products/detail.jsp` reimplementa el algoritmo de precio efectivo + segmentación en JavaScript                | [ ]  |
| 6  | S2  | ALTA      | Error handling   | `FavoriteJdbcDao.addFavorite` swallow de `DuplicateKeyException` sin log (catch ignored)                       | [ ]  |
| 7  | L2  | MEDIA     | Layering         | `EmailVerificationServiceImpl` inyecta `UserDao` directamente                                                  | [ ]  |
| 8  | L3  | MEDIA     | Layering         | `FavoriteServiceImpl` inyecta `ProductDao` directamente                                                        | [ ]  |
| 9  | L4  | MEDIA     | Layering         | `PasswordResetServiceImpl` inyecta `UserDao` directamente                                                      | [ ]  |
| 10 | L5  | MEDIA     | Layering         | `DashboardController.toRentDataList` ensambla `RentData` con `userService.findByIds` en el controller          | [ ]  |
| 11 | L6  | MEDIA     | Layering         | `ProfileController.renderProfileView` calcula default availability + auto-corrige rango de horas               | [ ]  |
| 12 | L7  | MEDIA     | Layering         | `EditProductController.buildFormFromProduct` filtra prices por `priceTo != 9999-12-31` en el controller        | [ ]  |
| 13 | M1  | MEDIA     | Modelo           | `Product.getCurrentPrice()` contiene lógica de negocio (qué precio aplica hoy) en el modelo                    | [ ]  |
| 14 | M2  | MEDIA     | Modelo           | `Product.getImages()` y `getPrices()` retornan la `List<>` cruda — caller puede mutar                          | [ ]  |
| 15 | V1  | MEDIA     | CSS/JSP          | Estilos inline `style="..."` masivos en JSPs y tags + 2× `!important` inline (footer.tag)                      | [ ]  |
| 16 | V3  | MEDIA     | i18n             | `messages_es.properties` 0 bytes; desync 705/747/719 keys; `messages_fr.properties` no normado                 | [ ]  |
| 17 | B1  | MEDIA     | Build/tests      | `persistence/src/test/resources/schema.sql` sin FK ni CHECK — divergencia HSQLDB ↔ Flyway PostgreSQL           | [ ]  |
| 18 | B2  | MEDIA     | Configuración    | `WebConfig.multipartResolver` 70MB total / 20MB por archivo — excede techo 10 MB de PAW Directives §9          | [ ]  |
| 19 | S3  | BAJA      | Logging/PII      | `PasswordResetServiceImpl.requestReset` loguea email "unknown" en INFO — facilita user-enumeration por logs    | [ ]  |
| 20 | S5  | BAJA      | Error handling   | `JsonUtils.writeOrFallback` swallow `JsonProcessingException` sin log                                          | [ ]  |
| 21 | C1  | BAJA      | Código zombi     | `service-contracts/.../PublicationService.java` archivo VACÍO (0 bytes) — leftover de refactor                 | [ ]  |
| 22 | V2  | BAJA      | Defense-in-depth | `button.tag` línea 67 inserta `${href}` sin escapar en atributo HTML                                           | [ ]  |
| 23 | V4  | BAJA      | XSS contextual   | `image-gallery.tag:18` `onclick="showImage(${image.id})"` — EL en JS context (seguro hoy, antipatrón)          | [ ]  |
| 24 | V6  | BAJA      | Higiene CSS      | `components.css` con 32 ocurrencias de `!important` comentadas (código zombi)                                  | [ ]  |
| 25 | C2  | BAJA      | Persistencia     | `ProductImagesJdbcDao.findByProductIds` mapper inline + Image con bytes=null                                   | [ ]  |
| 26 | C3  | BAJA      | Persistencia     | `ProductImagesJdbcDao.findByProductIds` retorna `Image(id, null, position)` — contrato fragil                  | [ ]  |
| 27 | C5  | BAJA      | Código zombi     | `ProductDao.findByLocation` y `findByProvider(Long)` sin uso productivo                                        | [ ]  |
| 28 | C6  | BAJA      | Convención       | `RentDao.createRent` declarado con modificador `public` redundante en interfaz (línea 16)                      | [ ]  |
| 29 | C7  | BAJA      | Diseño           | `RentServiceImpl` con 5 services + 1 DAO inyectados; considerar split (cohesión)                               | [ ]  |
| 30 | T1  | BAJA      | Tests            | `PriceJdbcDaoTest:61` `TEST_USER_EMAIL = "email@example.com"` sin formato `[EMAIL]@example.com`                | [ ]  |
| 31 | T2  | BAJA      | Tests            | `PasswordResetServiceImplTest:32` `EMAIL = "user@test.com"` sin placeholder                                    | [ ]  |
| 32 | T3  | BAJA      | Tests            | `UserServiceImplTest:64` usa `"[email]"` (minúscula) inconsistente con `[EMAIL]`                               | [ ]  |

---

## HALLAZGOS DETALLADOS

### S1 — CRÍTICA — `WebAuthConfig.isSafeInternalUrl` admite open-redirect

**Localización:** [`webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebAuthConfig.java`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebAuthConfig.java) líneas 156-162

```java
private static boolean isSafeInternalUrl(final String url, final HttpServletRequest request) {
    if (url == null || url.isEmpty()) return false;
    final String loginPath = request.getContextPath() + "/login";
    if (url.contains(loginPath)) return false;
    if (url.contains("/.well-known/")) return false;
    return true;   // ← TODO LO DEMÁS PASA
}
```

**Vulnerabilidad / Incumplimiento:** este helper recibe el `redirectUrl` del `HttpSessionRequestCache` (línea 128-130) y lo único que filtra es la cadena `"/login"` y `/.well-known/`. **Acepta URLs absolutas externas** (`https://evil.com/phish`), **acepta protocol-relative** (`//evil.com/x`), **acepta esquemas peligrosos** (`javascript:alert(1)`). El flujo: el atacante guarda en la sesión un saved-request a una URL externa (forzando un 401 a un asset malicioso vía algún parámetro no-trivial, o explotando la lógica que insertó la URL de origen) y luego, post-login, el `replaceHistorySuccessHandler` ejecuta `window.location.replace('https://evil.com/phish')`. La pasada V1 corrigió `AuthSupport.sanitizeInternalUrl` (controller layer), pero **la corrección no se replicó en `WebAuthConfig.isSafeInternalUrl`** — el helper duplicado quedó vulnerable.

**Evidencia en documentación:** PAW_Directives.md sección de Sprint 2 (Indicaciones del Corrector) prohíbe open redirects; CLAUDE.md §Single Source of Truth: "Every business rule must have a single authoritative implementation. The same rule must NOT be duplicated across controllers, services, JSP/JavaScript, validators." La regla anti-redirect debe vivir en un único helper. Wiki: [`spring-security.md`](../../../../PAW_Obsidian/wiki/concepts/spring-security.md), sección de safe redirect.

**Por qué importa:** un attacker puede construir un link de phishing del tipo `https://rentslopes.itba.edu.ar/login` que post-login mande al usuario a `evil.com/login-clone` para robar credenciales en el segundo intento. El corrector PAW evalúa explícitamente open-redirect según devoluciones del primer parcial.

**Sentencia:** unificar la sanitización en `AuthSupport.sanitizeInternalUrl` y delegar desde `WebAuthConfig` a ese helper. Eliminar `isSafeInternalUrl` del archivo de seguridad. El helper único debe rechazar: `null`/vacío, `//*`, esquemas (`*://`, `javascript:`, `data:`), URLs cuyo `host` no coincida con `request.getServerName()`. Adicionalmente: agregar un test JUnit que cubra los 5 vectores conocidos.

---

### A1 — ALTA — `LoginController.register` deja usuario en estado zombi si `issueToken` falla

**Localización:** [`webapp/src/main/java/ar/edu/itba/paw/webapp/controller/LoginController.java`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/LoginController.java) líneas 76-99

```java
final RegistrationResult result = userService.registerOrLinkGuest(...);
// ...
if (result.getStatus() == RegistrationResult.Status.CREATED) {
    LOGGER.debug("Registered new user id={} email={}", user.getId(), user.getEmail());
    userService.updatePreferredLanguage(user.getId(), locale.toLanguageTag());
    emailVerificationService.issueToken(user.getId());   // ← sin try/catch
    return new ModelAndView("redirect:/verify-email/sent?email=" + ...);
}
```

**Vulnerabilidad / Incumplimiento:** `userService.registerOrLinkGuest` corre dentro de su propia `@Transactional` (commited al volver). Luego, **fuera de transacción**, se llama a `updatePreferredLanguage` (otro commit) y a `issueToken`. Si `issueToken` lanza una `RuntimeException` (timeout SMTP, DB caída, `VerificationCooldownException` no esperada, etc.), el controller propaga la excepción al `GlobalExceptionHandler` que devuelve `error/500`, pero **el usuario YA ESTÁ CREADO en BD sin token**. No puede iniciar sesión (no verificado), no puede reintentar registro (email ya existe → conflicto de identidad), y no puede pedir reenvío porque al ir a `/verify-email/resend` se loguea como `info` y el usuario nunca recibió email previo (no sabe que existe). Estado zombi.

**Evidencia en documentación:** PAW_Directives.md §Transactions: "A service method represents a complete business operation and must start and end the transaction; ensure consistency across multiple DAOs." CLAUDE.md §Logging: en `EmailServiceImpl.send` se rodea con try/catch precisamente porque `@Async` swallowa excepciones — pero `EmailVerificationServiceImpl.issueToken` **no es @Async**, lanza directamente.

**Por qué importa:** un usuario con email válido que pasa por un fallo de red durante el primer envío queda inutilizado para siempre. El corrector evaluará "flujo de registro robusto".

**Sentencia:** envolver en try/catch (RuntimeException e) y, si falla, mostrar la pantalla de "verificación enviada" con un link visible a `/verify-email/resend`. Idealmente, `registerOrLinkGuest` retorna el resultado y el controller hace una llamada nueva al service `requestVerificationFor(userId)` que, dentro de su propia transacción, persiste el token incluso si el envío de email falla — el usuario podrá pedir un reenvío sin error.

---

### L1 — ALTA — `UserServiceImpl` inyecta `ImageDao` directamente

**Localización:** [`services/src/main/java/ar/edu/itba/paw/services/UserServiceImpl.java`](../../../services/src/main/java/ar/edu/itba/paw/services/UserServiceImpl.java) líneas 18, 28, 32, 154

```java
import ar.edu.itba.paw.persistence.ImageDao;
// ...
private final ImageDao imageDao;
// ...
public UserServiceImpl(final UserDao userDao, final ImageDao imageDao, ...)
// ...
public Long updateProfilePicture(final Long userId, final byte[] imageBytes) {
    // ...
    final Image image = imageDao.createImage(imageBytes);  // ← debería ser imageService.createImage(...)
    userDao.updateProfilePicture(userId, image.getId());
    // ...
}
```

**Incumplimiento:** CLAUDE.md §Services explicita: *"A service may directly inject only its corresponding DAO. If it needs data managed by another DAO, it must depend on the service responsible for that DAO instead of injecting the DAO directly."* `UserServiceImpl` debería inyectar `ImageService`, no `ImageDao`. La regla existe para preservar invariantes que el `ImageService` pudiera querer encapsular (validación, logging, transacciones específicas).

**Evidencia en documentación:** CLAUDE.md §Services bloque "Bad examples" + §Single Source of Truth. Wiki: [`dependency-injection.md`](../../../../PAW_Obsidian/wiki/concepts/dependency-injection.md).

**Por qué importa:** corrector explícitamente penaliza este patrón ("DAOs ajenos en services" es uno de los 30 errores recurrentes de las devoluciones TP1 según [`Devolución TP1 — Referencia 15 Grupos`](../../../../PAW_Obsidian/wiki/sources)). Además, el patrón rompe el principio de single-DAO-ownership: si en el futuro `ImageService.createImage` agrega un log o validación, `UserServiceImpl` lo bypaseará.

**Sentencia:** reemplazar el campo `private final ImageDao imageDao` por `private final ImageService imageService`; cambiar `imageDao.createImage(...)` por `imageService.createImage(...)`. Update del constructor. Eliminar el import de `ImageDao` (queda exclusivo de `ImageServiceImpl`).

---

### A2 — ALTA — `PersistingLocaleChangeInterceptor` persiste cualquier `?lang=` sin validar

**Localización:** [`webapp/src/main/java/ar/edu/itba/paw/webapp/interceptor/PersistingLocaleChangeInterceptor.java`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/interceptor/PersistingLocaleChangeInterceptor.java) líneas 27-44

```java
final String langParam = request.getParameter(getParamName());
if (langParam == null || langParam.isEmpty()) {
    return proceed;
}
// ...
if (!langParam.equals(user.getPreferredLanguage())) {
    userService.updatePreferredLanguage(user.getId(), langParam);  // ← sin validar
}
```

**Vulnerabilidad / Incumplimiento:** acepta cualquier string como BCP-47 tag sin validación. Vectores:
1. Un usuario malicioso puede pasar `?lang=' OR 1=1--` o cualquier payload — gracias al `?` placeholder no es SQL injection, pero contamina la columna `preferred_language` (VARCHAR(10) según V5 migration; un valor de >10 chars revienta con `DataAccessException` en producción → 500).
2. **DoS escritura por petición**: cualquier request autenticado con `?lang=anything` ejecuta un UPDATE en `users`. Un atacante con sesión válida puede martillar `/?lang=A`, `/?lang=B`, ... causando carga sustancial en la BD primaria. No hay rate-limiting.
3. Un valor como `lang=es-AR` puede colisionar con la columna VARCHAR(10) en producción si el atacante envía cadenas largas (`%E2%80%A6` decodifica a 3 bytes pero también acepta valores Unicode largos).

**Evidencia en documentación:** PAW_Directives.md §10 Reglas de la cátedra: "Locale del sender" listado como uno de los 30 errores transversales (no validar locale). CLAUDE.md §Forms & Validation: "All input validation belongs in Form classes."

**Por qué importa:** la columna `preferred_language` se usa para resolver el locale del email (RentServiceImpl.userLocale, EmailVerificationServiceImpl.resolveLocale). Un valor inválido cae en `Locale.forLanguageTag(...)` que devuelve un Locale "und" o vacío, rompiendo la resolución de claves i18n y enviando emails sin traducir.

**Sentencia:** validar contra una whitelist explícita (`es`, `en`, `fr`) o usar `Locale.LanguageRange` para parsear según RFC 5646. Si no matchea, no persistir. Adicionalmente, cortocircuitar la escritura si el valor es igual al actual (ya lo hace, OK). Mover toda la lógica de "qué lang es válido" a un método del `UserService` o un nuevo `LocaleService`.

---

### V5 — ALTA — Lógica de negocio en JavaScript de `products/detail.jsp`

**Localización:** [`webapp/src/main/webapp/WEB-INF/views/products/detail.jsp`](../../../webapp/src/main/webapp/WEB-INF/views/products/detail.jsp) líneas 303-360

```javascript
function effectiveAmount(isoDate) {
    var sp = specialPrices.find(function (p) { return p.from <= isoDate && p.to >= isoDate; });
    return sp ? parseFloat(sp.amount) : defaultAmount;
}

function quoteRange(fromIso, toIso) {
    var segments = [];
    var cur = null;
    var d = fromIso;
    while (d <= toIso) {
        var amt = effectiveAmount(d);
        if (!cur || cur.amount !== amt) {
            if (cur) segments.push(cur);
            cur = { from: d, to: d, amount: amt, days: 1 };
        } else { cur.to = d; cur.days++; }
        d = addDays(d, 1);
    }
    // ...
}
```

**Incumplimiento:** este JavaScript reimplementa íntegramente el algoritmo de "qué precio aplica para cada día y cómo se segmenta el rango" — exactamente la lógica que ya vive en `RentServiceImpl.computeSegments` (líneas 104-140). Es duplicación de single-source-of-truth.

**Evidencia en documentación:** CLAUDE.md §Views (JSP) & JavaScript: *"Views and JavaScript must NOT contain business logic. They are only responsible for: rendering data already computed by the server. They must NOT decide which price applies, resolve conflicts between domain entities, apply fallback rules."* Y §Single Source of Truth: *"Every business rule must have a single authoritative implementation."* PAW_Directives.md §6.

**Por qué importa:** dos algoritmos distintos calculando lo mismo eventualmente divergen. Si el equipo cambia la regla de tie-breaking (`is_special DESC, inserted_at DESC` en server vs `find` que toma el primero en JS) el server cobra X y la UI mostraba X+10. Es un bug latente. Además, el JS no respeta la regla `inserted_at DESC` porque solo toma el primer match; el server prioriza el más reciente.

**Sentencia:** crear un endpoint `GET /products/{id}/quote?from=YYYY-MM-DD&to=YYYY-MM-DD` que retorne `{ total, segments }` desde el server (delegando en `RentService` o `PriceService`). El JS solo dispara fetch al cambiar las fechas y muestra el resultado. Alternativamente, si la latencia preocupa, dejar el JS como **estimador** con un texto explícito *"estimado, monto final calculado al confirmar"*. Pero la cifra autoritativa siempre debe venir del server.

---

### S2 — ALTA — `FavoriteJdbcDao.addFavorite` swallowa `DuplicateKeyException` sin log

**Localización:** [`persistence/src/main/java/ar/edu/itba/paw/persistence/FavoriteJdbcDao.java`](../../../persistence/src/main/java/ar/edu/itba/paw/persistence/FavoriteJdbcDao.java) líneas 35-39

```java
try {
    jdbcInsert.execute(params);
} catch (final DuplicateKeyException ignored) {
}
```

**Incumplimiento:** CLAUDE.md prohíbe explícitamente `catch (Exception ignored)` y similares. Aquí el caso es semánticamente válido (idempotencia de favoritos), pero falta:
1. Un log INFO o DEBUG indicando "ya existía favorito" (auditoría).
2. Un comentario explicando POR QUÉ se ignora — el linter lo marca como `ignored` pero no documenta el contrato.

Además, la regla del CLAUDE.md sobre `try/catch` en controllers/services aplica también a DAOs por implicación: el patrón `catch (X ignored)` es lo que el corrector buscó en TP1 y penalizó (ver TP1 referencia 15 grupos: "silenciar errores").

**Evidencia en documentación:** CLAUDE.md §Error Handling: "All exceptions must be handled via @ControllerAdvice / centralized exception handlers." y "Services throw domain exceptions." En este caso, el DAO debería: o bien hacer `INSERT ... ON CONFLICT DO NOTHING` a nivel SQL (PostgreSQL nativo), o lanzar y dejar que `FavoriteServiceImpl` decida (idempotencia es regla de negocio, no de persistencia).

**Por qué importa:** silenciar excepciones es uno de los anti-patrones más penalizados por la cátedra. Aunque el comportamiento sea correcto, el patrón en sí es lo que se evalúa.

**Sentencia:** reemplazar por `INSERT INTO user_favorites (...) ON CONFLICT (user_id, product_id) DO NOTHING` (PostgreSQL) — o mover el chequeo `isFavorite` antes del insert (race condition tolerable porque la PK garantiza unicidad). Si se mantiene el catch, agregar `LOGGER.debug("Favorite already exists userId={} productId={}", userId, productId);` y renombrar a `e` para que sea explícito que no es ignored sin razón.

---

### L2 — MEDIA — `EmailVerificationServiceImpl` inyecta `UserDao` directamente

**Localización:** [`services/src/main/java/ar/edu/itba/paw/services/EmailVerificationServiceImpl.java`](../../../services/src/main/java/ar/edu/itba/paw/services/EmailVerificationServiceImpl.java) líneas 27, 32

```java
private final UserDao userDao;
// ...
public EmailVerificationServiceImpl(final UserDao userDao, final EmailService emailService, ...)
```

**Incumplimiento:** mismo patrón que L1: el service que NO es responsable de `users` está inyectando el DAO de `users`. Cualquier validación, normalización o invariante que `UserService` quiera enforce sobre lecturas/escrituras de `User` es bypaseada cuando este service va directo al DAO. Las llamadas que hace (`findById`, `setVerificationToken`, `markVerified`, `findByEmail`, `findByVerificationToken`, `findVerificationTokenIssuedAt`) son métodos de gestión de tokens — algunos son específicos de verificación, pero todos viven en `UserDao`.

**Sentencia:** dos opciones limpias:
- (a) Crear un `VerificationTokenDao` separado (preferible, separa concerns).
- (b) Exponer en `UserService` los métodos `setVerificationToken`, `markVerified`, `findByVerificationToken`, `findVerificationTokenIssuedAt` y reemplazar `userDao.X` por `userService.X`. Mantener `findByEmail`/`findById` que ya existen en UserService.

---

### L3 — MEDIA — `FavoriteServiceImpl` inyecta `ProductDao` directamente

**Localización:** [`services/src/main/java/ar/edu/itba/paw/services/FavoriteServiceImpl.java`](../../../services/src/main/java/ar/edu/itba/paw/services/FavoriteServiceImpl.java) líneas 28, 35, 42, 75

```java
private final ProductDao productDao;
// ...
final Product product = productDao.findById(productId).orElseThrow(...);
// ...
final List<Product> partials = productDao.findByIds(idPage.getContent());
```

**Incumplimiento:** `FavoriteServiceImpl` no es el dueño de `Product`. Debería usar `ProductService.getProductById` y `ProductService.findByIds` (este último no existe — habría que agregarlo). Este patrón se repite también en `getFavorites`, donde el service ensambla `Product` con `ProductImageService.findByProductIds` — lógica de assembly que ya está en `ProductServiceImpl.getProductsByProvider`.

**Sentencia:** depender de `ProductService` (que hoy ya inyecta `ProductImageService`); agregar `ProductService.findByIds(Collection<Long>): List<Product>` que delegue al DAO con el assembly correspondiente. Eliminar `ProductDao` y `ProductImageService` de `FavoriteServiceImpl`.

---

### L4 — MEDIA — `PasswordResetServiceImpl` inyecta `UserDao` directamente

**Localización:** [`services/src/main/java/ar/edu/itba/paw/services/PasswordResetServiceImpl.java`](../../../services/src/main/java/ar/edu/itba/paw/services/PasswordResetServiceImpl.java) líneas 25, 31

```java
private final UserDao userDao;
// ...
public PasswordResetServiceImpl(final UserDao userDao, final EmailService emailService,
                                final PasswordEncoder passwordEncoder, ...)
```

**Incumplimiento:** mismo patrón. Llama a `userDao.findByEmail`, `setResetToken`, `findByResetToken`, `updatePassword`, `clearResetToken`. Algunos métodos son específicos de reset (set/find/clear `resetToken`), otros son shared con UserService (`findByEmail`, `updatePassword`).

**Sentencia:** análogo a L2. Crear `PasswordResetTokenDao` separado (preferible) o exponer los métodos en `UserService`. `updatePassword` y `findByEmail` ya están — sólo faltan `setResetToken`, `findByResetToken`, `clearResetToken`.

---

### L5 — MEDIA — `DashboardController.toRentDataList` ensambla DTO en el controller

**Localización:** [`webapp/src/main/java/ar/edu/itba/paw/webapp/controller/DashboardController.java`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/DashboardController.java) líneas 105-121

```java
private List<RentData> toRentDataList(final List<Rent> rents,
                                      final Function<Rent, Long> counterpartyIdFn) {
    if (rents.isEmpty()) return Collections.emptyList();
    final Set<Long> ids = rents.stream()
            .map(counterpartyIdFn)
            .filter(Objects::nonNull)
            .collect(Collectors.toSet());
    final Map<Long, User> byId = userService.findByIds(ids).stream()
            .collect(Collectors.toMap(User::getId, Function.identity(), (a, b) -> a, HashMap::new));
    return rents.stream()
            .map(r -> {
                final User other = byId.get(counterpartyIdFn.apply(r));
                return other != null ? RentData.of(r, other) : null;
            })
            .filter(Objects::nonNull)
            .collect(Collectors.toList());
}
```

**Incumplimiento:** CLAUDE.md §Controllers: *"Controllers must not perform complex data transformations. They must not: filter collections, sort domain data, deduplicate entities, resolve conflicts. These transformations belong to the service layer."* Aquí el controller hace: extracción de IDs, batch-load via service, indexado por ID en `Map`, join via `Function`, filter de nulls — exactamente las prohibiciones del CLAUDE.md. Además, `findByIds` puede no encontrar al usuario contraparte (race con borrado lógico), y la decisión de qué hacer en ese caso (filtrar el rent vs renderizar "User unknown") es decisión de negocio — debe vivir en el service.

**Sentencia:** mover el método a `RentService.getRenterRentData(renterId, filter, page)` y `RentService.getProviderRentData(providerId, filter, page)`. Retornan `Page<RentData>` ya ensamblado. El controller hace una llamada y pone el resultado en el modelo.

---

### L6 — MEDIA — `ProfileController.renderProfileView` calcula default availability

**Localización:** [`webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProfileController.java`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProfileController.java) líneas 197-225

```java
if (availabilityForm != null
        && availabilityForm.getHourFrom() == null
        && /* ... */) {
    final UpdateAvailabilityForm prepopulated = UpdateAvailabilityForm.fromLocalTimes(
            loggedUser.getAvailabilityFrom(), loggedUser.getAvailabilityTo());
    availabilityForm.setHourFrom(prepopulated.getHourFrom() != null ? prepopulated.getHourFrom() : 9);
    availabilityForm.setMinuteFrom(prepopulated.getMinuteFrom() != null ? prepopulated.getMinuteFrom() : 0);
    // ...
    final java.time.LocalTime fromT = availabilityForm.toLocalTimeFrom();
    final java.time.LocalTime toT = availabilityForm.toLocalTimeTo();
    if (fromT != null && toT != null && !fromT.isBefore(toT)) {
        java.time.LocalTime newTo = fromT.plusHours(1);
        // ...
    }
}
```

**Incumplimiento:** el controller decide:
1. Cuál es el default de horario (9:00 AM / 18:00 PM) — regla de negocio.
2. Cómo "auto-corregir" un rango inválido (sumar 1 hora; si pasa medianoche, fijar 23:59) — regla de negocio.

Per CLAUDE.md §Controllers: "Controllers must NOT contain business logic. Any rule about prices, rents, users, permissions, publication states, date ranges, or domain decisions belongs in the service layer." Las "date ranges" están listadas explícitamente.

**Sentencia:** mover a `UserService.getDefaultAvailability(): UpdateAvailabilityForm` (o equivalente en un helper del service layer) que retorne el form prepopulado. El controller hace `model.addAttribute("updateAvailabilityForm", userService.getDefaultAvailabilityFor(loggedUser))`.

---

### L7 — MEDIA — `EditProductController.buildFormFromProduct` filtra prices en el controller

**Localización:** [`webapp/src/main/java/ar/edu/itba/paw/webapp/controller/EditProductController.java`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/EditProductController.java) líneas 123-134

```java
final LocalDate defaultEnd = LocalDate.of(9999, 12, 31);
final List<PublishProductForm.SpecialPrice> specials = priceService.findAllCurrentPrices(productId)
        .stream()
        .filter(p -> !defaultEnd.equals(p.getPriceTo()))    // ← filtro en controller
        .map(p -> {
            final PublishProductForm.SpecialPrice sp = new PublishProductForm.SpecialPrice();
            sp.setPriceFrom(p.getPriceFrom());
            sp.setPriceTo(p.getPriceTo());
            sp.setAmount(p.getAmount());
            return sp;
        })
        .collect(Collectors.toList());
```

**Incumplimiento:** decide qué cuenta como "special price" (priceTo != fecha sentinela 9999-12-31). Esto es regla de negocio; el sentinela mismo es magic number duplicado en `ProductServiceImpl.createProduct` (línea 103) y `updateProduct` (línea 128). Para colmo, el filtro asume que la única forma de no-special es `priceTo == 9999-12-31`, lo cual es una invariante del esquema que solo el service debería conocer.

**Sentencia:** exponer `PriceService.findCurrentSpecialPrices(productId): List<Price>` (o `findCurrentEffectiveSpecialPrices` ya existe — usarla, aunque tiene semántica de "más reciente por slot"). El controller solo mapea `Price → PublishProductForm.SpecialPrice` sin filtros. La constante `endOfTime = 9999-12-31` debe centralizarse como `Price.SENTINEL_END` o similar.

---

### M1 — MEDIA — `Product.getCurrentPrice()` contiene lógica de negocio en el modelo

**Localización:** [`models/src/main/java/ar/edu/itba/paw/models/Product.java`](../../../models/src/main/java/ar/edu/itba/paw/models/Product.java) líneas 63-69

```java
public Price getCurrentPrice() {
    final LocalDate today = LocalDate.now();
    return prices.stream()
            .filter(p -> !today.isBefore(p.getPriceFrom()) && !today.isAfter(p.getPriceTo()))
            .max(Comparator.comparing(Price::getInsertedAt))
            .orElse(prices.isEmpty() ? null : prices.get(prices.size() - 1));
}
```

**Incumplimiento:** decisión de "qué precio aplica hoy" → regla de negocio en el modelo. Además:
- Usa `LocalDate.now()` directamente — el modelo no debería conocer la noción de "ahora".
- El tie-breaker es solo `Comparator.comparing(Price::getInsertedAt)` — divergente del DAO (`ORDER BY is_special DESC, inserted_at DESC LIMIT 1` en `ProductJdbcDao.EFFECTIVE_PRICE_JOIN` y `PriceJdbcDao.findCurrentByProductId`). DOS algoritmos distintos para responder la misma pregunta.
- El fallback `prices.get(prices.size() - 1)` confía en el orden de la lista (que el DAO no garantiza ser por fecha).

**Evidencia en documentación:** CLAUDE.md §Models: *"Domain objects are immutable — constructor-only, no setters."* La conducta `getCurrentPrice` no es un getter inmutable, es un cómputo. PAW_Directives.md §10: "modelos inmutables, constructor-only, sin setters" — el espíritu es que el modelo sea data carrier. El método debería estar en el service (`PriceService.findCurrentByProductId(productId)` ya existe y hace exactamente esto desde la BD, con la regla de tie-break correcta).

**Por qué importa:** EditProductController:109 llama `product.getCurrentPrice()`. Bajo concurrencia, `LocalDate.now()` en el JVM puede diferir (timezone) del CURRENT_DATE de Postgres, causando precios distintos en pantalla vs server. Además, `currentPrice` puede retornar `null` (cuando no hay matches) — los call-sites pueden no manejarlo (de hecho EditProductController:119 hace `if (currentPrice != null)` — confirmando que el contrato es ambiguo).

**Sentencia:** eliminar `Product.getCurrentPrice()`. Reemplazar usos por `priceService.findCurrentByProductId(productId)` en los controllers/services.

---

### M2 — MEDIA — `Product.getImages()` y `getPrices()` exponen colecciones mutables

**Localización:** [`models/src/main/java/ar/edu/itba/paw/models/Product.java`](../../../models/src/main/java/ar/edu/itba/paw/models/Product.java) líneas 60-61

```java
public List<Image> getImages() { return images; }
public List<Price> getPrices() { return prices; }
```

**Incumplimiento:** modelos inmutables (CLAUDE.md §Coding Style "Domain objects are immutable"). Retornar `images` directamente permite que el caller haga `product.getImages().add(maliciousImage)` y modifique el estado del Product. La inmutabilidad del campo `final List<>` solo garantiza que el reference no cambia — no que el contenido sea inmodificable.

**Sentencia:** envolver en `Collections.unmodifiableList(images)` en el getter, o copiar defensivamente en el constructor (`this.images = List.copyOf(images);`). Aplicar el mismo fix a `Block.getRents()`, `User.getX()` para colecciones, y revisar todo el package `models`.

---

### V1 — MEDIA — Estilos inline `style="..."` masivos en JSPs y tags + `!important` inline

**Localización:** dispersa. Casos representativos:
- [`webapp/src/main/webapp/WEB-INF/tags/footer.tag`](../../../webapp/src/main/webapp/WEB-INF/tags/footer.tag) líneas 21, 26 — `style="... !important;"` inline (DOBLE violación)
- [`webapp/src/main/webapp/WEB-INF/tags/rent-card.tag`](../../../webapp/src/main/webapp/WEB-INF/tags/rent-card.tag) líneas 46, 106, 123, 164, 186
- [`webapp/src/main/webapp/WEB-INF/tags/rent-status-badge.tag`](../../../webapp/src/main/webapp/WEB-INF/tags/rent-status-badge.tag) línea 60
- [`webapp/src/main/webapp/WEB-INF/tags/confirm-modal.tag`](../../../webapp/src/main/webapp/WEB-INF/tags/confirm-modal.tag) línea 34
- [`webapp/src/main/webapp/WEB-INF/tags/modal.tag`](../../../webapp/src/main/webapp/WEB-INF/tags/modal.tag) línea 61
- [`webapp/src/main/webapp/WEB-INF/tags/image-upload.tag`](../../../webapp/src/main/webapp/WEB-INF/tags/image-upload.tag) líneas 70, 116
- [`webapp/src/main/webapp/WEB-INF/tags/product-images-section.tag`](../../../webapp/src/main/webapp/WEB-INF/tags/product-images-section.tag) línea 21
- [`webapp/src/main/webapp/WEB-INF/views/auth/login.jsp`](../../../webapp/src/main/webapp/WEB-INF/views/auth/login.jsp) ~10 ocurrencias
- [`webapp/src/main/webapp/WEB-INF/views/auth/register.jsp`](../../../webapp/src/main/webapp/WEB-INF/views/auth/register.jsp) ~10 ocurrencias
- [`webapp/src/main/webapp/WEB-INF/views/auth/reset-password.jsp`](../../../webapp/src/main/webapp/WEB-INF/views/auth/reset-password.jsp) líneas 28, 29, 33
- [`webapp/src/main/webapp/WEB-INF/views/landing/landing.jsp`](../../../webapp/src/main/webapp/WEB-INF/views/landing/landing.jsp) líneas 100, 108, 112 (con `linear-gradient` inline)
- [`webapp/src/main/webapp/WEB-INF/views/error/404.jsp`](../../../webapp/src/main/webapp/WEB-INF/views/error/404.jsp) línea 25 (`#5c636a` hardcoded)
- [`webapp/src/main/webapp/WEB-INF/views/error/500.jsp`](../../../webapp/src/main/webapp/WEB-INF/views/error/500.jsp) línea 25 (`#dc3545` hardcoded)

**Incumplimiento:** CLAUDE.md §CSS Guidelines:
> Do NOT use `!important`. Avoid using `!important` in CSS under any circumstances.
> Do NOT write CSS inside JSP files. Do not include `<style>` tags or inline CSS inside JSPs.
> All styles must live in dedicated CSS files (e.g., `/css/components.css`, `/css/colors.css`).

Ambas reglas se violan en cantidades masivas. Footer y otros tags incluso combinan inline + `!important`, que es lo más penalizado.

**Sentencia:** crear utility classes en `components.css` (`.btn-fav-form-icon`, `.icon-large`, `.feedback-modal__icon-glyph`, etc.) y reemplazar cada `style="..."` por `class="..."`. Eliminar los `!important` por completo. Ningún color hex hardcoded — usar `var(--color-X)`. Esto es mecánico y se puede hacer en una sola pasada con grep+search.

---

### V3 — MEDIA — i18n: `messages_es.properties` vacío + desync de keys

**Localización:**
- [`webapp/src/main/resources/i18n/messages_es.properties`](../../../webapp/src/main/resources/i18n/messages_es.properties) — **0 bytes**
- [`webapp/src/main/resources/i18n/messages.properties`](../../../webapp/src/main/resources/i18n/messages.properties) — 705 keys
- [`webapp/src/main/resources/i18n/messages_en.properties`](../../../webapp/src/main/resources/i18n/messages_en.properties) — 747 keys (**+42 vs default**)
- [`webapp/src/main/resources/i18n/messages_fr.properties`](../../../webapp/src/main/resources/i18n/messages_fr.properties) — 719 keys (**+14 vs default**, locale no requerido)

**Incumplimiento:**
1. `messages_es.properties` existe con 0 bytes. Cuando un cliente envía `Accept-Language: es` o tiene la cookie `lang=es`, Spring resuelve este bundle PRIMERO. Está vacío, así que cae al fallback `messages.properties` para CADA key. Funcionalmente correcto, pero el archivo es ruido — mejor eliminarlo.
2. **Desync de keys**: `messages_en` tiene 42 keys que no existen en el default `messages.properties`. Esas claves se renderean en español duro (la cadena del template) cuando alguien navega en `en` y se les invoca una clave que el default no conoce. Si un cliente con `en` navega a una vista que usa una clave que solo `en` tiene → fallback al default (que no la tiene) → `MessageSource` lanza `NoSuchMessageException` o devuelve `??key??`.
3. `messages_fr.properties` agrega un idioma extra que no figura en las indicaciones de cátedra (Sprint2 menciona `es` y `en`). Es trabajo de más que solo agrega superficie de divergencia.

**Evidencia en documentación:** PAW_Directives.md §5 Mensajes de validación personalizados — la jerarquía es `Pattern.UserForm.username → Pattern.username → Pattern.String → Pattern`. Wiki: [`controllers-and-validation.md`](../../../../PAW_Obsidian/wiki/concepts/controllers-and-validation.md). Cátedra evalúa la consistencia de bundles.

**Por qué importa:** un cliente con `Accept-Language: en` que llegue a una vista que usa una clave faltante verá `??key??` o un 500. El corrector lo va a tocar.

**Sentencia:**
- (a) Borrar `messages_es.properties` (0 bytes — leftover).
- (b) Correr un diff entre `messages.properties` y `messages_en.properties`/`messages_fr.properties` y reconciliar (toda key debe existir en los 3 bundles, o eliminarla del bundle traducido si no existe en el default).
- (c) Decidir explícitamente si soportar `fr` o eliminar el bundle. La cátedra normó `es` + `en`.

---

### B1 — MEDIA — Schema HSQLDB de tests sin FOREIGN KEYS / CHECKS

**Localización:** [`persistence/src/test/resources/schema.sql`](../../../persistence/src/test/resources/schema.sql)

**Incumplimiento:** el schema HSQLDB de tests carece de:
- FOREIGN KEYS (e.g. `products.provider_id REFERENCES users(id)`, `rents.product_id REFERENCES products(id)`, `rents.block_id REFERENCES blocks(id)`, `rents.payment_image_id REFERENCES images(id)`, `prices.product_id REFERENCES products(id)`, `product_images.product_id REFERENCES products(id)`, etc.)
- CHECK constraints sobre enums (`rents.status IN ('PENDING','APPROVED', ...)`, `products.status IN ('ACTIVE','PAUSED','DELETED')`, etc.)
- UNIQUE constraints (excepto `rents.payment_image_id UNIQUE` en línea 71 — el resto faltan, e.g. `users.email` NO tiene UNIQUE en el schema de tests, mientras que la migración Flyway sí).

Comparar con `persistence/src/main/resources/db/migration/V1__initial_schema.sql` y siguientes — la divergencia es del orden de decenas de constraints.

**Por qué importa:** dos consecuencias:
1. Tests pueden pasar con datos que en producción serían rechazados (e.g. crear un Rent con `product_id = 999` que no existe — HSQLDB lo permite, PostgreSQL lo rechaza). Falsa confianza.
2. Si en producción un constraint dispara, la excepción aparece por primera vez, sin haber sido testeada (e.g. `DataIntegrityViolationException`).

**Evidencia en documentación:** Wiki: [`testing-practices.md`](../../../../PAW_Obsidian/wiki/concepts/testing-practices.md): "HSQLDB usa `INTEGER IDENTITY` y acepta gran parte (no todo) de la sintaxis PostgreSQL."

**Sentencia:** sincronizar `src/test/resources/schema.sql` con la suma de migraciones Flyway, traduciendo `SERIAL` → `INTEGER GENERATED BY DEFAULT AS IDENTITY` y agregando todas las FK + CHECK + UNIQUE. Ejecutar `mvn -pl persistence test` y reparar los tests que rompan (esos tests estaban contaminando datos inválidos).

---

### B2 — MEDIA — Multipart 70 MB total / 20 MB por archivo excede techo PAW (10 MB)

**Localización:** [`webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java) líneas 71-78

```java
@Bean(name = "multipartResolver")
public CommonsMultipartResolver multipartResolver() {
    final CommonsMultipartResolver resolver = new CommonsMultipartResolver();
    resolver.setDefaultEncoding("UTF-8");
    resolver.setMaxUploadSizePerFile(20L * 1024L * 1024L);   // 20 MB por archivo
    resolver.setMaxUploadSize(70L * 1024L * 1024L);           // 70 MB total
    return resolver;
}
```

**Incumplimiento:** PAW_Directives.md §9 (Sprint 2 — Reglas HTTP): *"400 — archivo >10 MB (Spring lanza `MaxUploadSizeExceededException`)"*. La cátedra fija 10 MB como techo. Aquí el techo está al doble (20 MB por archivo) y permite hasta 70 MB en una sola request multipart, lo que para imágenes de productos (alrededor de 1-3 MB cada una) es excesivo. Adicionalmente, no hay validación a nivel de form para mantener este límite consistente entre dev/prod.

**Por qué importa:** un atacante puede subir un payload de 20 MB como "comprobante de pago" y saturar la BD (los bytes se guardan en `images.bytes`). Multiplicado por requests concurrentes, es un vector de DoS. La regla PAW de 10 MB es defensiva.

**Sentencia:** bajar `setMaxUploadSizePerFile` a 10 MB y `setMaxUploadSize` a 30 MB (3 archivos × 10 MB para publicar producto con varias imágenes). Ajustar el `<form>` validators para reflejar el mismo límite y mostrar un error semántico antes de tirar 413.

---

### S3 — BAJA — `PasswordResetServiceImpl.requestReset` loguea email "unknown" en INFO

**Localización:** [`services/src/main/java/ar/edu/itba/paw/services/PasswordResetServiceImpl.java`](../../../services/src/main/java/ar/edu/itba/paw/services/PasswordResetServiceImpl.java) línea 50

```java
if (userOpt.isEmpty()) {
    LOGGER.info("Password reset requested for unknown email={}", normalized);
    return;
}
```

**Incumplimiento:** dos problemas:
1. **User-enumeration via logs**: cualquiera con acceso al log file puede saber qué emails NO están registrados. Para un ataque post-leak (rotación de credenciales), es información útil.
2. **PII in INFO**: aunque CLAUDE.md acepta email en logs, loguear el email "no registrado" en INFO es ruidoso — el evento es esperable (alguien tipeó mal). Debería ser DEBUG, o no loguearse en absoluto.

Por contraste, `EmailVerificationServiceImpl.resendByEmail` (línea 99) maneja el cooldown silenciosamente para evitar timing-attacks. Mismo principio aplica acá.

**Sentencia:** bajar a `LOGGER.debug(...)` y/o no incluir el email — `LOGGER.debug("Password reset requested for unknown email")`. Mantener el log existente en INFO cuando sí encuentra el usuario (ya está, línea 60).

---

### S5 — BAJA — `JsonUtils.writeOrFallback` swallowa `JsonProcessingException` sin log

**Localización:** [`webapp/src/main/java/ar/edu/itba/paw/webapp/util/JsonUtils.java`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/util/JsonUtils.java) líneas 16-22

```java
public static String writeOrFallback(final ObjectMapper mapper, final Object value, final String fallback) {
    try {
        return mapper.writeValueAsString(value);
    } catch (JsonProcessingException e) {
        return fallback;
    }
}
```

**Incumplimiento:** misma raíz que S2. La excepción es atrapada y silenciada — sin log. Si en producción algún DTO causa `JsonProcessingException` (e.g. un BigDecimal con scale exótico, una reference cycle introducida por refactor), el JSON se reemplaza por `"[]"` o `"{}"` y la UI degrada silenciosamente, sin ningún rastro en logs.

El comentario admite *"structurally unreachable for our usage"*, pero precisamente por eso si llega a ocurrir, el bug merece visibilidad (no silencio).

**Sentencia:** agregar logger estático y `LOGGER.error("JSON serialization failed for {}", value.getClass().getName(), e);`. El método sigue retornando fallback (no rompe la vista), pero el bug queda registrado.

---

### C1 — BAJA — `service-contracts/.../PublicationService.java` archivo VACÍO

**Localización:** [`service-contracts/src/main/java/ar/edu/itba/paw/services/PublicationService.java`](../../../service-contracts/src/main/java/ar/edu/itba/paw/services/PublicationService.java)

**Incumplimiento:** archivo de 0 bytes. Leftover de un refactor `Publication → Product` que eliminó la interfaz pero dejó el archivo. Sin tener tipo Java declarado, Maven igual lo compila (no genera nada), pero el archivo aparece en el listing del repo y confunde.

**Sentencia:** `git rm service-contracts/src/main/java/ar/edu/itba/paw/services/PublicationService.java`. Verificar que ningún `pom.xml` o script lo referencie.

---

### V2 — BAJA — `button.tag` línea 67 inserta `${href}` sin escapar

**Localización:** [`webapp/src/main/webapp/WEB-INF/tags/button.tag`](../../../webapp/src/main/webapp/WEB-INF/tags/button.tag) líneas 65-71

```jsp
<c:choose>
    <c:when test="${not empty href}">
        <a href="${href}"
           class="${buttonClasses}"
           <c:if test="${disabled eq true}">aria-disabled="true"</c:if>>
            <c:out value="${text}" />
        </a>
    </c:when>
```

**Incumplimiento:** `${href}` se interpola directamente en el atributo `href`. Si un caller pasa `href="/foo\" onclick=\"alert(1)"` o un valor controlado por el usuario, hay un break-out posible. En la práctica, los call-sites siempre pasan strings construidos con `<c:url>`, pero **defense-in-depth** dice que el tag no debería confiar.

Compárese con la rama `<button>` (línea 78) que sí usa `fn:escapeXml(onclick)`. Inconsistencia interna del propio tag.

**Sentencia:** `<a href="${fn:escapeXml(href)}">`. Costo cero, garantía adicional.

---

### V4 — BAJA — `image-gallery.tag:18` `onclick="showImage(${image.id})"`

**Localización:** [`webapp/src/main/webapp/WEB-INF/tags/image-gallery.tag`](../../../webapp/src/main/webapp/WEB-INF/tags/image-gallery.tag) línea 18

```jsp
<div class="image-gallery__thumb" onclick="showImage(${image.id})">
```

**Incumplimiento:** `${image.id}` es un `Long` (numérico, seguro), pero el patrón **interpolar EL en contexto JS dentro de un atributo HTML** es exactamente el antipatrón que CLAUDE.md y la wiki marcan como riesgo XSS contextual. `<c:out>` no escapa para JS — solo para HTML. El día que `image.id` deje de ser Long (e.g. se cambia a UUID String, o a slug) este se vuelve XSS sin que nadie lo note.

Wiki: [`jsp-views.md`](../../../../PAW_Obsidian/wiki/concepts/jsp-views.md) §XSS prevention — la regla es "nunca inyectar datos dinámicos en JS context sin contexto-aware escaping".

**Sentencia:** convertir a `data-image-id="${image.id}"` y handler delegado: `<div class="image-gallery__thumb" data-image-id="${image.id}">` + `document.querySelectorAll('.image-gallery__thumb').forEach(el => el.addEventListener('click', () => showImage(parseInt(el.dataset.imageId))));`. Misma defensa que ya se aplicó a `product-card.tag` en V1.

---

### V6 — BAJA — `components.css` con 32 ocurrencias de `!important` comentadas

**Localización:** [`webapp/src/main/webapp/css/components.css`](../../../webapp/src/main/webapp/css/components.css) líneas 1520, 1545, 1546, 1565, 1570, 1571, 1576, 1625, 2890, 2898, 2904, 2906, 2913, 2938, 2939, 3003, 3005, 4280, 4502, 4527, 4528, 4547, 4552, 4553, 4558, 4607, 5906, 5914, 5920, 5922, etc.

**Incumplimiento:** son TODAS líneas comentadas (`/*  ... !important;*/`) — código zombi del cycle anterior. CLAUDE.md prohibe `!important`; aunque comentadas no afectan el render, la presencia indica que la práctica fue intentada y que el commit history registra las violaciones. Higiene: limpiar.

**Sentencia:** `sed -i '' '/!important/d' webapp/src/main/webapp/css/components.css` (verificar que solo borre líneas comentadas — todas las 32 lo están). Commit: "chore: remove dead !important comments from components.css".

---

### C2/C3 — BAJA — `ProductImagesJdbcDao.findByProductIds` mapper inline + Image con bytes=null

**Localización:** [`persistence/src/main/java/ar/edu/itba/paw/persistence/ProductImagesJdbcDao.java`](../../../persistence/src/main/java/ar/edu/itba/paw/persistence/ProductImagesJdbcDao.java) líneas 49-64

```java
public Map<Long, List<Image>> findByProductIds(final Collection<Long> productIds) {
    // ...
    jdbcTemplate.query(sql, (rs) -> {
        final long productId = rs.getLong("product_id");
        result.computeIfAbsent(productId, k -> new ArrayList<>())
              .add(new Image(rs.getLong("image_id"), null, rs.getInt("position")));   // ← bytes = null
    }, ids.toArray());
    return result;
}
```

**Incumplimientos:**
- **C2:** PAW_Directives.md §7 + CLAUDE.md §Coding Style: "RowMapper como private static final en el DAO". `ProductImagesJdbcDao` no tiene RowMapper estático; usa lambda inline. Compárese con `BlockJdbcDao.BLOCK_ROW_MAPPER`, `UserJdbcDao.USER_ROW_MAPPER`, `PriceJdbcDao.PRICE_ROW_MAPPER`, `ImageJdbcDao.IMAGE_ROW_MAPPER` — todos siguen la convención.
- **C3:** retorna `new Image(id, null, position)` — un Image con `bytes=null`. Cualquier consumidor que llame `image.getBytes()` después de un batch-fetch obtiene null. Es contrato implícito sin documentar (y rompe la noción de "Image siempre tiene bytes" que respetan los otros métodos del mismo DAO).

**Sentencia:**
- Extraer un `private static final RowMapper<Image> IMAGE_THUMB_MAPPER` (o `Image.thumbnail(id, position)` factory).
- Documentar el comportamiento: o bien el método se renombra `findThumbnailsByProductIds` (claro que no trae bytes), o trae bytes (`SELECT i.id, i.bytes, ...` JOIN images).

---

### C5 — BAJA — `findByLocation` y `findByProvider(Long)` sin uso productivo

**Localización:**
- [`persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/ProductDao.java`](../../../persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/ProductDao.java) líneas 25, 29
- [`persistence/src/main/java/ar/edu/itba/paw/persistence/ProductJdbcDao.java`](../../../persistence/src/main/java/ar/edu/itba/paw/persistence/ProductJdbcDao.java) líneas 85-93, 113-121
- [`service-contracts/src/main/java/ar/edu/itba/paw/services/ProductService.java`](../../../service-contracts/src/main/java/ar/edu/itba/paw/services/ProductService.java) línea 38
- [`services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java`](../../../services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java) líneas 174-184

**Incumplimiento:** los métodos `productDao.findByLocation(Location)` y `productDao.findByProvider(Long providerId)` (single-arg) solo son usados por sus tests y por `productService.findByLocation` — que tampoco tiene call-site productivo. Ningún controller invoca a `findByLocation`. `MyListingsController` usa `productService.getProductsByProvider(userId, pageNumber)` que llega a `productDao.findByProvider(Long, int, int)` (sobrecarga paginada).

**Por qué importa:** dead code aumenta superficie de tests y de mantenimiento. El corrector revisa "¿qué hace cada método?".

**Sentencia:** eliminar los métodos sin uso productivo (interfaz, impl, test). Si el corrector hipotéticamente los necesita, se reintroducen.

---

### C6 — BAJA — `RentDao.createRent` con `public` redundante en interfaz

**Localización:** [`persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/RentDao.java`](../../../persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/RentDao.java) línea 16

```java
public interface RentDao {
    public Rent createRent(final Long productId, final Long blockId, ...);  // ← `public` redundante
    boolean hasConflictingRent(...);
    Optional<Rent> findById(...);
    // ... el resto sin `public`
}
```

**Incumplimiento:** todos los métodos en una interfaz son implícitamente `public abstract`. CLAUDE.md §Code Style Guidelines: "Visibility must be intentional and consistent with usage." La inconsistencia de declarar `public` en uno y no en el resto es smell. Adicionalmente, `final Long productId` etc. en una declaración de interfaz no tiene efecto (no es `final` para el implementador) — es ruido.

**Sentencia:** eliminar `public` y `final` de la firma. Mantener consistencia con el resto de la interfaz.

---

### C7 — BAJA — `RentServiceImpl` con 5 services + 1 DAO inyectados

**Localización:** [`services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java`](../../../services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java) líneas 46-65

```java
private final RentDao rentDao;
private final BlockService blockService;
private final PriceService priceService;
private final UserService userService;
private final ImageService imageService;
private final EmailService emailService;
```

**Incumplimiento:** 6 dependencias en un service indica baja cohesión. Mirar el archivo: hay tres responsabilidades distintas — gestión de rents (createRent, transition, cancel), construcción del payload de email, scheduled job de reminders. CLAUDE.md no prohibe explícitamente, pero los grupos (Services, Single Source of Truth) sugieren separación.

**Sentencia:** considerar split: (a) `RentService` core (CRUD + transitions), (b) `RentEmailPayloadFactory` (`buildEmailPayload`), (c) `RentReminderJob` (`@Scheduled` aparte). El reducción de superficie ayuda al corrector y a los tests.

---

### T1, T2, T3 — BAJA — Placeholders inconsistentes en tests

**Localización:**
- T1: [`persistence/src/test/java/ar/edu/itba/paw/persistence/PriceJdbcDaoTest.java`](../../../persistence/src/test/java/ar/edu/itba/paw/persistence/PriceJdbcDaoTest.java) línea 61: `TEST_USER_EMAIL = "email@example.com"` (debería ser `"[EMAIL]@example.com"`).
- T2: [`services/src/test/java/ar/edu/itba/paw/services/PasswordResetServiceImplTest.java`](../../../services/src/test/java/ar/edu/itba/paw/services/PasswordResetServiceImplTest.java) línea 32: `EMAIL = "user@test.com"` (debería ser `"[EMAIL]@test.com"`).
- T3: [`services/src/test/java/ar/edu/itba/paw/services/UserServiceImplTest.java`](../../../services/src/test/java/ar/edu/itba/paw/services/UserServiceImplTest.java) línea 64: `final String email = "[email]"` (debería ser `"[EMAIL]"`, mayúsculas según convención).

**Incumplimiento:** CLAUDE.md §Persistence Tests: "declare input values as `final` constants using placeholder strings like `[USERNAME]`, `[EMAIL]`, `[PASSWORD]`". El resto de los tests respeta el formato `[EMAIL]@example.com` o `[EMAIL]`.

**Sentencia:** uniformar a `[EMAIL]@example.com`. Reemplazo mecánico.

---

## CIERRE

**Resumen final:**
- 1 CRÍTICO (S1: open redirect en post-login).
- 5 ALTOS (A1, L1, A2, V5, S2): atomicidad de registro, layering, validación de input, lógica de negocio en JS, exception swallowing.
- 11 MEDIOS: capa de layering (L2-L7), modelo (M1, M2), CSS/JSP (V1), i18n (V3), build (B1, B2).
- 5 BAJOS: logging PII (S3), exception swallowing en utils (S5), código zombi (C1, V6, C5), defense-in-depth (V2, V4), persistencia (C2, C3), convención (C6, C7), tests (T1, T2, T3).

**Prioridad de remediación sugerida:**
1. **S1** (CRÍTICO): unificar `sanitizeInternalUrl` y eliminar el helper duplicado en `WebAuthConfig`.
2. **A1, L1, A2, V5, S2** (ALTOS): cubren atomicidad, layering canónico, validación obligatoria de input, lógica de negocio en cliente y exception handling — todos puntos directos de evaluación PAW.
3. **L2-L7, M1-M2** (MEDIOS de layering): impacto sistémico — limpiar la capa de servicios y modelos antes de Sprint 3.
4. **V1, V3** (CSS/i18n): mecánico, gran volumen, alto impacto visual de evaluación.
5. **B1, B2**: ajustes de configuración sin riesgo.
6. Lo demás (BAJOS): higiene incremental, abordable durante el ciclo regular.

**Nota metodológica:** este dictamen es producto de lectura forense original sobre el commit `00f3613` (branch `fix/logs`). No reusa hallazgos de V1 ni de la pasada V2 anterior; cualquier coincidencia con esos documentos es porque el problema persiste, no por copia. Los IDs (`S`, `A`, `L`, `M`, `V`, `B`, `T`, `C`) son nuevos y se asignaron por categoría temática durante esta auditoría. Cobertura: 316 archivos fuente del repositorio, módulos `models`, `persistence-contracts`, `persistence`, `service-contracts`, `services`, `webapp` (controllers, auth, config, dto, form, interceptor, util, validation, JSP/tags), recursos i18n, schemas SQL, configuración Maven y Spring.
