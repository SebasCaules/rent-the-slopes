# Fix — "no reservations in 30+ days" misfires for brand-new publications

> **Tipo:** Bug Fix · **Tópico:** `products/` · **JIRA origen del feature:** PAW20-218 (Feature E, `0_Plans/sprint-6/E-provider-product-management.md`).
> **Estado:** Plan con opciones — el usuario elige. **No** se toca código en este documento.
>
> Leído antes de redactar: `docs/guidelines.md` (Implementation Plans + Data Access), `docs/domain-and-layering.md` (la regla de negocio vive en el SERVICE; el filtro temporal vive en el DAO/SQL; cero lógica en controller/JSP), `docs/pagination-and-search.md`, `docs/testing.md`.

---

## 1. Root cause

La alerta "sin reservas en los últimos 30 días" (badge + banner en `/my-listings`) se computa así:

- **Controller** `webapp/.../controller/MyListingsController.java:78-82` — toma los productos ACTIVE de la página actual y le pide al service `rentService.findStaleProductIds(activeIdsOnPage)`.
- **Service** `services/.../RentServiceImpl.java:871-882` (`findStaleProductIds`):
  ```java
  final LocalDate since = LocalDate.now().minusDays(STALE_PRODUCT_DAYS); // STALE_PRODUCT_DAYS = 30 (línea 856)
  final Set<Long> withRecent = rentDao.findProductIdsWithRecentRents(productIds, since);
  // stale = todos los productIds que NO están en withRecent
  ```
- **DAO** `persistence/.../RentJpaDao.java:463-477` (`findProductIdsWithRecentRents`):
  ```sql
  SELECT DISTINCT r.product.id FROM Rent r
   WHERE r.product.id IN :productIds
     AND r.status NOT IN (CANCELLED, PAYMENT_CANCELLED)
     AND r.block.blockFrom >= :since
  ```

**Por qué falla para una publicación nueva:** la condición de "stale" es puramente la **ausencia** de una rent reciente (`producto ∉ withRecent`). No considera en absoluto **hace cuánto se publicó el producto**. Un producto recién creado hoy nunca tuvo una rent → no aparece en `withRecent` → se marca stale de inmediato. La regla correcta es: *un producto solo puede ser "stale por 30 días de inactividad" si **lleva publicado más de 30 días***; una publicación más nueva que 30 días todavía no tuvo la oportunidad de acumular 30 días de inactividad.

**Resumen de la condición actual vs. la correcta:**

| | Condición actual | Condición correcta |
|---|---|---|
| Stale si... | `NOT (tiene rent no-cancelada con block_from ≥ hoy−30d)` | `publicado hace > 30 días` **AND** `NOT (tiene rent no-cancelada reciente)` |

El bug es la **ausencia del guard de antigüedad de la publicación**. Es una regla de negocio → el guard pertenece al **service**; cuando dependa de una fecha en la BD, el filtro temporal pertenece al **DAO/SQL**.

---

## 2. ¿Dónde vive la fecha de publicación? — **HOY NO EXISTE**

Esto es lo que condiciona las opciones, así que se llama explícitamente:

- **La entidad `Product` NO tiene ningún timestamp de creación/publicación.** Verificado en `models/.../Product.java:30-120`: campos `id`, `provider`, `title`, `description`, `location`, `condition`, `size`, `brand`, `gender`, `category`, `status`, `statusBeforeReview`, `availabilityFrom/To`, `@Transient` (deliverySpots/images/prices), y dos `@Formula` derivados (`rating`, `ratingCount`). **No hay `createdAt` / `publishedAt`.**
- **La tabla `products` tampoco lo tiene.** Verificado en `persistence/src/test/resources/schema.sql:63-105` (y por paridad, en las migraciones Flyway): columnas `id, provider_id, title, description, location_id, condition, size, brand, gender, category, status, status_before_review, availability_from, availability_to`. **Ninguna columna temporal.**
- **`blocks`** (`schema.sql:107-114`) tiene `block_from` / `block_to` (fechas del alquiler), pero un bloqueo solo existe cuando hay actividad de reserva — no sirve como "fecha de publicación" (un producto sin reservas no tiene blocks).
- **`prices`** (`schema.sql:116-128`) **SÍ tiene una dimensión temporal aprovechable:**
  - `price_from DATE NOT NULL` — la fecha *elegida por el provider* desde la que rige el precio. **No** es la fecha de publicación (es backdateable: el populator usa `'2020-01-01'`; el provider puede poner cualquier fecha).
  - `inserted_at TIMESTAMP NOT NULL DEFAULT NOW()` — el **timestamp real de inserción de la fila de precio**. Mapeado en `Price` como `Instant insertedAt` con `insertable = false, updatable = false` (`Price.java:57-58`) → lo pone la BD, no el código.

**Dato clave para la opción del proxy:** al publicar, `ProductServiceImpl.createProduct` (línea 245) crea la fila de precio default con `priceService.createPrice(..., LocalDate.now(), null)`, y `PriceJpaDao.createPrice` (líneas 27-30) **solo hace `em.persist`, nunca borra** filas de precio (patrón insertar-siempre, confirmado: no hay `delete`/`remove` en `PriceJpaDao`). Por lo tanto **el `MIN(inserted_at)` entre todas las filas de precio de un producto = el instante en que se publicó el producto**, y es estable (la fila default original nunca se elimina, solo se supersede con nuevas filas en ediciones).

> ⚠️ **Trampa:** NO usar `price_from` del precio default como proxy de publicación — es backdateable por el provider y, además, `ProductServiceImpl.updateProduct` (línea 294) **re-crea el precio default con `price_from = LocalDate.now()`** cuando el provider cambia el precio. Es decir, el `price_from` "más nuevo" se mueve con cada edición. El que es estable es `MIN(inserted_at)`, no `price_from`.

---

## 3. Consumidores del flag (todos los call sites)

Para que el plan cubra todo:

1. **Service:** `RentServiceImpl.findStaleProductIds(Collection<Long>)` (`services/.../RentServiceImpl.java:871`), contrato en `service-contracts/.../RentService.java:142-146`.
2. **DAO:** `RentJpaDao.findProductIdsWithRecentRents(...)` (`persistence/.../RentJpaDao.java:463`), contrato en `persistence-contracts/.../RentDao.java:106-108`.
3. **Controller:** `MyListingsController.myListings(...)` (`webapp/.../controller/MyListingsController.java:78-99`) — calcula `activeIdsOnPage`, llama al service, expone `staleProductIds` (Set) y `staleCount` (long) al modelo.
4. **JSP:** `webapp/.../WEB-INF/views/my-listings/products.jsp`:
   - banner: líneas 96-99 (`myListings.stale.banner.title` con `${staleCount}`, `myListings.stale.banner.text`).
   - badge por card: líneas 205-221 (`${staleProductIds.contains(publication.id)}` → bloque `.my-listings-stale-alert`).

**El único punto que decide "stale o no" es `findStaleProductIds` en el service.** Si el guard de antigüedad se mete ahí (o en el DAO que alimenta a ese service), todos los consumidores quedan corregidos sin tocar controller ni JSP. Eso es deseable y respeta las capas.

---

## 4. Cómo el proyecto calcula "now" / dónde vive la comparación

- El service ya usa `LocalDate.now()` para el umbral (`RentServiceImpl.java:875`) y todo `ProductServiceImpl` usa `LocalDate.now()` como referencia de "hoy" (líneas 95, 167, 245, 294, 657, etc.). **Convención del proyecto: `LocalDate.now()` en el service como fecha de referencia.**
- La comparación temporal del flag **hoy vive en SQL/JPQL** (`r.block.blockFrom >= :since` en el DAO). El service calcula el `since` y el DAO aplica el filtro. El fix debe respetar este reparto: **el número 30 y el cómputo de fechas van en el service; cualquier filtro `> 30 días` contra una columna va en el DAO/SQL.**

---

## 5. Opciones de implementación

Las opciones se ordenan de menor a mayor costo/riesgo. **A** y **B** NO requieren columna nueva (derivan la antigüedad de datos existentes). **C** y **D** introducen una columna de fecha de publicación (más correcto a largo plazo, pero con migración).

---

### Opción A — Guard por antigüedad derivada de `MIN(prices.inserted_at)`, en el SERVICE, con una query nueva en el `PriceDao` *(RECOMENDADA — sin migración)*

**Enfoque.** Agregar el guard "publicado hace > 30 días" en `findStaleProductIds`, sourcing la fecha de publicación del `MIN(inserted_at)` de las filas de precio del producto (que = instante de publicación, ver §2). El service:
1. calcula `cutoff = LocalDate.now().minusDays(STALE_PRODUCT_DAYS)` (ya existe como `since`),
2. le pide al **PriceService** (dueño de `prices`) el set de productos cuya publicación es **anterior** al cutoff (`publishedBefore`),
3. interseca: `stale = publishedBefore  ∧  ¬withRecent`.

```text
stale(p) = (publishedDate(p) < hoy − 30d)  AND  (p ∉ withRecent)
```

**Capas / archivos tocados:**
- `persistence-contracts/.../PriceDao.java` — nuevo método read, p.ej. `Set<Long> findProductIdsPublishedBefore(Collection<Long> productIds, LocalDate cutoff)` (semántica: `MIN(inserted_at) < cutoff`). *(El filtro temporal vive en el DAO/SQL — correcto.)*
- `persistence/.../PriceJpaDao.java` — impl JPQL/agregada: `SELECT p.product.id FROM Price p WHERE p.product.id IN :ids GROUP BY p.product.id HAVING MIN(p.insertedAt) < :cutoff`. Comparar `Instant` vs el `cutoff` (convertir `LocalDate` a `Instant` al inicio del día con un zona/`atStartOfDay` consistente; decidir UTC vs zona del sistema y comentarlo).
- `service-contracts/.../PriceService.java` + `services/.../PriceServiceImpl.java` — exponer un método delegante read (`@Transactional(readOnly = true)`) que envuelve al DAO. *(ProductService/RentService no inyectan `PriceDao` directo; van por `PriceService`, dueño de `prices` — `docs/domain-and-layering.md`.)*
- `services/.../RentServiceImpl.java` (`findStaleProductIds`) — inyectar `PriceService` (verificar que no introduce ciclo de beans Rent↔Price; hoy `RentServiceImpl` no parece depender de `PriceService`, a confirmar) y aplicar la intersección. **El `30` sigue siendo `STALE_PRODUCT_DAYS` en el service.**
  - *Alternativa de ubicación:* en vez de meterlo en `RentServiceImpl`, mover `findStaleProductIds` a `ProductService` (que ya conoce `PriceService`) y que internamente consulte a `RentService` por `withRecent`. Esto evita inyectar `PriceService` en `RentServiceImpl`. Trade-off: cambia el contrato que consume el controller (de `rentService` a `productService`) — más superficie de cambio pero capas más limpias (la "stale-ness de un producto" es naturalmente de `ProductService`). **Sub-decisión a elegir.**
- **Controller / JSP:** sin cambios (el flag sigue saliendo del mismo punto).

**Migración:** ❌ ninguna. Sin schema, sin Flyway, sin populator nuevo para columnas.

**Pros:**
- Cero migración, cero columna nueva, cero riesgo de paridad schema.
- Usa un timestamp **real y estable** (`MIN(inserted_at)`) que el dominio garantiza presente (invariante: todo producto tiene ≥1 precio — `docs/domain-and-layering.md`).
- Filtro en SQL (sin N+1), regla de negocio (`30`) en el service. Respeta capas.

**Contras / riesgo:**
- Acopla "fecha de publicación" a un detalle del dominio de precios (`inserted_at`). Es semánticamente un proxy, no una fecha de publicación de primera clase. Si en el futuro se permitiera publicar sin precio (hoy imposible por invariante), se rompería — pero ese estado es imposible por diseño.
- Requiere convertir `Instant` ↔ `LocalDate` con una zona horaria elegida y comentada (riesgo de off-by-one en el borde exacto del día). **Bajo**, mitigable comparando `MIN(inserted_at) < cutoffInstant`.
- Toca 5 archivos (contrato+impl de Price, contrato+impl de service, RentServiceImpl). Riesgo de ciclo de beans si se inyecta `PriceService` en `RentServiceImpl` — verificar.

**Test impact:** ver §6 (DAO test nuevo para `findProductIdsPublishedBefore`; service tests nuevos para el guard).

---

### Opción B — Guard en el SERVICE derivando la antigüedad de `MIN(prices.price_from)` *(sin migración, pero más frágil — NO recomendada)*

**Enfoque.** Igual que A pero usando `MIN(price_from)` en lugar de `MIN(inserted_at)`.

**Por qué es inferior a A (documentado para descartarla explícitamente):**
- `price_from` es **elegido por el provider** y backdateable (el populator usa `'2020-01-01'`). Un provider podría publicar hoy con `price_from = '2020-01-01'` y el producto se marcaría stale al instante → reintroduce el mismo bug.
- `ProductServiceImpl.updateProduct:294` re-crea el default con `price_from = now()` al cambiar el precio, así que el `MIN(price_from)` no representa la publicación de forma confiable.

**Migración:** ❌ ninguna. **Pros:** ninguno sobre A. **Contras:** no resuelve el bug de forma robusta. **Riesgo:** alto (falso negativo/positivo según lo que el provider haya puesto en `price_from`). **Descartada**, listada solo para que la decisión sea informada.

---

### Opción C — Agregar columna `created_at` a `products` (fuente de verdad de primera clase) + guard en el SERVICE *(la más correcta a largo plazo — requiere migración)*

**Enfoque.** Introducir un timestamp de creación de primera clase en `products` y usarlo como antigüedad de publicación.

**Capas / archivos tocados:**
- **Migración** `persistence/src/main/resources/db/migration/V43__add_products_created_at.sql` — `ALTER TABLE products ADD COLUMN created_at TIMESTAMP NOT NULL DEFAULT NOW();` (la próxima versión libre es **V43**; la última es V42). El `DEFAULT NOW()` backfillea las filas existentes con el momento de la migración (aceptable: productos viejos quedan con antigüedad = fecha de deploy; alternativamente backfillear con `MIN(prices.inserted_at)` en la misma migración para precisión histórica — sub-decisión).
- **Paridad HSQLDB** `persistence/src/test/resources/schema.sql` — misma columna en `CREATE TABLE products` (`TIMESTAMP NOT NULL DEFAULT NOW()`).
- **Populator** `persistence/src/test/resources/populator.sql` — agregar `created_at` a los ~30+ INSERTs de `products` (línea 43+). Conviene fijar valores explícitos por fixture (viejo para los que deben poder ser stale, reciente para el fixture del guard).
- **Modelo** `models/.../Product.java` — campo `@Column(name = "created_at", insertable = false, updatable = false) private Instant createdAt;` + getter. `insertable=false` ⇒ lo pone la BD (mismo patrón que `Price.insertedAt`).
- **DAO** `persistence-contracts`/`persistence` (`ProductDao`/`ProductJpaDao`) — método read `Set<Long> findProductIdsCreatedBefore(Collection<Long> ids, Instant/LocalDate cutoff)` (filtro en SQL).
- **Service** — `ProductService` expone el guard; `findStaleProductIds` (en Rent o Product service, misma sub-decisión que en A) interseca con `¬withRecent`. `30` en el service.
- **Controller / JSP:** sin cambios.

**Migración:** ✅ **V43 + schema.sql + populator.sql + campo en `Product`. ⚠️ BLOQUEANTE / coordinación.**

**Pros:**
- Semántica correcta y explícita: "cuándo se creó el producto" es un atributo legítimo de `Product`, no un proxy.
- Reutilizable para otras features (ordenar "más nuevos", analytics, etc.).
- Independiente del dominio de precios.

**Contras / riesgo:**
- Migración Flyway + paridad HSQLDB + actualización de **todos** los fixtures de `products` en el populator (riesgo de romper muchos tests existentes si el `created_at` queda en una fecha que cambia el comportamiento de otros tests — mitigable con `DEFAULT NOW()` y valores explícitos).
- Backfill de filas existentes es una decisión (deploy-time vs `MIN(inserted_at)`).
- Mayor superficie de cambio y de revisión.

**Test impact:** mayor — ver §6.

---

### Opción D — Filtro de antigüedad enteramente dentro de la query del DAO de rents (sin tocar el service) *(mínimo cambio de capas, pero acopla precios al RentDao — no recomendada)*

**Enfoque.** Dejar `findStaleProductIds` casi intacto y mover el guard a la query existente del DAO `findProductIdsWithRecentRents`, haciendo que esa query (o una nueva hermana) considere también la antigüedad. Como el `RentDao` no es dueño de `prices`/`products.created_at`, tendría que joinear contra `prices` (o `products.created_at` si se agrega la columna) dentro de su propia query.

**Por qué se lista pero no se recomienda:**
- Si se deriva de precios, el `RentDao` terminaría consultando la tabla `prices` → **cruza la propiedad de tablas** (cada tabla tiene su DAO; `prices` es de `PriceDao`). `docs/guidelines.md` y `anti-patterns` penalizan que un DAO toque tablas de otro dominio.
- Si se basa en `products.created_at` (opción C), sería joinear `products` desde `RentDao` — menos grave (es navegación natural de la FK `Rent → Product`), pero la **regla de negocio "publicado hace > 30 días"** quedaría embebida en SQL del DAO en vez de explícita en el service; el `30` se duplicaría/escondería en el DAO. `docs/domain-and-layering.md` quiere la regla en el service.

**Migración:** depende (ninguna si deriva de precios; V43 si usa `created_at`). **Pros:** menos archivos. **Contras:** viola propiedad de tablas (variante precios) o esconde la regla de negocio en el DAO (variante created_at). **Riesgo:** medio (graded por el corrector como cruce de capas / lógica en DAO). **Listada para completitud; no recomendada.**

---

## Recomendación

**Opción A** (guard en el service derivando la antigüedad de `MIN(prices.inserted_at)` vía un read nuevo en `PriceDao`/`PriceService`), porque:

- **No requiere migración** → cero riesgo de paridad schema HSQLDB↔PostgreSQL y cero toqueteo masivo del populator.
- Usa una fecha **real y estable** (`inserted_at` la pone la BD, las filas de precio nunca se borran, y el invariante de dominio garantiza ≥1 precio por producto), así que el `MIN(inserted_at)` es un proxy fiable del instante de publicación — a diferencia de `price_from` (Opción B, backdateable).
- Mantiene el reparto de capas correcto: el `30` y el cómputo de fechas en el **service**, el filtro temporal en **SQL/DAO**, y `PriceService` como dueño de `prices`. Controller y JSP intactos.

Si el equipo prefiere una **fuente de verdad de primera clase** (y acepta la migración + el costo de actualizar fixtures), **Opción C** es la "correcta a largo plazo". B y D se listan solo para que la decisión sea informada; ninguna se recomienda.

**Sub-decisión transversal a A y C:** ¿el método `findStaleProductIds` se queda en `RentService` (inyectando `PriceService`/`ProductService` y cuidando ciclos) o migra a `ProductService` (que ya conoce a `PriceService` y es el dueño natural de la "stale-ness" de un producto, consultando a `RentService` por `withRecent`)? Recomendación leve: **migrarlo a `ProductService`**, con el controller pasando a llamar `productService.findStaleProductIds(...)`. El usuario decide.

> **El usuario elige la opción (A / B / C / D) y la sub-decisión de ubicación.** La implementación se despacha aparte.

---

## 6. Impacto en tests

> Reglas aplicables: `docs/testing.md`. Tests solo en `persistence/` y `services/`. Reads sin inserts en Arrange (todo en `populator.sql`); writes con `JdbcTemplate` directo (no via DAO bajo test). Sin `Mockito.verify`/`spy`. Asserts exactos de colecciones.

### Persistence tests (HSQLDB + populator)

- **Opción A:** nuevo DAO test para `PriceJpaDao.findProductIdsPublishedBefore` (o como se llame). Casos read, datos en `populator.sql`:
  - producto con `MIN(inserted_at)` **anterior** al cutoff → aparece (publicación vieja).
  - producto con `MIN(inserted_at)` **posterior** al cutoff → NO aparece (publicación nueva).
  - producto inexistente / lista vacía → set vacío.
  - **Fixture nuevo en `populator.sql`:** los precios actuales tienen `inserted_at` en `'2025-01-01'` (línea 92+), que respecto a hoy (2026-06-02) ya es "viejo" (> 30 días) — sirven para los casos "publicación vieja" sin tocar nada. Hace falta **un producto-fixture nuevo cuya fila de precio default tenga `inserted_at` reciente** (p.ej. dentro de los últimos 30 días relativos a `now()`), para el caso "publicación nueva → no aparece". Ojo: `inserted_at` reciente y determinístico — usar una fecha fija reciente o documentar la dependencia de `now()` (preferible fecha fija reciente y comparar contra un cutoff fijo en el test, no contra `LocalDate.now()`).
  - El test de `findProductIdsWithRecentRents` (`RentJpaDaoTest.java:931-983`) **no cambia** (esa query sigue igual).
- **Opción C:** nuevo DAO test para `ProductJpaDao.findProductIdsCreatedBefore`. Requiere `created_at` en los fixtures de `products` del populator: la mayoría con fecha vieja, **uno nuevo** con `created_at` reciente para el guard. Como `created_at` es `insertable=false`/`DEFAULT NOW()`, los fixtures deben **setear `created_at` explícito** en el INSERT (para no quedar todos pegados a "now" y romper el caso viejo). Esto toca todos los INSERT de `products` (línea 43+) → mayor riesgo de regresión en otros tests.

### Service tests (Mockito, sin `verify`)

Para `findStaleProductIds` (donde quede ubicado), agregar casos que cubran el **guard de antigüedad** (hoy `RentServiceImplTest.java:1203-1255` solo cubre la lógica de "recent rents", no la antigüedad):

- **Happy path (debe seguir flagueando):** publicación **vieja** (`publishedBefore` la incluye) **sin** rents recientes (`withRecent` vacío) → resultado la incluye como stale. Assert exacto del set.
- **Unhappy / guard (NO debe flaguear) — el caso del bug:** publicación **nueva** (`publishedBefore` NO la incluye) **sin** rents recientes → resultado **NO** la incluye. Este es el test que reproduce el bug y prueba el fix.
- Publicación vieja **con** rent reciente → no stale (ya cubierto conceptualmente, re-verificar con el guard activo).
- Mock del nuevo método (`priceService.findProductIdsPublishedBefore` / `productService...`) además del ya existente `rentDao.findProductIdsWithRecentRents`. Stubear ambos y assertar el set retornado (comportamiento observable, sin `verify`).
- Si `findStaleProductIds` migra a `ProductServiceImpl`, los nuevos tests van en `ProductServiceImplTest` y se quitan/migran los de `RentServiceImplTest:1203-1255`.

### UI

El badge/banner (JSP) **no lleva test unitario** (presentación pura; cubierto por verificación manual: publicar un producto nuevo → entrar a `/my-listings` → **no** debe aparecer el badge; un producto activo viejo sin reservas → sí).
