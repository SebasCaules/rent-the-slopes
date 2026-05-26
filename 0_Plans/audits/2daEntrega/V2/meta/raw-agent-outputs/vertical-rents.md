# Vertical Audit — RENTS feature

Auditoría 2daEntrega/V2 · branch `main` · commit `38f6d5f`.

Scope cubierto:
- `webapp/.../controller/RentRequestController.java`, `RentRequestControllerAdvice.java`, `DashboardController.java`
- `webapp/.../auth/RentAccessHandler.java`
- `webapp/.../form/RentForm.java`, `RentResponseForm.java`, `InitiatePaymentForm.java`
- Validators: `RentAvailabilityValidator`, `DateRangeValidator`, `AvailabilityRangeValidator`, `PaymentProofValidator`, `NotSelfProviderValidator`, `FutureOrPresentDateValidator`
- `services/.../RentServiceImpl.java`, `BlockServiceImpl.java`
- `service-contracts/.../RentService.java`, `BlockService.java`, `services/dto/RentData.java`, `RentEmailPayload.java`
- `persistence/.../RentJpaDao.java`, `BlockJpaDao.java`
- `models/Rent.java`, `Block.java`, `enums/RentStatus.java`
- JSPs: `rent/manage.jsp`, `rent/review.jsp`, `dashboard/rents-list.jsp`
- Tags: `rent-action-panel.tag`, `rent-card.tag`, `rent-status-badge.tag`, `rent-tabs.tag`, `rent-total-price.tag`, `calendar.tag`
- Soporte: `RentFilterTab`, `RentManageView`, `RentProgressHelper`
- Migrations: V4, V7, V9, V11, V28

---

## HALLAZGOS

### A1 — [ALTO] N+1 implícito en assembleRentData (lazy `rent.getProduct()` / `rent.getBlock()`)
**Archivo:** `services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java:411-431` (`assembleRentData`)
**Evidencia:** `Rent` declara `@ManyToOne(fetch = FetchType.LAZY)` para `product`, `block`, `renter` (`models/src/main/java/ar/edu/itba/paw/models/Rent.java:28-38`). El DAO carga la página con `FROM Rent r WHERE r.id IN :ids ORDER BY r.id DESC` (`persistence/.../RentJpaDao.java:417-421`) — sin `JOIN FETCH`. Después, en `RentData.of(rent, ...)` (`service-contracts/.../dto/RentData.java:50-67`) se invoca `rent.getProduct()`, `product.getImages()`, `rent.getBlock().getBlockFrom()`, etc. Cada uno dispara un select N+1 por cada rent en la página (12 por page → potencialmente 3*12 selects + 12 selects para `product.images`).
**Justificación:** `docs/guidelines.md` "Data Access & Performance" prohíbe N+1; `docs/anti-patterns.md` lo lista como **error conceptual grave**.
**Severidad:** ALTO
**Remediación:** En `RentJpaDao.fetchByIds(...)` usar `FROM Rent r JOIN FETCH r.product p JOIN FETCH r.block b LEFT JOIN FETCH p.images WHERE r.id IN :ids ORDER BY r.id DESC` (o issue subquery para imágenes). Aplicar también a `findRentsByStatusAndBlockFrom` y `findRentsByStatusesAndBlockFrom` que escanean el cron diario.

---

### A2 — [ALTO] `cancelRent` no usa el patrón `@PreAuthorize`/`findOwnedByParticipant` — branchea manualmente en service
**Archivo:** `services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java:211-227`
**Evidencia:** El método tiene `@Transactional` pero **no** tiene `@PreAuthorize` ni delega en `findOwnedByParticipant`. Hace su propio filtro: `rentDao.findById(rentId).filter(r -> isParticipant(r, userId)).orElseThrow(() -> new ForbiddenException("rent not accessible"))`. El resto de los métodos análogos (`cancelPayment`, `approveRent`, etc.) usan `@PreAuthorize("@rentAccessHandler.canAccessAsParticipant(...)")` (RentServiceImpl.java:231).
**Justificación:** `docs/security.md` exige una **única** estrategia (`@PreAuthorize` o filtros), y el resto del archivo eligió `@PreAuthorize` + `RentAccessHandler`. La inconsistencia es un cátedra-graded error ("ACL — single source of truth"). Además, mezclar `userId` parámetro con el `Authentication` del SecurityContext genera dos fuentes para "quién es el usuario" — `userId` viene del controller, el `RentAccessHandler` lee el `Authentication`. Si en algún lugar se pasa un `userId` distinto al logueado, se evade el chequeo (en el código actual `cancel` se llama con `loggedUser.getId()`, pero la API del service no lo garantiza).
**Severidad:** ALTO
**Remediación:** Eliminar el filtro manual; anotar con `@PreAuthorize("@rentAccessHandler.canAccessAsParticipant(authentication, #rentId.toString())")` y resolver el `cancelledByProvider` con un helper que use `Authentication` o eliminar el parámetro `userId`.

---

### A3 — [ALTO] `RentRequestController.respond` duplica check ownership ya cubierto por `@PreAuthorize` en service
**Archivo:** `webapp/.../controller/RentRequestController.java:127-129`
**Evidencia:**
```java
final boolean accepted = Boolean.TRUE.equals(form.getAccepted());
rentService.findOwnedByProvider(rentId, authUser.getUser().getId());   // ← redundante
rentService.respondToRent(rentId, accepted);
```
`respondToRent` ya tiene `@PreAuthorize("@rentAccessHandler.canAccessAsProvider(authentication, #rentId.toString())")` (RentServiceImpl.java:148). Llamar `findOwnedByProvider` antes es código muerto que además devuelve `Optional` sin orElseThrow (la línea descarta el resultado).
**Justificación:** `docs/anti-patterns.md` "Lógica de negocio en controllers" + `docs/security.md` "ACL — single source of truth". Es exactamente el tipo de duplicación que el plan `rents/plan_rent-controller-preauthorize-cleanup.md` ya identificó.
**Severidad:** ALTO
**Remediación:** Borrar la línea 128. El `@PreAuthorize` del service ya garantiza el 403.

---

### A4 — [MEDIO] Service `cancelRent` carece de `@PreAuthorize` mientras los hermanos lo tienen — patrón inconsistente
**Archivo:** `services/.../RentServiceImpl.java:211-227` (relacionado con A2)
**Evidencia:** Ver A2. La cátedra penaliza inconsistencia: `approveRent`, `rejectRent`, `respondToRent`, `acceptPayment`, `initiatePayment`, `initiateReturn`, `confirmReturn`, `cancelPayment` usan `@PreAuthorize`. Solo `cancelRent` y los métodos `expire*` (que son system actions) no lo usan.
**Severidad:** MEDIO (redundante con A2 — mismo fix los resuelve a ambos)

---

### A5 — [MEDIO] `NotSelfProviderValidator` accede a `SecurityContextHolder` directamente desde la capa de validación
**Archivo:** `webapp/.../validation/validators/NotSelfProviderValidator.java:51`
**Evidencia:**
```java
private Long resolveCurrentUserId() {
    final Authentication auth = SecurityContextHolder.getContext().getAuthentication();
    ...
}
```
**Justificación:** `docs/security.md` "SecurityContextHolder — strict placement rule" prohíbe usar `SecurityContextHolder` fuera de `webapp.auth` o `CurrentUserAdvice`. La tabla explícita lista "Controllers: NO", "Services: NO". Validators no están listados pero la wiki + `PAW_Directives` lo extiende: la fuente de verdad para "quién soy" es `CurrentUserAdvice`, y la duplicación habilita drift.
**Severidad:** MEDIO
**Remediación:** Pasar el `renterId` al validador vía un mecanismo de form (o convertir el chequeo a `@PreAuthorize` en `createRent` con `RentAccessHandler.canCreateRent`, que ya existe — RentServiceImpl.java:78). De hecho **`canCreateRent` ya cubre exactamente este escenario** ("not the owner of the product"), por lo que `@NotSelfProvider` es redundante a nivel de validación.

---

### A6 — [MEDIO] `@NotSelfProvider` y `canCreateRent` validan la misma regla — single source of truth violado
**Archivo:**
- `RentAccessHandler.canCreateRent` `webapp/.../auth/RentAccessHandler.java:31-42` (`!product.getProviderId().equals(userId)`)
- `NotSelfProviderValidator.isValid` `webapp/.../validation/validators/NotSelfProviderValidator.java:39-47` (mismo chequeo)

**Justificación:** `docs/domain-and-layering.md` "Single Source of Truth" exige que cada regla tenga una sola implementación autoritativa. Si el ID del producto se vuelve mutable o cambia el modelo (e.g., co-providers), ambos puntos deben cambiar en sync — es deuda técnica.
**Severidad:** MEDIO
**Remediación:** Quedarse con `@PreAuthorize` + `RentAccessHandler.canCreateRent` (es la capa correcta para autorización) y eliminar `@NotSelfProvider` + `NotSelfProviderValidator` + `SelfProvider`-related i18n.

---

### A7 — [MEDIO] `RentResponseForm.accepted` campo `Boolean` con `@NotNull` — pero `getAccepted()` y el envío POST aceptan strings sin validación de "true"/"false"
**Archivo:** `webapp/.../form/RentResponseForm.java:7-8` + `RentRequestController.java:127`
**Evidencia:** `form.getAccepted()` es `Boolean`; el `BindingResult.hasErrors()` redirige a `/rents/{rentId}` con `?responseError` (RentRequestController.java:123-125). Sin embargo, el form atajado en `rent-card.tag:169-180` envía `<input type="hidden" name="accepted" value="false"/>` directamente desde la card sin pasar por el form — el binding sigue funcionando porque Spring lo convierte, pero si llega "garbage" Spring devuelve `Boolean.FALSE` por default sin marcar error en algunos casos.
**Severidad:** OBSERVACIÓN ⚠️ — el form está bien definido; la observación es sobre el flujo redundante (también ver A11 sobre rent-card.tag enviando `accepted` directamente sin asegurar CSRF... ese tema está fuera de scope).

---

### A8 — [MEDIO] `RentRequestController.respond` retorna `redirect:/rents/{id}` cuando `BindingResult.hasErrors()` → pierde los errores en flash
**Archivo:** `webapp/.../controller/RentRequestController.java:123-126`
**Evidencia:**
```java
if (errors.hasErrors()) {
    redirectAttrs.addFlashAttribute("responseError", true);
    return new ModelAndView("redirect:/rents/" + rentId);
}
```
**Justificación:** `docs/forms-and-validation.md` "Controller-side rules for forms" — regla 2: "On validation errors → return the form view (NOT redirect — a redirect drops the model, including the errors)." Acá se redirige y se pierden los `<form:errors>`. Funciona en este caso porque el form solo tiene un campo y se transmite por flash un boolean, pero la convención general queda violada. Otros métodos (`initiatePayment` línea 139) hacen lo correcto (devuelven la vista).
**Severidad:** MEDIO
**Remediación:** Renderizar `rent/manage` con el `view` reconstruido y agregar el `BindingResult` errors al model en vez de redirigir.

---

### A9 — [MEDIO] `RentRequestController.initiatePayment` `throws java.io.IOException` declarada en signature pública del controller
**Archivo:** `webapp/.../controller/RentRequestController.java:138`
**Evidencia:** `public ModelAndView initiatePayment(...) throws java.io.IOException`. El `getBytes()` del `MultipartFile` no necesariamente lanza IOException (la API ya lo declara). El problema mayor: tirar IOException desde un controller deja el `GlobalExceptionHandler` mapeándolo al 500 genérico — el usuario no ve un mensaje útil. La validación de tamaño/MIME ya está en `@ValidPaymentProof`.
**Severidad:** MEDIO
**Remediación:** Atrapar IOException internamente y agregar un error de form, o leer los bytes vía un helper que lance una excepción de dominio mapeada por `GlobalExceptionHandler`.

---

### A10 — [MEDIO] `cancelRent` y `cancelPayment` usan distintas estrategias para cancel-by-provider vs cancel-by-participant — confusión semántica
**Archivo:** `services/.../RentServiceImpl.java:213-227` (`cancelRent`, APPROVED only) vs `:232-236` (`cancelPayment`, PAYMENT_PENDING only)
**Evidencia:** `cancelRent` solo permite la transición desde `APPROVED`; `cancelPayment` solo desde `PAYMENT_PENDING`. Tienen rutas distintas en el controller (`/cancel` vs `/cancel-payment`). Esto es funcionalmente correcto pero el split incrementa la superficie de bugs cuando llega un PAYMENT_PENDING al endpoint `/cancel` (silenciosamente `InvalidRentStateException` → flash → redirect al dashboard). Observación: el tag `rent-action-panel.tag:533-535` define ambos forms (`cancel-form` y `cancel-payment-form`) pero JS solo wirea uno según el `<span id="manage-cancel-i18n">` vs `<span id="manage-cancel-payment-i18n">` presente — frágil.
**Severidad:** OBSERVACIÓN ⚠️

---

### A11 — [MEDIO] Race condition en `createRent`: la validación de overlap (`hasConflictingRent`) no protege contra dos requests concurrentes
**Archivo:**
- Validador: `webapp/.../validation/validators/RentAvailabilityValidator.java:24` (`rentService.hasConflictingRent(...)`)
- Service: `services/.../RentServiceImpl.java:79-90` (`createRent` — NO re-chequea overlap antes de persistir)
- DAO: `persistence/.../RentJpaDao.java:48-61` (`hasConflictingRent` excluye CANCELLED/PAYMENT_CANCELLED)

**Evidencia:** El check de overlap vive solo en el validator (form). Dos usuarios que envíen requests simultáneos pasan el validator antes de que cualquiera persista, y `RentServiceImpl.createRent` no re-valida — crea `Block` y `Rent` sin chequear conflictos. No hay constraint UNIQUE en la BD para `(product_id, block_from, block_to)` ni para overlap (postgres EXCLUDE constraints podrían cubrirlo).
**Justificación:** `docs/forms-and-validation.md` "Service-thrown business exceptions in lieu of validator" indica que para "concurrent state-machine race" el service debe lanzar excepción. Acá no se hace nada. La transacción `@Transactional` en `createRent` no resuelve el race porque la lectura del check vive en el validator (otra transacción).
**Severidad:** MEDIO (no es bloqueante en uso normal, pero la cátedra históricamente penaliza races de concurrencia visibles)
**Remediación:** Re-validar `hasConflictingRent` dentro de `createRent` en la misma transacción y/o agregar un constraint a la BD que excluya overlaps.

---

### A12 — [MEDIO] Service `RentServiceImpl.acceptPayment` (`:158`) no actualiza estado del Product / Block — observación sobre completeness
**Archivo:** `services/.../RentServiceImpl.java:155-162`
**Evidencia:** Sólo transiciona el rent. Ningún side-effect a `Product.status` ni a otros rents pendientes que apunten al mismo block. Cuando el provider acepta el pago, otros rents `PENDING` para fechas overlapping no se rechazan automáticamente. Si el cron job al día siguiente los hace `EXPIRED` está bien, pero hay una ventana intermedia donde dos rents pueden estar "vivos" para el mismo block.
**Severidad:** OBSERVACIÓN ⚠️ — depende de la regla de negocio deseada. Documentar.

---

### A13 — [ALTO] `RentServiceImpl.respondToRent` envía email **antes** de que la transacción haga commit
**Archivo:** `services/.../RentServiceImpl.java:149-153`
**Evidencia:**
```java
@Transactional
public Rent respondToRent(final Long rentId, final boolean accepted) {
    final Rent updated = accepted ? approveRent(rentId) : rejectRent(rentId);
    emailService.sendRentDecisionToRenter(accepted, buildEmailPayload(rentId));
    return updated;
}
```
`sendRentDecisionToRenter` es `@Async` (EmailServiceImpl.java:199-201). El mail dispara desde otro thread mientras la transacción del request thread aún no commiteó. Si el commit falla por cualquier razón (constraint violation, deadlock), el mail ya fue enviado y el usuario recibe "your rent was approved" pero el estado real es PENDING. Mismo patrón en `acceptPayment` (`:160`), `cancelRent` (`:225`), `cancelPayment` (`:234`), `initiatePayment` (`:185`), `initiateReturn` (`:196`), `confirmReturn` (`:205`), `createRent` (`:88`).
**Justificación:** `docs/architecture.md` "`@Async` and ThreadLocal pitfalls" + cátedra: los efectos no-transaccionales (email, push) deben usar `TransactionSynchronization.afterCommit()` o un `ApplicationEventPublisher` con `@TransactionalEventListener(phase = AFTER_COMMIT)`. Si no, hay inconsistencia visible.
**Severidad:** ALTO
**Remediación:** Cambiar la disparada de mails a un `ApplicationEventPublisher.publishEvent(new RentDecisionEvent(...))` consumido por un `@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT) @Async`.

---

### A14 — [MEDIO] `buildEmailPayload` deja `User renter` como proxy lazy sin inicializar → riesgo de LazyInitializationException en `@Async`
**Archivo:**
- `services/.../RentServiceImpl.java:436-463` (construye el payload con `rent.getRenter()` — proxy lazy)
- `services/.../EmailServiceImpl.java:132-134` (en thread async lee `renter.getName()`, `renter.getSurname()`, `renter.getEmail()`)

**Evidencia:** `Rent.renter` es `@ManyToOne(fetch = FetchType.LAZY)` (`models/Rent.java:36-38`). En `buildEmailPayload` no se desreferencia `renter.getName()` antes de meterlo en `payload`. El `provider` sí se carga vía `userService.findById(...)` que devuelve la entidad inicializada. En `@Async sendRentRequest`, `renter.getName()` se llama sin sesión Hibernate activa.

No hay configuración `hibernate.enable_lazy_load_no_trans` (verificado por grep negativo). `OpenEntityManagerInViewFilter` (`web.xml:40`) sólo aplica al thread del request, no al async pool.

**Justificación:** `docs/architecture.md` "`@Async` and ThreadLocal pitfalls". Comentario explícito en `docs/anti-patterns.md` sobre `LazyInitializationException` en async.

**Severidad:** MEDIO — en runtime real puede que sobreviva si el proxy quedó tocado por código previo (e.g., `RentManageView.of` invoca `rent.getRenter()` también dentro de la transacción del controller), pero el aislamiento del service `createRent` y del cron job no garantizan eso.
**Remediación:** Reemplazar `User renter` y `User provider` en `RentEmailPayload` por valores escalares ya extraídos (`String renterName`, `String renterSurname`, `String renterEmail`, etc.) — o forzar `Hibernate.initialize(rent.getRenter())` antes de pasarlo al payload.

---

### A15 — [MEDIO] `RentRequestControllerAdvice.handleInvalidRentState` redirige siempre a `/dashboard/my-rents` — pierde el contexto del rol
**Archivo:** `webapp/.../controller/RentRequestControllerAdvice.java:21`
**Evidencia:** Si un provider intenta una transición inválida (e.g., `acceptPayment` cuando el rent está en `PAYMENT_EXPIRED`), el handler redirige al dashboard del **renter** (`/dashboard/my-rents`). El provider debería ir a `/dashboard/my-products-rents`.
**Severidad:** MEDIO (UX bug; no rompe seguridad)
**Remediación:** Redirigir a `/rents/{rentId}` que es la página de manage; el banner `rentStateError` se muestra ahí.

---

### A16 — [MEDIO] `RentRequestController.buildManageView` ejecuta múltiples calls a services / DAOs sin un único método de servicio orquestador
**Archivo:** `webapp/.../controller/RentRequestController.java:181-191`
**Evidencia:**
```java
final Rent rent = rentService.findById(rentId)
        .orElseThrow(() -> new RentNotFoundException(rentId));
final User renter   = rent.getRenter();
final User provider = userService.findById(rent.getProduct().getProviderId()).orElse(null);
final Price currentPrice = productService.getProductById(rent.getProduct().getId()).getEffectivePrice();
final String pricePerDay = rentService.computePricePerDay(rent);
final RentProgressHelper.ProgressData progress = rentProgressHelper.computeProgress(rent.getStatus());
return RentManageView.of(rent, renter, provider, viewerUserId, currentPrice, pricePerDay, ...);
```
Esto es orquestación con lógica de armar el DTO. Más importante: este controller NO valida ownership de `viewerUserId` sobre `rent` antes de armar la view (la URL `/rents/{id}` está protegida por `RentAccessHandler.canAccessAsParticipant` vía `WebAuthConfig` ACL si así se configuró — necesita validar).

**Severidad:** MEDIO
**Remediación:** Mover a `RentService.buildManageView(rentId, userId)` o exponer un DTO completo desde `RentService`. Además verificar el matcher en `WebAuthConfig` para `/rents/{id}`.

---

### A17 — [MEDIO] `RentRequestController.cancel` no chequea ownership a nivel controller, pero el service `cancelRent` lo hace manualmente (sin `@PreAuthorize`)
**Archivo:** `webapp/.../controller/RentRequestController.java:154-159`
**Evidencia:** El controller llama `rentService.cancelRent(rentId, authUser.getUser().getId())`. El service hace `filter(r -> isParticipant(r, userId))`. Funciona pero se aleja del patrón usado por el resto del sistema (`@PreAuthorize`). Ver A2.
**Severidad:** MEDIO (duplicado con A2)

---

### A18 — [LEVE] Magic strings en `RentProgressHelper`: `"future"`, `"active"`, `"done"`, `"error"` están hardcoded como `String`
**Archivo:** `webapp/.../util/RentProgressHelper.java:13-14`
**Evidencia:** Los nodos/conectores se devuelven como `List<String>`. Si un JSP usa `"actve"` por typo, el bug es silencioso. Más idiomático: un `enum NodeState { FUTURE, ACTIVE, DONE, ERROR }` y `getDisplayName()` o `.name().toLowerCase()`.
**Justificación:** `docs/guidelines.md` "Magic Strings & Magic Numbers — use enums and constants".
**Severidad:** LEVE
**Remediación:** Convertir a enum o constantes.

---

### A19 — [LEVE] `DashboardController.computeReviewableRentIds` hace lógica de filtrado en el controller (busca rents finalizados, llama a `reviewService.findReviewedRentIds`, retira los reviewed)
**Archivo:** `webapp/.../controller/DashboardController.java:107-117`
**Evidencia:** Es lógica de "qué rents son reviewables", que combina dato del Rent + dato del Review. Pertenece al service (e.g., `reviewService.findReviewableRentIds(userId, rentIds)`).
**Justificación:** `docs/domain-and-layering.md` "Controllers — must not contain business logic".
**Severidad:** LEVE
**Remediación:** Mover a `ReviewService`.

---

### A20 — [LEVE] `RentForm.java:27` comment in Spanish — comentarios mixtos en codebase (English elsewhere)
**Severidad:** OBSERVACIÓN ⚠️ — consistencia del idioma, no afecta funcionalidad.

---

### A21 — [LEVE] `RentJpaDao.fetchByIds` no preserva el orden de `ids` recibido (vuelve a ordenar por `r.id DESC` en JPQL)
**Archivo:** `persistence/.../RentJpaDao.java:417-421`
**Evidencia:** Las queries de dashboard hacen `SELECT r.id ... ORDER BY r.id DESC` y luego `fetchByIds(ids)` que también ordena por `r.id DESC`. Coincide accidentalmente — pero si el caller alguna vez quiere otro orden (e.g., por block_from), se rompe.
**Severidad:** OBSERVACIÓN ⚠️ (frágil, no buggy hoy)
**Remediación:** Usar `LinkedHashMap<Long, Rent>` o reorder via stream para respetar el orden del input.

---

### A22 — [LEVE] `RentJpaDao.findDashboardRentsAsRenter/Provider` usan dos queries (count + ids + fetch) — 3 round-trips por dashboard render
**Archivo:** `persistence/.../RentJpaDao.java:232-290`
**Evidencia:** Para cada dashboard categoría: 1) count, 2) native query para IDs paginados, 3) `fetchByIds` para hidratar. Es el patrón "1+1" estándar pero serían 3 round-trips, 3 con N+1 desencadenado en `assembleRentData`.
**Severidad:** OBSERVACIÓN ⚠️ (es aceptable; mencionado por completeness)

---

### A23 — [MEDIO] `sendUpcomingRentReminders` (cron `@Scheduled`) — usa `LocalDate.now()` sin zona horaria explícita y `@EnableScheduling` ya está en `WebConfig`
**Archivo:** `services/.../RentServiceImpl.java:263-296`
**Evidencia:** `LocalDate.now()` (línea 266, 315, 321, 343, 351, 419) toma la zona del server. Si el server queda en UTC y los usuarios viven en `America/Argentina/Buenos_Aires`, los "rents que comienzan mañana" se calculan mal a la medianoche. El cron está en `0 0 8 * * *` (8 AM zona del server) — si server está en UTC, son las 5 AM Buenos Aires.
**Severidad:** MEDIO (potencial)
**Remediación:** Inyectar un `Clock` configurable, o calcular `LocalDate.now(ZoneId.of("America/Argentina/Buenos_Aires"))` consistente con el resto del proyecto. Documentar la TZ esperada.

---

### A24 — [LEVE] El método `RentJpaDao.findManualByProduct` en `BlockJpaDao.java:53-60` usa `b.id NOT IN (SELECT r.block.id FROM Rent r)` — query con NOT IN potencialmente lento si hay muchos rents
**Archivo:** `persistence/.../BlockJpaDao.java:54-59`
**Evidencia:** Subquery NOT IN sin LIMIT en PostgreSQL puede ser O(N*M). Para el volumen actual del proyecto no es problema pero queda como observación.
**Severidad:** OBSERVACIÓN ⚠️
**Remediación:** Considerar `LEFT JOIN ... WHERE r.id IS NULL` o agregar un flag `manual` a la columna de `blocks`.

---

### A25 — [LEVE] `RentResponseForm` no implementa `getRangeErrorField` — pero también no es `@ValidDateRange`-able, así que está bien
Sin hallazgo. Mencionado para descartar falsa alarma.

---

### A26 — [MEDIO] `Rent.equals/hashCode` basados en `id` cuando `id` puede ser `null` (entidad recién creada antes de `em.persist`)
**Archivo:** `models/src/main/java/ar/edu/itba/paw/models/Rent.java:87-97`
**Evidencia:** Si dos Rents nuevos se agregan a un `Set` antes de persistir, ambos tienen `id == null`, `Objects.hashCode(null) == 0`, y `equals` los considera "iguales" en hash bucket, ocultando uno. Mismo problema en `Block.java:51-61`. Este es un anti-patrón JPA conocido.
**Justificación:** `docs/anti-patterns.md` y wiki sobre `equals`/`hashCode` de entidades.
**Severidad:** MEDIO
**Remediación:** Si la entidad tiene UUID/natural key, usar eso. Si no, devolver `super.hashCode()` (identity hash) para entidades unmanaged.

---

### A27 — [LEVE] `RentJpaDao.hasConflictingRent` no excluye `EXPIRED`/`PAYMENT_EXPIRED`/`PAYMENT_ACCEPTANCE_EXPIRED`/`RETURN_LATE` — solo CANCELLED y PAYMENT_CANCELLED
**Archivo:** `persistence/.../RentJpaDao.java:48-61`
**Evidencia:** El check de overlap incluye rents `EXPIRED` como bloqueantes. Si un rent expiró sin completarse, su block sigue bloqueando nuevas reservas. Funcionalmente puede ser intencional, pero conviene revisar (cuando algo `EXPIRED`, la fecha ya pasó típicamente, así que el bug solo aplica a `PAYMENT_ACCEPTANCE_EXPIRED` con block_from futuro).
**Severidad:** OBSERVACIÓN ⚠️
**Remediación:** Verificar la regla deseada con los stakeholders y documentar.

---

### A28 — [LEVE] `RentRequestController.acceptPayment`, `initiateReturn`, `confirmReturn`, `cancelPayment` no validan ownership a nivel controller — confían en `@PreAuthorize` del service
Esto es CORRECTO según `docs/security.md` (autorización en service). Se menciona para no marcarlo como hallazgo. ✅

---

### A29 — [LEVE] `rent-card.tag:169-180` define forms con `<input type="hidden" name="accepted" value="true|false"/>` sin pasar por `<form:form modelAttribute="rentResponseForm">` — viola consistencia
**Archivo:** `webapp/.../tags/rent-card.tag:167-180`
**Evidencia:** Los botones de approve/reject en la card del dashboard usan `<form action=... method=post>` plano y mandan `accepted` como hidden. Funciona porque el endpoint usa `@Valid @ModelAttribute("rentResponseForm")` que Spring rellena del request. Pero se pierde el `BindingResult` mostrable en la card. Si pasa algo raro, el redirect a `/rents/{id}?responseError` no se ve en la card.
**Severidad:** OBSERVACIÓN ⚠️
**Remediación:** Usar `<form:form>` o conformarse con que es un atajo de la card (decidir).

---

### A30 — [LEVE] `manage.jsp` tiene mucha lógica de presentación (`<c:choose>` anidados) que computa textos y estados para cada step. Vive en JSP pero es complejo
**Archivo:** `webapp/.../views/rent/manage.jsp:52-167` (cómputo de tips, panel titles, badges)
**Evidencia:** La lógica es de presentación (selección de tooltip key por status + role), no de negocio — está bien que viva en JSP. Pero la complejidad sugiere que un DTO `RentManageProgressView` con `tips: Map<Integer, String>` resolveable en service simplificaría el JSP.
**Severidad:** OBSERVACIÓN ⚠️ — diseño, no bug.

---

### A31 — [LEVE] `dashboard/rents-list.jsp:37` chequea `${rentStateError}` pero el atributo es `responseError` o `rentStateError` según el handler — inconsistencia entre `RentRequestControllerAdvice` (`rentStateError`) y `RentRequestController.respond` (`responseError`)
**Archivo:**
- `RentRequestControllerAdvice.java:20` (`ra.addFlashAttribute("rentStateError", true);`)
- `RentRequestController.java:124` (`redirectAttrs.addFlashAttribute("responseError", true);`)
- `dashboard/rents-list.jsp:37` (`<c:if test="${rentStateError}">`)

**Evidencia:** El JSP del dashboard solo escucha `rentStateError`. El flash `responseError` que viene del controller `respond` se setea pero no se renderea en ningún lado visible.
**Severidad:** LEVE
**Remediación:** Unificar nombres o renderizar ambos.

---

### A32 — [LEVE] Falta migración HSQLDB-equivalente para algunos cambios; el `schema.sql` ya incluye `RETURN_PENDING/RETURNED/RETURN_LATE` por lo que está al día
Verificado en `persistence/src/test/resources/schema.sql:139-144`. ✅

---

### A33 — [LEVE] `RentManageView.of` se llama "DTO" pero contiene `Product` (entity JPA) y `Price` (entity JPA) → la vista puede gatillar lazy loads
**Archivo:** `webapp/.../dto/RentManageView.java:33-34` (campos `Product product`, `Price currentPrice`)
**Evidencia:** El JSP `manage.jsp:220-224` hace `<paw:product-card publication="${view.product}" price="${view.currentPrice}" />`. Si `Product.images`, `Product.location` u otros campos son lazy, el render JSP en una sesión sin tx puede crashear. Por suerte el `OpenEntityManagerInViewFilter` se aplica al request thread, así que la sesión está abierta. Pero filtrar entities JPA por la vista es brittle y `docs/domain-and-layering.md` lo desaconseja ("DTOs / View Models — must NOT contain ... business logic; data carriers only").
**Severidad:** OBSERVACIÓN ⚠️
**Remediación:** Sustituir por una proyección scalar (`String title`, `List<Long> imageIds`, `String locationDisplayName`).

---

## RESUMEN

Total hallazgos: 27 (descontados los 5 marcados como "sin hallazgo" o ✅).

| Sev | Cantidad |
|---|---|
| ALTO | 4 |
| MEDIO | 13 |
| LEVE | 6 |
| OBSERVACIÓN ⚠️ | 4 |

### Top issues (alta prioridad)
- **A1** N+1 en `assembleRentData` (lazy product/block/images).
- **A2 / A17** `cancelRent` rompe el patrón uniforme `@PreAuthorize` + `RentAccessHandler`.
- **A3** Duplicación de ownership check en `RentRequestController.respond`.
- **A13** Emails se mandan antes del `afterCommit` → riesgo de inconsistencia entre estado real y notificado.

### Issues medianos a tratar
- **A5/A6** `NotSelfProviderValidator` accede a `SecurityContextHolder` y duplica `canCreateRent`.
- **A8** Redirect en error pierde BindingResult.
- **A11** Race condition entre validator y service en `createRent`.
- **A14** LazyInit risk en `@Async` por `User renter` proxy.
- **A15** Redirect del controller advice ignora el rol.
- **A16** `buildManageView` sin chequeo de ownership en controller (depende de matcher Web Security — verificar).
- **A23** Cron usa `LocalDate.now()` sin TZ.
- **A26** `equals/hashCode` de Rent/Block basados en `id` nullable.
- **A31** Inconsistencia entre flash attribute names (`responseError` vs `rentStateError`).

### Issues leves / observaciones
- **A18** Magic strings de progress nodes.
- **A19** Lógica de "reviewable rent ids" en controller.
- **A21 / A22** `fetchByIds` no preserva orden; 3 round-trips per dashboard.
- **A33** `RentManageView` contiene entidades JPA, no scalars.

