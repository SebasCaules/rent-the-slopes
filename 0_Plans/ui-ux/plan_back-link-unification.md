# Plan — Unificación de back-navigation ("Volver a…")

> Origen: audit `design_back-link-consistency_20260531.md`. Cuatro patrones visuales
> coexistentes para "volver a…" → unificar sobre el canónico `<paw:back-link>` y
> documentar las variantes legítimas restantes.

## Contexto

El proyecto ya tiene el componente canónico resuelto:
- `<paw:back-link>` (`tags/back-link.tag`) → `btn btn-custom btn-outline-custom btn-sm-custom back-link` + `bi-arrow-left`.
- Se consume siempre vía `<paw:page-header backHref backText>` (`tags/page-header.tag:41-43`).
- 7 pantallas ya migradas; el rollout quedó incompleto.

## Variantes divergentes detectadas

| # | Patrón | Archivos | Acción |
|---|---|---|---|
| A | `<paw:button primary lg>` sin ícono (dead-end CTA) | `error/{400,403,404,413,500}.jsp` | Mantener; **agregar `iconClass="bi-house"`** |
| A' | `<paw:button primary w-100>` sin ícono (auth invalid) | `auth/{reset-password-invalid,verify-email-invalid}.jsp` | Mantener; **agregar `iconClass="bi-arrow-left"`** |
| B | `<paw:button outline lg>` + `history.back()` (cancel form 2-acciones) | `location/requestLocation.jsp` | href explícito + fallback + ícono |
| C | `<a class="review-card-form__back">` ad-hoc (HEX hardcoded) | `rent/review.jsp` + `reviews.css` | **Migrar a `<paw:back-link>`**, borrar CSS huérfano |
| D | empty-state CTA copy "Volver al listado" | `admin/users.jsp` | No tocar (es CTA de empty-state, no back-link) |

## Pasos

1. **P1 — review.jsp (huérfano).** Reemplazar el `<a class="review-card-form__back">` por `<paw:back-link>`. Borrar reglas CSS `.review-card-form__back` en `reviews.css` (3 bloques: ~608-626, ~826-833, combinada en ~1165-1169). Viola `design-system.md` (HEX literal `#475569`, magic radius `999px`).
2. **P2 — error pages + auth invalid.** Agregar `iconClass` al `<paw:button>` (ya soportado por `button.tag:14,71-73`). `bi-house` para los 5 errores (van a `/`), `bi-arrow-left` para los 2 auth (van a `/login`).
3. **P3 — requestLocation cancel.** Reemplazar `onclick="history.back(); return false;"` por href explícito con fallback. *(reservado como contribución del equipo)*
4. **P4 — docs.** Sección "Back navigation" en `docs/design-system.md` con la matriz de variantes legítimas.

## Verificación

`mvn -q -pl webapp compile` no aplica a JSP runtime; verificación = revisión visual + grep de que no queden referencias a `.review-card-form__back`.
