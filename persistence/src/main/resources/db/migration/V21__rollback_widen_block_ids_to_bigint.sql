-- Rollback de la migración previa que amplió blocks.id y rents.block_id a BIGINT.
-- Decisión de la cátedra (2026-05-12): Flyway es la única fuente de verdad del schema;
-- Hibernate corre en hbm2ddl=validate. El mismatch INTEGER↔BIGINT con la entidad Block
-- se resuelve del lado Java (campos Integer + Math.toIntExact / longValue en los bordes),
-- no widening el schema.
--
-- Si la DB ya tenía BIGINT desde la migración anterior, esto la revierte; si no, los
-- ALTER son no-ops (PG permite cambiar el tipo a sí mismo).

ALTER TABLE rents ALTER COLUMN block_id TYPE INTEGER USING block_id::INTEGER;
ALTER TABLE blocks ALTER COLUMN id TYPE INTEGER USING id::INTEGER;
