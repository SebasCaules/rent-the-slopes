# Vertical audit — RENTS slice

**Scope:** rent request flow, dashboard, manage view, payment, reminders/cron, `RentStatus` state machine.
**Commit:** `d005ce61` · branch `main` · 2026-06-03.
**Convention:** `S=schema · L=layering · A=auth · M=model/services · V=view · T=tests · B=bug · C=correctness · I=infra`.

---

## Tabla resumen

| ID | Sev | Categoría | Finding | Archivo:línea |
|---|---|---|---|---|
| C-R1 | Bajo | C (lógica) | `DateRangeValidator` rechaza rangos de 1 día (`start == end`) por usar `isBefore` en vez de `!isAfter` | `webapp/.../validators/DateRangeValidator.java:19` |
| C-R2 | Bajo | C (consistencia) | `RentForm.endDate` no tiene `@FutureOrPresentDate` (solo `startDate`); ranges con `endDate` pasada pasarían el validador de fechas si la `start` fuera presente y se compara contra la actual de manera relajada | `webapp/.../form/RentForm.java:25-30` |
| L-R3 | Bajo | L (DTOs) | `RentManageView` expone la entidad `Product` viva (Hibernate-managed) al JSP, junto con `Price`. Viola la idea de "DTO listo para consumir" (`docs/domain-and-layering.md`) | `service-contracts/.../dto/RentManageView.java:33,59,82` |
| L-R4 | Bajo | L (dead code) | `webapp.dto.RentData` está duplicada con `services.dto.RentData` y NO se referencia en ningún `.java/.jsp/.tag` — basura commiteada | `webapp/.../webapp/dto/RentData.java:1-77` |
| L-R5 | Bajo | L (layering) | `RentServiceImpl` decora `confirmReturn`, `cancelPayment`, `expirePayment`, `expireRent` con `@Transactional` (correcto) pero el helper `computeProgressBar`, `computePricePerDay` realizan trabajo presentacional dentro del service (lista de strings "active/done/error/future" para el JSP). Está en el límite — argumentable. | `services/.../RentServiceImpl.java:507-512,661-697` |
| M-R6 | Medio | M (modelo) | Todos los campos sensibles de `Rent` (`status`, `paymentImage`, `paymentMethod`, `totalPrice`, etc.) NO tienen setters — bien. PERO `reminderSent` y `returnReminderSent` se mutan con `UPDATE` HQL (`markReminderSent`, `markReturnReminderSent`) que NO refresca el entity en el primer-level cache. Si el mismo tx vuelve a leer el `Rent`, sigue con `reminderSent=false`. Hoy no rompe (el cron lee por query nueva), pero es trampa para futuros consumidores. | `models/.../Rent.java:53-57,92-93` · `persistence/.../RentJpaDao.java:96-107` |
| M-R7 | Alto | M (race / TOCTOU) | El re-check `rentDao.hasConflictingRent` está dentro de la tx de `createRent` (M-06 en comentario) — bien. PERO la query usa READ_COMMITTED por default; dos requests concurrentes leen "no overlap" antes de que ninguno inserte. Sin un `SELECT ... FOR UPDATE` sobre `product_id` ni una `UNIQUE` por (`product_id`, rango), siguen pudiendo crear blocks pisados. Fix: lock pesimista sobre la fila del producto o un constraint exclusión `daterange` (PostgreSQL) | `services/.../RentServiceImpl.java:120-128` · `persistence/.../RentJpaDao.java:51-64` |
| C-R8 | Medio | C (cron idempotencia) | `sendUpcomingRentReminders` Paso 1 (auto-expire) marca el status ANTES del `@Async` `sendRentExpired` — pero el filtro de la query (`findRentsByStatusesAndBlockFrom`) NO excluye los que ya fueron expirados por una corrida previa del mismo día. Si la cron corre dos veces en el día (manualmente / fallo de scheduler), las que estuvieron `PENDING→EXPIRED` se volverían a procesar (status mismatch → trigger nuevo loop). Actualmente protegido porque el predicado pide `nonFinal` IN; tras la transición la fila YA no está en `nonFinal`, así que no se re-emite. OK pero la propiedad clave (NO doble notif) merece test explícito | `services/.../RentServiceImpl.java:358-369` |
| C-R9 | Medio | C (semántica `expireRent`) | `expireRent` transiciona `PAYMENT_ACCEPTED → EXPIRED`. NO se llama desde ningún lado del código actual (el cron solo expira PENDING/APPROVED/PAYMENT_PENDING, no PAYMENT_ACCEPTED). Es código muerto / método del contrato `RentService` sin caller. Confunde la máquina de estados — pa la cátedra es una arista. Audit `ad-hoc/rent-lifecycle-backend-audit.md` ya lo había marcado. | `service-contracts/.../RentService.java:67` · `services/.../RentServiceImpl.java:327-330` |
| C-R10 | Medio | C (transición huérfana) | `RentStatus.RETURN_LATE` está declarado y mapeado en `computeProgressBar` y dashboard (`EXPIRED` category) pero NINGÚN transition lo emite. El cron actual no transiciona `RETURN_PENDING → RETURN_LATE` ni emite mail. Si la idea es que sea estado real, falta el job; si es vestigio, hay que eliminarlo del enum. | `models/.../enums/RentStatus.java:20` · todo el repo (sin `RentStatus.RETURN_LATE` excepto switch defensivo) |
| A-R11 | Medio | A (CSRF disabled — fuera de scope per directiva) | (no incluido) | — |
| V-R12 | Medio | V (XSS atributos data-\*) | `rent-action-panel.tag` inyecta strings i18n en atributos `data-*` SIN `fn:escapeXml`: `data-accept-msg`, `data-reject-msg`, `data-msg`, `data-cta`, `data-sending`, `data-reset`, `data-cancel-msg`, etc. Hoy seguro porque las keys son app-controlled, pero si una traducción contiene `"` rompe el HTML; defensa en profundidad es trivial | `webapp/.../tags/rent-action-panel.tag:64-70,125-126,237-241,275-276,403-405,471-472,544-545` |
| V-R13 | Bajo | V (i18n / pluralización) | `dashboard.counter.filtered=Mostrando {0} de {1} reservas` no usa `ChoiceFormat` aunque {0}=1 ⇒ "1 reservas" — error del enunciado i18n. Mismo riesgo en `manage.step1.panel.summary` (`{2} días` sin choice). El proyecto canónicamente usa `choice` (`docs/views-and-jsp.md`) | `webapp/.../i18n/messages*.properties:1215,550` |
| V-R14 | Bajo | V (consistencia UI) | `rent-card.tag:170-179` POST de accept/reject `/rents/{id}/respond` directamente desde el dashboard SIN modal de confirmación (vs todas las otras acciones en `manage.jsp` que sí lo tienen). UX inconsistente para acción irreversible | `webapp/.../tags/rent-card.tag:168-181` |
| V-R15 | Bajo | V (i18n hardcoded) | `<c:out value="${view.totalDays}"/>d` (sufijo "d" hardcodeado, no traducible) en `rent/manage.jsp:866` | `webapp/.../views/rent/manage.jsp:866` |
| T-R16 | Medio | T (cobertura) | `RentServiceImplTest` tiene 132 tests pero NO cubre explícitamente: (a) idempotencia de `sendUpcomingRentReminders` con dos corridas seguidas; (b) `cancelRent` por provider vs renter — efecto sobre `cancelledByProvider` flag del mail; (c) TOCTOU dentro de `createRent` (el re-check `hasConflictingRent`); (d) que el `transition` lanza `InvalidRentStateException` para cada combinación inválida (state-machine matrix incompleta) | `services/.../RentServiceImplTest.java` |
| T-R17 | Medio | T (cobertura cron) | El cron job `sendUpcomingRentReminders` se ejecuta vía `@Scheduled` pero el test directo de `markReminderSent` antes del `@Async` (la propiedad clave que rescata del bug §4.1 #9 TP2) no está cubierto — falta test que demuestre que un fallo SMTP simulado deja la fila ya flag-eada (acceptamos perder un reminder, NO doble mail) | `services/.../RentServiceImplTest.java` |
| L-R18 | Alto | L (controller invoca dos services + arma vista) | `DashboardController.myRents` llama `rentService.buildRenterDashboardView(...)` y a la vez `reviewService.findReviewableRentIds(...)` y los mete en el modelo. La regla "single service call" no aplica acá, pero la composición — la idea de "qué rents son reseñables" es regla de dominio que cruza `Rent` y `Review`. Aunque `findReviewableRentIds` ya vive en service (no es lógica de controller), el controller decide la orquestación. Mejor sería que `buildRenterDashboardView` ya devuelva los IDs reseñables como parte del DTO (encapsular) | `webapp/.../controller/DashboardController.java:39-44` |
| C-R19 | Bajo | C (default Currency) | `RentData.of(...)` hace `rent.getCurrency() != null ? rent.getCurrency() : Currency.ARS`. Si la columna NOT NULL del DDL ya garantiza no-null (sí, `Rent.currency` `@Column(nullable=false)`), el fallback ARS oculta un bug si entra. Eliminar o lanzar | `service-contracts/.../dto/RentData.java:70` · `models/.../Rent.java:62-64` |
| L-R20 | Bajo | L (filtro estado en BlockJpaDao) | `BlockJpaDao.getBlocksByProduct` filtra por `RentStatus IN (PENDING, APPROVED, PAYMENT_PENDING, PAYMENT_ACCEPTED)` — duplica conocimiento de la state machine en una capa que no debería conocerlo (el filtro debería resolverse en `RentService.findActiveByProduct`). Es bocadito de lógica de dominio en el DAO | `persistence/.../BlockJpaDao.java:49-62` |
| M-R21 | Bajo | M (return type) | `RentServiceImpl.computePricePerDay(Rent)` recibe un `Rent` entity (no un id). Las "guidelines" del proyecto (`docs/guidelines.md`) piden que public service methods reciban ids; este es público vía interface. Reutilizable internamente pero la firma viola la convención. | `service-contracts/.../RentService.java:118` |

---

## Detalle de hallazgos

### M-R7 — Race / TOCTOU residual en `createRent` (Alto)

`RentServiceImpl.createRent` (`services/.../RentServiceImpl.java:120-128`) re-chequea el conflicto **dentro** de la tx:

```java
if (rentDao.hasConflictingRent(productId, startDate, endDate)) {
    LOGGER.warn(...);
    throw new ConflictException(...);
}
final Block block = blockService.createBlock(startDate, endDate, productId);
final Rent created = rentDao.createRent(...);
```

`hasConflictingRent` es un `SELECT COUNT(*)` (`persistence/.../RentJpaDao.java:51-64`). Bajo READ_COMMITTED (default), dos tx concurrentes T1 y T2 ambas ven 0 conflictos antes de insertar; ambas `createBlock` + `createRent` con el mismo rango → double-booking.

El comentario M-06 en `RentServiceImpl.java:120-123` reconoce el TOCTOU del validador pero asume que el re-check dentro de la tx lo cierra. Bajo READ_COMMITTED ni SERIALIZABLE-no-default esto NO se garantiza. Falta:
- `SELECT ... FOR UPDATE` del row del producto (lock pesimista), o
- Constraint de exclusión PostgreSQL con `tstzrange`, o
- `SERIALIZABLE` isolation en `createRent`.

**Fuente PAW:** `docs/anti-patterns.md` (correcciones-cohorte) §4.1 — race conditions no marcadas pero `wiki/concepts/hibernate-jpa.md` ⚠️ (no leído, citar como genérico). `correcciones-cohorte.md` §3.1 #5 (N+1 / locking implícito).

**Fix mínimo:** envolver `hasConflictingRent` + `createBlock` + `createRent` en un advisory lock por `product_id` (PostgreSQL `pg_advisory_xact_lock(product_id)`) — costo bajo, funciona en HSQLDB también (con fallback). Test: lanzar dos threads y assertar 1 success + 1 `ConflictException`.

### L-R18 — Composición cross-service en controller (Alto)

`DashboardController.myRents` (`webapp/.../controller/DashboardController.java:39-44`):

```java
final RentDashboardView view = rentService.buildRenterDashboardView(loggedUser.getId(), ...);
final Set<Long> reviewableRentIds = reviewService.findReviewableRentIds(loggedUser.getId(), view.getRents());
return renderDashboard(view, selectedTab, reviewableRentIds, ...);
```

El controller invoca **dos** services y compone la respuesta. `findReviewableRentIds` es una regla cross-domain (`Rent`+`Review`). Aunque la regla está bien encapsulada en `ReviewService`, el controller decide el orden y junta — esto entra en "lógica de orquestación en controller" castigada por la cátedra (`docs/correcciones-cohorte.md` §2.1 — `DashboardController.computeReviewableRentIds` fue marcado en TP1; ya se movió la *lógica*, pero la *orquestación* sigue).

**Fix:** que `buildRenterDashboardView` reciba `reviewService` (o que `RentDashboardView` exponga `reviewableRentIds` resuelto por el service que arma la vista).

**Reincidencia TP1:** sí. Hint para la cátedra: `"Esto ya se marcó en la primera entrega"` (`docs/correcciones-cohorte.md` "Reincidencia = penalización doble").

### M-R6 — `markReminderSent` con UPDATE HQL no refresca cache (Medio)

`RentJpaDao.markReminderSent` ejecuta `UPDATE Rent r SET r.reminderSent = TRUE WHERE r.id = :id` (`persistence/.../RentJpaDao.java:96-100`). Esto bypasea el first-level cache: si dentro de la misma tx alguien hace `em.find(Rent.class, id)`, sigue obteniendo `reminderSent=false`. Lo mismo `markReturnReminderSent`. Hoy no rompe porque `RentServiceImpl.sendUpcomingRentReminders` itera resultados de queries frescas; tampoco hace `em.find` post-UPDATE. Pero es trampa: si mañana alguien hace `findById(rentId).isReminderSent()` en la misma tx → bug silencioso. Fix: `em.refresh(rent)` después del update, o exponer un setter en `Rent` y persistir el cambio via dirty-checking.

**Fuente PAW:** `docs/correcciones-cohorte.md` §4.1 #8 — tests Hibernate sin `em.flush()` cita problema relacionado de cache desincronizado.

### V-R12 — XSS defensivo en `data-*` (Medio)

`rent-action-panel.tag` inyecta i18n en atributos sin `fn:escapeXml`:

```html
<span id="manage-i18n"
      data-accept-msg="${confirmAcceptMsg}"
      data-reject-msg="${confirmRejectMsg}"
      data-accept-cta="${ctaAccept}"
      ...>
```

(`webapp/.../tags/rent-action-panel.tag:64-70`). Hoy los valores son keys i18n controlled by app code → no inyección. Pero la regla canónica (`docs/views-and-jsp.md` §XSS) es **siempre** envolver en `<c:out>` o `fn:escapeXml`. Si una traducción incluye `"` rompe el atributo; si incluye `</span><script>` puede romper el JSP. Caro fix: trivial (`${fn:escapeXml(confirmAcceptMsg)}`). Findings similares en al menos 8 lugares más del mismo file.

**Reincidencia TP1:** sí — `docs/correcciones-cohorte.md` §3.1 #3 XSS sin `<c:out>`.

### C-R8 — Cron idempotencia auto-expire (Medio)

`sendUpcomingRentReminders` Paso 1 (`RentServiceImpl.java:358-369`) itera `findRentsByStatusesAndBlockFrom([PENDING, APPROVED, PAYMENT_PENDING], target)` y para cada uno hace `updateStatus → sendRentExpired`. Tras el update, la fila sale del filtro, así que una segunda corrida del mismo día no la re-emite. Pero `sendRentExpired` es `@Async` y se ejecuta en otro thread; si ese fallo silencioso ocurre, NO hay reintento — perdemos un mail. Documentado en el comentario del Paso 2, pero NO en el Paso 1. Recomendar mismo patrón "build payload first, then update, then async".

**Fuente:** comentario del propio `RentServiceImpl.java:382` "Build the payload (which may throw synchronously for a malformed rent) first, so a bad payload does NOT flag the row" — ese cuidado existe en Paso 2 (markReminderSent) pero NO en Paso 1 (auto-expire).

### C-R9 / C-R10 — `expireRent` muerto + `RETURN_LATE` huérfano (Medio)

- `RentService.expireRent(rentId)` está en el contrato pero **ningún** caller real (controller, cron, otro service) lo invoca. Es vestigio. El cron solo expira PENDING/APPROVED/PAYMENT_PENDING — `PAYMENT_ACCEPTED → EXPIRED` no ocurre en producción. Eliminar del contrato + impl.
- `RentStatus.RETURN_LATE` está en `EXPIRED` dashboard category y en `computeProgressBar` pero **ninguna transición lo emite**. Si la intención es que sea estado real, falta job. Si no, eliminar del enum.

**Fuente:** `0_Plans/audits/ad-hoc/rent-lifecycle-backend-audit.md` ya lo había marcado (citado en `0_Plans/CATALOG.md`).

### T-R16 / T-R17 — Cobertura de tests de service (Medio)

Faltan tests críticos para flujos cátedra-graded:
- `sendUpcomingRentReminders` idempotente: ejecutar la cron dos veces, assertar que reminders se mandan UNA sola vez por rent (verificación con mock counter de calls a `emailService.sendRentReminder`).
- `markReminderSent` se invoca ANTES de `sendRentReminder` (el bug pattern de TP2 #9, infinite mails — `docs/correcciones-cohorte.md` §4.1 #9).
- `cancelRent`: assertar `cancelledByProvider=true` cuando `userId == providerId`, y false en el caso renter.
- `createRent` con `Product` no-`ACTIVE` → `ConflictException` (sí está cubierto por test general, verificar).
- State-machine matrix: para cada combinación `(currentStatus, transitionAttempt)` que NO es válida, assertar `InvalidRentStateException`.

---

## Cruces con audits previos

- **`audits/ad-hoc/rent-lifecycle-backend-audit.md`** (citado en `0_Plans/CATALOG.md`) ya levantó: `RETURN_LATE` no emitido, `expireRent` muerto, ambigüedad `EXPIRED`, plan `disambiguate-expired-rent-status` aún vivo. Confirmado en este audit (C-R9, C-R10).
- **`audits/2daEntrega/ESTADO.md`** (vivo): tiene A-14 `product_images` como pendiente. Este audit no toca product_images directamente, pero `RentServiceImpl.hydrateProductImages` consume `productImageService.findByProductIds` (productos de los rents) — depende del modelo correcto, no detecta findings nuevos en esa intersección.
- **`docs/correcciones-cohorte.md` §2.1 (Grupo 10 TP1):** la línea "Lógica de negocio en controllers" tenía `DashboardController.computeReviewableRentIds` marcado. La *implementación* fue movida a `ReviewService.findReviewableRentIds` (bien), pero la *orquestación* de "armar la vista del dashboard combinando rent + review-eligibility" sigue en el controller (L-R18). Es media-reincidencia.
- **`docs/anti-patterns.md`** §3.1 #2 (ownership manual en controllers): NO aplica — el slice usa `@PreAuthorize("@rentAccessHandler...")` correctamente en TODOS los endpoints de rents (incluyendo `/products/{id}/rent` con `canCreateRent`). Es el patrón canónico de la cátedra. 

---

## Calificación slice RENTS

| Dimensión | Estado |
|---|---|
| Ownership declarativa (`@PreAuthorize`) | ✔ Bien implementado vía `RentAccessHandler` |
| State machine consistente | ⚠ `expireRent` muerto + `RETURN_LATE` huérfano + `EXPIRED` ambiguo |
| `@Async` + lazy materializado | ✔ Payload materializa simple-fields antes del dispatch |
| Idempotencia cron | ⚠ Paso 1 sin patrón "build-then-flag-then-async"; sin tests |
| Locale del mail = destinatario | ✔ `recipient.getPreferredLanguage()` via `RentEmailPayload.{providerLocale,renterLocale}` |
| TOCTOU `createRent` | ⚠ Re-check pero sin lock pesimista; vulnerable bajo concurrencia |
| Total days single source of truth | ✔ `computeTotalDays` único + usado en email y view |
| Paginación 1+1 | ✔ `fetchByIds` con `JOIN FETCH` |
| XSS en JSP | ⚠ Strings i18n en `data-*` sin `fn:escapeXml` (V-R12) |
| Lógica en JSP/JS | ✔ JS solo presentación |
| `<c:url>` / `<spring:message>` | ✔ Consistente |
| Tests cobertura | ⚠ Faltan idempotencia cron + matrix state-machine |
| Dead code | ⚠ `webapp.dto.RentData` duplicado sin uso |

---

## Recomendación de prioridad

1. **M-R7 (TOCTOU createRent)** — Alto, fix mediano con advisory lock.
2. **L-R18 (orquestación cross-service en controller)** — Alto, reincidente TP1, fix barato.
3. **V-R12 (XSS defensiva data-\*)** — Medio, fix trivial replace + escapeXml.
4. **C-R9/C-R10 (expireRent muerto + RETURN_LATE huérfano)** — Medio, limpieza.
5. **T-R16/T-R17 (tests idempotencia cron + state matrix)** — Medio, ampliar suite existente.
6. **C-R8 (auto-expire patrón build-then-flag)** — Medio, alinear Paso 1 con Paso 2.
7. **L-R4 (`webapp.dto.RentData` dead)** — Bajo, borrar archivo.
8. **C-R1 (DateRangeValidator 1-day rent)** — Bajo si UX permite 1-day, fix `!isAfter`.
9. Resto: bajos.
