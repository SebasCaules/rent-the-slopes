# Plan: unit test boundaries

## Goal

Ensure DAO and service tests validate only the unit under test and do not use another method of the same class as an assertion helper.

## Steps

1. Audit `persistence/src/test` and `services/src/test` for tests that call multiple methods on the same SUT.
2. Replace cross-method DAO assertions with direct database assertions through `JdbcTemplate`.
3. Update `AGENTS.md` with an explicit rule forbidding same-SUT method calls in test assertions.
4. Run the affected test class and the broader persistence/services test suites when feasible.
