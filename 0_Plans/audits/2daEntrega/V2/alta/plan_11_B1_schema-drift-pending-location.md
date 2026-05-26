# [B1] Schema drift: `chk_product_status` sin `PENDING_LOCATION` — ALTA

> Severidad: **ALTA**. Tiempo: 5 min.

## Problema

`persistence/src/test/resources/schema.sql:87` declara `chk_product_status` con los valores válidos de `ProductStatus`, pero NO incluye `PENDING_LOCATION` (introducido por V29 cuando se agregaron locations dinámicas). Cualquier test que inserte un producto con ese estado falla con check constraint violation.

## Fix

Localizar la línea 87 (`CHECK (status IN ('ACTIVE', 'PAUSED', 'DELETED'))` o similar) y agregar `'PENDING_LOCATION'`:

```sql
CHECK (status IN ('ACTIVE', 'PAUSED', 'DELETED', 'PENDING_LOCATION'))
```

## Verificación

```bash
grep -n "chk_product_status\|status IN" persistence/src/test/resources/schema.sql
# (esperado: PENDING_LOCATION presente en el CHECK)

mvn test -pl persistence
```

## Justificación

- `docs/setup.md` §"Schema parity"
- `docs/testing.md` §"Schema parity"
