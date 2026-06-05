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
  lista de `NewPickupSpotDto` del contrato de servicio (Etapa 4). **Quitar** el paso de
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

---

## Desviaciones de implementación (lo que cambió respecto a este plan)

> **Estado: IMPLEMENTADA ✅** — `mvn clean test` verde (391 persistencia + 396 services). Diferencias reales
> vs. lo planeado:

1. **`UserService`/`UserDao.updateAddress`/`updateAvailability` NO se borraron.** El §5 decía "si quedan sin
   callers, marcarlos para borrar". Se quitaron sus callers de webapp (forms + endpoints + UI), pero los métodos
   de **service y DAO siguen** porque todavía están cubiertos por tests verdes (`UserServiceImplTest`,
   `UserJpaDaoTest`) y las **columnas** de `users` se mantienen como seed (las lee el muro de la Etapa 07).
   Quedan como dead-code de escritura UI; borrarlos exigiría eliminar esos tests. **Sí** se borraron:
   `UpdateAddressForm`, `UpdateAvailabilityForm`, `@AvailabilityRange` + su validador, y los endpoints
   `POST /profile/address` y `/availability`.
2. **Ownership del catálogo: `PickupSpotAccessHandler.isOwner` resuelve por pertenencia al catálogo activo.**
   En vez de agregar un método de ownership dedicado al contrato de servicio, el handler chequea que el `spotId`
   esté en `pickupSpotService.findActiveByUserId(userId)`. Suficiente porque editar/borrar solo aplican a spots
   activos; no toca el contrato de la Etapa 04.
3. **Edición de spot en el perfil: modal compartido + reapertura en error (no inline por fila).** Se usan **dos**
   model attributes (`pickupSpotForm` para alta, `pickupSpotEditForm` para edición) y un único modal de edición
   cuyo `action` y valores los setea JS por fila. En error de validación se re-renderiza el perfil y se reabre el
   modal correcto vía `pickupSpotAddError` / `pickupSpotEditErrorId`. El alta sí muestra errores inline (reabre su
   modal), como pedía el plan.
4. **Borrado: un único `<paw:confirm-modal>` compartido + un `<form>` oculto por fila + JS** (en vez de un modal
   por spot). El botón de borrar elige qué form submitear. CSRF está deshabilitado en `WebAuthConfig`, así que los
   `<form>` planos del catálogo no llevan token.
5. **No se reusó `<paw:time-wheel>` en ningún form de spot.** El plan lo sugería ("puede reusar"). Se usaron
   `<input type="time">` nativos (accesibles, con `aria-label` i18n) en el alta/edición del perfil, en el alta
   inline de publicar/editar y en el muro de la Etapa 07 — más simples de clonar dinámicamente y consistentes
   entre las 3 superficies.
6. **Vista de manage de la reserva (§4): no se tocó.** La Etapa 04 ya había puesto `providerAvailability = null`
   y no expone la lista de spots en el manage view. Acá **no** se agregó render de spots ahí (sigue sin mostrar
   horario). Queda como posible follow-up; no afecta el flujo del refactor.
7. **Gate de publicar (`publishProduct.jsp`): la lista de prerequisites usa `${field.messageCode}`** del enum
   `PublishPrerequisite` (con `<spring:message>`), en vez de las claves `publish.gate.field.*` por campo (que se
   borraron salvo `cbu`). El `<c:choose>` solo elige el ícono por `PICKUP_SPOTS`/`CBU`.
8. **`BaseProductFormController` ahora recibe `PickupSpotService`** en el constructor (lo heredan `Edit` y
   `Replicate`), para poblar `userPickupSpots` en las vistas. `PublishProductController` también lo inyecta.
9. **CSS nuevo en archivos dedicados** (no inline): `pickup-spot-options`, `new-spot-row`,
   `product-delivery-spots__schedule` en `publish.css`; `pickup-spot-list*` en `profile.css`.
10. **Limpieza i18n adicional:** además de `profile.address.*`/`profile.availability.*`, se borraron las
    huérfanas `profile.flash.addressUpdated`/`availabilityUpdated`, `publish.gate.field.address`/`availability`,
    `validation.availability.range.invalid` y `Size.updateAddressForm.address`. Se agregaron
    `profile.flash.pickupSpot{Added,Updated,Removed}`, `profile.pickupSpots.delete.{title,confirm,confirmBody}` y
    `product.pickupSpots.catalogLink` en los 3 bundles.

> **Pendiente del plan (housekeeping):** actualizar `0_Plans/CATALOG.md` y el `00-index.md` del feature original
> (`../00-index.md`) para apuntar a este refactor como modelo vigente — todavía no hecho.
