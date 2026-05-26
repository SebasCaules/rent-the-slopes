# [V1/V2] HEX colors en JS inline + scripts inline masivos en JSP/tags — ALTA

> Severidad: **ALTA**. Tiempo: 4-6 h.

## Problema

**V1:** HEX colors en JS inline en 4 JSPs:
- `products/detail.jsp:530,553` — `iconBg.style.background = '#fef3c7'`
- `admin/products.jsp:214,243`
- `my-listings/products.jsp:120,153`

Rompe design tokens + dark mode. CSS variables del design system (`docs/design-system.md`) no se aplican.

**V2:** `<script>` inline masivo (>15 KB total):
- `calendar.tag` (556 LOC)
- `rent-action-panel.tag` (259 LOC)
- `head.jsp` (~220 LOC)
- `modal.tag` (188 LOC)
- 9 inline scripts en `products/detail.jsp`

`docs/guidelines.md` §"CSS Guidelines" prohíbe `<style>` inline; por analogía, JS inline ≥ 100 LOC en tag merece archivo separado.

## Fix

### V1 — Reemplazar HEX por CSS classes

ANTES:
```html
<script>
    if (something) {
        iconBg.style.background = '#fef3c7';
        iconBg.style.color = '#dc2626';
    }
</script>
```

DESPUÉS:
```css
/* css/components.css */
.icon-bg-warning { background: var(--color-warning-bg); color: var(--color-warning-fg); }
.icon-bg-danger  { background: var(--color-danger-bg);  color: var(--color-danger-fg); }
```
```html
<script>
    if (something) {
        iconBg.classList.add('icon-bg-warning');
    }
</script>
```

### V2 — Mover JS a archivos `.js` separados

`webapp/src/main/webapp/assets/js/`:
- `calendar.js` — la lógica del calendar.tag
- `rent-action-panel.js`
- `modal.js`
- `head-bootstrap.js`

Cargar desde el JSP:
```jsp
<c:url value="/assets/js/calendar.js" var="calendarJs"/>
<script src="${calendarJs}" defer></script>
```

Parámetros del tag (event handlers, IDs, etc.) se pasan con `data-*`:
```html
<div class="calendar" data-min-date="${minDate}" data-product-id="${productId}">
```

El JS lee `dataset.minDate`, `dataset.productId`. **Cero EL en strings JS.**

### Estrategia incremental

1. Empezar con `modal.tag` (más chico, 188 LOC) — POC.
2. Migrar `head.jsp`.
3. Migrar `rent-action-panel.tag`.
4. Migrar `calendar.tag` (más grande).
5. V1 en paralelo (4 JSPs, fácil).

## Archivos afectados

- `webapp/src/main/webapp/WEB-INF/views/products/detail.jsp`
- `webapp/src/main/webapp/WEB-INF/views/admin/products.jsp`
- `webapp/src/main/webapp/WEB-INF/views/my-listings/products.jsp`
- `webapp/src/main/webapp/WEB-INF/views/head.jsp`
- `webapp/src/main/webapp/WEB-INF/tags/calendar.tag`
- `webapp/src/main/webapp/WEB-INF/tags/rent-action-panel.tag`
- `webapp/src/main/webapp/WEB-INF/tags/modal.tag`
- `webapp/src/main/webapp/css/components.css` (agregar classes)
- `webapp/src/main/webapp/assets/js/*.js` (nuevos)

## Verificación

```bash
# Después del fix:
grep -rn "iconBg.style\|#[a-fA-F0-9]\{6\}" webapp/src/main/webapp/WEB-INF/views webapp/src/main/webapp/WEB-INF/tags | grep -v "// " | head
# (esperado: 0 matches en HEX)

# JS inline < 50 LOC
for f in $(find webapp/src/main/webapp/WEB-INF -name "*.tag"); do
    inline=$(awk '/<script>/,/<\/script>/' "$f" | wc -l)
    echo "$f → $inline"
done | sort -t→ -k2 -rn | head
```

Test manual: dark mode, todas las pantallas afectadas, los iconBg respetan el theme.

## Justificación

- `docs/guidelines.md` §"CSS Guidelines" — separation of concerns
- `docs/views-and-jsp.md` §"Reglas absolutas"
- `docs/design-system.md` — usar tokens, no HEX literal
- `wiki/concepts/jsp-views.md`
