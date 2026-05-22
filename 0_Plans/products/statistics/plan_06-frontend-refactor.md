# Phase 6 — Frontend refactor (layout, i18n, card tooltips)

> Part of the per-product statistics feature. See the parent plan at
> [`0_Plans/products/plan_provider-statistics.md`](../plan_provider-statistics.md) for full context.
> **Prerequisites:** Phase 5 (initial view) is complete and live on `/products/{id}/stats`.
>
> **Status:** _Draft v1 — additional requirements pending from product owner. Sections marked
> `<!-- TBD -->` are open and will be expanded as more requirements are received._

---

## Goal

Polish the statistics page along three independent axes:

1. **Layout** — render the "Vistas por mes" and "Ingresos por mes" bar charts side-by-side
   on desktop so the trends can be compared at a glance.
2. **i18n** — finish the translation matrix. `messages_fr.properties` currently has **zero**
   `productStats.*` keys (the page falls back to Spanish when locale is French). Verify
   `es`/`en` coverage at the same time and add anything missing.
3. **Per-card explanations** — show a tooltip with a plain-language explanation when the
   user hovers (desktop) or taps (mobile) a stat card, so non-technical providers
   understand each metric without external docs.

None of these change the service layer, the DTO, or the controller — they are pure
view-layer work.

---

## Phase A — Side-by-side bar charts

### Current layout (from `webapp/.../views/statistics/product.jsp`)

```jsp
<section class="stats-section">
    <paw:h2 text="${viewsTitle}" cssClass="mb-3"/>
    <!-- views chart -->
</section>

<section class="stats-section">
    <paw:h2 text="${revTitle}" cssClass="mb-3"/>
    <!-- revenue chart -->
</section>
```

Both sections are full-width `<section class="stats-section">`, so they stack vertically.

### Target layout

Wrap both `<section>`s in a `<div class="row g-3">` and give each one `col-12 col-lg-6`.
Result: stacked on mobile/tablet, side-by-side from the `lg` breakpoint (≥ 992 px).

```jsp
<div class="row g-3 stats-section">
    <div class="col-12 col-lg-6">
        <paw:h2 text="${viewsTitle}" cssClass="mb-3"/>
        <c:choose>
            <c:when test="${stats.totalViews == 0}">
                <p class="stats-section__empty"><c:out value="${noDataText}"/></p>
            </c:when>
            <c:otherwise>
                <svg class="stats-chart" width="480" height="220" viewBox="0 0 480 220"
                     role="img" aria-label="${viewsTitle}"
                     preserveAspectRatio="xMidYMid meet">
                    <!-- bars -->
                </svg>
            </c:otherwise>
        </c:choose>
    </div>

    <div class="col-12 col-lg-6">
        <paw:h2 text="${revTitle}" cssClass="mb-3"/>
        <!-- revenue chart, same structure -->
    </div>
</div>
```

### SVG sizing

The current SVG uses fixed `width="480"`. When the column is < 480 px wide (likely at
`col-lg-6` on a 1280 px viewport: ~590 px column minus padding), the SVG will overflow.

Update both `<svg>` tags:

```jsp
<svg class="stats-chart"
     viewBox="0 0 480 220"
     preserveAspectRatio="xMidYMid meet"
     role="img" aria-label="${viewsTitle}">
```

Remove the literal `width` / `height` and let CSS drive the size:

In `webapp/.../css/stats.css` update:

```css
.stats-chart {
    display: block;
    width: 100%;
    max-width: 480px;     /* don't blow up beyond the original design */
    height: auto;
}
```

This keeps the existing single-column rendering intact (max-width caps it at 480 px) but
lets the SVG shrink gracefully when two charts share a row.

### Acceptance

- Desktop (≥ 992 px): both charts visible at the same vertical level.
- Mobile (< 992 px): charts stacked, no horizontal overflow.
- The doughnut, calendar heatmap, and reviews-and-loyalty sections below remain
  full-width — only the two monthly charts move into the shared row.

---

## Phase B — i18n completion

### Audit step

Before editing, run this from the repo root to confirm gaps:

```bash
for f in messages.properties messages_es.properties messages_en.properties messages_fr.properties; do
    echo "=== $f ==="
    grep -c "^productStats\." webapp/src/main/resources/i18n/$f
    grep -c "^productCard\.stats=" webapp/src/main/resources/i18n/$f
done
```

Expected before the fix:

| File | `productStats.*` count | `productCard.stats` present |
|---|---|---|
| `messages.properties` (es default) | 19 | yes |
| `messages_es.properties` | 0 (inherits from default — OK per project convention, may stay empty) | n/a |
| `messages_en.properties` | 19 | yes |
| `messages_fr.properties` | **0** ← bug | **no** ← bug |

### Action — populate French

Append a `## Statistics` section to `webapp/src/main/resources/i18n/messages_fr.properties`
with the same key list that lives in `messages.properties` / `messages_en.properties`.
Match the formal register used elsewhere in the file (e.g. `Réinitialiser`, `Réactiver`).

Suggested translations (translator to confirm):

```properties
## Statistics
productCard.stats=Statistiques
productStats.title=Statistiques du produit
productStats.subtitle.for=Statistiques pour « {0} »
productStats.noData=Aucune donnée pour le moment
productStats.empty.value=—
productStats.section.reviews=Avis et fidélité
productStats.card.totalRents=Locations terminées
productStats.card.revenue=Revenus
productStats.card.totalViews=Vues totales
productStats.card.identifiedViewers=Visiteurs uniques
productStats.card.conversion=Taux de conversion
productStats.card.avgRating=Note moyenne
productStats.card.reviewCount=Avis
productStats.card.avgDuration=Durée moyenne (jours)
productStats.card.repeatRenters=Locataires récurrents
productStats.chart.rentStatus=Statut des locations
productStats.chart.viewsByMonth=Vues par mois
productStats.chart.revenueByMonth=Revenus par mois
productStats.heatmap.title=Mois avec locations (année en cours)
productStats.tooltip.month={0} : {1}
```

### Action — verify Spanish coverage

Per `docs/views-and-jsp.md`, `messages_es.properties` is expected to exist (it does) but
may stay empty when the default `messages.properties` is already in Spanish. Confirm
that's the case: open `messages_es.properties` and ensure no half-translated section is
silently overriding the default with placeholders.

### Action — manual locale walk

For each of `es`, `en`, `fr`:

1. Switch the UI language using the lang toggle in the navbar.
2. Visit `/products/{id}/stats` for the seeded product (15).
3. Open DevTools → Network → reload, search the rendered HTML for any literal `???` or
   raw key like `productStats.card.conversion` — these are the canonical "missing key"
   markers from Spring's `MessageSource`.

### Acceptance

- All 19 `productStats.*` keys + the `productCard.stats` key resolve in every supported
  locale.
- No raw keys visible on the page in any locale.

---

## Phase C — Card explanations on hover/tap

### UX behaviour

- **Desktop**: hovering a stat card shows a Bootstrap tooltip with a one-sentence
  explanation. Disappears on mouse-out.
- **Mobile / touch**: tapping a card opens the tooltip; tapping anywhere else dismisses
  it. (Bootstrap's default `trigger: "hover focus"` already covers focus-by-tap on iOS
  and most Android browsers — confirm during verification.)
- The card itself stays read-only — no click action besides the tooltip.

### Implementation strategy

Reuse the existing Bootstrap 5 tooltip pattern from
`webapp/.../tags/rent-card.tag` and `webapp/.../views/dashboard/rents-list.jsp`:

1. **Tag change** — extend `webapp/.../tags/stat-card.tag` with a new optional `explanation` attribute:

   ```jsp
   <%@ attribute name="explanation" required="false" %>
   ```

   Wrap the existing `<div class="stat-card">` body when `explanation` is present:

   ```jsp
   <c:choose>
       <c:when test="${not empty explanation}">
           <div class="stat-card"
                tabindex="0"
                data-bs-toggle="tooltip"
                data-bs-placement="top"
                data-bs-trigger="hover focus"
                title="<c:out value='${explanation}'/>">
               <!-- icon, value, label, hint markup -->
           </div>
       </c:when>
       <c:otherwise>
           <div class="stat-card">
               <!-- same markup, no tooltip wiring -->
           </div>
       </c:otherwise>
   </c:choose>
   ```

   `tabindex="0"` is necessary so the card is keyboard-focusable, which Bootstrap needs
   for the `focus` trigger to fire (also helps accessibility).

   **XSS guard**: keep `<c:out>` on the `title` attribute even though the value comes
   from `<spring:message>` — defence in depth.

2. **JSP change** — pass an `explanation` for each stat card. Example for the conversion
   rate card in `webapp/.../views/statistics/product.jsp`:

   ```jsp
   <spring:message code="productStats.card.conversion" var="lblConversion"/>
   <spring:message code="productStats.card.conversion.explain" var="explConversion"/>
   <paw:stat-card label="${lblConversion}"
                  value="${conversionDisplay}"
                  icon="bi-graph-up"
                  explanation="${explConversion}"/>
   ```

3. **JS init** — at the bottom of `product.jsp`, before `</body>`:

   ```jsp
   <script defer>
       document.addEventListener('DOMContentLoaded', function () {
           if (!window.bootstrap || !window.bootstrap.Tooltip) return;
           document.querySelectorAll('.stat-card[data-bs-toggle="tooltip"]').forEach(function (el) {
               new window.bootstrap.Tooltip(el);
           });
       });
   </script>
   ```

   This mirrors the pattern in `dashboard/rents-list.jsp` — the Bootstrap bundle is
   already loaded in `head.jsp`, so no extra `<script src>` is needed.

4. **CSS tweak** — `webapp/.../css/stats.css`:

   ```css
   .stat-card[data-bs-toggle="tooltip"] {
       cursor: help;        /* hint that the card is interactive */
   }
   .stat-card[data-bs-toggle="tooltip"]:focus-visible {
       outline: 2px solid var(--color-accent);
       outline-offset: 2px;
   }
   ```

### New i18n keys

For each stat card add a `…explain` sibling. Suggested copy below — translator to refine.

| Key | es (default) | en | fr |
|---|---|---|---|
| `productStats.card.totalRents.explain` | Cantidad de locaciones que avanzaron hasta el pago aceptado. | Number of rents that reached payment-accepted status. | Nombre de locations ayant atteint le statut de paiement accepté. |
| `productStats.card.revenue.explain` | Suma de los precios totales de todas las locaciones aceptadas. | Sum of total prices across all accepted rents. | Somme des prix totaux de toutes les locations acceptées. |
| `productStats.card.totalViews.explain` | Cantidad total de visualizaciones del producto en cualquier momento. | Total number of times the product page was viewed, all-time. | Nombre total de consultations de la page produit, depuis toujours. |
| `productStats.card.identifiedViewers.explain` | Usuarios logueados distintos que vieron el producto. | Distinct logged-in users who viewed the product. | Utilisateurs connectés distincts ayant consulté le produit. |
| `productStats.card.conversion.explain` | Reservas aceptadas dividido por visitantes únicos. | Accepted rents divided by unique visitors. | Locations acceptées divisées par visiteurs uniques. |
| `productStats.card.avgRating.explain` | Promedio de calificaciones dadas por locatarios. | Average of ratings left by renters. | Moyenne des notes laissées par les locataires. |
| `productStats.card.reviewCount.explain` | Cantidad total de reseñas escritas para este producto. | Total number of reviews written for this product. | Nombre total d'avis rédigés pour ce produit. |
| `productStats.card.avgDuration.explain` | Promedio de duración en días de las locaciones aceptadas. | Average duration in days across accepted rents. | Durée moyenne en jours des locations acceptées. |
| `productStats.card.repeatRenters.explain` | Locatarios que reservaron este producto más de una vez. | Renters who booked this product more than once. | Locataires ayant réservé ce produit plus d'une fois. |

Add the same 9 keys to `messages.properties`, `messages_en.properties`, and
`messages_fr.properties` in the `## Statistics` section, right after the corresponding
`…card.*` key.

### Cards that get explanations

All eight cards on the top grid, plus the three in the "Reviews and loyalty" footer
section. The doughnut, bar charts, and heatmap headings stay as-is (their meaning is
implicit from the chart itself).

<!-- TBD: confirm if the doughnut legend, calendar months, or chart axes also need
     tooltips — assuming "no" for v1, will revisit when the user adds requirements. -->

### Accessibility

- `tabindex="0"` on each card makes them reachable by `Tab`.
- The Bootstrap tooltip sets `role="tooltip"` automatically.
- `aria-label` is **not** added — the tooltip content already lives in `title`, which
  Bootstrap promotes to the accessible name.

### Acceptance

- Hovering any stat card on desktop shows a tooltip within ~300 ms.
- Tapping a card on mobile (iOS Safari + Android Chrome) shows the tooltip.
- Pressing `Tab` from the page heading focuses each card in order; pressing `Esc`
  dismisses the visible tooltip.
- Tooltip text matches the locale of the rest of the page.

---

## Phase D — Pending requirements

<!-- TBD: the product owner will add more frontend requirements in a follow-up message.
     Common candidates to consider proactively:
       - Re-ordering the cards (which one is "primary"?)
       - Empty-state imagery for products with no rents/views
       - Colour-coded card backgrounds tied to metric type
       - A "download CSV" or "share screenshot" affordance
       - Sticky filter/date-range selector at the top
     These are placeholders — wait for the actual requirements before implementing. -->

---

## Verification

```bash
cd webapp && mvn jetty:run
```

Then manually:

1. Log in as provider 2 → visit `/products/15/stats`.
2. Resize the viewport across the `lg` breakpoint (992 px). At ≥ 992 px the two monthly
   charts sit side-by-side; below that they stack.
3. Toggle the language to `en`, then `fr`. Every label on the page must change. Search
   the rendered HTML for any literal key name (e.g. `productStats.`) — none should
   appear outside the tooltip JSON payloads.
4. Hover each stat card → tooltip appears with the matching `…explain` text.
5. Tab through the page using the keyboard → every stat card is focusable and shows a
   visible focus ring; pressing Enter does **not** navigate anywhere.
6. View the page source → no inline `<style>` or `<script>` containing logic; all
   tooltips initialise via the single `DOMContentLoaded` listener.
