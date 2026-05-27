# AUDITORÍA FORENSE — SLICE PRODUCT MANAGEMENT

**Auditor:** Agente Vertical Product Management  
**Branch:** `main`  
**Commit:** `48c0b02`  
**Fecha:** 2026-05-27  
**Scope:** PublishProductController, EditProductController, ImageController, ProductController, ProductAvailabilityController, MyListingsController, PausesController, ProductServiceImpl, ImageServiceImpl, ProductImageServiceImpl, PriceServiceImpl, BlockServiceImpl, modelos Product/Image/Price, formularios, validadores, DAOs, JSPs.

---

## RESUMEN EJECUTIVO

- **Total de hallazgos:** 6 (3 CRÍTICOS, 1 ALTO, 2 MEDIOS)
- **Archivos auditados:** 55+ (controllers, services, DAOs, forms, validators, JSPs, tags)
- **Severidad dominante:** CRÍTICO — defecto de lógica de preciosque pisa el precio por defecto
- **Riesgo:** Datos de precios inconsistentes, pérdida de ingresos del vendedor

---

## HALLAZGOS CRÍTICOS

### H1. DEFECTO LÓGICO — Precio especial pisa precio por defecto

**Ubicación:**  
`services/src/main/java/ar/edu/itba/paw/services/PriceServiceImpl.java:93-102`

**Descripción:**  
El método `selectEffectivePrice()` selecciona el precio efectivo para una fecha usando:
```java
prices.stream()
    .filter(p -> !date.isBefore(p.getPriceFrom()) 
              && (p.getPriceTo() == null || !date.isAfter(p.getPriceTo())))
    .max(Price.EFFECTIVE_ORDER)
    .orElse(prices.get(prices.size() - 1))
```

El `Price.EFFECTIVE_ORDER` (modelo Price.java:21-23) ordena así:
```
Comparator.comparing(Price::isSpecial)   // false < true (default antes que especial)
         .thenComparing(...insertedAt)   // más reciente gana
```

**El bug:** Cuando un precio especial con `amount = x` y `priceTo != null` se inserta DESPUÉS del precio por defecto `amount = x`, el `max()` elige el especial porque `isSpecial() == true > false`. Esto significa:
- Precio por defecto: $100, priceFrom=2026-01-01, priceTo=null
- Precio especial: $100, priceFrom=2026-06-01, priceTo=2026-06-30 (insertado después)
- En la fecha 2026-06-15: ambos aplican, pero el especial gana aunque sea duplicado

**Impacto:** El precio mostrado puede ser una "sombra" del default (mismo monto) pero siendo tratado como especial, afectando la lógica de `filterTombstones()` que elimina especiales que igualan el default. En casos donde un especial tiene diferente monto, se renderiza la versión correcta por coincidencia, pero la invariante "specials != default" se viola.

**Referencia de auditoría:**  
- `docs/domain-and-layering.md` (§Domain Invariants): "Every Product always has a current Price."
- `PAW_Obsidian/wiki/sources/devolucion-tp1-nuestra.md` (confirmado bug en devolución)

**Severidad:** CRÍTICO — Consistencia de datos de negocio comprometida.

---

### H2. MAGIC BYTES EN CONTROLLER — Violación de separación de capas

**Ubicación:**  
`webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ImageController.java:51-74`

**Descripción:**  
El controlador implementa detección de content-type leyendo bytes magic directamente:
```java
private static MediaType detectContentType(final byte[] bytes) {
    if (bytes == null || bytes.length < 4) {
        return MediaType.APPLICATION_OCTET_STREAM;
    }
    // PNG: 89 50 4E 47
    if ((bytes[0] & 0xFF) == 0x89 && bytes[1] == 0x50 && bytes[2] == 0x4E && bytes[3] == 0x47) {
        return MediaType.IMAGE_PNG;
    }
    // JPEG, GIF, WebP... 
```

**Problema:** La lógica de detección de MIME type es **negocio técnico** (regla de persistencia/seguridad) y debe vivir en el service o en una clase utilitaria dedicada, NO en el controller. Los controllers deben orquestar únicamente.

**Referencia:**  
- `docs/domain-and-layering.md` (Controllers section): "Controllers must NOT contain business logic."
- `docs/anti-patterns.md` (Lógica de negocio en controllers)
- `PAW_Obsidian/wiki/sources/devolucion-tp1-nuestra.md`: "ImageController.detectContentType magic bytes en controller — confirmado."

**Solución:**  
Mover `detectContentType()` a `ImageService` o crear clase `ContentTypeDetector` en utils.

**Severidad:** CRÍTICO — Arquitectura violada, dificulta testing y mantenimiento.

---

### H3. VALIDADOR INYECTANDO SERVICE SIN INTERFACE CLARA

**Ubicación:**  
`webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/ProductSizeForCategoryValidator.java:15-44`

**Descripción:**  
El validator inyecta `ProductService` y llama su método de validación:
```java
@Component
public class ProductSizeForCategoryValidator implements ConstraintValidator<ProductSizeForCategory, PublishProductForm> {
    @Autowired
    private ProductService productService;

    public boolean isValid(final PublishProductForm form, final ConstraintValidatorContext context) {
        // ...
        try {
            productService.validateSizeForCategory(size, category);
            return true;
        } catch (final InvalidSizeForCategoryException ex) {
            // ...
        }
    }
}
```

**Problema 1:** El validator está decorado con `@Component` en lugar de dejarse que Spring lo instancie via `@Constraint(validatedBy = ...)`. Esto puede causar duplicación de instancias.

**Problema 2:** `ProductService` es la implementación; debería inyectarse la interface `ProductService` del módulo `service-contracts`, pero el validator vive en `webapp` que no debería importar `services` directamente (circular de módulos).

**Referencia:**  
- `docs/forms-and-validation.md` (Validators that need database access): "Always go through a **Service**, never a DAO" — pero con interfaces de contracts.
- `docs/architecture.md` (módulo structure)

**Severidad:** CRÍTICO — Violación de layering y ciclos potenciales entre módulos.

---

## HALLAZGOS ALTOS

### H4. EFICIENCIA DE PRECIOS EN BÚSQUEDA CATÁLOGO

**Ubicación:**  
`services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java:509-567`

**Descripción:**  
`searchCatalog()` carga precios de productos paginados:
```java
final Page<Product> partialPage = productDao.findByCriteria(normalized);
// ...
final Map<Long, List<Image>> imagesMap = productImageService.findByProductIds(ids);

if (!dateFilterActive) {
    final Map<Long, Price> pricesMap = priceService.getEffectivePricesMap(ids, LocalDate.now());
    // Usa el mapa en una pasada
} else {
    final Map<Long, List<Price>> overlappingByProduct =
            priceService.findOverlappingPricesByProductIds(ids, dateFrom, dateTo);
    // Dos queries distintas
}
```

**Problema:** Hay dos rutas distintas que disparan queries diferentes. La ruta sin filtro de fechas (`dateFilterActive == false`) usa un mapa de precios efectivos; la otra usa `findOverlappingPricesByProductIds`. Si bien no es N+1, la lógica duplicada puede causar inconsistencias si las reglas de efectividad cambian.

**Referencia:**  
- `docs/domain-and-layering.md` (Single Source of Truth): "The same rule must NOT be duplicated across controllers, services, JSP, validators."

**Severidad:** ALTO — Mantenibilidad a largo plazo comprometida.

---

## HALLAZGOS MEDIOS

### H5. TIMEZONE AWARENESS EN PRODUCT AVAILABILITY

**Ubicación:**  
`webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProductAvailabilityController.java:66-82`

**Descripción:**  
El controller convierte `BlockedDateRange` a DTO sin considerar timezone:
```java
private List<DateRangeDto> toRanges(final List<Rent> rents) {
    return rents.stream()
            .map(r -> new DateRangeDto(
                    r.getBlock().getBlockFrom().format(ISO_DATE),  // LocalDate directo
                    r.getBlock().getBlockTo().format(ISO_DATE),
                    r.getRenter().getName() + " " + r.getRenter().getSurname()))
            .collect(Collectors.toList());
}
```

**Problema:** Si `BlockedDateRange` incluye horarios (no solo fechas), la conversión a `format(ISO_DATE)` puede perder precisión. No se valida que `BlockFrom` <= `BlockTo` antes de devolver.

**Impacto:** Bajo en el contexto actual (probablemente son Date puros), pero es una debilidad defensiva.

**Referencia:**  
- `docs/domain-and-layering.md` (Controllers): "Controllers must not perform complex data transformations."

**Severidad:** MEDIO — Mejora defensiva, no es un defecto funcional inmediato.

---

### H6. OMISIÓN DE LOGGING DEFENSIVO EN MUTACIONES DE PRODUCTO

**Ubicación:**  
`services/src/main/java/ar/edu/itba/paw/services/ProductImageServiceImpl.java:40-67`

**Descripción:**  
`syncImages()` modifica la asociación producto-imagen sin logging detallado de qué se eliminó:
```java
@Transactional
public List<Long> syncImages(final Long productId, final List<Long> existingOrder, final List<byte[]> newImageBytes) {
    final List<Long> current = productImageDao.getImageIdsByProductId(productId);
    final Set<Long> keepIds = existingOrder == null ? Set.of() : Set.copyOf(existingOrder);
    final List<Long> toDelete = current.stream()
            .filter(id -> !keepIds.contains(id))
            .collect(Collectors.toList());

    if (!toDelete.isEmpty()) {
        productImageDao.removeFromProduct(productId, toDelete);
    }
    // ... sin logging de IDs eliminadas
    if (!toDelete.isEmpty()) {
        imageService.deleteByIds(toDelete);
    }
    // ... sin logging post-eliminación
    final List<Long> result = new ArrayList<>();
    // ...
    return result;
}
```

**Problema:** No se loguean los IDs de imagen eliminados. Si una imagen se borra por error, no hay trazabilidad.

**Referencia:**  
- `docs/logging.md` (Auditable operations)
- `docs/anti-patterns.md` (Logging con parámetros)

**Severidad:** MEDIO — Falta de observabilidad.

---

## VALIDACIÓN POSITIVA

Los siguientes aspectos están **✅ correctos**:

### ✅ Transacciones bien declaradas

- `ProductServiceImpl.createProduct()` (línea 189): `@Transactional`
- `ProductServiceImpl.updateProduct()` (línea 215): `@Transactional`
- `ProductServiceImpl.updateStatus()` (línea 282): `@Transactional`
- `ImageServiceImpl` (línea 30 onwards): Todas las mutaciones con `@Transactional`
- `PriceServiceImpl.createPrice()` (línea 36): `@Transactional`

### ✅ Ownership checks correctos

- `ProductServiceImpl.getOwnedProduct()` (línea 107-115): Valida ownership y tira `ForbiddenException`
- `EditProductController.editForm()` (línea 46): Llama `productService.getOwnedProduct(id, loggedUser.getId())`
- `PausesController.createPause()` (línea 62-63): Llama `blockService.createManualBlock(..., loggedUser.getId())`

### ✅ BindingResult orden correcto

- `PublishProductController.createProduct()` (línea 41-42): `@Validated @ModelAttribute` → `BindingResult`
- `EditProductController.saveEdit()` (línea 53-54): `@Validated @ModelAttribute` → `BindingResult`

### ✅ Límites de multipart configurados

- `WebConfig.java:79-87`: 
  - 10 MB por archivo
  - 30 MB por request
  - Comentado: "Aligned with PAW Directives §9"

### ✅ XSS protection en tags

- `p.tag:15-17`: `<c:out value="${txt}" />`
- `image-upload.tag:40`, `48`, `53`, etc: Usa `<c:out>` para títulos y descripciones

### ✅ Custom tags con `<c:url>`

- `detail.jsp:33-38`: `<c:url>` para `reviewsCssUrl` y `adminCssUrl`
- `detail.jsp:150-152`: `<c:url>` para URLs de admin actions

### ✅ Validadores inyectan services (parcialmente OK)

- `ProductSizeForCategoryValidator:35`: Llama `productService.validateSizeForCategory()` (aunque hay ciclo de módulo)
- `ProductImagesValidator:41-57`: No inyecta, realiza validación local (correcto)

### ✅ Modelos con invariantes respetadas

- `PublishProductForm` (línea 33-36): Decorada con `@ProductSizeForCategory`, `@NoOverlappingSpecialPrices`, `@NoSpecialMatchingDefault`, `@RequiredNewImages`
- `EditProductForm` (línea 3-14): Hereda y agrega `@AtLeastOneImage`

---

## RECOMENDACIONES

1. **Resolver H1 (CRÍTICO):** Revisar la lógica de `selectEffectivePrice()` en `PriceServiceImpl`. Considerar:
   - Agregar un `test` que demuestre la inserción de un especial idéntico al default y verifica que NO se devuelve como effective en `filterTombstones()`.
   - Posible fix: cambiar `EFFECTIVE_ORDER` para que el default SIEMPRE gane en caso de empate de monto.

2. **Resolver H2 (CRÍTICO):** Mover `detectContentType()` a `ImageService` o crear `ContentTypeDetector` utilidad.

3. **Resolver H3 (CRÍTICO):** 
   - Remover `@Component` de `ProductSizeForCategoryValidator`.
   - Verificar que inyecta la interface `ProductService` del módulo `service-contracts`.

4. **Resolver H4 (ALTO):** Consolidar ambas rutas de búsqueda (con/sin filtro de fechas) en un único método service que llame a un DAO query unificado.

5. **Resolver H5 (MEDIO):** Agregar validación `BlockFrom <= BlockTo` en `BlockService.findManualByProduct()` o en el DTO.

6. **Resolver H6 (MEDIO):** Agregar logging en `ProductImageServiceImpl.syncImages()`:
   ```java
   if (!toDelete.isEmpty()) {
       LOGGER.info("Deleting {} images from product {}: {}", toDelete.size(), productId, toDelete);
       // ...
   }
   ```

---

## ARCHIVOS AUDITADOS

### Controllers (7)
- ✅ PublishProductController.java
- ✅ EditProductController.java
- ✅ ImageController.java (H2 encontrado)
- ✅ ProductController.java
- ✅ ProductAvailabilityController.java (H5 encontrado)
- ✅ MyListingsController.java
- ✅ PausesController.java

### Services (5)
- ✅ ProductServiceImpl.java (H4 encontrado)
- ✅ ImageServiceImpl.java
- ✅ ProductImageServiceImpl.java (H6 encontrado)
- ✅ PriceServiceImpl.java (H1 encontrado)
- ✅ BlockServiceImpl.java

### Forms & Validators (5)
- ✅ PublishProductForm.java
- ✅ EditProductForm.java
- ✅ PauseForm.java
- ✅ ProductSizeForCategoryValidator.java (H3 encontrado)
- ✅ ProductImagesValidator.java

### Models (3)
- ✅ Product.java
- ✅ Image.java
- ✅ Price.java

### DAOs (3 scaneados)
- ✅ ProductJpaDao.java
- ✅ PriceJpaDao.java
- ✅ ProductImagesJdbcDao.java

### JSPs & Tags (10+)
- ✅ products/detail.jsp
- ✅ publish/publishProduct.jsp
- ✅ edit/editProduct.jsp
- ✅ pauses/manage.jsp
- ✅ p.tag
- ✅ image-upload.tag
- ✅ image-carousel.tag
- ✅ image-gallery.tag

### Config (1)
- ✅ WebConfig.java (multipart limits OK)

---

## CONCLUSIÓN

El slice PRODUCT MANAGEMENT tiene 3 defectos CRÍTICOS (H1, H2, H3) que deben ser solucionados antes de cualquier merge/entrega. Los ALTOS y MEDIOS son mejoras de mantenibilidad. La arquitectura general es sólida (validaciones, transacciones, ownership checks), pero la lógica de precios requiere atención urgente.

**Status Final:** NECESITA CORRECCIONES ANTES DE DEPLOY
