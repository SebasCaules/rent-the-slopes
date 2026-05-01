# Plan: Fix dos bugs post-implementación de fluctuating prices

## Contexto

Luego de implementar `fluctuating-prices.md` y `fix-fluctuating-prices-is-special.md`, hay dos bugs:
1. **Error 500** al intentar solicitar una renta desde el modal.
2. **El precio summary en `detail.jsp` muestra siempre el precio default**, incluso cuando las fechas seleccionadas caen en un special price.

---

## Bug 1 — 500 al solicitar renta

### Causa raíz

`ValidRentDateRange.java` fue modificado para delegar al nuevo `DateRangeValidator`:
```java
@Constraint(validatedBy = DateRangeValidator.class)  // incorrecto
```
Pero `DateRangeValidator` implementa `ConstraintValidator<ValidDateRange, DateRange>` — tipado a `ValidDateRange`, **no** a `ValidRentDateRange`. Hibernate Validator lanza `ConstraintDefinitionException` en runtime → 500.

### Fix

**`webapp/.../form/RentForm.java`**
- `@ValidRentDateRange` → `@ValidDateRange`, actualizar import.

**Eliminar (dead code):**
- `webapp/.../validation/annotations/ValidRentDateRange.java`
- `webapp/.../validation/validators/RentDateRangeValidator.java`

---

## Bug 2 — JS muestra precio default en vez del especial

### Causa raíz

1. El sort JS por `insertedAt DESC` no distingue default de special cuando tienen el mismo timestamp (misma transacción).
2. Lógica de negocio ("qué precio gana") vive en `detail.jsp`/`modal.tag` — viola separación de capas.

### Solución: servidor resuelve, JS hace lookup simple

El servidor envía dos datos al browser:
- **`productSpecialPricesJson`**: array `[{from, to, amount}]` con los special prices efectivos ya resueltos.
- **`productDefaultAmount`**: monto del precio default (`is_special = false`) más reciente. **No** `publication.currentPrice`, que puede devolver un special si hoy cae en su rango.

El JS hace lookup sin ninguna lógica de resolución:
```javascript
function effectiveAmount(isoDate) {
    var sp = specialPrices.find(function(p) { return p.from <= isoDate && p.to >= isoDate; });
    return sp ? parseFloat(sp.amount) : defaultAmount;
}
```

---

### Capa de Persistencia

#### Nuevos métodos en `PriceDao` (interface)

```java
// El default price más reciente (is_special = false)
Optional<Price> findEffectiveDefaultPrice(Long productId);

// Specials vigentes, deduplicados: un ganador por par (price_from, price_to)
List<Price> findCurrentEffectiveSpecialPrices(Long productId);
```

#### Implementación en `PriceJdbcDao`

**`findEffectiveDefaultPrice`:**
```sql
SELECT * FROM prices
WHERE product_id = ?
  AND is_special = FALSE
ORDER BY inserted_at DESC
LIMIT 1
```

**`findCurrentEffectiveSpecialPrices`:**
```sql
SELECT p.* FROM prices p
WHERE p.product_id = ?
  AND p.is_special = TRUE
  AND p.price_to >= CURRENT_DATE
  AND p.inserted_at = (
    SELECT MAX(p2.inserted_at) FROM prices p2
    WHERE p2.product_id = p.product_id
      AND p2.price_from = p.price_from
      AND p2.price_to = p.price_to
      AND p2.is_special = TRUE
  )
ORDER BY p.price_from ASC
```

Ambas queries son HSQLDB-compatibles. Usan el `PRICE_ROW_MAPPER` existente.

---

### Capa de Servicio

#### Nuevos métodos en `PriceService` (interface)

```java
Optional<Price> findEffectiveDefaultPrice(Long productId);
List<Price> findCurrentEffectiveSpecialPrices(Long productId);
```

#### Implementación en `PriceServiceImpl`

Ambos métodos son `@Transactional(readOnly = true)` y delegan directamente al DAO.

---

### Capa de Controller

**`ProductController.java`** — el controller solo llama al servicio, serializa, y agrega al modelo:

```java
private String productSpecialPricesJson(final Long productId) {
    final List<SpecialPriceView> views = priceService.findCurrentEffectiveSpecialPrices(productId)
        .stream()
        .map(SpecialPriceView::new)
        .collect(Collectors.toList());
    return JsonUtils.writeOrFallback(objectMapper, views, "[]");
}

private String productDefaultAmount(final Long productId) {
    return priceService.findEffectiveDefaultPrice(productId)
        .map(p -> p.getAmount().toPlainString())
        .orElse("0");
}
```

En los handlers que construyen la vista:
```java
mav.addObject("productSpecialPricesJson", productSpecialPricesJson(id));
mav.addObject("productDefaultAmount",     productDefaultAmount(id));
```

Eliminar `productPricesJson` y su helper.

---

### Nuevo DTO — `SpecialPriceView.java`

**`webapp/src/main/java/ar/edu/itba/paw/webapp/dto/SpecialPriceView.java`** *(NUEVO)*

```java
public final class SpecialPriceView {
    private final String from;
    private final String to;
    private final String amount;

    public SpecialPriceView(final Price price) {
        this.from   = price.getPriceFrom().toString();
        this.to     = price.getPriceTo().toString();
        this.amount = price.getAmount().toPlainString();
    }
    // getters
}
```

**`ProductPriceView.java`** — ya no se usa; eliminar junto con su import en `ProductController`.

---

### Cambios en `detail.jsp`

```jsp
<%-- reemplazar --%>
<script type="application/json" id="product-prices-data">${productPricesJson}</script>

<%-- por --%>
<script type="application/json" id="product-special-prices">${productSpecialPricesJson}</script>
<script>window.productDefaultAmount = '<c:out value="${productDefaultAmount}"/>';</script>
```

Reemplazar el bloque JS de `effectivePrice`:
```javascript
// antes: sort por insertedAt, lógica de negocio en JS
// después: lookup simple
var specialPrices  = JSON.parse(document.getElementById('product-special-prices').textContent || '[]');
var defaultAmount  = parseFloat(window.productDefaultAmount || '0');

function effectiveAmount(isoDate) {
    var sp = specialPrices.find(function(p) { return p.from <= isoDate && p.to >= isoDate; });
    return sp ? parseFloat(sp.amount) : defaultAmount;
}
```

Adaptar `quoteRange` para llamar a `effectiveAmount(d)` en vez de `effectivePrice(d).amount`.

---

### Cambios en `modal.tag`

Reemplazar la lectura de `product-prices-data` y la función `modalEffectivePrice`:
```javascript
// antes: lógica de sort en modal
// después: lookup simple, misma fuente que detail.jsp
var modalSpecialPrices = JSON.parse(
    (document.getElementById('product-special-prices') || {}).textContent || '[]');
var modalDefaultAmount = parseFloat(window.productDefaultAmount || '0');

function modalEffectiveAmount(isoDate) {
    var sp = modalSpecialPrices.find(function(p) { return p.from <= isoDate && p.to >= isoDate; });
    return sp ? parseFloat(sp.amount) : modalDefaultAmount;
}
```

Adaptar `modalQuoteRange` para llamar a `modalEffectiveAmount(d)`.

---

## Archivos modificados / creados / eliminados

| Archivo | Cambio |
|---------|--------|
| `webapp/.../form/RentForm.java` | `@ValidRentDateRange` → `@ValidDateRange` |
| `webapp/.../validation/annotations/ValidRentDateRange.java` | **Eliminado** |
| `webapp/.../validation/validators/RentDateRangeValidator.java` | **Eliminado** |
| `persistence-contracts/.../PriceDao.java` | Agregar `findEffectiveDefaultPrice` + `findCurrentEffectiveSpecialPrices` |
| `persistence/.../PriceJdbcDao.java` | Implementar ambos métodos |
| `service-contracts/.../PriceService.java` | Agregar `findEffectiveDefaultPrice` + `findCurrentEffectiveSpecialPrices` |
| `services/.../PriceServiceImpl.java` | Implementar ambos métodos (delegación al DAO) |
| `webapp/.../dto/SpecialPriceView.java` | **Nuevo** |
| `webapp/.../dto/ProductPriceView.java` | **Eliminado** |
| `webapp/.../controller/ProductController.java` | Reemplazar `productPricesJson` con dos helpers que llaman al servicio |
| `webapp/.../views/products/detail.jsp` | Cambiar fuente JSON + `effectivePrice` → `effectiveAmount` |
| `webapp/.../tags/modal.tag` | Cambiar fuente JSON + `modalEffectivePrice` → `modalEffectiveAmount` |
| `persistence/.../PriceJdbcDaoTest.java` | 9 tests nuevos para `findEffectiveDefaultPrice` y `findCurrentEffectiveSpecialPrices` |

---

## Verificación

1. `mvn clean package` — sin errores de compilación.
2. `mvn test -pl persistence,services -am` — 25 tests de `PriceJdbcDaoTest`, todos en verde.
3. Arrancar Jetty y verificar manualmente:
   - Publicar producto con default $20 ARS y special $56 ARS para rango futuro (ej. 15-20 del mes próximo).
   - Seleccionar fechas dentro del special → resumen muestra $56, no $20.
   - Seleccionar rango que cruce la frontera → total es la suma ponderada correcta.
   - Click en "Reservar" → redirige a `/dashboard/my-rents` sin 500.
   - Verificar que si hoy cae en un special, el `productDefaultAmount` del JS sigue siendo $20.
