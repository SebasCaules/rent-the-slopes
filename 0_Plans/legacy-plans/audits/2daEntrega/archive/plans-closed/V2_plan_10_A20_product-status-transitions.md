# [A20] `updateStatus` sin validar transitions — ALTA

> Severidad: **ALTA**. Tiempo: 30 min.

## Problema

`ProductServiceImpl.updateStatus:276-281` cambia el status sin validar la transición. POST manual a `/products/{id}/status` con `status=ACTIVE` revive un producto `DELETED`. La UI esconde el toggle pero el endpoint queda abierto.

## Fix

Definir el state machine en código:

```java
private static final Map<ProductStatus, Set<ProductStatus>> VALID_TRANSITIONS = Map.of(
    ProductStatus.ACTIVE,  EnumSet.of(ProductStatus.PAUSED, ProductStatus.DELETED),
    ProductStatus.PAUSED,  EnumSet.of(ProductStatus.ACTIVE, ProductStatus.DELETED),
    ProductStatus.DELETED, EnumSet.noneOf(ProductStatus.class)  // terminal
);

@Override
@Transactional
public void updateStatus(final Long productId, final Long userId, final ProductStatus newStatus) {
    final Product product = getOwnedProduct(productId, userId);
    final ProductStatus current = product.getStatus();
    if (!VALID_TRANSITIONS.get(current).contains(newStatus)) {
        throw new InvalidStateTransitionException(
            "Invalid transition " + current + " -> " + newStatus);
    }
    productDao.updateStatus(productId, newStatus);
    LOGGER.info("Product status transition productId={} {} -> {}", productId, current, newStatus);
}
```

`InvalidStateTransitionException` en `service-contracts/exceptions/`, mapped en `GlobalExceptionHandler` a 400 o 409.

## Archivos afectados

- `services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java:276-281`
- `service-contracts/.../InvalidStateTransitionException.java` (nuevo)
- `webapp/.../GlobalExceptionHandler.java` — mapear nueva exception

## Verificación

- Test: producto DELETED + POST con ACTIVE → `InvalidStateTransitionException`.
- Test: producto ACTIVE + POST con PAUSED → OK.

## Justificación

- `docs/domain-and-layering.md` §"State machines"
- `docs/anti-patterns.md` §"State transitions sin validar"
