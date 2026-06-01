# Auditoría forense vertical — PRODUCT-MGMT

Branch: `main`, commit `caafdf0`.
Scope: publish / edit / replicate / detail / images / availability / pauses / statistics.

---

## HALLAZGO V-01 — `detail.jsp` referencia `${product.*}` pero el controller publica el modelo como `publication`
Severidad: ALTA
Archivo: `webapp/src/main/webapp/WEB-INF/views/products/detail.jsp:12`
Código actual:
```jsp
<c:set var="metaDescription" value="${product.title} — ${product.description}"/>
<%@ include file="/WEB-INF/views/layout/head.jsp" %>
```
Problema: `ProductController.productDetail` (línea 77) agrega el producto al modelo como `publication`, no como `product`. En consecuencia `${product.title}` y `${product.description}` resuelven a vacío y `metaDescription` queda siempre como `" — "`. El `<meta name="description">` que renderiza `head.jsp` se sirve roto en cada página de detalle — bug funcional + SEO break, además de inconsistencia con el resto del JSP (que sí usa `publication`).
Fix propuesto:
```jsp
<c:set var="metaDescription" value="${publication.title} — ${publication.description}"/>
<%@ include file="/WEB-INF/views/layout/head.jsp" %>
```
Justificación:
- `docs/views-and-jsp.md` — "Vistas y JSP": los modelos publicados por el controller son la única fuente de truth en el JSP; usar un atributo inexistente es bug silencioso.
- `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProductController.java:77` — `mav.addObject("publication", product);` (jamás `"product"`).

---

## HALLAZGO V-02 — `BaseProductFormController.buildFormFromProduct` tira `IllegalStateException` para representar un estado inválido del dominio
Severidad: MEDIA
Archivo: `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/BaseProductFormController.java:25-29`
Código actual:
```java
protected EditProductForm buildFormFromProduct(final Product product) {
    final Price defaultPrice = product.getDefaultPrice();
    if (defaultPrice == null) {
        throw new IllegalStateException("Product " + product.getId() + " has no default price");
    }
    ...
}
```
Problema:
1. `IllegalStateException` cae al catch-all `Exception` del `GlobalExceptionHandler` → 500 con `error/500`. La cátedra exige que las excepciones sean dominio-específicas, no genéricas.
2. El doc `docs/domain-and-layering.md` declara como invariante "Every Product always has a current Price". Esa rama defensiva no debería existir — si existe, debería ser una excepción de dominio (`ResourceNotFoundException` o una nueva específica).
3. El controller (`EditProductController.editForm`, `ReplicateProductController.replicateForm`) no captura la excepción ni la documenta — depende del catch genérico de `GlobalExceptionHandler`.
Fix propuesto:
```java
protected EditProductForm buildFormFromProduct(final Product product) {
    final Price defaultPrice = product.getDefaultPrice();
    if (defaultPrice == null) {
        // Domain invariant violation: every product has a default price.
        // Treat as "no longer editable" → 404.
        throw new ResourceNotFoundException("Product " + product.getId() + " has no default price");
    }
    ...
}
```
Justificación:
- `docs/architecture.md` (sección `GlobalExceptionHandler`): `ResourceNotFoundException` → 404, `Exception` (catch-all) → 500. Una violación de invariante no debe terminar como 500.
- `docs/domain-and-layering.md` (Domain Invariants): "Every Product always has a current Price" — todo lo que viole eso no es estado normal.

---

## HALLAZGO V-03 — `ProductServiceImpl.replicateProduct` re-lee el shell en lugar de delegar al método ya cargado
Severidad: BAJA
Archivo: `services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java:706-732`
Código actual:
```java
public Product replicateProduct(...) {
    final Long providerId = productDao.findById(sourceProductId)
            .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + sourceProductId))
            .getProviderId();
    final List<byte[]> keptBytes = new ArrayList<>();
    if (sourceImageIds != null) {
        for (final Long imageId : sourceImageIds) {
            imageService.findById(imageId).ifPresent(img -> keptBytes.add(img.getBytes()));
        }
    }
    ...
}
```
Problema:
1. Loop `findById` por cada imageId — patrón N+1 explícito. El doc cohorte (`docs/correcciones-cohorte.md` §3.1 #5) marca esto como **error conceptual grave** que reincidió desde TP1 a TP2. Cuando hay 7 imágenes esta función dispara 7 selects extra al re-leer cada imagen con sus bytes.
2. `replicateProduct` re-resuelve `providerId` con un `productDao.findById` que duplica el find del controller (que ya hizo `getProductDetail` para construir el form). No es bug en sí, pero la combinación con (1) eleva la cantidad de queries en un flow ya pesado.
Fix propuesto:
```java
public Product replicateProduct(...) {
    final Long providerId = productDao.findById(sourceProductId)
            .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + sourceProductId))
            .getProviderId();

    final List<byte[]> keptBytes;
    if (sourceImageIds != null && !sourceImageIds.isEmpty()) {
        final Map<Long, byte[]> bytesById = imageService.findBytesByIds(sourceImageIds); // new bulk
        keptBytes = sourceImageIds.stream()
                .map(bytesById::get)
                .filter(Objects::nonNull)
                .collect(Collectors.toList());
    } else {
        keptBytes = new ArrayList<>();
    }
    ...
}
```
Justificación:
- `docs/guidelines.md` (Data Access & Performance): "Avoid N+1 query patterns. Do not fetch entities in a loop calling the DAO multiple times".
- `docs/correcciones-cohorte.md` §3.1 #5: "N+1 queries / JOINs en Java" — error conceptual grave + reincidencia doble si aparece en TP2.

---

## HALLAZGO V-04 — `ImageServiceImplTest` testea métodos passthrough sin lógica (deleteById, deleteByIds, hasAccess, findByProductId/Ids, addImages cuando OK)
Severidad: MEDIA
Archivo: `services/src/test/java/ar/edu/itba/paw/services/ImageServiceImplTest.java:172-188`
Código actual:
```java
@Test
public void testDeleteByIdPropagatesDaoFailureReturnsException() {
    Mockito.doThrow(new IllegalStateException("db unavailable")).when(imageDao).deleteById(99L);
    Assertions.assertThrows(IllegalStateException.class, () -> imageService.deleteById(99L));
}

@Test
public void testDeleteByIdsPropagatesDaoFailureReturnsException() {
    final List<Long> ids = Arrays.asList(10L, 20L);
    Mockito.doThrow(new IllegalStateException("db unavailable")).when(imageDao).deleteByIds(ids);
    Assertions.assertThrows(IllegalStateException.class, () -> imageService.deleteByIds(ids));
}
```
Problema: `ImageServiceImpl.deleteById` y `deleteByIds` son passthroughs (sólo loggean y delegan). Probar que "una excepción del mock se propaga" es testear que la JVM funciona, no comportamiento. Lo mismo aplica para `ProductImageServiceImplTest.testFindByProductIdReturnsDaoResult` y `testFindByProductIdsReturnsDaoResult`. `docs/testing.md` (sección "What to test in services") es explícito:
> "Test services **only when they have business logic**. If a service method is a passthrough to a DAO, do not write a service test — write the DAO test instead."
Fix propuesto: eliminar los tests, o si los métodos tienen invariantes (ej. short-circuit en null/empty), testear ese comportamiento de filtrado, no la propagación de excepciones.
Justificación:
- `docs/testing.md` — "What to test in services" + "Anti-patterns the cátedra has called out": "tests sin asserts útiles".
- `docs/correcciones-cohorte.md` §2.1 (nuestra TP1): "Tests del service que solo validan `Assertions.assertDoesNotThrow(...)` sin validar el comportamiento prometido" — la variante `assertThrows(IllegalStateException, ...)` sobre un passthrough cae en la misma trampa.

---

## HALLAZGO V-05 — `ProductImageServiceImpl.syncImages` no verifica ownership del `existingImageOrder` recibido (el provider puede inyectar IDs de imágenes ajenas)
Severidad: ALTA
Archivo: `services/src/main/java/ar/edu/itba/paw/services/ProductImageServiceImpl.java:41-67`
Código actual:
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
    if (existingOrder != null && !existingOrder.isEmpty()) {
        productImageDao.setOrder(productId, existingOrder);
    }
    ...
}
```
Problema: El parámetro `existingOrder` viene crudo desde el form (`EditProductForm.existingImageOrder`). El service no verifica que cada `imageId` en `existingOrder` pertenece efectivamente a `productId`. `setOrder` ejecuta:
```sql
UPDATE product_images SET position = :pos WHERE product_id = :productId AND image_id = :imageId
```
Si el provider envía `[imageId-de-otro-producto]`, la query no afecta filas (el `WHERE` filtra), por lo que no se reordena nada — pero **no falla**, así que la operación se reporta exitosa silenciosamente. Más grave: si el form viene con un set parcial (omite IDs propios), esos IDs caen en `toDelete` y son borrados de `product_images` + `images`. Eso es comportamiento esperado y está OK, pero la falta de validación cruzada hace difícil distinguir un input malicioso de uno legítimo. La consecuencia visible es: el provider puede **agregar IDs ajenos al form** y el service procesa la lista sin marcar la divergencia.
Fix propuesto:
```java
@Transactional
public List<Long> syncImages(final Long productId, final List<Long> existingOrder, final List<byte[]> newImageBytes) {
    final List<Long> current = productImageDao.getImageIdsByProductId(productId);
    final Set<Long> currentSet = Set.copyOf(current);
    if (existingOrder != null) {
        for (final Long id : existingOrder) {
            if (!currentSet.contains(id)) {
                LOGGER.warn("syncImages rejected: imageId={} not in productId={}", id, productId);
                throw new ForbiddenException("image " + id + " does not belong to product " + productId);
            }
        }
    }
    ...
}
```
Justificación:
- `docs/security.md` ("Ownership — declarative at the web boundary"): "Services may answer ownership *queries* but must not throw `ForbiddenException` as the primary gate" — pero la pertenencia row-level (imageId → productId) no es ownership-de-actor sino consistencia del payload. La cátedra penaliza la falta de validación de payloads cruzados (`docs/correcciones-cohorte.md` §3.1 #2 "ownership manual" y §4.1.11 "validación de ownership manual").
- `docs/correcciones-cohorte.md` §3.1 #2: "Validación de ownership manual en controllers" — la otra cara: validar pertenencia cruzada en service es la solución correcta.

---

## HALLAZGO V-06 — `ProductController.productDetail` está fuera de `@PreAuthorize` y no aplica chequeo de ownership-de-tier (admin viendo borrado) ni control de acceso al detalle
Severidad: BAJA
Archivo: `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProductController.java:66-84`
Código actual:
```java
@GetMapping("/products/{id}")
public ModelAndView productDetail(@PathVariable("id") final Long id,
                                  @ModelAttribute("rentForm") final RentForm rentForm,
                                  @ModelAttribute(value = "loggedUser", binding = false) final User loggedUser,
                                  @RequestParam(required = false) final String rentSent,
                                  @RequestParam(value = "page", defaultValue = "1") final int reviewPage) {
    final Product product = productService.getProductDetailAndRecordView(
            id, loggedUser != null ? loggedUser.getId() : null);
    ...
}
```
Problema: el detalle es un endpoint público (matcher en `WebAuthConfig`), y el filtro C-01 (provider disabled → 404) está en service (línea 122-127). Eso está OK. Pero `getProductDetailAndRecordView` **no excluye productos `DELETED`** (sólo proveedores disabled). Un producto con `status = DELETED` sigue siendo accesible vía URL directa — los tests de catálogo lo esconden, pero `/products/{id}` lo muestra. Si un usuario tiene la URL guardada (favoritos, link compartido), puede ver el producto eliminado.
Fix propuesto: agregar al inicio de `getProductDetailAndRecordView` un check similar:
```java
if (product.getStatus() == ProductStatus.DELETED) {
    LOGGER.warn("Public product detail rejected productId={} reason=deleted", productId);
    throw new ResourceNotFoundException("Product not found: " + productId);
}
```
Justificación:
- `docs/pagination-and-search.md` ("Catalog visibility — only `ACTIVE` products"): el invariante de visibilidad es que `DELETED` no aparece — `productDetail` lo viola.
- `docs/domain-and-layering.md` (Domain Invariants): el DAO de catálogo filtra `status = 'ACTIVE'`. Si la regla es "deleted = no listed", el detalle público debe respetarla.

Observación: este finding es BAJA porque el detalle aún tiene ACL: el owner puede ver su producto eliminado, ADMIN también — pero **cualquier user random** con la URL también lo puede ver. Confirmar la política con el equipo antes de remediar.

---

## HALLAZGO V-07 — `Image.bytes` con `@NotNull` JSR-303 mezcla validation con persistence (modelo expone constraint de validación)
Severidad: BAJA
Archivo: `models/src/main/java/ar/edu/itba/paw/models/Image.java:10,20-22`
Código actual:
```java
import javax.validation.constraints.NotNull;

@Column(nullable = false)
@NotNull
private byte[] bytes;
```
Problema: `models` está importando `javax.validation.constraints.NotNull`. El módulo `models` (per `docs/guidelines.md` Layer Boundaries) sólo debe importar JDK y Hibernate/JPA. JSR-303 (bean validation) pertenece al boundary `webapp` (forms). La anotación `@NotNull` acá no se evalúa nunca — Hibernate respeta `@Column(nullable = false)` y la pega contra la DB; `@NotNull` JSR-303 se usaría sólo si en algún punto el modelo fuera tratado como una form-bean, lo cual la cátedra prohíbe.
Fix propuesto:
```java
@Column(nullable = false)
private byte[] bytes;
```
(eliminar el import y la anotación)
Justificación:
- `docs/guidelines.md` (Layer Boundaries): `models` permite "JDK only (`java.time.*`, `java.util.*`)" — `javax.validation` no está en esa lista.
- `docs/forms-and-validation.md` ("Where to validate"): "All input validation belongs in **Form classes**" — no en entidades del dominio.

---

## HALLAZGO V-08 — `ProductController.blockedDates` devuelve `BlockedDateRange` directamente del service como JSON (DTO acoplada al model)
Severidad: BAJA
Archivo: `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProductController.java:100-104`
Código actual:
```java
@GetMapping(value = "/products/{id}/blocked-dates", produces = MediaType.APPLICATION_JSON_VALUE)
@ResponseBody
public List<BlockedDateRange> blockedDates(@PathVariable("id") final Long id) {
    return blockService.getBlockedDateRanges(id);
}
```
Problema: el endpoint expone una clase del paquete `models` (`BlockedDateRange`) directamente como contrato JSON. Cualquier cambio interno del modelo rompe el contrato HTTP. La capa web debería tener su DTO de respuesta (paralelo a `QuoteResponse` para `/quote`).
Fix propuesto: definir `BlockedDateRangeResponse` en `webapp/dto/` y mapear `BlockedDateRange → BlockedDateRangeResponse` en el controller.
Justificación:
- `docs/domain-and-layering.md` ("DTOs / View Models"): "DTOs and view models are data carriers only. DTOs must be fully ready to be consumed by the view." Exponer un modelo del dominio como contrato JSON conflict-úa con la separación.
- Observación: el riesgo es bajo porque `BlockedDateRange` ya es pobre estructuralmente, pero el patrón se replica.

---

## HALLAZGO V-09 — `ImageController.getImage` no controla rango/CT `application/pdf` saliendo via endpoint público de imágenes
Severidad: MEDIA
Archivo: `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ImageController.java:39-49`
Código actual:
```java
final MediaType contentType = MediaType.parseMediaType(imageService.detectContentType(bytes));
final HttpHeaders headers = new HttpHeaders();
headers.setContentType(contentType);
...
if (MIME_PDF.equals(contentType.toString())) {
    headers.add(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"comprobante.pdf\"");
}
```
Problema: `ImageService.detectContentType` puede devolver `application/pdf` (línea 162) o `application/octet-stream` (línea 165). El endpoint `/images/{id}` está mapeado como `permitAll()` en `WebAuthConfig` (estático). Si alguien sube via la API de upload un PDF protegido y el flag `protected` no impide la descarga del PDF al renderizar (porque el control se hace via `findViewableById`, OK) — el problema real es que el endpoint **siempre** sirve PDF con `Content-Disposition: inline` etiquetado como `comprobante.pdf`. Un atacante que conoce un imageId puede pedir cualquier blob y forzar interpretación PDF. No es CVE crítico (el `Content-Type` está correctamente sniffeado), pero:
1. Si el blob es realmente una imagen pero el sniff detecta PDF por colisión de magic bytes (improbable pero…), el nav abre PDF.
2. El filename hardcodeado `comprobante.pdf` rompe i18n y semántica — si la imagen no es un comprobante, el nombre miente.
Fix propuesto:
```java
if (MIME_PDF.equals(contentType.toString())) {
    headers.add(HttpHeaders.CONTENT_DISPOSITION,
            "inline; filename=\"file-" + image.getId() + ".pdf\"");
}
```
o mejor, eliminar el branch PDF si imágenes nunca son PDF, o registrar un mediatype-determined filename.
Justificación:
- `docs/guidelines.md` (Code Style — magic strings): "comprobante.pdf" es un magic string que asume contexto.
- `docs/views-and-jsp.md` (i18n): textos visibles al usuario (filename de download) deberían ir por MessageSource si fueran negociables.

---

## HALLAZGO V-10 — `PriceServiceImpl.getPriceBundle` ejecuta lógica de dedup/precedencia de specials en stream complejo
Severidad: BAJA
Archivo: `services/src/main/java/ar/edu/itba/paw/services/PriceServiceImpl.java:70-91`
Código actual:
```java
final List<Price> specials = new ArrayList<>(all.stream()
        .filter(Price::isSpecial)
        .collect(Collectors.toMap(
                p -> p.getPriceFrom().toString() + "|" + p.getPriceTo().toString(),
                p -> p,
                (a, b) -> {
                    if (a.getInsertedAt() == null) return b;
                    if (b.getInsertedAt() == null) return a;
                    return a.getInsertedAt().isAfter(b.getInsertedAt()) ? a : b;
                }
        )).values());
```
Problema:
1. La key usa `priceFrom.toString() + "|" + priceTo.toString()` — magic separator + serialization a String para evitar tuples. Si en el futuro alguna fecha tiene formato distinto, el dedup rompe en silencio.
2. La regla de precedencia (latest `insertedAt`) está duplicada respecto de `Price.EFFECTIVE_ORDER`; ambas existen y pueden divergir.
3. El doc `docs/correcciones-cohorte.md` §3.1 #2 "Lógica de negocio en JSP" no aplica, pero el spírit aplica acá: la "Single Source of Truth" del orden de specials está repartida.
Fix propuesto: usar `Price.EFFECTIVE_ORDER` como BinaryOperator y reemplazar la key concatenada por un record / Map.Entry:
```java
record SpecialKey(LocalDate from, LocalDate to) {}
final List<Price> specials = new ArrayList<>(all.stream()
        .filter(Price::isSpecial)
        .collect(Collectors.toMap(
                p -> new SpecialKey(p.getPriceFrom(), p.getPriceTo()),
                p -> p,
                BinaryOperator.maxBy(Price.EFFECTIVE_ORDER)
        )).values());
```
Justificación:
- `docs/domain-and-layering.md` (Single Source of Truth): "Every business rule must have a single authoritative implementation." `Price.EFFECTIVE_ORDER` es la fuente — replicarla a mano viola la regla.
- `docs/guidelines.md` (Magic strings & numbers): el separador `"|"` es magic string.

---

## HALLAZGO V-11 — `ProductViewServiceImpl.recordView` tiene race entre `findByUserAndProduct` y `save` que la UNIQUE V36 deja como exception swallow silencioso
Severidad: MEDIA
Archivo: `services/src/main/java/ar/edu/itba/paw/services/ProductViewServiceImpl.java:37-69`
Código actual:
```java
@Async
@Transactional(propagation = Propagation.REQUIRES_NEW)
@Override
public Boolean recordView(final Long productId, final Long providerId, final Long viewerUserId) {
    try {
        ...
        final Optional<ProductView> existing = productViewDao.findByUserAndProduct(viewerUserId, productId);
        if (existing.isPresent()) {
            productViewDao.touch(existing.get(), now);
            ...
        } else {
            productViewDao.save(productId, viewerUserId, now);
            ...
        }
        return true;
    } catch (final RuntimeException e) {
        LOGGER.error("Failed to record product view productId={} userId={}", productId, viewerUserId, e);
        return false;
    }
}
```
Problema: V36 (`product_views_user_product_unique` UNIQUE(user_id, product_id)) fue agregada para corregir M-01. Pero el patrón `find-then-save` sigue siendo racy: dos requests concurrentes hacen `findByUserAndProduct → Optional.empty → save`, y el segundo `save` viola la UNIQUE. El catch atrapa `RuntimeException`, lo loggea como ERROR (cuando es una race normal) y devuelve `false`. Resultado: la vista del segundo request **se pierde**, no se incrementa el `viewCount`, y se logea un falso ERROR. El bug funcional original (duplicate rows) está cerrado por la UNIQUE, pero la mecánica de tracking sigue mal: bajo concurrencia se subcontabilizan vistas.
Fix propuesto: usar SQL upsert nativo o `MERGE` para hacer atómico el insert-or-touch:
```sql
INSERT INTO product_views (product_id, user_id, last_viewed_at, view_count)
VALUES (?, ?, ?, 1)
ON CONFLICT (user_id, product_id)
DO UPDATE SET last_viewed_at = EXCLUDED.last_viewed_at,
              view_count = product_views.view_count + 1;
```
(HSQLDB tiene `MERGE` análogo; expresarlo en el DAO con native query). Catchear `DataIntegrityViolationException` específicamente en lugar de `RuntimeException` para no enmascarar otros bugs.
Justificación:
- `persistence/src/main/resources/db/migration/V36__product_views_user_product_unique.sql:1-4` indica que M-01 existía por esto.
- `docs/anti-patterns.md` ("Cron job sin flag idempotente que reenvía la misma notificación"): el patrón análogo en cron — find + write sin atomicidad — la cátedra ya lo marcó como error conceptual grave para grupo 2 corrector B.
- `docs/logging.md` ("ERROR — Unexpected failures with stack trace"): loggear ERROR para race conditions esperadas es ruido y enmascara fallos reales.

---

## HALLAZGO V-12 — `ProductJpaDao.AVG_RATING_SUBQUERY` se construye por string concat y se reusa en SQL native — riesgo bajo de inyección si se modifica el escaping mal en el futuro
Severidad: BAJA (observación / hardening)
Archivo: `persistence/src/main/java/ar/edu/itba/paw/persistence/ProductJpaDao.java:41-44, 396-398`
Código actual:
```java
private static final String AVG_RATING_SUBQUERY =
        "(SELECT COALESCE(AVG(rv.rating * 1.0), 0)"
        + "   FROM reviews rv INNER JOIN rents rt ON rv.rent_id = rt.id"
        + "  WHERE rt.product_id = p.id)";
...
if (criteria.getMinRating() != null) {
    where.append(" AND ").append(AVG_RATING_SUBQUERY).append(" >= ?");
    params.add(criteria.getMinRating().doubleValue());
}
```
Problema: la subquery está como string-constant, OK. Pero se replica de forma textual entre `Product.@Formula` (Product.java:96-99) y este DAO. Cualquier cambio en una versión y no en la otra produce un divergence — específicamente: `Product.@Formula` usa `id` sin qualifier, este DAO usa `p.id` (correcto para el contexto FROM `products p`). Mientras los contextos son distintos, ambos son fuente única del cómputo de rating — `docs/domain-and-layering.md` (Single Source of Truth) recomienda una sola implementación.
Fix propuesto: mover ambas a una única constante SQL pública en `Product` o un helper, comentando claramente el qualifier.
Justificación:
- `docs/domain-and-layering.md` ("Single Source of Truth"): la regla de cómputo del rating tiene dos implementaciones SQL idénticas. Si una migra a una nueva tabla `review_summary`, la otra queda stale.

---

## HALLAZGO V-13 — `ProductSizeForCategoryValidator` inyecta `ProductService` por field (`@Autowired`) en lugar de constructor injection
Severidad: BAJA
Archivo: `webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/ProductSizeForCategoryValidator.java:17-20`
Código actual:
```java
@Component
public class ProductSizeForCategoryValidator implements ConstraintValidator<ProductSizeForCategory, PublishProductForm> {

    @Autowired
    private ProductService productService;
```
Problema: `docs/architecture.md` (Coding Style — Dependency Injection): "Constructor injection is preferred; field injection via `@Autowired` is also used." La opción canónica del equipo es constructor. Mismo issue en `ExistingProductIdValidator.java:14-15`. La cátedra no lo marca como grave, pero es inconsistencia con `EmailServiceImpl`, `ProductServiceImpl` y demás services que sí usan constructor.
Fix propuesto:
```java
@Component
public class ProductSizeForCategoryValidator implements ConstraintValidator<ProductSizeForCategory, PublishProductForm> {

    private final ProductService productService;

    @Autowired
    public ProductSizeForCategoryValidator(final ProductService productService) {
        this.productService = productService;
    }
    ...
}
```
Justificación:
- `docs/architecture.md` (Coding Style): "Constructor injection is preferred".

---

## HALLAZGO V-14 — Reescritura del campo `images` del shell vía `Product(...)` + `setRatingSummary` reinicializa una instancia inmutable cada vez (no es bug pero genera carga de GC)
Severidad: BAJA (observación)
Archivo: `services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java:678-693`
Código actual:
```java
private static Product rebuild(final Product shell, final List<Image> images, ...) {
    final Product rebuilt = new Product(shell.getId(), shell.getProvider(), shell.getTitle(),
            shell.getDescription(), shell.getLocation(), shell.getCondition(),
            shell.getSize(), shell.getBrand(), shell.getGender(), shell.getCategory(),
            shell.getStatus(), images, effectivePrice, defaultPrice, effectiveSpecialPrices);
    rebuilt.setRatingSummary(shell.getRating(), shell.getRatingCount());
    return rebuilt;
}
```
Problema: para cada producto cargado (incluso en catálogo paginado de 12 productos), se construye un `new Product(...)` y luego se setea `setRatingSummary`. `setRatingSummary` muta una entity Hibernate-managed (después de detacharla, OK), pero los métodos hubieran sido más limpios via setter genéricos en `Product` (setImages, setEffectivePrice, setDefaultPrice, setEffectiveSpecialPrices) en lugar de un constructor de 14 argumentos. El doc `docs/correcciones-cohorte.md` §2.1 marcó "Modelos del dominio mutables / con setters" como BAJA — pero acá la inmutabilidad ya está rota por `setStatus`, `setStatusBeforeReview`, `setRatingSummary`. El constructor monstruoso es la cicatriz del approach original.
Fix propuesto: agregar setters paquete-privados o públicos para `images`, `effectivePrice`, `defaultPrice`, `effectiveSpecialPrices`, dejar el constructor por defecto / mínimo, y reemplazar `rebuild(...)` por:
```java
private static Product enrichShell(final Product shell, final List<Image> images, final Price effective, ...) {
    shell.setImages(images);
    shell.setEffectivePrice(effective);
    ...
    return shell;
}
```
Justificación:
- `docs/architecture.md` (Coding Style — Models): "Public-API immutability is no longer a strict rule: setters are added where the service layer needs to mutate the entity, including hydrating `@Transient` derived fields". La política ya cambió — el code no se actualizó al nuevo paradigma.

---

## HALLAZGO V-15 — `EditProductForm` extiende `PublishProductForm` y hereda `@RequiredNewImages(groups = PublishGroup.class)`, generando un binding raro en el grupo EditGroup
Severidad: BAJA (observación)
Archivo: `webapp/src/main/java/ar/edu/itba/paw/webapp/form/EditProductForm.java:11-14`
Código actual:
```java
@AtLeastOneImage(groups = EditGroup.class)
@NoOverlappingSpecialPrices(groups = EditGroup.class)
@NoSpecialMatchingDefault(groups = EditGroup.class)
public class EditProductForm extends PublishProductForm {
```
Problema: `PublishProductForm` ya tiene `@NoOverlappingSpecialPrices` y `@NoSpecialMatchingDefault` (sin `groups`, o sea `Default`). `EditGroup extends Default`, así que los constraints heredados se evalúan **dos veces** al validar `EditProductForm` con grupo `EditGroup` — una con `groups = {}` (cubre Default → EditGroup), y otra con `groups = {EditGroup.class}` (explicit). El validador es idempotente, así que no hay bug funcional, pero hay validación redundante en cada submit de edit/replicate. Más sutil: el constraint `@RequiredNewImages(groups = PublishGroup.class)` heredado no se activa para `EditGroup` (correcto), porque ahí está la asimetría que justifica `@AtLeastOneImage` en EditProductForm.
Fix propuesto: quitar las anotaciones redundantes en EditProductForm:
```java
@AtLeastOneImage(groups = EditGroup.class)
public class EditProductForm extends PublishProductForm {
```
Justificación:
- `docs/forms-and-validation.md` ("Cross-field validation"): "When a constraint spans more than one field, declare the annotation at **class level** on the form" — duplicarlas en la subclase produce ejecuciones redundantes y dificulta el debugging de violations.

---

## HALLAZGO V-16 — `PublishProductController.publishProduct` GET y POST no inyectan `@ModelAttribute("loggedUser")` con `binding = false` cuando vienen de form anidados (potencial confusión de scope al re-render)
Severidad: BAJA (observación menor)
Archivo: `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/PublishProductController.java:50-64`
Código actual:
```java
@RequestMapping(value = "/publish", method = RequestMethod.POST)
public ModelAndView createProduct(@Validated(PublishGroup.class) @ModelAttribute("publishForm") final PublishProductForm form,
                                  final BindingResult errors,
                                  @ModelAttribute(value = "loggedUser", binding = false) final User loggedUser,
                                  final RedirectAttributes redirectAttrs) {
    final Set<PublishPrerequisite> missing = userService.getMissingPublishPrerequisites(loggedUser);
    ...
    if (errors.hasErrors()) {
        final ModelAndView mav = publishView();
        mav.addObject("publishForm", form);
        mav.addObject("missingPublishPrerequisites", missing);
        return mav;
    }
    ...
}
```
Problema (observación): el `BindingResult` está inmediatamente después del `@Validated @ModelAttribute("publishForm")`, perfecto. Pero `publishView()` re-llama el helper que arma `formOptionsHelper.addFormOptions`. En el flujo de error, el form se mantiene en el model — pero `formOptionsHelper.buildPublishFormConfigJson(true, true)` mete `requirePhotos=true`. En un re-render por errores de validación (no de imágenes), el JS de front sigue tratando el form como "requiere fotos nuevas", lo cual es lo correcto para publish. Verificar que `EditProductController.editView` pasa `false, false` (sí lo hace en línea 102-103). Esto es OK, lo dejo como observación de superficie.
Fix propuesto: ninguno — sólo confirmar la asimetría con un comentario en el helper.
Justificación: análisis defensivo, no graded.

---

## HALLAZGO V-17 — `ProductImagesJpaDao.addImages` usa SELECT MAX(position) + INSERT en bucle sin lock — riesgo en concurrencia con `position` duplicado
Severidad: MEDIA
Archivo: `persistence/src/main/java/ar/edu/itba/paw/persistence/ProductImagesJpaDao.java:28-43`
Código actual:
```java
public void addImages(final Long productId, final List<Image> images) {
    if (images == null || images.isEmpty()) return;
    final Number maxPos = (Number) em.createNativeQuery(
            "SELECT COALESCE(MAX(position), 0) FROM product_images WHERE product_id = :productId")
            .setParameter("productId", productId)
            .getSingleResult();
    int pos = maxPos.intValue() + 1;
    for (final Image image : images) {
        em.createNativeQuery(
                "INSERT INTO product_images (product_id, image_id, position) VALUES (:productId, :imageId, :pos)")
                .setParameter("productId", productId)
                .setParameter("imageId", image.getId())
                .setParameter("pos", pos++)
                .executeUpdate();
    }
}
```
Problema:
1. **N inserts en lugar de batch**: cada imagen es una query separada. Para 7 imágenes son 7 round-trips.
2. **Race**: dos requests concurrentes de `addImages` para el mismo `productId` leen el mismo `MAX(position)` antes de que el otro inserte, y terminan con dos filas en la misma position. La tabla `product_images` no tiene UNIQUE (product_id, position) en migrations (V1+) — verificable con `head -20 V*.sql`. Para `addImages` en edit/replicate la concurrencia real es baja (sólo el provider edita), pero la falla es silenciosa.
3. **N+1**: el bucle es un anti-pattern reconocido (`docs/correcciones-cohorte.md` §3.1 #5).
Fix propuesto: bulk insert via lista de valores + lock pesimista en SELECT:
```java
// Single SELECT with FOR UPDATE if PostgreSQL; or wrap in advisory lock per productId
final Number maxPos = (Number) em.createNativeQuery(
        "SELECT COALESCE(MAX(position), 0) FROM product_images WHERE product_id = :productId FOR UPDATE")
        .setParameter("productId", productId)
        .getSingleResult();
// Build batch insert
final StringBuilder sb = new StringBuilder("INSERT INTO product_images (product_id, image_id, position) VALUES ");
final List<Object> params = new ArrayList<>();
for (int i = 0; i < images.size(); i++) {
    if (i > 0) sb.append(",");
    sb.append("(?, ?, ?)");
    params.add(productId);
    params.add(images.get(i).getId());
    params.add(maxPos.intValue() + 1 + i);
}
final Query q = em.createNativeQuery(sb.toString());
for (int i = 0; i < params.size(); i++) q.setParameter(i + 1, params.get(i));
q.executeUpdate();
```
Justificación:
- `docs/guidelines.md` ("Data Access & Performance — Avoid N+1").
- `docs/correcciones-cohorte.md` §4.1 (TP2 — modelo 1+1 / atomicidad): la cátedra penaliza "ciclos llamando múltiples veces al DAO" en updates.

---

## OBSERVACIONES (justificación canónica más débil)

### OBS V-A — `availability.jsp` interpola fechas crudas en `data-rent-from`/`data-rent-to`
Archivo: `webapp/src/main/webapp/WEB-INF/views/products/availability.jsp:91-92`
Código:
```jsp
data-rent-from="${rent.block.blockFrom}"
data-rent-to="${rent.block.blockTo}">
```
Razón observación: las fechas son controladas (LocalDate ISO format), pero el comentario superior del propio JSP indica que envuelve EL crudo con `<c:out>` "as defensive habit" para casos similares. Es inconsistencia con el mismo file (líneas 101, 103 que sí usan `<c:out>`).

### OBS V-B — `ProductController.productDetail` no valida que `reviewPage >= 1`
Archivo: `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProductController.java:67-71`
Razón observación: `?page=-1` o `?page=999` se pasa sin clamping al service. `docs/pagination-and-search.md` exige clamping manual de GET params. No verificado si `reviewService.getReviewViewsByProduct` clamea internamente. Si no clamea, es **MEDIA**; si clamea, OBS.

### OBS V-C — `EditProductForm.existingImageOrder` no tiene `@NotNull` ni `@Size(min)`, depende de `@AtLeastOneImage`
Archivo: `webapp/src/main/java/ar/edu/itba/paw/webapp/form/EditProductForm.java:16-17`
Razón observación: `@AtLeastOneImage` cubre el caso "ni existentes ni nuevas", pero un POST con `existingImageOrder=[]` y `productImages=[]` se interpreta como "borrar todas" sólo si pasa el validator. Es defendible — pero un `@Size(min=1)` defensivo no estaría de más.

### OBS V-D — `PublishProductForm.SpecialPrice` no `@FutureOrPresentDate` en `priceFrom`
Archivo: `webapp/src/main/java/ar/edu/itba/paw/webapp/form/PublishProductForm.java:82-88`
Razón observación: una special-price con `priceFrom = 2020-01-01` es legalmente parte del passado pero no tiene sentido funcional. No hay regla canónica en `docs/` que diga "specials no pueden ser pasadas", pero la cátedra penaliza fechas inválidas en otros forms.

### OBS V-E — `Image` con `byte[]` field y `@Entity` sin `@Lob` — Hibernate puede no manejar correctamente blobs grandes en algunos dialectos
Archivo: `models/src/main/java/ar/edu/itba/paw/models/Image.java:20-22`
Razón observación: `@Column(nullable = false) private byte[] bytes` sin `@Lob` puede degradarse a BYTEA implícito en PostgreSQL pero a VARBINARY en HSQLDB. Para imágenes grandes (≤10MB) puede funcionar OK pero no es portable. `docs/setup.md` indica HSQLDB usa `sql.syntax_pgs=true`, lo cual ayuda — pero no hay anotación explícita.

---

## RESUMEN

| Categoría | Conteo |
|---|---|
| **Total hallazgos** | 17 |
| **CRÍTICA** | 0 |
| **ALTA** | 2 (V-01, V-05) |
| **MEDIA** | 5 (V-02, V-04, V-09, V-11, V-17) |
| **BAJA** | 10 (V-03, V-06, V-07, V-08, V-10, V-12, V-13, V-14, V-15, V-16) |
| **Observaciones** | 5 (V-A..V-E) |

| Tipo | Aparición |
|---|---|
| ✅ Limpios (cero hallazgos) | Validators (`@ProductSizeForCategory` semánticamente OK), `ProductAccessHandler`, `Price.EFFECTIVE_ORDER` (SSOT bien definido), `ProductStatisticsServiceImpl` (testeable sin verify), `Product.@Formula` (rating sin N+1), V36 cierra M-01 race con UNIQUE, tests sin `Mockito.verify`/spy/AtomicReference, services sin `@PreAuthorize`, JSPs sin scriptlets / inline `<style>` / `System.out`, modelos sin EAGER, DAOs sin `@Transactional`, controllers respetan `BindingResult` post-`@Valid`, `@PathVariable("id")` con nombres explícitos, `@DateTimeFormat` ISO en fechas. |
| ❌ Con issues | V-01 (model-attribute mismatch), V-02 (IllegalStateException sobre invariante), V-03 (N+1 en replicate), V-04 (tests passthrough), V-05 (no validación de pertenencia de imageIds), V-08 (modelo expuesto como JSON), V-09 (Content-Disposition magic), V-11 (race en recordView), V-13 (field injection), V-15 (constraints duplicados), V-17 (N inserts + race). |
| ⚠️ Con observaciones | V-A (XSS borderline), V-B (clamping de reviewPage), V-C (defensa en existingImageOrder), V-D (specials sin future), V-E (Image bytes sin `@Lob`). |

### Prioridades para fix

1. **V-01** (ALTA) — fix de 1 línea en `detail.jsp:12`, bug SEO en producción.
2. **V-05** (ALTA) — validación de pertenencia de `imageId → productId` en `syncImages` para evitar payloads inconsistentes.
3. **V-11** (MEDIA) — refactor a SQL upsert para cerrar la race de `recordView` que V36 sólo enmascaró.
4. **V-17** (MEDIA) — batch insert + lock en `addImages` (carga GC + race entre subidas concurrentes).
5. **V-02** (MEDIA) — convertir `IllegalStateException` a `ResourceNotFoundException` o similar de dominio.

### Notas de cobertura no encontrada

- No se encontraron CRÍTICAS (vector explotable real / pérdida de datos / crash demostrable).
- Apéndice A (CSRF) no aplica — ningún finding se justifica por CSRF.
- `application.properties` no fue leído (per directivas).
