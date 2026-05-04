# Plan: Align Test Schema With Flyway

1. Compare `persistence/src/test/resources/schema.sql` with all Flyway migrations.
2. Patch the HSQLDB test schema to match the final table structure, constraints, and foreign keys.
3. Run persistence tests that load the test schema.
4. Mark the resolved schema file in Git if needed.
