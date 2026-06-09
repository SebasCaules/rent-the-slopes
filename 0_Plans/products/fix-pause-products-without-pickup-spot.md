# Plan — Estado `PAUSED_NO_PICKUP_SPOT`: pausar publicaciones sin punto de retiro y reactivarlas al configurar uno

> Tipo: **Feature / Bug Fix** · Tópico: `products/`
> Estado: **propuesto** (rediseñado 2026-06-08 — reemplaza el enfoque anterior de reusar `PAUSED` sin columna).

## Contexto

Una publicación es alquilable solo si ofrece **≥1 spot activo** (`ProductPickupSpot.active = true AND PickupSpot.active = true`, ver `ProductPickupSpotJpaDao.findActiveSpotsByProductId`). Publicaciones legacy previas al feature pueden estar `status = ACTIVE` ofreciendo **cero** spots (V48 sembró spots solo a proveedores con perfil completo; V49 backfilleó solo si el proveedor ya tenía uno). Aparecen en el catálogo pero **no se pueden rentar**: `RentServiceImpl.createRent` rechaza la reserva (hoy con `ConflictException` → página 409 genérica con texto equivocado).

## Idea (confirmada con el usuario)

1. **Nuevo estado de producto `PAUSED_NO_PICKUP_SPOT`** (distinto de `PAUSED`), para diferenciar "pausado automáticamente por falta de punto de retiro" de "pausado por el proveedor".
2. **Migración**: las publicaciones **`ACTIVE` sin spot activo** pasan a `PAUSED_NO_PICKUP_SPOT`. Las `PAUSED` siguen `PAUSED`. Solo se tocan las `ACTIVE`.
3. **Reactivación**: cuando el proveedor se loguea, el muro de onboarding le pide configurar su punto de retiro; al hacerlo, ese spot se backfillea en sus publicaciones y **las que están en `PAUSED_NO_PICKUP_SPOT` vuelven a `ACTIVE`**. Las `PAUSED` (pausadas por él) **siguen `PAUSED`**.

> **Email de aviso → FUERA DE ALCANCE.** La notificación al proveedor (mail "te pausamos publicaciones por falta de punto de retiro") la implementa otra persona aparte; este plan **no** incluye template, método de `EmailService`, i18n del mail ni trigger.

Por qué un estado dedicado (y no reusar `PAUSED`): necesitamos reactivar **solo** las que pausamos nosotros, sin tocar las que el proveedor pausó a mano. El estado es la marca que lo permite.

---

## Part 1 — Nuevo estado `PAUSED_NO_PICKUP_SPOT`

### Modelo
- `models/.../enums/ProductStatus.java`: agregar `PAUSED_NO_PICKUP_SPOT("paused-no-pickup-spot")`.
  - `getMessageCode()` → `enum.status.paused-no-pickup-spot` (ya deriva del slug).
  - `fromSlug` lo cubre automáticamente.
- `models/.../Product.java`: agregar helper `public boolean isPausedNoPickupSpot() { return status == ProductStatus.PAUSED_NO_PICKUP_SPOT; }`. **No** cambiar `isPaused()` (sigue siendo solo `PAUSED`) ni `isActive()`.

### Semántica / dónde NO es ACTIVE
- **Catálogo**: `ProductDao.findByCriteria` filtra `status = 'ACTIVE'` → `PAUSED_NO_PICKUP_SPOT` queda **oculto** (igual que `PAUSED`). No requiere cambio.
- **Rentabilidad**: `createRent` ya rechaza `status != ACTIVE` → un `PAUSED_NO_PICKUP_SPOT` no es alquilable. No requiere cambio.
- **Mis publicaciones**: el proveedor sí debe verlas. `parseProviderStatusFilters` / `findByProvider` excluyen solo `DELETED`, así que aparecen. Mostrarlas con su badge y un aviso (ver UI).

### UI / i18n
- Badge/estado en `my-listings` (y donde se muestre `${product.status.messageCode}`): nueva clave i18n `enum.status.paused-no-pickup-spot` (es/en/fr).
  - es: `Pausado (sin punto de retiro)` · en: `Paused (no pickup spot)` · fr: `En pause (sans point de retrait)`.
- CSS del badge: si hay `product-badge--status-<slug>`, agregar variante `product-badge--status-paused-no-pickup-spot` (puede reusar el look de `paused`).
- En la card de `my-listings`, para `PAUSED_NO_PICKUP_SPOT` mostrar un texto de ayuda ("Configurá un punto de retiro para reactivarla") y **no** ofrecer el botón "Reactivar" manual (la reactivación es automática al configurar el spot; el guard de Part 4 igual lo bloquea por las dudas).

---

## Part 2 — Migración `V56` (alterar check + pausar `ACTIVE` sin spot)

`persistence/src/main/resources/db/migration/V56__pause_products_without_pickup_spot.sql` — **estructural** (toca el CHECK), así que **hay que actualizar `schema.sql`** (paridad HSQLDB). Forward-only; no editar migraciones aplicadas.

```sql
-- 1) Permitir el nuevo estado en el CHECK (patrón de V31).
ALTER TABLE products DROP CONSTRAINT IF EXISTS chk_product_status;
ALTER TABLE products ADD CONSTRAINT chk_product_status
    CHECK (status IN ('ACTIVE', 'PAUSED', 'DELETED', 'PENDING_LOCATION', 'UNDER_REVIEW', 'PAUSED_NO_PICKUP_SPOT'));

-- 2) También permitirlo como snapshot de review (por si una de estas entra a UNDER_REVIEW).
ALTER TABLE products DROP CONSTRAINT IF EXISTS chk_status_before_review;
ALTER TABLE products ADD CONSTRAINT chk_status_before_review
    CHECK (status_before_review IS NULL OR status_before_review IN ('ACTIVE', 'PAUSED', 'PAUSED_NO_PICKUP_SPOT'));

-- 3) Pausar las ACTIVE que no ofrecen ningún spot activo (condición = findActiveSpotsByProductId).
UPDATE products p SET status = 'PAUSED_NO_PICKUP_SPOT'
WHERE p.status = 'ACTIVE'
  AND NOT EXISTS (
    SELECT 1 FROM delivery_spots_per_product dspp
    JOIN user_delivery_spots uds ON uds.id = dspp.delivery_spot_id
    WHERE dspp.product_id = p.id AND dspp.active = TRUE AND uds.active = TRUE
  );
```
- Solo se toca `ACTIVE` (las `PAUSED`/`DELETED`/`UNDER_REVIEW`/`PENDING_LOCATION` quedan). Productos nuevos/editados siempre tienen ≥1 spot por `@AtLeastOnePickupSpot`, así que solo matchean filas legacy.
- **`schema.sql`** (HSQLDB): actualizar `chk_product_status` y `chk_status_before_review` para incluir `PAUSED_NO_PICKUP_SPOT` (paridad con el CHECK migrado).

---

## Part 3 — Reactivación automática al configurar el primer punto de retiro

Flujo: email → el proveedor se loguea → el muro de onboarding (`PickupSpotOnboardingPolicy.requiresOnboarding`, que cuenta publicaciones no-DELETED, incluido el estado nuevo) lo intercepta → carga su punto de retiro en `/profile/pickup-spots/setup` → `ProductServiceImpl.createFirstPickupSpotWithBackfill` lo backfillea en todas sus publicaciones → **se reactivan** las `PAUSED_NO_PICKUP_SPOT`.

### DAO
- `ProductDao` / `ProductJpaDao`: nuevo método
  `int reactivatePickupPausedByProvider(Long providerId)` →
  `UPDATE Product p SET p.status = ACTIVE WHERE p.provider.id = :pid AND p.status = PAUSED_NO_PICKUP_SPOT`.
  (No toca `PAUSED`.)

### Service
- `ProductServiceImpl.createFirstPickupSpotWithBackfill` (`:758-772`): después del loop de `syncOfferedSpots`, llamar `productDao.reactivatePickupPausedByProvider(userId)` y loguear cuántas se reactivaron. Queda dentro de la misma `@Transactional`.
  - Solo las `PAUSED_NO_PICKUP_SPOT` → `ACTIVE`; las `PAUSED` (pausa manual) intactas.
  - Ya tiene el spot backfilleado en el momento de reactivar, así que ninguna queda `ACTIVE` sin spot.

> Nota: todas las publicaciones en `PAUSED_NO_PICKUP_SPOT` pertenecen a proveedores **sin** spot en su catálogo (si tuvieran uno, V49 lo habría backfilleado y no habrían quedado sin spot). Por eso el único camino de recuperación es el muro de onboarding → `createFirstPickupSpotWithBackfill`, que es exactamente el hook.

---

## Part 4 — Guards + mensaje 409 (defensa en profundidad)

Con el estado nuevo, el renter ya **no llega** a una publicación sin spot (queda oculta y `createRent` la rechaza por `status != ACTIVE`). Igual mantenemos los guards y un 409 claro por si se llega por un POST directo o por reactivación manual.

### Excepción dedicada
- `service-contracts/.../exceptions/MissingPickupSpotException extends ConflictException` (subclase → 409 por defecto, espeja `DuplicatePickupSpotException`).

### Sitios que la lanzan
- `RentServiceImpl.createRent` (`:130-132`): el guard "sin spot activo" pasa de `ConflictException` → `MissingPickupSpotException` (mantener el `LOGGER.warn`).
- `ProductServiceImpl.updateStatus` (resume manual): antes de `productDao.updateStatus(...)`, si `status == ACTIVE && productPickupSpotService.findOfferedByProductId(productId).isEmpty()` → `MissingPickupSpotException` (`ProductPickupSpotService` ya está inyectado). Cubre el caso de reactivar a mano una publicación todavía sin spot. Solo en el path del proveedor; `adminForceResume` queda sin guard (override de admin).

### 409 view + i18n
- `GlobalExceptionHandler`: handler específico para `MissingPickupSpotException` (Spring elige el más específico) que renderiza `error/409` con flag `pickupSpotConflict=true`. `handleConflict` sigue devolviendo el 409 genérico.
- `error/409.jsp`: `<c:choose>` sobre `${pickupSpotConflict}` → claves `error.409.pickupSpot.*` vs `error.409.*`.
- i18n: **neutralizar** las genéricas (hoy dicen "¡Operación ya realizada!", mentira para ~39 escenarios) y **agregar** las `error.409.pickupSpot.*` (es/en/fr). Texto audiencia-neutro ("Esta publicación no tiene un punto de retiro configurado; no puede reservarse ni reactivarse hasta que tenga uno").

---

## Tests

- **Persistencia (`ProductJpaDaoTest`)**: `reactivatePickupPausedByProvider` — positivo (un `PAUSED_NO_PICKUP_SPOT` del proveedor pasa a `ACTIVE`; un `PAUSED` del mismo proveedor sigue `PAUSED`; assert con `JdbcTestUtils.countRowsInTableWhere`) y negativo (proveedor sin filas → 0). Requiere fixtures en `populator.sql`: agregar (a) un producto `PAUSED_NO_PICKUP_SPOT` y (b) confirmar uno `PAUSED`, para un proveedor conocido. Actualizar `schema.sql` ya cubre el CHECK.
- **Servicios (`ProductServiceImplTest`)**:
  - `createFirstPickupSpotWithBackfill` reactiva (stub `productDao.reactivatePickupPausedByProvider`, assert sobre el comportamiento observable — sin `verify`).
  - `updateStatus` resume sin spot → `MissingPickupSpotException`; con spot → ok (stub `findOfferedByProductId`). Actualizar tests existentes de `updateStatus`→ACTIVE para stubear `findOfferedByProductId` (STRICT_STUBS).
- `mvn clean package` verde.

## Verificación

1. Compilar/test (`-pl services`, `-pl persistence`).
2. App local: armar una publicación `ACTIVE` sin spot activo, correr V56 → queda `PAUSED_NO_PICKUP_SPOT` y desaparece del catálogo; sigue visible en *Mis publicaciones* con su badge.
3. Loguearse como ese proveedor → muro de onboarding → cargar punto de retiro → la publicación vuelve a `ACTIVE` y reaparece en el catálogo; una `PAUSED` que tuviera sigue `PAUSED`.
4. Intentar rentar por POST directo una `PAUSED_NO_PICKUP_SPOT` → 409; intentar reactivarla a mano sin spot → 409 dedicado ("Falta un punto de retiro"); otro conflicto cualquiera → 409 neutro.

## Housekeeping
- Registrar en `0_Plans/CATALOG.md` (sección `products/`).
- 3 locales (es/en/fr) obligatorios para toda clave nueva.
- Paridad `schema.sql` ↔ migración (es el único cambio estructural del plan).
