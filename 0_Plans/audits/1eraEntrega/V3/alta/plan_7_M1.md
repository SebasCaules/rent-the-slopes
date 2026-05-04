# [M1] `User.hasValidVerificationToken/ResetToken` con `LocalDateTime.now()` — ALTA

> Auditor: Claude Opus 4.7 (Forensic V3). Severidad: **ALTA**. Tiempo estimado: 45 min.
> Dependencias: ninguna.

---

## 1. ANÁLISIS DE FALLA

`User.hasValidVerificationToken()` (línea 87) y `User.hasValidResetToken()` (línea 93) inyectan `LocalDateTime.now()` directamente. Esto rompe inmutabilidad funcional: la misma instancia de `User` retorna distinto resultado en distintos momentos. Además, no es testeable sin `Clock` injection o trampear el reloj del SO.

CLAUDE.md §Coding Style: *"Domain objects are immutable — constructor-only, no setters."* Inmutabilidad implica determinismo entrada-salida. `LocalDateTime.now()` lo rompe.

La pregunta "¿este token sigue vigente?" es lógica de **dominio temporal**: corresponde al service.

---

## 2. CONTEXTO DEL CÓDIGO ACTUAL

### Archivo: `models/src/main/java/ar/edu/itba/paw/models/User.java`

```java
// líneas 84-94
public boolean hasValidVerificationToken() {
    return verificationToken != null
            && verificationTokenExpiration != null
            && LocalDateTime.now().isBefore(verificationTokenExpiration);
}

public boolean hasValidResetToken() {
    return resetToken != null
            && resetTokenExpiration != null
            && LocalDateTime.now().isBefore(resetTokenExpiration);
}
```

### Callers actuales:

```bash
grep -rn 'hasValidVerificationToken\|hasValidResetToken' --include="*.java" --include="*.jsp"
```

Probables:
- `EmailVerificationServiceImpl.verifyByToken` (línea ?)
- `PasswordResetServiceImpl.resetPassword:74` (filter en Optional)
- `PasswordResetServiceImpl.isTokenValid:67`
- Tal vez algún JSP de auth.

---

## 3. OBJETIVOS DE INTERVENCIÓN

1. Sobrecargar los métodos del modelo para aceptar `LocalDateTime now` explícito (testeable).
2. Mantener overload sin args para retrocompatibilidad temporal.
3. Idealmente: mover la decisión al service y eliminar el overload sin args en una segunda iteración.

---

## 4. PASOS DE REFACTORIZACIÓN

### Paso 4.1 — Sobrecargar los métodos en `User`

**Archivo:** `models/src/main/java/ar/edu/itba/paw/models/User.java`

**ANTES (líneas 84-94):**

```java
public boolean hasValidVerificationToken() {
    return verificationToken != null
            && verificationTokenExpiration != null
            && LocalDateTime.now().isBefore(verificationTokenExpiration);
}

public boolean hasValidResetToken() {
    return resetToken != null
            && resetTokenExpiration != null
            && LocalDateTime.now().isBefore(resetTokenExpiration);
}
```

**DESPUÉS:**

```java
/**
 * Returns whether the verification token is set and unexpired at the given instant.
 * Pure function — does not consult the system clock.
 */
public boolean hasValidVerificationToken(final LocalDateTime now) {
    return verificationToken != null
            && verificationTokenExpiration != null
            && now.isBefore(verificationTokenExpiration);
}

/**
 * Convenience overload using {@code LocalDateTime.now()}.
 * Prefer the explicit overload from services for testability.
 */
public boolean hasValidVerificationToken() {
    return hasValidVerificationToken(LocalDateTime.now());
}

public boolean hasValidResetToken(final LocalDateTime now) {
    return resetToken != null
            && resetTokenExpiration != null
            && now.isBefore(resetTokenExpiration);
}

public boolean hasValidResetToken() {
    return hasValidResetToken(LocalDateTime.now());
}
```

### Paso 4.2 — Update callers en services

**Archivo:** `services/src/main/java/ar/edu/itba/paw/services/PasswordResetServiceImpl.java`

**ANTES (líneas 65-69):**

```java
@Override
@Transactional(readOnly = true)
public boolean isTokenValid(final String token) {
    return userService.findByResetToken(token)
            .map(User::hasValidResetToken)
            .orElse(false);
}
```

**DESPUÉS:**

```java
@Override
@Transactional(readOnly = true)
public boolean isTokenValid(final String token) {
    final LocalDateTime now = LocalDateTime.now();
    return userService.findByResetToken(token)
            .map(u -> u.hasValidResetToken(now))
            .orElse(false);
}
```

**ANTES (línea 74):**

```java
final Optional<User> opt = userService.findByResetToken(token).filter(User::hasValidResetToken);
```

**DESPUÉS:**

```java
final LocalDateTime now = LocalDateTime.now();
final Optional<User> opt = userService.findByResetToken(token).filter(u -> u.hasValidResetToken(now));
```

**Archivo:** `services/.../EmailVerificationServiceImpl.java`

Análogo: cualquier llamada a `user.hasValidVerificationToken()` cambiarla por `user.hasValidVerificationToken(now)` con `now = LocalDateTime.now()` capturado al inicio del método.

### Paso 4.3 — Tests

**Archivo:** `services/src/test/java/ar/edu/itba/paw/services/PasswordResetServiceImplTest.java`

Reescribir tests existentes para inyectar tiempos explícitos donde sea relevante. Los tests del service no necesitan inyectar `Clock`; pueden usar `LocalDateTime.now()` o un fixture.

Ejemplo de test del modelo (nuevo):

```java
// models/src/test/java/ar/edu/itba/paw/models/UserTest.java
@Test
public void testHasValidResetTokenWhenNotExpiredReturnsTrue() {
    // 1. Arrange
    final LocalDateTime expiration = LocalDateTime.of(2026, 5, 3, 12, 0);
    final LocalDateTime now = expiration.minusMinutes(5);   // 5 min antes de expirar
    final User user = aUserWithResetTokenAndExpiration("[TOKEN]", expiration);

    // 2. Exercise
    final boolean result = user.hasValidResetToken(now);

    // 3. Assert
    Assertions.assertTrue(result);
}

@Test
public void testHasValidResetTokenWhenExpiredReturnsFalse() {
    final LocalDateTime expiration = LocalDateTime.of(2026, 5, 3, 12, 0);
    final LocalDateTime now = expiration.plusMinutes(5);    // 5 min después de expirar
    final User user = aUserWithResetTokenAndExpiration("[TOKEN]", expiration);

    final boolean result = user.hasValidResetToken(now);

    Assertions.assertFalse(result);
}
```

---

## 5. VERIFICACIÓN POST-FIX

### 5.1 Comandos automáticos

```bash
# El método sin args sigue existiendo (retrocompatibilidad)
grep -n 'public boolean hasValidVerificationToken()\|public boolean hasValidResetToken()' models/src/main/java/ar/edu/itba/paw/models/User.java
# 2 matches

# El método con arg también
grep -n 'public boolean hasValidVerificationToken(final LocalDateTime\|public boolean hasValidResetToken(final LocalDateTime' models/src/main/java/ar/edu/itba/paw/models/User.java
# 2 matches

# Services usan el overload con arg (nueva preferencia)
grep -rn 'hasValidVerificationToken(now)\|hasValidResetToken(now)' services/src/main/java/
# >= 1 match

mvn clean compile && mvn test
```

### 5.2 Pruebas manuales

1. Solicitar reset → recibir email → click link → cambiar password (debe funcionar antes y después del fix; no es regresión).
2. Solicitar reset → esperar 1 hora → click link → debe mostrar "token expirado".

---

## 6. RIESGOS Y EDGE CASES

- **JSPs que llamen a `${user.hasValidVerificationToken}`**: el overload sin args sigue existiendo, no se rompe.
- **Tests existentes** que usen el overload sin args: siguen funcionando.

---

## 7. DEFINICIÓN DE HECHO

- [ ] `User.java` tiene los 4 métodos (2 overloads × 2 tokens).
- [ ] `PasswordResetServiceImpl` y `EmailVerificationServiceImpl` usan el overload con arg.
- [ ] Tests del modelo cubren válido + expirado para ambos tokens.
- [ ] `mvn clean compile && mvn test` verde.
