# Plan: Exact Reset Token Expiration Assertion

1. Update `testSetResetToken` to use a deterministic expiration timestamp.
2. Assert `reset_token_expiration` equals the arranged value.
3. Run the focused `UserJdbcDaoTest`.
