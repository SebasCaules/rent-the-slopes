# Plan — Availability como rango horario (from/to)

## Objetivo
Convertir el campo `User.availabilityTime` (single `LocalTime`) en un **rango**: `availabilityFrom` + `availabilityTo`. UI con dos wheels (mantener estética actual). Validación cross-field `from < to`.

## Decisión UX
Opción 1 (confirmada por el usuario): dos `LocalTime` (from + to). Más natural en DB (dos columnas) y para validación.

## Cambios

### 1. DB
- **Nueva migración** `persistence/src/main/resources/db/migration/V8__split_availability_into_range.sql`:
  - `ALTER TABLE users ADD COLUMN IF NOT EXISTS availability_from TIME;`
  - `ALTER TABLE users ADD COLUMN IF NOT EXISTS availability_to TIME;`
  - `UPDATE users SET availability_from = availability_time WHERE availability_time IS NOT NULL;` (preserva datos existentes asumiendo from = old single time, to NULL → desactivar legacy users requiere acción manual; mejor: dejar `availability_to` NULL y forzar al usuario a re-confirmar la próxima vez que edite. Alternativa más simple: poner `availability_to = availability_time + 1h` si no es NULL).
  - `ALTER TABLE users DROP COLUMN IF EXISTS availability_time;`
  - **Decisión**: hacer la migración limpia — copio `from` ← `availability_time` y dejo `to` NULL (modelo permite ambos NULL = "sin disponibilidad seteada"). El usuario que tenía un horario fijo ve el campo como "incompleto" y debe setear el `to` la próxima vez.
- **Test schema** `persistence/src/test/resources/schema.sql`: cambiar `availability_time TIME` por `availability_from TIME, availability_to TIME`.

### 2. Modelo (`models`)
- `User.java`:
  - Reemplazar `availabilityTime` por `availabilityFrom` + `availabilityTo`.
  - Builder: reemplazar `availabilityTime(...)` por `availabilityFrom(...)` y `availabilityTo(...)`.
  - Getters correspondientes.

### 3. Persistencia (`persistence-contracts` + `persistence`)
- `UserDao`: cambiar firma `updateAvailability(Long, LocalTime)` → `updateAvailability(Long, LocalTime from, LocalTime to)`.
- `UserJdbcDao`:
  - SELECT_USER_COLUMNS: incluir `availability_from, availability_to` (sacar `availability_time`).
  - RowMapper: leer ambas columnas.
  - `updateAvailability(...)`: UPDATE de las dos columnas.

### 4. Servicios (`service-contracts` + `services`)
- `UserService.updateAvailability(Long, LocalTime, LocalTime)`.
- `UserServiceImpl`: pasa los dos argumentos al DAO.
- **No** se valida `from < to` acá: la validación se hace en el form (regla del proyecto).

- `RentServiceImpl` línea ~380: el string `providerAvailability` debe formatearse como `"HH:mm – HH:mm"` cuando ambos están presentes; si solo hay `from`, dejar `null` (estado incompleto = no mostrar).

### 5. Form + validador (`webapp`)
- `UpdateAvailabilityForm.java`:
  - Campos: `hourFrom/minuteFrom/periodFrom`, `hourTo/minuteTo/periodTo`. Mismas annotations `@NotNull/@Min/@Max/@Pattern`.
  - Métodos: `toLocalTimeFrom()`, `toLocalTimeTo()`, `fromLocalTimes(from, to)`.
  - Class-level `@AvailabilityRange` (cross-field `from < to`).
- Nueva annotation `webapp/validation/annotations/AvailabilityRange.java` (TYPE-level).
- Nuevo validador `webapp/validation/validators/AvailabilityRangeValidator.java`: 
  - Si algún campo es null → ignora (los `@NotNull` ya marcan error).
  - Compara `LocalTime.from < LocalTime.to`. Si no, error en `hourTo`.

### 6. Controller (`webapp`)
- `ProfileController.updateAvailability(...)`: pasa `form.toLocalTimeFrom()` y `form.toLocalTimeTo()` al service.
- `renderProfileView`: prepopulación con los seis campos. Defaults sin valor: from=09:00, to=06:00 PM (18:00).

### 7. Vista (`webapp/.../profile/index.jsp`)
- Duplicar el bloque `profile-time-wheel` para "to". Cada wheel tiene sus propios `data-drum`/`data-wheel-field` y los selects ocultos apuntan a paths distintos (`hourFrom` vs `hourTo`, etc).
- Añadir un separador visual ("→" o guion) entre los dos wheels manteniendo la estética.
- `<form:errors path="hourTo" ...>` para mostrar el error del cross-field validator.
- JS: refactorizar la IIFE para `querySelectorAll('[data-time-wheel]')` e instanciar el comportamiento por wheel. Cada wheel se identifica por un `data-wheel-id="from"` / `="to"` y los `selectH/selectM/selectP` se buscan dentro de su propio contenedor.

### 8. i18n (3 archivos: messages.properties, messages_en, messages_fr)
- `profile.availability.from.label`, `profile.availability.to.label`, `profile.availability.range.separator` (e.g. "→" o "–").
- `validation.availability.range.invalid` (msg para `@AvailabilityRange`).

### 9. Tests
- `UserJdbcDaoTest`:
  - `testUpdateAvailability`: pasar `from` y `to`, verificar ambas columnas.
  - `testUpdateAvailabilityAcceptsNull`: pasar (null, null), verificar ambas NULL.
- `UserServiceImplTest.testUpdateAvailabilityWhenValidTime...`: actualizar a builder con from/to.

## Orden de ejecución
1. DB (migración + test schema)
2. Modelo
3. DAO contracts + impl
4. Service contracts + impl
5. Form + validator
6. Controller
7. JSP + JS
8. i18n
9. RentServiceImpl format
10. Tests
11. `mvn test` para verificar