# [C-CSRF] CSRF deshabilitado globalmente — CRÍTICA

> Auditor: Claudio. Severidad: **CRÍTICA**. Tiempo estimado: 1 h-2 h (depende de cuántos formularios necesiten ajuste).
> Dependencias: ninguna.

---

## 1. ANÁLISIS DE FALLA

`WebAuthConfig.filterChain` (línea 111) tiene literalmente esta línea:

```java
.csrf(csrf -> csrf.disable())
```

CSRF apagado, en toda la aplicación, sin condiciones. Es la primera defensa que cualquier auditor revisa en un Spring Security config y acá está desactivada de raíz. Esto convierte a la app en vulnerable al ataque más banal del catálogo OWASP: una página externa con un `<form action="https://renttheslopes.com/profile/password" method="post">` y el navegador de la víctima — autenticado por cookie de sesión — manda la request creyendo que es legítima.

PAW Wiki (`concepts/Spring Security.md`): *"Spring Security — habilitar CSRF en formularios POST. Solo deshabilitar para APIs stateless."* Esta app no es stateless (usa sesiones, `rememberMe`, JSP forms con `<form:form>`). No hay justificación para deshabilitar CSRF.

**Vector de ataque concreto**: el atacante crea `https://attacker.com/x.html`:

```html
<!DOCTYPE html>
<html><body>
<form id="f" method="post" action="https://renttheslopes.com/profile/password">
  <input name="newPassword" value="HackedPwd123!">
  <input name="confirmPassword" value="HackedPwd123!">
</form>
<script>document.getElementById('f').submit();</script>
</body></html>
```

Si la víctima visita ese link mientras está logueada en Rent The Slopes, el navegador adjunta automáticamente la cookie de sesión, el POST se ejecuta, y la contraseña queda cambiada por la del atacante. **Account takeover en un click**.

Endpoints sensibles que hoy son explotables (lista no exhaustiva):
- `POST /profile/password` — cambiar contraseña.
- `POST /profile/cbu` — cambiar CBU bancario donde el provider recibe pagos.
- `POST /profile/{name,surname,address,availability,picture,language}` — todos los campos del perfil.
- `POST /products/{id}/edit` — editar publicación.
- `POST /products/{id}/status` — eliminar / pausar publicación.
- `POST /products/{id}/rent` — crear rent en nombre de otro user.
- `POST /rents/{rentId}/respond` — aprobar / rechazar.
- `POST /rents/{rentId}/cancel`, `cancel-payment`, `accept-payment`, `initiate-payment`.
- `POST /publish` — publicar producto en nombre de la víctima.

Spring Security incluye CSRF habilitado por default y los taglibs `<form:form>` de Spring inyectan automáticamente el token oculto. El proyecto YA usa `<form:form>` en todos los formularios principales (`auth/login.jsp`, `auth/register.jsp`, `profile/index.jsp`, `publish/publishProduct.jsp`, `edit/editProduct.jsp`, `products/detail.jsp`). **El fix es eliminar la línea `.csrf(csrf -> csrf.disable())` y verificar que los pocos formularios HTML "crudos" (no `<form:form>`) sean reemplazados o reciban el token a mano.**

---

## 2. CONTEXTO DEL CÓDIGO ACTUAL

### `webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebAuthConfig.java` (líneas 55-113)

```java
// líneas 55-113 — fragmento relevante
@Bean
public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
    return http
        .sessionManagement(session -> session
            .invalidSessionUrl("/login"))
        .authorizeHttpRequests(auth -> auth
            .requestMatchers("/css/**", "/js/**", "/assets/**", "/images/**", "/favicon.ico").permitAll()
            .requestMatchers("/.well-known/**").permitAll()
            .requestMatchers("/error/**").permitAll()
            .requestMatchers(HttpMethod.GET, "/login").permitAll()
            .requestMatchers(HttpMethod.POST, "/login").permitAll()
            .requestMatchers("/register").permitAll()
            .requestMatchers("/forgot-password", "/reset-password").permitAll()
            .requestMatchers("/verify-email", "/verify-email/sent", "/verify-email/resend").permitAll()
            .requestMatchers(HttpMethod.GET, "/", "/catalog/**", "/products/**").permitAll()
            .requestMatchers("/rent/sent").permitAll()
            .requestMatchers("/rents/{rentId}", "/rents/{rentId}/**")
                .access((supplier, ctx) -> new AuthorizationDecision(
                    rentAccessHandler.canAccess(supplier.get(), ctx.getVariables().get("rentId"))))
            .anyRequest().hasRole("USER")
        )
        .formLogin(form -> form
            .usernameParameter("email")
            .passwordParameter("password")
            .loginPage("/login")
            .loginProcessingUrl("/login")
            .successHandler(replaceHistorySuccessHandler())
            .failureHandler(loginFailureHandler())
        )
        .rememberMe(remember -> remember
            .rememberMeParameter("rememberMe")
            .userDetailsService(userDetailsService)
            .key(rememberMeKey)
            .tokenValiditySeconds((int) TimeUnit.DAYS.toSeconds(30))
        )
        .logout(logout -> logout
            .logoutUrl("/logout")
            .logoutSuccessUrl("/login")
        )
        .exceptionHandling(ex -> ex
            .accessDeniedPage("/error/403")
            .authenticationEntryPoint((request, response, authException) -> {
                final Authentication auth = SecurityContextHolder.getContext().getAuthentication();
                if (auth != null && auth.isAuthenticated() && !(auth instanceof AnonymousAuthenticationToken)) {
                    response.sendRedirect(request.getContextPath() + "/error/403");
                } else {
                    response.sendRedirect(request.getContextPath() + "/login");
                }
            }))
        .csrf(csrf -> csrf.disable())               // ← LÍNEA OFENSIVA (111)
        .build();
}
```

---

## 3. OBJETIVOS DE INTERVENCIÓN

- `webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebAuthConfig.java` — eliminar `.csrf(csrf -> csrf.disable())`.
- Auditar todos los `<form>` HTML "crudos" en JSPs/tags (sin `<form:form>`). Convertirlos a `<form:form>` o agregar el token CSRF a mano.
- Auditar todas las llamadas AJAX (si existen) para que envíen el token CSRF como header.
- Verificar que el logout funcione (Spring Security 6 espera `POST /logout` con token CSRF).

---

## 4. PASOS DE REFACTORIZACIÓN

### Paso 1 — Eliminar `csrf.disable()`

Archivo: `webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebAuthConfig.java`

ANTES (línea 111):
```java
            .csrf(csrf -> csrf.disable())
            .build();
```

DESPUÉS — eliminar la línea por completo (CSRF queda en su default = habilitado con `HttpSessionCsrfTokenRepository`):
```java
            .build();
```

Es decir, el método `filterChain` queda así desde la línea 100 hasta el final:
```java
            .exceptionHandling(ex -> ex
                .accessDeniedPage("/error/403")
                .authenticationEntryPoint((request, response, authException) -> {
                    final Authentication auth = SecurityContextHolder.getContext().getAuthentication();
                    if (auth != null && auth.isAuthenticated() && !(auth instanceof AnonymousAuthenticationToken)) {
                        response.sendRedirect(request.getContextPath() + "/error/403");
                    } else {
                        response.sendRedirect(request.getContextPath() + "/login");
                    }
                }))
            .build();
}
```

### Paso 2 — Auditar `<form>` crudos en JSPs/tags

Buscar formularios que NO usen `<form:form>` (que es el que inyecta el token automáticamente):

```bash
cd /Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/webapp/src/main/webapp
grep -rn "<form " WEB-INF | grep -v "form:form" | grep -i "method=\"post\"\|method='post'"
```

Para cada match `method="post"` que NO sea `<form:form>`, hay dos opciones:

**Opción A — Convertir a `<form:form>` (recomendada cuando el form mapea a un form-bean Spring):**

```jsp
<form:form action="${actionUrl}" method="post" modelAttribute="someForm">
    ...
</form:form>
```

**Opción B — Mantener `<form>` HTML pero agregar el token a mano:**

```jsp
<form action="${ctx}/profile/password" method="post">
    <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}"/>
    ...
</form>
```

`_csrf.parameterName` y `_csrf.token` son atributos automáticos del request inyectados por Spring Security cuando CSRF está habilitado.

### Paso 3 — Auditar tags conocidos por usar `<form>` crudo

Según `TODO_1eraEntrega.md` línea 220, el tag `product-card.tag:122-123` tiene un form sin `<c:url>`. Verificar y convertir:

```bash
grep -n "<form" /Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/webapp/src/main/webapp/WEB-INF/tags/product-card.tag
```

Ejemplo de fix dentro del tag (mantener tag-friendly: no requerir model attribute):
```jsp
<form action="<c:url value='/products/${publication.id}/status'/>" method="post">
    <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}"/>
    <input type="hidden" name="status" value="DELETED"/>
    <button type="submit" class="btn btn-danger">Eliminar</button>
</form>
```

### Paso 4 — Auditar logout

Spring Security 6 con CSRF habilitado requiere `POST /logout` con token. Verificar que el botón de logout en `auth-navbar.tag` o donde esté:

```bash
grep -rn "/logout" /Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/webapp/src/main/webapp/WEB-INF
```

Si encontrás un `<a href="${ctx}/logout">` (GET), tenés que reemplazarlo por un `<form>` POST con CSRF:

```jsp
<form action="<c:url value='/logout'/>" method="post" class="d-inline">
    <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}"/>
    <button type="submit" class="btn btn-link p-0">
        <spring:message code="navbar.logout"/>
    </button>
</form>
```

### Paso 5 — Auditar AJAX (si existe)

```bash
grep -rn "fetch(\|XMLHttpRequest\|\$\.ajax\|\$\.post" /Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/webapp/src/main/webapp
```

Si hay AJAX, exponer el token en `head.jsp` mediante meta tags:

```jsp
<meta name="_csrf" content="${_csrf.token}"/>
<meta name="_csrf_header" content="${_csrf.headerName}"/>
```

Y en el JS:
```js
const csrfToken  = document.querySelector('meta[name="_csrf"]').content;
const csrfHeader = document.querySelector('meta[name="_csrf_header"]').content;
fetch(url, { method: 'POST', headers: { [csrfHeader]: csrfToken } });
```

### Paso 6 — Verificar `RememberMeServices`

`rememberMe` en Spring Security NO requiere CSRF (es read-only en términos de auth), así que no hay cambios necesarios.

### Paso 7 — Permitir CSRF para `/verify-email/resend` si se hace por GET / link

Si algún endpoint actualmente expuesto como GET hace cambios de estado (anti-pattern), o si Spring Security falla al evaluarlo, agregar excepción puntual al `csrf` por ejemplo:

```java
// SOLO si fuese realmente necesario (verificar primero):
.csrf(csrf -> csrf
    .ignoringRequestMatchers("/api/webhook/**"))
```

Para esta app no hay endpoints stateless ni webhooks; **no se necesita ignoring**.

---

## 5. VERIFICACIÓN POST-FIX

### 5.1 Comandos automáticos

```bash
# 1. La línea ofensiva ya no existe
grep -n "csrf().disable\|csrf.disable" webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebAuthConfig.java
# Esperado: 0 matches

# 2. No hay forms POST sin token
grep -rn '<form ' webapp/src/main/webapp/WEB-INF | grep -v 'form:form' | grep -i 'method="post"\|method='\''post'\'''
# Para cada match, abrir el archivo y verificar que tenga <input ... name="${_csrf.parameterName}" .../>

# 3. Compila
mvn -q clean compile

# 4. Tests
mvn -q test
```

### 5.2 Pruebas manuales

| # | Acción | Pre-fix | Post-fix |
|---|--------|---------|----------|
| 1 | Login normal (POST /login) | OK | OK (Spring exime POST /login del check de CSRF cuando se usa formLogin) |
| 2 | Logout (POST /logout) | OK | OK (`<form>` con token CSRF) |
| 3 | Cambiar contraseña desde el perfil | OK | OK (form Spring inyecta token) |
| 4 | Replay del POST a `/profile/password` desde curl SIN cookie de sesión | 302 redirect a login | 403 (sin auth) |
| 5 | Replay del POST a `/profile/password` desde curl CON cookie pero SIN token CSRF | 200 — contraseña cambiada | 403 — Forbidden CSRF |
| 6 | Replay del POST con cookie + token capturado del HTML | 200 | 200 (legítimo) |
| 7 | Página externa con `<form action="http://localhost:8080/profile/password" method="post">` | Cambio de contraseña ejecutado | 403 — Forbidden |

Cómo correr el test 5 manualmente:
```bash
# (asumiendo cookie de sesión válida en COOKIE)
curl -i -X POST -b "JSESSIONID=$COOKIE" \
    -d "newPassword=test&confirmPassword=test" \
    http://localhost:8080/profile/password
# Pre-fix: 302 a /profile (success)
# Post-fix: 403 Forbidden
```

### 5.3 Tests a agregar (opcional)

Test de integración con `MockMvc` que validate el rechazo de POST sin token:
```java
@Test
public void testProfilePasswordWithoutCsrfTokenReturns403() {
    // 1. Arrange
    mockMvc = MockMvcBuilders.webAppContextSetup(context)
        .apply(SecurityMockMvcConfigurers.springSecurity())
        .build();

    // 2. Exercise
    final ResultActions r = mockMvc.perform(post("/profile/password")
        .with(SecurityMockMvcRequestPostProcessors.user("test@x.com").roles("USER"))
        .param("newPassword", "x")
        .param("confirmPassword", "x"));

    // 3. Assert
    r.andExpect(status().isForbidden());
}
```

(Si el equipo no tiene `spring-security-test` configurado, se puede saltar este paso y validar manualmente.)

---

## 6. RIESGOS Y EDGE CASES

- **Regresión más probable**: algún `<form>` HTML crudo que olvidemos convertir → al hacer submit recibe 403. Para mitigar, después de eliminar `.csrf().disable()`, recorrer manualmente cada flujo POST de la app antes de mergear.
- **Logout con `<a href=/logout>`**: Spring Security 6 NO acepta GET para logout cuando CSRF está habilitado. Hay que migrar a POST. Si no se puede migrar todavía, *temporalmente* permitir GET logout: `.logout(l -> l.logoutRequestMatcher(new AntPathRequestMatcher("/logout", "GET")))`. NO recomendado; preferir el form POST.
- **Tests existentes con MockMvc**: si algún test hace `.perform(post(...))` sin `.with(csrf())`, va a fallar con 403. Hay que agregarles `.with(SecurityMockMvcRequestPostProcessors.csrf())`. Buscar con: `grep -rn "perform(post" webapp/src/test/`.
- **AJAX en publish/edit (image upload)**: si hay XHR para upload, hay que exponer el token vía meta tags y enviarlo como header `X-CSRF-TOKEN`. Verificar con grep en JS / inline scripts.
- **`/login` y `/logout` matcher**: ya están exentos por la configuración de Spring Security default cuando se usa `formLogin()`. No se necesita ignoring explícito.
- **Sesión expirada vs CSRF expirado**: si el user deja la pestaña abierta horas, el token CSRF expira con la sesión. El flujo debería redirigir a `/login` por `invalidSessionUrl("/login")` ya configurado.
- **Coordinación con otros planes**: ninguno depende explícitamente de éste, pero todos los planes que tocan controllers POST deberían validar manualmente que sigue funcionando después de habilitar CSRF.

---

## 7. DEFINICIÓN DE HECHO

- [ ] No queda `.csrf(csrf -> csrf.disable())` en `WebAuthConfig`.
- [ ] Todos los `<form method="post">` en JSPs/tags usan `<form:form>` o tienen un `<input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}"/>`.
- [ ] El logout funciona como POST con token CSRF.
- [ ] Llamadas AJAX (si las hay) envían el header `X-CSRF-TOKEN` vía meta tags.
- [ ] `mvn clean compile` pasa.
- [ ] `mvn test` pasa.
- [ ] Manual: el PoC del atacante (`<form action=...>` desde dominio externo) recibe 403.
- [ ] Manual: el flujo normal de cambio de contraseña, edición de perfil, edición de producto, aprobación de rent, etc., sigue funcionando para el usuario logueado.
