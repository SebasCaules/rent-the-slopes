# Revisión final — Pickup locations (soft delete) + override de availability por producto

> Auditoría de cierre del feature completo (delivery spots con soft delete *insertar-siempre* +
> override opcional del horario de disponibilidad por publicación) contra `docs/*.md`,
> `docs/anti-patterns.md` y `docs/correcciones-cohorte.md`.
> Fecha: 2026-06-02. Estado del build al auditar: `mvn clean test` verde (364 + 360).

## Veredicto general

El feature está **bien encaminado y respeta las convenciones**: layering correcto (lógica de negocio
en services, DAO dedicado único writer de la tabla, controllers solo orquestan), validador desacoplado
vía contrato (`HasDeliverySpots`), i18n en los 3 bundles, `<c:out>` en el JSP, `@Transactional`/`readOnly`
bien puestos, sin magic strings, logging sin PII y parametrizado, paridad de schema HSQLDB↔Flyway.

Lo de abajo son ajustes; **una** sola cosa (F1) la marcaría como "arreglar antes de entregar".

---

## Findings

### F1 — ✅ RESUELTO (2026-06-02) — Los tests de `syncDeliverySpots` eran tautológicos

> **Fix aplicado:** `ProductDeliverySpotServiceImplTest` ahora usa un **fake en memoria** del
> `ProductDeliverySpotDao` (con `ReflectionTestUtils` para asignar ids) en vez de un mock con el retorno
> stubeado. El retorno ahora refleja el reconcile real, y se assertea también `totalRows()` para probar
> soft-delete vs. borrado físico y, en el caso de re-agregar, que se **inserta una fila nueva** (2 filas)
> en vez de reactivar. Se sumó un test de `normalize` (trim + drop blanks). 6 tests, sin `verify`.



`services/.../ProductDeliverySpotServiceImplTest.java`

El DAO está mockeado y el **valor de retorno** del servicio sale de `findActiveByProductId`, que está
stubeado con el estado final esperado. Resultado: la aserción del retorno **no depende** de que el diff
(qué desactivar / qué crear) sea correcto.

```java
Mockito.when(deliverySpotDao.findActiveByProductId(PRODUCT_ID))
        .thenReturn(List.of(spot(SPOT_A), spot(SPOT_B)), List.of(spot(SPOT_A))); // estado final forzado
...
Assertions.assertEquals(List.of(SPOT_A), descriptionsOf(result));
```

Si el reconcile tuviera un bug (p.ej. desactivara la location equivocada, o no creara la nueva), el test
**igual pasaría**, porque el segundo `thenReturn` ya devuelve `[A]` sin importar qué hizo el servicio.
No es el anti-pattern de `Mockito.verify` (que está bien evitado), pero la cátedra pide *cobertura real
de los métodos complejos*, y el reconcile tiene ramas (quitadas / agregadas / sin cambios) que hoy no se
validan de verdad.

**Recomendación:** reemplazar el mock por un **fake en memoria** del `ProductDeliverySpotDao` (una `List`
interna sobre la que `create`/`deactivate`/`findActiveByProductId` operan de verdad). Así el retorno
refleja el reconcile real y las ramas quedan cubiertas, sin usar `verify`.

> Contraste útil: los tests de `resolveEffectiveAvailability` (en `ProductServiceImplTest`) **sí** están
> bien, porque ahí el retorno se *computa* a partir de inputs mockeados; el del reconcile no.

### F2 — ✅ RESUELTO (2026-06-02) — `resolveEffectiveAvailability` devolvía `LocalTime[]` y `null`

> **Fix aplicado:** nuevo value object inmutable `models/TimeRange` (espeja `PriceRange`, con
> `equals`/`hashCode`); el método ahora devuelve `Optional<TimeRange>`. Actualizados el contrato
> `ProductService`, la impl, los consumidores (`ProductController.addPickupInfo`, `RentServiceImpl`) y los
> 3 tests (`...WhenNeitherSetReturnsEmpty`). Build verde. **(F7 también queda cubierto por el fake DAO de F1.)**



`services/.../ProductServiceImpl.java:335-345`

```java
public LocalTime[] resolveEffectiveAvailability(final Product product) {
    if (...) return new LocalTime[]{ from, to };
    ...
    return null;
}
```

Dos cosas que la cátedra suele marcar:
- **Array como tupla** (`LocalTime[2]`) en una API pública → Effective Java item 28 (preferir `List`/value
  object sobre arrays). El caller hace `eff[0]`/`eff[1]` (`ProductController:92-93`), que es frágil.
- **`null` para representar ausencia** en el retorno de un método de servicio → `docs/guidelines.md`
  ("Representing absence — pick one strategy": `Optional` para retornos).

**Recomendación:** devolver `Optional<TimeRange>` con un value object inmutable `TimeRange(from, to)`
(o al menos `Optional<LocalTime[]>`). El JSP/controller consultan `getFrom()/getTo()` en vez de índices.

### F3 — (Bajo) `resolveEffectiveAvailability` sin `@Transactional` accede a `provider` lazy

`services/.../ProductServiceImpl.java:335` + `ProductController.addPickupInfo:90`

El método lee `product.getProvider().getAvailabilityFrom()` y `provider` es `@ManyToOne(LAZY)`. Hoy **no
explota** solo porque `getProductDetailAndRecordView` ya materializó el proxy antes (está comentado en el
controller). Pero el método de servicio queda dependiente de que *otro* lo haya inicializado: si se llama
`resolveEffectiveAvailability` con un `Product` cuyo `provider` no fue tocado, salta
`LazyInitializationException`.

**Recomendación:** anotarlo `@Transactional(readOnly = true)` (para que la sesión esté abierta al navegar
la relación), o documentar explícitamente la precondición "provider ya inicializado" en el contrato.

### F4 — (Bajo) Hidratación de spots redundante en escrituras / inconsistente con `findById`

`services/.../ProductServiceImpl.java`

`getProductDetail` (:120) y `getProductById` (:97) hidratan spots con `findActiveByProductId`. Eso está
bien para el detalle y el prefill de edición, pero esos mismos métodos se llaman internamente desde flujos
que **no muestran spots**:
- `updateProduct` arranca con `getProductDetail(productId)` (solo usa precios/providerId) → 1 query de
  spots desperdiciada.
- `updateStatus` y el retorno de `create/update` usan `getProductById` → ídem.

No es N+1 (es un único producto), pero son queries redundantes. Además hay **inconsistencia**:
`findById` (Optional) **no** hidrata spots, mientras `getProductById` sí.

**Recomendación (opcional):** si molesta, separar un `getProductForEdit/Detail` que hidrata vs. una carga
"liviana" para los flujos internos. Prioridad baja — no es un bug.

### F5 — (Bajo / estilo) El rango horario se arma por concatenación en el JSP

`webapp/.../views/products/detail.jsp:352`

```jsp
value="${effectiveAvailabilityFrom} – ${effectiveAvailabilityTo}"
```

`docs/anti-patterns.md` marca "concatenar valores en JSP en lugar de interpolar con un mensaje i18n
parametrizado". El separador `–` queda hardcodeado.

**Recomendación:** una clave i18n parametrizada, p.ej. `product.availability.range={0} – {1}`, resuelta con
`<spring:message arguments="...">`. (Menor; los valores son `HH:mm` controlados, no input de usuario.)

### F6 — (Menor) Aserción parcial en el read test del DAO

`persistence/.../ProductDeliverySpotJpaDaoTest.testFindActiveByProductIdWhenExistsReturnsOnlyActive`

Compara solo los `id` (`[1, 2]`) + `allMatch(isActive)`. `docs/testing.md` pide, cuando un DAO devuelve una
colección, declarar la colección esperada completa y compararla. Los `id` identifican la fila unívocamente,
así que es aceptable, pero se podría reforzar comparando también las descripciones esperadas.

### F7 — (Menor / naming) `testSyncWhenReaddingPreviouslyDeletedInsertsNew`

`services/.../ProductDeliverySpotServiceImplTest.java`

El nombre promete verificar "inserta nueva, no reactiva", pero a nivel servicio con el DAO mockeado eso no
es observable (de hecho el servicio *no puede* reactivar: no existe el método). Queda bien igual, pero el
nombre sugiere una garantía que el test no demuestra. Se resuelve solo con el fake DAO de F1.

---

## Cosas que están BIEN (chequeadas, no tocar)

- **Layering:** reconcile (lógica de negocio) en `ProductDeliverySpotServiceImpl`, no en controller/JSP. ✓
- **Cada tabla un DAO:** `product_delivery_spots` ahora tiene único writer (`ProductDeliverySpotJpaDao`);
  se quitó el cascade `@OneToMany`. ✓
- **Servicio→servicio:** `ProductServiceImpl` inyecta `ProductDeliverySpotService`, no el DAO. ✓
- **Validador desacoplado:** `@UniqueDeliverySpots` vía contrato `HasDeliverySpots` (no `instanceof`),
  espeja `@ValidAvailabilityRange`; `addPropertyNode("deliverySpots")` para el error inline. ✓
- **i18n:** `product.deliverySpots.duplicate` en es/en/fr; `messages_es` hereda del default. ✓
- **XSS:** `<c:out value="${spot.description}"/>` en el detalle. ✓
- **`@Transactional`:** write en `syncDeliverySpots`, `readOnly` en `findActiveByProductId`. ✓
- **Logging:** parametrizado, sin descripciones (texto libre = dato de usuario), solo ids/counts. ✓
- **Modelo:** `active` primitivo (`null` no significa), FK como entidad `@ManyToOne(LAZY)`, `@Transient`
  hidratado por servicio (patrón `images`). ✓
- **Schema:** V42 + paridad `schema.sql`; populator con fixture inactivo e ids explícitos + `RESTART 100`. ✓
- **Tests persistencia:** `JdbcTestUtils.countRowsInTableWhere` + `em.flush()` antes de assertar writes;
  el test de duplicado documenta que la unicidad NO la hace la BD. ✓

---

## Prioridad sugerida

1. ~~**F1** (tests del reconcile con fake DAO)~~ — ✅ hecho.
2. ~~**F2** (`Optional<TimeRange>` en vez de `LocalTime[]`/`null`)~~ — ✅ hecho.
3. F3, F5 — si hay tiempo.
4. F4, F6 — opcionales. (F7 quedó cubierto por el fake DAO de F1.)
