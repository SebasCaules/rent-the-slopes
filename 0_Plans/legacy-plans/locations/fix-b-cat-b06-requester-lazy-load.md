# fix — B-CAT-B-06: Implicit lazy load of `Location.requester` in `approve`/`reject`

**Tipo:** Bug Fix  
**Severidad:** BAJA  
**Archivos tocados:** 4 (DAO interface, DAO impl, service, test)  
**Estado:** RESUELTO

---

## Problema

`LocationServiceImpl.approve()` y `reject()` cargan la location con `locationDao.findById(locationId)`
(`em.find(Location.class, id)`) y luego acceden a `location.getRequester()` para enviar el mail de notificación.

Como `requester` es `@ManyToOne(fetch = LAZY)`, ese acceso dispara un segundo `SELECT` implícito —
el clásico lazy-load N+1 de Hibernate fuera del `find` inicial.

No es crítico porque `approve`/`reject` son operaciones one-off por parte del admin, pero es el
anti-patrón explícitamente listado en `docs/correcciones-cohorte.md` §4.1 ("`.size()` o acceso lazy
fuera de sesión") y sería penalizable en TP2 si el corrector lo ve.

```java
// LocationServiceImpl.approve():65
final Location location = locationDao.findById(locationId)         // SELECT location — requester NOT fetched
        .orElseThrow(...);
...
final User requester = location.getRequester();                    // SELECT user — lazy load!
if (requester != null) { emailService.sendLocationApproved(...); }
```

---

## Fix

### Paso 1 — Agregar `findByIdWithRequester` a `LocationDao`

**Archivo:** `persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/LocationDao.java`

```java
/** Returns the location by id with its requester eagerly loaded via JOIN FETCH.
 *  Use in approve/reject flows that need location.getRequester() to send notifications. */
Optional<Location> findByIdWithRequester(Long id);
```

### Paso 2 — Implementar en `LocationJpaDao`

**Archivo:** `persistence/src/main/java/ar/edu/itba/paw/persistence/LocationJpaDao.java`

```java
@Override
public Optional<Location> findByIdWithRequester(final Long id) {
    return em.createQuery(
                    "FROM Location l LEFT JOIN FETCH l.requester WHERE l.id = :id",
                    Location.class)
            .setParameter("id", id)
            .getResultList()
            .stream().findFirst();
}
```

`LEFT JOIN FETCH` (no `INNER`): las locations creadas por admin tienen `requester = NULL`; un
`INNER JOIN FETCH` devolvería vacío para ellas, rompiendo el guard `if (requester != null)`.

### Paso 3 — Usar el nuevo método en `LocationServiceImpl`

**Archivo:** `services/src/main/java/ar/edu/itba/paw/services/LocationServiceImpl.java`

En `approve()` (línea 65) y `reject()` (línea 89), reemplazar:

```java
final Location location = locationDao.findById(locationId)
        .orElseThrow(() -> new ResourceNotFoundException("Location not found: " + locationId));
```

por:

```java
final Location location = locationDao.findByIdWithRequester(locationId)
        .orElseThrow(() -> new ResourceNotFoundException("Location not found: " + locationId));
```

### Paso 4 — Tests en `LocationJpaDaoTest`

**Archivo:** `persistence/src/test/java/ar/edu/itba/paw/persistence/LocationJpaDaoTest.java`

Agregar sección `findByIdWithRequester` con 2 tests:

```java
// ---------------------------------------------------------------------
// findByIdWithRequester
// ---------------------------------------------------------------------

@Test
public void testFindByIdWithRequesterWhenExistsReturnsLocationWithRequesterLoaded() {
    // 1. Arrange — populator location id=5 (Cerro Catedral, PENDING, requester_id=2)
    final Long locationId = POPULATOR_PENDING_ID;

    // 2. Exercise
    final Optional<Location> result = locationDao.findByIdWithRequester(locationId);

    // 3. Assert
    Assertions.assertTrue(result.isPresent());
    Assertions.assertEquals(locationId, result.get().getId());
    Assertions.assertNotNull(result.get().getRequester());
    Assertions.assertEquals(POPULATOR_REQUESTER_ID, result.get().getRequester().getId());
}

@Test
public void testFindByIdWithRequesterWhenNotExistsReturnsEmpty() {
    // 1. Arrange
    final Long locationId = NON_EXISTENT_LOCATION_ID;

    // 2. Exercise
    final Optional<Location> result = locationDao.findByIdWithRequester(locationId);

    // 3. Assert
    Assertions.assertFalse(result.isPresent());
}
```

---

## Archivos modificados

| Archivo | Cambio |
|---|---|
| `persistence-contracts/.../LocationDao.java` | + `findByIdWithRequester(Long id)` |
| `persistence/.../LocationJpaDao.java` | + implementación con `LEFT JOIN FETCH` |
| `services/.../LocationServiceImpl.java` | `approve` + `reject`: `findById` → `findByIdWithRequester` |
| `persistence/test/.../LocationJpaDaoTest.java` | + 2 tests bajo sección `findByIdWithRequester` |

---

## Lo que NO cambia

- `Location.requester` permanece `FetchType.LAZY` — es la convención correcta del proyecto.
- `findById` en `LocationDao` permanece intacto; otros callers que no necesitan `requester` lo siguen usando.
- No hay migración de schema — es solo cambio de query.
- No hay tests de servicio nuevos: `approve`/`reject` en el service ya tienen cobertura; el cambio
  es en qué método del DAO se llama, no en la lógica de negocio, y la regla del proyecto prohíbe
  `Mockito.verify` para testear eso.
