# Plan: JSP inline event handlers + `<script>` masivo (pasada 2 — tags)

**Hallazgos:** [VW-13](../TODO_2daEntrega.md#tabla-adicional--hallazgos-v21), VW-14, VW-15, VW-17, VW-19, VW-20, VW-21 (+ extiende V1/V2 ya cubiertos en `plan_13_V1-V2_jsp-inline-scripts.md`)
**Severidad:** ALTA · **Estado:** ⬜ pendiente
**Archivos primarios:** `webapp/src/main/webapp/WEB-INF/tags/{button,image-carousel,image-gallery,product-card,product-details-fields,rent-card}.tag` + JSPs `requestLocation.jsp`, `publishProduct.jsp`, `rent/manage.jsp`

## Problema

La pasada V2 inicial cubrió 4 archivos con inline `<script>` masivo (`calendar.tag` 556 LOC, `rent-action-panel.tag` 259 LOC, `head.jsp` ~220 LOC, `modal.tag` 188 LOC). V2.1 encontró **6 archivos más** con el mismo patrón:

| Archivo | onclick inline | `<script>` LOC |
|---|---|---|
| `button.tag` | atributo `onclick` expuesto al consumer (causa raíz) | — |
| `image-carousel.tag` | 9 | ~60 |
| `image-gallery.tag` | 1 (acoplado por `window.showImage`) | — |
| `product-card.tag` | 6 | ~45 |
| `product-details-fields.tag` | — | ~100 |
| `rent-card.tag` | 4 | ~18 (con flag global `__pcNavInit`) |

Total adicional: **~30 handlers inline + 240 LOC de JS distribuido en tags**.

Y 3 JSPs consumen estos patrones:
- `requestLocation.jsp:78` — `onclick="history.back()"`
- `publishProduct.jsp:60,74-96` — `onclick="goBackOrHome()"` + ~22 LOC inline
- `rent/manage.jsp:522,910-912` — handlers para payment-proof lightbox

## Justificación

- `docs/anti-patterns.md` § Antipatterns en JSP: inline event handlers en lugar de `addEventListener`.
- `docs/views-and-jsp.md` § JS en tags: "Si la pieza tiene comportamiento, va en `/assets/js/*.js`".
- `button.tag:82` exponiendo `onclick` como atributo es la **causa raíz** que normaliza el anti-pattern en todo el codebase.

## Fix

### Paso 1 — Mover JS a archivos externos

Crear archivos en `webapp/src/main/webapp/assets/js/`:

| Archivo nuevo | Contiene | Reemplaza |
|---|---|---|
| `assets/js/carousel.js` | `carouselPrev`, `carouselNext`, `openLightbox`, `closeLightbox`, `lightboxPrev`, `lightboxNext`, `carouselNavigate` | `image-carousel.tag:68-128` + `image-gallery.tag:18` |
| `assets/js/product-card.js` | `pcNavFromButton`, `pcSubmitToggleForm`, `pcNav`, `__pcNavInit` | `product-card.tag:253-297` + `rent-card.tag:280-298` |
| `assets/js/special-prices.js` | Gestión dinámica de specialPrices en publish/edit | `product-details-fields.tag:191-292` |
| `assets/js/publish-back.js` | `goBackOrHome` | `publishProduct.jsp:74-96` |
| `assets/js/payment-proof.js` | `openPaymentLightbox`, `closePaymentLightbox` | `rent/manage.jsp:910-912` |

### Paso 2 — Convertir `onclick=` a `addEventListener` con delegation

En cada tag/JSP que tenía `onclick=`:
1. Reemplazar el atributo HTML por `data-action="carouselPrev"` (kebab-case) y `data-*` para parámetros.
2. En el JS file correspondiente, registrar listeners por delegation desde `document` o desde un root element del tag.

Ejemplo `image-carousel.tag`:
```jsp
<%-- ANTES --%>
<button class="image-carousel__arrow image-carousel__arrow--prev"
        onclick="event.stopPropagation();carouselPrev()"
        aria-label="${carouselPrevLabel}">...</button>

<%-- DESPUÉS --%>
<button class="image-carousel__arrow image-carousel__arrow--prev"
        data-action="carousel-prev"
        aria-label="${carouselPrevLabel}">...</button>
```

```js
// assets/js/carousel.js
document.addEventListener('click', (e) => {
    const action = e.target.closest('[data-action]')?.dataset.action;
    if (!action) return;
    if (action === 'carousel-prev') { e.stopPropagation(); carouselPrev(); }
    // ...
});
```

### Paso 3 — Deprecar el atributo `onclick` del `button.tag`

1. Quitar el `<%@ attribute name="onclick" %>` y la emisión `onclick="${onclick}"`.
2. Buscar todos los call-sites con grep: `grep -rn 'button.tag.*onclick' webapp/src/main/webapp/WEB-INF/`.
3. Migrar cada uno al patrón `data-action`.

## Plan de tests

- Manuales (en browser):
  - Catálogo: carousel funciona, lightbox abre/cierra, navegación con flechas.
  - Edit product: agregar/eliminar special prices.
  - Rent manage: payment proof lightbox.
  - Dashboard: tarjetas de product-card hacen navegación correctamente.
- Smoke por consola: ningún `Uncaught ReferenceError` (era común con el patrón actual cuando un script no cargaba).

## Verificación

- `mvn jetty:run` y testear los 5 flujos arriba.
- Buscar `onclick=` en todo `WEB-INF/`: `grep -r 'onclick=' webapp/src/main/webapp/WEB-INF/ | wc -l` debe bajar de 30+ a 0.

## Riesgo

- MEDIO-ALTO. Cambia el JS de varias features simultáneamente; alto riesgo de regressions visuales/funcionales si no se prueba en browser cuidadosamente.
- Mitigación: incrementar feature-por-feature (primero carousel, después product-card, después special-prices, etc.).
