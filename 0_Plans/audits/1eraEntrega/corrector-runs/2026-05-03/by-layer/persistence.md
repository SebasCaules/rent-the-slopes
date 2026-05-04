# Corrector Eyes — TP1 — Capa: persistence (+ contracts + tests + schema + populator)

## Fuentes consultadas
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/PAW_Obsidian/wiki/index.md`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/PAW_Obsidian/wiki/sources/devolucion-tp1.md`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/PAW_Obsidian/wiki/sources/devolucion-tp1-referencia-15-grupos.md`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/PAW_Obsidian/wiki/analyses/errores-comunes-tp1.md`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/PAW_Obsidian/wiki/concepts/persistence-spring-jdbc.md`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/PAW_Obsidian/wiki/concepts/testing-practices.md`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/PAW_Obsidian/wiki/entities/daos.md`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/PAW_Obsidian/wiki/entities/tests.md`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/PAW_Directives.md`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/CLAUDE.md` y `docs/testing.md`, `docs/setup.md`, `docs/architecture.md`, `docs/guidelines.md`

Archivos auditados (todo el scope `persistence` + `persistence-contracts`):
- `persistence/pom.xml`, `persistence-contracts/pom.xml`
- `persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/{User,Product,Rent,Price,Block,Image,ProductImage,Review,Favorite}Dao.java`
- `persistence/src/main/java/ar/edu/itba/paw/persistence/{User,Product,Rent,Price,Block,Image,ProductImages,Review,Favorite}JdbcDao.java`
- `persistence/src/main/resources/db/migration/V1..V17` (Flyway migrations)
- `persistence/src/test/resources/{schema.sql,populator.sql}`
- `persistence/src/test/java/ar/edu/itba/paw/persistence/{TestConfiguration, all *DaoTest.java}`

---

## 🔴 GRAVES (1 hallazgo)

[1] Magic string SQL para enum de RentStatus dentro de la query · `persistence/src/main/java/ar/edu/itba/paw/persistence/ReviewJdbcDao.java:122`
    Código:
    ```java
    final List<Long> results = jdbcTemplate.queryForList(
            "SELECT r.id FROM rents r " +
            "WHERE r.renter_id = ? AND r.product_id = ? " +
            "  AND r.status = 'PAYMENT_ACCEPTED' " +
            "  AND NOT EXISTS (SELECT 1 FROM reviews rv WHERE rv.rent_id = r.id) " +
            "ORDER BY r.id DESC LIMIT 1",
            Long.class, userId, productId);
    ```
    Problema: el resto del proyecto usa `RentStatus.X.name()` como parámetro (`BlockJdbcDao:69-72`, `RentJdbcDao:97-98`, etc.). Acá se hardcodea `'PAYMENT_ACCEPTED'` como string literal embebido en la SQL. Es exactamente el patrón "magic strings repetidos a lo largo de las capas" / "magic strings para roles/estados en lugar del enum" que la cátedra penaliza en G1, G2, G5, G13, G14. Si mañana se renombra el enum o se agrega/cambia un estado, esta query queda silenciosamente desincronizada.
    Cita: `devolucion-tp1-referencia-15-grupos.md` §9 "Magic strings / magic numbers" (G1, G5, G9, G13, G14); `errores-comunes-tp1.md` "Magic strings → usar enums"; `docs/architecture.md` "Enum conventions: For persistence, use `.name()` directly".
    Fix: parametrizar con `RentStatus.PAYMENT_ACCEPTED.name()`:
    ```java
    "  AND r.status = ? " + ...
    Long.class, userId, productId, RentStatus.PAYMENT_ACCEPTED.name());
    ```

---

## 🟠 CÓDIGO (3 hallazgos)

[2] `BlockJdbcDao.getBlocksByProductId` mezcla la regla de negocio "qué estado de Rent reserva el block" en el DAO · `persistence/src/main/java/ar/edu/itba/paw/persistence/BlockJdbcDao.java:62-73`
    Código:
    ```java
    return jdbcTemplate.query(
            "SELECT b.* FROM blocks b " +
            "JOIN rents r ON r.block_id = b.id " +
            "WHERE b.product_id = ? " +
            "AND r.status IN (?, ?, ?, ?)",
            BLOCK_ROW_MAPPER,
            productId,
            RentStatus.PENDING.name(),
            RentStatus.APPROVED.name(),
            RentStatus.PAYMENT_PENDING.name(),
            RentStatus.PAYMENT_ACCEPTED.name());
    ```
    Problema: el conjunto de estados que "ocupan" un block es una decisión de dominio. Tener esa enumeración hardcodeada dentro del DAO de Block (que además duplica conocimiento con `RentJdbcDao.hasConflictingRent`, que lo expresa al revés con `NOT IN (CANCELLED, PAYMENT_CANCELLED)`) viola single source of truth y es justamente el tipo de "lógica de negocio en DAOs" que el corrector llama error conceptual. La regla debería vivir en el service (o como `RentStatus.isBlocking()`/lista terminal centralizada) y el DAO recibirla como parámetro `Set<RentStatus>`.
    Cita: `docs/domain-and-layering.md` "Single Source of Truth: el mismo regla NO debe estar duplicada"; `devolucion-tp1.md` "Lógica de negocio en controllers/DAOs" (vale para cualquier capa que no sea el service); `concepts/persistence-spring-jdbc.md` "DAO Structure Rules" (DAOs ejecutan SQL, no deciden reglas).
    Fix: cambiar la firma a `getBlocksByProductId(Long productId, Set<RentStatus> blockingStatuses)` y que el service pase el set canónico. Esto además resuelve `[1]` por simetría (todos los DAOs reciben los estados desde afuera).

[3] `persistence-contracts/pom.xml` declara dependencias sin versión pero no aporta — pendiente revisar declaraciones repetidas en `persistence/pom.xml` · `persistence/pom.xml:18-67`
    Código:
    ```xml
    <dependency>
      <groupId>org.junit.jupiter</groupId>
      <artifactId>junit-jupiter-params</artifactId>
    </dependency>
    ...
    <dependency>
      <groupId>org.springframework</groupId>
      <artifactId>spring-test</artifactId>
    </dependency>
    <dependency>
      <groupId>org.hsqldb</groupId>
      <artifactId>hsqldb</artifactId>
    </dependency>
    ```
    Problema: las dependencias de testing (`junit-jupiter-params`, `spring-test`, `hsqldb`) están declaradas sin `<scope>test</scope>`. Esto las arrastra al `compile`/`runtime` del jar de `persistence`, exponiendo HSQLDB y JUnit a webapp y al WAR final. Es el mismo error del G4 ("incluyen la dependencia sobre `hsqldb` en `compile`. Error conceptual.") en `devolucion-tp1-referencia-15-grupos.md`.
    Cita: `devolucion-tp1-referencia-15-grupos.md` G4 "Incluyen la dependencia sobre `hsqldb` en `compile`. **Error conceptual.**"; `docs/setup.md` "HSQLDB 2.3.1 (in-memory, tests only)".
    Fix: agregar `<scope>test</scope>` a `junit-jupiter-params`, `spring-test` y `hsqldb` en `persistence/pom.xml`. Verificar también que el padre los declare con `<scope>test</scope>` por defecto.

[4] DAO instancia un `Logger` cuyo único uso es un `LOGGER.debug` — además log a DEBUG silenciosa de un evento "favorito ya existe" (no es un error real) · `persistence/src/main/java/ar/edu/itba/paw/persistence/FavoriteJdbcDao.java:22, 44`
    Código:
    ```java
    private static final Logger LOGGER = LoggerFactory.getLogger(FavoriteJdbcDao.class);
    ...
    } catch (final DuplicateKeyException e) {
        LOGGER.debug("Favorite already exists userId={} productId={}", userId, productId);
    }
    ```
    Problema: `docs/logging.md` indica que los DAOs (read-only / mecánicos) generalmente no necesitan logger; los eventos de servicio (mutaciones, transiciones) van en services. Acá el log:
    - Está en DAO (capa equivocada para el log).
    - Está a `DEBUG` que la cátedra ya señaló como "innecesario para producción" (G15, G11, G5 de `devolucion-tp1-referencia-15-grupos.md`).
    - El `try/catch DuplicateKeyException` para idempotencia está bien, pero el log tampoco aporta valor de auditoría al admin.
    Cita: `docs/logging.md` "Pure read methods generally do not need logs … events of state mutation go in services"; `devolucion-tp1.md` G5/G11 "Loguear a nivel DEBUG en producción. Error grave."
    Fix: eliminar el `LOGGER.debug` (suprimir silenciosamente como ya se hace por la PK). Si se quiere registro, mover el log al service que invoca `addFavorite` con nivel `INFO`.

---

## 🟡 ADVERTENCIAS — Código (8 hallazgos)

[5] `RentJdbcDao` no tiene `RowMapper` constante · `persistence/src/main/java/ar/edu/itba/paw/persistence/RentJdbcDao.java:248-388`
    Código: el método `queryRents` usa una lambda inline `(rs) -> { … }` y un `RentRow` interno; no hay un `private static final RowMapper<Rent>`.
    Problema: el resto del proyecto sigue la convención `private static final RowMapper<X> X_ROW_MAPPER = …` (User, Block, Image, Price). En Rent, además, el `queryPricesBatch` arma el `Price` a mano replicando lo que ya hace `PriceJdbcDao.PRICE_ROW_MAPPER`. La cátedra exige RowMapper reutilizable como constante. Reconocemos que el caso multi-row → entidad agregada complica un `RowMapper<Rent>` directo, pero al menos la parte de `Price` debería reutilizar `PriceJdbcDao.PRICE_ROW_MAPPER` (con visibilidad package o paquete-protected).
    Cita: `concepts/persistence-spring-jdbc.md` "RowMapper as private static final constant — never instantiate per request"; `docs/architecture.md` "Persistencia: DAOs use `JdbcTemplate`".
    Fix: extraer un `RowMapper<Price>` compartido (o dejarlo `package-private` en `PriceJdbcDao`) y usarlo desde `RentJdbcDao.queryPricesBatch`.

[6] `RentJdbcDao` actualiza `payment_image_id` pero no hace `grantAccess` — coordinación entre tablas spread entre dos DAOs y el service · `persistence/src/main/java/ar/edu/itba/paw/persistence/RentJdbcDao.java:117-119` cruzado con `ImageJdbcDao.java:54-58`
    Comentario: cada tabla es modificada por un solo DAO (✅ `users` por UserDao, `rents` por RentDao, `images` por ImageDao). No es un grave, pero sí conviene confirmar en service que `updatePaymentImageId` y `grantAccess(image, renter)` + `grantAccess(image, provider)` se llaman juntos en una transacción del service; si esa coordinación quedó en el controller el corrector lo descuenta como "lógica de negocio en controller / falta de transaccionalidad" (G6).
    Cita: `devolucion-tp1-referencia-15-grupos.md` G6 "para algo transaccional evita toda transaccionalidad"; `docs/domain-and-layering.md` "Transactions: must be defined at the service layer".
    Fix: verificar (en la capa services, fuera del scope de este audit) que existe un único método de service que hace `updatePaymentImageId + grantAccess` bajo `@Transactional`.

[7] `findRentsByStatusAndBlockFrom` recibe `boolean reminderSent` que no es un parámetro de filtro genérico — la firma encadena dos conceptos · `persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/RentDao.java:28`
    Código:
    ```java
    List<Rent> findRentsByStatusAndBlockFrom(final RentStatus status, final LocalDate blockFrom, final boolean reminderSent);
    ```
    Problema: nombre `findRentsByStatusAndBlockFrom` no insinúa que el `reminderSent` también filtra (es buscable, pero quien lee la interfaz no lo ve). Es boxed-primitive-friendly (`boolean` ok), pero la convención de la cátedra es "el nombre del método refleja exactamente qué condición filtra".
    Cita: `concepts/persistence-spring-jdbc.md` "DAO Structure Rules" (claridad de firma).
    Fix: renombrar a `findRentsByStatusBlockFromAndReminderSent` o introducir un objeto criterio. Mínimo: javadoc en la interfaz aclarando los 3 filtros.

[8] `BLOCKS` SQL constants `BASE_SELECT`/`FIND_BY_ID_QUERY`/`FIND_BY_STATUS_AND_BLOCK_FROM_QUERY` extraídos solo en RentDao, en otros DAOs los SQL viven inline · varios
    Comentario: en `UserJdbcDao` se extrae `SELECT_USER_COLUMNS`; en `RentJdbcDao` también. Pero `ProductJdbcDao` mezcla: tiene `EFFECTIVE_PRICE_JOIN` y `CATALOG_SELECT` como constantes, y luego concatena WHERE a mano en cada método. `BlockJdbcDao`, `ImageJdbcDao`, `FavoriteJdbcDao`, `ProductImagesJdbcDao` no extraen SQL constants — todos los SELECT y UPDATE viven inline. La cátedra penaliza "magic strings en SQL" cuando se repiten — acá son solo una vez por DAO, así que es una advertencia, no grave; pero conviene unificar.
    Cita: `errores-comunes-tp1.md` "Magic strings"; G2 "Múltiples magic strings repetidos a lo largo de todas las capas".
    Fix (opcional): definir `private static final String FIND_BY_ID = "SELECT … WHERE id = ?"` cuando una misma tabla tenga ≥2 selects.

[9] `BlockJdbcDao.findById` y `Image/Block/Product/User` exponen `Optional` en interfaces — bien — pero `RentDao` no expone un `findOwnedByProvider`/`findOwnedByRenter` con `Optional` para ownership · `persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/RentDao.java`
    Comentario: Sprint 2 introduce el patrón `findOwnedByX` centralizado. En TP1 la cátedra ya pide ownership: "ver si un usuario es owner ⇒ regla declarativa". Aún no aplica al 100% del corrector TP1 (eso es Sprint 2), por eso lo dejo como advertencia para el equipo: `RentDao.findById` queda; ownership debe resolverse en service. **No es ajustar persistencia; sí asegurar que el service lo aplica.**
    Fix: confirmar que el service que consume `RentDao.findById` aplica el chequeo de propiedad antes de devolver.

[10] `FavoriteDao.addFavorite/removeFavorite/isFavorite` toman `Long` (boxed) en lugar de `long` primitivo · `persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/FavoriteDao.java:9-13`
    Código:
    ```java
    void addFavorite(Long userId, Long productId);
    void removeFavorite(Long userId, Long productId);
    boolean isFavorite(Long userId, Long productId);
    ```
    Problema: la cátedra penaliza "boxed primitives mal usados → auto-unboxing genera NullPointerException" (G1, G2, G5, G6, G14 de `devolucion-tp1-referencia-15-grupos.md`). Aquí `null` no es semántico (ningún user/product real es `null`), entonces deberían ser `long`. El proyecto es inconsistente: `ReviewDao.findEligibleRentForReview` usa `long`, pero `Favorite/User/Product` usan `Long`. Mínimo, ser consistente.
    Cita: `devolucion-tp1.md` "Boxed primitives mal usados"; `errores-comunes-tp1.md`.
    Fix: cambiar a `long`. Mismo aplica a `BlockDao`, `UserDao` (la mayoría de los métodos `Long userId`).

[11] `ImageJdbcDao.IMAGE_ROW_MAPPER` ignora siempre `position` — devuelve `position=null` · `persistence/src/main/java/ar/edu/itba/paw/persistence/ImageJdbcDao.java:21-27`
    Código:
    ```java
    private static final RowMapper<Image> IMAGE_ROW_MAPPER = (rs, rowNum) ->
            new Image(
                    rs.getLong("id"),
                    rs.getBytes("bytes"),
                    null,
                    rs.getBoolean("protected")
            );
    ```
    Problema: pasar `null` literal al constructor del modelo es un smell; en el contexto "buscar imagen por id" no hay `position` (no es un product_image), pero el modelo `Image` parece compartir el campo. Si `position` solo aplica al join `product_images`, el modelo debería separarse o el RowMapper indicarlo explícitamente con un comentario. Hoy queda como pequeña deuda de claridad.
    Cita: `models/Image.java` (no en scope) — la cátedra es estricta con "modelos completos coherentes" (G9 "instancias con información parcial que no se corresponden con su versión en la base de datos").
    Fix: comentar el `null` del position o introducir constructor sin position en el modelo.

[12] `ImageJdbcDao.grantAccess` usa SQL inline `INSERT INTO image_access` en vez de `SimpleJdbcInsert` · `persistence/src/main/java/ar/edu/itba/paw/persistence/ImageJdbcDao.java:54-58`
    Código:
    ```java
    jdbcTemplate.update(
            "INSERT INTO image_access (image_id, user_id) VALUES (?, ?)",
            imageId, userId);
    ```
    Comentario: la cátedra recomienda `SimpleJdbcInsert` para inserts. Acá es una junction table sin PK auto-generated, pero `FavoriteJdbcDao` sí usa `SimpleJdbcInsert.withTableName("user_favorites")` para un caso idéntico. Inconsistencia. Mismo aplica a `ProductImagesJdbcDao.addImages:35-37`.
    Cita: `concepts/persistence-spring-jdbc.md` "SimpleJdbcInsert with `.withTableName()`".
    Fix: usar `SimpleJdbcInsert(dataSource).withTableName("image_access")` y `SimpleJdbcInsert(dataSource).withTableName("product_images")` en `ProductImagesJdbcDao`.

---

## 🟡 ADVERTENCIAS — Tests (12 hallazgos)

[13] `ProductImagesJdbcDaoTest` — falta el `sqlString` helper aunque el test no construye condiciones con literales · `persistence/src/test/java/ar/edu/itba/paw/persistence/ProductImagesJdbcDaoTest.java`
    Comentario: el test no usa SQL literales en `Assert`, así que la regla `sqlString(...)` no aplica. ✅ ok. Lo dejo registrado para que conste que se revisó.

[14] `ImageJdbcDaoTest.testCreateImage` no compara `bytes` en el `countRowsInTableWhere` · `persistence/src/test/java/ar/edu/itba/paw/persistence/ImageJdbcDaoTest.java:59-61`
    Código:
    ```java
    Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, IMAGES_TABLE,
            "id = " + result.getId() + " AND protected = FALSE"));
    ```
    Problema: el test inserta `bytes` como `[1,2,3,4,5]` declarado en Arrange, pero la condición de assert solo valida `id` y `protected`. La regla `docs/testing.md` dice "When a write-method test persists explicit values declared in Arrange, the Assert condition must compare the stored columns to those exact values". Comparar `BYTEA` por SQL literal es incómodo en HSQLDB, pero se puede usar `bytes IS NOT NULL`/un blob literal `X'0102030405'`.
    Cita: `docs/testing.md` "When a write-method test persists explicit values declared in Arrange, the Assert condition must compare the stored columns to those exact values; do not weaken the check to `IS NOT NULL` unless the method intentionally generates an unpredictable value."
    Fix: agregar `AND bytes = X'0102030405'`. Mismo en `testCreateProtectedImage` (línea 76-78).

[15] `BlockJdbcDaoTest.testCreateBlock` y `RentJdbcDaoTest.testCreateRent` cumplen la regla · varios
    ✅ Comparan los campos persistidos completos en `countRowsInTableWhere`. Anotado.

[16] `BlockJdbcDaoTest.testGetBlocksByProductIdWhenBlockHasPendingRentReturnsBlock` no asserta el resultado completo (solo `result.get(0).getId()`) · `persistence/src/test/java/ar/edu/itba/paw/persistence/BlockJdbcDaoTest.java:130-142`
    Código:
    ```java
    Assertions.assertNotNull(result);
    Assertions.assertFalse(result.isEmpty());
    Assertions.assertEquals(POPULATOR_BLOCK_ID, result.get(0).getId());
    ```
    Problema: `docs/testing.md` "When a DAO method returns a complete collection or map, declare the full expected collection/map in Arrange and compare it exactly in Assert. Do not assert only `size()` plus `contains(...)`". Acá se asserta el primero pero no se valida que no haya otros bloques. Otros tests del mismo método (cancelled, payment_pending, etc.) sí declaran `expectedBlockIds` ordenado. Inconsistencia.
    Fix: declarar `final List<Long> expectedBlockIds = List.of(POPULATOR_BLOCK_ID);` y `Assertions.assertEquals(expectedBlockIds, result.stream().map(Block::getId).toList());`. Mismo en `testGetBlocksByProductIdWhenBlockHasPaymentPendingRentReturnsBlock` (líneas 144-157), `…PaymentAcceptedRent…` (159-172).

[17] `RentJdbcDaoTest.testCountByStatusForRenterWhenMultipleStatuses` y `testCountByStatusForProviderWhenMultipleRents` no comparan el `Map` exacto · `persistence/src/test/java/ar/edu/itba/paw/persistence/RentJdbcDaoTest.java:313-326, 341-354`
    Código:
    ```java
    Assertions.assertEquals(2L, counts.get(RentStatus.PENDING));
    Assertions.assertEquals(1L, counts.get(RentStatus.APPROVED));
    Assertions.assertEquals(2L, counts.get(RentStatus.PAYMENT_ACCEPTED));
    Assertions.assertNull(counts.get(RentStatus.REJECTED));
    ```
    Problema: regla explícita de `docs/testing.md`: "When a DAO method returns a complete collection or map, declare the full expected collection/map in Arrange and compare it exactly in Assert". Acá se chequea key-by-key + un `assertNull`, pero no se valida el `Map` completo. Si la query devuelve un estado de más, el test no falla.
    Fix: declarar `final Map<RentStatus, Long> expected = Map.of(PENDING, 2L, APPROVED, 1L, PAYMENT_ACCEPTED, 2L);` y `Assertions.assertEquals(expected, counts);`.

[18] `ProductJdbcDaoTest.testFindByLocationWhenExists` y `testFindByProviderWhenExists` no asertan IDs ordenados — solo `result.size()` + `allMatch` · `persistence/src/test/java/ar/edu/itba/paw/persistence/ProductJdbcDaoTest.java:301-312, 204-216`
    Código:
    ```java
    Assertions.assertEquals(PRODUCTS_AT_BARILOCHE, result.size());
    Assertions.assertTrue(result.stream().allMatch(product -> product.getLocation() == location));
    ```
    Problema: misma regla — "do not assert only size() plus contains(...)". El query tiene `ORDER BY p.id`, así que el orden es determinístico; el assert podría declarar la lista exacta de IDs.
    Fix: `final List<Long> expectedIds = List.of(1L, 2L, 3L, 8L, 10L, 13L);` (ajustar a populator) y `Assertions.assertEquals(expectedIds, result.stream().map(Product::getId).toList());`.

[19] `ProductJdbcDaoTest.testFindByCriteria*FilterMatches` solo asertan `getTotalCount()` — no validan el `getContent()` ni `pageNumber`/`pageSize` · `persistence/src/test/java/ar/edu/itba/paw/persistence/ProductJdbcDaoTest.java:472-528`
    Código (representativo):
    ```java
    final Page<Product> result = productDao.findByCriteria(criteria);
    Assertions.assertEquals(PRODUCTS_AT_BARILOCHE_OR_USHUAIA, result.getTotalCount());
    ```
    Problema: `docs/testing.md` "When a DAO method returns a `Page`, assert both the pagination metadata and the page `content`. If the order is deterministic, declare the expected ordered content IDs/values in Arrange and compare them exactly to `result.getContent()`."
    Fix: añadir `assertEquals(1, result.getPageNumber())`, `assertEquals(PAGE_SIZE, result.getPageSize())` y la lista exacta de IDs ordenados (los primeros `PAGE_SIZE`).

[20] `ProductJdbcDaoTest.testFindByCriteriaPaginationReturnsCorrectSlice` no es un test unitario — ejercita 2 llamados al DAO bajo test (línea 781 y 791) · `persistence/src/test/java/ar/edu/itba/paw/persistence/ProductJdbcDaoTest.java:780-797, 800-816`
    Código:
    ```java
    final Page<Product> result = productDao.findByCriteria(firstPage);
    final Page<Product> secondPageResult = productDao.findByCriteria(secondPage);
    ```
    Problema: regla explícita: "Every test must be unitary: it exercises exactly one public method of the class under test". Acá se llama dos veces al método bajo test. La cátedra penaliza eso (G5, G10 — "Tienen tests que no son unitarios").
    Cita: `docs/testing.md` "Every test must be unitary"; `devolucion-tp1-referencia-15-grupos.md` G5/G10.
    Fix: separar en dos tests: `…WhenFirstPageOrderedByPriceAsc…` y `…WhenLastPageOrderedByPriceAsc…`. Mismo aplica a `…OrdersByPriceDescWithMixedCurrencies` (798-816).

[21] `RentJdbcDaoTest` no cubre los 8 escenarios canónicos para cada método paginado — faltan los casos "filtro + sin matches en segunda página" para algunos · varios
    Comentario: revisé los 8 escenarios pedidos por `docs/testing.md` para `getRentsAsRenter` y `getRentsAsProvider`:
    - sin filtro 1ra página con matches ✅, sin filtro 2da página >PAGE_SIZE ✅, sin filtro 1ra sin matches ✅, sin filtro 2da ≤PAGE_SIZE ✅
    - con filtro 1ra con matches ✅, con filtro 1ra sin matches ✅, con filtro 2da con matches >PAGE_SIZE ✅, con filtro 2da ≤PAGE_SIZE ✅
    Cobertura ✅ para Rent. Pero `ProductJdbcDaoTest.findByCriteria` no tiene test de "2da página, con filtros, total > PAGE_SIZE" ni "2da página, con filtros, total ≤ PAGE_SIZE" explícitos — sólo `testFindByCriteriaPaginationReturnsCorrectSlice` (sin filtro). Falta cobertura para combinación filtro+pagina.
    Fix: agregar 4 tests: `testFindByCriteriaPaginatedWhenFirstPageWithFiltersAndMatches`, `…SecondPageWithFiltersAndMatches`, `…SecondPageWithFiltersTotalLessOrEqual`, `…FirstPageWithFiltersNoMatches`.

[22] `FavoriteJdbcDaoTest` no asserta los `pageNumber/pageSize/totalCount + content` exactos en `testAddFavoriteWhenAlreadyFavorited` cuando antes había 2 favoritos · `persistence/src/test/java/ar/edu/itba/paw/persistence/FavoriteJdbcDaoTest.java:63-75`
    Código:
    ```java
    favoriteDao.addFavorite(userId, productId);
    Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, USER_FAVORITES_TABLE,
            "user_id = " + userId + " AND product_id = " + productId));
    ```
    Problema: el assert sólo verifica que la fila objetivo existe; no verifica que las 3 filas previas siguen existiendo (idempotencia ⇒ debería haber 3 filas en total después del insert duplicado). La cátedra es estricta con "tests que no validan el estado completo".
    Fix: agregar `Assertions.assertEquals(3, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, USER_FAVORITES_TABLE, "user_id = " + userId));`.

[23] `FavoriteJdbcDaoTest.testFindProductIdsByUserPaginatedWhenSecondPageAndTotalLessThanOrEqualToPageSize` confunde `getTotalCount()` con `PAGE_SIZE` · `persistence/src/test/java/ar/edu/itba/paw/persistence/FavoriteJdbcDaoTest.java:215-216`
    Código:
    ```java
    Assertions.assertEquals(PAGE_SIZE, result.getTotalCount());
    ```
    Problema: usa `PAGE_SIZE` (=2) como expected `totalCount`. Coincide por casualidad porque `POPULATOR_TWO_FAV_USER_ID` (id=10) tiene 2 favoritos y `PAGE_SIZE=2`. Acoplar `totalCount` esperado al `PAGE_SIZE` es frágil — si mañana cambia `PAGE_SIZE` a 3 el test queda incoherente.
    Fix: declarar `private static final long POPULATOR_TWO_FAV_USER_TOTAL = 2L;` y usarlo en el assert (`assertEquals(POPULATOR_TWO_FAV_USER_TOTAL, result.getTotalCount())`).

[24] `RentJdbcDaoTest` no tiene test para `findById` que verifique `Block`, `imágenes`, `Price` y `paymentImageId` completos cuando el Rent tiene esos datos · `persistence/src/test/java/ar/edu/itba/paw/persistence/RentJdbcDaoTest.java:240-257`
    Código:
    ```java
    Assertions.assertEquals(POPULATOR_BLOCK_ID, result.get().getBlockId());
    Assertions.assertEquals(POPULATOR_RENTER_A_ID, result.get().getRenterId());
    Assertions.assertEquals(RentStatus.PENDING, result.get().getStatus());
    ```
    Problema: `RentJdbcDao.findById` retorna un `Rent` con `Product`, `Block`, lista de `Image` y lista de `Price` agregados. El test sólo verifica los IDs raíz. Si la query rompe el join de `product_images` o `prices`, el test no detecta. Mínimo asserts a `getBlock().getBlockFrom()`, `getProduct().getCategory()`, `getProduct().getPrices()` no vacío.
    Fix: ampliar asserts para validar el grafo completo según populator.sql.

---

## 🟡 ADVERTENCIAS — Schema y populator (3 hallazgos)

[25] `persistence/src/test/resources/schema.sql` y migraciones PG están **en sync** ✅, pero `V1__initial_schema.sql` (PG) tiene `price_to DATE NOT NULL` mientras que la tabla actual (post-V14) y la HSQLDB lo tienen nullable
    Comentario: `V14__prices_nullable_price_to.sql` migra. La HSQLDB ya refleja el estado final (`price_to DATE,` línea 81). ✅ schemas en sync. Anotado para no falso positivo.

[26] `populator.sql` — todos los productos tienen al menos una price row default (`price_from < hoy, price_to NULL, fecha 2020-01-01`) ✅
    Comentario: revisado producto por producto. Productos 1-15 tienen prices id 1-15 (default). Producto 16 tiene price 38, 17→39, 18→40, 19 tiene 16/17/18 (mix), 20→19/20, 21→41 (default) +21 special, 22→42 + 22 expired special, 23→43+23+24, 24→44+25+26, 25→27+28, 26→29+30, 27→45, 28→46, …, 38→37. Todos cumplen "every product has a default price row". ✅
    
[27] Producto 16 "Fixture Deleted Default Price" tiene status `DELETED` y price default — usado para tests que no necesitan price · `populator.sql:42`
    Comentario: el nombre sugiere que el populator quería tener un producto sin default price para casos negativos, pero terminó teniéndolo (price 38). Está bien según `docs/testing.md` ("If a DAO test needs a negative lookup with no price rows, use a non-existent product ID instead of creating an invalid product fixture"), pero el nombre fixture es confuso. **No bloqueante.**
    Fix (cosmético): renombrar a "Fixture Deleted With Default Price" o eliminar el fixture si no se usa.

---

## Resumen

- 🔴 GRAVES: **1**
- 🟠 CÓDIGO: **3**
- 🟡 ADVERTENCIAS — Tests: **12** (incluye 1 ✅ y 1 ✅ de cobertura)
- 🟡 ADVERTENCIAS — Schema/populator: **3** (incluye 2 ✅ confirmando que está bien)

Total accionable: **15 hallazgos** que el corrector señalaría.

### Top 5 prioritarios
1. **[1]** Magic string `'PAYMENT_ACCEPTED'` en `ReviewJdbcDao.java:122` — error grave de magic strings que la cátedra penaliza recurrentemente.
2. **[3]** `hsqldb`, `spring-test`, `junit-jupiter-params` sin `<scope>test</scope>` en `persistence/pom.xml` — exactamente el error del G4 ("error conceptual").
3. **[20]** `ProductJdbcDaoTest.testFindByCriteriaOrdersByPrice*WithMixedCurrencies` ejecuta 2 llamados al DAO bajo test → tests no unitarios.
4. **[19]** Tests de `findByCriteria` con filtros sólo asertan `totalCount` — falta `pageNumber/pageSize/contentIDs` exactos según regla del corrector.
5. **[2]** `BlockJdbcDao.getBlocksByProductId` hardcodea los 4 RentStatus "que ocupan block" — duplica conocimiento de dominio con `RentJdbcDao.hasConflictingRent` y mete reglas en el DAO.

### Aspectos positivos confirmados (cobertura preventiva)
- ✅ Sin `@Transactional` en DAOs.
- ✅ `import java.sql.*` no se filtra fuera de `persistence`.
- ✅ Sin `System.out`/`printStackTrace`.
- ✅ Sin `jdbcTemplate.queryForObject("SELECT…")` en asserts de tests.
- ✅ JUnit 5 (`SpringExtension`, `Assertions.*`).
- ✅ `@Transactional + @Rollback` a nivel clase en todos los `*DaoTest`.
- ✅ Comentarios literales `// 1. Arrange / // 2. Exercise / // 3. Assert` en todos los tests.
- ✅ Naming `test<Method>When<Condition>` consistente.
- ✅ Tablas como constantes (`USERS_TABLE`, `RENTS_TABLE`, etc.) en todos los tests.
- ✅ `sqlString(...)` helper presente y consistente en User/Product/Rent/Review.
- ✅ `private static final int PAGE_SIZE = 2;` en todos los tests paginados.
- ✅ `WhenExists` antes de `WhenNotExists` en read methods.
- ✅ `populator.sql` con price default por producto (regla de fixtures).
- ✅ Read-method tests no mutan tablas en Arrange.
- ✅ `findBy…` devuelve `Optional` para lookups unitarios.
- ✅ `RowMapper` `private static final` (excepto Rent — ver [5]).
- ✅ `Optional` solo como return.
- ✅ Schema PG (Flyway V1..V17) y HSQLDB (`schema.sql`) en sync.
- ✅ Cada tabla mutada por un único DAO (regla del G6).
- ✅ Access modifiers explícitos.
