## Review Pagination Test Conventions

1. Align `ReviewJdbcDaoTest` paginated `findByProductId` tests with `docs/testing.md`.
2. Use `PAGE_SIZE = 2` and fixture-only read arrangements from `populator.sql`.
3. Assert pagination metadata and exact ordered content IDs in every paginated scenario.
4. Add the missing second-page-empty scenario for a product whose total reviews fit in one page.
