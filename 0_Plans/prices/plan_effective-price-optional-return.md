# Plan: Return Optional<Price> from getEffectivePriceAt / findEffectivePriceAt

## Goal

Make `Product.getEffectivePriceAt` and `Product.findEffectivePriceAt` return `Optional<Price>` instead of a nullable `Price`, while keeping business logic (the invariant that a product always has a price) out of controllers and DTOs.

## Motivation

- Returning a nullable `Price` hides the possibility of absence; `Optional<Price>` makes it explicit in the type.
- The `.orElseThrow()` call encodes a business rule ("a product always has a current price"). That rule belongs in the service layer, not in controllers or DTOs.

## Changes

### 1. `models` — `Product.java`
- Change return type of `getEffectivePriceAt(LocalDate)` to `Optional<Price>`.
- Change return type of `findEffectivePriceAt(List<Price>, LocalDate)` to `Optional<Price>`.
- Return `Optional.empty()` when the list is null/empty; wrap the resolved price in `Optional.of(...)`.

### 2. `service-contracts` — `PriceService.java`
- Add new method: `Price getEffectivePriceAt(Product product, LocalDate date)`.
- This is the authoritative enforcement point of the domain invariant (always returns a non-null `Price`).

### 3. `services` — `PriceServiceImpl.java`
- Implement `getEffectivePriceAt`: delegates to `product.getEffectivePriceAt(date).orElseThrow(...)`.
- The `IllegalStateException` message includes `productId` and `date` for diagnosability.

### 4. `webapp` — `EditProductController.java`
- Replace both `product.getEffectivePriceAt(...).orElseThrow()` calls with `priceService.getEffectivePriceAt(product, LocalDate.now())`.
- Remove the `currentPrice != null` guard that was previously needed.

### 5. `webapp` — `RentManageView.java` (DTO)
- Remove internal price resolution from the `of()` factory method.
- Add `Price currentPrice` as an explicit parameter to `of()`.

### 6. `webapp` — `RentRequestController.java`
- In `buildManageView`, resolve the price via `priceService.getEffectivePriceAt(product, LocalDate.now())` before constructing the DTO.
- Pass the resolved price to `RentManageView.of(...)`.

### 7. `services` — `ProductServiceImplTest.java`
- Update assertions that called `result.getEffectivePriceAt(LocalDate.now()).getAmount()` to add `.orElseThrow()` before `.getAmount()`.

## Invariant

Per the domain rules in `docs/domain-and-layering.md`:
> Every `Product` always has a current `Price`. DAO/service/test code never has to handle a publication without a price.

The new `PriceService.getEffectivePriceAt` is the single place that enforces this rule.
