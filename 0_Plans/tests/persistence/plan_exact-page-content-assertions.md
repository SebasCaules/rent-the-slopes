# Plan: Exact Page Content Assertions

1. Add the pagination content assertion rule to `AGENTS.md`.
2. Update favorite pagination tests to declare and compare expected page content.
3. Audit DAO tests for paginated methods that only assert size/total without content identity.
4. Run the persistence test suite.
