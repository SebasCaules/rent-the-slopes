# [M5] Tests con datos hardcoded en lugar de placeholders — MEDIA

> Auditor: Claudio. Severidad: **MEDIA**. Tiempo estimado: 1-2 h.
> Dependencias: ninguna. Coordina con plan_29_M4 (mismo set de archivos), plan_5_C2 (los tests de service también tienen este patrón).

---

## 1. ANÁLISIS DE FALLA

PAW_Directives §8 establece que la **data sintética** en tests use placeholders entre corchetes (e.g., `"[NAME]"`, `"[EMAIL]"`, `"[PASSWORD]"`) en lugar de strings que parecen reales (`"John"`, `"john@example.com"`).

Razón:
1. **Distinguir setup de domain logic.** Cuando el corrector lee `final String name = "[NAME]";`, sabe que el valor es irrelevante para el test — solo es un placeholder. Cuando lee `"John"`, no sabe si "John" tiene significado especial (e.g., un trigger SQL que lo busca por nombre).
2. **Evitar ambigüedad con assertions.** `Assertions.assertEquals("John", result.getName())` mezclado con `final String name = "John"` parece tautológico. `Assertions.assertEquals(name, result.getName())` con `final String name = "[NAME]"` es semánticamente más claro.
3. **Convención del proyecto.** PAW Wiki canónica. Cualquier test correcto del proyecto sigue el patrón.

Sitios concretos identificados:

### `UserJdbcDaoTest.java` (8+ tests con data hardcoded)

```java
// Línea 45-48 - testCreateUser
final String name = "John";
final String surname = "Doe";
final String email = "john@example.com";
final String password = "password123";

// Línea 69 - testMarkVerified
final User user = userDao.createUser("Vera", "Fied", "vera@example.com", "pw", null);

// Línea 83-84 - testFindByEmailWhenExists
jdbcTemplate.update("INSERT INTO users (...) VALUES (?, ?, ?, ?)",
        "Ana", "Garcia", "ana@example.com", "pass");

// Línea 110-111 - testFindByIdWhenExists
jdbcTemplate.update("INSERT INTO users (...) VALUES (?, ?, ?, ?)",
        "Carlos", "Lopez", "carlos@example.com", "pass123");

// Líneas 139, 153, 167, 185, 200, 220 - tests de update con "Old", "Name", "Surname", etc.
// Línea 235 — testUpdateCbuWhenUserExists ya usa placeholders correctos: "[NAME]", "[SURNAME]", "[cbu@test.com]", "[PW]"
```

### `BlockJdbcDaoTest.java` (helpers con data hardcoded)

```java
// Línea 43-44 - insertUser
jdbcTemplate.update("INSERT INTO users (name, surname, email, password) VALUES (?, ?, ?, ?)",
        "Test", "User", "testuser@example.com", "pass");

// Línea 51 - insertProduct
jdbcTemplate.update(
        "INSERT INTO products (...) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
        providerId, "Ski Jacket", "A nice jacket", "BARILOCHE", "NEW", "M", "NorthFace", "MEN", "JACKET");
```

### `RentJdbcDaoTest.java` (mismas helpers que Block)

```java
// Línea 41-42 - insertUser
"Test", "User", "testuser@example.com", "pass"

// Línea 49 - insertProduct
"Ski Jacket", "A nice jacket", "BARILOCHE", "NEW", "M", "NorthFace", "MEN", "JACKET"

// Línea 98 - assertion con literal
Assertions.assertEquals("Ski Jacket", result.get().getProduct().getTitle());
```

## 2. CONTEXTO DEL CÓDIGO ACTUAL

(Ver Sección 1 — los snippets están listados con line numbers exactos.)

Convención correcta (de `UserServiceImplTest.java:36-60`):
```java
@Test
public void testCreateUserReturnsCreatedUser() {
    // 1. Arrange
    final String name = "[NAME]";
    final String surname = "[SURNAME]";
    final String email = "[EMAIL]";
    final String rawPassword = "[RAW_PASSWORD]";
    final String hashedPassword = "[HASHED_PASSWORD]";
    ...
}
```

## 3. OBJETIVOS DE INTERVENCIÓN

- `persistence/src/test/java/ar/edu/itba/paw/persistence/UserJdbcDaoTest.java` — reemplazar todos los literales `"John"`, `"Vera"`, `"Ana"`, `"Carlos"`, etc. por `"[NAME]"`, `"[SURNAME]"`, `"[EMAIL]"`, etc.
- `persistence/src/test/java/ar/edu/itba/paw/persistence/BlockJdbcDaoTest.java` — reemplazar `"Test"`, `"User"`, `"testuser@example.com"`, `"Ski Jacket"`, etc.
- `persistence/src/test/java/ar/edu/itba/paw/persistence/RentJdbcDaoTest.java` — idem.

**Excepción**: campos cuyo VALOR ES PARTE DEL TEST (e.g., `"BARILOCHE"` para `location` cuando el test asserta sobre `Location.BARILOCHE`) deben mantener el valor real. La regla aplica a campos opacos (name, surname, email, brand, etc.).

## 4. PASOS DE REFACTORIZACIÓN

### Paso 4.1 — Reemplazar literales en `UserJdbcDaoTest.java`

#### `testCreateUser` (líneas 43-64)

ANTES:
```java
@Test
public void testCreateUser() {
    // 1. Arrange
    final String name = "John";
    final String surname = "Doe";
    final String email = "john@example.com";
    final String password = "password123";

    // 2. Exercise
    final User result = userDao.createUser(name, surname, email, password, null);

    // 3. Assert
    Assertions.assertNotNull(result);
    Assertions.assertEquals(name, result.getName());
    Assertions.assertEquals(surname, result.getSurname());
    Assertions.assertEquals(email, result.getEmail());
    Assertions.assertEquals(password, result.getPassword());
    Assertions.assertNull(result.getProfilePictureId());
    Assertions.assertEquals(1, JdbcTestUtils.countRowsInTable(jdbcTemplate, "users"));
    final Boolean verified = jdbcTemplate.queryForObject(
            "SELECT verified FROM users WHERE email = ?", Boolean.class, email);
    Assertions.assertFalse(Boolean.TRUE.equals(verified));
}
```

DESPUÉS:
```java
@Test
public void testCreateUser() {
    // 1. Arrange
    final String name = "[NAME]";
    final String surname = "[SURNAME]";
    final String email = "[EMAIL]@example.com";
    final String password = "[PASSWORD]";

    // 2. Exercise
    final User result = userDao.createUser(name, surname, email, password, null);

    // 3. Assert
    Assertions.assertNotNull(result);
    Assertions.assertEquals(name, result.getName());
    Assertions.assertEquals(surname, result.getSurname());
    Assertions.assertEquals(email, result.getEmail());
    Assertions.assertEquals(password, result.getPassword());
    Assertions.assertNull(result.getProfilePictureId());
    Assertions.assertEquals(1, JdbcTestUtils.countRowsInTable(jdbcTemplate, "users"));
    final Boolean verified = jdbcTemplate.queryForObject(
            "SELECT verified FROM users WHERE email = ?", Boolean.class, email);
    Assertions.assertFalse(Boolean.TRUE.equals(verified));
}
```

(Nota: `email` mantiene `@example.com` para que la columna NOT NULL UNIQUE acepte un email válido; el placeholder se mantiene para el local-part.)

#### `testFindByEmailWhenExists` (líneas 80-94)

ANTES:
```java
jdbcTemplate.update("INSERT INTO users (name, surname, email, password) VALUES (?, ?, ?, ?)",
        "Ana", "Garcia", "ana@example.com", "pass");

// 2. Exercise
final Optional<User> result = userDao.findByEmail("ana@example.com");

// 3. Assert
Assertions.assertTrue(result.isPresent());
Assertions.assertEquals("ana@example.com", result.get().getEmail());
Assertions.assertEquals("Ana", result.get().getName());
Assertions.assertEquals("Garcia", result.get().getSurname());
```

DESPUÉS:
```java
final String email = "[EMAIL]@example.com";
final String name = "[NAME]";
final String surname = "[SURNAME]";
jdbcTemplate.update("INSERT INTO users (name, surname, email, password) VALUES (?, ?, ?, ?)",
        name, surname, email, "[PASSWORD]");

// 2. Exercise
final Optional<User> result = userDao.findByEmail(email);

// 3. Assert
Assertions.assertTrue(result.isPresent());
Assertions.assertEquals(email, result.get().getEmail());
Assertions.assertEquals(name, result.get().getName());
Assertions.assertEquals(surname, result.get().getSurname());
```

#### Resto de los tests con patrón similar

Aplicar el mismo refactor a:
- `testMarkVerified:67` → `userDao.createUser("[NAME]", "[SURNAME]", "[EMAIL]@example.com", "[PW]", null)`
- `testFindByIdWhenExists:108` → idem patrón con email único
- `testUpdateName:137`, `testUpdateSurname:151`, `testUpdateAddress:165`, etc. → reemplazar `"Old"`, `"Name"`, etc. por `"[NAME]"`, `"[SURNAME]"`. Para emails: cada test necesita un email único si comparten transacción — usar `"[EMAIL_<context>]@example.com"` como `[EMAIL_PERSON]@example.com`, `[EMAIL_TOKEN]@example.com`, etc.

(Como cada test tiene `@Rollback @Transactional`, los emails colisionan dentro del test pero se resetean entre tests. Si se quiere garantizar unicidad intra-test, prefijar con un counter o usar un UUID truncado.)

### Paso 4.2 — Reemplazar literales en `BlockJdbcDaoTest.java`

ANTES (helper `insertUser`):
```java
private Long insertUser() {
    jdbcTemplate.update("INSERT INTO users (name, surname, email, password) VALUES (?, ?, ?, ?)",
            "Test", "User", "testuser@example.com", "pass");
    return jdbcTemplate.queryForObject("SELECT id FROM users WHERE email = ?", Long.class, "testuser@example.com");
}
```

DESPUÉS:
```java
private static final String TEST_USER_EMAIL = "[EMAIL_BLOCK]@example.com";

private Long insertUser() {
    jdbcTemplate.update("INSERT INTO users (name, surname, email, password) VALUES (?, ?, ?, ?)",
            "[NAME]", "[SURNAME]", TEST_USER_EMAIL, "[PASSWORD]");
    return jdbcTemplate.queryForObject("SELECT id FROM users WHERE email = ?", Long.class, TEST_USER_EMAIL);
}
```

ANTES (helper `insertProduct`):
```java
private Long insertProduct(final Long providerId) {
    jdbcTemplate.update(
            "INSERT INTO products (provider_id, title, description, location, condition, size, brand, gender, category) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
            providerId, "Ski Jacket", "A nice jacket", "BARILOCHE", "NEW", "M", "NorthFace", "MEN", "JACKET");
    return jdbcTemplate.queryForObject("SELECT MAX(id) FROM products", Long.class);
}
```

DESPUÉS:
```java
private Long insertProduct(final Long providerId) {
    jdbcTemplate.update(
            "INSERT INTO products (provider_id, title, description, location, condition, size, brand, gender, category) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
            providerId, "[TITLE]", "[DESCRIPTION]", "BARILOCHE", "NEW", "M", "[BRAND]", "MEN", "JACKET");
    return jdbcTemplate.queryForObject("SELECT MAX(id) FROM products", Long.class);
}
```

(Se mantienen `"BARILOCHE"`, `"NEW"`, `"M"`, `"MEN"`, `"JACKET"` porque son valores semánticos de enums — placeholders ahí confundirían más que ayudar.)

### Paso 4.3 — Reemplazar literales en `RentJdbcDaoTest.java`

Helpers `insertUser` y `insertProduct` idénticos a Block — aplicar mismo patrón.

`testFindByIdWhenExists:98`:
```java
// ANTES
Assertions.assertEquals("Ski Jacket", result.get().getProduct().getTitle());

// DESPUÉS — usar la constante del helper:
// (Mover el TITLE a una constante de la clase y usarla en helper + assert)
private static final String TEST_PRODUCT_TITLE = "[TITLE]";
// ...
Assertions.assertEquals(TEST_PRODUCT_TITLE, result.get().getProduct().getTitle());
```

## 5. VERIFICACIÓN POST-FIX

### 5.1 Comandos automáticos

```bash
cd /Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10

# A. Cero "John"/"Doe"/"Ana"/"Carlos"/"Vera" hardcoded en test files
grep -rn '"John"\|"Doe"\|"Ana"\|"Garcia"\|"Carlos"\|"Lopez"\|"Vera"\|"Fied"\|"Ski Jacket"\|"NorthFace"\|"testuser@example.com"' persistence/src/test/java/ services/src/test/java/
# Esperado: 0 matches (o solo dentro de assertions sobre constantes)

# B. Tests siguen pasando
mvn -q clean compile
mvn -q test -pl persistence
mvn -q test
```

### 5.2 Pruebas manuales

No aplica — cambio de tests.

### 5.3 Tests a agregar

No aplica.

## 6. RIESGOS Y EDGE CASES

- **Email UNIQUE**. Después de plan_22_M-DB, `users.email` es UNIQUE en HSQLDB. Cada test debe usar email único intra-test, pero entre tests `@Rollback` resetea, así que pueden repetir el mismo. Mantener `[EMAIL]@example.com` por test es seguro.
- **Helpers compartidos en `BlockJdbcDaoTest` y `RentJdbcDaoTest`**. Considerar mover los helpers a `TestConfiguration` o un `TestFixtures` para evitar duplicación. Optimización opcional, fuera del scope del fix.
- **Valores semánticos vs opacos**. `"BARILOCHE"` (Location enum) es semántico — el test puede asserter sobre él. `"John"` es opaco — usar placeholder. Distinguir antes de reemplazar.
- **Algunos campos son contenido del test mismo**. Si el test verifica que `updateName(id, "  Alice  ")` resulta en `"Alice"` (verificar trim), `"Alice"` ES el dato del test. Mantener literal o usar `"[NAME_WITH_WHITESPACE]"` con extracción del trimmed.
- **Coordinación con plan_29_M4.** Mismo set de archivos. Aplicar M4 + M5 + C2 en el mismo PR para no tocar 3 veces los mismos files.

## 7. DEFINICIÓN DE HECHO

- [ ] `UserJdbcDaoTest.java` no tiene `"John"`, `"Doe"`, `"Vera"`, `"Ana"`, `"Carlos"` (excepto si son intentionally semánticos).
- [ ] `BlockJdbcDaoTest.java` y `RentJdbcDaoTest.java` usan placeholders en helpers `insertUser`, `insertProduct`.
- [ ] Valores enum (`"BARILOCHE"`, `"JACKET"`, etc.) se mantienen literales.
- [ ] `mvn clean compile` pasa.
- [ ] `mvn test` pasa.
