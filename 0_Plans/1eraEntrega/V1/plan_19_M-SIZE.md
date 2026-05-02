# [M-SIZE] `Size.getDisplayName()` se persiste como columna BD — MEDIA

> Auditor: Claudio. Severidad: **MEDIA**. Tiempo estimado: 1-2 h (incluye migración Flyway).
> Dependencias: ninguna técnica. Conviene aplicar después de plan_22_M-DB (que sincroniza el schema HSQLDB con Flyway).

---

## 1. ANÁLISIS DE FALLA

`PublicationJdbcDao` persiste `Size.getDisplayName()` (e.g. `"36.5"`, `"S"`, `"XL"`) en la columna `products.size` y al leer hace `mapSize(String)` que reverse-mapea por displayName.

```java
// PublicationJdbcDao.java:75 (createPublication)
productValues.put("size", size != null ? size.getDisplayName() : null);

// PublicationJdbcDao.java:136 (updateProduct)
size != null ? size.getDisplayName() : null,

// PublicationJdbcDao.java:208-218 (RentJdbcDao tiene su propio mapSize idéntico)
private static Size mapSize(final String displayName) {
    if (displayName == null) return null;
    for (final Size size : Size.values()) {
        if (size.getDisplayName().equals(displayName)) return size;
    }
    throw new IllegalArgumentException("Unknown size display name: " + displayName);
}
```

**Problema 1 — viola PAW_Directives §1**:
> *Para persistencia, usar `.name()` directamente: coincide exactamente con el texto en la BD, no hay lowercasing ni transformación.*

`getDisplayName()` es para **UI**, NO para BD. La regla del proyecto es clara: **ENUM.name() en la BD**.

**Problema 2 — disociación nombre/displayName en tallas numéricas**:

```java
// Size enum
EU_36("eu-36", "36", CategoryGroup.FOOTWEAR),
EU_36_5("eu-36-5", "36.5", CategoryGroup.FOOTWEAR),
EU_37("eu-37", "37", CategoryGroup.FOOTWEAR),
...
```

La BD hoy guarda `"36"`, `"36.5"`, `"37"`. Si mañana el equipo decide que en UI "36.5" debe mostrarse como "36 ½" (texto con fracción), cambian el `displayName` y **toda la data existente se vuelve inválida**: el `mapSize("36.5")` ya no encuentra el enum, lanza `IllegalArgumentException` para todos los productos legacy.

Con `.name()` ("EU_36_5"), el `displayName` puede cambiar libremente sin tocar BD ni migraciones.

**Problema 3 — código duplicado**:

`mapSize` está duplicado en `PublicationJdbcDao` y `RentJdbcDao` (`RentJdbcDao.java:208-218`). Ambos hacen lo mismo. Si se hace el fix sin centralizar, hay que actualizar dos lugares.

**Problema 4 — la columna `products.size` tiene un CHECK** en PostgreSQL (Flyway V1) que probablemente lista los displayName válidos. Si se cambia a `.name()`, el CHECK también necesita migración.

## 2. CONTEXTO DEL CÓDIGO ACTUAL

Archivo: `models/src/main/java/ar/edu/itba/paw/models/enums/Size.java` (33 valores)
```java
public enum Size implements HasDisplayName, HasSlug {
    XXS("xxs", "XXS", CategoryGroup.CLOTHING),
    XS("xs", "XS", CategoryGroup.CLOTHING),
    S("s", "S", CategoryGroup.CLOTHING),
    M("m", "M", CategoryGroup.CLOTHING),
    L("l", "L", CategoryGroup.CLOTHING),
    XL("xl", "XL", CategoryGroup.CLOTHING),
    XXL("xxl", "XXL", CategoryGroup.CLOTHING),
    EU_36("eu-36", "36", CategoryGroup.FOOTWEAR),
    EU_36_5("eu-36-5", "36.5", CategoryGroup.FOOTWEAR),
    // ... 24 más para FOOTWEAR
    EU_48("eu-48", "48", CategoryGroup.FOOTWEAR);
}
```

Mapeo enum.name() ↔ displayName:
```
XXS → "XXS"      (idénticos)
XS  → "XS"
S   → "S"
M   → "M"
L   → "L"
XL  → "XL"
XXL → "XXL"
EU_36   → "36"      (¡distintos!)
EU_36_5 → "36.5"
EU_37   → "37"
EU_37_5 → "37.5"
EU_38   → "38"
EU_38_5 → "38.5"
EU_39   → "39"
EU_39_5 → "39.5"
EU_40   → "40"
EU_40_5 → "40.5"
EU_41   → "41"
EU_41_5 → "41.5"
EU_42   → "42"
EU_42_5 → "42.5"
EU_43   → "43"
EU_43_5 → "43.5"
EU_44   → "44"
EU_44_5 → "44.5"
EU_45   → "45"
EU_45_5 → "45.5"
EU_46   → "46"
EU_46_5 → "46.5"
EU_47   → "47"
EU_47_5 → "47.5"
EU_48   → "48"
```

Para CLOTHING coinciden — para FOOTWEAR son distintos.

`PublicationJdbcDao.java`:
- línea 75: `productValues.put("size", size != null ? size.getDisplayName() : null);`
- línea 136: idem en `updateProduct`
- línea ~194 / 369 (mapSize): `s.getDisplayName().equals(displayName)` para reverse-mapear

`RentJdbcDao.java:208-218`:
- mapSize idéntico

## 3. OBJETIVOS DE INTERVENCIÓN

- **Crear** `persistence/src/main/resources/db/migration/V6__migrate_size_displayname_to_name.sql` — migración que actualiza todos los `products.size` existentes de displayName a name() y reemplaza el CHECK constraint.
- **Modificar** `persistence/src/main/java/ar/edu/itba/paw/persistence/PublicationJdbcDao.java` — cambiar `size.getDisplayName()` → `size.name()` en createPublication (línea 75) y updateProduct (línea 136). Cambiar `mapSize` para usar `Size.valueOf(name)`.
- **Modificar** `persistence/src/main/java/ar/edu/itba/paw/persistence/RentJdbcDao.java` — cambiar `mapSize` idem.
- **Modificar** `persistence/src/test/resources/schema.sql` (HSQLDB) — actualizar el CHECK constraint del `size` si existe.

## 4. PASOS DE REFACTORIZACIÓN

### Paso 4.1 — Migración Flyway V6

Crear: `persistence/src/main/resources/db/migration/V6__migrate_size_displayname_to_name.sql`
```sql
-- ============================================================================
-- V6: Migrate products.size from getDisplayName() to enum.name()
-- ============================================================================
-- Background: Sprint 1 stored Size as displayName ("36", "36.5", "S"). PAW
-- conventions require .name() ("EU_36", "EU_36_5", "S"). CLOTHING values
-- coincide; FOOTWEAR values diverge.
-- This migration updates all existing rows and tightens the CHECK constraint.

-- Drop old CHECK constraint (V1 may have created one named differently — adjust if so)
ALTER TABLE products DROP CONSTRAINT IF EXISTS products_size_check;

-- Update FOOTWEAR sizes (CLOTHING values are identical, no UPDATE needed)
UPDATE products SET size = 'EU_36'   WHERE size = '36';
UPDATE products SET size = 'EU_36_5' WHERE size = '36.5';
UPDATE products SET size = 'EU_37'   WHERE size = '37';
UPDATE products SET size = 'EU_37_5' WHERE size = '37.5';
UPDATE products SET size = 'EU_38'   WHERE size = '38';
UPDATE products SET size = 'EU_38_5' WHERE size = '38.5';
UPDATE products SET size = 'EU_39'   WHERE size = '39';
UPDATE products SET size = 'EU_39_5' WHERE size = '39.5';
UPDATE products SET size = 'EU_40'   WHERE size = '40';
UPDATE products SET size = 'EU_40_5' WHERE size = '40.5';
UPDATE products SET size = 'EU_41'   WHERE size = '41';
UPDATE products SET size = 'EU_41_5' WHERE size = '41.5';
UPDATE products SET size = 'EU_42'   WHERE size = '42';
UPDATE products SET size = 'EU_42_5' WHERE size = '42.5';
UPDATE products SET size = 'EU_43'   WHERE size = '43';
UPDATE products SET size = 'EU_43_5' WHERE size = '43.5';
UPDATE products SET size = 'EU_44'   WHERE size = '44';
UPDATE products SET size = 'EU_44_5' WHERE size = '44.5';
UPDATE products SET size = 'EU_45'   WHERE size = '45';
UPDATE products SET size = 'EU_45_5' WHERE size = '45.5';
UPDATE products SET size = 'EU_46'   WHERE size = '46';
UPDATE products SET size = 'EU_46_5' WHERE size = '46.5';
UPDATE products SET size = 'EU_47'   WHERE size = '47';
UPDATE products SET size = 'EU_47_5' WHERE size = '47.5';
UPDATE products SET size = 'EU_48'   WHERE size = '48';

-- Re-create CHECK with the .name() values
ALTER TABLE products
    ADD CONSTRAINT products_size_check
    CHECK (size IS NULL OR size IN (
        'XXS', 'XS', 'S', 'M', 'L', 'XL', 'XXL',
        'EU_36', 'EU_36_5', 'EU_37', 'EU_37_5', 'EU_38', 'EU_38_5',
        'EU_39', 'EU_39_5', 'EU_40', 'EU_40_5', 'EU_41', 'EU_41_5',
        'EU_42', 'EU_42_5', 'EU_43', 'EU_43_5', 'EU_44', 'EU_44_5',
        'EU_45', 'EU_45_5', 'EU_46', 'EU_46_5', 'EU_47', 'EU_47_5',
        'EU_48'
    ));
```

(Verificar el nombre exacto del CHECK constraint en V1 — ajustar el `DROP CONSTRAINT IF EXISTS` si es necesario. PostgreSQL nombra constraints como `<table>_<column>_check` por default.)

### Paso 4.2 — Cambiar `PublicationJdbcDao` a `.name()`

Archivo: `persistence/src/main/java/ar/edu/itba/paw/persistence/PublicationJdbcDao.java`

ANTES (línea 75):
```java
productValues.put("size", size != null ? size.getDisplayName() : null);
```

DESPUÉS:
```java
productValues.put("size", size != null ? size.name() : null);
```

ANTES (línea 136):
```java
size != null ? size.getDisplayName() : null,
```

DESPUÉS:
```java
size != null ? size.name() : null,
```

ANTES (`mapSize`, líneas ~194 y ~369):
```java
private static Size mapSize(final String displayName) {
    if (displayName == null) return null;
    for (final Size s : Size.values()) {
        if (s.getDisplayName().equals(displayName)) return s;
    }
    throw new IllegalArgumentException("Unknown size display name: " + displayName);
}
```

DESPUÉS:
```java
private static Size mapSize(final String name) {
    if (name == null) return null;
    return Size.valueOf(name);
}
```

(`Size.valueOf(...)` tira `IllegalArgumentException` si no matchea. Mismo comportamiento de error, código más simple.)

### Paso 4.3 — Idem `RentJdbcDao.mapSize`

Archivo: `persistence/src/main/java/ar/edu/itba/paw/persistence/RentJdbcDao.java`

ANTES (líneas 208-218):
```java
private static Size mapSize(final String displayName) {
    if (displayName == null) {
        return null;
    }
    for (final Size size : Size.values()) {
        if (size.getDisplayName().equals(displayName)) {
            return size;
        }
    }
    throw new IllegalArgumentException("Unknown size display name: " + displayName);
}
```

DESPUÉS:
```java
private static Size mapSize(final String name) {
    return name == null ? null : Size.valueOf(name);
}
```

### Paso 4.4 — Actualizar HSQLDB schema.sql

Archivo: `persistence/src/test/resources/schema.sql`

Si la tabla `products` tiene un CHECK constraint en `size`, actualizarlo a los `.name()` values. Si NO tiene CHECK (cubierto por plan_22_M-DB), no hace falta cambio acá — pero los tests deben usar `.name()` en sus inserts.

Si plan_22_M-DB ya replica los CHECKs, el constraint debe usar las `.name()` values directamente — coordinar.

### Paso 4.5 — Verificar tests existentes

Tests de DAO que insertan productos con size manualmente:
```bash
grep -rn "INSERT INTO products" persistence/src/test/
grep -rn "\"36\"\|\"36\\.5\"\|\"S\"\|\"M\"\|\"XL\"" persistence/src/test/java/
```

Cualquier test que use `"36"` para Size debe cambiarse a `"EU_36"`. Para CLOTHING (`"S"`, `"M"`, `"XL"`) no hay cambio.

## 5. VERIFICACIÓN POST-FIX

### 5.1 Comandos automáticos

```bash
cd /Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10

# A. Cero usos de size.getDisplayName() en queries de persistence
grep -n "size\.getDisplayName()" persistence/src/main/java/
# Esperado: 0 matches

# B. mapSize usa Size.valueOf
grep -A2 "private static Size mapSize" persistence/src/main/java/
# Esperado: ver Size.valueOf(name)

# C. V6 migration existe
ls persistence/src/main/resources/db/migration/V6__migrate_size_displayname_to_name.sql

# D. Compila + tests
mvn -q clean compile
mvn -q test -pl persistence
mvn -q test
```

### 5.2 Pruebas manuales (con `mvn jetty:run`)

| # | Acción | Pre-fix | Post-fix |
|---|--------|---------|----------|
| 1 | Subir un producto FOOTWEAR talle 38.5 | BD guarda "38.5" | BD guarda "EU_38_5" |
| 2 | Editar ese producto, cambiar a 39 | BD guarda "39" | BD guarda "EU_39" |
| 3 | Ver detalle del producto | UI muestra "38.5" / "39" | UI muestra "38.5" / "39" (displayName intacto) |
| 4 | Subir producto CLOTHING talle M | BD "M" | BD "M" (sin cambio) |
| 5 | Listar `/catalog?size.boots=eu-38-5` | filtra correcto | filtra correcto |

(Verificar la BD con `psql` o `select size from products` después de aplicar V6 a una DB que tenía data Sprint 1.)

### 5.3 Tests a agregar

Test de roundtrip:
```java
@Test
public void testCreatePublicationWhenFootwearSizeThenPersistsEnumName() {
    // 1. Arrange
    // 2. Exercise
    final Publication created = publicationDao.createPublication(..., Size.EU_38_5, ...);
    // 3. Assert
    final String dbValue = jdbcTemplate.queryForObject(
        "SELECT size FROM products WHERE id = ?", String.class, created.getId());
    Assertions.assertEquals("EU_38_5", dbValue);

    final Publication fetched = publicationDao.findByProductId(created.getId()).orElseThrow();
    Assertions.assertEquals(Size.EU_38_5, fetched.getSize());
}
```

## 6. RIESGOS Y EDGE CASES

- **Ambiente productivo con data Sprint 1.** Si la cátedra evalúa contra una BD con productos pre-existentes con size="38.5", la migración V6 los actualiza a "EU_38_5". Si no se ejecuta la migración (entorno solo-test), la app funciona desde cero porque toda la data nueva usa `.name()`.
- **CLOTHING values idénticos.** XXS, XS, S, M, L, XL, XXL no cambian. Solo FOOTWEAR diverge. La migración explícitamente excluye CLOTHING (no UPDATE necesario).
- **CHECK constraint name.** Verificar el nombre exacto del CHECK en `V1__initial_schema.sql`. Ajustar el `DROP CONSTRAINT IF EXISTS products_size_check` si es otro nombre.
- **Coordinación con plan_22_M-DB.** Si M-DB agrega CHECK constraints en HSQLDB schema, usar las `.name()` values directamente.
- **Coordinación con plan_17_M2.** Independientes — M2 trata `RentStatus`/`ProductStatus`, este plan trata `Size`.
- **Performance del UPDATE en V6.** Si hay millones de filas, los 25 `UPDATE` corren secuencial. Para data académica (cientos de filas), instantáneo.

## 7. DEFINICIÓN DE HECHO

- [ ] V6 migration existe en `persistence/src/main/resources/db/migration/`.
- [ ] `PublicationJdbcDao` no usa `size.getDisplayName()` en queries.
- [ ] `mapSize` usa `Size.valueOf(name)` en `PublicationJdbcDao` y `RentJdbcDao`.
- [ ] HSQLDB schema (test) admite los `.name()` values.
- [ ] `mvn clean compile` pasa.
- [ ] `mvn test` pasa.
- [ ] Manual: round-trip subir-leer producto FOOTWEAR talle 38.5 funciona; BD muestra "EU_38_5".
