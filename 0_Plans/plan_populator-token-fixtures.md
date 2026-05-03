# Plan: Populator Token Fixtures

1. Move read-test token fixtures for users into `persistence/src/test/resources/populator.sql`.
2. Update `UserJdbcDaoTest` so token lookup tests only reference populator data in Arrange.
3. Update `AGENTS.md` to require read-test preconditions to be present in `populator.sql`.
4. Run the focused persistence test class.
