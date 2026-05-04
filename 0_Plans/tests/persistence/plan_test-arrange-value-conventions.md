# Plan: test arrange value conventions

## Goal

Make missing-value lookup tests declare their search value in `Arrange`, and document email test-value conventions.

## Steps

1. Update `UserJdbcDaoTest` missing lookup tests to declare search values before `Exercise`.
2. Keep email test values lowercase and without placeholder brackets.
3. Update `AGENTS.md` to require this convention for future tests.
4. Run the affected test class.
