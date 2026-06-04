# fix-a01-product-delivery-spot-flush

**Audit ref:** A-01 (MEDIO) — `horizontal-H2-PERSISTENCE.md`
**File:** `persistence/src/main/java/ar/edu/itba/paw/persistence/ProductDeliverySpotJpaDao.java`
**Severidad:** Media — el bug solo se manifiesta en tests; en producción el `@Transactional` del service hace el flush automáticamente al commit.

---

## Problema

`ProductDeliverySpotJpaDao.deactivate` muta la entidad vía dirty-checking (`spot.deactivate()`) pero nunca llama a `em.flush()`:

```java
// líneas 37–42 — falta em.flush()
@Override
public void deactivate(final Long spotId) {
    final ProductDeliverySpot spot = em.find(ProductDeliverySpot.class, spotId);
    if (spot != null) {
        spot.deactivate();          // dirty-check: marca el campo active = false en el first-level cache
        // SIN em.flush() → la BD todavía tiene active = TRUE hasta el commit
    }
}
```

Sin `em.flush()` dentro del DAO, cualquier test que use `JdbcTestUtils.countRowsInTableWhere` justo después de llamar a `deactivate` verá la tabla en su estado previo (la mutación vive solo en el caché de Hibernate) y el assert puede pasar incorrectamente con una condición vacía.

El test actual `testDeactivateSoftDeletesRow` compensa llamando a `em.flush()` él mismo (línea 115 del test), lo que hace el test correcto hoy, pero:
1. La responsabilidad del flush está fuera del DAO — viola el patrón establecido por `BlockJpaDao.deleteBlock` (línea 79) y los 13 métodos de `UserJpaDao.updateXxx` (e.g., líneas 201, 211, 218).
2. Un test futuro que no sepa que debe hacer `em.flush()` manualmente pasará aunque la mutación no haya llegado a la BD.

---

## Fix

### 1. `ProductDeliverySpotJpaDao.java` — agregar `em.flush()`

```java
@Override
public void deactivate(final Long spotId) {
    final ProductDeliverySpot spot = em.find(ProductDeliverySpot.class, spotId);
    if (spot != null) {
        spot.deactivate();
        em.flush();
    }
}
```

### 2. `ProductDeliverySpotJpaDaoTest.java` — quitar el `em.flush()` redundante del test

Con el DAO haciendo el flush, el `em.flush()` en el test (línea 115) es redundante. Quitarlo deja el test limpio y demuestra que el DAO es self-contained:

```java
@Test
public void testDeactivateSoftDeletesRow() {
    // 1. Arrange
    final Long spotId = POPULATOR_ACTIVE_SPOT_ID_1;

    // 2. Exercise
    deliverySpotDao.deactivate(spotId);
    // sin em.flush() aquí — el DAO ya lo hace internamente

    // 3. Assert
    Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, SPOTS_TABLE,
            "id = " + spotId + " AND active = FALSE"));
    Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, SPOTS_TABLE,
            "id = " + spotId));
}
```

---

## Pasos de implementación

1. **Editar** `persistence/src/main/java/ar/edu/itba/paw/persistence/ProductDeliverySpotJpaDao.java`:
   - Agregar `em.flush();` en la línea 41, justo después de `spot.deactivate();`.

2. **Editar** `persistence/src/test/java/ar/edu/itba/paw/persistence/ProductDeliverySpotJpaDaoTest.java`:
   - En `testDeactivateSoftDeletesRow`, eliminar la línea `em.flush();` (actualmente línea 115).

3. **Correr tests**: `mvn test -pl persistence -Dtest=ProductDeliverySpotJpaDaoTest`

4. **Confirmar que el resto del test suite sigue verde**: `mvn test -pl persistence`

---

## No requiere cambios en

- `persistence-contracts/ProductDeliverySpotDao.java` — la firma no cambia.
- Migraciones Flyway — sin cambio de schema.
- `schema.sql` — ídem.
- `populator.sql` — ídem.
- Cualquier otra capa (service, controller, JSP).

---

## Criterio de done

- `ProductDeliverySpotJpaDao.deactivate` llama a `em.flush()` después de `spot.deactivate()`.
- `testDeactivateSoftDeletesRow` no llama a `em.flush()` directamente.
- `mvn test -pl persistence` pasa sin regresiones.
