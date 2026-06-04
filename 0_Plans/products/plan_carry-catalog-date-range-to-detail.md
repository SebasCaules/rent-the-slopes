# Plan — Carry catalog date-range filter into the product detail picker

**Tipo:** Feature (small enhancement)
**Estado:** Implementado

## Objetivo

Cuando el usuario aplica un filtro de rango de fechas en el catálogo (`dateFrom`/`dateTo`),
ese mismo rango debe trasladarse y aparecer pre-seleccionado en el calendario de reserva
del detalle del producto, de modo que no tenga que volver a elegir las fechas.

## Flujo de datos existente (descubrimiento)

- Catálogo: `CatalogController#catalog` resuelve `dateFrom`/`dateTo` (both-or-nothing) y los
  expone como `criteria.dateFrom`/`criteria.dateTo`. `catalog.jsp` renderiza cada producto con
  `paw:product-card`, cuyo link al detalle (`viewUrl = /products/{id}`) **no** llevaba fechas.
- Detalle: el picker es `paw:calendar id="rentDateRange"`. El tag `calendar.tag` ya soporta los
  atributos `startValue`/`endValue` (siembran los hidden fields y el JS los levanta en el constructor).
- El calendario del modal copia sus fechas del calendario de página al abrirse (`openModal()` →
  `setDates`), así que alcanza con sembrar el calendario de página.
- Hay un fallback en `localStorage` que solo restaura fechas si el calendario llega **vacío**, así
  que sembrar por URL tiene precedencia natural sobre lo persistido.

## Cambios (4 ediciones, sin schema / sin service / sin i18n)

1. **`WEB-INF/tags/product-card.tag`** — atributos opcionales `dateFrom`/`dateTo`; cuando están
   presentes se agregan al `viewUrl` con `<c:param>`. Backward-compatible: sin fechas → URL plana;
   las cards de owner/edit no los reciben.
2. **`WEB-INF/views/catalog/catalog.jsp`** — pasa `dateFrom="${criteria.dateFrom}"` /
   `dateTo="${criteria.dateTo}"` a `paw:product-card`.
3. **`ProductController#productDetail`** — acepta `dateFrom`/`dateTo` como `@RequestParam` opcionales
   (`String`), los parsea defensivamente a `LocalDate` (inválido → se ignora, nunca 500; both-or-nothing
   espejando el catálogo) y pre-puebla `rentForm.startDate/endDate`. Helpers privados
   `prefillRentDates` + `parseIsoDateOrNull`. Sanitización de query param GET en el controller, no es
   lógica de negocio (avalado por `docs/pagination-and-search.md`).
4. **`WEB-INF/views/products/detail.jsp`** — pasa `startValue="${rentForm.startDate}"` /
   `endValue="${rentForm.endDate}"` al calendario de página. Beneficio extra: mejora el re-render ante
   error de validación del POST de reserva (las fechas enviadas se ven sembradas en vez de depender de
   localStorage).

## Notas de cumplimiento (corrector)

- Sin lógica de negocio en el controller: solo sanitiza/parsea un query param GET.
- Sin 500 ante params malformados (se ignoran) — alineado con `docs/pagination-and-search.md`.
- Sin nuevos textos visibles → no requiere i18n (es/en/fr).
- `<c:param>` encoda los valores; sin XSS nuevo.
