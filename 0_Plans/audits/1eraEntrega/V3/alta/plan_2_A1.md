# [A1] Estado zombi en registro post token issuance failure — ALTA

> Auditor: Claude Opus 4.7 (Forensic V3). Severidad: **ALTA**. Tiempo estimado: 1.5 h.
> Dependencias: ninguna.

---

## 1. ANÁLISIS DE FALLA

`LoginController.register()` crea el user y luego llama a `emailVerificationService.issueToken(user.getId())`. Si esa llamada lanza `RuntimeException` (BD intermitente, SMTP caído, fallo de mailSender), el controller **swallea la excepción** con `LOGGER.error` y redirige a `/verify-email/sent` igual.

Resultado: el user queda en BD sin `verification_token` ni `verification_token_expiration`. La pantalla "Revisamos tu email" miente — nunca llegará un email. El user no puede loguear (es `unverified`) y tampoco hay UX que lo guíe a "reverificar" desde esa pantalla.

**Vector**: cualquier blip de SMTP o BD durante registro. En el server compartido del cuatri, donde 30 grupos comparten Tomcat + DB, esto pasa. El corrector probablemente lo ve como "estado inconsistente post-registro".

---

## 2. CONTEXTO DEL CÓDIGO ACTUAL

### Archivo: `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/LoginController.java`

```java
// líneas 93-102
final User user = result.getUser();
if (result.getStatus() == RegistrationResult.Status.CREATED) {
    LOGGER.debug("Registered new user id={} email={}", user.getId(), user.getEmail());
    userService.updatePreferredLanguage(user.getId(), locale.toLanguageTag());
    try {
        emailVerificationService.issueToken(user.getId());
    } catch (final RuntimeException ex) {
        LOGGER.error("Verification token issuance failed userId={} — user can request resend",
                user.getId(), ex);
    }
    return new ModelAndView("redirect:/verify-email/sent?email=" +
            URLEncoder.encode(user.getEmail(), StandardCharsets.UTF_8));
}
```

### Archivo: `services/src/main/java/ar/edu/itba/paw/services/UserServiceImpl.java`

`createUser()` (línea 38-45) es transaccional pero la transacción **termina ahí** — el `issueToken` corre fuera de ella, en su propio `@Transactional` (definido en `EmailVerificationServiceImpl.issueToken`).

---

## 3. OBJETIVOS DE INTERVENCIÓN

1. Que la creación del user + emisión del token corran en una **sola transacción**. Si el token falla, el `INSERT user` revierte.
2. Eliminar el try/catch del controller (CLAUDE.md §Error Handling).
3. Que las excepciones se propaguen al `GlobalExceptionHandler` (que ya las loguea como ERROR y muestra `error/500` o, idealmente, una pantalla "no pudimos completar el registro").

Archivos:
- [`webapp/.../LoginController.java`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/LoginController.java)
- [`services/.../UserServiceImpl.java`](../../../../services/src/main/java/ar/edu/itba/paw/services/UserServiceImpl.java)
- [`service-contracts/.../UserService.java`](../../../../service-contracts/src/main/java/ar/edu/itba/paw/services/UserService.java)

---

## 4. PASOS DE REFACTORIZACIÓN

### Paso 4.1 — Agregar `register()` al contrato del service

**Archivo:** `service-contracts/src/main/java/ar/edu/itba/paw/services/UserService.java`

**ANTES:** (no existe `register`).

**DESPUÉS:**

```java
/**
 * Crea un user y emite el token de verificación de email en una sola transacción.
 * Si la emisión del token falla, el INSERT user revierte.
 */
RegistrationResult register(String name, String surname, String email, String rawPassword,
                            String preferredLanguageTag);
```

### Paso 4.2 — Implementar `register()` en `UserServiceImpl`

**Archivo:** `services/src/main/java/ar/edu/itba/paw/services/UserServiceImpl.java`

**Inyectar `EmailVerificationService`** (sí — es service ↔ service, permitido).

**ANTES:** (no existe `register`).

**DESPUÉS:**

```java
@Autowired
private EmailVerificationService emailVerificationService;   // o constructor injection

@Override
@Transactional
public RegistrationResult register(final String name, final String surname,
                                    final String email, final String rawPassword,
                                    final String preferredLanguageTag) {
    // ... lógica que hoy vive en LoginController:
    // 1. Validar guest user, etc.
    final User user = userDao.createUser(name, surname, email,
            passwordEncoder.encode(rawPassword), null);
    if (preferredLanguageTag != null) {
        userDao.updatePreferredLanguage(user.getId(), preferredLanguageTag);
    }
    emailVerificationService.issueToken(user.getId());   // si falla, todo rollback
    LOGGER.info("User registered id={} email={}", user.getId(), user.getEmail());
    return RegistrationResult.created(user);
}
```

### Paso 4.3 — Limpiar `LoginController`

**Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/LoginController.java`

**ANTES (líneas 89-104):**

```java
final RegistrationResult result = userService.create(...);
final User user = result.getUser();
if (result.getStatus() == RegistrationResult.Status.CREATED) {
    LOGGER.debug("Registered new user id={} email={}", user.getId(), user.getEmail());
    userService.updatePreferredLanguage(user.getId(), locale.toLanguageTag());
    try {
        emailVerificationService.issueToken(user.getId());
    } catch (final RuntimeException ex) {
        LOGGER.error("Verification token issuance failed userId={} — user can request resend",
                user.getId(), ex);
    }
    return new ModelAndView("redirect:/verify-email/sent?email=" + ...);
}
```

**DESPUÉS:**

```java
final RegistrationResult result = userService.register(
        form.getName(), form.getSurname(), form.getEmail(),
        form.getPassword(), locale.toLanguageTag());
final User user = result.getUser();
if (result.getStatus() == RegistrationResult.Status.CREATED) {
    LOGGER.debug("Registered new user id={}", user.getId());
    return new ModelAndView("redirect:/verify-email/sent?email=" +
            URLEncoder.encode(user.getEmail(), StandardCharsets.UTF_8));
}
```

(Eliminar el `@Autowired private EmailVerificationService emailVerificationService` del controller — ya no se usa directamente.)

### Paso 4.4 — Validar/extender `GlobalExceptionHandler`

Si `issueToken` falla con `RuntimeException`, el controller la propaga. El `GlobalExceptionHandler.handle500` (catchall) la captura y muestra `error/500`. Para mejor UX, considerar agregar una excepción `VerificationTokenIssueException` y un handler que redirija a `error/registration-failed.jsp` con un mensaje "no pudimos enviar el email de verificación, intentá de nuevo en unos minutos".

(Opcional — no bloqueante para cerrar A1.)

---

## 5. VERIFICACIÓN POST-FIX

### 5.1 Comandos automáticos

```bash
# Confirmar que el try/catch desapareció
grep -n 'catch.*RuntimeException' webapp/src/main/java/ar/edu/itba/paw/webapp/controller/LoginController.java
# 0 matches

# Confirmar que UserService.register existe
grep -n 'register' service-contracts/src/main/java/ar/edu/itba/paw/services/UserService.java
# debe haber 1+ match

mvn clean compile && mvn test -pl services
```

### 5.2 Pruebas manuales

Para forzar el fallo del email service en dev:

1. Comentar `mail.password` en `application.properties`.
2. Reiniciar Jetty.
3. Registrarse con un email nuevo.
4. **Pre-fix**: registro "exitoso", redirección a `/verify-email/sent`, user en BD sin token.
5. **Post-fix**: registro falla con `error/500` (o pantalla específica), user **NO** en BD (transacción revertida).

### 5.3 Tests a agregar

```java
@Test
public void testRegisterWhenIssueTokenFailsRollsBackUserCreation() {
    // 1. Arrange
    Mockito.when(userDao.createUser(...)).thenReturn(aNewUser());
    Mockito.doThrow(new RuntimeException("SMTP down"))
        .when(emailVerificationService).issueToken(Mockito.anyLong());

    // 2. Exercise + 3. Assert
    Assertions.assertThrows(RuntimeException.class,
        () -> userService.register("[NAME]", "[SURNAME]", "[EMAIL]", "[PASSWORD]", "es"));

    // El test no necesita verificar rollback — Spring lo garantiza.
    // Lo que validamos es que la excepción se propaga (no se swallowea).
}
```

---

## 6. RIESGOS Y EDGE CASES

- **Guest users**: `LoginController.register` también maneja el caso "user invitado completa registro" (`RegistrationResult.Status.GUEST_COMPLETED`). El nuevo `UserService.register` debe distinguir create vs complete y emitir token solo en create.
- **Rollback con `@Async`**: si `issueToken` internamente delega el send a `@Async` (como hace `EmailService.sendXxx`), el await no bloquea — la transacción del registro **commitea antes de que el email se envíe**. El rollback solo cubre el `userDao.createUser` + el `INSERT verification_token`, pero no el envío del email. Es OK: si el envío falla, hay un user con token válido; el user puede hacer "reenviar email de verificación".
- **Tests existentes**: `LoginControllerTest` (si existe) puede mockear `emailVerificationService.issueToken`. Validar que aún funciona.

---

## 7. DEFINICIÓN DE HECHO

- [ ] `UserService.register(...)` declarada y implementada.
- [ ] `LoginController.register()` no tiene try/catch.
- [ ] Test unitario que valida que un fallo en `issueToken` propaga la excepción.
- [ ] Prueba manual con SMTP offline confirma que el user NO queda en BD.
- [ ] `mvn clean compile && mvn test` verde.
