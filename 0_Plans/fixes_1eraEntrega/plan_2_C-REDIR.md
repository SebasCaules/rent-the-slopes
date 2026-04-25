# [C-REDIR] Open Redirect en `AuthSupport.sanitizeInternalUrl` — CRÍTICA

> Auditor: Claudio. Severidad: **CRÍTICA**. Tiempo estimado: 30-45 min.
> Dependencias: ninguna.

---

## 1. ANÁLISIS DE FALLA

`AuthSupport.sanitizeInternalUrl` (líneas 53-76) intenta sanear la URL de retorno post-login para que la víctima no pueda ser redirigida a un sitio externo. La lógica del autor fue: "si empieza con `/` es interna, la dejo pasar". Eso es incorrecto y peligroso.

En HTML/HTTP, una URL que empieza con `//` es **protocol-relative**: `//evil.com/x` se interpreta como `https://evil.com/x` o `http://evil.com/x` según el protocolo de la página actual. La función ve `url.startsWith("/")` → true → la pasa sin más validación. Resultado: open redirect explotable.

PAW Wiki (`concepts/Spring Security.md`) y OWASP A01:2021 prohíben aceptar URLs de retorno sin verificar el host. Esto es phishing post-login servido en bandeja: el atacante envía un link al sitio real, la víctima entra, se autentica, y el redirect la deposita en una réplica del login que cosecha credenciales o instala malware.

Vector de ataque concreto:

```
1. Atacante: https://renttheslopes.com/login?returnUrl=//evil-rts.com/login.html
2. Víctima: hace click, ve el dominio real, ingresa credenciales.
3. AuthSupport.sanitizeInternalUrl("//evil-rts.com/login.html", request)
   → url.startsWith("/") es TRUE  → path = "//evil-rts.com/login.html"
   → withoutCtx = "//evil-rts.com/login.html"
   → no empieza con /login ni /register → se acepta
4. response.sendRedirect emite Location: //evil-rts.com/login.html
5. Browser interpreta como https://evil-rts.com/login.html
6. Víctima ve la réplica del login, "su sesión expiró", reingresa credenciales → atacante las captura.
```

Hay además una segunda variante: algunos navegadores tratan `\` como `/` en URLs. `\\evil.com/x` puede navegarse como `//evil.com/x`. Hay que cubrir ambos casos.

## 2. CONTEXTO DEL CÓDIGO ACTUAL

Archivo: `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/AuthSupport.java`
```java
// líneas 53-76 (versión actual del método vulnerable)
static String sanitizeInternalUrl(final String url, final HttpServletRequest request) {
    if (url == null || url.isEmpty()) return null;
    final String contextPath = request.getContextPath();
    String path;
    if (url.startsWith("/")) {                                  // ← VULNERABLE: acepta "//evil.com"
        path = url;
    } else {
        try {
            final URI uri = URI.create(url);
            final String host = uri.getHost();
            if (host != null && !host.equalsIgnoreCase(request.getServerName())) return null;
            path = uri.getRawPath() == null ? "" : uri.getRawPath();
            if (uri.getRawQuery() != null) path += "?" + uri.getRawQuery();
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
    if (path.isEmpty()) return null;
    final String withoutCtx = contextPath.isEmpty() || !path.startsWith(contextPath)
            ? path : path.substring(contextPath.length());
    if (withoutCtx.startsWith("/login") || withoutCtx.startsWith("/register")) return null;
    if (withoutCtx.startsWith("/.well-known/")) return null;
    return path.startsWith(contextPath) ? path : contextPath + path;
}
```

## 3. OBJETIVOS DE INTERVENCIÓN

- `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/AuthSupport.java` — endurecer `sanitizeInternalUrl`.
- (Opcional) `webapp/src/test/java/.../AuthSupportTest.java` — crear tests unitarios para esta función. NO existe hoy; recomendado agregarlo para no recaer.

## 4. PASOS DE REFACTORIZACIÓN

### Paso 4.1 — Endurecer la función

Archivo: `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/AuthSupport.java`

ANTES (líneas 53-76):
```java
static String sanitizeInternalUrl(final String url, final HttpServletRequest request) {
    if (url == null || url.isEmpty()) return null;
    final String contextPath = request.getContextPath();
    String path;
    if (url.startsWith("/")) {
        path = url;
    } else {
        try {
            final URI uri = URI.create(url);
            final String host = uri.getHost();
            if (host != null && !host.equalsIgnoreCase(request.getServerName())) return null;
            path = uri.getRawPath() == null ? "" : uri.getRawPath();
            if (uri.getRawQuery() != null) path += "?" + uri.getRawQuery();
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
    if (path.isEmpty()) return null;
    final String withoutCtx = contextPath.isEmpty() || !path.startsWith(contextPath)
            ? path : path.substring(contextPath.length());
    if (withoutCtx.startsWith("/login") || withoutCtx.startsWith("/register")) return null;
    if (withoutCtx.startsWith("/.well-known/")) return null;
    return path.startsWith(contextPath) ? path : contextPath + path;
}
```

DESPUÉS (versión defensiva — copy-paste-able):
```java
static String sanitizeInternalUrl(final String url, final HttpServletRequest request) {
    if (url == null || url.isEmpty()) return null;

    // Reject protocol-relative URLs (//evil.com/x interpreted as https://evil.com/x)
    // and backslash variants accepted by some browsers (\\evil.com).
    if (url.startsWith("//") || url.startsWith("\\\\") || url.startsWith("/\\") || url.startsWith("\\/")) {
        return null;
    }

    // Reject any URL containing a control char or whitespace — defense against
    // "/x\n//evil.com" tricks and header injection.
    for (int i = 0; i < url.length(); i++) {
        final char c = url.charAt(i);
        if (c < 0x20 || c == 0x7F) return null;
    }

    final String contextPath = request.getContextPath();
    String path;
    if (url.charAt(0) == '/') {
        // Genuinely root-relative: //... already filtered above.
        path = url;
    } else {
        try {
            final URI uri = URI.create(url);
            final String host = uri.getHost();
            if (host != null && !host.equalsIgnoreCase(request.getServerName())) return null;
            // Protocol must match — bail out if an absolute URL has a different scheme
            if (uri.getScheme() != null) {
                final String scheme = uri.getScheme().toLowerCase();
                if (!scheme.equals(request.getScheme())) return null;
            }
            path = uri.getRawPath() == null ? "" : uri.getRawPath();
            if (uri.getRawQuery() != null) path += "?" + uri.getRawQuery();
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
    if (path.isEmpty() || path.charAt(0) != '/') return null;
    // After cleaning, the path itself must not start with // either.
    if (path.startsWith("//")) return null;

    final String withoutCtx = contextPath.isEmpty() || !path.startsWith(contextPath)
            ? path : path.substring(contextPath.length());
    if (withoutCtx.startsWith("/login") || withoutCtx.startsWith("/register")) return null;
    if (withoutCtx.startsWith("/.well-known/")) return null;
    return path.startsWith(contextPath) ? path : contextPath + path;
}
```

### Paso 4.2 (recomendado) — Test unitario

Crear `webapp/src/test/java/ar/edu/itba/paw/webapp/controller/AuthSupportTest.java`:
```java
package ar.edu.itba.paw.webapp.controller;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.servlet.http.HttpServletRequest;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class AuthSupportTest {

    private HttpServletRequest request;

    @BeforeEach
    public void setUp() {
        request = mock(HttpServletRequest.class);
        when(request.getContextPath()).thenReturn("");
        when(request.getServerName()).thenReturn("renttheslopes.com");
        when(request.getScheme()).thenReturn("https");
    }

    @Test
    public void testSanitizeInternalUrlWhenProtocolRelativeThenNull() {
        // 1. Arrange
        final String url = "//evil.com/login.html";

        // 2. Exercise
        final String result = AuthSupport.sanitizeInternalUrl(url, request);

        // 3. Assert
        Assertions.assertNull(result);
    }

    @Test
    public void testSanitizeInternalUrlWhenBackslashVariantThenNull() {
        // 1. Arrange
        final String url = "\\\\evil.com/login.html";

        // 2. Exercise
        final String result = AuthSupport.sanitizeInternalUrl(url, request);

        // 3. Assert
        Assertions.assertNull(result);
    }

    @Test
    public void testSanitizeInternalUrlWhenAbsoluteSameHostThenAccepted() {
        // 1. Arrange
        final String url = "https://renttheslopes.com/dashboard/my-rents";

        // 2. Exercise
        final String result = AuthSupport.sanitizeInternalUrl(url, request);

        // 3. Assert
        Assertions.assertEquals("/dashboard/my-rents", result);
    }

    @Test
    public void testSanitizeInternalUrlWhenAbsoluteDifferentHostThenNull() {
        // 1. Arrange
        final String url = "https://evil.com/login.html";

        // 2. Exercise
        final String result = AuthSupport.sanitizeInternalUrl(url, request);

        // 3. Assert
        Assertions.assertNull(result);
    }

    @Test
    public void testSanitizeInternalUrlWhenLoginPathThenNull() {
        // 1. Arrange
        final String url = "/login?error=true";

        // 2. Exercise
        final String result = AuthSupport.sanitizeInternalUrl(url, request);

        // 3. Assert
        Assertions.assertNull(result);
    }

    @Test
    public void testSanitizeInternalUrlWhenSimpleInternalPathThenAccepted() {
        // 1. Arrange
        final String url = "/dashboard/my-rents";

        // 2. Exercise
        final String result = AuthSupport.sanitizeInternalUrl(url, request);

        // 3. Assert
        Assertions.assertEquals("/dashboard/my-rents", result);
    }

    @Test
    public void testSanitizeInternalUrlWhenContainsCRLFThenNull() {
        // 1. Arrange
        final String url = "/dashboard\nLocation: //evil.com";

        // 2. Exercise
        final String result = AuthSupport.sanitizeInternalUrl(url, request);

        // 3. Assert
        Assertions.assertNull(result);
    }
}
```

Nota: el método es `static` package-private. El test está en el mismo paquete (`ar.edu.itba.paw.webapp.controller`) así que accede sin reflection.

## 5. VERIFICACIÓN POST-FIX

### 5.1 Comandos automáticos

```bash
# A. Confirmar el branch defensivo
grep -n "startsWith(\"//\")" webapp/src/main/java/ar/edu/itba/paw/webapp/controller/AuthSupport.java
# Esperado: al menos 1 match dentro de sanitizeInternalUrl

# B. Compila + tests
mvn -q clean compile
mvn -q test -pl webapp -Dtest=AuthSupportTest
# Esperado: 7 tests, 0 failures

mvn -q test
# Esperado: BUILD SUCCESS
```

### 5.2 Pruebas manuales (con `mvn jetty:run`)

| # | Acción | Pre-fix | Post-fix |
|---|--------|---------|----------|
| 1 | Abrir `http://localhost:8080/login` con `?returnUrl=//evil.com/x` y autenticarse | redirige a `evil.com` | redirige a `/` (home) |
| 2 | Abrir con `?returnUrl=https://evil.com/x` | redirige a `evil.com` | redirige a `/` |
| 3 | Abrir con `?returnUrl=/dashboard/my-rents` | redirige correcto | redirige correcto |
| 4 | Abrir con `?returnUrl=/login` | rechaza | rechaza |
| 5 | Abrir con `?returnUrl=\\evil.com/x` | (variable según browser) | redirige a `/` |

### 5.3 Tests a agregar

Ver Paso 4.2. 7 tests cubriendo: protocol-relative, backslash, absolute same-host, absolute different-host, login path, simple internal, CRLF injection.

## 6. RIESGOS Y EDGE CASES

- **Llamadores actuales.** Hoy `sanitizeInternalUrl` se usa indirectamente por el SuccessHandler de Spring Security (vía `SavedRequest`) y posiblemente por otros sitios. Verificar con `grep -rn "sanitizeInternalUrl" webapp/` que no haya callers que dependan del comportamiento permisivo.
- **WebAuthConfig también tiene `isSafeInternalUrl`** (línea 157) que es una segunda capa más laxa. Revisar que ambas converjan: si `sanitizeInternalUrl` devuelve `null` la app cae al home, lo cual es seguro.
- **Falsos positivos de control chars.** Algunos returnUrls legítimos pueden tener `%0A` URL-encoded (raro pero posible). El check actual es sobre `url` antes de decode — está bien, porque si el atacante manda CR/LF crudos no debería pasar.
- **Coordinación**: ningún plan depende de éste; es atómico.

## 7. DEFINICIÓN DE HECHO

- [ ] `sanitizeInternalUrl("//evil.com/x", req)` retorna `null`.
- [ ] `sanitizeInternalUrl("\\\\evil.com/x", req)` retorna `null`.
- [ ] `sanitizeInternalUrl("/dashboard/my-rents", req)` retorna `/dashboard/my-rents`.
- [ ] `AuthSupportTest` existe y los 7 tests pasan.
- [ ] `mvn clean compile` pasa.
- [ ] `mvn test` pasa.
- [ ] Manual: login con `?returnUrl=//evil.com/x` no redirige a evil.com.
