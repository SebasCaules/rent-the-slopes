# Plan: Block.java — Long productId → Product product

## Context

La migración JPA/Hibernate está en curso. `Block` ya es una `@Entity` pero conserva `Long productId` como FK cruda en lugar de un `@ManyToOne Product product`. Esto viola la regla de la `hibernate-migration.md`: *"En JPA el mundo es de objetos. Los IDs son un detalle de implementación de la BD."*

El objetivo es completar el mapeo de `Block → Product` de forma consistente en todas las capas.

---

## Archivos a modificar

### 1. `models/src/main/java/ar/edu/itba/paw/models/Block.java`

- Eliminar `@Column(name = "product_id") private Long productId`.
- Agregar:
  ```java
  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "product_id", nullable = false)
  private Product product;
  ```
- Constructor público: cambiar `Long productId` → `Product product`.
- Eliminar `getProductId()`, agregar `getProduct()`.
- Actualizar `toString()` para usar `product.getId()`.
- El constructor sin argumentos (package-private para Hibernate) no cambia.

### 2. `persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/BlockDao.java`

- `createBlock(LocalDate, LocalDate, Long productId)` → `createBlock(LocalDate, LocalDate, Product product)`.
- `getBlocksByProductId(Long productId)` **no cambia** (es un filtro de lectura; los IDs son válidos en parámetros de query).
- Agregar `import ar.edu.itba.paw.models.Product;`.

### 3. `persistence/src/main/java/ar/edu/itba/paw/persistence/BlockJpaDao.java`

- `createBlock`: recibe `Product product`, pasa directamente al constructor `new Block(null, blockFrom, blockTo, product)`. No necesita `em.getReference` porque el servicio ya cargó el objeto.
- JPQL en `getBlocksByProductId`: `r.block.productId` → `r.block.product.id`.
- Agregar `import ar.edu.itba.paw.models.Product;`.

### 4. `service-contracts/src/main/java/ar/edu/itba/paw/services/BlockService.java`

- `createBlock(LocalDate, LocalDate, Long productId)` → `createBlock(LocalDate, LocalDate, Product product)`.
- `getBlocksByProductId` y `getBlockedDateRanges` **no cambian** (los callers siguen teniendo el Long productId).
- Agregar `import ar.edu.itba.paw.models.Product;`.

### 5. `services/src/main/java/ar/edu/itba/paw/services/BlockServiceImpl.java`

- `createBlock`: recibe `Product product`, pasa al DAO.
- Logger: cambiar `productId` → `product.getId()` en el `LOGGER.info`.

### 6. `services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java`

- Línea 101 actual: `blockService.createBlock(startDate, endDate, productId)`.
- La línea 100 ya carga `final Product product = productService.getProductById(productId)`, así que solo cambiar a: `blockService.createBlock(startDate, endDate, product)`.
- Cambio mínimo, sin nueva lógica.

---

## Tests a modificar

### 7. `persistence/src/test/java/ar/edu/itba/paw/persistence/BlockJpaDaoTest.java`

- Inyectar `@PersistenceContext EntityManager em` en el test.
- En `testCreateBlockReturnsBlock` (Arrange): obtener el Product como proxy sin SELECT:
  ```java
  final Product product = em.getReference(Product.class, POPULATOR_PRODUCT_ID);
  ```
  `em.getReference` crea un proxy con el ID sin ejecutar ninguna query. El test no depende de `ProductDao` y sigue siendo unitario respecto a `BlockDao`.
- Exercise: `blockDao.createBlock(blockFrom, blockTo, product)`.
- Assert: eliminar `assertEquals(productId, result.getProductId())` y verificar el estado persistido con **todas** las columnas escritas por el método — id, product_id, block_from y block_to:
  ```java
  Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, BLOCKS_TABLE,
          "id = " + result.getId()
                  + " AND product_id = " + POPULATOR_PRODUCT_ID
                  + " AND block_from = " + sqlDate(blockFrom)
                  + " AND block_to = " + sqlDate(blockTo)));
  ```
- En `testFindByIdWhenExistsReturnsBlock`: cambiar `result.get().getProductId()` → `result.get().getProduct().getId()`. Acceder a `.getId()` sobre un proxy Hibernate **no dispara** un SELECT (el ID está en el proxy), así que sigue siendo seguro dentro de la transacción.

### 8. `persistence/src/test/java/ar/edu/itba/paw/persistence/BlockJdbcDaoTest.java`

- Mismos cambios que `BlockJpaDaoTest` (ambos inyectan `BlockDao` que resuelve a `BlockJpaDao` en el contexto de test).

### 9. `services/src/test/java/ar/edu/itba/paw/services/BlockServiceImplTest.java`

Todos los `new Block(id, from, to, productId)` cambian a `new Block(id, from, to, product)`.

Patrón para cada test:
```java
// En Arrange, crear un mock de Product:
final Product product = Mockito.mock(Product.class);
Mockito.when(product.getId()).thenReturn(42L);  // solo si el servicio llama product.getId() (ej. LOGGER)

final Block expected = new Block(100L, from, to, product);
Mockito.when(blockDao.createBlock(from, to, product)).thenReturn(expected);
```

En assertions, cambiar `result.getProductId()` → `result.getProduct().getId()`.

Para los tests que no llaman a `createBlock` (findById, getBlocksByProductId), solo actualizar los constructores de `Block` usados en Arrange.

### 10. `services/src/test/java/ar/edu/itba/paw/services/ReviewServiceImplTest.java`

Tres constructores de `Block` con `Long` como 4to arg (líneas 123, 147, 190). Reemplazar cada `10L` por un `Mockito.mock(Product.class)` apropiado.

### 11. `services/src/test/java/ar/edu/itba/paw/services/RentServiceImplTest.java`

Un constructor `new Block(2L, startDate, endDate, 1L)` (línea 112). Reemplazar por `Mockito.mock(Product.class)`.

---

## Lo que NO cambia

- `schema.sql` / `populator.sql` — la columna `product_id BIGINT NOT NULL` en la BD no cambia.
- Migraciones Flyway — sin DDL nuevo.
- `BlockedDateRange` — no menciona productId.
- `BlockServiceImpl.getBlockedDateRanges` — sigue usando `b.getBlockFrom()` / `b.getBlockTo()`.
- `BlockDao.getBlocksByProductId(Long productId)` — firma correcta para método de lectura con filtro.

---

## Verificación

```bash
# Compilar todo
mvn clean package -DskipTests

# Correr tests de persistencia (BlockJpaDaoTest)
mvn test -pl persistence -Dtest=BlockJpaDaoTest

# Correr tests de servicios afectados
mvn test -pl services -Dtest=BlockServiceImplTest,ReviewServiceImplTest,RentServiceImplTest

# Suite completa
mvn test
```
