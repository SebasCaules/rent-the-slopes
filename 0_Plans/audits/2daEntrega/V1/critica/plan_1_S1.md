# [S1] Re-habilitar CSRF — CRÍTICA

> Auditor: General Audit V1. Severidad: **CRÍTICA**. Tiempo estimado: 3-4 h.
> Dependencias: ninguna. Bloquea: cualquier feature que use POST.

---

## 1. ANÁLISIS DE FALLA

`WebAuthConfig.java:122` desactiva CSRF globalmente:
```java
.csrf(AbstractHttpConfigurer::disable)
```

Todos los POST de la app son ejecutables vía cross-site request: login, register, publish, edit, delete, status change, rent request, payment, review, report, admin actions (deactivate user, resolve report), favorites add/remove, profile updates granulares.

**Vector de ataque:** un atacante arma una página HTML con `<form action="https://app/admin/users/{victim-id}/deactivate" method="post"><input ...></form>` + `<script>document.forms[0].submit()</script>`. La víctima (admin) que visita esa página y tiene sesión activa ejecuta la deactivation. Aplica a todos los POST de admin (eliminate user, resolve report, force pause product) — el panel admin de la entrega `moderation` es el objetivo más doloroso.

**Evidencia de implementación inconclusa:** `verify-email-sent.jsp:44` y `product-card.tag:102` ya imprimen `${_csrf.token}` / `${_csrf.parameterName}` como si el filter estuviera activo. Alguien intentó preparar el terreno para CSRF y lo dejó a medio.

## 2. CONTEXTO DEL CÓDIGO ACTUAL

Path: `webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebAuthConfig.java:118-130`

```java
@Bean
public SecurityFilterChain filterChain(final HttpSecurity http) throws Exception {
    http
        .csrf(AbstractHttpConfigurer::disable)   // ← línea 122 — DESACTIVA CSRF
        .userDetailsService(userDetailsService)
        .authorizeHttpRequests(...)
        .formLogin(...)
        .logout(...)
        .exceptionHandling(...)
        ;
    return http.build();
}
```

JSPs ya preparados (legacy):
- `webapp/.../views/auth/verify-email-sent.jsp:44` — `<input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}"/>` (dead code con CSRF off, dispara V1 BAJA).
- `webapp/.../tags/product-card.tag:102` — similar.

## 3. OBJETIVOS DE INTERVENCIÓN

1. **Re-habilitar CSRF** en `WebAuthConfig` con `CookieCsrfTokenRepository.withHttpOnlyFalse()` (compatible con JS y `<form:form>` automático).
2. **Verificar que todos los `<form:form>`** del proyecto se renderizan con el token (Spring form taglib lo hace automáticamente si CSRF está on).
3. **Convertir forms con `<form action="..." method="post">` plano** a `<form:form>` (el caso de `rent-card.tag` y `rent-action-panel.tag` → ver V3).
4. **Verificar excepciones** para endpoints que necesitan ser CSRF-exempt (webhook callbacks externos, si existen — investigar).
5. **Configurar logout** correctamente (Spring 5 con CSRF on requiere logout vía POST con token).

## 4. PASOS DE REFACTORIZACIÓN

### Paso 4.1 — Habilitar CSRF en `WebAuthConfig`

Archivo: `webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebAuthConfig.java`

ANTES (línea 122):
```java
.csrf(AbstractHttpConfigurer::disable)
```

DESPUÉS:
```java
.csrf(csrf -> csrf
    .csrfTokenRepository(CookieCsrfTokenRepository.withHttpOnlyFalse())
)
```

Imports nuevos:
```java
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
```

### Paso 4.2 — Verificar Logout POST

Confirmar que el `<form:form action="<c:url value='/logout'/>" method="post">` del `auth-navbar.tag` (o donde esté el logout button) emite el token automáticamente con `<form:form>`. Si está como `<form>` plano, convertirlo.

### Paso 4.3 — Convertir los forms de respond a Spring taglib (parte de V3)

Archivos:
- `webapp/.../tags/rent-card.tag:169-178`
- `webapp/.../tags/rent-action-panel.tag:530-538`

ANTES:
```jsp
<form action="<c:url value='/rents/${rent.id}/respond'/>" method="post">
    <input type="hidden" name="accepted" value="true"/>
    <button type="submit">Aceptar</button>
</form>
```

DESPUÉS:
```jsp
<form:form modelAttribute="rentResponseForm"
           action="${rentRespondUrl}" method="post">
    <form:hidden path="accepted" value="true"/>
    <button type="submit"><spring:message code="rent.respond.accept"/></button>
</form:form>
```

(`rentResponseForm` debe estar en el modelo cuando se renderiza la tag; agregar `@ModelAttribute("rentResponseForm") public RentResponseForm rentResponseForm()` en `RentRequestControllerAdvice` o equivalente.)

### Paso 4.4 — Revisar forms con `method="post"` en el proyecto

```bash
grep -rn 'method="post"' webapp/src/main/webapp/WEB-INF/ | grep -v 'form:form'
```
Todo lo que aparezca acá necesita convertirse a `<form:form>` o agregar el token manualmente.

### Paso 4.5 — Manejo del 403 cuando CSRF falla

`WebAuthConfig` ya tiene `accessDeniedPage("/error/403")`. Cuando el token sea inválido, Spring tira `AccessDeniedException` y va a `/error/403`. Verificar que la página 403 explique la situación al usuario y no como falla genérica.

### Paso 4.6 — Limpiar V1 (`${_csrf.token}` zombi en verify-email-sent.jsp)

Tras habilitar CSRF, los `${_csrf.token}` de `verify-email-sent.jsp:44` y `product-card.tag:102` ya son funcionales. Solo verificar que aplican (el form al que pertenecen no debería ser plano — convertir a `<form:form>` si hace falta).

## 5. VERIFICACIÓN POST-FIX

### 5.1 Comandos automáticos
```bash
# 1. Compilación
mvn clean compile

# 2. Tests
mvn test

# 3. Confirmar que no quedan `<form action="..." method="post">` planos
grep -rn 'method="post"' webapp/src/main/webapp/WEB-INF/ | grep -v 'form:form'
# Debería estar vacío.

# 4. Confirmar habilitación
grep -n "csrf" webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebAuthConfig.java
# Debe NO contener `disable`.
```

### 5.2 Pruebas manuales
| # | Acción | Pre-fix | Post-fix |
|---|--------|---------|----------|
| 1 | Login con email/password válidos | OK | OK |
| 2 | Logout via navbar | OK | OK |
| 3 | Publicar producto con form normal | OK | OK |
| 4 | POST a `/products/{id}/edit` sin token (curl externo) | OK (vulnerabilidad) | 403 |
| 5 | POST `/admin/users/{id}/deactivate` sin token (curl externo) | OK (CRIT) | 403 |
| 6 | Aceptar/rechazar rent | OK | OK |
| 7 | Submit report | OK | OK |
| 8 | Resolve report como admin | OK | OK |

### 5.3 Tests a agregar

```java
// webapp/src/test/.../config/WebAuthConfigSecurityTest.java (si no existe, crear)
@Test
public void testPostWithoutCsrfTokenReturns403() {
    // 1. Arrange
    final var rsp = mockMvc.perform(post("/products/5/edit")
        .with(user("admin").roles("ADMIN")))     // sin .with(csrf())
        ...
    // 3. Assert
    rsp.andExpect(status().isForbidden());
}

@Test
public void testPostWithCsrfTokenSucceeds() { ... }
```

## 6. RIESGOS Y EDGE CASES

- **Tests existentes que hacen POST** pueden romper si no agregan `.with(csrf())` en MockMvc. Lista de tests a revisar: cualquiera que use `mockMvc.perform(post(...))`.
- **API endpoints (futuros)** — si en el roadmap aparece API REST consumida por un cliente externo (no la SPA del proyecto), esos endpoints necesitan exempt explícito (`csrf.ignoringRequestMatchers("/api/**")`).
- **AJAX requests** — todo JS que haga `fetch('/products/X', { method: 'POST', ... })` necesita leer el cookie `XSRF-TOKEN` y enviarlo como header `X-XSRF-TOKEN`. `CookieCsrfTokenRepository.withHttpOnlyFalse()` permite el read de cookie desde JS.
- **Cookies SameSite**: revisar config — si la cookie de sesión es `SameSite=Lax`, ya hay defensa parcial contra CSRF cross-origin, pero CSRF on es defense-in-depth.

## 7. DEFINICIÓN DE HECHO

- [ ] `WebAuthConfig.java:122` ya no contiene `.csrf(...disable)`
- [ ] `mvn clean compile` pasa
- [ ] `mvn test` pasa (con `.with(csrf())` en tests existentes)
- [ ] POST externo sin token retorna 403
- [ ] Login, logout, publish, edit, delete, rent flow, admin actions funcionan en browser real
- [ ] `verify-email-sent.jsp:44` y `product-card.tag:102` siguen con sus `${_csrf.token}` y ahora son funcionales (no dead code)
- [ ] Forms de respond convertidos a `<form:form>` (cierra V3 también)
