# Plan: user findByIds persistence tests

## Goal

Add persistence tests for `UserJdbcDao.findByIds` covering no matches, partial matches, and full matches.

## Steps

1. Reuse existing `populator.sql` users as fixtures.
2. Add `testFindByIdsWhenNoMatch`, `testFindByIdsWhenSomeMatch`, and `testFindByIdsWhenAllMatch` to `UserJdbcDaoTest`.
3. Validate returned users with assertions only; do not insert read-test data manually.
4. Run the affected persistence test class.
