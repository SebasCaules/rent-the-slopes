# Plan: Resolve Price/Product Persistence Test Conflicts

1. Reconcile the merged price schema with nullable `price_to` and no `is_special` column.
2. Extend `populator.sql` with read-test fixtures for `PriceJdbcDaoTest` without affecting active catalog counts.
3. Rewrite `PriceJdbcDaoTest` so read tests use only populator data and write tests assert exact persisted state.
4. Rewrite `ProductJdbcDaoTest` to remove merge artifacts and follow the same persistence test conventions.
5. Run focused persistence tests for price and product DAOs.
