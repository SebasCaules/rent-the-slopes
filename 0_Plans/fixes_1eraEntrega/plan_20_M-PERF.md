# [M-PERF] `CurrentUserAdvice` ejecuta `findByEmail` por request — MEDIA

> Auditor: Claudio. Severidad: **MEDIA**. Tiempo estimado: 15-30 min.
> Dependencias: ninguna. Coordina con plan_21_M-PERF2 (mismo patrón en interceptor).

---

## 1. ANÁLISIS DE FALLA

`CurrentUserAdvice.loggedUser()` ejecuta `userService.findByEmail(auth.getName())` en **cada request autenticado**. Spring invoca el `@ModelAttribute("loggedUser")` antes de cada handler — eso significa **1 SELECT extra a `users` por cada GET/POST de la app**.

```java
@ModelAttribute("loggedUser")
public User loggedUser() {
    final Authentication auth = SecurityContextHolder.getContext().getAuthentication();
    if (auth == null || !auth.isAuthenticated() || "anonymousUser".equals(auth.getName())) {
        return null;
    }
    final User user = userService.findByEmail(auth.getName()).orElse(null);  // ← N=requests
    LOGGER.debug("Logged user is {}", user);
    return user;
}
```

El `User` ya está en memoria dentro de `AuthUser.getUser()` (la clase del proyecto envuelve al `User` en el `Principal` de Spring Security — verificar `AuthUser.java:17`: `public User getUser() { return user; }`). Ir a la BD por algo que el framework ya tiene en RAM es desperdicio puro.

Adicionalmente:
1. **Log de PII**: `LOGGER.debug("Logged user is {}", user)` invoca `User.toString()` que probablemente serializa email, nombre, address. En `logback.xml` con `ar.edu.itba` en DEBUG (cubierto por plan_24_M-LOG), eso queda en logs de producción. GDPR/LGPD no se cumplen.
2. **Stale data acceptable**: el `User` en `AuthUser` se carga en login y queda en sesión. Si el user actualiza su nombre desde profile, el cambio se ve en la próxima request porque `UserDetailsService` es la fuente de truth y el self-update probablemente refresca el principal — verificar el flujo. Si el flujo NO refresca, hay un trade-off conocido.

PAW Wiki (`concepts/Performance.md`):
> *Evitar lookups redundantes a la BD por request. El AuthUser principal ya contiene el User completo — usarlo en lugar de re-fetchear.*

## 2. CONTEXTO DEL CÓDIGO ACTUAL

Archivo: `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/CurrentUserAdvice.java` (archivo entero, 35 líneas)
```java
package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.services.UserService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

@ControllerAdvice(basePackages = "ar.edu.itba.paw.webapp.controller")
public class CurrentUserAdvice {

    private static final Logger LOGGER = LoggerFactory.getLogger(CurrentUserAdvice.class);

    private final UserService userService;

    @Autowired
    public CurrentUserAdvice(final UserService userService) {
        this.userService = userService;
    }

    @ModelAttribute("loggedUser")
    public User loggedUser() {
        final Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || "anonymousUser".equals(auth.getName())) {
            return null;
        }
        final User user = userService.findByEmail(auth.getName()).orElse(null);    // ← BD por request
        LOGGER.debug("Logged user is {}", user);                                    // ← PII en logs
        return user;
    }
}
```

Archivo: `webapp/src/main/java/ar/edu/itba/paw/webapp/auth/AuthUser.java` — confirma `getUser()` está disponible:
```java
public class AuthUser extends org.springframework.security.core.userdetails.User {
    private final User user;

    public AuthUser(final User user, final Collection<? extends GrantedAuthority> authorities) {
        super(user.getEmail(), user.getPassword(), user.isVerified(), true, true, true, authorities);
        this.user = user;
    }

    public User getUser() { return user; }
    public Long getUserId() { return user.getId(); }
}
```

## 3. OBJETIVOS DE INTERVENCIÓN

- `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/CurrentUserAdvice.java` — reescribir `loggedUser()` para leer el `User` desde `AuthUser.getUser()` sin tocar la BD. Eliminar inyección de `UserService`. Reducir el `LOGGER.debug` para no exponer PII (loggear solo `user.getId()` o nada).

## 4. PASOS DE REFACTORIZACIÓN

### Paso 4.1 — Reescribir `CurrentUserAdvice`

Archivo: `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/CurrentUserAdvice.java`

REEMPLAZAR el archivo entero por:
```java
package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.webapp.auth.AuthUser;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

@ControllerAdvice(basePackages = "ar.edu.itba.paw.webapp.controller")
public class CurrentUserAdvice {

    @ModelAttribute("loggedUser")
    public User loggedUser() {
        final Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()) {
            return null;
        }
        final Object principal = auth.getPrincipal();
        if (!(principal instanceof AuthUser)) {
            // anonymousUser, or any other non-AuthUser principal
            return null;
        }
        return ((AuthUser) principal).getUser();
    }
}
```

Cambios:
- Sin `UserService` (eliminado del campo y del constructor).
- Sin `LOGGER.debug` con el `User` completo (sin PII).
- `instanceof AuthUser` en lugar de chequear `"anonymousUser".equals(auth.getName())` (más explícito y robusto).
- Sin BD lookup.

## 5. VERIFICACIÓN POST-FIX

### 5.1 Comandos automáticos

```bash
cd /Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10

# A. CurrentUserAdvice no inyecta UserService
grep -n "UserService" webapp/src/main/java/ar/edu/itba/paw/webapp/controller/CurrentUserAdvice.java
# Esperado: 0 matches

# B. Usa AuthUser.getUser()
grep -n "AuthUser" webapp/src/main/java/ar/edu/itba/paw/webapp/controller/CurrentUserAdvice.java
# Esperado: 2+ matches (import + cast)

# C. No loggea el user completo
grep -n "LOGGER" webapp/src/main/java/ar/edu/itba/paw/webapp/controller/CurrentUserAdvice.java
# Esperado: 0 matches

# D. Compila + tests
mvn -q clean compile
mvn -q test
```

### 5.2 Pruebas manuales (con `mvn jetty:run` y `logback.xml` en DEBUG temporalmente)

| # | Acción | Pre-fix | Post-fix |
|---|--------|---------|----------|
| 1 | Login + abrir `/dashboard/my-rents` (1 request) | log de DEBUG con `users` SELECT | NO log de SELECT a `users` |
| 2 | Navegar 10 páginas internas | 10 SELECTs a `users` | 0 SELECTs a `users` por advice |
| 3 | El `${loggedUser.name}` aparece en navbar | sí | sí (mismo) |
| 4 | El `${loggedUser.id}` se usa en handlers | OK | OK |
| 5 | User cambia su nombre desde profile, va a otra página | navbar muestra nombre nuevo | navbar muestra nombre **viejo** hasta re-login (trade-off) |

(Item 5 es el trade-off documentado. Si se quiere refresh, el `ProfileController.updateName` debería actualizar `AuthUser.getUser()` también — fuera del scope de este plan, agregar TODO.)

### 5.3 Tests a agregar

No aplica directamente — es un advice. Test de integración con MockMvc opcional:
```java
@Test
public void testLoggedUserWhenAnonymousThenNull() throws Exception {
    mockMvc.perform(get("/").with(anonymous()))
        .andExpect(model().attribute("loggedUser", (Object) null));
}

@Test
public void testLoggedUserWhenAuthUserThenReturnsUser() throws Exception {
    mockMvc.perform(get("/").with(user(buildAuthUser())))
        .andExpect(model().attributeExists("loggedUser"));
}
```

## 6. RIESGOS Y EDGE CASES

- **Stale data trade-off.** El `User` en `AuthUser` se llena en login y se mantiene en la sesión. Si el user actualiza su email/nombre/address en `/profile`, el `loggedUser` modelo NO refleja el cambio hasta re-login (o hasta que el `ProfileController` invalide y rebuild la sesión). Trade-off explícito: aceptable para Sprint 1/2; si la cátedra exige refresh inmediato, agregar:
  ```java
  // En ProfileController.updateXxx:
  AuthUser updated = new AuthUser(updatedUser, currentAuth.getAuthorities());
  SecurityContextHolder.getContext().setAuthentication(
      new UsernamePasswordAuthenticationToken(updated, currentAuth.getCredentials(), updated.getAuthorities()));
  ```
- **`UserDetailsService.loadUserByUsername`.** Ese método sí toca BD (en login y al refresh de remember-me). NO se cambia — sigue siendo la fuente de truth.
- **`@ControllerAdvice` scope.** `basePackages = "ar.edu.itba.paw.webapp.controller"` cubre todos los controllers del paquete. Si se agregan controllers fuera, no reciben `loggedUser`. No afecta este plan.
- **Coordinación con plan_21_M-PERF2.** Mismo patrón en `PersistingLocaleChangeInterceptor`. Aplicar ambos.
- **Coordinación con plan_24_M-LOG.** El `LOGGER.debug` con `User` completo era una de las fuentes de PII en logs. Eliminarlo en este plan reduce el problema independiente de M-LOG.

## 7. DEFINICIÓN DE HECHO

- [ ] `CurrentUserAdvice` no inyecta `UserService`.
- [ ] `CurrentUserAdvice.loggedUser()` lee de `AuthUser.getUser()`.
- [ ] No hay `LOGGER` en el archivo (o si hay, no loggea el `User` completo).
- [ ] `mvn clean compile` pasa.
- [ ] `mvn test` pasa.
- [ ] Manual: con `logback.xml` en DEBUG, navegación NO genera SELECT a `users` por request.
- [ ] Manual: navbar y handlers siguen usando `${loggedUser.xxx}` correctamente.
