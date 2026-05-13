# Plan: Migración RentJdbcDao → RentJpaDao

> Rama de trabajo: `hibernate`  
> Fecha: 2026-05-13

---

## Contexto

`RentJdbcDao` es el último DAO de dominio principal que sigue usando `JdbcTemplate`. Ya están migrados `Block`, `Product`, `Price`, `Favorite`. La migración usa `EntityManager` con el patrón **1+1 queries** para paginación (ids nativos + JPQL por IDs), conforme a `docs/hibernate-migration.md`.

La principal complejidad es que `Rent` actualmente:
- tiene TANTO `Long productId` COMO `Product product` (IDs redundantes con objetos)
- tiene TANTO `Long blockId` COMO `Block block`
- carga imágenes y precios en batch dentro del mismo DAO (acoplamiento innecesario con JPA)

---

## Paso 1 — Anotar `Rent` como `@Entity`

Archivo: `models/src/main/java/ar/edu/itba/paw/models/Rent.java`

### Cambios en campos

| Campo actual | Cambio |
|---|---|
| `final Long id` | → `@Id @GeneratedValue(strategy=IDENTITY) Long id` (quitar `final`) |
| `final Long productId` + `final Product product` | → `@ManyToOne(fetch=LAZY, optional=false) @JoinColumn(name="product_id") Product product`; eliminar campo `productId` |
| `final Long blockId` + `final Block block` | → `@ManyToOne(fetch=LAZY, optional=false) @JoinColumn(name="block_id") Block block`; eliminar campo `blockId` |
| `final Long renterId` | → `@ManyToOne(fetch=LAZY, optional=false) @JoinColumn(name="renter_id") User renter`; eliminar campo `renterId` |
| `final RentStatus status` | → `@Enumerated(EnumType.STRING) @Column(nullable=false, length=40) RentStatus status` |
| `final Long paymentImageId` | → `@Column(name="payment_image_id") Long paymentImageId` (Image no es @Entity; nullable) |
| `final Long priceId` | → `@ManyToOne(fetch=LAZY, optional=true) @JoinColumn(name="price_id") Price price`; eliminar `getPriceId()` (sin callers externos) |
| `final boolean reminderSent` | → `@Column(name="reminder_sent", nullable=false) boolean reminderSent` |
| `final BigDecimal totalPrice` | → `@Column(name="total_price", nullable=false, precision=12, scale=2) BigDecimal totalPrice` |
| `final Currency currency` | → `@Enumerated(EnumType.STRING) @Column(nullable=false, length=3) Currency currency` |

### Cambios en constructores y getters

- Añadir `protected Rent() {}` (requerido por Hibernate).
- Añadir constructor de creación (para `RentJpaDao.createRent`):
  ```java
  public Rent(Product product, Block block, User renter,
              BigDecimal totalPrice, Currency currency) {
      this.product      = product;
      this.block        = block;
      this.renter       = renter;
      this.status       = RentStatus.PENDING;
      this.reminderSent = false;
      this.totalPrice   = totalPrice;
      this.currency     = currency;
  }
  ```
- **Eliminar** `getProductId()`, `getBlockId()`, `getRenterId()`, `getPriceId()`. En JPA los IDs son detalles de implementación — los callers deben navegar el objeto.
- **Agregar** `getRenter()` (getter para el campo `renter`). `getProduct()`, `getBlock()` y `getPrice()` ya existían.
- Eliminar los constructores que recibían `Long productId`, `Long blockId`, `Long renterId` como parámetros separados (ya no existen esos campos).

### Callers a actualizar

| Archivo | Línea(s) | Cambio |
|---|---|---|
| `ReviewServiceImpl` | 79, 90, 91 | `rent.getRenterId()` → `rent.getRenter().getId()`; `rent.getProductId()` → `rent.getProduct().getId()` |
| `RentServiceImpl` | 186, 197, 248, 254 | `r.getRenterId()` → `r.getRenter().getId()` |
| `RentServiceImpl` | 477 | `userService.findById(rent.getRenterId())` → `rent.getRenter()` (ya es el objeto) |
| `RentRequestController` | 153 | `rent.getRenterId()` → `rent.getRenter().getId()` |
| `ProductController` | 95 | `loggedUser.getId()` → `loggedUser` (nueva firma del service toma `User`) |
| `RentAccessHandler` | 61, 93 | `rent.getRenterId()` → `rent.getRenter().getId()` |

> `getPaymentImageId()` **no cambia** — `paymentImageId` se queda como `Long` porque `Image` no es `@Entity`.

---

## Paso 2 — Crear `RentJpaDao`

Archivo nuevo: `persistence/src/main/java/ar/edu/itba/paw/persistence/RentJpaDao.java`

```java
@Repository
public class RentJpaDao implements RentDao {
    @PersistenceContext
    private EntityManager em;
    // ...
}
```

### Mapeo de cada método de `RentDao`

#### `createRent(product, block, renter, totalPrice, currency)`

**`RentService.createRent`** cambia su firma para recibir `User renter` en lugar de `Long renterId`.
El `productId` sigue siendo `Long` porque el controller solo tiene el ID del path variable — cargar el `Product` en el controller violaría la separación de capas:
```java
// RentService (interfaz):
Rent createRent(LocalDate startDate, LocalDate endDate, Long productId, User renter);
```

**`ProductController`** pasa `loggedUser` directamente en lugar de extraer `.getId()`:
```java
rentService.createRent(rentForm.getStartDate(), rentForm.getEndDate(), id, loggedUser);
```

**`RentDao.createRent`** cambia para recibir los tres objetos (el `Product` lo carga el service internamente):
```java
// RentDao (interfaz):
Rent createRent(Product product, Block block, User renter,
                BigDecimal totalPrice, Currency currency);
```

**`RentJpaDao`**:
```java
final Rent rent = new Rent(product, block, renter, totalPrice, currency);
em.persist(rent);
return rent;
```

**`RentServiceImpl.createRent`** carga el `Product` internamente y construye el `Block`, luego delega al DAO:
```java
public Rent createRent(LocalDate startDate, LocalDate endDate, Long productId, User renter) {
    final List<PriceSegment> segments = computeSegments(productId, startDate, endDate);
    // ... cálculo de total y currency ...
    final Product product = productService.getProductById(productId);
    final Block   block   = blockService.createBlock(startDate, endDate, productId);
    final Rent created = rentDao.createRent(product, block, renter, total, currency);
    // ...
}
```

---

#### `hasConflictingRent(productId, startDate, endDate)` — JPQL
```java
return em.createQuery(
    "SELECT COUNT(r) FROM Rent r " +
    "WHERE r.product.id = :productId " +
    "AND r.status NOT IN :excluded " +
    "AND r.block.blockFrom <= :endDate " +
    "AND r.block.blockTo >= :startDate",
    Long.class)
    .setParameter("productId", productId)
    .setParameter("excluded", List.of(RentStatus.CANCELLED, RentStatus.PAYMENT_CANCELLED))
    .setParameter("endDate", endDate)
    .setParameter("startDate", startDate)
    .getSingleResult() > 0;
```
Hibernate genera el JOIN a `blocks` automáticamente al navegar `r.block`.

---

#### `findById(id)` — `em.find`
```java
return Optional.ofNullable(em.find(Rent.class, id));
```
`Product` y `Block` son LAZY; el filtro OEMIV mantiene la sesión abierta para el request.

---

#### `updateStatus(rentId, status)` — JPQL UPDATE
```java
em.createQuery("UPDATE Rent r SET r.status = :status WHERE r.id = :id")
  .setParameter("status", status)
  .setParameter("id", rentId)
  .executeUpdate();
```

---

#### `updatePaymentImageId(rentId, imageId)` — JPQL UPDATE
```java
em.createQuery("UPDATE Rent r SET r.paymentImageId = :imageId WHERE r.id = :id")
  .setParameter("imageId", imageId)
  .setParameter("id", rentId)
  .executeUpdate();
```

---

#### `markReminderSent(rentId)` — JPQL UPDATE
```java
em.createQuery("UPDATE Rent r SET r.reminderSent = TRUE WHERE r.id = :id")
  .setParameter("id", rentId)
  .executeUpdate();
```

---

#### `findRentsByStatusAndBlockFrom(status, blockFrom, reminderSent)` — JPQL
```java
return em.createQuery(
    "FROM Rent r WHERE r.status = :status " +
    "AND r.block.blockFrom = :blockFrom " +
    "AND r.reminderSent = :reminderSent",
    Rent.class)
    .setParameter("status", status)
    .setParameter("blockFrom", blockFrom)
    .setParameter("reminderSent", reminderSent)
    .getResultList();
```
`r.block.blockFrom` navega la relación LAZY en JPQL (genera un JOIN automático).

---

#### `findRentsByStatusesAndBlockFrom(statuses, blockFrom)` — JPQL con IN
```java
return em.createQuery(
    "FROM Rent r WHERE r.status IN :statuses AND r.block.blockFrom = :blockFrom",
    Rent.class)
    .setParameter("statuses", statuses)
    .setParameter("blockFrom", blockFrom)
    .getResultList();
```

---

#### `getRentsAsRenter` / `getRentsAsProvider` — patrón 1+1

**Query 1 — COUNT (JPQL):**
```java
// Renter:
em.createQuery(
    "SELECT COUNT(r) FROM Rent r WHERE r.renter.id = :userId" + statusClause,
    Long.class).setParameter("userId", renterId)...

// Provider:
em.createQuery(
    "SELECT COUNT(r) FROM Rent r WHERE r.product.providerId = :userId" + statusClause,
    Long.class).setParameter("userId", providerId)...
```

**Query 2 — IDs paginados (nativa — necesita LIMIT/OFFSET):**
```sql
SELECT r.id FROM rents r [JOIN products p ON p.id = r.product_id]
WHERE r.renter_id = :userId [AND r.status IN (...)]
ORDER BY r.id DESC
```
`.setFirstResult((pageNumber - 1) * pageSize).setMaxResults(pageSize)`  
Resultado: `List<Number>` → convertir con `.map(Number::longValue)`.

**Query 3 — entidades por IDs (JPQL):**
```java
em.createQuery("FROM Rent r WHERE r.id IN :ids ORDER BY r.id DESC", Rent.class)
  .setParameter("ids", ids)
  .getResultList();
```

Helper privado `fetchByIds(List<Long> ids)` reutilizable por todos los métodos de paginación.

---

#### `countByStatusForRenter` / `countByStatusForProvider` — JPQL GROUP BY

```java
// Renter:
em.createQuery(
    "SELECT r.status, COUNT(r) FROM Rent r WHERE r.renter.id = :renterId GROUP BY r.status",
    Object[].class)
    .setParameter("renterId", renterId)
    .getResultList();

// Provider:
em.createQuery(
    "SELECT r.status, COUNT(r) FROM Rent r WHERE r.product.providerId = :providerId GROUP BY r.status",
    Object[].class)
    .setParameter("providerId", providerId)
    .getResultList();
```
Mapear el `Object[]` — `(RentStatus) row[0]`, `(Long) row[1]` — a `Map<RentStatus, Long>`.

---

#### `findDashboardRentsAsRenter` / `findDashboardRentsAsProvider` — 1+1 con filtro de categoría

La lógica de `buildCategoryClause` del JDBC DAO se replica construyendo un IN-clause de statuses:
```java
final List<RentStatus> statuses = RentStatus.valuesForDashboardCategory(category);
```

Las queries son equivalentes a `getRentsAsRenter/Provider` pero con `r.status IN (:statuses)` en lugar del `statusFilter` genérico.

---

#### `countDashboardCategoriesForRenter` / `countDashboardCategoriesForProvider` — JPQL con CASE WHEN

```java
em.createQuery(
    "SELECT " +
    "  SUM(CASE WHEN r.status IN :active   THEN 1 ELSE 0 END), " +
    "  SUM(CASE WHEN r.status IN :finished THEN 1 ELSE 0 END), " +
    "  SUM(CASE WHEN r.status IN :expired  THEN 1 ELSE 0 END), " +
    "  SUM(CASE WHEN r.status IN :rejected THEN 1 ELSE 0 END) " +
    "FROM Rent r WHERE r.renter.id = :renterId",
    Object[].class)
    .setParameter("active",   valuesForDashboardCategory(ACTIVE))
    .setParameter("finished", valuesForDashboardCategory(FINISHED))
    // ...
```
Mapear el `Object[]` a `Map<RentDashboardCategory, Long>`.

---

### Notas de implementación

- `Product.images` y `Product.prices` son `@Transient`: el `RentJpaDao` no los carga. Con LAZY + OEMIV, el service puede accederlos dentro de la transacción o en la vista. Esto es coherente con `ProductJpaDao.findById` que tampoco carga imágenes. **No replicar la batch-load de imágenes** del JDBC DAO — eso pertenece al service si lo necesita.
- Para `statusFilter` nullable/vacío en `getRentsAsRenter/Provider`: si es null o vacío, omitir la cláusula IN (misma lógica que el JDBC DAO).
- `List<Number>` en queries nativas → convertir con `stream().map(Number::longValue)` antes de pasarlos a JPQL.

---

## Paso 3 — Deshabilitar `RentJdbcDao`

Quitar `@Repository` de `RentJdbcDao`. Spring dejará de detectarlo como bean candidato para `RentDao`. **No borrar el archivo** — queda como documentación histórica (ver convenio de las migraciones anteriores).

---

## Paso 4 — Actualizar `BlockJpaDao.getBlocksByProductId`

Ahora que `Rent` es `@Entity`, la native query puede reemplazarse por JPQL:

```java
return em.createQuery(
    "SELECT r.block FROM Rent r " +
    "WHERE r.block.productId = :productId " +
    "AND r.status IN :statuses",
    Block.class)
    .setParameter("productId", productId)
    .setParameter("statuses", List.of(PENDING, APPROVED, PAYMENT_PENDING, PAYMENT_ACCEPTED))
    .getResultList();
```
Eliminar el comentario que explicaba por qué se usaba native query.

---

## Paso 5 — Renombrar test: `RentJdbcDaoTest` → `RentJpaDaoTest`

Archivo: `persistence/src/test/java/ar/edu/itba/paw/persistence/RentJpaDaoTest.java`

- El test sigue inyectando `RentDao` (la interfaz) — el bean resuelto por Spring pasará a ser `RentJpaDao`.
- **No cambiar los test cases** — el comportamiento observable es el mismo.
- Ajustar el nombre de la clase y eliminar referencias en el nombre a "Jdbc".

---

## Checklist de implementación

- [ ] `Rent.java`: añadir `@Entity @Table(name="rents")`, quitar `final`, añadir `protected Rent()`, colapsar todos los pares `id+objeto` → `@ManyToOne`; eliminar `getProductId()`, `getBlockId()`, `getRenterId()`, `getPriceId()`; agregar `getRenter()`.
- [ ] Actualizar callers de los getters eliminados: `ReviewServiceImpl`, `RentServiceImpl`, `RentRequestController`, `RentAccessHandler` (ver tabla en Paso 1).
- [ ] Actualizar `RentServiceImpl.createRent` para nueva firma (`User renter`) y cargar `Product` internamente antes de llamar al DAO (ver Paso 2).
- [ ] Compilar `models` + `services` + `webapp` — sin referencias a constructores o getters eliminados.
- [ ] Verificar `hibernate.hbm2ddl.auto=validate` no falla contra `schema.sql` (HSQLDB) con la nueva entidad.
- [ ] Actualizar la firma de `RentService.createRent` para recibir `User renter` en lugar de `Long renterId`.
- [ ] Actualizar la firma de `RentDao.createRent` para recibir `Product`, `Block`, `User` en lugar de IDs.
- [ ] `ProductController.rentProduct`: pasar `loggedUser` en lugar de `loggedUser.getId()`.
- [ ] Crear `RentJpaDao.java` con todos los métodos de `RentDao`.
- [ ] Quitar `@Repository` de `RentJdbcDao`.
- [ ] Actualizar `BlockJpaDao.getBlocksByProductId` con JPQL.
- [ ] Renombrar `RentJdbcDaoTest` → `RentJpaDaoTest`.
- [ ] `mvn test -pl persistence` — todos los tests pasan.
- [ ] `mvn test -pl services` — todos los tests pasan.
- [ ] Smoke test manual: crear reserva, aprobar, ver dashboard renter y provider.

---

## Desviaciones esperadas respecto al JDBC DAO

| Aspecto | JDBC DAO | JPA DAO |
|---|---|---|
| Batch-load de imágenes de producto | Sí, en cada `queryRents` | No — `Product.images` es `@Transient`; se carga por service si se necesita |
| Batch-load de precios del producto | Sí, via `PriceJdbcDao.PRICE_ROW_MAPPER` | No — `Product.prices` es `@Transient`; ídem |
| `productId` como campo | Sí | No — `@ManyToOne Product product`; getter `getProductId()` eliminado, callers usan `rent.getProduct().getId()` |
| `blockId` como campo | Sí | No — `@ManyToOne Block block`; getter `getBlockId()` eliminado, sin callers externos |
| `renterId` como campo | Sí | No — `@ManyToOne User renter`; getter `getRenterId()` eliminado, callers usan `rent.getRenter().getId()` |
| `priceId` como campo | Sí | No — `@ManyToOne(optional=true) Price price`; getter `getPriceId()` eliminado, sin callers externos |
| Queries de paginación | SQL dinámico con `buildStatusClause` | Native SQL para IDs + JPQL para entidades |
