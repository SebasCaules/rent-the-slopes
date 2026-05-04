# Plan: Reorder price populator fixtures

1. Reorder `prices` rows in `populator.sql` by `product_id`.
2. Renumber price IDs so they are incremental in the same order.
3. Update persistence tests that assert price IDs.
4. Run the persistence tests.
