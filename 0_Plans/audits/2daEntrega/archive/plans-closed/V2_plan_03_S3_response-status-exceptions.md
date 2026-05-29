# [S3] `@ResponseStatus` en exception types short-circuitea `GlobalExceptionHandler` — CRÍTICA

> Auditor: General Audit V2. Severidad: **CRÍTICA**. Tiempo estimado: 30 min.
> Dependencias: ninguna.

---

## 1. ANÁLISIS DE FALLA

`ResourceNotFoundException` y `ForbiddenException` están anotadas con `@ResponseStatus(HttpStatus.NOT_FOUND)` / `@ResponseStatus(HttpStatus.FORBIDDEN)` directamente en la clase. Esto rompe dos invariantes:

1. **Short-circuit del handler central.** Spring resuelve el HTTP status desde la anotación antes de delegar al `@ExceptionHandler` del `GlobalExceptionHandler`. Resultado: el usuario ve la página de error default del contenedor (Tomcat HTML genérico), no `error/404.jsp` / `error/403.jsp` que el equipo armó.

2. **`service-contracts` queda contaminado de Spring Web.** Imports de `org.springframework.http.HttpStatus` y `org.springframework.web.bind.annotation.ResponseStatus` bleeds Spring web a una capa que `docs/guidelines.md` §"Layer Boundaries" exige technology-agnostic.

La regla canónica está documentada explícitamente en `docs/architecture.md` §"@ControllerAdvice pair":
> *"`ResourceNotFoundException` and `ForbiddenException` live in `service-contracts` under `ar.edu.itba.paw.services.exceptions`. They are plain `RuntimeException`s — the HTTP mapping lives in `GlobalExceptionHandler`, **not** as `@ResponseStatus` on the exception class."*

## 2. CONTEXTO DEL CÓDIGO ACTUAL

`/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/service-contracts/src/main/java/ar/edu/itba/paw/services/exceptions/ResourceNotFoundException.java`:
```java
package ar.edu.itba.paw.services.exceptions;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.NOT_FOUND)        // ← borrar
public class ResourceNotFoundException extends RuntimeException {
    public ResourceNotFoundException(final String message) { super(message); }
}
```

`/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/service-contracts/src/main/java/ar/edu/itba/paw/services/exceptions/ForbiddenException.java`:
```java
package ar.edu.itba.paw.services.exceptions;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.FORBIDDEN)        // ← borrar
public class ForbiddenException extends RuntimeException {
    public ForbiddenException(final String message) { super(message); }
}
```

`/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/webapp/src/main/java/ar/edu/itba/paw/webapp/controller/GlobalExceptionHandler.java` ya debería tener:
```java
@ExceptionHandler(ResourceNotFoundException.class)
public ModelAndView handleNotFound(ResourceNotFoundException e) {
    return new ModelAndView("error/404", HttpStatus.NOT_FOUND);
}

@ExceptionHandler(ForbiddenException.class)
public ModelAndView handleForbidden(ForbiddenException e) {
    return new ModelAndView("error/403", HttpStatus.FORBIDDEN);
}
```

## 3. OBJETIVOS DE INTERVENCIÓN

1. Borrar `@ResponseStatus` + imports de Spring Web en ambas exceptions.
2. Verificar que `GlobalExceptionHandler` tiene los handlers correspondientes y los devuelve con el `HttpStatus` correcto (vía `ModelAndView` con status, no via `@ResponseStatus` sobre el método tampoco — verificar).
3. Limpiar también `B4` (`service-contracts/pom.xml` declara `spring-web` — borrar la dep si solo se usaba para `@ResponseStatus`).

## 4. PASOS DE REFACTORIZACIÓN

### Paso 4.1 — `ResourceNotFoundException`

ANTES:
```java
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.NOT_FOUND)
public class ResourceNotFoundException extends RuntimeException {
    public ResourceNotFoundException(final String message) { super(message); }
}
```

DESPUÉS:
```java
package ar.edu.itba.paw.services.exceptions;

public class ResourceNotFoundException extends RuntimeException {
    public ResourceNotFoundException(final String message) {
        super(message);
    }
}
```

### Paso 4.2 — `ForbiddenException`

ANTES:
```java
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.FORBIDDEN)
public class ForbiddenException extends RuntimeException {
    public ForbiddenException(final String message) { super(message); }
}
```

DESPUÉS:
```java
package ar.edu.itba.paw.services.exceptions;

public class ForbiddenException extends RuntimeException {
    public ForbiddenException(final String message) {
        super(message);
    }
}
```

### Paso 4.3 — `GlobalExceptionHandler` debe responder con status apropiado

Verificar (y si falta, agregar) en `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/GlobalExceptionHandler.java`:

```java
@ExceptionHandler(ResourceNotFoundException.class)
public ModelAndView handleNotFound(final ResourceNotFoundException e,
                                   final HttpServletResponse response) {
    response.setStatus(HttpServletResponse.SC_NOT_FOUND);
    return new ModelAndView("error/404");
}

@ExceptionHandler(ForbiddenException.class)
public ModelAndView handleForbidden(final ForbiddenException e,
                                    final HttpServletResponse response) {
    response.setStatus(HttpServletResponse.SC_FORBIDDEN);
    return new ModelAndView("error/403");
}
```

(Si el handler ya está, solo verificar que setea status. Spring por default devuelve 200 con la view, lo cual no es lo que queremos.)

### Paso 4.4 — Eliminar `spring-web` de `service-contracts/pom.xml` (cubre también B4)

`service-contracts/pom.xml:24-27`:

ANTES:
```xml
<dependency>
    <groupId>org.springframework</groupId>
    <artifactId>spring-web</artifactId>
</dependency>
```

DESPUÉS: borrar el `<dependency>` completo. Una vez removidos `@ResponseStatus` y `HttpStatus`, `service-contracts` no debería tener ninguna dep de Spring web.

## 5. VERIFICACIÓN POST-FIX

### 5.1 Comandos automáticos

```bash
# 1. @ResponseStatus removido
grep -rn "@ResponseStatus\|HttpStatus" service-contracts/src/main/java/ar/edu/itba/paw/services/exceptions/
# (esperado: 0 matches)

# 2. spring-web no en service-contracts/pom.xml
grep -n "spring-web" service-contracts/pom.xml
# (esperado: 0 matches)

# 3. GlobalExceptionHandler tiene los handlers con status explícito
grep -A 3 "ResourceNotFoundException.class\|ForbiddenException.class" webapp/src/main/java/ar/edu/itba/paw/webapp/controller/GlobalExceptionHandler.java
# (esperado: setStatus o ModelAndView con status)

# 4. Build y tests verdes
mvn clean compile
mvn test
```

### 5.2 Pruebas manuales

| # | Acción | Pre-fix | Post-fix |
|---|--------|---------|----------|
| 1 | `GET /products/999999999` (no existe) | ⚠️ 404 con HTML Tomcat default | ✅ 404 con `error/404.jsp` (navbar + branding del proyecto) |
| 2 | `GET /products/{id}/edit` con un id de otro provider | ⚠️ 403 HTML Tomcat default | ✅ 403 con `error/403.jsp` |
| 3 | Inspeccionar response code (`curl -i`) | 404/403 | 404/403 (no cambia) |

### 5.3 Tests a agregar

Si el `GlobalExceptionHandler` no tiene tests E2E, no es prioritario agregarlos. Lo importante es que las vistas se rendericen — verificable manualmente.

## 6. RIESGOS Y EDGE CASES

- **Borrar `spring-web` del pom puede romper algún otro uso si está oculto.** Correr `mvn clean compile` desde el root y arreglar imports rotos (otros archivos en `service-contracts` que dependieran de Spring web — si los hay, ya estaban violando layer boundaries).
- **El handler centralizado debe explícitamente setear el status code** porque sin `@ResponseStatus`, Spring devuelve 200 con la view por default.

## 7. DEFINICIÓN DE HECHO

- [ ] `ResourceNotFoundException.java` sin `@ResponseStatus` ni imports de Spring web.
- [ ] `ForbiddenException.java` sin `@ResponseStatus` ni imports de Spring web.
- [ ] `service-contracts/pom.xml` sin `spring-web`.
- [ ] `GlobalExceptionHandler` setea status code explícitamente.
- [ ] `mvn clean compile` verde.
- [ ] Pruebas manuales 1-2 muestran las vistas custom del equipo.
