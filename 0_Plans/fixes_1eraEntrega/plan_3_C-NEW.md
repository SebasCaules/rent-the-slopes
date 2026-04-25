# [C-NEW] `ForbiddenException` duplicada y sin `@ResponseStatus` — CRÍTICA

> Auditor: Claudio. Severidad: **CRÍTICA**. Tiempo estimado: 1 h.
> Dependencias: ninguna. **Habilita** plan_1_C-IDOR (que tira `ForbiddenException` indirectamente vía 404), plan_13_A6 y plan_18_M-PATTERN.

---

## 1. ANÁLISIS DE FALLA

Tres errores convergen en un mismo desastre:

1. **Hay DOS `ForbiddenException`** en el árbol — una en `ar.edu.itba.paw.services` (root del paquete) y otra en `ar.edu.itba.paw.services.exceptions`. Mismo nombre, mismo cuerpo, distinto FQN. Cualquiera de los developers del equipo puede importar la equivocada y nadie lo va a notar hasta que la app esté en producción y el usuario reporte 500.
2. **Ninguna de las dos tiene `@ResponseStatus`** ni `@ExceptionHandler` en `GlobalExceptionHandler`. Cuando `PublicationServiceImpl.getOwnedPublication` (línea 50) tira `throw new ForbiddenException("...")`, Spring no la maneja y cae al `@ExceptionHandler(Exception.class)` → **HTTP 500 + `error/500.jsp`**. El alumno cree que está protegido (técnicamente sí, el código rama temprano), pero el código de respuesta es **incorrecto** según PAW_Directives §9: "403 — recurso de otro usuario".
3. **`ResourceNotFoundException` también funciona por accidente.** Tiene un `@ExceptionHandler` en `GlobalExceptionHandler:27-31` que la mapea a 404. Pero la clase no tiene `@ResponseStatus(HttpStatus.NOT_FOUND)`. Si mañana alguien borra el handler (por refactor, por error), la excepción cae al genérico → 500. Esto es defensa en profundidad faltante: la anotación de la clase es la guardia última.

Para el corrector y para un atacante observando códigos HTTP, este endpoint parece **roto**, no protegido. Y peor: la duplicación de la clase es una bomba de tiempo. PAW_Directives §9 da el ejemplo canónico:

> *`@ControllerAdvice` GlobalExceptionHandler — `@ExceptionHandler(ForbiddenException.class) @ResponseStatus(HttpStatus.FORBIDDEN) ...`*

Acá no se cumple ni la mitad. Hay que eliminar la versión huérfana, anotar la sobreviviente, y agregar el handler explícito.

## 2. CONTEXTO DEL CÓDIGO ACTUAL

Archivo: `service-contracts/src/main/java/ar/edu/itba/paw/services/ForbiddenException.java` (HUÉRFANA — eliminar)
```java
// líneas 1-8 (archivo entero)
package ar.edu.itba.paw.services;

public class ForbiddenException extends RuntimeException {
    public ForbiddenException(final String message) {
        super(message);
    }
}
```

Archivo: `service-contracts/src/main/java/ar/edu/itba/paw/services/exceptions/ForbiddenException.java` (CANÓNICA — anotar)
```java
// líneas 1-7 (archivo entero)
package ar.edu.itba.paw.services.exceptions;

public class ForbiddenException extends RuntimeException {
    public ForbiddenException(final String message) {
        super(message);
    }
}
```

Archivo: `service-contracts/src/main/java/ar/edu/itba/paw/services/exceptions/ResourceNotFoundException.java`
```java
// líneas 1-7 (archivo entero)
package ar.edu.itba.paw.services.exceptions;

public class ResourceNotFoundException extends RuntimeException {
    public ResourceNotFoundException(final String message) {
        super(message);
    }
}
```

Archivo: `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/GlobalExceptionHandler.java` (líneas 27-69)
```java
@ControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger LOGGER = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(ResourceNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ModelAndView handle404(final ResourceNotFoundException ex) {
        return new ModelAndView("error/404");
    }

    // ... handlers de RentNotFoundException, InvalidRentStateException, InvalidFilterException,
    //     MethodArgumentTypeMismatchException, MaxUploadSizeExceededException ...

    // NO HAY HANDLER PARA ForbiddenException

    @ExceptionHandler(Exception.class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    public ModelAndView handle500(final Exception ex) throws Exception {
        if (ex instanceof AccessDeniedException) throw ex;
        LOGGER.error("Unhandled exception", ex);
        return new ModelAndView("error/500");
    }
}
```

## 3. OBJETIVOS DE INTERVENCIÓN

- `service-contracts/src/main/java/ar/edu/itba/paw/services/ForbiddenException.java` — **ELIMINAR** (es la duplicada huérfana).
- `service-contracts/src/main/java/ar/edu/itba/paw/services/exceptions/ForbiddenException.java` — anotar con `@ResponseStatus(HttpStatus.FORBIDDEN)`.
- `service-contracts/src/main/java/ar/edu/itba/paw/services/exceptions/ResourceNotFoundException.java` — anotar con `@ResponseStatus(HttpStatus.NOT_FOUND)` (defensa en profundidad).
- `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/GlobalExceptionHandler.java` — agregar `@ExceptionHandler(ForbiddenException.class)` mapeado a `error/403`.
- (Verificar) Ningún archivo importa la versión huérfana. Si lo hace, cambiar el import.

## 4. PASOS DE REFACTORIZACIÓN

### Paso 4.1 — Verificar que nadie importe la versión huérfana

```bash
cd /Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10
grep -rn "import ar.edu.itba.paw.services.ForbiddenException;" --include="*.java"
# Esperado: 0 matches. Si hay matches, cambiarlos a:
#   import ar.edu.itba.paw.services.exceptions.ForbiddenException;

# También buscar referencias sin import (por FQN):
grep -rn "ar\.edu\.itba\.paw\.services\.ForbiddenException" --include="*.java"
# Esperado: solo el propio archivo a borrar.
```

### Paso 4.2 — Eliminar la duplicada

Borrar el archivo:
```bash
rm /Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/service-contracts/src/main/java/ar/edu/itba/paw/services/ForbiddenException.java
```

### Paso 4.3 — Anotar la `ForbiddenException` canónica

Archivo: `service-contracts/src/main/java/ar/edu/itba/paw/services/exceptions/ForbiddenException.java`

ANTES (archivo entero):
```java
package ar.edu.itba.paw.services.exceptions;

public class ForbiddenException extends RuntimeException {
    public ForbiddenException(final String message) {
        super(message);
    }
}
```

DESPUÉS (archivo entero):
```java
package ar.edu.itba.paw.services.exceptions;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.FORBIDDEN)
public class ForbiddenException extends RuntimeException {
    public ForbiddenException(final String message) {
        super(message);
    }
}
```

### Paso 4.4 — Anotar `ResourceNotFoundException` (defensa en profundidad)

Archivo: `service-contracts/src/main/java/ar/edu/itba/paw/services/exceptions/ResourceNotFoundException.java`

ANTES (archivo entero):
```java
package ar.edu.itba.paw.services.exceptions;

public class ResourceNotFoundException extends RuntimeException {
    public ResourceNotFoundException(final String message) {
        super(message);
    }
}
```

DESPUÉS (archivo entero):
```java
package ar.edu.itba.paw.services.exceptions;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.NOT_FOUND)
public class ResourceNotFoundException extends RuntimeException {
    public ResourceNotFoundException(final String message) {
        super(message);
    }
}
```

### Paso 4.5 — Agregar handler explícito en `GlobalExceptionHandler`

Archivo: `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/GlobalExceptionHandler.java`

Insertar el siguiente método ANTES del `handle500` final (entre el handler de `MaxUploadSizeExceededException` y el catch-all):

```java
@ExceptionHandler(ForbiddenException.class)
@ResponseStatus(HttpStatus.FORBIDDEN)
public ModelAndView handle403(final ForbiddenException ex) {
    LOGGER.warn("Forbidden access: {}", ex.getMessage());
    return new ModelAndView("error/403");
}
```

El import `ar.edu.itba.paw.services.exceptions.ForbiddenException` ya existe en línea 3 del archivo, no hay que tocarlo.

### Paso 4.6 — Verificar que `error/403.jsp` existe

```bash
ls webapp/src/main/webapp/WEB-INF/views/error/403.jsp
# Esperado: archivo existe (confirmado en el TODO, línea 239 del tree).
```

Si por alguna razón no existe, crear `webapp/src/main/webapp/WEB-INF/views/error/403.jsp` con el contenido análogo a `404.jsp` adaptado al mensaje "Acceso denegado".

## 5. VERIFICACIÓN POST-FIX

### 5.1 Comandos automáticos

```bash
cd /Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10

# A. Solo una ForbiddenException existe
find . -name "ForbiddenException.java" -not -path "*/target/*"
# Esperado: SOLO service-contracts/src/main/java/ar/edu/itba/paw/services/exceptions/ForbiddenException.java

# B. Anotada con @ResponseStatus
grep -A2 "class ForbiddenException" service-contracts/src/main/java/ar/edu/itba/paw/services/exceptions/ForbiddenException.java
# Esperado: ver @ResponseStatus(HttpStatus.FORBIDDEN)

# C. Anotada ResourceNotFoundException
grep -A2 "class ResourceNotFoundException" service-contracts/src/main/java/ar/edu/itba/paw/services/exceptions/ResourceNotFoundException.java
# Esperado: ver @ResponseStatus(HttpStatus.NOT_FOUND)

# D. Handler explícito en GlobalExceptionHandler
grep -A1 "@ExceptionHandler(ForbiddenException.class)" webapp/src/main/java/ar/edu/itba/paw/webapp/controller/GlobalExceptionHandler.java
# Esperado: ver @ResponseStatus(HttpStatus.FORBIDDEN) y handle403

# E. Nadie importa la versión huérfana
grep -rn "import ar.edu.itba.paw.services.ForbiddenException;" --include="*.java"
# Esperado: 0 matches

# F. Compila + tests
mvn -q clean compile
mvn -q test
# Esperado: BUILD SUCCESS
```

### 5.2 Pruebas manuales (con `mvn jetty:run`)

| # | Acción | Pre-fix | Post-fix |
|---|--------|---------|----------|
| 1 | Login como user A. `GET /products/{idDeUserB}/edit` | HTTP **500** + `error/500.jsp` | HTTP **403** + `error/403.jsp` |
| 2 | Login como user A. `POST /products/{idDeUserB}/edit` | 500 | 403 |
| 3 | `GET /rents/9999999` (no existe) | 404 + `error/404.jsp` | 404 + `error/404.jsp` (sin cambio) |

### 5.3 Tests a agregar (opcional, recomendado)

Test unitario sobre `GlobalExceptionHandler`:
```java
package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.services.exceptions.ForbiddenException;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.web.servlet.ModelAndView;

public class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    public void testHandle403WhenForbiddenExceptionThenReturnsError403View() {
        // 1. Arrange
        final ForbiddenException ex = new ForbiddenException("not the owner");

        // 2. Exercise
        final ModelAndView mav = handler.handle403(ex);

        // 3. Assert
        Assertions.assertNotNull(mav);
        Assertions.assertEquals("error/403", mav.getViewName());
    }
}
```

## 6. RIESGOS Y EDGE CASES

- **AccessDeniedException de Spring Security.** El `handle500` actual hace `if (ex instanceof AccessDeniedException) throw ex;` para que Spring Security lo procese y muestre `accessDeniedPage("/error/403")`. Esto debe seguir intacto. Nuestro nuevo handler de `ForbiddenException` NO toca `AccessDeniedException`.
- **Doble efecto de @ResponseStatus + @ExceptionHandler.** Tener ambas no es redundante: `@ResponseStatus` actúa cuando NO hay handler explícito (e.g. en módulos que no carguen el `GlobalExceptionHandler` — para tests de integración con `MockMvc` mínimo). El handler permite renderizar la JSP custom. Tener ambos es buena práctica.
- **Tests existentes que esperan 500.** Si hay tests E2E que actualmente esperan 500 al editar producto ajeno (no debería haber, pero verificar), van a fallar y hay que actualizarlos a 403.
- **Coordinación con plan_1 (C-IDOR).** El nuevo `ImageController` tira `ResourceNotFoundException` para no leakear ownership. Después de este plan, esa excepción tiene `@ResponseStatus(HttpStatus.NOT_FOUND)` aplicada por la clase, así que sigue resolviendo a 404 aunque alguien borre el handler.
- **Coordinación con plan_18 (M-PATTERN).** Cuando se migre `RentService` al patrón canónico `findOwnedByX`, el service va a tirar `ForbiddenException` directamente (en vez de depender de `@PreAuthorize`). Este plan tiene que estar aplicado primero, sino esos 403 vuelven 500.

## 7. DEFINICIÓN DE HECHO

- [ ] Solo existe **un** `ForbiddenException.java` en el árbol (paquete `services.exceptions`).
- [ ] `ForbiddenException` está anotada con `@ResponseStatus(HttpStatus.FORBIDDEN)`.
- [ ] `ResourceNotFoundException` está anotada con `@ResponseStatus(HttpStatus.NOT_FOUND)`.
- [ ] `GlobalExceptionHandler` tiene `@ExceptionHandler(ForbiddenException.class)` que retorna `error/403`.
- [ ] No quedan imports a `ar.edu.itba.paw.services.ForbiddenException` (versión huérfana).
- [ ] `mvn clean compile` pasa.
- [ ] `mvn test` pasa.
- [ ] Manual: editar producto ajeno devuelve 403 + página `error/403.jsp` (no 500).
