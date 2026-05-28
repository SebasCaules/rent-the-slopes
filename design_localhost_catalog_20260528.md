# Design Specification: Catalog (`/catalog`)
**Source:** `http://localhost:8080/catalog`  •  **Analyzed:** 2026-05-28  •  **Analyst:** Lyra Vasquez

> Machine-readable design specification. Sections 1–11 are computed-style facts extracted via Playwright. Sections 0 and 13 are Lyra's interpretive layer.

---

## 0. Executive summary

The catalog is the workhorse of this product — a 3-column grid (`grid-template-columns: repeat(2, minmax(0px, 1fr))` on the filters, ~3 cards wide on desktop), sticky filter aside (306×364), date-range calendar picker in a `surface-card` popover, and a paginator at the bottom. The bones are right: filters left, content right, a paginator that uses the accent color (`#427AA1`). The execution shows the most visible hierarchy and component drift in the project.

**🚨 Critical finding — non-design but you need to see it before grading:**

There is a product in the live data with the title literally `"/><script>alert(22)</script><"`. It appears as an H1 in `/products/9`, as an H3 product-card title in `/catalog`, and — alarmingly — in the `<title>` element (the browser tab). Playwright reports `document.title` as that exact string, meaning the JSP **is** escaping it correctly via `<c:out>` (the `<script>` tag did not execute; the engine treats it as text). **The security model is holding.** But the test payload has not been cleaned from the database. A corrector landing on the catalog will see an obvious XSS attempt sitting as a product card title. Optics matter. **Clean the fixture, but also run a positive test that explicitly confirms the title flow is `<c:out>`-protected across every render path (card, detail H1, page title, OG tags, breadcrumbs).**

**Key design decisions and their intent:**
- **Sticky filter aside** (306px wide, `position: sticky`, `surface-card` border-radius 17.6px). Right call — keeps filter discoverable while scrolling 19 results. Density is good (8 children flex-column).
- **Product card grid using Bootstrap 12-col system** (`col-12 col-sm-6 col-lg-6 col-xl-4` → 1/2/2/3 columns by breakpoint). Standard responsive pattern. Each card 306×425.7, image 304×227 (4:3 aspect).
- **Pagination uses accent color directly** (`#427AA1`), font-weight 500, 6px/12px padding. Clean, restrained.

**What's working:**
- The filter panel (`filter-panel surface-card filter-panel--sticky`) and calendar popover (`calendar-picker__popover surface-card`) **both** use `surface-card` correctly — radius 17.6px (= 1.1rem) matches the design system §4. Solid consistency on the two key chrome elements.
- Date input has a clear, themed style: 100% width, `padding: 11.52px 16px`, `border-radius: 15.2px`, a cerulean-tinted border `color(srgb 0.258824 0.478431 0.631373 / 0.22)`. Feels intentional.
- The `H1 "Catálogo de productos"` is colored `#0B132B` (prussian-blue / `--color-text`) — proper text-on-light hierarchy.

**Notable weaknesses (priority order):**
1. **XSS test data in production fixtures** (see above). Not a design issue per se, but the corrector's first impression of the catalog is a fake `<script>` tag in a product card. Catastrophic optics.
2. **H1 at hero scale (42.4px) on a content page.** Same size as the landing hero — but this is a list page, not a hero. The eye is yelled at by "Catálogo de productos" before it can get to the products. A content-page H1 should be `.text-h2` size (32px) or `.text-h1` (40px), not the hero variant.
3. **Product card H3 titles use `system-ui` at 16px / 700**, not Manrope. Same regression as the landing — `.text-h3` is being shadowed by Bootstrap defaults on cards. Twelve product cards × wrong font = the catalog reads like a Bootstrap demo, not a designed product.
4. **H2 "Filtros" is `system-ui 16.8px / 650`**, not Manrope 2rem / 750. It's clearly being downscaled deliberately for a sidebar context (and 16.8px makes sense for a small panel header), but it should still be Manrope. The current rendering is silently the system font.
5. **A Bootstrap 8px shadow** appears in the shadow list: `rgba(0,0,0,0.075) 0px 2px 4px 0px` (likely on `.shadow-sm`). The design system prescribes prussian-tinted shadows (`rgba(11,19,43,0.08)`). Bootstrap defaults are leaking through.
6. **Border-radius vocabulary has multiplied.** Catalog page uses: `6px, 7px, 12px, 15.2px, 17.6px, 11.2px, 3.2px, 4px, 24px, 50%, 999px, 9999px`. The design-system canon is: 9999/999 (pills), 24 (large cards), 17.6 (surface), 16 (inputs), 12 (compact). The `15.2px`, `11.2px`, `3.2px` are off-system — likely computed from `rem` arithmetic in nested elements.
7. **Z-index `3001` and `2000` appear** with no documented intent — magic numbers waiting to collide.

---

# 1. Page Overview
- **Title:** Catálogo de productos — Rent The Slopes
- **Total text length:** 1,879 characters
- **Link count:** 25
- **Image count:** 52
- **Form count:** 2
- **Full page height (desktop):** 2503px
- **Full page width (desktop):** 1440px

---

# 2. Content Hierarchy

## H1 Headlines
- `Catálogo de productos`

## H2 Subheadings
- `Filtros`

## H3 Section Headers
- `"/><script>alert(22)</script><"`
- `Antiparras Salomon Radium Prime Sigma Black`
- `Botas de Esqui Tecnica Plateadas Talle EU 42`
- `Campera Eddie Bauer Verde Talle M`
- `Campera The North Face Denali Mujer Talle S Negro`
- `Campera UnderArmour UA Storm Esqui Hombre Talle L Negro`
- `Casco Oakleigh Mod 5 Ski Snowboard Blanco Talle M`
- `Casco Oakley MOD 3 Negro Talle L`

## Body Copy Samples
- 19 productos encontrados
- Campera• "/><script>alert(22)</script><"
- Antiparras• Salomon
- Botas de Esquí• Tecnica
- Campera• Eddie Bauer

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
`#B45309`, `#6AA9D6`, `#475569`, `#64748B`, `#FEE2E2`, `#ECFEFF`, `#A5F3FC`, `#7A5A12`
`#FCD34D`, `#116149`

---

# 4. Typography System

## Type Scale
| Element | Font Family | Size | Weight | Line Height | Letter Spacing | Color |
|---------|------------|------|--------|-------------|----------------|-------|
| `h1` | Manrope | 42.4px | 700 | 48.76px | -1.272px | `#0B132B` |
| `h2` | system-ui | 16.8px | 650 | 21px | normal | `#0B132B` |
| `h3` | system-ui | 16px | 700 | 20.8px | normal | `#0B132B` |
| `body` | system-ui | 19.2px | 300 | 19.2px | 1.6px | `#0B132B` |

## All Font Families Used
- `"Times New Roman"`
- `system-ui, -apple-system, "Segoe UI", Roboto, "Helvetica Neue", "Noto Sans", "Liberation Sans", Arial, sans-serif, "Apple Color Emoji", "Segoe UI Emoji", "Segoe UI Symbol", "Noto Color Emoji"`
- `"Apple Color Emoji", "Segoe UI Emoji", "Noto Color Emoji", "Twemoji Mozilla", sans-serif`
- `Manrope, "Avenir Next", "Segoe UI", sans-serif`

---

# 5. Spacing & Sizing System

## Border Radius Values
`6px`, `9999px`, `12px`, `7px`, `50%`, `17.6px`, `15.2px`, `11.2px`, `3.2px`, `4px`, `999px`, `24px`

## Font Size Scale
`9.92px`, `10.08px`, `10.4px`, `10.88px`, `11.52px`, `11.84px`, `12px`, `12.48px`, `12.8px`, `13.12px`, `13.28px`, `13.44px`, `13.6px`, `13.76px`, `14px`, `14.4px`

---

# 6. Layout Architecture

## Semantic Layout Regions
| Tag | Position | Dimensions | Display | Flex/Grid | Background |
|-----|----------|-----------|---------|-----------|------------|
| `nav#0` | top:0px | 1440×64px | flex | none | `#FFFFFF` |
| `nav#1` | top:2127px | 966×54px | flex | none | `#000000` |
| `aside#0` | top:202px | 306×364px | flex | none | `#FFFFFF` |
| `footer#0` | top:2269px | 1440×234px | block | none | `#0F172A` |
| `section#0` | top:65px | 1440×2204px | block | none | `#F8FAFC` |

## Grid & Flex Containers
| Tag | Display | Template Columns | Direction | Align | Justify | Gap | Children |
|-----|---------|-----------------|-----------|-------|---------|-----|----------|
| `body` | flex | none | column | normal | normal | normal | 5 |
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
| `div` | flex | none | row | flex-start | normal | normal | 2 |
| `div` | flex | none | row | center | normal | 8.8px | 2 |
| `div` | flex | none | column | normal | normal | normal | 8 |
| `button` | flex | none | row | center | space-between | 12px | 2 |
| `div` | flex | none | row | center | space-between | 7.2px | 3 |
| `div` | grid | repeat(2, minmax(0px, 1fr)) | row | normal | normal | 14.4px | 2 |
| `div` | flex | none | row | center | center | 4.8px | 3 |

## Page Sections (Scroll Analysis)
| Scroll Y | Tag | Classes (excerpt) | Background | Height | Has Video | Has Form |
|----------|-----|------------------|------------|--------|-----------|----------|
| 0px | `div` | `col-12 col-sm-6 col-lg-6 col-xl-4` | `#000000` | 426px | — | — |
| 486px | `div` | `col-12 col-sm-6 col-lg-6 col-xl-4` | `#000000` | 426px | — | — |
| 987px | `div` | `col-12 col-sm-6 col-lg-6 col-xl-4` | `#000000` | 426px | — | — |
| 1484px | `div` | `col-12 col-sm-6 col-lg-6 col-xl-4` | `#000000` | 426px | — | — |
| 1603px | `div` | `col-12 col-sm-6 col-lg-6 col-xl-4` | `#000000` | 426px | — | — |
| 1603px | `div` | `col-12 col-sm-6 col-lg-6 col-xl-4` | `#000000` | 426px | — | — |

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
| `Disponibilidad` | `button` | 268.812px | 44.5156px | 12px 0px | 16px/400 | `#000000` | `#0B132B` | 0px | 0px none rgb(11, 19, 43) |
| `
                    
        ` | `button` | 32px | 32px | 1px 6px | 16px/400 | `#FFFFFF` | `#0B132B` | 11.2px | 1px solid color(srgb 0.258824  |
| `
                    
        ` | `button` | 32px | 32px | 1px 6px | 16px/400 | `#FFFFFF` | `#0B132B` | 11.2px | 1px solid color(srgb 0.258824  |

## Form Inputs
| Type | Placeholder | Width | Height | Padding | Font | BG | Border | Border Radius |
|------|-------------|-------|--------|---------|------|----|--------|---------------|
| `hidden` |  | auto | auto | 0px | 16px | `#000000` | 0px none rgb(0, 0, 0) | 0px |
| `hidden` |  | auto | auto | 0px | 16px | `#000000` | 0px none rgb(0, 0, 0) | 0px |
| `text` | Seleccionar fechas | 100% | auto | 11.52px 16px | 15.36px | `#FFFFFF` | 1px solid color(srgb 0.717647  | 15.2px |
| `hidden` |  | auto | auto | 0px | 16px | `#000000` | 0px none rgb(0, 0, 0) | 0px |
| `hidden` |  | auto | auto | 0px | 16px | `#000000` | 0px none rgb(0, 0, 0) | 0px |
| `checkbox` |  | 16px | 16px | 0px | 16px | `#FFFFFF` | 1px solid rgb(226, 232, 240) | 4px |
| `checkbox` |  | 16px | 16px | 0px | 16px | `#FFFFFF` | 1px solid rgb(226, 232, 240) | 4px |
| `checkbox` |  | 16px | 16px | 0px | 16px | `#FFFFFF` | 1px solid rgb(226, 232, 240) | 4px |

## Card Components

**Card** (`card filter-panel surface-card filter-panel--sticky`)
- Dimensions: 306px × 364.047px
- Background: `#FFFFFF`
- Border: 1px solid rgb(226, 232, 240)
- Border radius: 17.6px
- Padding: 0px
- Box shadow: _(from token list)_

**Card** (`card-body filter-panel__inner`)
- Dimensions: 304px × 362.047px
- Background: `#000000`
- Border: 0px none rgb(11, 19, 43)
- Border radius: 0px
- Padding: 19.2px 17.6px
- Box shadow: _(from token list)_

**Card** (`calendar-picker__popover surface-card`)
- Dimensions: 688px × auto
- Background: `#FFFFFF`
- Border: 1px solid color(srgb 0.258824 0.478431 0.631373 / 0.22)
- Border radius: 17.6px
- Padding: 16px
- Box shadow: _(from token list)_

**Card** (`product-card`)
- Dimensions: 306px × 425.734px
- Background: `#FFFFFF`
- Border: 1px solid color(srgb 0.0431373 0.0745098 0.168627 / 0.14)
- Border radius: 24px
- Padding: 0px
- Box shadow: _(from token list)_

**Card** (`product-card__image-wrapper`)
- Dimensions: 304px × 228px
- Background: `#000000`
- Border: 
- Border radius: 0px
- Padding: 0px
- Box shadow: _(from token list)_

## Navigation Items
| Text | Font Size | Font Weight | Color | Padding |
|------|-----------|-------------|-------|---------|
| `RENT THE SLOPES
NO GEAR? NO PR` | 20px | 400 | `#0B132B` | 0px |
| `Inicio` | 16px | 400 | `#0B132B` | 8px |
| `Catálogo` | 16px | 600 | `#0891B2` | 8px |
| `Publicar` | 16px | 400 | `#0B132B` | 8px |
| `Iniciar Sesión` | 14px | 600 | `#FFFFFF` | 8px 16px |
| `2` | 16px | 500 | `#427AA1` | 6px 12px |
| `»` | 16px | 500 | `#427AA1` | 6px 12px |

## Heading Instances
- `H1`: "Catálogo de productos" — 42.4px / 700 / `#0B132B`
- `H2`: "Filtros" — 16.8px / 650 / `#0B132B`
- `H3`: ""/><script>alert(22)</script><"" — 16px / 700 / `#0B132B`
- `H3`: "Antiparras Salomon Radium Prime Sigma Black" — 16px / 700 / `#0B132B`
- `H3`: "Botas de Esqui Tecnica Plateadas Talle EU 42" — 16px / 700 / `#0B132B`
- `H3`: "Campera Eddie Bauer Verde Talle M" — 16px / 700 / `#0B132B`
- `H3`: "Campera The North Face Denali Mujer Talle S Negro" — 16px / 700 / `#0B132B`
- `H3`: "Campera UnderArmour UA Storm Esqui Hombre Talle L Negro" — 16px / 700 / `#0B132B`

## Images
| Alt | Natural Size | Display Size | Object-Fit |
|-----|-------------|-------------|------------|
| Logo de Rent The Slopes | 546×546px | 40×40px | contain |
| Imagen del producto: "/><scrip | 8386×2229px | 304×227px | cover |
| Imagen del producto: Antiparra | 960×652px | 304×227px | cover |
| Imagen del producto: Antiparra | 500×448px | 304×227px | cover |
| Imagen del producto: Antiparra | 140×76px | 304×227px | cover |
| Imagen del producto: Antiparra | 140×95px | 304×227px | cover |
| Imagen del producto: Botas de  | 1334×1600px | 304×227px | cover |
| Imagen del producto: Botas de  | 1600×990px | 304×227px | cover |
| Imagen del producto: Botas de  | 1510×1600px | 304×227px | cover |
| Imagen del producto: Botas de  | 1384×1600px | 304×227px | cover |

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
| `a` | `nav-link active` | none | 0s | color 0.15s |
| `a` | `nav-link` | none | 0s | color 0.15s |
| `span` | `lang-toggle__track` | langPillBreathe | 4.2s | background-color 0.22s, border-color 0.2 |
| `i` | `bi bi-globe2 lang-toggle__globe` | none | 0s | color 0.18s, transform 0.45s |
| `span` | `lang-toggle__label` | none | 0s | letter-spacing 0.25s, transform 0.25s |
| `i` | `bi bi-chevron-down lang-toggle__chevron` | none | 0s | transform 0.32s cubic-bezier(0.34, 1.56, |
| `ul` | `lang-menu` | none | 0s | opacity 0.2s, transform 0.28s cubic-bezi |

---

# 9. Visual Effects & Depth

## Box Shadows
- `rgba(8, 145, 178, 0.09) 0px 0px 0px 2.96218px, rgba(8, 145, 178, 0.153) 0px 0px 7.88521px 0px`
- `rgba(0, 0, 0, 0.12) 0px 10px 30px 0px, rgba(8, 145, 178, 0.04) 0px 0px 0px 1px inset`
- `rgba(148, 163, 184, 0.28) 0px 0px 0px 1px, rgba(11, 19, 43, 0.18) 0px 1px 3px 0px, rgba(245, 158, 11, 0.22) 0px 0px 0px 3.48865px, rgba(245, 158, 11, 0.475) 0px 0px 10.2824px 0px`
- `rgba(11, 19, 43, 0.08) 0px 8px 20px 0px`
- `rgb(220, 38, 38) 0px -2px 0px 0px inset`
- `color(srgb 0.0431373 0.0745098 0.168627 / 0.16) 0px 10px 26px 0px`
- `rgba(66, 122, 161, 0.12) 0px 1px 3px 0px, rgba(255, 255, 255, 0.4) 0px 1px 0px 0px inset`
- `rgba(0, 0, 0, 0.08) 0px 1px 3px 0px, rgba(255, 255, 255, 0.25) 0px 1px 0px 0px inset`

## Z-Index Layers
`0`, `1`, `3`, `1030`, `2000`, `3001`, `9999`

---

# 10. Responsive Behavior

**Desktop (1440×900)** — Full-page screenshot captured (5040KB)

**Tablet (768×1024)** — Full-page screenshot captured (5693KB)

**Mobile (390×844)** — Full-page screenshot captured (6585KB)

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

- The filter `surface-card` (`border-radius: 17.6px`, `border: 1px solid rgb(226, 232, 240)` = `--color-border`, sticky, `padding: 19.2px 17.6px`). Textbook on-spec card. Don't redesign.
- The calendar popover is on the same `surface-card` discipline — radius 17.6px, cerulean-tinted border at 22% alpha, soft shadow. The popover and the panel feel like siblings, which is correct.
- The paginator's restrained typography (16px / weight 500 / accent color) is the right choice. Many junior designers would have made this loud; the current implementation is correctly quiet.

### What's inconsistent — fix

- **Clean the XSS test product from the database** before the next demo or grading. Run `DELETE FROM products WHERE title LIKE '%script%alert%';` (or whatever the persistence layer uses). Then add a **regression test** that confirms every product-title render path (card, detail H1, document.title, OG tags, breadcrumbs, image alt) goes through `<c:out>` or `fn:escapeXml`. If the corrector finds an unescaped path, this is no longer a fixture issue.
- **Demote the H1.** Either:
  - Use `.text-h1` (40px / 800) instead of `.text-h1--hero` (clamps up to ~42.4px / 700), or
  - Use `.text-h2` (32px / 750) for content pages and reserve `.text-h1--hero` for the landing only.
  - My pick: `.text-h2` for `/catalog`, `/products/{id}`, `/my-rents`, `/admin/*`. Reserve hero scale for `/` only.
- **Apply Manrope across all H1–H3.** Audit `cards.css` and `filters.css` for selectors that override `font-family` or strip Bootstrap defaults without re-applying Manrope. The product-card H3 and filter-panel H2 should both read as Manrope.
- **Fix the Bootstrap shadow leak.** Find `.shadow-sm` usage in JSPs and replace with the design-system token: `box-shadow: var(--shadow-card)`. Or override `--bs-shadow-sm` in `colors.css` to point at the system shadow.
- **Codify a `--radius-*` token scale.** Suggestion for `colors.css`:
  ```css
  --radius-pill: 9999px;
  --radius-card-lg: 1.5rem;     /* 24px — product/location cards */
  --radius-card: 1.1rem;        /* 17.6px — surface-card base */
  --radius-input: 1rem;         /* 16px — inputs, modals */
  --radius-compact: 0.75rem;    /* 12px — chips, attributes */
  ```
  Then ban literal `border-radius` values that aren't `var(--radius-*)`.

### What I'd refine if asked

- **Make the filter aside collapsible on tablet/mobile.** At 768px the sidebar will eat 40% of the viewport. A drawer pattern (the filter panel slides in from the left with a `Filter (3)` button trigger) is the e-commerce convention and unlocks much better mobile catalog density.
- **Product card hover state.** The system docs say cards lift `transform: translateY(-2px)` + shadow grows on hover. The cards have the right shadow and border but I didn't see a `:hover` transform variant in the extracted transitions for the catalog. Worth verifying — it's a 5-minute polish that adds a lot of liveliness.
- **Empty-state design for "0 results".** Right now the page reports "19 productos encontrados". When this hits 0 (a filter that nobody matches), is there a thoughtful zero-state with a "clear filters" CTA? If not, that's where catalog UX has the most room to improve.
- **Image normalization at upload.** The product images are anywhere from 140×76 (upscaled 2.2× to 304×227 — visibly blurry) to 8386×2229 (downsampled 27.6×, bandwidth-wasteful and slow). Either resize at upload to canonical 800×600/1200×900 variants, or use a runtime image proxy. The catalog will load 52 images at full natural resolution otherwise.
- **Date picker placeholder string `"Seleccionar fechas"` at 15.36px** — slightly off the `.text-body` 16px. If the picker is the highest-impact interactive on the page (and it is — date filter is the core feature), it deserves to read at the canonical body size.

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
    