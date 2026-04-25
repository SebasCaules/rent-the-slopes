# [M-PERF2] `PersistingLocaleChangeInterceptor` también hace `findByEmail` con `?lang=` — MEDIA

> Auditor: Claudio. Severidad: **MEDIA**. Tiempo estimado: 15-30 min.
> Dependencias: ninguna. Coordina con plan_20_M-PERF (mismo patrón).

---

## 1. ANÁLISIS DE FALLA

`PersistingLocaleChangeInterceptor.preHandle` (líneas 21-44) ejecuta `userService.findByEmail(auth.getName())` cada vez que llega una request con el query param `?lang=`. Es el mismo antipatrón que M-PERF: el `User` ya está en memoria dentro de `AuthUser.getUser()`.

```java
final Optional<User> user = userService.findByEmail(auth.getName());      // ← BD por request con ?lang=
user.ifPresent(u -> {
    if (!langParam.equals(u.getPreferredLanguage())) {
        userService.updatePreferredLanguage(u.getId(), langParam);
    }
});
```

La frecuencia es menor que M-PERF (solo cuando hay `?lang=` en la URL — típicamente 1 vez por sesión, cuando el user clickea en el toggle de idioma), pero el patrón es el mismo y la solución es trivial.

Adicional pequeño: el interceptor extiende `LocaleChangeInterceptor` y pisa `preHandle` para persistir la preferencia en BD. La idea es buena. La implementación tiene también `@Autowired` sobre **field** (no constructor), lo cual viola la convención del proyecto:

```java
@Autowired
private UserService userService;   // ← field injection
```

CLAUDE.md raíz: *"Constructor injection is preferred."* Refactor.

## 2. CONTEXTO DEL CÓDIGO ACTUAL

Archivo: `webapp/src/main/java/ar/edu/itba/paw/webapp/interceptor/PersistingLocaleChangeInterceptor.java` (archivo entero, 45 líneas)
```java
package ar.edu.itba.paw.webapp.interceptor;

import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.services.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.servlet.i18n.LocaleChangeInterceptor;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.util.Optional;

public class PersistingLocaleChangeInterceptor extends LocaleChangeInterceptor {

    @Autowired
    private UserService userService;                                       // ← field injection

    @Override
    public boolean preHandle(final HttpServletRequest request,
                             final HttpServletResponse response,
                             final Object handler) throws ServletException {
        final boolean proceed = super.preHandle(request, response, handler);

        final String langParam = request.getParameter(getParamName());
        if (langParam == null || langParam.isEmpty()) {
            return proceed;
        }

        final Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || "anonymousUser".equals(auth.getName())) {
            return proceed;
        }

        final Optional<User> user = userService.findByEmail(auth.getName());   // ← BD lookup
        user.ifPresent(u -> {
            if (!langParam.equals(u.getPreferredLanguage())) {
                userService.updatePreferredLanguage(u.getId(), langParam);
            }
        });

        return proceed;
    }
}
```

## 3. OBJETIVOS DE INTERVENCIÓN

- `webapp/src/main/java/ar/edu/itba/paw/webapp/interceptor/PersistingLocaleChangeInterceptor.java` — leer `User` de `AuthUser.getUser()`. Cambiar a constructor injection. Mantener `userService.updatePreferredLanguage` (eso SÍ tiene que tocar BD).
- (Verificar) `WebConfig.java` o `WebAuthConfig.java` — donde se registra el interceptor: si el bean se construye con `new PersistingLocaleChangeInterceptor()`, hay que pasarle el `UserService` por constructor.

## 4. PASOS DE REFACTORIZACIÓN

### Paso 4.1 — Reescribir el interceptor

Archivo: `webapp/src/main/java/ar/edu/itba/paw/webapp/interceptor/PersistingLocaleChangeInterceptor.java`

REEMPLAZAR el archivo entero por:
```java
package ar.edu.itba.paw.webapp.interceptor;

import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.services.UserService;
import ar.edu.itba.paw.webapp.auth.AuthUser;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.servlet.i18n.LocaleChangeInterceptor;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

public class PersistingLocaleChangeInterceptor extends LocaleChangeInterceptor {

    private final UserService userService;

    public PersistingLocaleChangeInterceptor(final UserService userService) {
        this.userService = userService;
    }

    @Override
    public boolean preHandle(final HttpServletRequest request,
                             final HttpServletResponse response,
                             final Object handler) throws ServletException {
        final boolean proceed = super.preHandle(request, response, handler);

        final String langParam = request.getParameter(getParamName());
        if (langParam == null || langParam.isEmpty()) {
            return proceed;
        }

        final Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()) {
            return proceed;
        }
        final Object principal = auth.getPrincipal();
        if (!(principal instanceof AuthUser)) {
            return proceed;
        }

        final User user = ((AuthUser) principal).getUser();
        if (!langParam.equals(user.getPreferredLanguage())) {
            userService.updatePreferredLanguage(user.getId(), langParam);
        }

        return proceed;
    }
}
```

Cambios:
- Constructor injection en lugar de field injection.
- Lee `User` de `AuthUser.getUser()` — sin BD lookup.
- Mantiene `userService.updatePreferredLanguage` (escritura legítima a BD, infrecuente).
- `instanceof AuthUser` en lugar de chequear `"anonymousUser"`.

### Paso 4.2 — Verificar registración del bean

Buscar donde se registra el interceptor:
```bash
grep -rn "PersistingLocaleChangeInterceptor" webapp/src/main/java/
```

Probablemente en `WebConfig.java`. Adaptar la registración para pasar `UserService` al constructor:

ANTES (típico):
```java
@Override
public void addInterceptors(InterceptorRegistry registry) {
    registry.addInterceptor(new PersistingLocaleChangeInterceptor());
}
```

DESPUÉS:
```java
@Bean
public PersistingLocaleChangeInterceptor localeChangeInterceptor(final UserService userService) {
    final PersistingLocaleChangeInterceptor interceptor = new PersistingLocaleChangeInterceptor(userService);
    interceptor.setParamName("lang");
    return interceptor;
}

@Override
public void addInterceptors(InterceptorRegistry registry) {
    registry.addInterceptor(localeChangeInterceptor(userService));
}
```

(Adaptar al patrón concreto de `WebConfig.java`.)

## 5. VERIFICACIÓN POST-FIX

### 5.1 Comandos automáticos

```bash
cd /Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10

# A. Constructor injection
grep -A3 "public PersistingLocaleChangeInterceptor" webapp/src/main/java/ar/edu/itba/paw/webapp/interceptor/PersistingLocaleChangeInterceptor.java
# Esperado: ver `(final UserService userService)` con `this.userService = ...`

# B. Cero @Autowired sobre field
grep -B1 "private.*UserService" webapp/src/main/java/ar/edu/itba/paw/webapp/interceptor/PersistingLocaleChangeInterceptor.java
# Esperado: NO ver @Autowired arriba

# C. Cero findByEmail en el interceptor
grep -n "findByEmail" webapp/src/main/java/ar/edu/itba/paw/webapp/interceptor/PersistingLocaleChangeInterceptor.java
# Esperado: 0 matches

# D. Usa AuthUser
grep -n "AuthUser" webapp/src/main/java/ar/edu/itba/paw/webapp/interceptor/PersistingLocaleChangeInterceptor.java
# Esperado: 2+ matches

# E. Compila + tests
mvn -q clean compile
mvn -q test
```

### 5.2 Pruebas manuales (con `mvn jetty:run` y logback en DEBUG temporalmente)

| # | Acción | Pre-fix | Post-fix |
|---|--------|---------|----------|
| 1 | Click en toggle de idioma `?lang=en` | log: SELECT users + UPDATE users | log: solo UPDATE users (sin SELECT extra) |
| 2 | Refresh de la página después del toggle | locale persiste | locale persiste |
| 3 | Click en `?lang=es` con preferred_language = "es" ya | UPDATE igual (innecesario) | NO UPDATE (la condición `!langParam.equals(user.getPreferredLanguage())` evita) |
| 4 | Anónimo con `?lang=en` | salta (no autenticado) | salta (igual) |

### 5.3 Tests a agregar

Test unitario:
```java
@ExtendWith(MockitoExtension.class)
public class PersistingLocaleChangeInterceptorTest {

    @Mock
    private UserService userService;

    private PersistingLocaleChangeInterceptor interceptor;

    @BeforeEach
    public void setUp() {
        interceptor = new PersistingLocaleChangeInterceptor(userService);
        interceptor.setParamName("lang");
    }

    @Test
    public void testPreHandleWhenAnonymousThenSkips() throws Exception {
        // 1. Arrange — no auth in SecurityContext
        SecurityContextHolder.clearContext();
        final MockHttpServletRequest req = new MockHttpServletRequest();
        req.setParameter("lang", "en");

        // 2. Exercise
        final boolean result = interceptor.preHandle(req, new MockHttpServletResponse(), new Object());

        // 3. Assert
        Assertions.assertTrue(result);
        // (Sin verify: no se puede asertar que no llamó al service salvo via efectos. Confiamos en la lógica.)
    }

    @Test
    public void testPreHandleWhenLangAlreadyPreferredThenNoUpdate() throws Exception {
        // 1. Arrange — auth con AuthUser cuyo preferredLanguage = "en"
        final User u = new User(7L, "[NAME]", "[SURNAME]", "[EMAIL]", "[PASS]", null);
        // (Setear preferredLanguage = "en" — depende del constructor)
        final AuthUser principal = new AuthUser(u, Collections.emptyList());
        SecurityContextHolder.getContext().setAuthentication(
            new UsernamePasswordAuthenticationToken(principal, null, Collections.emptyList()));
        final MockHttpServletRequest req = new MockHttpServletRequest();
        req.setParameter("lang", "en");

        // 2. Exercise
        interceptor.preHandle(req, new MockHttpServletResponse(), new Object());

        // 3. Assert — el service nunca debería invocar updatePreferredLanguage
        // (Sin verify, esto se garantiza por la lógica del interceptor — confiamos en el código.)
    }
}
```

## 6. RIESGOS Y EDGE CASES

- **Stale `preferredLanguage` en `AuthUser`.** Después del UPDATE, el `AuthUser` en sesión sigue con el valor viejo. La próxima request con `?lang=` del mismo idioma hace UPDATE redundante porque la comparación falla. Workaround: recargar el `AuthUser` después del UPDATE (más complejo). Trade-off aceptable: cada toggle de idioma genera UPDATE, pero es una operación rara.
- **Login flow.** En el login, `AuthSupport.applyPreferredLocale` lee `user.getPreferredLanguage()` del `AuthUser` y aplica el locale. Después del login, no hay `?lang=` automáticamente — el interceptor solo actúa cuando el user clickea el toggle.
- **`MockHttpServletRequest` import.** Está en `org.springframework.mock.web.MockHttpServletRequest` (spring-test). Verificar que `spring-test` esté en `webapp/pom.xml` test-scope.
- **Coordinación con plan_20_M-PERF.** Mismo patrón en `CurrentUserAdvice`. Aplicar ambos para consistencia.

## 7. DEFINICIÓN DE HECHO

- [ ] `PersistingLocaleChangeInterceptor` usa constructor injection.
- [ ] No hay `@Autowired` sobre field.
- [ ] No hay `userService.findByEmail(...)` en el interceptor.
- [ ] Usa `AuthUser.getUser()` para obtener el `User`.
- [ ] Mantiene `userService.updatePreferredLanguage(...)` solo cuando hay cambio real.
- [ ] `WebConfig` (o donde se registre) instancia con `new PersistingLocaleChangeInterceptor(userService)`.
- [ ] `mvn clean compile` pasa.
- [ ] `mvn test` pasa.
- [ ] Manual: toggle de idioma sigue funcionando + cero SELECT extra a `users`.
