# A-03 — Rent manage: mostrar el punto de retiro real; eliminar el `providerAvailability` muerto

**Severidad:** MEDIA · **Área:** consistencia / regresión funcional / dead code

## 1. Análisis de la falla
`RentServiceImpl.buildRentManageView` hardcodea `final String providerAvailability = null;` (comentario *"wired in Etapa 06; for now no aggregate availability string is shown"*). El `rent-action-panel.tag`, ante `${empty providerAvailability}`, renderiza *"El proveedor no configuró horario ni dirección de entrega. Coordinalo por email."* — **aunque el producto ofrezca spots con horario**. Los pickup spots **no se muestran en ningún lado del flujo de reserva**: solo viven en el detalle del producto. Además `providerAvailability` es dead code end-to-end (DTO + 5 call-sites en `manage.jsp` + rama JSP "should not be reached" + key i18n huérfana).

## 2. Código actual
`services/.../RentServiceImpl.java:624-626` (`providerAvailability = null`).
`WEB-INF/tags/rent-action-panel.tag:590-614` (fallback engañoso).
`RentManageView` (campo `providerAvailability` + getter), `manage.jsp:441,478,530,659,765`, key `manage.status.payment_accepted.availability`.

## 3. Objetivo
Que el manage de la reserva muestre los **pickup spots ofrecidos** (descripción + horario) del producto — el dato ya está cargado en `hydratedProduct.getPickupSpots()`. Eliminar el campo muerto y el mensaje engañoso.

## 4. Pasos
- **Opción recomendada:** pasar `hydratedProduct.getPickupSpots()` (lista ya hidratada en `buildRentManageView` vía `getProductById`) al `RentManageView` como `pickupSpots`, y renderizarlos en el panel del provider/renter (reusar el render de `product-details-fields.tag` o un tag chico). El horario se formatea en la vista (`LocalTime` → `HH:mm`), no en el modelo.
- Eliminar el campo `providerAvailability` del DTO + el getter + los 5 call-sites de `manage.jsp` + la rama `<c:otherwise>` "should not be reached" del tag + la key i18n huérfana.
- Si se prefiere mínimo: al menos **quitar el mensaje engañoso** "no configuró horario" cuando el producto sí tiene spots.

**Consideración de snapshot (ligado a A-02/V-04):** la reserva no congela el spot. Mostrar los spots **actuales** del producto es correcto para el MVP; un snapshot en `rents` sería la solución completa (fuera de alcance de este fix).

## 5. Verificación
- Smoke (`mvn jetty:run`): una reserva PAYMENT_ACCEPTED de un producto con spots muestra los spots con su horario, no el mensaje "coordinar por email".
- `grep -rn 'providerAvailability'` → 0 matches tras el fix.
- `mvn clean test` verde.

## 6. Riesgos / edge cases
- Producto con 0 spots (ver A-02): el panel muestra "sin punto de retiro" gracefully (`<c:if not empty>`), no el mensaje legacy.
- No tocar la lógica de transición de estados del rent.

## 7. Definición de hecho
El manage muestra los pickup spots reales; `providerAvailability` eliminado (0 grep); sin mensaje engañoso; tests verdes.
