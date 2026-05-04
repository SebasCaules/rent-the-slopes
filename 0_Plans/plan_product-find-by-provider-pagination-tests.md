# Plan: Product findByProvider Pagination Tests

## Goal

Bring `ProductJdbcDaoTest` pagination coverage for `findByProvider(Long, int, int)` in line with `docs/testing.md`.

## Steps

1. Review the current test fixtures in `populator.sql` and the DAO query ordering/filtering.
2. Replace/rename paginated `findByProvider` tests so they cover the applicable no-filter pagination scenarios:
   - first page with no matches;
   - first page with matches;
   - second page with matches when total count is greater than `PAGE_SIZE`;
   - second page empty when total count is less than or equal to `PAGE_SIZE`.
3. Assert `pageNumber`, `pageSize`, `totalCount`, and exact ordered content IDs in every scenario.
4. Run the targeted persistence test class.
