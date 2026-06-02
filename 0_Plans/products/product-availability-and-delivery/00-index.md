# Product Availability Override + Delivery Spots — Índice maestro

> **Feature:** (1) Disponibilidad horaria opcional **por publicación** (override del default del perfil) y (2) **puntos de entrega** en texto libre por producto, mostrados como info al renter.
> **Plan original:** [`../plan_product-availability-and-delivery.md`](../plan_product-availability-and-delivery.md)
> **Estado:** dividido en 5 sub-planes implementables.

---

## Sub-planes (orden de implementación)

| # | Archivo | Qué cubre | Pre-requisito |
|---|---------|-----------|---------------|
| 1 | [01-schema.md](01-schema.md) | Migración Flyway V41 (2 columnas en `products` + tabla `product_delivery_spots`), paridad `schema.sql` HSQLDB, fixtures en `populator.sql` | — |
| 2 | [02-model.md](02-model.md) | `Product.java` (+2 campos + `@OneToMany` + métodos de dominio), nueva entidad `ProductDeliverySpot.java` | Plan 01 completo |
| 3 | [03-service.md](03-service.md) | `ProductService.resolveEffectiveAvailability`, firmas `createProduct`/`updateProduct` actualizadas, `ProductServiceImpl`, `RentServiceImpl.toManageView` | Plan 02 completo |
| 4 | [04-forms-validation.md](04-forms-validation.md) | `PublishProductForm` + `EditProductForm` (+3 campos), validador cross-field `@ValidAvailabilityRange`, i18n | Plan 03 completo |
| 5 | [05-controller-views.md](05-controller-views.md) | Controller wiring (publish/edit/detail), `publish.jsp`/`editProduct.jsp` (campos + JS de spots dinámicos), `detail.jsp` (mostrar availability efectiva + spots), CSS | Plan 04 completo |

---

## Decisiones de diseño clave

| Decisión | Elección |
|---|---|
| Availability override | 2 columnas nullable en `products` (`availability_from`/`availability_to`). `null` = heredar del perfil |
| Resolución del fallback | Lógica de negocio → `ProductService.resolveEffectiveAvailability`. Nunca en el modelo getter, el JSP ni el controller |
| Delivery spots | Tabla `product_delivery_spots` + `@OneToMany orphanRemoval`. Editar = reemplazar lista completa |
| Spots: opcional / max | 0 spots válido, máximo 8, ≤200 chars c/u. Solo informativos |
| Profile availability | Sigue siendo **obligatoria** para publicar (publish gate sin cambios). Garantiza que siempre hay un fallback |
| Productos existentes | Availability: columnas `null` → heredan del perfil. Spots: ninguno |
| Ciudad (`Location`) | **Sin cambios** — una sola ciudad por producto, independiente de los spots |

## Invariantes de negocio

- Si el producto tiene `availability_from` Y `availability_to` → esos valores. Si no → los del perfil. Si ninguno → sin restricción horaria mostrada.
- El override es **válido solo si ambos tiempos están seteados o ambos null** (cross-field: XOR es inválido).
- Delivery spots: 0 a 8, cada uno no-blank y ≤200 chars. No afectan calendario ni bloques.
- El perfil sigue requiriendo availability como prerequisito de publicación.

## Orden recomendado

```
Plan 01 → Plan 02 → Plan 03 → Plan 04 → Plan 05
```

Lineal: cada plan depende del anterior (el modelo necesita el schema, el service necesita el modelo, el form necesita el contrato del service, las vistas necesitan el form y el controller wiring).
