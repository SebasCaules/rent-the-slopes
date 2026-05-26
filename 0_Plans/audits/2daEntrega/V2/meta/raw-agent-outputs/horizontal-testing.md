# Horizontal Audit — TESTING Layer

Branch `main`, commit `38f6d5f`. Auditor: forensic agent. Scope: `persistence/src/test/`, `services/src/test/`, `webapp/src/test/`, `persistence/src/test/resources/`.

Prefixes: S = severity, L = location, A = anti-pattern detected, M = mitigation/fix, V = violated rule, T = test pattern, B = bug, C = coverage, I = impact.

---

## RESUMEN EJECUTIVO

| # | Severidad | Categoría | Síntesis |
|---|-----------|-----------|----------|
| T-01 | GRAVE | Tests no-unitarios | `RentRequestPriceController` ... no — error en agente, este es testing. Ver T-02. |
| T-01 | GRAVE | Schema test desincronizado | `persistence/src/test/resources/schema.sql` declara la tabla `reports` DOS VECES (líneas 201-223 y 240-262) — merge error. HSQLDB silenciosamente ignora la segunda por `IF NOT EXISTS` pero queda código muerto que oculta drift. |
| T-02 | GRAVE | Tests no-unitarios — single Exercise call | `ProductJpaDaoTest.testFindByCriteriaOrdersByPriceAscWithMixedCurrenciesReturnsOrderedProducts` y `…DescWithMixedCurrencies…` invocan el método bajo test DOS VECES en Exercise. Idem `ProductViewJpaDaoTest.testFindByUserExcludesAnonymousRows`. Viola "una sola llamada al método bajo test en Exercise". |
| T-03 | GRAVE | Tests no-unitarios — Arrange usa otro método del mismo DAO | `ProductViewJpaDaoTest.testTouchUpdatesLastViewedAtAndIncrementsViewCount` carga el `ProductView` con `productViewDao.findByUserAndProduct(...)` en Arrange. Viola la regla "Do not use another method of the same DAO in Arrange". |
| T-04 | GRAVE | Tests no-unitarios — JdbcTemplate.update en Arrange de test de lectura | `ImageJpaDaoTest.testFindByIdWhenExists` (línea 60) inserta con `jdbcTemplate.update(...)` y luego usa `queryForObject("SELECT MAX(id) FROM images")` para encontrar el id. Es un test de **lectura** y debe basarse en `populator.sql`. Doble violación: mutación en read + `queryForObject` para verificar estado. |
| T-05 | GRAVE | Cobertura: DAO/Service sin tests | Beans `@Repository`/`@Service` activos sin suite de test: `AdminActionJpaDao` (DAO), `LocationJpaDao` (DAO), `ReportJpaDao` (DAO), `AdminActionServiceImpl` (lógica), `LocationServiceImpl` (lógica de transición de estado + ownership + envío de mail). |
| T-06 | MEDIO | Cobertura insuficiente en DAOs migrados | `PriceDao.findEffectiveByProductIds` no tiene test. `BlockJpaDao.findManualByProduct` y `deleteBlock` (write method que **debe** validarse con `countRowsInTableWhere`) no tienen test. |
| T-07 | MEDIO | Passthrough services con tests innecesarios | `ImageServiceImplTest` (~6 tests passthrough), `FavoriteServiceImplTest.testRemoveFavoriteReturnsNormally` + `…PropagatesDaoFailureReturnsException`, `PriceServiceImplTest.testCreatePriceWhenValidInput…`, varios `findBy*` de `UserServiceImpl`. Viola "Si el service solo llama al DAO y nada más, NO se testee" (`docs/testing.md`). |
| T-08 | MEDIO | Test comentado (anti-pattern) | `ProductStatisticsServiceImplTest` líneas 126-136 — bloque `// @Test … testGetStatisticsWhenViewerIsNotOwnerThrowsForbidden` comentado, deja TODO sin resolver. Borrar o reparar. La cobertura del `ForbiddenException` path queda sin probar. |
| T-09 | MEDIO | Aserciones de pagina incompletas | `ProductJpaDaoTest.testFindByCriteriaWhenLocationFilterMatchesReturnsFilteredProducts` (l. 511), `…WhenGenderFilterMatches…` (l. 525), `…WhenConditionFilterMatches…`, `…WhenCurrencyFilterMatches…`, `…CategoryWithoutSizesSelected…`, `…CategoryWithSpecificSizes…`, `…MultipleCategoriesWithDistinctSizes…`, `…MixedWithAndWithoutSizeCategories…` solo aseguran `totalCount` — **no asertan content** ni `pageNumber/pageSize`. Viola "assert both pagination metadata and content; declare expected ordered IDs in Arrange". |
| T-10 | MEDIO | `Mockito.lenient().doThrow(...)` como `verify` encubierto | `ImageServiceImplTest` (l. 51-52, 77-78, 149, 193-194) y `ProductImageServiceImplTest` (l. 70, 131, 149) ponen `lenient().doThrow(...)` sobre el método "single" para forzar que el service use la versión batch. Esto valida **implementación**, no comportamiento — equivalente a `verify(...)`. |
| T-11 | BAJO | AAA con comentarios mergeados | `// 2. Exercise & 3. Assert` o `// 2. Exercise + 3. Assert` en 47+ tests (`FavoriteServiceImplTest`×4, `ImageServiceImplTest`×5, `PasswordResetServiceImplTest`×1, `ProductImageServiceImplTest`×2, `ProductStatisticsServiceImplTest`×1, `ProductServiceImplTest`×4, `RentServiceImplTest`×17, `UserServiceImplTest`×10, `ReportServiceImplTest`×3, `EmailServiceImplTest`×4). Viola convención canónica de tres secciones separadas. |
| T-12 | BAJO | Naming no canónico | Tests no siguen `test<Method>When<Condition>Returns<Outcome>` — `testUpdateRoleToAdmin`, `testUpdateRoleToUser`, `testFindIdsByRoleAdmin`, `testFindIdsByRoleUser`, `testClearResetToken`, `testCreateUserReturnsUser` (sin `When`), `testCreateImage` (sin Returns y sin When), `testSaveInsertsRow`, `testTouchUpdatesLastViewedAtAndIncrementsViewCount`, `testFindByUserExcludesAnonymousRows`, `testSetOrderReturnsReorderedImages`, `testCreateRentReturnsRent`, etc. También uso de `…Then…` (RentServiceImpl/UserServiceImpl) en vez de `…Returns…`. |
| T-13 | BAJO | Pagination sin las 8 escenarios | `BlockJpaDaoTest.getBlocksByProduct` y `ReviewJpaDaoTest` solo cubren parcialmente los 8 escenarios exigidos por `docs/testing.md` (8: first/second page × no/with filters × matches/no-matches). `RentJpaDaoTest` los cubre razonablemente; `ProductJpaDaoTest.findByProvider` solo cubre 4. |
| T-14 | BAJO | size()+index en read tests | `ProductImagesJpaDaoTest.testFindByProductIdWhenExistsReturnsImages` (l. 136-139): `assertEquals(3, result.size())` + `assertEquals(POPULATOR_IMAGE_ID_1, result.get(0).getId())` etc. Mejor: declarar `List<Image> expected` completo y comparar exacto. Idem `ProductJpaDaoTest.testFindByProviderWhenExistsReturnsList` (l. 223). |
| T-15 | BAJO | Tests vacíos de Arrange en read tests | `EmailServiceImplTest.testSendEmailVerificationWhenUrlBlankReturnsException` no declara los inputs en Arrange — los pasa inline al lambda. Idem `…testSendRentRequestWhenRenterNameBlank…` casi pasa pero el "" se pasa al helper. Convención: declarar todo input en Arrange. |
| T-16 | BAJO | RentJdbcDaoTest.java vacío | `persistence/src/test/java/ar/edu/itba/paw/persistence/RentJdbcDaoTest.java` — sólo 4 líneas, sólo comentarios. Debería borrarse junto con `RentJdbcDao.java` (cuyo `@Repository` ya fue removido). Tiene la connotación de "test comentado", anti-pattern explícito de la cátedra. |
| T-17 | BAJO | Aceptable: doAnswer captura efectos | `ProductServiceImplTest.testCreateProductWhenValid…` usa `Mockito.doAnswer(invocation -> persistedImages.set(invocation.getArgument(1)))` para capturar bytes. No es estrictamente `verify(...)` pero técnicamente está validando que se invoque al `productImageService.addImages` con los bytes recibidos. Borderline. Convertir a aserción contra el retorno del service. |
| T-18 | INFO | Mockito mock-maker-subclass | `services/src/test/resources/mockito-extensions/org.mockito.plugins.MockMaker` con valor `mock-maker-subclass`. Aceptable; permite mockear `final` clases sin bytecode manipulation. Documentar la elección en `docs/testing.md`. |
| T-19 | BAJO | EmailService — solo unhappy paths | `EmailServiceImplTest` cubre 5 tests, todos lanzando `InvalidEmailException`/`DoesNotThrow`. Cero happy paths verificando que se construye el `MimeMessage` correcto o que se llama `mailSender.send`. Sin embargo, el contrato del método es `void` async — la cátedra recomienda refactorizar a `boolean` para poder assertar (ver `docs/testing.md` "métodos `void` son los más difíciles de testear"). |
| T-20 | BAJO | `findByIds` con Set vs List | `UserJpaDaoTest.testFindByIdsWhenSomeMatchReturnsUsers` (l. 163-174) compara con `Set`, pero el método retorna `List`. Si el contrato requiere orden, el test debería comparar `List`. Si el orden es indiferente, el test es correcto. Verificar contrato del DAO. |

---

## DETALLE TÉCNICO

### T-01 — schema.sql tabla duplicada
- **L**: `persistence/src/test/resources/schema.sql:201` y `:240`.
- **A**: merge-conflict residual; `CREATE TABLE IF NOT EXISTS reports (...)` se declara dos veces idénticamente.
- **V**: `docs/testing.md` — "Every Flyway migration that changes structure or constraints must also update `persistence/src/test/resources/schema.sql` so HSQLDB matches PostgreSQL". No es prohibido tener duplicado pero indica falta de revisión.
- **I**: HSQLDB silencia la segunda por `IF NOT EXISTS`; si en el futuro cambia un campo solo en una versión, queda inconsistente entre la "primera" y la "segunda" y el desarrollador no entiende qué pasa.
- **M**: eliminar el bloque 240-262 (idéntico al 201-223).

### T-02 — dos llamadas al método bajo test
- **L1**: `persistence/src/test/java/ar/edu/itba/paw/persistence/ProductJpaDaoTest.java:843-879` (`testFindByCriteriaOrdersByPriceAscWithMixedCurrenciesReturnsOrderedProducts` y `…Desc…`).
- **L2**: `persistence/src/test/java/ar/edu/itba/paw/persistence/ProductViewJpaDaoTest.java:317-328` (`testFindByUserExcludesAnonymousRows`).
- **V**: `docs/testing.md` — "Una sola llamada al método bajo test en Exercise."
- **M**: Separar en dos tests independientes (uno por página) o usar dos métodos: en el caso de `MixedCurrencies`, eran necesarios primera + última página, por lo que conviene dos tests `…FirstPage…` y `…LastPage…`.

### T-03 — Arrange invoca otro método del mismo DAO
- **L**: `ProductViewJpaDaoTest.testTouchUpdatesLastViewedAtAndIncrementsViewCount:133-137`.
- **A**: `final ProductView view = productViewDao.findByUserAndProduct(...).orElseThrow();` en Arrange acopla el test de `touch` al funcionamiento de `findByUserAndProduct`.
- **V**: `docs/testing.md` — "A persistence test must call only the DAO method being tested in the Exercise section. Do **not** use another method of the same DAO in `Arrange`."
- **M**: Hidratar la entidad con `em.find(ProductView.class, EXISTING_VIEW_ID)` o pasar directamente el ID.

### T-04 — JdbcTemplate.update + queryForObject en read test
- **L**: `ImageJpaDaoTest.testFindByIdWhenExists:60-61`.
- **A**: Read test inserta vía `jdbcTemplate.update("INSERT INTO images (bytes) VALUES (?)", bytes)` y recupera con `jdbcTemplate.queryForObject("SELECT MAX(id) FROM images", Long.class)`.
- **V**: `docs/testing.md` — "Read-method tests must have every required row, token, status, timestamp, and relationship already prepared in `persistence/src/test/resources/populator.sql`. Do not mutate tables in the `Arrange` section of read-method tests." También: "Do **not** use `jdbcTemplate.queryForObject('SELECT ...')` in the `Assert` section of persistence tests" (aplica también en Arrange como anti-pattern).
- **M**: Agregar una fila fija a `populator.sql` (`(image_id_for_test_read, X'..', FALSE)`) y referenciarla por constante.

### T-05 — Cobertura cero
- **AdminActionJpaDao**: write methods (`create`) + read paginated. `AdminActionServiceImpl.log` valida nulls y crea; `findAllPaginated` normaliza `pageNumber < 1 → 1` — branching. Sin test.
- **LocationJpaDao**: `findByStatus`, `existsByStatus`, `updateStatus`, `updateSlug`, `create` — sin test.
- **LocationServiceImpl.approve / reject**: transición de estado `PENDING → ACTIVE/REJECTED`, lanza `ForbiddenException` si no está PENDING, despacha mail. Negocio crítico, sin test.
- **ReportJpaDao**: write + read + paginated, sin test.
- **V**: `docs/testing.md` — "Hay que tener tests unitarios en services y DAOs. Ambas capas."

### T-06 — Cobertura parcial DAOs
- **PriceDao.findEffectiveByProductIds(Collection, LocalDate)**: usado en catálogo (precio efectivo en batch), sin test.
- **BlockDao.findManualByProduct(Long)**: sin test.
- **BlockDao.deleteBlock(Long)**: **write method sin test ni `countRowsInTableWhere`** — error grave del corrector.

### T-07 — Passthroughs en service tests
- **`ImageServiceImpl`**: salvo `createImages` (que tiene branching empty/non-empty) y `createRestrictedImage` (varargs + grant access), todos los métodos son passthrough. Tests existentes para `createImage`, `findById`, `hasAccess`, `deleteById`, `deleteByIds` están de más.
- **`FavoriteServiceImpl.removeFavorite`**: passthrough. `testRemoveFavoriteReturnsNormally` (línea 213) explícitamente comenta "pure passthrough to favoriteDao.removeFavorite".
- **`PriceServiceImpl.createPrice`**: passthrough.
- **`UserServiceImpl.findByEmail/findById`**: passthrough (mocked `userDao.findByEmail` returns Optional, service returns it).

### T-08 — Test comentado
- **L**: `ProductStatisticsServiceImplTest:126-136`.
- **A**: comentario `//TENGO QE PREGUNTAR SOBRE ESTE TEST` indica TODO sin resolver; el bloque `@Test public void testGetStatisticsWhenViewerIsNotOwnerThrowsForbidden` está completamente commented out.
- **V**: `docs/anti-patterns.md` — "Tests comentados (delete them or fix them)".
- **I**: el path `ForbiddenException` de `ProductStatisticsServiceImpl.getStatistics` no tiene test → contrato de seguridad sin cobertura.

### T-09 — Aserciones de paginación incompletas
- En `ProductJpaDaoTest` hay ~10 tests de `findByCriteria` que solo asertan `result.getTotalCount()` sin tocar `content` ni metadata. Esto es exactamente el anti-pattern de "tests que pasan aunque la query devuelva las filas mal ordenadas / con campos null / con páginas equivocadas".
- **V**: `docs/testing.md` — "When a DAO method returns a `Page`, assert both the pagination metadata and the page `content`. If the order is deterministic, declare the expected ordered content IDs/values in `Arrange` and compare them exactly to `result.getContent()`."

### T-10 — `lenient().doThrow` simulando `verify`
- Patrón: `Mockito.lenient().doThrow(new IllegalStateException("single insert should not be used")).when(imageDao).createImage(...);` — fuerza al test a fallar si el service invoca el método "single" en lugar del batch.
- **A**: aunque técnicamente no es `verify(...)`, el efecto es testear la **ruta de invocación** (implementación), no el resultado observable.
- **V**: `docs/testing.md` — "Mockito.verify(dao).create(args) and spy(...) validate that a specific method was called with specific arguments. That is testing the implementation, not the observable behavior."
- **M**: assert sobre el retorno del service o el estado del repositorio mockeado (e.g. la `List<Image>` devuelta), no sobre qué método fue (o no) invocado.

### T-11 — AAA con comentarios mergeados
- 47+ tests en 9 archivos de servicios usan `// 2. Exercise & 3. Assert` o `// 2. Exercise + 3. Assert`.
- **V**: `docs/testing.md` — "All tests follow AAA structure: 1. Arrange / 2. Exercise / 3. Assert. **Tres** comentarios separados."
- Cuando se mergea Exercise/Assert para `assertThrows`, la convención puede flexibilizarse, pero la cátedra ha aceptado solo el patrón canónico de tres secciones.

### T-12 — Naming
- Conteo: `testCreateUserReturnsUser`, `testUpdatePasswordReturnsUpdatedPassword`, `testUpdateNameReturnsUpdatedName`, `testUpdateSurnameReturnsUpdatedSurname`, etc. (sin `When`).
- Tests con `…Then…` en lugar de `…Returns…`: `RentServiceImplTest`, `UserServiceImplTest`, `BlockServiceImplTest`, varios — convención del proyecto debería decidirse y mantenerse uniformemente.

### T-13 — 8 escenarios de paginación
- `BlockJpaDaoTest.getBlocksByProduct` cubre por estado pero no las 8 dimensiones (first/second × matches/no × filter/no-filter). Aceptable para un DAO sin filtro; con filtro, requeriría 8.
- `ProductJpaDaoTest.findByProvider*Paginated*` cubre 4 (no/with matches × first/second page). Aceptable; el DAO no acepta filtro adicional.
- `RentJpaDaoTest.getRentsAsRenter/Provider` cubre los 8 ✓.

### T-14 — size()+get(i) vs comparación exacta
- `ProductImagesJpaDaoTest.testFindByProductIdWhenExistsReturnsImages:136-139`: usar `Assertions.assertEquals(expectedList, result.stream().map(Image::getId).toList())` en lugar de `assertEquals(3, result.size())` + tres `get(i).getId()`.
- `ProductJpaDaoTest.testFindByProviderWhenExistsReturnsList:223`: idem.

### T-15 — Inputs no declarados en Arrange
- `EmailServiceImplTest` pasa strings `"user@test.com"`, `"Ana"`, `"   "`, `Locale.forLanguageTag("es")` directamente al lambda del `assertThrows`. Convención: declararlos como `final` constants en Arrange.

### T-16 — RentJdbcDaoTest vacío
- `persistence/src/test/java/ar/edu/itba/paw/persistence/RentJdbcDaoTest.java` — 4 líneas de comentarios. Borrar.

### T-17 — `doAnswer` para captura
- `ProductServiceImplTest:345-348, 378, 524-527` usa `Mockito.doAnswer(invocation -> { persistedImages.set(invocation.getArgument(1)); return null; })`.
- **A**: borderline — captura argumentos para verificar que el service pasó los bytes esperados al `productImageService.addImages`. Es funcionalmente `ArgumentCaptor`/`verify` en disguise.
- **M**: cambiar la firma del service para devolver lo persistido o aceptar la limitación como "void method that the cátedra explicitly excepts".

### T-19 — EmailService sin happy paths
- 5 tests, todos para `InvalidEmailException` / `assertDoesNotThrow`. Sin happy-path verificando construcción del MIME ni branching de locale ni i18n.

### T-20 — Set vs List en findByIds
- `UserJpaDaoTest.testFindByIdsWhenSomeMatchReturnsUsers` (l. 165-174) compara como `Set<Long>` aunque el método retorna `List<User>`. Si el orden no importa (sin `ORDER BY`), aceptable; si importa, el test no detecta el bug. Verificar en `UserJpaDao.findByIds(...)` si hay `ORDER BY id`.

---

## CHECK SCORECARD

| Regla | Score |
|-------|-------|
| Cero `Mockito.verify` / `Mockito.spy` / `@Spy` | PASS (sólo aparece en comentario explicativo) |
| Cero `@RunWith` / `extends TestCase` / JUnit 4 imports | PASS |
| `@ExtendWith(SpringExtension.class)` o `(MockitoExtension.class)` en todos los tests | PASS |
| `@Rollback` + `@Transactional` + `@ContextConfiguration(classes = TestConfiguration.class)` en DAO tests | PASS |
| Tests de servicios sin `@ContextConfiguration` / `@Value` | PASS |
| Writes con `JdbcTestUtils.countRowsInTableWhere` | PASS para los métodos write probados (pero coverage gap T-06) |
| Reads sin `JdbcTemplate.update` en Arrange | **FAIL** (ImageJpaDaoTest, T-04) |
| `private static final int PAGE_SIZE = 2;` en pagination tests | PASS |
| Constantes de tabla `private static final String XXX_TABLE` | PASS |
| Helper `sqlString` para strings en SQL | PASS (RentJpa, PriceJpa, ProductJpa, UserJpa) |
| Placeholders `"[NAME]"` / `"[PASSWORD]"`, emails reales lowercase | PASS |
| `populator.sql` invariants (price default, size/category) | PASS |
| `schema.sql` HSQLDB sincronizado | **FAIL** parcial — `reports` duplicada (T-01) |
| Cobertura mínima (cada DAO con write → test) | **FAIL** (T-05, T-06) |
| Asserts exactos sobre `Page.content` con orden determinístico | **FAIL** parcial (T-09 en ProductJpaDao filter tests) |
| AAA con 3 comentarios separados | **FAIL** parcial (T-11) |
| Naming `test<Method>When<Condition>Returns<Outcome>` | **FAIL** parcial (T-12) |
| Una llamada al método bajo test en Exercise | **FAIL** (T-02) |
| No usar otro método del mismo DAO en Arrange (read tests) | **FAIL** (T-03) |
| Service tests evitan passthroughs | **FAIL** (T-07) |
| Sin tests comentados | **FAIL** (T-08) |
| Sin `lenient().doThrow` como verify encubierto | **FAIL** (T-10) |

---

## RECOMENDACIONES PRIORIZADAS

1. **CRÍTICO**: Eliminar duplicado de `reports` en `schema.sql` (T-01).
2. **CRÍTICO**: Refactorizar tests con dos calls en Exercise (T-02), arrange con DAO bajo test (T-03), mutaciones en read tests (T-04).
3. **GRAVE**: Agregar tests para `AdminActionServiceImpl.log/findAllPaginated`, `LocationServiceImpl.requestLocation/approve/reject` (transición de estado + mail), `BlockJpaDao.deleteBlock/findManualByProduct`, `PriceDao.findEffectiveByProductIds`, `ReportJpaDao` completo (T-05, T-06).
4. **GRAVE**: Borrar bloque comentado en `ProductStatisticsServiceImplTest` y escribir el test del `ForbiddenException` path (T-08).
5. **GRAVE**: Completar aserciones de pagination en `ProductJpaDaoTest.findByCriteria*` para asertar content ordenado y metadata (T-09).
6. **GRAVE**: Borrar `RentJdbcDaoTest.java` vacío y `RentJdbcDao.java` comentado (T-16).
7. **MEDIO**: Eliminar passthrough tests de service layer (`ImageServiceImplTest`, `FavoriteServiceImplTest`, parte de `PriceServiceImplTest`, parte de `UserServiceImplTest`) — son ruido y violan la regla explícita de la cátedra (T-07).
8. **MEDIO**: Reemplazar `lenient().doThrow(...)` como mecanismo de "no llamar single, llamar batch" por asserts sobre el retorno (T-10).
9. **BAJO**: Unificar AAA con tres bloques (T-11), naming `When…Returns…` (T-12), comparar `Page.content` exacto en vez de `size()+index` (T-14).
