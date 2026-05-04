# Plan: Reduce product populator fixtures

1. Remove redundant product fixtures from `populator.sql`.
2. Renumber remaining product IDs so the `products` insert is incremental.
3. Update foreign-key references in `populator.sql`.
4. Update persistence test constants and direct product ID references.
5. Run the focused persistence tests where possible.
