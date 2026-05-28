# Design Specification: Product Detail (`/products/9`)
**Source:** `http://localhost:8080/products/9`  •  **Analyzed:** 2026-05-28  •  **Analyst:** Lyra Vasquez

> Machine-readable design specification. Sections 1–11 are computed-style facts extracted via Playwright. Sections 0 and 13 are Lyra's interpretive layer. **Note:** product/9 happens to be the test fixture whose title is the XSS payload `"/><script>alert(22)</script><"` — every analysis below uses it as the example product, but the design observations apply to all product detail pages.

---

## 0. Executive summary

The product detail is the page where the rental decision happens — image carousel left, attributes/price/reserve card right, description below, reviews at the bottom. The layout is solid (a 2-column hero of 591px height, then a `section-secondary` of 399px with reviews) and the calendar picker is correctly built as a `surface-card` popover. But the **reserve card itself** — the single most important interaction surface on the page — does not use the design-system card pattern.

**🚨 Critical finding — same fixture issue as `/catalog`:**

The page title (`<title>` tag) is rendered as `"/><script>alert(22)</script><" — Rent The Slopes`. The H1 is the same string. The reserve-card section ("Completá tus datos para reservar:") echoes it. Playwright's `document.title` returns the literal text, which means the JSP escape is working (script does not execute). But the test data is loud and public. Same recommendation as the catalog: clean the fixture and add a regression test for every render path.

**Key design decisions and their intent:**
- **Two-column hero** (carousel left ~634×475, action panel right) for desktop. Correct convention for marketplace detail pages.
- **Calendar popover uses `surface-card`** (radius 17.6px, cerulean-tinted border, soft shadow). On-system, correct.
- **`section-secondary`** wraps reviews — `padding: 4rem 0`, slate-50 background. Per design-system §4. ✓
- **Image carousel design uses thumbnails 76×76** alongside a 634×475 main image. Standard e-commerce pattern.

**What's working:**
- H1 uses Manrope at hero scale (42.4px / 700 / -0.03em tracking). Consistent with landing.
- H2 "Reseñas" — Manrope 32px / 750. ✓ Per `.text-h2`.
- H4 "Descripción" — Manrope 19.2px / 650 / -0.192px tracking. **This one is on-spec** (matches `.text-h4`: 1.2rem / 650 / 1.3 line-height). Heading scale works here.
- `calendar-picker__popover` correctly inherits `surface-card`.
- Date input width 602px on desktop — large enough to feel like the primary affordance.

**Notable weaknesses (priority order):**
1. **The reserve card uses `border-radius: 8px` (Bootstrap `rounded-3`)**, not `1.1rem` (`surface-card` 17.6px). It's a `reserve-card rounded-3 shadow-sm p-3 mb-4` — three Bootstrap utility classes, zero design-system tokens. This card is **where the user clicks "reserve"**. It should be the most polished surface on the page. Instead it's the most off-system one.
2. **H3 "Sin reseñas todavía" renders as `system-ui 20px / 500`** — not Manrope, weight 500 instead of 700, font-size 20px instead of `.text-h3` 24px. Empty state for the reviews section is using neither the body class nor the heading class — it's drifting between them.
3. **H5 "Algo salió mal" — `system-ui 19.2px / 500`.** H5 isn't in the documented type scale at all (`docs/design-system.md` §3 stops at H4). Either define `.text-h5` or replace the H5 in markup with a `<paw:h4>` styled accordingly. **Right now the page has an undocumented heading level living in system-ui.**
4. **Reserve card box-shadow is `rgba(0,0,0,0.075) 0px 2px 4px 0px`** (Bootstrap `.shadow-sm` defaults). Should be `--shadow-card` (`0 8px 20px rgba(11, 19, 43, 0.08)`). The black-tinted shadow makes the card feel slightly cold against the warmer prussian-tinted surface system.
5. **Image natural size 8386×2229 → displayed 634×475** (13.2× downsample of the long axis). Same bandwidth issue as the catalog, but more acute here because the detail image carries more decisive weight in the purchase decision.
6. **Z-index ladder grows again: `1, 5, 1030, 1050, 1055, 2000, 3001, 9999`.** `1050` and `1055` are Bootstrap modal layers; `2000` and `3001` are this project's own. With a modal-heavy reservation flow about to ship, this scale needs to be documented before the next collision.

---

# 1. Page Overview
- **Title:** "/><script>alert(22)</script><" — Rent The Slopes
- **Total text length:** 677 characters
- **Link count:** 12
- **Image count:** 5
- **Form count:** 1
- **Full page height (desktop):** 1417px
- **Full page width (desktop):** 1440px

---

# 2. Content Hierarchy

## H1 Headlines
- `"/><script>alert(22)</script><"`

## H2 Subheadings
- `Reseñas`

## H3 Section Headers
- `Sin reseñas todavía`

## Body Copy Samples
- Disponibilidad sujeta a confirmación del propietario
- "/><script>alert(22)</script><"
- Este producto aún no tiene reseñas.
- Completá tus datos para reservar:
                
                
                    "/><script>alert(22)</script><"

---

# 3. Color System

## CSS Custom Properties (Design Tokens)
| Variable | Value |
|----------|-------|
| `--color-bg` | `#f8fafc` |
| `--color-surface` | `#ffffff` |
| `--color-surface-elev` | `#ffffff` |
| `--color-surface-muted` | `#f1f5f9` |
| `--color-border` | `#e2e8f0` |
| `--color-text` | `#0b132b` |
| `--color-text-muted` | `#475569` |
| `--color-text-subtle` | `#64748b` |
| `--color-text-on-accent` | `#ffffff` |
| `--color-accent` | `#427aa1` |
| `--color-accent-hover` | `#0891b2` |
| `--color-accent-soft` | `#ecfeff` |
| `--color-accent-border` | `#a5f3fc` |
| `--color-danger` | `#dc2626` |
| `--color-danger-hover` | `#b91c1c` |
| `--color-danger-soft` | `#fee2e2` |
| `--color-danger-border` | `#fca5a5` |
| `--color-danger-text` | `#b91c1c` |
| `--color-success` | `#116149` |
| `--color-success-soft` | `#ecfdf5` |
| `--color-success-border` | `#a7f3d0` |
| `--color-success-text` | `#065f46` |
| `--color-warning` | `#7a5a12` |
| `--color-warning-soft` | `#fef3c7` |
| `--color-warning-border` | `#fcd34d` |
| `--color-copper` | `#b07a4d` |
| `--color-copper-soft` | `#f3e8dc` |
| `--color-copper-text` | `#6b4a30` |
| `--color-copper-border` | `#e0c5a8` |
| `--danger-soft-bg` | `#fee2e2` |
| `--danger-soft-text` | `#b91c1c` |
| `--danger-soft-border` | `#fca5a5` |
| `--danger-soft-bg-dark` | `#fecaca` |
| `--danger-soft-text-dark` | `#991b1b` |
| `--danger-soft-border-dark` | `#f87171` |
| `--success-soft-bg` | `#ecfdf5` |
| `--success-soft-text` | `#065f46` |
| `--success-soft-border` | `#a7f3d0` |
| `--success-soft-bg-dark` | `#d1fae5` |
| `--success-soft-text-dark` | `#064e3b` |

## All Unique Colors Detected
Hex values of every color found in computed styles:

`#000000`, `#0B132B`, `#F8FAFC`, `#FFFFFF`, `#0891B2`, `#0F172A`, `#E2E8F0`, `#427AA1`
`#B45309`, `#6AA9D6`, `#A5F3FC`, `#64748B`, `#FEE2E2`, `#ECFEFF`, `#475569`, `#DC2626`
`#164E63`

---

# 4. Typography System

## Type Scale
| Element | Font Family | Size | Weight | Line Height | Letter Spacing | Color |
|---------|------------|------|--------|-------------|----------------|-------|
| `h1` | Manrope | 42.4px | 700 | 48.76px | -1.272px | `#0B132B` |
| `h2` | Manrope | 32px | 750 | 38.4px | 0.32px | `#0B132B` |
| `h3` | system-ui | 20px | 500 | 24px | normal | `#0B132B` |
| `h4` | Manrope | 19.2px | 650 | 24.96px | 0.192px | `#0B132B` |
| `h5` | system-ui | 19.2px | 500 | 23.04px | normal | `#0B132B` |
| `body` | system-ui | 19.2px | 300 | 19.2px | 1.6px | `#0B132B` |

## All Font Families Used
- `"Times New Roman"`
- `system-ui, -apple-system, "Segoe UI", Roboto, "Helvetica Neue", "Noto Sans", "Liberation Sans", Arial, sans-serif, "Apple Color Emoji", "Segoe UI Emoji", "Segoe UI Symbol", "Noto Color Emoji"`
- `"Apple Color Emoji", "Segoe UI Emoji", "Noto Color Emoji", "Twemoji Mozilla", sans-serif`
- `Manrope, "Avenir Next", "Segoe UI", sans-serif`

---

# 5. Spacing & Sizing System

## Border Radius Values
`6px`, `9999px`, `12px`, `7px`, `50%`, `16px`, `8px`, `999px`, `15.2px`, `17.6px`, `11.2px`, `3.2px`

## Font Size Scale
`9.5744px`, `9.92px`, `10.4px`, `10.88px`, `11.52px`, `11.84px`, `12px`, `12.48px`, `12.8px`, `13.12px`, `13.44px`, `13.6px`, `13.76px`, `14px`, `14.4px`, `14.72px`

---

# 6. Layout Architecture

## Semantic Layout Regions
| Tag | Position | Dimensions | Display | Flex/Grid | Background |
|-----|----------|-----------|---------|-----------|------------|
| `nav#0` | top:0px | 1440×64px | flex | none | `#FFFFFF` |
| `footer#0` | top:1183px | 1440×234px | block | none | `#0F172A` |
| `section#0` | top:65px | 1440×719px | block | none | `#F8FAFC` |
| `section#1` | top:784px | 1440×399px | block | none | `#F8FAFC` |

## Grid & Flex Containers
| Tag | Display | Template Columns | Direction | Align | Justify | Gap | Children |
|-----|---------|-----------------|-----------|-------|---------|-----|----------|
| `body` | flex | none | column | normal | normal | normal | 12 |
| `div` | flex | none | row | center | space-between | normal | 3 |
| `a` | flex | none | row | center | normal | 8px | 2 |
| `div` | flex | none | column | normal | normal | normal | 2 |
| `div` | flex | none | row | center | normal | normal | 2 |
| `ul` | flex | none | row | normal | normal | normal | 3 |
| `ul` | flex | none | row | center | normal | normal | 3 |
| `li` | flex | none | row | center | normal | normal | 2 |
| `span` | flex | none | row | center | center | 6.4px | 3 |
| `button` | flex | none | row | center | normal | 8.8px | 4 |
| `button` | flex | none | row | center | normal | 8.8px | 4 |
| `button` | flex | none | row | center | normal | 8.8px | 4 |
| `span` | flex | none | row | center | center | normal | 2 |
| `div` | flex | none | row | normal | normal | normal | 2 |
| `div` | flex | none | column | normal | normal | 12px | 2 |
| `div` | flex | none | row | center | space-between | 16px | 2 |
| `div` | flex | none | row | center | normal | 5.6px | 2 |
| `span` | flex | none | row | baseline | normal | 3.2px | 2 |
| `div` | flex | none | row | center | space-between | 7.2px | 3 |
| `div` | grid | repeat(2, minmax(0px, 1fr)) | row | normal | normal | 14.4px | 2 |

## Page Sections (Scroll Analysis)
| Scroll Y | Tag | Classes (excerpt) | Background | Height | Has Video | Has Form |
|----------|-----|------------------|------------|--------|-----------|----------|
| 0px | `div` | `col-12 col-md-6` | `#000000` | 591px | — | — |
| 283px | `section` | `section-secondary ` | `#F8FAFC` | 719px | — | — |
| 517px | `div` | `d-flex flex-column align-items-center justify-cont` | `#000000` | 240px | — | — |
| 517px | `div` | `d-flex flex-column align-items-center justify-cont` | `#000000` | 240px | — | — |
| 517px | `div` | `d-flex flex-column align-items-center justify-cont` | `#000000` | 240px | — | — |
| 517px | `div` | `d-flex flex-column align-items-center justify-cont` | `#000000` | 240px | — | — |

---

# 7. Component Inventory

## Buttons
| Text | Tag | Width | Height | Padding | Font | BG | Color | Border Radius | Border |
|------|-----|-------|--------|---------|------|----|-------|---------------|--------|
| `
            
        ` | `button` | auto | auto | 4px 12px | 20px/400 | `#000000` | `#0B132B` | 6px | 1px solid rgba(0, 0, 0, 0.15) |
| `ES` | `button` | 74.7031px | 26.3906px | 0px | 16px/400 | `#000000` | `#000000` | 0px | 0px none rgb(0, 0, 0) |
| `
                    🇦🇷
      ` | `button` | 100% | auto | 8px 10.4px 8px 12px | 13.12px/400 | `#000000` | `#0891B2` | 7px | 0px none rgb(8, 145, 178) |
| `
                    🇺🇸
      ` | `button` | 100% | auto | 8px 10.4px 8px 12px | 13.12px/400 | `#000000` | `#0B132B` | 7px | 0px none rgb(11, 19, 43) |
| `
                    🇫🇷
      ` | `button` | 100% | auto | 8px 10.4px 8px 12px | 13.12px/400 | `#000000` | `#0B132B` | 7px | 0px none rgb(11, 19, 43) |
| `` | `button` | 52px | 26.3906px | 0px | 16px/400 | `#000000` | `#000000` | 0px | 0px none rgb(0, 0, 0) |
| `Iniciar Sesión` | `a` | 122.328px | 32.7969px | 8px 16px | 14px/600 | `#000000` | `#FFFFFF` | 9999px | 0px none rgb(255, 255, 255) |
| `×` | `button` | auto | auto | 1px 6px | 32px/400 | `#000000` | `#FFFFFF` | 0px | 0px none rgb(255, 255, 255) |
| `
                    
        ` | `button` | 32px | 32px | 1px 6px | 16px/400 | `#FFFFFF` | `#0B132B` | 11.2px | 1px solid color(srgb 0.258824  |
| `
                    
        ` | `button` | 32px | 32px | 1px 6px | 16px/400 | `#FFFFFF` | `#0B132B` | 11.2px | 1px solid color(srgb 0.258824  |

## Form Inputs
| Type | Placeholder | Width | Height | Padding | Font | BG | Border | Border Radius |
|------|-------------|-------|--------|---------|------|----|--------|---------------|
| `text` | Seleccioná las fechas | 602px | 53.5938px | 11.52px 16px | 15.36px | `#FFFFFF` | 1px solid color(srgb 0.717647  | 15.2px |
| `hidden` |  | auto | auto | 0px | 16px | `#000000` | 0px none rgb(0, 0, 0) | 0px |
| `hidden` |  | auto | auto | 0px | 16px | `#000000` | 0px none rgb(0, 0, 0) | 0px |
| `hidden` |  | auto | auto | 0px | 16px | `#000000` | 0px none rgb(0, 0, 0) | 0px |
| `text` | Seleccioná las fechas | 100% | auto | 11.52px 16px | 15.36px | `#FFFFFF` | 1px solid color(srgb 0.717647  | 15.2px |
| `hidden` |  | auto | auto | 0px | 16px | `#000000` | 0px none rgb(0, 0, 0) | 0px |
| `hidden` |  | auto | auto | 0px | 16px | `#000000` | 0px none rgb(0, 0, 0) | 0px |

## Card Components

**Card** (`reserve-card rounded-3 shadow-sm p-3 mb-4`)
- Dimensions: 636px × 214.281px
- Background: `#FFFFFF`
- Border: 1px solid rgb(226, 232, 240)
- Border radius: 8px
- Padding: 16px
- Box shadow: _(from token list)_

**Card** (`calendar-picker__popover surface-card calendar-picker--with-`)
- Dimensions: 688px × auto
- Background: `#FFFFFF`
- Border: 1px solid color(srgb 0.258824 0.478431 0.631373 / 0.22)
- Border radius: 17.6px
- Padding: 16px
- Box shadow: _(from token list)_

**Card** (`calendar-picker__popover surface-card calendar-picker--with-`)
- Dimensions: max-content × auto
- Background: `#FFFFFF`
- Border: 1px solid color(srgb 0.258824 0.478431 0.631373 / 0.22)
- Border radius: 17.6px
- Padding: 16px
- Box shadow: _(from token list)_

## Navigation Items
| Text | Font Size | Font Weight | Color | Padding |
|------|-----------|-------------|-------|---------|
| `RENT THE SLOPES
NO GEAR? NO PR` | 20px | 400 | `#0B132B` | 0px |
| `Inicio` | 16px | 400 | `#0B132B` | 8px |
| `Catálogo` | 16px | 400 | `#0B132B` | 8px |
| `Publicar` | 16px | 400 | `#0B132B` | 8px |
| `Iniciar Sesión` | 14px | 600 | `#FFFFFF` | 8px 16px |

## Heading Instances
- `H1`: ""/><script>alert(22)</script><"" — 42.4px / 700 / `#0B132B`
- `H4`: "Descripción" — 19.2px / 650 / `#0B132B`
- `H2`: "Reseñas" — 32px / 750 / `#0B132B`
- `H3`: "Sin reseñas todavía" — 20px / 500 / `#0B132B`
- `H5`: "
                    Algo salió mal" — 19.2px / 500 / `#0B132B`

## Images
| Alt | Natural Size | Display Size | Object-Fit |
|-----|-------------|-------------|------------|
| Logo de Rent The Slopes | 546×546px | 40×40px | contain |
| Imagen principal | 8386×2229px | 634×475px | cover |
| Foto 1 | 8386×2229px | 76×76px | cover |
| Imagen ampliada | 0×0px | 0×0px | contain |
| Favicon de Rent The Slopes | 16×16px | 32×32px | fill |

---

# 8. Motion & Animation

## Transition Definitions
- `all`
- `background-color 0.2s, color 0.2s`
- `box-shadow 0.15s ease-in-out`
- `color 0.15s`
- `background-color 0.22s, border-color 0.22s, color 0.22s, transform 0.18s cubic-bezier(0.34, 1.56, 0.64, 1)`
- `color 0.18s, transform 0.45s`
- `letter-spacing 0.25s, transform 0.25s`
- `transform 0.32s cubic-bezier(0.34, 1.56, 0.64, 1), opacity 0.18s`
- `opacity 0.2s, transform 0.28s cubic-bezier(0.34, 1.56, 0.64, 1)`
- `opacity 0.22s, transform 0.22s`

## Keyframe Animations

**@keyframes favHaloPulse**
```css
@keyframes favHaloPulse { 
  0%, 100% { opacity: 0.4; transform: scale(0.95); }
  50% { opacity: 0.75; transform: scale(1.1); }
}
```

**@keyframes favHeartbeat**
```css
@keyframes favHeartbeat { 
  0%, 60%, 100% { transform: scale(1); }
  10% { transform: scale(1.22); }
  20% { transform: scale(0.96); }
  30% { transform: scale(1.18); }
  45% { transform: scale(1); }
}
```

**@keyframes favHeartPop**
```css
@keyframes favHeartPop { 
  0% { transform: scale(1) rotate(0deg); }
  20% { transform: scale(0.7) rotate(-8deg); }
  50% { transform: scale(1.55) rotate(6deg); }
  75% { transform: scale(1.1) rotate(-3deg); }
  100% { transform: scale(1) rotate(0deg); }
}
```

**@keyframes favParticleFly1**
```css
@keyframes favParticleFly1 { 
  0% { transform: translate(-50%, -50%) scale(0) rotate(0deg); opacity: 0; }
  20% { opacity: 1; }
  100% { transform: translate(calc(-50% - 28px), calc(-50% - 22px)) scale(1.05) rotate(-30deg); opacity: 0; }
}
```

**@keyframes favParticleFly2**
```css
@keyframes favParticleFly2 { 
  0% { transform: translate(-50%, -50%) scale(0) rotate(0deg); opacity: 0; }
  20% { opacity: 1; }
  100% { transform: translate(calc(-50% + 30px), calc(-50% - 18px)) scale(0.9) rotate(20deg); opacity: 0; }
}
```

**@keyframes favParticleFly3**
```css
@keyframes favParticleFly3 { 
  0% { transform: translate(-50%, -50%) scale(0) rotate(0deg); opacity: 0; }
  20% { opacity: 1; }
  100% { transform: translate(calc(-50% - 36px), calc(-50% + 6px)) scale(1) rotate(-45deg); opacity: 0; }
}
```

**@keyframes favParticleFly4**
```css
@keyframes favParticleFly4 { 
  0% { transform: translate(-50%, -50%) scale(0) rotate(0deg); opacity: 0; }
  20% { opacity: 1; }
  100% { transform: translate(calc(-50% + 34px), calc(-50% + 8px)) scale(1.1) rotate(35deg); opacity: 0; }
}
```

**@keyframes favParticleFly5**
```css
@keyframes favParticleFly5 { 
  0% { transform: translate(-50%, -50%) scale(0) rotate(0deg); opacity: 0; }
  20% { opacity: 1; }
  100% { transform: translate(calc(-50% - 18px), calc(-50% + 26px)) scale(0.85) rotate(-15deg); opacity: 0; }
}
```

## Animated Elements
| Tag | Classes | Animation | Duration | Transition |
|-----|---------|-----------|----------|------------|
| `body` | `page-bg` | none | 0s | background-color 0.2s, color 0.2s |
| `button` | `navbar-toggler` | none | 0s | box-shadow 0.15s ease-in-out |
| `a` | `nav-link` | none | 0s | color 0.15s |
| `a` | `nav-link` | none | 0s | color 0.15s |
| `a` | `nav-link` | none | 0s | color 0.15s |
| `span` | `lang-toggle__track` | langPillBreathe | 4.2s | background-color 0.22s, border-color 0.2 |
| `i` | `bi bi-globe2 lang-toggle__globe` | none | 0s | color 0.18s, transform 0.45s |
| `span` | `lang-toggle__label` | none | 0s | letter-spacing 0.25s, transform 0.25s |
| `i` | `bi bi-chevron-down lang-toggle__chevron` | none | 0s | transform 0.32s cubic-bezier(0.34, 1.56, |
| `ul` | `lang-menu` | none | 0s | opacity 0.2s, transform 0.28s cubic-bezi |

---

# 9. Visual Effects & Depth

## Box Shadows
- `rgba(8, 145, 178, 0.075) 0px 0px 0px 2.62839px, rgba(8, 145, 178, 0.125) 0px 0px 6.32059px 0px`
- `rgba(0, 0, 0, 0.12) 0px 10px 30px 0px, rgba(8, 145, 178, 0.04) 0px 0px 0px 1px inset`
- `rgba(148, 163, 184, 0.28) 0px 0px 0px 1px, rgba(11, 19, 43, 0.18) 0px 1px 3px 0px, rgba(245, 158, 11, 0.19) 0px 0px 0px 2.98502px, rgba(245, 158, 11, 0.41) 0px 0px 8.39381px 0px`
- `rgba(0, 0, 0, 0.5) 0px 20px 60px 0px`
- `rgba(66, 122, 161, 0.12) 0px 1px 3px 0px, rgba(255, 255, 255, 0.4) 0px 1px 0px 0px inset`
- `rgba(0, 0, 0, 0.075) 0px 2px 4px 0px`
- `rgba(11, 19, 43, 0.08) 0px 8px 20px 0px`
- `rgb(220, 38, 38) 0px -2px 0px 0px inset`

## Z-Index Layers
`1`, `5`, `1030`, `1050`, `1055`, `2000`, `3001`, `9999`

---

# 10. Responsive Behavior

**Desktop (1440×900)** — Full-page screenshot captured (2564KB)

**Tablet (768×1024)** — Full-page screenshot captured (952KB)

**Mobile (390×844)** — Full-page screenshot captured (997KB)

> Screenshots were captured but are not embedded. Run the tool with `--embed-images` to include base64 images in this document.

---

# 11. Complete CSS Variable Reference
```css
:root {
  --alice-blue: #ebf2fa;
  --rich-cerulean: #427aa1;
  --deep-crimson: #931f1d;
  --faded-copper: #937b63;
  --prussian-blue: #0b132b;
  --slate-50: #f8fafc;
  --slate-100: #f1f5f9;
  --slate-200: #e2e8f0;
  --slate-300: #cbd5e1;
  --slate-400: #94a3b8;
  --slate-500: #64748b;
  --slate-600: #475569;
  --slate-900: #0f172a;
  --cyan-50: #ecfeff;
  --cyan-400: #22d3ee;
  --cyan-600: #0891b2;
  --cyan-700: #0369a1;
  --btn-cyan-50: #ecfeff;
  --btn-cyan-100: #cffafe;
  --btn-cyan-200: #a5f3fc;
  --btn-cyan-300: #67e8f9;
  --btn-cyan-400: #22d3ee;
  --btn-cyan-500: #06b6d4;
  --btn-cyan-600: #0891b2;
  --btn-cyan-900: #164e63;
  --btn-blue-600: #2563eb;
  --btn-blue-700: #1d4ed8;
  --color-bg: #f8fafc;
  --color-surface: #ffffff;
  --color-surface-elev: #ffffff;
  --color-surface-muted: #f1f5f9;
  --color-border: #e2e8f0;
  --color-text: #0b132b;
  --color-text-muted: #475569;
  --color-text-subtle: #64748b;
  --color-text-on-accent: #ffffff;
  --color-accent: #427aa1;
  --color-accent-hover: #0891b2;
  --color-accent-soft: #ecfeff;
  --color-accent-border: #a5f3fc;
  --color-danger: #dc2626;
  --color-danger-hover: #b91c1c;
  --color-danger-soft: #fee2e2;
  --color-danger-border: #fca5a5;
  --color-danger-text: #b91c1c;
  --color-success: #116149;
  --color-success-soft: #ecfdf5;
  --color-success-border: #a7f3d0;
  --color-success-text: #065f46;
  --color-warning: #7a5a12;
  --color-warning-soft: #fef3c7;
  --color-warning-border: #fcd34d;
  --color-copper: #b07a4d;
  --color-copper-soft: #f3e8dc;
  --color-copper-text: #6b4a30;
  --color-copper-border: #e0c5a8;
  --danger-soft-bg: #fee2e2;
  --danger-soft-text: #b91c1c;
  --danger-soft-border: #fca5a5;
  --danger-soft-bg-dark: #fecaca;
  --danger-soft-text-dark: #991b1b;
  --danger-soft-border-dark: #f87171;
  --success-soft-bg: #ecfdf5;
  --success-soft-text: #065f46;
  --success-soft-border: #a7f3d0;
  --success-soft-bg-dark: #d1fae5;
  --success-soft-text-dark: #064e3b;
  --success-soft-border-dark: #6ee7b7;
  --cyan-soft-bg: #ecfeff;
  --cyan-soft-text: #0e7490;
  --cyan-soft-border: #a5f3fc;
  --cyan-soft-bg-dark: #cffafe;
  --cyan-soft-text-dark: #164e63;
  --cyan-soft-border-dark: #67e8f9;
  --color-overlay: rgba(0, 0, 0, 0.4);
  --color-overlay-strong: rgba(0, 0, 0, 0.85);
  --color-glass: rgba(255, 255, 255, 0.72);
  --color-glass-opaque: rgba(255, 255, 255, 0.96);
  --color-footer-bg: #0f172a;
  --color-footer-text: #e2e8f0;
}
```

---

---

## 13. Lyra's recommendations

### What's working — keep it

- The H1 + H2 + H4 trio (Manrope at the correct sizes and weights). When the page applies the design-system classes, the typography is genuinely good.
- `calendar-picker__popover surface-card calendar-picker--with-*` — the calendar interaction is a textbook on-system component. Don't touch it.
- The decision to use `section-secondary` for the reviews block. The visual division between hero/reserve and reviews/social-proof is exactly the right narrative beat for a marketplace product page.
- 602px-wide date input — feels like the primary CTA region. The eye finds it.

### What's inconsistent — fix

- **Refactor the reserve card.** Right now it's `reserve-card rounded-3 shadow-sm p-3 mb-4`. Replace with:
  ```html
  <div class="reserve-card surface-card">
      <!-- content -->
  </div>
  ```
  And in `cards.css` or a new section in `dashboard.css`-equivalent:
  ```css
  .reserve-card {
      /* surface-card already gives radius 1.1rem + border + shadow-card */
      padding: 1.5rem;
  }
  ```
  Remove the Bootstrap utilities. This is the conversion-critical surface of the page.
- **The empty-state H3 ("Sin reseñas todavía") should not be an H3 visually.** It's a tiny "nothing here yet" line. Either:
  - Demote to `<p class="text-body">` (most likely correct), or
  - If keeping it as an H3 for semantic structure, apply `<paw:h3>` so it picks up `.text-h3` (Manrope 24px / 700 / 1.25). The current `system-ui 20px / 500` is neither one thing nor the other.
- **H5 "Algo salió mal" — promote to documented scale.** Either define `.text-h5` in `typography.css` (sub-H4 size, say `1rem` / weight 600) or replace with `<paw:h4>` styled as an error label. The undocumented H5 in system-ui is a design-system audit failure waiting to be caught.
- **Shadow tokens.** Replace `.shadow-sm` with `box-shadow: var(--shadow-card)` on the reserve card. If the design needs a smaller shadow, add `--shadow-card-sm` to the token system — don't borrow Bootstrap's pure-black-alpha approach.
- **Clean the XSS fixture.** Same as catalog — `DELETE FROM products WHERE id = 9;` (or update the title to a real product name). Confirm the same string isn't in the `image alt` or any seed file.

### What I'd refine if asked

- **Sticky reserve card on desktop.** The reserve card lives in the right column of the hero (591px tall). Once the user scrolls past the hero into description/reviews, the reserve CTA disappears. A `position: sticky; top: 80px;` (respecting the 65px sticky navbar + a small gap) on the reserve card would keep "Reservar" in view as the user reads. Conversion lever.
- **Image carousel — define a fixed aspect ratio.** Right now main image is 634×475 (4:3.34) and thumbs are 76×76 (square). Pick one canonical aspect (`4/3` matches the location cards on the landing) and enforce it via `aspect-ratio: 4/3; object-fit: cover;` on the main image container. Currently a wide panoramic test image (8386×2229) is being squashed to 4:3.34, which crops it weirdly.
- **Document the z-index scale.** Eight distinct z-index values used on a single page (`1, 5, 1030, 1050, 1055, 2000, 3001, 9999`) is the warning sign that the next modal or toast will collide. Codify in `colors.css`:
  ```css
  --z-base: 0;
  --z-raised: 5;
  --z-nav: 1030;
  --z-modal-backdrop: 1050;
  --z-modal: 1055;
  --z-popover: 2000;
  --z-toast: 3000;
  --z-spinner-overlay: 9999;
  ```
  Then forbid literal z-index values that aren't `var(--z-*)`.
- **Reviews empty-state polish.** "Sin reseñas todavía. Este producto aún no tiene reseñas." reads as a placeholder paragraph next to a placeholder heading. A small illustration (or a Bootstrap icon at 48px) above the message would warm it up. Empty states are an opportunity, not a gap.
- **Surface the price prominently.** I don't see the price in the extracted hierarchy (no `<paw:price>` component in the component inventory of this page). Either the price wasn't visible in the viewport, or it's buried. The price is the most important number on a product detail page; it should be a primary visual citizen, ideally in the reserve card at `.text-h3` size minimum.

---

# 📋 Instructions for Claude

> **If you are a Claude session reading this file, follow these rules:**
>
> 1. This document is your single source of truth for the design of the page at the URL above.
> 2. All hex colors, px values, font names, and CSS values are extracted directly from the live page — trust them.
> 3. When recreating UI, use the exact values in this document. Do not estimate or substitute.
> 4. Component tables give you real computed styles. Use them for pixel-perfect implementation.
> 5. CSS Variables section is your design token system — reference it first before hardcoding values.
> 6. The Content Hierarchy section tells you what text to use. Do not invent copy.
> 7. If a value seems missing, check the CSS Variable Reference (Section 11) — it may be defined there.
> 8. Responsive behavior was captured at 3 breakpoints: 1440px, 768px, and 390px.
    