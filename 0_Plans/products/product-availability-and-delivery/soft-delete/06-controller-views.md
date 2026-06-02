# 06 — Controllers / Vistas (verificación)

> **Pre-requisito:** sub-planes 04 (+05).
> Contexto: [`00-index.md`](00-index.md).

Cambios mínimos: el read-path ya consume `product.getDeliverySpots()`, que tras la hidratación del servicio (sub-plan 04) devuelve **solo activos**.

## Checklist

- **Prefill edición** — `BaseProductFormController:47-51` mapea `product.getDeliverySpots()` → descripciones. Verificar que el `Product` que llega esté **hidratado** por el servicio (solo activos) → el form de edición precarga solo spots activos. Sin cambios de código si la hidratación se hizo en `getProductDetail`/`getProductById`.
- **Detalle** — `ProductController:94` (`mav.addObject("deliverySpots", product.getDeliverySpots())`) y `detail.jsp:358-369` ya iteran `spot.description`. Verificar que el producto del detalle esté hidratado. Sin cambios de markup.
- **Error del validador** — ya existe `<form:errors path="deliverySpots">` en `product-details-fields.tag:261`; confirmar que renderiza el mensaje `product.deliverySpots.duplicate`.

## Verificación manual

1. Publicar un producto con spots A, B.
2. Editar: quitar B, agregar C → detalle muestra A, C (B queda `active=false` en BD).
3. Editar: volver a agregar B → reaparece como **fila nueva** `active=true` (la vieja B sigue `active=false`); el detalle muestra A, C, B sin duplicados activos.
4. Intentar dos spots iguales en el form → error inline (validador).
4. Intentar dos spots iguales → error inline.
