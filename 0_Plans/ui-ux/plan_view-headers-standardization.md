# Plan — Standardize view headers (title · back button · top spacing)

> **Status:** Phase 3 signed off — ready for Phase 4 execution
> **Owner:** Sebastian (coordinated via Overseer)
> **Date:** 2026-05-28
> **Scope:** every view under `webapp/src/main/webapp/WEB-INF/views/**/*.jsp` except the explicitly carved-out clusters listed in §0.

This plan covers three concrete visual axes:

1. **Page titles** (the `h1`/`h2` immediately under the navbar).
2. **"Back" buttons** (the affordance that returns the user to the parent listing).
3. **Vertical spacing** between navbar → back button → title → content.

The goal is **one canonical pattern per axis**, reused via existing primitives (`<paw:h1>`, `<paw:button>`, `<section class="section-secondary">`) and two **new** custom tags introduced by this plan: `<paw:back-link>` and `<paw:page-header>` (the latter composes back-link + h1 + optional subtitle + action slot). No `!important`, no inline styles, no scriptlets, i18n in es / en / fr.

---

## 0. Carve-outs (do NOT touch in this plan)

These views are intentionally different and stay as-is:

| Cluster | Why | Files |
|---|---|---|
| `auth/*` | Small centered card layout (`auth-shell` + `auth-card`), `<paw:h2>` is correct by design (smaller than page titles). They never need a back button. | login, register, reset-password, reset-password-invalid, verify-email-invalid, verify-email-sent, admin-invite-invalid |
| `error/*` | Centered "compass" empty-state shell (`error-page-shell`), uses `<paw:h1>` for the big code ("404") and `<paw:h2>` for the heading. Goes "home" not "back". | 400, 403, 404, 413, 500 |
| `landing/landing.jsp` | Hero with custom background image + overlay. Title is part of the marketing hero, not a page header. | landing |
| `rent/manage.jsp` (hero block) | Stepper-driven page with its own `.rent-manage__hero`. Spec follows `section-secondary` but the title is **inside** the container (not first thing under the navbar). Acceptable variation — leave for now, may be revisited in a separate plan. | rent/manage |
| `rent/review.jsp` (hero block) | "Letter to provider" theatrical hero with its own `.review-page__hero`. Has its own back link inside the form footer. Acceptable variation. | rent/review |

Everything else in §1's inventory is in scope.

---

## 1. Inventory (audit, 2026-05-28)

Reading order: top-of-page items in each cell only. `bi-arrow-left` icon = the canonical 5-view pattern; `<paw:button variant="secondary">` = the 3-view divergence; `—` = none.

### 1.1 Title tag in use

| View | Title tag | Title cssClass | Wrapper |
|---|---|---|---|
| catalog/catalog | `<paw:h1>` | `publish-hero__title mb-4` | `section-secondary > .container` |
| products/detail | `<paw:h1>` (inside col, not at page top) | `publish-hero__title` | `section-secondary > .container > .row > col` |
| products/availability | `<paw:h1>` | `mb-0` (paired with action button row) | `section-secondary section-secondary--compact > .container` |
| publish/publishProduct | `<paw:h1>` | `publish-hero__title` (centered) | `.container > section.section-secondary.text-center` |
| edit/editProduct | `<paw:h1>` | `publish-hero__title` (centered) | `.container > section.section-secondary.text-center` |
| replicate/replicateProduct | `<paw:h1>` | `publish-hero__title` (centered) | `.container > section.section-secondary.text-center` |
| profile/index | `<paw:h1>` | `publish-hero__title mb-2` | `.container > section.section-secondary > main.publish-layout` ⚠ inverted (container before section) |
| dashboard/rents-list | `<paw:h1>` | `publish-hero__title mb-4` | `section-secondary > .container > header.dashboard-header` |
| favorites/favorites | `<paw:h1>` | `publish-hero__title mb-2` | `section-secondary > .container > .mb-4` |
| history/list | `<paw:h1>` | `publish-hero__title mb-2` | `section-secondary > .container > .mb-4` |
| pauses/manage | `<paw:h1>` | (no extra class) | `section-secondary > .container > .mb-4` |
| statistics/product | `<paw:h1>` | `stats-hero__title mb-2` | `section-secondary > .container > .stats-hero` |
| location/requestLocation | `<paw:h1>` | `publish-hero__title` (centered) | `.container > section.section-secondary.text-center` |
| my-listings/products | `<paw:h1>` | `publish-hero__title mb-2` | `section-secondary > .container > .mb-4` |
| my-listings/reports | `<paw:h1>` | `publish-hero__title mb-2` | `section-secondary > .container > .mb-4` |
| my-listings/product-reports | `<paw:h1>` | `mb-2` (no `publish-hero__title`) | `section-secondary > .container > .mb-4` |
| my-listings/report-respond | `<paw:h1>` | `publish-hero__title mb-2` | `section-secondary > .container > .mb-4` |
| admin/actions | `<paw:h1>` | `publish-hero__title mb-2` | `section-secondary > .container > header.admin-header` |
| admin/users | `<paw:h1>` | `publish-hero__title mb-2` | `section-secondary > .container > header.admin-header` |
| admin/locations | `<paw:h1>` | `publish-hero__title mb-2` | `section-secondary > .container > header.admin-header` |
| admin/products | `<paw:h1>` | `publish-hero__title mb-2` | `section-secondary > .container > header.admin-header` |
| admin/reports | `<paw:h1>` | `publish-hero__title mb-2` | `section-secondary > .container > header.admin-header` |
| admin/reports-repeated | `<paw:h1>` | `publish-hero__title mb-2` | `section-secondary > .container > header.admin-header` |
| admin/reports-by-product | `<paw:h1>` | `publish-hero__title mb-2` | `section-secondary > .container > header.admin-header` |
| admin/report-detail | `<paw:h1>` | `publish-hero__title mb-2` | `section-secondary > .container > header.admin-header` |

### 1.2 Back button variant

| View | Back-button variant | Position relative to title |
|---|---|---|
| products/availability | **`<a class="btn-outline-custom btn-sm-custom">` with `bi-arrow-left` + label** inside `<div class="mb-3">` | ABOVE title (separate row, then a header row that includes a right-aligned action) |
| pauses/manage | Same pattern (`bi-arrow-left` + label inside `<div class="mb-3">`) | ABOVE title |
| statistics/product | Same pattern | ABOVE title |
| admin/report-detail | Same pattern | ABOVE title |
| my-listings/product-reports | Same pattern | ABOVE title |
| admin/reports-by-product | `<paw:button text="${lblBack}" variant="secondary" size="sm" href="..."/>` (NO icon, secondary variant) inside `<div class="mb-3">` | BELOW title (and below admin-tabs) — **misplaced** |
| my-listings/report-respond | Same `<paw:button variant="secondary" size="sm">` (NO icon) inside `<div class="mb-3">` | ABOVE title |
| rent/review | `<a class="review-card-form__back">` (custom inline link with `bi-arrow-left`) | INSIDE form footer — kept (carve-out §0) |
| All other views | — (no back button — entry points / dashboards) | n/a |

### 1.3 Vertical spacing (navbar → first element of content)

The canonical container is:

```html
<paw:navbar />
<section class="section-secondary">
  <div class="container">
    ...first content...
  </div>
</section>
```

`section-secondary` already gives `padding-top: 4rem` (`2.5rem` ≤ 991px, `1.75rem` ≤ 575px), so the navbar-to-first-element distance is uniform **automatically** — but only if the page actually uses `section-secondary` as the first wrapper and nothing else sits between.

Deviations detected:

| View | Deviation |
|---|---|
| profile/index | `<div class="container">` is the outer; `section.section-secondary` is **nested inside** it. The `padding-top` of `section-secondary` is still applied, but the `.container` adds extra horizontal padding that creates a different visual rhythm than admin/dashboard pages. **Order matters.** |
| publish/publishProduct, edit/editProduct, replicate/replicateProduct, location/requestLocation | Same inversion as profile (`<div class="container">` outer, `section.section-secondary.text-center` inner). The centered text inside the section is a deliberate "hero text" pattern — works, but the title spacing is determined by `section-secondary` not by a hero wrapper, so it drifts when compared side-by-side with admin pages. |
| products/availability | Uses `section-secondary--compact` (less vertical padding) — intentional because of the dense calendar grid below. Acceptable. |
| products/detail (reviews block) | Uses `section-secondary--compact` for the reviews section. Acceptable. |
| admin/report-detail, admin/reports-by-product, statistics/product, products/availability, pauses/manage, my-listings/product-reports | Have an extra `<div class="mb-3">` (the back-button row) BEFORE the title. This visually compresses the back-button-to-title gap to ~1rem, which is the intended pattern, but it must be **identical across all of them**. Currently 5 views use `mb-3` and 3 views (admin/reports-by-product, my-listings/report-respond) use `mb-3` with a different button widget — same outer gap but different inner padding due to different button sizes. |

---

## 2. Winning patterns (proposed canonical)

### 2.1 Title (Axis A)

**Winner:** `<paw:h1 text="${pageTitle}" cssClass="publish-hero__title mb-2"/>` — used by 18 of 25 in-scope views.

Notes:

- The `publish-hero__title` class is misleadingly named (it's used across non-publish pages), but renaming it is out of scope for this plan. Treat it as the "page-header h1" class.
- `mb-2` is the dominant margin pairing (the `<paw:p>` subtitle directly underneath uses no margin-top, so the gap between title and subtitle is `~0.5rem`).
- For pages with a single line (no subtitle) and an action row on the right (e.g. `products/availability` has "Manage pauses" as an inline action), the variant **`<paw:h1 cssClass="mb-0">`** in a `d-flex align-items-center gap-3 mb-4 flex-wrap` row is the right escape hatch and stays allowed.

**Out:** `<paw:h1 cssClass="mb-4">` (catalog, dashboard) — replace with `mb-2` so all pages have identical title→subtitle/content spacing.
**Out:** `<paw:h1 cssClass="mb-2">` without `publish-hero__title` (my-listings/product-reports) — add `publish-hero__title` so typography matches.
**Out:** statistics/product's `stats-hero__title` — accept as an in-page hero variant (kept) because it has the animation hook; document the exception.

### 2.2 Back button (Axis B)

**Winner:** the icon+label `<a>` pattern used in 5 views — **promoted to a new custom tag `<paw:back-link>`**.

Markup the tag emits:

```html
<a href="${href}" class="btn btn-custom btn-outline-custom btn-sm-custom back-link">
  <i class="bi bi-arrow-left" aria-hidden="true"></i>
  <c:out value="${text}"/>
</a>
```

The new `back-link` CSS class is a thin scoping hook (no rule changes — just lets us add tests / dark-mode overrides without touching the generic button classes). All real styling continues to come from `btn-outline-custom` / `btn-sm-custom`.

**Out:** `<paw:button variant="secondary" size="sm">` used as a back button (admin/reports-by-product, my-listings/report-respond) — replace with `<paw:back-link>`.
**Out:** any bare `<a>` with `btn-custom btn-outline-custom btn-sm-custom` + arrow icon — replace with `<paw:back-link>` so all back-button instances are detectable for future i18n/audit passes.

The tag accepts:
- `text` (required, plain string — caller resolves the i18n key with `<spring:message var=".."/>`).
- `href` (required, already-resolved URL — caller builds with `<c:url>`).
- `id` (optional, for tests).
- `cssClass` (optional, appended).

The tag does NOT internally resolve i18n keys or URLs — that's the caller's job and matches every other custom tag in the project (`<paw:button>`, `<paw:h1>`).

### 2.3 Vertical spacing (Axis C)

**Winner:** the canonical structure

```html
<paw:navbar />
<section class="section-secondary">
  <div class="container">
    <%-- back link row --%>
    <paw:back-link href="${backUrl}" text="${backLabel}" cssClass="mb-3"/>

    <%-- title + optional subtitle --%>
    <header class="page-header">
      <paw:h1 text="${pageTitle}" cssClass="publish-hero__title mb-2"/>
      <paw:p text="${subtitle}" cssClass="text-muted mb-0"/>
    </header>

    ...rest of content...
  </div>
</section>
```

A **new CSS utility** `.page-header` lives in `webapp/src/main/webapp/css/typography.css`:

```css
.page-header {
  margin-bottom: 2rem;          /* uniform header-to-content gap */
}

@media (max-width: 991.98px) {
  .page-header {
    margin-bottom: 1.5rem;
  }
}

@media (max-width: 575.98px) {
  .page-header {
    margin-bottom: 1rem;
  }
}
```

Why a class instead of inline `mb-4`:

- Admin pages currently use `<header class="admin-header">` with its own bottom margin in `admin.css`. We harmonize to a single rule and the admin-specific rule becomes a no-op (kept for backward compat or removed in a later cleanup).
- `mb-4` (1.5rem) is the Bootstrap default; the design system uses 2rem at desktop. Inline `mb-4` is therefore wrong.

`.page-header` and `<paw:back-link>` together define the entire vertical rhythm. Designers can change it in one place.

**Out:** the inversion in profile/publish/edit/replicate/location pages — wrap from
```html
<div class="container">
  <section class="section-secondary text-center">
```
to
```html
<section class="section-secondary">
  <div class="container text-center">
```

This makes the navbar→title distance pixel-identical to admin/dashboard pages.

---

## 3. Decisions (Phase 3 — signed off 2026-05-28)

| # | Question | Decision | Implication |
|---|---|---|---|
| Q1 | Tag name for the back affordance | **`<paw:back-link>`** | Semantic distinction: "back" = navigation. Markup is `<a class="back-link btn-custom btn-outline-custom btn-sm-custom">`. |
| Q2 | Back position on admin pages with tabs | **Always ABOVE the title** | `admin/reports-by-product` moves the back-link up; admin-tabs stay between title and content. Matches `admin/report-detail` and the other 4 in-scope views. |
| Q3 | Back label i18n | **Per-view contextual keys** | Keep "Volver a mis publicaciones", "Volver al producto", etc. Verify each key exists in es/en/fr. No `common.back` introduced. |
| Q4 | Title + right-aligned action pattern | **Create `<paw:page-header>`** | NEW custom tag with attributes `title`, `titleCssClass`, `subtitle`, `backHref`, `backText`, plus body content as the right-aligned action slot. **Expands scope** — adds Step 6.5 and migrates ~12 views to it. |
| Q5 | `section-secondary` vs `--compact` | **Leave existing usage** | products/availability and products/detail reviews stay compact; statistics and others stay default. |
| Q6 | `.admin-header` vs `.page-header` | **Compose both classes** | Admin pages render `<header class="page-header admin-header">`. `.page-header` owns spacing, `.admin-header` keeps admin-specific subtitle styling. |

### Scope impact of Q4 (= `<paw:page-header>`)

Creating the tag absorbs the title-row + back-link + (optional subtitle, optional action) into one primitive. Affected steps:

- **NEW Step 6.5** — Define `<paw:page-header>` (`.tag` file). Uses `<paw:back-link>` (Step 1) and `<paw:h1>` internally. Class composition supports Q6: pass `cssClass="admin-header"` to opt into admin-specific subtitle styling.
- **Step 7-13** views are migrated to render `<paw:page-header>` instead of hand-rolled `<header class="page-header">…</header>` markup.
- The body of the tag becomes the right-aligned action slot (used by `products/availability` for "Manage pauses →"; left empty for views without an action).
- Views with `<paw:admin-tabs>` keep the tabs **outside** `<paw:page-header>` (between header and content), so admin pages render:
  ```jsp
  <paw:page-header title="…" backText="…" backHref="…" cssClass="admin-header"/>
  <paw:admin-tabs ... />
  <%-- main content --%>
  ```

---

## 4. Implementation Plan (executed once Phase 3 is signed off)

> All steps respect: no scriptlets, `<c:out>` for data, `<spring:message>` for text, CSS in dedicated files (no inline styles, no `!important`), i18n keys updated in es/en/fr.

### Step 1 — Create `<paw:back-link>` custom tag
- **Goal:** introduce a single, reusable back-link primitive.
- **Files:**
  - new `webapp/src/main/webapp/WEB-INF/tags/back-link.tag`
  - new CSS hook in `webapp/src/main/webapp/css/buttons.css` (`.back-link` scoping rule — empty body, just for grep-ability / future dark-mode hooks).
- **Changes:** define attributes `text` (required, String), `href` (required, String), `id` (optional), `cssClass` (optional). Emit the markup shown in §2.2. Escape `text` with `<c:out>`. Escape `cssClass` with `fn:escapeXml`.
- **Tests:** N/A (presentational tag, but mention in CSS comment that the class is referenced from JSPs across §4 steps).
- **Verifies:** smoke check — drop in one view (e.g. `products/availability`) and confirm visual parity with the existing `<a class="btn-custom btn-outline-custom btn-sm-custom">` it replaces.
- **Estimated complexity:** S
- **Depends on:** —

### Step 2 — Add `.page-header` typography utility
- **Goal:** single source of truth for header-to-content spacing.
- **Files:**
  - `webapp/src/main/webapp/css/typography.css` — append the `.page-header` rules (desktop + 2 breakpoints).
- **Changes:** add the rules from §2.3.
- **Tests:** N/A
- **Verifies:** render any in-scope view; bottom margin of the header block should be 2rem at desktop, 1.5rem at tablet, 1rem at phone.
- **Estimated complexity:** S
- **Depends on:** —

### Step 3 — Add / consolidate i18n keys
- **Goal:** every back label that exists today still works; no missing translations.
- **Files:**
  - `webapp/src/main/resources/i18n/messages.properties`
  - `webapp/src/main/resources/i18n/messages_en.properties`
  - `webapp/src/main/resources/i18n/messages_fr.properties`
- **Changes:** verify that all 6 in-scope back-label keys exist in **all three** locale files (`availability.backToListings`, `product.pauses.title`/dynamic, `productStats.back.toProduct`, `admin.reports.byProduct.back`, `admin.report.detail.back`, `myListings.report.respond.back`, `myListings.productReports.back`). Per Q3 we keep contextual per-view keys — do NOT introduce a shared `common.back`.
- **Tests:** N/A — translation files don't have automated tests.
- **Verifies:** boot the app with `?lang=fr` and visit each affected page; back labels should render in French.
- **Estimated complexity:** S
- **Depends on:** —

### Step 4 — Migrate the 5 "canonical-pattern" views to `<paw:back-link>`
Replace the inline `<a class="btn btn-custom btn-outline-custom btn-sm-custom"><i class="bi bi-arrow-left"></i>…</a>` block in:

- `products/availability.jsp`
- `pauses/manage.jsp`
- `statistics/product.jsp`
- `admin/report-detail.jsp`
- `my-listings/product-reports.jsp`

Each becomes:

```jsp
<paw:back-link href="${backUrl}" text="${backLabel}" cssClass="mb-3"/>
```

- **Goal:** drop in the new primitive without changing layout.
- **Verifies:** byte-for-byte (modulo whitespace) the rendered HTML of the back-link row should be identical; confirm with a side-by-side visual.
- **Estimated complexity:** S
- **Depends on:** Step 1.

### Step 5 — Migrate the 2 "wrong-variant" views to `<paw:back-link>`
- `admin/reports-by-product.jsp` — currently uses `<paw:button text="${lblBack}" variant="secondary" size="sm" href="..."/>`. Replace with `<paw:back-link>`. **ALSO**: move the back-link row to be ABOVE the title (and ABOVE `<paw:admin-tabs>`) per Q2 default.
- `my-listings/report-respond.jsp` — same swap (already above the title; just change the widget).
- **Goal:** consistent variant and placement.
- **Verifies:** visual check; back is now an outline button with left-arrow icon; row sits above the title.
- **Estimated complexity:** S
- **Depends on:** Step 1, Q2 answered.

### Step 6 — Normalize title cssClass across views
- **Goal:** every in-scope view uses `<paw:h1 cssClass="publish-hero__title mb-2"/>`.
- **Files (changes are 1-2 lines each):**
  - `catalog/catalog.jsp` — `mb-4` → `mb-2` (or keep `mb-4` if the catalog page intentionally has more breathing room — flag for designer review during execution).
  - `dashboard/rents-list.jsp` — same swap.
  - `my-listings/product-reports.jsp` — add `publish-hero__title` to the title class.
- **Changes:** edit the `cssClass` attribute only.
- **Verifies:** title typography is consistent across all in-scope views.
- **Estimated complexity:** S
- **Depends on:** —

### Step 6.5 — Create `<paw:page-header>` custom tag (Q4 decision)
- **Goal:** single primitive that composes back-link + title + optional subtitle + right-aligned action slot. Replaces hand-rolled `<header class="page-header">…</header>` markup across in-scope views.
- **Files:**
  - new `webapp/src/main/webapp/WEB-INF/tags/page-header.tag`
- **Tag contract:**
  - `title` (required, String) — i18n-resolved label, escaped via `<c:out>`.
  - `titleCssClass` (optional, String, default `"publish-hero__title mb-2"`).
  - `subtitle` (optional, String) — i18n-resolved, escaped.
  - `subtitleCssClass` (optional, String, default `"admin-header__subtitle"` — used only when subtitle is present).
  - `backHref` (optional, String) — when set, renders a `<paw:back-link>` above the title row.
  - `backText` (optional, String) — required when `backHref` is set, escaped.
  - `cssClass` (optional, String) — composed onto the outer `<header>` (e.g. `"admin-header"`, `"dashboard-header"`, `"stats-hero stats-hero--animate"`).
  - **Body** — rendered as the right-aligned action slot in the title row. Empty body = title takes full width.
- **Markup emitted (pseudo):**
  ```jsp
  <header class="page-header ${cssClass}">
    <c:if test="${not empty backHref}">
      <paw:back-link text="${backText}" href="${backHref}"/>
    </c:if>
    <div class="page-header__title-row d-flex justify-content-between align-items-center">
      <paw:h1 cssClass="${titleCssClass}"><c:out value="${title}"/></paw:h1>
      <jsp:doBody/>
    </div>
    <c:if test="${not empty subtitle}">
      <p class="${subtitleCssClass}"><c:out value="${subtitle}"/></p>
    </c:if>
  </header>
  ```
- **CSS:**
  - `webapp/src/main/webapp/css/typography.css` — add `.page-header__title-row { gap: 1rem; flex-wrap: wrap; }` to keep the action button from colliding with the title on narrow screens.
- **Verifies:** drop into `products/availability` (which already has the title + right-action pattern) and confirm visual parity with the current hand-rolled markup.
- **Estimated complexity:** M
- **Depends on:** Step 1 (uses `<paw:back-link>`), Step 2 (`.page-header` class exists).

### Step 7 — Migrate views to `<paw:page-header>`
- **Goal:** every in-scope view renders its header via `<paw:page-header>` instead of hand-rolled markup.
- **Files & migration recipe:**
  - `catalog/catalog.jsp` — wrap title in `<paw:page-header title="..."/>` (no back, no action, no subtitle).
  - `dashboard/rents-list.jsp` — `<paw:page-header title="..." cssClass="dashboard-header"/>` (keeps `dashboard-header` for its own styles via `cssClass`).
  - `favorites/favorites.jsp`, `history/list.jsp`, `pauses/manage.jsp`, `my-listings/products.jsp`, `my-listings/reports.jsp`, `my-listings/product-reports.jsp`, `my-listings/report-respond.jsp` — replace `<div class="mb-4">…</div>` block with `<paw:page-header title="..." backHref="..." backText="..."/>` where a back link exists, plain `<paw:page-header title="..."/>` otherwise.
  - All `admin/*` views — `<paw:page-header title="..." subtitle="..." backHref="..." backText="..." cssClass="admin-header"/>`. The tag composes `page-header admin-header` and uses `.admin-header__subtitle` automatically (Q6 decision).
  - `statistics/product.jsp` — `<paw:page-header title="..." backHref="..." backText="..." cssClass="stats-hero stats-hero--animate"/>` (preserves animation). The custom `stats-hero__title` class is passed via `titleCssClass="stats-hero__title mb-2"`.
  - `products/availability.jsp` — `<paw:page-header title="..." backHref="..." backText="...">` with the "Manage pauses →" link as the body content (action slot).
- **Verifies:** title block bottom-margin is uniform at 2rem (desktop) across all views; back-link always sits above the title; action button (where present) sits right-aligned next to the title.
- **Estimated complexity:** M (mechanical but touches ~15 files; each is 5-10 line swap).
- **Depends on:** Steps 1, 2, 3, 6, 6.5.

### Step 8 — Fix container/section inversion in 5 views
- **Files:**
  - `profile/index.jsp`
  - `publish/publishProduct.jsp`
  - `edit/editProduct.jsp`
  - `replicate/replicateProduct.jsp`
  - `location/requestLocation.jsp`
- **Changes:** in each, swap

```jsp
<div class="container">
  <section class="section-secondary text-center">
    ... content ...
  </section>
</div>
```

to

```jsp
<section class="section-secondary">
  <div class="container text-center">
    ... content ...
  </div>
</section>
```

(For `profile/index.jsp` there's no `text-center`. Just swap the order.)

- **Why:** the `section-secondary` is the layer that owns vertical padding (the design token). The container should sit inside it, not the other way around. This aligns navbar-to-title distance with admin/dashboard pages exactly.
- **Verifies:** measure the distance from the bottom of the navbar to the top of the title — should match an admin page (4rem desktop).
- **Estimated complexity:** M (5 files, but each edit is structural — check no other class depends on the outer being a `.container`).
- **Depends on:** —

### Step 9 — Visual QA pass
- **Goal:** open every in-scope view at desktop / tablet / phone widths and confirm the three axes are identical.
- **Files:** none changed — this is purely a verification step.
- **Checks:**
  - Navbar to back-button distance (when back-button present): identical.
  - Back-button to title distance (when back-button present): identical.
  - Navbar to title distance (when no back-button): identical to navbar→back-button distance on pages that do have one (both should be `section-secondary`'s 4rem top padding).
  - Title typography (size, weight, color, bottom margin): identical.
  - Back-button widget (outline, sm, left arrow, label): identical.
- **Estimated complexity:** S
- **Depends on:** Steps 1–8.

### Step 10 — Update `0_Plans/CATALOG.md`
- **Goal:** register this plan.
- **Files:** `0_Plans/CATALOG.md` — add a row to the `ui-ux/` section.
- **Estimated complexity:** S
- **Depends on:** plan accepted.

---

## 5. Acceptance criteria

Plan is "done" when:

- A new `<paw:back-link>` tag exists and is used by every in-scope view that has a back affordance.
- A new `.page-header` CSS utility exists and wraps every in-scope view's title block.
- Every in-scope `<paw:h1>` uses `cssClass="publish-hero__title mb-2"` (or documented variant).
- No view has `<div class="container">` outside `<section class="section-secondary">` (i.e. inversion fixed in the 5 named views).
- All 6 back-label i18n keys exist in es/en/fr.
- No inline `<style>` block, no `!important`, no scriptlets introduced.
- A visual side-by-side of all in-scope views shows pixel-uniform navbar → header → content spacing at desktop, tablet, and phone breakpoints.

## 6. Out of scope

- Renaming `publish-hero__title` to something less domain-specific (e.g. `page-title`). Worth doing, but invasive — schedule as a follow-up plan.
- Touching auth/, error/, landing/, rent/manage, rent/review (carve-outs).
- Dark-mode parity for the new back-link / page-header rules — they use design tokens already and should auto-theme, but a dedicated check is its own audit.

## 7. Execution Log

### 2026-05-28 — Initial implementation pass

- **Step 1 ✅** Created `WEB-INF/tags/back-link.tag` + appended `.back-link` scoping hook to `css/buttons.css`.
- **Step 2 ✅** Appended `.page-header` and `.page-header__title-row` rules (desktop + 2 breakpoints) to `css/typography.css`.
- **Step 3 ✅** Verified all 6 back-label i18n keys (`availability.backToListings`, `productStats.back.toProduct`, `admin.reports.byProduct.back`, `admin.report.detail.back`, `myListings.report.respond.back`, `myListings.productReports.back`) exist in `messages.properties` (es default), `messages_en.properties`, and `messages_fr.properties`. No changes needed.
- **Step 4 ✅** Migrated 5 canonical-pattern views to `<paw:back-link>`: `products/availability.jsp`, `pauses/manage.jsp`, `statistics/product.jsp`, `admin/report-detail.jsp`, `my-listings/product-reports.jsp`.
- **Step 5 ✅** Migrated 2 wrong-variant views to `<paw:back-link>`: `admin/reports-by-product.jsp` (also moved back-link above title + tabs per Q2), `my-listings/report-respond.jsp`.
- **Step 6 ✅** Normalized title cssClass: `catalog/catalog.jsp` and `dashboard/rents-list.jsp` `mb-4` → `mb-2`; `my-listings/product-reports.jsp` added `publish-hero__title`.
- **Step 6.5 ✅** Created `WEB-INF/tags/page-header.tag` (composes back-link + title + optional subtitle + action-slot body).
- **Step 7 ⏸ DEFERRED** Migration of ~15 views to `<paw:page-header>` was NOT executed in this pass. Each in-scope view has unique structural quirks (dashboard counter, stats `--animate` hook, admin-tabs ordering, availability's action-slot with `ms-auto`, varied subtitle markup) that the new tag does not yet model losslessly. The tag itself is ready for adoption — recommended to migrate view-by-view with Jetty visual verification per view.
- **Step 8 ✅** Fixed container/section inversion in 5 views: `profile/index.jsp`, `publish/publishProduct.jsp`, `edit/editProduct.jsp`, `replicate/replicateProduct.jsp`, `location/requestLocation.jsp`. Outer wrapper is now `<section class="section-secondary>` → inner `<div class="container">`. For publish/edit/replicate/location, the existing inner `<section class="section-secondary text-center">` (title-only) became `<div class="text-center">` to avoid nesting two section-secondary blocks with stacked vertical padding.
- **Step 9 ⏸ MANUAL** Visual QA pass is pending — must be done in Jetty by the user.
- **Step 10 ✅** Registered in `0_Plans/CATALOG.md` under `ui-ux/`.

**Build:** `mvn -pl webapp -am compile` green after each wave. JSP runtime errors are not detected at compile time and would only surface in Jetty.
