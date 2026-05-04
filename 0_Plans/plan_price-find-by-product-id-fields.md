# Plan: Price findByProductId field assertions

1. Inspect `PriceJdbcDaoTest` and the price fixtures used by `testFindByProductIdWhenExists`.
2. Declare the expected `Price` values in the Arrange section.
3. Assert every returned `Price` field against the expected values.
4. Run the focused persistence test.
