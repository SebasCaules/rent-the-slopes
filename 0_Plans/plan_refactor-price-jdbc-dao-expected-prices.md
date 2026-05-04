# Plan: Refactor PriceJdbcDaoTest expected prices

1. Inspect all `PriceJdbcDaoTest` assertions and identify read-method expected values.
2. Add fixture-specific constants for populator price amounts and timestamps.
3. Move expected `Price` objects or expected lists into Arrange sections.
4. Replace field-by-field read-method assertions with full expected/result assertions.
5. Run the persistence tests.
