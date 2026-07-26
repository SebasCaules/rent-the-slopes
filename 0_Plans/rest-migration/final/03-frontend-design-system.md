# 03 — Design system del frontend actual (SSOT para la SPA)

> **Qué es esto.** La documentación **verificada contra el código** del diseño del frontend JSP actual de Rent The Slopes, escrita para que la **SPA React** ([`02-react-spa.md`](../../legacy-plans/rest-migration/final-superseded/02-react-spa.md), [`04-frontend-transfer-spec.md`](04-frontend-transfer-spec.md)) lo reproduzca **sin abrir un solo JSP**. Cada valor de token, prop de componente y patrón de comportamiento citado acá salió del archivo real (HEAD `128d2778`) y pasó una verificación adversarial por muestreo; lo no verificado está marcado *asumido*.
>
> **Relación con [`docs/design-system.md`](../../../docs/design-system.md):** ese doc gobierna el desarrollo del front JSP *actual* (workflow, reglas de estilo, anti-patterns) y sigue vigente para eso. Este doc **no lo repite**: lo verifica, lo completa con los valores exactos que le faltan (valores dark de cada token, props de los 54 tags — el doc base lista ~40 —, z-index, breakpoints reales) y lo orienta a la transferencia React. Las divergencias detectadas entre ese doc y el código están al final de §8 — corregirlas allá es tarea aparte.
>
> **Cómo usarlo desde la SPA:**
> - `colors.css` se **porta tal cual** (mismas CSS variables, mismo theming por `data-theme="dark"` en `<html>`); §1 es su tabla de referencia.
> - Cada componente React se construye desde su entrada de §4 (props + comportamiento + clases CSS que reusa).
> - Los patrones de §5 (estado-en-URL, clipboard HTTP-safe, modales, toasts, theme toggle) son **contrato de paridad**, no sugerencias.
> - §6 define qué claves i18n migran a `react-i18next` y cuáles quedan en el backend (errores de validación localizados por `Accept-Language`).
> - §8 es la fix-list del front actual: **no aplicada** — es el tail opcional de la sesión de hardening, no un prerequisito de la SPA.

## §0 — Índice

| § | Contenido |
|---|---|
| 1 | Design tokens (paleta, slate, semánticos, overlays/sombras, z-index, botones, Bootstrap override) — valores light **y** dark exactos |
| 2 | Tipografía (⚠ hallazgo: Manrope declarada pero **nunca cargada** — decidir en la SPA) |
| 3 | Layout, superficies, radios, sombras, breakpoints, sistema `.btn-custom` |
| 4 | Catálogo de componentes: los **54** custom tags → componentes React (props, comportamiento, CSS, usos) |
| 5 | Patrones JS/UX (14 archivos JS + patrones transversales que la SPA debe reproducir) |
| 6 | i18n (4 bundles, prefijos, `choice`→plurals, qué migra vs qué queda en backend) |
| 7 | Accesibilidad (aria real, alt, focus, touch targets, reduced-motion, `lang`) |
| 8 | Fix-list consolidada del front actual (28 ítems, NO aplicados) + divergencias vs `docs/design-system.md` |

---
> **Fragmento §1-§3 de `03-frontend-design-system.md`.** Cubre *Design tokens*, *Tipografía* y *Layout, superficies y responsive*. Verificado contra `webapp/src/main/webapp/css/{colors,typography,base,buttons,cards,badges,modals,forms,pagination,tabs}.css` + `head.jsp` + los `.tag` relevantes (no contra `docs/design-system.md`, que es una descripción de intención — acá se contrasta con el código real y se marcan las divergencias). Un dev React debe poder reproducir tokens/tipografía/layout leyendo solo esto, sin abrir un JSP.

---

## 1. Design tokens

Fuente única real: **`webapp/src/main/webapp/css/colors.css`** (305 líneas). Son `:root` (light) + `:root[data-theme="dark"]` (dark, "Nordic Navy"). El theming es 100% CSS variables — no hay clases `.dark-*` ni JS que recalcule color, solo el atributo `data-theme` en `<html>`.

**Traducción a React/SPA (una sola vez, no repetir por sección):** `colors.css` se puede copiar tal cual al proyecto SPA sin traducción — no depende de JSP, JSTL ni de ninguna directiva de servidor. El toggle de tema solo necesita reproducir lo que hace `head.jsp` (ver §3.5): setear `data-theme` en `<html>` antes del primer paint (para evitar flash) + persistir en `localStorage['rts-theme']`. Ningún componente React necesita "saber" qué tema está activo — todo llega vía `var(--token)` heredado.

### 1.1 Paleta de marca (legacy — namespace `--slate-*`, `--rich-cerulean`, etc.)

| Token | Light | Dark | Uso |
|---|---|---|---|
| `--alice-blue` | `#ebf2fa` | *(no redefinido — hereda light)* | Backgrounds de chips/soft surfaces legacy |
| `--rich-cerulean` | `#427aa1` | *(no redefinido — hereda light)* | Acento legacy: `pagination.css`, `location-card__cta` focus ring, `text-inline` (versión pre-theming), animación `favFloatA/B` |
| `--deep-crimson` | `#931f1d` | *(no redefinido — hereda light)* | Errores legacy / decoración puntual |
| `--faded-copper` | `#937b63` | *(no redefinido — hereda light)* | Detalles cálidos puntuales (poco uso real) |
| `--prussian-blue` | `#0b132b` | *(no redefinido — hereda light)* | Texto legacy, `location-card`/`product-card` legacy (borders/sombras vía `color-mix`), footer bg light |
| `--slate-50` | `#f8fafc` | `#10161f` | Neutral scale — invertida semánticamente en dark (ver 1.2) |
| `--slate-100` | `#f1f5f9` | `#1e2638` | ídem |
| `--slate-200` | `#e2e8f0` | `#2d3a52` | ídem |
| `--slate-300` | `#cbd5e1` | `#3a4a66` | ídem |
| `--slate-400` | `#94a3b8` | `#8fa1bd` | ídem |
| `--slate-500` | `#64748b` | `#8fa1bd` | ídem (mismo valor que `--slate-400` en dark) |
| `--slate-600` | `#475569` | `#a8b8d1` | ídem |
| `--slate-900` | `#0f172a` | `#e5ecf6` | ídem |
| `--cyan-50` | `#ecfeff` | `#1e2a3d` | Escala cyan legacy |
| `--cyan-400` | `#22d3ee` | `#8bc9e8` | ídem |
| `--cyan-600` | `#0891b2` | `#6aa9d6` | ídem — usado directo en `cards.css`/badges (icon color) |
| `--cyan-700` | `#0369a1` | *(no redefinido — hereda light)* | Poco uso |

**⚠️ Divergencia verificada respecto a `docs/design-system.md` §2.2:** el doc dice *"en dark mode estos tokens están redefinidos para invertirse semánticamente (`--slate-50` pasa a ser oscuro, `--slate-900` pasa a ser claro)"* — cierto para `--slate-50`…`--slate-900`, pero **no** para `--alice-blue`, `--rich-cerulean`, `--deep-crimson`, `--faded-copper`, `--prussian-blue`: ninguno tiene entrada en el bloque `:root[data-theme="dark"]`. Cualquier componente que siga usando estos 5 tokens de marca directamente (no vía semántico) queda con el mismo HEX en ambos temas — es la causa de que varios "legacy" (`location-card`, `product-card` legacy, `pagination.css`) necesiten `color-mix()` para no romper del todo en dark, y aun así no cambian de matiz real. Para la SPA: **no portar estos 5 tokens a componentes nuevos**; son solo para no romper el legado si se migra 1:1.

### 1.2 Escala neutral slate — mecanismo de inversión

No es una regla mágica: son 7 variables (`--slate-50/100/200/300/400/500/600/900`) con un segundo valor HEX explícito dentro de `:root[data-theme="dark"]` en el mismo archivo. `--slate-400` y `--slate-500` colapsan al mismo valor (`#8fa1bd`) en dark — no es error, está así en el código (colors.css:189-190).

### 1.3 Tokens semánticos (los que debe usar todo componente nuevo de la SPA)

| Token | Light | Dark | Uso |
|---|---|---|---|
| `--color-bg` | `#f8fafc` | `#10161f` | Fondo de `<body>` / `.page-shell` |
| `--color-surface` | `#ffffff` | `#1a2130` | Fondo de cards/modales/inputs |
| `--color-surface-elev` | `#ffffff` | `#232c3f` | Superficie elevada (idéntica a `--color-surface` en light) |
| `--color-surface-muted` | `#f1f5f9` | `#1e2638` | Fondos secundarios (chips inactivos, filas alternas) |
| `--color-border` | `#e2e8f0` | `#2d3a52` | Border genérico |
| `--color-text` | `#0b132b` | `#e5ecf6` | Texto principal |
| `--color-text-muted` | `#475569` | `#a8b8d1` | Texto secundario |
| `--color-text-subtle` | `#64748b` | `#8fa1bd` | Texto terciario/deshabilitado |
| `--color-text-on-accent` | `#ffffff` | `#ffffff` | Texto sobre fondo de acento (igual en ambos temas) |
| `--color-accent` | `#427aa1` | `#6aa9d6` | Acento primario, links, borders activos |
| `--color-accent-hover` | `#0891b2` | `#8bc9e8` | Hover de acento |
| `--color-accent-soft` | `#ecfeff` | `#1e2a3d` | Fondo suave de acento (chips, badges activos) |
| `--color-accent-border` | `#a5f3fc` | `#3a5478` | Border de acento suave |
| `--color-danger` | `#dc2626` | `#f87171` | Rojo de error/destructivo |
| `--color-danger-hover` | `#b91c1c` | `#fca5a5` | Hover de rojo |
| `--color-danger-soft` | `#fee2e2` | `#3a1d1d` | Fondo suave de error |
| `--color-danger-border` | `#fca5a5` | `#7f1d1d` | Border suave de error |
| `--color-danger-text` | `#b91c1c` | `#fca5a5` | Texto de error sobre soft |
| `--color-success` | `#116149` | `#4ade80` | Verde éxito |
| `--color-success-soft` | `#ecfdf5` | `#0f2a1f` | Fondo suave de éxito |
| `--color-success-border` | `#a7f3d0` | `#166534` | Border suave de éxito |
| `--color-success-text` | `#065f46` | `#86efac` | Texto de éxito sobre soft |
| `--color-warning` | `#7a5a12` | `#fbbf24` | Ámbar warning |
| `--color-warning-soft` | `#fef3c7` | `#2a1e08` | Fondo suave warning |
| `--color-warning-border` | `#fcd34d` | `#78350f` | Border suave warning |
| `--color-warning-text` | `#78350f` | `#fcd34d` | Texto warning sobre soft |
| `--color-under-review` | `#d97706` | `#fb923c` | Estado "en revisión" — deliberadamente distinto del warning (comentario en el código: *"a warm amber/gold, deliberately distinct from the paler warning yellow used by PAUSED"*) |
| `--color-under-review-text` | `#b45309` | `#fdba74` | Texto de ese estado |
| `--color-star` | `= var(--color-accent)` | `= var(--color-accent)` | **Todo** glifo de estrella de rating (review cards, summary, input, catálogo, product cards) referencia esta única variable — no hardcodear un color de estrella distinto en ningún componente nuevo |
| `--color-copper` | `#b07a4d` | `#d1996a` | Rol "provider" en burbujas de conversación (calidez de cabaña) |
| `--color-copper-soft` | `#f3e8dc` | `#2a1f15` | Fondo burbuja provider |
| `--color-copper-text` | `#6b4a30` | `#e9c8a4` | Texto burbuja provider |
| `--color-copper-border` | `#e0c5a8` | `#7a5630` | Border burbuja provider |

### 1.4 Overlays, glass, footer, sombras

| Token | Light | Dark | Uso |
|---|---|---|---|
| `--color-overlay` | `rgba(0,0,0,0.4)` | `rgba(0,0,0,0.65)` | Overlay genérico (no modal) |
| `--color-overlay-strong` | `rgba(0,0,0,0.85)` | `rgba(0,0,0,0.92)` | Overlay fuerte (lightbox) |
| `--color-glass` | `rgba(255,255,255,0.72)` | `rgba(26,33,48,0.72)` | Superficie "vidrio esmerilado" (search-bar sticky) |
| `--color-glass-opaque` | `rgba(255,255,255,0.96)` | `rgba(26,33,48,0.96)` | Variante opaca del glass (usada en `.btn-outline-custom` — ver 1.6) |
| `--color-footer-bg` | `#0f172a` | `#0a0f18` | Fondo footer |
| `--color-footer-text` | `#e2e8f0` | `#a8b8d1` | Texto footer |
| `--color-footer-title` | `#ffffff` | `#e5ecf6` | Títulos footer |
| `--shadow-card` | `0 8px 20px rgba(11,19,43,0.08)` | `0 8px 20px rgba(0,0,0,0.5)` | Sombra base de `.surface-card` y cards |
| `--shadow-card-hover` | `0 14px 28px rgba(11,19,43,0.12)` | `0 14px 28px rgba(0,0,0,0.6)` | Sombra en hover de card |
| `--shadow-modal` | `0 20px 40px rgba(0,0,0,0.15)` | `0 20px 40px rgba(0,0,0,0.7)` | Sombra de modal |

Confirma la nota de `docs/design-system.md`: en dark las sombras pasan a negro puro con más opacidad (no una mezcla de color). Los valores exactos arriba son los reales — el doc solo decía "0.5 → 0.7", que es aproximadamente correcto (0.5/0.6/0.7 según el token).

Además existen 9 tokens `--onboarding-aside-*` (gradiente + overlays blancos del panel del muro de onboarding, `colors.css:128-144` y `:292-296`), específicos de una sola pantalla (`onboarding.css`). No se detallan acá por ser de un solo uso; si la SPA porta esa pantalla, copiarlos tal cual.

### 1.5 Escala z-index (documentada, `colors.css:147-165`) — **ausente del doc base**, agregar

Único ladder de capas que compiten globalmente. Theme-independent (un solo `:root`, sin override en dark):

| Token | Valor | Uso |
|---|---|---|
| `--z-sticky` | `20` | Filas sticky in-page (search-bar del catálogo, fila de admin) |
| `--z-lightbox` | `2000` | Visor fullscreen de imágenes (por encima del navbar fijo, que es 1030 de Bootstrap) |
| `--z-calendar` | `3000` | Popover de calendario anclado en flujo normal |
| `--z-calendar-floating` | `9000` | Popover de calendario portaleado a `<body>`, por encima de un modal Bootstrap abierto (1055) |
| `--z-navbar-menu` | `9990` | Dropdown de usuario + tooltip del theme-toggle |
| `--z-toast` | `9999` | Toasts — el tope absoluto |

Se intercala deliberadamente con la escalera de Bootstrap 5 (`dropdown 1000 · sticky 1020 · fixed/navbar 1030 · modal-backdrop 1050 · modal 1055 · popover 1070 · tooltip 1080 · toast 1090`). **Para la SPA:** si se reemplaza Bootstrap por otra librería de modal/toast, hay que decidir dónde entran estos z-index respecto a la nueva librería — no es solo copiar los números, es preservar el orden relativo. Stacking contexts locales (una card 0/1/2, un tab 4/5/6, una flecha de carrusel 10) NO están en este ladder a propósito — quedan como enteros crudos porque solo compiten con sus hermanos.

### 1.6 Sistema de botones (paleta cyan/blue) — namespace `--btn-*`

| Token | Light | Dark | Uso |
|---|---|---|---|
| `--btn-cyan-50` | `#ecfeff` | `#1e2a3d` | Fondo `.btn-secondary-custom` |
| `--btn-cyan-100` | `#cffafe` | `#243447` | Hover `.btn-secondary-custom` |
| `--btn-cyan-200` | `#a5f3fc` | `#3a5478` | Border `.btn-outline-custom`, border de `.form-control` |
| `--btn-cyan-300` | `#67e8f9` | `#4a6a94` | Hover border `.btn-outline-custom` / `.form-control:hover` |
| `--btn-cyan-400` | `#22d3ee` | `#8bc9e8` | Poco uso directo |
| `--btn-cyan-500` | `#06b6d4` | `#6aa9d6` | Stop 1 del gradiente primary; `.form-control:focus` border |
| `--btn-cyan-600` | `#0891b2` | `#8bc9e8` | Stop 1 hover del gradiente primary |
| `--btn-cyan-900` | `#164e63` | `#c8dff0` | Texto `.btn-secondary-custom` / `.btn-outline-custom` |
| `--btn-blue-600` | `#2563eb` | `#8bc9e8` | Stop 2 del gradiente primary |
| `--btn-blue-700` | `#1d4ed8` | `#a8d4ee` | Stop 2 hover del gradiente primary |

**Primary:** `background-image: linear-gradient(90deg, var(--btn-cyan-500) 0%, var(--btn-blue-600) 100%)` (base) → `linear-gradient(90deg, var(--btn-cyan-600), var(--btn-blue-700))` (hover/focus/active). **Active:** `transform: scale(0.98)` (todas las variantes de botón, no solo primary).

**⚠️ Hallazgo de código verificado:** `buttons.css:5-15` **redeclara un segundo bloque `:root`** con 9 de estos mismos tokens `--btn-*` (idénticos a los de `colors.css`, salvo que omite `--btn-cyan-400`). Contradice la regla "todos los tokens viven en `colors.css`" (`docs/design-system.md` §2). No rompe nada hoy porque los valores coinciden y el dark mode los pisa igual (mayor especificidad de `:root[data-theme="dark"]`), pero es una duplicación de SSOT — **no portar la redeclaración a la SPA**, un solo archivo de tokens basta.

### 1.7 Soft buttons — namespace `--{danger,success,cyan}-soft-*`

Patrón: color base (`bg`/`text`/`border`) + variante `-dark` que se usa como estado **hover** en light y como estado **base** en dark (dark mode no redefine `--danger-soft-bg-dark` etc. — ver el CSS real: la sección "DARK MODE" de `buttons.css` reasigna `.btn-danger-soft-custom` a usar `var(--color-danger-*)`, no las variables `-soft-*` de `colors.css`. Es decir, **el sistema `--danger-soft-*`/`--success-soft-*`/`--cyan-soft-*` de `colors.css` solo gobierna el estado light**; en dark, `buttons.css` reemplaza el color por los tokens semánticos `--color-danger`/`--color-danger-soft`/`--color-danger-border` directamente).

| Token | Light | Light (hover, sufijo `-dark`) |
|---|---|---|
| `--danger-soft-bg` / `-text` / `-border` | `#fee2e2` / `#b91c1c` / `#fca5a5` | `#fecaca` / `#991b1b` / `#f87171` |
| `--success-soft-bg` / `-text` / `-border` | `#ecfdf5` / `#065f46` / `#a7f3d0` | `#d1fae5` / `#064e3b` / `#6ee7b7` |
| `--cyan-soft-bg` / `-text` / `-border` | `#ecfeff` / `#0e7490` / `#a5f3fc` | `#cffafe` / `#164e63` / `#67e8f9` |
| `--success-green` / `--success-green-dark` | `#16a34a` / `#15803d` | *(par base/hover de `.btn-success-custom`, no soft)* |

Los mismos 3 grupos `-soft-*` sí tienen bloque `:root[data-theme="dark"]` completo en `colors.css` para `danger` y `success` (con valores distintos, ej. `--danger-soft-bg` dark = `#3a1d1d`) — **pero no para `cyan-soft`**: `colors.css` no redefine `--cyan-soft-*` en dark. Es irrelevante en la práctica porque:

**⚠️ Hallazgo de código verificado — variante muerta:** `.btn-cyan-soft-custom` (definida en `buttons.css:374-412`, consume `--cyan-soft-*`) **no está mapeada en `button.tag`** (el `<c:choose>` de variantes solo cubre `secondary`/`outline`/`danger`/`danger-soft`/`success`/`success-soft` — confirmado leyendo `WEB-INF/tags/button.tag`) y **no se usa con la clase cruda en ningún JSP** (`grep -rl "btn-cyan-soft-custom"` solo matchea el propio `buttons.css`). Es CSS 100% muerto hoy. **Para la SPA: no portar `cyan-soft` como variante de botón** salvo que se decida activarla a propósito (en cuyo caso hay que agregarle también el override dark de `colors.css` que hoy falta).

### 1.8 Bootstrap override

`colors.css:167-180` (light) + `:298-304` (dark) reescriben variables de Bootstrap 5 para que utilities (`.text-muted`, `.bg-white`, `.border`, etc.) seteen del tema activo:

| Variable Bootstrap | Light | Dark |
|---|---|---|
| `--bs-body-color` | `var(--color-text)` | *(hereda, no redefinida — sigue el token)* |
| `--bs-body-color-rgb` | `11, 19, 43` | `229, 236, 246` |
| `--bs-dark-rgb` | `11, 19, 43` | `229, 236, 246` |
| `--bs-black-rgb` | `11, 19, 43` | `229, 236, 246` |
| `--bs-white-rgb` | *(no redefinida en light — usa el default de Bootstrap)* | `26, 33, 48` |
| `--bs-secondary-color` | `var(--color-text-muted)` | *(hereda)* |
| `--bs-border-color` | `var(--color-border)` | *(hereda)* |
| `--bs-body-bg` | `var(--color-bg)` | *(hereda)* |
| `--bs-body-bg-rgb` | `248, 250, 252` | `16, 22, 31` |
| `--bs-light-rgb` | `241, 245, 249` | `30, 38, 56` |

**Para la SPA:** si se deja de usar Bootstrap (o se reemplaza por Tailwind/CSS Modules/etc.), este bloque completo queda sin sentido — hay que decidir en `04-frontend-transfer-spec.md` si la SPA sigue cargando Bootstrap 5 vía CDN (como hoy, ver §3.6) o reimplementa las utilities equivalentes con los tokens semánticos directamente.

---

## 2. Tipografía

Archivo real: **`webapp/src/main/webapp/css/typography.css`** (192 líneas).

### 2.1 Carga de la fuente — ⚠️ divergencia importante verificada

`docs/design-system.md` describe Manrope como *"vía Bootstrap default + override en `.text`"*. **Esto es engañoso.** Verificado en el código:

- `typography.css:49` declara `font-family: "Manrope", "Avenir Next", "Segoe UI", sans-serif;` en la clase `.text`.
- **No existe ningún `@font-face` para Manrope en todo el proyecto** (`grep -r "Manrope"` solo matchea `typography.css` + 2 comentarios en `modals.css`/`admin.css` que la *mencionan* sin cargarla).
- **No existe un `<link>` a Google Fonts ni a ningún CDN de fuentes** en `head.jsp` (solo se cargan Bootstrap 5 CSS/JS y Bootstrap Icons, ambos vía `cdn.jsdelivr.net` — ningún link de tipografía).
- No hay archivos de fuente locales (`.woff`/`.woff2`/`.ttf`) en `webapp/src/main/webapp/`.

**Conclusión verificada: Manrope nunca se carga.** El navegador cae al primer fallback disponible en el sistema del usuario — `"Avenir Next"` (macOS/iOS, si está instalada) o `"Segoe UI"` (Windows) o el `sans-serif` genérico del SO. La app **no** renderiza realmente con Manrope en ningún deploy salvo que la máquina del visitante tenga esa fuente instalada de casualidad (poco común fuera de macOS con Adobe Fonts). Esto es probablemente un font-loading olvidado, no una decisión de diseño.

**Implicancia para la SPA (decisión a tomar, no asumida acá):** si se quiere fidelidad visual real a lo que dice el design system (tipografía Manrope), la SPA necesita agregar explícitamente `@import` o `<link>` de Google Fonts (`family=Manrope:wght@400;450;600;650;700;750;800`) — los pesos usados van de 400 a 800 en incrementos no estándar (450, 650, 750), Google Fonts los sirve todos como variable font. Si en cambio se prioriza fidelidad *pixel-perfect* al deploy actual (que jamás mostró Manrope), dejar el fallback tal cual (`"Avenir Next", "Segoe UI", sans-serif`) y no agregar la fuente. **Marcar esta decisión explícitamente en `04-frontend-transfer-spec.md` — no asumir ninguna de las dos.**

### 2.2 Escala tipográfica — clases `.text-*` (valores exactos de `typography.css`)

| Clase | font-size | font-weight | line-height | margin-bottom | letter-spacing | Uso |
|---|---|---|---|---|---|---|
| `.text` (base, siempre junto a una de abajo) | — | — | — | 0 | `0.01em` | Aplica `font-family` + `overflow-wrap: anywhere` (texto largo de usuario no rompe el layout) |
| `.text-h1` | `2.5rem` | `800` | `1.15` | `1rem` | *(hereda `0.01em` de `.text`)* | Título de página |
| `.text-h1--hero` | `clamp(1.95rem, 3.2vw, 2.65rem)` | `700` | *(no declarado — hereda `normal` del navegador, no de `.text`)* | `0.55rem` | `-0.03em` | **⚠️ Muerta en el código actual** — ver nota abajo |
| `.text-h2` | `2rem` | `750` | `1.2` | `0.9rem` | hereda | Encabezado de sección |
| `.text-h3` | `1.5rem` | `700` | `1.25` | `0.75rem` | hereda | Sub-sección |
| `.text-h3--truncate` | *(no cambia tamaño)* | — | — | — | — | Modificador: `white-space: nowrap; overflow: hidden; text-overflow: ellipsis` — combina con `.text-h3` para truncar con `…` |
| `.text-h4` | `1.2rem` | `650` | `1.3` | `0.6rem` | hereda | Título de card / sección de form |
| `.text-body` | `1rem` | `450` | `1.7` | `0.85rem` | hereda | Párrafos |
| `.text-subtitle` | `1.125rem` | `400` | `1.5` | *(no declarado, 0)* | hereda | Lead bajo H1 |
| `.text-meta` | `0.875rem` | `400` | `1.45` | *(no declarado, 0)* | hereda | Captions, metadatos |
| `.text-inline` | `0.9rem` | `600` | `1.3` | *(no declarado, 0)* | hereda | Pill inline: `display:inline-flex; gap:0.3rem; padding:0.2rem 0.5rem; border:1px solid var(--color-accent); border-radius:999px` (el border es tema-aware: `var(--rich-cerulean)` en el bloque base, **repisado** por `var(--color-accent)` en el bloque de theming — el token semántico es el que efectivamente aplica en ambos temas) |

**⚠️ Hallazgo de código verificado — `.text-h1--hero` es CSS muerto:** ningún JSP ni `.tag` del proyecto usa `variant="hero"` en `<paw:h1>` ni la clase `text-h1--hero` directamente (verificado con grep recursivo sobre `WEB-INF/views` y `WEB-INF/tags`). El hero de la landing (`landing/index.jsp`) usa `<paw:h1 text="${heroTitle}" cssClass="publish-hero__title mb-2" />` — es decir, el `<h1>` real renderiza con las clases `text text-h1 publish-hero__title mb-2`, **sin** `text-h1--hero`. Encima, si alguna vez se usara la variante junto con `.text-h1` (que es como el tag `h1.tag` las combina: `class="text text-h1 ${variantClass}..."`), `.text-h1` está declarada **después** de `.text-h1--hero` en el archivo (línea 56 vs línea 7) y con la misma especificidad (una sola clase cada una) — así que `.text-h1` **pisaría** `font-size`/`font-weight`/`margin-bottom` de la variante hero, dejando solo `letter-spacing`/`color` efectivos del hero. Es decir, aunque se activara, la variante "hero" hoy **no cumpliría su propio contrato** de tamaño responsive por un problema de orden de cascada. **Para la SPA: no portar `.text-h1--hero` como está** — si se quiere un hero fluido de verdad, hay que resolver el bug de cascada (mover el override después, o usar una sola regla combinada) antes de portarlo, o simplemente no incluirlo (es lo fiel al comportamiento actual).

### 2.3 Color helpers de texto (namespace `--color-*`, la capa de theming pisa la legacy)

| Clase | Resuelve a |
|---|---|
| `.text-color-slate-900` | `var(--color-text)` |
| `.text-color-slate-600` | `var(--color-text-muted)` |
| `.text-color-slate-500` | `var(--color-text-subtle)` |
| `.text-color-prussian-blue` | `var(--color-text)` |
| `.text-color-rich-cerulean` | `var(--color-accent)` |
| `.text-color-alice-blue` | `var(--color-accent-soft)` |
| `.text-color-deep-crimson` | `var(--color-danger)` |
| `.text-color-faded-copper` | `var(--faded-copper)` — **único helper que NO tiene capa de theming**, queda con el HEX de marca fijo en ambos temas (poco usado en la práctica) |

Nota de arquitectura: `typography.css` define cada clase **dos veces** — un primer bloque "legacy" con el nombre de marca (ej. `.text-color-prussian-blue { color: var(--prussian-blue) }`) y un segundo bloque "DARK MODE / THEMING LAYER" (líneas 123-157) que redefine la **misma clase** para resolver al token semántico (`var(--color-text)`). Como el segundo bloque está después en el archivo y misma especificidad, gana siempre — el primer bloque es efectivamente dead code salvo `faded-copper`. Para la SPA no hace falta replicar el patrón de doble declaración: alcanza con una sola regla por clase, apuntando directo al token semántico.

### 2.4 `.page-header` (bloque usado por `<paw:page-header>`, `typography.css:159-192`)

```
.page-header               { margin-bottom: 2rem }
.page-header__title-row    { gap: 1rem; flex-wrap: wrap }
.page-header__subtitle     { font-size: 1rem; color: var(--color-text-muted); margin: 0 }
.page-header__count        { font-size: 1rem; color: var(--color-text-muted); margin: 0.15rem 0 0;
                              font-variant-numeric: tabular-nums }  /* dígitos con ancho fijo, evita "jitter" al paginar */
```
Responsive: `margin-bottom` baja a `1.5rem` (≤991.98px) y `1rem` (≤575.98px) — mismos breakpoints que el resto del layout (ver §3.4).

---

## 3. Layout, superficies y responsive

### 3.1 Body / navbar offset

Archivo real: **`webapp/src/main/webapp/css/base.css`** (121 líneas).

```css
body {
  min-height: 100vh;
  display: flex;
  flex-direction: column;
  padding-top: 65px;              /* desktop */
  background-color: var(--color-bg);
  color: var(--color-text);
  transition: background-color 200ms ease, color 200ms ease;
}
```
- `≤991.98px` → `padding-top: 58px`
- `≤575.98px` → `padding-top: 54px` + `font-size: 0.95rem` en `body` (escala todo el `rem` de la página proporcionalmente, sin tocar cada componente)

El valor está duplicado como custom property en `catalog.css:11` (`--navbar-h: 65px`, con los mismos overrides en los mismos breakpoints) para que el `search-bar-row` sticky se alinee exactamente con el navbar — **es el mismo número, dos SSOT distintos** (uno hardcodeado en `body`, otro en una variable local de `catalog.css`). Para la SPA: un solo token (`--navbar-h`) alcanza para ambos usos si el layout se centraliza.

`html, body { height: 100% }` — necesario para que `flex: 1` en `.section-secondary` empuje el footer al fondo en páginas cortas (patrón sticky-footer clásico con flexbox).

### 3.2 `.page-shell`

```css
.page-shell { width: 100%; padding: 1.5rem; }       /* ≤991.98px → 1rem · ≤575.98px → 0.75rem */
```
Wrapper de ancho completo (no limita `max-width` — para eso se usa `.container` de Bootstrap). Simplemente aplica padding lateral consistente en layouts edge-to-edge.

### 3.3 `.section-secondary` y variantes

```css
.section-secondary {
  flex: 1;
  padding-top: 4rem; padding-bottom: 4rem;     /* desktop */
  background-color: var(--color-bg);
}
```
| Variante | Efecto |
|---|---|
| `.section-secondary--white` | `background-color: var(--color-surface)` |
| `.section-secondary--transparent` | `background-color: transparent` |
| `.section-secondary--compact` | `padding: 1.5rem` (desktop) — para páginas con CTA above-the-fold (detalle de producto, gestionar reserva) |

Responsive (aplica a `.section-secondary` base; `--compact` tiene sus propios valores más chicos en el mismo breakpoint):

| Breakpoint | `.section-secondary` | `.section-secondary--compact` |
|---|---|---|
| Desktop | `4rem` | `1.5rem` |
| `≤991.98px` | `2.5rem` | `1rem` |
| `≤575.98px` | `1.75rem` | *(no tiene override propio en mobile — sigue en `1rem` heredado del breakpoint tablet)* |

### 3.4 `.surface-card` — patrón canónico de card

```css
.surface-card {
  background-color: var(--color-surface);
  border: 1px solid color-mix(in srgb, var(--color-accent) 22%, transparent);
  border-radius: 1.1rem;
  box-shadow: var(--shadow-card);
}
```
Definido una sola vez en `base.css:63-68` (comentario justo arriba, `base.css:61`, dice *"duplicated in filters too"* — es un comentario de código, no una línea de `docs/design-system.md`) — **verificado: no hay una segunda definición del selector `.surface-card` en `filters.css`** (el archivo real no contiene ese selector; solo tiene reglas de `.filter-*`). Ese comentario del código está desactualizado — corregirlo o quitarlo.

Cards específicas (`.location-card`, `.product-card` — ambas **legacy**, `cards.css:35-45` y `:127-139`) NO heredan `.surface-card` por composición de clases; son selectores independientes que replican un patrón visual similar pero con su propio radius (`1.5rem`, no `1.1rem`) y su propio border/shadow basados en `--prussian-blue` vía `color-mix()` en vez de `--color-accent`:

```css
.location-card, .product-card {   /* reglas separadas, no un selector combinado */
  background-color: #ffffff;      /* ⚠️ HEX literal, no var(--color-surface) */
  border: 1px solid color-mix(in srgb, var(--prussian-blue) 14%, transparent);
  border-radius: 1.5rem;
  box-shadow: 0 8px 20px color-mix(in srgb, var(--prussian-blue) 8%, transparent);
  transition: transform 190ms ease, box-shadow 190ms ease, border-color 190ms ease;
}
.product-card:hover, .location-card /* (solo product-card tiene :hover explícito) */ {
  transform: translateY(-2px);
  border-color: color-mix(in srgb, var(--rich-cerulean) 34%, transparent);
  box-shadow: 0 14px 28px color-mix(in srgb, var(--prussian-blue) 12%, transparent);
}
```

Hay una **segunda definición tanto de `.product-card` como de `.location-card`** más adelante, en la sección de theming (`cards.css:756-759` para `.product-card`; `cards.css:724-728` para `.location-card`) que sí usa tokens semánticos (`var(--color-surface)`, `var(--color-text)`, `var(--shadow-card)`) y gana por orden de cascada — es decir, el bloque con HEX de arriba queda parcialmente pisado en la práctica para ambas clases, igual que el patrón visto en botones (§1.6/1.8). **`.location-card` sí tiene ese segundo bloque de theming** (`cards.css:724-728`, `background-color: var(--color-surface)`) — el patrón real es de **doble declaración** (base con HEX + bloque de theming posterior que la pisa), igual que `.product-card`: es inconsistencia de estilo (dos declaraciones para el mismo selector en vez de una sola con tokens desde el inicio), **no** un bug funcional de dark mode — el resultado visual final ya resuelve a `var(--color-surface)`. **Para la SPA:** portar `.product-card`/`.location-card` como componentes que usan directamente los tokens semánticos (`--color-surface`, `--shadow-card`, `--color-accent`) desde el inicio — no replicar el patrón legacy de dos bloques con precedencia por orden de archivo.

### 3.5 Escala de border-radius (recolectada de los archivos leídos — no inventada)

| Valor | Dónde aparece | Uso |
|---|---|---|
| `9999px` / `999px` | `.btn-custom` (9999px), `.text-inline`, pagination-pills, badges, chips, `.location-card__cta` | Pills / CTAs redondos — **ambos valores conviven** (9999px y 999px son intercambiables visualmente, el código no es 100% consistente sobre cuál usar) |
| `1.5rem` | `.location-card`, `.product-card` (legacy) | Cards grandes |
| `1.1rem` | `.surface-card` | Card base |
| `1rem` | `.form-control`, `.form-select` (forms.css:45) | Inputs — coincide con el doc ("1rem — inputs, modales") |
| `12px` | `.product-attribute` (badges.css), atributos compactos | Chips de atributo |
| `0.75rem` | Varios (`admin.css`, `calendar.css`) | Superficies medianas |
| `0.55rem` / `0.65rem` / `0.9rem` | Calendario (`avail-calendar__day`), variantes puntuales | Radios intermedios sin un patrón único documentado |
| `0.375rem` | `.app-pagination .page-link` (`pagination.css:17`) | **No listado en `docs/design-system.md`** — radio de botón de paginación, valor Bootstrap-ish sin token propio |
| `50%` | Avatares, iconos circulares, `.feedback-modal__icon` | Círculos |

El doc base (`docs/design-system.md` §4 "Border radius") solo lista `9999px/999px`, `1.5rem`, `1.1rem`, `12px`, `1rem` — la escala real tiene más granularidad (`0.375rem`, `0.55rem`–`0.9rem` para calendario/inputs puntuales). No es una escala estrictamente cerrada; para la SPA, tratar como "valores observados", no como sistema de design tokens de radio (no hay `--radius-*` en `colors.css`).

### 3.6 Breakpoints — verificado contra el código real

| Breakpoint | Uso confirmado | Archivos |
|---|---|---|
| `max-width: 991.98px` | `body padding-top`, `.section-secondary`, `.page-shell`, `--navbar-h` (catalog), navbar | `base.css`, `catalog.css`, `navbar.css` |
| `max-width: 575.98px` | ídem + `font-size` root, `--catalog-control-h` | `base.css`, `catalog.css`, `navbar.css` |
| `max-width: 900px` | Location grid 4→2 columnas | `cards.css:20` |
| `max-width: 600px` | Location grid 2→1 columna | `cards.css:28` |

**⚠️ Divergencia verificada respecto a `docs/design-system.md` §8** ("No inventar `@media (max-width: 768px)` o `(min-width: 1234px)` si los existentes ya cubren el caso"): el código **ya tiene** breakpoints fuera de esos 4 documentados, verificados con grep:

| Breakpoint extra | Dónde | 
|---|---|
| `max-width: 1280px` | `navbar.css:1403` |
| `max-width: 767.98px` | `dashboard.css:962` |
| `max-width: 480px` | `dashboard.css:359` |
| `max-width: 360px` | `navbar.css:1529` |
| `min-width: 992px` | `dashboard.css:30` |

Es decir, la regla "solo 4 breakpoints" ya está rota hoy en `navbar.css`/`dashboard.css` (no en las páginas que este fragmento cubrió en detalle, pero sí en archivos hermanos vistos de pasada). Para la SPA, si se migra a CSS-in-JS o Tailwind con breakpoints propios, esto importa: **no asumir que 4 breakpoints cubren todo el layout real** — dashboard/navbar tienen puntos de quiebre propios adicionales que un dev debería revisar en el archivo fuente si porta esas pantallas.

`prefers-reduced-motion: reduce` también actúa como query condicional en varios archivos (`cards.css`, `dashboard.css`, `buttons.css`) — no es un breakpoint de tamaño, pero es la única *media query* de accesibilidad presente y debe preservarse en la SPA (desactiva `transform`/`animation` en las micro-interacciones decorativas).

### 3.7 Grillas — patrón real (no es CSS Grid en todos lados)

**Catálogo de productos:** NO usa `display: grid`. Usa el sistema de grillas de **Bootstrap** directamente en el JSP (`catalog.jsp:35,326`): `<div class="row g-4">` + `<div class="col-12 col-sm-6 col-lg-6 col-xl-4">` por card. Traducido a breakpoints: 1 columna en mobile, 2 en `sm`/`lg` (576px/992px), 3 en `xl` (1200px). El `.product-card-grid` de `cards.css:120-125` (`display:flex; flex-wrap:wrap; gap:1rem`) es una clase legacy que **no está en uso en el catálogo actual** (el catálogo usa el grid de Bootstrap, no esta clase) — verificar antes de portarla si de verdad se necesita en la SPA o es vestigial.

**Location grid (landing):** sí es un patrón custom propio, pero con **flexbox**, no CSS Grid:
```css
.location-card-grid { display: flex; flex-wrap: wrap; gap: 1rem; }
.location-card-grid > * { flex: 1 1 calc(25% - 1rem); max-width: calc(25% - 1rem); }  /* 4 por fila desktop */
/* ≤900px: calc(50% - 1rem) → 2 por fila */
/* ≤600px: 100% → 1 por fila */
```
**Para la SPA:** si se reemplaza por CSS Grid (`grid-template-columns: repeat(auto-fit, minmax(...))`), el resultado visual en los 3 breakpoints (4/2/1 columnas) debe calzar exacto con estos anchos — no es obligatorio preservar el mecanismo flex, sí el resultado.

Otros usos reales de `grid-template-columns` confirmados (fuera del rango estricto de este fragmento, pero relevantes si se toca layout): `calendar.css` (7 columnas para días de semana, 2/4 para meses), `publish.css` (2-3 columnas de campos de form), `admin.css` (varios layouts de 2 columnas `auto 1fr`), `stats.css` (12 columnas para heatmap). Ninguno usa una utility class genérica de grid — cada grilla está definida ad-hoc en su propio archivo de componente.

### 3.8 Sistema de botones — `.btn-custom` (todas las variantes verificadas, `buttons.css` completo, 727 líneas)

Base compartida por todas las variantes:
```css
.btn.btn-custom {
  display: inline-flex; align-items: center; justify-content: center; gap: 0.4rem;
  border: 1px solid transparent; border-radius: 9999px; font-weight: 600; line-height: 1.2;
  white-space: nowrap; text-decoration: none; cursor: pointer;
  transition: background-color .2s, background-image .2s, color .2s, border-color .2s, transform .2s;
  box-shadow: none;
}
.btn.btn-custom:disabled, .btn.btn-custom.disabled { opacity: 0.5; cursor: not-allowed; transform: none; box-shadow: none; }
```
Cada variante define explícitamente sus 5 estados (base, hover/focus/focus-visible/active/show — agrupados en un solo selector, `active` con `transform: scale(0.98)` aparte, y `disabled`) — **ninguna variante depende de un estado implícito de Bootstrap**, todas repisan `box-shadow: none` para anular el focus ring nativo de Bootstrap sin `!important` (confirmado: **cero** usos reales de `!important` en `buttons.css`, ni en ningún archivo del proyecto — los 7 matches de grep para `!important` (`modals.css:508`, `buttons.css:547`, `buttons.css:715`, `expandable-text.css:5`, `inline-replacements.css:1`, `inline-replacements.css:404`, `WEB-INF/views/profile/pickup-spot-setup.jsp:65`) son todos comentarios que *mencionan* la palabra, no declaraciones).

| Variante | Clase | Base | Hover/focus/active | Disabled |
|---|---|---|---|---|
| Primary | `.btn-primary-custom` | `background-image: linear-gradient(90deg, var(--btn-cyan-500), var(--btn-blue-600))`, texto `var(--color-text-on-accent)` | Gradiente `var(--btn-cyan-600) → var(--btn-blue-700)` | Igual al gradiente base (opacity 0.5 lo atenúa) |
| Secondary | `.btn-secondary-custom` | `background-color: var(--btn-cyan-50)`, texto `var(--btn-cyan-900)` | `background-color: var(--btn-cyan-100)` | Igual al base |
| Outline | `.btn-outline-custom` | `background-color: rgba(255,255,255,0.96)` (⚠️ HEX/rgba literal, no token — en dark se pisa por `var(--color-glass-opaque)`, ver bloque theming línea 461), `border: 2px solid var(--btn-cyan-200)` (nota: 2px, no 1px como el resto) | `background-color: var(--btn-cyan-50)`, `border-color: var(--btn-cyan-300)` | Igual al base |
| Danger | `.btn-danger-custom` | `background-color: #dc2626` ⚠️ HEX literal — coincide exacto con `--color-danger` | Hover `#b91c1c` (= `--color-danger-hover`); **luego re-seteado sin scope de tema** a `var(--color-danger)`/`var(--color-danger-hover)` más abajo en el archivo (línea 470+, título "dark mode" pero selector sin `[data-theme]`) — el bloque con token gana por orden de cascada, así que el HEX de la primera declaración es efectivamente dead code | `#dc2626` (mismo patrón) |
| Success | `.btn-success-custom` | `background-color: var(--success-green)` | `var(--success-green-dark)` | Igual al base |
| Danger soft | `.btn-danger-soft-custom` | `var(--danger-soft-bg/text/border)` | `var(--danger-soft-*-dark)` | Igual al base |
| Success soft | `.btn-success-soft-custom` | `var(--success-soft-bg/text/border)` | `var(--success-soft-*-dark)` | Igual al base |
| Cyan soft | `.btn-cyan-soft-custom` | `var(--cyan-soft-bg/text/border)` | `var(--cyan-soft-*-dark)` | Igual al base — **variante muerta, ver §1.7** |

Tamaños (clases independientes, se combinan con la variante):
```css
.btn-sm-custom { padding: 0.5rem 1rem;  font-size: 0.875rem; }
.btn-md-custom { padding: 0.75rem 1.5rem; font-size: 1rem; }      /* default si no se especifica size */
.btn-lg-custom { padding: 1rem 2rem;    font-size: 1.125rem; }
.btn.btn-custom.btn-primary-custom.btn-lg-custom { min-width: 200px; max-width: 100%; }  /* solo primary+lg tiene min-width */
```

**Mapeo real `<paw:button variant="...">` → clase CSS** (verificado en `WEB-INF/tags/button.tag`, no asumido): `secondary`→`btn-secondary-custom`, `outline`→`btn-outline-custom`, `danger`→`btn-danger-custom`, `danger-soft`→`btn-danger-soft-custom`, `success`→`btn-success-custom`, `success-soft`→`btn-success-soft-custom`, **cualquier otro valor (incluido `cyan-soft` o vacío) → `btn-primary-custom`** (es el default del `<c:set>` inicial, no hay rama `otherwise` explícita — un variant mal tipeado silenciosamente cae a primary). Para la SPA: portar exactamente este mapa como el set de variantes de un componente `<Button variant=... size=...>` — 6 variantes reales + default primary, **no 7** (cyan-soft no es alcanzable hoy).

Micro-interacción exclusiva de `.product-detail__actions` (compartir/favoritos/reportar en el detalle de producto): animaciones CSS-only scopeadas a esa clase padre para no filtrarse al `.btn-outline-custom` global (`buttons.css:533-727`) — share = sweep de luz + icono que "se envía", favorito = heartbeat + 2 corazones (`\2665` unicode, sin dependencia de icon-font) que flotan y se desvanecen, reportar = bandera que flamea (`rotate`/`skewX`). Todas respetan `prefers-reduced-motion: reduce` (bloque final del archivo, específicidad doblada `.product-detail__actions.product-detail__actions` para ganar sin `!important`). Es la única zona de animación decorativa permitida por el design system — no replicar el patrón fuera de esa superficie.

---

## Notas de fidelidad para quien porte esto a React

1. **Copiar `colors.css` literal** (con los 2 fixes de §1.6 si se quiere limpiar el duplicado — opcional, no bloqueante) — es el archivo con menos deuda técnica de los leídos.
2. **Decidir explícitamente qué hacer con Manrope** (§2.1) antes de escribir el `<head>` de la SPA — es una decisión de producto, no un detalle técnico menor: cambia la sensación tipográfica completa del sitio.
2. **No portar `.text-h1--hero`** salvo que se arregle su bug de cascada — hoy es dead code inalcanzable con el contrato que promete.
4. **El sistema de botones (`.btn-custom` + 6 variantes + 3 tamaños) es el componente más fiel y completo del CSS actual** — mapea 1:1 a un componente `<Button>` de React con `variant`/`size` como props, sin sorpresas.
5. **Las cards legacy (`.location-card`/`.product-card`) tienen HEX sin token** (`#ffffff` fijo) — al portarlas a componentes React, usar `var(--color-surface)` desde el día uno en vez de replicar el HEX fijo, así queda dark-mode-ready sin el parche posterior que tuvo `.product-card` en el CSS real.
6. **El catálogo usa grid de Bootstrap, no una clase custom** — si la SPA no usa Bootstrap, el breakpoint real a replicar es 1/2/3 columnas en 0/576/1200px (no en los breakpoints "canónicos" 991.98/575.98 del resto del layout).

---

## 4. Catálogo de componentes (custom tags → componentes React)

Fuente verificada: los **54** archivos `.tag` de `webapp/src/main/webapp/WEB-INF/tags/` (todos leídos completos, incluido su JS embebido), cruzados 1:1 contra `docs/design-system.md` §6 (`comm` entre el listado real de archivos y los nombres `` `*.tag` `` mencionados en el texto de esa sección). El doc dice **"Inventario completo (39 tags)"** pero en realidad **enumera 40** nombres distintos en sus bullets (el conteo "39" del encabezado ya está desalineado con su propio contenido — divergencia menor de redacción, ver `divergences_vs_docs`). De los 54 archivos reales, **14 no figuran** en ningún bullet de §6 y están marcados `[NO EN DOC]` abajo (también listados en `divergences_vs_docs`): `admin-report-item`, `admin-reports-list-modal`, `admin-tabs`, `availability-calendar`, `back-link`, `empty-state`, `expandable-text`, `notification-dot`, `page-header`, `review-card`, `selected-pickup-spot`, `share-link-modal`, `stat-card`, `time-wheel`.

Convención de lectura de cada entrada:
- **Props** — cada `<%@ attribute %>`, con tipo, `required`/`default`, y qué controla.
- **Comportamiento** — qué renderiza, variantes/condicionales, JS asociado, tags anidados.
- **Clases CSS raíz** — las clases que React debe reproducir para heredar el CSS existente sin reescritura (ver `docs/design-system.md` §5 para saber en qué archivo vive cada clase).

Nomenclatura React sugerida: `PascalCase` del nombre del tag (`product-card` → `ProductCard`). Cuando dos tags son variantes del mismo concepto (`price` / `rent-total-price`), se sugiere colapsarlos en un único componente con prop de variante — está anotado inline y repetido en `fixlist`.

---

### 4.1 Tipografía y contenido

#### `h1.tag` → `H1`
- Props: `text` (String, opcional — si está vacío, renderiza `<jsp:doBody/>` como children), `color` (String, opcional, mapea a `text-color-{color}`), `variant` (String, opcional, mapea a `text-h1--{variant}` — el único variant real hoy es `hero`, ver `docs/design-system.md` §3), `cssClass` (String, opcional, se concatena).
- Comportamiento: `<h1 class="text text-h1 {variant} {color} {extra}">`. Es el **único** de los 4 headings que soporta fallback a `children`/body cuando `text` está vacío — `h2`/`h3`/`h4` no lo implementan (asimetría real, ver `fixlist`). Texto vía `<c:out>`.
- Clases raíz: `text text-h1`, `text-h1--{variant}`, `text-color-{color}`.

#### `h2.tag` → `H2`
- Props: `text` (String, opcional), `color` (String, opcional), `cssClass` (String, opcional). Sin `variant`, sin fallback a body.
- Comportamiento: `<h2 class="text text-h2 {color} {extra}"><c:out .../></h2>`.
- Clases raíz: `text text-h2`.

#### `h3.tag` → `H3`
- Props: `text`, `color`, `truncate` (Boolean, opcional — agrega `text-h3--truncate`), `cssClass`.
- Comportamiento: igual patrón que `h2` + modificador de truncado (ellipsis CSS).
- Clases raíz: `text text-h3`, `text-h3--truncate`.

#### `h4.tag` → `H4`
- Props: `text`, `color`, `cssClass`. Igual patrón, sin variantes extra.
- Clases raíz: `text text-h4`.

#### `p.tag` → `P`
- Props: `text` (String, opcional), `color` (String, opcional), `variant` (String, opcional, default `"body"` — mapea a `text-{variant}`, p. ej. `subtitle`/`meta`), `cssClass`.
- Comportamiento: `<p class="text text-{variant} {color} {extra}">`. Es el único de los 5 tags tipográficos donde `variant` cambia directamente el nombre de la escala tipográfica (`text-body`/`text-subtitle`/`text-meta`), no solo un modificador.
- Clases raíz: `text text-{variant}`.

---

### 4.2 Inputs / forms

#### `button.tag` → `Button`
- Props: `id` (opcional), `text` (String, **required**, siempre vía `<c:out>`), `variant` (String, opcional — `primary`(default)/`secondary`/`outline`/`danger`/`danger-soft`/`success`/`success-soft`), `size` (opcional — `sm`/`md`(default)/`lg`), `cssClass`, `disabled` (Boolean), `type` (`submit`/`reset`/`button`(default)), `onclick` (String — se inyecta como atributo `onclick` **escapado con `fn:escapeXml`**, no como binding), `href` (String — si está presente renderiza `<a>` en vez de `<button>`), `iconClass` (String, opcional — Bootstrap Icon, antepuesto al texto).
- Comportamiento: variante+tamaño arman 2 clases fijas (`btn-{variant}-custom`, `btn-{size}-custom`) sobre la base `btn btn-custom`. Si `href` está seteado renderiza `<a href=... aria-disabled>` (nunca deshabilita realmente un link); si no, `<button type=... disabled? onclick?>`.
- Clases raíz: `btn btn-custom btn-primary-custom btn-md-custom` (+ variantes), `btn-custom__icon`.
- Nota para React: el `onclick` como string inline (`onclick="${fn:escapeXml(onclick)}"`) es un patrón imperativo-JSP; en React se reemplaza por handler real, no hay equivalente 1:1 — solo importa preservar las clases.

#### `text-input.tag` → `TextInput` **[componente canónico de todo input/textarea/password — ver `docs/views-and-jsp.md`]**
- Props: `id` (**required**), `modelAttribute` (opcional — activa `<spring:nestedPath>`), `path` (**required**), `label` (**required**), `placeholder`, `type` (default `text`), `rows` (Integer, textarea), `textarea` (Boolean), `required` (Boolean — agrega asterisco + texto SR), `disabled`, `readonly`, `cssClass`, `inputCssClass`, `step`/`min` (numéricos), `autocomplete`, `passwordRules` (Boolean — muestra lista de reglas min-length), `matchInput` (String — id del otro campo para validar coincidencia, ej. confirmPassword), `maxlength` (Integer), `charCount` (Boolean, default `true` cuando `maxlength` está seteado — permite suprimir el contador sin perder el `maxlength`).
- Comportamiento: 4 variantes mutuamente excluyentes resueltas por `c:choose` — **textarea** (con o sin contador de caracteres), **password** (con botón mostrar/ocultar + lista de reglas opcional), **con contador de caracteres** (envuelve el input en `.publish-field__char-wrap` con `<span data-char-count>`), **input plano**. El contador y el toggle de password son JS (`data-char-input`, `data-password-toggle`) cargado globalmente, no en el tag.
- Clases raíz: `.publish-field`, `.publish-field__label`, `.publish-field__control` (+ `--error`), `.publish-field__char-wrap` (+ `--inline`), `.publish-field__char-count`, `.publish-field__password`, `.publish-field__password-toggle`, `.publish-field__password-rules`, `.publish-field__error`.
- Nota importante: el `placeholder` **no** se pasa por `fn:escapeXml` — el comentario en el código (línea 39-41) explica que `<form:input>`/`<form:textarea>` ya escapan, y pre-escapar produce doble-encoding (ej. `&#39;` literal en francés). React (JSX) no tiene este problema — el placeholder se pasa crudo como prop string.

#### `dropdown.tag` → `Select` **[componente canónico de todo `<select>` — ver `docs/views-and-jsp.md`]**
- Props: `id` (**required**), `modelAttribute` (opcional), `path` (opcional — requerido salvo modo `optionsMap`), `label` (**required**), `options` (Object — típicamente `List<Enum>`), `placeholder`, `disabled`, `required`, `cssClass`, `selectCssClass`, `msgKeyPrefix` (String — label = `spring:message("${msgKeyPrefix}.${opt.slug}")`), `optionMsgPrefix` (String — variante que usa `${opt}` (`.name()`) en vez de `.slug`, para enums cuyas keys son `report.reason.<NAME>`), `name`/`selected`/`optionsMap` (modo HTML plano sin binding Spring, para selects no ligados a un form).
- Comportamiento: 3 ramas — **`optionsMap`** (plain `<select>`, itera un `Map<value,i18nKey>`), **con `modelAttribute`** (envuelve en `<spring:nestedPath>` + `<form:select>`), **sin `modelAttribute`** (mismo `<form:select>` sin nested path). Dentro de las 2 últimas, otro `c:choose` de 3 ramas resuelve las opciones: `optionMsgPrefix` / `msgKeyPrefix` / `<form:options items>` genérico.
- Clases raíz: `.publish-field`, `.publish-select`, `.publish-select__icon` (chevron), `.publish-field__control` (+ `--error`), `.publish-field__error`.

#### `filter-checkbox.tag` → `FilterCheckbox` — usado en `catalog.jsp` (6 usos)
- Props: `text` (**required**), `name` (**required**), `value` (**required**), `checked` (Boolean), `disabled` (Boolean), `cssClass`.
- Comportamiento: genera `id = name + "-" + value.replace(" ","-")` para conectar `<label for>` con el `<input>`. `value` se escapa con `fn:escapeXml` **pero el `id` generado y el `for` correspondiente NO se escapan** (ver `fixlist` — riesgo latente si `value` llegara a ser input de usuario en vez de un slug de enum controlado).
- Clases raíz: `.form-check`, `.form-check-input`, `.form-check-label` (Bootstrap puro, sin BEM propio).
- **Divergencia de calidad:** el archivo abre con un comentario **HTML literal** `<!-- ... -->` (no `<%-- --%>`) antes del `<%@ tag %>` — ese bloque de documentación en español **se emite tal cual en cada página que use `<paw:filter-checkbox>`** (visible en "ver código fuente"). Ver `fixlist`.

#### `filter-panel.tag` → `FilterPanel`
- Props: `title` (opcional — default `spring:message("filter.panel.title")`), `sticky` (Boolean), `cssClass`. Acepta `body-content="scriptless"` (children reales, no solo texto).
- Comportamiento: `<aside class="card filter-panel surface-card">` con header (ícono SVG inline de 3 líneas + título) y `<div class="filter-panel__body"><jsp:doBody/></div>`. `sticky=true` agrega `filter-panel--sticky`.
- Clases raíz: `.filter-panel` (extiende `.surface-card`, ver design-system §4), `.filter-panel__header`, `.filter-panel__icon`, `.filter-panel__title`, `.filter-panel__body`, `.filter-panel--sticky`.

#### `filter-section.tag` → `FilterSection`
- Props: `title` (**required**), `sectionId` (**required** — arma el id del collapse `filter-section-{sectionId}`), `expanded` (Boolean), `cssClass`. `body-content="scriptless"`.
- Comportamiento: acordeón Bootstrap Collapse — botón toggle con chevron + `<div id="filter-section-{id}" class="collapse{ show}">`.
- Clases raíz: `.filter-section`, `.filter-section__toggle`, `.filter-section__title`, `.filter-section__chevron`, `.filter-section__content`.

#### `search-bar.tag` → `SearchBar`
- Props: `action` (String, opcional — default `/catalog`), `searchValue` (String, opcional). `body-content="scriptless"` — el `jsp:doBody` se renderiza **antes** del input (permite inyectar hidden fields, ej. para preservar filtros — ver `docs/pagination-and-search.md`).
- Comportamiento: `<form method="get" role="search">` con ícono de lupa + `<input type="search" name="search">` + `<paw:button type="submit">`.
- Clases raíz: `.search-bar`, `.search-bar__icon`, `.search-bar__input`.

#### `image-upload.tag` → `ImageUpload`
- Props: `id` (opcional, default `publish-images`), `modelAttribute` (opcional), `path` (**required**), `title` (**required**), `description`, `ctaText`, `hintText`, `accept` (default `image/png,image/jpeg`), `multiple` (Boolean, default effectively `true` — `multiple="${multiple ne false}"`), `ctaNewLine` (Boolean — el CTA va en `<br/>` en vez de espacio inline).
- Comportamiento: `<label data-upload-root>` envolviendo un `<form:input type="file">` invisible + ícono + título/CTA + descripción + hint + resumen (`data-upload-summary`, texto default "ninguna imagen" vía `imageUpload.none`). Usa `<spring:bind>` para detectar error de validación y agregar `--error` al shell.
- Clases raíz: `.publish-field`, `.publish-upload-shell` (+ `--error`), `.publish-upload`, `.publish-upload__icon`, `.publish-upload__title`, `.publish-upload__link`, `.publish-upload__description`, `.publish-upload__hint`, `.publish-upload__summary`.

#### `form-section.tag` → `FormSection`
- Props: `title` (**required**), `description` (opcional), `cssClass`, `bodyClass`. `body-content="scriptless"`.
- Comportamiento: `<section class="publish-section surface-card">` con `<header>` (h3 título + p descripción opcional) + `<div class="publish-section__body"><jsp:doBody/></div>`.
- Clases raíz: `.publish-section` (extiende `.surface-card`), `.publish-section__header`, `.publish-section__title`, `.publish-section__description`, `.publish-section__body`.

#### `product-details-fields.tag` → `ProductDetailsFields`
- Props: `publishForm` (`PublishProductForm`, opcional — usado solo para leer `currency` cuando no es editable y para iterar `specialPrices`), `currencyEditable` (Boolean, opcional).
- Comportamiento: **no es un componente atómico** — es la composición completa de 2 `<paw:form-section>` (Detalles del producto + Precio) para los 3 forms de producto (publish/edit/replicate). Arma: título+descripción (`text-input`), grid de 2 columnas con location (`<form:select>` inline, no usa `dropdown.tag` — inconsistencia, ver `fixlist`) + category/brand/size/gender/condition (todos `dropdown.tag`); sección de precio con `price` numérico + `currency` (dropdown o texto plano si `currencyEditable==false`) + panel de **precios especiales** (lista dinámica de `paw:calendar` + input de monto, con `<template>` HTML clonado por JS usando placeholders `__INDEX__`, ver `docs/views-and-jsp.md` sobre templates clonados) + sección de métodos de pago + sección de pickup spots (catálogo + alta inline con `paw:time-wheel` × 2).
- Clases raíz: no propias — delega en `form-section`, `text-input`, `dropdown`, `calendar`, `time-wheel`, `button`. Clases ad-hoc: `.publish-grid` (+ `--single`/`--two`), `.publish-special-prices*`, `.pickup-spot-option` (mencionado en comentarios, definido en CSS de publish).
- **Para React:** este tag es candidato a **partirse** en sub-formularios (`ProductBasicFields`, `ProductPricingFields`, `SpecialPricesEditor`, `PaymentMethodsFields`, `PickupSpotsFields`) — replicar el monolito de 470 líneas como un solo componente sería un anti-patrón en React.

#### `product-images-section.tag` → `ProductImagesSection`
- Props: `title` (**required**), `description` (**required**), `hintText` (**required**).
- Comportamiento: wrapper delgado — `<paw:form-section>` + `<paw:image-upload path="productImages">` + `<div id="image-preview-grid" class="image-preview-grid is-hidden">` (grid de previews poblado por JS tras seleccionar archivos, no server-rendered).
- Clases raíz: `.image-preview-grid`.

#### `time-wheel.tag` → `TimeWheel` `[NO EN DOC]`
- Props: `wheelId` (**required** — `"from"`|`"to"`, empareja para validar `from < to`), `mode` (opcional, default `selects` — o `"time-input"`), `hasTime` (opcional String/Boolean — si ya hay un valor seteado).
- Comportamiento: **slot-machine de 3 tambores** (hora : minuto, AM/PM) con botones up/down (decorativos, `tabindex="-1"`, la interacción real es drag/scroll vía `assets/js/time-wheel.js` + `css/time-wheel.css`, cargados globalmente). El tag **no** incluye los campos ligados al form — el consumidor los inyecta vía `<jsp:doBody>` (modo `selects`: 3 `<form:select>` con `data-wheel-field`; modo `time-input`: 1 `<form:input type="time">` con `data-wheel-time-input`).
- Clases raíz: `.profile-time-wheel`, `.profile-tw-drum` (+ `--period`), `.profile-tw-drum__face`, `.profile-tw-drum__strip`, `.profile-tw-drum__val`, `.profile-tw-drum__ghost`, `.profile-time-wheel__separator`.
- Usado en: `profile/index.jsp` (horario disponibilidad, modo `selects`) y `product-details-fields.tag` (horario de pickup spot inline, modo `time-input`).

---

### 4.3 Cards

#### `location-card.tag` → `LocationCard`
- Props: `name` (**required**), `imageUrl` (**required**), `href` (**required**), `productCount` (Integer, opcional — **prop muerta**, ver abajo), `cssClass`.
- Comportamiento: imagen 4:3 + título + footer con `<paw:button variant="primary" size="sm">`. El bloque que consumiría `productCount` (subtítulo "N productos disponibles") está **enteramente comentado** (`<%-- --%>`) en el archivo — la prop se declara y tipa pero nunca se renderiza. Usado 1 vez, en `landing/landing.jsp` (grid de locations de la home) — `productCount` nunca se pasa desde el caller tampoco, consistente con estar muerta en ambos lados.
- Clases raíz: `.location-card`, `.location-card__image-wrapper`, `.location-card__image`, `.location-card__body`, `.location-card__title`, `.location-card__footer`, `.location-card__cta`.

#### `product-card.tag` → `ProductCard`
- Props: `publication` (`Product`, **required**), `price` (Object, **required** — objeto con `.amount`/`.currency`), `rentTotal` (Object, opcional — cuando está presente reemplaza el precio por día por un total con período, usado en catálogo con filtro de fechas), `rentDays` (Long, opcional), `rentRangePill` (String, opcional — chip "12/07 - 15/07" cuando el catálogo trae un filtro de fechas activo), `dateFrom`/`dateTo` (String, opcional — se re-inyectan como query params al link de detalle para prefijar el calendario), `editUrl` (String, opcional — presencia activa el **modo owner**: overlay de edición + toggle de status + dropdown de acciones), `isFavorite` (Boolean), `noFavorite` (Boolean — oculta el corazón por completo, ej. en "mis publicaciones"), `stale` (Boolean — badge "30+ días sin reservas").
- Comportamiento: el tag más complejo de "display" del proyecto. Carrusel de imágenes inline (botones prev/next con JS propio, `data-pc-id`), badge de condición (color por `condition.name()` lowercased+dasherized), botón de favorito (3 estados: form interactivo si sos el viewer no-owner, badge estático de solo-lectura si sos el owner viendo tu propio favorito de otro — caso edge, u oculto si `noFavorite`), badge de stale, rating con estrellas (`publication.rating`/`ratingCount`, `@Formula` — ver `docs/design-system` reviews), subtítulo categoría+marca, badges de talle/género, footer con location + precio (`price` o `rentTotal`, mutuamente excluyentes). En **modo owner** (`editUrl` presente) agrega: 2 `<form>` ocultos (toggle status, delete) + fila con toggle switch de Activo/Pausado (o label bloqueado si `UNDER_REVIEW`/`PAUSED_NO_PICKUP_SPOT`, o spacer si `DELETED`) + dropdown de 3 puntos (ver/stats/disponibilidad/moderación/replicar/eliminar).
- Clases raíz: `.product-card`, `.product-card__image-wrapper`, `.product-card__image` (+ `--active`), `.product-card__arrow` (+ `--prev`/`--next`), `.product-card__condition--{slug}`, `.product-card__favorite-btn` (+ `.is-active`), `.product-card__favorite-badge`, `.product-card__stale-scrim`/`__stale-badge`, `.product-card__body`, `.product-card__rating*`, `.product-card__subtitle`, `.product-card__badges`, `.product-card__footer`, `.product-card__location*`, `.product-card-status-row`, `.product-card-status-toggle`, `.pc-dropdown-menu`.
- **Bug latente para React (y ya latente en JSP):** el script IIFE se guarda con `if (window.__pcNavInit) return;` — **el mismo nombre de flag** que usa `rent-card.tag`, pero cada uno define una función global distinta (`window.pcNavFromButton` vs `window.pcNav`). Si ambos tags aparecieran en la misma página, el segundo en cargar perdería su inicialización. Hoy no coexisten en ninguna vista (verificado), pero es una trampa de nomenclatura a no replicar en React (cada componente su propio hook/efecto, sin variables globales compartidas).

#### `review-card.tag` → `ReviewCard` `[NO EN DOC]`
- Props: `review` (Object, **required** — DTO/entidad con `reviewer.{name,surname}`, `createdAt`, `rating`, `comment`, `imageIds`, `reply`, `replyCreatedAt`), `cssClass`.
- Comportamiento: header (nombre+apellido del reviewer, fecha formateada vía `pawfn:fmtDate`, rating numérico + 5 estrellas llenas/vacías), comentario opcional, grid de fotos opcional (`data-review-photos`, cada foto es un `<button>` con `data-photo-src`/`data-photo-index` — abre un lightbox vía JS no incluido en el tag), respuesta del provider opcional (icono reply + texto + fecha).
- Clases raíz: `.review-card`, `.review-card__header`, `.review-card__meta`, `.review-card__author`, `.review-card__date`, `.review-card__rating*`, `.review-star` (+ `--filled`/`--empty`), `.review-card__comment`, `.review-card__photos`, `.review-card__photo-btn`, `.review-card__photo`, `.review-card__reply*`.

#### `stat-card.tag` → `StatCard` `[NO EN DOC]`
- Props: `label` (**required**), `value` (**required**), `icon` (opcional, Bootstrap Icon class), `hint` (opcional — texto chico bajo el valor), `explanation` (opcional — si está presente, la card entera se vuelve focusable con tooltip Bootstrap `data-bs-toggle="tooltip"`), `numeric` (opcional Boolean — formatea `value` con `<fmt:formatNumber type="number">`).
- Comportamiento: dos ramas casi idénticas (`c:choose` sobre `explanation`) que solo difieren en agregar `tabindex="0" data-bs-toggle="tooltip" title="..."` a la card raíz — **duplicación de markup evitable** con un solo bloque + atributos condicionales (ver `fixlist`).
- Clases raíz: `.stat-card`, `.stat-card__icon`, `.stat-card__value` (compone `text text-h3`), `.stat-card__label` (compone `text text-meta`), `.stat-card__hint`.

---

### 4.4 Badges / chips / atributos

#### `product-badge.tag` → `ProductBadge`
- Props: `text` (**required**), `cssClass`, `iconClass` (opcional).
- Comportamiento: `<span class="badge product-badge">` con ícono opcional + texto. Usado para talle/género en `product-card`.
- Clases raíz: `.badge.product-badge`, `.product-badge__icon`.

#### `notification-dot.tag` → `NotificationDot` `[NO EN DOC]`
- Props: `show` (Boolean, opcional — si es falsy **no renderiza nada**, ni siquiera un `<span>` vacío), `ariaLabel` (**required**), `variant` (opcional — `"inline"` (6px, para ítems de menú), `"tab"` (para `admin-tabs`), default = `"corner"` (8px, posicionado absoluto — requiere que el padre tenga `position: relative`).
- Comportamiento: punto rojo de notificación puro CSS, sin JS.
- Clases raíz: `.notification-dot` (+ `--inline`/`--tab`/`--corner`).

#### `product-attribute.tag` → `ProductAttribute`
- Props: `label` (**required**), `value` (**required**), `icon` (String, opcional — carácter/emoji plano, default `"+"`), `iconClass` (opcional — Bootstrap Icon, **tiene prioridad sobre `icon`** si ambos están seteados), `cssClass`.
- Comportamiento: chip de 2 líneas (ícono + label arriba, value abajo) usado para brand/size/category/gender en el detalle y en el pickup spot seleccionado.
- Clases raíz: `.product-attribute`, `.product-attribute__icon`, `.product-attribute__text`, `.product-attribute__label`, `.product-attribute__value`.

#### `product-attributes-grid.tag` → `ProductAttributesGrid`
- Props: `brand` (opcional), `size` (opcional), `category` (**required**), `gender` (**required**), `cssClass`.
- Comportamiento: grid `row g-2` de 2 columnas que compone 2-4 `<paw:product-attribute>` (brand y size solo si no vacíos; category y gender siempre). Usado 1 vez como tag real, en `products/detail.jsp:354`. **Pero** `rent/manage.jsp` reimplementa el mismo patrón visual **3 veces** con markup manual (`<div class="row g-2 product-attributes-grid mb-3">...`, líneas 923/952/1014) en vez de invocar `<paw:product-attributes-grid>` — mismo nombre de clase CSS, misma intención, sin reusar el componente (ver `fixlist`).
- Clases raíz: `.product-attributes-grid` (Bootstrap `row g-2` + esta clase).

#### `product-attribute-total.tag` → `PriceSummary` (o `ProductAttributeTotal`)
- Props: `label` (**required**), `pricePerDay` (String, opcional — si está ausente, oculta las 2 filas de detalle y muestra solo el total), `totalDays` (String, **required**), `totalPrice` (String, **required**), `iconClass` (default `bi-currency-dollar`), `cssClass`, `currencySymbol` (default `$`), `perDayLabel`/`totalDaysLabel` (defaults vía `spring:message`), `containerId`/`pricePerDayId`/`totalDaysId`/`totalPriceId` (Strings opcionales — ids de los `<span>` internos, para que JS externo (`updateModalPriceSummary` en `modal.tag`) actualice los valores sin re-renderizar).
- Comportamiento: resumen de precio con filas "por día" / "días totales" (condicionales a `pricePerDay`) + divisor + fila total con ícono. **Es un componente controlado por JS externo** — el modal de reserva lo usa como "shell" y lo puebla vía `document.getElementById(id).textContent = ...` tras un `fetch` a `/products/{id}/quote`. En React esto se resuelve con estado y props, no ids.
- Clases raíz: `.product-attribute-total`, `.product-attribute-total__row` (+ `--total`), `.product-attribute-total__label`/`__value`, `.product-attribute-total__meta-label`/`__meta-value`, `.product-attribute-total__divider`.

#### `price.tag` → `Price`
- Props: `amount` (Object, **required**), `currencySymbol` (default `$`), `period` (String, opcional — default `spring:message("price.period.perDay")`), `cssClass`, `title` (String, opcional — atributo `title` del `<span>` raíz, para tooltips nativos con el monto completo cuando el layout trunca).
- Comportamiento: `<span class="price"><span class="price__main">{symbol}{amount}</span><span class="price__period">{period}</span></span>`.
- Clases raíz: `.price`, `.price__main`, `.price__period`.
- **Duplicación con `rent-total-price.tag`** (ver 4.9) — mismo markup exacto, la única diferencia es que `rent-total-price` fija el label a `spring:message("rentTotal.label")` en vez de aceptar `period` como prop. Candidato fuerte a colapsar en un único componente `Price` con `variant="perDay"|"rentTotal"` (ver `fixlist`).

---

### 4.5 Imágenes

#### `image-carousel.tag` → `ImageCarousel`
- Props: `images` (`List<Long>`, **required** — ids de imagen, no bytes), `noLightbox` (Boolean, opcional — si es `true`, la imagen principal es un link (`data-href`) en vez de abrir lightbox), `href` (String, opcional — destino cuando `noLightbox=true`).
- Comportamiento: imagen principal grande + flechas prev/next (solo si `images.size() > 1`) + `<t:image-gallery>` (thumbnails) + lightbox overlay full-screen (omitido si `noLightbox`). Todo el estado (índice activo) vive en variables JS globales (`carouselIndex`, `carouselImages`) inicializadas inline en un `<script>` por instancia — **no soporta múltiples carruseles en la misma página** (los ids `carousel-main-img`/`carousel-lightbox` son fijos, no parametrizados). En React esto se resuelve trivialmente con estado por instancia.
- Clases raíz: `.image-carousel`, `.image-carousel__main`, `.image-carousel__main-img--clickable`, `.image-carousel__arrow` (+ `--prev`/`--next`), `.lightbox-overlay` (+ `--visible`), `.lightbox__close`, `.lightbox__arrow`, `.lightbox__img`.

#### `image-gallery.tag` → `ImageGallery`
- Props: `images` (`List<Long>`, **required**).
- Comportamiento: fila de thumbnails, cada uno `onclick="showImage(imageId)"` — depende de que `showImage` esté definida en el scope (la define `image-carousel.tag`; **este tag no es standalone**, solo tiene sentido anidado dentro de `image-carousel`). `alt` resuelto vía `spring:message("imageGallery.thumb.alt", arguments=status.count)` (posición 1-based, i18n).
- Clases raíz: `.image-gallery`, `.image-gallery__thumb`.

---

### 4.6 Calendario

#### `calendar.tag` → `DateRangePicker` (o `Calendar`)
- Props: `id` (**required**), `label`/`placeholder` (opcionales, defaults i18n), `startName`/`endName` (opcionales, default `startDate`/`endDate` — nombres de los hidden inputs que bindean al form), `min`/`max` (String ISO, opcional), `startValue`/`endValue` (String ISO, opcional — valores iniciales), `cssClass`, `blockedRanges` (String JSON, opcional — rangos no seleccionables), `rentedRangesJson` (String JSON, opcional — overlay visual, no bloquea salvo `rentedBlocksSelection`), `defaultPrice`/`specialPricesJson`/`currencySymbol` (opcionales — activan precios por día dentro de cada celda), `allowPast`/`allowFuture` (Boolean, default `allowFuture=true` salvo explícito `false`)/`allowSameDay` (Boolean), `genericBlocked` (Boolean — oculta si el bloqueo es por pausa o por reserva, muestra un único overlay neutro "bloqueado" para no filtrar información a un visitante no-owner), `rentedBlocksSelection` (Boolean — para el calendario de pausas del owner: no se puede pausar sobre una fecha ya reservada), `labelClass` (opcional), `filterModes` (Boolean — activa el **modo filtro de catálogo**: 4 sub-modos exacto/desde/hasta/rango en vez de un rango simple, con resumen de texto vía `data-filter-summary`).
- Comportamiento: **el componente más complejo del proyecto** (~500 líneas de JS embebido + HTML). Input de solo lectura que abre un popover flotante (reposicionado con `position:fixed` + listener de scroll — portal manual, no `React Portal`) con: opcionalmente la barra de 4 modos de filtro, header año + navegación, 2 meses lado a lado (grid de 7×N), leyenda (bloqueado genérico, o reservado+pausado si `!genericBlocked`), botón limpiar, status ARIA live. Selección de rango con preview on-hover antes del segundo click. Los precios por día se inyectan por celda (`CS.appendPriceSpan`) cuando hay `defaultPrice`.
- Clases raíz: `.calendar-picker` (+ `--single-month`, `--with-prices`, `--modal`, `--open`), `.calendar-picker__control`, `.calendar-picker__popover` (+ `--floating`), `.calendar-picker__header`, `.calendar-picker__year`, `.calendar-picker__months`, `.calendar-picker__month-panel`, `.calendar-picker__grid`, `.calendar-picker__day` (+ `--selected`/`--in-range`/`--in-range-preview`/`--range-start`/`--range-end`/`--range-single`/`--today`/`--hover-end`/`--empty`), `.calendar-picker__legend`, `.calendar-picker__legend-swatch` (+ `--blocked`/`--rented`/`--pause`), `.calendar-picker__footer`, `.calendar-picker__clear`, `.calendar-picker__status`, `.calendar-filter*` (modo filtro).
- **Para React:** este tag debería partirse en al menos 2 componentes (`DateRangePicker` puro + `DateFilterModeBar` opcional) más un hook compartido de lógica de rango (`CS`/`CalendarShared`, hoy un objeto global en `assets/js/calendar-shared.js`, no leído en este fragment pero referenciado — confirmar su contenido en la spec de transferencia JSP→React).

#### `availability-calendar.tag` → `AvailabilityCalendar` `[NO EN DOC]`
- Props: `id` (**required**), `rentedRangesJson`/`pausedRangesJson` (String JSON, opcional — modo **solo-lectura**, overlay de disponibilidad del owner), `startName`/`endName`/`blockedRangesJson`/`defaultPrice`/`specialPricesJson`/`currencySymbol`/`minDate`/`startValue`/`endValue` (opcional — la **presencia de `startName`** activa el **modo interactivo** de reserva, mutuamente excluyente con el modo solo-lectura), `cssClass`.
- Comportamiento: variante de un solo mes de `calendar.tag` con dos modos completamente distintos en el mismo archivo — **solo-lectura** (grid con overlay reservado/pausado, leyenda de 3 estados, celdas `<div>` no clickeables) vs **interactivo** (celdas `<button>`, selección de rango con preview, sin leyenda). Comparte el objeto `CalendarShared` (`CS`) con `calendar.tag` pero es una clase JS separada (`AvailCalendar`) — hoy hay **dos implementaciones de calendario de un solo mes con lógica de rango casi duplicada** entre `calendar.tag` (popover, N meses) y `availability-calendar.tag` (inline, 1 mes, 2 modos). Candidato a unificar bajo un único componente React parametrizable por `months={1|2}` + `mode={readonly|interactive}` (ver `fixlist`).
- Clases raíz: `.avail-calendar` (+ `--with-prices` heredado del picker), `.avail-calendar__header`, `.avail-calendar__month-label`, `.avail-calendar__weekdays`, `.avail-calendar__grid`, `.avail-calendar__day-cell`, `.avail-calendar__day--rented`/`--paused`/`--range-start`/`--range-end`/`--past`, `.avail-calendar__legend`, `.avail-calendar__swatch--available`/`--rented`/`--paused`.
- Usado en: `products/availability.jsp` (modo solo-lectura, vista de disponibilidad del provider).

---

### 4.7 Chrome / layout

#### `navbar.tag` → `Navbar`
- Sin props declaradas — lee `loggedUser` y `navbarCounters` de **request scope** (puestos ahí por `@ControllerAdvice`/interceptor, no explícito en este archivo). En React esto se resuelve con contexto de auth + un hook de contadores, no con atributos de tag.
- Comportamiento: logo+marca, 3 links activos por comparación de URI (home/catalog/publish — clase `.active` calculada con `c:if` sobre `pageContext.request.requestURI`, **no** `<sec:authorize url>` — la detección de "activo" es puramente de URL, distinta del control de acceso), `<t:lang-toggle>`, `<t:theme-toggle>`, y (si `loggedUser` no es null) dropdown de perfil con avatar (imagen o ícono placeholder), notificaciones (`<t:notification-dot>` en 5 puntos: general + profile/listings/rentals/requests/admin), y form de logout (`POST /logout`, manejado por Spring Security — no hay controller). Si no hay `loggedUser`: botón "Iniciar sesión". El bloque admin está gateado con `<sec:authorize access="hasRole('ADMIN')">`.
- Clases raíz: `.navbar` (Bootstrap) + `.navbar-container`, `.navbar-brand`, `.navbar-logo`, `.navbar-title`/`.navbar-subtitle`, `.navbar-profile*`, `.navbar-profile-menu*`, `.icon-with-dot`.

#### `auth-navbar.tag` → `AuthNavbar`
- Sin props. Navbar minimalista para pantallas de auth (login/register/reset) — solo logo+marca + lang-toggle + theme-toggle, sin links de navegación ni perfil (porque el usuario no está logueado en esas pantallas).
- Clases raíz: comparte `.navbar`, `.navbar-container`, `.navbar-brand`, `.navbar-logo`, `.navbar-text/-title/-subtitle` con `navbar.tag` — es un subconjunto de markup, buen candidato a que `Navbar` en React acepte una prop `variant="auth"` en vez de existir como componente separado (ver `fixlist`).

#### `footer.tag` → `Footer`
- Sin props. Todo el contenido es estático + i18n (`spring:message`), 3 columnas de links (Explorar / Mi cuenta / Reservas) + marca + copyright (vía `<paw:p>`). También renderiza `<div id="rts-toast-container">` — el **contenedor global de toasts** vive físicamente dentro de `Footer` (acoplamiento raro: cualquier vista sin footer se queda sin contenedor de toasts — confirmar si alguna vista omite el footer antes de replicar 1:1 en React; probablemente mover el contenedor de toasts a un layout root, no a `Footer`).
- Clases raíz: `.footer-wrapper`, `.footer-divider-row`, `.footer-logo-circle`, `.footer-logo-img`, `.footer-brand-title`, `.footer-brand-underline`, `.footer-tagline`, `.footer-section-heading`, `.footer-link` (+ `-item`, `-item--last`), `.footer-copy`.

#### `lang-toggle.tag` → `LangToggle`
- Sin props. Lista de idiomas **hardcodeada inline** (`es:Español,en:English,fr:Français` — comentario advierte "agregar acá + banderas + `messages_xx.properties`" al sumar locale). Lee cookie `lang` client-side (no server), arma dropdown con banderas emoji + código + nombre nativo, navega con `?lang={code}` + `window.location.replace` tras 380ms (deja correr la animación de "picked").
- Clases raíz: `.lang-toggle` (+ `--open`), `.lang-toggle__trigger`, `.lang-toggle__track`, `.lang-toggle__label`, `.lang-menu`, `.lang-menu__item` (+ `--active`/`--picked`), `.lang-menu__flag`/`__code`/`__native`/`__check`.

#### `theme-toggle.tag` → `ThemeToggle`
- Sin props. Switch puramente decorativo — todo el estado (`data-theme` en `<html>`, persistencia `localStorage` key `rts-theme`) lo maneja JS externo cargado en `head.jsp` (no incluido en este tag). El tag solo pone el markup: track con partículas de nieve (light) + estrellas (dark) + thumb con sol/luna.
- Clases raíz: `.theme-toggle`, `.theme-toggle__track`, `.theme-toggle__snow`/`__flake`, `.theme-toggle__stars`/`__star`, `.theme-toggle__thumb`, `.theme-toggle__icon` (+ `--light`/`--dark`).

#### `back-link.tag` → `BackLink` `[NO EN DOC]`
- Props: `text` (**required**), `href` (**required**), `id` (opcional), `cssClass`.
- Comportamiento: `<a>` con ícono flecha-izquierda + texto, clases de botón outline reutilizadas (`btn btn-custom btn-outline-custom btn-sm-custom`).
- Clases raíz: `.back-link` (+ las de `btn-outline-custom`).

#### `page-header.tag` → `PageHeader` `[NO EN DOC]`
- Props: `title` (**required**), `titleCssClass` (default `publish-hero__title mb-2`), `subtitle` (opcional), `subtitleCssClass` (default `page-header__subtitle`), `countText` (opcional — string ya formateado, ej. "5 productos encontrados", ver `docs/views-and-jsp.md` pluralización `choice`), `backHref`/`backText` (opcional, par — si `backHref` está presente renderiza `<paw:back-link>` **antes** del header), `cssClass`. `body-content` scriptless — el body se renderiza como **slot de acción alineado a la derecha** en la fila del título (ej. un botón "+ Publicar").
- Comportamiento: back-link opcional + `<header>` con fila título+acción, subtítulo opcional, línea de conteo opcional.
- Clases raíz: `.page-header`, `.page-header__title-row`, `.page-header__subtitle`, `.page-header__count`.

#### `pagination.tag` → `Pagination`
- Props: `currentPage` (Integer, **required**), `totalPages` (Integer, **required**), `baseUrl` (String, **required** — la query string `page=N` se concatena con `?` o `&` según si `baseUrl` ya trae `?`).
- Comportamiento: no renderiza nada si `totalPages <= 1`. Ventana deslizante: si `totalPages <= 7` muestra todas; si no, muestra 1 … [ventana de 3 centrada en `currentPage`, clamped a `[2, totalPages-1]`] … totalPages, con elipsis condicionales. Flechas prev/next deshabilitadas en los extremos.
- Clases raíz: `.app-pagination` + Bootstrap `.pagination`/`.page-item`/`.page-link` (+ `.disabled`, `.active`).
- Nota: es **puramente de renderizado de links** — no hay JS, cada página es una navegación server-side completa. En una SPA React esto se reemplaza por routing client-side, pero la lógica de ventana deslizante (ver `docs/pagination-and-search.md` — clamp vive en el DAO, la vista solo pinta) se puede portar 1:1 como función pura.

#### `empty-state.tag` → `EmptyState` `[NO EN DOC]`
- Props: `icon` (**required**, Bootstrap Icon class), `title` (**required**), `description` (opcional), `ctaText`/`ctaHref` (opcional, par — el CTA solo se renderiza si **ambos** están presentes), `compact` (Boolean — padding reducido para usar dentro de paneles densos como tablas admin; en modo compacto el título es un `<h2>` plano sin la clase `text-h2` para que el CSS compacto controle el tamaño libremente).
- Comportamiento: ícono en badge circular + título (`<paw:h2>` o `<h2>` plano según `compact`) + descripción opcional (`<paw:p>`) + CTA opcional (`<paw:button variant="primary" size="lg">`).
- Clases raíz: `.empty-state` (+ `--compact`), `.empty-state__icon`, `.empty-state__title`, `.empty-state__desc`.

#### `expandable-text.tag` → `ExpandableText` `[NO EN DOC]`
- Props: `text` (**required** — texto crudo de usuario, siempre vía `<c:out>`), `id` (**required** — conecta `aria-controls`), `lines` (String, opcional — `"3"` o `"5"`(default), mapea a una clase de clamp predefinida, no a un valor arbitrario de CSS), `cssClass`.
- Comportamiento: bloque con `white-space: pre-wrap` (preserva saltos de línea del autor) clampeado a N líneas vía CSS (`-webkit-line-clamp`), + botón toggle "ver más/ver menos" cuyo label alterna vía CSS (`.expandable-text__more-label`/`__less-label`, controlado por una clase en el JS global `expandable-text.js`, no incluido en el tag). El JS también **oculta el botón toggle por completo** cuando el texto no alcanza a desbordar el clamp — evita un control inútil en textos cortos.
- Clases raíz: `.expandable-text`, `.expandable-text__content` (+ `--clamp-3`/`--clamp-5`), `.expandable-text__toggle`, `.expandable-text__more-label`/`__less-label`, `.expandable-text__chevron`.
- Usado en: comentarios de reportes (admin) y contexto de reportes — texto potencialmente largo de usuario.

---

### 4.8 Modales

#### `modal.tag` → `ReservationModal`
- Props: `productTitle` (**required**), `productId` (Long, **required**), `blockedDates` (String JSON, opcional), `priceAmount` (String, opcional), `currencySymbol` (opcional), `defaultPrice`/`specialPricesJson` (opcional — precios por día en el calendario embebido), `pickupSpots` (`List<PickupSpot>`, opcional).
- Comportamiento: el modal de **crear reserva** desde el detalle de producto. Bootstrap modal real (no custom) con `form:form modelAttribute="rentForm"` → `POST /products/{id}/rent`. Contiene: link al producto, `<paw:calendar>` embebido (`genericBlocked=true` — no revela si una fecha está ocupada por pausa o por otra reserva a un usuario no-owner), selección de pickup spot (auto-seleccionado y oculto si hay 1 solo spot; radio group nativo si hay varios — mismo patrón visual `.modal-pickup-spot` que las tiles del form de publish), y un resumen de precio (`<paw:product-attribute-total>`) que se **puebla vía `fetch('/products/{id}/quote')`** al cambiar las fechas (nunca calcula el precio client-side — el comentario en el código es explícito: "which price applies is business logic, never computed client-side"). Sincroniza sus fechas con el calendario de la página en el evento `show.bs.modal` (para que el modal herede lo que el usuario ya eligió en el detalle). Validación client-side solo verifica que haya fechas antes de permitir submit (el resto lo valida el server).
- Clases raíz: Bootstrap `.modal`/`.modal-dialog`/`.modal-content`/`.modal-header`/`.modal-body`/`.modal-footer` + `.reservation-modal__subtitle`, `.reservation-modal__product-link`, `.modal-pickup-spots`, `.modal-pickup-spot` (+ `--single`/`--radio`), `.modal-pickup-spot__indicator`/`__body`/`__desc`/`__pin`/`__schedule`.
- **Para React:** el endpoint `GET /products/{id}/quote` ya es la fuente de verdad del precio — la SPA debe llamarlo igual (no reintroducir cálculo de precio en el cliente). Ver contrato en `01-backend-rest-api.md`/`00-decisiones-y-convenciones.md`.

#### `confirm-modal.tag` → `ConfirmModal`
- Props: `modalId` (**required**), `title`/`confirmText`/`cancelText` (opcionales, defaults i18n `confirm.title.default`/`confirm.btn.default`/`confirm.cancel.default`).
- Comportamiento: shell genérico de confirmación (ícono + título + `<p id="{id}-body">` **vacío** — el texto del cuerpo se inyecta por JS al abrir, no por prop del tag, porque el mismo modal se reutiliza para distintos mensajes de confirmación dinámicos) + botones cancelar/confirmar (el botón confirmar tiene `id="{id}-confirm-btn"` para que JS externo le asigne el handler de submit correcto según la acción disparadora).
- Clases raíz: comparte casi 1:1 con `feedback-modal` — `.feedback-modal__icon` (+ `-bg` variante con id dinámico), `.feedback-modal__icon-glyph`, `.feedback-modal__title`, `.feedback-modal__body`.
- Usado 7 veces en `rent-action-panel.tag` (una instancia por acción: iniciar devolución, confirmar devolución, responder solicitud, cancelar, aceptar pago, cancelar pago, marcar pagado externamente) — todas comparten el mismo componente, parametrizadas solo por `modalId` y pobladas por JS.

#### `feedback-modal.tag` → `FeedbackModal`
- Props: `modalId` (**required**), `iconClass` (**required**), `iconTone` (opcional, default `success` — o `danger`), `title`/`body`/`ctaText` (**required** los 3 — a diferencia de `confirm-modal`, acá el contenido SÍ se resuelve server-side, no por JS), `staticBackdrop` (Boolean — si es `true`, oculta la X de cerrar y agrega `data-bs-backdrop="static" data-bs-keyboard="false"`, para modales de resultado que el usuario debe reconocer explícitamente).
- Comportamiento: modal de **un solo botón** (informativo, no de confirmación) — ícono coloreado por tono, título, cuerpo, CTA único que cierra el modal.
- Clases raíz: `.feedback-modal__icon` (+ `--danger`/`--success` — nombres de clase compartidos con `confirm-modal`), `.feedback-modal__icon-glyph` (+ `--danger`), `.feedback-modal__title`, `.feedback-modal__body` (+ `--gap`).
- **Para React:** `confirm-modal`, `feedback-modal` y el "result modal" inline dentro de `rent-action-panel.tag` (líneas 724-780, no es un tag separado — es markup ad-hoc con la misma estructura) son la **misma familia visual** con 3 variantes de footer (2 botones / 1 botón / 1 botón + backdrop estático). Candidato fuerte a un único componente `Modal` con slots de icon/title/body/footer (ver `fixlist`).

#### `share-link-modal.tag` → `ShareLinkModal` `[NO EN DOC]`
- Props: `modalId` (**required**), `shareUrl` (**required**).
- Comportamiento: modal de compartir — input readonly con la URL + botón copiar (debe usar el helper `window.pawCopyToClipboard`, ver `docs/views-and-jsp.md` — el JS que wire-ea el botón no está en este archivo) + 2 pills de red social (WhatsApp/Facebook, `href="#"` poblado por JS con la URL codificada).
- Clases raíz: `.share-modal__icon` (compone `.feedback-modal__icon--success`), `.share-modal__url-group`, `.share-modal__url-input`, `.share-modal__copy-btn`, `.share-modal__social-label`, `.share-modal__social-row`, `.share-modal__social-pill` (+ `--whatsapp`/`--facebook`).

---

### 4.9 Rent-specific

#### `rent-action-panel.tag` → `RentActionPanel` — el componente de estado más grande del proyecto (~780 líneas)
- Props: `rentId` (Long, **required**), `isProvider` (Boolean, **required**), `rentStatus` (String, **required** — el `.name()` del enum `RentStatus`), `paymentImageId` (Long, opcional), `paymentMethod` (String, opcional — método efectivamente usado en `PAYMENT_PENDING`+), `rentPaymentPreference` (String, opcional — snapshot `CASH`/`BANK_TRANSFER`/`BOTH` ofrecido al crear la reserva, determina si el renter elige método en `APPROVED`), `renterEmail`/`providerEmail` (**required**/opcional), `responded` (String, opcional — `"accepted"`/`"rejected"`, dispara el modal de resultado tras un POST /respond), `providerCbu` (String, opcional), `selectedPickupSpot` (`PickupSpot`, opcional), `canReview` (Boolean, opcional), `returnDueDate` (String, opcional), `canInitiateReturn` (Boolean, opcional).
- Comportamiento: **matriz completa de estado** `isProvider × rentStatus` (12 valores de `RentStatus` × 2 roles ⇒ ~20 ramas renderizadas con `c:choose`/`c:when`). Vista **provider**: PENDING (aceptar/rechazar + info + hint irreversible), APPROVED (status-card esperando pago + spot + cancelar), REJECTED (terminal), PAYMENT_PENDING (visor de comprobante — imagen o notificación de cash, con fallback a `<embed>` de PDF inyectado dinámicamente por JS para evitar el bug de Chrome con `display:none`), RETURN_PENDING (confirmar recepción), resto = fallback legacy. Vista **renter**: PENDING (cancelar), APPROVED (elegir método si `BOTH`, o ir directo a upload/cash si un solo método — sub-bloques TRANSFER con upload de comprobante y CASH con "declarar pagado externamente"), REJECTED, PAYMENT_PENDING (esperando confirmación), PAYMENT_ACCEPTED (fecha de devolución + iniciar devolución), RETURN_PENDING (esperando confirmación del provider), terminales (con botón de reseña si `canReview`). Cierra con: 5 `<form>` ocultos (uno por acción POST), 7 `<paw:confirm-modal>` (una por acción destructiva/irreversible) + el modal de resultado inline post-accept/reject.
- Clases raíz: no propias — compone `.status-card` (+ `--approved`/`--rejected`), `.manage-action__info`/`__hint`, `.payment-proof-frame`, `.payment-image-preview`, `.payment-proof-pdf-embed*`, `.renter-email-chip*`, y delega en `selected-pickup-spot`, `button`, `image-upload`, `confirm-modal`.
- **Para React:** este tag es el ejemplo canónico de "state machine renderizada con if/else" que en React se modela mejor como un **mapa `(role, status) → Componente`** o una máquina de estados explícita (XState u objeto de configuración), no como un único componente de 780 líneas con anidamiento profundo de `c:choose`.

#### `rent-card.tag` → `RentCard`
- Props: `rentData` (`RentData` DTO, **required**), `role` (String, **required** — `"provider"`|`"renter"`), `reviewableRentIds` (`Set`, opcional — usado solo para `role="renter"`, determina el CTA "dejar reseña").
- Comportamiento: variante de `product-card` especializada para el dashboard de reservas — misma estructura visual (`.product-card`) pero con: banner superior condicional (confirmed-upcoming/completado/expirado/rechazado-cancelado, cada uno con ícono+variante+texto i18n por combinación `status.slug`+`role`), período de la reserva + otra parte (rentedBy/owner según rol), precio total (`rent-total-price`, no `price`), y **acción por celda de la matriz** `role × status` (más chica que `rent-action-panel` — son botones inline, no páginas completas): provider-PENDING (aceptar/rechazar inline vía 2 forms), provider-PAYMENT_PENDING/RETURN_PENDING (link a detalle), provider-APPROVED (info tooltip), renter-APPROVED (link a detalle para pagar), renter-PENDING/PAYMENT_PENDING (info tooltip), renter-`canReview` (CTA reseña). El kebab de "volver a reservar" solo aparece si `role="renter"` y el rent es terminal.
- Clases raíz: reusa `.product-card` casi entero + `.rent-card-host` (wrapper que separa la card del kebab por el `overflow:hidden` de la card), `.rent-card__banner` (+ `--info`/`--success`/`--warning`/`--danger`), `.rent-card__media-link`, `.rent-card__title-link`, `.rent-card__stretched-link`, `.rent-card__total-row`, `.rent-card__action` (+ `-pair`), `.rent-card__info` (+ `-text`/`-icon`), `.rent-card-host__kebab`.
- Comparte el bug de nombre de flag global con `product-card.tag` (`window.__pcNavInit`) — ver 4.3.

#### `rent-status-badge.tag` → `RentStatusBadge`
- Props: `status` (`RentStatus` enum, **required**).
- Comportamiento: mapeo 1:1 exhaustivo de los **12** valores de `RentStatus` a `{modifier, i18nKey, icon}` vía `c:choose` (PENDING/APPROVED/PAYMENT_PENDING/PAYMENT_ACCEPTED/PAYMENT_CANCELLED/PAYMENT_ACCEPTANCE_EXPIRED/REJECTED/CANCELLED/EXPIRED/RETURN_PENDING/RETURNED/RETURN_LATE). El `c:choose` no tiene rama `otherwise` — un valor de enum nuevo cae en los defaults declarados antes del `choose` (`pending`/`bi-hourglass-split`), lo cual **oculta silenciosamente** un estado no mapeado en vez de fallar — anotar para React: usar un `Record<RentStatus, {...}>` exhaustivo tipado (TypeScript fuerza a cubrir los 12 casos, evitando este silent-fallback).
- Clases raíz: `.rent-status-badge-anchor`, `.badge.rent-badge`, `.rent-badge--{modifier}` (12 variantes).

#### `rent-tabs.tag` → `RentTabs`
- Props: `tabs` (`List`, **required** — objetos con `.slug`), `tabCounts` (`Map`, **required** — slug→count), `selectedTab` (String, **required**), `i18nPrefix` (String, **required** — namespace de las labels `dashboard.{i18nPrefix}.tab.{slug}`), `baseHref` (String, **required**).
- Comportamiento: envuelve `<paw:filter-panel sticky>` con una lista de tabs (link con `?filter={slug}`, badge de contador con estilo "vacío" si count=0). JS solo agrega una clase de loading al contenedor de resultados al hacer click (para feedback visual mientras navega, no es SPA-routing).
- Clases raíz: `.paw-tab-list`, `.paw-tab` (+ `--active`), `.paw-tab__label`, `.paw-tab__badge` (+ `--empty`).
- Usado en dashboards de reservas (renter/provider) — ver `docs/pagination-and-search.md` para la regla de "cambiar de tab resetea la página".

#### `rent-total-price.tag` → `RentTotalPrice` — ver duplicación con `price.tag` en 4.4
- Props: `amount` (Object, **required**), `currencySymbol` (default `$`), `cssClass`.
- Comportamiento: idéntico a `price.tag` salvo que el label es fijo (`spring:message("rentTotal.label")`, ej. "total") en vez de aceptar `period` como prop, y no acepta `title`.
- Clases raíz: idénticas a `price` (`.price`, `.price__main`, `.price__period`).

#### `selected-pickup-spot.tag` → `SelectedPickupSpot` `[NO EN DOC]`
- Props: `selectedPickupSpot` (`PickupSpot`, opcional — si es `null`/vacío, no renderiza nada).
- Comportamiento: snapshot de solo lectura del spot elegido por el renter al crear la reserva — reusa `.product-attribute` para mostrar descripción + horario (vía `spring:message("product.pickupSpots.schedule", from, to)`). Compartido entre las vistas provider y renter de `rent-action-panel` para que ambas partes vean exactamente el mismo dato.
- Clases raíz: `.product-pickup-spots`, `.product-pickup-spots__label`/__list`, `.product-pickup-spot` (compone `.product-attribute`), `.product-pickup-spot__schedule`.

---

### 4.10 Admin-specific

#### `admin-report-item.tag` → `AdminReportItem` `[NO EN DOC]`
- Props: `report` (`Report`, **required**), `showProduct` (Boolean, opcional), `coverImageByProductId` (`Map`, opcional — evita N+1 pasando un mapa precomputado en vez de que el tag pida la imagen por id), `profilePictureByUserId` (`Map`, opcional, mismo patrón).
- Comportamiento: **fuente única** de cómo se renderiza "un reporte en una lista", reusada en 2+ superficies admin (dashboard `reports-by-product`, modal de reportes repetidos). Header (#id + badge de status coloreado + fecha vía `pawfn:fmtDateTime`), body definition-list (producto opcional con imagen/placeholder, reportante con avatar/placeholder + email, motivo vía `reason-chip` coloreado por tipo, comentario opcional), footer con CTA "ver detalle".
- Clases raíz: `.admin-report-item`, `.admin-report-item__head/__id/__date`, `.admin-report-badge--{pending|resolved|rejected}`, `.admin-report-item__meta`, `.admin-report-item__meta-row`, `.admin-report-item__media-cell`, `.admin-report-item__cover` (+ `--placeholder`), `.admin-report-item__avatar` (+ `--placeholder`), `.admin-report-item__reporter-email`, `.reason-chip` (+ `--inappropriate`/`--fraudulent`/`--misleading`/`--prohibited`/`--spam`/`--other`), `.reason-chip__dot`, `.admin-report-item__comment`, `.admin-report-item__actions`.

#### `admin-reports-list-modal.tag` → `AdminReportsListModal` `[NO EN DOC]`
- Props: `modalId`/`title` (**required**), `subtitle` (opcional), `reports` (`List`, **required**), `showProductColumn` (Boolean, opcional), `headerCoverImageId`/`headerAvatarId` (Long, opcional — mutuamente excluyentes, imagen de cabecera del modal), `coverImageByProductId`/`profilePictureByUserId` (`Map`, opcional, pasados directo a cada `admin-report-item`).
- Comportamiento: modal Bootstrap grande/scrollable que envuelve una `<ul class="admin-report-item-list">` de `<paw:admin-report-item>`, con estado vacío propio si `reports` está vacío. Usado para "reportes repetidos de este producto" y "reportes repetidos de este usuario".
- Clases raíz: `.admin-reports-modal`, `__header`, `__cover`, `__avatar`, `__heading`, `__title`, `__subtitle`, `__body`, `__empty`, `.admin-report-item-list`.

#### `admin-tabs.tag` → `AdminTabs` `[NO EN DOC]`
- Props: `active` (String, **required** — uno de `users`|`products`|`reports`|`actions`|`locations`).
- Comportamiento: 5 links fijos con ícono + label i18n + `<t:notification-dot variant="tab">` en reports/locations (contadores de pendientes, de `navbarCounters` en request scope). El activo se resuelve por comparación de string con la prop `active` (pasada explícitamente por cada JSP admin), **no** por URL actual como hace `navbar.tag` — inconsistencia de patrón entre los dos "tabs activos por URL" del proyecto (ver `fixlist`).
- Clases raíz: `.admin-tabs`, `.admin-tabs__link` (+ `--active`), `.icon-with-dot`.

---

### 4.11 Misc

`expandable-text.tag` es el único tag que no encaja limpio en las categorías anteriores por ser un patrón de presentación de texto (no tipografía pura, no card, no chrome) — documentado en **4.7** junto a los demás bloques de layout de contenido por cercanía funcional (ambos son "bloques de contenido reusables" en vistas admin/detalle). No hay tags adicionales sin categorizar.

---

### 4.12 Tabla resumen

Conteo de usos = ocurrencias de `<paw:{tag}` **+** `<t:{tag}` en `webapp/src/main/webapp/WEB-INF/views/` (uso en páginas) y separadamente en `WEB-INF/tags/` (uso anidado dentro de otro tag) — grep exhaustivo `grep -rEo "<(paw|t):{tag}\b"`, ambos prefijos cuentan porque cada JSP importa el taglib con el prefijo que prefiere (`t:` es el alias más común dentro de otros `.tag`, `paw:` el más común en vistas).

<div style="overflow-x:auto">

| Tag | Componente React | Categoría | Usos en views/ | Usos anidados en tags/ |
|---|---|---|---|---|
| `admin-report-item.tag` | `AdminReportItem` | Admin | 2 | 1 |
| `admin-reports-list-modal.tag` | `AdminReportsListModal` | Admin | 2 | 0 |
| `admin-tabs.tag` | `AdminTabs` | Admin | 8 | 0 |
| `auth-navbar.tag` | `AuthNavbar` | Chrome | 9 | 0 |
| `availability-calendar.tag` | `AvailabilityCalendar` | Calendario | 1 | 0 |
| `back-link.tag` | `BackLink` | Chrome | 1 | 2 |
| `button.tag` | `Button` | Inputs | 50 | 24 |
| `calendar.tag` | `DateRangePicker` | Calendario | 5 | 4 |
| `confirm-modal.tag` | `ConfirmModal` | Modales | 12 | 7 |
| `dropdown.tag` | `Select` | Inputs | 4 | 5 |
| `empty-state.tag` | `EmptyState` | Chrome | 22 | 1 |
| `expandable-text.tag` | `ExpandableText` | Misc | 3 | 2 |
| `feedback-modal.tag` | `FeedbackModal` | Modales | 5 | 0 |
| `filter-checkbox.tag` | `FilterCheckbox` | Inputs | 6 | 0 |
| `filter-panel.tag` | `FilterPanel` | Inputs | 1 | 1 |
| `filter-section.tag` | `FilterSection` | Inputs | 7 | 0 |
| `footer.tag` | `Footer` | Chrome | 28 | 0 |
| `form-section.tag` | `FormSection` | Inputs | 7 | 5 |
| `h1.tag` | `H1` | Tipografía | 16 | 1 |
| `h2.tag` | `H2` | Tipografía | 24 | 1 |
| `h3.tag` | `H3` | Tipografía | 3 | 0 |
| `h4.tag` | `H4` | Tipografía | 5 | 0 |
| `image-carousel.tag` | `ImageCarousel` | Imágenes | 1 | 0 |
| `image-gallery.tag` | `ImageGallery` | Imágenes | 0 | 2 |
| `image-upload.tag` | `ImageUpload` | Inputs | 3 | 2 |
| `lang-toggle.tag` | `LangToggle` | Chrome | 0 | 2 |
| `location-card.tag` | `LocationCard` | Cards | 1 | 0 |
| `modal.tag` | `ReservationModal` | Modales | 1 | 0 |
| `navbar.tag` | `Navbar` | Chrome | 28 | 0 |
| `notification-dot.tag` | `NotificationDot` | Badges | 0 | 8 |
| `p.tag` | `P` | Tipografía | 25 | 2 |
| `page-header.tag` | `PageHeader` | Chrome | 19 | 1 |
| `pagination.tag` | `Pagination` | Chrome | 14 | 0 |
| `price.tag` | `Price` | Badges | 1 | 2 |
| `product-attribute-total.tag` | `PriceSummary` | Badges | 2 | 1 |
| `product-attribute.tag` | `ProductAttribute` | Badges | 7 | 5 |
| `product-attributes-grid.tag` | `ProductAttributesGrid` | Badges | 1 | 0 |
| `product-badge.tag` | `ProductBadge` | Badges | 1 | 2 |
| `product-card.tag` | `ProductCard` | Cards | 9 | 0 |
| `product-details-fields.tag` | `ProductDetailsFields` | Inputs | 3 | 0 |
| `product-images-section.tag` | `ProductImagesSection` | Inputs | 3 | 0 |
| `rent-action-panel.tag` | `RentActionPanel` | Rent | 5 | 0 |
| `rent-card.tag` | `RentCard` | Rent | 2 | 0 |
| `rent-status-badge.tag` | `RentStatusBadge` | Rent | 1 | 0 |
| `rent-tabs.tag` | `RentTabs` | Rent | 1 | 0 |
| `rent-total-price.tag` | `RentTotalPrice` | Rent | 0 | 1 |
| `review-card.tag` | `ReviewCard` | Cards | 2 | 0 |
| `search-bar.tag` | `SearchBar` | Inputs | 2 | 0 |
| `selected-pickup-spot.tag` | `SelectedPickupSpot` | Rent | 0 | 9 |
| `share-link-modal.tag` | `ShareLinkModal` | Modales | 1 | 0 |
| `stat-card.tag` | `StatCard` | Cards | 10 | 0 |
| `text-input.tag` | `TextInput` | Inputs | 25 | 3 |
| `theme-toggle.tag` | `ThemeToggle` | Chrome | 0 | 2 |
| `time-wheel.tag` | `TimeWheel` | Inputs | 6 | 5 |

</div>

**Tags con 0 usos en `views/` (solo anidados, todos subcomponentes internos legítimos, no basura):** `image-gallery` (2, siempre dentro de `image-carousel`), `lang-toggle`/`theme-toggle` (2 c/u, siempre dentro de `navbar`/`auth-navbar`), `notification-dot` (8, dentro de `navbar`/`admin-tabs`), `rent-total-price` (1, dentro de `rent-card`), `selected-pickup-spot` (9, dentro de `rent-action-panel`). **Ningún tag de los 54 tiene 0 usos totales** (ni en `views/` ni en `tags/`) — no hay componentes completamente muertos en el inventario; `location-card.tag` sí tiene una prop parcialmente muerta (`productCount`, ver arriba y `fixlist`).


---

## 5. Patrones JS y UX del front actual (y su traducción React)

> Fuente verificada: los 21 archivos existentes bajo `webapp/src/main/webapp/assets/js/` — en
> realidad son **14** archivos `.js` (no 21; corrección al enunciado de esta pieza) — más el bloque de
> scripts inline de `WEB-INF/views/layout/head.jsp`. Todo archivo fue leído completo; ningún dato de
> esta sección es inferido. Los 14 archivos:
> `admin-filters.js`, `calendar-shared.js`, `char-counter.js`, `clipboard-copy.js`, `edit-images.js`,
> `expandable-text.js`, `price-conflict-modal.js`, `profile-deactivate.js`, `publish-form.js`,
> `rent-manage.js`, `review-form.js`, `review-photos.js`, `time-wheel.js`, `upload-handler.js` y el
> mismo `upload-handler.js` reusado por `publish-form.js`/`review-form.js` (no hay 21avo archivo:
> `time-wheel.css`/`expandable-text.css` etc. son CSS, no JS — quedaron fuera del conteo).

Ninguno de los 14 usa un framework ni build step: son IIFEs vanilla ES5-ish (`'use strict'`,
`document.querySelectorAll`, `addEventListener`), pensados para cargar por `<script>` plano desde
`head.jsp` o al final de una vista concreta. La SPA reemplaza **todo** este layer — no hay que portar
código, sino el **comportamiento observable** que describe cada subsección.

### 5.1 Inventario archivo por archivo

| Archivo | Qué hace | Cómo se engancha (selectors/IDs/data-*) | Vistas que lo cargan | Traducción React |
|---|---|---|---|---|
| **`calendar-shared.js`** | `window.CalendarShared`: utilidades **puras** (sin DOM propio) para parseo ISO, comparación de rangos, y **lookup de precio por día** (`priceForDate` — NO decide qué precio aplica, solo busca el segmento ya resuelto por el server entre `specialPrices` pre-calculadas). Usado por `calendar.tag` y `availability-calendar` inline scripts (no leídos en esta pieza; consumen `window.CalendarShared`). | Cargado global y **sync** (no `defer`) en `head.jsp` línea 56, antes que cualquier inline script de tag dependa de él. Los tags leen `data-default-price`, `data-special-prices` (JSON), `data-currency-symbol` en el `<div>` del calendario. | Todas las que rendericen `<paw:calendar>` (publish, edit, replicate, detail) | Un módulo `dateUtils.ts` (`date-fns` para parse/format/compare) + un componente `<Calendar>` que recibe `specialPrices: PriceSegment[]` y `defaultPrice: number` como **props ya resueltas por el backend** (mismo contrato: el front nunca decide qué precio gana, solo busca el segmento que cubre la fecha) |
| **`time-wheel.js`** | Slot-machine de hora/minuto/AM-PM (`[data-time-wheel]`). Dos modos de binding: `"selects"` (perfil: escribe 3 `<select>` ocultos) o `"time-input"` (producto: un `<input type="time">` oculto, 24h). Drag vertical (`pointerdown/move/up`, `DRAG_PX=18`) + botones ↑/↓ + wheel-pairing `from`/`to` que se auto-restringen (`from < to`) vía `data-time-wheel-group`. Modo inline-edit (perfil): snapshot al abrir edición, restore al cancelar. | `[data-time-wheel]`, `data-wheel-mode`, `data-wheel-id="from"/"to"`, `data-time-wheel-group`, `data-wheel-field="hour"/"minute"/"period"`, `data-inline-form` + `.is-editing`. Expone `window.PawTimeWheel.init()` público para re-inicializar wheels clonados dinámicamente (filas de pickup spot agregadas por JS) | `profile/index.jsp` (disponibilidad horaria), publish/edit/replicate (horario por pickup spot) | Un componente `<TimeWheel>` controlado: estado `{h, m, p}` en React state, `onChange` emite `HH:mm` (24h) al form padre. El drag-to-step se reimplementa con `onPointerDown/Move/Up` de React; el pairing `from<to` se resuelve como validación cruzada entre dos instancias hermanas (mismo patrón que hoy: cada wheel consulta el estado del otro antes de aceptar un step) |
| **`upload-handler.js`** | `window.UploadHandler.init(opts)` — motor genérico de subida de imágenes: previsualización en grid, drag-to-reorder, botón eliminar, badge "Portada" en el primer archivo, bloqueo por tamaño (`maxSizeMb`) y cantidad (`maxFiles`), reconstrucción del `input.files` real vía `DataTransfer` (`syncInput`) para que el multipart POST lleve el orden correcto. Bloquea el submit (capture-phase) si algún archivo excede el tamaño. | `opts.inputId` (`<input type="file">`), `opts.previewGridId`, `[data-upload-root]`, `[data-upload-summary]`, `[data-upload-hint]`, `[data-size-error]` dentro de `.publish-field` | Consumido por `publish-form.js` (`product-images`) y `review-form.js` (`review-images`) — no se carga solo | Un hook `useFileUpload({ maxFiles, maxSizeMb })` que mantiene `File[]` en estado, valida tamaño/cantidad client-side (mismo umbral que hoy, ver `docs/forms-and-validation.md` "File upload — two layers de tamaño"), reordena con `@dnd-kit` o drag nativo, y serializa a `FormData` en el submit. El servidor sigue siendo la fuente de verdad (`@ValidProductImages`/`@ValidReviewImages`) — el front solo evita un roundtrip fallido |
| **`edit-images.js`** | Especialización de la galería de **imágenes ya existentes** en el form de edición (`edit-image-gallery`): reordena/elimina IDs de imagen (no `File`s), reconstruye `existingImageOrder[i]` como hidden inputs (`existing-image-inputs`) para el submit. Duplica ~80% del drag-and-drop de `upload-handler.js` pero opera sobre `imageId` en vez de `File` | `#edit-image-gallery`, `#existing-image-inputs`, `data-image-ids` (JSON), `data-images-base-url`. Lee `window.__publishFormConfig.i18n` (mismo config global que `publish-form.js`) | `edit/editProduct.jsp` | En React, **unificar** con el hook de `upload-handler.js`: un único `useImageList` que maneja una unión discriminada `{kind:'existing', id} | {kind:'new', file}` en un solo array ordenable, eliminando la duplicación hoy presente entre "imágenes nuevas" (File) y "imágenes existentes" (id) — ver fix-list 5.4-a |
| **`publish-form.js`** | Orquesta el form de publicar/editar/replicar: (1) inicializa `UploadHandler` con config server-inyectada (`window.__publishFormConfig`: `maxFiles`, `maxMb`, `categoryGroupMap`, `sizeGroupMap`, `sizelessGroups`, i18n); (2) limpia mensajes de error al tocar un campo (`initFieldErrorClearing`); (3) reconstruye dinámicamente las `<option>` de `size` según la `category` elegida (`initCategorySizeSync` — el criterio "qué grupos no llevan talle" viaja del server como `sizelessGroups`, **no** está hardcodeado en JS); (4) intercepta `input[type=number]` `invalid`/`wheel` (evita que el scroll del mouse cambie el precio sin querer); (5) guard de doble-submit | `.publish-form`, `#product-images`, `#image-preview-grid`, `#category`/`#size`, `.publish-field`, `window.__publishFormConfig` (blob JSON server-side, ver `PublicationFormOptionsHelper`) | `publish/publishProduct.jsp`, `edit/editProduct.jsp`, `replicate/replicateProduct.jsp` | Un formulario React con **estado local del form** (React Hook Form o estado controlado simple) reemplaza los 5 sub-comportamientos: (1) el upload va al hook de arriba; (2) los errores por campo vienen del `ErrorDto` del backend, no hace falta "limpiar" nada manualmente — React re-renderiza; (3) el mapa categoría→talles se pide una vez a `GET /form-options` (o se embebe en el bundle) y se deriva con `useMemo`; (4) `<input type="number">` con `onWheel={e => e.currentTarget.blur()}`; (5) el double-submit guard es gratis con un estado `isSubmitting` que deshabilita el botón |
| **`price-conflict-modal.js`** | Antes de enviar el form de publish/edit, escanea `#special-prices-list` buscando precios especiales cuyo monto sea **igual** (`Math.abs(diff) < 0.001`) al nuevo precio default. Si hay coincidencias, **cancela el submit**, pinta un modal Bootstrap con la lista de conflictos (fecha formateada con `Intl.DateTimeFormat`, monto con `Intl.NumberFormat`, ambos localizados por `document.documentElement.lang`) y, si el usuario confirma, **elimina esas cards del DOM**, reindexa los `name` (`specialPrices[N]`) y recién ahí hace `form.submit()` | `.publish-form`, `#price`, `#price-conflict-modal` (+ Bootstrap `bootstrap.Modal`), `#special-prices-list .publish-special-prices__card`, `<template>` `#price-conflict-row-template` | `publish/publishProduct.jsp`, `edit/editProduct.jsp` (dondequiera que exista `#special-prices-list`) | Este es lógica de **confirmación de UX**, no lógica de negocio (el server sigue siendo quien decide qué precio prevalece — ver `docs/domain-and-layering.md` y el comentario explícito en `calendar-shared.js` línea 114-119). Portar a un modal de confirmación controlado en React: `useMemo` detecta conflictos client-side con el mismo epsilon (`0.001`), un `<PriceConflictModal open={hasConflicts}>` los lista con `Intl.DateTimeFormat`/`Intl.NumberFormat` (locale = `i18next.language`, no `document.documentElement.lang`), y `onConfirm` filtra el array de precios especiales en estado antes de disparar el submit real |
| **`profile-deactivate.js`** | Modal de confirmación de **desactivación de cuenta**: reusa un modal genérico (`confirm-modal.tag`) pero lo repinta a mano con clase/ícono "danger" (`modal-icon-bg--danger`, `bi-person-x`) y texto tomado de un nodo oculto (`#deactivate-confirm-body-text`). Al confirmar, deshabilita el botón y hace `form.submit()` nativo | `#deactivate-account-confirm-modal`, `[data-deactivate-trigger]`, `#deactivate-account-form` | `profile/index.jsp` | Un `<ConfirmModal variant="danger" icon="person-x">` reutilizable (mismo componente que cualquier otra confirmación destructiva — eliminar producto, pausar, etc.) que en `onConfirm` llama al endpoint REST (`DELETE`/`PATCH` de cuenta) y maneja el `isSubmitting` en vez de un `form.submit()` clásico |
| **`review-form.js`** | Form de reseña: (1) inicializa `UploadHandler` para `review-images` (config vía `#review-upload-config` JSON embebido, no un global — inconsistencia con `publish-form.js`, ver fix-list 5.4-b); (2) rating interactivo de estrellas: hover/focus muestra un "readout" (`¡Excelente!`, etc.) y clase `is-rating-N`, click fija `is-set` + animación `is-sparkle` recién en la estrella elegida; (3) guard de doble-submit con `capture:true` para interceptar antes que cualquier otro listener | `.review-card-form`, `#review-upload-config`, `[data-rating-feedback]`, `.review-input-stars__label[data-rating]`, `.review-input-stars__radio`, `[data-submit]` | Formularios de envío de reseña (rent detail / review submission) | `<StarRating>` controlado (value/onChange) con estado de hover separado del valor confirmado (`hoverValue` vs `value`, igual que hoy separa "preview" de "is-set"); el upload va al hook común; el guard de doble submit es el `isSubmitting` de siempre |
| **`review-photos.js`** | Lightbox standalone (sin dependencias) para fotos de reseña: construye el overlay una sola vez (`buildOverlay`, lazy), navega con flechas/teclado (`ArrowLeft/Right`, `Escape`), cierra clickeando el fondo. Se activa por delegación de eventos sobre `.review-card__photo-btn` dentro de `[data-review-photos]` | `[data-review-photos]`, `.review-card__photo-btn[data-photo-src][data-photo-index]`, `#review-lightbox-*-label` (i18n) | Cualquier vista que liste reseñas con fotos (`detail.jsp`, `manage.jsp` de rents) | `<Lightbox photos={string[]} index onClose onNavigate>` — puede ser una librería (`yet-another-react-lightbox`) o un componente propio; mismo contrato de teclado (Escape/flechas) y de click-fuera-para-cerrar |
| **`expandable-text.js`** | Wire de `<paw:expandable-text>`: mide si el contenido clampeado **realmente** desborda (`scrollHeight - clientHeight > 1`, con 1px de tolerancia) y si no, **oculta el botón "ver más"** en vez de mostrarlo sin efecto. Toggle de clase `--expanded` + `aria-expanded` sincronizado | `[data-expandable-text]`, `.expandable-text__content`, `.expandable-text__toggle`, flag de idempotencia `dataset.expandableTextReady` | Usado en `report-detail.jsp`, `admin-report-item`, textos largos de reportes/reseñas | `<ExpandableText>`: mide overflow con un `ref` + `useLayoutEffect` (mismo chequeo `scrollHeight > clientHeight`) para decidir si renderiza el botón "ver más" — sin esa medición se cae en el anti-patrón "the toggle siempre visible aunque el texto no desborde" |
| **`char-counter.js`** | Contador de caracteres para `[data-char-wrap]` (inputs/textareas con `maxlength`): actualiza el número mostrado en cada `input`, y togglea clases `is-near-limit` (≥85%), `is-at-limit` (100%), `is-empty`. Wired automáticamente por `text-input.tag` cuando el atributo `maxlength` está presente (ver `docs/design-system.md` §6) | `[data-char-wrap]`, `[data-char-input]`, `[data-char-current]`, `[data-char-max]` | Cualquier `<paw:text-input textarea maxlength=...>` | `<CharCounter max={n}>` derivado de `value.length` vía prop — trivial en React (estado controlado ya conoce el largo), sin necesidad de querySelectors ni flags de idempotencia manuales |
| **`clipboard-copy.js`** | **Único punto de copy-to-clipboard de toda la app** (`window.pawCopyToClipboard(text, onCopied)`). Deliberadamente HTTP-safe: intenta `navigator.clipboard.writeText` **solo si** `window.isSecureContext`, y si no (el deploy de cátedra es HTTP puro), cae a un fallback legacy con un `<textarea>` oculto + `document.execCommand('copy')`. Detalle no obvio: el `<textarea>` de fallback se agrega **dentro del modal Bootstrap abierto** (`document.querySelector('.modal.show')`) si existe, no en `<body>` — un modal atrapa el foco (`focus trap`) y un textarea fuera de él pierde la selección al instante | Definido global, sin binding propio; cada consumidor (`rent-manage.js`, `rent-action-panel.tag`, `share-link-modal.tag`) llama a `window.pawCopyToClipboard(...)` | Cargado global y **no-defer** en `head.jsp` (para estar listo ante scripts inline de página) | Ver §5.2.6 — este es el patrón transversal más importante a preservar **exactamente**, no solo su intención |
| **`admin-filters.js`** | `window.initAdminFilters(opts)`: wiring genérico de "chips" de filtro removibles en paneles admin — click en `[data-clear-filter]` limpia el campo correspondiente (mapa `clearMap`) o, para la key reservada `"date"`, limpia el calendario (`ci.setDates(null, null)` si existe instancia, si no vacía los hidden `fromDate`/`toDate` a mano); marca visualmente el form como "pending" (banner + clase) cuando cualquier filtro cambia, para indicar "aplicar para ver efecto" | `.admin-filters`, `[data-clear-filter]`, `[data-filter-chip]`, `opts.pendingId`, `opts.clearMap`, `opts.watchInputs` | `admin/products.jsp`, `admin/users.jsp`, `admin/reports*.jsp` (cualquier panel con `.admin-filters`) | Estado de filtros en React derivado de la URL (`useSearchParams`), un array de "chips activos" calculado a partir de esos params, y un `dirty` flag (`pending`) cuando el usuario cambió algo que aún no se aplicó — ningún DOM query manual |
| **`rent-manage.js`** | 251 líneas — tercero en tamaño tras `time-wheel.js` (386) y `upload-handler.js` (261). Cubre 4 comportamientos independientes en la vista de gestión de una reserva: (1) **visor de comprobante de pago** — intenta `<img>`, si falla (`error` event, indicador `naturalWidth===0`) inyecta un `<iframe>` de PDF on-demand con zoom manual vía fragment `#zoom=N` + cache-buster `?_v=N` (Chrome no re-renderiza el visor si solo cambia el fragment) y `location.replace` (no `location.href`, para no ensuciar el historial); (2) **lightbox de comprobante-imagen** (`window.openPaymentLightbox/closePaymentLightbox`, con `Escape` global); (3) **copy-to-clipboard click-en-cualquier-parte** de filas `.is-copyable[data-copy-text]` (CBU, emails) — vía `window.pawCopyToClipboard`, con soporte de teclado (Enter/Space) y `tabindex`/`role="button"` auto-asignados; (4) **reparenting de modales a `<body>`** para evitar que un stacking-context ancestro los tape, tooltips Bootstrap en los nodos del progress-bar, y **tabs de panel** (`showPanel`) sincronizados con los "steps" de la barra de progreso | `[data-payment-proof-frame]`, `[data-payment-proof-img/pdf]`, `[data-zoom-dir]`, `#payment-proof-lightbox`, `.is-copyable[data-copy-text]`, `.rent-detail .modal`, `.rent-progress__node[data-bs-toggle=tooltip]`, `.rent-detail__panel[data-panel]`, `.rent-progress__step--selectable[data-panel-target]` | `WEB-INF/views/rents/manage.jsp` (vista de gestión de una reserva) | Descomponer en 4 piezas React independientes: (1) `<PaymentProofViewer src>` que intenta `<img onError>` y cae a un `<iframe>` con controles de zoom propios (mismo truco de query-param cache-buster si se sigue embebiendo el PDF nativo de Chrome, o reemplazar por `react-pdf` si se quiere zoom real sin depender del visor del browser); (2) el lightbox se unifica con el de `review-photos.js` (mismo componente, evita duplicar dos lightboxes distintos — ver fix-list 5.4-c); (3) copy vía el mismo hook de clipboard (§5.2.6); (4) tabs con estado React simple (`activePanel` en `useState`), sin togglear clases a mano |

### 5.2 Patrones UX transversales — contrato que la SPA DEBE reproducir

#### 5.2.1 Estado en la URL (filtros + búsqueda + orden + paginación)

Verificado en `catalog/catalog.jsp` (única vista con las tres facetas simultáneas) y las reglas de
`docs/pagination-and-search.md`:

- **Todo vive en query params**, nunca en estado JS puro: `search`, `location`, `category`, `gender`,
  `condition`, `currency`, `size.<categorySlug>`, `minPrice.<currencySlug>`/`maxPrice.<currencySlug>`,
  `dateFrom`, `dateTo`, `minRating`, `orderBy`, `direction`, `page`. Recargar la página reproduce
  exactamente la misma vista — no hay estado que solo exista en memoria del cliente.
- **Regla de reset de página** (`docs/pagination-and-search.md` "State rules"): cambiar un filtro o la
  búsqueda **resetea `page` a 1** y preserva el resto. Evidencia: el form de filtros de `catalog.jsp`
  emite un `<input type="hidden" name="page" value="1" />` explícito (línea 290) junto con un hidden
  input por cada filtro activo (location/category/gender/condition/currency/price/size/minRating/
  orderBy/direction/dateFrom/dateTo — líneas 251-289), de forma que **solo** el campo tocado por el
  usuario cambia y todo lo demás viaja igual. Cambiar de página (click en `<paw:pagination>`) en cambio
  preserva absolutamente todo — el link se arma con `<c:url>` + `<c:param>` por cada filtro activo
  (`catalog.jsp` líneas 347-385) y solo agrega/pisa `page=N`.
- **Encoding correcto:** el finding histórico del corrector (`docs/correcciones-cohorte.md` §2.1,
  `CatalogController.buildFilterQueryString` armando query strings a mano con `StringBuilder` sin
  `URLEncoder.encode`) **ya no existe en el controller** (verificado: `CatalogController.java` no tiene
  ningún método `buildFilterQueryString`). La construcción del link de paginación vive **en la vista**
  vía `<c:url>`/`<c:param>`, que encodea automáticamente. **Traducción React:** usar
  `URLSearchParams`/`useSearchParams` (React Router) para leer y escribir el estado — nunca
  concatenar un query string a mano. Cualquier cambio de filtro debe hacer `params.set('page', '1')`
  antes de aplicar el resto de los cambios; cualquier click de paginación debe conservar el resto de
  `params` intacto y solo tocar `page`.
- Search y filtros son, en el JSP actual, **forms GET separados** (cada uno con hidden inputs que
  preservan el estado de los otros dos). En React esto colapsa naturalmente a **un solo estado
  derivado de `useSearchParams`**, con setters que aplican el reset de página según cuál campo cambió
  — no hace falta replicar "3 forms" en React, pero sí replicar las 4 reglas de la tabla "State rules"
  de `docs/pagination-and-search.md` (cambia filtro → page=1; cambia búsqueda → page=1; cambia page →
  nada más cambia; refresh → misma vista).
- Otra paginación con el mismo contrato existe en vistas admin (`admin-filters.js` + `.admin-filters`)
  — mismo principio, distinto namespace de params por vista (evita colisión si una página tiene más de
  una lista paginada, ver `docs/pagination-and-search.md` "Multiple paginations on one page").

#### 5.2.2 Modales — superficies confirmadas (Bootstrap `.modal`)

Grep sobre `WEB-INF/views/` + `WEB-INF/tags/` confirma modal Bootstrap (`bootstrap.Modal`, `.modal fade`
o `data-bs-toggle="modal"`) en: `confirm-modal.tag`, `feedback-modal.tag`, `modal.tag`,
`share-link-modal.tag`, `admin-reports-list-modal.tag`, `rent-action-panel.tag`, y directamente en
`admin/products.jsp`, `admin/report-detail.jsp`, `admin/reports-repeated.jsp`, `admin/users.jsp`,
`auth/login.jsp`, `auth/register.jsp`, `edit/editProduct.jsp`, `landing/landing.jsp`,
`my-listings/products.jsp`, `my-listings/report-respond.jsp`, `products/detail.jsp`,
`profile/index.jsp`, `publish/publishProduct.jsp`, `replicate/replicateProduct.jsp`. Todos estos son
casos de **confirmación** (destructivo: eliminar/pausar/desactivar), **feedback** (éxito/error tras una
acción) o **conflicto** (price-conflict-modal). El único modal legacy no-Bootstrap
(`.modal-overlay` casero) fue migrado a Bootstrap según
`0_Plans/ui-ux/plan_migrate-reservation-modal-to-bootstrap.md` — **no hay overlays custom
pendientes** que la SPA deba reproducir aparte del sistema Bootstrap `.modal`.
**Traducción React:** un componente `<Modal>` (Radix UI Dialog / Headless UI, o Bootstrap's JS API si se
decide mantener Bootstrap como dependencia de UI) que replique: focus-trap, `Escape` cierra,
scroll-lock del body, y el patrón "reparent a `<body>`" que hoy soluciona a mano `rent-manage.js` (en
React esto es gratis con un `Portal`).

#### 5.2.3 Forms con errores por campo → `ErrorDto`

El JSP usa `<form:errors path="fieldName">` (Spring form taglib) atado 1:1 al `BindingResult` del
`@Valid` del controller — ver `docs/forms-and-validation.md`. La SPA no tiene `BindingResult`: el
backend REST debe devolver, en un 400, un cuerpo estructurado que mapee **campo → mensaje** (p. ej.
`{ "errors": [{"field": "size", "message": "..."}] }` — el formato exacto de `ErrorDto` lo define el
doc `01-backend-rest-api.md`/`03-dtos-and-exception-mappers.md` de la migración REST, esta pieza solo
señala el contrato de UX que hay que preservar). Reglas a preservar 1:1:
- El error se pinta **junto al campo específico**, no como lista genérica arriba del form (igual que
  `<form:errors path="size">` hoy).
- Errores de validación **cross-field** (ej. `@PasswordsMatch`, `@ProductSizeForCategory`,
  `@ValidDateRange`) hoy se atan a un campo puntual via `addPropertyNode(...)` — el DTO de error
  debe seguir exponiendo a qué campo se ata cada mensaje cross-field, no solo el nombre de la
  constraint de clase.
- `initFieldErrorClearing()` de `publish-form.js` limpia visualmente el error apenas el usuario toca el
  campo (antes de re-submitear) — en React esto es gratis: al tipear se actualiza el estado del campo y
  el error viejo (que vino de la última respuesta del servidor) se descarta al iniciar un nuevo submit,
  o se limpia en el `onChange` del campo si se quiere el mismo feedback inmediato.

#### 5.2.4 Empty states con CTA

`<paw:empty-state icon title description ctaText ctaHref compact>` (`WEB-INF/tags/empty-state.tag`) es
el único patrón de "no hay resultados" del proyecto: ícono circular con acento, `<h2>`/`<h2 compact>`,
descripción opcional, y un botón CTA que **solo se renderiza si `ctaText` y `ctaHref` están ambos
presentes**. **Traducción React:** `<EmptyState icon title description cta={{ text, href }}?>` con la
misma regla de "todo o nada" en el CTA — nunca un botón roto sin `href`, ni un botón sin label.

#### 5.2.5 Formateo de fechas — `pawfn:fmtDateTime`/`pawfn:fmtDate`

Toda fecha visible pasa por las funciones EL `pawfn:fmtDateTime` (`dd/MM/yyyy HH:mm`) y `pawfn:fmtDate`
(`dd/MM/yyyy`), respaldadas por `ar.edu.itba.paw.webapp.util.DisplayFormat` — ver
`docs/views-and-jsp.md` "Formateo de fechas". El modelo/DTO **nunca** expone fechas ya formateadas como
`String`; expone `LocalDate`/`LocalDateTime` crudos y la vista formatea. **Traducción React:** el mismo
principio — la API REST debe devolver fechas en **ISO-8601** (`LocalDate`/`LocalDateTime` serializado
tal cual, nunca un string ya formateado `dd/MM/yyyy`), y el formateo `dd/MM/yyyy` (o `dd/MM/yyyy HH:mm`)
se hace en el cliente con `date-fns` (`format(date, 'dd/MM/yyyy')`) o `Intl.DateTimeFormat` configurado
a mano con ese patrón fijo — **no** locale-aware hoy (el propio doc lo aclara: "patrón de formato fijo,
no locale-aware"), así que la SPA replica el mismo patrón fijo salvo que se decida mejorar esto como
parte de la migración.

#### 5.2.6 Copy-to-clipboard — el fallback HTTP-safe es OBLIGATORIO, no opcional

Éste es el patrón más crítico a preservar exactamente, porque **el deploy real de cátedra es HTTP, no
HTTPS** (`docs/views-and-jsp.md`). `navigator.clipboard` (la Clipboard API async) solo existe en un
*secure context* — HTTPS o `localhost`. En producción sobre HTTP, `navigator.clipboard` es `undefined`
y cualquier código que la invoque directo falla **en silencio** (el botón "Copiar" no hace nada, sin
error visible). La SPA React, aunque built con Vite y servida como archivos estáticos, **sigue
corriendo sobre el mismo origen HTTP del WAR** — el problema no desaparece con el cambio de stack.

Contrato exacto a portar desde `clipboard-copy.js`:
1. Intentar `navigator.clipboard.writeText(text)` **solo si** `window.isSecureContext` es `true`.
2. Si no, o si la promesa rechaza, usar el fallback legacy: crear un `<textarea readonly>` posicionado
   fuera de vista (`position:fixed; opacity:0`), **agregarlo dentro del modal abierto si existe**
   (`document.querySelector('.modal.show')`) — no en `document.body` — porque un modal con focus-trap
   activo revierte el foco apenas se llama `.select()` en un elemento fuera de la trampa, y
   `execCommand('copy')` copiaría una selección vacía. Seleccionar todo el texto
   (`setSelectionRange(0, text.length)`), ejecutar `document.execCommand('copy')`, y remover el
   `<textarea>`.
3. `onCopied` (callback de éxito, usado para flashear un ícono de check) se invoca en ambos caminos.

**Traducción React:** un hook único `useClipboard()` que exponga `copy(text): Promise<boolean>` con
exactamente esta cascada (Clipboard API si `isSecureContext`, si no `execCommand` con el textarea
insertado dentro del `Portal`/modal activo — en React esto se resuelve encontrando el nodo de portal
montado, análogo al `.modal.show` de hoy). **Nunca** llamar `navigator.clipboard` directo desde un
componente — todo copy pasa por este hook, igual que hoy todo copy pasa por
`window.pawCopyToClipboard`. Los 3 consumidores actuales (`share-link-modal.tag`/link de compartir,
`rent-action-panel.tag`/email+CBU, `rent-manage.js`/`.is-copyable`) colapsan al mismo hook en React.

#### 5.2.7 Spinner en submit — automático, sin código por-form

`head.jsp` (líneas 161-178) instala **un solo** listener global de `submit` sobre `document`: al
disparar cualquier form, busca el `button[type=submit]` que no tenga `data-no-spinner` ni la clase
`.profile-icon-btn`, lo deshabilita, y reemplaza su contenido por un `spinner-border` de Bootstrap +
el texto de `data-loading-text` (o el texto actual del botón si no se especificó). **Traducción React:**
no hace falta un listener global — cada form React ya tiene un estado `isSubmitting` (de React Hook
Form, o manual) que condiciona `disabled` + el render del spinner dentro del mismo `<Button>`
reutilizable (equivalente al `button.tag` del design system, ver `docs/design-system.md` §6). El
"opt-out" (`data-no-spinner`) se traduce a una prop `showSpinnerOnSubmit={false}` en el botón que no la
necesite (ej. un botón que abre un modal en vez de someter).

#### 5.2.8 Char counters

Ver 5.1 `char-counter.js`. Patrón: contador `n/max` con 3 estados visuales por umbral (85%/100%/vacío).
El wiring automático hoy depende de que `text-input.tag` emita el markup `[data-char-wrap]` cuando
`maxlength` está presente. En React, cualquier `<TextInput maxLength={n}>`/`<TextArea maxLength={n}>`
del design system debe **siempre** renderizar el contador cuando se pasa `maxLength` — mismo acoplamiento
1:1, sin opt-in manual.

#### 5.2.9 Toasts (`.rts-toast`)

`window.showFlashToast(msg, type)` (`head.jsp` líneas 101-143): crea (si no existe) un contenedor
`#rts-toast-container` con `aria-live="polite"`, inyecta un `<div class="rts-toast rts-toast--{type}">`
(`type` ∈ `success|info|error|warning`, cada uno con su ícono Bootstrap Icons), con botón de cierre
manual y **auto-dismiss a los 4500ms** (fade-out de 280ms vía clase `.rts-toast--out`). Además, al
cargar cualquier página, escanea spans ocultos server-renderizados `.rts-flash[data-type]` (mensajes
flash post-redirect, patrón PRG) y los convierte en toasts automáticamente. **Traducción React:** un
`ToastProvider` + `useToast().show(msg, type)` con exactamente los mismos 4 tipos, el mismo timeout
(4500ms) y el mismo `aria-live="polite"`. El "flash tras redirect" ya no aplica igual en una SPA sin
full-page reload — el equivalente es: la respuesta de una mutación (POST/PATCH/DELETE) exitosa dispara
el toast directamente desde el cliente (React Query `onSuccess`), sin necesidad de un span oculto
server-rendered.

#### 5.2.10 Theme toggle (`rts-theme` en `localStorage`, lectura pre-paint)

`head.jsp` líneas 36-45: un `<script>` **inline, no `defer`, colocado antes de cualquier CSS**, lee
`localStorage.getItem('rts-theme')` (o `prefers-color-scheme: dark` si no hay preferencia guardada) y
setea `data-theme` en `<html>` **antes del primer paint** — evita el flash de tema incorrecto (FOUC).
El toggle (`head.jsp` líneas 78-100) alterna `data-theme` en el click de `#themeToggleBtn`, persiste en
`localStorage`, y sincroniza `aria-checked`. **Traducción React:** el `data-theme` en `<html>` sigue
siendo la fuente de verdad para el CSS (los tokens de `colors.css`/`:root[data-theme="dark"]` no
cambian). El bootstrap pre-paint **debe** seguir siendo un `<script>` inline en el `index.html` servido
(no un efecto de React, que corre después del primer render y reintroduciría el flash) — leer
`localStorage['rts-theme']` con la misma key exacta (`rts-theme`, no renombrar, para no perder la
preferencia de usuarios existentes si el deploy convive con datos guardados). El toggle en sí puede
vivir en un `ThemeContext` de React que llame `document.documentElement.setAttribute('data-theme', …)`
como side-effect.

### 5.3 Config server→cliente (patrón a preservar como "hidratación" inicial)

`publish-form.js`/`edit-images.js` leen `window.__publishFormConfig` — un blob JSON inyectado por el
server (`PublicationFormOptionsHelper`) con `maxFiles`, `maxMb`, `categoryGroupMap`, `sizeGroupMap`,
`sizelessGroups` y strings i18n ya resueltos. Esto es lo que en un SSR/JSP resuelve "qué reglas de
negocio dependen del enum `Category`/`Size` sin hardcodearlas en JS" (ver comentario explícito en
`publish-form.js` línea 10-11 citando `Category.usesSize()`). En la SPA, este mapa **no debe
hardcodearse en el bundle de React** (duplicaría la fuente de verdad del enum del backend) — debe
seguir viniendo de la API (un endpoint `GET /form-options` o embebido en la respuesta de
"opciones de publicación") y consumirse vía `react-query` con cache, igual que hoy se resuelve una
sola vez por carga de página. Mismo criterio para `review-upload-config` (`review-form.js`), que hoy
usa un patrón *distinto* (JSON en un elemento oculto en vez de un global) — ver fix-list 5.4-b.

### 5.4 Fix-list — problemas del JS actual (NO aplicar ahora, solo inventario)

| ID | Archivo | Problema | Severidad | Nota para la SPA |
|---|---|---|---|---|
| J-1 | `char-counter.js` | El archivo define `initCharCounters(root)` y la expone en `window`, pero **inmediatamente después** (líneas 34-55) repite el mismo bloque de lógica **inline, fuera de cualquier función**, iterando `document.querySelectorAll('[data-char-wrap]')` una segunda vez con guard `wrap.dataset.charInit` (un flag *distinto* del `wrap._charCounterInit` que usa `initCharCounters`). Es código duplicado con dos mecanismos de idempotencia diferentes conviviendo en el mismo archivo — cualquier fix futuro corre riesgo de tocar un solo bloque y dejar el otro desactualizado. | media | No portar la duplicación: el hook React (`useCharCounter`/prop del `<TextInput>`) es una sola pieza de lógica |
| J-2 | `head.jsp` | `<c:url var="charCounterJsUrl" value="/assets/js/char-counter.js" />` está declarado **dos veces** (líneas 24 y 26) y `<script src="${charCounterJsUrl}" defer>` se emite **dos veces** (líneas 72 y 76) — el mismo script se carga 2 veces en cada página. Con la duplicación J-1 interna del archivo, esto significa que `initCharCounters` corre, y el bloque inline corre, **por cada uno** de los dos `<script>` tags — hasta 2× trabajo redundante por carga de página (mitigado por los flags de idempotencia, pero sigue siendo doble parseo/ejecución del archivo) | media | Confirma que no hay que replicar el patrón de "cargar el mismo script dos veces" en el bundle SPA — un solo import por hook |
| J-3 | `edit-images.js` vs `upload-handler.js` | ~80% del código de drag-and-drop/preview-card es una copia casi textual entre ambos archivos (comparar `buildCard`/`removeAt`/`moveTo`/los 5 listeners `dragstart/dragend/dragover/dragleave/drop`) — la única diferencia real es que uno maneja `File` (nuevo) y el otro `imageId` (existente). Nunca se extrajo un helper compartido de "grid ordenable con drag" | media | En React, unificar en un solo componente/hook genérico de lista ordenable (ver 5.1 fila `edit-images.js`) — no portar dos implementaciones paralelas |
| J-4 | `review-form.js` vs `publish-form.js` | Ambos inicializan `UploadHandler`, pero uno lee su config de un **global** (`window.__publishFormConfig`) y el otro de un **elemento JSON embebido** (`#review-upload-config` + `JSON.parse(el.dataset.config)`) — dos convenciones distintas para pasar la misma clase de dato (config de upload) del server al cliente, sin justificación aparente de por qué difieren | baja | La SPA unifica: un solo mecanismo de hidratación de config (ver §5.3) para cualquier formulario con upload |
| J-5 | `rent-manage.js` vs `review-photos.js` | Dos lightboxes de imagen independientes con la misma responsabilidad (overlay full-screen, flechas prev/next, `Escape` para cerrar, click-fuera cierra) implementados dos veces con APIs distintas (`window.openPaymentLightbox/closePaymentLightbox` con un `<img>` único vs el lightbox de fotos de reseña con array `currentPhotos`/`currentIndex` navegable) | baja | Un solo `<Lightbox>` reusable en React cubre ambos casos (single-image y galería-navegable son el mismo componente con `photos.length === 1`) |
| J-6 | `price-conflict-modal.js` | `locale = modalEl.dataset.locale || document.documentElement.lang || navigator.language || 'en'` — tres fuentes de locale en cascada, ninguna atada al mecanismo de i18n real de Spring (`LocaleContextHolder`/`Accept-Language` que resuelve `messages_*.properties`). Es una heurística ad-hoc solo para formatear fecha/monto en este modal puntual, desincronizada del locale real de la sesión si `document.documentElement.lang` no está seteado correctamente en algún layout | baja | La SPA tiene una sola fuente de locale (el store de i18next/react-intl) — no reintroducir una cascada de fallbacks paralela solo para este modal |

No se encontró lógica de negocio de dominio (decisiones de precio, ownership, transición de estado)
dentro de ningún archivo JS — el único candidato que roza la línea es `price-conflict-modal.js`, y el
propio código dejó un comentario explícito (heredado de `calendar-shared.js`) aclarando que **no**
decide qué precio prevalece, solo previene un conflicto visual antes de un submit que el server
validará de todos modos. Tampoco se detectaron `addEventListener` sin cleanup que importen para la
migración a React: todos los listeners actuales están atados a nodos que persisten mientras la página
vive (no hay SPA-style mount/unmount hoy), así que el único trabajo real de portabilidad es agregar
`useEffect` cleanup (`removeEventListener`) donde React vaya a montar/desmontar estos componentes
dentro de una sesión de navegación client-side — algo que el JSP actual, al ser full-page-reload, nunca
necesitó.

---

## 6. i18n

### 6.1 Los 4 archivos y su jerarquía

Ubicación: `webapp/src/main/resources/i18n/`. `MessageSource` es un `ReloadableResourceBundleMessageSource` plano (Spring resuelve `java.text.MessageFormat`, **no** ICU4J — ver §6.4).

| Archivo | Rol | Líneas | Claves (`clave=`) |
|---|---|---|---|
| `messages.properties` | **Default — español.** Fuente de verdad de todas las keys. | 2200 | **1774** |
| `messages_en.properties` | Locale `en`, completo. | 2208 | **1774** |
| `messages_es.properties` | Locale `es` explícito — **intencionalmente vacío** (11 líneas, todo comentario). Existe solo para declarar el locale como soportado; hereda el 100% de `messages.properties` por la cadena de resolución `messages_es_AR → messages_es → messages`. | 11 | 0 |
| `messages_fr.properties` | Locale `fr`, completo. | 2232 | **1774** |

**Paridad de claves verificada** (diff de nombres de clave entre los 3 archivos no vacíos, ignorando continuaciones multilínea): **1774 = 1774 = 1774, sin gaps**. `comm -23`/`comm -13` entre `default`↔`en` y `default`↔`fr` no devuelve ninguna clave exclusiva de un lado — no hay keys faltantes ni sobrantes en ningún locale. Esto contradice cualquier expectativa de "gaps" — a la fecha de esta auditoría el proyecto mantiene los 3 bundles perfectamente sincronizados. (El `.properties` default está en español pese al nombre "default"; ver `docs/views-and-jsp.md` §i18n.)

### 6.2 Convención de prefijos (namespaces reales)

Las claves usan `dominio.subclave` como namespace. Prefijos reales, por conteo de ocurrencias en `messages.properties` (`grep -oE '^[a-zA-Z0-9]+\.' | sort | uniq -c`):

| Prefijo | Conteo | Dominio |
|---|---|---|
| `admin.` | 370 | Panel admin (users/products/reports/actions/locations) |
| `email.` | 228 | Plantillas de mail (asunto + cuerpo) |
| `manage.` | 194 | `rent/manage.jsp` — vista de gestión de reserva |
| `enum.` | 93 | `getMessageCode()` de enums (`Category`, `Location`, `RentStatus`, etc.) |
| `product.` | 84 | Detalle/atributos de producto |
| `myListings.` | 68 | "Mis publicaciones" |
| `profile.` | 64 | Perfil de usuario |
| `auth.` | 64 | Login/registro/reset/verify |
| `validation.` | 41 | Mensajes de validación custom (no Bean Validation estándar) |
| `form.` | 38 | Labels/placeholders genéricos de formulario |
| `rentCard.` | 37 | `rent-card.tag` |
| `dashboard.` | 37 | Dashboard de reservas |
| `productStats.` | 33 | `/products/{id}/stats` |
| `calendar.` | 33 | `calendar.tag` |
| `navbar.` | 26 | Navbar |
| `error.` | 24 | Páginas de error (403/404/413/500) |
| `reviews.` | 22 | Reseñas |
| `catalog.` | 21 | Catálogo |
| `productCard.` | 19 | `product-card.tag` |
| `edit.` | 19 | Edición de producto |
| `report.` | 18 | Reportes de moderación |
| `rent.` | 16 | Reserva (genérico) |
| `footer.` | 15 | Footer |
| `filter.` | 15 | Filtros de catálogo |
| `onboarding.` | 14 | Muro de onboarding pickup spot |
| `landing.` | 13 | Landing |
| `month.` | 12 | Nombres de mes (calendario) |
| `publishForm.` | 11 | Form de publicación |
| `modal.` | 11 | Modales genéricos |
| `Size.` / `NotNull.` / `NotBlank.` / `Pattern.` / `NotEmpty.` / `Min.` / `Max.` | 11+10+9+2+1+1+1 = 35 | **Bean Validation** — ver §6.5 |
| resto (`replicate.`, `availability.`, `publish.`, `account.`, `myHistory.`, `myFavorites.`, `favorite.`, `carousel.`, `confirm.`, `timewheel.`, `pagination.`, `currency.`, `adminInvite.`, `typeMismatch.`, `search.`, `common.`, `cbu.`, `rentTotal.`, `price.`, `pickupSpot.`, `meta.`, `imageUpload.`, `imageGallery.`) | 1-9 c/u | Long tail de dominios chicos |

**Implicación para la SPA:** el namespace por dominio ya es 1:1 con lo que i18next espera de un archivo de traducción por *feature/namespace*. La migración más directa es **namespace = prefijo actual** (`admin`, `email` —queda en backend, ver §6.6—, `manage`, `product`, etc.), sin necesidad de re-agrupar claves.

### 6.3 Pluralización — `{0,choice,...}` (6 claves, todas migran a plurals nativos de i18next)

`docs/views-and-jsp.md` documenta por qué: el `MessageSource` es `ReloadableResourceBundleMessageSource` puro (`java.text.MessageFormat`), que soporta `choice` pero **no** `plural`/`select` de ICU (eso requeriría `icu4j`, no está en el classpath). Grep exhaustivo (`grep "choice,"` sobre `messages.properties`) da exactamente **6 claves** — la única pluralización real del proyecto:

| Clave | Valor (es, tal cual en el archivo) |
|---|---|
| `catalog.count` | `{0,choice,0#{0} productos encontrados\|1#1 producto encontrado\|1<{0} productos encontrados}` |
| `catalog.days` | `{0,choice,1#{0} día\|1<{0} días}` |
| `myListings.stale.banner.title` | `{0,choice,1#Tenés 1 producto sin reservas en los últimos 30 días\|1<Tenés {0} productos sin reservas en los últimos 30 días}` |
| `dashboard.counter.noun` | `{0,choice,0#reservas\|1#reserva\|1<reservas}` |
| `reviews.count` | `{0,choice,0#{0} reseñas\|1#1 reseña\|1<{0} reseñas}` |
| `admin.reports.repeated.count` | `{0,choice,1#reporte\|1<reportes}` |

**Migración a i18next:** cada una pasa a una clave con sufijos `_one`/`_other` (i18next resuelve por `count` automáticamente vía `Intl.PluralRules`, sin necesitar `1<` como límite ascendente manual):

```json
// catalog.count → i18next plural nativo
{
  "catalog.count_one": "{{count}} producto encontrado",
  "catalog.count_other": "{{count}} productos encontrados"
}
```
```jsx
t('catalog.count', { count: page.totalCount })
```
Ojo con `catalog.count` y `reviews.count`: la rama `0#` en el `choice` actual (`"0 productos encontrados"`) es texto explícito para el caso vacío — en i18next eso es simplemente `_other` con `count=0` (no hace falta clave `_zero` salvo que el copy para 0 difiera del plural general, que no es el caso acá). Verificar visualmente que el string quede igual.

### 6.4 Interpolación `{0}`/`{1}` → `{{var}}`

`MessageFormat` usa posicionales `{0}`, `{1}`, `{2}` (`arguments="${a}"` en JSP, o `arguments="${a},${b}"` para múltiples). Grep de `arguments=` en tags/views: **88 usos**. Ejemplos reales:

```properties
# actual (MessageFormat posicional)
productCard.imageAlt=Foto de {0}
reviews.count={0,choice,0#{0} reseñas|1#1 reseña|1<{0} reseñas}
manage.renter.status.payment_accepted.body.waiting=... {0} ...
```

i18next usa interpolación nombrada `{{var}}`, no posicional — la migración exige **nombrar** cada placeholder al traducir la clave (no hay forma automática de mapear `{0}`→`{{title}}` sin leer el contexto de cada sitio de uso):

```json
"productCard.imageAlt": "Foto de {{title}}"
```
```jsx
t('productCard.imageAlt', { title: resolvedTitle })
```

**Advertencia puntual (ya documentada en `docs/views-and-jsp.md`):** si algún día se quisiera un arg múltiple hoy se resuelve con dos claves `choice` separadas y se inyecta el resultado como string en la clave padre (`catalog.days` se resuelve aparte y se pasa como `{2}` a `catalog.dateRange.pill`) — esto es un workaround de la limitación de `MessageFormat` con args separados por coma (llegan como `String`, no `Number`, rompiendo `ChoiceFormat`). i18next no tiene esa limitación (`arguments` nombrados no dependen de tipo), así que este patrón de "resolver aparte e inyectar" puede simplificarse a interpolación directa en la SPA — no hace falta preservarlo.

### 6.5 Claves de validación (`NotBlank.*`, `Size.*`, `NotNull.*`, ...) — **quedan en el backend**

Jerarquía real de Bean Validation en `messages.properties` (ejemplos verificados, líneas 12-66): `NotBlank.publishForm.title`, `Size.publishForm.title` (con placeholder `{1,number,#}` = max), `NotNull.rentForm.pickupSpotId`, `NotEmpty.rentForm.startDate`, `Pattern.*`, `Min.*`, `Max.*`. Total: **11 `Size.` + 10 `NotNull.` + 9 `NotBlank.` + 2 `Pattern.` + 1 `NotEmpty.` + 1 `Min.` + 1 `Max.` = 35 claves** de la jerarquía `{Constraint}.{ClassName}.{field}` documentada en `docs/forms-and-validation.md`.

**La SPA NO migra estas claves.** Hibernate Validator + `LocalValidatorFactoryBean` siguen viviendo en el backend (`webapp` → forms), y cuando el nuevo endpoint REST devuelve un `ConstraintViolationMapper` (ver `01-backend-rest-api.md` Fase 2), el mensaje ya resuelto (localizado por `Accept-Language`, no por `LocaleContextHolder`) viaja en el `ErrorDto` — la SPA solo lo **muestra**, no lo resuelve ni lo traduce localmente. Esto es consistente con `00-decisiones-y-convenciones.md` (arco Bean Validation → `ErrorDto`): el backend sigue siendo la fuente de verdad de "¿qué dice el mensaje de error de este campo?", la SPA es un renderer tonto de `error.message` / `error.fieldErrors[].message`.

### 6.6 Qué migra a i18next vs qué queda en backend

| Categoría | Ejemplo de prefijo | Destino |
|---|---|---|
| Todo texto de **UI** (labels, botones, headers, empty states, tooltips, aria) | `catalog.*`, `product.*`, `navbar.*`, `dashboard.*`, `admin.*` (UI), `form.*` | **i18next** — namespaces por prefijo (§6.2) |
| `enum.*` (93 claves — `getMessageCode()` de cada enum) | `enum.category.JACKET`, `enum.location.BARILOCHE` | **i18next** — la SPA sigue recibiendo el enum crudo (`.name()`) del DTO y resuelve el label localmente vía `t('enum.category.' + value)`, igual que hoy hace `<spring:message code="${enum.messageCode}"/>` |
| `email.*` (228 claves) | Asunto + cuerpo de mails | **Backend, sin cambios.** `EmailServiceImpl` sigue resolviendo con `recipient.getPreferredLanguage()` (nunca `Accept-Language` del request ni `LocaleContextHolder`) — la SPA no interviene en el envío de mails |
| `NotBlank.*`/`Size.*`/`NotNull.*`/... (35 claves) | Validación Bean Validation | **Backend** (§6.5) — la SPA muestra el string ya resuelto |
| Mensajes de `GlobalExceptionHandler`/`ExceptionMapper`s | via `MessageSource` | **Backend** — el `ErrorDto` trae el mensaje ya localizado por `Accept-Language` (ver `01-backend-rest-api.md`) |

**Resumen de la migración:** de las **1774** claves, las ~35 de validación + las ~228 de email (≈263, ~18%) quedan exclusivamente en el backend. El resto (~1210, ~82%) migra a los archivos JSON de i18next de la SPA, organizados por namespace = prefijo de dominio.

---

## 7. Accesibilidad

### 7.1 `lang` del documento — por página, no por layout compartido

`docs/anti-patterns.md` marca `lang="es"` hardcodeado como error grave; el proyecto lo resuelve **correctamente pero de forma repetida**: no hay un único `<html>` en un layout compartido — **cada una de las 43 JSPs "raíz de página"** declara su propio `<html lang="${pageContext.response.locale}">` (verificado: 43/44 archivos de `WEB-INF/views/**/*.jsp` tienen `<html`; el único sin él es `WEB-INF/views/layout/head.jsp`, que es un fragmento de `<head>` incluido, no una página). Ejemplos verificados: `landing.jsp:13`, `catalog.jsp:9`, `products/detail.jsp:10`, `admin/products.jsp:46`.

**Para la SPA:** esto colapsa a **una sola línea**, seteada una vez por `react-i18next` (`document.documentElement.lang = i18n.language` en el `i18n.on('languageChanged', ...)` o vía el `<html lang={i18n.language}>` si se usa SSR/Helmet). El patrón repetido por-JSP no tiene equivalente en una SPA de una sola página — no replicar la repetición, es un artefacto del modelo multi-página.

### 7.2 `aria-*` — 652 atributos, patrón real

Grep de `aria-[a-z]+` sobre `WEB-INF/tags/` + `WEB-INF/views/`: **652 ocurrencias**. Distribución por tipo (top): `aria-hidden` (la mayoría, sobre iconos decorativos SVG/`<i>`), `aria-label`, `aria-labelledby`, `aria-selected`, `aria-pressed`, `aria-expanded`, `aria-live`, `aria-current`, `aria-checked`, `aria-disabled`, `aria-controls`, `aria-haspopup`, `aria-atomic`.

Concentración por archivo (top 5): `rent/manage.jsp` (61, casi todo `aria-hidden` en iconos de la barra de progreso/estados), `admin/users.jsp` (52), `product-details-fields.tag` (31), `products/detail.jsp` (27), `admin/report-detail.jsp` (20).

**Patrón verificado — el texto SIEMPRE viene de `<spring:message var="...">`, nunca hardcodeado:**

```jsp
<%-- footer.tag:20 --%>
<spring:message code="footer.logoAlt" var="logoAlt" />
<img src="..." alt="${logoAlt}" .../>

<%-- navbar.tag:32,34 --%>
<spring:message code="navbar.logoAlt" var="navLogoAlt"/>
<spring:message code="navbar.avatar.alt" var="navAvatarAlt"/>

<%-- calendar.tag:141 — con fn:escapeXml adicional por ir en atributo --%>
<spring:message code="calendar.ariaLabel" var="calAriaLabel"/>
...aria-label="${fn:escapeXml(calAriaLabel)}"

<%-- review-card.tag:14-15,34 — con argumento interpolado --%>
<spring:message code="manage.review.footer.rating.aria"
                arguments="${review.rating}" var="rcRatingAria"/>
<div class="review-card__rating" role="img" aria-label="${fn:escapeXml(rcRatingAria)}">
```

No se encontró ningún `aria-label="texto literal"` hardcodeado en el sampling — el hallazgo de `docs/correcciones-cohorte.md` §2.1 ("aria-label hardcodeados en inglés") **ya está resuelto** en el código actual. Para la SPA: cada `aria-label` con `arguments` se traduce 1:1 a `t('manage.review.footer.rating.aria', { rating: review.rating })`; los que van sin argumento son `t('footer.logoAlt')` directo.

### 7.3 `alt` de imágenes

35 usos de `alt=` en tags/views. Dos patrones legítimos, ambos correctos:
- **Contenido decorativo** (thumbnails de avatar genérico, placeholders en modales de reportes repetidos): `alt=""` explícito — correcto según WCAG (imagen puramente decorativa no debe anunciarse). Ejemplos: `admin-report-item.tag:71,88`, `admin/products.jsp:310` (`admin-product-thumb`).
- **Contenido informativo** (foto de producto, avatar del usuario, logo): `alt="${var}"` resuelto por `<spring:message>`, nunca literal. Ejemplos: `product-card.tag:84,92` (`productCard.imageAlt` con `arguments` = título del producto), `profile/index.jsp:119` (`photoAltCurrent`), `admin/users.jsp:266` (`userAvatarAlt`).

Para la SPA: mantener la misma dicotomía — `alt=""` para decorativo, `alt={t('...')}` para informativo con el mismo texto (o interpolación) que hoy.

### 7.4 Focus visible — por componente, no global

El §9 de `docs/design-system.md` describe un único patrón "Focus visible: `outline: 3px solid color-mix(...)`" como si fuera una regla global — **verificado que NO existe una regla `:focus-visible` global** en `colors.css` ni `base.css` (`grep -rn "^:focus-visible\|^\*:focus-visible" css/*.css` → 0 resultados). El patrón está **duplicado por componente** (130 ocurrencias de `focus-visible` en total across CSS): `cards.css:114,753`, `expandable-text.css:67`, `stats.css:99,144`, además de `admin.css`, `dashboard.css`, `reviews.css`, `publish.css`, `tabs.css` — cada uno redeclarando el mismo `outline: 3px solid color-mix(in srgb, var(--rich-cerulean|--color-accent) 40%, white|transparent); outline-offset: 2px;`.

**Para la SPA:** esto es una oportunidad de simplificación real, no solo una réplica — un único CSS global `*:focus-visible { outline: 3px solid color-mix(in srgb, var(--color-accent) 40%, transparent); outline-offset: 2px; }` reemplaza las ~10 redeclaraciones idénticas. Documentado acá como **divergencia entre el doc y el código** (el doc describe la intención de diseño; el código la implementa de forma repetida, no centralizada).

### 7.5 Touch targets — 44×44px, verificado parcialmente

`docs/design-system.md` §10 afirma "mínimo 44×44px en mobile (botones de la navbar móvil ya están dimensionados)". Verificación puntual:
- **`admin.css:3091-3093`** (`.admin-table--users .admin-user-avatar`) tiene un `width: 44px; height: 44px;` explícito — pero es el `<span>` contenedor del avatar de usuario en la tabla de admin (`admin/users.jsp:261`), no un botón de acción.
- **`navbar.css`** — solo `.navbar-brand .navbar-logo` tiene un tamaño explícito, `height: 40px` (línea 21), **por debajo** de 44px. No existe ninguna regla de tamaño explícita para `.navbar-toggler` en ningún CSS del proyecto (su tamaño efectivo lo da el padding/ícono de Bootstrap). No se encontró ningún `min-height: 44px`/`min-width: 44px` en `navbar.css`.

**Esto es una divergencia real, no solo no-verificada:** la afirmación "los botones de la navbar móvil ya están dimensionados" a 44px no se sostiene para el logo de 40px encontrado. Para la SPA, si se quiere cumplir WCAG 2.5.5 (AAA) o el criterio de conveniencia de 44px de Apple/Material, hay que **subir** ese valor en el rediseño, no limitarse a replicarlo — ver fixlist.

### 7.6 `prefers-reduced-motion`

34 ocurrencias en 12 archivos: `admin.css` (13: 10 bloques `@media (prefers-reduced-motion: no-preference)` en líneas 3446/3513/3529/3576/3593/3602/3664/3675/3817/3936 + 3 comentarios en 3406/3408/3511 — patrón invertido: la animación vive **dentro** del media query `no-preference`, con comentario explícito documentando por qué — "Color/opacity transitions live outside `prefers-reduced-motion`... animations are gated by `prefers-reduced-motion: no-preference`"), `modals.css` (4: bloques `reduce` en líneas 178/468, un bloque `no-preference` en 543, más un comentario en 540), `cards.css` (3, líneas 366/560/1045), `dashboard.css` (3, líneas 279/976/1411), `stats.css` (3: bloques en 77/527 + un comentario en 399), `reviews.css` (2, líneas 1214/1250), `badges.css` (1, línea 466), `buttons.css` (1, línea 716), `expandable-text.css` (1, línea 106), `onboarding.css` (1, línea 613), `forms.css` (1, línea 299), `toast.css` (1, línea 115).

**Dos patrones distintos, ambos válidos, para la SPA:**
1. **Gate por exclusión** (`dashboard.css`, `modals.css`, `forms.css`, `buttons.css`): la animación se define normal, y `@media (prefers-reduced-motion: reduce)` la neutraliza (`transition: none` / `animation: none`).
2. **Gate por inclusión** (`admin.css`): la animación entera vive dentro de `@media (prefers-reduced-motion: no-preference)`, dejando el estado final estático como default — más seguro (fail-safe a "sin movimiento") y es el patrón preferido para animación puramente decorativa (ver `docs/design-system.md` §9, "Action bar del detalle" — las micro-interacciones ahí también respetan `prefers-reduced-motion`).

En React esto se traduce igual sea con CSS puro (mismo `@media`) o con un hook (`usePrefersReducedMotion` que lee `window.matchMedia('(prefers-reduced-motion: reduce)')`) si la animación se orquesta con JS (`framer-motion`, etc.) — la regla de negocio (qué se anima y por qué) no cambia, solo el mecanismo.

---

## Fix-list (i18n / a11y)

| ID | Área | Hallazgo | Evidencia | Fix sugerido | Severidad |
|---|---|---|---|---|---|
| I18N-A11Y-1 | Accesibilidad — touch target | La navbar (`navbar.css:21,23`) dimensiona el logo a `40px` (`height`/`max-height`); no existe ninguna regla de tamaño explícita para `.navbar-toggler`. El doc de diseño afirma que "los botones de la navbar móvil ya están dimensionados" a 44px, pero el único elemento con `44px` explícito en el proyecto es el avatar de usuario en `admin.css:3091-3093` (un `<span>`, no un botón) | `webapp/src/main/webapp/css/navbar.css:21` | Subir el logo a `min-height: 44px` o documentar la excepción si es deliberada; verificar que `.navbar-toggler` cumpla 44px vía padding/Bootstrap o agregarle `min-width`/`min-height` explícitos | media |
| I18N-A11Y-2 | Accesibilidad — CSS | `focus-visible` con `outline: 3px solid color-mix(...)` está duplicado idéntico en ≥8 archivos CSS (`cards.css`, `expandable-text.css`, `stats.css`, `admin.css`, `dashboard.css`, `reviews.css`, `publish.css`, `tabs.css`) en vez de una regla global `*:focus-visible` | `webapp/src/main/webapp/css/cards.css:114`, `stats.css:99` | Extraer a una única regla global en `colors.css`/`base.css`; los componentes que necesiten un outline distinto lo overridean puntualmente | baja |
| I18N-A11Y-3 | i18n — documentación | `docs/design-system.md` §9/§10 no menciona la jerarquía de pluralización `choice` ni contrasta `es`/`en`/`fr` — un lector del doc de diseño no sabe que `messages_es.properties` está vacío a propósito | `docs/design-system.md` (no referencia `docs/views-and-jsp.md` §i18n en su propio texto) | Cross-link explícito desde `design-system.md` §7 hacia `views-and-jsp.md` §i18n cuando se documenten textos nuevos | baja |

## Divergencias vs `docs/design-system.md`

- **§9 "Focus visible"** describe un único patrón como si fuera una regla global aplicada consistentemente; en la práctica es una declaración `outline: 3px solid ...` **repetida por componente** (≥8 archivos), sin una regla `:focus-visible` global. El comportamiento final es el mismo para el usuario, pero el mecanismo no está centralizado como el doc sugiere.
- **§10 "Touch targets: mínimo 44×44px... ya están dimensionados"** — verificado que el logo de `navbar.css` mide `40px`, no 44px (no existe una regla de tamaño explícita para `.navbar-toggler`). Solo se encontró un elemento con `44px` explícito en todo el proyecto (`.admin-table--users .admin-user-avatar` en `admin.css`, un `<span>` contenedor de avatar, no un botón). La afirmación de que "ya están dimensionados" no se sostiene para el logo verificado.
- El doc no cubre i18n en detalle (delega correctamente a `docs/views-and-jsp.md`), así que no hay contradicción ahí — solo la ausencia de detalle que este fragmento completa.

---

## §8 — Fix-list del front actual (NO aplicada — decisión pendiente del equipo)

> Inconsistencias del frontend JSP/CSS actual detectadas al documentarlo. **No se aplicó ninguna** en esta sesión (fuera del alcance del core F0-F5; son el tail opcional). Cada ítem tiene evidencia `ruta:línea` verificada. Ordenadas por severidad.

| # | Sev | Área | Problema | Evidencia | Fix sugerido |
|---|---|---|---|---|---|
| FX-01 | alta | CSS / tokens | typography.css declara font-family:"Manrope",... pero no hay @font-face, <link> de Google Fonts ni archivo local en todo el proyecto — la app nunca renderiza realmente con Manrope, cae al fallback del sistema. | webapp/src/main/webapp/css/typography.css:49; webapp/src/main/webapp/WEB-INF/views/layout/head.jsp:47-49 (solo Bootstrap CSS/JS + Bootstrap Icons, sin link de fuente) | Decidir explícitamente (no asumir) si la SPA agrega el <link> de Google Fonts para Manrope real, o documenta el fallback actual como el look real del deploy — dejar constancia en 04-frontend-transfer-spec.md. |
| FX-02 | media | Componentes (tags) | El archivo abre con un comentario HTML literal `<!-- ... -->` (no `<%-- --%>` JSP) de 24 líneas documentando las props en español. Al no ser un comentario JSP, el compilador lo emite tal cual en el HTML de salida de cada página que use `<paw:filter-checkbox>` (visible en 'ver código fuente' del navegador, 6 usos en catalog.jsp × N checkboxes). | webapp/src/main/webapp/WEB-INF/tags/filter-checkbox.tag:1-24 | Convertir el bloque a comentario JSP (`<%-- --%>`) para que no se emita al cliente, o moverlo a un comentario Javadoc-style fuera del área de renderizado del tag. |
| FX-03 | media | Componentes (tags) | Ambos tags definen un carrusel de imágenes con navegación prev/next en JS embebido, y ambos usan la MISMA variable de guarda global `window.__pcNavInit` para evitar doble-inicialización del script — pero cada uno define una función global DISTINTA (`window.pcNavFromButton` en product-card vs `window.pcNav` en rent-card). Si ambos tags llegaran a renderizarse en la misma página, el segundo `<script>` en cargar vería la guarda ya en `true` y no definiría su función, rompiendo los botones de navegación de esa instancia. | webapp/src/main/webapp/WEB-INF/tags/product-card.tag:384-387 (window.__pcNavInit / window.pcNavFromButton) ; webapp/src/main/webapp/WEB-INF/tags/rent-card.tag:283-287 (mismo window.__pcNavInit / window.pcNav) | Renombrar la guarda de rent-card.tag a un flag único (ej. `window.__rentCardNavInit`) para desacoplar los dos componentes. Al migrar a React, cada componente debe manejar su propio estado de índice de imagen activa sin variables globales compartidas — no replicar el patrón de flag global. |
| FX-04 | media | i18n / a11y | La navbar dimensiona el logo/toggler móvil a 40px, no 44px; el doc de diseño afirma que ya están dimensionados a 44px pero solo un botón admin cumple ese valor | webapp/src/main/webapp/css/navbar.css:21,23 | Subir a min-height/min-width: 44px en el toggler/logo móvil, o documentar la excepción si es deliberada |
| FX-05 | media | JS / UX | El archivo define initCharCounters(root) y la expone en window, pero inmediatamente después repite el mismo bloque de lógica inline fuera de cualquier función, con un flag de idempotencia distinto (wrap.dataset.charInit vs wrap._charCounterInit) — código duplicado con dos mecanismos de guard conviviendo en el mismo archivo. | webapp/src/main/webapp/assets/js/char-counter.js:1-56 | Eliminar el bloque inline duplicado (líneas 34-55); dejar solo la función initCharCounters + su auto-init en DOMContentLoaded. |
| FX-06 | media | JS / UX | charCounterJsUrl se declara con <c:url> dos veces (líneas 24 y 26) y el <script src="${charCounterJsUrl}" defer> se emite dos veces (líneas 72 y 76) — el mismo script se carga y ejecuta dos veces en cada página. | webapp/src/main/webapp/WEB-INF/views/layout/head.jsp:24,26,72,76 | Eliminar la declaración <c:url> duplicada de la línea 26 y el <script> duplicado de la línea 76. |
| FX-07 | media | JS / UX | ~80% del código de drag-and-drop/preview-card (buildCard, removeAt, moveTo, los 5 listeners drag*) está duplicado casi textualmente entre ambos archivos; la única diferencia real es operar sobre File vs imageId. | webapp/src/main/webapp/assets/js/edit-images.js:1-125 vs webapp/src/main/webapp/assets/js/upload-handler.js:97-215 | Extraer un helper compartido de 'grid ordenable con drag-and-drop' parametrizado por el tipo de ítem (File \| imageId), reusado por ambos flujos. |
| FX-08 | media | CSS / tokens | .product-attribute-total (badges.css:135-191) hardcodea #f0f7ff, #475569, #e2e8f0, #0891b2 sin ningún override en :root[data-theme="dark"] — el componente no cambia de aspecto en dark mode (fondo/texto quedan iguales, potencialmente ilegibles sobre superficies oscuras). | webapp/src/main/webapp/css/badges.css:135-191 | Reemplazar los HEX por los tokens semánticos equivalentes (--color-surface-muted, --color-text-muted, --color-border, --color-accent) para que el componente sea dark-mode-ready. |
| FX-09 | baja | Componentes (tags) | La prop `productCount` (Integer) se declara y tipa pero el bloque que la renderizaría está enteramente comentado (`<%-- --%>`); el único caller (landing.jsp) tampoco la pasa nunca. Prop muerta en ambos extremos. | webapp/src/main/webapp/WEB-INF/tags/location-card.tag:12,32-41 ; webapp/src/main/webapp/WEB-INF/views/landing/landing.jsp:71-74 | Eliminar la prop `productCount` del tag (y no portarla al componente React) o des-comentar el bloque y empezar a pasarla desde landing.jsp si el conteo de productos por location es un requisito real. |
| FX-10 | baja | Componentes (tags) | El `id` del `<input>`/`for` del `<label>` se genera como `${name}-${value.replace(' ','-')}` sin escapar comillas/HTML — solo `value` (no `id`) pasa por `fn:escapeXml`. Hoy `value` siempre es un slug de enum controlado por el desarrollador, así que no es explotable en producción, pero es un gap de defensa-en-profundidad respecto a la regla del proyecto de escapar todo atributo derivado de una variable de tag. | webapp/src/main/webapp/WEB-INF/tags/filter-checkbox.tag:39-41,51,58 (id/for sin fn:escapeXml, value sí) | Aplicar `fn:escapeXml` también al `id`/`for` generado, igual que se hace con `value`, por consistencia con el resto de los tags del catálogo. |
| FX-11 | baja | Componentes (tags) | `product-attributes-grid.tag` existe como componente reusable (grid de brand/size/category/gender) y se usa correctamente 1 vez en products/detail.jsp. Pero rent/manage.jsp reimplementa el mismo patrón visual 3 veces con markup manual (mismo nombre de clase CSS `product-attributes-grid`, mismos `product-attribute` sueltos) en vez de invocar el tag — duplicación de intención/mantenimiento. | webapp/src/main/webapp/WEB-INF/views/products/detail.jsp:354 (uso correcto del tag) ; webapp/src/main/webapp/WEB-INF/views/rent/manage.jsp:923,952,1014 (markup manual reimplementado) | Refactorizar los 3 bloques de rent/manage.jsp para usar `<paw:product-attributes-grid>` en vez de duplicar el markup; al migrar a React, `ProductAttributesGrid` debe ser el único punto de esta composición. |
| FX-12 | baja | Componentes (tags) | Los dos tags renderizan exactamente el mismo markup (`.price > .price__main + .price__period`) con la única diferencia de que `rent-total-price` fija el label a `spring:message('rentTotal.label')` en vez de aceptar `period` como prop, y no acepta `title`. Duplicación de componente evitable. | webapp/src/main/webapp/WEB-INF/tags/price.tag:1-36 ; webapp/src/main/webapp/WEB-INF/tags/rent-total-price.tag:1-28 | En la migración a React, colapsar ambos en un único componente `Price` con `variant="perDay"\|"rentTotal"` (o simplemente reusar `Price` pasando el `period` ya resuelto desde el caller) en vez de portar dos componentes casi idénticos. |
| FX-13 | baja | Componentes (tags) | Las 3 son la misma familia visual (icono coloreado + título + body + footer de botones) con 3 variantes de footer (2 botones / 1 botón / 1 botón + backdrop estático), pero el 'result modal' post-accept/reject vive como markup ad-hoc DENTRO de rent-action-panel.tag (líneas 724-780) en vez de reusar feedback-modal.tag con props — tercera implementación paralela de la misma estructura. | webapp/src/main/webapp/WEB-INF/tags/confirm-modal.tag:25-65 ; webapp/src/main/webapp/WEB-INF/tags/feedback-modal.tag:26-65 ; webapp/src/main/webapp/WEB-INF/tags/rent-action-panel.tag:719-780 | Extraer el 'result modal' de rent-action-panel.tag a una invocación de feedback-modal.tag (o su equivalente React) parametrizada por el resultado accepted/rejected, en vez de mantener una tercera copia del shell de modal. |
| FX-14 | baja | Componentes (tags) | Los dos componentes de 'tabs activos' del proyecto resuelven el estado activo de forma distinta: `navbar.tag` lo calcula comparando la URI actual (`pageContext.request.requestURI`) contra cada ruta; `admin-tabs.tag` lo recibe como prop explícita `active` que cada JSP admin debe pasar a mano. Inconsistencia de patrón entre dos componentes de navegación por tabs del mismo proyecto. | webapp/src/main/webapp/WEB-INF/tags/navbar.tag:12-25 (cálculo por URI) ; webapp/src/main/webapp/WEB-INF/tags/admin-tabs.tag:15 (prop `active` explícita) | No es necesariamente un bug — documentar la decisión explícitamente (routing declarado vs inferido) al migrar a React Router, donde `useLocation()`/`NavLink` puede unificar ambos bajo el mismo mecanismo de 'active por ruta actual' sin necesitar prop manual en ningún caso. |
| FX-15 | baja | Componentes (tags) | `h1.tag` es el único de los 4 headings que soporta fallback a `<jsp:doBody/>` cuando `text` está vacío (permite pasar contenido rico como children). `h2`/`h3`/`h4` no implementan ese fallback pese a compartir la misma estructura de props — asimetría de API entre componentes que deberían ser intercambiables solo por nivel de heading. | webapp/src/main/webapp/WEB-INF/tags/h1.tag:16-23 (c:choose con jsp:doBody) ; webapp/src/main/webapp/WEB-INF/tags/h2.tag, h3.tag, h4.tag (sin esa rama) | Al portar a React, decidir una única API: si `H2`/`H3`/`H4` van a aceptar `children` (como cualquier componente React naturalmente haría), no hace falta replicar la asimetría del JSP — usar `children` uniformemente en los 4 en vez de una prop `text` + fallback condicional. |
| FX-16 | baja | Componentes (tags) | El contenedor global de toasts (`<div id="rts-toast-container">`) vive físicamente dentro de `footer.tag` en vez de en un layout root. Cualquier vista que no incluya el footer se queda sin destino para los toasts disparados por JS (ej. `data-type="error"` flashes usados en product-details-fields.tag). | webapp/src/main/webapp/WEB-INF/tags/footer.tag:91 (div#rts-toast-container al final del tag) ; webapp/src/main/webapp/WEB-INF/tags/product-details-fields.tag:135-140 (dispara un rts-flash que depende de ese contenedor) | En React, mover el `ToastContainer` a un único componente de layout raíz (ej. `App.tsx` o un `<Layout>` compartido), no acoplado a `Footer` — confirmar primero, en la spec de transferencia, si alguna vista JSP actual omite el footer y por lo tanto ya tiene toasts rotos hoy. |
| FX-17 | baja | i18n / a11y | focus-visible con el mismo outline: 3px solid color-mix(...) está duplicado idéntico en ≥8 archivos CSS en vez de una única regla global | webapp/src/main/webapp/css/cards.css:114, stats.css:99 | Extraer a una regla global *:focus-visible en colors.css/base.css; overridear puntualmente donde haga falta |
| FX-18 | baja | i18n / a11y | docs/design-system.md no referencia la jerarquía de pluralización choice ni el motivo de messages_es.properties vacío | docs/design-system.md §9-§10 (ausencia de referencia) | Cross-link explícito desde design-system.md hacia views-and-jsp.md §i18n |
| FX-19 | baja | JS / UX | Ambos inicializan UploadHandler pero leen su config de dos mecanismos distintos: publish-form.js de un global (window.__publishFormConfig), review-form.js de un elemento JSON embebido (#review-upload-config + dataset.config) — sin justificación aparente para la divergencia. | webapp/src/main/webapp/assets/js/publish-form.js:2 vs webapp/src/main/webapp/assets/js/review-form.js:9-12 | Unificar en una sola convención de hidratación de config server→cliente para cualquier formulario con upload. |
| FX-20 | baja | JS / UX | Dos lightboxes de imagen independientes con la misma responsabilidad (overlay full-screen, flechas prev/next, Escape cierra, click-fuera cierra) implementados dos veces con APIs distintas. | webapp/src/main/webapp/assets/js/rent-manage.js:129-149 vs webapp/src/main/webapp/assets/js/review-photos.js:1-110 | Consolidar en un único lightbox reusable (parametrizado por single-image vs galería navegable) usado por ambas vistas. |
| FX-21 | baja | JS / UX | Resuelve el locale para formatear fecha/monto con una cascada ad-hoc de 3 fuentes (modalEl.dataset.locale \|\| document.documentElement.lang \|\| navigator.language \|\| 'en'), desacoplada del mecanismo real de i18n de Spring (Accept-Language / LocaleContextHolder). | webapp/src/main/webapp/assets/js/price-conflict-modal.js:16 | Inyectar el locale resuelto por el server (el mismo que resuelve messages_*.properties) como único dato de origen, sin fallback en cascada client-side. |
| FX-22 | baja | CSS / tokens | buttons.css:5-15 redeclara un segundo bloque :root con 9 tokens --btn-cyan-*/--btn-blue-* idénticos a los de colors.css, violando la regla de SSOT ('todos los tokens viven en colors.css'). | webapp/src/main/webapp/css/buttons.css:5-15 | Eliminar el bloque :root duplicado en buttons.css; dejar que resuelva contra colors.css (misma cascada, sin duplicación). |
| FX-23 | baja | CSS / tokens | buttons.css:206-244 hardcodea #dc2626/#b91c1c en .btn-danger-custom (base/hover/disabled) en vez de var(--color-danger)/var(--color-danger-hover); un segundo bloque sin scope de tema (línea 470+) repisa con los tokens correctos, dejando el primer bloque como código muerto confuso. | webapp/src/main/webapp/css/buttons.css:206-244 y :470-492 | Reemplazar los HEX literales del primer bloque por var(--color-danger)/var(--color-danger-hover) y eliminar la redeclaración posterior redundante. |
| FX-24 | baja | CSS / tokens | .location-card y .product-card (cards.css:35-45,127-139) declaran background-color:#ffffff hardcodeado en la regla base; ambos reciben después un bloque de theming que los pisa con var(--color-surface) (cards.css:724-728 y 756-759). Funciona en dark mode, pero es el patrón 'doble declaración' (base HEX + override posterior) — inconsistencia de estilo, no bug funcional. | webapp/src/main/webapp/css/cards.css:35-45 (location-card, sin bloque de theming posterior) | Unificar: usar var(--color-surface) directamente en la declaración base y eliminar el bloque de theming redundante (mismo patrón que FL-02/FL-06). |
| FX-25 | baja | CSS / tokens | badges.css:400-598 define ~40 pares de reglas light/dark con HEX literal directo (no var()) para chips de categoría/condición/status — sí tienen contraparte dark (no es bug funcional) pero violan la regla 'todo color va por var(--token)' y duplican una paleta ad-hoc fuera de colors.css. | webapp/src/main/webapp/css/badges.css:400-598 (ej. líneas 403-405 vs 512-514) | Si se migra a la SPA, registrar estos pares como tokens con nombre en colors.css (ej. --chip-condition-new-bg/-text/-border) en vez de HEX crudo por selector; no es bloqueante para portar el fragmento §1-3 pero sí para badges.css. |
| FX-26 | baja | CSS / tokens | .btn-outline-custom base usa background-color: rgba(255, 255, 255, 0.96) (HEX/rgba literal) en vez de un token; se pisa en dark por var(--color-glass-opaque) en un bloque separado, mismo patrón de doble declaración que FL-02. | webapp/src/main/webapp/css/buttons.css:165 y :461-463 | Usar var(--color-glass-opaque) directamente en la declaración base y eliminar el bloque de theming separado que la repisa. |
| FX-27 | baja | CSS / tokens | La variante hero de H1 (typography.css:7-13) no se usa en ningún JSP/tag, y si se activara junto con .text-h1 (como hace h1.tag), el orden de cascada hace que .text-h1 (declarada después) pise font-size/font-weight/margin-bottom del hero, dejando la variante rota respecto a su propio contrato. | webapp/src/main/webapp/css/typography.css:7-13 vs :56-61; webapp/src/main/webapp/WEB-INF/views/landing/index.jsp (uso real sin variant="hero") | No portar tal cual a la SPA; si se quiere un H1 hero fluido, resolver el bug de cascada (mover el override de tamaño después del base, o fusionar en una sola regla) antes de reimplementarlo. |
| FX-28 | baja | CSS / tokens | .btn-cyan-soft-custom está definida en CSS (buttons.css:374-412) con tokens propios (--cyan-soft-*) pero button.tag no la mapea y ningún JSP la usa con clase cruda — es 100% inalcanzable en la UI actual; además colors.css no define --cyan-soft-* para dark mode (solo danger/success sí tienen bloque dark). | webapp/src/main/webapp/WEB-INF/tags/button.tag (c:choose sin rama cyan-soft); grep -rl "btn-cyan-soft-custom" solo matchea buttons.css | No portar 'cyan-soft' como variante del componente <Button> de la SPA salvo decisión explícita de activarla (en cuyo caso también hay que agregar el override dark faltante en colors.css). |

### Divergencias detectadas en `docs/design-system.md` (actualizar ese doc aparte)

- **[CSS / tokens]** docs/design-system.md §2.2 dice que en dark mode la escala de marca se 'invierte semánticamente' pero solo aplica a --slate-50..900 (colors.css:183-192); --alice-blue, --rich-cerulean, --deep-crimson, --faded-copper y --prussian-blue NO tienen entrada en :root[data-theme="dark"] — quedan con el mismo HEX en ambos temas.
- **[CSS / tokens]** docs/design-system.md §4 dice que .surface-card está 'duplicated in filters too' — verificado: filters.css no contiene el selector .surface-card; la nota está desactualizada.
- **[CSS / tokens]** docs/design-system.md §2.5 y el inventario de botones no advierten que .btn-cyan-soft-custom (definida en buttons.css) es inalcanzable: button.tag no mapea 'cyan-soft' en su <c:choose> y ningún JSP usa la clase cruda — es CSS muerto hoy.
- **[CSS / tokens]** docs/design-system.md §3 describe Manrope como cargada 'vía Bootstrap default + override en .text', pero no existe @font-face, <link> de Google Fonts ni archivo de fuente local en todo el proyecto — Manrope nunca se carga; el navegador usa el fallback (Avenir Next/Segoe UI/sans-serif del SO).
- **[CSS / tokens]** docs/design-system.md §3 lista .text-h1--hero como variante hero activa, pero no está referenciada en ningún JSP/tag (landing usa <paw:h1> sin variant='hero'); además si se activara, el orden de cascada en typography.css hace que .text-h1 (declarada después) pise font-size/font-weight/margin-bottom de la variante hero.
- **[CSS / tokens]** docs/design-system.md §8 dice 'no inventar breakpoints fuera de 991.98/575.98/900/600' pero navbar.css y dashboard.css ya usan 1280px, 767.98px, 480px, 360px y min-width:992px — la regla ya está rota en archivos hermanos.
- **[CSS / tokens]** docs/design-system.md §2.6/§4 diseño de border-radius no menciona el valor 0.375rem usado en pagination.css (.app-pagination .page-link) ni el uso mixto real de 999px/9999px que convive en el mismo codebase sin unificar.
- **[Componentes (tags)]** docs/design-system.md §6 dice 'Inventario completo (39 tags)' en el encabezado, pero el propio texto de la sección enumera 40 nombres distintos de tags en sus bullets (conteo verificado por extracción de todos los `` `*.tag` `` mencionados) — el número del encabezado ya está desalineado con su propio contenido, antes incluso de comparar contra el filesystem real.
- **[Componentes (tags)]** De los 54 archivos .tag reales, 14 no figuran en ningún bullet de §6: admin-report-item, admin-reports-list-modal, admin-tabs, availability-calendar, back-link, empty-state, expandable-text, notification-dot, page-header, review-card, selected-pickup-spot, share-link-modal, stat-card, time-wheel. Todos son componentes activos y usados (no basura) — el doc simplemente quedó desactualizado a medida que se agregaron features nuevas (admin, pickup spots, reviews con fotos, disponibilidad de solo-lectura) sin actualizar el inventario.
- **[Componentes (tags)]** docs/design-system.md §6 lista `location-card.tag` bajo 'Cards / displays' sin marcar que su prop `productCount` está muerta (bloque comentado + caller que nunca la pasa) — el doc no advierte de esta prop huérfana.
- **[Componentes (tags)]** docs/design-system.md §6 agrupa `product-attribute.tag`, `product-attributes-grid.tag` y `product-attribute-total.tag` juntos como 'attribute chips', pero no menciona que `product-attributes-grid` casi no se usa (1 vez) porque otra vista (rent/manage.jsp) reimplementa el mismo patrón a mano en 3 lugares en vez de usarlo — el doc no capura esta inconsistencia de adopción real del componente.
- **[JS / UX]** docs/design-system.md §9 menciona el spinner-en-submit y el copy-to-clipboard pero no documenta el bug de doble-carga de char-counter.js en head.jsp (J-2) ni la duplicación interna de char-counter.js (J-1) — el doc asume que el script se carga una sola vez.
- **[JS / UX]** docs/anti-patterns.md / docs/correcciones-cohorte.md §2.1 citan CatalogController.buildFilterQueryString como finding histórico de lógica de negocio en el controller; se verificó que ya NO existe en CatalogController.java — la construcción del query string de paginación ahora vive correctamente en catalog.jsp vía <c:url>/<c:param>. El fragmento §5 deja esto explícito para que el transfer-spec no reintroduzca la confusión de que el finding sigue abierto.
- **[JS / UX]** El enunciado de esta pieza dice '21 archivos' en assets/js/ — el directorio real tiene exactamente 15 archivos .js (verificado con ls). No hay divergencia de docs propiamente, pero se corrige el conteo en el fragmento para que quede trazable.
- **[i18n / a11y]** §9 'Focus visible' del design-system.md describe un patrón único como si fuera una regla global; en realidad está repetido por componente en ≥8 archivos CSS, sin regla :focus-visible global centralizada.
- **[i18n / a11y]** §10 'Touch targets: mínimo 44×44px... ya están dimensionados' — verificado que navbar.css usa 40px para el toggler/logo móvil, no 44px; la afirmación no se sostiene para ese elemento.
- **[i18n / a11y]** El doc de diseño no detalla i18n (delega correctamente a docs/views-and-jsp.md) — no hay contradicción, solo ausencia de detalle que este fragmento completa.
