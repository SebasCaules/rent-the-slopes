# 2. Publicación y gestión de productos

> 🏠 [Índice del dossier](../DEMO_DOSSIER.md) · 📂 [Archivos referenciados](archivos-referenciados.md) · 🧩 [Parte A — Hibernate/JPA](00-hibernate-jpa.md). Citas como `Archivo.java:línea`.
>
> Entidad raíz `Product`. Hidratación del read-model en `ProductServiceImpl`.

## Publicar producto — form con prerequisitos y creación atómica
**Endpoints / capas:** `GET/POST /publish` → `PublishProductController` (`:65,75`) → `ProductService.createProduct` (`:357`) + `PickupSpotService`/`ProductPickupSpotService`. Form `PublishProductForm` validado con `@Validated(PublishGroup.class)`.

**Qué pasa en el back:**
- Antes de validar, el controller chequea prerequisitos: `userService.getMissingPublishPrerequisites(loggedUser)` (`:80`). Hoy el único es **≥1 pickup spot activo** (`PublishPrerequisite.PICKUP_SPOTS`); el CBU **ya no** es prerequisito global (es por-publicación). Falta algo → redirect a `/profile?intent=publish`.
- `providerHasCbu` es **contexto servidor**: lo inyecta una factory `@ModelAttribute("publishForm")` desde `loggedUser` (`:53-59`) y un `@InitBinder` con `setDisallowedFields("providerHasCbu")` impide bindearlo (`:47-50`).
- Validators: `@ProductSizeForCategory` (llama al service como SSOT, `validateSizeForCategory:775`), `@ValidProductImages`, `@ValidProductPaymentMethods`, `@UniquePickupSpotEntries`.
- `createProduct` es atómico (un `@Transactional`): `createProductShell` persiste el `Product`, asigna spots, crea el **precio default** (`price_to=NULL`, `:396`) y los especiales (saltea iguales al default), luego `addImages`.

**Hibernate / JPA:**
- `Product.provider`/`location` `@ManyToOne(LAZY)`; en la creación el DAO usa `em.getReference(...)` (`ProductJpaDao.java:106-107`) — proxy sin SELECT, solo la FK para el INSERT.
- `@GeneratedValue(IDENTITY)`: `em.persist` dispara el INSERT y deja el id en el shell.
- Imágenes: `product_images` join table con `position`, native SQL batch en un único INSERT multi-valores (`ProductImagesJpaDao.addImages:41-54`), precedido de `SELECT 1 ... FOR UPDATE` (`:32`) para serializar `MAX(position)+INSERT`.
- `@Transient`: `pickupSpots/imageIds/effectivePrice/...` no se persisten; la imagen viaja como `imageIds: List<Long>` (nunca BLOBs).

**Preguntas anticipadas:**
- *¿Por qué `getReference` y no `find`?* No necesito el provider/location cargados para insertar; solo la FK.
- *¿Todo en una transacción?* Sí, `createProduct` es `@Transactional`; producto+precio+especiales+imágenes+spots commitean juntos o nada.
- *¿Cómo evitás que dos uploads pisen el `position`?* Lock pesimista `FOR UPDATE` sobre el producto antes de `MAX(position)+1`.
- *¿Por qué `imageIds` y no `List<Image>`?* El agregado nunca transporta BLOBs.

## Editar producto — edición atómica de imágenes con intersección de ownership
**Endpoints / capas:** `GET/POST /products/{id}/edit` → `EditProductController extends BaseProductFormController` → `ProductService.updateProduct` (`:412`). Ownership `@PreAuthorize("@productAccessHandler.isOwner(authentication, #id)")` en GET y POST.

**Qué pasa en el back:**
- `updateProduct` rechaza con `ConflictException` (409) si el producto está `UNDER_REVIEW` (`:426-430`).
- Reconciliación de precios append-only: re-crea el default si cambió, mantiene **tombstones** (especial con amount==default viejo), inserta especiales nuevos, tombstone para los removidos (`:435-482`). Nunca UPDATE de precios; inserta fila con `price_from=today`.
- `syncImages` (`ProductImageServiceImpl.java:55-84`): interseca `existingOrder` con el set actual (`currentSet::contains:60`) → **rechaza ids ajenos** de un request manipulado (guard IDOR de reorden); borra los no-mantenidos, re-aplica orden, agrega nuevos, borra BLOBs huérfanos al final.

**Hibernate / JPA:**
- `updateProduct` en el DAO es **bulk JPQL UPDATE** (`ProductJpaDao.java:290-307`), no dirty checking; location vía `em.getReference`.
- `setOrder` actualiza posiciones con un único `UPDATE ... SET position = CASE image_id WHEN ? THEN ? ... END` (native) — sin loop por imagen.
- `getProductForForm` hidrata image ids **metadata-only** (`SELECT image_id ... ORDER BY position`), no carga BLOBs.

**Preguntas anticipadas:**
- *¿`UPDATE` JPQL o dirty checking?* Bulk JPQL UPDATE; no requiere cargar la entidad para mutar campos.
- *¿Si mando ids de otro producto en el reorder?* Se interseca con el set actual y se descartan (`ProductImageServiceImpl.java:60`).
- *¿Por qué el edit de precios inserta en vez de actualizar?* `prices` es append-only (historial de precios fluctuantes).

## `POST /products/{id}/status` — pausar/reactivar/eliminar (máquina de estados)
**Endpoints / capas:** `POST /products/{id}/status` → `EditProductController.updateStatus` (`:88`) → `ProductService.updateStatus` (`:525`). `@PreAuthorize isOwner`. Form `UpdateProductStatusForm` con `@NotNull ProductStatus status`.

**Qué pasa en el back:**
- Guards: 409 si está `UNDER_REVIEW` (`:534-538`); `MissingPickupSpotException` si reactiva a `ACTIVE` sin pickup spot (`:542-547`).
- `DELETED` es soft-delete y dispara `concludeReportsOnProductDeletion(... PROVIDER_DELETED_PRODUCT)` (auto-concluye reportes pendientes).
- El flujo admin de review usa **CAS optimista** (`updateStatusAndSnapshot` con `WHERE ... AND p.status=:expected` + chequeo `updated==1`) para detectar carrera entre admins (`ProductJpaDao.java:346-357`).

**Hibernate / JPA:**
- `updateStatus` es **bulk JPQL UPDATE** (`ProductJpaDao.java:313`).
- `statusBeforeReview` es el snapshot que `markUnderReview()` guarda y `restoreStatusAfterReview()` restaura.

> ⚠️ **Nota para la demo (hallazgo abierto S1, ver [dictamen V7](../../audits/2daEntrega/V7/TODO_2daEntrega.md)):** el form acepta cualquier `ProductStatus` sin whitelist y el service no restringe el destino a `{ACTIVE, PAUSED, DELETED}`. Si el profe pregunta "¿el owner puede mandar cualquier estado?", la respuesta honesta es que **hoy sí** (es un finding ALTO que estamos por cerrar).

**Preguntas anticipadas:**
- *¿`DELETED` borra la fila?* No, soft delete; se filtra en catálogo y my-listings.
- *¿Cómo evitás que dos admins pisen la revisión?* UPDATE condicional por `expectedCurrent` + filas afectadas == 1.

## Replicar publicación — copia de BLOBs in-DB (sin heap) + guard IDOR
**Endpoints / capas:** `GET/POST /products/{id}/replicate` → `ReplicateProductController extends BaseProductFormController` → `ProductService.replicateProduct` (`:1088`). `@PreAuthorize isOwner`.

**Qué pasa en el back:**
- Form pre-poblado del fuente crea un **producto nuevo** (no edita el fuente).
- **Guard IDOR:** clampea `sourceImageIds` a solo los del producto fuente (`Set.copyOf(getImageIdsByProductId(sourceProductId)) + filter`, `:1104-1113`) — descarta ids de imágenes ajenas.
- Reusa `createProductShell` para producto+spots+precios; imágenes retenidas vía `copyImages` (id-only, sin bytes) preservando orden.

**Hibernate / JPA (la joya):**
- **`copyImage` copia el BLOB columna-a-columna DENTRO de la base** (`ImageJpaDao.java:45-68`): persiste placeholder con `EMPTY_BYTES` (IDENTITY → id), luego `UPDATE images SET bytes=(SELECT src.bytes ...) WHERE id=:newId` — **los bytes nunca entran al JVM heap** (era el fix del OOM ~280 MB).
- `em.detach(placeholder)` tras el UPDATE (`:66`): si quedara managed, un flush sobreescribiría los bytes copiados con los `EMPTY_BYTES`. (Excelente para mostrar cómo muerde el dirty checking.)
- Subqueries escalares (no `RETURNING`/`INSERT...SELECT`) para portabilidad HSQLDB↔PostgreSQL.

**Preguntas anticipadas:**
- *¿La copia de imágenes carga los bytes a memoria?* No: copia columna-a-columna en SQL; los bytes no entran al heap.
- *¿Por qué el `detach`?* El placeholder managed tiene los bytes vacíos; sin detach, un flush podría pisar los bytes copiados a nivel DB.
- *¿Si mando un imageId de otro producto al replicar?* Se descarta (intersección con las del fuente).

## Detalle de producto — hidratación de `@Transient` + record-view + quote
**Endpoints / capas:** `GET /products/{id}` → `ProductController.productDetail` (`:62`) → `ProductService.getProductDetailAndRecordView` (`:182`). `GET /products/{id}/quote` (JSON). `POST /products/{id}/rent` (`@PreAuthorize canCreateRent`).

**Qué pasa en el back:**
- `getProductDetailAndRecordView` carga el shell, hidrata el bundle de precios (efectivo+default+especiales), image ids, pickup spots y rating; luego registra la vista.
- Guards: 404 si el provider fue deshabilitado; 404 si el producto no-ACTIVE y el viewer es anónimo (si está autenticado → histórico read-only sin registrar vista).
- `quote`: GET JSON que delega a `computeRentPrice` (cálculo de segmentos por rango de precios fluctuantes, en el service, reemplazó el cálculo JS).

**Hibernate / JPA:**
- El read-model `Product` se **reconstruye** vía `rebuild(...)` copiando escalares + seteando los `@Transient`.
- rating/ratingCount eran dos `@Formula` correlacionadas → reemplazadas por hidratación en **una agregación bulk por página** (`hydrateRatings:1030-1042`).

**Preguntas anticipadas:**
- *¿El rating es un `@Formula`?* Ya no: era per-row (subquery por producto). Ahora agregación bulk por página.
- *¿Por qué un producto pausado da 404 a anónimos pero no a logueados?* Al logueado se le muestra histórico read-only sin registrar vista.
- *¿El cálculo del total está en la JSP?* No, endpoint `/quote` que delega a `computeRentPrice`.

## Entidad `Product` y estados — `ProductStatus` + métodos de dominio + soft delete
- `ProductStatus`: `ACTIVE/PAUSED/DELETED/PENDING_LOCATION/UNDER_REVIEW/PAUSED_NO_PICKUP_SPOT` (`ProductStatus.java:4-12`), implementa `HasSlug`+`HasMessageCode`.
- `PAUSED_NO_PICKUP_SPOT` es pausa system-managed (cero spots activos), distinta de `PAUSED` manual, para que la auto-reactivación no toque pausas manuales.
- Métodos de dominio `pause/resume/markDeleted/markUnderReview/restoreStatusAfterReview` (`Product.java:181-209`); `markUnderReview()` snapshotea `statusBeforeReview`.
- `status` `@Enumerated(STRING) length=24`; `createdAt` `@Column(insertable=false, updatable=false)` (lo pone la DB).

**Preguntas anticipadas:**
- *¿`DELETED` borra la fila?* No, soft delete; se filtra por `status <> DELETED`.
- *¿Por qué dos pausas?* Para que la auto-reactivación al cargar un spot no reactive una pausa manual del dueño.
- *¿Por qué métodos de dominio en vez de setters?* Mutación semántica (la transición, no el campo), confinada a operaciones de negocio.

## Disponibilidad + pausas programadas — one-table-one-DAO
**Endpoints / capas:** `ProductAvailabilityController` (calendario) / `PausesController` → `BlockService`. `@PreAuthorize isOwner`.

**Qué pasa en el back:**
- Dos clases de ocupación: **rents** (`rents`/`blocks` con status activo) y **pausas manuales** (`blocks` sin rent).
- `createManualBlock` rechaza fecha pasada, overlap con rent (`rentService.hasConflictingRent`) y overlap con otra pausa manual (`:100,107`); test de overlap inclusivo `[from,to]`.
- **One-table-one-DAO:** `BlockService` **no** consulta `rents` desde `BlockDao`; pide los `rentedBlockIds` a `RentService` y se los pasa al `BlockDao` (`BlockJpaDao.findPauseBlocksByProduct(productId, rentedBlockIds)`). Ciclo roto con `@Lazy RentService`.

**Hibernate / JPA:**
- `Block.product` `@ManyToOne(LAZY, optional=false)` — FK como **entidad**, no `Long productId` pelado.
- `createBlock` usa `em.getReference(Product.class, productId)`.
- Queries de exclusión JPQL con `b.id NOT IN :rentedBlockIds`, rama separada para lista vacía (`IN ()` no válido).

**Preguntas anticipadas:**
- *¿Por qué `BlockDao` recibe `rentedBlockIds`?* One-table-one-DAO: `rents` lo dueña `RentDao`.
- *¿Cómo distinguís pausa manual de block de rent?* El de rent está referenciado por un `Rent`; se excluyen por id.

## Métodos de pago por publicación — `PaymentPreference` + CBU
- `PaymentPreference`: `CASH/BANK_TRANSFER/BOTH` (sin `NONE`). El mapeo de los dos checkboxes al enum vive en `PaymentPreference.of(boolean, boolean)` — **SSOT**, no en el controller/JSP.
- Validator `@ValidProductPaymentMethods`: exige ≥1 método y, si ofrece transferencia, exige CBU del provider (`providerHasCbu` es contexto servidor).
- `Product.paymentPreference` `@Enumerated(STRING)`; V52 agrega columna `VARCHAR(16) NOT NULL DEFAULT 'BANK_TRANSFER'` + CHECK `IN ('CASH','BANK_TRANSFER','BOTH')`.

**Preguntas anticipadas:**
- *¿Dónde se mapean los checkboxes al enum?* `PaymentPreference.of(cash, bankTransfer)`, no el controller ni la JSP.
- *¿Por qué CBU solo a veces?* Dejó de ser prerequisito global; solo si esa publicación ofrece transferencia.
- *¿Por qué CHECK si ya está `@Enumerated`?* Defensa en profundidad a nivel DB.
