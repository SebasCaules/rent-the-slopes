# Plan — Filtro de fechas de `/admin/reports`: prohibir fechas futuras

> **Tipo:** Feature (constraint) · **Tópico:** `moderation/`
> **Objetivo:** En el filtro por rango de fechas de `/admin/reports`, el calendario solo debe permitir seleccionar fechas pasadas o **hoy**, nunca futuras (un reporte de una fecha que no ocurrió no existe). Doble barrera:
> 1. **Front-end:** las fechas futuras quedan deshabilitadas en el `<paw:calendar>`, igual que hoy se deshabilitan las pasadas en catálogo y producto.
> 2. **Back-end:** un **custom validator** `@PastOrPresentDate` que rechaza fechas futuras, aplicado vía un form `@Valid @ModelAttribute` (mismo patrón que `CatalogDateRangeForm`).

---

## Contexto (estado actual)

- **Vista:** `webapp/src/main/webapp/WEB-INF/views/admin/reports.jsp` (líneas ~135-145) usa el tag `<paw:calendar>` con `startName="fromDate"`, `endName="toDate"`, `allowPast="${true}"` y **sin** `max` ni restricción de futuro.
- **Tag calendario:** `webapp/src/main/webapp/WEB-INF/tags/calendar.tag`. Ya tiene `allowPast` (atributo `Boolean`), `min`, `max`. La lógica de deshabilitado vive en JS `CalendarPicker.prototype.isDisabled` (líneas ~420-426):
  ```js
  var today = CS.normalizeDate(new Date());
  if (!this.allowPast && date.getTime() < today.getTime()) { return true; }
  if (this.minDate && date.getTime() < this.minDate.getTime()) { return true; }
  if (this.maxDate && date.getTime() > this.maxDate.getTime()) { return true; }
  return this.isBlocked(date);
  ```
- **Controller:** `AdminController.listReports` (`@GetMapping("/reports")`, líneas ~223-257) bindea `fromDate`/`toDate` como `@RequestParam ... @DateTimeFormat LocalDate` sueltos — **no** hay form ni `@Valid`. Los pasa a `reportService.findAllPaginated(page, status, reason, fromDate, toDate)`.
- **Patrón de referencia (a espejar):** `CatalogDateRangeForm` (`@ValidDateRange` class-level + `@FutureOrPresentDate` en `dateFrom`) + `CatalogController` (líneas ~116-178: `@Valid @ModelAttribute` + `BindingResult`, dropea el filtro inválido, expone `hasDateRangeError`, los mensajes los renderiza la vista con `<spring:bind>`). Interfaz contrato: `webapp/.../validation/DateRange.java`.
- **Validator simétrico existente:** `@FutureOrPresentDate` / `FutureOrPresentDateValidator` (`return !value.isBefore(LocalDate.now())`). El nuevo es su espejo exacto.

---

## Solución

### Parte A — Front-end: deshabilitar fechas futuras en el calendario

Agregar al tag un atributo `allowFuture` **simétrico a `allowPast`** (default `true`, para no romper los calendarios de reserva/publicación donde el futuro sí se permite). Es más limpio y autocontenido que threadear "hoy en ISO" por el modelo: el JS ya computa `today`.

**A.1 — `webapp/src/main/webapp/WEB-INF/tags/calendar.tag`**

1. Declarar el atributo, junto a `allowPast` (línea ~21):
   ```jsp
   <%@ attribute name="allowFuture"  required="false" type="java.lang.Boolean" rtexprvalue="true" %>
   ```
2. Emitir el `data-*` en el `<div data-calendar-picker>` (junto a `data-allow-past`, línea ~65). Default `true` cuando el atributo no se pasa:
   ```jsp
   data-allow-future="${allowFuture eq false ? 'false' : 'true'}"
   ```
3. En el constructor JS (junto a `this.allowPast`, línea ~222):
   ```js
   this.allowFuture = root.getAttribute("data-allow-future") !== "false";
   ```
4. En `isDisabled` (después de la línea `allowPast`, ~422):
   ```js
   if (!this.allowFuture && date.getTime() > today.getTime()) { return true; }
   ```

> Default `true` ⇒ todos los calendarios actuales (reserva, publicación, pausas) quedan idénticos. Solo el de reports opta por `allowFuture="${false}"`.

**A.2 — `webapp/src/main/webapp/WEB-INF/views/admin/reports.jsp`** (línea ~136-144)

Agregar `allowFuture="${false}"` al `<paw:calendar>` del filtro:
```jsp
<paw:calendar
        id="filterReportsDateRange"
        label="${filterDateRangeLabel}"
        placeholder="${filterDateRangePlaceholder}"
        startName="fromDate"
        endName="toDate"
        startValue="${filterFromDate != null ? filterFromDate : ''}"
        endValue="${filterToDate != null ? filterToDate : ''}"
        allowPast="${true}"
        allowFuture="${false}"/>
```

### Parte B — Back-end: custom validator `@PastOrPresentDate`

**B.1 — Anotación** `webapp/.../validation/annotations/PastOrPresentDate.java` (espejo de `FutureOrPresentDate`):
```java
@Documented
@Constraint(validatedBy = PastOrPresentDateValidator.class)
@Target(ElementType.FIELD)
@Retention(RetentionPolicy.RUNTIME)
public @interface PastOrPresentDate {
    String message() default "{validation.date.notInFuture}";
    Class<?>[] groups() default {};
    Class<? extends Payload>[] payload() default {};
}
```

**B.2 — Validator** `webapp/.../validation/validators/PastOrPresentDateValidator.java`:
```java
public class PastOrPresentDateValidator implements ConstraintValidator<PastOrPresentDate, LocalDate> {
    @Override
    public boolean isValid(final LocalDate value, final ConstraintValidatorContext context) {
        if (value == null) {
            return true; // ausencia = válido; la presencia se combina con @NotNull si hiciera falta
        }
        return !value.isAfter(LocalDate.now());
    }
}
```

**B.3 — Mensajes i18n** (clave nueva `validation.date.notInFuture` en los 3 archivos):
- `messages.properties`:     `validation.date.notInFuture=La fecha no puede ser futura.`
- `messages_en.properties`:  `validation.date.notInFuture=The date cannot be in the future.`
- `messages_fr.properties`:  `validation.date.notInFuture=La date ne peut pas être dans le futur.`

(`messages_es.properties` hereda del default — no se toca.)

**B.4 — Form** `webapp/.../form/ReportFilterDateRangeForm.java` (espejo de `CatalogDateRangeForm`, pero con campos `fromDate`/`toDate` para coincidir con los query params y los inputs del calendario):
```java
@ValidDateRange
public class ReportFilterDateRangeForm implements DateRange {

    @PastOrPresentDate
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate fromDate;

    @PastOrPresentDate
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate toDate;

    public LocalDate getFromDate() { return fromDate; }
    public void setFromDate(final LocalDate fromDate) { this.fromDate = fromDate; }

    public LocalDate getToDate() { return toDate; }
    public void setToDate(final LocalDate toDate) { this.toDate = toDate; }

    @Override public LocalDate getRangeFrom()      { return fromDate; }
    @Override public LocalDate getRangeTo()        { return toDate; }
    @Override public String    getRangeErrorField() { return "toDate"; }
}
```
- `@PastOrPresentDate` en **ambos** campos: cualquier extremo futuro se rechaza (el front ya lo impide, esto es la barrera de servidor para requests forjadas / URLs directas).
- `@ValidDateRange` class-level reusa `DateRangeValidator` (ya exige `from < to`, error en `toDate`).

**B.5 — Controller** `AdminController.listReports`:

Reemplazar los dos `@RequestParam ... LocalDate fromDate/toDate` por el form `@Valid @ModelAttribute` + `BindingResult`, espejando el flujo de `CatalogController` (drop-on-error, nunca 500):
```java
@GetMapping("/reports")
public ModelAndView listReports(
        @RequestParam(value = "page", required = false, defaultValue = "1") final int page,
        @RequestParam(value = "status", required = false) final String statusParam,
        @RequestParam(value = "reason", required = false) final String reasonParam,
        @Valid @ModelAttribute("reportFilterDateRangeForm") final ReportFilterDateRangeForm dateRangeForm,
        final BindingResult dateRangeBindingResult) {

    final ReportStatus status = parseEnumOrNull(ReportStatus.class, statusParam);
    final ReportReason reason = parseEnumOrNull(ReportReason.class, reasonParam);

    // Filtro de fecha inválido (@PastOrPresentDate / @ValidDateRange / malformado): se dropea.
    // Los mensajes los renderiza la vista con <spring:bind>; el controller solo decide el drop.
    LocalDate fromDate = null;
    LocalDate toDate = null;
    if (dateRangeBindingResult.hasErrors()) {
        LOGGER.warn("Admin reports date filter rejected: {}", dateRangeBindingResult.getAllErrors());
    } else {
        fromDate = dateRangeForm.getFromDate();
        toDate = dateRangeForm.getToDate();
    }

    final Page<Report> reportsPage = reportService.findAllPaginated(page, status, reason, fromDate, toDate);
    // ... resto igual ...
    mav.addObject("filterFromDate", fromDate);
    mav.addObject("filterToDate", toDate);
    mav.addObject("hasDateRangeError", dateRangeBindingResult.hasErrors());
    // ...
}
```
- **No** se valida ownership ni reglas de negocio en el controller; solo decide el drop (consistente con `docs/pagination-and-search.md`: GET → clamp/ignore, nunca 500).
- Imports: `org.springframework.validation.BindingResult`, `javax.validation.Valid`, el form.

> Nota: el form bindea los query params `fromDate`/`toDate` (mismos nombres que hoy y que los `<input hidden>` del calendario), así que ni la URL ni el tag cambian de contrato.

**B.6 — Vista** `admin/reports.jsp`: renderizar el error de fecha desde el `BindingResult` (espejo de catalog.jsp `<spring:bind path="catalogDateRangeForm.dateFrom">`). Debajo del `<paw:calendar>` (que no renderiza errores por sí mismo), agregar:
```jsp
<spring:bind path="reportFilterDateRangeForm.fromDate">
    <c:if test="${status.error}">
        <p class="formError small text-danger mt-1"><c:out value="${status.errorMessage}"/></p>
    </c:if>
</spring:bind>
<spring:bind path="reportFilterDateRangeForm.toDate">
    <c:if test="${status.error}">
        <p class="formError small text-danger mt-1"><c:out value="${status.errorMessage}"/></p>
    </c:if>
</spring:bind>
```
(Requiere `<%@ taglib prefix="spring" ... %>` ya presente; verificar el import de la vista.)

### Parte C — Documentación

- **`docs/forms-and-validation.md`** — agregar a la tabla "Current validators inventory":
  | `@PastOrPresentDate` | `PastOrPresentDateValidator` | La fecha es hoy o anterior (no futura). Field-level. Usado en `ReportFilterDateRangeForm` (filtro de `/admin/reports`) |

---

## Archivos tocados

| Archivo | Cambio |
|---|---|
| `webapp/.../tags/calendar.tag` | + atributo `allowFuture`, `data-allow-future`, `this.allowFuture`, rama en `isDisabled` |
| `webapp/.../views/admin/reports.jsp` | `allowFuture="${false}"` en el calendario + bloques `<spring:bind>` de error |
| `webapp/.../validation/annotations/PastOrPresentDate.java` | **nuevo** |
| `webapp/.../validation/validators/PastOrPresentDateValidator.java` | **nuevo** |
| `webapp/.../form/ReportFilterDateRangeForm.java` | **nuevo** |
| `webapp/.../controller/AdminController.java` | `listReports`: params sueltos → `@Valid @ModelAttribute` form + `BindingResult`, drop-on-error, `hasDateRangeError` |
| `messages.properties` / `_en` / `_fr` | + clave `validation.date.notInFuture` |
| `docs/forms-and-validation.md` | + fila en inventario de validators |

## Riesgos / no-romper

- `allowFuture` default `true` ⇒ calendarios de reserva/publicación/pausas **sin cambios** (solo reports opta por `false`).
- El form usa nombres `fromDate`/`toDate` ⇒ URL y contrato del tag intactos; los chips de filtro activos (`filterFromDate`/`filterToDate` en el modelo) siguen poblándose.
- Sin migración de schema, sin tocar persistencia ni `service-contracts`.

## Verificación manual

1. `/admin/reports`: abrir el calendario ⇒ los días posteriores a hoy aparecen deshabilitados (no clickeables); hoy y pasados siguen seleccionables.
2. Forzar futuro por URL: `/admin/reports?fromDate=2099-01-01&toDate=2099-02-01` ⇒ no 500, el filtro se ignora, se muestra el mensaje de error y la lista sale sin filtrar por fecha.
3. Rango invertido (`fromDate` > `toDate`) ⇒ mensaje `validation.dateRange.invalid` en `toDate` (comportamiento de `@ValidDateRange` ya existente, ahora también activo acá).
4. Rango válido pasado ⇒ filtra correctamente como hoy.

## Tests

- **No requiere tests de persistencia ni de servicios** (la regla vive en un `ConstraintValidator` de la capa web; los validators no se testean en `persistence/` ni `services/` por convención del proyecto, y `findAllPaginated` no cambia de contrato).
- Verificación = manual (sección anterior).
