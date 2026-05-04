# ProductServiceImplTest

Este documento explica qué cubre cada test de `ProductServiceImplTest`.

La clase testea `ProductServiceImpl` como unidad: todas sus dependencias (`ProductDao`, `PriceService` y `ProductImageService`) están mockeadas con Mockito. No hay acceso a base de datos ni dependencia entre tests.

## getProductById

### testGetProductByIdWhenExists

Verifica el caso exitoso de búsqueda por id. El DAO devuelve un producto base, y los servicios de precios e imágenes devuelven sus datos asociados. El test comprueba que el servicio retorna un producto ensamblado con el id, precios e imágenes esperados.

### testGetProductByIdWhenNotExists

Verifica el caso de producto inexistente. El DAO devuelve `Optional.empty()`, y el servicio debe lanzar `ResourceNotFoundException`.

## getOwnedProduct

### testGetOwnedProductWhenOwner

Verifica que un usuario dueño pueda obtener su producto. El producto mockeado tiene como `providerId` el mismo usuario que se pasa al método. El test comprueba que el producto retornado pertenece a ese proveedor.

### testGetOwnedProductWhenNotOwner

Verifica el control de ownership. El producto existe, pero su `providerId` no coincide con el usuario que intenta acceder. El servicio debe lanzar `ForbiddenException`.

## getProductsByProvider

### testGetProductsByProviderWhenHasProducts

Verifica el caso exitoso de listar publicaciones de un proveedor con contenido. El DAO devuelve una página con productos parciales y el servicio de imágenes devuelve las imágenes por id. El test comprueba que la página conserva su metadata y que el producto queda ensamblado con sus imágenes.

### testGetProductsByProviderWhenNoProducts

Verifica el caso de página vacía. El DAO devuelve una página sin contenido. El servicio debe retornar esa página vacía sin intentar ensamblar imágenes.

### testGetProductsByProviderWhenPageNumberInvalid

Verifica la normalización del número de página. Si se pide página `0`, el servicio debe consultar y retornar la página `1`.

## createProduct

### testCreateProductWhenValid

Verifica la creación básica exitosa. El DAO crea el producto base, el servicio crea el precio default y se agregan imágenes. El test comprueba que se retorna el producto creado y que las imágenes recibidas fueron enviadas al servicio de imágenes.

### testCreateProductWhenHasSpecialPrices

Verifica que la creación contemple precios especiales. Además del precio default, se pasa un `SpecialPriceDto`. El test comprueba que el producto retornado queda con ambos precios.

## updateProduct

### testUpdateProductWhenPriceUnchanged

Verifica la edición cuando el precio default no cambia. El precio efectivo actual y el precio enviado son iguales. El test comprueba que el producto retornado mantiene ese precio.

### testUpdateProductWhenPriceChanges

Verifica la edición cuando cambia el precio default. El precio actual es distinto del enviado, por lo que se espera que el producto retornado tenga el nuevo precio.

### testUpdateProductWhenSubmittedSpecialPriceIsNew

Verifica la edición cuando se agrega un precio especial nuevo. No hay especiales activos previos y se envía uno nuevo. El test comprueba que el producto retornado incluye el default y el especial.

### testUpdateProductWhenSpecialPriceIsRemoved

Verifica la edición cuando se elimina un precio especial activo. El servicio debe neutralizarlo creando una fila con el monto default para el mismo rango. El test comprueba que el producto retornado contiene ese precio neutralizador.

### testUpdateProductWhenPriceChangesAndTombstoneExists

Verifica el caso donde cambia el precio default y ya existía un tombstone de precio especial eliminado. El servicio debe recrear el tombstone usando el nuevo precio default. El test comprueba que el producto retornado contiene el tombstone actualizado.

### testUpdateProductWhenImagesChange

Verifica que la edición sincronice imágenes. Se pasa un orden de imágenes existentes y una lista de imágenes nuevas. El test comprueba que esos mismos datos fueron enviados a `ProductImageService.syncImages`.

### testUpdateProductWhenNotOwner

Verifica que un usuario que no es dueño no pueda editar el producto. El servicio debe lanzar `ForbiddenException`.

## updateStatus

### testUpdateStatusWhenOwner

Verifica que el dueño pueda cambiar el estado de una publicación. El producto pertenece al usuario y el test comprueba que el estado enviado al DAO es `PAUSED`.

### testUpdateStatusWhenNotOwner

Verifica que un usuario que no es dueño no pueda cambiar el estado. El servicio debe lanzar `ForbiddenException`.

## validateSizeForCategory

### testValidateSizeForCategoryWhenClothingAndSizeValid

Verifica que una categoría de ropa acepte un talle de ropa válido. `Category.JACKET` con `Size.M` no debe lanzar excepción.

### testValidateSizeForCategoryWhenClothingAndSizeNull

Verifica que una categoría de ropa requiera talle. `Category.JACKET` con `size = null` debe lanzar `InvalidSizeForCategoryException`.

### testValidateSizeForCategoryWhenClothingAndFootwearSize

Verifica que una categoría de ropa no acepte un talle de calzado. `Category.JACKET` con `Size.EU_42` debe lanzar `InvalidSizeForCategoryException`.

### testValidateSizeForCategoryWhenFootwearAndSizeValid

Verifica que una categoría de calzado acepte un talle de calzado válido. `Category.SKI_BOOTS` con `Size.EU_42` no debe lanzar excepción.

### testValidateSizeForCategoryWhenAccessoriesAndSizeNull

Verifica que una categoría de accesorios acepte `size = null`. `Category.GOGGLES` sin talle no debe lanzar excepción.

### testValidateSizeForCategoryWhenAccessoriesAndSizeNotNull

Verifica que una categoría de accesorios no acepte talle. `Category.GOGGLES` con `Size.M` debe lanzar `InvalidSizeForCategoryException`.

### testValidateSizeForCategoryWhenEquipmentAndSizeNull

Verifica que una categoría de equipamiento acepte `size = null`. `Category.SKIS` sin talle no debe lanzar excepción.

## searchCatalog

### testSearchCatalogWhenHasProducts

Verifica la búsqueda de catálogo con resultados. El DAO devuelve una página con productos parciales y el servicio de imágenes devuelve las imágenes. El test comprueba que el resultado contiene el producto ensamblado.

### testSearchCatalogWhenNoProducts

Verifica la búsqueda de catálogo sin resultados. El servicio debe retornar una página vacía conservando el total en `0`.

### testSearchCatalogWhenInputNeedsNormalization

Verifica la normalización de criterios de búsqueda. Si el query contiene solo espacios, debe convertirse en `null`; si la página es inválida (`0`), debe normalizarse a `1`.

### testSearchCatalogWhenFiltersProvided

Verifica que los filtros del catálogo se preserven al consultar al DAO. El test pasa filtros de ubicación, categoría/talle, género, condición, moneda, orden y dirección. El servicio debe reenviar esos filtros y normalizar el query quitando espacios.
