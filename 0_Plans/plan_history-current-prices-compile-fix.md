# History Current Prices Compile Fix

## Goal

Fix the webapp compilation failure caused by `HistoryController` calling `PriceService#getCurrentPricesMap(List<Product>)` when that method is missing from the service contract.

## Plan

1. Add the missing method to the `PriceService` interface.
2. Implement it in `PriceServiceImpl` by extracting product IDs and delegating to the existing effective-price lookup for `LocalDate.now()`.
3. Add focused service tests for the new method.
4. Run the relevant Maven build to verify the webapp compiles.
