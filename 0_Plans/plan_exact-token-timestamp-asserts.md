# Plan: Exact Token Timestamp Assertions

1. Update `testSetVerificationToken` to use deterministic timestamp inputs.
2. Assert persisted token timestamps equal the arranged values instead of only checking `IS NOT NULL`.
3. Document the persistence test rule in `AGENTS.md`.
4. Run the focused `UserJdbcDaoTest`.
