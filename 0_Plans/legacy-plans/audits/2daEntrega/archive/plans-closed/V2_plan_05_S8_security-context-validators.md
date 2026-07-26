# [S8] `SecurityContextHolder` fuera de `webapp.auth`/`CurrentUserAdvice` — ALTA

> Severidad: **ALTA**. Tiempo: 1-2 h.

## Problema

`docs/security.md` §"SecurityContextHolder — strict placement rule" enumera dónde está permitido:
| Capa | Allowed? |
|---|---|
| Controllers | NO |
| Services | NO |
| `webapp.auth` package | YES |
| `@ControllerAdvice` (`CurrentUserAdvice`) | YES |

Hay 3 violaciones:
- `CurrentPasswordMatchesValidator.java:24` — validator accede a auth para leer current user
- `NotSelfProviderValidator.java:51` — duplica regla de `RentAccessHandler.canCreateRent`
- `PersistingLocaleChangeInterceptor.java:60` — interceptor accede a auth

`WebAuthConfig.java:115` también accede pero ya está en el package `config` que es parte del wiring de auth — discutible, lo dejo como observación.

## Fix

### CurrentPasswordMatchesValidator

Opción 1 (recomendada): el form recibe el user via un campo `userId` o `currentEmail` (set en el controller que invoca `@Valid`), y el validator lo lee del form.
```java
public class ChangePasswordForm {
    private Long userId;    // set by controller via setUserId
    private String currentPassword;
    private String newPassword;
    // ...
}

public class CurrentPasswordMatchesValidator
        implements ConstraintValidator<CurrentPasswordMatches, ChangePasswordForm> {

    @Autowired private UserService userService;

    @Override
    public boolean isValid(ChangePasswordForm form, ConstraintValidatorContext ctx) {
        final User user = userService.findById(form.getUserId()).orElse(null);
        if (user == null || user.getPassword() == null) return false;
        return passwordEncoder.matches(form.getCurrentPassword(), user.getPassword());
    }
}
```
Controller setea `form.setUserId(loggedUser.getId())` antes de `@Valid`.

### NotSelfProviderValidator

Mismo patrón: el form tiene `Long renterId` (set por controller), el validator chequea `product.getProviderId() != form.getRenterId()`. Borrar `SecurityContextHolder.getContext()...`.

### PersistingLocaleChangeInterceptor

Un `HandlerInterceptor` ya recibe `HttpServletRequest`. Para el principal autenticado, usar `request.getUserPrincipal()` (Servlet API) o resolverlo desde `webapp.auth` helper:
```java
// En webapp.auth o util:
public final class CurrentUserHelper {
    public static Optional<Authentication> currentAuth() {
        return Optional.ofNullable(SecurityContextHolder.getContext().getAuthentication())
                .filter(a -> a.isAuthenticated() && !"anonymousUser".equals(a.getName()));
    }
}
```
El interceptor importa este helper. El uso del `SecurityContextHolder` queda confinado a `webapp.auth` (autorizado por docs).

## Archivos afectados

- `webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/CurrentPasswordMatchesValidator.java`
- `webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/NotSelfProviderValidator.java`
- `webapp/src/main/java/ar/edu/itba/paw/webapp/interceptor/PersistingLocaleChangeInterceptor.java`
- Posiblemente `webapp/src/main/java/ar/edu/itba/paw/webapp/auth/CurrentUserHelper.java` (nuevo)

## Verificación

```bash
grep -rn "SecurityContextHolder" webapp/src/main/java | grep -v webapp/auth | grep -v CurrentUserAdvice
# (esperado: 0 matches después del fix)
```

## Justificación

- `docs/security.md` §"SecurityContextHolder — strict placement rule" (tabla explícita)
- `wiki/concepts/spring-security.md` §"Single source of truth para auth"
- `docs/forms-and-validation.md` §"Validators that need database access" — validators consumen services con datos pre-resueltos
