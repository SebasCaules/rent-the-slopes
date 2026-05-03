# Catálogo de Planes — `0_Plans/`

> Organizado por **tópico** → **tipo de plan**.  
> Última actualización: 2026-05-03

---

## `auth/` — Autenticación

| Archivo | Tipo | Descripción |
|---|---|---|
| [plan_auth-recovery-verification.md](auth/plan_auth-recovery-verification.md) | Feature | Forgot Password + verificación de email al registrarse |
| [fix-auth-flow.md](auth/fix-auth-flow.md) | Bug Fix | Reparar flujo de auth post-entrega (alineación con devolución TP1) |

---

## `prices/` — Precios

| Archivo | Tipo | Descripción |
|---|---|---|
| [fluctuating-prices.md](prices/fluctuating-prices.md) | Feature | Precio default + especiales por rango de fechas; total calculado al crear la reserva |
| [plan_replace-is-special-with-nullable-price-to.md](prices/plan_replace-is-special-with-nullable-price-to.md) | Refactor | Eliminar `is_special` y centinela `9999-12-31`; reemplazar por `price_to` nullable |
| [fix-fluctuating-prices-is-special.md](prices/fix-fluctuating-prices-is-special.md) | Bug Fix | `is_special` no funcionaba dentro de una transacción (misma `inserted_at` para todas las filas) |
| [fix-fluctuating-prices-bugs.md](prices/fix-fluctuating-prices-bugs.md) | Bug Fix | Dos bugs post-implementación de fluctuating prices |

---

## `products/` — Productos e Imágenes

| Archivo | Tipo | Descripción |
|---|---|---|
| [publication.md](products/publication.md) | Refactor | Introducir `PublicationDao` y consolidar `Publication` como modelo central |
| [publication_fixes.md](products/publication_fixes.md) | Refactor | Renombrar `Publication` → `Product` en todas las capas |
| [plan_edit-product-images.md](products/plan_edit-product-images.md) | Feature | Edición de imágenes: reordenar, eliminar y agregar de forma atómica |
| [plan_async-image-management.md](products/plan_async-image-management.md) | Feature | Gestión asíncrona de imágenes en el formulario de edición |
| [plan_image-access-control.md](products/plan_image-access-control.md) | Feature | Control de acceso a imágenes con flag `protected` + tabla `image_access` |
| [plan_catalog-per-category-sizes.md](products/plan_catalog-per-category-sizes.md) | Feature | Filtros de talle por categoría en el catálogo (en lugar de un `size` global) |
| [plan_auto-deselect-sizes-on-category-deselect.md](products/plan_auto-deselect-sizes-on-category-deselect.md) | Bug Fix | Auto-deseleccionar talles al quitar categoría para evitar HTTP 400 |

---

## `rents/` — Reservas

| Archivo | Tipo | Descripción |
|---|---|---|
| [plan_rents-dashboard-tabs.md](rents/plan_rents-dashboard-tabs.md) | Feature | Dashboard con tabs accionables y sub-tabs en "Rechazadas" |
| [plan_rent-reminder-cron.md](rents/plan_rent-reminder-cron.md) | Feature | Cron job: mail recordatorio 24hs antes del inicio de la reserva |
| [plan_rents-dashboard-refactor.md](rents/plan_rents-dashboard-refactor.md) | Refactor | Refactor de filtros y layout del dashboard (renter y provider) |

---

## `reviews/` — Reseñas

| Archivo | Tipo | Descripción |
|---|---|---|
| [plan_product-reviews.md](reviews/plan_product-reviews.md) | Feature | Vista de reseñas de producto (lectura — US1) |
| [plan_review-submission.md](reviews/plan_review-submission.md) | Feature | Envío de reseña por el renter al completar una reserva (escritura — US2) |

---

## `users/` — Usuarios

| Archivo | Tipo | Descripción |
|---|---|---|
| [plan_favourites.md](users/plan_favourites.md) | Feature | Favoritos: guardar publicaciones, vista `/favorites`, indicador en catálogo |
| [plan_availability-time-range.md](users/plan_availability-time-range.md) | Feature | Convertir `availabilityTime` a rango `from/to` con validación cross-field |
| [plan_pagination-user-views.md](users/plan_pagination-user-views.md) | Feature | Paginación server-side para `my-listings`, `favorites`, `my-rents`, `my-products-rents` |

---

## `ui-ux/` — UI / UX

| Archivo | Tipo | Descripción |
|---|---|---|
| [plan_ui-ux-overhaul.md](ui-ux/plan_ui-ux-overhaul.md) | Feature | Revisión integral de UI/UX para Sprint 2 |
| [plan_dark-mode.md](ui-ux/plan_dark-mode.md) | Feature | Modo claro/oscuro con toggle en navbar |
| [plan_implement-currency.md](ui-ux/plan_implement-currency.md) | Prompt | Display de moneda con símbolo ISO fusionado (AR$, US$, €) |

---

## `audits/` — Auditorías y Prompts

| Archivo | Tipo | Descripción |
|---|---|---|
| [audit_commit_617aa238.md](audits/audit_commit_617aa238.md) | Auditoría | Revisión exhaustiva del commit "Change Publication to Product" |
| [prompt_logging-audit.md](audits/prompt_logging-audit.md) | Prompt | Auditoría completa de logging en el repo |

### `audits/1eraEntrega/` — Hallazgos de la 1era Entrega

#### V1 — Dictamen forense original (Claudio)

| Subcarpeta | Contenido |
|---|---|
| `critica/` | 6 hallazgos críticos: IDOR, Open Redirect, ForbiddenException, CSRF, Mockito.verify, scriptlets |
| `alta/` | 9 hallazgos de severidad alta: lógica en controllers, XSS en JS, @Transactional faltante, N+1, tests off |
| `media-baja/` | 19 hallazgos medios/bajos: readOnly, enums hardcoded, ownership pattern, i18n, performance, naming |
| `meta/` | Resumen de fixes, dictamen completo (rev. 3 + V2), análisis de warnings del build |

#### V2 — Re-auditoría independiente (Overseer)

| Archivo | Descripción |
|---|---|
| [CHANGELOG.md](audits/1eraEntrega/V2/CHANGELOG.md) | Fixes aplicados post-corrección |
| [TODO_1eraEntrega.md](audits/1eraEntrega/V2/TODO_1eraEntrega.md) | Re-auditoría fresca e independiente |
