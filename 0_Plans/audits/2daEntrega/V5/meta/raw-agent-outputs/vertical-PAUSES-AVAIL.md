# Vertical Slice Audit — PAUSES-AVAIL

> Forensic audit del slice **scheduled pauses + product availability viewer + i18n bundles + design-system compliance**.
> Commit `caafdf0`, branch `main`. Auditor: Claude Opus 4.7.

Prefijos: **S** seguridad · **L** layering · **A** anti-pattern PAW · **M** mantenibilidad · **V** vista · **T** test · **B** business-logic · **C** CSS · **I** i18n. Severidad: 🔴 crítica · 🟠 alta · 🟡 media · 🔵 baja · ⚠️ observación.

---

## A. Hallazgos

### A-01 🟠 `B` — Business logic en JavaScript: selección de precio efectivo

**Archivo:** `webapp/src/main/webapp/assets/js/calendar-shared.js:116-122`

```javascript
effectivePriceAt: function (isoDate, specialPrices, defaultPrice) {
  for (var i = 0; i < specialPrices.length; i++) {
    var p = specialPrices[i];
    if (p.from <= isoDate && p.to >= isoDate) { return parseFloat(p.amount); }
  }
  return defaultPrice;
}
```

La función decide **qué precio aplica** en una fecha dada (special vs default). Es exactamente la regla de negocio que el server resuelve en `ProductServiceImpl.computeRentPrice` (`services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java:457-460`) y duplica la lógica vista en `services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java:463-596` (`computeRentPriceFromPrices`).

Usada desde `availability-calendar.tag:403` y `calendar.tag:552` para pintar precios en celdas — pero **decidir** cuál pintar es business logic.

**Justificación:**
- `docs/domain-and-layering.md` (Views & JavaScript): _"They must NOT: decide which price applies; resolve conflicts between domain entities; apply fallback rules"_.
- `docs/anti-patterns.md` (§Severidad: error conceptual grave — Lógica de negocio en controllers/views): _"controllers/views/JavaScript must not decide which price applies"_.
- `docs/correcciones-cohorte.md` §3.1 — patrón #1 transversal castigado: _"Lógica de negocio en controllers/JS"_. Reincidente TP1→TP2 → **penalización doble**.

**Fix:** el server debe entregar el precio ya resuelto por fecha (DTO `{ from, to, amount }` con segmentos no solapantes; o un endpoint `GET /products/{id}/prices?from=X&to=Y` consumido por el calendario). El JS solo lookup `O(1)` por fecha, sin "primer match gana, sino fallback".

---

### A-02 🟠 `V` `A` — `<form:errors path="pauseTo">` silencia errores de `pauseFrom`

**Archivo:** `webapp/src/main/webapp/WEB-INF/views/pauses/manage.jsp:105`

```jsp
<form:errors path="pauseTo" cssClass="invalid-feedback d-block" element="div"/>
```

`PauseForm.pauseFrom` (form/PauseForm.java:14-17) está anotada con `@NotNull` y `@FutureOrPresentDate` (validation/annotations/FutureOrPresentDate.java:14-17). Si el usuario manda `pauseFrom=null` o `pauseFrom=2020-01-01`, el binding genera un FieldError sobre `pauseFrom`, pero **el JSP solo renderiza errores de `pauseTo`** → el usuario ve la página sin mensaje y no sabe por qué la pausa no se creó.

`DateRangeValidator.java:24` redirige `validation.dateRange.invalid` a `pauseTo` correctamente, pero los errores específicos por field (NotNull / FutureOrPresentDate) sobre `pauseFrom` quedan huérfanos.

**Justificación:**
- `docs/forms-and-validation.md` (Cross-field validation): el patrón `addPropertyNode(form.getRangeErrorField())` solo aplica al constraint a nivel clase; los `@NotNull/@FutureOrPresentDate` field-level se imputan a su propio field.
- `docs/anti-patterns.md` §Severidad estilo: _"Tests sin cubrir paths de error"_ — aplica equivalente UI: forms sin renderizar errores reales.

**Fix:** agregar `<form:errors path="pauseFrom" .../>` antes de `pauseTo`, o un global `<form:errors path="*"/>`.

---

### A-03 🟡 `M` `L` — Dos queries cuasi-duplicadas con semántica idéntica (`findManualByProduct` vs `findPauseBlocksByProduct`)

**Archivo:** `persistence/src/main/java/ar/edu/itba/paw/persistence/BlockJpaDao.java:37-46` y `:65-72`

```java
// findPauseBlocksByProduct  (línea 37-46)
"SELECT b FROM Block b WHERE b.product.id = :productId " +
"AND NOT EXISTS (SELECT r FROM Rent r WHERE r.block = b) " +
"ORDER BY b.blockFrom ASC"

// findManualByProduct  (línea 65-72)
"SELECT b FROM Block b WHERE b.product.id = :productId " +
"AND b.id NOT IN (SELECT r.block.id FROM Rent r)"
```

Ambas devuelven "blocks sin Rent asociado" (= pausas manuales del provider). Diferencias:

1. **Ordenamiento:** la primera ordena por `blockFrom`, la segunda no — diferencia no documentada.
2. **Operador:** `NOT EXISTS` vs `NOT IN`. Si `Rent.block_id` admite `NULL` en algún contexto, el `NOT IN` puede devolver lista vacía espuriamente (gotcha clásico de SQL).
3. **Filtro:** `findManualByProduct` **NO filtra `r.block.product.id = :productId`** en el subquery — comprueba "no rent en ningún producto", o sea es semánticamente equivalente sólo por accidente del 1:1 entre Block y Rent.

Ambas son llamadas desde el mismo slice (`PausesController` line 85 y 86, `ProductAvailabilityController` línea 51).

**Justificación:**
- `docs/guidelines.md` (Single Source of Truth): _"Every business rule must have a single authoritative implementation. The same rule must NOT be duplicated"_.
- `docs/correcciones-cohorte.md` §4.1 trampa #2: _"Modelo 1+1 / queries duplicadas / paginación in-memory"_.

**Fix:** unificar a una sola query con flag opcional `orderBy`; o usar `findManualByProduct` (sin orden) y ordenar en el caller.

---

### A-04 🟡 `T` — Coverage gap: `BlockServiceImpl` tests no cubren ningún método del slice

**Archivo:** `services/src/test/java/ar/edu/itba/paw/services/BlockServiceImplTest.java`

5 tests existentes:
- `testCreateBlockWhenValidThenReturnsCreatedBlock` (cubre `createBlock`, no `createManualBlock`)
- `testFindByIdWhenBlockExistsThenReturnsBlock`
- `testFindByIdWhenBlockDoesNotExistThenReturnsEmpty`
- `testGetBlocksByProductWhenSomeBlocksExistThenReturnsList`
- `testGetBlocksByProductWhenNoBlocksThenReturnsEmptyList`

**Faltantes** (todos métodos `@Transactional` con lógica propia, no passthroughs):

| Método | Lógica que debería testearse |
|---|---|
| `createManualBlock` (línea 72-81) | Happy path (LocalDate.now() OK) + unhappy path (`blockFrom.isBefore(LocalDate.now())` → `InvalidBlockDateException`) |
| `deleteManualBlock` (línea 85-94) | Happy path + 2 unhappy paths: block inexistente → `ResourceNotFoundException`; block.product != productId → `ResourceNotFoundException` (path-integrity) |
| `findPauseBlocksByProduct` (línea 54-56) | Passthrough — quizá no requiere test |
| `getBlockedDateRanges` (línea 60-68) | Combina 2 DAOs y mapea — tiene lógica |

**Justificación:**
- `docs/testing.md` (Required test coverage): _"For each service method that mutates state: One test for the happy path. One test per business rule that can reject the input"_.
- `docs/correcciones-cohorte.md` §3.1 #6 transversal: tests no unitarios / `Mockito.verify` / faltantes. La cátedra exige cubrir mutaciones y unhappy paths.
- `docs/anti-patterns.md` §Severidad conceptual grave — _"No tener tests. Es un requerimiento del enunciado"_.

**Fix:** agregar `testCreateManualBlockWhenPastThenThrowsInvalidBlockDate`, `testCreateManualBlockWhenTodayThenReturnsBlock`, `testDeleteManualBlockWhenBlockNotFoundThenThrows`, `testDeleteManualBlockWhenWrongProductThenThrows`, `testDeleteManualBlockWhenValidThenDeletes`.

---

### A-05 🟡 `B` — `createManualBlock` no valida overlap con rents/pauses existentes

**Archivo:** `services/src/main/java/ar/edu/itba/paw/services/BlockServiceImpl.java:72-81`

```java
@Transactional
public Block createManualBlock(final LocalDate blockFrom, final LocalDate blockTo,
                               final Long productId) {
    if (blockFrom.isBefore(LocalDate.now())) {
        throw new InvalidBlockDateException(blockFrom);
    }
    final Block block = blockDao.createBlock(blockFrom, blockTo, productId);
    ...
}
```

Único check: `blockFrom` no pasado. **No valida:**
1. `blockFrom <= blockTo` (ya cubierto en form, pero el service no debería confiar — defensa en profundidad).
2. Overlap con rents activos (PENDING/APPROVED/PAYMENT_*). Si crea una pausa que solapa con una reserva, la UI muestra ambos overlays pero el JSON envía a un usuario una reserva que el provider acaba de "pausar" → inconsistencia funcional.
3. Overlap con otras pausas (no es bloqueante pero genera filas redundantes).

`docs/forms-and-validation.md` (Controllers must NOT redo validation): _"the service assumes the input is already validated. Exception: when a business rule is critical for **domain consistency**"_ — overlap con rents es exactamente "domain consistency".

**Justificación:**
- `docs/domain-and-layering.md` (Services): _"All business logic belongs in services"_ — la regla "no se puede pausar fechas reservadas" es business logic.
- `docs/forms-and-validation.md`: business rules críticos para domain consistency van en services.

**Fix:** consultar `rentService.findActiveByProduct(productId)` y rechazar si algún `Rent.block` solapa con `[blockFrom, blockTo]`.

---

### A-06 🟡 `B` `M` — `BlockedDateRange` como modelo "stringly typed" en lugar de `LocalDate`

**Archivo:** `models/src/main/java/ar/edu/itba/paw/models/BlockedDateRange.java:5-17`

```java
public final class BlockedDateRange {
    private final String from;
    private final String to;

    public BlockedDateRange(final LocalDate from, final LocalDate to) {
        this.from = from != null ? from.toString() : null;
        this.to   = to   != null ? to.toString()   : null;
    }
    public String getFrom() { return from; }
    public String getTo()   { return to; }
}
```

El "modelo" almacena strings. Justificado solo por el comentario `"ISO format yyyy-MM-dd — contract with the calendar JS frontend"` — esto **no es un modelo de dominio, es un DTO de transporte JSON**. El cliente JSON necesita strings; un modelo del dominio no.

**Justificación:**
- `docs/guidelines.md` (Magic Strings & Magic Numbers): el modelo de dominio debe usar tipos fuertes; la transformación a ISO ocurre en el límite (controller, DTO o `@JsonSerialize`).
- `docs/anti-patterns.md` §Severidad grave: _"Modelos del dominio con fechas formateadas como `String` — el formateo es responsabilidad de la vista, no del modelo"_.

**Fix:** mover la clase a `webapp/.../dto/BlockedDateRangeDto` (o equivalente) con campos `LocalDate` y registrar `JavaTimeModule` en el `ObjectMapper` (que ya ISO-formatea LocalDate por default). El modelo de dominio si lo hace falta puede llamarse simplemente `DateRange { LocalDate from; LocalDate to; }`.

---

### A-07 🟡 `C` — Hex hardcodeado `#ffffff` en `calendar.css` fuera de `colors.css`

**Archivo:** `webapp/src/main/webapp/css/calendar.css:116, 172, 186, 220`

4 ocurrencias literales de `#ffffff` (background-color, color) sin pasar por `var(--color-text-on-accent)` o `var(--color-surface)`. El proyecto tiene tokens semánticos:

```
Surface:    --color-bg, --color-surface, --color-surface-elev, --color-surface-muted
Text:       --color-text, --color-text-muted, --color-text-subtle, --color-text-on-accent
```

**Justificación:**
- `docs/design-system.md` §2 (Design tokens — fuente única): _"Todos los tokens viven en `colors.css` como CSS variables en `:root` y `:root[data-theme="dark"]`. **Nunca** hardcodear valores HEX en otros archivos — usar la variable"_.
- `CLAUDE.md` (CSS Guidelines — Preferred approach): _"Use Bootstrap utility classes... Keep separation of concerns"_.
- `docs/anti-patterns.md` no lo lista explícitamente pero infringe la directiva del design-system.

**Impacto:** dark mode no funciona en esas líneas — quedan literalmente blanco aunque el resto del tema cambie.

**Fix:** reemplazar por `var(--color-text-on-accent)` o `var(--color-surface)` según contexto.

---

### A-08 🟡 `M` — `DateRangeValidator` rechaza el caso `from == to` con mensaje "la fecha de fin debe ser posterior" sin permitir pausa de un solo día

**Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/DateRangeValidator.java:19`

```java
if (form.getRangeFrom().isBefore(form.getRangeTo())) {
    return true;
}
```

`isBefore` es estricto: `from == to` → falla. Para PauseForm esto significa que **no se puede crear una pausa de un día** (`from = to = 2025-12-25`). Si el equipo quiso eso explícitamente, OK; pero como `RentDateRangeValidator` se reusa con la misma lógica via interface `DateRange`, podría haber tensión con la UX esperada.

**Justificación:**
- `docs/forms-and-validation.md` (Cross-field validation): se debe decidir explícitamente y documentar la semántica del rango.
- `docs/domain-and-layering.md` (Domain Invariants): si la app define "pausa = rango [from, to]" sin más, el caso 1-día debería ser válido.

**Fix sugerido:** cambiar a `!form.getRangeFrom().isAfter(form.getRangeTo())` (acepta `from == to`) — o documentar en `PauseForm` que la pausa requiere ≥ 2 días.

---

### A-09 🔵 `V` — `<spring:message>` para `availability.title` resuelto dos veces en `availability.jsp`

**Archivo:** `webapp/src/main/webapp/WEB-INF/views/products/availability.jsp:14, 24`

```jsp
<title><spring:message code="availability.title"/> — Rent The Slopes</title>
...
<spring:message code="availability.title"             var="pageTitle"/>
```

Doble lookup en MessageSource — micro-ineficiencia, no descontable.

**Justificación:** `docs/views-and-jsp.md` (i18n) recomienda capturar en variable una vez y reusar. Pattern minor.

**Fix:** asignar `var="pageTitle"` antes del `<title>` y usar `<c:out value="${pageTitle}"/>`.

---

### A-10 🔵 `C` — `_csrf` parameter hidden en `pauses/manage.jsp` pero CSRF está globalmente disabled

**Archivo:** `webapp/src/main/webapp/WEB-INF/views/pauses/manage.jsp:71`

```jsp
<input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}"/>
```

**Nota apéndice A (directiva):** no se reporta como hallazgo de CSRF. El JSP intenta cumplir, pero el token no se valida en server porque `WebAuthConfig.java:140` lo deshabilita. Es código muerto. Resulta observación de mantenibilidad.

**Justificación:** apéndice A directiva: no reportar CSRF disabled.

**Fix:** N/A (depende de la decisión global de CSRF, fuera de scope del slice).

---

### A-11 ⚠️ Observación — `manage.jsp` línea 64-67 imprime `pause.blockFrom`/`pause.blockTo` (LocalDate) directamente

**Archivo:** `webapp/src/main/webapp/WEB-INF/views/pauses/manage.jsp:66-67`

```jsp
<td><c:out value="${pause.blockFrom}"/></td>
<td><c:out value="${pause.blockTo}"/></td>
```

`LocalDate.toString()` devuelve ISO `yyyy-MM-dd`. Para el provider en una UI puede ser válido pero no respeta el locale del usuario (en `fr` los usuarios esperan `dd/MM/yyyy` o `dd MMM yyyy`). El proyecto tiene `<fmt:formatDate>` o `<spring:message>` con `MessageFormat` que aceptan `LocalDate` via converter.

**Justificación:** no hay directiva explícita en `docs/views-and-jsp.md` sobre format de fechas; observación de UX. No es violación.

---

### A-12 ⚠️ Observación — `availability.jsp:59` construye JSON literal con `<c:forEach>`

**Archivo:** `webapp/src/main/webapp/WEB-INF/views/products/availability.jsp:59`

```jsp
<c:set var="availSpecialPricesJson"><c:forEach var="sp" ...>...</c:forEach></c:set>
```

El comentario inline reconoce la mezcla: _"Each field is escaped with `<c:out>` instead of interpolating raw EL... the values are controlled (LocalDate ISO + BigDecimal), but escaping keeps any value from ever reaching a `<script>` unescaped"_. La técnica es defensiva pero el resultado es JSON construido a mano en JSTL — frágil si en el futuro se agrega un field con coma o comillas.

Idéal sería usar `JsonUtils.writeOrFallback(objectMapper, product.getEffectiveSpecialPrices(), "[]")` desde el controller. El controller ya inyecta `ObjectMapper`.

**Justificación:** `docs/domain-and-jsp.md` no prohíbe esto; pero es una decisión de arquitectura coherente con cómo el controller ya produce `rentedRangesJson` / `pausedRangesJson` (`ProductAvailabilityController.java:53-54`). Esta variante en JSP rompe la coherencia.

**Fix:** mover la serialización al controller, exponer como `model["availSpecialPricesJson"]`.

---

### A-13 🟡 `M` `L` — `BlockedDateRange` mismo nombre de clase en 2 lugares (modelo + Controller DTO inner class)

**Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProductAvailabilityController.java:82-96`

```java
public static final class DateRangeDto {
    private final String from;
    private final String to;
    private final String renter;
    ...
}
```

El controlador inventó `DateRangeDto` (con `renter`) — _necesario_ porque `BlockedDateRange` no tiene `renter`. Pero ambos hacen lo mismo (string `from`, `to`, opcionalmente `renter`). Se podría unificar con un único DTO con `renter` nullable, o componer por herencia. Hoy hay dos modelos para "rango de fechas serializable a JSON".

`PausesController` línea 91-92 usa `BlockedDateRange` para `pauseRanges` y `rentedRanges` (sin renter), mientras `ProductAvailabilityController` usa `DateRangeDto` para `rentedRanges` (con renter). El front en `availability-calendar.tag:135-146` lee siempre `r.renter || ""` y maneja la ausencia.

**Justificación:**
- `docs/guidelines.md` (Single Source of Truth): _"Every business rule must have a single authoritative implementation. The same rule must NOT be duplicated across: controllers, services, JSP/JavaScript, validators"_.

**Fix:** unificar en `webapp/.../dto/CalendarDateRangeDto` con `renter` opcional, mover a paquete `dto`.

---

### A-14 🔵 `V` — La JSP `availability.jsp` define `<script>` inline en lugar de archivo separado

**Archivo:** `webapp/src/main/webapp/WEB-INF/views/products/availability.jsp:131-239`

108 líneas de JS inline (`function highlightCalendarCells`, `clearHighlights`, hover handlers). El proyecto tiene la convención de `webapp/assets/js/*.js`:

```
assets/js/calendar-shared.js
assets/js/edit-images.js
assets/js/publish-form.js
assets/js/rent-manage.js
assets/js/review-form.js
assets/js/price-conflict-modal.js
```

Para el inline-script en `availability.jsp` no hay equivalente — es JS de pantalla, único para esta vista. La regla del corrector no es "todo JS en archivo" sino "no business logic", "no scriptlets", "no textos hardcoded". Este JS no tiene textos hardcoded UI (highlights vía CSS classes); no tiene business logic; toma datos del DOM via `data-*`.

**Justificación:** no hay directiva explícita, pero `docs/correcciones-cohorte.md` §2.1 marca como fix para nuestro grupo _"Mover `${productCanonicalUrl}` JS strings a `data-*` escapados"_ — el mismo espíritu (JS en archivo, parametrizado por `data-*`).

**Fix opcional:** mover a `assets/js/availability-hover.js` y exponer las constantes via `data-*` en el `<div id="availability-cal">`.

---

### A-15 🔵 `M` — `BlockServiceImpl` parámetro stringly-typed: `findPauseBlocksByProduct(Long)` y `findManualByProduct(Long)` coexisten

**Archivo:** `service-contracts/src/main/java/ar/edu/itba/paw/services/BlockService.java:17-21`

```java
List<Block> findManualByProduct(final Long productId);
List<Block> findPauseBlocksByProduct(Long productId);
List<BlockedDateRange> findManualBlockedRangesByProduct(Long productId);
```

3 métodos relacionados con "blocks manuales" — la convención de nombre no es uniforme (`findManual*` vs `findPauseBlocks*`). El call site del slice los usa así:

| Caller | Método | Por qué |
|---|---|---|
| `PausesController:85` | `findManualByProduct` | listar pausas en `manage.jsp` |
| `PausesController:86` | `findManualBlockedRangesByProduct` | feed al calendar tag |
| `ProductAvailabilityController:51` | `findPauseBlocksByProduct` | overlay del calendar |

Resultado: dos llamadas en el mismo controller (`PausesController`) sobre el **mismo dato** lógico — `List<Block>` vs `List<BlockedDateRange>`. N+1 lite: 2 queries cuando con 1 alcanza.

**Justificación:** `docs/guidelines.md` (Data Access & Performance): _"Avoid N+1 query patterns... Prefer fetching all required data in a single query"_.

**Fix:** el caller construye `BlockedDateRange` a partir de `List<Block>` ya en memoria (sin segunda query). Eliminar `findManualBlockedRangesByProduct` y mapear en el controller — o mejor, en un `BlockService.findManualAsBlocksAndRanges(productId)` que devuelva una tupla.

---

### A-16 ⚠️ Observación — Falta `@DateTimeFormat` sería innecesario, pero falta `@PastOrPresentDate`/`@Future*` sobre `pauseTo`

**Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/form/PauseForm.java:19-21`

`pauseTo` solo tiene `@NotNull` y `@DateTimeFormat`. No tiene `@FutureOrPresentDate`. Si el usuario manda `pauseFrom=today, pauseTo=2020-01-01`, el binding pasa, y `DateRangeValidator` lo rechaza por `from.isBefore(to)` falso → mensaje "la fecha de fin debe ser posterior" — correcto pero confuso (en realidad es del pasado).

**Justificación:** no hay directiva específica; mejora UX. Si `pauseTo` siempre debe ser ≥ today, agregar `@FutureOrPresentDate` da feedback más preciso.

---

### A-17 ⚠️ Observación — Locale fallback en `BlockedDateRange.toString()` silencioso

Cuando `LocalDate.toString()` corre, siempre da ISO (`yyyy-MM-dd`) — no depende del locale. OK aquí, pero documentarlo en el constructor previene futuros bugs si alguien cambia el `from.toString()` a `from.format(formatter)`.

**Justificación:** `docs/logging.md` (Async + ThreadLocal): los locale-dependent formatters tienen historia de bugs. Observación preventiva.

---

## B. Resumen por capa

| Capa | Hallazgos |
|---|---|
| Controllers (`PausesController`, `ProductAvailabilityController`) | A-13 (DTO duplicado), A-15 (call redundante a BlockService) |
| Forms (`PauseForm`) | A-02 (errores `pauseFrom` no renderizados), A-08 (`isBefore` estricto), A-16 (`@FutureOrPresentDate` faltante en `pauseTo`) |
| Services (`BlockServiceImpl`) | A-04 (test coverage), A-05 (no valida overlap con rents) |
| DAOs (`BlockJpaDao`) | A-03 (queries cuasi-duplicadas) |
| Models (`BlockedDateRange`) | A-06 (stringly typed) |
| JSP (`pauses/manage.jsp`, `products/availability.jsp`) | A-02, A-09, A-10, A-11, A-12, A-14 |
| Tags (`calendar.tag`, `availability-calendar.tag`) | (sin hallazgos directos — JS inline es heredado del legacy) |
| JS (`calendar-shared.js`) | A-01 (business logic — **alta**) |
| CSS (`calendar.css` + sniff cohorte) | A-07 (hex hardcoded) |
| i18n (4 bundles) | (paridad de keys: limpia; sin duplicados; sin huérfanas; `messages_es.properties` correctamente vacío) |
| Tests | A-04 (coverage gap en BlockServiceImpl) |

---

## C. Verificaciones limpias (lo que NO está mal)

- ✅ **CSRF**: NO se reporta (directiva apéndice A).
- ✅ **`!important`**: cero ocurrencias en CSS real (solo en comentarios de `inline-replacements.css`).
- ✅ **Scriptlets `<%`**: cero (excepto includes `<%@`).
- ✅ **`style="..."` HTML inline**: cero en JSP/tags del slice.
- ✅ **`onclick=`/`onchange=`/`onsubmit=` inline**: cero en JSP/tags del slice.
- ✅ **`console.log`/`alert`**: cero.
- ✅ **`@PreAuthorize` declarativo**: presente y correcto en todos los 4 endpoints (`PausesController:45, 54, 68` + `ProductAvailabilityController:44`), backed por `ProductAccessHandler.isOwner` (`auth/ProductAccessHandler.java:25-39`). Coherente con `docs/security.md`.
- ✅ **`@PathVariable("name")`**: nombres explícitos siempre (controllers en scope).
- ✅ **Paridad i18n**: 4 bundles tienen las mismas keys (0 diffs `comm -23`/`-13`). 0 duplicados.
- ✅ **`messages_es.properties`**: existe vacío con comentario explicativo (line 1-11). Coherente con `docs/views-and-jsp.md`.
- ✅ **`<c:url>` para todos los assets/URLs**: usado correctamente (no hay paths hardcodeados).
- ✅ **`<c:out>` para texto de usuario**: aplicado en `manage.jsp` y `availability.jsp` consistentemente (incluyendo `rent.renter.name`, `pause.blockFrom`, etc.).
- ✅ **`<spring:message>` para textos UI**: usado para todas las labels (incluyendo `aria-label` en calendar tags vía `fn:escapeXml`).
- ✅ **Sin business logic en controllers**: ambos controllers son orquestación pura (cargar service → poner en model → return view). `toRanges`/`toPauseRanges` en `ProductAvailabilityController:64-80` son `stream.map().collect()` puras de mapeo, no decisiones de negocio.
- ✅ **`@Transactional(readOnly = true)`** en todos los reads de `BlockServiceImpl`.
- ✅ **`ICU plural`**: no usado en bundles del slice (el proyecto sabe que está roto — el doc lo documenta).
- ✅ **JSON serialization centralizada**: `JsonUtils.writeOrFallback` (`util/JsonUtils.java:18-26`) usado coherentemente.
- ✅ **Logger SLF4J parametrizado**: `BlockServiceImpl` y `ProductAccessHandler` usan `LOGGER.info("...productId={}", id)` correctamente.

---

## D. Resumen ejecutivo

**Severidad:**
- 🔴 críticos: 0
- 🟠 altos: 2 (A-01 business logic en JS; A-02 form errors silenciados)
- 🟡 medios: 6 (A-03 queries duplicadas; A-04 test gap; A-05 falta overlap-check; A-06 modelo stringly; A-07 hex hardcodeado; A-13 DTO duplicado; A-15 queries redundantes en controller — A-08 borderline)
- 🔵 bajos: 4 (A-09 lookup duplicado; A-10 CSRF artifact; A-14 JS inline en JSP; A-08)
- ⚠️ observaciones: 4 (A-11, A-12, A-16, A-17)

**Reincidencias TP1 castigadas con doble penalización:**
- A-01 → `docs/correcciones-cohorte.md` §3.1 #1 _"Lógica de negocio en controllers/JS"_. **Penalización doble**.

**Lo más urgente para entrega:**
1. **A-01 (JS business logic — `effectivePriceAt`)** — patrón reincidente del corrector, fix obligatorio.
2. **A-02 (form errors silenciados)** — feature funcionalmente rota; el usuario nunca verá por qué falló la creación.
3. **A-04 (test coverage en BlockServiceImpl)** — falta cubrir `createManualBlock` y `deleteManualBlock`, ambos `@Transactional` con lógica propia y excepciones. Es la combo "errores graves" del corrector.
4. **A-07 (hex hardcoded en calendar.css)** — dark mode roto en celdas de calendario.

**Trabajo sólido del slice (no entrar a tocar):**
- Authorization declarativa con `@PreAuthorize` + `ProductAccessHandler` impecable.
- i18n bundle parity perfecta — los 4 bundles `comm` clean.
- `<c:out>` aplicado consistentemente — sin XSS evidente en el slice.
- Tags `calendar.tag` y `availability-calendar.tag` son grandes pero bien estructurados, comparten utilities via `window.CalendarShared`.
