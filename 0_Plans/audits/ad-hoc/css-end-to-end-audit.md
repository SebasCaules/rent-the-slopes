# CSS End-to-End Audit — Rent The Slopes
**Source:** code-level (no URL crawl)  •  **Analyzed:** 2026-06-02  •  **Analyst:** Lyra Vasquez
**Scope:** all 28 files in `webapp/src/main/webapp/css/`, all 49 `.tag` files, all referenced JSP views, `WebConfig.java`, `head.jsp`, `web.xml`.

> **Estado (2026-06-03):** los **3 críticos ya están resueltos** — **C-01** (cache busting: `VersionResourceResolver` + `resourceChain` en `WebConfig.addResourceHandlers`), **C-02** (`modal.tag` ahora cierra el `<p>` con `</p>`) y **A-03** (`styles.css` borrado, sin imports) — vía
> [`../../cross-cutting/fix-static-asset-cache-busting.md`](../../cross-cutting/fix-static-asset-cache-busting.md).
> **Quedan ABIERTOS** (backlog de deuda de diseño): **C-03** (dos sistemas de modal legacy vs Bootstrap), **C-04** (orden de carga CSS no determinístico), **A-01** (100+ `rgba`/HEX hardcoded fuera de `colors.css`), **A-02** + **M-06** (escala de z-index inexistente; `calendar.tag:293,310` aún setea `z-index` por JS), **A-04** (Bootstrap CDN sin SRI/preconnect), **A-05** (patrón "dos pasadas" en `base.css`/`modals.css`), y **M-01..M-05** + nice-to-haves. Movido del root del repo a `audits/ad-hoc/` (era huérfano).

---

## 0. Executive summary

El usuario reportó tres síntomas:

1. *"el CSS no se carga bien en la caché"*
2. *"los modales se ven raros"*
3. *"a veces no se renderiza el diseño que debería"*

Después de una auditoría exhaustiva, los tres síntomas tienen **causas independientes y reales** — no es un fenómeno del navegador del usuario, es arquitectura.

| # | Síntoma reportado | Causa raíz identificada | Severidad |
|---|---|---|---|
| 1 | "CSS no se carga bien en cache" | Spring sirve `/css/**` sin headers `Cache-Control`, sin `VersionResourceResolver`, sin query-string `?v=` en los `<link>`. Cuando cambiás un `.css`, el navegador sirve el viejo hasta que el usuario hace hard-reload. | **CRÍTICO** |
| 2 | "Modales se ven raros" | `tags/modal.tag` tiene un `<p>` que se cierra con `</div>` — el parser HTML5 cierra implícitamente el `<p>` y EXPULSA el `<form>` de `.modal-box__body`. Coexisten DOS sistemas de modal (legacy `.modal-overlay` con z-index 1050 vs Bootstrap `.modal` con z-index 1055) que no fueron consolidados. | **CRÍTICO** |
| 3 | "A veces no renderiza el diseño que debería" | Combinación de (a) cache stale del #1, (b) selectores duplicados redefinidos en 2-3 archivos donde el orden de carga decide qué CSS gana — y el orden cambia entre páginas por las inclusiones per-page después del `head.jsp`. | **ALTO** |

**Diagnóstico de Lyra:** No es un problema de un solo archivo. Es deuda arquitectónica acumulada en cuatro frentes (cache, modal duality, design-system drift, load-order indeterminism). Los cuatro se interconectan: el cache del #1 amplifica el efecto del #2 y #3, porque cuando algo se rompe el usuario no puede ver el fix hasta hard-reload. Hay que atacar los cuatro, en este orden.

---

## 1. Hallazgos críticos (causan los síntomas reportados)

### C-01 — Sin cache-busting ni `Cache-Control` para `/css/**`

**Causa exacta del síntoma "no se carga bien en cache".**

`webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebConfig.java:238-242`:
```java
@Override
public void addResourceHandlers(ResourceHandlerRegistry registry) {
    registry.addResourceHandler("/css/**")
            .addResourceLocations("/css/");
    registry.addResourceHandler("/assets/**")
            .addResourceLocations("/assets/");
}
```

Tres problemas, los tres confirmados con grep:
- **Ningún `.setCachePeriod(...)`** → Spring no agrega `Cache-Control`. El navegador cae a heurística (Last-Modified). Resultado: muchos 304s, ningún max-age explícito, y el navegador decide arbitrariamente cuánto cachear.
- **Ningún `.resourceChain(true).addResolver(new VersionResourceResolver())`** → no hay hashing por contenido. Cuando editás `colors.css`, la URL sigue siendo `/css/colors.css` — bit-idéntica a antes — y los caches intermedios (CDN, navegador, ServiceWorker si lo agregás mañana) sirven el viejo.
- **Ningún `?v=...` en los `<link>` de `webapp/src/main/webapp/WEB-INF/views/layout/head.jsp:41-55`**. Verificá vos: todas las URLs son `/css/colors.css`, `/css/base.css`, etc., sin query string.

**Por qué pega tan fuerte en este proyecto:** los archivos cambian seguido (timestamps de hoy mismo: `admin.css`, `dashboard.css`, `inline-replacements.css`, `publish.css` modificados 2026-06-02). El usuario refresca, ve estilos viejos, asume bug. Es cache, no código.

**Fix mínimo (5 minutos):**
```java
registry.addResourceHandler("/css/**")
        .addResourceLocations("/css/")
        .setCachePeriod(60 * 60 * 24 * 365)   // 1 año
        .resourceChain(true)
        .addResolver(new VersionResourceResolver()
            .addContentVersionStrategy("/**"));
```
Y en `head.jsp`, reemplazar `<c:url value="/css/colors.css"/>` por una resolución via `ResourceUrlEncodingFilter` (Spring lo hace automático con `ResourceUrlProvider` si registrás el filter). Alternativa pragmática: agregar `?v=${appVersion}` con un `@Value("${app.build.timestamp}")` inyectado en cada page render. El timestamp del build cambia con cada `mvn package`.

---

### C-02 — `modal.tag` rompe el DOM (causa "modales se ven raros")

**Causa exacta del síntoma de modales.**

`webapp/src/main/webapp/WEB-INF/tags/modal.tag:44-54`:
```jsp
<div class="modal-box__body">
    <p class="modal-box__subtitle">
        <c:out value="${modalSubtitle}"/>
        <c:url var="productUrl" value="/products/${productId}"/>
        <a href="${productUrl}" class="modal-box__product-link">
            <span class="modal-box__product-title"><c:out value="${productTitle}" /></span>
        </a>
    </div>                                       ← ABRE <p>, CIERRA CON </div>

    <c:url var="rentActionUrl" value="/products/${productId}/rent"/>
    <form:form modelAttribute="rentForm" ...>
```

El `<p>` de la línea 45 nunca se cierra explícitamente. El parser HTML5 dispara su regla de auto-close: cuando aparece un elemento block-level (como `<form>` o `</div>`) y hay un `<p>` abierto, lo cierra implícitamente. Resultado en el DOM real:

```html
<div class="modal-box__body">
    <p class="modal-box__subtitle">
        ...texto...
        <a>...</a>
    </p>                                          ← cerrado por el parser
</div>                                            ← cierra modal-box__body
<form>...</form>                                  ← EL FORM QUEDA AFUERA del body
<div class="modal-box__footer">...</div>          ← y el footer también
```

**Consecuencias visibles:**
- Cualquier rule CSS que dependa de descendencia (`.modal-box__body form .publish-field { ... }`) no aplica.
- El padding/margin del body no envuelve el form.
- El calendar custom (`<paw:calendar>`) renderiza fuera del contenedor con scroll lock — explicación del comentario raro en `modals.css:487-492` ("Reservation modal: allow vertical scroll so the calendar popover doesn't get clipped"): es un parche para un síntoma cuyo origen es este bug HTML.

**Fix (línea 51):** cambiar `</div>` por `</p>` y agregar `</div>` al final del body (donde corresponda). Está en el archivo `webapp/src/main/webapp/WEB-INF/tags/modal.tag:51`.

---

### C-03 — Dos sistemas de modal coexisten (legacy vs Bootstrap)

El proyecto tiene **dos arquitecturas de modal en paralelo**, sin convención clara:

| Sistema | Markup | Z-index | Tags que lo usan |
|---|---|---|---|
| Legacy custom | `.modal-overlay` + `.modal-box`, JS propio en `modal.tag` | `1050` (`modals.css:16`) | `modal.tag` (reservation) |
| Bootstrap 5.3 | `.modal.fade` + `.modal-dialog` + `data-bs-*` | `1055` (Bootstrap default) | `confirm-modal.tag`, `feedback-modal.tag`, `share-link-modal.tag`, `admin-reports-list-modal.tag` |

Problemas concretos:
- El comentario en `modals.css:16` dice `/* mayor que 1020 de Bootstrap */` — incorrecto: Bootstrap 5.3 usa 1055 para `.modal` y 1050 para `.modal-backdrop`. El legacy overlay tiene el MISMO z-index que el backdrop de Bootstrap (1050), entonces si abrís uno arriba del otro el resultado es indeterminista.
- El legacy modal NO bloquea scroll del body (Bootstrap sí lo hace con `.modal-open` en `<body>`).
- El legacy modal NO maneja focus trap (Bootstrap sí).
- El legacy modal NO escucha `Escape` (Bootstrap sí por default).

**Fix:** migrar `modal.tag` (reservation) a la API de Bootstrap. Ya está la fundación: el resto de la app usa Bootstrap. Es la única excepción.

---

### C-04 — Orden de carga CSS no es determinístico entre páginas

`webapp/src/main/webapp/WEB-INF/views/layout/head.jsp:38-55` carga primero Bootstrap (CDN), luego 15 CSS propios en este orden:

```
colors → base → typography → buttons → forms → calendar → filters →
navbar → cards → modals → badges → pagination → footer → inline-replacements
```

Después de eso, **cada página agrega sus propios `<link>`**. Resultados:

- `/catalog` agrega `catalog.css` + `search-bar.css` después de `inline-replacements.css`.
- `/products/{id}` agrega `carousel.css` + `publish.css` + `reviews.css` + (si admin) `admin.css`.
- `/rent/manage` agrega `dashboard.css` + `reviews.css` + `publish.css` + `carousel.css`.
- `/profile` agrega `styles.css` + `publish.css` + `profile.css`.

**El problema:** múltiples archivos redefinen los mismos selectores (`.btn.btn-custom.*`, `.calendar-picker__input`, `.surface-card`, `.dropdown-item`, etc., y la lista crece). Como las páginas no cargan los mismos archivos en el mismo orden, el resultado de la cascada **depende de qué página estés viendo**. Eso explica el "a veces no se renderiza el diseño que debería" — el comportamiento es real y reproducible si navegás entre páginas y observás la versión "ganadora" del mismo componente.

**Fix:** consolidar duplicados, ordenar los `<link>` en `head.jsp` de menos a más específico (Bootstrap → tokens → base → componentes), y mover lo per-page ANTES de `inline-replacements.css` (que se llama así por algo: es la última palabra). Hoy `inline-replacements.css` carga global, pero los per-page lo sobrescriben — invierte la intención del nombre.

---

## 2. Hallazgos altos (deuda real, no causan síntoma directo pero amplifican)

### A-01 — 100+ literales `rgba(...)` / HEX hardcoded fuera de `colors.css`

Violación directa de `docs/design-system.md:25`: *"Nunca hardcodear valores HEX en otros archivos — usar la variable."*

Top ofensores (por densidad):
- `admin.css` — 18+ `rgba(...)` para hover/states
- `dashboard.css` — 12+ `rgba(...)` en dark-mode overrides
- `navbar.css` — múltiples `rgba` sin token equivalente
- `buttons.css:1044-1082` — opacidades en hover sin pasar por tokens
- `modals.css:16, 32` — `rgba(0,0,0,0.4)` y shadow hardcoded a pesar de existir `--color-overlay` y `--shadow-modal`

**Impacto operativo:** dark mode silenciosamente falla en estos componentes (el token cambia pero el literal no). Y como están repartidos, el `git grep '#' webapp/src/main/webapp/css/` arroja cientos de matches que ocultan los reales.

### A-02 — Z-index sin escala documentada

`docs/design-system.md` no define escala de z-index. Resultado: literales sembrados sin coordinación.

Casos concretos peligrosos (orden descendente):
- `dashboard.css:570` → `z-index: 9999`
- `navbar.css:679, 695, 1173` → `z-index: 9999` (tres veces, ninguna jerarquía)
- `calendar.css:12, 47` → `z-index: 3000, 3001`
- `carousel.css:73` → `z-index: 2000`
- `modals.css:16` → `z-index: 1050` (legacy modal)
- Bootstrap `.modal-backdrop = 1050`, `.modal = 1055`

Cualquier popover/calendario que abra DENTRO de un modal va a aparecer **detrás** del backdrop, porque heredan el stacking context del padre y `9999` > `3001` > `2000` > `1055` solo aplica si están en el mismo contexto — cosa que con `position: fixed/absolute` no está garantizada. **Por eso `calendar.tag:279,296` setea `this.popover.style.zIndex = '9000'` desde JS**: porque alguien intentó arreglar a mano lo que el sistema no resuelve.

**Fix sugerido:** declarar tokens en `colors.css` (o un nuevo `z-index.css`):
```css
--z-base: 0;
--z-dropdown: 1000;
--z-sticky: 1020;
--z-fixed: 1030;
--z-modal-backdrop: 1050;
--z-modal: 1055;
--z-popover: 1070;
--z-tooltip: 1080;
--z-toast: 1090;
```
Reemplazar los literales por estos tokens. Borrar los `style.zIndex = '9000'` del JS.

### A-03 — `styles.css` deprecado pero 5 vistas lo importan

`webapp/src/main/webapp/css/styles.css` tiene 61 bytes: solo el comentario `/*DEPRECATED*/` y reglas comentadas.

Lo siguen cargando:
- `views/publish/publishProduct.jsp:23`
- `views/edit/editProduct.jsp:32`
- `views/replicate/replicateProduct.jsp:32`
- `views/profile/index.jsp:45`
- `views/location/requestLocation.jsp:20`

5 requests HTTP innecesarios. Borrar el archivo y los `<link>`.

### A-04 — Bootstrap servido por CDN sin SRI ni preload

`head.jsp:38`:
```html
<link href="https://cdn.jsdelivr.net/npm/bootstrap@5.3.8/dist/css/bootstrap.min.css" rel="stylesheet" ...>
```
- Sin `integrity="sha384-..."` en el `<link>` del CSS (el JS de la línea 40 sí lo tiene). Si jsDelivr es comprometido, te servimos código arbitrario. Bootstrap publica el SRI hash en su release page; agregalo.
- Sin `<link rel="preconnect" href="https://cdn.jsdelivr.net">` ni `dns-prefetch`. Pequeña pero gratis.
- Cargar Bootstrap por CDN agrega un single-point-of-failure remoto que cuando jsDelivr está caído sirve la app sin estilos — *"a veces no se renderiza el diseño"* puede tener una contribución por acá. Considerar empaquetar Bootstrap dentro del WAR (webjars).

### A-05 — Patrón "dos pasadas" en `base.css` y `modals.css`

`base.css:30-107` define cada selector con HEX/slate-* tokens. `base.css:113-161` redefine los mismos selectores usando `--color-*`. La intención es soportar dark mode. El problema:
- Duplica bytes (cada regla escrita dos veces).
- Si cambiás la primera y olvidás la segunda, dark mode silenciosamente diverge.
- Mismo patrón en `modals.css:8-145` vs `modals.css:147-220`.

**Fix:** una sola pasada con `--color-*` (ya hay tokens definidos en `colors.css` para todo lo que está duplicado).

---

## 3. Hallazgos medios

### M-01 — `<a class="navbar-brand">` envuelve `<div>` (block) en `navbar.tag:43-51`
HTML5 lo permite, pero rompe varios browsers viejos y causa que el click-target sea inconsistente con el ancho del div.

### M-02 — `rent-card.tag:185, 192, 214, 251` — `<a>` envolviendo `<paw:button>`
Cuatro instancias de `<a>` que contiene un `<button>` interactivo. Patrón inválido: doble click handler, accesibilidad de teclado se confunde.

### M-03 — Animaciones sin `prefers-reduced-motion` en mayoría de archivos
- `buttons.css:604-823` — 10+ animaciones (favHaloPulse, favHeartbeat, favHeartPop, favParticleFly 1-6, etc.). Cero `@media (prefers-reduced-motion: reduce)`.
- `carousel.css:101, 125, 154` — transitions sin opt-out.
- `dashboard.css:570, 952, 1000` — animaciones con cobertura parcial.

Accesibilidad básica. Riesgo de WCAG 2.1 AAA.

### M-04 — Selectores duplicados entre archivos (cascade hazard)
Lista parcial:
- `.btn.btn-custom.btn-primary-custom` — `buttons.css` + `admin.css` + `modals.css`
- `.calendar-picker__input` — `calendar.css` + per-page CSS
- `.surface-card` — `base.css` + `filters.css`
- `.dropdown-item` — `cards.css` + `admin.css` (6+ definiciones)
- `.badge.product-badge` y `.badge.rent-badge--*` — `badges.css` + `admin.css`

### M-05 — Comentarios desactualizados sobre Bootstrap z-index
`modals.css:16` dice `/* mayor que 1020 de Bootstrap */`. Bootstrap 5.3 usa 1050 (backdrop) y 1055 (modal), no 1020. Probablemente del proyecto base de PAW que usaba Bootstrap 4. Actualizar o reemplazar por tokens.

### M-06 — `calendar.tag:279, 296` setea `z-index` por JS
Workaround de A-02. Una vez con escala de z-index documentada, borrar:
```js
this.popover.style.zIndex = '9000';     // línea 279
this.popover.style.zIndex = '';          // línea 296
```

---

## 4. Hallazgos bajos / nice-to-have

- **Bytes:** la app pisa 466 KB de CSS combinado en el head global, antes del per-page. La mitad podría irse con consolidación de duplicados.
- **`admin.css` (84 KB)** se carga en `views/products/detail.jsp:41` aunque el usuario no sea admin (la condición `<sec:authorize>` envuelve el `<link>`, ok — pero a la vez el `manage.jsp` carga `dashboard.css` 41 KB para todo `/rent/manage` aunque mucho contenido sea reusable de cards.css).
- **Falta `<link rel="preload" as="style">`** para los CSS críticos (colors, base, typography, navbar). Mínimo, pero mide.
- **Bootstrap JS importado con `defer` ausente** — `head.jsp:40` lo importa sin `defer`, bloquea el parse de HTML.

---

## 5. Lo que está BIEN (no es todo malo)

Para que el reporte no parezca solo crítica:

- ✅ **Cero `<style>` blocks en JSP/tags** — la regla del proyecto se respeta.
- ✅ **Cero atributos `style="..."` inline** — confirmado con `grep -rn 'style="' webapp/src/main/webapp/WEB-INF/`.
- ✅ **Cero `!important` en código real** (los dos matches están en comentarios).
- ✅ **Tokens en `colors.css` están bien diseñados** — paleta light/dark consistente, semántica clara (`--color-text` vs `--slate-900`), override de Bootstrap centralizado (líneas 115-128).
- ✅ **Bootstrap variable override** (`colors.css:118-128`) está bien pensado — las utilities de Bootstrap heredan el tema activo.
- ✅ **`confirm-modal.tag` / `feedback-modal.tag` / `share-link-modal.tag`** están bien construidos sobre Bootstrap, con `aria-labelledby`, focus management heredado, `data-bs-dismiss`. El problema es solo `modal.tag` (reservation), no el resto.
- ✅ **`base.css` tiene responsive bien gestionado** — breakpoints a 991.98px y 575.98px, con padding-top del body ajustado por la navbar sticky. Demuestra atención al detalle.

---

## 6. Plan de remediación — prioridad operativa

Ordenado por impacto/esfuerzo:

| # | Fix | Archivo principal | Esfuerzo | Impacto |
|---|---|---|---|---|
| 1 | Agregar `setCachePeriod` + `VersionResourceResolver` | `WebConfig.java:238` | 30 min | Resuelve C-01 (síntoma #1) |
| 2 | Cerrar `<p>` correctamente en modal.tag | `tags/modal.tag:51` | 5 min | Resuelve C-02 (síntoma #2) parcial |
| 3 | Migrar `modal.tag` a Bootstrap `.modal` | `tags/modal.tag` | 2 h | Resuelve C-02 completo y C-03 |
| 4 | Borrar `styles.css` + 5 links | `css/styles.css` + 5 JSPs | 10 min | Limpia A-03 |
| 5 | Definir escala z-index en tokens | `colors.css` + grep&replace | 1 h | Resuelve A-02 + M-06 |
| 6 | Consolidar duplicados de selectores top-5 | `buttons.css`, `calendar.css`, `badges.css` | 2 h | Mitiga C-04 (síntoma #3) |
| 7 | Reemplazar 100+ `rgba(...)` por tokens | todos los .css | 3-4 h | Resuelve A-01 + dark mode parity |
| 8 | Agregar SRI hash al Bootstrap CDN link | `head.jsp:38` | 5 min | Mitiga A-04 |
| 9 | Cobertura `prefers-reduced-motion` | `buttons.css`, `carousel.css`, `dashboard.css` | 1 h | Resuelve M-03 |
| 10 | Borrar pasada "hardcoded" en base.css / modals.css | `base.css`, `modals.css` | 1 h | Resuelve A-05 |

**Total estimado para los críticos (#1-3): ~3 horas, ~80% del impacto al usuario.**

---

## 7. Veredicto de Lyra

El proyecto está más cerca de bien que de mal. Los tokens están pensados, la separación de concerns es respetada (cero scriptlets, cero inline styles), y los Bootstrap modals nuevos están bien construidos. Pero la deuda crítica se concentró en **dos archivos** (`modal.tag` y `WebConfig.java`) y en **dos hábitos** (rgba hardcoded en lugar de tokens, falta de consolidación de duplicados). Eso es bueno: el blast radius del fix es chico.

Lo que no es chico es **el impacto al usuario hoy**, y eso es lo que está reportando. Empezá por el cache busting — ese fix por sí solo va a hacer que el usuario perciba el resto del proyecto como funcional. Sin él, cualquier otro arreglo que hagas el usuario va a pensar que no funcionó hasta que pase a hard-reload, y ahí tampoco está claro qué pasó.

**No esperes más correcciones. El plan #1-3 le ahorra al usuario el síntoma. Hacelo este sprint.**

— Lyra
