# Rent The Slopes — how to build with this design system

Rent The Slopes is a snow-gear rental marketplace (Argentina). The look is alpine and editorial:
cerulean/prussian blues, generous rounded surfaces, soft low-opacity shadows, Manrope type,
and quick 190–200ms transitions. Nothing brutalist, nothing maximalist.

These components are a 1:1 React port of the production app's own UI, styled by the app's real
stylesheets. Reuse them and the app's class vocabulary — do not invent new visual language.

## Setup — no provider needed

There is **no theme provider, context, or wrapper component**. Every component styles itself from
CSS custom properties inherited from `:root`, so a component renders correctly on its own:

```jsx
<Button text="Reservar ahora" variant="primary" />
```

Two things must be true for the page:

1. **The stylesheet is loaded.** All tokens, fonts, and component styles reach the page through
   `styles.css` (it `@import`s the token layer, Bootstrap 5.3.8, bootstrap-icons, Manrope, and
   every component sheet). Without it, components render as unstyled HTML.
2. **Light/dark is an attribute on the root element**, not a prop:
   `<html data-theme="light">` or `<html data-theme="dark">`. Every token has a dark value, so
   nothing else changes. Set it before first paint to avoid a flash. `ThemeToggle` is the UI for
   it, but the attribute is what actually themes the page.

**Icons** are Bootstrap Icons, written as an `<i>` element: `<i className="bi bi-snow2" aria-hidden="true" />`.
Components that take an icon expect just the icon class name (`iconClass="bi-plus-lg"`).

**Bootstrap 5.3.8 CSS is bundled**, so its grid and utilities are available and already
theme-aware (`--bs-*` variables are remapped onto the tokens below). Bootstrap's **JavaScript is
not** — modals, dropdowns, collapses and tabs in these components are React state. Modal
components are controlled: pass `open` and `onClose`.

## The styling idiom

Style through **component props first, then Bootstrap utilities, then the app's own classes**.
Write custom CSS only for layout glue, and only with tokens.

**Colors, shadows and depth always come from a token — never a hex literal.** These are the
semantic ones (each has a light and a dark value):

| Group | Tokens |
|---|---|
| Surfaces | `--color-bg`, `--color-surface`, `--color-surface-elev`, `--color-surface-muted`, `--color-surface-hover` |
| Text | `--color-text`, `--color-text-muted`, `--color-text-subtle`, `--color-text-on-accent` |
| Borders | `--color-border`, `--color-accent-border`, `--color-danger-border`, `--color-success-border` |
| Accent | `--color-accent`, `--color-accent-hover`, `--color-accent-soft`, `--color-accent-strong` |
| Status | `--color-danger`, `--color-success`, `--color-warning` (each with `-soft`, `-text`, `-border` variants), `--color-under-review` (base + `-text` only) |
| Domain | `--color-star` (every rating star), `--color-copper*` (provider voice in conversations) |
| Overlays | `--color-overlay`, `--color-overlay-strong`, `--color-glass`, `--color-glass-opaque` |
| Shadows | `--shadow-card`, `--shadow-card-hover`, `--shadow-modal` |
| Layering | `--z-sticky`, `--z-lightbox`, `--z-calendar`, `--z-calendar-floating`, `--z-navbar-menu`, `--z-toast` |

**Typography** is a two-class pair: `.text` plus one scale class —
`.text-h1`, `.text-h2`, `.text-h3`, `.text-h4`, `.text-body`, `.text-subtitle`, `.text-meta`,
`.text-inline`. Prefer the `H1`–`H4` and `P` components, which apply the pair for you.

**Page structure** uses four classes:

- `.page-shell` — full-width wrapper with consistent side padding.
- `.section-secondary` — the canonical content block below the hero (variants
  `--white`, `--transparent`, `--compact`).
- `.surface-card` — the canonical card surface (`--color-surface`, 1.1rem radius, `--shadow-card`).
- `.page-header` — page title block (use the `PageHeader` component).

**Buttons** are the most complete part of the system: `Button` with `variant` of
`primary` (gradient, the default), `secondary`, `outline`, `danger`, `danger-soft`, `success`,
`success-soft`, and `size` of `sm` / `md` / `lg`. Pass `href` to render a link that looks like a
button. Do not hand-roll a `<button>`.

**Radii** in use: `9999px` for pills, buttons and badges; `1.5rem` for large cards; `1.1rem` for
`.surface-card`; `1rem` for inputs and modals; `12px` for compact attribute chips.

**Breakpoints** are max-width and mobile-first: `991.98px` (tablet) and `575.98px` (mobile) for
layout; card grids also break at `900px` and `600px`. Reuse these — don't introduce `768px`.

Never use `!important`, and never put a raw hex color in a style you write.

## Where the truth is

- `_ds/<folder>/styles.css` and the sheets it imports — the real, complete CSS. Read it before
  styling anything non-trivial; it is the same file the production app serves.
- `components/<group>/<Name>/<Name>.d.ts` — the exact props of a component.
- `components/<group>/<Name>/<Name>.prompt.md` — per-component usage notes.

## An idiomatic screen

Library components carry the UI; your own layout glue uses Bootstrap utilities and tokens.

```jsx
<div className="page-shell">
  <PageHeader
    title="Catálogo"
    subtitle="Equipos disponibles en Bariloche"
    countText="12 productos encontrados"
  >
    <Button text="Publicar equipo" iconClass="bi-plus-lg" href="/publish" />
  </PageHeader>

  <section className="section-secondary section-secondary--compact">
    <div className="row g-4">
      {products.map((p) => (
        <div className="col-12 col-sm-6 col-xl-4" key={p.id}>
          <ProductCard
            product={p}
            price={{ amount: p.price, currencySymbol: 'AR$' }}
            href={`/products/${p.id}`}
            onToggleFavorite={() => toggleFavorite(p.id)}
          />
        </div>
      ))}
    </div>

    <Pagination currentPage={page} totalPages={total} onPageChange={setPage} />
  </section>
</div>
```

Copy is **Spanish (Argentina)**, voseo, sentence case — "Reservá ahora", "Publicá tu equipo".
Prices render with the currency symbol before the amount and a dot as thousands separator:
`AR$ 18.500`.
