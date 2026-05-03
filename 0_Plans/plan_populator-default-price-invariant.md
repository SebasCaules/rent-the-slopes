## Populator Default Price Invariant

1. Add a valid default price (`price_from < today`, `price_to = NULL`) for every product in `populator.sql`.
2. Remove impossible price-test assumptions such as products with no prices or only non-default prices.
3. Update price DAO tests so negative cases use non-existent product IDs instead of invalid product fixtures.
4. Document the invariant in `docs/testing.md` for future populator additions.
5. Run focused tests if the module compiles.
