# 04 — Servicio (reconcile + hidratación + integración)

> **Pre-requisito:** sub-planes 02 + 03.
> **Acoplado con 02 + 03** — al cerrar este sub-plan el build vuelve a compilar y los tests quedan verdes.
> Contexto y algoritmo de reconcile: [`00-index.md`](00-index.md).

## 1. Contrato `service-contracts/.../ProductDeliverySpotService.java`

```java
public interface ProductDeliverySpotService {
    /** Reconcilia los spots del producto contra la lista deseada (estrategia insertar-siempre:
     *  quitadas → soft delete; agregadas → INSERT activo). Devuelve los spots activos resultantes. */
    List<ProductDeliverySpot> syncDeliverySpots(Long productId, List<String> desiredDescriptions);

    List<ProductDeliverySpot> findActiveByProductId(Long productId);
}
```

## 2. `services/.../ProductDeliverySpotServiceImpl.java`

- `@Service`, inyecta **solo** `ProductDeliverySpotDao`.
- `syncDeliverySpots` — `@Transactional` (write). Implementa el algoritmo *insertar-siempre* del índice:
  - `normalize(desired)`: `trim`, descartar blancos/null (el dedupe ya lo hizo el validador del form).
  - cargar `currentActives = findActiveByProductId(productId)`; armar `currentDescs`.
  - **quitadas**: por cada activa cuya descripción **no** está en deseadas → `deactivate(spot.getId())`.
  - **agregadas**: por cada deseada que **no** está en `currentDescs` → `create(productId, desc)`.
  - retornar `findActiveByProductId(productId)`.
  - `LOGGER.info("Delivery spots synced productId={} created={} deactivated={}", ...)` — **sin** descripciones (texto libre = dato de usuario), solo ids/counts.
- `findActiveByProductId` — `@Transactional(readOnly = true)`. Passthrough → **no** se testea en services.

## 3. `ProductServiceImpl` — integración

- Inyectar `ProductDeliverySpotService` (servicio→servicio para otro agregado; **no** el DAO de spots).
- `createProduct` (`:236`): `shell.replaceDeliverySpots(...)` →
  `deliverySpotService.syncDeliverySpots(shell.getId(), deliverySpots != null ? deliverySpots : List.of());`
- `updateProduct` (`:318`): `managed.replaceDeliverySpots(...)` →
  `deliverySpotService.syncDeliverySpots(productId, deliverySpots != null ? deliverySpots : List.of());`
  - Revisar si `managed` (cargado en `:315`) sigue haciendo falta solo para `setAvailabilityOverride`; si sí, mantenerlo únicamente para eso.
- **Hidratación read** — `rebuild` (`:725`) deja de llamar `replaceDeliverySpots`; el read-model recibe los spots activos. Espejar exactamente cómo se inyectan `images`:
  - donde se arma el `Product` de detalle/edición (`getProductById` / `getProductDetail`), setear `product.setDeliverySpots(deliverySpotService.findActiveByProductId(product.getId()));`.
  - ⚠️ **No** hidratar spots en métodos de catálogo/listado paginado (no se muestran ahí) → evita N+1.

## 4. Tests `services/src/test/.../ProductDeliverySpotServiceImplTest.java`

Mockito sobre `ProductDeliverySpotDao`. **Sin `verify`/`spy`** — assert por el **valor de retorno** de `syncDeliverySpots`.

> `findActiveByProductId` se stubea dos veces (estado inicial y final). Con Mockito: `when(...).thenReturn(inicial, final)` o stubs separados según el flujo.

- `testSyncWhenAddingNewReturnsActivesIncludingNew` — inicial `[A]`; deseados `["A","B"]`; final stub→`[A,B]`; assert retorno `[A,B]` (B se creó, A no-op).
- `testSyncWhenRemovingDeactivates` — inicial `[A,B]`; deseados `[A]`; final→`[A]` (B desactivada).
- `testSyncWhenReaddingPreviouslyDeletedInsertsNew` — inicial `[]` (la vieja A está inactiva, no la ve `findActiveByProductId`); deseados `[A]`; final→`[A]` (se **inserta** una A nueva, no se reactiva).
- `testSyncWhenUnchangedIsNoOp` — inicial `[A]`; deseados `[A]`; final→`[A]` (ni crea ni desactiva).
- `testSyncWhenEmptyDesiredDeactivatesAll` — inicial `[A]`; deseados `[]`; final→`[]`.

> Reconcile = lógica con ramas → se testea. `findActiveByProductId` passthrough → no.

## Verificación

```bash
mvn clean test
```
Todo el build verde (cierra el acople 02+03+04).
