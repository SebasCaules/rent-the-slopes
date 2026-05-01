# Rent The Slopes — PAW 2026A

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
