# Etapa 04 — Servicios (`services` + `service-contracts`)

> **Etapa 4 de 6.** Lógica de negocio: gestión del catálogo, asignación de spots a productos, nuevas firmas
> de `createProduct`/`updateProduct`, eliminación de `resolveEffectiveAvailability`, gate de publicación.
> **Pre-requisito:** Etapa 03 completa.
> **Output:** `mvn test -pl services` verde; `service-contracts` y `services` compilan.

---

## 1. `PickupSpotService` (catálogo del usuario)

Renombre de `ProductDeliverySpotService`. Inyecta **solo** `PickupSpotDao`. Contrato:

```java
public interface PickupSpotService {
    List<PickupSpot> findActiveByUserId(Long userId);
    PickupSpot addSpot(Long userId, String description, LocalTime from, LocalTime to);
    void updateSpot(Long userId, Long spotId, String description, LocalTime from, LocalTime to);
    void removeSpot(Long userId, Long spotId);     // soft delete
    boolean userHasAnySpot(Long userId);           // para el gate de publicación
}
```

Impl (`PickupSpotServiceImpl`):
- `@Transactional` en writes, `@Transactional(readOnly = true)` en reads.
- **Ownership query** (no decisión): `updateSpot`/`removeSpot` verifican que el spot pertenezca al `userId`
  (cargar por id y comparar `getUser().getId()`), lanzando `ResourceNotFoundException`/`ForbiddenException`
  según convención. La **decisión** declarativa de ownership vive en el controller (`@PreAuthorize`,
  Etapa 6); el servicio mantiene el chequeo como defensa en profundidad (ver `docs/security.md`).
- `removeSpot`: soft delete **con cascade**, en una sola `@Transactional`:
  1. `productPickupSpotService.deactivateOfferingsForSpot(spotId)` → desactiva todas las filas de la puente
     de ese spot (los productos dejan de ofrecerlo).
  2. `PickupSpotDao.deactivate(spotId)` → el spot del catálogo queda `active = false`.
  Nada se borra físicamente.
- Logs `INFO` en add/update/remove (sin PII: solo `userId`, `spotId`, counts — la `description` es texto
  libre del usuario, **no** loguearla).

> **Caso de borde — desactivar un spot que un producto ofrece como único (DECIDIDO: rechazar):** si el spot
> es el **único** ofrecido por alguna publicación, al soft-deletearlo esa publicación quedaría con 0 spots
> visibles, violando la invariante "≥1 spot". `removeSpot` **rechaza** la baja en ese caso.
>
> Implementación:
> 1. `PickupSpotService` inyecta `ProductPickupSpotService` (servicio→servicio, no el DAO ajeno).
> 2. Antes de desactivar, consulta `productPickupSpotService.countProductsOfferingOnlySpot(spotId)` (cuenta
>    publicaciones activas cuyo **único** spot ofrecido activo es `spotId`; ver Etapa 3 para la query).
> 3. Si el count > 0 → lanzar **`PickupSpotInUseException`** (nueva, en `service-contracts` →
>    `ar.edu.itba.paw.services.exceptions`, `RuntimeException`). Mapeada a **409** en `GlobalExceptionHandler`,
>    pero el flujo de perfil la traduce a un flash error (ver Etapa 6) en vez de página de error. No se desactiva
>    ni el spot ni sus ofertas (la tx no avanza).
> 4. Si count == 0 → cascade + deactivate (los 2 pasos de arriba).
>
> `updateSpot` no necesita este guard (editar description/horario no rompe la invariante; el spot sigue activo).

---

## 2. `ProductPickupSpotService` (asignación producto↔catálogo)

Nuevo. Inyecta `ProductPickupSpotDao` (su tabla) y, si necesita validar contra el catálogo, `PickupSpotService`
(no el DAO ajeno). Contrato:

```java
public interface ProductPickupSpotService {
    List<PickupSpot> findOfferedByProductId(Long productId);
    /** Reconcilia los spots ofrecidos por un producto contra la selección deseada (ids del catálogo del owner). */
    List<PickupSpot> syncOfferedSpots(Long productId, Long ownerUserId, List<Long> desiredSpotIds);
    /** Cuántas publicaciones activas ofrecen este spot como su ÚNICO spot activo (para el guard de removeSpot). */
    long countProductsOfferingOnlySpot(Long spotId);
    /** Cascade al borrar un spot del catálogo: desactiva todas sus filas en la puente. */
    void deactivateOfferingsForSpot(Long spotId);
}
```

`syncOfferedSpots` (lógica de negocio, **no** en controller). Reconcile **con soft delete** (nunca borra filas):
1. Validar que cada `desiredSpotId` (D) pertenezca al catálogo **activo** del `ownerUserId`
   (`PickupSpotService.findActiveByUserId` → set permitido). Ids ajenos/inactivos → rechazar.
2. Leer estado actual:
   - `activos = findActiveSpotIdsByProductId(productId)` (los que ofrece hoy).
   - `existentes = findAllSpotIdsByProductId(productId)` (filas activas **e** inactivas).
3. Aplicar el diff:
   - **Desactivar:** `activos − D` → `setActive(p, s, false)`.
   - **Reactivar:** `(D ∩ existentes) − activos` → `setActive(p, s, true)` (reusa la fila inactiva existente).
   - **Insertar:** `D − existentes` → `insert(p, s)` (fila nueva active=true).
4. Devolver `findOfferedByProductId`. `@Transactional`, log con counts (desactivados/reactivados/insertados).

> Reactivar en vez de insertar-de-nuevo es obligatorio: la PK `(product_id, delivery_spot_id)` impide dos
> filas para el mismo par, así que un par que vuelve **debe** togglear `active` en su fila.

> El reconcile es la pieza compleja → **test con fake DAO en memoria** (no mock con retorno stubeado, no
> `verify`). Cubrir ramas: insertar nuevo / desactivar quitado / **reactivar previamente quitado** / sin
> cambios / id ajeno rechazado.

---

## 3. Alta inline de spots desde el producto

Al publicar/editar, el usuario puede **crear** un spot nuevo además de seleccionar existentes. Flujo
(orquestado en `ProductServiceImpl`, ver §4):
- Los spots nuevos (description + from + to) se crean primero en el catálogo vía `PickupSpotService.addSpot`
  → devuelven ids.
- Esos ids se suman a la lista de `desiredSpotIds` que va a `syncOfferedSpots`.

Así "agregar desde el producto" = el spot queda en el catálogo del usuario (reusable) **y** ofrecido por ese
producto. Coincide con lo pedido.

---

## 4. `ProductService` — firmas y orquestación

`service-contracts/ProductService.java` + `ProductServiceImpl`:

- **`createProduct` / `updateProduct`:** quitar params `LocalTime availabilityFrom, LocalTime availabilityTo,
  List<String> deliverySpots`. Reemplazar por:
  - `List<Long> selectedSpotIds` (spots existentes del catálogo elegidos), y
  - `List<NewPickupSpotDto> newSpots` (alta inline: description+from+to). `NewPickupSpotDto` es un carrier
    inmutable en `service-contracts/.../services/dto/` (junto a `SpecialPriceDto`), **no** un form de webapp.
    > **Desviación vs. plan:** el plan lo llamaba `NewPickupSpotInput`; se implementó como **`NewPickupSpotDto`**
    > para seguir la convención del proyecto (paquete `dto` + sufijo `*Dto`).
- Orquestación dentro de `ProductServiceImpl` (inyecta `PickupSpotService` + `ProductPickupSpotService`):
  1. crear el producto (sin availability).
  2. crear los `newSpots` en el catálogo → ids.
  3. `syncOfferedSpots(productId, ownerId, selectedSpotIds + nuevosIds)`.
- **Hidratación:** donde hoy `getProductDetail`/`getProductById` hidratan `deliverySpots` con
  `findActiveByProductId`, ahora hidratan `pickupSpots` con
  `productPickupSpotService.findOfferedByProductId(productId)` (vía el servicio, no el DAO).
- **Eliminar `resolveEffectiveAvailability`** del contrato y la impl, y el value object queda solo si lo usa
  la vista de spots. Borrar los tests `...resolveEffectiveAvailability...` de `ProductServiceImplTest`.
- **Gate de publicación:** vive en `UserService.getMissingPublishPrerequisites(user)` → `Set<PublishPrerequisite>`
  (hoy: `ADDRESS`, `AVAILABILITY`, `CBU`). Reemplazar `ADDRESS` + `AVAILABILITY` por un único **`PICKUP_SPOTS`**
  (en el enum `models/enums/PublishPrerequisite`); **`CBU` se mantiene**. La condición de `PICKUP_SPOTS` es
  `!pickupSpotService.userHasAnySpot(userId)`. Como `UserService` necesitaría preguntar por spots, inyecta
  `PickupSpotService` (servicio→servicio, permitido). (La selección ≥1 al publicar es validación de form —
  Etapa 5; este gate es "podés siquiera entrar al flujo de publicar".)
- Este `userHasAnySpot` lo reutiliza también el muro de onboarding (Etapa 07).

> Mantener `@Transactional` en los writes; el create ahora abarca producto + catálogo + links en **una** tx.

---

## 5. `RentServiceImpl.toManageView`

Hoy llama `resolveEffectiveAvailability(product)` para mostrar el horario en la vista de gestión de la reserva
(`RentServiceImpl.java:629`). Como el horario ya no es único por producto:
- **Opción simple:** mostrar la lista de spots ofrecidos (con horario) — exponer en el manage view
  `List<PickupSpot>` del producto (vía `productPickupSpotService.findOfferedByProductId`).
- Decidir en la Etapa 6 según qué muestra la vista de manage. En esta etapa: **quitar** la llamada a
  `resolveEffectiveAvailability` y reemplazarla por la lista de spots (o por el spot puntual si la reserva
  referencia uno — ver nota).

> **Nota (fuera de alcance):** este refactor **no** agrega "elegir un spot al reservar". La reserva sigue sin
> referenciar un spot puntual; solo se muestran los spots ofrecidos como info. Si se quisiera que el renter
> elija un pickup spot al reservar, es un feature aparte (tabla `rents` necesitaría `pickup_spot_id`). Anotar
> como posible follow-up, no implementar acá.

---

## 6. Tests de servicio

- Renombrar `ProductDeliverySpotServiceImplTest` → **`PickupSpotServiceImplTest`**: cubrir add/update/remove
  con asserts de retorno / estado (fake DAO), ownership unhappy paths con `assertThrows`. Sin `verify`.
  Incluir el guard + cascade de `removeSpot` (fakes de ambos DAOs):
  - happy path → el spot no es único de ningún producto (`countProductsOfferingOnlySpot == 0`) → el spot del
    catálogo queda `active = false` **y** sus filas en la puente quedan `active = false` (cascade).
  - unhappy path → `countProductsOfferingOnlySpot > 0` → `assertThrows(PickupSpotInUseException.class, ...)`
    y **nada** cambió (el spot sigue activo y sus ofertas también).
- Nuevo **`ProductPickupSpotServiceImplTest`**: `syncOfferedSpots` con **fake DAO en memoria** (que modele el
  `active` de cada par) cubriendo: insertar nuevo / desactivar quitado / **reactivar previamente quitado** /
  sin cambios / id ajeno rechazado. Más `countProductsOfferingOnlySpot` (único activo → 1; dos spots → 0) y
  `deactivateOfferingsForSpot` (todas las filas del spot quedan inactivas, ninguna borrada).
- `ProductServiceImplTest`: actualizar a las firmas nuevas; borrar tests de `resolveEffectiveAvailability`;
  agregar test de que `createProduct` con `newSpots` los crea y los ofrece (con mocks de los dos servicios de
  spots, asertando el `Product` devuelto / sus `pickupSpots`). No `verify`.
- `UserServiceImplTest`: si el gate de publicación se movía por ahí, actualizarlo a `PICKUP_SPOTS`.

---

## Verificación

```bash
mvn test -pl services -q
mvn -q -pl service-contracts,services clean compile
```

---

## Desviaciones de implementación (lo que cambió respecto a este plan)

> **Estado: IMPLEMENTADA ✅** — persistencia 391 + services 396 tests en verde. Diferencias reales vs. lo planeado:

1. **`NewPickupSpotInput` → `NewPickupSpotDto`** (en `service-contracts/.../services/dto/`), por convención `*Dto`
   del proyecto. Ya reflejado arriba.
2. **Ciclo de beans `PickupSpotService` ↔ `ProductPickupSpotService`.** Se inyectan mutuamente (uno para el
   guard/cascade de `removeSpot`, el otro para validar el catálogo en `syncOfferedSpots`). Se rompe con
   **`@Lazy`** sobre `ProductPickupSpotService` en `PickupSpotServiceImpl` (mismo patrón que `@Lazy ReviewService`
   en `ProductServiceImpl`). El plan mencionaba la dependencia servicio→servicio pero no el `@Lazy`.
3. **`userHasAnySpot`** se implementó como `!pickupSpotDao.findActiveByUserId(userId).isEmpty()` (sin método
   `count`/`exists` dedicado en el DAO). El catálogo es chico, así que es aceptable.
4. **`RentServiceImpl.toManageView`:** se quitó `resolveEffectiveAvailability` y, por ahora,
   `providerAvailability = null` (la vista de manage no muestra horario hasta la Etapa 06, que cablea la lista
   de spots ofrecidos). Se borró dead code colateral (`MANAGE_TIME_FMT`, import `TimeRange`).
5. **`getProductForForm`** también hidrata `pickupSpots` (además de `getProductById`/`getProductDetail`): son
   **3** sitios de hidratación, no 2.
6. **Tests — `count...`/`deactivateOfferingsForSpot` NO se testean a nivel servicio.** En
   `ProductPickupSpotServiceImpl` son **passthroughs** puros al DAO; por la regla de la cátedra ("si el service
   solo llama al DAO, no se testea") el `ProductPickupSpotServiceImplTest` cubre **solo `syncOfferedSpots`** (la
   pieza con lógica). El DAO test ya cubre el `count` y el cascade.
7. **`PickupSpotServiceImplTest` usa un fake de `ProductPickupSpotService`** (no "ambos DAOs" como decía el
   plan): `PickupSpotServiceImpl` depende del **servicio** `ProductPickupSpotService`, no de su DAO, así que el
   guard/cascade de `removeSpot` se prueba con un fake del servicio que registra los `deactivateOfferingsForSpot`
   y devuelve un `count` configurable (estado observable, sin `Mockito.verify`).
8. **`PickupSpot.getUserId()`** (conveniencia, espeja `Product.getProviderId()`) se agregó en la Etapa 02 y lo
   usa el chequeo de ownership de `PickupSpotServiceImpl`.

> **Siguiente:** [Etapa 05 — Forms & validación](05-forms-validation.md).
