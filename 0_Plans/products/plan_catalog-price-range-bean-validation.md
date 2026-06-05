# Plan: min ≤ max del rango de precios del catálogo vía Bean Validation

> Tipo: **Refactor**. Tópico: `products/` (extiende `plan_catalog-price-range-filter.md`).

## Contexto

El filtro de rango de precios por moneda (`minPrice.<slug>` / `maxPrice.<slug>`) ya existía, pero la
regla `min ≤ max` no se chequeaba (un rango contradictorio se dejaba pasar y devolvía 0 resultados).
Se pide que `min > max` muestre un mensaje de error y no se aplique el filtro, hecho con un
**custom validator de Bean Validation** (no JS, no chequeo manual en el controller).

## Decisión de diseño

Espejar el precedente del filtro de fechas (`CatalogDateRangeForm` + `@ValidDateRange` +
`DateRangeValidator`, bindeado `@Valid @ModelAttribute` desde GET params): un endpoint GET no usa
`@Valid` para query params sueltos, pero sí cuando se bindea un form via `@ModelAttribute`.

Se conservan los nombres de param `minPrice.<slug>` (no se rompe ninguna URL), bindeando a un bean
anidado con propiedades `usd/ars/eur` (no un `Map`, que requeriría `minPrice[usd]`).

## Cambios

- `webapp/.../validation/PriceRangeBounds.java` — contrato `getMin(Currency)`/`getMax(Currency)`.
- `webapp/.../validation/annotations/ValidPriceRange.java` — `@Constraint` class-level, mensaje
  default `{catalog.priceRange.minGreaterThanMax}`.
- `webapp/.../validation/validators/PriceRangeValidator.java` — itera `Currency.values()`; si
  `min != null && max != null && min > max`, ata la violación a `maxPrice.<slug>`.
- `webapp/.../form/CurrencyAmounts.java` — `usd/ars/eur` `BigDecimal` con `@Positive`
  (`{catalog.priceRange.invalidNumber}`) + `get(Currency)`.
- `webapp/.../form/CatalogPriceRangeForm.java` — `@ValidPriceRange`, `@Valid` en `minPrice`/`maxPrice`,
  implementa `PriceRangeBounds`.
- `CatalogController` — bindea `@Valid @ModelAttribute("catalogPriceRangeForm")` + `BindingResult`;
  traduce los `FieldError` a codes (`ValidPriceRange` → `minGreaterThanMax`; resto → `invalidNumber`)
  filtrando por moneda seleccionada, y construye el `Map<Currency,PriceRange>` con `buildPriceRanges`
  salteando las monedas con error. Se eliminan `extractPriceRanges`/`parsePositiveAmount`.
  `priceRangeErrors` se expone como `Map<slug, code>` (un mensaje por moneda).
- i18n: nueva clave `catalog.priceRange.minGreaterThanMax` en `messages`/`messages_en`/`messages_fr`.
- `docs/forms-and-validation.md` — fila nueva en el inventario de validators.

## Ubicación del error en la vista

El mensaje se renderiza **dentro del `.currency-price-range` de cada moneda**, justo debajo del par
de inputs (no al final de la sección). La fila min–sep–max se envolvió en `.currency-price-range__row`
(flex) y `.currency-price-range` pasó a ser contenedor de bloque; el `<p class="formError
currency-price-range__error">` queda debajo con `margin-top: 4px`. Así el error de una moneda no
reflowea el layout de las otras. El JS de toggle/clear sigue operando sobre `.currency-price-range`
(d-none) y `.currency-price-range__input` (descendientes) sin cambios.

## Nota

Al ser server-side, la request **se envía** y la página re-renderiza con el error inline y el filtro
inválido descartado (mismo UX que el filtro de fechas). No se agregó guard JS (el usuario pidió
explícitamente Bean Validation).

**Verificado:** `mvn -pl webapp -am compile` BUILD SUCCESS.
