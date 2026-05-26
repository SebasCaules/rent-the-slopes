# Plan: CurrentUserAdvice navbar hot-path — consolidar 3-5 queries en 1

**Hallazgos:** [CTRL-25](../TODO_2daEntrega.md#tabla-adicional--hallazgos-v21), CTRL-26
**Severidad:** ALTA · **Estado:** ⬜ pendiente
**Archivos primarios:** `webapp/.../controller/CurrentUserAdvice.java`, `services/.../UserServiceImpl.java`, `services/.../RentServiceImpl.java`, `services/.../ReportServiceImpl.java`, `services/.../LocationServiceImpl.java`

## Problema

Cada request handled por un controller dispara:
- `loggedUser()` → `userService.findById(authUser.getUserId())` (1 query)
- `navbarCounters()` → `rentService.hasRenterPendingAction(uid)` + `hasProviderPendingAction(uid)` (2 queries) + si admin: `reportService.hasPendingReports()` + `locationService.hasPendingLocations()` (2 queries más)

**3-5 queries DB por cada pageview**, multiplicado por todas las páginas del sitio.

## Justificación

- `docs/guidelines.md` § Data Access & Performance: avoid query multiplication on hot paths.
- `docs/anti-patterns.md`: N+1 / hot paths "Listando 1000 registros... Listar todo en SQL".

## Fix

### Opción A (recomendada) — consolidar en una query

1. Crear `UserService.getNavbarCounters(userId, isAdmin)` que devuelve `NavbarCounters` con una sola consulta nativa:
   ```sql
   SELECT
     EXISTS(SELECT 1 FROM rents r WHERE r.renter_id = :uid AND r.status IN (...)) AS renter_pending,
     EXISTS(SELECT 1 FROM rents r JOIN products p ON r.product_id=p.id WHERE p.provider_id=:uid AND r.status IN (...)) AS provider_pending,
     :is_admin AND EXISTS(SELECT 1 FROM reports WHERE resolved_at IS NULL) AS admin_reports,
     :is_admin AND EXISTS(SELECT 1 FROM locations WHERE status='PENDING') AS admin_locations
   ```
2. Reemplazar las 4 llamadas de `navbarCounters()` por la única call.

### Opción B (más simple, menos óptima) — cache por request

1. Usar `@RequestScope` bean que cachea `NavbarCounters` para el request actual.
2. Solo evita re-cálculo si el mismo advice se llama 2+ veces; no reduce el costo en first call.

### Opción C — cache externo

Solo si Opción A + B insuficientes para load real. Requiere infra (Redis/EHCache), fuera de scope para este sprint.

## Plan de tests

- Service test (Mockito): `UserServiceImplTest.testGetNavbarCountersConsolidates` mockea el DAO y asserta la composición de booleans.
- Persistence test: `UserJpaDaoTest.testGetNavbarCountersWhenRenterHasPending` con fixtures en `populator.sql`.
- Cubrir: anonymous (devuelve `NavbarCounters.EMPTY`), regular user, admin user (con/sin pendientes).

## Verificación

- `mvn test` → green.
- Spinning up app, abrir devtools → Network → cargar `/catalog` debería disparar **1** query a `users` y **1** a `navbar_counters` (vs 4-5 antes).

## Riesgo

- BAJO. Refactor aislado; el shape del `NavbarCounters` no cambia, las JSPs lo siguen consumiendo igual.
