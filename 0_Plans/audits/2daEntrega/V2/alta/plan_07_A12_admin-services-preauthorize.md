# [A12] Servicios admin sin `@PreAuthorize` defensivo — ALTA

> Severidad: **ALTA**. Tiempo: 30-60 min.

## Problema

Los servicios admin (`promoteToAdmin`, `adminForcePause`/`Delete`/`Resume`, `resolveReport`, `LocationService.approve`/`reject`/`createByAdmin`, `deactivateUser`/`reactivateUser`) NO tienen `@PreAuthorize`. La única defensa es el matcher web `/admin/**` en `WebAuthConfig`.

Si alguien introduce un controller futuro que no sea bajo `/admin/**` y llame estos services (por error, por test integration, o por un endpoint REST nuevo), no hay segundo gate.

El equipo tiene `@EnableMethodSecurity` activado (38 `@PreAuthorize` existentes en otros services), así que la infra está lista.

## Fix

Agregar `@PreAuthorize("hasRole('ADMIN')")` a cada método admin-only:

```java
@Override
@Transactional
@PreAuthorize("hasRole('ADMIN')")
public boolean promoteToAdmin(final Long actorUserId, final Long targetUserId) { ... }

@Override
@Transactional
@PreAuthorize("hasRole('ADMIN')")
public User deactivateUser(final Long actorAdminId, final Long targetUserId, final String reason) { ... }

// ... etc.
```

Excepciones:
- `AdminBootstrap.promoteToAdmin(0L, ...)` corre al startup sin auth. Si esto es vía Spring, agregar excepción `@PreAuthorize("hasRole('ADMIN') or #actorUserId == 0L")` o ejecutar bootstrap con `SecurityContextHolder` cargado con un admin synthetic.

## Archivos afectados

- `services/src/main/java/ar/edu/itba/paw/services/UserServiceImpl.java` — promote/demote/deactivate/reactivate/inviteAdmin
- `services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java` — adminForcePause/Delete/Resume
- `services/src/main/java/ar/edu/itba/paw/services/ReportServiceImpl.java` — resolveReport
- `services/src/main/java/ar/edu/itba/paw/services/LocationServiceImpl.java` — approve/reject/createByAdmin

## Verificación

- Test con un user no-admin que llame directamente al service → debe lanzar `AccessDeniedException`.
- `mvn test`.

## Justificación

- `docs/security.md` §"Ownership — service-level pattern" — defense in depth en admin
- `docs/anti-patterns.md` — autorización solo en la capa web es violación clásica
- `wiki/concepts/spring-security.md` §"`@PreAuthorize`"
