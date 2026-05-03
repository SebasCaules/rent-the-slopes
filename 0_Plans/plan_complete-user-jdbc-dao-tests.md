# Plan: complete UserJdbcDao persistence tests

## Goal

Add missing `UserJdbcDaoTest` coverage for uncovered public DAO methods and simple branches.

## Steps

1. Compare `UserJdbcDao` public methods with existing tests.
2. Add read-method tests using only `populator.sql`.
3. Add write-method tests using `JdbcTestUtils.countRowsInTableWhere` assertions.
4. Run `UserJdbcDaoTest` through Maven with reactor dependencies.
