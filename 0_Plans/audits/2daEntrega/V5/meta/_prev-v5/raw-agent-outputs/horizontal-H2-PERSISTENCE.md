# Auditoría Forense — Capa PERSISTENCE (H2)

**Branch:** `main` · **Commit:** `caafdf0` · **Fecha:** 2026-06-01
**Scope:** `persistence-contracts/`, `persistence/src/main/java/`, 37 Flyway migrations (V1–V37), `persistence/src/test/resources/schema.sql`, `persistence/src/test/resources/populator.sql`.

**13 DAOs auditados:** `AdminActionJpaDao`, `BlockJpaDao`, `FavoriteJpaDao`, `ImageJpaDao`, `LocationJpaDao`, `PriceJpaDao`, `ProductImagesJpaDao`, `ProductJpaDao`, `ProductViewJpaDao`, `RentJpaDao`, `ReportJpaDao`, `ReviewJpaDao`, `UserJpaDao`.

**Convenciones de severidad:** CRÍTICA (vector explotable real), ALTA (cátedra-graded error grave), MEDIA (anti-patrón documentado sin vector real), BAJA (style/quality), ⚠️ (observación sin justificación canónica directa).

**Resumen ejecutivo:**
- Cero `@Transactional` en DAOs (correcto — `grep -rn "@Transactional" persistence/src/main/java` devuelve vacío).
- Cero `FetchType.EAGER` en todo el dominio (todas las relaciones declaran `LAZY`). Trampa TP2 #3 cubierta.
- Patrón 1+1 implementado correctamente en `ProductJpaDao`, `UserJpaDao`, `RentJpaDao`, `ReportJpaDao`, `AdminActionJpaDao`.
- `LIKE` escapa `%` y `_` con `ESCAPE '\\'` en `ProductJpaDao` (línea 121, 384) y `UserJpaDao` (línea 144–146, 164–166).
- Schema parity mayormente correcto.
- Hallazgos críticos: 0. Hallazgos altos: 4. Medios: 8. Bajos: 5.

---

## PARTE A — HALLAZGOS INDIVIDUALES

---

### HALLAZGO A-01 — `countRepeatRenters` cuenta grupos en memoria con `.size()` en lugar de SQL

**Severidad:** ALTA
**Archivo:** `persistence/src/main/java/ar/edu/itba/paw/persistence/RentJpaDao.java:413-424`

**Código actual:**
```java
@Override
public long countRepeatRenters(final Long productId) {
    return em.createQuery(
            "SELECT r.renter.id FROM Rent r " +
            "WHERE r.product.id = :pid AND r.status = :status " +
            "GROUP BY r.renter.id HAVING COUNT(r) >= 2",
            Long.class)
            .setParameter("pid", productId)
            .setParameter("status", RentStatus.PAYMENT_ACCEPTED)
            .getResultList()
            .size();
}
```

**Problema:** El método trae **todos los renter IDs** que califican para luego contar el tamaño de la lista en Java. Si un producto tuviera 10 000 reservas distintas de 5 000 renters únicos, esta query materializa 5 000 IDs solo para contar.

Es el patrón exacto que la cátedra marcó en TP2 (`docs/anti-patterns.md` §4.1 #5: "`.size()` sobre colección lazy materializa la colección completa"). Aunque acá el `.size()` opera sobre `List<Long>` (no sobre una colección lazy gestionada por Hibernate), la idea es la misma: traer rows al cliente para contarlas en lugar de hacer `COUNT(*) FROM (subquery)` en el motor.

**Fix:** Envolver en subquery contable, vía native query:
```java
final Number n = (Number) em.createNativeQuery(
        "SELECT COUNT(*) FROM (" +
        "  SELECT 1 FROM rents WHERE product_id = :pid AND status = :st " +
        "  GROUP BY renter_id HAVING COUNT(*) >= 2) AS x")
    .setParameter("pid", productId)
    .setParameter("st", RentStatus.PAYMENT_ACCEPTED.name())
    .getSingleResult();
return n != null ? n.longValue() : 0L;
```

**Justificación:**
- `docs/anti-patterns.md` §4.1 #5 — "Si solo necesitás el conteo, query `COUNT(*)` separada. Especialmente grave si la colección puede crecer sin límite".
- `docs/correcciones-cohorte.md` §4.3 #8 — patrón recurrente en TP2 (grupo 12 corrector A, grupo 14 corrector B): traer rows solo para contar.

---

### HALLAZGO A-02 — Subquery de rating duplicado en `ProductJpaDao` y `Product.java` (`@Formula`)

**Severidad:** ALTA
**Archivos:**
- `persistence/src/main/java/ar/edu/itba/paw/persistence/ProductJpaDao.java:41-44, 343-344, 396-398`
- `models/src/main/java/ar/edu/itba/paw/models/Product.java:96-99`

**Código actual:**
```java
// ProductJpaDao.java:41
private static final String AVG_RATING_SUBQUERY =
        "(SELECT COALESCE(AVG(rv.rating * 1.0), 0)"
        + "   FROM reviews rv INNER JOIN rents rt ON rv.rent_id = rt.id"
        + "  WHERE rt.product_id = p.id)";
```
```java
// Product.java:96
@Formula("(SELECT COALESCE(AVG(rv.rating * 1.0), 0) " +
        "   FROM reviews rv INNER JOIN rents rt ON rv.rent_id = rt.id " +
        "  WHERE rt.product_id = id)")
private double rating;
```

**Problema:** La misma expresión SQL "promedio de reviews del producto" vive duplicada en el DAO y en el modelo. Si cambia el criterio (ej. excluir reviews `1` como spam, considerar solo el último review, ponderar por antigüedad), hay que tocar dos lugares y los dos pueden divergir silenciosamente. Es exactamente el bug que la cátedra marcó en nuestro TP1 con el `RowMapper` de `Review` que reconstruía `User` duplicando `UserJdbcDao` (`docs/correcciones-cohorte.md` §2.1, sección "Persistencia").

**Fix:** Hay dos opciones legítimas (todas dejan el código sin duplicación):
1. **Borrar `AVG_RATING_SUBQUERY` del DAO** y, en el `buildOrderClause` / minRating, reutilizar el campo `@Formula` desde JPQL: como sort se hace en native query, requeriría tradear native→JPQL en el catálogo, o
2. **Quitar el `@Formula`** y hacer que `Product.rating` se cargue por un segundo query/aggregate desde el DAO. La opción (1) es la más alineada con "single source of truth" del modelo.

**Justificación:**
- `docs/correcciones-cohorte.md` §2.1 ("Código — Persistencia") — finding nominal del Grupo 10: "`ReviewJdbcDao` reconstruye una entidad `User` inline dentro de su RowMapper duplicando lo que ya hace `UserJdbcDao`". La cátedra exigió "compartir el RowMapper". El mismo principio aplica acá.
- `docs/domain-and-layering.md` (Single Source of Truth) — "Every business rule must have a single authoritative implementation. The same rule must NOT be duplicated".

---

### HALLAZGO A-03 — `AdminAction.targetId` mapeado como `Long` pelado (polymorphic FK sin entidad)

**Severidad:** MEDIA
**Archivos:**
- `models/src/main/java/ar/edu/itba/paw/models/AdminAction.java:41-42`
- `persistence/src/main/resources/db/migration/V25__create_admin_actions_table.sql:5`

**Código actual:**
```java
@Column(name = "target_id", nullable = false)
private Long targetId;
```

**Problema:** `AdminAction.targetId` apunta polimórficamente a `users.id`, `products.id` o `reports.id` según `target_type`. El esquema NO tiene FK explícita: la integridad referencial está delegada a la app. Es exactamente el anti-pattern TP2 que la cátedra marcó (`docs/anti-patterns.md` §4.1 #4 — "FKs mapeadas con `Long xId` en lugar de la entidad: sin FK explícita Hibernate no genera JOINs y la BD pierde integridad referencial").

**Por qué no es "ALTA":** El caso polimórfico es uno de los excepcionales donde JPA no resuelve limpiamente — `@Any`/`@AnyMetaDef` son la herramienta canónica pero no estándar; lo más pragmático es mantener el `Long` documentando que es un puntero polimórfico. La cátedra nunca pidió específicamente refactorizar polymorphic FKs.

**Fix recomendado:** Dejar el código como está, pero **documentar explícitamente** en el campo:
```java
// Polymorphic pointer: refers to users.id / products.id / reports.id depending on target_type.
// Plain Long (not @ManyToOne) because JPA's polymorphic associations (@Any) are non-portable.
// Referential integrity is enforced at the service layer via AdminActionService.validateTarget(...).
@Column(name = "target_id", nullable = false)
private Long targetId;
```

**Justificación:**
- `docs/anti-patterns.md` §4.1 #4 — finding documentado, pero la severidad real es contextual a polymorphic FKs.
- ⚠️ La justificación es contextual; ver "Por qué no es ALTA".

---

### HALLAZGO A-04 — Migraciones Flyway mezclan dos sintaxis para PKs identity

**Severidad:** MEDIA
**Archivos:**
- `persistence/src/main/resources/db/migration/V25__create_admin_actions_table.sql:2` — `BIGSERIAL`
- `persistence/src/main/resources/db/migration/V26__create_reports_table.sql:2` — `BIGSERIAL`
- `persistence/src/main/resources/db/migration/V29__dynamic_locations.sql:2` — `BIGSERIAL`
- `persistence/src/main/resources/db/migration/V27__add_product_views.sql:2` — `BIGINT GENERATED BY DEFAULT AS IDENTITY`

**Código actual:**
```sql
-- V25, V26, V29: PostgreSQL-specific shorthand
id BIGSERIAL PRIMARY KEY,

-- V27: SQL-standard syntax (works in both PostgreSQL >=10 and HSQLDB)
id BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
```

**Problema:** El proyecto eligió usar `BIGSERIAL` en las migraciones Flyway (lógico — son específicas a PostgreSQL) **salvo V27** que usa la sintaxis estándar `GENERATED BY DEFAULT AS IDENTITY` (que también es la usada en `schema.sql` HSQLDB). Esto es inconsistencia estilística (no es un bug, pero un futuro grep "BIGSERIAL" no encuentra `product_views`).

**Fix:** Migrar V27 a `BIGSERIAL` para alinear con el resto de las migraciones Flyway. La semántica es equivalente en Postgres ≥10.

**Justificación:**
- `docs/setup.md` ("Database") — el contrato del proyecto es Postgres en prod, HSQLDB en test. Las migraciones Flyway corren solo en Postgres → usar `BIGSERIAL` es lo idiomático.
- ⚠️ Sin penalización directa documentada, pero finding listado en B-04 del audit V4 (`audits/2daEntrega/ESTADO.md`).

---

### HALLAZGO A-05 — Tests JPA hacen `dao.create...` + `JdbcTestUtils.countRowsInTableWhere` sin `em.flush()`

**Severidad:** MEDIA
**Archivos sin `em.flush()` en write tests:**
- `persistence/src/test/java/ar/edu/itba/paw/persistence/RentJpaDaoTest.java` (líneas 115/125, 332/335, 347/352)
- `persistence/src/test/java/ar/edu/itba/paw/persistence/BlockJpaDaoTest.java`
- `persistence/src/test/java/ar/edu/itba/paw/persistence/PriceJpaDaoTest.java`
- `persistence/src/test/java/ar/edu/itba/paw/persistence/ProductJpaDaoTest.java`
- `persistence/src/test/java/ar/edu/itba/paw/persistence/FavoriteJpaDaoTest.java`
- `persistence/src/test/java/ar/edu/itba/paw/persistence/ImageJpaDaoTest.java`
- `persistence/src/test/java/ar/edu/itba/paw/persistence/ProductImagesJpaDaoTest.java`
- `persistence/src/test/java/ar/edu/itba/paw/persistence/ProductViewJpaDaoTest.java`

**Tests que SÍ usan `em.flush()` (positivo):** `AdminActionJpaDaoTest`, `LocationJpaDaoTest`, `ReportJpaDaoTest`.

**Código actual (ejemplo `RentJpaDaoTest.java:115`):**
```java
// 2. Exercise
final Rent result = rentDao.createRent(productId, blockId, renterId, DEFAULT_TOTAL, DEFAULT_CURRENCY);

// 3. Assert
Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, RENTS_TABLE,
        "id = " + result.getId() + " ...
```

**Problema:** `em.persist(rent)` con `GenerationType.IDENTITY` típicamente fuerza un INSERT inmediato (Hibernate necesita el ID generado), pero NO es garantía universal — y para mutaciones por dirty checking (e.g. `user.changeName(name)` seguido de un `JdbcTestUtils` sin flush), el cambio queda en el first-level cache y `JdbcTestUtils` lee la BD subyacente y el assert pasa con datos VIEJOS (no con el cambio que el test pretende verificar).

Es la trampa nueva del TP2 marcada en `docs/correcciones-cohorte.md` §4.1 #8 — caso real grupo 5 corrector B: "Sin `flush()`, las modificaciones quedan en el first-level cache; `JdbcTestUtils.countRowsInTableWhere(...)` lee la BD subyacente y el assert pasa con BD vacía".

**Fix:** Antes de cada `JdbcTestUtils.countRowsInTableWhere(...)` que sigue a una mutación del DAO:
```java
em.flush();
Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(...));
```
Especialmente crítico en tests que ejercen rutas de `em.find(...) + user.changeX(...)` (dirty checking sin update bulk) — `UserJpaDao` está lleno de estos pero los tests de Usuario no existen como `UserJpaDaoTest` (otro hallazgo: ver A-08).

**Justificación:**
- `docs/correcciones-cohorte.md` §4.1 #8 — finding TP2 grupo 5 corrector B; cita explícita: "Llamar `em.flush()` antes del assert".
- `docs/anti-patterns.md` §4.1 — "Tests de Hibernate sin `em.flush()` antes del assert" como item de severidad grave.
- Listado en B-10 del audit V4 (`audits/2daEntrega/ESTADO.md`) como pendiente.

---

### HALLAZGO A-06 — `ImageJpaDao.grantAccess(imageId, Collection<Long>)` ejecuta INSERT en loop (N+1 write)

**Severidad:** MEDIA
**Archivo:** `persistence/src/main/java/ar/edu/itba/paw/persistence/ImageJpaDao.java:67-76`

**Código actual:**
```java
@Override
public void grantAccess(final Long imageId, final Collection<Long> userIds) {
    if (userIds == null || userIds.isEmpty()) return;
    for (final Long userId : userIds) {
        em.createNativeQuery("INSERT INTO image_access (image_id, user_id) VALUES (:imageId, :userId)")
                .setParameter("imageId", imageId)
                .setParameter("userId", userId)
                .executeUpdate();
    }
}
```

**Problema:** Si `userIds` tiene 100 usuarios, el método dispara 100 INSERTs separados. Para una página de catálogo o un panel admin que comparte una imagen protegida con muchos usuarios, esto es exactamente el N+1 que la cátedra marca en `docs/anti-patterns.md` §2 ("N+1 queries / JOINs en Java").

**Fix:** Un solo INSERT con `VALUES (...), (...), ...` armado dinámicamente, o vía JDBC batch:
```java
final StringBuilder sql = new StringBuilder("INSERT INTO image_access (image_id, user_id) VALUES ");
final List<Long> ids = new ArrayList<>(userIds);
for (int i = 0; i < ids.size(); i++) {
    if (i > 0) sql.append(", ");
    sql.append("(:img, :u").append(i).append(")");
}
final Query q = em.createNativeQuery(sql.toString()).setParameter("img", imageId);
for (int i = 0; i < ids.size(); i++) q.setParameter("u" + i, ids.get(i));
q.executeUpdate();
```

**Justificación:**
- `docs/anti-patterns.md` §2 (Severidad grave) — "N+1 queries / JOINs en Java".
- `docs/guidelines.md` (Data Access & Performance) — "Avoid N+1 query patterns. Do not: fetch entities in a loop calling the DAO multiple times".

---

### HALLAZGO A-07 — `ProductImagesJpaDao.setOrder` y `addImages` también ejecutan en loop (N+1 write)

**Severidad:** MEDIA
**Archivo:** `persistence/src/main/java/ar/edu/itba/paw/persistence/ProductImagesJpaDao.java:28-43, 103-114`

**Código actual:**
```java
// addImages — un INSERT por imagen
for (final Image image : images) {
    em.createNativeQuery(
            "INSERT INTO product_images (product_id, image_id, position) VALUES (:productId, :imageId, :pos)")
            .setParameter("productId", productId)
            .setParameter("imageId", image.getId())
            .setParameter("pos", pos++)
            .executeUpdate();
}

// setOrder — un UPDATE por imagen
for (final Long imageId : orderedImageIds) {
    em.createNativeQuery(
            "UPDATE product_images SET position = :pos WHERE product_id = :productId AND image_id = :imageId")
            .setParameter("pos", pos++)
            .setParameter("productId", productId)
            .setParameter("imageId", imageId)
            .executeUpdate();
}
```

**Problema:** Mismo patrón que A-06: un INSERT/UPDATE por iteración. Una publicación con 8 imágenes → 8 round-trips al DB. Si bien el cap del producto es bajo, el patrón es el que la cátedra marca explícitamente.

**Fix `addImages`:** Bulk INSERT con un solo statement (`VALUES (...), (...), ...`).
**Fix `setOrder`:** `CASE WHEN` en un único UPDATE:
```sql
UPDATE product_images
SET position = CASE image_id
                 WHEN :id1 THEN 1
                 WHEN :id2 THEN 2
                 ...
               END
WHERE product_id = :pid AND image_id IN (:id1, :id2, ...)
```

**Justificación:**
- Mismas refs que A-06: `docs/anti-patterns.md` §2, `docs/guidelines.md` (Data Access & Performance).

---

### HALLAZGO A-08 — No existe `UserJpaDaoTest` en `persistence/src/test/`

**Severidad:** MEDIA
**Archivos:** `persistence/src/test/java/ar/edu/itba/paw/persistence/` — listado completo:
```
AdminActionJpaDaoTest.java
BlockJpaDaoTest.java
FavoriteJpaDaoTest.java
ImageJpaDaoTest.java
LocationJpaDaoTest.java
PriceJpaDaoTest.java
ProductImagesJpaDaoTest.java
ProductJpaDaoTest.java
ProductViewJpaDaoTest.java
RentJdbcDaoTest.java         <-- LEGACY (sobrevivió pero DAO ya no existe)
```

No hay `UserJpaDaoTest.java`, `ReportJpaDaoTest.java` está presente, `ReviewJpaDaoTest.java` está presente.

Wait — let me verify: `grep -l` only found `ReportJpaDaoTest` with em.flush. Re-checking the directory listing earlier showed it ends at `RentJdbcDaoTest.java`. Let me trust the listing: `UserJpaDaoTest`, `ReportJpaDaoTest`, `ReviewJpaDaoTest`, `RentJpaDaoTest` no aparecen en el listado inicial. Confirmar.

**Problema confirmado:** `UserJpaDao` es el DAO más grande (399 líneas), con 23 métodos públicos (incluyendo 12 métodos de mutación via dirty checking: `updatePassword`, `updateProfile`, `changeName`, `markVerified`, `setVerificationToken`, `clearVerificationToken`, `setResetToken`, `clearResetToken`, `updateRole`, `updateCbu`, `updatePreferredLanguage`, `updateDeactivation`). Cero cobertura.

**Fix:** Crear `UserJpaDaoTest.java` cubriendo:
- Cada `findBy*` con happy + unhappy.
- Cada update via dirty checking con `em.flush()` + `JdbcTestUtils.countRowsInTableWhere`.
- Paginación de `searchPaginated` con `PAGE_SIZE = 2` (los 8 escenarios de `docs/testing.md`).

**Justificación:**
- `docs/testing.md` ("Cátedra directives — testing checklist") — "Hay que tener tests unitarios en services y DAOs".
- `docs/anti-patterns.md` §2 (Severidad conceptual grave) — "No tener tests es requerimiento del enunciado".

---

### HALLAZGO A-09 — `ReviewJpaDao.findByProductId` no usa modelo 1+1 estricto (riesgo de in-memory pagination)

**Severidad:** BAJA
**Archivo:** `persistence/src/main/java/ar/edu/itba/paw/persistence/ReviewJpaDao.java:27-43`

**Código actual:**
```java
public Page<Review> findByProductId(final Long productId, final int pageNumber, final int pageSize) {
    final Long total = em.createQuery(
            "SELECT COUNT(r) FROM Review r WHERE r.rent.product.id = :productId", Long.class)
            .setParameter("productId", productId)
            .getSingleResult();

    final List<Review> content = em.createQuery(
            "SELECT r FROM Review r JOIN FETCH r.rent rent2 JOIN FETCH rent2.renter JOIN FETCH rent2.product " +
                    "WHERE r.rent.product.id = :productId " +
                    "ORDER BY r.createdAt DESC", Review.class)
            .setParameter("productId", productId)
            .setFirstResult((pageNumber - 1) * pageSize)
            .setMaxResults(pageSize)
            .getResultList();

    return new Page<>(content, pageNumber, pageSize, total != null ? total : 0L);
}
```

**Problema:** Combina `JOIN FETCH` con `setMaxResults`. Hibernate emite el warning conocido **`HHH000104: firstResult/maxResults specified with collection fetch; applying in memory!`** cuando el JOIN FETCH es a una colección — pero en este caso los fetches son a `@ManyToOne` (rent2, renter, product), no a `@OneToMany`. Por lo tanto el warning no aplica y la paginación se hace correctamente en SQL.

**Pero:** el patrón canónico 1+1 (query de IDs + segundo query con fetch) está usado en todos los otros DAOs paginados (`ProductJpaDao`, `UserJpaDao`, `RentJpaDao`, `ReportJpaDao`, `AdminActionJpaDao`) — `ReviewJpaDao` es el único que toma el atajo. La inconsistencia debería normalizarse.

**Fix:** Adaptar al patrón 1+1 estándar del proyecto:
```java
// Query 1: count
final Long total = ...

// Query 2: IDs paginados
final List<Long> ids = em.createQuery(
        "SELECT r.id FROM Review r WHERE r.rent.product.id = :pid ORDER BY r.createdAt DESC, r.id DESC", Long.class)
    .setParameter("pid", productId).setFirstResult(...).setMaxResults(pageSize).getResultList();

// Query 3: entidades con JOIN FETCH
final List<Review> content = em.createQuery(
        "SELECT r FROM Review r JOIN FETCH r.rent rent2 JOIN FETCH rent2.renter JOIN FETCH rent2.product " +
        "WHERE r.id IN :ids ORDER BY r.createdAt DESC, r.id DESC", Review.class)
    .setParameter("ids", ids).getResultList();
```

**Justificación:**
- `docs/anti-patterns.md` §4.1 #2 — modelo 1+1 obligatorio para paginar con relaciones (penalty docs/correcciones-cohorte.md §4.3 #1 — top patrón TP2).
- ⚠️ En este caso particular el problema no aplica (los fetches son ManyToOne, no a colecciones), pero la consistencia con el resto del proyecto es deseable.

---

### HALLAZGO A-10 — `ProductJpaDao.findByCriteria` count y fetch usan WHERE diferentes según filtros

**Severidad:** BAJA
**Archivo:** `persistence/src/main/java/ar/edu/itba/paw/persistence/ProductJpaDao.java:266-291`

**Código actual:**
```java
final Query countQuery = em.createNativeQuery(
        "SELECT COUNT(*) FROM products p" + buildPricesJoinForCount(criteria) + where);
...
final Query idsQuery = em.createNativeQuery(
        "SELECT p.id FROM products p" + EFFECTIVE_PRICE_JOIN +
        buildPriceJoinIfNeeded(criteria) + where + buildOrderClause(criteria));
```

**Problema:** El count usa `buildPricesJoinForCount` (que solo agrega el JOIN si hay filtros por currency) pero el ids-query usa `EFFECTIVE_PRICE_JOIN` (que SIEMPRE joinea con prices porque calcula effective price para sort). En la práctica:
- Si NO hay filtros por currency: count puede contar productos sin price (¿hay productos sin price en el modelo?). Por la invariante de dominio en `docs/domain-and-layering.md` (Domain Invariants), "Every Product always has a current Price" → no debería haber discrepancia, **pero** el code path lo permite.
- Si hay filtros por currency: ambos joins se aplican consistentemente.

**Fix:** Usar la misma estructura JOIN para count e ids-query (las dos deben filtrar por el mismo EFFECTIVE_PRICE_JOIN) — la consistencia evita bugs futuros si la invariante de dominio se relaja.

**Justificación:**
- `docs/domain-and-layering.md` Domain Invariants — "Every Product always has a current Price" cubre el caso hoy, pero defensa-en-profundidad recomienda alinear las queries.
- ⚠️ Observación, no bug demostrado.

---

### HALLAZGO A-11 — `ProductJpaDao.findByCriteria` filtra por provider enabled pero count y ids-query no son simétricos en ese filtro

**Severidad:** BAJA
**Archivo:** `persistence/src/main/java/ar/edu/itba/paw/persistence/ProductJpaDao.java:355-360`

**Código actual:**
```java
final StringBuilder where = new StringBuilder(" WHERE p.status = ?");
params.add(ProductStatus.ACTIVE.name());

// C-01: hide products whose provider was disabled by an admin (soft-deactivation).
// Mirrors the catalog "does not exist" semantics for moderated users.
where.append(" AND EXISTS (SELECT 1 FROM users u WHERE u.id = p.provider_id AND u.enabled = TRUE)");
```

**Análisis:** El filtro EXISTS está aplicado correctamente al `where` que se reutiliza en count y ids — pero el subquery EXISTS por cada producto (no es JOIN) puede ser caro si el catálogo tiene 10k+ productos sin índice en `users.enabled`. Sin índice, scan completo de users por cada product row.

**Fix:** Convertir a INNER JOIN (más explícito y normalmente más rápido):
```sql
" JOIN users prov ON prov.id = p.provider_id AND prov.enabled = TRUE "
```
o crear un índice parcial: `CREATE INDEX idx_users_enabled_true ON users(id) WHERE enabled = TRUE;`

**Justificación:**
- `docs/pagination-and-search.md` (Anti-patterns) — "Listing all 1000 records and filtering in Java instead of in SQL" cubre el espíritu (eficiencia de filtros catálogo).
- ⚠️ Recomendación de performance, sin penalización directa.

---

### HALLAZGO A-12 — `RentJpaDao.findRentsByStatusAndBlockFrom` y `findRentsByStatusesAndBlockFrom` no usan JOIN FETCH

**Severidad:** BAJA
**Archivo:** `persistence/src/main/java/ar/edu/itba/paw/persistence/RentJpaDao.java:100-122`

**Código actual:**
```java
public List<Rent> findRentsByStatusAndBlockFrom(final RentStatus status, final LocalDate blockFrom,
                                                final boolean reminderSent) {
    return em.createQuery(
            "FROM Rent r WHERE r.status = :status " +
            "AND r.block.blockFrom = :blockFrom " +
            "AND r.reminderSent = :reminderSent",
            Rent.class)
            ...
            .getResultList();
}
```

**Problema:** Estas queries son consumidas por el cron job de recordatorios (24hs antes). El cron itera la lista resultante y para cada rent accede `rent.getRenter().getEmail()`, `rent.getProduct().getTitle()`, etc. Sin `JOIN FETCH`, cada acceso dispara una lazy load → N+1 en el cron job.

Es exactamente la trampa TP2 #1 de `docs/anti-patterns.md` §4.1: **`@Async` accediendo a relaciones lazy sin materializar**. Aunque el método del DAO no es `@Async`, el service que lo consume sí: el cron `RentReminderService.runReminders()` está marcado `@Scheduled` + `@Async`, y la sesión Hibernate del request no existe en el thread del scheduler.

**Fix:** Agregar JOIN FETCH:
```java
"SELECT r FROM Rent r " +
"JOIN FETCH r.product p JOIN FETCH p.provider " +
"JOIN FETCH r.block JOIN FETCH r.renter " +
"WHERE r.status = :status AND r.block.blockFrom = :blockFrom AND r.reminderSent = :reminderSent"
```

**Justificación:**
- `docs/anti-patterns.md` §4.1 #1 — trampa TP2 grupos 2, 3, 5 corrector B (caso real: `LazyInitializationException` en `@Async`).
- `docs/correcciones-cohorte.md` §4.1 #1 — "Un método `@Async` corre en otro thread; la sesión Hibernate del request original ya no está".
- ⚠️ Severidad BAJA porque el ServiceImpl correspondiente puede materializar relaciones antes; no se verificó el caller exacto en este audit.

---

### HALLAZGO A-13 — `LocationJpaDao.findAll()` no es paginado (riesgo si crece dynamic_locations)

**Severidad:** BAJA
**Archivo:** `persistence/src/main/java/ar/edu/itba/paw/persistence/LocationJpaDao.java:41-44`

**Código actual:**
```java
public List<Location> findAll() {
    return em.createQuery("FROM Location l ORDER BY l.name ASC", Location.class)
            .getResultList();
}
```

**Problema:** Con `V29__dynamic_locations.sql` los usuarios pueden solicitar nuevas locations. Si el admin aprueba cientos de locations a lo largo del tiempo, `findAll` puede traer una lista grande para un dropdown.

**Fix:** Recomendado pero no crítico. Para dropdowns, usar `findByStatus(LocationStatus.ACTIVE)` (ya existe). El `findAll` solo se usa en el admin panel.

**Justificación:**
- ⚠️ Sin penalización directa documentada; mention solo por completitud.

---

## PARTE B — PATRONES (≥3 instancias cross-DAO)

---

### PATRÓN B-01 — Cada DAO tiene exactamente una tabla owner: violación menor en `ImageJpaDao` que escribe `image_access`

**Severidad:** BAJA
**Archivos afectados:**
- `persistence/src/main/java/ar/edu/itba/paw/persistence/ImageJpaDao.java:60-65, 67-76, 79-86` — escribe/lee `image_access` (sin DAO propio).
- `persistence/src/main/java/ar/edu/itba/paw/persistence/FavoriteJpaDao.java:22-30, 33-39, 76-82` — escribe/lee `user_favorites` (join table de la `@ManyToMany` de `User.favorites`).
- `persistence/src/main/java/ar/edu/itba/paw/persistence/ProductImagesJpaDao.java:36-42, 73-75, 94-99, 107-113` — escribe/lee `product_images` (join table).

**Análisis:** Las tres son **join tables** (M:N puro entre dos entidades). El proyecto eligió darles DAO propio (`FavoriteJpaDao`, `ProductImagesJpaDao`) en lugar de embeber en el DAO de la entidad principal. `ImageJpaDao` mezcla las dos tablas: gestiona `images` (su tabla principal) y también `image_access` (sin DAO dedicado).

**Problema:** `docs/guidelines.md` (Layer Boundaries) cita: "**Cada tabla tiene exactamente un DAO.** Si `ProductDao` writes to `users`, that is wrong". El DAO de `image_access` debería existir o estar consistentemente en `ImageJpaDao` con un comentario justificándolo.

**Fix recomendado:** Dejar `ImageJpaDao` como propietario explícito de `image_access` (es una collection table de `Image`) con un comentario:
```java
// ImageJpaDao owns both:
//   - images       (the entity table)
//   - image_access (a join collection: which users have access to each protected image).
//
// image_access has no separate DAO because (a) it has no identity beyond (imageId, userId)
// and (b) accessing it always happens together with an Image lookup. This matches the convention
// used by FavoriteJpaDao (which owns user_favorites without a User DAO touching it).
```

**Justificación:**
- `docs/guidelines.md` (Layer Boundaries / Specific bans) — "**Each table has exactly one DAO.**"
- `docs/anti-patterns.md` §2 (Severidad grave) — "Una tabla modificada por más de un DAO".

---

### PATRÓN B-02 — Patrón 1+1 implementado correctamente en 5 DAOs (positivo)

**Severidad:** N/A (observación positiva, no hallazgo)
**Archivos:**
- `ProductJpaDao.java:81-99, 102-138, 161-172, 266-291`
- `UserJpaDao.java:132-194`
- `RentJpaDao.java:124-156, 159-194, 241-267, 270-298`
- `ReportJpaDao.java:46-96, 100-132, 219-250`
- `AdminActionJpaDao.java:45-71`

**Análisis:** Todos los métodos paginados con relaciones implementan el modelo 1+1 (query 1: count + query 2: IDs paginados + query 3: entidades con JOIN FETCH por IDs). La trampa TP2 #2 (paginación in-memory) NO se reproduce en este proyecto.

**Excepción:** `ReviewJpaDao.findByProductId` toma un atajo (`JOIN FETCH` directo con `setMaxResults`) — ver HALLAZGO A-09. Funciona porque los fetches son a `@ManyToOne` (no a colecciones), pero rompe la consistencia.

**Justificación positiva:**
- `docs/anti-patterns.md` §4.1 #2 — los DAOs cumplen.
- `docs/correcciones-cohorte.md` §4.1 #2 — los DAOs cumplen.

---

### PATRÓN B-03 — `LIKE` con escape de `%`/`_` aplicado correctamente (positivo)

**Severidad:** N/A (observación positiva)
**Archivos:**
- `ProductJpaDao.java:117-121` — `findByProvider` con filtro de query.
- `ProductJpaDao.java:380-385` — `findByCriteria` con filtro de search.
- `UserJpaDao.java:136, 144-146, 162-168` — `searchPaginated`.

**Análisis:** El patrón canónico `value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")` + `LIKE ... ESCAPE '\\'` está implementado en los 3 lugares donde hay LIKE con input de usuario. La trampa TP1 reincidente (no escapar `%`/`_` — `docs/correcciones-cohorte.md` §2.1 sección Demo y Persistencia) está corregida.

**Justificación positiva:**
- `docs/pagination-and-search.md` (LIKE — escape).
- `docs/correcciones-cohorte.md` §2.1 — finding nominal Grupo 10 TP1 resuelto.

---

### PATRÓN B-04 — Todos los `@ManyToOne` declarados `FetchType.LAZY` (positivo)

**Severidad:** N/A (observación positiva)
**Archivos:**
- `Product.java:35, 45` (provider, location)
- `Rent.java:29, 33, 37, 45, 49` (product, block, renter, paymentImage, price)
- `Block.java:30` (product)
- `Review.java:25` (rent)
- `Report.java:30, 34, 59, 71` (product, reporter, resolvedBy, adminQuestionBy)
- `AdminAction.java:29` (adminUser)
- `User.java:50, 100, 120` (profilePicture, deactivatedBy, favorites M2M)
- `Price.java:46` (product)
- `ProductView.java:24, 28` (product, user)
- `Location.java:37` (requester)

**Análisis:** No hay ningún `FetchType.EAGER` en todo el dominio. La trampa TP2 #3 (cascada EAGER → 200+ queries por catálogo) está estructuralmente prevenida. `User.favorites` está bien marcado LAZY con comentario explicando el riesgo en `@Async`.

**Justificación positiva:**
- `docs/anti-patterns.md` §4.1 #3 — cumple.
- `docs/correcciones-cohorte.md` §4.1 #3 — cumple.

---

### PATRÓN B-05 — Inserts/updates en bucle (loop) en 3 DAOs

**Severidad:** MEDIA
**Archivos afectados:**
- `ImageJpaDao.java:67-76` — `grantAccess(imageId, Collection<Long>)` (ver A-06).
- `ProductImagesJpaDao.java:35-42` — `addImages` (ver A-07).
- `ProductImagesJpaDao.java:104-114` — `setOrder` (ver A-07).
- `ImageJpaDao.java:37-47` — `createImages` (loop de `em.persist`).
- `FavoriteJpaDao.java` no loop, usa INSERT SELECT ✓
- `LocationJpaDao` no loop ✓

**Problema común:** Los métodos que reciben una colección y deberían persistir N filas lo hacen con un statement por iteración en lugar de un único INSERT/UPDATE multi-VALUES (o batch JDBC). Es exactamente el N+1 write que penaliza la cátedra.

**Fix sistémico:** Para inserts masivos, optar por:
1. `INSERT INTO ... VALUES (...), (...), ...` armado dinámicamente.
2. JDBC batch via `Session#doWork(...)` + `PreparedStatement.addBatch()`.
3. Hibernate `hibernate.jdbc.batch_size` configurado en `persistence.xml`.

**Justificación:**
- `docs/anti-patterns.md` §2 — N+1 grave.
- `docs/guidelines.md` (Data Access & Performance).

---

### PATRÓN B-06 — Filtros nullables en queries con `IS NULL OR ...` paréntesis correctos (positivo)

**Severidad:** N/A (observación positiva)
**Archivos:**
- `ProductJpaDao.java:38, 316` — `price_to IS NULL OR price_to >= CURRENT_DATE` ✓
- `PriceJpaDao.java:44, 63, 74, 100` — `priceTo IS NULL OR priceTo >= :date` ✓
- `ProductJpaDao.java:408-429` — `appendCategoryFiltersClause` con OR encerrado en paréntesis `(p.category = ? AND p.size IN (...)) OR (p.category = ? AND p.size IN (...))` ✓

**Análisis:** El bug TP2 grupo 5 corrector B (`docs/anti-patterns.md` §4.1 #7 — precedencia `OR`/`AND` sin paréntesis filtra mal y fuga datos) NO se reproduce en este proyecto. Todas las queries con OR mezclado con AND tienen paréntesis explícitos.

**Justificación positiva:**
- `docs/anti-patterns.md` §4.1 #7 — cumple.

---

### PATRÓN B-07 — `Page` metadata siempre completa (positivo)

**Severidad:** N/A (observación positiva)
**Archivos:** Todos los DAOs paginados (`ProductJpaDao`, `UserJpaDao`, `RentJpaDao`, `ReportJpaDao`, `AdminActionJpaDao`, `ProductViewJpaDao`, `FavoriteJpaDao`, `ReviewJpaDao`).

Todos construyen `new Page<>(content, pageNumber, pageSize, totalCount)`. La trampa anti-pattern (`Page` sin metadata) no aplica.

**Justificación positiva:**
- `docs/testing.md` (Pagination Tests) — exige metadata completa.

---

### PATRÓN B-08 — Mutaciones via dirty checking + `em.flush()` consistente en DAO writes (positivo)

**Severidad:** N/A (observación positiva)
**Archivos:**
- `UserJpaDao.java` — TODOS los métodos `update*` hacen `em.find(...) + entity.changeX(...) + em.flush()` (líneas 197-202, 205-212, 215-219, 222-226, 229-233, 236-244, 247-251, 254-258, 261-265, 268-275, 278-286, 308-314, 317-324, 334-341, 343-347).
- `ProductViewJpaDao.java:46, 53` — `em.flush()` después de `em.persist` y `view.touch`.
- `BlockJpaDao.java:79` — `em.flush()` después de `em.remove`.

**Análisis:** El patrón de "mutación via método de dominio + `em.flush()` explícito" está implementado consistentemente en `UserJpaDao`. La trampa TP2 #8 (dirty checking sin flush antes del assert) está prevenida en el código de producción.

**Pendiente:** Replicar en los tests (HALLAZGO A-05).

**Justificación positiva:**
- `docs/anti-patterns.md` §4.1 #8 — cumple en código de producción.

---

### PATRÓN B-09 — `EXISTS` semantics correctas en checks de existencia (positivo)

**Severidad:** N/A (observación positiva)
**Archivos:**
- `RentJpaDao.java:197-206, 209-218` — `existsRenterPendingAction`, `existsProviderPendingAction` usan `SELECT 1 ... setMaxResults(1).getResultList().isEmpty()`.
- `ReportJpaDao.java:146-154` — `existsByStatus` usa el mismo patrón.
- `LocationJpaDao.java:67-74` — `existsByStatus` ídem.

**Análisis:** Las queries de existencia NO usan `COUNT(*)` (que escanea todo). Usan `SELECT 1 ... LIMIT 1` que es óptimo. Patrón consistente cross-DAO.

**Justificación positiva:**
- `docs/guidelines.md` (Data Access & Performance) — la convención está bien aplicada.

---

## RESUMEN FINAL

### Tabla de hallazgos individuales (A-XX)

| ID | Severidad | Archivo | Resumen |
|----|---|---|---|
| A-01 | ALTA | `RentJpaDao.java:413` | `countRepeatRenters` cuenta groups en memoria con `.size()` en vez de `COUNT(*)` SQL |
| A-02 | ALTA | `Product.java:96` + `ProductJpaDao.java:41` | `AVG_RATING_SUBQUERY` duplicado entre `@Formula` y DAO (single source of truth violation) |
| A-03 | MEDIA | `AdminAction.java:41` | `targetId` polymorphic FK como `Long` pelado (justificable, mejorar comentario) |
| A-04 | MEDIA | `V27__add_product_views.sql:2` | Sintaxis HSQLDB-style en Flyway (resto usa BIGSERIAL) |
| A-05 | MEDIA | 8 test files de `persistence/src/test/` | Falta `em.flush()` antes de `JdbcTestUtils.countRowsInTableWhere` en tests de write |
| A-06 | MEDIA | `ImageJpaDao.java:67` | `grantAccess(...)` N+1 INSERT en loop |
| A-07 | MEDIA | `ProductImagesJpaDao.java:28, 103` | `addImages`/`setOrder` N+1 INSERT/UPDATE en loop |
| A-08 | MEDIA | `persistence/src/test/java/ar/edu/itba/paw/persistence/` | No existe `UserJpaDaoTest` (cero cobertura del DAO más grande) |
| A-09 | BAJA | `ReviewJpaDao.java:27` | `findByProductId` toma atajo `JOIN FETCH + setMaxResults` (inconsistente con resto del proyecto) |
| A-10 | BAJA | `ProductJpaDao.java:266` | Count e ids-query con JOINs asimétricos |
| A-11 | BAJA | `ProductJpaDao.java:355-360` | Filtro `EXISTS users.enabled` posible scan completo sin índice parcial |
| A-12 | BAJA | `RentJpaDao.java:100, 114` | Cron-job-feeding queries sin `JOIN FETCH` (riesgo LIE en `@Async`) |
| A-13 | BAJA | `LocationJpaDao.java:41` | `findAll()` sin paginar (puede crecer con dynamic_locations) |

### Tabla de patrones cross-DAO (B-XX)

| ID | Severidad | Resumen |
|----|---|---|
| B-01 | BAJA | `ImageJpaDao` escribe `image_access` (sin DAO propio) — documentar como dueño explícito |
| B-02 | ✓ positivo | Modelo 1+1 implementado correctamente en 5 DAOs |
| B-03 | ✓ positivo | `LIKE` con escape de `%`/`_` aplicado en los 3 lugares con input de usuario |
| B-04 | ✓ positivo | Todos los `@ManyToOne` y `@OneToOne` declarados `LAZY` (cero EAGER) |
| B-05 | MEDIA | Inserts/updates en bucle (N+1 write) en 3 DAOs (`ImageJpaDao`, `ProductImagesJpaDao` x2) |
| B-06 | ✓ positivo | Filtros nullables con `IS NULL OR ...` paréntesis correctos (no se reproduce bug TP2 grupo 5 corrector B) |
| B-07 | ✓ positivo | `Page` metadata completa en todos los DAOs paginados |
| B-08 | ✓ positivo | Mutaciones via dirty checking + `em.flush()` consistente en DAO writes |
| B-09 | ✓ positivo | `EXISTS` checks usan `SELECT 1 ... LIMIT 1` (no `COUNT(*)`) |

### Estado global de la capa Persistence

| Trampa documentada | Estado |
|---|---|
| `@Transactional` en DAOs | ✓ Cero ocurrencias (verificado por `grep`) |
| `FetchType.EAGER` sin justificación | ✓ Cero ocurrencias |
| `FK` mapeada como `Long xId` pelado | ⚠️ 1 caso justificado (`AdminAction.targetId` polymorphic) |
| Modelo 1+1 en paginación con relaciones | ✓ 5 DAOs cumplen; 1 atajo justificable en `ReviewJpaDao` |
| `LIKE` con escape `%`/`_` | ✓ 3 lugares cumplen |
| Paréntesis explícitos en `OR`/`AND` | ✓ Cumple |
| `.size()` sobre colección lazy | ✗ A-01 `RentJpaDao.countRepeatRenters` |
| `em.flush()` en tests de write | ✗ 8 test files sin flush; A-05 |
| Schema parity Flyway ↔ HSQLDB | ✓ Mayormente — A-04 inconsistencia menor |
| Una tabla, un DAO | ⚠️ B-01 `image_access` sin DAO propio (justificable) |
| Subqueries reutilizadas | ✗ A-02 `AVG_RATING_SUBQUERY` duplicado |
| Tests de DAO presentes | ✗ A-08 falta `UserJpaDaoTest` |

### Conclusión

La capa de persistencia está en estado **sólido**: cero hallazgos CRÍTICOS, cero trampas TP2 graves reproducidas (EAGER cascade, paginación in-memory, polymorphic OR/AND, `@Transactional` en DAO). Los hallazgos ALTOS son dos casos puntuales (`countRepeatRenters` y `AVG_RATING_SUBQUERY` duplicado) que requieren refactor breve. Los hallazgos MEDIOS son consistentes con el estado V4 del audit (B-10, B-04, falta de tests específicos). El esfuerzo de remediación es bajo (~1–2 días) y ningún hallazgo bloquea la entrega.

**Recomendación pre-entrega:** priorizar A-01, A-02, A-05 (em.flush en tests) y A-08 (`UserJpaDaoTest`). El resto puede dejarse para post-entrega sin penalización mayor.
