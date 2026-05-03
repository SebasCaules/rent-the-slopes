# Plan: Exact Collection Assertions in Persistence Tests

1. Add the testing rule to `AGENTS.md`.
2. Update favorite fixtures so a test can assert an exact favorite set.
3. Replace partial `contains(...)` assertions where the method returns a complete collection.
4. Audit persistence tests for similar collection assertion issues.
5. Run the persistence test suite.
