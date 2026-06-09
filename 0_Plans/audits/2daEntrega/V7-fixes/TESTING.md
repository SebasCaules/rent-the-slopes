# TESTING — Fixes auditoría H-xx (Tiers 0–3, hallazgos sin asignar)

> Documento acumulativo: una sección por bloque, agregada al cerrar cada uno.
> Cada fix lista **cómo probarlo** (manual y/o automático). Comandos siempre desde la raíz del repo.
> Análisis frontend siempre contra `localhost:8080` (nunca pawserver).

**Bloques cubiertos hasta ahora:** B

---

## Hallazgos refutados / ya cerrados (sin cambio de código)

Verificados contra el código actual el 2026-06-09. No aparecen en ningún commit.

| Finding | Veredicto | Evidencia |
|---|---|---|
| H-10 (`RentJpaDao` concatena SQL por string) | **Ya arreglado** | `RentJpaDao.getRentsAsRenter` normaliza el filtro con `EnumSet.allOf` y bindea `:userId`/`:statuses` como named params en JPQL y native; `updateStatus` es JPQL parametrizado. No queda concatenación condicional. |
| H-86 (`BlockJpaDaoTest` sin tests de `findManualByProduct`/`deleteBlock`) | **Ya arreglado** | Los 4 tests existen (`testFindManualByProductWhen*`, `testDeleteBlockWhen*`) — hoy adaptados a la firma nueva del Bloque B. |
| H-27 (price-sort según date-range duplicado controller/service) | **Ya arreglado** | SSOT en `ProductServiceImpl.effectiveCatalogOrderBy(requested, hasDateRange)`; `CatalogController` solo consume el resultado. |
| H-39 (`cancelRent` exige APPROVED, renter atrapado en PENDING) | **Ya arreglado** | `RentServiceImpl.cancelRent` acepta `PENDING` y `APPROVED` (`if (from != APPROVED && from != PENDING) throw`); la UI muestra el botón cancelar en PENDING (`rent-action-panel.tag:315` — "renter can cancel while waiting"). |
| H-69 (`mockPickupSpots()` con `Mockito.lenient()`) | **Descartado (falso positivo)** | `docs/testing.md` § "Strict stubs and lenient()" sanciona exactamente este uso: stub compartido necesario en algunos tests y no en todos. El helper es opt-in por test y lleva comentario explicativo. |

---

## Bloque B — `Fix: H-03` (BlockJpaDao cross-aggregate)

### Qué cambió

`BlockJpaDao` leía la tabla `rents` (agregado de `RentDao`) en 3 queries — violación de "una tabla = un DAO" (`docs/guidelines.md`). Ahora:

- `RentDao`/`RentJpaDao` ganan `findBlocksByProductAndStatuses(productId, statuses)` y `findRentedBlockIdsByProduct(productId)` (DISTINCT + ORDER BY) — las queries sobre `rents` viven en su DAO.
- `BlockDao`/`BlockJpaDao`: se elimina `getBlocksByProduct`; `findPauseBlocksByProduct` y `findManualByProduct` reciben `Collection<Long> rentedBlockIds` como lista de exclusión (queries puras sobre `blocks`).
- `BlockServiceImpl` orquesta: pide los IDs rentados a `RentService` (ya estaba inyectado `@Lazy`, no se agregó ciclo nuevo) y se los pasa a `BlockDao`. Constante `ACTIVE_RENT_STATUSES` (PENDING/APPROVED/PAYMENT_PENDING/PAYMENT_ACCEPTED).
- **La interfaz pública `BlockService` no cambió** — `PausesController` y `ProductAvailabilityController` intactos.

### Archivos tocados

- `persistence-contracts/.../RentDao.java` (+2 métodos)
- `persistence/.../RentJpaDao.java` (+2 impls)
- `service-contracts/.../RentService.java` (+2 métodos)
- `services/.../RentServiceImpl.java` (+2 passthroughs)
- `persistence-contracts/.../BlockDao.java` (firma nueva, −1 método)
- `persistence/.../BlockJpaDao.java` (reescrito sin tocar `rents`)
- `services/.../BlockServiceImpl.java` (orquestación)
- `persistence/src/test/.../BlockJpaDaoTest.java` (11 tests movidos afuera, 4 adaptados)
- `persistence/src/test/.../RentJpaDaoTest.java` (+13 tests)
- `services/src/test/.../BlockServiceImplTest.java` (stubs adaptados)

### Tests automáticos

```bash
mvn test -pl persistence -Dtest='BlockJpaDaoTest,RentJpaDaoTest'
mvn test -pl services -Dtest=BlockServiceImplTest
```

- `RentJpaDaoTest`: 11 tests `testFindBlocksByProductAndStatusesWhen*` (uno por status del populator) + 2 `testFindRentedBlockIdsByProductWhen*`.
- `BlockJpaDaoTest`: pause/manual ahora pasan la lista de exclusión explícita (`[]` para producto 23; `[1,16,17,18]` para producto 1).

### Prueba manual (localhost)

1. Abrir el detalle de un producto con reservas activas → el calendario debe seguir mostrando **bloqueadas** las fechas de reservas PENDING/APPROVED/PAYMENT_PENDING/PAYMENT_ACCEPTED y las pausas manuales (endpoint de detalle usa `getBlockedDateRanges`).
2. Como provider, ir a **gestionar pausas** de un producto (`/products/{id}/pauses`): las pausas manuales se listan igual que antes y se pueden crear/borrar.
3. Crear una pausa manual que pise una reserva activa → debe rechazar con conflicto (esa regla ya pasaba por `RentService.hasConflictingRent` y no cambió).
4. Verificación de regresión: una reserva CANCELLED/REJECTED **no** bloquea el calendario (igual que antes).
