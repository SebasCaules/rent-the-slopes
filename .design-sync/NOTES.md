# design-sync — repo-specific notes (Rent The Slopes)

## Shape of this sync (unusual — read first)

- The repo is a Java/JSP Spring MVC app with NO JS package. The design system lives as
  29 CSS files (`webapp/src/main/webapp/css/`) + 54 JSP custom tags (`WEB-INF/tags/`).
- The synced package is a **React port authored for this sync**: `.design-sync/rts-react/`
  (pkg `rts-design-system`, global `RTS`). The port follows
  `0_Plans/rest-migration/final/03-frontend-design-system.md` (verified SSOT of the front:
  tokens, 54 tags → React props, JS behavior contracts) and `rts-react/PORT_GUIDE.md`.
- **CSS is never forked**: `rts-react`'s build (`npm run build`) re-copies
  `webapp/src/main/webapp/css/*.css` into `src/styles/rts/` on every build (sync-assets.mjs).
  If the app's CSS changes, a plain rebuild picks it up.
- Bootstrap 5.3.8 + bootstrap-icons 1.11.3 are vendored from npm (same versions head.jsp
  loads from CDN). Bootstrap JS is NOT shipped — modals/collapse/dropdowns are React state.
- Manrope: the JSP app declares it but never loads it (03 doc §2.1). Per decision D-26
  (04-frontend-transfer-spec.md), the port ships it for real: variable woff2 (latin +
  latin-ext) fetched from Google Fonts v20, self-hosted in `src/styles/fonts/`.

## Build / converter

- Build: `cd .design-sync/rts-react && npm run build` (sync-assets + tsc → dist/ + d.ts).
- Converter: `--entry .design-sync/rts-react/dist/index.js`,
  `--node-modules .design-sync/rts-react/node_modules`.
- Playwright for the render check: `playwright@1.58.0` installed in `.ds-sync/` matches the
  machine's cached chromium-1208 (`~/.cache/ms-playwright`). Verified launch OK.

## Port decisions (apply to future components too)

- Props keep the tag's names; `cssClass` → `className`; image-ID lists → `imageUrls: string[]`.
- Tags that resolved `<spring:message>` internally → prop with the Spanish default from
  `webapp/src/main/resources/i18n/messages.properties` (app default locale).
- Domain objects → minimal local interfaces with only the fields the tag reads.
- Known intentional JSP quirks preserved: heading body-fallback only on H1; Price and
  RentTotalPrice stay separate components (the 03 doc suggests collapsing them — not done,
  fidelity first).
- `data-*` policy applied: kept only where CSS selects them (verified per component —
  `data-char-wrap`/`data-char-input` (forms.css), `data-bs-toggle="tooltip"` on StatCard
  (stats.css `cursor:help`), `data-tip-light/dark` on ThemeToggle (navbar.css `attr()`),
  `#rts-toast-container` id (toast.css)); all pure JS hooks dropped.
- Wave-1 port deviations worth knowing (each verified deliberate):
  - Footer inlines the `<p class="text text-body ...">` markup instead of importing `P`
    (markup identical; written before `P` existed).
  - ThemeToggle flips `data-theme` on `documentElement` but does NOT persist to
    `localStorage['rts-theme']` (head.jsp's job in the JSP app).
  - SearchBar/Pagination take `action?`/`pageHref?` props instead of hardcoded app URLs.
  - ShareLinkModal keeps the page-JS runtime inline style (`color: var(--color-success)`)
    on the copied-state icon for DOM fidelity.
  - LocationCard omits the dead `productCount` prop (rendering block commented out in the tag).
  - RentStatusBadge uses a typed exhaustive Record (no silent `pending` fallback).
  - Calendars: no position:fixed floating-portal variant (popover renders in flow);
    `onChange` NOT fired on mount (the tag dispatched `calendar:change` on init);
    AvailabilityCalendar mode is an explicit `mode` prop instead of startName-presence.
  - TimeWheel: from<to pairing via `min`/`max` props (parent wires the pair); minute step 1.

## Autoría de previews — reglas aprendidas (aplican a cualquier re-sync)

- **Un PNG en blanco casi nunca es un fallo de render: es contraste.** `H1 variant="hero"`
  usa `color: var(--color-text-on-accent)` (#fff) — invisible sobre superficie clara. Toda
  variante cuyo `color` dependa del fondo se previsualiza sobre una banda del token real
  (`background: var(--color-accent)`). Chequeo barato: `grep` la clase en `_ds_bundle.css`.
- **Componentes que se auto-posicionan `absolute` necesitan un ancestro posicionado Y
  shrink-to-fit.** `NotificationDot` (las 3 variantes, no solo `corner`) y
  `RentStatusBadge` (`.rent-status-badge-anchor`) se pinnean a `top/right: 0`. Un flex item
  estirado (`align-items: stretch`) los manda al borde de la página: usar
  `alignItems: 'flex-start'`.
- **Los modales necesitan un "stage" en el preview.** `.modal` y `.modal-backdrop` son
  `position: fixed`: dentro de una card se resuelven contra el viewport y se escapan (la
  captura sale gris plano = solo backdrop). Un ancestro con `transform: translateZ(0)` se
  vuelve el bloque contenedor y el diálogo renderiza en su lugar — mismo markup, mismo CSS.
  Los 5 previews de modales llevan un `Stage` local (no exportado por el paquete).
- **Las fechas de los calendarios se calculan con `new Date()`, nunca hardcodeadas.** El reloj
  del capture no es el de hoy y los calendarios abren en el mes corriente: un rango fijo
  cae en un mes fuera de pantalla y la grilla sale vacía. Offsets ≤ 28 para que existan en febrero.
- **`DateRangePicker` solo monta el popover al hacer click** → una hoja estática solo puede
  graduar el control cerrado. Para graduar la grilla usar `AvailabilityCalendar` (inline).
- **`viewport` en `cfg.overrides` NO es neutral al stamp** (a diferencia de `cardMode` /
  `primaryStory`): agregarlo después del build que estampó invalida los grade keys y
  `preview-rebuild` aborta con `[CONFIG_STALE]`. Definir viewports **antes** del build, o
  correr un `package-build.mjs` completo después de tocarlos.
- **Composiciones altas se recortan al viewport de card (900x700 por defecto).**
  `ProductDetailsFields` (form de publicación entero) necesita `viewport: "900x2600"`.
  `Navbar` necesita ancho ≥992px (`1280x760`) o Bootstrap lo colapsa a hamburguesa: es una
  media query, un wrapper ancho no la dispara.
- **`PriceSummary` ya antepone `currencySymbol`** — pasar los montos sin símbolo.
- **`ProductImagesSection` deriva el nombre del archivo de la URL**, así que los data-URI de
  preview muestran `svg+xml,%3Csvg...` en el chip. Cosmético e inevitable (no hay canal de nombre).

## Known render warns (triaged — no son hallazgos nuevos)

- `[GRID_OVERFLOW] ConfirmModal / FeedbackModal: escape (fixed/portal)` — el detector ve el
  `position: fixed` del modal aunque el `Stage` lo contiene. Verificado por screenshot: ambas
  celdas renderizan correctamente en `cardMode: column`. No aplicar el remedio `single`
  (perdería una celda por card).
- `[FONT_MISSING] "Avenir Next", "Twemoji Mozilla"` — son fallbacks de sistema declarados en
  `typography.css`, no fuentes de marca. Suprimidos vía `cfg.runtimeFontPrefixes`.
- `tokens: N defined, M referenced (3 missing, below threshold)` — informativo.

## Hallazgos sobre la app (NO aplicados)

Portar los tags y renderizar cada componente aislado expuso 10 bugs/deuda de `webapp/`.
Backlog completo con evidencia y fix propuesto:
`0_Plans/design-sync/plan_hallazgos-app-desde-design-sync.md` (registrado en CATALOG.md).
El más grave (A-01): `rent-action-panel.tag` no tiene rama para `RETURNED`/`RETURN_LATE`, así
que una reserva devuelta muestra "Reserva cancelada" a ambas partes. **El port React sí lo
arregla** (`RentActionPanel.tsx`, mensajes `returnedTitle`/`returnLateTitle`) — es la única
divergencia deliberada de comportamiento respecto del JSP, porque un design system no puede
entregar esa card.

## Auditoría 2026-07-25 (Fable 5, checklist A→G del handoff) — resultado y ajustes

Checklist completo en verde: scope limpio (solo `CATALOG.md` registrando los docs, esperado),
54/54 previews+grades sin `needs-work`, honestidad de grades verificada contra recaptura fresca
(contact sheets + 10 hojas individuales; los grades de Opus corresponden a lo que se ve),
bundle exit 0 (los 2 `GRID_OVERFLOW` ya estaban triaged acá arriba), proyecto remoto íntegro
(ancla `styleSha`/`bundleSha12` reproducida byte a byte por un rebuild local; `_ds_manifest.json`
y `_adherence.oxlintrc.json` remotos son artefactos de la plataforma, no huérfanos;
`_ds_needs_recompile` lo consume la plataforma tras recompilar). Fidelidad muestreada con 7
agentes (ProductCard, RentCard, ProductDetailsFields, Navbar, ReviewCard, ImageGallery,
RentActionPanel) contra los `.tag`.

**Fixes aplicados y re-subidos (2026-07-25):**
- `conventions.md`: `--color-under-review` solo tiene variante `-text` (no `-soft`/`-border`
  como decía la tabla de Status — el resto de tokens/clases/props citados verifican todos).
- `RentCard`: `periodText` (string pre-formateado) → `periodFromText`/`periodToText` — el tag
  renderiza los labels `rentCard.from`/`to` en peso normal y solo las fechas en `<strong>`,
  irreproducible con un string único. **Cambio de contrato**: re-capturado y re-graduado.
- `RentCard`: `detailHref` con default `'#'` en los 3 anchors; CTA "Dejar reseña" ahora es
  `<a href="#">` (click prevenido) en vez de `<a>` sin href (focuseable).
- `ProductCard`: en owner mode el `<a.product-card>` llevaba `href={undefined}` → no
  focuseable y la rama `:focus-visible` de cards.css (edit-overlay) quedaba inalcanzable por
  teclado. Ahora `href='#'` + `preventDefault` antes de `onEdit`.
- `ProductDetailsFields`: `locationRequestHref`/`profileHref` (×2) con default `'#'`.

**Desviaciones detectadas y aceptadas (documentadas, NO son bugs a re-litigar):**
- `ImageGallery` agrega `aria-current` al thumb activo (aditivo, a11y; ningún CSS lo selecciona).
- `ProductCard`: `conditionName`/`price` opcionales con guard (estados imposibles en el JSP —
  defensividad de API de props, no pérdida de rama).
- `RentCard`: ítem del kebab como `button.dropdown-item` (consistente con el dropdown de
  ProductCard, ya adjudicado); botones Aceptar/Rechazar sin `<form>` wrapper (el CSS no
  selecciona `form`, el grid preserva 2 hijos; el estado lo posee el padre en React).
- `RentActionPanel`: clases `status-card--stack`/`bi-envelope-fill` no portadas — solo existen
  en ramas legacy INALCANZABLES del tag (el `c:when` externo de PAYMENT_ACCEPTED siempre matchea
  antes; tag:601-637 es código muerto). El visor de comprobante no tiene click-para-ampliar
  (`openPaymentLightbox`): el overlay vive en `rent-manage.jsp`, fuera del tag — el componente
  aislado no podría abrirlo. El CTA de reseña se muestra en TODOS los terminales del renter con
  `canReview` (extensión deliberada del fix A-01; en el JSP vivo el botón solo existía en la
  rama muerta).
- `ProductDetailsFields`: la celda de Ubicación separa el chip del `.publish-field` (ningún
  selector los acopla); el `<form:hidden currency>` de la rama read-only se omite (el estado del
  form lo posee el padre); el horario de pickup spots usa el template `${from} – ${to}` fijo
  (coincide con `product.pickupSpots.schedule` de messages.properties, único string no
  overrideable vía `messages`); `maxLength=1000` de descripción corrige un EL vacío latente del
  tag (`${descriptionMaxLength}` nunca se define).
- Claims de agentes REFUTADOS al verificar bytes (no re-reportar): los separadores de
  contraparte en `RentCard` y de nombre/apellido en `Navbar` YA eran ` ` (el "espacio
  normal" del reporte era un error de lectura); la única diferencia de Navbar (nbsp condicional
  vs incondicional con surname vacío) es invisible y se deja como está.
- La nota del grade de Footer referencia `learnings/chrome.md #3`: ese archivo se foldeó al
  backlog como A-02 (contraste del copyright) — la referencia es histórica, no un learning perdido.

## Sesión 2026-07-24 — corte de modelo a mitad del run

- El run arrancó en **Fable 5** y se cortó por límite de uso durante la etapa de previews
  (los 7 agentes de autoría murieron; 33 archivos de preview quedaron escritos pero **sin
  verificar**). El usuario cambió a **Opus 5** y el trabajo siguió ahí: 21 previews nuevos +
  verificación/grade de los 33 previos + conventions + upload final.
- Handover de auditoría para revisar lo de Opus con Fable 5:
  `0_Plans/design-sync/HANDOFF_2026-07-24_revision-fable5.md` (registrado en CATALOG.md).

## Re-sync risks — qué puede quedar stale sin que nadie se entere

- **El CSS se re-copia en cada build, el port React NO se regenera.** Si alguien edita un
  `.tag` (markup, clases, props), el componente React queda desactualizado en silencio: nada
  lo detecta. Antes de un re-sync, revisar `git log --since=<último sync> -- webapp/src/main/webapp/WEB-INF/tags/`
  y re-portar a mano lo que cambió. Lo mismo para claves i18n que el port embarca como defaults
  en español (si cambia el texto en `messages.properties`, el default del componente miente).
- **Divergencia deliberada viva:** `RentActionPanel` React tiene ramas `RETURNED`/`RETURN_LATE`
  que el JSP no tiene (bug A-01 del backlog). Si algún día se arregla el tag, revisar que el
  copy coincida; si no, la divergencia sigue siendo correcta a propósito.
- **Datos inlineados en los previews** (precios, direcciones de pickup, emails, CBU de ejemplo)
  son inventados y no se sincronizan con nada. No son un riesgo de corrección, sí de realismo si
  el dominio cambia (ej. si se agregan monedas o estados de reserva nuevos).
- **`RentStatusBadge` y `RentActionPanel` codifican los 12 valores de `RentStatus`.** Un estado
  nuevo en el enum del backend no rompe el build del port (son uniones de strings propias) pero
  deja el componente incompleto. Chequear `models/.../RentStatus.java` en cada re-sync.
- **Fuentes:** Manrope se bajó de Google Fonts v20 en 2026-07-24 y vive versionada en
  `.design-sync/rts-react/src/styles/fonts/`. No se re-descarga; si Google publica otra versión,
  no pasa nada (la copia local manda).
- **Toolchain asumido:** node v23.10, `playwright@1.58.0` contra `chromium-1208` cacheado en
  `~/.cache/ms-playwright`. En otra máquina hay que re-resolver ese par (ver "Build / converter").
- **Verificado solo por screenshot estático.** Nada de lo interactivo (drag del TimeWheel, abrir
  el popover del DateRangePicker, hover de rango en calendarios, toggles) se ejerció. Si un
  re-sync toca esos componentes, la hoja no lo va a delatar.
- **`_ds_sync.json` es el ancla de verificación** y vive en el proyecto subido, no en git. Si el
  proyecto se borra o se re-crea, el próximo sync re-verifica los 54 desde cero.
