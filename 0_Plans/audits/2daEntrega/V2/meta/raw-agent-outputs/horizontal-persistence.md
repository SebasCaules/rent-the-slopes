# Horizontal Audit — PERSISTENCE Layer

**Auditor:** Forensic agent (horizontal-persistence)
**Branch / commit:** `main` @ `38f6d5f`
**Scope:** `persistence-contracts/`, `persistence/src/main/java/`, `persistence/src/main/resources/db/migration/*.sql`, `persistence/src/test/resources/schema.sql`.

---

## Resumen ejecutivo

| Severidad | # |
|---|---|
| Crítica (C) | 0 |
| Alta (A)    | 4 |
| Media (M)   | 6 |
| Baja (B)    | 5 |
| Sugerencia (S) | 3 |

Sin hallazgos críticos (no se encontraron `@Transactional` en DAOs, ni `RowMapper` instanciados por request, ni mezcla de tabla escrita por dos DAOs, ni `LIKE` sin escape, ni `java.sql.*` fuera del módulo persistence — todas las reglas duras pasan). Los hallazgos altos son schema drift entre Flyway y HSQLDB, una tabla duplicada, una constraint UNIQUE faltante y un zombi `@Repository` JDBC con `@Primary` JPA.

---

## HALLAZGOS

### A-1 · Schema drift: `chk_product_status` en `schema.sql` no incluye `PENDING_LOCATION`
**Severidad:** Alta.
**Archivos:**
- `persistence/src/test/resources/schema.sql:87` — `CONSTRAINT chk_product_status CHECK (status IN ('ACTIVE', 'PAUSED', 'DELETED'))`
- `persistence/src/main/resources/db/migration/V29__dynamic_locations.sql:30-32` — recrea la constraint con `('ACTIVE', 'PAUSED', 'DELETED', 'PENDING_LOCATION')`.

**Detalle.** La migración V29 (dynamic_locations) introduce el estado `PENDING_LOCATION`. Esa migración corre solo contra PostgreSQL. El `schema.sql` de HSQLDB **no fue actualizado** y conserva la constraint vieja sin `PENDING_LOCATION`. Cualquier test de persistencia que intente insertar un producto en ese estado falla con violación de check en HSQLDB pero pasa en prod.

**Fix.** Actualizar `persistence/src/test/resources/schema.sql:87` para incluir `'PENDING_LOCATION'`.

**Regla violada:** `docs/setup.md` — "Every Flyway migration that changes database structure or constraints must also update `persistence/src/test/resources/schema.sql`".

---

### A-2 · Tabla `reports` declarada DOS veces en `schema.sql`
**Severidad:** Alta.
**Archivo:** `persistence/src/test/resources/schema.sql:201-223` **y** `:240-262`.

**Detalle.** El mismo `CREATE TABLE IF NOT EXISTS reports (...)` con idéntica definición aparece dos veces consecutivas en el schema. La segunda es no-op por el `IF NOT EXISTS`, pero es un artefacto de un merge mal hecho. Indica falta de revisión del schema al sincronizar V26.

**Fix.** Borrar las líneas 240-262 (el segundo bloque).

**Regla violada:** Higiene de schema; `docs/setup.md` — "schema.sql so the HSQLDB test schema matches the final migrated schema" (no debería tener duplicados).

---

### A-3 · `product_views` sin constraint UNIQUE en `(product_id, user_id)`
**Severidad:** Alta.
**Archivos:**
- `persistence/src/main/resources/db/migration/V27__add_product_views.sql:1-12`
- `persistence/src/test/resources/schema.sql:225-238`
- Service: `services/src/main/java/ar/edu/itba/paw/services/ProductViewServiceImpl.java` — `findByUserAndProduct(...)` + `save(...)` patrón "upsert por (user, product)".

**Detalle.** El plan `0_Plans/products/plan_product-views.md` declara "upsert por (user, product)". La implementación hace `findByUserAndProduct` → si existe `touch`, si no `save`. Sin UNIQUE constraint sobre `(product_id, user_id)` hay race condition: dos requests concurrentes del mismo usuario al mismo producto pueden insertar dos filas. El índice `idx_product_views_user_last` cubre el lookup pero no garantiza unicidad.

Adicionalmente: hay `view_count INTEGER` en la tabla pero no se usa explícitamente como contador atómico — `touch` solo actualiza `last_viewed_at`. Si el modelo crece a "contar vistas únicas por (user, product)", la constraint es necesaria.

**Fix.**
1. Crear migración `V31__add_product_views_unique.sql` con:
   ```sql
   ALTER TABLE product_views ADD CONSTRAINT uq_product_views_user_product UNIQUE (user_id, product_id);
   ```
   (Aceptar `user_id IS NULL` como case-by-case si se permiten vistas anónimas múltiples — en cuyo caso usar índice parcial `WHERE user_id IS NOT NULL`).
2. Sincronizar `schema.sql`.

**Regla violada:** Domain consistency declarado en plan + best practice de DB design para upsert.

---

### A-4 · `ImageJdbcDao` (`@Repository`) coexiste con `ImageJpaDao` (`@Primary @Repository`) — zombi bean
**Severidad:** Alta.
**Archivos:**
- `persistence/src/main/java/ar/edu/itba/paw/persistence/ImageJdbcDao.java:23` (`@Repository`)
- `persistence/src/main/java/ar/edu/itba/paw/persistence/ImageJpaDao.java:15-16` (`@Primary @Repository`)

**Detalle.** Los demás DAOs JDBC migrados (FavoriteJdbcDao, PriceJdbcDao, ProductJdbcDao, ReviewJdbcDao, RentJdbcDao) están **completamente comentados** como zombi histórico. `ImageJdbcDao` quedó vivo: la clase compila, declara `@Repository`, registra un bean en Spring. `ImageJpaDao` es `@Primary`, así que es el que recibe inyecciones. El JDBC sigue siendo bean activo (sólo no preferido).

Consecuencias:
- Sobrecarga semántica: dos `@Repository`s implementan la misma interfaz → confusión, riesgo de inyectarlo por nombre.
- `@Primary` es un parche, no una migración: si alguien borra `@Primary` por error, todo se rompe ambiguamente.
- El JDBC mantiene una `RowMapper` y un `SimpleJdbcInsert` cuyo equivalente JPA ya existe y se usa.

**Fix.** Decidir uno:
1. **Eliminar `ImageJdbcDao.java`** (preferido — alinea con el patrón de los otros JDBC zombis).
2. Si se quiere conservar como referencia, comentarla entera como FavoriteJdbcDao/RentJdbcDao.

**Regla violada:** `docs/anti-patterns.md` — "Una tabla modificada por más de un DAO" (técnicamente uno solo escribe porque el otro no se inyecta, pero ambos son beans activos contra `images` y `image_access`).

Adicional: lo mismo aplica parcialmente a `ProductImagesJdbcDao`, que **es el único** DAO contra `product_images` y no fue migrado a JPA. No es zombi (es el activo) pero debería ser `ProductImagesJpaDao` para consistencia — ver M-2.

---

### M-1 · Entidades JPA con constructor no-arg **package-private**, no `protected`
**Severidad:** Media.
**Archivos:**
- `models/src/main/java/ar/edu/itba/paw/models/User.java:107` — `/* package */ User()`
- `models/src/main/java/ar/edu/itba/paw/models/Report.java` — `/* package */ Report()`
- `models/src/main/java/ar/edu/itba/paw/models/Review.java` — `/* package */ Review()`
- `models/src/main/java/ar/edu/itba/paw/models/AdminAction.java` — `/* package */ AdminAction()`
- `models/src/main/java/ar/edu/itba/paw/models/Price.java` — `/* package */ Price()`
- `models/src/main/java/ar/edu/itba/paw/models/Block.java` — `/* package */ Block()`
- `models/src/main/java/ar/edu/itba/paw/models/ProductView.java` — `/* package */ ProductView()`

**Convenidos OK (protected):**
- `Rent.java:62`, `Image.java:27`, `Product.java:93`, `Location.java:47`.

**Detalle.** `docs/architecture.md` y `wiki/concepts/hibernate-jpa.md`: "Hibernate requires non-final fields and a no-arg constructor (typically `protected`)". Package-private funciona, pero rompe `extends` desde fuera del package — y, más importante, **Hibernate genera proxies por subclasificación** y requiere visibilidad ≥ package, lo cual cumple, pero el equipo y la wiki especifican `protected` como convención. Inconsistencia interna entre 4 entidades en `protected` y 7 en package-private.

**Fix.** Cambiar las 7 entidades package-private a `protected` para mantener la convención uniforme.

**Regla violada:** `docs/architecture.md` — "no-arg constructor (typically `protected`)".

---

### M-2 · `ProductImagesJdbcDao` no migrado a JPA (asimetría)
**Severidad:** Media.
**Archivo:** `persistence/src/main/java/ar/edu/itba/paw/persistence/ProductImagesJdbcDao.java`.

**Detalle.** Es el único DAO activo restante que sigue siendo JDBC puro (con la tabla `product_images` como join-entity). Todos los demás se migraron a JPA. La asimetría es chica pero no hay un plan en `0_Plans/persistence/` que la atienda. Mientras `product_images` esté como `@ElementCollection` o `@ManyToMany` con order column en `Product`, este DAO puede desaparecer.

**Adicional bug menor:** `findByProductId(...)` en línea 47-51 hace `SELECT i.id, i.bytes, pi.position` pero el RowMapper solo lee `id` y `bytes` (`new Image(rs.getLong("id"), rs.getBytes("bytes"))`) — la columna `bytes` carga blobs en memoria innecesariamente cuando la mayoría de los callers solo necesitan IDs. `findByProductIds` (línea 89) hace lo correcto y crea `new Image(rs.getLong("image_id"), null)`.

**Fix.**
1. Crear plan `0_Plans/persistence/plan_migracion-product-images-hibernate.md` o agregarlo al backlog.
2. Mientras tanto, optimizar `findByProductId` para no traer `bytes` cuando no se usan (separar en `findIdsAndPositions` vs `findFull`).

**Regla violada:** Asimetría arquitectónica; carga innecesaria de blobs.

---

### M-3 · `RowMapper` solo en `ImageJdbcDao` — el resto JDBC los tiene comentados, `ProductImagesJdbcDao` usa lambdas inline
**Severidad:** Media (estilo / consistencia).
**Archivos:**
- `persistence/src/main/java/ar/edu/itba/paw/persistence/ImageJdbcDao.java:29` — `private static final RowMapper<Image> IMAGE_ROW_MAPPER` (correcto).
- `persistence/src/main/java/ar/edu/itba/paw/persistence/ProductImagesJdbcDao.java:48-51` y `:89-103` — lambdas inline `(rs, rowNum) -> new Image(...)` definidas dentro de cada método.

**Detalle.** El `RowMapper` inline en métodos no es un anti-patrón duro, pero `docs/anti-patterns.md` lista "static faltante en clases utilitarias / RowMappers" como item de estilo. Los RowMappers deberían vivir como `private static final` para que se instancien una sola vez y se compartan entre invocaciones. ProductImagesJdbcDao instancia dos lambdas distintas (cuya estructura interna difiere) en cada llamada.

**Fix.** Mover los dos lambdas de `ProductImagesJdbcDao` a constantes `private static final RowMapper<Image>`.

**Regla violada:** `docs/anti-patterns.md` — "static faltante en clases utilitarias / RowMappers".

---

### M-4 · `User.deactivatedByUserId` es `Long` crudo en lugar de `@ManyToOne User`
**Severidad:** Media.
**Archivo:** `models/src/main/java/ar/edu/itba/paw/models/User.java:93-94`.

**Detalle.**
```java
@Column(name = "deactivated_by_user_id")
private Long deactivatedByUserId;
```
Esto es una FK cruda dentro de la entidad JPA, contradiciendo el plan `0_Plans/cross-cutting/plan_domain-object-params-refactor.md` ("Reemplazar `Long xyzId` FK params por objetos de dominio"). La columna apunta a `users(id)` y debería ser:
```java
@ManyToOne(fetch = FetchType.LAZY)
@JoinColumn(name = "deactivated_by_user_id")
private User deactivatedBy;
```

Ventajas: queries JPQL más limpias (`WHERE u.deactivatedBy.role = ...`), navegación tipada, evita queries adicionales si el caller necesita el email del admin que desactivó.

**Fix.** Migrar a `@ManyToOne` con la entidad `User`. Adaptar `UserJpaDao.updateDeactivation(...)` para recibir `User` o resolverlo con `em.getReference(User.class, deactivatedByUserId)`.

**Regla violada:** `docs/guidelines.md` — "Entity references in APIs"; plan `domain-object-params-refactor.md`.

---

### M-5 · `Rent.price` mapeado a `@ManyToOne Price` pero nunca seteado al crear el rent
**Severidad:** Media (data integrity / dead column).
**Archivos:**
- `models/src/main/java/ar/edu/itba/paw/models/Rent.java:48-50` — `@ManyToOne ... Price price; @JoinColumn(name = "price_id")`
- `persistence/src/main/java/ar/edu/itba/paw/persistence/RentJpaDao.java:36-45` — `createRent` no setea `price`.

**Detalle.** La columna `rents.price_id` (introducida en migración `V4__add_price_id_to_rents.sql`) existe en la tabla, en el modelo y en el FK, pero `RentJpaDao.createRent(...)` no toca el campo. Todas las filas de `rents` nuevas tendrán `price_id = NULL`. Como `price_id` es `ON DELETE SET NULL`, no rompe nada, pero la columna es código muerto en runtime.

**Fix.** Decidir:
1. Si "el precio efectivo al momento de la reserva" es información que se necesita preservar → `createRent(...)` debe recibir y persistir el `Price`. (Recomendado — un cambio de tarifa después no invalida reservas viejas).
2. Si no se usa → eliminar la columna (migración) y el campo del modelo.

**Regla violada:** Código muerto que confunde el esquema.

---

### M-6 · `FavoriteJpaDao.addFavorite` usa SQL no-portable con `(VALUES(0)) AS dual(x)`
**Severidad:** Media.
**Archivo:** `persistence/src/main/java/ar/edu/itba/paw/persistence/FavoriteJpaDao.java:22-30`.

**Detalle.**
```java
em.createNativeQuery(
    "INSERT INTO user_favorites (user_id, product_id) " +
    "SELECT :uid, :pid FROM (VALUES(0)) AS dual(x) " +
    "WHERE NOT EXISTS (...)");
```
La tabla `user_favorites` tiene `PRIMARY KEY (user_id, product_id)`, así que un simple `INSERT ... ON CONFLICT DO NOTHING` (PostgreSQL) o `INSERT IGNORE` (otros) sería más legible. El `(VALUES(0)) AS dual(x)` es un truco para tener un "table source" en estándar SQL pero no funciona idénticamente en todos los dialectos (probado en HSQLDB pgs y PostgreSQL; podría fallar si se cambia de motor).

**Fix.**
```java
em.createNativeQuery(
    "INSERT INTO user_favorites (user_id, product_id) VALUES (:uid, :pid) " +
    "ON CONFLICT (user_id, product_id) DO NOTHING")
```
y mirror para HSQLDB en schema.sql (`MERGE INTO` o catch del constraint). Alternativa: dejar el INSERT crudo, capturar `PersistenceException`/violación de PK silenciosamente en el service.

**Regla violada:** Portabilidad / claridad.

---

### B-1 · DAOs zombi: 5 archivos JDBC completamente comentados conservados como "referencia histórica"
**Severidad:** Baja.
**Archivos:**
- `persistence/src/main/java/ar/edu/itba/paw/persistence/RentJdbcDao.java` (43 líneas, todas comentadas).
- `persistence/src/main/java/ar/edu/itba/paw/persistence/FavoriteJdbcDao.java` (73 líneas).
- `persistence/src/main/java/ar/edu/itba/paw/persistence/PriceJdbcDao.java` (154 líneas).
- `persistence/src/main/java/ar/edu/itba/paw/persistence/ProductJdbcDao.java` (350 líneas).
- `persistence/src/main/java/ar/edu/itba/paw/persistence/ReviewJdbcDao.java` (166 líneas).

**Detalle.** ~786 líneas de archivos Java cuyo único contenido son comentarios "// Implementación legacy reemplazada ... — Comentada en lugar de borrada para conservar referencia histórica". El git history conserva la versión viva, así que mantener el archivo es ruido. El corrector marca "tests / archivos comentados" como pre-entrega checklist en `docs/anti-patterns.md`.

**Fix.** Borrar los 5 archivos. Si se quiere preservar referencia, hacerlo en un `0_Plans/persistence/legacy-jdbc-reference.md` o un tag git.

**Regla violada:** `docs/anti-patterns.md` — "Pushear archivos de IDE / configs vacíos / artifacts" + "tests comentados" (mismo principio aplica a impl. comentada).

---

### B-2 · Patrón 1+1 (IDs paginados → entities) implementado inconsistentemente
**Severidad:** Baja.
**Archivos que SÍ siguen el patrón:**
- `RentJpaDao` — todos los métodos paginados (`getRentsAsRenter`, `getRentsAsProvider`, `findDashboardRentsAsRenter/Provider`).
- `ReportJpaDao.findAll`, `ReportJpaDao.findByProductId` — explícitamente con comentario "Patron 1+1".
- `AdminActionJpaDao.findAll` — explícito.
- `UserJpaDao.searchPaginated` — explícito.
- `ProductJpaDao.findByCriteria`, `ProductJpaDao.findByProvider(paged)`, `ProductJpaDao.findAllPaginated` — IDs nativos → load.

**Archivos que NO siguen el patrón (paginan en una sola query JPQL):**
- `ProductViewJpaDao.findByUser` — usa `setFirstResult/setMaxResults` directamente sobre la query JPQL con `JOIN FETCH`. **Bug Hibernate clásico**: `JOIN FETCH` + `setMaxResults` emite warning `HHH000104: firstResult/maxResults specified with collection fetch; applying in memory` y trae todas las filas. Acá `pv.product` es `@ManyToOne`, no colección, así que el warning no aparece — funciona — pero es inconsistente con el patrón establecido y rompe si en el futuro se agrega `JOIN FETCH pv.product.images`.
- `ReviewJpaDao.findByProductId` — mismo problema: `JOIN FETCH r.rent ... JOIN FETCH rent2.renter JOIN FETCH rent2.product` + `setMaxResults`. Funciona porque todo es `@ManyToOne` (escalares de hijo a padre), pero está sujeto al mismo riesgo.

**Detalle.** El patrón 1+1 (query 1: IDs paginados; query 2: entities con joins) está documentado en `wiki/concepts/hibernate-jpa.md` y en los planes de migración. No aplicarlo uniformemente es fuente de regressions silenciosas.

**Fix.** Migrar `ProductViewJpaDao.findByUser` y `ReviewJpaDao.findByProductId` al patrón 1+1.

**Regla violada:** Consistencia con `docs/architecture.md` / wiki Hibernate concepts.

---

### B-3 · `Rent.findRentsByStatusAndBlockFrom` / `findRentsByStatusesAndBlockFrom` no usan `JOIN FETCH` → N+1 en `RentServiceImpl.sendUpcomingRentReminders`
**Severidad:** Baja (operación batch, ya ineficiente; pero documentado como buena práctica).
**Archivos:**
- `persistence/src/main/java/ar/edu/itba/paw/persistence/RentJpaDao.java:91-113` — queries devuelven entidades `Rent` sin `JOIN FETCH`.
- `services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java:273-296` (`sendUpcomingRentReminders`) — itera los rents y por cada uno llama `buildEmailPayload(rent.getId())` (línea 435).
- `buildEmailPayload(rentId)` re-hace `rentDao.findById(rentId)` + `userService.findById(product.getProviderId())` + accede a `rent.getProduct()`, `rent.getRenter()`, `rent.getBlock()` (todos LAZY).

**Detalle.** Para cada rent del batch, el servicio dispara mínimo 3 queries adicionales (findById Rent + accesos lazy). El método del DAO podría devolver los rents con `JOIN FETCH r.product p JOIN FETCH p.provider JOIN FETCH r.renter JOIN FETCH r.block` para evitarlo (operación batch, locale-tolerant). No es crítico — corre en cron diario — pero está alineado con el plan general de Hibernate.

**Fix.** Crear una variante del método con `JOIN FETCH`, o exponer `findRentsForReminderEnvelope(...)` con el agregado.

**Regla violada:** `docs/guidelines.md` — "N+1 queries / JOINs en Java".

---

### B-4 · `ImageJpaDao.grantAccess(Long imageId, Collection<Long> userIds)` ejecuta un INSERT por user en lugar de batch
**Severidad:** Baja.
**Archivo:** `persistence/src/main/java/ar/edu/itba/paw/persistence/ImageJpaDao.java:67-76`.

**Detalle.** Loop con `em.createNativeQuery("INSERT ...")`+ `executeUpdate()` por cada userId. El JDBC original (`ImageJdbcDao.grantAccess` líneas 73-84) usa `jdbcTemplate.batchUpdate(...)` — un solo round-trip. La versión JPA pierde la optimización.

**Fix.** Usar Hibernate StatelessSession o `em.unwrap(Session.class).doWork(...)` con `PreparedStatement.addBatch()`. Alternativamente: una sola `INSERT INTO image_access (image_id, user_id) SELECT :iid, u FROM unnest(:uids) AS u` (postgres-specific).

**Regla violada:** `docs/guidelines.md` — "Data Access & Performance" — "fetching all required data in a single query".

---

### B-5 · `Image.findByProductId` (ProductImagesJdbcDao) carga `bytes` (blob) sin necesidad
**Severidad:** Baja.
**Archivo:** `persistence/src/main/java/ar/edu/itba/paw/persistence/ProductImagesJdbcDao.java:46-51`.

**Detalle.** Ver M-2 above para el detalle. La query carga la columna `i.bytes` (blob potencialmente >MB) cada vez que se listan imágenes de un producto, aunque el RowMapper la pase de largo. Quien renderiza `<img src="/images/{id}">` no necesita los bytes en este punto.

**Fix.** Devolver solo IDs / posiciones; mantener un método separado para cuando sí se necesita el blob (rara vez).

---

### S-1 · `UserJpaDao` repite query-escape para LIKE en dos lugares (DRY)
**Severidad:** Sugerencia.
**Archivo:** `persistence/src/main/java/ar/edu/itba/paw/persistence/UserJpaDao.java:108-110` (escape) usa la misma técnica que `ProductJpaDao.buildWhereClause:271-277`. Patrón sólido (se aplica en ambos, escapa `\\`, `%`, `_`, agrega `ESCAPE '\\'`), pero la lógica del escape merece vivir como utility `private static String escapeLikePattern(String input)` reutilizable.

**Fix.** Extraer a `persistence/utils/SqlLikeUtils.java` (utility class final, ctor privado).

---

### S-2 · `findByProvider(Long providerId)` no paginado coexiste con la versión paginada
**Severidad:** Sugerencia.
**Archivo:** `persistence/src/main/java/ar/edu/itba/paw/persistence/ProductJpaDao.java:64-73` y `:76-95`.

**Detalle.** La versión no paginada de `findByProvider(providerId)` retorna **todos** los productos de un proveedor (sin filtrar deleted, ordenados ASC). Si un proveedor tiene 5000 productos, esta query los trae todos a memoria. Es usada por callers que no esperan paginación — pero al no haber límite, es bomba de tiempo.

**Fix.** Auditar callers. Si todos pueden trabajar paginados, eliminar la versión sin paginar. Si no, agregar un límite máximo defensivo (ej. `setMaxResults(500)` y loguear si se alcanza).

---

### S-3 · Constraint `chk_users_role` en schema.sql incluye solo `'ROLE_USER', 'ROLE_ADMIN'` — verificar que coincide con todos los valores de `UserRole`
**Severidad:** Sugerencia.
**Archivos:** `persistence/src/test/resources/schema.sql:34`, `models/src/main/java/ar/edu/itba/paw/models/enums/UserRole.java`.

**Detalle.** Si en algún momento `UserRole` gana un nuevo valor (ej. `ROLE_MODERATOR`), el constraint en schema rompe los tests sin que cambie la migración Flyway. Verificar y documentar este acoplamiento.

---

## PATRONES CROSS-FEATURE (≥3 archivos)

### Patrón P-1: Patrón 1+1 (IDs + entities) implementado de forma inconsistente
**Cubre:** RentJpaDao, ReportJpaDao, AdminActionJpaDao, UserJpaDao, ProductJpaDao (5 archivos OK) versus ProductViewJpaDao, ReviewJpaDao (2 archivos NO siguen el patrón). Ver B-2 para detalle. Recomendación: alinear los outliers antes de que un nuevo `JOIN FETCH` sobre colección los rompa silenciosamente.

### Patrón P-2: Visibilidad inconsistente del no-arg constructor JPA (`protected` vs package-private)
**Cubre:** 11 entidades; 4 usan `protected`, 7 usan package-private. Ver M-1. La wiki dicta `protected`; convención del equipo.

### Patrón P-3: Escape de LIKE estándar y correcto en TODOS los puntos donde se usa
**Cubre:** ProductJpaDao.buildWhereClause:271-277, UserJpaDao.searchPaginated:109-110. Las dos únicas ubicaciones donde se construyen patrones LIKE con input de usuario aplican `replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")` + `ESCAPE '\\'`. **Punto fuerte** — sin violaciones detectadas.

### Patrón P-4: `findBy*` devuelve `Optional<T>` o colección, nunca `T` con null
**Cubre:** UserDao, RentDao, BlockDao, LocationDao, AdminActionDao, ReportDao, ReviewDao, ProductDao, ImageDao, ProductViewDao, PriceDao. Todos los contracts inspeccionados respetan la regla. **Punto fuerte.**

### Patrón P-5: `@Transactional` ausente en TODOS los DAOs
**Cubre:** Los 19 archivos `.java` del módulo persistence (incluyendo los zombi comentados). `grep -rn "@Transactional" persistence/src/main/java/` = 0. **Punto fuerte** — regla de `docs/architecture.md` respetada cien por ciento.

### Patrón P-6: Tabla → DAO 1-a-1 respetado (salvo zombis)
**Cubre:** Cada tabla mapea a un DAO único:
- `users` → UserJpaDao.
- `products` → ProductJpaDao.
- `images` → ImageJpaDao (+ ImageJdbcDao zombi vivo, ver A-4).
- `product_images` → ProductImagesJdbcDao (M-2).
- `blocks` → BlockJpaDao.
- `prices` → PriceJpaDao.
- `rents` → RentJpaDao.
- `user_favorites` → FavoriteJpaDao.
- `reviews` → ReviewJpaDao.
- `admin_actions` → AdminActionJpaDao.
- `reports` → ReportJpaDao.
- `product_views` → ProductViewJpaDao.
- `locations` → LocationJpaDao.
- `image_access` → ImageJpaDao (`grantAccess`, `hasAccess`). **OK** — la tabla pertenece al agregado `Image` y ambos métodos viven en el DAO de `Image`.
- `exchange_rates` → consultada inline desde `ProductJpaDao.buildPriceJoinIfNeeded` como JOIN. No tiene DAO propio. **Sugerencia:** crear `ExchangeRateDao` si crece la lógica (hoy es una tabla de lookup estática, aceptable).

Cumple la regla. **Punto fuerte** modulo A-4.

### Patrón P-7: Ausencia de uso de `java.sql.*` fuera de `persistence`
**Cubre:** `grep -rn "java.sql" persistence-contracts/ models/ services/ webapp/ → 0 hits**`. Todo `java.sql.*` confinado al módulo `persistence`. **Punto fuerte.**

---

## Cumplimiento de reglas duras (resumen)

| Regla | Status |
|---|---|
| Una tabla → un DAO | **OK** (modulo ImageJdbcDao zombi, A-4) |
| `RowMapper` `private static final` | **OK** (solo ImageJdbcDao tiene RowMapper activo, está bien declarado) |
| `@Transactional` PROHIBIDO en DAOs | **OK 100%** |
| LIKE con escape `%` y `_` | **OK** (ProductJpaDao, UserJpaDao) |
| Paginación: LIMIT/OFFSET o setFirst/MaxResults | **OK** |
| `JOIN FETCH` para relaciones eagerly necesarias | OK en la mayoría; inconsistente en B-2 |
| Hibernate: `@Enumerated(STRING)`, fetch LAZY | **OK** |
| Schema parity Flyway ↔ schema.sql | **2 drifts** (A-1, A-2) |
| DAOs zombi removidos | **NO** (B-1: 5 archivos comentados conservados; A-4: ImageJdbcDao vivo) |
| `java.sql.*` confinado a persistence | **OK 100%** |
| `findBy*` retorna `Optional` | **OK 100%** |
| UNIQUE constraint en tablas que el dominio necesita | **1 faltante** (A-3: product_views) |

---

## Apéndice: comandos de verificación ejecutados

```bash
grep -rn "@Transactional" persistence/src/main/java persistence-contracts/src/main/java
# → 0 hits ✓

grep -rn "RowMapper" persistence/src/main/java
# → ImageJdbcDao:29 (static final RowMapper<Image>) ✓
#   PriceJdbcDao:29 (comentado, zombi)

grep -rn "JOIN FETCH" persistence/src/main/java
# → ReportJpaDao (4 hits), AdminActionJpaDao (2), ReviewJpaDao (2), ProductViewJpaDao (1)

grep -rn 'replace.*"%"\|ESCAPE' persistence/src/main/java
# → ProductJpaDao:272-277, UserJpaDao:109 + 117-119 + 137-139 ✓

grep -rn "java.sql" persistence-contracts/ models/ services/ webapp/
# → 0 hits ✓

grep -c "CREATE TABLE.*reports" persistence/src/test/resources/schema.sql
# → 2 ✗ (A-2)
```
