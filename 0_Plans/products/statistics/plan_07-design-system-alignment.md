# Phase 7 — Design System alignment

> Part of the per-product statistics feature. See the parent plan at
> [`0_Plans/products/plan_provider-statistics.md`](../plan_provider-statistics.md) for full context.
> **Prerequisites:** Phases 1–6 (persistence, DTOs, service, controller, view, layout/i18n/tooltip refactor) are merged.

---

## Goal

Bring the statistics page into full compliance with [`docs/design-system.md`](../../../docs/design-system.md):

- Replace every HEX literal in `stats.css` with semantic tokens.
- Replace ad-hoc radius / shadow / transition values with the documented scale.
- Make `.stat-card` extend the canonical `.surface-card` instead of redefining it.
- Map raw font sizes to the typography scale (`.text-h*`, `.text-meta`, `.text-body`).
- Refine empty states, hover affordances, and focus rings so the page feels consistent with the rest of the app in **both** light and dark mode.

**Out of scope:** controller, service, DTO, or query changes. This is a view-layer polish pass only. The page's information architecture stays exactly as it is — only the visual chrome and CSS plumbing change.

---

## Audit — what's misaligned today

Running `grep -n "#[0-9a-fA-F]\{3,6\}\|0.15s\|0.75rem\|0.4rem\|rgba("` against `webapp/src/main/webapp/css/stats.css` surfaces these design-system violations (the design doc explicitly bans every item below):

| Line(s) | Violation | Design system rule | Section |
|---|---|---|---|
| `border-radius: 0.75rem` (L9) | Radius outside the set `{999px, 1.5rem, 1.1rem, 12px, 1rem}` | Surface card base uses `1.1rem` | §4.5 Border radius |
| `box-shadow: 0 1px 2px rgba(15, 23, 42, 0.04)` (L16) | Literal `rgba`; reinvents card shadow | Use `var(--shadow-card)` / `--shadow-card-hover` | §4.6 Shadows |
| `transition: ... 0.15s ease` (L17, L67) | Bespoke duration | Standard is `190–200ms ease` | §9 Animations |
| `box-shadow: 0 4px 12px rgba(15, 23, 42, 0.06)` (L22) | Literal `rgba` for hover | Hover shadow is `--shadow-card-hover` | §4.6 |
| `var(--color-X, #HEX)` fallbacks (L75–78, L104–107, L127, L129) | HEX literals as fallbacks | Tokens always exist; no fallbacks needed; **never** HEX in CSS | §2 Tokens / §12 Anti-patterns |
| `border-radius: 0.4rem` (L118) | Radius outside the set | Calendar cell should land on `12px` (compact) | §4.5 |
| `border-radius` on swatch `0.2rem` (L100) | Out-of-scale radius | Swatch should use `999px` (pill) or `12px` | §4.5 |
| `font-size: 0.75rem` on label/hint/cell (L44, L121) | Raw px-equivalent; should be `.text-meta` | Use typography classes via `<paw:p variant="meta">` or `.text-meta` | §3 |
| `font-size: 1.5rem` on value (L34) | Matches `.text-h3` by accident, not by token | Use `.text-h3` class | §3 |
| `font-size="9"` on SVG `<text>` (in `product.jsp`) | Bespoke axis size | Use the project's smallest typography (`0.75rem` ≈ 12px) and round to system value | §3 |
| `<rect class="stats-bar">` has no `rx`/`ry` | Raw rectangles | Cards/badges round; bars should match the calmer aesthetic | §1 identity |

Beyond CSS, the JSP currently:
- Does **not** use `.surface-card` for empty states (plain `<p>` placeholder), which makes the doughnut/chart empty-state feel orphaned visually.
- Renders the doughnut legend as a raw `<ul>` with bespoke flex layout — could reuse the `<paw:product-badge>` pill pattern for legend chips for cross-page consistency.
- Calendar heatmap uses `repeat(12, 1fr)` unconditionally → on mobile (320–400 px) the cells get cramped; no responsive collapse to e.g. 6×2.

---

## Phase A — Token migration in `stats.css`

Goal: zero HEX literals, zero raw `rgba`, transitions and radii on the documented scale, shadows from tokens only.

### Replacements (line-for-line)

```css
/* OLD (L8–23) */
.stat-card {
    background: var(--color-surface);
    border: 1px solid var(--color-border);
    border-radius: 0.75rem;
    padding: 1rem 1.25rem;
    /* … */
    box-shadow: 0 1px 2px rgba(15, 23, 42, 0.04);
    transition: border-color 0.15s ease, box-shadow 0.15s ease;
}
.stat-card:hover {
    border-color: var(--color-accent-border);
    box-shadow: 0 4px 12px rgba(15, 23, 42, 0.06);
}
```

```css
/* NEW — composes the canonical surface card */
.stat-card {
    background-color: var(--color-surface);
    border: 1px solid color-mix(in srgb, var(--color-accent) 22%, transparent);
    border-radius: 1.1rem;
    box-shadow: var(--shadow-card);
    padding: 1rem 1.25rem;
    display: flex;
    flex-direction: column;
    align-items: flex-start;
    gap: 0.25rem;
    height: 100%;
    transition: transform 200ms ease, box-shadow 200ms ease, border-color 200ms ease;
}
.stat-card:hover {
    transform: translateY(-2px);
    box-shadow: var(--shadow-card-hover);
    border-color: color-mix(in srgb, var(--color-accent) 40%, transparent);
}
```

### Drop the HEX fallbacks for doughnut + legend

```css
/* OLD */
.doughnut-slice--active   { stroke: var(--color-accent,  #4e9af1); }
.doughnut-slice--finished { stroke: var(--color-success, #43c97e); }
.doughnut-slice--expired  { stroke: var(--color-text-subtle, #adb5bd); }
.doughnut-slice--rejected { stroke: var(--color-danger,  #f87171); }

/* NEW — tokens always defined in colors.css, no fallback */
.doughnut-slice--active   { stroke: var(--color-accent); }
.doughnut-slice--finished { stroke: var(--color-success); }
.doughnut-slice--expired  { stroke: var(--color-text-subtle); }
.doughnut-slice--rejected { stroke: var(--color-danger); }
```

Same treatment for the four `.doughnut-legend__swatch--*` rules and the `.calendar-cell--active` background/border. **Result:** the doughnut and heatmap auto-recolor in dark mode without extra CSS.

### Transitions everywhere

`.stats-bar` currently uses `transition: fill 0.15s ease` → change to `200ms ease` and add a subtle hover affordance:

```css
.stats-bar {
    fill: var(--color-accent);
    transition: fill 200ms ease, transform 200ms ease;
    transform-origin: center bottom;
    rx: 3;                /* round bar tops to match the soft aesthetic */
}
.stats-bar:hover {
    fill: var(--color-accent-hover);
}
```

### Calendar cell + legend swatch radii

| Selector | Old radius | New radius | Rationale |
|---|---|---|---|
| `.calendar-cell` | `0.4rem` | `12px` (compact scale) | Matches `product-attribute` radius §4.5 |
| `.doughnut-legend__swatch` | `0.2rem` | `999px` (pill) | Visually reads as a colored dot, consistent with badge pills |

### Tooltip-attached focus ring

The current `:focus-visible` for tooltip cards (added in Phase 6) uses `outline: 2px solid var(--color-accent)`. Bump it to match the project standard from §9:

```css
.stat-card[data-bs-toggle="tooltip"]:focus-visible {
    outline: 3px solid color-mix(in srgb, var(--color-accent) 40%, white);
    outline-offset: 2px;
}
```

### Acceptance

- `grep -n "#[0-9a-fA-F]\{3,6\}\|rgba(\|0\.15s\|0\.4rem\|0\.75rem\s*\;\|0\.2rem" webapp/src/main/webapp/css/stats.css` returns **zero matches** (allowing for `0.75rem` only in padding/gap, never `border-radius`).
- Doughnut and heatmap colors come from tokens with no fallbacks.
- Hover on any stat card lifts it 2 px and deepens the shadow.

---

## Phase B — Typography classes inside `stat-card.tag`

The tag currently hardcodes raw font sizes. Map every text node to a typography class so the page inherits the project's tracking/weight/line-height automatically.

### `webapp/.../tags/stat-card.tag` changes

```jsp
<%-- OLD --%>
<div class="stat-card__value"><c:out value="${value}"/></div>
<div class="stat-card__label"><c:out value="${label}"/></div>
<c:if test="${not empty hint}">
    <div class="stat-card__hint"><c:out value="${hint}"/></div>
</c:if>

<%-- NEW: layer typography classes onto BEM elements --%>
<div class="stat-card__value text text-h3"><c:out value="${value}"/></div>
<div class="stat-card__label text text-meta"><c:out value="${label}"/></div>
<c:if test="${not empty hint}">
    <div class="stat-card__hint text text-meta"><c:out value="${hint}"/></div>
</c:if>
```

Then in `stats.css`, strip the redundant `font-size` declarations from `.stat-card__value`, `.stat-card__label`, `.stat-card__hint` — the typography classes provide them. Keep only the **color** overrides:

```css
.stat-card__value { color: var(--color-text);        line-height: 1.2; }
.stat-card__label { color: var(--color-text-muted); }
.stat-card__hint  { color: var(--color-text-subtle); }
```

### Acceptance

- All text in `.stat-card` matches the typography scale (`.text-h3` / `.text-meta`).
- The icon `.stat-card__icon` stays `1.25rem` (it's an icon font size, not body text — exempt from the scale).
- Removing the explicit `font-size` from value/label/hint does not change their rendered size by more than 1 px (confirms the typography scale was matching by accident).

---

## Phase C — Doughnut chart refinement

The doughnut is functionally correct after the Phase 6 dasharray fix. This phase polishes it visually.

### 1. Wrap in a `.surface-card`

Today the SVG floats inside `.stats-section`. Put it inside a `.surface-card` so it shares the same elevation as the stat cards — visually anchors the chart on the page.

```jsp
<%-- product.jsp, doughnut section --%>
<section class="stats-section">
    <spring:message code="productStats.chart.rentStatus" var="doughnutTitle"/>
    <paw:h2 text="${doughnutTitle}" cssClass="mb-3"/>

    <div class="surface-card p-4 doughnut-card">
        <c:choose>
            <c:when test="${stats.totalRents == 0}">
                <paw:p text="${noDataText}" cssClass="stats-section__empty mb-0"/>
            </c:when>
            <c:otherwise>
                <div class="doughnut-card__chart">
                    <svg viewBox="0 0 100 100" role="img" aria-label="${doughnutTitle}"
                         class="doughnut-svg">
                        <!-- circles, unchanged -->
                    </svg>
                </div>
                <ul class="doughnut-legend">
                    <!-- legend items, see step 2 -->
                </ul>
            </c:otherwise>
        </c:choose>
    </div>
</section>
```

CSS (in `stats.css`):

```css
.doughnut-card {
    display: grid;
    grid-template-columns: minmax(180px, 240px) 1fr;
    gap: 1.5rem;
    align-items: center;
}
.doughnut-card__chart { max-width: 240px; }
.doughnut-svg        { width: 100%; height: auto; }

@media (max-width: 575.98px) {
    .doughnut-card { grid-template-columns: 1fr; }
    .doughnut-card__chart { margin: 0 auto; }
}
```

### 2. Legend chips reuse the badge aesthetic

Render each legend item as a pill so it matches `product-badge.tag` visually:

```jsp
<li class="doughnut-legend__item text text-meta">
    <span class="doughnut-legend__swatch ${swatchClass}" aria-hidden="true"></span>
    <span class="doughnut-legend__label"><c:out value="${slice.label}"/></span>
    <span class="doughnut-legend__count">
        <c:out value="${slice.count}"/> (<c:out value="${slice.percent}"/>%)
    </span>
</li>
```

CSS additions:

```css
.doughnut-legend {
    list-style: none;
    padding: 0;
    margin: 0;
    display: flex;
    flex-direction: column;
    gap: 0.5rem;
}
.doughnut-legend__item {
    display: grid;
    grid-template-columns: auto 1fr auto;
    align-items: center;
    gap: 0.5rem;
    padding: 0.25rem 0.5rem;
    border-radius: 999px;
    background-color: var(--color-surface-muted);
}
.doughnut-legend__count { color: var(--color-text-muted); }
```

### 3. Stroke width as a CSS variable (optional)

The SVG hard-codes `stroke-width="20"`. Move it to CSS for consistency with the rest of the styling — leaves the markup pure:

```css
.doughnut-svg circle { stroke-width: 20; }
```

Then drop `stroke-width="20"` from the JSP.

### Acceptance

- Doughnut sits inside a `.surface-card` with the same elevation as the stat cards above.
- On mobile the chart stacks above the legend.
- Legend items render as soft pills, not naked text.

---

## Phase D — Bar charts polish

After Phase 6 the views/revenue charts are responsive and side-by-side. Two refinements remain.

### 1. Wrap each chart in `.surface-card`

Same treatment as the doughnut — each `col-12 col-lg-6` gets a `.surface-card` wrapper so the row reads as two anchored cards rather than two floating SVGs.

```jsp
<div class="col-12 col-lg-6">
    <paw:h2 text="${viewsTitle}" cssClass="mb-3"/>
    <div class="surface-card p-3">
        <c:choose>
            <c:when test="${stats.totalViews == 0}">
                <paw:p text="${noDataText}" cssClass="stats-section__empty mb-0"/>
            </c:when>
            <c:otherwise>
                <svg class="stats-chart" viewBox="0 0 480 220"
                     preserveAspectRatio="xMidYMid meet"
                     role="img" aria-label="${viewsTitle}">
                    <!-- bars unchanged -->
                </svg>
            </c:otherwise>
        </c:choose>
    </div>
</div>
```

### 2. Add a horizontal baseline + axis grid (subtle)

```jsp
<svg class="stats-chart" viewBox="0 0 480 220" ...>
    <line class="stats-chart__baseline" x1="0" y1="180" x2="480" y2="180"/>
    <!-- bars -->
    <!-- month labels -->
</svg>
```

```css
.stats-chart__baseline {
    stroke: var(--color-border);
    stroke-width: 1;
}
.stats-chart text {
    font-size: 0.75rem;              /* matches .text-meta */
    fill: var(--color-text-muted);
}
```

Then remove the `font-size="9"` literal from each `<text>` in the JSP — the CSS rule covers them.

### Acceptance

- Both monthly charts visually anchored as cards matching the doughnut.
- Months axis text uses `--color-text-muted`, not the default black.
- A subtle horizontal baseline appears under every bar regardless of data shape.

---

## Phase E — Calendar heatmap refinement

### Responsive collapse

Replace the unconditional 12-column grid:

```css
/* OLD */
.calendar-heatmap {
    display: grid;
    grid-template-columns: repeat(12, 1fr);
    gap: 0.5rem;
}

/* NEW — collapses on mobile */
.calendar-heatmap {
    display: grid;
    grid-template-columns: repeat(12, 1fr);
    gap: 0.5rem;
}
@media (max-width: 575.98px) {
    .calendar-heatmap { grid-template-columns: repeat(6, 1fr); }
}
```

### Cell alignment with the scale

```css
.calendar-cell {
    border: 1px solid var(--color-border);
    border-radius: 12px;            /* compact scale */
    padding: 0.5rem 0.25rem;
    text-align: center;
    color: var(--color-text-muted);
    background-color: var(--color-surface-muted);
    transition: transform 200ms ease;
}
.calendar-cell:hover { transform: translateY(-1px); }

.calendar-cell--active {
    background-color: var(--color-success);
    color: var(--color-text-on-accent);
    border-color: var(--color-success);
}
```

### Localised month label

Currently `<c:out value="${m}"/>` prints the enum name (`JANUARY`, etc.). Replace with the 3-letter localised abbreviation reused from the bar chart:

```jsp
<div class="${cellClass}">
    <c:out value="${fn:substring(m, 0, 3)}"/>
</div>
```

(In a follow-up we could wire a `DateTimeFormatter.ofPattern("MMM", locale)` via a controller-side preformatted map for fully-localised month names. Out of scope for this phase.)

### Acceptance

- On mobile the heatmap renders as 2 rows of 6 cells.
- Active months use `--color-success` directly (no HEX), the same token used for `success` UI everywhere else.

---

## Phase F — Empty states

Today an empty section renders just `<p class="stats-section__empty">Sin datos aún</p>`. The new contract is a `.surface-card` with an icon + the text, so empty states have parity with populated states.

### Reusable inline pattern

For each `<c:when test="${... == 0}">` branch, replace with:

```jsp
<div class="surface-card surface-card--empty p-4 text-center">
    <i class="bi bi-bar-chart-line stats-empty__icon" aria-hidden="true"></i>
    <paw:p text="${noDataText}" cssClass="text-meta mb-0"/>
</div>
```

(Choose the icon per chart: `bi-bar-chart-line` for views, `bi-currency-dollar` for revenue, `bi-pie-chart` for the doughnut. The icon classes are already loaded via Bootstrap Icons.)

### CSS

```css
.surface-card--empty {
    display: flex;
    flex-direction: column;
    align-items: center;
    gap: 0.5rem;
    color: var(--color-text-muted);
}
.stats-empty__icon {
    font-size: 1.75rem;
    color: var(--color-text-subtle);
}
```

### Acceptance

- A product with zero rents/views/reviews shows three identical empty-state cards (one per chart) instead of bare italic paragraphs.
- Each empty card uses tokens; no HEX, no inline `style=`.

---

## Phase G — Page hierarchy & section spacing

### Hero band

Today the header is just an `<paw:h1>` + a one-line subtitle. Wrap it in a refined hero band consistent with other pages (e.g. `dashboard.jsp` / `my-listings`):

```jsp
<div class="mb-4 stats-hero">
    <paw:h1 cssClass="stats-hero__title mb-2"><c:out value="${pageTitle}"/></paw:h1>
    <paw:p text="${subtitle}" cssClass="text-subtitle stats-hero__subtitle"/>
    <div class="stats-hero__crumbs text-meta">
        <c:url var="backUrl" value="/products/${stats.productId}"/>
        <a href="${backUrl}" class="stats-hero__back">
            <i class="bi bi-arrow-left me-1" aria-hidden="true"></i>
            <spring:message code="productStats.back.toProduct"/>
        </a>
    </div>
</div>
```

CSS:

```css
.stats-hero { padding-bottom: 0.5rem; border-bottom: 1px solid var(--color-border); }
.stats-hero__back  { color: var(--color-accent); text-decoration: none; }
.stats-hero__back:hover { color: var(--color-accent-hover); text-decoration: underline; }
```

### New i18n key

Add to all four `messages*.properties` (default es, en, fr, plus `messages_es.properties` if it overrides):

```
productStats.back.toProduct=Volver al producto         (default / es)
productStats.back.toProduct=Back to product             (en)
productStats.back.toProduct=Retour au produit           (fr)
```

### Section spacing rationalisation

Currently every block is `<section class="stats-section">` with `margin-bottom: 2.5rem`. The design doc prefers reusing `.section-secondary` for body bands. Decision tree:

- The whole page is already inside one `<section class="section-secondary">` — keep that.
- The inner `stats-section` margin is fine because it controls inter-block spacing **within** the outer band.
- **No change needed** at this layer; documenting so future refactors don't reintroduce double `.section-secondary` wrapping by accident.

### Acceptance

- The hero band has the same visual weight as the dashboard's hero.
- "Back to product" link returns the user to `/products/{id}` with the correct i18n.

---

## Phase H — Dark mode pass

After Phases A–G the page should auto-adapt to dark mode because every color reads from a semantic token. Validate with a manual sweep:

1. `mvn jetty:run` → open `/products/15/stats`.
2. Click the theme toggle.
3. Confirm each element:
   - `.stat-card` background is dark surface; borders soften.
   - Doughnut slices stay vibrant (the dark variants of `--color-accent`, `--color-success`, `--color-danger`, `--color-text-subtle` are tuned for contrast — verify by sight).
   - Bar chart axis text remains readable (`--color-text-muted` in dark = lighter grey).
   - Calendar cells: active cells (success) and inactive cells (surface-muted) keep enough contrast.
   - Tooltips: Bootstrap's tooltip uses its own colours, but verify against the dark backdrop. If contrast fails, add a one-line override using `--color-text-on-accent` for the tooltip body in `stats.css`.
4. Open DevTools → Lighthouse → Accessibility audit. Score should stay ≥ 95 in both themes.

If any element fails contrast, the fix is **token-level** in `colors.css`, not a one-off override in `stats.css`.

---

## Implementation order

A → B → C → D → E → F → G → H. Each phase is independently shippable and verifiable. Strongly recommended order because:

- A unblocks B (tokens before typography removals).
- C–F all depend on the post-A clean baseline.
- G is markup-only and isolated.
- H is a final QA pass.

---

## Files touched (full list)

| File | Phase(s) |
|---|---|
| `webapp/src/main/webapp/css/stats.css` | A, B, C, D, E, F, G |
| `webapp/src/main/webapp/WEB-INF/tags/stat-card.tag` | B |
| `webapp/src/main/webapp/WEB-INF/views/statistics/product.jsp` | C, D, E, F, G |
| `webapp/src/main/resources/i18n/messages.properties` | G (1 new key) |
| `webapp/src/main/resources/i18n/messages_en.properties` | G |
| `webapp/src/main/resources/i18n/messages_fr.properties` | G |

No controller / service / model / SQL changes.

---

## Verification

```bash
mvn clean package -DskipTests
cd webapp && mvn jetty:run
```

Then manually for **both** light and dark:

1. `/products/15/stats` renders without regressions on desktop ≥ 1280 px.
2. Resize across 575.98 px and 991.98 px — every breakpoint behaves as documented.
3. Hover each stat card → lift + shadow growth, transition feels matched to the rest of the app.
4. Empty product (use a product with no rents) → three empty-state cards render with icons.
5. View source: `grep -E "#[0-9a-fA-F]{3,6}|rgba\(" webapp/src/main/webapp/css/stats.css` returns nothing.
6. Lighthouse Accessibility ≥ 95.
7. The "Back to product" hero link returns to `/products/15`.

---

## Rationale — why this is worth doing now

- **Trust.** A stats page that looks orphaned from the rest of the app makes the data feel less reliable. Token alignment is the cheapest way to fix that perception.
- **Dark mode.** The HEX fallbacks in the current `stats.css` would survive even if `--color-success` got tuned in `colors.css` — so we have a silent bug where light-mode tuning won't propagate.
- **Maintainability.** Removing all the bespoke values means future design-system tweaks (border-radius scale, shadow depth, accent hue) will automatically flow through the stats page with zero re-work.
- **Cátedra-graded items.** The design doc anti-patterns (HEX, `!important`, raw `rgba`, off-scale radii) are flagged in `docs/anti-patterns.md` as graded errors. This plan removes every instance from `stats.css`.
