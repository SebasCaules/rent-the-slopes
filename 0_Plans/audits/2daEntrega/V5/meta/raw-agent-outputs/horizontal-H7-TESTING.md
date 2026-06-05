# H7 — Capa TESTING (horizontal cross-proyecto)

**Scope:** `persistence/src/test/java/**/*Test.java` (15 archivos) + `persistence/src/test/resources/{schema.sql, populator.sql}` + `persistence/src/test/java/ar/edu/itba/paw/persistence/TestConfiguration.java` + `services/src/test/java/**/*Test.java` (17 archivos).

**Confirmaciones globales (todas verificadas con grep):**

- 15 tests en `persistence/`, 17 tests en `services/`, **0** en `webapp/` y `models/` (correcto, `docs/testing.md` §"Dónde viven los tests").
- **0** instancias de `Mockito.verify(` / `Mockito.spy(` / `@Spy` en código de tests (verificado con `grep -rn "Mockito.verify\|Mockito.spy\|@Spy" services/src/test/ persistence/src/test/`).
- **0** instancias de `extends TestCase` / `@RunWith` / `junit.framework` (JUnit 5 puro).
- **0** `JdbcTemplate.update(...)` en `Arrange` de tests de lectura (read tests dependen 100% de `populator.sql`).
- **0** `queryForObject` en `Assert` (todos los writes con `JdbcTestUtils.countRowsInTableWhere`).
- **0** `@Disabled` / `@Ignore` / `// @Test` comentado.
- 2135 hits de los headers `// 1. Arrange / // 2. Exercise / // 3. Assert` (AAA aplicado consistentemente).
- `TestConfiguration.java` único en `persistence/src/test/java/...` — `JpaTransactionManager`, HSQLDB `sql.syntax_pgs=true`, `hbm2ddl.auto=validate`, schema + populator vía `DataSourceInitializer`. Correcto.
- `schema.sql` (290 líneas) sincronizado hasta V45 (incluye `product_delivery_spots`, `product_views`, `admin_actions`, `reports`, `review_images`, `products.created_at`). **OK — sin gap de schema** (parecía sospechoso por el listado por orden léxico V8/V9, pero `ls -V` confirma V45).

---

## Findings

### T-01 — `LocationServiceImplTest.thenAnswer(... ReflectionTestUtils.setField(passed, "id", ...))` — **alta** (verify encubierto, reincidencia TP1 ya nominada)

- **Ubicaciones exactas:** `services/src/test/java/ar/edu/itba/paw/services/LocationServiceImplTest.java:97` (testRequestLocationWhenUserExistsReturnsPendingLocation) y `services/.../LocationServiceImplTest.java:133` (testCreateByAdminReturnsActiveLocation).
- **Patrón:** `Mockito.when(locationDao.create(Mockito.any(Location.class))).thenAnswer(inv -> { Location passed = inv.getArgument(0); ReflectionTestUtils.setField(passed, "id", LOCATION_ID); return passed; });` — captura el argumento que el SUT le pasa al mock y luego se assertan campos contra eso. Es la **misma técnica** que la cátedra nominó en TP1 (`docs/correcciones-cohorte.md §2.1`) cuando `ProductServiceImplTest` usaba `AtomicReference + doAnswer`. La diferencia con `Mockito.verify(dao).create(loc)` es estética: ambos atan el test a la implementación.
- **Fix recomendado:** el mock devuelve directo una `Location` ya con id (`Mockito.when(locationDao.create(Mockito.any(Location.class))).thenReturn(locationWithId(LOCATION_ID, ...))`). El service devuelve `locationDao.create(...)` y el test assertea ese return. Sin mutación de arg, sin `ReflectionTestUtils`.
- **Fuente:** `docs/testing.md` §"Why no `Mockito.verify` / `Mockito.spy`"; `docs/correcciones-cohorte.md §2.1` (nominal TP1).

### T-02 — Writes JPA sin `em.flush()` antes del assert — **alta** (correcciones-cohorte §4.1 #8, ERROR CONCEPTUAL GRAVE corrector B grupo 5) (Done)

Hibernate buffera writes en el L1 cache; `JdbcTestUtils.countRowsInTableWhere` lee la BD subyacente. Sin `flush()`, el assert puede pasar con la BD vacía y el test es **falso positivo**. Verificado: solo 11 `em.flush()` en toda la suite de persistencia (Location 5, ProductDeliverySpot 3, Review 1, Report 1, Rent 1, AdminAction 2). El resto de los writes JPA asserta sin flushear.

**Casos exactos (todos asseratan `JdbcTestUtils.countRowsInTableWhere` sin `em.flush()` previo):**

| Archivo | Línea (`@Test`) | Método |
|---|---|---|
| `persistence/src/test/java/ar/edu/itba/paw/persistence/RentJpaDaoTest.java` | 114 | `testCreateRentReturnsRent` |
| | 351 | `testUpdateStatusWhenStatusChangesReturnsUpdatedStatus` |
| | 365 | `testUpdateStatusWhenStatusDoesNotChangeReturnsSameStatus` |
| | 378 | `testUpdatePaymentImageUpdatesPaymentImage` |
| | 393 | `testCreateRentDefaultsPaymentMethodToUpload` |
| | 411 | `testUpdatePaymentMethodPersistsPaymentMethod` |
| `persistence/.../BlockJpaDaoTest.java` | 66 | `testCreateBlockReturnsBlock` |
| `persistence/.../ImageJpaDaoTest.java` | 43 | `testCreateImage` |
| `persistence/.../UserJpaDaoTest.java` | 88 | `testCreateUserReturnsUser` y **TODOS** los `update*` (líneas 234, 248, 269, 287, 306, 320, 334, 348, 361, 378, 391, 404, 417, 432) — UserJpaDaoTest tiene **CERO** `em.flush()` en todo el archivo y ~19 writes |
| `persistence/.../FavoriteJpaDaoTest.java` | 49, 63, 77, 91 (writes via DAO con `assertEquals(N, JdbcTestUtils...)`) |
| `persistence/.../ProductImagesJpaDaoTest.java` | 53, 69, 87, 101, 229, 247 (multiples writes sin flush) |

- **Por qué es alta:** afecta a ~40+ tests; muchos pueden ser falsos positivos hoy mismo. La cátedra del TP2 lo marcó como "error conceptual grave" al grupo 5 del corrector B.
- **Fix:** después de cada llamada a un método de write del DAO (create/update/delete) y antes del `JdbcTestUtils.countRowsInTableWhere`, agregar `em.flush();`. Necesita inyectar `@PersistenceContext EntityManager em` donde no esté ya. UserJpaDaoTest, ImageJpaDaoTest, FavoriteJpaDaoTest, ProductImagesJpaDaoTest **no inyectan `em`**.
- **Fuente:** `docs/correcciones-cohorte.md §4.1 #8` ("Tests de Hibernate sin `em.flush()` antes del assert").

### T-03 — `Mockito.lenient()` como muleta repetida (~10 ocurrencias) — **media** (Done)

- **PriceServiceImplTest** (6): líneas 149, 150, 156, 157, 179, 180. Stubs lenient de `defaultPrice.getInsertedAt()` y `getId()` "por si EFFECTIVE_ORDER no short-circuita". Justificado en comentario pero acumula ruido.
- **ProductServiceImplTest** (4): líneas 114, 116, 124, 131 (helpers `mockDeliverySpots`, `mockRatings`, `mockAssemble`). Aquí están razonablemente justificadas porque son helpers compartidos entre tests donde a veces no se ejerce el path.
- **Por qué importa:** `docs/testing.md` §"Strict stubs and `lenient()`" dice "Avoid lenient stubs as the default — they hide stale code". 10 ocurrencias en 2 archivos es manejable pero conviene auditar caso por caso si todavía hacen falta. **No es bloqueante.** No hay un patrón "lenient como default en TODOS los tests" como sugería B-12.
- **NO se encontró lenient() en ReportServiceImplTest, ProductImageServiceImplTest, ImageServiceImplTest** (los flagged por B-12). Cierre falso positivo previo o ya corregido.

### T-04 — `assertDoesNotThrow` como contrato único — **bajo/no-issue**

- **Único hit en toda la suite:** `persistence/src/test/java/ar/edu/itba/paw/persistence/ProductDeliverySpotJpaDaoTest.java:133` (`testCreateAllowsDuplicateDescriptionForSameProduct`).
- **Análisis:** NO es el patrón anti-tip. El test usa `assertDoesNotThrow` **además** del assert real (`JdbcTestUtils.countRowsInTableWhere` en línea 139) — el `assertDoesNotThrow` es solo para "no falla por unique constraint", y el assert verdadero es la fila persistida. Justificado por el comentario del test ("La uniqueness se enforza solo en validator, no en BD").
- **Veredicto:** **OK — no es violación**. M-28 está **0** hits genuinos.

### T-05 — Naming `When<Cond>Then<Outcome>` (no canónico `When<Cond>Returns<Outcome>`) — **bajo**

`docs/testing.md` (línea ~67) prescribe `test<MethodName>When<Condition>Returns<ExpectedOutcome>`. Hits relevantes con `Then` en vez de `Returns`:

- `services/.../PriceServiceImplTest.java:41` (testCreatePriceWhenValidInputThenReturnsCreatedPrice — "ThenReturns" es OK; pero hay un Then).
- `services/.../UserServiceImplTest.java` (líneas 136, 184, 196, 207, 219, 234, 248, 262, 277, 291, 305, 324, 338 — 13 tests con `Then`).
- `services/.../RentServiceImplTest.java` (líneas 257, 340, 372, 411, 446, 503, 543, 582, 623, 782, 811 — 11 tests con `Then`).
- `services/.../BlockServiceImplTest.java` (líneas 29, 51, 70, 83, 102 — los 4 tests usan `Then`).

**Inconsistencia.** No descuenta nota pesado pero es estilo cátedra ignorado en ~28 tests. Fix mecánico (rename).

### T-06 — Tests con multiple stubs de `thenThrow` que el SUT puede no ejercer — **bajo**

Hits de `thenThrow` (cada uno revisado): `ReportServiceImplTest:77` (ResourceNotFoundException — caso unhappy explícito, OK); `ReviewServiceImplTest:229` (DataIntegrityViolationException — concurrent duplicate, OK); `ProductViewServiceImplTest:130` (RuntimeException "boom" — async swallow check); `ProductImageServiceImplTest:83,170`; `RentServiceImplTest:164`; `FavoriteServiceImplTest:68`; `ImageServiceImplTest:164,174,184`. **Todos genuinos paths unhappy assertados con `assertThrows`.** No es "stub trampa estilo `should not be used`". M-27 está **0**.

### T-07 — Cobertura faltante: `AdminActionServiceImpl` sin test — **alta**

- `services/src/main/java/ar/edu/itba/paw/services/AdminActionServiceImpl.java:33-54` — método `log(adminUserId, actionType, targetType, targetId, reason)` con **4 ramas de validación** (`MissingRequiredFieldException` por cada uno de los 4 args null) + DAO call + log. Es **lógica de negocio testeable** (no es pass-through).
- **No existe `AdminActionServiceImplTest.java`** en `services/src/test/`. Cuatro happy/unhappy paths sin cobertura.
- `docs/testing.md` §"What to test in services" + `docs/testing.md` §"Required test coverage": *"All flows that touch the database must have tests — happy paths AND unhappy paths."*
- **Fix:** crear `AdminActionServiceImplTest` con: 1 happy (`log` válido devuelve `AdminAction`) + 4 unhappy (cada arg null → `MissingRequiredFieldException`).

### T-08 — DEAD TEST: `RentJdbcDaoTest.java` — **bajo (sólo limpieza)** (Done)

- **Ubicación:** `persistence/src/test/java/ar/edu/itba/paw/persistence/RentJdbcDaoTest.java`.
- **Contenido:** archivo de 4 líneas con SOLO un comentario "Tests de la implementación legacy JDBC reemplazada por RentJpaDao. Ver RentJpaDaoTest para la suite activa." **No tiene `class`, no tiene `@Test`, no tiene `import`.** No compila como test (no es un tipo JUnit) pero tampoco rompe el build porque solo tiene el `package`.
- **`RentJdbcDao.java` no existe** en `persistence/src/main/java/` (solo `RentJpaDao.java`). El archivo está bien señalizado como deprecado.
- **Fix:** borrar el archivo (`git rm`). Mantener un stub vacío en `src/test/` es ruido de repo. La nota de redirección a `RentJpaDaoTest` puede ir como `// ...` en el `RentJpaDaoTest.java` mismo (o no ir, el grep ya guía).

### T-09 — Cobertura faltante: `EmailServiceImpl` tests ya existen pero ~29 métodos `@Async void` → no se puede assertar el retorno — **media** (plan ya existe)

- `EmailServiceImplTest.java` existe pero todos los métodos públicos son `@Async void`, así que no se assertea retorno. Plan ya consolidado: `0_Plans/cross-cutting/plan_email-service-async-boolean.md` — convertir ~29 métodos a `@Async Boolean`.
- **No es un finding nuevo, pero confirma el problema.**

### T-10 — `EmailVerificationServiceImpl` / `PasswordResetServiceImpl` / `BlockServiceImpl` — **bien cubiertos**

Auditados: `EmailVerificationServiceImplTest.java` (13 tests, happy + unhappy de issueToken, verifyByToken, resendByEmail; usa `assertThrows` apropiado). `PasswordResetServiceImplTest.java` existe (11 tests). `BlockServiceImplTest.java` (4 tests, todos los métodos del service cubiertos). **OK.**

---

## Patrones (≥3 archivos)

### P-T01 — Writes JPA sin `em.flush()` antes de `JdbcTestUtils` (T-02)

**Archivos:** `RentJpaDaoTest.java` (6 tests), `BlockJpaDaoTest.java` (1 test), `ImageJpaDaoTest.java` (1 test), `UserJpaDaoTest.java` (~19 tests, **el archivo NO inyecta `em`**), `FavoriteJpaDaoTest.java` (4 tests), `ProductImagesJpaDaoTest.java` (≥6 tests). Total: **~40+ tests** afectados. ERROR CONCEPTUAL GRAVE recurrente del TP2 (corrector B grupo 5). Único fix mecánico: agregar `em.flush()` antes de cada `JdbcTestUtils.countRowsInTableWhere` que sigue a un write JPA.

### P-T02 — Naming `When...Then<Outcome>` (T-05)

**Archivos:** `PriceServiceImplTest.java`, `UserServiceImplTest.java`, `RentServiceImplTest.java`, `BlockServiceImplTest.java` (4+ archivos, ~28+ tests). Convención del proyecto es `Returns<Outcome>` (`docs/testing.md` línea ~67). Rename mecánico.

### P-T03 — `Mockito.lenient()` agrupado en 2 archivos (T-03)

`PriceServiceImplTest.java` (6) y `ProductServiceImplTest.java` (4). Justificadas con comentario pero conviene re-auditar caso por caso. No es patrón cross-suite.

---

## Rechequeo obligatorio (present/absent con evidencia)

| ID | Veredicto | Evidencia |
|---|---|---|
| **B-10** (creates JPA sin `em.flush()` — Rent/Block/Image) | **PRESENT (peor de lo reportado)** | RentJpaDaoTest L114,351,365,378,393,411 sin flush; BlockJpaDaoTest L66; ImageJpaDaoTest L43; **+** UserJpaDaoTest entero (no inyecta `em`, ~19 writes); +Favorite, +ProductImages. ~40+ tests totales. Ver T-02 / P-T01. |
| **B-12** (Mockito.lenient() ~10 default en Report/ProductImage/Image/ProductServiceImplTest) | **FALSO en parte** | Total **10** ocurrencias, pero solo en `PriceServiceImplTest` (6) y `ProductServiceImplTest` (4). **CERO** en `ReportServiceImplTest`, `ImageServiceImplTest`, `ProductImageServiceImplTest` (los que flaggeaba B-12). Ya estaban limpios o nunca tuvieron. Ver T-03. |
| **M-27** (stubs-trampa `lenient().thenThrow("should not be used")` = verify encubierto) | **ABSENT** | `grep -rn "should not be used\|thenThrow.*should\|thenThrow.*never"` → 0 hits. Todos los `thenThrow` son paths unhappy genuinos assertados con `assertThrows`. Ver T-06. |
| **M-28** (`assertDoesNotThrow` como contrato único) | **ABSENT (1 hit no-issue)** | Único hit `ProductDeliverySpotJpaDaoTest.java:133` **acompañado** de un `assertEquals(2, JdbcTestUtils.countRowsInTableWhere(...))` real. No es contrato único. Ver T-04. |
| **M-29** (read tests con `insert/queryForObject` en `Arrange` — ImageJpaDaoTest, UserJpaDaoTest) | **ABSENT** | `grep -rn "JdbcTemplate.*update\|jdbcTemplate\.update"` en `persistence/src/test/` → 0 hits. `grep -n queryForObject` → 0 hits. Read tests dependen 100% del populator. |
| **M-30** (test comentado en ProductStatisticsServiceImplTest) | **ABSENT** | `grep -rn "//.*@Test\|/\* @Test" persistence/ services/` → 0 hits. Tampoco `@Disabled`/`@Ignore`. 4 `@Test` activos en ProductStatisticsServiceImplTest (280 líneas — el conteo bajo es porque los tests son largos, no porque haya tests comentados). |
| **DEAD TEST `RentJdbcDaoTest.java`** | **EXISTE pero es STUB DOCUMENTAL — NO compila como test, NO rompe build** | El archivo (4 líneas) tiene solo `package ar.edu.itba.paw.persistence;` + 2 líneas de comentario que apuntan a `RentJpaDaoTest`. No tiene `class`, no tiene `@Test`, no tiene `import`. `RentJdbcDao.java` **no existe** en `src/main/java` (sólo `RentJpaDao.java` está vivo). Acción: `git rm` el stub (ruido de repo). Severidad: bajo. Ver T-08. |
| **Cobertura faltante (AdminAction/PasswordReset/EmailVerification/BlockServiceImpl)** | **AdminAction: AUSENTE (alta)** ; resto OK | `AdminActionServiceImpl.log` tiene 4 ramas validación + DAO + log → SIN test. PasswordReset/EmailVerification/Block: tests existen y cubren happy + unhappy. Ver T-07 / T-10. |

---

## Resumen ejecutivo

**Severidad consolidada de la capa testing:** una alta sistémica (P-T01 / T-02), una alta puntual (T-07), una alta nominada (T-01 reincidencia TP1), 1 media (T-03), 2 bajas (T-05, T-08), todo lo demás absent / verificado.

**Lo prioritario:**

1. **T-02 / P-T01 — `em.flush()` ausente en ~40+ writes JPA.** ERROR CONCEPTUAL GRAVE del TP2. Fix mecánico pero atraviesa 6 archivos y un par no inyecta `em`. **Plan necesario.**
2. **T-01 — LocationServiceImplTest `thenAnswer + ReflectionTestUtils.setField`.** Es la reincidencia exacta del nominal TP1 (`docs/correcciones-cohorte.md §2.1`, AtomicReference + doAnswer). Penalización doble en TP2. **Plan necesario.**
3. **T-07 — `AdminActionServiceImpl` sin test.** Lógica de validación testeable, gap explícito de cobertura. **Plan necesario.**
4. **T-03 — auditar 10 `lenient()` en Price/Product** (no bloqueante).
5. **T-05 — renames When/Then → When/Returns** (estilo).
6. **T-08 — `git rm RentJdbcDaoTest.java`** (1 línea de cleanup).

**Lo que está bien (no descuento):**

- 0 `Mockito.verify` / `Mockito.spy` directos.
- 0 `extends TestCase` / `@RunWith`.
- 0 read tests con `JdbcTemplate.update` en Arrange.
- 0 `queryForObject` en asserts.
- 0 tests comentados / `@Disabled`.
- AAA aplicado consistentemente (2135 hits de los headers de paso).
- `PAGE_SIZE = 2` constante presente en TODOS los DAO tests con paginación (8 archivos).
- `sqlString()` helper presente en RentJpaDaoTest, ProductDeliverySpotJpaDaoTest, otros.
- Placeholders `[NAME]` / `[PASSWORD]` aplicados en UserJpaDaoTest.
- Schema `schema.sql` sincronizado con V45 (review_images, product_delivery_spots, products.created_at, admin_actions, etc.).
- TestConfiguration correcta (HSQLDB `sql.syntax_pgs=true`, `hbm2ddl.auto=validate`, JpaTransactionManager).
- Cero tests en `webapp/` y `models/`.

**Bottom line:** la capa testing está estructuralmente sana, pero el bug del `em.flush()` ausente puede estar generando ~40 falsos positivos hoy mismo, y la reincidencia TP1 de `LocationServiceImplTest` es la que más nota cuesta en este corte. AdminAction es el único gap real de cobertura.
