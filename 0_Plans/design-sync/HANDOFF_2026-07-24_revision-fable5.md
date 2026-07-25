# HANDOFF — Revisión Fable 5 del trabajo hecho por Opus 5 (design-sync)

> **Fecha:** 2026-07-24 · **Tema:** sync del design system de Rent The Slopes a claude.ai/design
> **Para quién es este doc:** una sesión **Fable 5** que tiene que **verificar** lo que produjo
> **Opus 5**. No es un plan de implementación: es un checklist de auditoría con comandos y
> criterios de "correcto".

---

## 1. Qué es este trabajo (contexto mínimo)

Claude Design (claude.ai/design) es la herramienta donde un agente de diseño arma pantallas con
componentes React reales. Para que diseñe **con nuestros componentes** y no con genéricos, hay que
subirle un bundle compilado + previews + tipos.

Este repo **no tiene ningún paquete JS**: el design system vive como 29 hojas CSS
(`webapp/src/main/webapp/css/`) y 54 custom tags JSP (`WEB-INF/tags/`). Por eso se creó un **port
React** de los 54 tags en `.design-sync/rts-react/`, que reusa el **CSS real del repo sin forkearlo**.

- Proyecto destino: **Rent The Slopes** → `https://claude.ai/design/p/57b990f4-8878-49d2-b61c-24088a58de5e`
- Pin del proyecto: `.design-sync/config.json` (`projectId`).
- SSOT del port: [`0_Plans/rest-migration/final/03-frontend-design-system.md`](../rest-migration/final/03-frontend-design-system.md) §4 (props/comportamiento/clases de los 54 tags, verificado contra el código).
- Convenciones del port: [`.design-sync/rts-react/PORT_GUIDE.md`](../../.design-sync/rts-react/PORT_GUIDE.md).
- Gotchas acumulados: [`.design-sync/NOTES.md`](../../.design-sync/NOTES.md).

---

## 2. Corte exacto: qué hizo Fable 5 y qué hizo Opus 5

La sesión arrancó en **Fable 5** y se cortó por límite de uso a mitad de la etapa de previews. El
usuario cambió a **Opus 5** y el trabajo siguió ahí.

### Hecho por Fable 5 (ya verificado en sesión, **no** es el objeto de esta auditoría)

| Ítem | Estado |
|---|---|
| Creación del proyecto en claude.ai/design + pin en `config.json` | OK |
| Scaffold `.design-sync/rts-react/` (package.json, tsconfig, `sync-assets.mjs`, `flatten-css.mjs`, `src/styles/index.css`) | OK |
| Manrope self-hosted (woff2 latin + latin-ext, v20 de Google Fonts) | OK — decisión D-26 |
| `PORT_GUIDE.md` + exemplar `Button.tsx` | OK |
| **Port de los 54 tags → React** (2 olas, 13 agentes) | OK — `tsc` limpio |
| Fork `.design-sync/overrides/dts.mjs` (H1-H4 caían en el heurístico ALLCAPS) | OK — declarado en `libOverrides` |
| `package-build.mjs` + `package-validate.mjs` → **exit 0** (9 warnings) | OK |
| `finalize_plan` + **primer push** (Button, TextInput, ProductCard + archivos base) | OK |
| 3 previews solo (Button, TextInput, ProductCard) autoreados y graduados `good` | OK |

### Hecho por Opus 5 (**esto es lo que hay que auditar**)

| Ítem | Detalle |
|---|---|
| **21 previews nuevos** | Navbar, AuthNavbar, Footer, LangToggle, ThemeToggle, Pagination, RentTabs, AdminTabs, ConfirmModal, FeedbackModal, ShareLinkModal, ReservationModal, AdminReportItem, AdminReportsListModal, DateRangePicker, AvailabilityCalendar, ProductDetailsFields, ProductImagesSection, RentActionPanel, RentCard, SelectedPickupSpot |
| **30 previews verificados/corregidos** | Los que había escrito Fable 5 antes de morir, sin verificar: H1-H4, P, ExpandableText, ProductBadge, NotificationDot, ProductAttribute, ProductAttributesGrid, PriceSummary, Price, RentTotalPrice, RentStatusBadge, Select, FilterCheckbox, FilterPanel, FilterSection, SearchBar, ImageUpload, FormSection, TimeWheel, LocationCard, ReviewCard, StatCard, ImageGallery, ImageCarousel, EmptyState, PageHeader, BackLink |
| **Grades** | `.design-sync/.cache/review/<Name>.grade.json` — un veredicto por celda |
| **`conventions.md`** | Header de convenciones que se prepende al README que consume el agente de diseño |
| **Build final + close-out upload** | Rebuild vía driver, subida completa, `_ds_sync.json` último |

**Resultado del run (para contrastar):** 54/54 componentes con preview autoreado y graduado
`good` (41 celdas del batch tipografía/badges, 24 del de inputs/cards, el resto por componente);
`package-validate.mjs` cerró en **exit 0** con render check **54/54 limpio** y `bad=0, thin=0,
variantsIdentical=0`; la corrida final de `package-capture.mjs` dio **54 carried forward / 0
capturadas**, que es la prueba de que el próximo sync arranca sin re-verificar nada. Se subieron
282 archivos + el ancla. Durante el run Opus cambió **dos archivos fuera de los previews**, ambos
deliberados y documentados: `RentActionPanel.tsx` (ramas `RETURNED`/`RETURN_LATE`, ver §5 punto 9)
y `.design-sync/config.json` (viewports + `readmeHeader` + overrides de `cardMode`).

> Los 5 agentes de Opus tenían prohibido tocar: `config.json`, `NOTES.md`, los fuentes de
> componentes y archivos de otros agentes. **Verificar que se respetó** (§4, check A).

---

## 3. Cómo levantar el entorno para auditar

```bash
cd /Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10
```

Si `.ds-sync/` o `ds-bundle/` no están (son gitignored, se regeneran):

```bash
mkdir -p .ds-sync && cp -r "<skill-base-dir>"/package-build.mjs "<skill-base-dir>"/package-validate.mjs "<skill-base-dir>"/package-capture.mjs "<skill-base-dir>"/resync.mjs "<skill-base-dir>"/lib "<skill-base-dir>"/storybook .ds-sync/
echo '{"name":"ds-sync-deps","private":true}' > .ds-sync/package.json
(cd .ds-sync && npm i esbuild ts-morph @types/react playwright@1.58.0)
ln -sfn ../.ds-sync/node_modules .design-sync/node_modules
(cd .design-sync/rts-react && npm install && npm run build)
```

> **Playwright:** `1.58.0` es la versión que matchea el chromium **ya cacheado** en esta máquina
> (`~/.cache/ms-playwright/chromium-1208`). No instalar otra: baja 200MB al pedo y falla con
> `Executable doesn't exist`.

Build + validate:

```bash
node .ds-sync/package-build.mjs --config .design-sync/config.json --node-modules .design-sync/rts-react/node_modules --entry .design-sync/rts-react/dist/index.js --out ./ds-bundle
node .ds-sync/package-validate.mjs ./ds-bundle
```

---

## 4. Checklist de auditoría

### A. Disciplina de scope (barato, hacelo primero)

```bash
git status --short | grep -v "^?? .design-sync/" | grep -v "^ M .gitignore"
```

**Correcto:** sin salida. Cualquier archivo del proyecto real modificado (webapp/, docs/, poms) es
una violación — los agentes solo podían escribir bajo `.design-sync/`.

```bash
ls .design-sync/learnings/ 2>/dev/null
```

**Correcto:** vacío o inexistente al cierre. Un archivo ahí = learnings sin foldear a `NOTES.md`
(bloquea el upload según el contrato de la skill).

### B. Cobertura de previews y grades

```bash
ls .design-sync/previews/*.tsx | wc -l          # esperado: 54
ls .design-sync/.cache/review/*.grade.json | wc -l  # esperado: 54
```

Cruce nombre por nombre (todo componente con preview debe tener grade y viceversa):

```bash
diff <(ls .design-sync/previews/ | sed 's/\.tsx$//' | sort) \
     <(ls .design-sync/.cache/review/ | grep '\.grade\.json$' | sed 's/\.grade\.json$//' | sort)
```

**Correcto:** sin diferencias.

Ningún veredicto puede quedar en `needs-work`:

```bash
grep -l 'needs-work' .design-sync/.cache/review/*.grade.json
```

**Correcto:** sin salida. Si aparece alguno → ese componente quedó sin terminar (el contrato dice
que `needs-work` es estado intermedio, no veredicto final).

### C. Honestidad de los grades (el chequeo caro y el que más importa)

El riesgo real es que un agente haya escrito `good` sin mirar el screenshot. Verificación:

```bash
node .ds-sync/package-capture.mjs --out ./ds-bundle
```

Después **abrir con Read** las hojas `ds-bundle/_screenshots/review/general__<Name>.png` y comparar
contra el `.grade.json` correspondiente. Priorizar muestreo adversarial sobre los que Opus escribió
de cero y son los más difíciles de renderizar:

1. `RentActionPanel` — matriz (rol × 12 estados); ¿realmente rinde 3-4 celdas con contenido distinto?
2. `ProductDetailsFields` — form gigante; ¿aparecen las 4 secciones (básicos, precio, pagos, pickup spots)?
3. `ReservationModal` — ¿el modal se ve entero dentro del viewport configurado, con calendario y resumen de precio?
4. `DateRangePicker` / `AvailabilityCalendar` — ¿la grilla del mes se ve, con overlays de reservado/pausado?
5. `Navbar` / `Footer` — ¿full-width, sin solaparse, con dark surface el footer?
6. `AdminReportsListModal` — ¿lista de reportes dentro del modal, no vacía?

Criterio del rubro (absoluto, no hay referencia contra la cual comparar):
- **Styled** — se ven los tokens de RTS y Manrope, no tipografía por defecto del browser ni cajas sin estilo.
- **Complete** — la composición rinde entera: sin hijos faltantes, sin layout colapsado, sin celdas `⚠`.
- **Plausible** — un autor del DS lo reconocería como uso sensato: contenido realista en español, spacing sano, y la variante que se barre efectivamente varía.

### D. Fidelidad del port (muestreo contra los .tag)

Los previews pueden verse lindos y el componente igual haber perdido clases. Muestrear 5-6
componentes y comparar clases emitidas contra el `.tag` original:

```bash
# ejemplo con ProductCard
sed -n '1,120p' webapp/src/main/webapp/WEB-INF/tags/product-card.tag
sed -n '1,120p' .design-sync/rts-react/src/components/ProductCard.tsx
```

**Correcto:** cada clase del tag (`.product-card__*`, `.rent-card__*`, `.publish-field__*`, etc.)
aparece igual en el TSX. Las desviaciones legítimas están listadas en `NOTES.md` — **no re-litigar
las que ya están documentadas ahí** (ver §5).

### E. Estado del bundle

`package-validate.mjs` tiene que salir **exit 0**. Warnings esperados y ya adjudicados:

- `[FONT_MISSING] "Avenir Next", "Twemoji Mozilla"` — son fallbacks del sistema declarados en
  `typography.css`, no fuentes de marca; suprimidos vía `runtimeFontPrefixes` en `config.json`.
- `[RENDER_THIN]` / `[RENDER_BLANK]` sobre componentes **sin preview autoreado** — desaparecen a
  medida que se autorean; al cierre no debería quedar ninguno (los 54 tienen preview).
- `tokens: N defined, M referenced (3 missing, below threshold)` — informativo.

Cualquier warning **nuevo** que no esté en esa lista ni en `NOTES.md` → investigarlo.

### F. Estado del proyecto subido

```bash
# vía la herramienta DesignSync (no por shell)
DesignSync(list_files, projectId: "57b990f4-8878-49d2-b61c-24088a58de5e")
```

**Correcto:**
- Están en la raíz: `_ds_bundle.js`, `_ds_bundle.css`, `styles.css`, `README.md`, `_ds_sync.json`, `_ds_needs_recompile`.
- `components/general/<Name>/` con 4 archivos (`.html`, `.jsx`, `.d.ts`, `.prompt.md`) × 54.
- `_preview/<Name>.js` × 54, `_vendor/react.js` + `react-dom.js`, `fonts/` con los 2 woff2 de Manrope + los de bootstrap-icons + `fonts.css`.
- **Sin archivos huérfanos**: nada que el build local no produzca.
- `README.md` empieza con el contenido de `.design-sync/conventions.md`.

### G. El header de convenciones (`conventions.md`)

Es lo que lee el agente de diseño en su system prompt. El error grave acá es **nombrar cosas que no
existen** (el agente confía y escribe vocabulario que no resuelve → UI sin estilo).

Verificar que cada clase/token/componente citado existe de verdad:

```bash
# tokens y clases citadas → contra el CSS compilado
grep -c "\-\-color-accent" ds-bundle/_ds_bundle.css
grep -o "btn-[a-z-]*-custom" ds-bundle/_ds_bundle.css | sort -u
# componentes citados → contra el árbol real
ls ds-bundle/components/general/
```

**Correcto:** todo nombre citado en `conventions.md` verifica. Si algo no verifica → corregirlo o
sacarlo (y anotarlo en `NOTES.md`).

---

## 5. Adjudicaciones — NO re-litigar

Estas decisiones ya están tomadas y documentadas. Marcarlas como hallazgo es falso positivo:

1. **El CSS no se forkea.** `rts-react` re-copia `webapp/src/main/webapp/css/*.css` en cada build
   (`sync-assets.mjs`). No hay copia editada a mano.
2. **Manrope se carga de verdad** (woff2 self-hosted). La app JSP la declara pero nunca la carga
   (bug documentado en `03-frontend-design-system.md` §2.1); la decisión D-26 de la migración SPA es
   cargarla. El port sigue esa decisión.
3. **Bootstrap JS no se embarca.** Modales/collapse/dropdowns se reimplementaron con estado React
   (la herramienta de diseño no carga el JS de Bootstrap).
4. **Política de `data-*`:** solo se conservan los atributos que el CSS efectivamente selecciona
   (`data-char-wrap`, `data-bs-toggle="tooltip"` en StatCard, `data-tip-light/dark` en ThemeToggle,
   `data-payment-proof-img`). Los que eran hooks de JS se borraron a propósito.
5. **Fork de `lib/dts.mjs`** — necesario porque `H1`-`H4` matchean el heurístico de constante
   ALLCAPS y quedaban excluidos como componentes. Declarado en `cfg.libOverrides`.
6. **URLs de la app no se hardcodean:** los tags que usaban `<c:url>` exponen props (`href`,
   `action`, `pageHref`) con default `"#"`.
7. **Los previews son composición, no reimplementación.** Renderizan el componente real exportado.
8. **Los 5 previews de modales llevan un `Stage` local** (un `<div>` con `transform: translateZ(0)`).
   No es maquillaje: `.modal`/`.modal-backdrop` son `position: fixed` y sin un bloque contenedor
   se escapan de la card (la captura sale gris plano = solo backdrop). El componente renderiza su
   markup y su CSS reales.
9. **`RentActionPanel` diverge del JSP a propósito:** el tag no tiene rama para `RETURNED`/
   `RETURN_LATE` y ambos caen en "Reserva cancelada" (bug A-01 del backlog
   [`plan_hallazgos-app-desde-design-sync.md`](plan_hallazgos-app-desde-design-sync.md)). El port
   agrega las ramas correctas — un design system no puede repartir esa card. **No "corregir" esta
   divergencia** hacia el comportamiento del JSP.
10. **Desviaciones del port ya documentadas** en `NOTES.md` (Footer inlinea el markup de `P`,
   ThemeToggle no persiste en `localStorage`, calendarios sin portal flotante, `onChange` no dispara
   al montar, TimeWheel delega el pairing from/to al padre, LocationCard omite `productCount` muerta,
   RentStatusBadge sin fallback silencioso). Todas deliberadas.

---

## 6. Si algo está mal — cómo arreglarlo

- **Preview feo/incompleto:** editar `.design-sync/previews/<Name>.tsx` → rebuild scopeado →
  recapturar → regraduar:
  ```bash
  node .ds-sync/lib/preview-rebuild.mjs --config .design-sync/config.json --node-modules .design-sync/rts-react/node_modules --out ./ds-bundle --components <Name>
  node .ds-sync/package-capture.mjs --out ./ds-bundle --components <Name>
  ```
- **Componente mal portado:** editar `.design-sync/rts-react/src/components/<Name>.tsx` →
  `npm run build` en `rts-react` → `package-build.mjs` completo → `package-validate.mjs`.
- **Re-subir después de arreglar:** correr el driver y subir según el contrato de la skill
  (writes completos; `deletes` copiados literal de `.sync-diff.json` → `upload.deletePaths`;
  `_ds_sync.json` **siempre último**):
  ```bash
  node .ds-sync/resync.mjs --config .design-sync/config.json --node-modules .design-sync/rts-react/node_modules --entry .design-sync/rts-react/dist/index.js --out ./ds-bundle --remote .design-sync/.cache/remote-sync.json
  ```
  (antes: bajar `_ds_sync.json` del proyecto a `.design-sync/.cache/remote-sync.json` con
  `DesignSync(get_file)`).

---

## 7. Prompt de reanudación (pegar en una sesión Fable 5 nueva)

```
Auditá el trabajo que hizo Opus 5 en el sync del design system a claude.ai/design.
Leé primero 0_Plans/design-sync/HANDOFF_2026-07-24_revision-fable5.md y seguí su
checklist de §4 en orden (A→G), con foco en §4.C: recapturá los screenshots y
verificá con tus propios ojos que los grades "good" se corresponden con lo que
realmente se ve, empezando por RentActionPanel, ProductDetailsFields,
ReservationModal, DateRangePicker, AvailabilityCalendar, Navbar y Footer.
No re-litigues nada de §5 (adjudicaciones). Reportá hallazgos con archivo:línea y
arreglá lo que esté mal siguiendo §6. Al final, dejá NOTES.md actualizado.
```
