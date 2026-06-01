# Plan — Borrar endpoint `blocked-dates` muerto + deduplicar armado de JSON del calendario

**Tipo:** Refactor + Bug Fix (dead code)
**Tópico:** `products/`
**Estado:** ✅ Completo — Paso 1 (endpoint borrado + imports limpiados) · Pasos 2-3 (`JsonUtils.writeArrayOrEmpty` + 5 call sites migrados). `mvn compile` OK
**Fecha:** 2026-06-01

---

## Contexto

El calendario de disponibilidad lo dibuja **JavaScript** en el browser (`calendar.tag`,
`availability-calendar.tag`), leyendo los rangos desde un atributo `data-*` que el JSP rellena con
un string JSON pre-serializado en el controller. Por eso el dato cruza al browser como JSON y no como
objeto Java (JS no puede consumir un `List<BlockedDateRange>`).

De esa arquitectura quedan dos puntas sueltas detectadas en revisión:

### 1. Endpoint REST muerto

```java
// ProductController.java:100-104
@GetMapping(value = "/products/{id}/blocked-dates", produces = MediaType.APPLICATION_JSON_VALUE)
@ResponseBody
public List<BlockedDateRange> blockedDates(@PathVariable("id") final Long id) {
    return blockService.getBlockedDateRanges(id);
}
```

- **Cero referencias** desde JSP/JS. `grep -rn "blocked-dates"` en `webapp/src/main/webapp` solo
  encuentra el atributo `blockedDatesJson`/`blockedDates` (que viene por modelo), nunca la URL.
- El detalle del producto ya recibe el JSON por modelo: `mav.addObject("blockedDatesJson", blockedDatesJson(id))`
  (`ProductController.java:78` y `:127`).
- Además es un método `@ResponseBody` que devuelve `List<...>` dentro de un `@Controller` MVC —
  REST-en-MVC, smell que conviene no dejar.

**Importante:** borrar el endpoint **no** toca `BlockService.getBlockedDateRanges(...)` — ese método
lo sigue usando el helper privado `blockedDatesJson(...)`. Solo se elimina la *exposición HTTP*.

### 2. Armado de JSON repetido (literal mágico `"[]"`)

El shape `JsonUtils.writeOrFallback(objectMapper, <lista>, "[]")` aparece **5 veces** en 3 controllers:

| Archivo | Línea | Serializa |
|---|---|---|
| `ProductController.blockedDatesJson` | 148 | `List<BlockedDateRange>` (blocks + rents combinados) |
| `PausesController.buildManageView` | 91 | `List<BlockedDateRange>` (manual blocks) |
| `PausesController.buildManageView` | 92 | `List<BlockedDateRange>` (rented ranges) |
| `ProductAvailabilityController.availability` | 53 | `List<DateRangeDto>` (rented + renter name) |
| `ProductAvailabilityController.availability` | 54 | `List<DateRangeDto>` (paused) |

**Lo genuinamente duplicado** es el patrón de llamada + el literal `"[]"` (magic string, penalizado por
`docs/guidelines.md`). **NO** está duplicado *qué* se serializa: son 4 fuentes de datos distintas y 2 tipos
distintos (`BlockedDateRange` vs `DateRangeDto`). Forzarlas a un único método sería una abstracción
equivocada. La dedup correcta es a nivel del **mecanismo de serialización**, no del armado de cada lista.

---

## Alcance

- ✅ Borrar el endpoint `GET /products/{id}/blocked-dates`.
- ✅ Eliminar el literal `"[]"` repetido centralizándolo en `JsonUtils`.
- ❌ NO meter blocked ranges como campo en `Product`.
- ❌ NO crear un view-model nuevo.
- ❌ NO unificar las 5 listas en un solo método (tipos/fuentes distintas).
- ❌ NO mover la serialización JSON a la capa `services` (Jackson/`ObjectMapper` es concern de `webapp`;
  serializar una lista ya computada es el paso de *representación para la vista*, defendible en el controller
  per `docs/domain-and-layering.md`).

---

## Pasos

### Paso 1 — Borrar el endpoint muerto en `ProductController`

`webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProductController.java`

1. Eliminar el método `blockedDates(...)` completo (líneas 100-104).
2. Eliminar imports que queden sin uso tras el borrado:
   - `import ar.edu.itba.paw.models.BlockedDateRange;` (línea 3) — su único uso era el return del endpoint.
   - `import java.util.List;` (línea 37) — verificar que no quede otro `List<` en el archivo
     (`quote` usa `ResponseEntity`, no `List`). Si no queda ninguno, borrar.
3. **Conservar** `MediaType` y `ResponseBody`: los sigue usando el endpoint `quote(...)`.
4. Conservar el helper privado `blockedDatesJson(...)` (línea 147) y sus dos llamadores (`:78`, `:127`).

### Paso 2 — Centralizar el fallback `"[]"` en `JsonUtils`

`webapp/src/main/java/ar/edu/itba/paw/webapp/util/JsonUtils.java`

Agregar una constante + un overload que fije el fallback de array vacío, sin romper el método existente:

```java
/** Fallback for a JSON array that could not be serialized. */
private static final String EMPTY_JSON_ARRAY = "[]";

/**
 * Serializes a list/array to a JSON string, falling back to "[]" on failure.
 * Use for calendar/availability range collections rendered into data-* attributes.
 */
public static String writeArrayOrEmpty(final ObjectMapper mapper, final Object value) {
    return writeOrFallback(mapper, value, EMPTY_JSON_ARRAY);
}
```

(El `writeOrFallback(mapper, value, fallback)` actual se mantiene para usos con fallback distinto.)

### Paso 3 — Migrar los 5 call sites al overload

Reemplazar `JsonUtils.writeOrFallback(objectMapper, X, "[]")` por `JsonUtils.writeArrayOrEmpty(objectMapper, X)` en:

- `ProductController.blockedDatesJson` (`:148`).
- `PausesController.buildManageView` (`:91`, `:92`).
- `ProductAvailabilityController.availability` (`:53`, `:54`).

Con esto desaparece el literal `"[]"` repetido de los controllers y el shape de llamada queda en un solo lugar.

---

## Verificación

- `grep -rn "blocked-dates"` en `webapp/` → solo atributos de tag, ninguna URL ni endpoint.
- `grep -rn 'writeOrFallback(objectMapper, .*"\[\]"'` → sin resultados (todos migrados al overload).
- `mvn clean package` compila sin warnings de imports sin uso en `ProductController`.
- Smoke manual: abrir `/products/{id}` (calendario en detalle), `/products/{id}/pauses` y
  `/products/{id}/availability` → el calendario sigue pintando rangos bloqueados/ocupados igual que antes
  (mismo JSON, mismo `data-*`).
- No hay tests en `webapp/` (per `docs/testing.md`), así que no hay test que actualizar; `BlockService`
  y `RentService` no cambian de firma → tests de service/persistence intactos.

---

## Riesgos

- **Bajo.** El endpoint está confirmado sin consumidores; el overload de `JsonUtils` es aditivo y conserva
  el comportamiento (mismo fallback `"[]"`). Ningún cambio de contrato en services ni en el modelo.
