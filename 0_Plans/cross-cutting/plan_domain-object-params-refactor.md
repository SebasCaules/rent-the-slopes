# Plan: Refactor — Domain Objects as Parameters (no raw `Long` IDs)

**Tipo:** Refactor  
**Tópico:** cross-cutting  
**Estado:** en progreso

---

## Decisión de diseño

Los métodos de DAOs, servicios y constructores de entidades deben recibir **objetos de dominio** en lugar de identificadores primitivos (`Long id`) cuando se hace referencia a una foreign key.

### Motivación

- El modelo ya está en JPA: las relaciones son `@ManyToOne` / `@OneToMany` entre entidades, no columnas de ID sueltas.
- Pasar el objeto entero es type-safe, expresivo y elimina la ambigüedad de qué `Long` corresponde a qué entidad.
- Alinea la capa de servicio con el modelo orientado a objetos: el servicio no debería conocer IDs internos si ya tiene la referencia.

### Antes vs. después — ejemplos

```java
// ANTES
Page<Product> findByProvider(Long providerId, int pageNumber, int pageSize);
Block createBlock(LocalDate from, LocalDate to, Long productId);
new Block(from, to, productId);

// DESPUÉS
Page<Product> findByProvider(User provider, int pageNumber, int pageSize);
Block createBlock(LocalDate from, LocalDate to, Product product);
new Block(from, to, product);
```

La regla aplica a **todos** los DAOs y servicios del proyecto. Los IDs solo se usan internamente en las queries JPQL/SQL dentro del DAO.

---

## Convención para DAOs (interfaces + implementaciones)

1. **Interfaces** (`persistence-contracts`): reemplazar cada `Long xyzId` de FK por el objeto de dominio correspondiente (`User`, `Product`, `Rent`, `Image`, etc.).
2. **Implementaciones JPA**: extraer el ID con `entity.getId()` dentro de la query cuando sea necesario.

```java
// Interface — persistence-contracts
Page<Rent> findByRenter(User renter, int pageNumber, int pageSize);

// Implementación — persistence
@Override
public Page<Rent> findByRenter(final User renter, final int pageNumber, final int pageSize) {
    final List<Rent> results = em.createQuery(
            "SELECT r FROM Rent r WHERE r.renter.id = :renterId ORDER BY r.id DESC", Rent.class)
        .setParameter("renterId", renter.getId())
        .setFirstResult((pageNumber - 1) * pageSize)
        .setMaxResults(pageSize)
        .getResultList();
    // ...
}
```

---

## Convención para constructores de entidades

Los constructores de entidades JPA deben recibir objetos, no IDs. El ID propio de la entidad **nunca** se pasa al constructor (lo genera la BD tras `persist()`).

```java
// ANTES
public Block(LocalDate blockFrom, LocalDate blockTo, Long productId) { ... }

// DESPUÉS
public Block(LocalDate blockFrom, LocalDate blockTo, Product product) {
    this.blockFrom = blockFrom;
    this.blockTo = blockTo;
    this.product = product;
}
```

---

## Convención para servicios

Los métodos públicos del servicio reciben el objeto completo cuando ya está disponible en el caller (controller o test). Si el caller solo tiene el ID (p. ej., un `@PathVariable`), el controller resuelve primero el objeto mediante el servicio correspondiente y luego lo pasa.

```java
// ANTES — servicio recibe ID
Block createBlock(LocalDate from, LocalDate to, Long productId);

// DESPUÉS — servicio recibe objeto
Block createBlock(LocalDate from, LocalDate to, Product product);
```

Si el servicio necesita acceder a datos del objeto para logs u otras operaciones, simplemente los llama sobre el parámetro recibido — no vuelve a hacer un `findById`.

---

## Convención para tests de DAO (`XxxJpaDaoTest`)

Usar `em.getReference(...)` para obtener la instancia de la entidad de dominio a partir de un ID del `populator.sql`. No hacer `dao.findById(...)` en la sección `Arrange` (violación de unit-test boundaries).

```java
@Autowired
private EntityManager em;

@Test
void testCreateBlockWhenValidReturnsBlock() {
    // 1. Arrange
    final LocalDate blockFrom = LocalDate.of(2030, 1, 1);
    final LocalDate blockTo   = LocalDate.of(2030, 1, 5);
    final Product product = em.getReference(Product.class, POPULATOR_PRODUCT_ID);

    // 2. Exercise
    final Block result = blockDao.createBlock(blockFrom, blockTo, product);

    // 3. Assert
    Assertions.assertNotNull(result.getId());
    JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, BLOCKS_TABLE,
        "product_id = " + POPULATOR_PRODUCT_ID +
        " AND block_from = '" + blockFrom + "'" +
        " AND block_to = '"   + blockTo   + "'");
}
```

### Reglas

- `em.getReference(Entity.class, id)` devuelve un proxy válido sin disparar un SELECT. Es la forma correcta de obtener una referencia de FK sin violar el boundary del test.
- El ID pasado a `getReference` **debe** existir en `populator.sql`.
- No usar `em.find(...)` si solo necesitás la referencia para pasarla como FK (eso sí dispara SELECT).

---

## Convención para tests de servicio (`XxxServiceImplTest`)

Usar `Mockito.mock(Entity.class)` para las entidades de dominio. Solo stubbear los métodos que el service realmente invoca.

```java
// 1. Arrange
final Product product = Mockito.mock(Product.class);
// Solo stubbear si el servicio llama a product.getId() (p.ej. en un log)
Mockito.when(product.getId()).thenReturn(10L);

final Block expected = Mockito.mock(Block.class);
Mockito.when(blockDao.createBlock(blockFrom, blockTo, product)).thenReturn(expected);

// 2. Exercise
final Block result = blockService.createBlock(blockFrom, blockTo, product);

// 3. Assert
Assertions.assertEquals(expected, result);
```

### Reglas

- **Solo stubbear los métodos que el service usa.** Si `createBlock` no llama a `product.getTitle()`, no stubbear `getTitle()`. Los stubs innecesarios fallan en modo `STRICT_STUBS` de Mockito.
- Si el service llama a `product.getId()` (por ejemplo, en un `LOGGER.info`), sí stubbear: `Mockito.when(product.getId()).thenReturn(10L)`.
- Si el service **no** accede a ningún método del objeto (lo pasa directamente al DAO), no hace falta stubbear nada del mock — solo crearlo.
- Nunca instanciar la entidad con `new Product(...)` en tests de servicio. Usar `Mockito.mock(...)`.

---

## Alcance del refactor

Afecta todas las capas en este orden recomendado de modificación:

| Capa | Qué cambia |
|---|---|
| `models` | Constructores de entidades: `Long xyzId` → objeto de dominio |
| `persistence-contracts` | Firmas de interfaces DAO |
| `persistence` | Implementaciones JPA (extraer `.getId()` dentro del DAO cuando la query lo requiera) |
| `service-contracts` | Firmas de interfaces de servicio |
| `services` | Implementaciones de servicio |
| `webapp` | Controllers que llamaban pasando IDs (ahora pasan objetos resueltos previamente) |
| `persistence/test` | Tests de DAO: `Long id` → `em.getReference(...)` |
| `services/test` | Tests de servicio: parámetros Long → `Mockito.mock(Entity.class)` |

---

## Notas de implementación

- En los tests de servicio, si un argumento era antes `Long productId` y ahora es `Product product`, el mock matcher de Mockito también debe cambiar:  
  `Mockito.when(dao.method(Mockito.anyLong(), ...))` → `Mockito.when(dao.method(Mockito.any(Product.class), ...))`  
  o usar la instancia concreta del mock si se necesita el mismo objeto.

- Los controllers que reciben `@PathVariable Long productId` deben resolver el objeto antes de llamar al servicio:

```java
// Controller
final Product product = productService.findById(productId)
        .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + productId));
blockService.createBlock(from, to, product);
```

- La validación de ownership en servicios (`findOwnedByX`) puede ahora recibir el objeto `User` directamente en lugar del `Long userId`, simplificando la firma.
