# Plan — Light / Dark Mode with Navbar Toggle

> After approval, copy this file to `0_Plans/plan_dark-mode.md` (PAW project convention in `CLAUDE.md`).

## Context

The app currently has a single, light-only color scheme spread across three CSS files:

- `webapp/src/main/webapp/css/colors.css` — five brand vars (`--prussian-blue`, `--rich-cerulean`, `--alice-blue`, `--faded-copper`, `--deep-crimson`).
- `webapp/src/main/webapp/css/components.css` — defines a second set of tokens (`--slate-*`, `--cyan-*`, `--btn-*`) and **hundreds of component rules with hardcoded hex colors** (`#ffffff`, `#0b132b`, `#475569`, `#dc2626`, `#164e63`, `rgba(0,0,0,0.4)`, gradients, `color-mix` calls referencing brand vars, etc.).
- `webapp/src/main/webapp/css/profile.css` — same pattern with more hardcoded fallbacks like `var(--prussian-blue, #0b132b)`.

Because colors are hardcoded per component, there is no single knob to flip. The goal of this feature is two-fold:

1. **Refactor** all color usage to a small set of **semantic tokens** (`--color-bg`, `--color-surface`, `--color-text`, `--color-accent`, etc.) so the palette becomes swappable from one place.
2. **Add a dark mode** using palette **D "Nordic Navy"** (user-selected) activated by a toggle in the navbar, persisted in `localStorage`, with `prefers-color-scheme` as the default.

**Hard constraint from the user: no layout, spacing, sizing, or distribution changes — only colors.** Every existing selector keeps its current geometry; only the color-producing declarations (`color`, `background`, `background-color`, `border-color`, `box-shadow`, `fill`, gradient stops, `outline`) are touched.

## Selected palette — Nordic Navy (D)

| Role            | Light (current)                       | Dark (new)    |
|-----------------|---------------------------------------|---------------|
| `--color-bg`           | `#f8fafc` (slate-50)           | `#10161f`     |
| `--color-surface`      | `#ffffff`                      | `#1a2130`     |
| `--color-surface-elev` | `#ffffff` + shadow             | `#232c3f`     |
| `--color-border`       | `#e2e8f0` (slate-200)          | `#2d3a52`     |
| `--color-text`         | `#0f172a` / `#0b132b`          | `#e5ecf6`     |
| `--color-text-muted`   | `#475569` (slate-600)          | `#a8b8d1`     |
| `--color-text-subtle`  | `#64748b` (slate-500)          | `#8fa1bd`     |
| `--color-accent`       | `#427aa1` (rich-cerulean)      | `#6aa9d6`     |
| `--color-accent-hover` | `#0891b2` (cyan-600)           | `#8bc9e8`     |
| `--color-accent-soft`  | `#ecfeff` (cyan-50)            | `#1e2a3d`     |
| `--color-primary`      | gradient cyan-500 → blue-600   | `#6aa9d6` → `#8bc9e8` |
| `--color-on-accent`    | `#ffffff`                      | `#0b1220`     |
| `--color-danger`       | `#dc2626`                      | `#f87171`     |
| `--color-danger-soft`  | `#fee2e2`                      | `#3a1d1d`     |
| `--color-success`      | `#116149`                      | `#4ade80`     |
| `--color-warning`      | `#7a5a12`                      | `#fbbf24`     |
| `--color-overlay`      | `rgba(0,0,0,0.4)`              | `rgba(0,0,0,0.65)` |
| `--color-footer-bg`    | `#0f172a` (slate-900)          | `#0a0f18`     |
| `--shadow-card`        | `0 8px 20px rgba(11,19,43,0.08)` | `0 8px 20px rgba(0,0,0,0.5)` |

## Approach (phases)

This is a **frontend-only** feature. The standard PAW layered phases (models / persistence / services) do not apply — there is nothing to persist server-side and no business logic. Preference is stored client-side in `localStorage` (no cookie, no DB, no service). The phases below reflect what the work actually is.

---

### PHASE 1 — Token system in `colors.css`

**File:** `webapp/src/main/webapp/css/colors.css`

Rewrite as two blocks: the light-mode defaults under `:root`, and the dark-mode overrides under `:root[data-theme="dark"]`. Keep the five existing brand vars for backward compatibility during the refactor, but add the full semantic token set.

```css
:root {
  /* Brand (kept for backward compatibility; refactor will phase them out) */
  --alice-blue:    #ebf2fa;
  --rich-cerulean: #427aa1;
  --deep-crimson:  #931f1d;
  --faded-copper:  #937b63;
  --prussian-blue: #0b132b;

  /* Semantic tokens — LIGHT */
  --color-bg:              #f8fafc;
  --color-surface:         #ffffff;
  --color-surface-elev:    #ffffff;
  --color-surface-muted:   #f1f5f9;
  --color-border:          #e2e8f0;
  --color-border-strong:   #cbd5e1;

  --color-text:            #0b132b;
  --color-text-muted:      #475569;
  --color-text-subtle:     #64748b;
  --color-text-on-accent:  #ffffff;

  --color-accent:          #427aa1;
  --color-accent-hover:    #0891b2;
  --color-accent-soft:     #ecfeff;
  --color-accent-border:   #a5f3fc;

  --color-primary-grad:    linear-gradient(90deg, #06b6d4 0%, #2563eb 100%);
  --color-primary-grad-hover: linear-gradient(90deg, #0891b2 0%, #1d4ed8 100%);

  --color-danger:          #dc2626;
  --color-danger-hover:    #b91c1c;
  --color-danger-soft:     #fee2e2;
  --color-danger-border:   #fca5a5;
  --color-danger-text:     #b91c1c;

  --color-success:         #116149;
  --color-success-soft:    #ecfdf5;
  --color-success-text:    #065f46;

  --color-warning:         #7a5a12;

  --color-overlay:         rgba(0, 0, 0, 0.4);
  --color-overlay-strong:  rgba(0, 0, 0, 0.85);

  --color-footer-bg:       #0f172a;
  --color-footer-text:     #e2e8f0;
  --color-footer-title:    #ffffff;

  --shadow-card:           0 8px 20px rgba(11, 19, 43, 0.08);
  --shadow-card-hover:     0 14px 28px rgba(11, 19, 43, 0.12);
  --shadow-modal:          0 20px 40px rgba(0, 0, 0, 0.15);
}

:root[data-theme="dark"] {
  --color-bg:              #10161f;
  --color-surface:         #1a2130;
  --color-surface-elev:    #232c3f;
  --color-surface-muted:   #1e2638;
  --color-border:          #2d3a52;
  --color-border-strong:   #3a4a66;

  --color-text:            #e5ecf6;
  --color-text-muted:      #a8b8d1;
  --color-text-subtle:     #8fa1bd;
  --color-text-on-accent:  #0b1220;

  --color-accent:          #6aa9d6;
  --color-accent-hover:    #8bc9e8;
  --color-accent-soft:     #1e2a3d;
  --color-accent-border:   #3a5478;

  --color-primary-grad:       linear-gradient(90deg, #6aa9d6 0%, #8bc9e8 100%);
  --color-primary-grad-hover: linear-gradient(90deg, #8bc9e8 0%, #a8d4ee 100%);

  --color-danger:          #f87171;
  --color-danger-hover:    #fca5a5;
  --color-danger-soft:     #3a1d1d;
  --color-danger-border:   #7f1d1d;
  --color-danger-text:     #fca5a5;

  --color-success:         #4ade80;
  --color-success-soft:    #0f2a1f;
  --color-success-text:    #86efac;

  --color-warning:         #fbbf24;

  --color-overlay:         rgba(0, 0, 0, 0.65);
  --color-overlay-strong:  rgba(0, 0, 0, 0.92);

  --color-footer-bg:       #0a0f18;
  --color-footer-text:     #a8b8d1;
  --color-footer-title:    #e5ecf6;

  --shadow-card:           0 8px 20px rgba(0, 0, 0, 0.5);
  --shadow-card-hover:     0 14px 28px rgba(0, 0, 0, 0.6);
  --shadow-modal:          0 20px 40px rgba(0, 0, 0, 0.7);
}
```

Add a base rule so the `<body>` itself picks up the background:

```css
body { background-color: var(--color-bg); color: var(--color-text); }
```

**Risk:** adding a `body { background-color }` where none exists today could be perceived as a visual change. Current `components.css` already uses `.page-bg { background-color: var(--slate-50) }`; if the body is always wrapped in a `.page-bg` container, the body rule is invisible in light mode. To stay safe, add a **transition** for smooth theme switching (`transition: background-color 200ms ease, color 200ms ease`).

---

### PHASE 2 — Refactor hardcoded colors in `components.css`

**File:** `webapp/src/main/webapp/css/components.css` (~2860 lines)

Goal: replace every hex / rgb / rgba / existing-brand-var color with a semantic token. **Do not change any non-color property** (no width/height/padding/margin/display/grid/flex/font-size/line-height changes).

Categorized edits to make (exhaustive list — the implementer must search-and-replace carefully, verifying each match):

1. **Drop the duplicate token block at the top of `components.css`** (lines ~15–24 `:root { --slate-50 … --cyan-600 }` and lines ~121–131 `:root { --btn-cyan-* --btn-blue-* }`). These are superseded by `colors.css`. Keep them only if used as _intermediate_ values inside a gradient; otherwise delete.

2. **Global neutrals** — rewrite every `var(--slate-*)` and `var(--cyan-*)` reference to the appropriate semantic token:
   - `var(--slate-50)`  → `var(--color-bg)`
   - `var(--slate-100)` → `var(--color-surface-muted)`
   - `var(--slate-200)` → `var(--color-border)`
   - `var(--slate-500)` → `var(--color-text-subtle)`
   - `var(--slate-600)` → `var(--color-text-muted)`
   - `var(--slate-900)` → `var(--color-text)`
   - `var(--cyan-50)`   → `var(--color-accent-soft)`
   - `var(--cyan-600)`  → `var(--color-accent-hover)`

3. **Brand vars** used in component styling:
   - `var(--prussian-blue)` → `var(--color-text)` (when used for text) or `var(--color-footer-bg)` (when used for the dark footer CTA backgrounds, e.g. `.location-card__cta`)
   - `var(--rich-cerulean)` → `var(--color-accent)`
   - `var(--alice-blue)`    → `var(--color-accent-soft)` or `var(--color-surface-muted)` depending on context (review per usage).
   - `var(--deep-crimson)`  → `var(--color-danger)`
   - `var(--faded-copper)`  → keep as brand accent (single usage in `.text-color-faded-copper`; map to a new `--color-brand-copper` with light=`#937b63`, dark=`#b89a7f`).

4. **Hardcoded hex colors** — replace per role:
   - `#ffffff` used as surface/background → `var(--color-surface)`
   - `#ffffff` used as text-on-accent (buttons, CTAs, footer titles) → `var(--color-text-on-accent)` or `var(--color-footer-title)`
   - `#0b132b`, `#0f172a` as text → `var(--color-text)`
   - `#475569`, `#64748b` as text → `var(--color-text-muted)` / `var(--color-text-subtle)`
   - `#e2e8f0` as border → `var(--color-border)`
   - `#dc2626`, `#b91c1c`, `#991b1b` danger → `var(--color-danger*)`
   - `#fee2e2`, `#fecaca`, `#fca5a5` danger-soft → `var(--color-danger-soft / -border)`
   - `#116149`, `#065f46`, `#ecfdf5` success → `var(--color-success*)`
   - `#7a5a12`, `#8c5b28`, `#7f1d1d` status colors → keep but move to `colors.css` as `--color-status-*` tokens so the dark theme can re-map them.
   - `rgba(0,0,0, …)` overlays → `var(--color-overlay)` / `var(--color-overlay-strong)`
   - `rgba(255,255,255, …)` "glass" backgrounds (`.product-card__arrow`, `.btn-outline-custom`) → add `--color-glass: rgba(255,255,255,0.72)` in light, `rgba(26,33,48,0.72)` in dark.
   - Gradients: `linear-gradient(90deg, var(--btn-cyan-500), var(--btn-blue-600))` → `var(--color-primary-grad)`.

5. **`color-mix()` calls** (e.g. `color-mix(in srgb, var(--prussian-blue) 14%, transparent)`) — rewrite using the new tokens: `color-mix(in srgb, var(--color-text) 14%, transparent)`. The function keeps working; only the referenced var changes.

6. **Explicit sections that need extra care**:
   - `.demo-hero` (line ~36): hardcoded cyan→blue gradient → `background: var(--color-primary-grad)`.
   - `.navbar.bg-white` in `navbar.tag` — override via `.navbar { background-color: var(--color-surface) !important }` in `components.css` (the `bg-white` Bootstrap utility won't flip by itself).
   - `.footer-wrapper`: `background-color: var(--slate-900)` → `var(--color-footer-bg)`.
   - `.hero_overlay`: keep the cerulean tint; switch to `var(--color-accent)`.
   - `.lightbox-overlay`, `.modal-overlay`: `rgba(0,0,0,0.85/0.4)` → `var(--color-overlay-strong)` / `var(--color-overlay)`.
   - `.modal-box { background: white }` → `var(--color-surface)`; `.modal-box__title { color: var(--slate-900) }` → `var(--color-text)`.
   - `.product-card` hover box-shadow uses `color-mix(… prussian-blue 12%)` — works as-is after var rename.
   - Publish page: `.publish-upload-shell` gradient uses `rgba(255,255,255,0.92)` → map via glass token.
   - Calendar: `.calendar-picker__nav { background-color: #ffffff }` → `var(--color-surface)`; `color: var(--prussian-blue)` → `var(--color-text)`.

7. **Navbar-specific (`.navbar .navbar-profile`, `.navbar-menu__item`, `.dropdown-menu`, etc.)**: every hardcoded `#ffffff`, `var(--slate-*)` and `var(--cyan-*)` mapped per §2/§3. The dropdown hover `background-color: var(--btn-cyan-50)` becomes `var(--color-accent-soft)`.

**Method:** make the edits in-place in `components.css`. After each logical section (navbar, footer, product-card, calendar, publish, modal…), visually diff to confirm **only color-producing properties** changed.

---

### PHASE 3 — Refactor `profile.css`

**File:** `webapp/src/main/webapp/css/profile.css` (~620 lines)

Same rules as Phase 2 for the profile page. Specific items:

- Remove all hex fallbacks inside `var(--token, #hex)` calls — once Phase 1 is live, fallbacks hide dark-mode bugs. Replace with plain `var(--color-*)`.
- `.profile-avatar` linear-gradient using `--btn-cyan-100 → --btn-cyan-500` → `var(--color-primary-grad)`.
- `.profile-avatar__overlay { background: rgba(11,19,43,0.52) }` → `var(--color-overlay)`.
- `.profile-tw-period { background: var(--prussian-blue); color: #fff }` → `background: var(--color-accent); color: var(--color-text-on-accent);` (prussian-blue in dark mode would be invisible).
- `.profile-flash` / `.profile-flash--error` backgrounds → `var(--color-success-soft)` / `var(--color-danger-soft)` with matching text colors.
- `.profile-tw-drum__face` bottom inset shadow `rgba(15,23,42,0.1)` → replace with a dark-mode-aware `var(--shadow-inset-drum)` token defined in `colors.css`.

---

### PHASE 4 — Toggle UI (navbar)

**New file:** `webapp/src/main/webapp/WEB-INF/tags/theme-toggle.tag`

```jsp
<%@ tag language="java" pageEncoding="UTF-8" body-content="empty" trimDirectiveWhitespaces="true" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>

<button type="button"
        class="theme-toggle"
        id="themeToggleBtn"
        aria-label="<spring:message code='navbar.theme.toggle' />"
        data-label-light="<spring:message code='navbar.theme.light' />"
        data-label-dark="<spring:message code='navbar.theme.dark' />">
    <i class="bi bi-sun-fill theme-toggle__icon theme-toggle__icon--light"></i>
    <i class="bi bi-moon-stars-fill theme-toggle__icon theme-toggle__icon--dark"></i>
</button>
```

Uses existing Bootstrap Icons (already loaded in `head.jsp`). Two icons stacked; CSS shows the right one per theme.

**Modify:** `webapp/src/main/webapp/WEB-INF/tags/navbar.tag`

Register the tag at the top:

```jsp
<%@ taglib prefix="t" tagdir="/WEB-INF/tags" %>
```

Insert `<t:theme-toggle />` inside the right-side `<ul class="navbar-nav ms-2 …">` as a `<li class="nav-item d-flex align-items-center">` **before** the login/profile item. This is a navbar content addition — not a layout change to existing elements.

**Add CSS in `components.css` (new section, no existing rule edited):**

```css
.theme-toggle {
  display: inline-flex; align-items: center; justify-content: center;
  width: 2.25rem; height: 2.25rem;
  padding: 0; margin: 0 0.4rem;
  border-radius: 9999px;
  border: 1px solid var(--color-border);
  background-color: var(--color-surface);
  color: var(--color-text-muted);
  cursor: pointer;
  transition: background-color 0.15s ease, color 0.15s ease, border-color 0.15s ease;
}
.theme-toggle:hover,
.theme-toggle:focus-visible {
  background-color: var(--color-accent-soft);
  color: var(--color-accent-hover);
  border-color: var(--color-accent-border);
}
.theme-toggle__icon { font-size: 1rem; line-height: 1; }
.theme-toggle__icon--dark  { display: none; }
:root[data-theme="dark"] .theme-toggle__icon--light { display: none; }
:root[data-theme="dark"] .theme-toggle__icon--dark  { display: inline-block; }
```

---

### PHASE 5 — Theme persistence & FOUC prevention

**Modify:** `webapp/src/main/webapp/WEB-INF/views/layout/head.jsp`

Insert a **blocking inline script BEFORE** the `<link rel="stylesheet" href="${colorsCssUrl}" />` line so the `data-theme` attribute is set before any CSS paints. This prevents a flash of the wrong theme on reload.

```jsp
<script>
    (function () {
        try {
            var stored = localStorage.getItem('rts-theme');
            var prefersDark = window.matchMedia && window.matchMedia('(prefers-color-scheme: dark)').matches;
            var theme = stored || (prefersDark ? 'dark' : 'light');
            document.documentElement.setAttribute('data-theme', theme);
        } catch (e) { /* localStorage unavailable — stay on light */ }
    }());
</script>
```

Also append (non-blocking, after the stylesheets) the toggle handler:

```jsp
<script defer>
    (function () {
        function apply(theme) {
            document.documentElement.setAttribute('data-theme', theme);
            try { localStorage.setItem('rts-theme', theme); } catch (e) {}
        }
        document.addEventListener('click', function (e) {
            var btn = e.target.closest('#themeToggleBtn');
            if (!btn) return;
            e.preventDefault();
            var current = document.documentElement.getAttribute('data-theme') || 'light';
            apply(current === 'dark' ? 'light' : 'dark');
        });
    }());
</script>
```

No new JS file — follow the existing pattern of inline scripts in `head.jsp` (password-toggle is already there).

---

### PHASE 6 — i18n messages

**Modify:** `webapp/src/main/resources/i18n/messages.properties`

```properties
navbar.theme.toggle = Cambiar tema
navbar.theme.light  = Modo claro
navbar.theme.dark   = Modo oscuro
```

---

### PHASE 7 — Verification

No backend → no unit tests. Manual verification is the acceptance criterion.

1. `cd webapp && mvn jetty:run` (from project root → `webapp`).
2. Open `http://localhost:8080/`.
3. **Light-mode regression pass** (default): click through every route and confirm zero visual difference vs. `main`:
   - `/` landing
   - `/catalog/bariloche` (catalog + filter panel + product cards + pagination)
   - `/products/{id}` (product detail + image carousel + lightbox + reservation modal + calendar picker)
   - `/publish` (publish form + image upload preview grid + success modal)
   - `/profile` (identity card + inline editing + time wheel + password modal + photo modal)
   - `/my-listings`, `/my-rentals`, `/my-requests`, `/rent/manage/{id}`
   - `/login`, `/register` (auth navbar variant)
   - `/error/404`, `/error/403`, `/error/400`
4. **Toggle**: click the sun/moon button in the navbar. Every page above re-rendered in dark mode; repeat the click-through.
5. **Persistence**: reload each page with dark mode active — **no FOUC** (the inline bootstrap script runs before stylesheets).
6. **System preference**: clear `localStorage.rts-theme`, set OS to dark mode, reload → site loads in dark.
7. **Contrast check**: run Chrome DevTools → Lighthouse (Accessibility) on landing, catalog, product detail, and profile in dark mode. Target: no contrast violations.
8. **Layout guarantee**: open DevTools side-by-side (light vs. dark), toggle and confirm **no element changes position/size**. Anything that moves is a bug and must be fixed by reverting that non-color edit.

---

## Critical files

| Action | File |
|-------|------|
| Rewrite | `webapp/src/main/webapp/css/colors.css` |
| Refactor in place | `webapp/src/main/webapp/css/components.css` |
| Refactor in place | `webapp/src/main/webapp/css/profile.css` |
| Create            | `webapp/src/main/webapp/WEB-INF/tags/theme-toggle.tag` |
| Modify            | `webapp/src/main/webapp/WEB-INF/tags/navbar.tag` |
| Modify            | `webapp/src/main/webapp/WEB-INF/views/layout/head.jsp` |
| Modify            | `webapp/src/main/resources/i18n/messages.properties` |

**Untouched** (explicitly no backend changes): every `.java` file, `persistence/**`, `services/**`, `models/**`, `*-contracts/**`, `schema.sql`, `web.xml`, `WebConfig.java`, `pom.xml` (all modules).

## Risks & mitigations

- **Missed hex literal** → in dark mode a component renders with a light-only color. Mitigation: grep `components.css` + `profile.css` for `#[0-9a-fA-F]{3,8}` and `rgba?\(` after the refactor; every remaining literal must be inside a `var(--color-*)` definition or an intentional brand constant inside a gradient.
- **Bootstrap utility classes** (`.bg-white`, `.text-dark`, `.border`) bypass our tokens. Scan JSPs for these and either replace with custom classes or add selector-specific overrides in `components.css` inside `[data-theme="dark"]`.
- **Non-color edit slipping in** during search-and-replace. Mitigation: review diff per section; any non-color property change is rejected.
- **FOUC** if the bootstrap script is deferred. Mitigation: it is intentionally synchronous and placed before the stylesheets.
- **`color-mix` on SVG data-URLs** (e.g. the select chevron in `.form-select`): the stroke color `%236D84A1` is encoded and will not flip. Mitigation: define two encoded SVG vars in `colors.css` and reference them — or accept the minor mismatch.

## Out of scope

- Server-side persistence of the theme (cookie, user column). `localStorage` is sufficient per the request.
- Restyling any existing component beyond color swaps.
- Adding a third theme (system-only, auto, etc.).
- Reorganizing files into subfolders or splitting `components.css` into per-component sheets.
