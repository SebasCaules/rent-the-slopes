
## Logging

The app uses **SLF4J + Logback** (config in `webapp/src/main/resources/logback.xml`). Default level for `ar.edu.itba.*` is `INFO`; override in dev with `-Dar.edu.itba.log.level=DEBUG`.

### When to add a logger

Every new `*ServiceImpl` method that mutates state, transitions a state machine, sends an email, issues a token, or rejects a business rule **must** include a log line. Pure read methods (`findById`, `getX`, etc.) generally do not need logs unless they implement non-trivial logic worth tracing.

Declare the logger as:

```java
private static final Logger LOGGER = LoggerFactory.getLogger(MyServiceImpl.class);
```

### Log levels

Pick the level by **what the event means**, not by how interesting it feels:

| Level | Use for |
|---|---|
| `INFO` | Successful mutations, state transitions, scheduled jobs starting/finishing, emails sent, tokens issued. The default for "something happened that an admin would want to see in the file." |
| `WARN` | Business rules rejected (ownership violation, invalid state transition, validation failure, cooldown hit). The operation didn't crash but it didn't proceed either. |
| `ERROR` | Unexpected failures with stack trace (`LOGGER.error("...", e)`). Especially important inside `@Async` methods where exceptions otherwise vanish. |
| `DEBUG` | Verbose tracing only useful in dev. Keep these rare — most events should be `INFO` or above. |

### What NEVER to log (PII)

The following must **never** appear in any log message, even partially:

- User name, surname, address
- CBU
- Verification or password-reset tokens (or any fragment of them)
- Passwords (raw or hashed)

What **is** allowed:

- Identifiers: `userId`, `productId`, `rentId`, `blockId`, `imageId`
- User email (decided as acceptable for this project)
- Enum values (`RentStatus`, `Category`, `ProductStatus`, etc.)
- Booleans / counts / amounts / currency codes

### Message format

Use SLF4J parameterized logging — never string concatenation.

```java
// Good
LOGGER.info("Rent transitioned rentId={} {} -> {}", rentId, expected, next);

// Bad
LOGGER.info("Rent transitioned rentId=" + rentId + " " + expected + " -> " + next);
```

Conventional shape: a short verb-led summary, then `key=value` pairs for the relevant identifiers.

### Async methods

Methods annotated `@Async` swallow exceptions silently. Wrap the risky call in `try/catch (RuntimeException e)` and log at `ERROR` with the exception so SMTP/IO failures stay visible.


## Logging

La aplicación usa **SLF4J + Logback** para registrar lo que pasa en la capa de servicios.

### Configuración

`webapp/src/main/resources/logback.xml` define dos archivos rotativos en `webapp/logs/` y un appender de consola:

| Archivo | Contenido | Nivel |
|---|---|---|
| `paw-2026a-10.YYYY-MM-DD.log` | Eventos de la app (`ar.edu.itba.*`) | `INFO` |
| `paw-2026a-10-warnings.YYYY-MM-DD.log` | Logs de librerías externas | `WARN` |

- **Retención:** 7 días (rolling diario, los más viejos se borran solos).
- **Consola:** los logs de la app también salen por stdout cuando se corre con `mvn jetty:run`.
- **Override en dev:** `mvn jetty:run -Dar.edu.itba.log.level=DEBUG` baja el nivel para ver detalle fino sin tocar el XML.
- **Patrón:** cada entrada incluye fecha completa (`yyyy-MM-dd HH:mm:ss.SSS`), thread, nivel, logger y mensaje.

### Qué se loguea

Los `*ServiceImpl` registran tres tipos de eventos:

- **`INFO` — Mutaciones y cambios de estado.** Creaciones, ediciones, transiciones de `RentStatus`, envíos de email, emisión de tokens, etc. Suficiente para reconstruir qué pasó en una operación dada usando IDs.
- **`WARN` — Reglas de negocio rechazadas.** Ownership violation, transición de rent inválida, validación de size/category fallida, intento de favoritear producto propio, token de verificación inválido o expirado.
- **`ERROR` — Fallos inesperados.** Hoy cubre fallos de envío SMTP en `EmailServiceImpl` (antes se perdían silenciosamente porque `@Async` se come la excepción).

### Privacidad

Los logs **nunca** incluyen datos sensibles del usuario:

- Sin nombre ni apellido
- Sin dirección ni CBU
- Sin tokens (verificación de email, reset de contraseña)
- Sin contraseñas (ni hasheadas)

Solo se registran identificadores (`userId`, `productId`, `rentId`, etc.) y el email del usuario cuando es relevante para el evento.
