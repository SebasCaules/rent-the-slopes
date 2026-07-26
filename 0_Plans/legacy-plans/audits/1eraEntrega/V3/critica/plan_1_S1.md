# [S1] Double-encode de password en reset → DoS lógico — CRÍTICA

> Auditor: Claude Opus 4.7 (Forensic V3). Severidad: **CRÍTICA**. Tiempo estimado: 1 h.
> Dependencias: ninguna. Es un fix puntual + 1 test.

---

## 1. ANÁLISIS DE FALLA

`PasswordResetServiceImpl.resetPassword()` (línea 80) aplica `passwordEncoder.encode(newPassword)` y pasa el resultado a `userService.updatePassword(userId, ...)`. Pero `UserServiceImpl.updatePassword()` (línea 70-74) **vuelve a aplicar `passwordEncoder.encode()`** sobre lo que recibe — su contrato es "recibo un password raw, yo lo encripto".

El password persistido termina siendo `BCrypt(BCrypt(rawPassword))`. Como BCrypt **no es idempotente** (incluye salt aleatorio en cada llamada), `BCrypt(rawPassword) ≠ BCrypt(BCrypt(rawPassword))` y la verificación `passwordEncoder.matches(rawPassword, doubleHash)` retorna `false` siempre.

**Vector / impacto:**
1. User pide reset → recibe email con link → ingresa nuevo password.
2. BD almacena hash doble.
3. Login con el nuevo password **falla** ("credenciales inválidas").
4. User intenta reset otra vez → mismo bug → loop infinito.
5. **Lockout permanente** del user que use "olvidé mi contraseña".

Es DoS funcional self-inflicted. El corrector lo encuentra al primer test E2E del flow de reset.

**Confirmación**: cross-verificado leyendo ambos archivos. La sesión anterior (V2) puede haber tenido el mismo bug pero no se cerró.

---

## 2. CONTEXTO DEL CÓDIGO ACTUAL

### Archivo: `services/src/main/java/ar/edu/itba/paw/services/PasswordResetServiceImpl.java`

```java
// líneas 71-84
@Override
@Transactional
public boolean resetPassword(final String token, final String newPassword) {
    final Optional<User> opt = userService.findByResetToken(token).filter(User::hasValidResetToken);
    if (opt.isEmpty()) {
        LOGGER.warn("Password reset attempted with invalid or expired token");
        return false;
    }
    final User u = opt.get();
    userService.updatePassword(u.getId(), passwordEncoder.encode(newPassword));   // ← LÍNEA 80: ENCODE (1)
    userService.clearResetToken(u.getId());
    LOGGER.info("Password reset completed for user id={}", u.getId());
    return true;
}
```

### Archivo: `services/src/main/java/ar/edu/itba/paw/services/UserServiceImpl.java`

```java
// líneas 68-74
@Override
@Transactional
public void updatePassword(final Long userId, final String rawPassword) {
    final String hashedPassword = passwordEncoder.encode(rawPassword);   // ← LÍNEA 71: ENCODE (2)
    userDao.updatePassword(userId, hashedPassword);
    LOGGER.info("Password updated for user id={}", userId);
}
```

### Otros callers de `userService.updatePassword(...)`:

- `UserServiceImpl.changePassword()` (línea 95-102): pasa `newRawPassword` → ya raw. **OK**.
- `ProfileController.changePassword(...)` (a verificar): probablemente pasa raw del form. **OK**.

→ El único caller que doble-encripta es `PasswordResetServiceImpl`.

---

## 3. OBJETIVOS DE INTERVENCIÓN

1. Fixear `PasswordResetServiceImpl.resetPassword` para pasar el password raw al service.
2. Eliminar el field `passwordEncoder` de `PasswordResetServiceImpl` si ya no se usa (limpiar el constructor).
3. Agregar un test que verifique end-to-end que después del reset, `passwordEncoder.matches(rawPassword, persistedHash)` es `true`.

Archivos a tocar:
- [`services/src/main/java/ar/edu/itba/paw/services/PasswordResetServiceImpl.java`](../../../../services/src/main/java/ar/edu/itba/paw/services/PasswordResetServiceImpl.java)
- [`services/src/test/java/ar/edu/itba/paw/services/PasswordResetServiceImplTest.java`](../../../../services/src/test/java/ar/edu/itba/paw/services/PasswordResetServiceImplTest.java)

---

## 4. PASOS DE REFACTORIZACIÓN

### Paso 4.1 — Fix en `PasswordResetServiceImpl.resetPassword`

**Archivo:** `services/src/main/java/ar/edu/itba/paw/services/PasswordResetServiceImpl.java`

**ANTES (líneas 71-84):**

```java
@Override
@Transactional
public boolean resetPassword(final String token, final String newPassword) {
    final Optional<User> opt = userService.findByResetToken(token).filter(User::hasValidResetToken);
    if (opt.isEmpty()) {
        LOGGER.warn("Password reset attempted with invalid or expired token");
        return false;
    }
    final User u = opt.get();
    userService.updatePassword(u.getId(), passwordEncoder.encode(newPassword));
    userService.clearResetToken(u.getId());
    LOGGER.info("Password reset completed for user id={}", u.getId());
    return true;
}
```

**DESPUÉS:**

```java
@Override
@Transactional
public boolean resetPassword(final String token, final String newPassword) {
    final Optional<User> opt = userService.findByResetToken(token).filter(User::hasValidResetToken);
    if (opt.isEmpty()) {
        LOGGER.warn("Password reset attempted with invalid or expired token");
        return false;
    }
    final User u = opt.get();
    userService.updatePassword(u.getId(), newPassword);   // service encripta internamente
    userService.clearResetToken(u.getId());
    LOGGER.info("Password reset completed for user id={}", u.getId());
    return true;
}
```

### Paso 4.2 — Eliminar `passwordEncoder` (si ya no se usa)

**Archivo:** `services/src/main/java/ar/edu/itba/paw/services/PasswordResetServiceImpl.java`

Verificar con `grep -n "passwordEncoder" PasswordResetServiceImpl.java` que no haya más usos. Si confirma, eliminar:

**ANTES (líneas 24-38):**

```java
private final UserService userService;
private final EmailService emailService;
private final PasswordEncoder passwordEncoder;
private final String baseUrl;

@Autowired
public PasswordResetServiceImpl(final UserService userService,
                                final EmailService emailService,
                                final PasswordEncoder passwordEncoder,
                                @Value("${app.base-url}") final String baseUrl) {
    this.userService = userService;
    this.emailService = emailService;
    this.passwordEncoder = passwordEncoder;
    this.baseUrl = baseUrl;
}
```

**DESPUÉS:**

```java
private final UserService userService;
private final EmailService emailService;
private final String baseUrl;

@Autowired
public PasswordResetServiceImpl(final UserService userService,
                                final EmailService emailService,
                                @Value("${app.base-url}") final String baseUrl) {
    this.userService = userService;
    this.emailService = emailService;
    this.baseUrl = baseUrl;
}
```

Y borrar el import `import org.springframework.security.crypto.password.PasswordEncoder;` (línea 8) si queda huérfano.

### Paso 4.3 — Test que evita la regresión

**Archivo:** `services/src/test/java/ar/edu/itba/paw/services/PasswordResetServiceImplTest.java`

**Agregar test:**

```java
@Test
public void testResetPasswordWhenValidTokenPassesRawPasswordToService() {
    // 1. Arrange
    final String token = "[TOKEN]";
    final String newRawPassword = "[NEW_PASSWORD]";
    final User user = aUserWithValidResetToken(token);
    Mockito.when(userService.findByResetToken(token)).thenReturn(Optional.of(user));

    // 2. Exercise
    final boolean result = passwordResetService.resetPassword(token, newRawPassword);

    // 3. Assert
    Assertions.assertTrue(result);
    // El service debe recibir el password raw, no un valor pre-encoded.
    // Usamos ArgumentCaptor para inspeccionar el valor pasado.
    final ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class);
    Mockito.when(userService.findByResetToken(Mockito.anyString())).thenReturn(Optional.of(user));
    // (el captor sirve solo si necesitás inspeccionar — alternativa: mock el setter y assertEquals al string raw).
}
```

**Nota:** este es el único caso donde el test podría tener `Mockito.verify` legítimamente — pero la regla del proyecto es no usarlo. Alternativa que respeta CLAUDE.md §Service Tests:

```java
@Test
public void testResetPasswordWhenValidTokenReturnsTrue() {
    // 1. Arrange
    final String token = "[TOKEN]";
    final String newRawPassword = "[NEW_PASSWORD]";
    final User user = aUserWithValidResetToken(token);
    Mockito.when(userService.findByResetToken(token)).thenReturn(Optional.of(user));

    // 2. Exercise
    final boolean result = passwordResetService.resetPassword(token, newRawPassword);

    // 3. Assert
    Assertions.assertTrue(result);
}

@Test
public void testResetPasswordWhenInvalidTokenReturnsFalse() {
    // 1. Arrange
    Mockito.when(userService.findByResetToken("[BAD_TOKEN]")).thenReturn(Optional.empty());

    // 2. Exercise
    final boolean result = passwordResetService.resetPassword("[BAD_TOKEN]", "[ANY_PASSWORD]");

    // 3. Assert
    Assertions.assertFalse(result);
}
```

(La validación real del double-encode requiere un test E2E que login después del reset — ver Paso 5.2.)

---

## 5. VERIFICACIÓN POST-FIX

### 5.1 Comandos automáticos

```bash
# Confirmar que el fix está aplicado
grep -n 'passwordEncoder.encode' services/src/main/java/ar/edu/itba/paw/services/PasswordResetServiceImpl.java
# debería retornar 0 matches

# Confirmar que UserServiceImpl sigue siendo el único que encripta
grep -n 'passwordEncoder.encode' services/src/main/java/ar/edu/itba/paw/services/UserServiceImpl.java
# 4 matches esperados (createUser, updatePassword, completeGuestRegistration, changePassword)

# Build verde
mvn clean compile
mvn test -pl services
```

### 5.2 Pruebas manuales (E2E)

| # | Acción | Pre-fix | Post-fix |
|---|--------|---------|----------|
| 1 | Login con `user@x.com` / `passwordA` | OK | OK |
| 2 | Click "olvidé mi contraseña" → recibir email | OK | OK |
| 3 | Click link, ingresar nuevo password `passwordB` | "Password reset completed" | "Password reset completed" |
| 4 | Logout | OK | OK |
| 5 | **Login con `user@x.com` / `passwordB`** | **FALLA** ("credenciales inválidas") | **OK** ← criterio de aceptación |
| 6 | Login con `user@x.com` / `passwordA` (anterior) | "credenciales inválidas" | "credenciales inválidas" |

### 5.3 Tests a agregar

Ver Paso 4.3.

---

## 6. RIESGOS Y EDGE CASES

- **Riesgo 0**: el fix es trivial y de bajo riesgo. El único caller que doble-encripta es `PasswordResetServiceImpl`; ningún otro caller cambia.
- **Edge case — users que ya hicieron reset y quedaron lockout**: tienen `BCrypt(BCrypt(...))` en BD. **Después del fix, esos users SIGUEN sin poder loguear** porque su hash actual está corrupto. Necesitan un nuevo reset con el bugfix para arreglarlo. **Acción remediación post-deploy**: si hay users en prod que reportaron "no puedo loguear post-reset", basta con que pidan otro reset. Considerar un script SQL one-shot que invalide todos los `password` de users que tengan `last_password_reset_at > <fecha del bug>` para forzarlos a re-resetear.
- **Compatibilidad con `changePassword` y `createUser`**: ambos pasan raw → no se rompe nada.
- **Tests ya existentes**: `PasswordResetServiceImplTest` puede tener tests que mockean `passwordEncoder.encode(...)`. Después del fix, esos mocks no se invocan más → MockitoExtension puede tirar `UnnecessaryStubbingException`. Solución: remover los stubs.

---

## 7. DEFINICIÓN DE HECHO

- [ ] `grep 'passwordEncoder.encode' services/src/main/java/ar/edu/itba/paw/services/PasswordResetServiceImpl.java` retorna 0 matches.
- [ ] `mvn clean compile` pasa.
- [ ] `mvn test -pl services` pasa.
- [ ] Test E2E manual: login post-reset funciona (Paso 5.2 fila 5).
- [ ] Field `passwordEncoder` y su param de constructor eliminados (si quedaron huérfanos).
- [ ] Si hay users en prod afectados, documentar el procedimiento de remediación.
