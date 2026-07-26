# Refactor — Catálogo de Pickup Spots por usuario — Índice maestro

> **Qué refactoriza:** el feature ya implementado en [`../00-index.md`](../00-index.md) (delivery spots
> por-producto + override de horario en `products`). Se reemplaza por un modelo nuevo:
>
> - El **horario de disponibilidad deja de vivir en `products`** y pasa a ser propiedad de cada **pickup
>   spot**.
> - `user_delivery_spots` deja de ser por-producto y pasa a ser un **catálogo por usuario**
>   (`user_id` + `description` + `availability_from`/`availability_to`).
> - Una tabla puente nueva **`delivery_spots_per_product`** indica qué spots del catálogo ofrece
>   cada publicación.
> - El usuario gestiona su catálogo de pickup spots **desde My Profile** (puede cargar cuantos quiera, cada
>   uno con su horario). Al **publicar/editar** un producto debe **seleccionar ≥1** spot del catálogo (o
>   crear uno nuevo inline, que se agrega al catálogo y se ofrece en ese producto).
>
> **Estado:** planificación. Implementar en orden 01 → 06.

---

## Decisiones de diseño (confirmadas con la usuaria)

| Tema | Decisión |
|---|---|
| Naming de la entidad/DAO/Service Java | **`PickupSpot`** (se renombra `ProductDeliverySpot` → `PickupSpot`). Tablas SQL: el catálogo es **`user_delivery_spots`** y la puente **`delivery_spots_per_product`** (renombradas por la usuaria respecto del modelo viejo). |
| Sección Address + Availability del perfil | **Se reemplaza** por un gestor de catálogo de pickup spots. Las 3 columnas viejas de `users` (`address`, `availability_from`, `availability_to`) quedan **solo como seed de migración**; no se editan más desde la UI (no se borran por ahora). |
| Gate de publicación | Pasa de "tener address+availability cargada" a **"tener ≥1 pickup spot en el catálogo"**. |
| Regla al publicar/editar | **Mínimo 1** pickup spot seleccionado (o agregado inline). Sin spot no se publica. |
| Horario por link producto↔spot | **No** hay override por link. El horario es del spot del catálogo. La tabla puente solo asocia (`product_id`, `delivery_spot_id`). |
| `resolveEffectiveAvailability` | **Se elimina.** Ya no hay un único horario "efectivo" por producto: cada spot ofrecido tiene su horario. La vista muestra la lista de spots con sus horarios. |
| Borrado — **siempre soft delete, nunca físico** | Tanto `user_delivery_spots` como `delivery_spots_per_product` tienen `active`. Borrar = `active = false`. Todas las lecturas filtran por `active = true`. |
| Deseleccionar un spot de un producto (editar) | La fila de la puente pasa a `active = false`. Volver a seleccionarlo **reactiva la misma fila** (`active = true`) — no se inserta otra (lo impide la PK compuesta). |
| Borrar un spot del catálogo | Cascadea: el spot del catálogo `active = false` **y** todas sus filas en la puente `active = false` (lo hace el servicio en una tx, no la BD). El producto deja de ofrecerlo. |
| Borrar un spot usado como único por un producto | **Se rechaza** (`PickupSpotInUseException` → flash error). `removeSpot` consulta `countProductsOfferingOnlySpot(spotId)`; si > 0, no desactiva nada. Evita que una publicación quede con 0 spots (rompería la invariante ≥1). El usuario debe reasignar el producto primero. |
| Usuarios con perfil **a medias** tras la migración | **Muro duro al loguear** (Etapa 07): los que tienen 1-2 de los 3 campos (sin spot seed) son forzados a crear su primer pickup spot antes de navegar. Los de 3-en-NULL (y nuevos) **no** se bloquean al navegar; solo chocan con el gate al publicar. Todo usuario necesita ≥1 spot para **publicar** (no al registrarse). |

> **Nota de naming SQL vs Java:** las tablas SQL son `user_delivery_spots` (catálogo) y
> `delivery_spots_per_product` (puente). Las clases Java usan `PickupSpot` / `PickupSpotDao` /
> `ProductPickupSpotDao`. El mapeo entidad↔tabla se declara con `@Table(name = "...")`, así que el nombre
> de la clase no necesita coincidir con el de la tabla.

---

## Modelo nuevo (target)

```
users
  id, ..., address, availability_from, availability_to   (columnas SE MANTIENEN, solo como seed)

user_delivery_spots        (CATÁLOGO POR USUARIO — drop & recreate)
  id (PK)
  user_id (FK→users)
  description        VARCHAR(200) NOT NULL
  availability_from  TIME
  availability_to    TIME
  active             BOOLEAN NOT NULL DEFAULT TRUE   (soft delete del catálogo)

delivery_spots_per_product   (TABLA PUENTE — nueva)
  product_id               (FK→products)
  delivery_spot_id         (FK→user_delivery_spots)
  active                   BOOLEAN NOT NULL DEFAULT TRUE   (soft delete del link)
  PK compuesta (product_id, delivery_spot_id) — sin id subrogado

products
  -- availability_from / availability_to  ➜ SE ELIMINAN
```

Un producto ofrece un spot = fila en `delivery_spots_per_product` con `active = true` **y** cuyo spot del
catálogo tiene `active = true`. **Nunca** se borra una fila físicamente (ni del catálogo ni de la puente).

---

## Etapas (orden de implementación)

> **Progreso:** Etapas **01–07 IMPLEMENTADAS ✅ — refactor + onboarding COMPLETOS** (`mvn clean test` verde:
> 391 persistencia + 396 services). El `webapp` cablea todo el flujo nuevo: gestor de catálogo en el perfil
> (alta/edición/borrado con modales + confirm), selección + alta inline de spots al publicar/editar, detalle
> con los spots ofrecidos, UI vieja Address/Availability borrada, y el **muro de onboarding** (Etapa 07):
> `ProfileField` enum + `User.missingProfileFields()`/`hasPartialProfile()`, `PickupSpotOnboardingInterceptor`
> (registrado en `WebConfig`), `PickupSpotSetupController` + `profile/pickup-spot-setup.jsp`, i18n es/en/fr.
> Las desviaciones de implementación respecto al plan están al pie de cada etapa (ver §"Desviaciones" en 03/04).
>
> **Fix de frontend (post-entrega):** ver [`08-fix-pickup-spot-frontend.md`](08-fix-pickup-spot-frontend.md).
> Corrige que el selector de horario no funcionaba (inputs `profile-tw-select` sin el wrapper `<paw:time-wheel>`)
> y el layout roto en perfil (acciones/modales) y en publish/editar (fila de spot nuevo). Reintroduce el
> slot-picker `<paw:time-wheel>` en las 5 superficies + `window.PawTimeWheel.init()` para filas dinámicas.

| # | Archivo | Capa | Qué cubre | Pre-requisito |
|---|---------|------|-----------|---------------|
| 1 | [01-schema-migrations.md](01-schema-migrations.md) | Persistencia (SQL) | Migraciones V48/V49/V50: drop+recreate `user_delivery_spots` (user-scoped + horario), nueva `delivery_spots_per_product`, drop columnas de `products`, **backfill desde `users`**. Paridad `schema.sql` HSQLDB + `populator.sql`. | — |
| 2 | [02-model.md](02-model.md) | `models` | Renombrar `ProductDeliverySpot` → `PickupSpot` (user-scoped + horario + `active`). `Product`: quitar `availabilityFrom/To`; `@Transient` de spots ahora son `List<PickupSpot>` ofrecidos. `User` sin cambios de columnas. Value object `TimeRange` se reusa. | 01 |
| 3 | [03-persistence.md](03-persistence.md) | `persistence` | **Dos** DAOs (una tabla = un DAO): `PickupSpotDao` (catálogo) + `ProductPickupSpotDao` (links). Tests de persistencia + populator fixtures. | 02 |
| 4 | [04-services.md](04-services.md) | `services` | `PickupSpotService` (catálogo) + `ProductPickupSpotService` (asignación). `ProductService.createProduct/updateProduct`: nuevas firmas con `List<Long> pickupSpotIds` + spots nuevos inline. Eliminar `resolveEffectiveAvailability`. Ajustar `RentServiceImpl`. Gate de publicación. Tests de servicio. | 03 |
| 5 | [05-forms-validation.md](05-forms-validation.md) | `webapp` (forms) | Form de catálogo en perfil (`PickupSpotForm`). Publish/Edit: selección de spots existentes + alta inline. Reemplazar `@UniqueDeliverySpots`/`@ValidAvailabilityRange` por validadores del nuevo modelo. i18n en es/en/fr. | 04 |
| 6 | [06-controllers-views.md](06-controllers-views.md) | `webapp` (ctrl+JSP) | Controller + JSP del catálogo en perfil. Publish/Edit controllers+views (selector de spots + alta inline). `detail.jsp` muestra spots ofrecidos con su horario. Borrar la UI vieja Address/Availability + `UpdateAddressForm`/`UpdateAvailabilityForm` + endpoints. | 05 |
| 7 | [07-onboarding-first-pickup-spot.md](07-onboarding-first-pickup-spot.md) | `webapp` + `models` | **Muro duro** al loguear para usuarios con perfil **a medias** (1-2 de 3 campos, sin spot seed): interceptor que los redirige a crear su primer pickup spot. `ProfileField` enum + `User.missingProfileFields()`/`hasPartialProfile()`. Pantalla setup + i18n. | 06 |
| 8 | [08-fix-pickup-spot-frontend.md](08-fix-pickup-spot-frontend.md) | `webapp` (fix) | **Bug fix de UI:** reintroduce el slot-picker `<paw:time-wheel>` (el `<input>` con `profile-tw-select` quedaba oculto), arregla layout de perfil (acciones/modales) y de la fila "spot nuevo" en publish/editar, y el modal de borrado. **IMPLEMENTADO ✅** | 07 |
| 9 | [09-onboarding-empty-profile-with-publications.md](09-onboarding-empty-profile-with-publications.md) | `models`+`persistence`+`services`+`webapp` | **Extiende el muro (Etapa 07):** usuarios con perfil **vacío (0 campos) y con publicaciones** también son forzados a crear su primer pickup spot. `User.hasEmptyProfile()`, `ProductDao.existsByProviderNotDeleted` + `ProductService.userHasAnyProduct`, backfill del spot a las publicaciones sin spots (`createFirstPickupSpotWithBackfill`), predicado unificado en `PickupSpotOnboardingPolicy` (interceptor+setup). Incluye: alta de spot en `/profile` como **tarjeta inline** (igual que publish/editar). **IMPLEMENTADO ✅** | 07 |

Lineal: cada etapa depende de la anterior. Tras cada una, `mvn clean test` debe quedar verde antes de seguir.

---

## Inventario de impacto (archivos que se tocan)

**Se eliminan / renombran:**
- `models/ProductDeliverySpot.java` → `PickupSpot.java`
- `persistence-contracts/ProductDeliverySpotDao.java` → `PickupSpotDao.java` (+ nuevo `ProductPickupSpotDao.java`)
- `persistence/ProductDeliverySpotJpaDao.java` → `PickupSpotJpaDao.java` (+ nuevo `ProductPickupSpotJpaDao.java`)
- `service-contracts/ProductDeliverySpotService.java` → `PickupSpotService.java` (+ `ProductPickupSpotService.java`)
- `services/ProductDeliverySpotServiceImpl.java` → `PickupSpotServiceImpl.java` (+ `ProductPickupSpotServiceImpl.java`)
- `webapp/form/HasDeliverySpots.java`, `validation/annotations/UniqueDeliverySpots.java`,
  `validation/validators/UniqueDeliverySpotsValidator.java`, `validation/validators/ValidAvailabilityRangeValidator.java`
  + su annotation `@ValidAvailabilityRange` y el contrato `HasAvailabilityRange` → revisar/reemplazar.
- `webapp/form/UpdateAddressForm.java`, `UpdateAvailabilityForm.java` → borrar (Etapa 6).

**Se modifican:**
- `models/Product.java` (quitar availability); `models/User.java` (columnas quedan; +métodos derivados `missingProfileFields()`/`hasPartialProfile()` para Etapa 07).
- `models/enums/PublishPrerequisite.java` + `UserService.getMissingPublishPrerequisites` — reemplazar `ADDRESS`/`AVAILABILITY` por `PICKUP_SPOTS` (CBU se mantiene).
- `webapp/config/WebConfig.java` — registrar `PickupSpotOnboardingInterceptor` en `addInterceptors`.
- `service-contracts/ProductService.java` + `services/ProductServiceImpl.java` (firmas create/update; quitar `resolveEffectiveAvailability`).
- `services/RentServiceImpl.java` (usa `resolveEffectiveAvailability` en `toManageView`).
- `webapp/controller/`: `BaseProductFormController`, `PublishProductController`, `EditProductController`,
  `ReplicateProductController`, `ProductController` (`addPickupInfo`), `ProfileController`.
- `webapp/form/PublishProductForm.java`, `EditProductForm.java`.
- `webapp/controller/GlobalExceptionHandler.java` — mapear la nueva `PickupSpotInUseException` → 409.
- Vistas: `products/detail.jsp`, `tags/product-details-fields.tag`, `profile/index.jsp`.

**Se crean:**
- `models/ProductPickupSpot.java` (entidad puente, `@ManyToOne Product` + `@ManyToOne PickupSpot`, `@IdClass`) + `models/ProductPickupSpotId.java` (`Serializable`) — Opción B (decidida), Etapa 02.
- `service-contracts/.../exceptions/PickupSpotInUseException.java` (`RuntimeException`) — guard del último spot.
- `models/enums/ProfileField.java` (`HasMessageCode`) — los 3 campos del perfil, para la alerta del muro.
- `webapp/interceptor/PickupSpotOnboardingInterceptor.java` — muro duro para perfiles a medias (Etapa 07).
- `webapp/controller/...` pantalla `GET/POST /profile/pickup-spots/setup` + vista `profile/pickup-spot-setup.jsp`.
- Tests: `ProductServiceImplTest`, `UserServiceImplTest`, `RentServiceImplTest` (si aplica),
  `ProductDeliverySpotJpaDaoTest` → `PickupSpotJpaDaoTest` + nuevo de links,
  `ProductDeliverySpotServiceImplTest` → `PickupSpotServiceImplTest`.

**No se toca:**
- `ProductAvailabilityController` (`/products/{id}/availability`) — es el calendario de fechas bloqueadas
  para reservar, **no** tiene relación con pickup spots. Dejar como está.
- `Location` / ciudad del producto — independiente de los spots.

---

## Riesgos / cosas a vigilar (de `docs/anti-patterns.md` y `correcciones-cohorte.md`)

- **Una tabla = un DAO.** `user_delivery_spots` y `delivery_spots_per_product` son dos tablas →
  dos DAOs. No mezclar writes de ambas en un solo DAO.
- **Service inyecta solo su DAO.** `ProductService` no inyecta los DAOs de spots; pasa por
  `PickupSpotService` / `ProductPickupSpotService`. Idem entre los dos servicios de spots.
- **Paridad de schema HSQLDB↔Flyway** en cada migración (Etapa 1).
- **Backfill correcto:** un spot seed por usuario con datos; links para productos existentes de esos usuarios.
- **N+1 en el listado.** Al hidratar spots ofrecidos por producto en listados/catálogo, no consultar en loop;
  ver Etapa 3/4 (cargar por `product_id IN (...)` si hace falta).
- **`@Transactional`** en writes del catálogo y de la asignación; `readOnly` en lecturas.
- **i18n** en los 3 bundles; `<c:out>` para `description` (texto libre del usuario) en las vistas.
- **No reintroducir lógica de negocio en controllers/JSP** (la reconciliación de spots y el gate viven en services).
