## Block Status Fixture Tests

1. Add incremental product, price, block, and rent fixtures for the requested rent statuses.
2. Keep read tests fixture-only and avoid arranging data with `JdbcTemplate`.
3. Add `BlockJdbcDaoTest` cases for rejected/final statuses returning empty and approved returning the block.
4. Run the focused block DAO test and report any unrelated compile blockers.
