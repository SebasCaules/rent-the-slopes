# Plan — Standardize listing pages (empty states · count · CTA width)

## Context

A set of listing pages drifted apart visually as they were built at different times. Original 5 in scope, plus three more the user added (catalog and the two moderation-inbox pages):

- `/catalog` → `catalog/catalog.jsp`
- `/my-history` → `history/list.jsp`
- `/favorites` → `favorites/favorites.jsp`
- `/my-listings` → `my-listings/products.jsp`
- `/dashboard/my-rents` (renter) **and** `/dashboard/my-products-rents` (provider) → **shared** `dashboard/rents-list.jsp`
- `/my-listings/reports` → `my-listings/reports.jsp`
- `/my-listings/products/{id}/reports` → `my-listings/product-reports.jsp`

This is a Spring-MVC + JSP project — the requested `<EmptyState>` component is a custom `.tag` file, not a React component. No inline CSS, no `!important`, no scriptlets; strings stay i18n (`docs/views-and-jsp.md`).

### Already consistent — NOT touched

- **#1 Titles** — all pages already render their `h1` via `<paw:page-header>` (prior plan `ui-ux/plan_view-headers-standardization.md`): same `text text-h1 publish-hero__title mb-2`.
- **#4 Sidebar cards** — only `my-listings` and the dashboard have a sidebar, and both already wrap it in the same `<paw:filter-panel>` (`.card.surface-card` + `.filter-panel`; `rent-tabs.tag` nests inside `filter-panel`). Already shared.

### What actually diverges (this plan fixes)

- **#3 Empty states** — four unrelated class systems: `favorites-empty*` + `catalog-empty__icon` (catalog.css), `empty-state-shell`/`empty-state-icon` (inline-replacements.css), `dashboard-empty*` (tabs.css). Inner markup differs too.
- **#2 / #5 Count** — 3 pages show the count as a `.page-header__subtitle`; the dashboard shows a role-description subtitle (`.dashboard-header__subtitle`, 0.95rem) + a top-right counter (`.dashboard-header__counter`). Styles close but not identical.
- **#6 Buttons** — no `min-width` anywhere; primary CTAs vary in width with their label.

### Decisions (confirmed with user)

- Canonical empty-state look = **round soft-accent icon badge** (favorites/history look).
- Count: **keep both patterns** (reservas = role subtitle + top-right counter; others = count subtitle), just make shared styles identical.
- CTA `min-width: 200px` applies to **all primary `lg` CTAs site-wide**.

---

## Phased execution

Each phase is self-contained and reviewable on its own. Implement one at a time; wait for "continue" between phases. After Phase 1 every later phase is independent — Phase 7 (cleanup) must come **last** because it removes classes the earlier phases stop using.

---

### Phase 0 — Plan setup ✅ (this step)

- Save this plan to `0_Plans/ui-ux/plan_listing-pages-standardization.md`.
- Register it in `0_Plans/CATALOG.md` under the `ui-ux/` table.
- No code touched.

---

### Phase 1 — Foundation: the `<paw:empty-state>` tag + canonical CSS

Build the reusable primitive. Nothing consumes it yet, so the app is unchanged but compiles.

**Files**
- NEW `webapp/src/main/webapp/WEB-INF/tags/empty-state.tag`
- `webapp/src/main/webapp/css/inline-replacements.css` (add `.empty-state*`; globally loaded via `head.jsp`)

**Tag** — body-less; strings already i18n-resolved by the caller (same convention as `page-header.tag`):

| attr | required | purpose |
|---|---|---|
| `icon` | yes | bootstrap-icon class, e.g. `bi-heart` |
| `title` | yes | resolved heading text |
| `description` | no | resolved body text |
| `ctaText` | no | resolved button label |
| `ctaHref` | no | button target; CTA renders only when **both** `ctaText` and `ctaHref` present |

```jsp
<div class="empty-state">
  <div class="empty-state__icon" aria-hidden="true"><i class="bi ${icon}"></i></div>
  <paw:h2 text="${title}" cssClass="empty-state__title"/>
  <c:if test="${not empty description}">
    <paw:p text="${description}" cssClass="empty-state__desc"/>
  </c:if>
  <c:if test="${not empty ctaText and not empty ctaHref}">
    <paw:button text="${ctaText}" variant="primary" size="lg" href="${ctaHref}"/>
  </c:if>
</div>
```

**CSS** — port the favorites look to theme-aware vars + the user's fixed spacing:

```css
.empty-state {
  display: flex; flex-direction: column;
  align-items: center; text-align: center;
  padding-top: 80px; padding-bottom: 3rem;
}
.empty-state__icon {
  display: inline-flex; align-items: center; justify-content: center;
  width: 6.5rem; height: 6.5rem; margin-bottom: 1.1rem;
  border-radius: 999px; font-size: 3rem; line-height: 1;
  background-color: color-mix(in srgb, var(--color-accent-soft) 70%, var(--color-surface));
  color: var(--color-accent-hover);
  box-shadow: inset 0 0 0 1px color-mix(in srgb, var(--color-accent) 18%, transparent);
}
.empty-state__title { margin-bottom: .75rem; font-weight: 700; }
.empty-state__desc  { margin-bottom: 1.5rem; max-width: 38ch; color: var(--color-text-muted); }
```

**Acceptance:** `mvn clean package` compiles; rendering a throwaway `<paw:empty-state>` shows the round badge in light + dark mode.

---

### Phase 2 — Migrate catalog + favorites + history (single block, with CTA)

Lowest-risk consumers; validates the tag end-to-end.

**Files** `catalog/catalog.jsp`, `favorites/favorites.jsp`, `history/list.jsp`

Replace each hand-rolled empty block with `<paw:empty-state>`, reusing existing resolved vars:

| File | Icon | CTA |
|---|---|---|
| `catalog/catalog.jsp` | `bi-cloud-snow` | publish |
| `favorites/favorites.jsp` | `bi-heart` | catalog |
| `history/list.jsp` | `bi-clock-history` | catalog |

**Acceptance:** force each empty (e.g. `/catalog?search=zzzzzz`) — identical badge/title/desc/CTA, 80px top padding, centered.

---

### Phase 3 — Migrate `my-listings/products.jsp` (two blocks, both CTA)

**File** `my-listings/products.jsp`

- Filtered-empty block → icon `bi-funnel`, CTA = clear filters (`/my-listings`).
- No-products block → icon `bi-bag-x`, CTA = publish.

**Acceptance:** `/my-listings` empty vs `/my-listings?search=zzzzzz` both render the canonical empty state with the right icon + CTA.

---

### Phase 4 — Migrate dashboard + align count/counter (#2, #5)

**Files** `dashboard/rents-list.jsp`, `webapp/src/main/webapp/css/typography.css`

- Empty-state migration (icon `bi-inbox`):
  - "No rents at all" block → CTA (publish or catalog, by role).
  - "Empty Caducadas/Rechazadas tab" block → **no CTA**.
- Count/counter alignment:
  - `typography.css`: add canonical `.page-header__counter` = port of `.dashboard-header__counter` (inline-flex, gap .4rem, font-size .92rem, `var(--color-text-muted)`, `font-variant-numeric: tabular-nums`).
  - In the `<paw:page-header>` call: drop `cssClass="dashboard-header"` and `subtitleCssClass="dashboard-header__subtitle"` (role subtitle now uses canonical `.page-header__subtitle`; header spacing matches the others); change counter `<p class="dashboard-header__counter">` → `<p class="page-header__counter">`.

**Acceptance:** both dashboard routes show role subtitle below the h1 **and** the top-right counter, styled identically to the other pages' subtitle; both empty states render correctly (one with CTA, one without).

---

### Phase 5 — Migrate moderation inboxes (no CTA)

**Files** `my-listings/reports.jsp`, `my-listings/product-reports.jsp`

Replace the `empty-state-shell`/`empty-state-icon` blocks with `<paw:empty-state>`, **no** `ctaText`/`ctaHref`:

| File | Icon |
|---|---|
| `my-listings/reports.jsp` | `bi-chat-left-dots` |
| `my-listings/product-reports.jsp` | `bi-shield-check` |

**Acceptance:** `/my-listings/reports` and a product's reports page show the canonical badge with no button.

---

### Phase 6 — CTA min-width (#6)

**File** `webapp/src/main/webapp/css/buttons.css`

```css
.btn.btn-custom.btn-primary-custom.btn-lg-custom { min-width: 200px; max-width: 100%; }
```

Class-based, so it covers both `<a>` and `<button>` renderings of `<paw:button>`. `max-width:100%` avoids overflow in narrow mobile containers.

**Acceptance:** primary `lg` CTAs across all pages render at ≥200px and equal width regardless of label; no overflow on mobile widths.

---

### Phase 7 — Remove dead CSS (must be last)

After all migrations, delete (each now used only by migrated files — grep to confirm zero JSP references first):

- `catalog.css` — `.favorites-empty`, `.favorites-empty__icon`, `.favorites-empty__icon .bi`, `.catalog-empty__icon`
- `tabs.css` — `.dashboard-empty*` block + dead `.dashboard-header*` block (`.dashboard-header`, `__title`, `__counter`, `__counter span`, `__subtitle`)
- `inline-replacements.css` — `.empty-state-shell`, `.empty-state-icon` (replaced by `.empty-state*`)

**Acceptance:** grep finds no JSP referencing `favorites-empty` / `catalog-empty` / `dashboard-empty` / `dashboard-header` / `empty-state-shell` / `empty-state-icon`; `mvn clean package` still builds.

---

## Final verification (after all phases)

1. `cd webapp && mvn jetty:run` (port 8080).
2. Force the empty state on each page (logged in where required): `/catalog?search=zzzzzz`, `/my-history`, `/favorites`, `/my-listings` (+ `?search=zzzzzz`), `/dashboard/my-rents`, `/dashboard/my-products-rents` (no-rents state + an empty Caducadas/Rechazadas tab), `/my-listings/reports`, a product's `/my-listings/products/{id}/reports`.
3. Confirm: identical round accent badge, title, gray description, 80px top padding, centered; CTA buttons ≥200px and equal width; dashboard keeps role subtitle + top-right counter styled like the others.
4. Toggle dark mode on an empty state — colors adapt (vars are theme-aware).
5. `mvn clean package` to catch JSP/tag compile errors.
