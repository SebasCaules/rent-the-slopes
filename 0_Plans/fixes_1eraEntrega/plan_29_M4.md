# [M4] Tests sin estructura `// 1. Arrange / 2. Exercise / 3. Assert` — MEDIA

> Auditor: Claudio. Severidad: **MEDIA**. Tiempo estimado: 30-45 min.
> Dependencias: coordina con plan_5_C2 (que reescribe la mayoría de estos tests para eliminar `verify`). Aplicar M4 + C2 juntos para no duplicar trabajo.

---

## 1. ANÁLISIS DE FALLA

PAW_Directives §8 establece que **TODOS** los tests deben seguir estructura AAA con los tres comentarios literales `// 1. Arrange`, `// 2. Exercise`, `// 3. Assert`. El motivo es legibilidad y consistencia: un corrector escaneando 30 tests de service ve la estructura inmediatamente y puede confirmar que no hay assertions mezcladas con setup.

`UserServiceImplTest.java` tiene **9 tests** que omiten `// 1. Arrange` cuando no hay setup explícito (porque el método solo invoca al service y assertea sobre el retorno, sin mockear). El TODO destaca `testUpdateNameTrimsAndDelegatesToDao:218-224` como el caso paradigmático:

```java
@Test
public void testUpdateNameTrimsAndDelegatesToDao() {
    // 2. Exercise                            ← falta // 1. Arrange
    userService.updateName(3L, "  Alice  ");

    // 3. Assert
    Mockito.verify(userDao).updateName(3L, "Alice");
}
```

La regla del proyecto es: **incluir el comentario igual aunque la sección esté vacía**. El reviewer debe ver `// 1. Arrange` y línea en blanco para entender que el test deliberadamente NO necesita setup.

Tests afectados en `UserServiceImplTest.java`:

| Línea | Test | Problema |
|------|------|----------|
| 180 | `testVerifyPasswordReturnsFalseWhenNullEmail` | falta `// 1. Arrange` |
| 191 | `testVerifyPasswordReturnsFalseWhenNullRawPassword` | falta `// 1. Arrange` |
| 218 | `testUpdateNameTrimsAndDelegatesToDao` | falta `// 1. Arrange` |
| 227 | `testUpdateSurnameTrimsAndDelegatesToDao` | falta `// 1. Arrange` |
| 236 | `testUpdateAddressTrimsAndDelegatesToDao` | falta `// 1. Arrange` |
| 245 | `testUpdateAddressWithNullPassesNull` | falta `// 1. Arrange` |
| 254 | `testUpdateAddressWithBlankNormalizesToNull` | falta `// 1. Arrange` |
| 293 | `testUpdateProfilePictureWithEmptyBytesThrows` | falta `// 1. Arrange` |

(8 confirmados — el TODO menciona que hay que auditar el archivo entero. Estos son los que faltan después de leer el archivo completo.)

`PublicationServiceImplTest.java` y `RentServiceImplTest.java` ya respetan AAA en todos los casos confirmados al leer (todos tienen los 3 comentarios). M4 se concentra en `UserServiceImplTest.java`.

## 2. CONTEXTO DEL CÓDIGO ACTUAL

Archivo: `services/src/test/java/ar/edu/itba/paw/services/UserServiceImplTest.java`

Test paradigmático (líneas 217-224):
```java
@Test
public void testUpdateNameTrimsAndDelegatesToDao() {
    // 2. Exercise
    userService.updateName(3L, "  Alice  ");

    // 3. Assert
    Mockito.verify(userDao).updateName(3L, "Alice");
}
```

Test sin Arrange (líneas 179-188):
```java
@Test
public void testVerifyPasswordReturnsFalseWhenNullEmail() {
    // 2. Exercise
    final boolean result = userService.verifyPassword(null, "anyPass");

    // 3. Assert
    Assertions.assertFalse(result);
    Mockito.verifyNoInteractions(userDao);
    Mockito.verifyNoInteractions(passwordEncoder);
}
```

Test correcto (líneas 36-60) — ejemplo de cómo debería verse:
```java
@Test
public void testCreateUserReturnsCreatedUser() {
    // 1. Arrange
    final String name = "[NAME]";
    ...
    Mockito.when(userDao.createUser(...)).thenReturn(expected);

    // 2. Exercise
    final User result = userService.createUser(...);

    // 3. Assert
    ...
}
```

## 3. OBJETIVOS DE INTERVENCIÓN

- `services/src/test/java/ar/edu/itba/paw/services/UserServiceImplTest.java` — agregar `// 1. Arrange` (con línea en blanco si no hay setup) a los 8 tests listados.
- (Opcional, si plan_5_C2 NO aplica todavía) — agregar también el `// 1. Arrange` a los tests reescritos por C2.

## 4. PASOS DE REFACTORIZACIÓN

### Paso 4.1 — Agregar `// 1. Arrange` a cada test ofensivo

Patrón a aplicar en cada uno de los 8 tests:

ANTES:
```java
@Test
public void testUpdateNameTrimsAndDelegatesToDao() {
    // 2. Exercise
    userService.updateName(3L, "  Alice  ");

    // 3. Assert
    Mockito.verify(userDao).updateName(3L, "Alice");
}
```

DESPUÉS:
```java
@Test
public void testUpdateNameTrimsAndDelegatesToDao() {
    // 1. Arrange

    // 2. Exercise
    userService.updateName(3L, "  Alice  ");

    // 3. Assert
    Mockito.verify(userDao).updateName(3L, "Alice");
}
```

(Línea en blanco después del comentario para respetar la separación visual.)

### Paso 4.2 — Aplicar a los 8 tests

Sitios concretos en `UserServiceImplTest.java`:

```java
// Línea 180 - testVerifyPasswordReturnsFalseWhenNullEmail
@Test
public void testVerifyPasswordReturnsFalseWhenNullEmail() {
    // 1. Arrange    ← AGREGAR esta línea + blank

    // 2. Exercise
    ...
}

// Línea 191 - testVerifyPasswordReturnsFalseWhenNullRawPassword
// Línea 218 - testUpdateNameTrimsAndDelegatesToDao
// Línea 227 - testUpdateSurnameTrimsAndDelegatesToDao
// Línea 236 - testUpdateAddressTrimsAndDelegatesToDao
// Línea 245 - testUpdateAddressWithNullPassesNull
// Línea 254 - testUpdateAddressWithBlankNormalizesToNull
// Línea 293 - testUpdateProfilePictureWithEmptyBytesThrows
```

(Aplicar el mismo `// 1. Arrange\n\n` a cada uno.)

### Paso 4.3 — Verificación: cada `@Test` tiene los 3 comentarios

```bash
cd /Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10
# Para cada @Test method, contar los 3 marcadores
grep -c "// 1\. Arrange" services/src/test/java/ar/edu/itba/paw/services/UserServiceImplTest.java
grep -c "// 2\. Exercise" services/src/test/java/ar/edu/itba/paw/services/UserServiceImplTest.java
grep -c "// 3\. Assert" services/src/test/java/ar/edu/itba/paw/services/UserServiceImplTest.java
# Esperado: los 3 conteos coinciden con el conteo de @Test
grep -c "@Test" services/src/test/java/ar/edu/itba/paw/services/UserServiceImplTest.java
```

### Paso 4.4 (opcional) — Auditoría amplia

Para los otros test files:
```bash
for f in services/src/test/java/ar/edu/itba/paw/services/*Test.java persistence/src/test/java/ar/edu/itba/paw/persistence/*Test.java; do
    test_count=$(grep -c "@Test" "$f")
    arrange_count=$(grep -c "// 1\. Arrange" "$f")
    exercise_count=$(grep -c "// 2\. Exercise" "$f")
    assert_count=$(grep -c "// 3\. Assert" "$f")
    echo "$f: @Test=$test_count Arrange=$arrange_count Exercise=$exercise_count Assert=$assert_count"
    if [ "$test_count" -ne "$arrange_count" ] || [ "$test_count" -ne "$exercise_count" ] || [ "$test_count" -ne "$assert_count" ]; then
        echo "  → MISMATCH"
    fi
done
```

Para cada archivo con MISMATCH, agregar los comentarios faltantes.

## 5. VERIFICACIÓN POST-FIX

### 5.1 Comandos automáticos

```bash
cd /Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10

# A. Conteo balanceado en UserServiceImplTest
test_count=$(grep -c "@Test" services/src/test/java/ar/edu/itba/paw/services/UserServiceImplTest.java)
arrange_count=$(grep -c "// 1\. Arrange" services/src/test/java/ar/edu/itba/paw/services/UserServiceImplTest.java)
[ "$test_count" -eq "$arrange_count" ] && echo "OK" || echo "FAIL: $test_count tests vs $arrange_count Arrange"

# B. Compila + tests siguen pasando
mvn -q clean compile
mvn -q test
```

### 5.2 Pruebas manuales

No aplica — cambio cosmético.

### 5.3 Tests a agregar

No aplica.

## 6. RIESGOS Y EDGE CASES

- **Tests reescritos por plan_5_C2.** Si C2 ya está aplicado, los tests reescritos pueden tener naming distinto (`testUpdateNameWhenInputHasWhitespaceThenTrimsAndReturnsUpdatedUser`). Verificar que esos tests también respeten AAA. Si C2 fue exhaustivo (los nuevos tests propuestos en C2 ya tienen `// 1. Arrange`), M4 queda parcialmente resuelto.
- **`assertThrows` en Exercise+Assert.** Algunos tests combinan Exercise y Assert en una línea: `Assertions.assertThrows(InvalidUserException.class, () -> userService.updateProfilePicture(11L, new byte[0]));`. Para ese caso, usar `// 2. Exercise + 3. Assert` o agrupar como Exercise/Assert separados según la convención del proyecto.
- **Conteo de comentarios `// 1. Arrange` con regex**. Si algún test tiene `// 1. Arrange` PERO también un comentario derivado (e.g., `// 1. Arrange — N usuarios`), el grep cuenta una sola vez por línea. OK.
- **Coordinación con plan_5_C2.** Si C2 reescribe estos tests, M4 no requiere cambio adicional.

## 7. DEFINICIÓN DE HECHO

- [ ] Cada `@Test` en `UserServiceImplTest.java` tiene los 3 comentarios `// 1. Arrange`, `// 2. Exercise`, `// 3. Assert` (con línea en blanco si la sección está vacía).
- [ ] El conteo de los 3 comentarios coincide con el conteo de `@Test`.
- [ ] (Opcional) Auditoría amplia confirma que los otros test files también cumplen.
- [ ] `mvn clean compile` pasa.
- [ ] `mvn test` pasa.
