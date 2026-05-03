# Plan: Align All Persistence Tests

1. Audit every test class under `persistence/src/test/java`.
2. Identify violations of persistence test conventions from `AGENTS.md`.
3. Patch tests to use AAA inputs, populator-only read fixtures, exact write assertions, table constants, and SQL string helpers.
4. Run the full persistence test suite.
