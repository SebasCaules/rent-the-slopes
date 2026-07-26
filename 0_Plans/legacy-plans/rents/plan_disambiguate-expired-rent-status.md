# Plan — Desambiguar `RentStatus.EXPIRED`

## Contexto

Hoy `RentStatus.EXPIRED` se asigna desde tres orígenes con semántica completamente distinta:

| Origen | Llamador | Significado real |
|---|---|---|
| `PENDING` → `EXPIRED` | scheduler `sendUpcomingRentReminders` (`RentServiceImpl.java:372`) | El provider no respondió antes del block |
| `APPROVED` → `EXPIRED` | mismo scheduler (`RentServiceImpl.java:372`) | El renter no pagó antes del block |
| `PAYMENT_ACCEPTED` → `EXPIRED` | `expireRent()` (`RentServiceImpl.java:319`) — solo invocado en tests | El alquiler se cumplió y pasó la fecha (final feliz) |

`RentManageView.computeProgress` mapea `EXPIRED` como "los 4 pasos done" (línea 191), y `rent-action-panel.tag` muestra el card verde con copy "Alquiler finalizado". → Cuando una reserva caduca por inacción del provider o del renter, se ve como un final feliz, lo cual es engañoso.

Además, `PAYMENT_ACCEPTANCE_EXPIRED` (introducido en V9) no está cubierto en:
- `manage.jsp:79` (tooltip step 4 cae en "future")
- `rent-status-badge.tag` (no tiene branch — badge default)
- `rent-action-panel.tag` (cae en el otherwise "cancelled")

## Decisión arquitectónica

Dividir `EXPIRED` en **dos** valores nuevos para los caminos de fracaso, y dejar `EXPIRED` solo para el "final feliz" (PAYMENT_ACCEPTED → EXPIRED, vía `expireRent()`):

| Nuevo valor | Reemplaza | Origen |
|---|---|---|
| `REQUEST_EXPIRED` | `EXPIRED` desde PENDING | Provider no respondió a tiempo |
| `APPROVAL_EXPIRED` | `EXPIRED` desde APPROVED | Renter no pagó a tiempo |
| `EXPIRED` | (sin cambios semánticos) | Solo PAYMENT_ACCEPTED → EXPIRED |
| `PAYMENT_ACCEPTANCE_EXPIRED` | (sin cambios) | Provider no revisó comprobante |

**Fuera de scope** (decisión deliberada para mantener acotado):
- `PAYMENT_EXPIRED` y `expirePayment()` quedan como están (son código muerto: solo se invocan desde tests, el scheduler no los usa). Limpieza separada si se quiere.

## Mapeo del progreso (RentManageView.computeProgress)

| Estado | n1 | c1 | n2 | c2 | n3 | c3 | n4 | Notas |
|---|---|---|---|---|---|---|---|---|
| `REQUEST_EXPIRED` | done | done | error | "" | future | "" | future | Análogo a REJECTED (provider no aprobó, ahora por timeout) |
| `APPROVAL_EXPIRED` | done | done | done | done | error | "" | future | Análogo a CANCELLED (renter no pagó, ahora por timeout) |
| `PAYMENT_ACCEPTANCE_EXPIRED` | done | done | done | done | done | done | error | Igual que ya está mapeado hoy |
| `EXPIRED` | done | done | done | done | done | done | done | Igual que hoy (final feliz) |

## Cambios por archivo

### models
- `models/.../enums/RentStatus.java`
  - Agregar `REQUEST_EXPIRED("request-expired", "Solicitud caducada")`
  - Agregar `APPROVAL_EXPIRED("approval-expired", "Aprobación caducada")`
  - `EXPIRED_STATES`: incluir los nuevos dos

### persistence
- Nueva migración `V18__split_expired_rent_status.sql`:
  ```sql
  ALTER TABLE rents DROP CONSTRAINT IF EXISTS chk_rent_status;
  ALTER TABLE rents ADD CONSTRAINT chk_rent_status CHECK (status IN (
      'PENDING','APPROVED','REJECTED','CANCELLED',
      'PAYMENT_PENDING','PAYMENT_ACCEPTED','PAYMENT_CANCELLED',
      'PAYMENT_EXPIRED','EXPIRED','PAYMENT_ACCEPTANCE_EXPIRED',
      'REQUEST_EXPIRED','APPROVAL_EXPIRED'
  ));
  ```
  - **No** migramos filas existentes en `EXPIRED` (no hay forma confiable de saber su origen sin info adicional, y dev DB no tiene data crítica).
- `persistence/src/test/resources/schema.sql`: actualizar el constraint con los dos nuevos valores.

### services
- `services/.../RentServiceImpl.java`
  - `expiredStateFor(RentStatus current)`:
    - `PENDING` → `REQUEST_EXPIRED`
    - `APPROVED` → `APPROVAL_EXPIRED`
    - `PAYMENT_PENDING` → `PAYMENT_ACCEPTANCE_EXPIRED` (sin cambios)
- `services/src/test/.../RentServiceImplTest.java`: revisar tests del scheduler / `expireRent`. Los tests de `expirePayment` y `expireRent` siguen funcionando porque PAYMENT_PENDING → PAYMENT_EXPIRED y PAYMENT_ACCEPTED → EXPIRED no cambian.

### webapp
- `webapp/.../dto/RentManageView.java`
  - Agregar branches en `computeProgress` para `REQUEST_EXPIRED` y `APPROVAL_EXPIRED` según la tabla de arriba.
- `webapp/.../dto/RentFilterTab.java:11`
  - `CADUCADAS`: agregar `REQUEST_EXPIRED, APPROVAL_EXPIRED` al EnumSet.
- `webapp/.../views/rent/manage.jsp`
  - Step 2 tooltip (~líneas 45-58): agregar `<c:when>` para `REQUEST_EXPIRED` con copy específico (provider/renter).
  - Step 3 tooltip (~líneas 59-71): agregar `<c:when>` para `APPROVAL_EXPIRED` con copy específico.
  - Step 4 tooltip (~líneas 72-85): agregar `PAYMENT_ACCEPTANCE_EXPIRED` al `<c:when>` de error (bug aparte, lo arreglamos de paso).
- `webapp/.../tags/rent-action-panel.tag`
  - Agregar branches para `REQUEST_EXPIRED`, `APPROVAL_EXPIRED`, `PAYMENT_ACCEPTANCE_EXPIRED` en ambos lados (provider y renter), usando `status-card--rejected` (rojo) en lugar del verde de `EXPIRED`.
- `webapp/.../tags/rent-status-badge.tag`
  - Agregar `<c:when>` para `REQUEST_EXPIRED`, `APPROVAL_EXPIRED`, `PAYMENT_ACCEPTANCE_EXPIRED` (este último también está faltando hoy).

### i18n — agregar en `messages.properties`, `messages_en.properties`, `messages_fr.properties`
- `manage.progress.tip.step2.request_expired.{provider,renter}`
- `manage.progress.tip.step3.approval_expired.{provider,renter}`
- `manage.progress.tip.step4.payment_acceptance_expired.{provider,renter}`
- `manage.status.request_expired.{title,body}` (renter view) + `.provider.{title,body}`
- `manage.status.approval_expired.{title,body}` + `.provider.{title,body}`
- `manage.status.payment_acceptance_expired.{title,body}` + `.provider.{title,body}`
- `rent.status.badge.request-expired`, `rent.status.badge.approval-expired`, `rent.status.badge.payment-acceptance-expired`
- `rentCard.outcome.request-expired.{renter,provider}`, `rentCard.outcome.approval-expired.{renter,provider}` (los de `payment-acceptance-expired` ya existen)
- `enum.rent-status.request-expired`, `enum.rent-status.approval-expired`

## Verificación

1. `mvn clean test` — todos verdes.
2. Levantar Jetty (`cd webapp && mvn jetty:run`) y probar:
   - Crear PENDING, esperar al scheduler (o ejecutar manualmente la transición vía DB) → ver progreso step 2 = X rojo, copy "Solicitud caducada".
   - Crear APPROVED, idem → ver step 3 = X rojo, copy "Aprobación caducada".
   - Crear PAYMENT_PENDING, idem → ver step 4 = X rojo, copy "Aceptación de pago caducada".
   - Verificar que el badge en dashboards aparece correctamente.
   - Tab "Caducadas" en dashboards muestra los tres estados.
3. `mvn compile` y `mvn test` por módulo.

## Riesgos

- **Migración V18**: cualquier fila `EXPIRED` existente queda como "final feliz". En prod no debería haber filas `EXPIRED` que vinieron del scheduler (porque el scheduler las crea con la fecha del block ya pasada, y se filtran). Si hubiera, aparecerán como "completadas" hasta que se borren manualmente. Aceptable.
- **i18n volume**: ~25 keys nuevos en 3 idiomas = ~75 entradas. Mecánico pero hay que hacerlo bien.