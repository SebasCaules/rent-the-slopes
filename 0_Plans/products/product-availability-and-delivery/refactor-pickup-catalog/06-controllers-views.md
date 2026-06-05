# Etapa 06 — Controllers & Vistas (`webapp`)

> **Etapa 6 de 6.** Cablear todo: gestor de catálogo en el perfil, selección/alta de spots al publicar/editar,
> mostrar spots en el detalle, y **borrar la UI vieja** de Address/Availability.
> **Pre-requisito:** Etapa 05 completa.
> **Output:** `mvn clean test` verde; flujo end-to-end funcionando en `mvn jetty:run`.

---

## 1. Perfil — gestor de catálogo de pickup spots

Reemplaza las secciones **Address** y **Availability** de `profile/index.jsp`.

**Controller (`ProfileController` o nuevo `PickupSpotController`):**
- `@ModelAttribute("pickupSpots")` → `pickupSpotService.findActiveByUserId(loggedUser.getId())`.
- `@ModelAttribute("pickupSpotForm")` → `PickupSpotForm` vacío.
- `POST /profile/pickup-spots` → alta (`@Valid PickupSpotForm` + `BindingResult` justo después). PRG:
  redirect a `/profile` con flash de éxito; en error, re-render del perfil con el form.
- `POST /profile/pickup-spots/{id}/edit` → `@PreAuthorize` de ownership (handler que pregunte
  `pickupSpotService` si el spot es del user) → `updateSpot`.
- `POST /profile/pickup-spots/{id}/delete` → `@PreAuthorize` ownership → `removeSpot` (soft delete; modal de
  confirmación porque es acción terminal). **Guard del último spot:** si `removeSpot` lanza
  `PickupSpotInUseException` (el spot es el único de algún producto), el controller la **traduce a un flash
  error** y redirige a `/profile` (mismo patrón que `AccountReactivateController`, que envuelve la
  `ConflictException` en error de form en vez de tirar 4xx). El mensaje sale de i18n
  (`profile.pickupSpots.inUse`, Etapa 5) e idealmente nombra qué publicación lo usa. Como respaldo,
  `GlobalExceptionHandler` mapea `PickupSpotInUseException` → 409 para los accesos que no pasen por este flujo.
- `@PathVariable("id")` con nombre explícito.

> Ownership declarativo en el controller (`@PreAuthorize`), no en el service (cátedra-graded). El service
> mantiene el chequeo como defensa en profundidad (Etapa 4).

**Vista (`profile/index.jsp`):**
- **Borrar** las secciones `data-inline-form="address"` y `data-inline-form="availability"` y todo su markup
  (time-wheels de availability del perfil incluidos, si no se reusan en spots).
- Nueva sección "Puntos de retiro": lista de `${pickupSpots}` (description + horario con `<c:out>` para la
  description), botón editar/borrar por fila (con modal de confirmación para borrar — la cátedra marcó
  "acciones terminales sin modal" en TP1), y un form de alta (`pickupSpotForm`).
- Si el usuario no tiene spots → empty state con CTA (`<paw:empty-state>`), porque sin spots no puede publicar.
- El reloj/selector horario puede reusar `<paw:time-wheel>` como hoy.

---

## 2. Publish / Edit — selección + alta inline

**Controllers (`PublishProductController`, `EditProductController`, `BaseProductFormController`,
`ReplicateProductController`):**
- `@ModelAttribute("userPickupSpots")` → catálogo activo del owner (para pintar los checkboxes).
- En `createProduct`/`updateProduct`: pasar `form.getSelectedSpotIds()` + mapear `form.getNewSpots()` a la
  lista de `NewPickupSpotInput` del contrato de servicio (Etapa 4). **Quitar** el paso de
  `availabilityFrom/To` y `deliverySpots`.
- `BaseProductFormController.populateForm` (prefill de edición): setear `form.setSelectedSpotIds(
  product.getPickupSpots().stream().map(PickupSpot::getId)...)` en vez de `setAvailabilityFrom/To` +
  `setDeliverySpots(descriptions)`. Quitar el import de `ProductDeliverySpot`.
- **Replicate:** la réplica debe copiar los `selectedSpotIds` del producto fuente (los spots son del mismo
  owner, así que se reofrecen tal cual). Verificar que no intente copiar spots ajenos.

**Vista (`tags/product-details-fields.tag`):**
- **Borrar** el `<paw:form-section title="${availabilitySection}">` (override de horario) y el bloque de
  `deliverySpots[i]` con su JS de "agregar fila de texto".
- Nueva sección "Puntos de retiro":
  - Checkboxes de `${userPickupSpots}` (value = `spot.id`, label = `description` + horario), bindeados a
    `selectedSpotIds`.
  - Bloque de "agregar nuevo" (description + from + to) que agrega filas a `newSpots[i]` (JS para clonar
    fila, como el de spots viejo pero con 3 inputs).
  - `<form:errors path="selectedSpotIds"/>` y el error del class-level `@AtLeastOnePickupSpot`.

---

## 3. Detalle del producto (`products/detail.jsp` + `ProductController.addPickupInfo`)

- `ProductController.addPickupInfo`: **quitar** `resolveEffectiveAvailability` y los model attrs
  `effectiveAvailabilityFrom/To`. Exponer `mav.addObject("pickupSpots", product.getPickupSpots())` (ya
  hidratados por el servicio).
- `detail.jsp`: reemplazar el bloque de "availability efectiva" + lista de delivery spots por **una** lista de
  pickup spots ofrecidos: por cada spot, `description` (`<c:out>`) + su horario via
  `<spring:message code="product.pickupSpots.schedule" arguments="...">` (no concatenar).
- Si el producto no ofrece spots (no debería pasar con el gate, pero por robustez): no mostrar la sección.

---

## 4. Manage de la reserva (si aplica)

Si `RentServiceImpl.toManageView` ahora expone la lista de spots (Etapa 4), renderizarla en la vista de
manage igual que en el detalle. Si se decidió no mostrar nada, quitar el markup viejo de availability.

---

## 5. Borrado de la UI vieja Address/Availability

- **Borrar** `webapp/form/UpdateAddressForm.java` y `UpdateAvailabilityForm.java`.
- **Borrar** en `ProfileController`: `@ModelAttribute updateAddressForm`/`updateAvailabilityForm`, los
  endpoints `POST /profile/address` y `POST /profile/availability`, y el cómputo de
  `missingPublishAddress`/`missingPublishAvailability`.
- **Reemplazar** el gate del perfil: el `PublishPrerequisite.PICKUP_SPOTS` (Etapa 04) sustituye a
  `ADDRESS`/`AVAILABILITY`. El perfil expone `missingPublishPickupSpots` desde
  `userService.getMissingPublishPrerequisites(...)` (que ya devuelve `PICKUP_SPOTS`/`CBU`).
- En `UserService`: si quedan `updateAddress`/`updateAvailability` sin callers, marcarlos para borrar (las
  **columnas** de `users` se mantienen — son seed de migración y el muro de la Etapa 07 las lee, pero los
  métodos de **escritura** de la UI vieja se vuelven dead code). Confirmar con grep antes de borrar.
- Borrar claves i18n huérfanas (`profile.address.*`, `profile.availability.*`, `profile.flash.addressUpdated`,
  etc.) en los 3 bundles.

---

## 6. Limpieza final / checklist

- `grep -rn "ProductDeliverySpot\|deliverySpots\|availabilityFrom\|availabilityTo\|resolveEffectiveAvailability\|effectiveAvailability"`
  sobre `--include=*.java --include=*.jsp --include=*.tag` (excluyendo `target/` y `models/User.java`/`db/migration`)
  no debe devolver nada del modelo viejo de producto. Lo único que puede quedar: `User.getAvailabilityFrom/To`
  y `getAddress` (columnas seed, intactas).
- `<c:out>` en toda `description` de spot (texto libre del usuario → XSS).
- `<c:url>` en todos los nuevos endpoints/links.
- `<sec:authorize>` / `@PreAuthorize` para las acciones del catálogo (no magic strings de rol).
- Modal de confirmación para borrar spot.
- i18n completo en es/en/fr; sin textos hardcodeados ni `aria-label` en inglés.
- Tests de `webapp`: el proyecto **no** testea webapp (ver `docs/testing.md`), así que no se agregan tests acá;
  la cobertura está en services/persistence.

---

## Verificación final

```bash
mvn clean test          # 0 fallas
cd webapp && mvn jetty:run
```

Smoke manual:
1. Usuario nuevo sin spots → perfil muestra empty state; no puede publicar (gate).
2. Carga 2 pickup spots con horario en el perfil.
3. Publica un producto → selecciona 1 spot existente + agrega 1 inline. El inline aparece luego en el perfil
   (quedó en el catálogo).
4. Edita el producto → cambia la selección de spots; persiste.
5. Detalle del producto → muestra los spots ofrecidos con su horario.
6. Borra un spot del catálogo (soft delete) → desaparece de la selección y del detalle; el producto que lo
   ofrecía ya no lo muestra (los joins filtran por `active = true`).

> **Fin del refactor.** Actualizar `0_Plans/CATALOG.md` y el `00-index.md` del feature original para apuntar a
> este refactor como el modelo vigente.
