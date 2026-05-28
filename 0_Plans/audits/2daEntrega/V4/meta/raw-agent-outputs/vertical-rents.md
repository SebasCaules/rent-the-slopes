# Dictamen forense — Vertical RENTS
Auditor: agente vertical (raíz a punta) · Commit: `0eb88155` · Branch: `main`
Scope: rent request, state machine, dashboard, blocks, pauses, availability, reminder cron

---

## Resumen ejecutivo

| Sev | ID | Hallazgo | Capa |
|-----|----|----------|------|
| CRITICO | C1 | `@Async` emails de rent sin try/catch + LOGGER.error — fallos SMTP se silencian | services |
| CRITICO | C2 | `SecurityContextHolder` en `NotSelfProviderValidator` (validator fuera de `webapp.auth`) | webapp/validation |
| CRITICO | C3 | N+1 en dashboard: `fetchByIds` no hace `JOIN FETCH p.images`; cada `RentData.of` dispara una query por rent | persistence |
| ALTO | A1 | Tests de Hibernate sin `em.flush()` antes de `JdbcTestUtils.countRowsInTable*` (TP2 §4.1 #8) | persistence/test |
| ALTO | A2 | Cobertura unhappy paths incompleta — `respondToRent` sin CBU, `sendUpcomingRentReminders` cuando SMTP tira | services/test |
| ALTO | A3 | `BlockServiceImplTest` no cubre `createManualBlock` (validación FECHA + ownership) ni `deleteManualBlock` — métodos con lógica real | services/test |
| ALTO | A4 | **Total days inconsistente** entre `buildRentManageView` (`+1`) y `buildEmailPayload` (`max(1, n)`) → JSP vs email muestran números distintos | services |
| ALTO | A5 | Race condition TOCTOU en `createRent` — `hasConflictingRent` solo se chequea en validador (fuera de transacción) | services |
| ALTO | A6 | Cron `sendUpcomingRentReminders` marca `reminderSent` **antes** de que el `@Async` realmente envíe el mail → si SMTP falla, no se reintenta | services |
| MEDIO | M1 | `RentManageView` y `RentData` exponen entidades JPA (`Product`, `Price`, `List<Image>`, `Location`) — fuga de capa modelo→view | service-contracts/dto |
| MEDIO | M2 | Inconsistencia: ACL declarativa (`rentAccessHandler`) para `/rents/**` pero ownership en service para `/products/{id}/pauses` y `/products/{id}/availability` | webapp/config |
| MEDIO | M3 | `RentRequestController.respond` redirige con `errors.hasErrors()` (debería re-render del form view) | webapp/controller |
| MEDIO | M4 | `BlockServiceImpl.createManualBlock` lanza `IllegalArgumentException` (genérica) cuando `blockFrom.isBefore(LocalDate.now())` — no mapeada por `GlobalExceptionHandler` → 500 | services |
| MEDIO | M5 | Pauses no chequea solape con rents activos al crear pausa manual | services |
| MEDIO | M6 | `RentJdbcDao.java` zombi (542 líneas comentadas) — basura del repo | persistence |
| MEDIO | M7 | `webapp/dto/RentData.java` duplicado y muerto (no se importa nunca) — basura del repo, ya marcado en V1/V3 sin remover | webapp/dto |
| BAJO | B1 | `ProductAvailabilityController.availability` usa `@RequestMapping(method=RequestMethod.GET)` en vez de `@GetMapping` (consistencia con el resto del vertical) | webapp/controller |
| BAJO | B2 | `RentResponseForm` no tiene `@ModelAttribute("rentResponseForm")` factory en el controller (los otros forms del mismo controller sí) | webapp/controller |
| BAJO | B3 | `Block.toString()` hace `product.getId()` sin null-check — riesgo bajo con proxy lazy huerfano | models |
| INFO | I1 | `RentRequestControllerAdvice.handleInvalidRentState` no agrega `@ResponseStatus` — redirect HTTP 302, mientras `GlobalExceptionHandler` lo mapea a 409 — códigos distintos por handler activo | webapp/controller |
| INFO | I2 | `RentEmailPayload` pasa entidades `User` (lazy) cruzando boundary `@Async`; los campos accedidos hoy son columnas regulares (seguro), pero código futuro puede tirar `LazyInitializationException` | service-contracts/dto |
| INFO | I3 | `Rent.price` (campo `@ManyToOne LAZY`) está mapeado pero **nunca se setea** en `createRent` — columna `price_id` siempre `NULL` | models / persistence |

Total: **3 críticos · 6 altos · 7 medios · 3 bajos · 3 info**.

---

## Detalle

### CRITICO C1 — `@Async` emails de rent sin try/catch — SMTP silente

**Archivo:** `services/src/main/java/ar/edu/itba/paw/services/EmailServiceImpl.java:135-207` (`sendRentRequest`), `:209-279` (`sendRentDecisionToRenter`), `:281-330` (`sendPaymentInitiated`), `:332-378` (`sendPaymentAccepted`), `:380-438` (`sendRentCancelled`), `:440-489` (`sendPaymentCancelled`), `:491-556` (`sendRentReminder`), `:558-617` (`sendRentExpired`), `:619-668` (`sendReturnInitiated`), `:670-728` (`sendReturnConfirmed`).

Los métodos arriba están anotados `@Async`. Ninguno envuelve la llamada a `send(...)` en `try { ... } catch (RuntimeException e) { LOGGER.error(...) }`. Si Gmail SMTP rechaza la conexión, falla el TLS, o el host está apagado, la excepción muere en el thread async — el request del usuario ya terminó, no hay propagación y nadie se entera.

Contrasta con métodos nuevos (admin) que sí envuelven: `EmailServiceImpl.java:783-797` (`sendAdminInvite`), `:878-892` (`sendProductRemovedByAdmin`), etc. La inconsistencia confirma que el equipo conoce la regla pero no la aplicó a los emails de rent.

**Referencias:**
- `docs/anti-patterns.md` §"@Async methods — exceptions vanish silently": *"`@Async` runs on a different thread. Exceptions are not propagated to the caller... Without the try/catch, a misconfigured SMTP host fails silently"*.
- `docs/architecture.md` §"@Async and ThreadLocal pitfalls": *"Exceptions thrown from @Async methods vanish silently unless you wrap the body in try { ... } catch (RuntimeException e) { LOGGER.error(...) }"*.
- `docs/correcciones-cohorte.md` §3.1 fila #8 — patrón castigado en TP1.

**Fix:** envolver el cuerpo de cada `send*` en try/catch como los métodos admin más nuevos.

---

### CRITICO C2 — `SecurityContextHolder` en `NotSelfProviderValidator`

**Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/NotSelfProviderValidator.java:50-56`.

```java
private Long resolveCurrentUserId() {
    final Authentication auth = SecurityContextHolder.getContext().getAuthentication();
    if (auth == null || !auth.isAuthenticated() || !(auth.getPrincipal() instanceof AuthUser)) {
        return null;
    }
    return ((AuthUser) auth.getPrincipal()).getUser().getId();
}
```

El validator vive en `webapp.validation.validators`, fuera de los lugares permitidos para tocar `SecurityContextHolder`. Además referencia directamente la clase implementación `AuthUser` — el doc explícitamente dice *"Controllers MUST NOT depend on AuthUser directly"* y la misma regla aplica al resto del proyecto.

**Referencias:**
- `docs/security.md` §"`SecurityContextHolder` — strict placement rule": la tabla lista solo `webapp.auth` y `CurrentUserAdvice` como ubicaciones permitidas. *"La cátedra penaliza `SecurityContextHolder` usage in services or sprinkled across controllers as inconsistency / layer violation"*.
- `docs/anti-patterns.md` §"Severidad: error conceptual grave" — "SecurityContextHolder fuera de webapp.auth o CurrentUserAdvice" es item del checklist negativo pre-entrega.

**Fix:** mover el `userId` al form (set explícito desde el controller via `@ModelAttribute`) o reemplazar el validator por un check en el service `createRent` que ya recibe `renterId` y el producto.

---

### CRITICO C3 — N+1 en dashboard: `JOIN FETCH p.images` ausente

**Archivos:**
- `persistence/src/main/java/ar/edu/itba/paw/persistence/RentJpaDao.java:441-454` (`fetchByIds`).
- `services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java:632-652` (`assembleRentData`).
- `service-contracts/src/main/java/ar/edu/itba/paw/services/dto/RentData.java:50-71` (`RentData.of` accede `product.getImages()`).
- `models/src/main/java/ar/edu/itba/paw/models/Product.java:79-86` (`@ManyToMany` LAZY).

`fetchByIds` hace `JOIN FETCH r.product p / p.provider / r.block / r.renter` pero NO incluye `p.images`. Cuando `RentServiceImpl.assembleRentData` itera la página (hasta 12 rents) y llama `RentData.of(rent, ...)` -> `product.getImages()`, cada llamada dispara una query a `product_images` + `images`. Para una página de 12 rents son ~24 queries extra. La tag `rent-card.tag` luego usa `rentData.productImages` para renderizar el carrusel.

**Referencias:**
- `docs/correcciones-cohorte.md` §4.1 #2: *"Paginación con relaciones sin modelo 1+1 — error conceptual grave"*. Castigado en grupos 3, 5, 13, 17 (corrector A) y 3, 4, 10, 17 (corrector B).
- `docs/correcciones-cohorte.md` §4.1 #3: EAGER en cascada de imágenes — mismo costo.

**Fix:** o agregar `LEFT JOIN FETCH p.images` en `fetchByIds`, o pre-cargar imágenes vía `ImageService` y mapearlas en memoria (la duplicación que produce `JOIN FETCH` con `OrderColumn` puede romper la paginación; probablemente la segunda opción es más segura).

---

### ALTO A1 — Tests de persistence sin `em.flush()` antes del assert

**Archivos:**
- `persistence/src/test/java/ar/edu/itba/paw/persistence/RentJpaDaoTest.java:107-134` (`testCreateRentReturnsRent`), `:340-355` (`testCreateRentDefaultsPaymentMethodToUpload`).
- `persistence/src/test/java/ar/edu/itba/paw/persistence/BlockJpaDaoTest.java:65-84` (`testCreateBlockReturnsBlock`).

`createRent` y `createBlock` usan `em.persist(...)` (DAO). El test luego hace `JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, ...)` — `jdbcTemplate` va al DataSource directo, no a la sesión Hibernate. Sin `em.flush()` antes del assert, el INSERT puede quedar en el first-level cache (depende del strategy IDENTITY el INSERT se manda eager, pero no es contrato del JPA — y para los `executeUpdate()` bulk no aplica).

Para `updateStatus / updatePaymentImage / updatePaymentMethod` el problema es menor porque `executeUpdate()` sí flushea, pero el patrón debería ser uniforme.

**Referencias:**
- `docs/correcciones-cohorte.md` §4.1 #8: *"Tests de Hibernate sin `em.flush()` antes del assert"*. Marcado en grupo 5 corrector B.

**Fix:** insertar `em.flush();` después del exercise en cada test de write.

---

### ALTO A2 — Cobertura incompleta de unhappy paths en `RentServiceImplTest`

**Archivo:** `services/src/test/java/ar/edu/itba/paw/services/RentServiceImplTest.java`.

- `respondToRent`: testea accepted y rejected, pero NO testea cuando provider no tiene CBU y `accepted=true` (debería propagar `ProviderCbuRequiredException` igual que `approveRent` directo).
- `sendUpcomingRentReminders`: testea "no rents" y "1 expira" y "1 reminder", pero NO testea el caso cuando `emailService.sendRentExpired` (dentro del `try/catch`) tira `RuntimeException` — el contador `expired` ya se incrementó porque el try abarca solo el call, no el contador (revisar líneas 329-336 de `RentServiceImpl`).
- `cancelRent`: no testea cuando renter intenta cancelar con estado `PAYMENT_PENDING` (debería ser `InvalidRentStateException`).

**Referencias:**
- `docs/testing.md` §"Required test coverage": *"One test per business rule that can reject the input"*.

---

### ALTO A3 — `BlockServiceImplTest` no cubre los métodos con lógica real

**Archivo:** `services/src/test/java/ar/edu/itba/paw/services/BlockServiceImplTest.java`.

Los tests cubren `createBlock`, `findById`, `getBlocksByProduct` — métodos delegantes triviales al DAO. NO cubren:

- `createManualBlock` (`BlockServiceImpl.java:73-84`) que:
  - llama `productService.getOwnedProduct(productId, requesterId)` -> ownership check.
  - valida `blockFrom.isBefore(LocalDate.now())` -> tira `IllegalArgumentException`.
- `deleteManualBlock` (`BlockServiceImpl.java:87-95`) que verifica ownership.
- `getBlockedDateRanges` que combina dos llamadas.
- `findManualBlockedRangesByProduct`.

Estos son exactamente los métodos que la regla *"Si el service solo llama al DAO y nada más, NO se testea. ... Solo se testean métodos de service que tienen lógica propia (validación, branching, mapeo, orquestación)"* manda testear. Los que se testean son los que NO debería testearse según `docs/testing.md` §"What to test in services".

---

### ALTO A4 — `totalDays` calculado distinto en `RentManageView` y `RentEmailPayload`

**Archivo:** `services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java`.

- `buildRentManageView`:511-513 — `totalDays = ChronoUnit.DAYS.between(blockFrom, blockTo) + 1`.
- `computePricePerDay`:430-432 — idem (`... + 1`).
- `buildEmailPayload`:667-669 — `totalDays = Math.max(1, ChronoUnit.DAYS.between(blockFrom, blockTo))` (sin `+ 1`).

Para un rent de `2026-06-01` -> `2026-06-02`:
- Manage view muestra **2 días** y `pricePerDay = total / 2`.
- Email muestra **1 día** y `pricePerDay = total / 1` (de hecho la rama `totalDays > 1` ni siquiera entra, usa `totalPrice` directo como `pricePerDay`).

El renter ve dos números distintos para "días de reserva" y "precio por día" entre la pantalla y el mail.

**Referencias:**
- `docs/domain-and-layering.md` §"Single Source of Truth": *"Every business rule must have a single authoritative implementation. The same rule must NOT be duplicated"*.

**Fix:** extraer `private static long inclusiveDays(Block block)` (o método en `Rent`/`Block`) y reusar.

---

### ALTO A5 — Race condition TOCTOU en `createRent`

**Archivos:**
- `webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/RentAvailabilityValidator.java:24` — `hasConflictingRent` corre **fuera** de la `@Transactional` del service.
- `services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java:88-101` (`createRent`) — NO re-chequea `hasConflictingRent` dentro de la transacción; crea Block + Rent sin guard.

Dos requests POST `/products/{id}/rent` concurrentes para el mismo producto y rango pueden ambos pasar validación (porque ninguna rent existe todavía) y ambas crear rents superpuestos. La tabla `blocks` y `rents` no tiene UNIQUE constraint que lo prevenga.

**Referencias:**
- `docs/forms-and-validation.md` §"Service-thrown business exceptions in lieu of validator": *"If a flow cannot be expressed as a constraint (e.g., concurrent state-machine race), the service throws a domain exception"*.
- `docs/domain-and-layering.md` §"Transactions": *"A service method represents a complete business operation and must: start and end the transaction; ensure consistency across multiple DAOs"*.

**Fix:** dentro de `createRent` (con `@Transactional`), re-chequear `hasConflictingRent` antes de crear el block, o usar SELECT ... FOR UPDATE en `hasConflictingRent`.

---

### ALTO A6 — Cron marca `reminderSent` antes de que el email salga

**Archivo:** `services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java:340-352`.

```java
for (final Rent rent : rentDao.findRentsByStatusAndBlockFrom(RentStatus.PAYMENT_ACCEPTED, target, false)) {
    try {
        emailService.sendRentReminder(buildEmailPayload(rent.getId()));
        rentDao.markReminderSent(rent.getId());   // <-- marca flag inmediatamente
        reminders++;
    } catch (final RuntimeException e) {
        LOGGER.error("Failed to send 24h reminder for rent {}", rent.getId(), e);
    }
}
```

`emailService.sendRentReminder` es `@Async` (sale del request thread, devuelve void inmediatamente). `markReminderSent` se ejecuta SIN saber si el SMTP realmente envió. Combinado con **C1** (no hay try/catch dentro del async), si Gmail falla el flag queda en `true` y el reminder nunca se reintenta.

**Referencias:**
- `docs/correcciones-cohorte.md` §4.1 #9 — *"Cron job sin flag idempotente que reenvía la misma notificación"*. El espíritu es opuesto (acá NO se reenvía cuando debería), pero la conclusión es la misma: el flag y el envío deben estar acoplados.

**Fix:** o hacer `sendRentReminder` síncrono y mover a thread pool del cron, o mover el `markReminderSent` dentro del `try` del propio `sendRentReminder` después de `mailSender.send(...)` exitoso.

---

### MEDIO M1 — DTOs filtran entidades JPA al view

**Archivos:**
- `service-contracts/src/main/java/ar/edu/itba/paw/services/dto/RentManageView.java:32,33,116-117` — expone `Product product`, `Price currentPrice`.
- `service-contracts/src/main/java/ar/edu/itba/paw/services/dto/RentData.java:21,77` — expone `List<Image> productImages`, `Location location`.

`rent/manage.jsp:219-223,386,859` usa `view.product`, `view.currentPrice.currency.symbol`, `view.currentPrice.currency.name()`. La JSP termina interpretando entidades JPA.

**Referencias:**
- `docs/domain-and-layering.md` §"DTOs / View Models": *"DTOs must be fully ready to be consumed by the view... must NOT: contain business logic; compute values; apply rules; depend on services or DAOs"*. Exponer la entidad rompe el contrato porque la entidad SÍ depende de la sesión y puede tener lazy fields.

**Fix:** proyectar a primitivos / DTOs delgados. Particularmente `currentPrice.currency.symbol` debería resolverse a un `String currencySymbol` antes de salir del service.

---

### MEDIO M2 — Inconsistencia ACL declarativa vs ownership en service

**Archivos:**
- `webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebAuthConfig.java:99-115` — declarative ACL via `rentAccessHandler` para `/rents/**`.
- `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/PausesController.java:51,62,75,85` — sin matcher específico, ownership solo dentro de `productService.getOwnedProduct(...)`.
- `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProductAvailabilityController.java:50` — idem.

`/rents/**` aplica el patrón declarativo (correcto). `/products/{id}/pauses` y `/products/{id}/availability` solo caen en `anyRequest().hasAnyRole("USER", "ADMIN")` y la primera barrera de ownership es runtime exception. La cátedra (TP1 nuestra §2.1) marcó esta misma incoherencia.

**Referencias:**
- `docs/correcciones-cohorte.md` §2.1 ("Código — Seguridad"): *"Ownership implementado manualmente dentro de los services en vez de centralizarse en la capa de seguridad. La validación de ownership tiene que ser declarativa"*.

**Fix:** agregar matchers en `WebAuthConfig` para `/products/{id}/pauses/**` y `/products/{id}/availability` invocando un `ProductAccessHandler.isOwner(...)` ya existente.

---

### MEDIO M3 — `respond` redirige sin re-render del form con errores

**Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/RentRequestController.java:103-117`.

```java
@PostMapping("/rents/{rentId}/respond")
public ModelAndView respond(@PathVariable("rentId") final Long rentId,
                            @Valid @ModelAttribute("rentResponseForm") final RentResponseForm form,
                            final BindingResult errors,
                            final RedirectAttributes redirectAttrs) {
    if (errors.hasErrors()) {
        redirectAttrs.addFlashAttribute("responseError", true);
        return new ModelAndView("redirect:/rents/" + rentId);
    }
    ...
}
```

`docs/forms-and-validation.md` §"Controller-side rules for forms" dice:
> *"On validation errors -> return the form view (NOT redirect — a redirect drops the model, including the errors)."*

El controller redirige aunque haya errores. El form tiene solo `@NotNull` sobre `Boolean accepted` — en la práctica los botones HTML siempre envían `accepted=true` o `accepted=false`, así que el error solo dispara si alguien hace bypass del UI. Aún así, el patrón es incorrecto.

---

### MEDIO M4 — `IllegalArgumentException` sin mapeo en `GlobalExceptionHandler`

**Archivo:** `services/src/main/java/ar/edu/itba/paw/services/BlockServiceImpl.java:77-79`.

```java
if (blockFrom.isBefore(LocalDate.now())) {
    throw new IllegalArgumentException("blockFrom must be today or in the future");
}
```

`IllegalArgumentException` no está en el `GlobalExceptionHandler` — cae al catch-all -> `error/500`. Esto debería ser una excepción de dominio o, mejor, la validación debería estar en `PauseForm` con `@FutureOrPresentDate` (ya está, así que la rama del service nunca se alcanza salvo bypass). El IAE es defensa en profundidad, pero el mensaje es para devs, no para usuarios.

**Referencias:**
- `docs/guidelines.md` §"Error Handling": *"Services throw domain exceptions. Controllers do not handle them directly"*.

---

### MEDIO M5 — Pauses no chequea overlap con rents activos

**Archivo:** `services/src/main/java/ar/edu/itba/paw/services/BlockServiceImpl.java:72-84`.

`createManualBlock` valida ownership y fecha pasada, pero NO valida que el rango de pausa no se solape con rents ya en estado activo (PAYMENT_ACCEPTED, etc.). Un proveedor puede crear una pausa sobre fechas que ya tienen rents firmes — la implementación creará un block, pero los rents preexistentes ya están comprometidos. Visualmente la cuenta no cuadra (la availability calendar mostraría la fecha como "rented" Y "paused" simultáneamente).

**Referencias:**
- `docs/domain-and-layering.md`: "todas las reglas de negocio viven en services" — un overlap con rent activo es regla de negocio.

**Fix:** llamar `rentService.hasConflictingRent(productId, blockFrom, blockTo)` dentro de `createManualBlock` y tirar excepción si overlap.

---

### MEDIO M6 — `RentJdbcDao` zombi comentado

**Archivo:** `persistence/src/main/java/ar/edu/itba/paw/persistence/RentJdbcDao.java` (44 líneas de comentarios; 542 líneas comentadas según la nota interna).

```java
// Implementación legacy JDBC reemplazada por RentJpaDao (migración a Hibernate...).
// Comentada en lugar de borrada para conservar referencia histórica.
```

**Referencias:**
- `docs/anti-patterns.md` §"Repository hygiene": *"Tests commented out (delete them or fix them)"*. Mismo principio para impl. Git ya guarda el historial.

**Fix:** `git rm persistence/src/main/java/ar/edu/itba/paw/persistence/RentJdbcDao.java`.

---

### MEDIO M7 — `webapp/dto/RentData.java` duplicado y muerto

**Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/dto/RentData.java` (77 líneas).

Ningún archivo del proyecto lo importa (`grep -rn 'ar.edu.itba.paw.webapp.dto.RentData' webapp/src/main/java/` = 0). Es un leftover del refactor donde el DTO se movió a `service-contracts`. Ya marcado en `0_Plans/audits/1eraEntrega/V1/alta/plan_14_A-DASH.md` y `0_Plans/audits/1eraEntrega/V3/TODO_1eraEntrega.md` línea 125 — **2 auditorías previas sin que se elimine**.

**Fix:** `git rm webapp/src/main/java/ar/edu/itba/paw/webapp/dto/RentData.java`.

---

### BAJO B1 — `@RequestMapping(method=GET)` en lugar de `@GetMapping`

**Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProductAvailabilityController.java:45`.

```java
@RequestMapping(value = "/products/{id}/availability", method = RequestMethod.GET)
```

Todos los demás controllers usan `@GetMapping`. La cátedra (TP1 nuestra §2.1) marcó como error grave los `@RequestMapping(...)` **sin** `method=`. Acá lo declara — no es bug — pero es inconsistencia de estilo dentro del mismo vertical (`RentRequestController` usa los shortcuts).

**Fix:** cambiar a `@GetMapping("/products/{id}/availability")`.

---

### BAJO B2 — Falta `@ModelAttribute("rentResponseForm")` factory

**Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/RentRequestController.java` (no aparece).

El controller declara `@ModelAttribute("initiatePaymentForm")` y `@ModelAttribute("reviewForm")` pero NO `@ModelAttribute("rentResponseForm")`. Spring instanciará por reflection — funciona — pero la convención del proyecto pide consistencia con los otros forms del mismo controller.

---

### BAJO B3 — `Block.toString()` puede romper sobre proxy huérfano

**Archivo:** `models/src/main/java/ar/edu/itba/paw/models/Block.java:65`.

```java
return "Block{id=" + id + ", productId=" + product.getId() + ...
```

Si Hibernate genera un proxy y luego la sesión se cierra, `product.getId()` puede tirar `LazyInitializationException` aunque típicamente `getId()` se resuelve sin trigger del proxy. Riesgo bajo, pero `Rent.toString()` (mismo módulo `Rent.java:107-109`) evitó la trampa al solo imprimir `id` y `status`.

---

### INFO I1 — Códigos HTTP distintos por handler activo en `InvalidRentStateException`

**Archivos:**
- `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/RentRequestControllerAdvice.java:16-22` — redirect 302 + flash attribute.
- `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/GlobalExceptionHandler.java:44-48` — `@ResponseStatus(CONFLICT)` -> 409.

El advice scoped a `RentRequestController` se aplica primero (Spring resolution), así que la respuesta para `RentRequestController` es 302 y para cualquier otro controller que tire `InvalidRentStateException` es 409. Es intencional pero confunde si alguien lee solo el global handler.

---

### INFO I2 — `RentEmailPayload` cruza entidades User por `@Async`

**Archivo:** `service-contracts/src/main/java/ar/edu/itba/paw/services/dto/RentEmailPayload.java:34-35`.

El payload contiene `User renter` y `User provider`. En `sendRentRequest` el async accede a `renter.getName() / getSurname() / getEmail() / cbu` — todos columnas regulares ya hidratadas. Sin embargo `User.profilePicture` (`@OneToOne LAZY`) y `User.favorites` (`@ManyToMany LAZY`) están en el mismo objeto. Si futuro código accede a esos campos dentro del async -> `LazyInitializationException`.

**Referencias:**
- `docs/correcciones-cohorte.md` §4.1 #1 — *"@Async accediendo a relaciones lazy sin materializar — error conceptual grave"*. Detectado en grupos 2, 3, 5 del corrector B.

**Fix defensivo:** cambiar payload a strings explícitos (`renterEmail`, `renterName`, `renterSurname`, `recipientLocale`) en vez de pasar la entidad.

---

### INFO I3 — Campo `Rent.price` mapeado pero nunca seteado

**Archivos:**
- `models/src/main/java/ar/edu/itba/paw/models/Rent.java:49-51` — `@ManyToOne(LAZY) @JoinColumn(name="price_id") private Price price;`.
- `persistence/src/main/java/ar/edu/itba/paw/persistence/RentJpaDao.java:38-46` (`createRent`) — solo persiste `totalPrice` y `currency`; no setea `price`.
- El constructor `Rent(product, block, renter, totalPrice, currency)` (`Rent.java:69-79`) no recibe price.

La columna `price_id` en la tabla `rents` siempre será `NULL`. Si el campo va a ser un snapshot del Price que aplicó al rent, falta el wiring (debería pasar el `Price` resuelto desde `RentPriceResult` al constructor y persistirlo).

---

## Verificación cruzada

- BAD `RentJdbcDao.java` zombi (44 líneas comentadas, ya no usado).
- BAD `webapp/dto/RentData.java` duplicado/huerfano (ya marcado en V1 y V3, sin acción).
- OK Sin `Mockito.verify`/`spy` en `RentServiceImplTest` ni `BlockServiceImplTest`.
- OK Sin `@AuthenticationPrincipal` en los controllers del vertical.
- OK Sin scriptlets `<% %>` en los JSPs del vertical.
- OK Sin estilos inline `style="..."` en los JSPs del vertical.
- OK `Rent`/`Block` con `FetchType.LAZY` en todas las `@ManyToOne` — pero `Product.images` es `@ManyToMany` (default LAZY) y NO hay JOIN FETCH (ver C3).
- OK `fetchByIds` aplica modelo 1+1 para product/provider/block/renter.
- OK State machine usa `transition()` helper con check+update+refetch (`InvalidRentStateException` si estado inesperado).
- OK `Block` migrado a referenciar `Product product` (no `Long productId`) — TP2 §4.1 #4 OK.
- OK `RentResponseForm` se bindea correctamente con `@Valid @ModelAttribute` + `BindingResult` inmediatamente después (`docs/forms-and-validation.md` rule #1).
- WARN Tests de Hibernate sin `em.flush()` (A1).

## Referencias canónicas usadas

- `docs/architecture.md` §"Transaction management", §"@Async and ThreadLocal pitfalls"
- `docs/security.md` §"`SecurityContextHolder` — strict placement rule"
- `docs/correcciones-cohorte.md` §2.1, §3.1, §4.1 (trampas TP1 + TP2)
- `docs/anti-patterns.md` §"@Async methods — exceptions vanish silently", §"Repository hygiene"
- `docs/testing.md` §"What to test in services", §"Required test coverage"
- `docs/domain-and-layering.md` §"Single Source of Truth", §"DTOs / View Models", §"Transactions"
- `docs/forms-and-validation.md` §"Controller-side rules for forms", §"Service-thrown business exceptions in lieu of validator"
- `docs/guidelines.md` §"Error Handling", §"Data Access & Performance"
