# Plan — Cron job: recordatorio 24hs antes de la reserva

## Context

Hoy los mails transaccionales (request, decision, payment, cancel) se mandan en respuesta a una acción del usuario. Falta un recordatorio automático: 24hs antes de que arranque la reserva, ambas partes (renter y provider) tienen que recibir un mail. Si la reserva fue rechazada/cancelada antes del envío, no se debe mandar.

Es la primera tarea programada del proyecto, así que también arma la base de scheduling para futuros crons (expiraciones automáticas, etc., que ya están como `// TODO` en `RentServiceImpl`).

**Decisiones acordadas con el usuario**:
- Solo reservas en estado `PAYMENT_ACCEPTED` (pago confirmado = reserva firme).
- Cron diario a las **08:00** apuntando a reservas cuyo `blockFrom = hoy + 1 día`.
- Idempotencia con flag `reminder_sent` en la tabla `rents` para soportar reinicios / reruns.

---

## Archivos críticos a modificar / crear

### 1. Modelo y schema
- `models/src/main/java/ar/edu/itba/paw/models/Rent.java` — agregar campo `boolean reminderSent` (constructor + getter, sin setter, mantener inmutabilidad).
- `persistence/src/main/resources/schema.sql` — agregar columna `reminder_sent BOOLEAN NOT NULL DEFAULT FALSE` en tabla `rents`.

### 2. Configuración Spring
- `webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java` — agregar `@EnableScheduling` junto al `@EnableAsync` existente (línea ~46).

### 3. Capa de persistencia
- `persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/RentDao.java`:
  - `List<Rent> findRentsByStatusAndBlockFrom(RentStatus status, LocalDate blockFrom, boolean reminderSent);`
  - `void markReminderSent(Long rentId);`
- `persistence/src/main/java/ar/edu/itba/paw/persistence/RentJdbcDao.java`:
  - Implementar query con JOIN a `blocks` filtrando por `block_from = ?`, `status = ?`, `reminder_sent = ?`. Reutilizar el `RowMapper` y la lógica de carga del `Block` ya existente en el DAO (ver `findById` y `getRentsAsRenter`).
  - `markReminderSent` es un `UPDATE rents SET reminder_sent = TRUE WHERE id = ?`.
  - Agregar `reminder_sent` al `RowMapper` existente.

### 4. Capa de servicio — Email
- `service-contracts/src/main/java/ar/edu/itba/paw/services/EmailService.java`:
  - Agregar `void sendRentReminder(RentEmailPayload payload);` siguiendo el patrón existente.
- `services/src/main/java/ar/edu/itba/paw/services/EmailServiceImpl.java`:
  - Implementar método con `@Async`. Replicar exactamente el patrón de `sendRentRequest` (líneas 83-155): cargar template, sustituir tokens `{T_*}` con i18n vía `tStatic(...)` y `{DYNAMIC_*}` con datos del payload. Mandar **dos** mails — uno al renter y otro al provider — con copia local de los tokens (igual que hace `sendRentDecisionToRenter` y similares cuando notifica a ambos).
- `services/src/main/resources/email-templates/rent-reminder.html` — nuevo template clonando `rent-request.html` y ajustando textos. Mismos tokens (`{T_TITLE}`, `{T_INTRO}`, `{NOMBRE}`, `{DATE_FROM}`, `{DATE_TO}`, etc.) para mantener consistencia visual con los otros mails.

### 5. Capa de servicio — Scheduled job
- `services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java`:
  - Agregar método `@Scheduled(cron = "0 0 8 * * *")` (todos los días 08:00) llamado p.ej. `sendUpcomingRentReminders()`.
  - Lógica:
    1. `LocalDate target = LocalDate.now().plusDays(1);`
    2. `rents = rentDao.findRentsByStatusAndBlockFrom(RentStatus.PAYMENT_ACCEPTED, target, false);`
    3. Para cada rent: construir `RentEmailPayload` reutilizando `buildEmailPayload(rentId)` (ya existe, RentServiceImpl:354), llamar `emailService.sendRentReminder(payload)`, y luego `rentDao.markReminderSent(rentId)`.
    4. Envolver cada iteración en try/catch para que un fallo aislado no aborte el resto. Loggear el error.
  - **Por qué se cancela solo**: el query exige `status = PAYMENT_ACCEPTED`. Si entre la creación y el cron el rent pasa a `REJECTED`/`CANCELLED`/`PAYMENT_CANCELLED`, simplemente no aparece en la lista. No hace falta lógica defensiva extra.

### 6. Internacionalización
- `webapp/src/main/resources/i18n/messages.properties`, `messages_en.properties`, `messages_fr.properties` — agregar keys siguiendo el patrón `email.rent-request.*`:
  - `email.rent-reminder.subject=Recordatorio: tu reserva comienza mañana - {0}`
  - `email.rent-reminder.title`, `email.rent-reminder.intro` (texto distinto si es para renter o provider — usar dos sets de keys, p.ej. `email.rent-reminder.intro.renter` / `.provider`, igual que se hace en otros mails con destinatarios distintos).
  - Resto de tokens compartidos (`email.common.*`) ya existen — reutilizarlos.

---

## Reutilización (no crear nada nuevo si ya existe)

- `RentService.buildEmailPayload(Long rentId)` (RentServiceImpl:354-381) — ya carga renter, provider, producto, fechas formateadas, totalDays. Reutilizar tal cual.
- `EmailServiceImpl.loadTemplate(...)`, `tStatic(...)`, `escapeHtml(...)`, `send(...)` — métodos privados ya existentes que deben usarse en `sendRentReminder`.
- `RentStatus.isRejected()` — disponible si alguna lógica futura lo necesita; el cron no lo usa porque el filtro de query ya excluye estados no-PAYMENT_ACCEPTED.
- `TaskExecutor` ya configurado en `WebConfig:159-168` — el `@Async` del nuevo método de mail lo usa automáticamente.

---

## Verificación end-to-end

1. **Compilación**: `mvn clean compile` desde la raíz.
2. **Tests**: `mvn test` — asegurarse que el cambio en el `RowMapper` no rompa tests existentes en `RentJdbcDaoTest`. Si hay fixtures que insertan filas en `rents`, agregar `reminder_sent` (o confiar en el `DEFAULT FALSE`).
3. **Test de DAO nuevo**: agregar caso a `RentJdbcDaoTest`:
   - Insertar 3 rents con distintos estados/fechas y un rent en `PAYMENT_ACCEPTED` con `block_from = mañana`.
   - Ejecutar `findRentsByStatusAndBlockFrom(PAYMENT_ACCEPTED, mañana, false)` y assertar que devuelve solo 1.
   - Ejecutar `markReminderSent(id)` y verificar con `JdbcTestUtils.queryForObject` que la columna pasó a `TRUE`.
4. **Test del cron**: para hacerlo testeable sin esperar a las 08:00, el método del cron debe ser invocable también manualmente. Test con Mockito en `RentServiceImplTest` — mockear `RentDao` para que devuelva una lista, llamar al método, assertar que `EmailService.sendRentReminder` fue invocado (vía `@Captor` para inspeccionar el payload) y que `RentDao.markReminderSent` también. Respetar la regla del proyecto: **no usar `Mockito.verify`** — usar `ArgumentCaptor` solamente para inspeccionar lo que se le pasó al mock y assertar sobre eso con `Assertions.*`. (Si esto resulta forzado, validar el comportamiento mediante el estado observable: p.ej. mockear que `sendRentReminder` no haga nada y validar a nivel DAO que `markReminderSent` se haya pedido — usando un `@Spy` o un fake del DAO en lugar de un mock con `verify`.)

   > Nota: si la regla "no `verify`" hace que testear este cron sea muy artificial, hablarlo antes de implementar. Una alternativa razonable es testear solo el query del DAO (donde sí hay estado observable real en la DB) y dejar el método del cron como orquestación trivial.

5. **Manual end-to-end**:
   - Levantar Jetty: `cd webapp && mvn jetty:run`.
   - Crear una reserva, llevarla hasta `PAYMENT_ACCEPTED` con `blockFrom = mañana`.
   - Para no esperar a las 08:00, temporalmente cambiar el cron a `@Scheduled(fixedDelay = 60000)` o exponer un endpoint admin que dispare el método. **Revertir antes de commitear.**
   - Verificar en la bandeja de entrada (renter y provider) que llegan los dos mails con el mismo look & feel que los demás (header, colores, tipografía).
   - Verificar en la DB que `reminder_sent = TRUE` en esa fila.
   - Cancelar otra reserva similar **antes** de las 08:00 simuladas y verificar que **no** se envía recordatorio.

---

## Riesgos / notas

- **Time zone**: `LocalDate.now()` usa el timezone default de la JVM. Asegurarse de que el server corre en zona Argentina (o explicitar `ZoneId.of("America/Argentina/Buenos_Aires")`) para que "mañana" coincida con la expectativa del usuario.
- **Schema bootstrap**: `DataSourceInitializer` corre `schema.sql` en cada arranque. La columna nueva con `DEFAULT FALSE` no rompe rents existentes.
- **`@EnableScheduling` + Jetty**: con Spring 5.3 funciona out-of-the-box, no requiere `TaskScheduler` custom. Si en el futuro se quiere paralelismo o customización, agregar un bean `ThreadPoolTaskScheduler`.
- **Idempotencia parcial**: el flag `reminder_sent` previene reenvíos pero no cubre el caso (raro) en el que el server muera entre el `sendRentReminder` (`@Async`) y el `markReminderSent`. En la práctica, con `@Async` el envío se encola en el `TaskExecutor` y el `markReminderSent` se ejecuta inmediatamente — el riesgo es bajísimo y aceptable para este alcance.