# [M2] Status enum hardcoded como string en SQL — MEDIA

> Auditor: Claudio. Severidad: **MEDIA**. Tiempo estimado: 30-45 min.
> Dependencias: ninguna.

---

## 1. ANÁLISIS DE FALLA

Cuatro queries SQL embeben strings literales que **deberían venir de un enum**:

- `BlockJdbcDao.java:65` — `'PENDING', 'APPROVED', 'PAYMENT_PENDING', 'PAYMENT_ACCEPTED'` literal en `getBlocksByProductId`.
- `RentJdbcDao.java:82` — `'CANCELLED', 'PAYMENT_CANCELLED'` literal en `hasConflictingRent`.
- `PublicationJdbcDao.java:117` — `'DELETED'` literal en `findByProvider`.
- `PublicationJdbcDao.java:124` — `'ACTIVE'` literal en `findByLocation`.
- (`PublicationJdbcDao.java:312` — flagged también; verificar al implementar si está en otra query.)

El problema:

1. **Sincronización rota con el enum.** Si mañana se renombra `PAYMENT_PENDING` a `PAYMENT_AWAITING_PROOF` en `RentStatus.java`, el compilador no marca error en estas queries. La app se rompe en runtime cuando alguien intenta listar rents.
2. **Type safety perdido.** Cualquier typo (`'PYMENT_PENDING'`) compila y revienta en runtime sin warning.
3. **Difícil refactorizar.** Buscar usos del enum no encuentra estas queries.

PAW_Directives §1: *"Para persistencia, usar `.name()` directamente: coincide exactamente con el texto en la BD, no hay lowercasing ni transformación."* La forma correcta es **parametrizar** las queries con `RentStatus.X.name()`.

Hay sin embargo una sutileza: las queries con `IN (...)` requieren **expandir el número de placeholders** según la lista. SQL no acepta `IN (?)` con un array directamente vía JdbcTemplate (sí con `NamedParameterJdbcTemplate`). Las opciones son:
1. Hardcodear la lista de placeholders — `IN (?, ?, ?, ?)` — y pasar `RentStatus.PENDING.name(), RentStatus.APPROVED.name(), ...` como varargs.
2. Construir el string `IN (?, ?, ?, ?)` dinámicamente según el tamaño de la colección.
3. Usar `NamedParameterJdbcTemplate` con `:statuses` y un `Map<String, Object>` con la lista.

La opción más limpia para listas pequeñas y conocidas es (1).

## 2. CONTEXTO DEL CÓDIGO ACTUAL

Archivo: `persistence/src/main/java/ar/edu/itba/paw/persistence/BlockJdbcDao.java` (línea 60-66)
```java
@Override
public List<Block> getBlocksByProductId(final Long productId) {
    return jdbcTemplate.query(
            "SELECT b.* FROM blocks b " +
            "JOIN rents r ON r.block_id = b.id " +
            "WHERE b.product_id = ? " +
            "AND r.status IN ('PENDING', 'APPROVED', 'PAYMENT_PENDING', 'PAYMENT_ACCEPTED')",
            BLOCK_ROW_MAPPER, productId);
}
```

Archivo: `persistence/src/main/java/ar/edu/itba/paw/persistence/RentJdbcDao.java` (línea 76-91)
```java
@Override
public boolean hasConflictingRent(final Long productId, final LocalDate startDate, final LocalDate endDate) {
    final Integer count = jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM rents r " +
            "JOIN blocks b ON b.id = r.block_id " +
            "WHERE r.product_id = ? " +
            "AND r.status NOT IN ('CANCELLED', 'PAYMENT_CANCELLED') " +
            "AND b.block_from <= ? " +
            "AND b.block_to >= ?",
            Integer.class,
            productId,
            java.sql.Date.valueOf(endDate),
            java.sql.Date.valueOf(startDate)
    );
    return count != null && count > 0;
}
```

Archivo: `persistence/src/main/java/ar/edu/itba/paw/persistence/PublicationJdbcDao.java` (líneas 115-126)
```java
@Override
public List<Publication> findByProvider(final Long providerId) {
    return jdbcTemplate.query(
            "SELECT * FROM products WHERE provider_id = ? AND status != 'DELETED' ORDER BY id",
            this::mapPublication, providerId);
}

@Override
public List<Publication> findByLocation(final Location location) {
    return jdbcTemplate.query(
            "SELECT * FROM products WHERE location = ? AND status = 'ACTIVE' ORDER BY id",
            this::mapPublication, location.name());
}
```

(El TODO también menciona línea 312. Verificar al implementar — probablemente sea una query de `findByCriteria` para `searchCatalog`.)

## 3. OBJETIVOS DE INTERVENCIÓN

- `persistence/src/main/java/ar/edu/itba/paw/persistence/BlockJdbcDao.java` — parametrizar el `IN (...)` con `RentStatus.X.name()`.
- `persistence/src/main/java/ar/edu/itba/paw/persistence/RentJdbcDao.java` — parametrizar el `NOT IN (...)`.
- `persistence/src/main/java/ar/edu/itba/paw/persistence/PublicationJdbcDao.java` — parametrizar `'DELETED'` y `'ACTIVE'` con `ProductStatus.DELETED.name()` y `ProductStatus.ACTIVE.name()`.

## 4. PASOS DE REFACTORIZACIÓN

### Paso 4.1 — `BlockJdbcDao.getBlocksByProductId`

Archivo: `persistence/src/main/java/ar/edu/itba/paw/persistence/BlockJdbcDao.java`

ANTES (líneas 59-67):
```java
@Override
public List<Block> getBlocksByProductId(final Long productId) {
    return jdbcTemplate.query(
            "SELECT b.* FROM blocks b " +
            "JOIN rents r ON r.block_id = b.id " +
            "WHERE b.product_id = ? " +
            "AND r.status IN ('PENDING', 'APPROVED', 'PAYMENT_PENDING', 'PAYMENT_ACCEPTED')",
            BLOCK_ROW_MAPPER, productId);
}
```

DESPUÉS:
```java
@Override
public List<Block> getBlocksByProductId(final Long productId) {
    return jdbcTemplate.query(
            "SELECT b.* FROM blocks b " +
            "JOIN rents r ON r.block_id = b.id " +
            "WHERE b.product_id = ? " +
            "AND r.status IN (?, ?, ?, ?)",
            BLOCK_ROW_MAPPER,
            productId,
            RentStatus.PENDING.name(),
            RentStatus.APPROVED.name(),
            RentStatus.PAYMENT_PENDING.name(),
            RentStatus.PAYMENT_ACCEPTED.name());
}
```

Imports a agregar:
```java
import ar.edu.itba.paw.models.enums.RentStatus;
```

### Paso 4.2 — `RentJdbcDao.hasConflictingRent`

Archivo: `persistence/src/main/java/ar/edu/itba/paw/persistence/RentJdbcDao.java`

ANTES (líneas 77-89):
```java
final Integer count = jdbcTemplate.queryForObject(
        "SELECT COUNT(*) FROM rents r " +
        "JOIN blocks b ON b.id = r.block_id " +
        "WHERE r.product_id = ? " +
        "AND r.status NOT IN ('CANCELLED', 'PAYMENT_CANCELLED') " +
        "AND b.block_from <= ? " +
        "AND b.block_to >= ?",
        Integer.class,
        productId,
        java.sql.Date.valueOf(endDate),
        java.sql.Date.valueOf(startDate)
);
```

DESPUÉS:
```java
final Integer count = jdbcTemplate.queryForObject(
        "SELECT COUNT(*) FROM rents r " +
        "JOIN blocks b ON b.id = r.block_id " +
        "WHERE r.product_id = ? " +
        "AND r.status NOT IN (?, ?) " +
        "AND b.block_from <= ? " +
        "AND b.block_to >= ?",
        Integer.class,
        productId,
        RentStatus.CANCELLED.name(),
        RentStatus.PAYMENT_CANCELLED.name(),
        java.sql.Date.valueOf(endDate),
        java.sql.Date.valueOf(startDate)
);
```

(El import de `RentStatus` ya existe en línea 14.)

### Paso 4.3 — `PublicationJdbcDao.findByProvider`

Archivo: `persistence/src/main/java/ar/edu/itba/paw/persistence/PublicationJdbcDao.java`

ANTES (líneas 114-119):
```java
@Override
public List<Publication> findByProvider(final Long providerId) {
    return jdbcTemplate.query(
            "SELECT * FROM products WHERE provider_id = ? AND status != ? ORDER BY id",
            this::mapPublication, providerId);
}
```

(Wait — el archivo actual ya tiene status != 'DELETED'. Reescribimos:)

DESPUÉS:
```java
@Override
public List<Publication> findByProvider(final Long providerId) {
    return jdbcTemplate.query(
            "SELECT * FROM products WHERE provider_id = ? AND status != ? ORDER BY id",
            this::mapPublication, providerId, ProductStatus.DELETED.name());
}
```

### Paso 4.4 — `PublicationJdbcDao.findByLocation`

ANTES (líneas 121-126):
```java
@Override
public List<Publication> findByLocation(final Location location) {
    return jdbcTemplate.query(
            "SELECT * FROM products WHERE location = ? AND status = 'ACTIVE' ORDER BY id",
            this::mapPublication, location.name());
}
```

DESPUÉS:
```java
@Override
public List<Publication> findByLocation(final Location location) {
    return jdbcTemplate.query(
            "SELECT * FROM products WHERE location = ? AND status = ? ORDER BY id",
            this::mapPublication, location.name(), ProductStatus.ACTIVE.name());
}
```

(El import de `ProductStatus` ya existe en línea 13.)

### Paso 4.5 — `PublicationJdbcDao` línea 312 (verificar)

Buscar otras referencias literales:
```bash
grep -n "'ACTIVE'\|'DELETED'\|'PAUSED'" persistence/src/main/java/ar/edu/itba/paw/persistence/PublicationJdbcDao.java
```

Para cada una, mismo patrón: parametrizar con `ProductStatus.X.name()`.

## 5. VERIFICACIÓN POST-FIX

### 5.1 Comandos automáticos

```bash
cd /Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10

# A. Cero literales 'ACTIVE'/'DELETED'/'PAUSED'/'PENDING'/'APPROVED'/'PAYMENT_*' en queries
grep -rn "'\(ACTIVE\|DELETED\|PAUSED\|PENDING\|APPROVED\|REJECTED\|CANCELLED\|PAYMENT_PENDING\|PAYMENT_ACCEPTED\|PAYMENT_CANCELLED\|PAYMENT_EXPIRED\|EXPIRED\)'" persistence/src/main/java/
# Esperado: 0 matches

# B. Cada query usa .name() del enum
grep -rn "RentStatus\..*\.name()\|ProductStatus\..*\.name()" persistence/src/main/java/
# Esperado: matches en BlockJdbcDao, RentJdbcDao, PublicationJdbcDao

# C. Compila + tests (los tests de DAO verifican el comportamiento)
mvn -q clean compile
mvn -q test -pl persistence
mvn -q test
```

### 5.2 Pruebas manuales (con `mvn jetty:run`)

| # | Acción | Pre-fix | Post-fix |
|---|--------|---------|----------|
| 1 | `GET /products/{id}` ver fechas bloqueadas en calendar | OK | OK |
| 2 | `GET /my-listings` (provider con productos eliminados) | productos DELETED no aparecen | productos DELETED no aparecen |
| 3 | `GET /catalog?location=bariloche` | solo ACTIVE aparecen | solo ACTIVE aparecen |
| 4 | Crear 2 rents superpuestos en fechas — segundo debería rechazar | rechaza | rechaza |
| 5 | Cancelar rent y crear otro en mismas fechas | acepta (cancelados no cuentan) | acepta |

### 5.3 Tests a agregar

Tests existentes deberían cubrir esto. Si no existen, agregar:
```java
@Test
public void testHasConflictingRentWhenExistingRentCancelledThenNoConflict() {
    // 1. Arrange — insertar rent CANCELLED en BD
    // 2. Exercise
    final boolean conflict = rentDao.hasConflictingRent(productId, sameStart, sameEnd);
    // 3. Assert
    Assertions.assertFalse(conflict);
}

@Test
public void testFindByProviderWhenProductDeletedThenExcluded() {
    // 1. Arrange — insertar product con status=DELETED
    // 2. Exercise
    final List<Publication> result = publicationDao.findByProvider(providerId);
    // 3. Assert
    Assertions.assertTrue(result.stream().noneMatch(p -> p.getId().equals(deletedId)));
}
```

## 6. RIESGOS Y EDGE CASES

- **HSQLDB y `IN (?, ?, ?, ?)`**. HSQLDB con `sql.syntax_pgs=true` soporta esta sintaxis sin problemas.
- **Renames del enum**. Después del fix, si alguien renombra `RentStatus.PAYMENT_PENDING` a otro nombre, el compilador marca error en BlockJdbcDao y RentJdbcDao — exactamente lo que queremos.
- **Backwards compatibility de la BD**. La data existente en la columna `status` sigue siendo `'PENDING'`, `'ACTIVE'`, etc. — la query parametrizada produce idéntico SQL final. No hay migración de datos.
- **Coordinación con plan_19_M-SIZE.** M-SIZE arregla otro problema relacionado en `PublicationJdbcDao` (Size enum). Aplicar M2 primero (más simple), después M-SIZE (requiere migración).
- **Coordinación con plan_22_M-DB.** Si M-DB aplica los CHECKs en HSQLDB schema, las queries parametrizadas siguen funcionando idénticas.

## 7. DEFINICIÓN DE HECHO

- [ ] `BlockJdbcDao.getBlocksByProductId` usa `RentStatus.X.name()` (no literales).
- [ ] `RentJdbcDao.hasConflictingRent` usa `RentStatus.X.name()` (no literales).
- [ ] `PublicationJdbcDao.findByProvider` usa `ProductStatus.DELETED.name()`.
- [ ] `PublicationJdbcDao.findByLocation` usa `ProductStatus.ACTIVE.name()`.
- [ ] Cero literales status en queries (verificado con grep).
- [ ] `mvn clean compile` pasa.
- [ ] `mvn test` pasa.
- [ ] Manual: todos los flujos de catalog/listings/rents siguen funcionando.
