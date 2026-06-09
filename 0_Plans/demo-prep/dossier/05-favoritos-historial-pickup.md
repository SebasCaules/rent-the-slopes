# 5. Favoritos, historial y pickup spots

> 🏠 [Índice del dossier](../DEMO_DOSSIER.md) · 📂 [Archivos referenciados](archivos-referenciados.md) · 🧩 [Parte A — Hibernate/JPA](00-hibernate-jpa.md). Citas como `Archivo.java:línea`.

## Favoritos
**Endpoints / capas:** `FavoritesController` → `FavoriteService` → `FavoriteJpaDao`. Relación en `User.favorites` (`@ManyToMany(LAZY)` con `@JoinTable user_favorites`).

**Qué pasa en el back:**
- El write es **SQL nativo idempotente**: INSERT con `WHERE NOT EXISTS` además de la PK → doble-click concurrente no tira constraint-violation.
- Paginación **1+1**; `findProductIdsByUser` excluye `status=DELETED` en COUNT y página (totalCount coincide).
- Guard "no favoritear lo propio": `@PreAuthorize("!@productAccessHandler.isOwner(authentication, #productId)")` en el `POST .../add` (self-action gate declarativo).

**Hibernate / JPA:**
- `isFavorite` se resuelve con `JOIN u.favorites p ... setMaxResults(1)` (no `.size()` sobre la colección lazy).
- Comentario explícito en `User.java:130-133`: acceder `favorites` desde `@Async` tira `LazyInitializationException`.

**Preguntas anticipadas:**
- *¿Por qué SQL nativo y no `user.getFavorites().add(product)`?* Eso cargaría la colección lazy entera. INSERT nativo es O(1) e idempotente.
- *¿Cómo evitás duplicados?* PK `(user_id, product_id)` + `WHERE NOT EXISTS`.
- *¿Dónde está "no favoritear lo mío"?* `@PreAuthorize` negado en el controller, no en el service.

## Historial de vistas — upsert por usuario, skip-self, TOCTOU del primer view
**Endpoints / capas:** `GET /my-history` → `ProductViewService` → `ProductViewJpaDao`. Registro desde el detalle (`getProductDetailAndRecordView` → `recordView`).

**Qué pasa en el back:**
- `ProductView`: `product @ManyToOne(LAZY)`, `user @ManyToOne(LAZY)` **nullable** (vistas anónimas), `viewCount`, `lastViewedAt`.
- `recordView` es **upsert manual**: existe `(user, product)` → `touch`; si no → INSERT. Skip self (provider del producto). Solo ACTIVE.
- **TOCTOU del primer view:** `recordView` corre `@Async` + `@Transactional(REQUIRES_NEW)`; el primer INSERT se hace en una **tx anidada propia** (`ProductViewWriter.insertNewView`). Si dos requests concurrentes chocan, el perdedor viola `UNIQUE(user_id, product_id)` (V36); como falla solo la tx anidada, la externa **recupera** re-leyendo y haciendo `touch`.

**Hibernate / JPA:**
- `@Transactional(REQUIRES_NEW)` aislando el INSERT — una constraint-violation marca rollback-only solo la tx anidada.
- `UNIQUE(user_id, product_id)` V36; `NULL != NULL` → múltiples vistas anónimas conviven.
- `@Async` + ids como parámetros (no `SecurityContextHolder` en otro thread); `try/catch (RuntimeException)`.
- `findByUser` pagina con `JOIN FETCH pv.product`.

**Preguntas anticipadas:**
- *¿Por qué `REQUIRES_NEW`?* Una constraint-violation marca la tx Hibernate como rollback-only; aislando el INSERT solo esa muere y la externa recupera con `touch`.
- *Si `recordView` es `@Async`, ¿cómo sabe el provider?* Se le pasa `providerId`/`viewerUserId` como parámetros.
- *¿Las vistas anónimas?* `user_id = NULL`; siempre insertan fila (UNIQUE no aplica a NULLs).

## Catálogo de pickup spots — soft-delete por inserción, unicidad en el service
**Endpoints / capas:** `ProfileController`/`PickupSpotSetupController` → `PickupSpotService` → `PickupSpotJpaDao`. Entidad `PickupSpot` (tabla `user_delivery_spots`).

**Qué pasa en el back:**
- `PickupSpot`: `user @ManyToOne(LAZY)`, `description`, ventana `availabilityFrom/To`, `active` (soft-delete).
- **Unicidad catalog-level autoritativa en el service:** `addSpot` compara la descripción normalizada contra los spots **activos** del user (case-insensitive); choca → `DuplicatePickupSpotException` (409).
- **Por qué NO hay UNIQUE en la BD:** soft-delete *insert-always* (borrar = `active=false`); recrear un spot soft-deleted está permitido. La unicidad solo aplica a **activos**, condición que un `UNIQUE` plano no expresa → se enforce en el service (que tiene el `userId`; un validator de form no ve al usuario logueado).
- `removeSpot`: si el spot es el único de algún producto → `PickupSpotInUseException` (protege "≥1 spot por publicación").

**Hibernate / JPA:**
- Soft-delete con dirty checking: `deactivate()` flipea el flag sobre la entidad managed → UPDATE al flush.
- `findById` a propósito sin filtrar `active` (lookup crudo por PK para el ownership check; el gate `active` vive aguas arriba en `@PreAuthorize`).
- `create` usa `em.getReference(User.class, userId)`.

**Preguntas anticipadas:**
- *¿Por qué no un UNIQUE en la BD?* Soft-delete insert-always: recrear un spot borrado debe poder repetir descripción; UNIQUE plano no distingue activo/inactivo.
- *¿Dónde vive la unicidad si hay dos formas de crear spots?* Una sola: `PickupSpotServiceImpl.addSpot`.
- *¿`removeSpot` borra físico?* No, `active=false`; rechaza si dejaría un producto con cero spots.

## Puente producto↔spot — `ProductPickupSpot` con identidad derivada + sync bajo lock
**Endpoints / capas:** `ProductPickupSpotService.syncOfferedSpots` → `ProductPickupSpotJpaDao`. Entidad bridge `ProductPickupSpot` (tabla `delivery_spots_per_product`).

**Qué pasa en el back:**
- PK compuesta `(product_id, delivery_spot_id)` vía `@IdClass(ProductPickupSpotId)` e **identidad derivada**: los dos `@Id` son `@ManyToOne` (no `Long` pelado).
- Soft-delete por par (toggle `active`); diff de tres vías (desactiva los que sobran, reactiva la fila inactiva si el par existía, inserta solo si nunca existió → evita colisión de PK).
- **Lock pesimista:** antes del diff SELECT-then-INSERT, `syncOfferedSpots` toma write-lock sobre el producto (`getProductByIdForUpdate` → `SELECT ... FOR UPDATE`). Serializa ediciones concurrentes del mismo producto.

**Hibernate / JPA:**
- **Identidad derivada:** `@Id @ManyToOne` ×2 + `@IdClass`; `ProductPickupSpotId` declara los campos como `Long` con `equals/hashCode`.
- FK como entidad, no `Long xId` pelado.
- `setActive` busca por la PK compuesta con `em.find(ProductPickupSpot.class, new ProductPickupSpotId(...))`.

**Preguntas anticipadas:**
- *¿Por qué `@IdClass` y no `@EmbeddedId`?* PK compuesta sobre dos asociaciones (derived identity); `@IdClass` con campos espejo es el camino directo.
- *¿Por qué el lock pesimista?* El sync hace SELECT-de-existentes + INSERT; dos ediciones concurrentes podrían insertar el mismo par y violar la PK.
- *¿Por qué soft-delete en el bridge?* Reactivar un par quitado es un UPDATE; evita re-INSERT y conserva historia.

## Muro de onboarding — no se opera sin pickup spot; `PAUSED_NO_PICKUP_SPOT` (V56)
**Endpoints / capas:** `PickupSpotOnboardingInterceptor` (MVC interceptor, registrado en `WebConfig.addInterceptors`); pantalla `/profile/pickup-spots/setup`; política `PickupSpotOnboardingPolicy`.

**Qué pasa en el back:**
- El interceptor redirige toda request de un user logueado a `/profile/pickup-spots/setup` hasta que tenga su primer spot, salvo allowlist (setup, logout, assets, errores).
- **Exclusión de admin:** un `ADMIN` nunca es amurallado. Se evalúa contra un `User` **fresco** (no el snapshot de `AuthUser`).
- Al crear el primer spot, `createFirstPickupSpotWithBackfill` lo ofrece en **todas** las publicaciones y **reactiva** las `PAUSED_NO_PICKUP_SPOT → ACTIVE` (las `PAUSED` manuales quedan).
- V56 migró todo `ACTIVE` sin spot activo → `PAUSED_NO_PICKUP_SPOT` (no toca `PAUSED/DELETED/UNDER_REVIEW`).
- Defensa en profundidad doble: resume manual sin spot → `MissingPickupSpotException`; crear reserva sobre producto sin spot → rechazo (el muro frena al dueño, no al renter externo).

**Hibernate / JPA:**
- `reactivatePickupPausedByProvider` es un bulk `UPDATE ... WHERE provider.id=:pid AND status=PAUSED_NO_PICKUP_SPOT` (una query, no loop).
- Snapshot del spot elegido en `Rent.selectedPickupSpot @ManyToOne(LAZY)` → `rents.pickup_spot_id` (V57, sin CASCADE porque el spot solo se soft-deletea).

**Preguntas anticipadas:**
- *¿Por qué un interceptor y no una regla en `WebAuthConfig`?* Es completar-perfil, no autorización; el ACL queda intacto.
- *¿Cómo evitás amurallar al admin?* Chequeo de rol contra un `User` fresco.
- *¿Publicaciones legacy sin spot?* V56 las pasa a `PAUSED_NO_PICKUP_SPOT`; al cargar el primer spot se reactivan solas.

> **Nota:** la feature "Discovery" (perfil público del provider + rating del provider + otros productos, plan `sprint-6/D-provider-discovery.md`) **no está implementada**. Lo que sí está y se demuestra es el rating **por producto**.
