# Plan: persistence sqlString and findBy ordering conventions

## Goal

Apply the persistence test conventions for SQL string literals and `findBy...` test ordering across the suite.

## Steps

1. Document `sqlString(...)` usage and `findBy...WhenExists` before `findBy...WhenNotExists` in `AGENTS.md`.
2. Add/use `sqlString(...)` in persistence tests that build SQL conditions with string literals.
3. Rename/reorder paired `findBy...` tests so `WhenExists` appears before `WhenNotExists`.
4. Run the persistence test suite.
