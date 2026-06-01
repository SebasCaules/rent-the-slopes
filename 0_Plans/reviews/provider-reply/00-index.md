# Provider Reply to Review — Índice maestro

> **Feature:** El dueño del producto puede responder la reseña que dejó un renter.
> **Entry point:** `/dashboard/my-products-rents?filter=finalizadas` → click en product-card → `/rents/{rentId}`.
> **Plan original:** [`../plan_review-provider-reply.md`](../plan_review-provider-reply.md)
> **Estado:** dividido en 4 sub-planes implementables.

---

## Sub-planes (orden de implementación)

| # | Archivo | Qué cubre | Pre-requisito |
|---|---------|-----------|---------------|
| 1 | [01-model-and-contracts.md](01-model-and-contracts.md) | `Review.java` (campos + método de dominio), nueva excepción `ReviewAlreadyRepliedException`, contratos `ReviewDao` y `ReviewService` | — |
| 2 | [02-persistence.md](02-persistence.md) | Migración V38, `schema.sql` HSQLDB, `ReviewJpaDao.addReply`, populator, 3 tests de persistencia | Plan 01 completo |
| 3 | [03-service.md](03-service.md) | `ReviewServiceImpl.replyToReview`, 3 tests Mockito | Plan 01 completo |
| 4 | [04-controller-form-view.md](04-controller-form-view.md) | `ReviewReplyForm`, cambios en `RentRequestController`, `GlobalExceptionHandler`, `manage.jsp`, i18n, CSS | Planes 02 + 03 completos |

---

## Decisiones de diseño clave

| Decisión | Elección |
|---|---|
| Schema | 2 columnas nuevas en `reviews` (`reply`, `reply_created_at`), **no** tabla aparte |
| Cardinalidad | Una sola respuesta por reseña. **En la UI: el form no aparece si ya hay reply** (el `<c:choose>` muestra la respuesta o el form, nunca los dos). El 409 es defensa de servidor para un POST directo que bypasea la UI — el usuario normal nunca llega a verlo. |
| Ownership | `@PreAuthorize("@rentAccessHandler.canAccessAsProvider(...)")` en el controller |
| Vista | Sin vista nueva — form inline en `rent/manage.jsp` (ya es el destino del click) |
| Edición | Fuera de scope v1 |
| Email al renter | **No se implementa** |

## Invariantes de negocio

- Solo se puede responder si la reseña **existe** para ese rentId (si no → 404).
- Solo se puede responder **una vez**. La UI lo garantiza ocultando el form cuando `reviewView.reply` no está vacío. El service lanza `ReviewAlreadyRepliedException` (→ 409) solo si alguien hace un POST directo ignorando la UI.
- Texto obligatorio, ≤ 500 chars.
- El service **no** re-chequea ownership; lo garantiza `@PreAuthorize`.

## Orden recomendado

```
Plan 01 → Plan 02 → Plan 03 → Plan 04
```

Los planes 02 y 03 son independientes entre sí (ambos dependen de 01) y se pueden hacer en paralelo si hay dos personas. El Plan 04 necesita que el service (`replyToReview`) ya compile.
