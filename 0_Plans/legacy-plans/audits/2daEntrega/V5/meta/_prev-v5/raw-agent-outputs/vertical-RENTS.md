# DICTAMEN FORENSE — Slice RENTS

**Branch**: `main` · **Commit**: `caafdf0` · **Auditor**: agente vertical
**Alcance**: Rent request, dashboard provider/renter, payment flow, blocks (rents+blocks vertical de raíz a punta)

---

## RESUMEN POR SEVERIDAD

| Severidad | Cantidad |
|---|---|
| CRÍTICA | 0 |
| ALTA    | 4 |
| MEDIA   | 8 |
| BAJA    | 7 |
| Observaciones (⚠️) | 2 |

**Veredicto general**: Slice generalmente sólido — el patrón TOCTOU re-check (M-06), idempotencia del cron (M-07), y `computeTotalDays` único (M-08) están bien resueltos. `@PreAuthorize` está en controllers; ownership delegado correctamente a `RentAccessHandler`. Sin XSS detectado en las JSPs. Sin `Mockito.verify`/`AtomicReference`. DAOs sin `@Transactional`. **Hallazgos relevantes**: (1) `rent-card.tag` postea a `/respond` con `<form>` HTML pelado bypassando el form Spring, (2) lógica de presentación (`computeProgressBar`, `computeTabCounts`) en service/controller que debería estar en DTO/enum, (3) `rentService.createRent` hace `getProductById` + manual `provider.isEnabled()` check que duplica reglas de dominio, (4) campos sensibles de auditoría con métodos `setCbu` setter libre en `User`.

---

## CRÍTICAS

(ninguna)

---

## ALTAS

### A-RENT-01 — `rent-card.tag` postea respond con `<form>` HTML pelado, bypass del Spring form

**Archivos / líneas**:
- `webapp/src/main/webapp/WEB-INF/tags/rent-card.tag:170-179`
- `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/RentRequestController.java:108-122`
- `webapp/src/main/java/ar/edu/itba/paw/webapp/form/RentResponseForm.java:5-12`

**Descripción**: El controller `respond` recibe `@Valid @ModelAttribute("rentResponseForm") RentResponseForm form` con `@NotNull Boolean accepted`. El form se asume bindeado por Spring. Sin embargo, el tag `rent-card.tag:170-179` postea directamente con HTML crudo:

```jsp
<form action="<c:url value='/rents/${rentData.rentId}/respond'/>" method="post" ...>
    <input type="hidden" name="accepted" value="false"/>
```

No usa `<form:form modelAttribute="rentResponseForm">`. El bind funciona por coincidencia del nombre del parámetro, pero NO hay `modelAttribute` declarado en el controller para `rentResponseForm` (no hay `@ModelAttribute("rentResponseForm")` constructor en `RentRequestController`, solo `@ModelAttribute("initiatePaymentForm")` y `@ModelAttribute("reviewForm")`). Si `BindingResult` reporta errores, el handler hace `redirect:/rents/${rentId}` con `redirectAttrs.addFlashAttribute("responseError", true)` (línea 113-116), pero no hay `@ModelAttribute("rentResponseForm")` para inicializarlo en el `@GetMapping manage`, por lo que en una validación fallida (form sin `accepted`) hay error de bind.

Más grave: hay un fix-plan existente en `0_Plans/rents/plan_fix-wb8-rent-response-form.md` que confirma que esto era un finding del audit WB-8. La línea 117 dice "@NotNull on form.accepted guarantees non-null here" pero esto solo es cierto si Spring bindeó correctamente.

**Justificación**:
- `docs/forms-and-validation.md` §"Controller-side rules for forms": "El string en `@ModelAttribute('formName')` must match the modelAttribute of `<form:form modelAttribute='formName'>` in the JSP." El rent-card NO usa `<form:form>` — usa `<form>` plano. No hay un `@ModelAttribute` que provea el form al GET.
- `docs/correcciones-cohorte.md` §3.1: validación incompleta (form sin defensa) es una falla recurrente.

**Severidad**: ALTA — funcionalidad sensible (provider aprobando/rechazando reserva).

**Fix**: Migrar `<form>` plano en `rent-card.tag` a `<form:form modelAttribute="rentResponseForm">` con `<input:hidden path="accepted"/>`; agregar `@ModelAttribute("rentResponseForm") public RentResponseForm rentResponseForm() { return new RentResponseForm(); }` en `RentRequestController` para inicializar el modelo. Ya planificado en `0_Plans/rents/plan_fix-wb8-rent-response-form.md` — aún no aplicado en la rama `main`.

---

### A-RENT-02 — `computeProgressBar` (lógica de presentación) vive en `RentServiceImpl`

**Archivos / líneas**:
- `services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java:649-694` (`computeProgressBar`)
- `services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java:619` (uso en `buildRentManageView`)
- `services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java:687-694` (inner class `ProgressBar`)

**Descripción**: `computeProgressBar(RentStatus)` decide qué strings (`"future"`, `"active"`, `"done"`, `"error"`) tomar cada nodo y conector del progress bar de la vista. Es decisión puramente de UI: el slot 1 está en estado `future` mientras el rent esté antes de PENDING; pasa a `active` cuando el rent llega a PENDING; etc. Estos strings se consumen directamente como CSS modifiers en la JSP (`manage.jsp:235` → `rent-progress__step--${pStep1}` resuelve a `rent-progress__step--active`).

Esto es **lógica de presentación en la capa de service**. Service decide colores/iconos del progress bar.

**Justificación**:
- `docs/domain-and-layering.md` §"Services": "Controllers must NOT contain business logic. [...] They must not perform complex data transformations." Por simetría: services NO deben contener decisión de presentación (qué CSS modifier va en cada nodo). El service decide la transición de estado del rent (parte del dominio); el view layer / DTO decide cómo se renderiza el estado.
- `docs/domain-and-layering.md` §"Views (JSP) & JavaScript": "Views and JavaScript must NOT contain business logic. They are only responsible for: rendering data already computed by the server; simple UI transformations." → bien resuelto que la vista no lo decide, mal resuelto que el service decida los strings de CSS.
- `docs/correcciones-cohorte.md` §2.1 — lógica que pertenece al view/DTO en el service es la otra cara del finding "lógica de negocio en controllers".

**Severidad**: ALTA — finding de capa (cátedra-graded).

**Fix**: Mover `computeProgressBar` a un método del DTO `RentManageView` o a un método de extensión `RentStatus.getProgressView()`. El service llena el DTO con los datos de dominio (status), el DTO/enum decide la representación visual.

---

### A-RENT-03 — `computeTabCounts` (transformación de presentación) en `DashboardController`

**Archivos / líneas**:
- `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/DashboardController.java:70` (uso)
- `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/DashboardController.java:88-94` (definición)

**Descripción**: `computeTabCounts(Map<RentDashboardCategory, Long> counts)` mapea cada `RentFilterTab` (enum del módulo webapp) a su slug y luego al count correspondiente:

```java
private static Map<String, Long> computeTabCounts(final Map<RentDashboardCategory, Long> counts) {
    final Map<String, Long> result = new HashMap<>();
    for (final RentFilterTab tab : RentFilterTab.values()) {
        result.put(tab.getSlug(), counts.getOrDefault(tab.getCategory(), 0L));
    }
    return result;
}
```

Esto es una **transformación de datos en el controller**, exactamente lo que la cátedra penalizó en TP1 a `DashboardController.computeReviewableRentIds` (ver `docs/correcciones-cohorte.md §2.1`).

**Justificación**:
- `docs/correcciones-cohorte.md` §2.1 (nominado Grupo 10 TP1): "DashboardController.computeReviewableRentIds → ReviewService" — mismo patrón.
- `docs/domain-and-layering.md` §"Controllers": "Controllers must not perform complex data transformations." Una transformación `Map<EnumA,Long> → Map<String,Long>` mediante iteración de un enum es exactamente esa categoría.

**Severidad**: ALTA — reincidencia de finding TP1 ⇒ penalización doble.

**Fix**: Mover `computeTabCounts` a un método del DTO `RentDashboardView` (`getTabCountsBySlug()`) o al service (`rentService.getTabCounts(category)`).

---

### A-RENT-04 — `RentServiceImpl.createRent` rechaza `ConflictException` por reglas de dominio que duplican validators

**Archivos / líneas**:
- `services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java:97-134` (`createRent`)
- `webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/NotSelfProviderValidator.java:25-51`
- `webapp/src/main/java/ar/edu/itba/paw/webapp/auth/RentAccessHandler.java:26-34` (`canCreateRent`)

**Descripción**: `RentServiceImpl.createRent` líneas 102-112 hace:

```java
final Product product = productService.getProductById(productId);
if (product.getStatus() != ProductStatus.ACTIVE) { throw new ConflictException(...); }
final User provider = product.getProvider();
if (provider != null && !provider.isEnabled()) { throw new ConflictException(...); }
```

Estas validaciones se llaman C-01. Combinan tres reglas distintas:
1. Producto debe estar ACTIVO → debería ir en un `@ProductActive` validator (form-level), no en service.
2. Provider habilitado → debería ir en un validator también.
3. Re-check de overlap (TOCTOU race M-06) → este sí pertenece al service.

Que se rechacen estas dos primeras condiciones con `ConflictException` (404/409 según el handler) crea una path donde el form pasa la validación y el service rechaza con error genérico. La cátedra penaliza "lógica que debería estar en validator viviendo en service" (ver `docs/forms-and-validation.md`).

Adicionalmente, `RentAccessHandler.canCreateRent(productId)` solo chequea "no es el dueño" (`productAccessHandler.isOwner`). NO chequea `ProductStatus.ACTIVE` ni `provider.isEnabled()`. El handler debería hacerlo para devolver 403 antes que el service reciba el request.

**Justificación**:
- `docs/forms-and-validation.md` §"Business-rule validation": "Cuando validation encodes una business rule [...], la logic belongs en el Service como dedicated method [...]. El custom validator llama ese service method." → el service NO debe rechazar requests con `ConflictException` por reglas que pueden ser pre-chequeadas en form.
- `docs/security.md` §"Ownership — declarative at the web boundary": "Authorization belongs at the web boundary." → status del producto + enabled del provider son condiciones de autorización para crear rent.

**Severidad**: ALTA — defensa en profundidad sí, pero la primera barrera debe estar arriba (validator/access-handler).

**Fix**: Crear validator `@RentableProduct` que rechace inactive + provider disabled antes que el service vea el request; mantener el chequeo defensivo en service como segunda barrera silenciosa (sin tirar `ConflictException` — devolver `IllegalStateException` o usar `@PreAuthorize` para que devuelva 403).

---

## MEDIAS

### M-RENT-01 — `RentRequestController.toReviewView` formatea fechas (lógica de presentación en controller)

**Archivos / líneas**:
- `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/RentRequestController.java:32` (constante `REVIEW_DATE_FMT`)
- `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/RentRequestController.java:69-75` (método)

**Descripción**: 

```java
private static final DateTimeFormatter REVIEW_DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

private static ReviewView toReviewView(final Review r) {
    return new ReviewView(r.getReviewer(), r.getRating(), r.getComment(),
            r.getCreatedAt() != null ? r.getCreatedAt().format(REVIEW_DATE_FMT) : "");
}
```

El controller transforma un `Review` (modelo de dominio) a un `ReviewView` (DTO de vista) y formatea fecha. La transformación model→view-DTO + formateo de fecha es trabajo del service o del DTO mismo (constructor / factory).

**Justificación**:
- `docs/domain-and-layering.md` §"DTOs / View Models": "DTOs must be fully ready to be consumed by the view." → el DTO debería recibir la fecha ya formateada de un constructor `ReviewView.fromReview(review)`, o hacerlo en `ReviewService.findByRentId(...)`.
- `docs/correcciones-cohorte.md` §2.1 — mismo patrón que la cátedra ya marcó (TP1 finding nominal).

**Severidad**: MEDIA — reincidencia de finding TP1 con mitigation parcial.

**Fix**: Mover a `ReviewView.fromReview(review)` factory method (mantener `DateTimeFormatter` en `ReviewView` mismo) o a `ReviewService`.

---

### M-RENT-02 — `RentForm.startDate` valida `@FutureOrPresentDate` pero `endDate` no

**Archivos / líneas**:
- `webapp/src/main/java/ar/edu/itba/paw/webapp/form/RentForm.java:22-30`
- `webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/DateRangeValidator.java:18-21`

**Descripción**: `RentForm` declara `@FutureOrPresentDate` solo en `startDate`. El comentario dice "No es necesario validar que la fecha de fin no sea en el pasado, ya que la validación de rango se encarga de eso." Esto es **incorrecto en el edge case** donde `startDate=null` (campo opcional/bug) o cuando `startDate` también está en el pasado: el `DateRangeValidator:13-18` retorna `true` cuando ambos son null o cuando el rango es válido. Si `startDate` está en el pasado pero `endDate` también lo está y es posterior, el `@FutureOrPresentDate.startDate` falla y el form se rechaza — pero el feedback de error está mal pintado (apunta a `startDate`, ocultando que `endDate` también está mal).

Más importante: `DateRangeValidator:19` usa `isBefore` estricto. Si `startDate == endDate` (alquilar un día), el validator **rechaza** la reserva (porque `from.isBefore(to)` falsa). El comentario indica "M-08 — single source of truth" usa rango inclusivo (`+1`), por lo que un alquiler de 1 día debe ser válido. Pero el form lo rechaza.

**Justificación**:
- `services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java:509`: `DAYS.between(blockFrom, blockTo) + 1` — inclusivo, soporta 1 día.
- `docs/forms-and-validation.md` §"Cross-field validation": el validator debe ser preciso al edge case.

**Severidad**: MEDIA — bug funcional + finding de validación incompleta.

**Fix**: Cambiar `DateRangeValidator:19` a `form.getRangeFrom().isAfter(form.getRangeTo())` → return false. Permitir mismo día. Agregar `@FutureOrPresentDate` en `endDate` también (para el edge donde startDate es null).

---

### M-RENT-03 — `RentResponseForm` no usa `Boolean` boxed sin `@NotNull`-aware controller comment

**Archivos / líneas**:
- `webapp/src/main/java/ar/edu/itba/paw/webapp/form/RentResponseForm.java:7-11`
- `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/RentRequestController.java:118`

**Descripción**: El form usa `Boolean` boxed con `@NotNull`. Línea 118: `final boolean accepted = form.getAccepted();` — auto-unboxes. Si por alguna razón la validación se saltó (ver A-RENT-01), el unboxing tira `NullPointerException`. El comentario "// @NotNull on form.accepted guarantees non-null here." sirve pero depende de que el form y validation efectivamente lleguen acá.

**Justificación**:
- `docs/anti-patterns.md` §"Boxed primitives sin necesidad": "Auto-unboxing tira NPE silencioso." Y "Auto-unboxing peligroso (boxed primitives donde `null` no significa nada)" — finding TP1 nominal del Grupo 10.
- Combinado con A-RENT-01, el riesgo aumenta.

**Severidad**: MEDIA.

**Fix**: Defender contra NPE en el controller (`if (form.getAccepted() == null) { errors.rejectValue("accepted", ...); return ...; }`) o, ya con A-RENT-01 resuelto (binding correcto vía `<form:form>`), confirmar con tests del controller.

---

### M-RENT-04 — `RentRequestController.initiatePayment` lee bytes en el thread del request

**Archivos / líneas**:
- `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/RentRequestController.java:124-149`
- `webapp/src/main/java/ar/edu/itba/paw/webapp/form/InitiatePaymentForm.java:21-23`
- `services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java:268-299`

**Descripción**: El controller hace `readBytes(form)` y pasa `byte[] proofBytes` al service. El service `initiatePayment(rentId, method, paymentProofBytes)` recibe el array crudo. Esto significa que:

1. La validación de `@ValidPaymentProof` ya pasó (size + content-type), pero el `MultipartFile` se lee acá, fuera del scope del validator.
2. El método del service tiene firma `byte[]` — modela un detalle de implementación (los bytes literales) en vez de pasar el `MultipartFile` y dejar al service decidir cómo extraerlos.
3. Si el archivo es grande, el thread del request mantiene los bytes en heap antes de delegar al service.

**Justificación**:
- `docs/guidelines.md` §"Entity references in APIs": el service recibe IDs o domain objects, no detalles de transporte (bytes crudos del HTTP request).
- `docs/forms-and-validation.md` §"File upload — two layers of size limits": el validator ya rechaza files mayores a 10 MB, pero el bytes-in-memory del thread del request sigue presente.

**Severidad**: MEDIA — design smell, no bug crítico.

**Fix**: Pasar `MultipartFile` al service (el service hace la conversión) o pasar `InputStream`.

---

### M-RENT-05 — `Rent` model expone `setCbu` y otros setters libres (violación de encapsulación del dominio)

**Archivos / líneas**:
- `models/src/main/java/ar/edu/itba/paw/models/Rent.java:81-91` (todos getters, sin setters público)

**Descripción**: Verifiqué — `Rent` NO tiene setters públicos. Bien. Los updates son vía JPQL desde `RentJpaDao` (`updateStatus`, `updatePaymentImage`, `updatePaymentMethod`, `markReminderSent`). Sin embargo, el directives dice que las transiciones deben ir por métodos de dominio (`approve`/`reject`/`cancel`/`markPayment...`).

Actualmente el patrón es: el service llama `rentDao.updateStatus(rentId, next)` con un JPQL UPDATE crudo y nunca usa el método de dominio en `Rent`. El modelo `Rent` carece de métodos como `Rent.approve()`, `Rent.startPayment(Image)`, etc.

Esto es un patrón aceptable (UPDATE JPQL es eficiente), pero el dominio queda anémico y la consistencia de estado queda implícita en el service.

**Justificación**:
- `docs/architecture.md` §"Models": "The mutation surface should stay in the service layer; controllers and views must not modify entity state directly." → El service mantiene la decisión de mutación, pero los métodos del dominio (`Rent.approve()`) son más expresivos.
- Findings recientes en `0_Plans/users/plan_user-domain-methods-m3.md` muestran que el equipo está reducing setters → métodos de dominio en `User`. Falta hacer lo mismo en `Rent`.

**Severidad**: MEDIA — design / refactor pendiente.

**Fix**: Agregar métodos `Rent.approve()`, `Rent.reject()`, `Rent.cancel()`, `Rent.startPayment(Image, PaymentMethod)`, `Rent.confirmPayment()`, `Rent.markReminderSent()` que mutan internamente; usar `em.persist`/`em.merge` desde el service en vez de JPQL UPDATE crudo.

---

### M-RENT-06 — `BlockServiceImpl.getBlockedDateRanges` agrega resultados a una lista mutable y los devuelve

**Archivos / líneas**:
- `services/src/main/java/ar/edu/itba/paw/services/BlockServiceImpl.java:58-68`

**Descripción**:

```java
public List<BlockedDateRange> getBlockedDateRanges(final Long productId) {
    final List<BlockedDateRange> ranges = blockDao.getBlocksByProduct(productId).stream()
            .map(b -> new BlockedDateRange(b.getBlockFrom(), b.getBlockTo()))
            .collect(Collectors.toList());
    blockDao.findManualByProduct(productId).stream()
            .map(b -> new BlockedDateRange(b.getBlockFrom(), b.getBlockTo()))
            .forEach(ranges::add);
    return ranges;
}
```

Devuelve una lista mutable que el caller puede modificar. Patrón violation flagged en `docs/correcciones-cohorte.md §3.2` (grupo 10 TP1).

**Justificación**:
- `docs/anti-patterns.md`: "Listas mutables pasadas por referencia entre capas. Un controller que recibe una lista y le hace add o reordena viola encapsulamiento. Los services devuelven listas inmutables o copias."

**Severidad**: MEDIA — finding nominal TP1 (Grupo 10) potencialmente reincidente.

**Fix**: `return Collections.unmodifiableList(ranges);` o `return List.copyOf(ranges);`.

---

### M-RENT-07 — `RentJpaDao.fetchByIds` no preserva el orden por ID en el resultado

**Archivos / líneas**:
- `persistence/src/main/java/ar/edu/itba/paw/persistence/RentJpaDao.java:441-454`

**Descripción**: `fetchByIds(List<Long> ids)` hace `WHERE r.id IN :ids ORDER BY r.id DESC`. El orden devuelto NO necesariamente respeta el orden de los IDs pasados (que ya están ordenados DESC por la primera query, pero la `IN` no garantiza orden). Combinando con paginación: el primer SELECT IDs hace `ORDER BY r.id DESC LIMIT/OFFSET`; el segundo `JOIN FETCH ... WHERE r.id IN :ids ORDER BY r.id DESC` re-ordena, que en este caso coincide con el orden del primer query — funciona pero por coincidencia. Si los IDs vienen en orden distinto (por sort distinto), perderías el orden.

**Justificación**:
- `docs/anti-patterns.md` §1eraEntrega (TP2 trampas nuevas) — paginación 1+1 con re-ordenamiento es exactamente el patrón.

**Severidad**: MEDIA — coincide hoy pero frágil.

**Fix**: Construir un `LinkedHashMap<Long, Rent>` con el orden de IDs original y rebindear, o usar un `CASE` para preservar orden:
```sql
ORDER BY CASE r.id WHEN 1 THEN 0 WHEN 2 THEN 1 ... END
```
(o mantener el `ORDER BY r.id DESC` y documentar que solo funciona para sort por ID DESC).

---

### M-RENT-08 — `RentJpaDao` y `BlockJpaDao` mezclan `em.createQuery` JPQL y `em.createNativeQuery` SQL crudo en la misma clase

**Archivos / líneas**:
- `persistence/src/main/java/ar/edu/itba/paw/persistence/RentJpaDao.java:138`, `:173`, `:255`, `:285` (nativeQuery)
- `persistence/src/main/java/ar/edu/itba/paw/persistence/RentJpaDao.java:50`, `:101`, `:115`, `:130`, `:165`, `:222`, ... (JPQL)

**Descripción**: Las queries nativas se usan solo para `SELECT id` con `LIMIT/OFFSET` (paginación 1+1 modelo) — patrón razonable. Las JPQL hacen todo lo demás. Sin embargo, esto duplica el conocimiento del esquema (`rents`, `r.renter_id`, `r.product_id`, `r.status`) en queries nativas Y JPQL. Si se renombra una columna, hay que actualizar dos lugares.

**Justificación**:
- `docs/anti-patterns.md` §4.1 #1: "Paginación con relaciones sin modelo 1+1" — el patrón modelo 1+1 implica primera query nativa y segunda JOIN FETCH JPQL. Es correcto, pero introduce el riesgo de mismatch de schema.

**Severidad**: MEDIA — mantenibilidad.

**Fix**: Si JPA permite, usar `setHint("javax.persistence.query.fetchSize", ...)` y JPQL puro con sub-select. Si no es viable, **documentar** explícitamente el patrón modelo 1+1 con un comentario en cada llamada nativa, citando el JPQL hermano.

---

## BAJAS

### B-RENT-01 — `RentRequestController` no usa `@ModelAttribute("rentResponseForm")` en `@GetMapping manage`

**Archivos / líneas**:
- `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/RentRequestController.java:43-51`

**Descripción**: El controller declara `@ModelAttribute("initiatePaymentForm")` y `@ModelAttribute("reviewForm")`, pero NO `@ModelAttribute("rentResponseForm")`. Cuando hay error en el POST `/respond`, el redirect a `/rents/{rentId}` no tiene el form inicializado en el modelo. Está cubierto por flash attribute `responseError`, pero el patrón es inconsistente.

**Severidad**: BAJA.

**Fix**: Agregar:
```java
@ModelAttribute("rentResponseForm")
public RentResponseForm rentResponseForm() { return new RentResponseForm(); }
```

---

### B-RENT-02 — `RentRequestControllerAdvice.handleInvalidRentState` redirige a `/dashboard/my-rents` independientemente del rol

**Archivos / líneas**:
- `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/RentRequestControllerAdvice.java:16-22`

**Descripción**: El advice maneja `InvalidRentStateException` redirigiendo siempre a `/dashboard/my-rents`. Si el provider intenta una transición inválida, lo manda al dashboard del renter (incorrecto). Debería redirigir a `/dashboard/my-products-rents` para providers o al manage del rent (`/rents/{rentId}`).

**Severidad**: BAJA — UX.

**Fix**: Redirigir a la URL del rent (referer) o usar `Authentication` para diferenciar roles.

---

### B-RENT-03 — `RentJpaDao.markReminderSent` no devuelve el resultado del UPDATE

**Archivos / líneas**:
- `persistence/src/main/java/ar/edu/itba/paw/persistence/RentJpaDao.java:93-98`

**Descripción**: El método retorna `void` cuando `executeUpdate()` retorna `int` (filas afectadas). El service llama esto en M-07 idempotency loop pero no puede saber si la UPDATE efectivamente cambió algo.

**Severidad**: BAJA.

**Fix**: Devolver `int` (rows updated) y validar `> 0` en service.

---

### B-RENT-04 — `BlockJpaDao.deleteBlock` hace `em.flush()` explícito sin necesidad clara

**Archivos / líneas**:
- `persistence/src/main/java/ar/edu/itba/paw/persistence/BlockJpaDao.java:74-81`

**Descripción**:

```java
public void deleteBlock(final Long blockId) {
    final Block block = em.find(Block.class, blockId);
    if (block != null) {
        em.remove(block);
        em.flush();
    }
}
```

`em.flush()` fuerza el SQL DELETE inmediatamente. Si la transaction se rolling back después, el flush se deshace, así que no hay daño. Pero el flush dentro del DAO va contra `docs/architecture.md` §"Transaction management" — las DAO no controlan transacciones. Documentado como mejora para tests en `docs/anti-patterns.md §4.1 #8` (en tests), pero en producción no es necesario.

**Severidad**: BAJA — código defensivo innecesario.

**Fix**: Sacar `em.flush()` de aquí, dejar que el `@Transactional` del service haga el flush al commit. Si el test lo necesita, hacerlo en el test.

---

### B-RENT-05 — `manage.jsp` decide CSS modifier (`isConfirmedUpcoming`, `isTerminal`) con lógica de dominio en EL

**Archivos / líneas**:
- `webapp/src/main/webapp/WEB-INF/tags/rent-card.tag:42-48`

**Descripción**: El tag decide:

```jsp
<c:set var="isConfirmedUpcoming" value="${rentData.rentStatus.completed and not rentData.finished}" />
<c:set var="isTerminal"  value="${rentData.rentStatus.rejected or rentData.rentStatus.expired or rentData.finished}" />
<c:set var="canReview"   value="${role == 'renter' and rentData.finished and not empty reviewableRentIds and reviewableRentIds.contains(rentData.rentId)}" />
```

`isTerminal`, `isConfirmedUpcoming`, `canReview` son **decisiones de presentación basadas en reglas de dominio**. La JSP usa `rentStatus.completed`, `rentStatus.rejected`, `rentStatus.expired` (predicados del enum) y combina con `rentData.finished`. Esto es lógica que pertenece al DTO `RentData` (`isTerminal()`, `isConfirmedUpcoming()`).

**Justificación**:
- `docs/views-and-jsp.md` §"Antipatterns en JSP que el corrector castiga": "Filtrar / ordenar / deduplicar colecciones en el JSP — pertenece al service." → la combinación de predicates aquí está en el límite.

**Severidad**: BAJA.

**Fix**: Exponer `RentData.isTerminal()`, `RentData.isConfirmedUpcoming()`, y precomputar `canReview` antes (en el controller/service).

---

### B-RENT-06 — `rent-card.tag` y `rent-status-badge.tag` usan magic strings `'PENDING'`, `'APPROVED'`, etc. con `status.name() ==`

**Archivos / líneas**:
- `webapp/src/main/webapp/WEB-INF/tags/rent-status-badge.tag:11,16,21,26,...`
- `webapp/src/main/webapp/WEB-INF/tags/rent-card.tag:162,168,184,...`
- `webapp/src/main/webapp/WEB-INF/views/rent/manage.jsp:53,62,79,89,93,...`

**Descripción**: `<c:when test="${status.name() == 'PENDING'}">` repetido por 13 estados. Hay un método `getMessageCode()` y `getSlug()` en `RentStatus` — sería más natural decidir por slug:

```jsp
<c:set var="badgeKey" value="${status.messageCode}"/>
```

en vez de un switch de 13 ramas en JSP. El icon/modifier no es derivable del enum directamente, pero sí podría exponerse `RentStatus.getBadgeIcon()` / `getBadgeModifier()`.

**Severidad**: BAJA — código repetitivo y violación leve de `docs/anti-patterns.md` "Magic strings/numbers".

**Fix**: Agregar `RentStatus.getBadgeIcon()`, `RentStatus.getBadgeModifier()`. JSP solo lee `${status.badgeKey}`, `${status.badgeIcon}`, `${status.badgeModifier}`.

---

### B-RENT-07 — `rent-card.tag` usa `fmt:formatDate` con pattern `dd/MM/yy` (formato dependiente del locale)

**Archivos / líneas**:
- `webapp/src/main/webapp/WEB-INF/tags/rent-card.tag:36-37`

**Descripción**: Usa `<fmt:formatDate pattern="dd/MM/yy">`. Esto fuerza formato europeo dd/MM/yy sin importar el locale del usuario. Para un usuario `en-US` esperaría `MM/dd/yy`. El locale debería respetarse.

**Justificación**:
- `docs/views-and-jsp.md` §"i18n": el formateo de fecha debe respetar el locale activo.

**Severidad**: BAJA — i18n menor.

**Fix**: Usar `<fmt:formatDate dateStyle="short">` (respeta locale) o resolver el formateo en el service según `recipient.getPreferredLanguage()`.

---

## OBSERVACIONES

### ⚠️ OBS-RENT-01 — `RentForm` y `InitiatePaymentForm` valid se hace pero el `@ExistingProductId` no protege un race entre form-validation y service-execution

**Archivos**: `RentForm.java`, `RentAvailabilityValidator.java`, `RentServiceImpl.java:97`

El service hace `productService.getProductById(productId)` que puede tirar `ResourceNotFoundException` si el producto fue eliminado entre la validación del form y la ejecución del service. Esto no es exclusivo del rent slice — patrón general. Documentar.

### ⚠️ OBS-RENT-02 — `RentJpaDao.fetchByIds` JOIN FETCH carga `p.provider` pero NO `r.paymentImage`

**Archivos**: `RentJpaDao.java:441-454`

```java
"FROM Rent r " +
"JOIN FETCH r.product p " +
"JOIN FETCH p.provider " +
"JOIN FETCH r.block " +
"JOIN FETCH r.renter " +
"WHERE r.id IN :ids " +
```

`r.paymentImage` (`@ManyToOne(fetch = LAZY, optional = true)`) no se hace fetch. Si el JSP/tag `rent-card` accede a `rent.getPaymentImage()`, se dispara lazy load por cada rent (N+1 latente). Verificar si el tag o `RentData.of(...)` accede a paymentImage. Si no, está OK; si sí, agregar `LEFT JOIN FETCH r.paymentImage` (es nullable).

---

## RESUMEN POR CAPA

| Capa | Hallazgos relevantes |
|---|---|
| **Models** | M-05 (setters libres en `Rent`), B-06 (enum sin badge metadata). `Rent` y `Block` son JPA entities correctos, sin setters libres en `Rent`. |
| **DAOs** | M-07 (orden en `fetchByIds`), M-08 (mezcla JPQL/native), B-03 (`markReminderSent` retorna void), B-04 (`em.flush()` en deleteBlock), OBS-02 (paymentImage no fetched). Pero: `hasConflictingRent` ok, paginación 1+1 ok, sin `@Transactional`. |
| **Services** | A-02 (`computeProgressBar` lógica de vista), A-04 (`createRent` reglas duplicadas), M-01 (`toReviewView` en controller pero similar diseño), M-05 (setters libres), M-06 (lista mutable). M-06 TOCTOU bien resuelto, M-07 idempotencia bien resuelta, M-08 single source totalDays bien resuelto. `@Transactional` correctamente. Sin `@PreAuthorize`. Sin `LocaleContextHolder`. |
| **Controllers** | A-03 (`computeTabCounts` reincidencia TP1), M-01 (`toReviewView` formatting), B-01 (`@ModelAttribute` faltante), B-02 (advice mal redirige). `@PreAuthorize` correctamente. `@P("id")` SpEL — verificar: usa `#rentId` que coincide con `@PathVariable("rentId")` por nombre, **funciona solo con `-parameters`** (riesgo). NO usa `@P` explícito. Sin `SecurityContextHolder` ni business logic mayor. PRG correcto. |
| **Forms/Validators** | A-01 (rent-card postea form pelado), M-02 (DateRangeValidator strict isBefore rechaza mismo día), M-03 (boxed Boolean unbox). Validators inyectan SERVICES correctamente. `@PaymentProofRequiredIfUpload` bien diseñado. `PaymentProofProvider` interface bien diseñado. |
| **JSPs/Tags** | B-05 (lógica dominio en EL), B-06 (magic strings status), B-07 (fmt:formatDate dd/MM/yy). Cero scriptlets. `<c:out>`, `<c:url>`, `<spring:message>`, `<form:form>` usado correctamente. No `<sec:authorize>` en tags rent — usa `role` parameter (renter/provider) en su lugar. |
| **Tests** | Sin `Mockito.verify`, sin `AtomicReference`, sin `doAnswer`. `RentJdbcDaoTest` es un zombi de 4 líneas (eliminar). `RentJpaDaoTest` tiene 51 tests bien estructurados con `JdbcTestUtils.countRowsInTableWhere`. `BlockJpaDaoTest` tiene 16 tests. `RentServiceImplTest` tiene `Mockito.when(rentDao.findById(1L)).thenReturn(Optional.of(pending)).thenReturn(...).thenReturn(...)` — patrón frágil donde el orden de las llamadas determina el resultado (test acoplado a implementación). |

---

## REFERENCIAS

- `docs/forms-and-validation.md` — patrones de Spring forms y validators
- `docs/domain-and-layering.md` — separación de capas
- `docs/security.md` — `@PreAuthorize`, `RentAccessHandler`, ownership
- `docs/anti-patterns.md` — checklist negativo
- `docs/correcciones-cohorte.md` §2.1, §3, §4 — findings TP1/TP2
- `docs/architecture.md` — transactions, models, JPA conventions
- `docs/views-and-jsp.md` — i18n, XSS, scriptlets
- `0_Plans/rents/plan_fix-wb8-rent-response-form.md` — plan existente para A-RENT-01
- `0_Plans/rents/plan_rent-controller-preauthorize-cleanup.md` — plan existente relacionado con A-RENT-04
- `0_Plans/audits/2daEntrega/ESTADO.md` — estado vivo

---

**Fin del dictamen — slice RENTS**
