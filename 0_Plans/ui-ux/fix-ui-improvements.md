# UI Fixes & Improvements

Audit date: 2026-05-29  
Branch: main (commit `b173857d`)

---

## High Priority — Accessibility / Standards

### 1. Missing `lang` attribute on `<html>` in 20+ views

Only `rent/review.jsp` has it right (`lang="${pageContext.response.locale}"`). Every other JSP has a bare `<html>`. This is flagged by the cátedra checklist and breaks screen readers.

Affected files (representative):
```
WEB-INF/views/catalog/catalog.jsp
WEB-INF/views/dashboard/rents-list.jsp
WEB-INF/views/products/detail.jsp
WEB-INF/views/auth/login.jsp
WEB-INF/views/publish/publishProduct.jsp
... and ~16 more
```

Fix — change every `<html>` to:
```html
<html lang="${pageContext.response.locale}">
```

---

### 2. Hardcoded hex colors inside inline JS styles — breaks dark mode

`products/detail.jsp:624–649` and `admin/products.jsp:215–246` both do:

```js
iconBg.style.background = '#fef3c7';   // warning bg
iconEl.style.color      = '#d97706';   // warning icon
iconBg.style.background = '#fee2e2';   // danger bg
iconEl.style.color      = '#dc2626';   // danger icon
```

These values exist as CSS tokens but are hardcoded in JS, so they do not respond to dark mode.

Fix — add two utility classes to CSS (e.g. `components.css`):
```css
.icon-state--warning { background: var(--color-warning-soft); color: var(--color-warning); }
.icon-state--danger  { background: var(--color-danger-soft);  color: var(--color-danger); }
```

Then replace the four `style` assignments in JS with class toggling:
```js
// warning
iconBg.className = 'icon-state--warning';

// danger
iconBg.className = 'icon-state--danger';
```

The pattern is identical in both files — extract it into a shared JS helper function to avoid duplication.

---

### 3. Product card images missing `loading="lazy"`

`product-card.tag:68` and `:75` both render `<img>` without `loading="lazy"`. The catalog grid renders many cards; missing lazy loading blocks initial rendering.

```jsp
<%-- current --%>
<img class="product-card__image ..." src="..." alt="..." />

<%-- fix --%>
<img class="product-card__image ..." src="..." alt="..." loading="lazy" />
```

Companion fix — the hero image on `landing.jsp:29` is the LCP element; add `fetchpriority="high"` to hint the browser:
```html
<img src="${heroImgUrl}" alt="..." class="hero_image" fetchpriority="high" />
```

---

## Medium Priority — Code Quality

### 4. `components.css` has 7,336 lines — 6,235 are commented-out dead code

The file is almost entirely a graveyard of superseded styles. The browser downloads and parses all 7,336 lines on every page load even though only ~200 lines are live. The active code is already split into focused files (`buttons.css`, `badges.css`, `cards.css`, etc.).

Fix — delete all commented-out blocks. Git history preserves them if needed.

---

### 5. All 21 CSS files are loaded globally on every page

`head.jsp` unconditionally includes `stats.css`, `dashboard.css`, `publish.css`, etc. even on the landing page. Not a hard bug under HTTP/2, but adds unnecessary CSS surface and increases specificity conflict risk.

Optional fix — add a `extraCss` JSP fragment attribute to `head.jsp` and pass page-specific sheets from each view that needs them.

---

### 6. `landing.jsp` passes raw hex to `<paw:h1>` — produces non-existent CSS class

`landing.jsp:32`:
```jsp
<paw:h1 text="${heroTitle}" color="#ffffff" cssClass="..." />
```

`h1.tag` wires `color` to `text-color-${c}`, so this produces `class="text-color-#ffffff"` — which does not exist in the stylesheet. Text appears white only by coincidence from other rules.

Fix:
```jsp
<paw:h1 text="${heroTitle}" cssClass="... text-white" />
```
or define a `color="white"` token that maps to an existing utility class.

---

## Low Priority — Polish

### 7. `h1.tag:12` uses non-standard EL `+=` concatenation

```jsp
<c:set var="colorClass" value="${not empty c ? 'text-color-' += c : ''}" />
```

`+=` is not standard EL. Works in some containers but is fragile.

Fix:
```jsp
<c:set var="colorClass" value="${not empty c ? 'text-color-'.concat(c) : ''}" />
```

---

### 8. Hero image `alt` on `landing.jsp` can be empty

`landing.jsp:29`:
```jsp
<img src="${heroImgUrl}" alt="<c:out value='${heroImageAlt}'/>" class="hero_image">
```

If `heroImageAlt` is null/empty the `alt` resolves to an empty string. If the image is decorative, use `alt=""` explicitly. If it is content, ensure the controller always passes a non-empty value.

---

---

## High Priority — Forms

### 9. Missing `autocomplete` on auth form fields

`auth/login.jsp` and `auth/register.jsp` pass no `autocomplete` attribute to `<paw:text-input>`, which defaults to `autocomplete="on"` — a generic hint that password managers and browsers cannot use to distinguish email from passwords. Without the precise values, browser autofill often fails silently.

The `text-input.tag` already supports an `autocomplete` attribute (line 21). It just needs to be wired at the call site.

```jsp
<%-- login.jsp — email field --%>
<paw:text-input path="email" type="email" autocomplete="email" ... />

<%-- login.jsp — password field --%>
<paw:text-input path="password" type="password" autocomplete="current-password" ... />

<%-- register.jsp — email field --%>
<paw:text-input path="email" type="email" autocomplete="email" ... />

<%-- register.jsp — password field --%>
<paw:text-input path="password" type="password" autocomplete="new-password" ... />

<%-- register.jsp — confirm password --%>
<paw:text-input path="confirmPassword" type="password" autocomplete="new-password" ... />

<%-- forgot-password email field (inside login.jsp modal) --%>
<paw:text-input path="email" type="email" autocomplete="email" ... />
```

---

### 10. No `novalidate` on Spring `<form:form>` elements

Every `<form:form>` in the project is missing `novalidate="novalidate"`:
- `auth/register.jsp:51`
- `auth/login.jsp:76` and `:122` (forgot-password form)
- `publish/publishProduct.jsp:43`
- `edit/editProduct.jsp:46`

Without `novalidate`, the browser's native validation tooltip fires before Spring's `<form:errors>` messages appear. On mobile this is especially disruptive — the browser popup blocks the custom error UI.

Fix — add `novalidate="novalidate"` to every `<form:form>`:
```jsp
<form:form modelAttribute="registerForm" action="${postPath}" method="post"
           novalidate="novalidate">
```

---

### 11. No navbar or footer on error pages — users are stranded

`error/404.jsp`, `error/403.jsp`, `error/500.jsp`, and `error/413.jsp` each include `head.jsp` for CSS but render no navbar or footer. A user who lands on an error page has no navigation — the only escape is the browser back button.

Fix — add `<paw:navbar loggedUser="${loggedUser}" />` and `<paw:footer />` to all four error views, the same way every other view does it.

Note: `loggedUser` may be null on error pages (the `CurrentUserAdvice` may not run for certain error paths). Pass it defensively:
```jsp
<paw:navbar loggedUser="${loggedUser}" />
```
The navbar tag already handles a null `loggedUser` by rendering the guest state.

---

## Medium Priority — Accessibility

### 12. Active page in pagination missing `aria-current="page"`

`pagination.tag` renders the active page as:
```jsp
<li class="page-item active">
    <span class="page-link">${p}</span>
</li>
```

Screen readers identify the active page by the Bootstrap `active` class visually, but `aria-current="page"` is the standard semantic signal. Without it, a screen reader user navigating the pagination list has no way to know which page they are on.

Fix in `pagination.tag`:
```jsp
<li class="page-item active">
    <span class="page-link" aria-current="page">${p}</span>
</li>
```

---

### 13. Reservation modal lacks focus management

`modal.tag` opens the custom reservation modal by adding a CSS class:
```js
modal.classList.add('modal-overlay--visible');
```

There is no `.focus()` call afterwards, and the modal container has no `tabindex="-1"`. When the modal opens, focus remains on the trigger button behind the overlay. A keyboard user cannot reach the modal contents.

Fix in `modal.tag` — add `tabindex="-1"` to the modal container and focus it on open:
```jsp
<div id="reservationModal" class="modal-overlay" tabindex="-1" ...>
```
```js
function openModal() {
    modal.classList.add('modal-overlay--visible');
    modal.focus();
}
```
After close, return focus to the trigger:
```js
function closeModal() {
    modal.classList.remove('modal-overlay--visible');
    triggerButton.focus();   // store ref before opening
}
```

---

## Medium Priority — Data Formatting

### 14. Stat card numbers rendered without thousands separators

`stat-card.tag:20` and `:32` output raw numbers:
```jsp
<c:out value="${value}"/>
```

On the statistics page (`statistics/product.jsp`), stats like total views (e.g. `12847`) and total rents render as plain integers. Only the revenue card uses `<fmt:formatNumber>`. This is inconsistent and harder to read at a glance.

Fix — wrap every numeric stat value in `<fmt:formatNumber>`:
```jsp
<%-- In stat-card.tag, replace the raw output --%>
<fmt:formatNumber value="${value}" type="number" var="formattedValue"/>
<c:out value="${formattedValue}"/>
```

If `value` can be non-numeric (e.g. a string label), gate it:
```jsp
<c:choose>
    <c:when test="${numeric}">
        <fmt:formatNumber value="${value}" type="number"/>
    </c:when>
    <c:otherwise>
        <c:out value="${value}"/>
    </c:otherwise>
</c:choose>
```

---

## Medium Priority — Head / SEO

### 15. No `<meta name="description">` in `head.jsp`

`head.jsp` has `charset`, `viewport`, and `title` but no `<meta name="description">`. Every page served to an unauthenticated user (landing, catalog, product detail) appears in search results without a snippet, which hurts discoverability.

Fix — add a `description` variable to `head.jsp` (defaulting to a generic app description) and let individual views override it:
```jsp
<%-- head.jsp --%>
<c:if test="${empty metaDescription}">
    <c:set var="metaDescription" value="Rent The Slopes — alquiler de equipamiento de ski y snowboard"/>
</c:if>
<meta name="description" content="<c:out value='${metaDescription}'/>">
```
Then pages like `product/detail.jsp` can set:
```jsp
<c:set var="metaDescription" value="${product.title} — ${product.description}"/>
```
before including `head.jsp`.

---

## Low Priority — Polish

### 16. Auto-spinner fires even when client-side validation fails

`head.jsp` attaches a universal submit handler that disables the button and shows a spinner on any form submit event. It does not check whether the browser's native validation or custom JS validation has blocked the submission.

Scenario: user submits a form that has a JS-level `e.preventDefault()` guard (e.g. the password-match check on the register form). The spinner fires, the button is disabled, but the form never navigates. The user is stuck until they reload.

The individual forms work around this by having their own handlers that run before the global one, but the guard is implicit and fragile.

Fix — in the global handler in `head.jsp`, check `form.checkValidity()` before disabling:
```js
form.addEventListener('submit', function(e) {
    if (!form.checkValidity()) return;   // let browser/Spring handle invalid state
    btn.disabled = true;
    // show spinner ...
});
```

---

### 17. Empty state CSS class names are inconsistent across views

Each view uses a different class for its empty-state shell:
- `dashboard/rents-list.jsp` → `.dashboard-empty`
- `favorites/favorites.jsp` → `.favorites-empty`
- `history/list.jsp` → `.favorites-empty` (reuses favorites class)
- `my-listings/products.jsp` → `.empty-state-shell`

The visual pattern is identical (icon + heading + paragraph + CTA). Consolidate to a single `.empty-state` utility class in `base.css` and remove the per-page duplicates.

---

## Summary

| # | File | Issue | Severity |
|---|---|---|---|
| 1 | 20+ JSPs | `<html>` without `lang=` attribute | High |
| 2 | `detail.jsp`, `admin/products.jsp` | Hardcoded hex in JS inline styles, breaks dark mode | High |
| 3 | `product-card.tag` | No `loading="lazy"` on card images | High |
| 9 | `auth/login.jsp`, `auth/register.jsp` | Missing `autocomplete` on auth form fields | High |
| 10 | All `<form:form>` tags | No `novalidate` — browser validation conflicts with Spring errors | High |
| 11 | `error/404.jsp`, `403.jsp`, `500.jsp`, `413.jsp` | No navbar/footer — users stranded on error pages | High |
| 4 | `components.css` | 6,235 lines of commented-out dead code | Medium |
| 5 | `head.jsp` | All 21 CSS files loaded globally on every page | Medium |
| 6 | `landing.jsp:32` | `color="#ffffff"` produces non-existent CSS class | Medium |
| 12 | `pagination.tag` | Active page missing `aria-current="page"` | Medium |
| 13 | `modal.tag` | Reservation modal lacks focus management (no `tabindex`, no `.focus()`) | Medium |
| 14 | `stat-card.tag`, `statistics/product.jsp` | Numbers rendered without thousands separators | Medium |
| 15 | `head.jsp` | No `<meta name="description">` tag | Medium |
| 7 | `h1.tag:12` | Non-standard `+=` EL concatenation | Low |
| 8 | `landing.jsp:29` | Hero `alt` can resolve to empty string | Low |
| 16 | `head.jsp` | Auto-spinner fires even when JS validation blocks submission | Low |
| 17 | Multiple views | Empty state CSS classes inconsistent across views | Low |
