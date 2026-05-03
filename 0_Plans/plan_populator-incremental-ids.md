## Populator Incremental IDs

1. Renumber fixture IDs in `rents` and `reviews` so each table is incremental without gaps.
2. Update dependent foreign keys in `populator.sql`, including review `rent_id` and reminder update.
3. Update persistence tests that reference the old rent/review fixture IDs.
4. Run focused persistence tests where possible and report any unrelated blockers.
