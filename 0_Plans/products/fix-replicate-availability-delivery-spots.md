# fix — Replicar publicación pierde availability override + delivery spots

> **Tipo:** Bug Fix
> **Síntoma:** al replicar una publicación desde *my-listings*, el horario de disponibilidad (override
> por producto) y los pickup locations (delivery spots) no quedan en la réplica.
> **Estado:** plan, sin implementar.

## Causa raíz

El **prefill** del replicate funciona (`BaseProductFormController.buildFormFromProduct` copia
`availabilityFrom/To` + delivery spots al form, y la vista los renderiza). El bug está en el **submit**:

1. `ReplicateProductController.submitReplicate` (`:51-66`) llama a `productService.replicateProduct(...)`
   **sin** pasar `form.getAvailabilityFrom()`, `form.getAvailabilityTo()` ni `form.getDeliverySpots()`.
2. El contrato `ProductService.replicateProduct` no acepta esos parámetros.
3. `ProductServiceImpl.replicateProduct` (`:769-774`) **descarta** explícitamente esos datos y crea la
   réplica con `createProduct(..., null, null, Collections.emptyList())` (con un comentario "out of scope").

Resultado: la réplica nace sin override de horario (cae al default del perfil) y sin delivery spots.

## Decisión de diseño

La réplica debe copiar lo que el **form** trae (valores pre-cargados del fuente, editables por el usuario
antes de confirmar) — igual que `updateProduct`/`createProduct`. No se copia "del producto fuente directo"
porque el replicate es un formulario editable. La validación ya está cubierta: `EditProductForm` hereda
`@ValidAvailabilityRange` y `@UniqueDeliverySpots` (grupos `Default`, y `EditGroup extends Default`), así que
el submit ya valida horario y duplicados.

## Cambios (3 archivos)

### 1. Contrato `service-contracts/.../ProductService.java`

Extender la firma de `replicateProduct` con los 3 parámetros nuevos (mismo orden que `createProduct`):

```java
Product replicateProduct(Long sourceProductId,
                         String title, String description,
                         Long locationId, Condition condition, Size size,
                         String brand, Gender gender, Category category,
                         List<Long> sourceImageIds, List<byte[]> newImageBytes,
                         BigDecimal price, Currency currency,
                         List<SpecialPriceDto> specialPrices,
                         LocalTime availabilityFrom, LocalTime availabilityTo,
                         List<String> deliverySpots);
```

`LocalTime` y `List` ya están importados en el contrato (los usa `createProduct`).

### 2. Impl `services/.../ProductServiceImpl.java` (`replicateProduct`)

- Agregar los 3 parámetros a la firma.
- Reemplazar el `null, null, Collections.emptyList()` por los valores recibidos:

```java
final Product newProduct = createProduct(
        providerId, title, description, locationId, condition,
        size, brand, gender, category, allImageBytes, price, currency, specialPrices,
        availabilityFrom, availabilityTo,
        deliverySpots != null ? deliverySpots : Collections.emptyList());
```

- Borrar/actualizar el comentario "starts with no availability override and no delivery spots …
  out of scope here" (ya no aplica).
- El log queda igual (sin PII).

> Como `replicateProduct` delega en `createProduct`, el override de horario se persiste en el shell y los
> delivery spots se reconcilian vía `deliverySpotService.syncDeliverySpots` automáticamente — no hay lógica
> nueva de persistencia.

### 3. Controller `webapp/.../ReplicateProductController.java` (`submitReplicate`)

Pasar los valores del form a la llamada (null-safe en spots, como `EditProductController`):

```java
final Product newProduct = productService.replicateProduct(
        id,
        form.getTitle().trim(),
        form.getDescription().trim(),
        form.getLocationId(),
        form.getCondition(),
        form.getSize(),
        form.getBrand() == null ? "" : form.getBrand().trim(),
        form.getGender(),
        form.getCategory(),
        form.getExistingImageOrder(),
        form.getImageBytes(),
        form.getPrice(),
        form.getCurrency(),
        form.getSpecialPriceDtos(),
        form.getAvailabilityFrom(),
        form.getAvailabilityTo(),
        form.getDeliverySpots() != null ? form.getDeliverySpots() : java.util.Collections.emptyList()
);
```

## Tests

No hay tests de `replicateProduct` hoy (solo lo llama el controller), así que cambiar la firma no rompe
compilación de tests. Como el método es orquestación sobre `createProduct` (ya testeado) y no agrega ramas
de negocio, `docs/testing.md` no exige test nuevo. Opcional: un test de servicio que verifique que la réplica
devuelta conserva `availabilityFrom/To` y los delivery spots activos (assert por retorno, con los mocks de
`createProduct`/hidratación ya presentes en `ProductServiceImplTest`).

## Verificación

```bash
mvn clean test     # build verde
```

Manual: replicar un producto que tenga horario override + 2 pickup spots → la réplica abre con esos valores
en el form, se confirma, y el detalle del producto nuevo muestra el mismo horario y los mismos pickup spots.

## Checklist anti-patterns

- [x] Valores del form → servicio (no se instancia dominio en el controller).
- [x] Sin lógica de negocio nueva en el controller (solo orquesta).
- [x] Reusa `createProduct` (single source of truth de la creación + reconcile de spots).
- [x] Validación ya cubierta por los constraints heredados en `EditProductForm`.
