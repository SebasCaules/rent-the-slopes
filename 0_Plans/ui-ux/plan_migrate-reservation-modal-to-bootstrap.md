# Plan — Migrar el modal de reserva (legacy) a Bootstrap `.modal` (cierra H-44 / C-03)

**Tipo:** Refactor (UI/CSS-JS)
**Origen:** `audits/ad-hoc/css-end-to-end-audit.md` C-03 = `audits/2daEntrega/CONSOLIDADO_ABIERTOS.md` H-44.
**Severidad:** 🟡 deuda de diseño (no cátedra-graded), pero arregla accesibilidad real.

## Problema

Coexisten **dos sistemas de modal**:

| Sistema | Markup | z-index | Tags |
|---|---|---|---|
| Legacy casero | `.modal-overlay` + `.modal-box` + JS propio (`openModal`/`closeModal`) | 1050 | **solo `modal.tag`** (reserva) |
| Bootstrap 5.3 | `.modal.fade` + `.modal-dialog` + `data-bs-*` | 1055 | confirm / feedback / share / admin-reports-list |

El legacy (único rezagado) tiene 4 defectos vs Bootstrap: (1) mismo z-index (1050) que el `.modal-backdrop` de Bootstrap → apilado indeterminista; (2) **no** bloquea scroll del body; (3) **no** tiene focus-trap; (4) **no** cierra con `Escape`.

## Objetivo

Migrar `modal.tag` (modal de reserva) a la API de Bootstrap, conservando intacta toda su lógica de negocio (fetch del quote, sync con el calendario de la página, validación client-side, summary de precio, selección de pickup spot). Sin tocar Java ni contratos.

## Restricciones / decisiones

- **`openModal()` se mantiene como API pública** (lo invocan `detail.jsp:339` botón y `:547` re-open en bind error). Se reimplementa por dentro con `bootstrap.Modal.getOrCreateInstance(el).show()`. Así `detail.jsp` queda **sin cambios**.
- La lógica que hoy vive dentro de `openModal()` (sync de fechas página→modal, refresh del summary, ocultar error) se mueve a un listener **`show.bs.modal`**, para que corra sin importar cómo se abra el modal.
- `closeModal()` se elimina; los botones Cancelar / X usan `data-bs-dismiss="modal"`.
- Focus-trap, scroll-lock, Escape y restauración de foco → los da Bootstrap gratis. Se borra el manejo manual de `modalTriggerButton`.
- i18n: reutilizar `confirm.close` (ya existe es/en/fr) para el aria-label de la X. **No** se agregan claves nuevas.
- Bootstrap JS ya carga global (`head.jsp:49`, bundle con Popper).

## Pasos

### 1. `webapp/src/main/webapp/WEB-INF/tags/modal.tag` — markup
- Shell: `<div class="modal fade" id="reservationModal" tabindex="-1" aria-labelledby="reservationModalLabel" aria-hidden="true" data-quote-url=... data-currency-symbol=...>` → `<div class="modal-dialog modal-dialog-centered modal-dialog-scrollable">` → `<div class="modal-content">`.
- Header: `.modal-header` con `<h5 class="modal-title" id="reservationModalLabel">` + `<button class="btn-close" data-bs-dismiss="modal" aria-label="${closeLabel}">`. Borra el `<hr class="modal-box__divider">` (el borde del header lo reemplaza).
- El `<form:form>` envuelve `.modal-body` (subtítulo + calendario + pickup spots + summary) **y** `.modal-footer` (Cancelar `data-bs-dismiss` + submit `#rent-confirm-btn`). Ambos son descendientes válidos de `.modal-content`.
- `.modal-box__field` → utilidad `mb-3`. Subtítulo y link → `reservation-modal__subtitle` / `reservation-modal__product-link` (bloque nuevo chico en CSS).

### 2. `modal.tag` — JS
- `openModal()` → `bootstrap.Modal.getOrCreateInstance(modalEl).show();`
- Borrar `closeModal()` y `modalTriggerButton`.
- Nuevo `modalEl.addEventListener('show.bs.modal', …)` con el sync calendario página→modal + `updateModalPriceSummary` + ocultar `#modal-dates-error`.
- Conservar tal cual: `updateModalPriceSummary`, `validateModalForm`, `showModalFieldError`/`clearModalFieldError`, el override de `updateFieldValues`, el wiring de errores y el submit con spinner.

### 3. `webapp/src/main/webapp/css/modals.css`
- Borrar el bloque legacy `.modal-overlay`, `.modal-box`, `.modal-box__*` (base **y** capa dark-mode/theming) y la regla `#reservationModal { overflow-y:auto; align-items:flex-start; padding-block:2rem; }` (el centrado/scroll lo da `modal-dialog-centered` + `modal-dialog-scrollable`).
- Agregar bloque chico `reservation-modal__subtitle` / `reservation-modal__product-link` (token-based, dark-mode safe) que reemplaza a `modal-box__subtitle`/`modal-box__product-link`.
- Conservar todo lo demás (feedback, share, pickup-spot, publish-field-in-modal, animaciones de entrada).

### 4. `detail.jsp`
- Sin cambios (gracias a mantener `openModal()`). Verificar que `:339` y `:547` siguen llamando `openModal()`.

## Verificación

`mvn -q -pl webapp compile` (sanity), arranque Jetty y prueba manual (ver checklist en la respuesta): abrir/cerrar por botón, X, Escape, click backdrop; scroll-lock; focus-trap; re-open en error de validación; quote/summary; pickup spots; dark mode; mobile.

## Rollback

Revert de los 2 archivos (`modal.tag`, `modals.css`). `detail.jsp` no cambió.
