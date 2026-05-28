# Design Specification: Landing (`/`)
**Source:** `http://localhost:8080/`  •  **Analyzed:** 2026-05-28  •  **Analyst:** Lyra Vasquez

> Machine-readable design specification. Sections 1–11 are computed-style facts extracted via Playwright. Sections 0 and 13 are Lyra's interpretive layer.

---

## 0. Executive summary

The landing reads as a clean alpine marketplace: a full-bleed hero photo with a dark overlay carrying the H1 in white Manrope, four location cards in a horizontal grid, a three-step "Cómo funciona" explainer, and a dark navy footer. The aesthetic direction matches the brand brief — frío alpino, refinamiento editorial — and the H1's tight `-0.03em` letter-spacing on Manrope 42.4px / 700 is a confident, well-tuned masthead.

**Key design decisions and their intent:**
- **Pill-radius CTAs (`9999px`).** Strong identity move — Bookin'/Airbnb-grade familiarity, friendly without being toy-like. Applied consistently across "Buscar", "Iniciar Sesión", "Ver catálogo".
- **Dark hero overlay** (`rgb(0,0,0)` at high alpha over a 3024×3024 ski photo). Lets the white headline dominate; sets the alpine mood instantly.
- **Location-card aspect ratio fixed at 4:3** (306×229 image, 306×113 body) — disciplined, no off-grid card variance.
- **Manrope as display, with `letter-spacing: -0.03em` on the hero** — matches the documented `.text-h1--hero` token.

**What's working:**
- H1 hierarchy. 42.4px / 700 / -1.272px tracking on Manrope is genuinely well-set.
- Color token system is comprehensive (43 semantic tokens), dark-mode-aware, and the page faithfully uses `--color-bg`, `--color-surface`, `--color-text`, `--color-footer-bg`.
- Pill CTAs and the cerulean accent give the page a coherent voice.

**Notable weaknesses (priority order):**
1. **Body type is broken.** `body` renders at 19.2px with line-height `19.2px` (= 1.0). The design system specifies `.text-body` at 1rem / line-height 1.7. Either the `.text-body` class isn't being applied to paragraphs, or it's being overridden. Reading a paragraph at line-height 1.0 is genuinely uncomfortable.
2. **H3 location names regress to `system-ui` at 16.8px / 700.** Design system says `.text-h3` is 1.5rem (24px) / 700 / Manrope. The location-card H3s are not wearing the design-system class — they fall back to Bootstrap defaults. **Manrope-or-nothing was the brand promise; this is the promise breaking.**
3. **Image pipeline is a bandwidth bomb.** Bariloche: 6000×4000 natural → 306×229 display (19.6× oversample). San Martín: 5961×3974. Logo: 546×546 → 40×40 (13.65× oversample). Even on Retina (2x density), this is 5–10× over what's needed. No `<picture>` / `srcset` / pre-sized variants.
4. **`Times New Roman` shows up in the font-families list.** Almost certainly an unused stylesheet declaration, but it suggests the global font stack has unintended fallbacks. Worth tracing.
5. **`langPillBreathe` keyframe (4.2s) runs ambient on the language toggle.** The design system explicitly says "no animaciones decorativas" — a 4.2-second breathing pulse on a passive UI element is decoration, not feedback.
6. **Off-scale font sizes everywhere.** `9.92px`, `10.88px`, `13.12px`, `14.08px`, `14.4px` are all in the computed-style sweep. These are nested em calculations leaking through — the type scale has no enforced rounding. A pixel-pedantic reader will notice "Ver catálogo" at 14.08px vs nav at 14px.

---

# 1. Page Overview
- **Title:** Rent The Slopes
- **Total text length:** 977 characters
- **Link count:** 15
- **Image count:** 7
- **Form count:** 1
- **Full page height (desktop):** 1778px
- **Full page width (desktop):** 1440px

---

# 2. Content Hierarchy

## H1 Headlines
- `Alquilá equipamiento para la nieve`

## H2 Subheadings
- `Ubicaciones destacadas`
- `Cómo funciona`

## H3 Section Headers
- `Bariloche`
- `Mendoza`
- `San Martín de los Andes`
- `Ushuaia`
- `Elegí tu equipo`
- `Reservá las fechas`
- `¡A disfrutar!`

## Body Copy Samples
- Conectá con otros fanáticos de la nieve y encontrá el equipo perfecto para tu próxima aventura
- Descubrí las ubicaciones más populares de nuestra comunidad
- Explorá el catálogo de tu centro de ski favorito y encontrá el producto ideal para tu nivel.
- Seleccioná los días de tu viaje en el calendario y enviá tu solicitud de alquiler.
- Aguardá la confirmación del propietario/a, retirá el equipo y preparate para la montaña.
- © 2026 Rent The Slopes. Todos los derechos reservados.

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
`#B45309`, `#6AA9D6`, `#64748B`

---

# 4. Typography System

## Type Scale
| Element | Font Family | Size | Weight | Line Height | Letter Spacing | Color |
|---------|------------|------|--------|-------------|----------------|-------|
| `h1` | Manrope | 42.4px | 700 | 48.76px | -1.272px | `#FFFFFF` |
| `h2` | Manrope | 32px | 750 | 38.4px | 0.32px | `#0B132B` |
| `h3` | system-ui | 16.8px | 700 | 21.84px | normal | `#0B132B` |
| `body` | system-ui | 19.2px | 300 | 19.2px | 1.6px | `#0B132B` |

## All Font Families Used
- `"Times New Roman"`
- `system-ui, -apple-system, "Segoe UI", Roboto, "Helvetica Neue", "Noto Sans", "Liberation Sans", Arial, sans-serif, "Apple Color Emoji", "Segoe UI Emoji", "Segoe UI Symbol", "Noto Color Emoji"`
- `"Apple Color Emoji", "Segoe UI Emoji", "Noto Color Emoji", "Twemoji Mozilla", sans-serif`
- `Manrope, "Avenir Next", "Segoe UI", sans-serif`

---

# 5. Spacing & Sizing System

## Border Radius Values
`6px`, `9999px`, `12px`, `7px`, `50%`, `24px`, `2px`

## Font Size Scale
`9.92px`, `10.4px`, `10.88px`, `11.52px`, `12px`, `12.8px`, `13.12px`, `13.6px`, `14px`, `14.08px`, `14.4px`, `16px`, `16.8px`, `18px`, `19.2px`, `20px`

---

# 6. Layout Architecture

## Semantic Layout Regions
| Tag | Position | Dimensions | Display | Flex/Grid | Background |
|-----|----------|-----------|---------|-----------|------------|
| `nav#0` | top:0px | 1440×64px | flex | none | `#FFFFFF` |
| `footer#0` | top:1544px | 1440×234px | block | none | `#0F172A` |
| `section#0` | top:65px | 1440×400px | flex | none | `#000000` |
| `section#1` | top:465px | 1440×593px | block | none | `#F8FAFC` |
| `section#2` | top:1058px | 1440×486px | block | none | `#000000` |

## Grid & Flex Containers
| Tag | Display | Template Columns | Direction | Align | Justify | Gap | Children |
|-----|---------|-----------------|-----------|-------|---------|-----|----------|
| `body` | flex | none | column | normal | normal | normal | 6 |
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
| `section` | flex | none | row | center | center | normal | 3 |
| `div` | flex | none | column | normal | center | normal | 3 |
| `form` | flex | none | row | center | normal | 16px | 3 |
| `div` | flex | none | row | normal | normal | 16px | 4 |
| `div` | flex | none | column | normal | normal | normal | 2 |
| `div` | flex | none | column | normal | normal | 8.8px | 2 |
| `div` | flex | none | column | normal | normal | normal | 2 |

## Page Sections (Scroll Analysis)
| Scroll Y | Tag | Classes (excerpt) | Background | Height | Has Video | Has Form |
|----------|-----|------------------|------------|--------|-----------|----------|
| 0px | `div` | `hero_overlay` | `#000000` | 400px | — | — |
| 355px | `div` | `location-card` | `#FFFFFF` | 345px | — | — |
| 709px | `div` | `row mb-5 justify-content-center text-center` | `#000000` | 342px | — | — |
| 878px | `div` | `col-12 col-md-3` | `#000000` | 241px | — | — |
| 878px | `div` | `col-12 col-md-3` | `#000000` | 241px | — | — |
| 878px | `div` | `col-12 col-md-3` | `#000000` | 241px | — | — |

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
| `Buscar` | `button` | 100.828px | 43.1875px | 12px 24px | 16px/600 | `#000000` | `#FFFFFF` | 9999px | 0px none rgb(255, 255, 255) |
| `Ver catálogo` | `a` | 117.219px | 37.6719px | 10.4px 16px | 14.08px/600 | `#000000` | `#FFFFFF` | 9999px | 0px none rgb(255, 255, 255) |
| `Ver catálogo` | `a` | 117.219px | 37.6719px | 10.4px 16px | 14.08px/600 | `#000000` | `#FFFFFF` | 9999px | 0px none rgb(255, 255, 255) |

## Form Inputs
| Type | Placeholder | Width | Height | Padding | Font | BG | Border | Border Radius |
|------|-------------|-------|--------|---------|------|----|--------|---------------|
| `search` | Buscar equipo de ski, snowboar | 527.984px | 27.1875px | 1px 2px | 16.8px | `#000000` | 0px none rgb(11, 19, 43) | 0px |

## Card Components

**Card** (`location-card-grid`)
- Dimensions: 1296px × 345.391px
- Background: `#000000`
- Border: 0px none rgb(11, 19, 43)
- Border radius: 0px
- Padding: 0px
- Box shadow: _(from token list)_

**Card** (`location-card`)
- Dimensions: 308px × 345.391px
- Background: `#FFFFFF`
- Border: 1px solid color(srgb 0.0431373 0.0745098 0.168627 / 0.14)
- Border radius: 24px
- Padding: 0px
- Box shadow: _(from token list)_

**Card** (`location-card__image-wrapper`)
- Dimensions: 306px × 229.5px
- Background: `#000000`
- Border: 
- Border radius: 0px
- Padding: 0px
- Box shadow: _(from token list)_

**Card** (`location-card__image`)
- Dimensions: 306px × 228.5px
- Background: `#000000`
- Border: 0px none rgb(11, 19, 43)
- Border radius: 0px
- Padding: 0px
- Box shadow: _(from token list)_

**Card** (`location-card__body`)
- Dimensions: 306px × 113.891px
- Background: `#000000`
- Border: 0px none rgb(11, 19, 43)
- Border radius: 0px
- Padding: 16px
- Box shadow: _(from token list)_

## Navigation Items
| Text | Font Size | Font Weight | Color | Padding |
|------|-----------|-------------|-------|---------|
| `RENT THE SLOPES
NO GEAR? NO PR` | 20px | 400 | `#0B132B` | 0px |
| `Inicio` | 16px | 600 | `#0891B2` | 8px |
| `Catálogo` | 16px | 400 | `#0B132B` | 8px |
| `Publicar` | 16px | 400 | `#0B132B` | 8px |
| `Iniciar Sesión` | 14px | 600 | `#FFFFFF` | 8px 16px |

## Heading Instances
- `H1`: "Alquilá equipamiento para la nieve" — 42.4px / 700 / `#FFFFFF`
- `H2`: "Ubicaciones destacadas" — 32px / 750 / `#0B132B`
- `H3`: "Bariloche" — 16.8px / 700 / `#0B132B`
- `H3`: "Mendoza" — 16.8px / 700 / `#0B132B`
- `H3`: "San Martín de los Andes" — 16.8px / 700 / `#0B132B`
- `H3`: "Ushuaia" — 16.8px / 700 / `#0B132B`
- `H2`: "Cómo funciona" — 32px / 750 / `#0B132B`
- `H3`: "Elegí tu equipo" — 24px / 700 / `#0B132B`

## Images
| Alt | Natural Size | Display Size | Object-Fit |
|-----|-------------|-------------|------------|
| Logo de Rent The Slopes | 546×546px | 40×40px | contain |
| Fondo de ski | 3024×3024px | 1440×400px | cover |
| Bariloche | 6000×4000px | 306×229px | cover |
| Mendoza | 800×800px | 306×229px | cover |
| San Martín de los Andes | 5961×3974px | 306×229px | cover |
| Ushuaia | 3072×4608px | 306×229px | cover |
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
| `a` | `nav-link active` | none | 0s | color 0.15s |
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
- `rgba(8, 145, 178, 0.082) 0px 0px 0px 2.80827px, rgba(8, 145, 178, 0.14) 0px 0px 7.16377px 0px`
- `rgba(0, 0, 0, 0.12) 0px 10px 30px 0px, rgba(8, 145, 178, 0.04) 0px 0px 0px 1px inset`
- `rgba(148, 163, 184, 0.28) 0px 0px 0px 1px, rgba(11, 19, 43, 0.18) 0px 1px 3px 0px, rgba(245, 158, 11, 0.204) 0px 0px 0px 3.25964px, rgba(245, 158, 11, 0.447) 0px 0px 9.42364px 0px`
- `color(srgb 0.0431373 0.0745098 0.168627 / 0.16) 0px 10px 26px 0px`
- `rgba(11, 19, 43, 0.08) 0px 8px 20px 0px`
- `rgba(0, 0, 0, 0.15) 0px 8px 16px 0px`
- `rgba(14, 165, 233, 0.3) 0px 4px 15px 0px`

## Z-Index Layers
`0`, `1`, `2`, `1030`, `9999`

---

# 10. Responsive Behavior

**Desktop (1440×900)** — Full-page screenshot captured (4260KB)

**Tablet (768×1024)** — Full-page screenshot captured (3326KB)

**Mobile (390×844)** — Full-page screenshot captured (3426KB)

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

- The hero H1 setting (Manrope 42.4px / 700 / `letter-spacing: -1.272px`) is on-spec and visually confident. Don't touch it.
- The pill CTA system (`border-radius: 9999px`, height ~37–43px, padding `10.4–12px / 16–24px`, weight 600, on the accent color) is a clear, repeating motif. Keep it as the canonical primary-action shape.
- `--color-footer-bg: #0f172a` is the right footer note — heavy enough to anchor the page, not pure black.
- Token coverage is broad. The `--color-*` semantic naming (surface, text, accent, danger, success, warning) is exactly what a mature design system looks like.

### What's inconsistent — fix

- **Body line-height collapse.** Find the selector that's setting body line-height to `19.2px` flat (likely Bootstrap's `body { line-height: 1.5 }` being overridden somewhere or a missing `.text-body` application). Body copy should read at `line-height: 1.7` per `docs/design-system.md` §3. Anything below 1.5 on body text is uncomfortable.
- **H3 (location card titles) — apply `.text-h3` or use `<paw:h3>`.** Right now they're `system-ui 16.8px / 700`. They should be `Manrope 24px / 700 / line-height 1.25` per the design system. If 24px is too large for the card density, define an explicit `.text-h3--card` variant in `typography.css` rather than silently falling back to system-ui.
- **The 4.2s `langPillBreathe` animation should be off by default.** Move it behind `:hover` if at all, or delete it. Ambient motion on a settings affordance distracts the eye from the H1.
- **Decide on `9999px` vs `999px`.** Both are functionally identical for any element <500px wide, but I see both in computed styles across pages. Pick one — `9999px` is the more common convention — and codify it as `--radius-pill` in `colors.css`.
- **Hunt down the `"Times New Roman"` font-family declaration.** It's almost certainly a vestigial Bootstrap default or a typo in some component CSS. Should never appear in a Manrope-first system.

### What I'd refine if asked

- **Image performance.** This is the single biggest perceived-quality win on the table. Either (a) crop location photos to ~800×600 JPEGs at upload time and serve those, or (b) introduce a tiny `<picture>` + `srcset` helper tag (`<paw:image src=... aspectRatio="4:3">`) that emits proper srcsets. The current 6000×4000 → 306×229 path will tank LCP and Lighthouse scores on the corrector's machine.
- **H1 contrast on the dark hero.** White text on the overlay is fine, but the overlay is `rgb(0,0,0)` solid black. A subtle gradient — `linear-gradient(180deg, rgba(11,19,43,0.55), rgba(11,19,43,0.25))` — would let the photo breathe through and feel less like a tarp. Lifts the photography from "background" to "atmosphere".
- **Numeric type scale rounding.** The presence of `14.08px`, `13.12px`, `10.88px` etc. means somewhere a child element is using a `em` size that compounds into ugly subpixel values. Either set the root size scale to round numbers in `rem`, or add a CSS reset that rounds computed sizes. A pedantic reviewer (a graded TP corrector counts) will notice "Ver catálogo" sitting at 14.08px next to "Iniciar Sesión" at 14px.
- **Document the z-index ladder.** The page uses `0, 1, 2, 1030, 9999`. The catalog page uses `1, 3, 1030, 2000, 3001, 9999`. There's a `3001` and a `2000` whose intent is opaque from the outside. Codify a `--z-*` token scale in `colors.css` so future layers don't collide.
- **Reconsider the favorites animation cluster.** Eight `@keyframes` (`favHeartbeat`, `favHeartPop`, `favParticleFly1–5`, `favHaloPulse`) for one toggle is a lot of CSS for a single feature. The design system mandates restraint. If the celebratory animation is a deliberate brand moment, keep it but document it explicitly. Otherwise, prune to `favHeartPop` + maybe `favHaloPulse` and drop the particle cluster.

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
    