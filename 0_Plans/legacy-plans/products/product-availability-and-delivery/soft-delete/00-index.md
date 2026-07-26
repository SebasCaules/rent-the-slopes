# Soft delete de delivery spots — Índice maestro

> **Feature/Refactor** sobre la feature de delivery spots ya implementada (sub-planes 01–05 del padre).
> Reemplaza el **borrado físico** de delivery spots por **soft delete** (columna `active`, estrategia *insertar-siempre*), garantiza **no dos locations activas iguales por producto** (en el **validador del form**, no en la BD), y **alinea** la tabla al patrón del proyecto (DAO dedicado + `@Transient` hidratado por servicio, en vez del `@OneToMany` cascade actual).
>
> Este índice concentra el **contexto de diseño compartido**; cada sub-plan es implementable y referencia este doc.

---

## Sub-planes (orden de implementación)

| # | Archivo | Qué cubre | ¿Seguro aislado? |
|---|---------|-----------|------------------|
| 1 | [01-schema-active-column.md](01-schema-active-column.md) | Migración V42: columna `active BOOLEAN NOT NULL DEFAULT TRUE`. Paridad `schema.sql`. Populator explícito. **Sin** ninguna constraint nueva | ✅ Aditivo, tests verdes |
| 2 | [02-model.md](02-model.md) | `ProductDeliverySpot` (+`active`, `isActive/deactivate`). `Product`: `@OneToMany` → `@Transient`, quitar `orphanRemoval`/`replaceDeliverySpots` | ⚠️ Debe aterrizar junto con 03+04 |
| 3 | [03-persistence-dao.md](03-persistence-dao.md) | `ProductDeliverySpotDao` + `ProductDeliverySpotJpaDao` (`findActiveByProductId`, `create`, `deactivate`) + fixtures + tests de persistencia. **Sin migración nueva, sin UNIQUE** | ⚠️ Con 02+04 |
| 4 | [04-service.md](04-service.md) | `ProductDeliverySpotService` + impl (reconcile estrategia *insertar-siempre*: diff agregadas→INSERT / quitadas→inactiva). Integración en `ProductServiceImpl` (create/update/hidratación read). Tests Mockito | ⚠️ Con 02+03 |
| 5 | [05-form-validation.md](05-form-validation.md) | Validador `@UniqueDeliverySpots` + contrato `HasDeliverySpots` + i18n. **Única** garantía de no-duplicados-activos | ✅ Aditivo |
| 6 | [06-controller-views.md](06-controller-views.md) | Verificar wiring (prefill/detalle ya consumen `getDeliverySpots()`); render del error del validador | ✅ Verificación |

> **Nota de secuenciado:** los sub-planes 2–4 están **acoplados** (el cambio de modelo rompe los writes hasta que el DAO+servicio están en su lugar). Se implementan y mergean juntos. 1 y 5 son aditivos e independientes. No hay migración de constraint (con *insertar-siempre* la tabla tiene filas `(product_id, description)` repetidas, así que ninguna `UNIQUE` es posible — ver decisión abajo).

---

## Objetivo

Al editar un producto:

- El vendedor **quita** una location → la fila activa **no se borra**: `UPDATE active = false`.
- El vendedor **agrega** una location → **`INSERT` fila nueva** `active = true` (aunque esa descripción ya haya existido antes como inactiva — no se reactiva).
- Detalle y prefill muestran **solo** `active = true`.

---

## Decisión: `id` subrogado vs PK compuesta `(product_id, description)`

- **Se mantiene `id` subrogado** (no PK compuesta). Con la estrategia *insertar-siempre* (abajo) la tabla tiene filas `(product_id, description)` **repetidas** (una activa + históricas inactivas), así que una PK compuesta `(product_id, description)` es **directamente imposible** — el `id` subrogado es **obligatorio**, no solo preferible:
  1. **Soft delete + repetidos**: una descripción que vuelve es una fila nueva; coexisten varias con el mismo `(product_id, description)`. Una PK compuesta colisionaría.
  2. **FKs/joins más simples** a un `BIGINT` que a `(BIGINT, VARCHAR(200))`.
  3. **Identidad estable**: el texto es editable; el `id` no.
- La regla "no dos locations **activas** iguales" **no depende de la PK** — se garantiza en el **validador del form** (ver abajo).

## Decisión: unicidad + soft delete → estrategia INSERTAR-SIEMPRE (unicidad en el form, sin `UNIQUE` en BD)

- Estrategia **insertar-siempre**: agregar una location = `INSERT active=true`; quitarla = `UPDATE active=false` sobre la fila activa. **No se reactiva ni se mira** ninguna fila inactiva. Una location que vuelve es una **fila nueva**; la vieja queda inactiva (histórica).
- **Quién garantiza "no dos activas iguales": el validador del form** (`@UniqueDeliverySpots`, sub-plan 5). Clave: el form envía la **lista completa** de spots deseados (las activas precargadas + las nuevas), y esa lista **es** el nuevo conjunto de activas. Deduplicarla en el validador ⇒ no puede haber dos activas iguales. El servicio **confía** en el form (regla del proyecto: los services no re-validan).
- **Sin constraint `UNIQUE` en la BD**: como hay filas `(product_id, description)` repetidas, una `UNIQUE` total es imposible; y una `UNIQUE ... WHERE active` (parcial) **no es portable a HSQLDB** (rompe la paridad `docs/testing.md`). Por eso la unicidad vive **solo a nivel app**.
- Trade-off aceptado: el costo de escritura es igual que reactivar (ambas cargan las ≤8 activas del producto para el diff — no hay full scan), pero la lógica es más simple (sin rama de reactivar, sin mirar inactivas). A cambio: sin garantía a nivel BD y el historial de inactivas crece (inofensivo — no se consulta).

### Algoritmo de reconcile (en el servicio — sub-plan 4)

```
currentActives = spotDao.findActiveByProductId(productId)   // ≤8 filas (índice product_id)
desiredN       = normalize(desired)                         // trim, drop blanks; ya viene sin duplicados (validador)
currentDescs   = { s.getDescription() : s in currentActives }

// 1) Quitadas: activas que ya no están en la lista deseada → soft delete
for spot in currentActives where !desiredN.contains(spot.getDescription()):
    spotDao.setActive(spot.getId(), false)

// 2) Agregadas: deseadas que no están activas → INSERT nueva fila activa
for desc in desiredN where !currentDescs.contains(desc):
    spotDao.create(productId, desc)        // active=true
// (una deseada que ya está activa: no-op)

return spotDao.findActiveByProductId(productId)
```

`normalize`: `trim()`, descartar blancos. El dedupe (incl. *case-insensitive* para UX) ya lo hizo el validador del form (sub-plan 5), así que el servicio no re-valida duplicados.

---

## Por qué DAO dedicado (no cascade)

Hoy `product_delivery_spots` es la **única** tabla hija escrita por cascade `@OneToMany`; el resto (`images`, `blocks`, favoritos) tiene **DAO propio** + `@Transient` hidratado por servicio (imágenes: `productImageService.findByProductId(...)` → `Product.setImages(...)`). El cambio alinea los spots con ese patrón: **único writer** (regla cátedra "cada tabla un DAO"), lógica de reconcile en el **servicio**, y **tests de persistencia limpios** del soft delete.

---

## Riesgos / decisiones abiertas

- **Unicidad solo a nivel app:** no hay `UNIQUE` en la BD; la garantía vive en el validador del form. Una doble-submit concurrente del mismo provider podría, en teoría, insertar dos activas iguales — escenario despreciable (un provider editando su propio producto). Si se quisiera red de seguridad en BD haría falta `UNIQUE ... WHERE active` parcial (no portable a HSQLDB).
- **Crecimiento del historial:** cada ciclo quitar+volver-a-agregar una location suma una fila inactiva. Ilimitado en teoría, pero el historial no se consulta. Si molesta, un job de limpieza podría purgar inactivas viejas (no planeado).
- **Case sensitivity:** el validador deduplica case-insensitive (UX). El `INSERT` guarda el texto tal cual lo tipeó el usuario (trim).
- **Historial auditable:** ver/restaurar borradas desde la UI requeriría endpoint+vista+tests (hoy: solo mecanismo interno).
