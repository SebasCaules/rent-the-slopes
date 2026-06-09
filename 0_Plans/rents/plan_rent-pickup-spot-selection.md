# Plan: Pickup Spot Selection at Rent Creation

## Objetivo

Al crear una reserva el inquilino elige cuál de los pickup spots activos del producto va a usar.
El spot elegido se guarda como snapshot en la tabla `rents`, se muestra en la vista de gestión
de la reserva (`/rents/{id}/manage`) y está disponible para ambas partes (provider y renter).

---

## Estado actual

- `user_delivery_spots` — catálogo de spots del provider.
- `delivery_spots_per_product` — puente (qué spots ofrece cada producto, con soft delete).
- `Rent` — NO tiene referencia al spot elegido.
- `modal.tag` — formulario de reserva; sólo tiene fechas; NO tiene campo de spot.
- `rent/manage.jsp` — muestra `view.product.pickupSpots` (todos los spots del producto, no el elegido).

---

## Cambios por capa (orden de implementación)

### F1 — Migración + Schema de test

**`V57__add_pickup_spot_to_rents.sql`** (nueva, sigue a V56):
```sql
ALTER TABLE rents
    ADD COLUMN pickup_spot_id BIGINT REFERENCES user_delivery_spots(id);
```
- Nullable: las reservas antiguas no tienen dato.
- Sin CASCADE DELETE: `user_delivery_spots` solo hace soft delete (nunca borra físicamente).

**`schema.sql` (HSQLDB test):**
Agregar `pickup_spot_id BIGINT` + `FOREIGN KEY ... REFERENCES user_delivery_spots(id)` en la tabla `rents`.

**`populator.sql`:**
Las filas INSERT de `rents` ya existentes pasan a tener `pickup_spot_id = NULL` (ya es así por default).
Para los tests de `createRent` se pasa un `spotId` válido (spot 1 o 2, que pertenecen al provider del producto 1 y están activos en el puente de producto 1).

---

### F2 — Modelo (`Rent.java`)

Agregar campo:
```java
@ManyToOne(fetch = FetchType.LAZY, optional = true)
@JoinColumn(name = "pickup_spot_id")
private PickupSpot selectedPickupSpot;
```

Actualizar constructor para aceptar el spot (nullable):
```java
public Rent(final Product product, final Block block, final User renter,
            final BigDecimal totalPrice, final Currency currency,
            final PaymentPreference paymentPreference,
            final PickupSpot selectedPickupSpot) {
    ...
    this.selectedPickupSpot = selectedPickupSpot;
}
```

Agregar getter:
```java
public PickupSpot getSelectedPickupSpot() { return selectedPickupSpot; }
```

---

### F3 — DAO

**`RentDao.createRent`** — agregar `Long pickupSpotId`:
```java
Rent createRent(Long productId, Long blockId, Long renterId,
                BigDecimal totalPrice, Currency currency,
                PaymentPreference paymentPreference,
                Long pickupSpotId);
```

**`RentJpaDao.createRent`** — usar `em.getReference(PickupSpot.class, pickupSpotId)` si no es null:
```java
final PickupSpot spot = (pickupSpotId != null)
    ? em.getReference(PickupSpot.class, pickupSpotId)
    : null;
final Rent rent = new Rent(product, block, renter, totalPrice, currency, paymentPreference, spot);
em.persist(rent);
```

---

### F4 — Servicio

**`RentService.createRent`** — nuevo parámetro:
```java
Rent createRent(LocalDate startDate, LocalDate endDate,
                Long productId, Long renterId, Long pickupSpotId);
```

**`RentServiceImpl.createRent`** — agregar validación de pertenencia + propagación:
```java
// Validate chosen spot is an active offering of this product
final List<PickupSpot> offeredSpots = productPickupSpotService.findOfferedByProductId(productId);
// (ya se llama antes para el guard "at least one spot")
final boolean spotValid = offeredSpots.stream().anyMatch(s -> s.getId().equals(pickupSpotId));
if (!spotValid) {
    LOGGER.warn("Rent creation rejected productId={} reason=invalid-pickup-spot spotId={}", productId, pickupSpotId);
    throw new ConflictException("Pickup spot " + pickupSpotId + " is not offered by product " + productId);
}
// ... luego pasar pickupSpotId a rentDao.createRent(...)
```

**`RentManageView`** — agregar campo `PickupSpot selectedPickupSpot` (o sólo `description`/`schedule` desnormalizados).
Decisión: exponer el `PickupSpot` completo para que el JSP acceda a `.description` y `.availabilityFrom`/`availabilityTo`.

**`RentServiceImpl.buildRentManageView`** — leer `rent.getSelectedPickupSpot()` y pasarlo al builder del `RentManageView`.

---

### F5 — Formulario + Validación

**`RentForm.java`** — agregar:
```java
@NotNull
private Long pickupSpotId;
```

No se necesita un validator custom para verificar que pertenece al producto; la validación en el service es la guardia autorizada (la vista sólo muestra spots válidos del producto).

---

### F6 — Controller

**`ProductController.productDetail`** — ya expone `pickupSpots` en el modelo; nada cambia.

**`ProductController.rentProduct`** — pasar el nuevo campo:
```java
rentService.createRent(
    rentForm.getStartDate(), rentForm.getEndDate(),
    id, loggedUser.getId(),
    rentForm.getPickupSpotId()
);
```

---

### F7 — Vistas

**`modal.tag`** — agregar atributo `pickupSpots` (`java.util.List`) y renderizar como radio buttons dentro del form:

```
<spring:message code="modal.pickupSpot.label" var="spotLabel"/>
<c:if test="${fn:length(pickupSpots) == 1}">
  <!-- auto-select: hidden field, descripción informativa -->
</c:if>
<c:if test="${fn:length(pickupSpots) > 1}">
  <!-- radio button group -->
</c:if>
<form:errors path="pickupSpotId" cssClass="publish-field__error" element="p"/>
```

**`detail.jsp`** — pasar `pickupSpots="${pickupSpots}"` al tag `<paw:modal .../>`.

**`rent/manage.jsp`** — reemplazar `view.product.pickupSpots` (lista completa) por `view.selectedPickupSpot` en la sección de info del spot en `rent-action-panel.tag`.

**`rent-action-panel.tag`** — reemplazar el atributo `pickupSpots` (lista) por `selectedPickupSpot` (objeto singular); renderizar el spot elegido (descripción + horario).

---

### F8 — i18n

Nuevas claves en `messages.properties`, `messages_en.properties`, `messages_es.properties`:

```properties
modal.pickupSpot.label=Punto de retiro *
modal.pickupSpot.placeholder=Elegí dónde retirás el equipo
NotNull.rentForm.pickupSpotId=Seleccioná un punto de retiro
manage.selectedPickupSpot.label=Punto de retiro elegido
manage.selectedPickupSpot.noSpot=Sin punto de retiro registrado
```

---

### F9 — Tests

**`RentJpaDaoTest`** — actualizar `testCreateRentWhenValidDataReturnsRent`:
- Pasar `pickupSpotId = 1L` (spot 1 está en el puente del producto 1, activo).
- Assertar columna `pickup_spot_id = 1` en `JdbcTestUtils.countRowsInTableWhere`.

**`RentServiceImplTest`** — actualizar `testCreateRentWhenValidReturnsRent`:
- Agregar mock de `productPickupSpotService.findOfferedByProductId` que devuelve una lista con un spot cuyo id = 1L.
- Pasar `pickupSpotId = 1L`.

Nuevo test de servicio para el unhappy path:
- `testCreateRentWhenPickupSpotNotOfferedByProductThrowsConflict`

---

## Archivos tocados

| Módulo | Archivo |
|---|---|
| `persistence` | `V57__add_pickup_spot_to_rents.sql` (nuevo) |
| `persistence/test` | `schema.sql`, `populator.sql` |
| `models` | `Rent.java` |
| `persistence-contracts` | `RentDao.java` |
| `persistence` | `RentJpaDao.java` |
| `service-contracts` | `RentService.java` |
| `services` | `RentServiceImpl.java`, `dto/RentManageView.java` |
| `webapp/form` | `RentForm.java` |
| `webapp/controller` | `ProductController.java` |
| `webapp/WEB-INF/tags` | `modal.tag`, `rent-action-panel.tag` |
| `webapp/WEB-INF/views/products` | `detail.jsp` |
| `webapp/i18n` | `messages.properties`, `messages_en.properties`, `messages_es.properties` |
| `persistence/test` | `RentJpaDaoTest.java` |
| `services/test` | `RentServiceImplTest.java` |

---

## No se implementa en este plan

- Notificaciones al provider con el spot elegido (ya tiene los spots en la vista de gestión).
- Cambio del spot después de aprobada la reserva (cambio de alcance).
- Validación custom `@ValidPickupSpotForProduct` (el guard del service es suficiente + la vista sólo muestra spots válidos).

---

## Fixes post-implementación (2026-06-09)

### Fix 1 — desaparecía la sección de spot al fallar la validación

**Síntoma:** al reservar sin elegir punto de retiro, en vez de mostrar el error de validación,
desaparecía toda la sección de selección de spot del modal.

**Causa:** en `modal.tag` toda la sección de pickup spot (incluido el `<form:errors path="pickupSpotId"/>`)
está envuelta en `<c:if test="${not empty pickupSpots}">`. El path de re-render por error de validación,
`ProductController.renderProductDetail`, **no** agregaba `pickupSpots` al modelo (a diferencia del GET
`productDetail`, que llama `addPickupInfo`). Con `pickupSpots` vacío el `<c:if>` daba false → la sección
entera y su mensaje de error desaparecían.

**Fix:** `ProductController.renderProductDetail` ahora llama `addPickupInfo(mav, product)` igual que el GET.
Los datos ya estaban disponibles (`getProductDetail` hidrata `product.getPickupSpots()`), solo faltaba
exponerlos a la vista en el path de error. El modal se reabre solo ante bind errors
(`<spring:hasBindErrors name="rentForm">` en `detail.jsp:542`), así que el mensaje
`NotNull.rentForm.pickupSpotId` ahora se ve correctamente.

| Archivo | Cambio |
|---|---|
| `webapp/controller/ProductController.java` | `renderProductDetail` agrega `addPickupInfo(mav, product)` |

### Fix 2 — el spot no se mostraba en los estados activos de ninguna de las partes (2026-06-09)

**Síntoma:** ni el dueño (provider) ni el inquilino (renter) veían en `/rents/{id}/manage` el pickup spot
elegido en el flujo normal. El objetivo del plan pedía que estuviera disponible para **ambas partes**.

**Causa:** en `rent-action-panel.tag` el único bloque que renderizaba `selectedPickupSpot` estaba en la
**vista del renter**, pero dentro del `<c:otherwise>` terminal, en el sub-caso `PAYMENT_ACCEPTED` marcado
como *"Legacy fallback — should not be reached with updated flow"* (rama muerta). El bloque real del renter
para `PAYMENT_ACCEPTED` no tenía el spot, y la sección del provider (`<c:when test="${isProvider}">`) no
tenía ninguna referencia. La data llegaba bien (`view.selectedPickupSpot` se pasa al tag en las 5
invocaciones de `manage.jsp`), pero el markup no estaba en los estados activos.

**Fix:** se extrajo el markup del spot a un tag reutilizable `selected-pickup-spot.tag` (single source) y se
insertó en los **4 estados activos de ambas vistas**, desde la aprobación en adelante:
`APPROVED`, `PAYMENT_PENDING`, `PAYMENT_ACCEPTED`, `RETURN_PENDING` (provider **y** renter). La copia que
existía en la rama legacy del renter quedó usando el mismo tag (inofensiva).

| Archivo | Cambio |
|---|---|
| `webapp/WEB-INF/tags/selected-pickup-spot.tag` | **Nuevo.** Renderiza el pickup spot elegido (descripción + horario), compartido por renter y provider |
| `webapp/WEB-INF/tags/rent-action-panel.tag` | Se usa el nuevo tag en los 4 estados activos del provider **y** del renter (APPROVED → RETURN_PENDING) |

### Fix 3 — 500 intermitente en `/rents/{id}` para rents CON pickup spot (2026-06-09)

**Síntoma:** abrir la gestión de una reserva que tiene un pickup spot elegido (ej. rent PENDING recibido)
tiraba **HTTP 500 de forma intermitente** (a veces 200, a veces 500, en el mismo jetty sin reiniciar).
Solo afectaba al único rent con `pickup_spot_id` seteado; los rents viejos (spot NULL) nunca fallan.

**Causa:** `RentServiceImpl.buildRentManageView` pasaba `rent.getSelectedPickupSpot()` al DTO como
**proxy lazy sin materializar** (a diferencia de renter/provider/block, que se acceden dentro del método).
La vista toca los campos del spot al renderizar; según cuándo se desliga la sesión Hibernate del request
(OSIV), tocar un proxy crudo en el render puede tirar `LazyInitializationException` → 500. Es el riesgo
"lazy-in-view" ya anotado como hallazgo arquitectónico (dependencia de OSIV).

**Fix:** materializar el spot **dentro de la transacción** del service (forzar la carga con un getter)
antes de construir el `RentManageView`, así la vista siempre recibe una entidad completamente inicializada
y no depende del timing de OSIV. Null-safe: los rents sin spot quedan `null` (sin query extra).

```java
final PickupSpot selectedSpot = rent.getSelectedPickupSpot();
if (selectedSpot != null) {
    selectedSpot.getDescription();   // carga la fila dentro de la sesión
}
// ... new RentManageView(..., selectedSpot)
```

| Archivo | Cambio |
|---|---|
| `services/.../RentServiceImpl.java` | `buildRentManageView` materializa `selectedPickupSpot` antes de pasarlo al DTO |

**Manejo de rents viejos (sin spot):** `selectedPickupSpot == null`. La vista **no se rompe** porque todo
el render del spot está guardado por `<c:if test="${not empty selectedPickupSpot}">` (en
`selected-pickup-spot.tag`): si es null, simplemente **no se muestra** la tarjeta de punto de retiro —
no hay placeholder ni error. El fix del service también es null-safe (`if (selectedSpot != null)`). Esto se
verificó: los rents PENDING sin spot (6, 7, 66) renderizan 200.
