# [L1] Reemplazar `IllegalArgumentException` / `IllegalStateException` × 15 por excepciones de dominio — CRÍTICA

> Auditor: General Audit V4. Severidad: **CRÍTICA**. Tiempo estimado: 3-4 h.
> Dependencias: ninguna.

---

## 1. ANÁLISIS DE FALLA

15 services lanzan `IllegalArgumentException` / `IllegalStateException` como "validación de pre-condition" o "estado inesperado". Estas excepciones:

1. **No están mapeadas** en `GlobalExceptionHandler` → caen en el catch-all `@ExceptionHandler(Exception.class)` → HTTP 500.
2. **Pierden semántica**: un 500 es "fallo del sistema". Un input inválido del usuario debería ser **400 Bad Request** (o redirect con flash error).
3. **Violan la convención del equipo**: `service-contracts/.../exceptions/` ya define 13 excepciones de dominio para escenarios similares.

`docs/anti-patterns.md` lista esto como anti-patrón explícito: *"`IllegalArgumentException` / `IllegalStateException` / `RuntimeException` como excepciones de negocio — debe ser excepción de dominio custom mapeable por `@ControllerAdvice`."*

## 2. CONTEXTO DEL CÓDIGO ACTUAL

15 ocurrencias detectadas:

| Archivo:línea | Excepción | Contexto |
|---|---|---|
| `ReportServiceImpl.java:68` | IllegalArgument | submitReport — validación parámetros |
| `ReportServiceImpl.java:215` | IllegalArgument | resolveReport — params |
| `ReportServiceImpl.java:287` | IllegalArgument | declineReport — params |
| `ReportServiceImpl.java:327, 331` | IllegalArgument | askProviderForInfo — params |
| `ReportServiceImpl.java:368, 372` | IllegalArgument | submitProviderResponse — params |
| `ReportServiceImpl.java:448` | IllegalArgument | bulkResolveReports — params |
| `BlockServiceImpl.java:78` | IllegalArgument | createBlock — `blockFrom must be today or in the future` |
| `AdminActionServiceImpl.java:36` | IllegalArgument | logAdminAction — params required |
| `EmailServiceImpl.java:932` | IllegalArgument | (sendReportAcceptedToReporter) reportId required |
| `EmailServiceImpl.java:965` | IllegalArgument | (sendReportRejectedToReporter) reportId required |
| `ProductServiceImpl.java:197` | IllegalArgument | createProduct — `A product requires at least one image` |
| `RentServiceImpl.java:309` | IllegalState | transition — `Unexpected non-final status` |
| `EmailServiceImpl.java:131` | IllegalState | loadTemplate — `Cannot load email template` |

## 3. OBJETIVOS DE INTERVENCIÓN

1. Crear 3-4 excepciones de dominio nuevas en `service-contracts/.../exceptions/`.
2. Reemplazar las 15 ocurrencias por las excepciones tipadas.
3. Mapear las excepciones nuevas en `GlobalExceptionHandler`.
4. (Opcional) escribir un test rápido por cada nueva excepción para validar el mapping HTTP.

## 4. PASOS DE REFACTORIZACIÓN

### Paso 4.1 — Diseñar las excepciones nuevas

Propuesta de catálogo:

```java
// service-contracts/src/main/java/ar/edu/itba/paw/services/exceptions/MissingRequiredFieldException.java
public class MissingRequiredFieldException extends RuntimeException {
    public MissingRequiredFieldException(final String field) {
        super("Required field missing: " + field);
    }
}

// service-contracts/.../exceptions/InvalidBlockDateException.java
public class InvalidBlockDateException extends RuntimeException { ... }

// service-contracts/.../exceptions/EmailTemplateLoadException.java
public class EmailTemplateLoadException extends RuntimeException {
    public EmailTemplateLoadException(final String name, final Throwable cause) { super(name, cause); }
}

// service-contracts/.../exceptions/UnexpectedRentStateException.java
public class UnexpectedRentStateException extends RuntimeException {
    public UnexpectedRentStateException(final RentStatus current) {
        super("Unexpected non-final status: " + current);
    }
}
```

### Paso 4.2 — Reemplazar las 15 ocurrencias

ANTES (ReportServiceImpl.java:68):
```java
if (reporterUserId == null || productId == null || reason == null) {
    throw new IllegalArgumentException("reporterUserId, productId and reason are required");
}
```

DESPUÉS:
```java
if (reporterUserId == null) throw new MissingRequiredFieldException("reporterUserId");
if (productId == null)      throw new MissingRequiredFieldException("productId");
if (reason == null)         throw new MissingRequiredFieldException("reason");
```

(Alternativa más concisa: dejar el throw genérico pero parametrizado: `throw new MissingRequiredFieldException("reporterUserId, productId or reason");`. Menos útil para debugging.)

ANTES (BlockServiceImpl.java:78):
```java
throw new IllegalArgumentException("blockFrom must be today or in the future");
```
DESPUÉS:
```java
throw new InvalidBlockDateException(blockFrom);
```

ANTES (RentServiceImpl.java:309):
```java
default: throw new IllegalStateException("Unexpected non-final status: " + current);
```
DESPUÉS:
```java
default: throw new UnexpectedRentStateException(current);
```

ANTES (EmailServiceImpl.java:131):
```java
throw new IllegalStateException("Cannot load email template: " + name, e);
```
DESPUÉS:
```java
throw new EmailTemplateLoadException(name, e);
```

### Paso 4.3 — Mapear en `GlobalExceptionHandler`

```java
@ExceptionHandler(MissingRequiredFieldException.class)
@ResponseStatus(HttpStatus.BAD_REQUEST)
public ModelAndView missingField(final MissingRequiredFieldException e) {
    LOGGER.warn("Missing required field: {}", e.getMessage());
    return new ModelAndView("error/400");
}

@ExceptionHandler(InvalidBlockDateException.class)
@ResponseStatus(HttpStatus.BAD_REQUEST)
public ModelAndView invalidBlockDate(final InvalidBlockDateException e) {
    return new ModelAndView("error/400");
}

@ExceptionHandler({EmailTemplateLoadException.class, UnexpectedRentStateException.class})
@ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
public ModelAndView internalDomainError(final RuntimeException e) {
    LOGGER.error("Internal domain error", e);
    return new ModelAndView("error/500");
}
```

### Paso 4.4 — (Reflexión) ¿Esta validación debería estar en el form?

Para casi todas las `MissingRequiredFieldException`, **el problema raíz es que el controller no validó el form**. Si el form tiene `@NotNull` en los campos, la `IllegalArgumentException` del service es **defensa redundante**.

Auditar después del fix: si una `MissingRequiredFieldException` se dispara en runtime, **eso es un bug del controller**, no input legítimo del usuario.

## 5. VERIFICACIÓN POST-FIX

### 5.1 Comandos automáticos

```bash
# 0 IllegalArgumentException/IllegalStateException en services
grep -rn "throw new IllegalArgumentException\|throw new IllegalStateException" services/src/main/java
# (esperado: vacío)

# Las nuevas excepciones existen
ls service-contracts/src/main/java/ar/edu/itba/paw/services/exceptions/

# El handler las mapea
grep -n "MissingRequiredField\|InvalidBlockDate\|EmailTemplateLoad\|UnexpectedRentState" webapp/src/main/java/.../GlobalExceptionHandler.java
# (esperado: ≥4 hits)

mvn clean compile
mvn test
```

### 5.2 Pruebas manuales

| # | Acción | Resultado esperado |
|---|--------|--------------------|
| 1 | POST /reports con `reason=null` | 400 Bad Request, página /error/400 (no 500) |
| 2 | POST /products/{id}/block con `blockFrom` ayer | 400 Bad Request |
| 3 | Forzar template load de mail inválido (modificar `EmailServiceImpl` localmente para probar) | 500 + log ERROR claro |

### 5.3 Tests a agregar (services)

```java
@Test
public void testSubmitReportWhenReporterUserIdNullThrowsMissingRequiredField() {
    // 1. Arrange
    final Long productId = 1L;
    final String reason = "spam";

    // 2. Exercise + 3. Assert
    Assertions.assertThrows(MissingRequiredFieldException.class,
        () -> reportService.submitReport(null, productId, reason));
}
```

(Idem para cada uno de los 15 sitios; total ~15 tests nuevos.)

## 6. RIESGOS Y EDGE CASES

- **Excepciones encadenadas**: `EmailTemplateLoadException(name, e)` debe preservar el `cause` para que el stack trace siga llegando.
- **Tests existentes que esperan `IllegalArgumentException`**: actualizar a las nuevas excepciones tipadas.
- **`GlobalExceptionHandler.handleException(Exception.class)` catch-all** sigue activo: si una nueva excepción se cuela sin handler, no se cae el sistema, pero el LOGGER nos avisará.

## 7. DEFINICIÓN DE HECHO

- [ ] Crear ≥4 excepciones nuevas en `service-contracts/.../exceptions/`.
- [ ] 0 `throw new IllegalArgumentException` / `IllegalStateException` en `services/src/main/java/`.
- [ ] 4 `@ExceptionHandler` nuevos en `GlobalExceptionHandler`.
- [ ] Vista `WEB-INF/views/error/400.jsp` existe (con `<spring:message code="error.400.title"/>`).
- [ ] ≥15 tests nuevos `testXWhenYThrowsZ`.
- [ ] `mvn test` pasa.
- [ ] Smoke test 1-3 manual pasa.
