# Plan — Frontend Component Consolidation

> **Goal:** consolidate every place where the same UI piece is reimplemented inline rather than going through a custom tag. Where a single canonical tag already exists, use it everywhere; where it does not but the pattern repeats 3+ times, create one.

**Status:** In progress (initial pass — 2026-05-27)
**Author:** The Overseer
**Owner:** Sebastián Caules

---

## 0. Inputs

- `docs/design-system.md` — canonical design system.
- `docs/views-and-jsp.md` — XSS / `<c:out>` / `<c:url>` / `<spring:message>` / `<sec:authorize>` rules.
- `docs/anti-patterns.md` — JSP anti-patterns the cátedra penalizes.
- Existing partial work in the working tree (git status at start):
  - Modified: `button.tag`, `inline-replacements.css`, `catalog.jsp`, `favorites.jsp`, `history/list.jsp`, `my-listings/{products,reports,product-reports}.jsp`.
  - New (untracked): `empty-state.tag`, `user-avatar.tag`, `admin-report-badge.tag`.

The existing work already swapped the empty-state markup in 6 JSPs for `<paw:empty-state>` (compact + hero variants) and added the canonical `.empty-state` / `.empty-state__icon` / `.empty-state--hero` / `.empty-state--compact` CSS. **Two new tags (`user-avatar`, `admin-report-badge`) exist but are not yet wired into any JSP.** This plan picks up from there.

---

## 1. C4 — what gets touched

- **Level 1 (System Context):** no change.
- **Level 2 (Containers):** only `webapp`.
- **Level 3 (Components):** custom-tag library + JSP views. No services, controllers, models, validators, forms, security or i18n KEY changes (we may add some new keys for alt-text on avatars if missing).
- **Level 4 (Code):** see "Findings" + "Implementation steps" below.

---

## 2. Findings — duplications and inconsistencies

### F1 — Empty states (mostly DONE; finish & clean up)

| Location | State | Action |
|---|---|---|
| `catalog/catalog.jsp` | DONE — uses `<paw:empty-state>` hero | none |
| `favorites/favorites.jsp` | DONE — uses `<paw:empty-state>` hero | none |
| `history/list.jsp` | DONE — uses `<paw:empty-state>` hero | none |
| `my-listings/products.jsp` | DONE — `<paw:empty-state variant="compact">` | none |
| `my-listings/reports.jsp` | DONE — `<paw:empty-state variant="compact">` | none |
| `my-listings/product-reports.jsp` | DONE — `<paw:empty-state variant="compact">` | none |
| `css/catalog.css` lines 5, 97, 101, 116 — `.catalog-empty__icon`, `.favorites-empty`, `.favorites-empty__icon` | DEAD CSS | delete |
| `css/inline-replacements.css` line 106 — old `.empty-state-icon` / `.empty-state-shell` | replaced by canonical `.empty-state*` | already removed; verify |

`admin-empty` and `dashboard-empty` (`admin-callout`-style dashed-border placeholders) stay separate by design (see comment on the tag — distinct visual style).

### F2 — User avatars (`user-avatar.tag` exists; wire it in)

Five distinct call-sites repeat the same `bi-person-fill` placeholder fallback pattern:

| File | Class | Lines |
|---|---|---|
| `tags/navbar.tag` | `navbar-profile__avatar` | 105-116 |
| `views/admin/users.jsp` | `admin-user-avatar` | 256-267 |
| `views/admin/reports.jsp` | `admin-table__cell-avatar` | 284-299 |
| `views/admin/reports-repeated.jsp` | `admin-leaderboard__avatar` | 183-195 |
| `tags/admin-reports-list-modal.tag` | `admin-reports-modal__item-avatar` | 128-141 |

`profile/index.jsp` lines 87-102 and 405-413 use `profile-avatar` BUT wraps it in a button with an editing overlay — **NOT a fit for `<paw:user-avatar>`** (different semantics: interactive editor vs read-only display). Leave it.

**Action:** rewrite the 5 fits to call `<paw:user-avatar shellClass="..." pictureId="${...}" .../>`. The tag accepts the existing BEM `shellClass` so the CSS stays untouched.

### F3 — Report status badges (`admin-report-badge.tag` exists; wire it in)

Status-badge markup with `admin-report-badge--{pending,resolved,rejected}` modifier mapping is duplicated 5×:

| File | Lines |
|---|---|
| `views/admin/reports.jsp` | 251-253 + 303-307 |
| `views/admin/report-detail.jsp` | 100-102 + 133-135 |
| `views/admin/reports-by-product.jsp` | 232-234 + 238-242 |
| `views/my-listings/product-reports.jsp` | 80-83 + 91-93 |
| `tags/admin-reports-list-modal.tag` | 79-81 + 89-91 |

**Action:** replace each block with `<paw:admin-report-badge status="${r.status}" />` (or `size="lg"` where the larger badge was used — `report-detail.jsp` line 133, `product-reports.jsp` line 91). Removes the 3-line `<c:if>` mapping each time.

### F4 — Back buttons (manual `<a class="btn btn-custom btn-outline-custom btn-sm-custom">` with `bi-arrow-left`)

Two identical manual back-buttons (lines 41-44 of `pauses/manage.jsp`, 43-46 of `my-listings/product-reports.jsp`). Each could use `<paw:button text="..." variant="outline" size="sm" href="..." iconClass="bi-arrow-left"/>`. Low value but cheap; rolling in.

### F5 — `<paw:button>` is missing Bootstrap modal attributes

The new attributes added to `button.tag` (`bsToggle`, `bsTarget`, `bsDismiss`, `noSpinner`, `loadingText`, `ariaLabel`, `title`) **are declared but never rendered** in the output HTML. Three options: (a) wire them in, (b) revert them. Picking **(a)** because:

- `admin/users.jsp` line 319-326 uses `<button data-bs-toggle="modal" data-bs-target="#deactivateUserModal" data-user-id data-user-email>` — this can't easily go through `<paw:button>` (custom `data-*` attrs), so we leave that one out but still wire the tag attributes so the simpler call-sites can use them.
- `auth/login.jsp` line 87-89 — anchor with `data-bs-toggle="modal" data-bs-target="#forgotPasswordModal"`.

We will add the rendering branch but **not** chase every Bootstrap modal trigger across the codebase in this pass (out of scope). The wiring just removes the dangling declarations.

### F6 — Out of scope for this pass

These came up but are deferred to keep this PR small and focused:

- Manual `class="btn btn-custom btn-secondary-custom btn-md-custom" data-bs-dismiss="modal"` in many modals (profile, edit, auth login, products/detail). These are **inside modal.tag-style modals** but written by hand — would need a generic close button or extension of modal.tag. Not now.
- `admin-callout` is repeated as inline markup across many admin pages but is already a coherent CSS block. Could be a tag, but is a stylistic refactor; not a duplication of *functionality*.
- `stat-pill` and `reason-chip` in `admin/reports-by-product.jsp`. Could become tags. Not now.
- `conversation-bubble` in `admin/report-detail.jsp` and `my-listings/product-reports.jsp` is the same pattern. Could become a `<paw:conversation-bubble>`. Defer.
- `admin-panel` shell in `admin/reports.jsp`, `admin/users.jsp`, `admin/products.jsp` (header + body) is also repeated. Defer.

---

## 3. Implementation steps

Each step is independently mergeable.

### Step 1 — Finish `button.tag` (render the dangling attributes)
- File: `webapp/src/main/webapp/WEB-INF/tags/button.tag`.
- Add the attributes to the `<button>` and `<a>` output blocks (`data-bs-toggle`, `data-bs-target`, `data-bs-dismiss`, `data-no-spinner`, `data-loading-text`, `aria-label`, `title`).
- For `disabled` on the `<a>` branch, also add `tabindex="-1"`.
- No behavioural change to existing call-sites because the attributes are all opt-in (`required="false"` and only rendered when non-empty).

### Step 2 — Wire `<paw:user-avatar>` into the 5 fits
- `tags/navbar.tag` (lines 105-116) → `<paw:user-avatar shellClass="navbar-profile__avatar" pictureId="${loggedUser.profilePicture != null ? loggedUser.profilePicture.id : null}" alt="${navAvatarAlt}" imgClass="navbar-profile__avatar-img" />`. The outer wrapper (`navbar-profile__avatar-wrap` + notification dot) stays.
- `views/admin/users.jsp` (lines 255-268) → `<paw:user-avatar shellClass="admin-user-avatar" pictureId="${profilePictureByUserId[u.id]}" alt="${userAvatarAlt}" imgClass="admin-user-avatar__img" />`. Outer `<td>` stays.
- `views/admin/reports.jsp` (lines 283-301) → similar, using `admin-table__cell-avatar` + modifier `--placeholder`.
- `views/admin/reports-repeated.jsp` (lines 183-196) → similar, using `admin-leaderboard__avatar` + modifier `--placeholder`.
- `tags/admin-reports-list-modal.tag` (lines 128-141) → similar, using `admin-reports-modal__item-avatar` + modifier `--placeholder`.

### Step 3 — Wire `<paw:admin-report-badge>` everywhere
- `views/admin/reports.jsp` (lines 249-253, 304-306) → replace mapping + span with `<paw:admin-report-badge status="${r.status}" />`.
- `views/admin/report-detail.jsp` (lines 100-102, 133-135) → use `size="lg"` for the second.
- `views/admin/reports-by-product.jsp` (lines 232-241) — only the status one (line 239); the reason badge (line 242) is a different concept and stays.
- `views/my-listings/product-reports.jsp` (lines 80-83, 91-93) → use `size="lg"` for the second.
- `tags/admin-reports-list-modal.tag` (lines 79-91) → replace.

### Step 4 — Wire `<paw:button>` for the two back-buttons
- `views/pauses/manage.jsp` (lines 41-44).
- `views/my-listings/product-reports.jsp` (lines 43-46).
- Both use `variant="outline"`, `size="sm"`, `iconClass="bi-arrow-left"`, `href="${backUrl}"`.

### Step 5 — Drop dead CSS classes
- `css/catalog.css` lines 5-19 (`.catalog-empty__icon`) — no longer used.
- `css/catalog.css` lines 97-130 (`.favorites-empty`, `.favorites-empty__icon`, etc.) — no longer used.
- Verify with `grep` that no other JSP/CSS references them before deleting.

### Step 6 — Smoke build
- Compile Java: `mvn -pl webapp -am compile -q`.
- Run JSP compile via `mvn -pl webapp jetty:run` and load each touched page. (If sandbox time-out, settle for compile + git diff review.)

---

## 4. Execution Log

- 2026-05-27 — Plan committed. Steps 1-6 to follow in one PR.
- 2026-05-27 — Step 1 done. `button.tag` now renders the new attributes (`bsToggle`, `bsTarget`, `bsDismiss`, `noSpinner`, `loadingText`, `ariaLabel`, `title`) on both `<a>` and `<button>` branches. `disabled` on the anchor branch also sets `tabindex="-1"` for accessibility.
- 2026-05-27 — Step 2 done. `<paw:user-avatar>` wired in 5 fits: `navbar.tag` (loggedUser dropdown), `admin/users.jsp` table column, `admin/reports.jsp` reporter cell, `admin/reports-repeated.jsp` leaderboard row, `admin-reports-list-modal.tag` reporter row. `profile/index.jsp` left untouched by design (interactive avatar with edit overlay — different semantics). Added missing `<%@ taglib prefix="t" tagdir="/WEB-INF/tags" %>` to `admin-reports-list-modal.tag`.
- 2026-05-27 — Step 3 done. `<paw:admin-report-badge>` wired in 5 fits: `admin/reports.jsp`, `admin/report-detail.jsp` (size="lg"), `admin/reports-by-product.jsp`, `my-listings/product-reports.jsp` (size="lg"), `admin-reports-list-modal.tag`. Each removed 3 lines of `<c:if>` mapping + the manual `<span class="admin-report-badge ...">`.
- 2026-05-27 — Step 4 done. Back buttons in `pauses/manage.jsp` and `my-listings/product-reports.jsp` now use `<paw:button variant="outline" size="sm" iconClass="bi-arrow-left">`.
- 2026-05-27 — Step 5 done. Removed dead CSS: `.catalog-empty__icon` (5 lines) and `.favorites-empty` + `.favorites-empty__icon` + `.favorites-empty__icon .bi` (23 lines) in `css/catalog.css`. No remaining references.
- 2026-05-27 — Step 6 done. `mvn -pl webapp -am compile` → SUCCESS. JSP precompile (`cd webapp && mvn jetty-jspc:jspc`) → 39 JSPs compiled, 0 errors.

### Net result

- **18 files modified**, **3 new tags** (`empty-state.tag`, `user-avatar.tag`, `admin-report-badge.tag`).
- **193 lines removed**, **136 lines added** → net -57 lines.
- 0 controllers, 0 services, 0 models touched. No behaviour change.

---

## 5. Out-of-scope (registered for a future plan)

- Consolidate `admin-callout` into a `<paw:admin-callout>` tag (4+ uses).
- Consolidate `conversation-bubble` into `<paw:conversation-bubble>` (2 uses across `report-detail.jsp` and `product-reports.jsp`).
- Consolidate `stat-pill` and `reason-chip` (currently only in `reports-by-product.jsp` — single use, no duplication yet).
- Consolidate `admin-panel` shell (5+ uses) into `<paw:admin-panel>`.
- Generic modal-close button (currently hand-written `<button data-bs-dismiss="modal">…</button>` in 6+ JSPs).
