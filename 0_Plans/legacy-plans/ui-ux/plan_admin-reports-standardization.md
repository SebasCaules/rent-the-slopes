# Estandarización del UI de reportes (admin)

> Tipo: Refactor · Tópico: `ui-ux/` · Fecha: 2026-06-04

## Objetivo

"Todo con los mismos elementos" en las superficies de reportes del admin. Hoy un reporte se
dibuja con **3 vocabularios distintos**:

| Superficie | Item de reporte | Resolución | Motivo |
|---|---|---|---|
| `report-detail.jsp` (individual) | `admin-report-summary` (dl) | form single-resolve | texto plano |
| `reports-by-product.jsp` (múltiples) | `report-row` (fila compacta) | form **bulk**-resolve | `reason-chip` |
| `admin-reports-list-modal.tag` (producto / **usuario reportado**) | `admin-reports-modal__item` (card + dl) | — | texto plano |

Status badge (`admin-report-badge`) ya es consistente.

## Decisión del usuario

- **Item canónico:** card con avatar + `dl` (estilo modal).
- **Alcance:** TODO — item + cards de resolución + headers/badges/chips; las 3 vistas idénticas pieza por pieza.

## Plan

1. **Nuevo tag `admin-report-item.tag`** — card canónica reutilizable. Renderiza: `#id` +
   status badge + fecha (header); `dl` con producto (opcional, con cover+link), reporter
   (avatar+email), motivo como **`reason-chip`**, comentario (clamp 2-3 líneas); CTA "Ver
   detalle". Reusa `admin-report-badge`, `reason-chip`.
   - Atributos: `report`, `showProduct`, `coverImageByProductId`, `profilePictureByUserId`.
2. **CSS:** generalizar `admin-reports-modal__item*` → `admin-report-item__*` (componente
   standalone, token-driven). El modal conserva su shell (`__list/__header/__body`) pero los
   items usan el componente compartido.
3. **`admin-reports-list-modal.tag`** → usa `<paw:admin-report-item>`.
4. **`reports-by-product.jsp`** → reemplaza la lista `report-row` por `<paw:admin-report-item>`.
   Conserva stat-pills (counts agregados) + reason-chips (distribución) en el header.
5. **`report-detail.jsp`** → motivo del contexto como `reason-chip`; reporter con avatar+email;
   alinear el header de la card de resolución (icono+título+subtítulo) con el bulk.
6. **Cards de resolución:** single (detail) y bulk (by-product) comparten chrome
   `admin-report-section` + `publish-field` + fila de botones consistente.
7. **i18n:** `admin.report.item.{product,reporter,reason,comments,viewDetail}` (es/en/fr).
   Quitar las `admin.reports.repeated.modal.column.*` que queden huérfanas.

## No-objetivos
- No tocar controllers/services/forms (bindings de resolve/bulk intactos).
- No cambiar la lógica de moderación ni los endpoints.
