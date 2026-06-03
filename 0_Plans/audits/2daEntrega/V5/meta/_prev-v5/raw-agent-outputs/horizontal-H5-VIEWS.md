# AUDITORÍA FORENSE — CAPA VIEW (JSP / Tags / CSS / JS)

> Auditor: H5-VIEWS · Branch `main` · commit `caafdf0`
> Scope: 41 JSPs (20 carpetas) · 47 tags · 26 CSS · 6 JS
> Repo: `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10`

Prefijos usados: **C** (CSS), **V** (vista/XSS), **T** (tags), **B** (bug), **I** (i18n/inline), **S** (script).

---

## RESUMEN EJECUTIVO RÁPIDO (qué está BIEN — para no perder tiempo)

Verificado limpio (no reportar como hallazgo):

- **Cero scriptlets** `<% %>` / `<%= %>` en todo `WEB-INF/` (solo `<%@` directivas y `<%--` comentarios).
- **Cero `style="..."`** atributo inline en views ni tags.
- **Cero `<style>`** block en JSP/tags.
- **Cero `!important` real** en CSS (las 2 ocurrencias en `inline-replacements.css:1` y `:285` son **comentarios** que justifican NO usarlo).
- **`lang="${pageContext.response.locale}"`** correcto en los 41 `<html>` — el finding TP1 de `lang="es"` hardcodeado está **arreglado**.
- **Bootstrap JS centralizado**: una sola importación en `head.jsp:40` (`bootstrap.bundle.min.js`), incluido vía `<%@ include /WEB-INF/views/layout/head.jsp %>`.
- **XSS de datos de usuario**: los puntos calientes están envueltos. `metaDescription` (compone `${product.title} — ${product.description}` en `detail.jsp:12`) se imprime con `<c:out>` en `head.jsp:26`. Los tags `stat-card`, `page-header`, `h1` escapan `value`/`title`/`text` con `<c:out>`. No se encontró ningún `${userData}` crudo en contexto HTML.
- **`<form:errors>`** presente por campo vía `text-input.tag:115/194` y `product-details-fields.tag` (5×). Login usa `param.error` de Spring Security, no field-errors.
- **Sin placeholders hardcodeados** (todos vía `${...}` i18n).
- **Total de reserva** se calcula server-side vía `GET /products/{id}/quote` (`detail.jsp:447-535`), no en JS.

---

# PARTE A — HALLAZGOS INDIVIDUALES

---

HALLAZGO **B1** — Atributo Bootstrap CSS roto: `...` literal en el `<link>`
**Severidad: MEDIA**
**Archivo: `webapp/src/main/webapp/WEB-INF/views/layout/head.jsp:38`**

Código actual:
```html
<link href="https://cdn.jsdelivr.net/npm/bootstrap@5.3.8/dist/css/bootstrap.min.css" rel="stylesheet" ...>
```

Problema: el `...` es texto sobrante (probablemente al recortar los atributos `integrity`/`crossorigin` del SRI). El navegador lo ignora como atributo basura, pero (1) es markup inválido que un corrector ve de inmediato, (2) a diferencia del `<script>` de la línea 40, este `<link>` **perdió el `integrity`/`crossorigin`** SRI que sí tiene el JS — inconsistencia de seguridad de subresource. Como `head.jsp` se incluye en TODAS las vistas, el defecto aparece en las 41 páginas.

Fix propuesto:
```html
<link href="https://cdn.jsdelivr.net/npm/bootstrap@5.3.8/dist/css/bootstrap.min.css"
      rel="stylesheet"
      integrity="sha384-..."
      crossorigin="anonymous">
```

Justificación:
- `docs/views-and-jsp.md` — "Antipatterns en JSP que el corrector castiga" (markup limpio / consistencia).
- `docs/anti-patterns.md` §estilo — recursos estáticos consistentes; el `<script>` hermano (head.jsp:40) sí trae SRI, este `<link>` no → asimetría injustificada.

---

HALLAZGO **T1** — Operador EL `+=` (inexistente) en los tags tipográficos
**Severidad: MEDIA**
**Archivos:**
- `webapp/src/main/webapp/WEB-INF/tags/h1.tag:12`
- `webapp/src/main/webapp/WEB-INF/tags/h1.tag:13`
- `webapp/src/main/webapp/WEB-INF/tags/h2.tag:10`
- `webapp/src/main/webapp/WEB-INF/tags/h3.tag:12`
- `webapp/src/main/webapp/WEB-INF/tags/h4.tag:10`
- `webapp/src/main/webapp/WEB-INF/tags/p.tag:13`

Código actual (`h1.tag:12-13`):
```jsp
<c:set var="variantClass" value="${not empty v ? 'text-h1--' += v : ''}" />
<c:set var="colorClass" value="${not empty c ? 'text-color-' += c : ''}" />
```

Problema: `+=` **no existe** en la EL de JSP. La EL solo define `+` (suma numérica), `-`, `*`, `/`/`div`, `%`/`mod`, relacionales y lógicos — no hay operador de concatenación-asignación. Que "funcione" depende de la tolerancia del intérprete EL (algunos lo evalúan como `+` con coerción a número y devuelven `NaN`/`0`, otros tiran `ELException`). La concatenación de strings en EL se hace con `+` solo si ambos coercen a número, o con `fn:` / yuxtaposición `${a}${b}`. Esto **ya fue marcado en el cohorte** (plan `ui-ux/fix-ui-improvements.md`: "h1.tag EL `+=` no estándar") y sigue presente en 5 tags base usados en casi todas las vistas.

Fix propuesto:
```jsp
<c:set var="variantClass" value="${not empty v ? 'text-h1--'.concat(v) : ''}" />
<%-- o, más idiomático en JSTL, construir por yuxtaposición: --%>
<c:set var="variantClass"><c:if test="${not empty v}">text-h1--<c:out value="${v}"/></c:if></c:set>
```

Justificación:
- `docs/views-and-jsp.md` — "EL operators: `+`, `-`, `*`, `/`, `%`, `==`, ... `empty`" (no figura `+=`).
- `0_Plans/.../ui-ux/fix-ui-improvements.md` (citado en `CATALOG.md`): "h1.tag EL `+=` no estándar" — **reincidencia interna del cohorte**.

---

HALLAZGO **V1** — `effectivePriceAt` reimplementado en JavaScript (regla de dominio duplicada)
**Severidad: MEDIA**
**Archivo: `webapp/src/main/webapp/assets/js/calendar-shared.js:112-119`**

Código actual:
```javascript
effectivePriceAt: function (isoDate, specialPrices, defaultPrice) {
  for (var i = 0; i < specialPrices.length; i++) {
    var p = specialPrices[i];
    if (p.from <= isoDate && p.to >= isoDate) { return parseFloat(p.amount); }
  }
  return parseFloat(defaultPrice);
},
```

Problema: la regla de negocio "qué precio aplica para una fecha = primer precio especial cuyo rango contiene la fecha, si no el default" vive **autoritativamente** en el service (`ProductService.findEffectivePriceAt` / `computeRentPrice`). Acá está reimplementada en JS para pintar los precios por celda del calendario. Es violación del "Single Source of Truth": si mañana cambia la regla de desempate de precios especiales solapados, el JS queda desincronizado en silencio. El cohorte ya tuvo un bug **funcional** exacto sobre esto ("Precio especial por fecha pisa el precio default", `correcciones-cohorte.md §2.1 Demo`). Mitigante: el **total** de la reserva sí se computa server-side (`/quote`), así que el impacto es solo en el label visual de la celda — por eso MEDIA, no ALTA.

Fix propuesto: que el calendario reciba el precio efectivo por día ya resuelto por el server (un mapa `fecha→precio` o el JSON de segmentos que ya produce `/quote`), en lugar de recomputarlo. La vista solo formatea.

Justificación:
- `docs/domain-and-layering.md` — "Views and JavaScript must NOT ... decide which price applies"; "Single Source of Truth: la misma regla NO debe duplicarse en ... JSP/JavaScript".
- `docs/correcciones-cohorte.md §2.1` — bug funcional de precio especial vs default ya señalado.

---

HALLAZGO **C1** — `#ffffff` hardcodeado en `typography.css` (rompe theming)
**Severidad: BAJA**
**Archivo: `webapp/src/main/webapp/css/typography.css:12`**

Código actual:
```css
color: #ffffff;
```

Problema: color literal en un archivo de tipografía. `colors.css` ya define `--color-text-on-accent: #ffffff` y `--color-surface: #ffffff`. Hardcodear `#ffffff` en un título lo deja inmutable ante dark mode / rebrand. Es la única ocurrencia de raw-hex en typography pero es la base tipográfica usada por todas las páginas.

Fix propuesto:
```css
color: var(--color-text-on-accent);
```

Justificación:
- `docs/guidelines.md` — "CSS Guidelines: Do NOT write CSS inside JSP files / usar clases reutilizables"; tokens centralizados.
- FOCO #6 de la consigna — hex fuera de `colors.css` prohibido.

---

# PARTE B — PATRONES (≥3 instancias)

---

PATRÓN **C-PATRON-1** — Colores hex hardcodeados masivamente fuera de `colors.css`
**Severidad: ALTA**

`colors.css` (235 líneas) define un sistema **completo** de design tokens semánticos (`--color-bg`, `--color-surface`, `--color-accent`, `--color-danger`, `--color-success`, escalas `--slate-*`, `--cyan-*`, etc.). Sin embargo, **16 de los 25** archivos CSS restantes contienen colores hex crudos — no como fallback de `var()` sino como valores literales directos. Recuento de hex **crudo** (excluyendo `var(... , #fallback)` y excluyendo `colors.css`):

| Archivo | hex crudos | Dónde duele |
|---|---|---|
| `css/badges.css` | **99** | `:139 #f0f7ff`, `:155 #475569`, `:182 #0891b2`, gradientes `:220/:228/:249 #2a1d04`… |
| `css/dashboard.css` | **55** | bloque dark-mode `:307-322` (`#083344`, `#450a0a`, `#1e293b`, `#a5f3fc`…) y `:154-156 #fee2e2/#dc2626` |
| `css/reviews.css` | **52** | `:459 #f59e0b`, `:522-525 #dc2626/#ea580c/#0891b2`, gradientes `:136/:278/:549/:563` |
| `css/cards.css` | **42** | — |
| `css/publish.css` | **23** | — |
| `css/buttons.css` | **22** | — |
| `css/base.css` | **14** | — |
| `css/navbar.css` | **12** | — |
| `css/admin.css` | **2** | — |
| `css/forms.css` | **3** | — |
| `css/calendar.css` | **4** | — |
| `css/pagination.css` | **2** | — |
| `css/typography.css` | **1** | (ver C1) |
| `css/inline-replacements.css` | **2** | — |

**Archivos afectados (con :línea representativa):**
- `css/badges.css:139,155,167,177,182,188,220,222,228,249,251,342,349,351,356` (99 totales)
- `css/dashboard.css:143,154,155,156,184,307,308,309,310,314,315,316,320,321,322,427,428,450` (55 totales)
- `css/reviews.css:136,278,459,514,522,523,524,525,527,549,563,582` (52 totales)
- `css/cards.css` (42 — `grep -En '#[0-9a-fA-F]{3,8}' css/cards.css | grep -v var`)
- `css/buttons.css` (22) · `css/publish.css` (23) · `css/base.css` (14) · `css/navbar.css` (12) · `css/calendar.css` (4) · `css/forms.css` (3) · `css/admin.css` (2) · `css/pagination.css` (2) · `css/typography.css:12` · `css/inline-replacements.css` (2)

**Problema común:** valores de color duplicados y desincronizados respecto a `colors.css`. Particularmente grave en los bloques `:root[data-theme="dark"]` (p. ej. `dashboard.css:307-322`) donde los hex dark-mode están escritos a mano en lugar de tokens — exactamente el tipo de regresión que el cohorte ya sufrió ("hex hardcodeados en JS que rompen dark mode", `ui-ux/fix-ui-improvements.md`). Si se rebrandea o se ajusta el contraste, hay que editar ~340 literales en vez de las variables de `colors.css`.

**Fix sistémico:** reemplazar cada hex literal por la variable semántica correspondiente de `colors.css` (o agregar el token si no existe, p. ej. `--color-rating-gold: #f59e0b` para `reviews.css:459`). Los gradientes pueden usar `color-mix(in srgb, var(--token) X%, ...)` o tokens dedicados. Ningún `.css` salvo `colors.css` debería contener `#rrggbb`.

**Justificación:**
- `docs/guidelines.md` — "CSS Guidelines / Magic Strings & Magic Numbers — use ... constants" (los colores son constantes de diseño; van centralizados).
- `docs/anti-patterns.md` §estilo + `0_Plans/.../ui-ux/fix-ui-improvements.md` ("hex hardcodeados ... que rompen dark mode").
- FOCO #6 de la consigna — hex fuera del archivo central de variables.

---

PATRÓN **I-PATRON-1** — Handlers de eventos inline (`onclick`/`onchange`/`onsubmit`/`oninput`)
**Severidad: BAJA**

Atributos de evento inline en HTML en vez de `addEventListener`, repartidos en ~14 vistas/tags.

**Archivos afectados (con :línea):**
- `WEB-INF/views/products/detail.jsp:140,149,159,298`
- `WEB-INF/views/auth/register.jsp:130,150`
- `WEB-INF/views/rent/manage.jsp:536,955,956,957`
- `WEB-INF/views/admin/products.jsp:164,170`
- `WEB-INF/views/admin/report-detail.jsp:302`
- `WEB-INF/views/publish/publishProduct.jsp:64`
- `WEB-INF/views/profile/index.jsp:415`
- `WEB-INF/views/my-listings/report-respond.jsp:103`
- `WEB-INF/tags/image-gallery.tag:18`
- `WEB-INF/tags/rent-card.tag:77,83,171,176`
- `WEB-INF/tags/modal.tag:39,92`
- `WEB-INF/tags/product-card.tag:115,262,273,333`
- `WEB-INF/tags/image-carousel.tag:24,33,40,44,56,57,59,61,63`
- `WEB-INF/tags/rent-action-panel.tag:196`

**Problema común:** mezcla comportamiento con markup (anti-patrón de separación de responsabilidades), complica CSP estricta y hace que el handler tenga que ser `window.*` global. Atenuante: la EL inyectada en los handlers son **valores controlados** (IDs numéricos `${p.id}`, enums `'${identityChoiceNew}'`), no input de usuario crudo → **no es XSS**. Por eso BAJA. Casos como `onsubmit="this.querySelector(...).disabled=true"` (`rent-card.tag:171/176`) y `oninput="this.value=this.value.replace(/\D/g,'')"` (`profile/index.jsp:415`) son micro-lógica que debería vivir en JS delegado.

**Fix sistémico:** migrar a `addEventListener` con delegación (el proyecto ya lo hace para flash/spinner en `head.jsp:131` y para password-toggle en `head.jsp:171`). Pasar los datos por `data-*` (patrón ya usado en `product-card.tag` líneas 92/99 vía `pcNavFromButton`, que lee `data-pc-*`).

**Justificación:**
- `docs/views-and-jsp.md` — FOCO de la consigna #12; preferencia por `addEventListener`. El propio codebase ya estableció el patrón delegado en `head.jsp` y `product-card.tag`, así que la inconsistencia es interna.
- `docs/guidelines.md` — separación JSP=estructura / JS=comportamiento.

---

PATRÓN **S-PATRON-1** — Bloques `<script>` inline grandes en JSPs y tags (con infra de JS externo disponible)
**Severidad: BAJA** (observación de mantenibilidad)

El proyecto tiene `assets/js/` (6 archivos externos) pero a la vez embebe JS extenso inline. `detail.jsp` tiene 9 bloques `<script>`; `rent-action-panel.tag` contiene un bloque inline de **285 líneas** (`:762-1047`); `head.jsp` tiene 7 bloques; varios tags más tienen su propio `<script>`.

**Archivos afectados (con :línea de apertura / tamaño):**
- `WEB-INF/views/products/detail.jsp` — 9 bloques `<script>` (incl. `:452-591` ~140 líneas de lógica de quote+localStorage)
- `WEB-INF/tags/rent-action-panel.tag:762` — **285 líneas** inline
- `WEB-INF/views/layout/head.jsp` — 7 bloques (`:27,57,80,150,179` …)
- `WEB-INF/views/replicate/replicateProduct.jsp` (5) · `WEB-INF/views/edit/editProduct.jsp` (5) · `WEB-INF/views/auth/login.jsp` (4)
- Tags con `<script>` propio: `calendar.tag`, `availability-calendar.tag`, `product-card.tag:343`, `rent-card.tag`, `product-details-fields.tag`, `modal.tag`, `lang-toggle.tag`, `image-carousel.tag`, `rent-tabs.tag`

**Problema común:** lógica de presentación voluminosa mezclada en la vista en lugar de archivos `.js` cacheables/testeables. **Verificado que NO hay business logic** en estos bloques (navegación de imágenes, toggles de estado, fetch al endpoint `/quote`, persistencia de fechas en `localStorage`) — es UI/DOM puro, por eso solo BAJA/observación. La consigna no prohíbe `<script>` inline per se (a diferencia de `<style>`), pero la convención del proyecto (`assets/js/`) sugiere extraer al menos los bloques grandes (`rent-action-panel.tag` 285 líneas, los scripts de `detail.jsp`).

**Fix sistémico:** mover los bloques inline >~30 líneas a `assets/js/*.js`, pasando configuración/i18n por `data-*` (como ya hace `detail.jsp:448-451` con `data-quote-url`). Esto reduce duplicación entre `editProduct.jsp`/`replicateProduct.jsp`/`publishProduct.jsp` que comparten lógica de formulario.

**Justificación:**
- `docs/guidelines.md` — separación de concerns (JSP estructura / JS comportamiento); el proyecto ya externaliza en `assets/js/`.
- `docs/anti-patterns.md` §estilo — duplicación de lógica entre vistas (publish/edit/replicate comparten script).
- ⚠️ Observación: no hay regla canónica dura que prohíba `<script>` inline; se reporta como mejorable, no como error grave.

---

# RESUMEN FINAL

| Métrica | Valor |
|---|---|
| **Total hallazgos individuales** | 4 (B1, T1, V1, C1) |
| **Total patrones** | 3 (C-PATRON-1, I-PATRON-1, S-PATRON-1) |
| **CRÍTICA** | 0 |
| **ALTA** | 1 (C-PATRON-1 — hex hardcodeados ~340 literales) |
| **MEDIA** | 3 (B1 link Bootstrap roto, T1 EL `+=` en 6 tags, V1 `effectivePriceAt` en JS) |
| **BAJA** | 3 (C1 `#ffffff` typography, I-PATRON-1 handlers inline, S-PATRON-1 scripts inline) |

### Lo más accionable antes de entregar
1. **C-PATRON-1 (ALTA)** — barrer los 16 CSS y reemplazar hex crudos por tokens de `colors.css`; priorizar los bloques `:root[data-theme="dark"]` de `dashboard.css` (regresión dark-mode ya conocida del cohorte).
2. **T1 (MEDIA)** — el `+=` en `h1/h2/h3/h4/p.tag` es **reincidencia interna** (ya estaba en `fix-ui-improvements.md`); reemplazar por concatenación EL válida.
3. **B1 (MEDIA)** — arreglar el `<link ... rel="stylesheet" ...>` con `...` literal en `head.jsp:38` (afecta las 41 páginas).
4. **V1 (MEDIA)** — quitar `effectivePriceAt` de JS, alimentar el calendario con el precio efectivo ya resuelto por el server (single source of truth de precios).

### Sin findings (verificado limpio)
Scriptlets · `style="..."` inline · `<style>` blocks · `!important` real · `lang="es"` hardcodeado · Bootstrap JS duplicado · XSS de datos de usuario · cobertura de `<form:errors>` · placeholders/textos hardcodeados · `<sec:authorize>` (8 usos correctos; los `${role eq 'provider'}` y `${isAdmin}` son flags de display provistos por el controller, no control de acceso del usuario actual) · total de reserva calculado server-side (`/quote`).
