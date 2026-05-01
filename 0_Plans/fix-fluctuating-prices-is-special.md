# Fix: `is_special` flag para resolución correcta de precios

## Problema

Al publicar un producto con precio default y special prices en el mismo formulario, todos los INSERTs en `prices` ocurren dentro de la misma transacción. PostgreSQL devuelve `NOW()` como el timestamp de inicio de la transacción — idéntico para todas las filas. El plan original dependía de que "insertado primero → `inserted_at` más viejo", lo cual no funciona dentro de una misma transacción.

**Consecuencia:** el precio efectivo para una fecha cubierta por un special price podía resolverse incorrectamente al default price.

**Nota:** `clock_timestamp()` (que sí avanza dentro de una transacción) fue descartado por incompatibilidad con HSQLDB (usado en tests).

## Solución elegida: columna `is_special BOOLEAN`

Agregar `is_special BOOLEAN NOT NULL DEFAULT FALSE` a la tabla `prices`. El ordering de resolución pasa de `ORDER BY inserted_at DESC` a `ORDER BY is_special DESC, inserted_at DESC`.

- `is_special = false`: precio por defecto, `price_to = '9999-12-31'`
- `is_special = true`: cualquier fila con rango finito (precio especial o restauración al monto default)

**Los special prices siempre ganan sobre el default price, independientemente del `inserted_at`.**
El `inserted_at` sigue siendo el tie-breaker entre filas del mismo tipo (p.ej., dos ediciones de un mismo slot especial en transacciones distintas).

## Casos edge correctamente cubiertos

| Escenario | Resultado |
|-----------|-----------|
| Publish: default + specials en mismo TX | Special (`is_special=true`) gana sobre default (`is_special=false`) ✓ |
| Edit: nueva special row | `inserted_at DESC` dentro de `is_special=true` ✓ |
| Edit: borrar special → restaurar default para esas fechas | Nueva fila finita con `is_special=true` + `inserted_at` más reciente gana sobre la vieja special ✓ |
| Edit: cambiar default price | Nueva fila infinita con `is_special=false`; specials existentes (finitas) siguen ganando ✓ |

## Archivos modificados

| Archivo | Cambio |
|---------|--------|
| `persistence/src/main/resources/db/migration/V14__add_is_special_to_prices.sql` | **NUEVO** — `ALTER TABLE prices ADD COLUMN is_special BOOLEAN NOT NULL DEFAULT FALSE` |
| `persistence/src/test/resources/schema.sql` | Add `is_special BOOLEAN NOT NULL DEFAULT FALSE` a prices |
| `models/.../Price.java` | Add campo `isSpecial`, parámetro en constructor, getter `isSpecial()` |
| `persistence-contracts/.../PriceDao.java` | `createPrice(...)` agrega `boolean isSpecial` |
| `persistence/.../PriceJdbcDao.java` | Row mapper lee `is_special`; `usingColumns` incluye `is_special`; `createPrice` persiste el flag; `findCurrentByProductId` y `findCurrentByProductIds` usan `ORDER BY is_special DESC, inserted_at DESC` |
| `persistence/.../ProductJdbcDao.java` | `EFFECTIVE_PRICE_JOIN` y `CATALOG_SELECT` actualizados; `mapProductForCatalog` lee `price_is_special` |
| `persistence/.../RentJdbcDao.java` | Row mapper interno lee `is_special` |
| `service-contracts/.../PriceService.java` | `createPrice(...)` agrega `boolean isSpecial` |
| `services/.../PriceServiceImpl.java` | Pasa `isSpecial` al DAO |
| `services/.../ProductServiceImpl.java` | `createProduct`: default→`false`, specials→`true`; `updateProduct`: default→`false`, add/modify special→`true`, restore deleted special→`true` |
| `services/.../RentServiceImpl.java` | `computeSegments`: comparador pasa a `comparing(Price::isSpecial).thenComparing(Price::getInsertedAt)` |
| Tests de persistence y services | Constructores `new Price(...)` actualizados con `isSpecial`; mocks de `createPrice` agregan `anyBoolean()` |
