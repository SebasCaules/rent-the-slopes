# [A2] GlobalExceptionHandler no cubre 7 excepciones de dominio — ALTA

> Auditor: Claude Opus 4.7 (Forensic V3). Severidad: **ALTA**. Tiempo estimado: 1 h.
> Dependencias: **plan_8_C1.md** (la solución de C1 depende de que A2 esté cerrado primero).

---

## 1. ANÁLISIS DE FALLA

El `GlobalExceptionHandler` actual mapea sólo 7 tipos: `ResourceNotFoundException`, `RentNotFoundException`, `InvalidRentStateException`, `MaxUploadSizeExceededException`, `MultipartException`, `ForbiddenException`, `MethodArgumentTypeMismatchException`, `Exception` (catchall).

Faltan 7 excepciones que los services lanzan:

| Excepción | Origen | HTTP correcto |
|-----------|--------|---------------|
| `AlreadyReviewedException` | `ReviewServiceImpl.createReview` | 409 Conflict |
| `EmailAlreadyUsedException` | `UserServiceImpl.createUser` | 400 Bad Request |
| `InvalidEmailException` | `EmailServiceImpl` | 400 Bad Request |
| `InvalidUserException` | varios | 400 Bad Request |
| `InvalidSizeForCategoryException` | `ProductServiceImpl.validateSizeForCategory` | 400 Bad Request |
| `VerificationCooldownException` | `EmailVerificationServiceImpl` | 429 Too Many Requests |
| `CurrentPriceNotFoundException` | `PriceServiceImpl` | 400 Bad Request |

Todas caen al `@ExceptionHandler(Exception.class)` → renderiza `error/500.jsp`. UX malo + status code incorrecto.

---

## 2. CONTEXTO DEL CÓDIGO ACTUAL

### `webapp/.../GlobalExceptionHandler.java` (líneas 21-69)

```java
@ControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(ResourceNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ModelAndView handle404(...) { return new ModelAndView("error/404"); }

    @ExceptionHandler(RentNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ModelAndView handleRentNotFound(...) { return new ModelAndView("error/404"); }

    @ExceptionHandler(InvalidRentStateException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ModelAndView handleInvalidRentState(...) { return new ModelAndView("error/400"); }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ModelAndView handleTypeMismatch(...) { return new ModelAndView("error/404"); }

    @ExceptionHandler({MaxUploadSizeExceededException.class, MultipartException.class})
    @ResponseStatus(HttpStatus.PAYLOAD_TOO_LARGE)
    public ModelAndView handleFileTooLarge(...) { return new ModelAndView("error/413"); }

    @ExceptionHandler(ForbiddenException.class)
    @ResponseStatus(HttpStatus.FORBIDDEN)
    public ModelAndView handle403(...) { return new ModelAndView("error/403"); }

    @ExceptionHandler(Exception.class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    public ModelAndView handle500(final Exception ex) { ... }
}
```

### Vistas existentes en `webapp/src/main/webapp/WEB-INF/views/error/`:

```
400.jsp, 403.jsp, 404.jsp, 413.jsp, 500.jsp
```

Falta: `409.jsp`, `429.jsp` (o reusar 400.jsp con un parámetro).

---

## 3. OBJETIVOS DE INTERVENCIÓN

1. Agregar handlers para las 7 excepciones listadas.
2. Crear vistas `409.jsp` y `429.jsp` (o reusar `400.jsp` con override del título).
3. Confirmar que cada excepción se logguea apropiadamente (WARN para validation, ERROR solo el catchall).

---

## 4. PASOS DE REFACTORIZACIÓN

### Paso 4.1 — Agregar handlers

**Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/GlobalExceptionHandler.java`

**Agregar (después del `handle403` y antes del catchall):**

```java
@ExceptionHandler(AlreadyReviewedException.class)
@ResponseStatus(HttpStatus.CONFLICT)
public ModelAndView handleAlreadyReviewed(final AlreadyReviewedException ex) {
    LOGGER.warn("Review already exists: {}", ex.getMessage());
    return new ModelAndView("error/409");
}

@ExceptionHandler(VerificationCooldownException.class)
@ResponseStatus(HttpStatus.TOO_MANY_REQUESTS)
public ModelAndView handleCooldown(final VerificationCooldownException ex) {
    LOGGER.warn("Verification cooldown hit: {}", ex.getMessage());
    return new ModelAndView("error/429");
}

@ExceptionHandler({
        ar.edu.itba.paw.models.exception.EmailAlreadyUsedException.class,
        ar.edu.itba.paw.models.exception.InvalidEmailException.class,
        ar.edu.itba.paw.models.exception.InvalidUserException.class,
        ar.edu.itba.paw.models.exception.InvalidSizeForCategoryException.class,
        ar.edu.itba.paw.services.exceptions.CurrentPriceNotFoundException.class
})
@ResponseStatus(HttpStatus.BAD_REQUEST)
public ModelAndView handleDomainValidation(final Exception ex) {
    LOGGER.warn("Domain validation error: {}", ex.getMessage());
    return new ModelAndView("error/400");
}
```

### Paso 4.2 — Crear `error/409.jsp` y `error/429.jsp`

**Archivo:** `webapp/src/main/webapp/WEB-INF/views/error/409.jsp`

Plantilla mínima (basada en `400.jsp`, ajustar el code i18n):

```jsp
<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ taglib prefix="c"      uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>
<%@ taglib prefix="paw"    tagdir="/WEB-INF/tags" %>

<!DOCTYPE html>
<html lang="${pageContext.response.locale}">
<jsp:include page="/WEB-INF/views/layout/head.jsp">
    <jsp:param name="title" value="Conflict"/>
</jsp:include>
<body>
    <paw:navbar />
    <main class="container py-5">
        <paw:h1>409</paw:h1>
        <paw:p><spring:message code="error.409.message" text="The request conflicts with the current state of the resource." /></paw:p>
        <c:url value="/" var="homeUrl"/>
        <a href="${homeUrl}" class="btn btn-primary">
            <spring:message code="error.backHome" text="Back to home"/>
        </a>
    </main>
</body>
</html>
```

Mismo template para `error/429.jsp` con `<paw:h1>429</paw:h1>` y `error.429.message`.

### Paso 4.3 — Agregar i18n keys

**Archivo:** `webapp/src/main/resources/i18n/messages.properties`

Agregar:

```properties
error.409.message=La operación entra en conflicto con el estado actual del recurso.
error.429.message=Demasiadas solicitudes en poco tiempo. Esperá unos minutos antes de reintentar.
```

**Archivo:** `webapp/src/main/resources/i18n/messages_en.properties`

```properties
error.409.message=The request conflicts with the current state of the resource.
error.429.message=Too many requests in a short time. Please wait a few minutes before retrying.
```

**Archivo:** `webapp/src/main/resources/i18n/messages_fr.properties`

```properties
error.409.message=La requête entre en conflit avec l'état actuel de la ressource.
error.429.message=Trop de demandes en peu de temps. Veuillez attendre quelques minutes.
```

### Paso 4.4 — Imports en `GlobalExceptionHandler.java`

Agregar al header del archivo:

```java
import ar.edu.itba.paw.services.exceptions.AlreadyReviewedException;
import ar.edu.itba.paw.services.exceptions.VerificationCooldownException;
import ar.edu.itba.paw.services.exceptions.CurrentPriceNotFoundException;
import ar.edu.itba.paw.models.exception.EmailAlreadyUsedException;
import ar.edu.itba.paw.models.exception.InvalidEmailException;
import ar.edu.itba.paw.models.exception.InvalidUserException;
import ar.edu.itba.paw.models.exception.InvalidSizeForCategoryException;
```

---

## 5. VERIFICACIÓN POST-FIX

### 5.1 Comandos automáticos

```bash
# Verificar handlers presentes
grep -n '@ExceptionHandler' webapp/src/main/java/ar/edu/itba/paw/webapp/controller/GlobalExceptionHandler.java | wc -l
# Esperado: 11+ matches (los 7 viejos + AlreadyReviewed + Cooldown + DomainValidation = 10 anotaciones)

# Verificar archivos de error
ls webapp/src/main/webapp/WEB-INF/views/error/
# Esperado: 400.jsp, 403.jsp, 404.jsp, 409.jsp, 413.jsp, 429.jsp, 500.jsp

mvn clean compile && mvn -pl webapp jetty:run
```

### 5.2 Pruebas manuales

| # | Acción | Pre-fix | Post-fix |
|---|--------|---------|----------|
| 1 | Submitar review duplicada | 500 | 409 con mensaje claro |
| 2 | Pedir reverificación dentro del cooldown | 500 | 429 |
| 3 | Registrar con email ya usado | 500 (o BindingResult) | 400 |
| 4 | Publicar JACKET sin size | 500 | 400 |

### 5.3 Tests a agregar

(Opcional — los handlers son simples mappings; el riesgo de bug es bajo. Si el equipo lo decide, agregar `MockMvc` tests.)

---

## 6. RIESGOS Y EDGE CASES

- **Excepciones que actualmente son rebound como `Exception`**: si alguna llamada de service hoy lanza `EmailAlreadyUsedException` y el caller lo ataja con `@Valid`/`BindingResult`, el handler nuevo no se ejecuta — el form muestra el error inline. **Esto es OK**, el handler es safety-net para casos donde el service la lance fuera del flujo de form.
- **Coordinación con C1** (`ProductController.submitReview`): C1 elimina el try/catch del controller. Para que C1 no rompa el UX, A2 debe estar cerrado antes (con `AlreadyReviewedException` mapeada).

---

## 7. DEFINICIÓN DE HECHO

- [ ] `GlobalExceptionHandler` tiene 3 handlers nuevos (Cooldown, AlreadyReviewed, DomainValidation).
- [ ] `error/409.jsp` y `error/429.jsp` creados.
- [ ] i18n keys agregadas en los 3 bundles (es default, en, fr).
- [ ] Pruebas manuales 1-4 muestran el código HTTP correcto.
- [ ] `mvn clean compile` verde.
