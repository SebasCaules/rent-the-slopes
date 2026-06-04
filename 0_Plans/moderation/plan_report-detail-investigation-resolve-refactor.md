# Plan — Refactor vista detalle de reporte: fusión investigación ↔ resolución + contexto truncado

> Tipo: Refactor (UI + backend mínimo) · Tópico: `moderation/`
> Vista: `webapp/src/main/webapp/WEB-INF/views/admin/report-detail.jsp`
> Decisión de producto (confirmada con el usuario): **flujo NO-gated** + **truncado ~5 líneas**.

## Objetivo

1. **Truncar el contexto del reporte** (comentarios del reporter y burbujas largas de la conversación) a ~5 líneas con un toggle "Ver más"/"Ver menos", para mantener la cohesión visual.
2. **Fusionar "Iniciar investigación" con "Resolver el reporte"** en un solo journey coherente.
3. El botón **"Iniciar investigación" es un CTA prominente bien arriba** (hero, debajo de los tabs admin).
4. **Una vez iniciada la investigación, la única forma de cerrarla es resolviendo** el reporte con una de las acciones existentes → se **elimina el botón "Levantar investigación" (end-review)**.

## Decisiones

- **No-gated:** el panel "Resolver" está siempre disponible en estado PENDING (se puede resolver sin investigar). El CTA "Iniciar investigación" va prominente arriba. Eliminada la salida "Levantar investigación".
- **Truncado:** ~5 líneas (line-clamp) + "Ver más"/"Ver menos".

## Hallazgo backend clave

`ReportServiceImpl.resolveReport`/`rejectReport`/`bulkResolveProductReports` **ya** transicionan el producto fuera de `UNDER_REVIEW` automáticamente (`adminEndReview` / `clearReviewSnapshot`) antes de aplicar la acción terminal. Por lo tanto "la única salida es resolver" ya está soportado a nivel servicio. **No hay cambios de servicio.**

## Cambios por capa

### Backend (yo — integrador)
- `AdminController`: **eliminar** el endpoint `@PostMapping("/reports/{reportId}/end-review")` (`endReview`) — queda muerto al sacar el botón (corrector penaliza dead code). `adminEndReview` (ProductService) se **mantiene** (uso interno). Quitar import/flash `adminReviewEndedProductId`.
- i18n (`messages.properties` / `_en` / `_fr`): agregar keys nuevas, **podar** las huérfanas tras el refactor (`flash.reviewEnded`, `action.endReview`, `action.endReview.helper`, y las de la sección "Investigación preventiva" que ya no se usen).
- `head.jsp`: linkear `expandable-text.css` + `expandable-text.js` con `<c:url>`.

### Frontend (3 agentes especializados en paralelo — archivos disjuntos)
- **Agente 1 (progressive disclosure):** `WEB-INF/tags/expandable-text.tag` + `css/expandable-text.css` + `assets/js/expandable-text.js`. Componente reusable de truncado.
- **Agente 2 (visual system / CTA):** append en `css/admin.css` — `.report-hero` (+ `--start`/`--active`/`--terminal`), `.admin-report-section--resolve`.
- **Agente 3 (layout / IA):** reescritura de `report-detail.jsp` con el nuevo flujo (hero CTA arriba, resumen, contexto truncado, conversación, ask-provider, resolve siempre disponible, vista terminal, sidebar). **Sin** end-review.

## Contrato compartido (seams que deben matchear)

**Tag:** `<paw:expandable-text text="..." id="..." lines="5"/>` — escapa `text` con `<c:out>`, resuelve sus labels con `common.showMore`/`common.showLess`.

**Clases CSS (Agente 2 define / Agente 3 usa):**
- `.report-hero`, `.report-hero--start|--active|--terminal`, `.report-hero__icon|__content|__title|__text|__actions`
- `.admin-report-section--resolve`

**i18n nuevas:** `common.showMore`, `common.showLess`, `admin.report.detail.hero.start.title`, `admin.report.detail.hero.active.title`, `admin.report.detail.hero.active.text`. (Terminal reusa `admin.report.detail.alreadyResolved.title|.description`.)

**EL/endpoints (sin cambios):** `report.status` (PENDING/RESOLVED/REJECTED), `report.product.status` (`UNDER_REVIEW`), start-review POST `/admin/reports/{id}/start-review` (hidden `productId`), resolve POST `/admin/reports/{id}/resolve` (resolveReportForm), ask POST `/admin/reports/{id}/ask` (askProviderForm).

## Verificación
- `mvn -q -pl webapp -am compile` + `mvn -q test` (services) verde.
- `/gp` / `/xss` mental: `<c:out>` en todo texto de usuario, `<c:url>`, `<spring:message>`, sin scriptlets, sin `!important`, sin HEX (tokens), dark-mode-ready.
- i18n sin keys huérfanas ni faltantes en los 3 locales.
