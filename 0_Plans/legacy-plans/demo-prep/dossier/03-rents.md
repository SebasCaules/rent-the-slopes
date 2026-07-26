# 3. Ciclo de vida de la reserva (Rent)

> 🏠 [Índice del dossier](../DEMO_DOSSIER.md) · 📂 [Archivos referenciados](archivos-referenciados.md) · 🧩 [Parte A — Hibernate/JPA](00-hibernate-jpa.md). Citas como `Archivo.java:línea`.

## Crear solicitud — de catálogo a `Rent` PENDING, con lock anti doble-reserva
**Endpoints / capas:** `POST /products/{id}/rent` → `ProductController.rentProduct` (`@PreAuthorize canCreateRent`) → `RentService.createRent` (`RentServiceImpl.java:122-189`) → `RentJpaDao.createRent`.

**Qué pasa en el back:**
- **Lock pesimista (M-R7):** `getProductByIdForUpdate` → `em.find(Product.class, id, PESSIMISTIC_WRITE)` = `SELECT ... FOR UPDATE` (`ProductJpaDao.java:136-141`). Serializa los `createRent` concurrentes del mismo producto.
- Guards: producto `ACTIVE` (`:134-138`), provider no deshabilitado (`:140-144`), pickup spots activos (`MissingPickupSpotException`, `:150-154`) y `pickupSpotId` ofrecido (`:156-162`).
- **Re-check TOCTOU (M-06):** el solapamiento lo valida el form fuera de la tx; se re-verifica `rentDao.hasConflictingRent(...)` **dentro** del `@Transactional` antes de persistir (`:164-172`).
- **Snapshots:** la `Rent` guarda snapshot de `product.getPaymentPreference()`, total/`Currency`/`Price`. Pickup spot elegido → `em.getReference(PickupSpot.class, pickupSpotId)` en `rents.pickup_spot_id` (V57).
- Email diferido: payload dentro de la tx, envío `@Async` con `afterCommit`.

**Validators del form (`RentForm`):** `@ExistingProductId`, `@FutureOrPresentDate`, `@ValidDateRange`, `@ValidRentAvailability` (no solape), `@NotSelfProvider`, `@NotNull pickupSpotId`.

**Hibernate / JPA:**
- `LockModeType.PESSIMISTIC_WRITE` funciona incluso en la primera reserva (la fila del producto existe).
- `hasConflictingRent` es `COUNT` JPQL navegando `r.block.blockFrom/blockTo`, excluye `CANCELLED`/`PAYMENT_CANCELLED`.
- DAO recibe **ids** y resuelve referencias con `em.getReference` antes de `new Rent(...)`.

**Preguntas anticipadas:**
- *¿Cómo evitan dos reservas para las mismas fechas?* Lock pesimista sobre el producto + re-check `hasConflictingRent` dentro de la misma tx.
- *¿Por qué el lock es sobre el producto y no sobre los blocks?* La fila del producto siempre existe → cubre también la primera reserva.
- *¿El validator de solape no alcanza?* No: corre fuera de la tx (TOCTOU). Por eso se re-chequea adentro.

## Máquina de estados `RentStatus`
- Valores (`RentStatus.java:8-19`): `PENDING/APPROVED/PAYMENT_PENDING/RETURN_PENDING` (ACTIVE), `PAYMENT_ACCEPTED/RETURNED` (FINISHED), `REJECTED/CANCELLED/PAYMENT_CANCELLED` (REJECTED), `EXPIRED/PAYMENT_ACCEPTANCE_EXPIRED/RETURN_LATE` (EXPIRED).
- Guard genérico `transition(rentId, expected, next)` (`:380-390`): re-lee, compara `status==expected`, si no → `InvalidRentStateException` (→ 409); si sí → `applyStatus` (1 UPDATE JPQL).
- `cancelRent` no usa `transition` porque acepta **dos** estados de partida (`PENDING`/`APPROVED`).
- Por el cron: `PENDING|APPROVED→EXPIRED`, `PAYMENT_PENDING→PAYMENT_ACCEPTANCE_EXPIRED`, `RETURN_PENDING→RETURN_LATE`.
- **Ola reciente:** `V58` eliminó `PAYMENT_EXPIRED` (estado huérfano); 0 referencias hoy.

**Hibernate / JPA:**
- `applyStatus` hace `UPDATE Rent r SET r.status=:status` y luego `em.find` para devolver la entidad fresca (un bulk-update JPQL no actualiza el first-level cache).

**Preguntas anticipadas:**
- *¿Dónde validan las transiciones?* En el service, vía `transition()` con `expected`/`next`.
- *¿Por qué `cancelRent` no usa `transition`?* Acepta dos estados de partida; el guard genérico soporta uno.
- *¿`UPDATE` JPQL no deja la entidad stale?* Por eso `applyStatus` re-lee con `em.find`.

## Aceptar/rechazar + pagar + confirmar pago
- **Respond** (`@PreAuthorize canAccessAsProvider`): `respondToRent` → `approveRent`/`rejectRent` + mail al renter `afterCommit`.
- **Gate de aprobación según snapshot:** `approveRent` exige CBU del provider **solo si** el snapshot del rent `acceptsBankTransfer()` → `ProviderCbuRequiredException`/409. Una reserva cash-only no necesita CBU.
- **Pagar:** `initiatePayment` valida `status==APPROVED`; `UPLOAD` crea imagen restringida del comprobante, `CASH` sin imagen; ambos hacen un **único** `updatePaymentAndStatus`.

**Hibernate / JPA:**
- `updatePaymentAndStatus`: **1 solo UPDATE JPQL** que setea `paymentImage`+`paymentMethod`+`status` (reemplazó 3 UPDATEs).

**Preguntas anticipadas:**
- *¿Por qué el gate de CBU mira el snapshot y no el producto actual?* El producto pudo cambiarse; lo pactado es el snapshot.
- *¿Cuántas queries hace declarar el pago?* Una de escritura (1 UPDATE) + el re-read del estado.

## Vista de gestión (`manage.jsp` / `RentManageView`) — barra de progreso 6 nodos
- Todo lo computa `RentService.buildRentManageView` (`:685-764`); el controller es un one-liner y la JSP no razona dominio.
- **`computeTotalDays`** (SSOT, inclusivo `+1`): `DAYS.between(from,to)+1`; alimenta también el email.
- **Barra de progreso:** `computeProgressBar(status)` → `List<ProgressNodeState>` (DONE/ACTIVE/FUTURE/ERROR); la JSP solo mapea cada estado a su clase CSS.
- **Materialización del `selectedPickupSpot` lazy dentro de la tx:** se fuerza `selectedSpot.getDescription()` antes de devolver el DTO → evita `LazyInitializationException` en la vista.

**Preguntas anticipadas:**
- *¿Por qué el progress bar devuelve un enum y no clases CSS?* Separación de capas: el service da `ProgressNodeState`, la vista mapea a CSS.
- *¿Por qué tocan `getDescription()` del spot a propósito?* Para materializar el proxy lazy mientras la sesión sigue abierta.
- *¿Por qué re-hidratan el producto si viene en el rent?* `Product.imageIds` es `@Transient`; el fetch lo deja vacío.

## Dashboard de reservas — tabs por estado, paginación, 1+1, batch hydration
- Counts por categoría en **una query** con `SUM(CASE WHEN ...)` (`RentJpaDao.java:376-411`).
- Clamp de página con el count ya en mano (`?page=999` → última con resultados).
- **Paginación 1+1:** `findDashboardRentsAs(Renter|Provider)`: native query de ids paginados → `fetchByIds` con `JOIN FETCH` (product+provider+block+renter).
- **Batch hydration de imágenes:** `assembleRentData` resuelve los image ids de todos los productos en una sola `findByProductIds` (evita N+1).

**Preguntas anticipadas:**
- *¿Cómo paginan con relaciones sin traer toda la tabla?* Modelo 1+1: ids paginados + `JOIN FETCH WHERE id IN`.
- *¿`?page=999` rompe?* No, clamp a la última página con el count disponible.
- *¿N+1 en las imágenes de las cards?* No, batch único `findByProductIds`.

## Crons — reminders 24h, auto-expire, `RETURN_PENDING→RETURN_LATE` (idempotentes)
- Un único job `@Scheduled(cron="0 0 8 * * *")` `sendUpcomingRentReminders` (`:420-519`), `@Transactional`.
- **Paso 2 (pickup reminder):** marca el flag `reminder_sent` **ANTES** del dispatch `@Async` (mark-before-send), porque el envío fire-and-forget nunca surface su fallo SMTP. **Paso 3:** flag separado `return_reminder_sent`. Pasos 1 y 4 idempotentes por construcción (la transición saca la fila del filtro).
- Cada paso: `buildEmailPayload` (síncrono) → marca/transiciona → `afterCommit(@Async send)`.

**Hibernate / JPA + `@Async`/`afterCommit`:**
- El `@Async` recibe locale/datos planos (payload), nunca entidades lazy.
- `afterCommit` no manda mail si la tx hace rollback.
- Batch de providers (`providersByIdFor`) anti-N+1.

**Preguntas anticipadas:**
- *¿Por qué marcan el flag antes de mandar el mail?* El envío `@Async` nunca llega al `catch`; marcar después reenviaría en cada tick.
- *¿Por qué dos flags?* Una reserva recibe pickup-reminder al inicio y return-reminder al final; con un flag único se mandarían infinitos.
- *¿`@Async` no rompe con lazy?* El payload trae renter/provider materializados; el thread async solo lee planos.

## Entidad `Rent`
- `@ManyToOne(LAZY)` a product/block/renter/paymentImage/price/selectedPickupSpot; snapshots escalares (`totalPrice`, `currency`, `paymentMethod`, `paymentPreference` `@Enumerated(STRING)`).
- **`Block` es entidad aparte** (no fechas en `Rent`): permite JOINs de calendario/revenue contra `blocks` y que varios rents compartan un rango (`findRentedBlockIdsByProduct` usa `DISTINCT`).

**Preguntas anticipadas:**
- *¿Por qué todas las relaciones LAZY?* EAGER en cascada dispara cientos de queries al paginar.
- *¿Por qué `Block` separado?* JOINs de calendario/revenue + varios rents por rango.
- *¿`paymentPreference` columna y no FK?* Es un snapshot escalar; `selectedPickupSpot` sí es FK (entidad viva).

> **Nota (hallazgo N-02, [dictamen V7](../../audits/2daEntrega/V7/TODO_2daEntrega.md)):** `hasConflictingRent` excluye solo `CANCELLED`/`PAYMENT_CANCELLED`, y `rejectRent` no libera el block — una reserva **rechazada o expirada sigue bloqueando esas fechas**. Candidato a bug funcional (confirmar intención).
