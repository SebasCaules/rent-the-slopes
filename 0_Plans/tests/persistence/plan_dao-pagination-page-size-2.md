# DAO pagination tests page size 2

## Context

`docs/testing.md` now requires DAO pagination tests to use `private static final int PAGE_SIZE = 2;`.
Several persistence tests still use larger page sizes and `populator.sql` contains repeated fixture rows mostly to exercise pagination with page size 12.

## Plan

1. Update DAO pagination tests to declare and use `PAGE_SIZE = 2`.
2. Expand paginated DAO method coverage to the scenarios required by `docs/testing.md`, using exact ordered content ID assertions and metadata assertions.
3. Let `ProductJdbcDaoTest` construct `CatalogCriteria` with a test page size while preserving production defaults.
4. Reduce repeated pagination-only rows in `persistence/src/test/resources/populator.sql` where they are no longer needed.
5. Run focused persistence tests for the changed DAO classes.
