# fix-a01-product-delivery-spot-flush

**Audit ref:** A-01 (MEDIO) — `horizontal-H2-PERSISTENCE.md`
**File:** `persistence/src/test/java/ar/edu/itba/paw/persistence/ProductDeliverySpotJpaDaoTest.java`
**Severidad:** Media — el bug solo se manifiesta en tests; en producción el `@Transactional` del service hace el flush automáticamente al commit.

---

## Problema

`testDeactivateSoftDeletesRow` llama a `deliverySpotDao.deactivate(spotId)` y luego assertea
con `JdbcTestUtils.countRowsInTableWhere`, pero sin `em.flush()` previo. El write queda en el
first-level cache de Hibernate; el `JdbcTemplate` lee la BD subyacente (sin la mutación) y el
assert puede pasar incorrectamente con la condición `active = FALSE` sobre una fila que la BD
todavía tiene como `active = TRUE`.

Fuente del finding: correcciones cátedra §4.1 punto 8:
> "Sin `flush()`, las modificaciones quedan en el first-level cache; `JdbcTestUtils.countRowsInTableWhere(...)` lee la BD subyacente y el assert pasa con BD vacía. **Llamar `em.flush()` antes del assert.**"

El patrón correcto ya se aplica en el mismo test file: `testCreatePersistsActiveRow` hace
`em.flush()` en el test antes del assert; `create()` en el DAO no hace flush. `deactivate()`
debe seguir el mismo patrón.

---

## Fix

### `ProductDeliverySpotJpaDaoTest.java` — agregar `em.flush()` antes del assert

```java
@Test
public void testDeactivateSoftDeletesRow() {
    // 1. Arrange
    final Long spotId = POPULATOR_ACTIVE_SPOT_ID_1;

    // 2. Exercise
    deliverySpotDao.deactivate(spotId);
    em.flush();   // fuerza el write al store antes del assert por JdbcTemplate

    // 3. Assert
    Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, SPOTS_TABLE,
            "id = " + spotId + " AND active = FALSE"));
    Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, SPOTS_TABLE,
            "id = " + spotId));
}
```

`ProductDeliverySpotJpaDao.deactivate` **no** necesita `em.flush()`: en producción el service
es `@Transactional` y el flush ocurre automáticamente al commit. El flush en el DAO sería
redundante en producción y sería inconsistente con `create()` (que tampoco lo hace).

---

## Pasos de implementación

1. **Editar** `persistence/src/test/java/ar/edu/itba/paw/persistence/ProductDeliverySpotJpaDaoTest.java`:
   - En `testDeactivateSoftDeletesRow`, agregar `em.flush();` entre el Exercise y el Assert.

2. **No tocar** `ProductDeliverySpotJpaDao.java` — el DAO no hace flush (consistente con `create()`).

3. **Correr tests**: `mvn test -pl persistence -Dtest=ProductDeliverySpotJpaDaoTest`

---

## No requiere cambios en

- `ProductDeliverySpotJpaDao.java` — la firma y el cuerpo no cambian.
- `persistence-contracts/ProductDeliverySpotDao.java` — la firma no cambia.
- Migraciones Flyway, `schema.sql`, `populator.sql`.
- Cualquier otra capa (service, controller, JSP).

---

## Criterio de done

- `testDeactivateSoftDeletesRow` llama a `em.flush()` entre el Exercise y el Assert.
- `ProductDeliverySpotJpaDao.deactivate` **no** llama a `em.flush()`.
- `mvn test -pl persistence` pasa sin regresiones.
