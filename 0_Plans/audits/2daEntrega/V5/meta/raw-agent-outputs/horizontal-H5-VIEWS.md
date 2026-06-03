# Auditoría Horizontal H5 — VIEWS (JSP + tags + CSS + JS)

**Branch:** `main` · **Commit:** `d005ce61` · **Scope:** 42 JSPs + 50 tags + 25 CSS + 10 JS.
**Fuentes:** `docs/views-and-jsp.md`, `docs/anti-patterns.md` (§Severidad: error conceptual grave — XSS), `docs/correcciones-cohorte.md` §2.1 (TP1: `aria-label` HC, XSS), `docs/security.md` (`<sec:authorize>`).

---

## Resumen ejecutivo

| Categoría | Hallazgos |
|---|---|
| **XSS reales (raw EL en HTML peligroso)** | **2** (ambos en `<script type="application/json">`; M-34 incompleto) |
| Patrón temporal frágil (`fn:substring`/`fn:replace` sobre `String` ISO) | **16 sitios** (extiende M-05 a moderation views) |
| LocalDate via `<c:out>` (renderiza ISO, no `dd/MM/yyyy`) | **2 sitios** (pauses/manage.jsp) |
| CSS dead classes (`.text-color-cyan-50`, `.text-color-cyan-600`) | 1 archivo |
| Scriptlets `<% %>` / `<%= %>` | **0** (limpio) |
| `<style>` inline en JSP | **0** (limpio) |
| `!important` en CSS | **0** activo (1 mención en comentario) |
| Estilos inline `style="..."` | **0** (limpio) |
| Hex colors en JSPs/tags/JS | **0** (limpio) |
| `<c:url>` ausente en href/src/action internos | **0** (limpio) |
| Magic-string role checks (`${loggedUser.role=='ADMIN'}`) | **0** (limpio) |
| Hardcoded paths internos | **0** (limpio) |
| Hardcoded user-facing text en JSPs | **0** detectado |
| `<html lang>` dinámico | **41/41** (M-21 RESUELTO) |
| Search bar preserva sort+date+minRating+filtros | **OK** (M-22 RESUELTO) |
| `publish-form.js` / `edit-images.js` hardcodes ES | **0** (M-24 RESUELTO) |
| `landing.jsp` / `h1.tag` hex / `text-color-cyan-100` | **0** en views (B-08 RESUELTO en views; CSS dead remanente) |

---

## Hallazgos

### V-XSS-01 — M-34 INCOMPLETO: raw EL en `<script type="application/json">`. Severidad: MEDIA.
- **Archivos:**
  - `webapp/src/main/webapp/WEB-INF/views/edit/editProduct.jsp:60`
  - `webapp/src/main/webapp/WEB-INF/views/replicate/replicateProduct.jsp:60`
- **Evidencia (literal):**
  ```
  <script id="edit-image-data" type="application/json">[<c:forEach var="img" items="${publication.images}" varStatus="s">${img.id}<c:if test="${!s.last}">,</c:if></c:forEach>]</script>
  ```
- **Por qué:** `docs/anti-patterns.md` "XSS — `${var}` sin `<c:out>`" + `docs/views-and-jsp.md` "Reglas absolutas" — raw EL en `<script>` queda como "error conceptual grave" para la cátedra incluso cuando el tipo (Long) sea numérico, porque es el patrón explícito que el corrector vetó en TP1. Detail.jsp y availability.jsp ya migraron a `data-*` + `JSON.parse(el.dataset.config)` (ver `detail.jsp:484-491`, `editProduct.jsp:84-92`). Estos dos quedaron sin migrar.
- **Fuente:** `docs/views-and-jsp.md` §XSS-`<c:out>` obligatorio; M-34 (`audits/2daEntrega/ESTADO.md`).
- **Fix:** mover el array de IDs a `data-image-ids="..."` (con `<c:out>` sobre un string JSON pre-armado en el controller, o emitir el JSON con `escapeXml`/`fn:escapeXml`) y `JSON.parse(el.dataset.imageIds)`.

### V-DATE-01 — LocalDate renderizado como ISO via `<c:out>` (no `dd/MM/yyyy`). Severidad: BAJA (UX).
- **Archivos:** `webapp/src/main/webapp/WEB-INF/views/pauses/manage.jsp:66-67`.
- **Evidencia:** `<td><c:out value="${pause.blockFrom}"/></td>` y `<td><c:out value="${pause.blockTo}"/></td>`.
- **Por qué:** el resto del proyecto formatea con `<fmt:formatDate pattern="dd/MM/yyyy">`. Acá se rompe la consistencia y se expone formato ISO al usuario final.
- **Fix:** envolver con `<fmt:parseDate>` + `<fmt:formatDate>` (mismo patrón que `tag review-card.tag:10-11`).

### V-DATE-02 — String-hack temporal con `fn:substring`/`fn:replace`. Severidad: BAJA (frágil, M-05 extendido).
- **Sitios (16):**
  - `WEB-INF/views/admin/actions.jsp:99`
  - `WEB-INF/views/admin/reports-by-product.jsp:88, 94`
  - `WEB-INF/views/admin/report-detail.jsp:104, 108, 216, 238, 449, 469, 490`
  - `WEB-INF/views/my-listings/report-respond.jsp:62`
  - `WEB-INF/views/my-listings/reports.jsp:69`
  - `WEB-INF/views/my-listings/product-reports.jsp:79, 108, 128, 164, 173, 183`
  - `WEB-INF/tags/review-card.tag:10, 13` (M-05 ya identificado)
  - `WEB-INF/tags/admin-reports-list-modal.tag:82`
- **Patrón:** `fn:replace(fn:substring(x.createdAt, 0, 16), 'T', ' ')` — el campo viene como `String` (toString del `LocalDateTime`).
- **Fuente:** mismo problema que M-05 (`ReviewView` audit) — los `*View` DTOs exponen `String` en vez de `LocalDateTime`.
- **Fix:** cambiar tipos de DTO a `LocalDateTime` y usar `<fmt:parseDate>`/`<fmt:formatDate>`. Es de la capa MODELS/SERVICE — H5 solo lo evidencia.

### V-CSS-01 — CSS dead classes en `typography.css`. Severidad: BAJA.
- **Archivos:** `webapp/src/main/webapp/css/typography.css:46-52, 145-151` — `.text-color-cyan-50`, `.text-color-cyan-600`.
- **Evidencia (grep cero):** ningún JSP/tag/JS las referencia.
- **Fix:** eliminar las 4 reglas (relacionadas a B-08, que en views ya estaba arreglado pero en CSS quedó residuo).

---

## Patrones (revisión cross-archivo)

- **Tag-based escape consistente:** `paw:h1`, `paw:p`, `paw:product-attribute`, `paw:back-link`, `paw:product-card`, `paw:location-card`, `paw:price`, `paw:review-card` aplican `<c:out>` / `fn:escapeXml` internamente — así, `value="${user.title}"` que se pasa a estos tags es seguro. Auditado: `product-attribute.tag:35` → `<c:out>`, `back-link.tag:19` → `<c:out>`, `h1.tag:18` → `<c:out>`, `location-card.tag:23,29` → `escapeXml` + `<c:out>`.
- **`fn:escapeXml` en atributos:** uso correcto en `title=`, `aria-label=`, `data-copy-text=` cuando el valor podría tener `"`/`<`.
- **`<sec:authorize>` cumplido:** cero `c:if test="${loggedUser.role==='ADMIN'}"` en todo el repo.
- **`<c:url>` cumplido al 100%:** ningún `href="/css/..."` ni `action="/...x"` literal. Sin findings.
- **Scriptlets:** **0** (`<%`/`<%=`).
- **Inline `<style>`:** **0**.

---

## Rechequeo obligatorio

| ID | Estado | Evidencia |
|---|---|---|
| **M-21** (lang dinámico) | ✅ RESUELTO | 41/41 JSPs usan `<html lang="${pageContext.response.locale}">`. |
| **M-22** (search preserva filtros) | ✅ RESUELTO | `catalog/catalog.jsp:233-269` mete hidden inputs para location, category, gender, condition, currency, priceRange, sizes por categoría, **`minRating`**, **`orderBy`**, **`direction`**, **`dateFrom`**, **`dateTo`** + `page=1`. |
| **M-24** (publish-form.js / edit-images.js ES hardcodeado) | ✅ RESUELTO | `edit-images.js:65,77` toma textos de `i18n.dragToReorder` / `i18n.removeImage` (config); `publish-form.js` no aporta cadenas user-facing. |
| **M-34** (raw EL en JSON inline `<script>`) | ❌ **PARCIAL** | `detail.jsp:484-491` y `availability.jsp` migraron a `data-*`; **`editProduct.jsp:60` y `replicateProduct.jsp:60` quedaron pendientes.** Ver V-XSS-01. |
| **B-08** (hex `#ffffff` en `landing.jsp` / clase muerta `text-color-cyan-100` en `h1.tag`) | ✅ RESUELTO en views (cero hex en JSP/tags/JS). En CSS quedan dead `text-color-cyan-50/600` (ver V-CSS-01). |

---

## Lo que NO es un bug (descartado)

- `editProduct.jsp:60` raw `${img.id}` técnicamente es numérico (Long) — pero la cátedra ya marcó el patrón en M-34 como "raw EL en `<script>`"; reportado como MEDIA (no GRAVE) porque por tipo no hay vector de inyección, pero sí incumple la regla declarada del corrector.
- `landing.jsp:72` `name="${loc.name}"` — `loc` es `Location` enum cuyo `getName()` devuelve un campo `name` controlado por código (no input de usuario). SAFE.
- `pauses/manage.jsp:37` `<c:set var="backLabel" value="${product.title}"/>` → fluye a `paw:back-link` que escapa con `<c:out>`. SAFE.
- `profile/index.jsp:127-130` `<spring:message htmlEscape="true">` con `<spring:argument value="${loggedUser.name}">` — `htmlEscape="true"` aplica escape sobre la substitución. SAFE.
- `rent/manage.jsp:790, 819, 840` `value="${view.renterFullName}"` etc. — fluye al `paw:product-attribute` que escapa internamente. SAFE.
- `head.jsp:26` `<meta name="description" content="<c:out value='${metaDescription}'/>"` — `<c:out>` escapa. SAFE.

---

## Conclusión

Capa view en muy buen estado: cero scriptlets, cero `<style>` inline, cero `!important`, cero hex hardcodeado, cero `c:if` con magic-strings de rol, `<c:url>` al 100%, `<html lang>` 41/41 dinámico, search-bar preserva todo el state, JS de publish/edit-images sin hardcodes ES. Los únicos hallazgos reales son:

1. **V-XSS-01 (M-34 incompleto)** — 2 sitios `<script type="application/json">` con raw EL. MEDIA por patrón, no por exploit (tipo Long).
2. **V-DATE-01** — 2 LocalDate sin formatear en `pauses/manage.jsp`. BAJA.
3. **V-DATE-02** — 16 sitios con string-hack temporal (consecuencia de DTOs `String` en lugar de `LocalDateTime`). BAJA, atribuible a MODELS/SERVICE.
4. **V-CSS-01** — 4 reglas CSS cyan-50/600 muertas. BAJA.

**Conteo XSS reales: 2.** Ambos en M-34 conocido. Resto de la capa, limpia.
