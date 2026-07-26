# Plan: Replicar producto

**Tipo:** Feature  
**Estado:** Implementado

## Context

Un provider quiere crear una nueva publicación idéntica a una ya existente (mismos campos de texto, imágenes, precios) para evitar re-ingresar todo desde cero.

## Approach

Reutiliza `EditProductForm` (tiene `existingImageOrder`) + validación `EditGroup`. El service copia los bytes de las imágenes del producto fuente y llama a `createProduct`. La moneda es editable (a diferencia del edit).

## Archivos creados/modificados

| Archivo | Cambio |
|---------|--------|
| `webapp/.../auth/ProductAccessHandler.java` | Nuevo — bean `isOwner()` igual que `RentAccessHandler` |
| `service-contracts/.../services/ProductService.java` | + firma `replicateProduct(...)` |
| `services/.../services/ProductServiceImpl.java` | + `@PreAuthorize` + implementación; inyecta `ImageService` |
| `webapp/.../controller/BaseProductFormController.java` | Nuevo — clase base abstracta con `buildFormFromProduct` |
| `webapp/.../controller/EditProductController.java` | Extiende `BaseProductFormController`; elimina método duplicado |
| `webapp/.../controller/ReplicateProductController.java` | Nuevo — GET/POST `/products/{id}/replicate` |
| `webapp/WEB-INF/views/replicate/replicateProduct.jsp` | Nuevo — basado en `editProduct.jsp`, moneda editable |
| `webapp/WEB-INF/views/products/detail.jsp` | + botón Replicar en bloque `isOwner` |
| `i18n/messages*.properties` | + 10 claves por locale (ES, EN, FR) |

## Notas de diseño

- `@PreAuthorize("@productAccessHandler.isOwner(authentication, #sourceProductId.toString())")` en `ProductServiceImpl.replicateProduct` — mismo patrón que `RentServiceImpl`.
- `@EnableMethodSecurity` ya estaba activo en `WebAuthConfig` — sin cambios.
- El service obtiene el `providerId` del producto fuente (ownership ya verificado por `@PreAuthorize`) para pasarlo a `createProduct`.
- El controller GET sigue usando `getOwnedProduct` para obtener el producto completo y verificar ownership antes de mostrar el formulario.
