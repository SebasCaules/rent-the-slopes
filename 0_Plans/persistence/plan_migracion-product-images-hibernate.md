---
title: Migración ProductImagesJdbcDao → ProductImagesJpaDao (Hibernate)
created: 2026-05-29
updated: 2026-05-29
status: PLAN — todavía no aplicado
scope: join table product_images con columna position + DAO JPA + ownership único + tests ya existentes
relacionado: [[plan_migracion-favorite-hibernate]]
---

# Migración ProductImagesJdbcDao → ProductImagesJpaDao

Migración del DAO de imágenes de producto a JPA usando Hibernate como proveedor.
La infraestructura JPA (EMF, JpaTransactionManager, `hbm2ddl=validate`, dependencias) ya está configurada.

---

## 1. Estado actual

| Pieza | Estado |
|---|---|
| Tabla `product_images` | `(product_id BIGINT, image_id BIGINT, position INTEGER NOT NULL)` — PK compuesta, FKs con `ON DELETE CASCADE`, `CHECK (position > 0)`. |
| `Image` (modelo) | Ya es `@Entity @Table(name = "images")`. Campos: `Long id`, `byte[] bytes`, `boolean isProtected`. Constructor `protected Image()` presente. |
| `ProductImageDao` (interface) | 6 métodos: `addImages`, `findByProductId`, `getImageIdsByProductId`, `findByProductIds`, `removeFromProduct`, `setOrder`. |
| `ProductImagesJdbcDao` | `JdbcTemplate` puro. Tiene `@Repository`. |
| `Product.images` (modelo) | Hoy tiene `@ManyToMany @JoinTable(name = "product_images") @OrderColumn(name = "position")`. Esto debe cambiar: si el DAO gestiona `product_images`, Hibernate no debe mapear la misma tabla desde `Product`. |
| `ProductImagesJpaDaoTest` | Clase ya creada con 14 tests contra HSQLDB. **El test espera la versión JPA del bean**, pero requiere ajustes de `em.flush()` en writes. |
| `populator.sql` | Product 1 → images 1, 2, 3 (posiciones 1, 2, 3). Images 4 libre. Products 2, 3, 4, 28 sin imágenes. |

---

## 2. Decisión de diseño: `ProductImagesJpaDao` es el único owner de `product_images`

La tabla `product_images` **no** se mapea como entidad JPA ni como relación persistente dentro de `Product`.

Motivo: debe haber un solo owner de la tabla. Si `Product.images` conserva el mapping:

```java
@ManyToMany
@JoinTable(name = "product_images", ...)
@OrderColumn(name = "position")
@ListIndexBase(1)
private List<Image> images;
```

Hibernate interpreta que la colección `Product.images` es persistente y que puede leer/escribir `product_images` para mantener la lista sincronizada. Pero este plan también crea `ProductImagesJpaDao`, que escribe la misma tabla manualmente con native SQL (`INSERT`, `DELETE`, `UPDATE position`). Eso deja dos owners para la misma tabla y la misma columna `position`.

Riesgos concretos de dejar ambos:

- Si el DAO borra una imagen y quedan huecos en `position`, Hibernate puede interpretar mal la lista ordenada por `@OrderColumn`.
- Si un `Product` managed ya cargó `images`, y luego el DAO modifica `product_images` en la misma transacción, la colección de Hibernate puede quedar stale.
- Si alguien modifica `product.getImages()` en el futuro, Hibernate puede escribir en `product_images` por fuera del DAO.
- El ownership queda ambiguo: no queda claro si las imágenes se actualizan desde `Product.images` o desde `ProductImageDao`.

Decisión: `ProductImagesJpaDao` es el único owner de `product_images`.

Cambios en `Product`:

- Quitar `@ManyToMany`.
- Quitar `@JoinTable`.
- Quitar `@OrderColumn`.
- Quitar `@ListIndexBase`.
- Quitar imports asociados si quedan sin uso.
- Marcar `images` como `@Transient`.

Después de este cambio, `Product.images` queda como dato hidratado explícitamente por servicios/DAOs, no como relación persistente manejada por Hibernate.

Además, `product_images` no se modela como entidad propia porque:

- Tiene un atributo extra (`position`) que impide usar `@ManyToMany` simple.
- Modelarla como `@Entity` con `@EmbeddedId` agregaría complejidad sin beneficio: ningún servicio necesita el objeto "ProductImage" como tal; los callers usan `Image` directamente.
- El patrón establecido por `FavoriteJpaDao` (tabla de relación → native SQL para writes) aplica directamente aquí.

**Todos los métodos usan native SQL** a través de `em.createNativeQuery(...)`.
Justificación según `docs/hibernate-migration.md §JPQL vs SQL nativo`:
> "La query opera sobre tablas sin `@Entity` mapeada." — `product_images` no tiene entidad.

No se agrega relación `@OneToMany images` ni se conserva el `@ManyToMany` existente en `Product` porque `Image` es una entidad compartida (también usada como foto de perfil y con su propia tabla `image_access`), y cargar imágenes lazy por producto introduce complejidad de dirty-checking que no aporta valor.

---

## 3. Fases de implementación

### Fase 1 — Resolver ownership de `product_images`

Objetivo: dejar claro que `ProductImagesJpaDao` será el único owner de `product_images` antes de agregar el nuevo DAO.

Cambios:

| Archivo | Acción |
|---|---|
| `Product.java` | Convertir `images` a `@Transient`; remover mapping JPA de `product_images` |

Detalle:

- Quitar `@ManyToMany`.
- Quitar `@JoinTable`.
- Quitar `@OrderColumn`.
- Quitar `@ListIndexBase`.
- Quitar imports asociados si quedan sin uso.
- Marcar `images` como `@Transient`.

Verificación de fase:

```bash
mvn test -pl persistence -Dtest=ProductJpaDaoTest
```

Si esta fase rompe tests, corregir la hidratación explícita de `images` en DAOs/services antes de avanzar.

---

### Fase 2 — Crear `ProductImagesJpaDao`

Objetivo: reemplazar la implementación JDBC por una implementación JPA/native SQL manteniendo el contrato `ProductImageDao`.

Cambios:

| Archivo | Acción |
|---|---|
| `ProductImagesJdbcDao.java` | Quitar `@Repository` — Spring no debe encontrar dos beans para la misma interfaz |
| `ProductImagesJpaDao.java` | Crear — implementa `ProductImageDao` con `@PersistenceContext EntityManager em` |

No eliminar `ProductImagesJdbcDao.java` en esta fase: queda como referencia y fallback local, pero Spring no debe registrarlo como bean.

Verificación de fase:

```bash
mvn test -pl persistence -Dtest=ProductImagesJpaDaoTest
```

Es esperable que algunos tests write fallen hasta completar la Fase 3 si todavía no tienen `em.flush()`.

---

### Fase 3 — Ajustar tests JPA

Objetivo: hacer que los tests JDBC-style que inspeccionan la base vean los writes hechos por JPA.

Cambios:

| Archivo | Acción |
|---|---|
| `ProductImagesJpaDaoTest.java` | Ajustar — inyectar `EntityManager` y llamar `em.flush()` antes de asserts JDBC en tests write |

Verificación de fase:

```bash
mvn test -pl persistence -Dtest=ProductImagesJpaDaoTest
```

---

### Fase 4 — Verificación integrada de persistencia

Objetivo: asegurar que el cambio de ownership no rompió la carga de productos ni la hidratación de imágenes.

Verificación:

```bash
mvn test -pl persistence -Dtest=ProductImagesJpaDaoTest,ProductJpaDaoTest
```

Si hay tiempo, correr:

```bash
mvn test -pl persistence
```

No hay cambios en schema, migraciones Flyway, servicios ni controllers.

---

## 4. Detalle de implementación de `ProductImagesJpaDao`

### 4.1 `addImages(Long productId, List<Image> images)`

**Lógica:**
1. Guard: si `images` es null o vacío, retornar.
2. Native query para obtener el `MAX(position)` actual del producto:
   ```sql
   SELECT COALESCE(MAX(position), 0) FROM product_images WHERE product_id = :productId
   ```
   Resultado: `Number` → `.intValue() + 1` como posición inicial.
3. Loop sobre `images`: por cada imagen, native query:
   ```sql
   INSERT INTO product_images (product_id, image_id, position) VALUES (:productId, :imageId, :pos)
   ```
   Incrementar `pos` en cada iteración.

**Por qué no batchUpdate:** `EntityManager` no tiene batchUpdate. Un loop de native queries es equivalente y suficiente para la cantidad de imágenes por producto (típicamente < 10).

---

### 4.2 `findByProductId(Long productId)` → `List<Image>`

**Lógica:**
- Native query:
  ```sql
  SELECT i.id, i.bytes, i.protected
  FROM images i
  JOIN product_images pi ON i.id = pi.image_id
  WHERE pi.product_id = :productId
  ORDER BY pi.position, pi.image_id
  ```
- Usar `em.createNativeQuery(sql, Image.class)` — las columnas del SELECT (`id`, `bytes`, `protected`) coinciden exactamente con el mapping de la entidad `Image`.
- Cast: `@SuppressWarnings("unchecked") List<Image>`.

---

### 4.3 `getImageIdsByProductId(Long productId)` → `List<Long>`

**Lógica:**
- Native query:
  ```sql
  SELECT image_id FROM product_images WHERE product_id = :productId ORDER BY position, image_id
  ```
- Resultado: `List<Number>` (Hibernate devuelve `Number`, no `Long` directamente en native queries).
- Convertir: `.stream().map(Number::longValue).collect(toList())`.

---

### 4.4 `removeFromProduct(Long productId, Collection<Long> imageIds)`

**Lógica:**
1. Guard: si `imageIds` es null o vacío, retornar.
2. Construir placeholders dinámicos JPA 1-based: `?1`, `?2`, etc.
3. Native query:
   ```sql
   DELETE FROM product_images WHERE product_id = ?1 AND image_id IN (?2, ?3, ...)
   ```
   Parámetros posicionales: `productId` primero, luego cada `imageId`.

**Nota:** usar parámetros posicionales JPA (`?1`, `?2`, ...) y `setParameter(int, value)`. El orden es 1-based. No usar placeholders JDBC crudos (`?`) en esta implementación.

---

### 4.5 `setOrder(Long productId, List<Long> orderedImageIds)`

**Lógica:**
1. Guard: si `orderedImageIds` es null o vacío, retornar.
2. Loop con contador `pos` empezando en 1:
   ```sql
   UPDATE product_images SET position = :pos WHERE product_id = :productId AND image_id = :imageId
   ```
3. Ejecutar `query.executeUpdate()` por cada imagen.

---

### 4.6 `findByProductIds(Collection<Long> productIds)` → `Map<Long, List<Image>>`

**Lógica:**
1. Guard: si `productIds` es null o vacío, retornar `Collections.emptyMap()`.
2. Native query:
   ```sql
   SELECT product_id, image_id
   FROM product_images
   WHERE product_id IN (?1, ?2, ...)
   ORDER BY product_id, position, image_id
   ```
3. Resultado: `List<Object[]>`, donde `row[0]` = `product_id` (Number), `row[1]` = `image_id` (Number).
4. Construir `LinkedHashMap<Long, List<Image>>`:
   ```java
   result.computeIfAbsent(((Number) row[0]).longValue(), k -> new ArrayList<>())
         .add(new Image(((Number) row[1]).longValue(), null));
   ```

**Por qué `new Image(id, null)` con bytes null:** igual que en la implementación JDBC. Este método lo llama el service para poblar el ID de thumbnail de cada producto en el catálogo sin cargar los bytes completos; el `ImageController` los sirve con un request separado.

Estos `Image` son referencias livianas construidas manualmente para lectura de catálogo. No deben persistirse ni mergearse: `Image.bytes` es `NOT NULL` en la entidad y en la tabla.

---

## 5. Trampa: flush antes de asserts JDBC

Los tests de Hibernate deben llamar a `em.flush()` antes de `JdbcTestUtils.countRowsInTableWhere` cuando el Exercise hizo un write vía DAO JPA. Esto garantiza que el estado escrito por Hibernate/JPA esté sincronizado con la conexión que usa `JdbcTemplate` para los asserts.

Opciones:
- **A (recomendada):** Inyectar `@PersistenceContext EntityManager em` en el test e invocar `em.flush()` después del Exercise, antes del Assert.  
- **B:** Como alternativa, todos los métodos write del DAO pueden llamar `em.flush()` al final. Menos limpio porque fuerza flushes en producción también.

**Elegir A**: añadir `em.flush()` en los tests de write que hacen asserts JDBC después del Exercise:

- `testAddImagesWhenProductHasNoPreviousImagesReturnsPersistedImages`
- `testAddImagesWhenProductHasPreviousImagesReturnsAppendedImages`
- `testAddImagesWhenEmptyListAndProductHasNoPreviousImagesReturnsNoChanges`
- `testAddImagesWhenEmptyListAndHasPreviousImagesReturnsNoChanges`
- `testRemoveFromProductWhenSomeImagesExistReturnsRemainingImages`
- `testRemoveFromProductWhenEmptyListReturnsNoChanges`
- `testSetOrderReturnsReorderedImages`

Referencia: `docs/correcciones-cohorte.md §4.1 — Tests de Hibernate sin em.flush()`.

---

## 6. Checklist por fases

### Fase 1 — Ownership

- [ ] En `Product`, reemplazar el mapping JPA de `images` por `@Transient`
- [ ] Quitar imports no usados de `Product` (`ManyToMany`, `JoinTable`, `OrderColumn`, `ListIndexBase`, etc.)
- [ ] Verificar `mvn test -pl persistence -Dtest=ProductJpaDaoTest`

### Fase 2 — DAO JPA

- [ ] Quitar `@Repository` de `ProductImagesJdbcDao`
- [ ] Crear `ProductImagesJpaDao` con `@Repository` + `@PersistenceContext EntityManager em`
- [ ] Implementar `addImages` con MAX(position) + INSERT nativo en loop
- [ ] Implementar `findByProductId` con `createNativeQuery(sql, Image.class)`
- [ ] Implementar `getImageIdsByProductId` con `List<Number>` → `.longValue()`
- [ ] Implementar `removeFromProduct` con DELETE IN dinámico usando placeholders JPA `?1`, `?2`, ...
- [ ] Implementar `setOrder` con UPDATE nativo en loop
- [ ] Implementar `findByProductIds` con IN dinámico usando placeholders JPA `?1`, `?2`, ..., `List<Object[]>` y `LinkedHashMap`

### Fase 3 — Tests

- [ ] Inyectar `@PersistenceContext EntityManager em` en `ProductImagesJpaDaoTest`
- [ ] Añadir `em.flush()` en los tests write de `ProductImagesJpaDaoTest` después del Exercise y antes del Assert
- [ ] Verificar `mvn test -pl persistence -Dtest=ProductImagesJpaDaoTest`

### Fase 4 — Integración

- [ ] Verificar `mvn test -pl persistence -Dtest=ProductImagesJpaDaoTest,ProductJpaDaoTest`
- [ ] Si hay tiempo, verificar `mvn test -pl persistence`
