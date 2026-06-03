# Auditoría Forense — Capa TESTING (H7)

> Branch `main` · commit `caafdf0` · Rent The Slopes (PAW 2026A Grupo 10)
> Scope: `persistence/src/test/`, `services/src/test/`, `populator.sql`, `schema.sql`, `TestConfiguration.java`, búsqueda de tests en `webapp/` y `models/`.

## Veredicto general

La suite de testing está **notablemente sana** comparada con findings históricos del Grupo 10 (TP1):
- **Cero** `Mockito.verify` / `Mockito.spy` directos.
- **Cero** `AtomicReference + doAnswer` (el finding nominal TP1 fue erradicado).
- **Cero** `assertDoesNotThrow` como único contrato.
- **Cero** JUnit 3/4 (`@RunWith`, `extends TestCase`, `org.junit.Assert`).
- **Cero** tests en `webapp/` o `models/` (regla del equipo respetada).
- **Cero** `System.out` / `printStackTrace` / `@Disabled` en tests.
- Todas las clases de persistencia tienen las 4 anotaciones (`@Rollback`, `@Transactional`, `@ExtendWith(SpringExtension.class)`, `@ContextConfiguration(classes = TestConfiguration.class)`).
- Todas las clases de servicios usan `@ExtendWith(MockitoExtension.class)` **sin** Spring context.
- `schema.sql` está sincronizado hasta la migración Flyway más reciente (V37).
- `populator.sql` cumple invariantes de dominio (todo product tiene default price; sizes consistentes con Category).
- AAA con comentarios `// 1. Arrange` / `// 2. Exercise` / `// 3. Assert` presente en el 100% de los `@Test`.

Sin embargo, persisten algunos findings reales (un `Mockito.verify` **encubierto** vía `argThat`/`thenAnswer`, archivos zombi, tests de passthrough, faltante de cobertura de lógica de negocio real, y la trampa nueva TP2 de `em.flush()` aplicada de forma inconsistente).

---

# PARTE A — HALLAZGOS INDIVIDUALES

---

## HALLAZGO [T1] — `RentJpaDaoTest.java` zombi: archivo legacy sin tests
- **Severidad:** BAJA
- **Archivo:** `persistence/src/test/java/ar/edu/itba/paw/persistence/RentJdbcDaoTest.java:1-5` (archivo completo, 4 líneas)
- **Código actual:**
  ```java
  package ar.edu.itba.paw.persistence;

  // Tests de la implementación legacy JDBC reemplazada por RentJpaDao.
  // Ver RentJpaDaoTest para la suite activa.
  ```
- **Problema:** Archivo `*JdbcDaoTest.java` sin clase, sin `@Test`, sin contenido — un placeholder muerto que quedó tras la migración `RentJdbcDao → RentJpaDao`. El foco #23 lo señala explícitamente: "archivos `*JdbcDaoTest` legacy sin reemplazo — verificar `RentJdbcDaoTest.java`". El reemplazo activo (`RentJpaDaoTest.java`, 889 líneas) ya existe, así que este archivo es pura basura de repo.
- **Fix:** `git rm persistence/src/test/java/ar/edu/itba/paw/persistence/RentJdbcDaoTest.java`. La nota explicativa puede ir como comentario en `RentJpaDaoTest` si se quiere conservar la traza.
- **Justificación:**
  - `docs/guidelines.md` §"Repository hygiene": "These should never be committed: ... Tests commented out (delete them or fix them)." Un archivo de test sin tests es equivalente a un test comentado.
  - `docs/anti-patterns.md` §"Pushear archivos de IDE / configs vacíos / artifacts": "configuraciones vacías, tests comentados. Limpiar el `.gitignore` y revisar antes de cada commit."

---

## HALLAZGO [T2] — `test.sql` zombi: fixture huérfano y desincronizado de `populator.sql`
- **Severidad:** MEDIA
- **Archivo:** `persistence/src/test/resources/test.sql:1-228` (archivo completo)
- **Código actual:** Copia en dialecto PostgreSQL (`'\x010203'` en vez de `X'010203'`, encabezado `-- psql -U pawdbuser -d paw` + `DROP SCHEMA public CASCADE`) del contenido de `populator.sql`.
- **Problema:**
  1. `TestConfiguration.databasePopulator()` (`TestConfiguration.java:69-74`) carga **únicamente** `schema.sql` + `populator.sql`. `test.sql` **no está referenciado en ningún lado** (`grep -rn "test.sql"` → cero referencias en código).
  2. El archivo ya **divergió** de `populator.sql`: le faltan los users 13/14 (admin-invite stubs), las `UPDATE users SET invited_as_admin`, toda la tabla `locations`, y los `ALTER TABLE ... RESTART WITH` (21 líneas de diff). Es un fixture stale que nadie mantiene.
  3. Riesgo de drift: un dev podría editar `test.sql` creyendo que es el populator real y no ver efecto, o copiar de él datos obsoletos.
- **Fix:** Eliminar `test.sql` (`git rm persistence/src/test/resources/test.sql`). Si se necesita un snapshot PostgreSQL para sembrar la BD local, documentarlo en `docs/setup.md` o moverlo fuera de `src/test/resources/` (que es classpath de tests) a `0_Plans/` o `docs/`.
- **Justificación:**
  - `docs/anti-patterns.md` §"Pushear archivos de IDE / configs vacíos / artifacts": el corrector castiga artefactos muertos en el repo.
  - `docs/testing.md` §"Persistence test — populator.sql": el fixture canónico de tests es `populator.sql`; tener una segunda copia stale viola "Uses a known and controlled dataset" y "Avoids data duplication across tests".
  - `docs/correcciones-cohorte.md` §5 (checklist): "Sin tests comentados" / hygiene de repo — un fixture duplicado y stale es el mismo tipo de ruido.

---

## HALLAZGO [T3] — `RentServiceImplTest.testFindActiveByProductDelegatesToDaoWithNonTerminalStatuses` testea implementación vía `argThat`
- **Severidad:** ALTA
- **Archivo:** `services/src/test/java/ar/edu/itba/paw/services/RentServiceImplTest.java:1160-1183`
- **Código actual:**
  ```java
  public void testFindActiveByProductDelegatesToDaoWithNonTerminalStatuses() {
      // 1. Arrange
      final Long productId = 42L;
      final Rent mockRent = Mockito.mock(Rent.class);
      Mockito.when(rentDao.findByProduct(
              Mockito.eq(productId),
              Mockito.argThat(s ->
                      s.contains(RentStatus.PENDING) &&
                      s.contains(RentStatus.APPROVED) &&
                      ... 7 status más ...
                      !s.contains(RentStatus.REJECTED) &&
                      !s.contains(RentStatus.CANCELLED))))
              .thenReturn(List.of(mockRent));
      // 2. Exercise
      final List<Rent> result = rentService.findActiveByProduct(productId);
      // 3. Assert
      Assertions.assertEquals(List.of(mockRent), result);
  }
  ```
- **Problema:** El método bajo prueba (`RentServiceImpl.findActiveByProduct`, líneas 751-753) es un **passthrough** que solo agrega la constante `CALENDAR_STATUSES`: `return rentDao.findByProduct(productId, CALENDAR_STATUSES);`. El test:
  1. Testea un passthrough (foco #12).
  2. La validación real (qué statuses componen "activo") vive en el `argThat(...)`, que es un **`Mockito.verify` encubierto**: inspecciona el argumento exacto que el service le pasa al DAO. El único `Assertions.*` (`assertEquals(List.of(mockRent), result)`) valida solo que el passthrough devuelve lo que el mock retorna — el comportamiento observable es trivial. Si mañana se refactoriza el set de statuses, el test rompe aunque el comportamiento observable (catálogo correcto) no cambie.
  3. Qué statuses son "no terminales" es un detalle de filtrado de DAO — debe testearse en `RentJpaDaoTest#testFindByProduct*` (que ya existe), no inspeccionando el arg del mock.
- **Fix:** Eliminar este test (el comportamiento de `findByProduct` con esos statuses ya está cubierto por `RentJpaDaoTest`). Si se quiere documentar el contrato de `CALENDAR_STATUSES`, hacerlo con un test de persistencia que ejercite los rents del populator y verifique qué se incluye/excluye.
- **Justificación:**
  - `docs/testing.md` §"Why no `Mockito.verify` / `Mockito.spy`": "`verify(dao).create(args)` ... validate that a specific *method* was called with specific arguments. That is testing the **implementation**, not the **observable behavior**." Usar `argThat` para condicionar el stub a los args exactos es la versión disfrazada del mismo anti-patrón.
  - `docs/testing.md` §"What to test in services": "If a service method is a passthrough to a DAO, do not write a service test — write the DAO test instead." `findActiveByProduct` es exactamente eso.
  - `docs/correcciones-cohorte.md` §2.1 "Tests (graves problemas)": los 4 tests con `AtomicReference + doAnswer` fueron nominados como "reimplementar `Mockito.verify`. Testea implementación, no comportamiento." Este `argThat` es la misma clase de finding (reincidencia TP1→TP2 = penalización doble).

---

## HALLAZGO [T4] — `BlockServiceImplTest` testea solo passthroughs y NO cubre la lógica de negocio real
- **Severidad:** ALTA
- **Archivo:** `services/src/test/java/ar/edu/itba/paw/services/BlockServiceImplTest.java:28-113` (las 5 tests)
- **Código actual:** Las 5 tests ejercitan `createBlock`, `findById` (×2) y `getBlocksByProduct` (×2).
- **Problema:** Cruzando contra `BlockServiceImpl.java`:
  - `createBlock` (líneas 33-38): delega a `blockDao.createBlock` + log → **passthrough**.
  - `findById` (líneas 42-44): `return blockDao.findById(id);` → **passthrough puro**.
  - `getBlocksByProduct` (líneas 48-50): `return blockDao.getBlocksByProduct(productId);` → **passthrough puro**.

  Mientras tanto, los métodos con **lógica de negocio real quedan sin un solo test**:
  - `createManualBlock` (líneas 70-81): valida `blockFrom.isBefore(LocalDate.now())` → lanza `InvalidBlockDateException`. **0 tests** (ni happy ni unhappy).
  - `deleteManualBlock` (líneas 83-94): ownership/integridad — verifica que el block pertenezca al product → lanza `ResourceNotFoundException` en 2 ramas. **0 tests**.
  - `getBlockedDateRanges` (líneas 58-68): fusiona dos colecciones (`getBlocksByProduct` + `findManualByProduct`) mapeadas a `BlockedDateRange`. **0 tests**.

  Doble finding: (a) se testean 3 passthroughs (foco #12), (b) no se cubre ninguna de las 3 ramas de negocio con happy + unhappy path (foco #21). El `assertThrows` count de este archivo es **0**, confirmando ausencia de unhappy paths.
- **Fix:**
  1. Eliminar las 5 tests de passthrough (`createBlock`, `findById ×2`, `getBlocksByProduct ×2`) — el DAO test (`BlockJpaDaoTest`) ya las cubre.
  2. Agregar tests para `createManualBlock` (happy: fecha futura → block; unhappy: fecha pasada → `InvalidBlockDateException`), `deleteManualBlock` (happy; unhappy block inexistente; unhappy block de otro product → `ResourceNotFoundException`), y `getBlockedDateRanges` (fusión correcta de manual + automático).
- **Justificación:**
  - `docs/testing.md` §"What to test in services": "Test services **only when they have business logic**. If a service method is a passthrough to a DAO, do not write a service test." y "Single-line `return dao.findById(id);` → no service test needed."
  - `docs/testing.md` §"Required test coverage": "For each service method that mutates state: One test for the happy path. One test per business rule that can reject the input (validation failure, wrong state, ownership violation, etc.)." `createManualBlock` y `deleteManualBlock` mutan estado y tienen reglas que rechazan input — están sin cubrir.
  - `docs/correcciones-cohorte.md` §5 checklist: "Tests cubren happy y unhappy paths (`assertThrows`)." — este archivo tiene 0 `assertThrows` mientras la clase bajo test tiene 3 ramas de excepción.

---

## HALLAZGO [T5] — `ImageJpaDaoTest.testCreateImage` no assertea la columna persistida `bytes`
- **Severidad:** MEDIA
- **Archivo:** `persistence/src/test/java/ar/edu/itba/paw/persistence/ImageJpaDaoTest.java:43-57`
- **Código actual:**
  ```java
  public void testCreateImage() {
      // 1. Arrange
      final byte[] bytes = new byte[]{1, 2, 3, 4, 5};
      // 2. Exercise
      final Image result = imageDao.createImage(bytes);
      // 3. Assert
      Assertions.assertNotNull(result);
      Assertions.assertNotNull(result.getId());
      Assertions.assertArrayEquals(bytes, result.getBytes());
      Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, IMAGES_TABLE,
              "id = " + result.getId()));   // <-- solo chequea id, no bytes
  }
  ```
- **Problema:** `createImage` persiste la columna `bytes` (y `protected`). El assert contra la BD (`countRowsInTableWhere`) solo verifica `id = result.getId()` — no compara la columna `bytes` persistida. El `assertArrayEquals(bytes, result.getBytes())` valida el **objeto retornado** en memoria, no la fila escrita. La regla del equipo exige que un write-test assertee **todas** las columnas persistidas contra la BD; con el assert actual, el test pasa aunque Hibernate haya escrito `bytes` distinto o NULL.
- **Fix:** Incluir la columna `bytes` en la condición:
  ```java
  Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, IMAGES_TABLE,
          "id = " + result.getId() + " AND bytes = X'0102030405'"));
  ```
  (HSQLDB acepta literales de binario `X'...'`; alternativamente comparar `protected = FALSE` si aplica el default).
- **Justificación:**
  - `docs/testing.md` §"Unit Boundaries": "When a DAO write method (create **or** update) persists multiple columns, every test for that method must assert **all** persisted columns in `Assert`. ... omitting any column means the test passes even if that column was never written."
  - `docs/testing.md` §"When a write-method test persists explicit values declared in Arrange, the Assert condition must compare the stored columns to those exact values; do not weaken the check to `IS NOT NULL`." Aquí se omitió `bytes` por completo, que es más débil que `IS NOT NULL`.

---

## HALLAZGO [T6] — `LocationServiceImplTest.testFindFeaturedReturnsTheFeaturedLocationsResolvedByTheDao` testea un passthrough
- **Severidad:** BAJA
- **Archivo:** `services/src/test/java/ar/edu/itba/paw/services/LocationServiceImplTest.java:272-287`
- **Código actual:** Test que stubbea `locationDao.findFeatured(...)` y assertea que el service devuelve esos ids.
- **Problema:** `LocationServiceImpl.findFeatured()` (líneas 118-120) es `return locationDao.findFeatured(FEATURED_LOCATION_IDS);` — un passthrough que solo provee la constante de ids. El propio comentario del test (líneas 268-269 y 273-275) admite que "the id/status filtering now lives in SQL: see LocationJpaDaoTest#testFindFeatured*" — es decir, el DAO test ya cubre el comportamiento real. Testear el passthrough es exactamente lo que el foco #12 prohíbe.
- **Fix:** Eliminar este test; el comportamiento está cubierto por `LocationJpaDaoTest#testFindFeatured*`. (Nota: el filtrado por la constante `FEATURED_LOCATION_IDS` es trivial; no agrega lógica testeable.)
- **Justificación:**
  - `docs/testing.md` §"What to test in services": "Single-line `return dao.findById(id);` → no service test needed (the DAO test covers it)."
  - `docs/anti-patterns.md` §"Severidad: estilo": el corrector marca tests redundantes que duplican cobertura del DAO.

---

# PARTE B — PATRONES (≥3 instancias)

---

## PATRÓN [B1] — Tests JPA de escritura sin `em.flush()` antes del assert `JdbcTestUtils` (trampa nueva TP2 aplicada de forma inconsistente)
- **Severidad:** MEDIA
- **Archivos afectados (write-tests sin flush):**
  - `persistence/src/test/java/ar/edu/itba/paw/persistence/RentJpaDaoTest.java:107-134` (`testCreateRentReturnsRent`), `:251-261` (`testMarkReminderSent`), `:297-308` (`testUpdateStatus...`), `:325-337` (`testUpdatePaymentImage...`), `:340-355` (`testCreateRentDefaultsPaymentMethodToUpload`), `:358-369` (`testUpdatePaymentMethod...`) — 0 `em.flush()` en todo el archivo.
  - `persistence/src/test/java/ar/edu/itba/paw/persistence/ProductImagesJpaDaoTest.java` (14 tests, varios write con native SQL) — 0 `em.flush()`.
  - `persistence/src/test/java/ar/edu/itba/paw/persistence/FavoriteJpaDaoTest.java:55-103` (`testAddFavorite...`, `testRemoveFavorite...`) — 0 `em.flush()`.
  - `persistence/src/test/java/ar/edu/itba/paw/persistence/ProductJpaDaoTest.java` (writes `createProduct`, `updateProduct`, `updateStatus...`) — 0 `em.flush()`.
  - `persistence/src/test/java/ar/edu/itba/paw/persistence/PriceJpaDaoTest.java` (`createPrice` write) — 0 `em.flush()`.
  - `persistence/src/test/java/ar/edu/itba/paw/persistence/ImageJpaDaoTest.java:44-57` (`testCreateImage`) — 0 `em.flush()`.
  - `persistence/src/test/java/ar/edu/itba/paw/persistence/ReviewJpaDaoTest.java` (write `save`) — 0 `em.flush()`.

  **Contraste — los que SÍ flushean:** `AdminActionJpaDaoTest.java:86,118`, `LocationJpaDaoTest.java:82,111,354,370,389`, `ReportJpaDaoTest.java:99`.
- **Problema común:** La directiva nueva TP2 (corrector B, grupo 5) exige `em.flush()` antes de cualquier `JdbcTestUtils.countRowsInTableWhere(...)` en tests Hibernate, porque sin flush los writes quedan en el first-level cache y el assert lee la BD subyacente vacía → el test pasa con BD vacía (falso positivo). El equipo aplicó la directiva de forma **inconsistente**: algunos DAOs (AdminAction, Location, Report) flushean en el test, otros (Rent, Product, ProductImages, Favorite, Price, Image, Review) no.
  - **Atenuante técnico (no exime del finding):** los write-paths actuales escriben a la BD de forma implícita: `em.persist()` con `@GeneratedValue(IDENTITY)` (verificado en `Rent`, `Product`, `User`, `Price`) fuerza el INSERT inmediato para obtener el id; los `executeUpdate()` de JPQL bulk / native SQL escriben directo. Por eso hoy los tests no dan falso positivo. **Pero** la robustez depende de un detalle de la estrategia de generación de id y del tipo de query: si mañana un DAO cambia a `SEQUENCE`/`TABLE` o usa `em.merge()` (que NO flushea solo), los tests sin `em.flush()` empezarán a pasar con BD vacía silenciosamente. La directiva existe justamente para no depender de ese detalle.
- **Fix sistémico:** Agregar `em.flush();` al final del paso `// 2. Exercise` (antes del assert) en **todos** los write-tests JPA, uniformando con el patrón ya usado en AdminAction/Location/Report. Inyectar `@PersistenceContext EntityManager em` donde falte (`RentJpaDaoTest` ya lo tiene; `ImageJpaDaoTest`, `FavoriteJpaDaoTest`, `PriceJpaDaoTest`, `ProductImagesJpaDaoTest` deben agregarlo).
- **Justificación:**
  - `docs/correcciones-cohorte.md` §4.1.8 "Tests de Hibernate sin `em.flush()` antes del assert" (Grupo 5 corrector B): "Sin `flush()`, los writes quedan en el first-level cache y `JdbcTestUtils.countRowsInTableWhere(...)` lee la BD subyacente y el assert pasa con BD vacía."
  - `docs/correcciones-cohorte.md` §5 checklist TP2: "Tests de Hibernate hacen `em.flush()` antes del assert."
  - `docs/anti-patterns.md` §"Tests de Hibernate sin `em.flush()` antes del assert": mismo finding, marcado como trampa nueva del TP2.

---

## PATRÓN [B2] — `Mockito.verify` encubierto vía `argThat` que valida los argumentos exactos pasados al mock
- **Severidad:** ALTA
- **Archivos afectados:**
  - `services/src/test/java/ar/edu/itba/paw/services/RentServiceImplTest.java:1166-1175` (`testFindActiveByProductDelegatesToDaoWithNonTerminalStatuses` — el `argThat` valida los 9 statuses exactos del set; ver [T3]).
  - `services/src/test/java/ar/edu/itba/paw/services/ProductServiceImplTest.java:691-693` (`testSearchCatalogWhenBlankQueryReturnsEmptyPage` — `argThat(c -> c.getQuery() == null && c.getPageNumber() == 1)` valida el trimming/clamp).
  - `services/src/test/java/ar/edu/itba/paw/services/ProductServiceImplTest.java:725-731` (`testSearchCatalogWhenFiltersProvidedReturnsFilteredPage` — `argThat` con 5 condiciones; el comentario lo confiesa: *"argThat enforces the service forwarded the trimmed query, the filters, and the order-by intact. Any deviation and the stub returns null."*).
- **Problema común:** En vez de assertar el **valor de retorno observable**, estos tests condicionan el stub (`when(dao.x(argThat(...))).thenReturn(...)`) a que los argumentos pasados al DAO sean exactamente los esperados. Si el service no transforma bien el input (no trimea `"  scarpa  "` → `"scarpa"`, no clampea la página), el `argThat` no matchea, el stub devuelve `null`/default, y el comportamiento "real" que se pretende verificar (la transformación de input) queda validado **solo a través del matcher**, no de un `Assertions.*`. El único assert observable (`result.getContent().isEmpty()` / `assertEquals(List.of(mockRent), result)`) es trivial y pasaría igual. Esto es funcionalmente idéntico a `Mockito.verify(dao).x(argThat(...))` — testea la **implementación** (qué args se forwardearon), no el comportamiento observable. Es el mismo error conceptual que el `AtomicReference + doAnswer` nominado en nuestro TP1.
- **Fix sistémico:**
  - Para el trimming/clamp (ProductServiceImplTest): assertar el efecto observable. Por ejemplo, stubbear `findByCriteria` con un `Page` de contenido conocido **sin** condicionar por `argThat`, y verificar que el `Page<CatalogItem>` resultante refleja la transformación esperada (página clampeada, contenido mapeado). Si la transformación de query/clamp es lógica de service que vale la pena testear aislada, exponer un método que devuelva el `CatalogCriteria` normalizado y assertar su retorno directamente.
  - Para `findActiveByProduct` (RentServiceImplTest): eliminar el test — es un passthrough cubierto por `RentJpaDaoTest#testFindByProduct*` (ver [T3]).
- **Justificación:**
  - `docs/testing.md` §"Why no `Mockito.verify` / `Mockito.spy`": "`verify(dao).create(args)` ... validate that a specific *method* was called with specific arguments. That is testing the **implementation**, not the **observable behavior**. ... The right alternative: assert the **return value** of the service method."
  - `docs/anti-patterns.md` §"Tests con `Mockito.verify()` o `Mockito.spy()`": "Validan **implementación**, no comportamiento."
  - `docs/correcciones-cohorte.md` §2.1 "Tests (graves problemas)": el patrón `AtomicReference + doAnswer` para "capturar los args pasados al mock y luego assertarlos" fue nominado a Grupo 10 en TP1. El `argThat`-condicional es la misma intención (validar args), **reincidencia TP1→TP2 = penalización doble** (§4.2).

---

## PATRÓN [B3] — Tests de servicio sobre métodos passthrough (sin lógica de negocio)
- **Severidad:** MEDIA
- **Archivos afectados:**
  - `services/src/test/java/ar/edu/itba/paw/services/BlockServiceImplTest.java:28-113` (5 tests: `createBlock`, `findById ×2`, `getBlocksByProduct ×2` — todos passthrough; ver [T4]).
  - `services/src/test/java/ar/edu/itba/paw/services/LocationServiceImplTest.java:272-287` (`testFindFeaturedReturnsTheFeaturedLocationsResolvedByTheDao` — passthrough con constante; ver [T6]).
  - `services/src/test/java/ar/edu/itba/paw/services/RentServiceImplTest.java:1160-1183` (`testFindActiveByProductDelegatesToDaoWithNonTerminalStatuses` — passthrough con constante de statuses; ver [T3]/[B2]).
- **Problema común:** Estos tests ejercitan métodos de service que solo delegan al DAO (eventualmente agregando una constante o un log), sin lógica de validación/branching/mapeo propia. La cátedra es explícita: si el service solo llama al DAO, **no se testea** — el test del DAO ya cubre el comportamiento. Testear passthroughs infla la suite, da falsa sensación de cobertura, y en 2 de los 3 casos ([B2]) el "test" termina derivando en validación de implementación vía matcher porque no hay comportamiento observable real que assertar.
- **Fix sistémico:** Eliminar los tests de passthrough. Para `BlockServiceImplTest`, reemplazarlos por tests de los métodos con lógica real (`createManualBlock`, `deleteManualBlock`, `getBlockedDateRanges`) — ver [T4]. Para `LocationServiceImplTest.findFeatured` y `RentServiceImplTest.findActiveByProduct`, borrar (cubiertos por el DAO test correspondiente).
- **Justificación:**
  - `docs/testing.md` §"What to test in services": "Test services **only when they have business logic**. If a service method is a passthrough to a DAO, do not write a service test — write the DAO test instead. ... Single-line `return dao.findById(id);` → no service test needed (the DAO test covers it)."
  - `docs/testing.md` §"Cátedra directives — testing checklist": "Si el service solo llama al DAO y nada más, NO se testea. El test del DAO ya cubre el comportamiento. Solo se testean métodos de service que tienen lógica propia."
  - `docs/anti-patterns.md` §"Tests no unitarios": testear lo que ya cubre otra capa es ruido que el corrector marca.

---

# RESUMEN

| Métrica | Valor |
|---|---|
| **Total hallazgos individuales** | 6 (T1–T6) |
| **Total patrones (≥3 instancias)** | 3 (B1–B3) |

### Por severidad
| Severidad | Hallazgos | Patrones | Total |
|---|---|---|---|
| CRÍTICA | 0 | 0 | **0** |
| ALTA | T3, T4 | B2 | **3** |
| MEDIA | T2, T5 | B1, B3 | **4** |
| BAJA | T1, T6 | — | **2** |

### Cruces de reincidencia TP1→TP2 (penalización doble)
- **[T3] / [B2]** — `argThat`/`thenAnswer`-condicional como `Mockito.verify` encubierto: misma clase de finding que el `AtomicReference + doAnswer` nominado al Grupo 10 en TP1 (`docs/correcciones-cohorte.md` §2.1). Prioridad de fix máxima.
- **[B1]** — `em.flush()` faltante: trampa nueva TP2 (corrector B), aplicada de forma inconsistente.

### Lo que está BIEN (no findings)
- Cero `Mockito.verify`/`spy` directos · cero JUnit 3/4 · cero `assertDoesNotThrow`-único · cero tests en `webapp/`/`models/` · cero `System.out`/`printStackTrace`.
- Anotaciones de clase completas en persistencia (4/4) y servicios (MockitoExtension, sin Spring context).
- AAA con comentarios en el 100% de los `@Test`.
- `PAGE_SIZE = 2` constante en los 8 tests de paginación; constantes `*_TABLE` reusadas; helper `sqlString()` presente.
- `schema.sql` sincronizado hasta V37; `populator.sql` cumple invariantes (default price por product, sizes consistentes con Category).
- `ProductServiceImplTest` ya no tiene `AtomicReference` (finding TP1 erradicado); `lenient()` usado solo en helper compartido (uso justificado).
- `EmailServiceImpl` migrado a `@Async Boolean` → los tests assertan el retorno en vez de `assertDoesNotThrow` (finding TP1 erradicado).
- Cobertura de unhappy paths sólida en los services con lógica (Rent: 22 `assertThrows`, User: 14, Product: 11, Report: 8).
- Write-tests de persistencia con asserts multi-columna correctos (ej. `ProductImagesJpaDaoTest` assertea `product_id` + `image_id` + `position`).
