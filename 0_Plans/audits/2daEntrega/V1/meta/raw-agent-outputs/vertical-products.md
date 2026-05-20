# Auditoría Forense — PRODUCT MANAGEMENT (Vertical Slice)

Fecha: 2026-05-19
Branch: moderation
Scope: publicar + editar producto + gestión de imágenes + detalle de producto + my-listings
Working directory: `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/`

---

```
HALLAZGO [PROD-01] — `/images/**` queda `permitAll()` en el FilterChain y delega TODA la decisión de acceso al @PreAuthorize del controller
Severidad: ALTA
Archivo: webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebAuthConfig.java:71
Código actual:
```java
.requestMatchers("/images/**").permitAll()
```
Junto con (ImageController.java:27):
```java
@PreAuthorize("@imageAccessHandler.canViewImage(authentication, #id)")
@RequestMapping(value = "/images/{id}", method = RequestMethod.GET)
public ResponseEntity<byte[]> getImage(...)
```
Problema: La directiva `docs/security.md` (sección "ACL — single source of truth") ordena explícitamente: «**Do NOT mix `requestMatchers` in `WebAuthConfig` with `@PreAuthorize` annotations on controllers/services. Pick one.** The team standardizes on the matchers in `WebAuthConfig` — only enable `@EnableGlobalMethodSecurity(prePostEnabled = true)` if there is a justified reason to use `@PreAuthorize`, and document why.» Acá la regla concretamente se rompe: `/images/**` queda **abierto** en el FilterChain y solo el `@PreAuthorize` en `ImageController.getImage` bloquea acceso a imágenes protegidas. Si alguien remueve la anotación o agrega un nuevo endpoint bajo `/images/` sin esa anotación, la imagen protegida queda pública. Además `@EnableMethodSecurity` aparece en WebAuthConfig.java:37 (cf. nota docs/security.md). Mismo patrón en RentServiceImpl.java:78,134,141,148,157 — `@PreAuthorize` salpicado en servicios mientras los matchers están en config.
Fix propuesto:
```java
// Quitar permitAll y delegar control a la cadena
.requestMatchers(HttpMethod.GET, "/images/{id}")
    .access((supplier, ctx) -> new AuthorizationDecision(
        imageAccessHandler.canViewImage(supplier.get(),
                                        ctx.getVariables().get("id"))))
// Y eliminar el @PreAuthorize del ImageController
```
Justificación: - docs/security.md "ACL — single source of truth" / "Anti-patterns flagged by the cátedra: Mixed `@PreAuthorize` + `requestMatchers` — pick one."
```

```
HALLAZGO [PROD-02] — `EditProductController.updateStatus` acepta DELETED por POST con form trivial: cualquier usuario autenticado puede borrar publicaciones de otro si el service no chequea ownership ANTES de delegar al DAO
Severidad: ALTA (mitigado por service, pero el patrón está mal)
Archivo: webapp/src/main/java/ar/edu/itba/paw/webapp/controller/EditProductController.java:85
Código actual:
```java
@RequestMapping(value = "/products/{id}/status", method = RequestMethod.POST)
public ModelAndView updateStatus(@PathVariable("id") final Long id,
                                 @Valid @ModelAttribute("updateProductStatusForm") final UpdateProductStatusForm form,
                                 final BindingResult errors,
                                 @ModelAttribute("loggedUser") final User loggedUser,
                                 final RedirectAttributes redirectAttrs) {
    if (errors.hasErrors()) {
        return new ModelAndView("redirect:/my-listings");
    }
    final ProductStatus status = form.getStatus();
    productService.updateStatus(id, loggedUser.getId(), status);
    ...
}
```
Problema: Si validación falla devuelve **redirect** a `/my-listings` (PRG OK), pero **descarta silenciosamente** los errores — el usuario nunca ve qué fue inválido. Más crítico: `errors.hasErrors()` no produce 400; el form trivial (`@NotNull status`) significa que el flujo crítico solo está protegido por `ProductServiceImpl.updateStatus(...) → getOwnedProduct(...)` (línea 266). Está OK funcionalmente porque `getOwnedProduct` valida ownership, pero el controller **acepta cualquier ProductStatus** sin restringir cuáles son legalmente transicionables vía esta acción de usuario (e.g. el usuario podría enviar `status=DELETED` para borrar duro, o repetir `status=ACTIVE` indefinidamente sin estado válido previo). No hay validación de transiciones permitidas (state machine).
Fix propuesto:
```java
// Restringir los status que el usuario puede pedir
// p. ej. SOLO PAUSED/ACTIVE/DELETED y validar transición permitida en service
// Y mostrar errores en lugar de redirigir silenciosamente
if (errors.hasErrors()) {
    redirectAttrs.addFlashAttribute("statusError", true);
    return new ModelAndView("redirect:/my-listings");
}
```
Justificación: - docs/domain-and-layering.md ("Single Source of Truth" + "Rule of Thumb: si el código contesta una pregunta de negocio pertenece a service") + docs/anti-patterns.md (transiciones de RentStatus aplican el mismo principio para ProductStatus)
```

```
HALLAZGO [PROD-03] — CSRF disabled globalmente en WebAuthConfig
Severidad: CRÍTICA
Archivo: webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebAuthConfig.java:122
Código actual:
```java
.csrf(AbstractHttpConfigurer::disable)
```
Problema: Todos los endpoints POST de product management (`/publish`, `/products/{id}/edit`, `/products/{id}/status`, `/admin/products/{id}/pause|resume|delete`, `/products/{id}/rent`, `/favorites/{id}/add|remove`) quedan **expuestos a CSRF**. Un atacante puede armar un form auto-submit en otro dominio y, con la víctima logueada, hacerle: pausar/borrar sus productos, enviar rents, agregar/quitar favoritos, transferir estado a productos ajenos vía publish. `product-card.tag` línea 102 sí imprime `${_csrf.parameterName}` (probablemente para compatibilidad con un setup anterior), pero como CSRF está disabled, no se valida.
Fix propuesto:
```java
// quitar la línea .csrf(AbstractHttpConfigurer::disable)
// Spring Security 5+ tiene CSRF habilitado por default con CookieCsrfTokenRepository
// O al menos:
.csrf(csrf -> csrf.csrfTokenRepository(CookieCsrfTokenRepository.withHttpOnlyFalse()))
```
Justificación: - docs/security.md ("Spring Security & Ownership" — define el surface entero del proyecto; CSRF disable no aparece justificado en ningún docs/*.md). Vulnerabilidad OWASP A01 / A07.
```

```
HALLAZGO [PROD-04] — `ImageController.getImage` carga TODA la imagen del DB (bytes incluidos) sólo para chequear acceso, antes de servirla
Severidad: MEDIA
Archivo: webapp/src/main/java/ar/edu/itba/paw/webapp/auth/ImageAccessHandler.java:25
Código actual:
```java
public boolean canViewImage(final Authentication auth, final Long imageId) {
    final Optional<Image> imageOpt = imageService.findById(imageId);  // SELECT * FROM images (bytes inclusive)
    if (imageOpt.isEmpty()) return true;
    if (!imageOpt.get().isProtected()) return true;
    ...
}
```
Y luego en ImageController.java:30:
```java
final Image image = imageService.findById(id)  // SEGUNDA llamada — vuelve a cargar bytes
        .orElseThrow(() -> new ResourceNotFoundException("image not found"));
```
Problema: La pieza más cara (bytes blob) se trae **dos veces** del DB para servir UNA imagen — primero para chequear si es protected, luego para emitirla. Para imágenes de 10MB esto duplica memoria heap por request y trafica datos sensibles incluso en accesos prohibidos. Patrón N+1-like aplicado a un único recurso.
Fix propuesto:
```java
// Crear ImageDao.findProtectedById o un metadata-only lookup
public boolean isProtected(Long imageId);  // SELECT protected FROM images WHERE id = ?
// O traerlo una sola vez con `request scope` cacheado
```
Justificación: - docs/guidelines.md "Data Access & Performance — Avoid N+1 query patterns" / "fetching all required data in a single query".
```

```
HALLAZGO [PROD-05] — `Optional.get()` sin verificación en `ImageAccessHandler.canViewImage`
Severidad: BAJA (cubierto por `isEmpty()` previo, pero estilísticamente prohibido)
Archivo: webapp/src/main/java/ar/edu/itba/paw/webapp/auth/ImageAccessHandler.java:28
Código actual:
```java
final Optional<Image> imageOpt = imageService.findById(imageId);
if (imageOpt.isEmpty()) return true;
if (!imageOpt.get().isProtected()) return true;
```
Problema: docs/anti-patterns.md prohíbe `.get()` sin verificación; aquí está cubierto por el `isEmpty()` anterior, pero la convención del proyecto es usar `orElseThrow` o `ifPresent` o capturar en variable local.
Fix propuesto:
```java
final Optional<Image> imageOpt = imageService.findById(imageId);
if (imageOpt.isEmpty()) return true;
final Image image = imageOpt.get();   // o mejor:
return imageOpt.filter(img -> img.isProtected())
               .map(img -> hasAccess(...))
               .orElse(true);
```
Justificación: - docs/anti-patterns.md "Optional.get() sin verificar — Llamar .get() sin isPresent() o orElseThrow(...) lanza NoSuchElementException."
```

```
HALLAZGO [PROD-06] — `EditProductController.buildFormFromProduct` lanza `IllegalStateException` cuando el producto no tiene default price — el controller absorbe excepciones de la capa service
Severidad: ALTA
Archivo: webapp/src/main/java/ar/edu/itba/paw/webapp/controller/EditProductController.java:107
Código actual:
```java
private EditProductForm buildFormFromProduct(final Product product) {
    final Price defaultPrice = product.getDefaultPrice();
    if (defaultPrice == null) {
        throw new IllegalStateException("Product " + product.getId() + " has no default price");
    }
    ...
}
```
Problema: Esta excepción "no debería poder pasar" según el invariante de dominio `docs/domain-and-layering.md` (línea 6: "Every Product always has a current Price"), pero la lanza el controller. Si el invariante se viola, el controller propaga `IllegalStateException` (RuntimeException sin handler específico en `GlobalExceptionHandler.java` salvo el catch-all genérico → HTTP 500 + página de error). No hay log que indique qué pasó. Además **viola docs/anti-patterns.md "Lógica de negocio en controllers"**: la decisión "¿el producto está en estado consistente?" pertenece a service, no a controller.
Fix propuesto:
```java
// Mover a getOwnedProduct() o getProductDetail() en service:
// (validación de invariante de dominio en service)
private static void requireDefaultPrice(final Product product) {
    if (product.getDefaultPrice() == null) {
        LOGGER.error("Domain invariant violated: product id={} has no default price", product.getId());
        throw new IllegalStateException(...);
    }
}
```
Justificación: - docs/anti-patterns.md "Lógica de negocio en controllers — controllers deben coordinar; NO validar reglas de negocio; NO decidir qué precio aplica".
```

```
HALLAZGO [PROD-07] — `Product.getDefaultPrice()` / `Product.getEffectivePrice()` exponen estado `@Transient` mutado por el service — el modelo decide lógica de negocio implícitamente
Severidad: MEDIA
Archivo: models/src/main/java/ar/edu/itba/paw/models/Product.java:85-92, 139-144
Código actual:
```java
@Transient
private Price effectivePrice;
@Transient
private Price defaultPrice;
@Transient
private List<Price> effectiveSpecialPrices = new ArrayList<>();
...
public Price getEffectivePrice() { return effectivePrice; }
public Price getDefaultPrice() { return defaultPrice; }
public List<Price> getEffectiveSpecialPrices() { ... }
```
Problema: docs/anti-patterns.md severidad GRAVE: "Product.getCurrentPrice() o equivalente en modelo: PROHIBIDO (lógica de negocio en modelo)". Acá el modelo expone "precio efectivo" / "default price" como datos del bean — pero esos campos son **`@Transient`** poblados por `ProductServiceImpl.rebuild(...)` (línea 446). La JSP (detail.jsp:215, 247) consume `${publication.effectivePrice.amount}` y `${publication.defaultPrice.amount}` confiando en que el service ya los populó. Si alguien llama `productDao.findById(...)` directo (sin pasar por service), `effectivePrice` queda `null` y todas las vistas explotan con NPE. El bug late: la pregunta de negocio "cuál es el precio efectivo hoy" debería resolverse en service y propagarse en un **DTO**, no como property accidental en el modelo.
Fix propuesto:
```java
// Eliminar @Transient en Product; introducir ProductDetailDTO con effectivePrice/defaultPrice/specials
public final class ProductDetailView {
    private final Product product;
    private final Price effectivePrice;
    ...
}
// El controller pasa el DTO a la vista; la vista no accede a un getEffectivePrice() en Product
```
Justificación: - docs/domain-and-layering.md "DTOs / View Models — DTOs y view models son data carriers only. Las vistas no deben necesitar interpretar o resolver datos." + docs/anti-patterns.md "Lógica de negocio en modelo".
```

```
HALLAZGO [PROD-08] — `Product.getImages()` y `getEffectiveSpecialPrices()` usan `Collections.unmodifiableList(...)` pero la lista interna sigue siendo modificable por reflexión y por `rebuild()`
Severidad: BAJA
Archivo: models/src/main/java/ar/edu/itba/paw/models/Product.java:136-144
Código actual:
```java
public List<Image> getImages() {
    return images == null ? Collections.emptyList() : Collections.unmodifiableList(images);
}
public List<Price> getEffectiveSpecialPrices() {
    return effectiveSpecialPrices == null ? Collections.emptyList()
            : Collections.unmodifiableList(effectiveSpecialPrices);
}
```
Observación: Los `unmodifiableList(...)` ofrecen una vista de solo lectura desde la API, pero la lista subyacente (`this.images`) sigue siendo mutable. `rebuild()` construye nuevos `Product` con listas nuevas, por lo que la práctica funciona. Mencionado por completitud — no es bug, es nota de pulido.
Justificación: ⚠️ — no encontré regla específica que lo prohíba.
```

```
HALLAZGO [PROD-09] — `ProductImagesValidator` admite `image/jpg` como MIME type (no es un MIME válido)
Severidad: BAJA
Archivo: webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/ProductImagesValidator.java:45
Código actual:
```java
if (!"image/png".equalsIgnoreCase(contentType)
        && !"image/jpeg".equalsIgnoreCase(contentType)
        && !"image/jpg".equalsIgnoreCase(contentType)) {
```
Problema: `image/jpg` **no es** un MIME type estándar (IANA); el correcto es `image/jpeg`. Si bien algunos browsers en condiciones específicas pueden mandarlo, aceptarlo a ciegas confunde. Más importante: la lista no incluye `image/webp` ni `image/gif`, pero el endpoint `ImageController.detectContentType(...)` sí los detecta y sirve — hay asimetría entre lo que la app **acepta para subir** y lo que **sirve**.
Fix propuesto:
```java
// Aceptar solo MIMEs válidos consistentes con detectContentType:
private static final Set<String> ALLOWED_TYPES = Set.of("image/png", "image/jpeg");
if (!ALLOWED_TYPES.contains(contentType.toLowerCase())) {...}
```
Justificación: ⚠️ — no encontré regla específica en docs, pero docs/anti-patterns.md prohíbe "Magic strings". Fuente IANA: `image/jpg` no es registrado.
```

```
HALLAZGO [PROD-10] — Producto con `null brand` se persiste como string vacía silenciosamente
Severidad: BAJA
Archivo: webapp/src/main/java/ar/edu/itba/paw/webapp/controller/PublishProductController.java:60, EditProductController.java:71
Código actual:
```java
form.getBrand() == null ? "" : form.getBrand().trim(),
```
Problema: Lógica de "normalizar brand vacío" repetida en dos controllers. Esto es **lógica de presentación de datos** mezclada con orquestación. La regla `docs/anti-patterns.md` señala "Representación inconsistente de no-existe — mezclar null, Optional.empty(), excepciones..."; acá se mezcla null y "" para el mismo concepto.
Fix propuesto:
```java
// En PublishProductForm:
public String getBrand() { return brand == null ? "" : brand.trim(); }
// O en service: normalizar una vez.
```
Justificación: - docs/anti-patterns.md "Representación inconsistente de no-existe" + docs/domain-and-layering.md (lógica fuera de controllers).
```

```
HALLAZGO [PROD-11] — `ProductServiceImpl` inyecta `UserService` y nunca lo usa
Severidad: BAJA
Archivo: services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java:55,62,67
Código actual:
```java
private final UserService userService;
// ...
public ProductServiceImpl(..., final UserService userService, ...) {
    ...
    this.userService = userService;
    ...
}
```
Problema: `grep -c "userService\." ProductServiceImpl.java` = `0`. El campo se inyecta y se almacena pero nunca se invoca. Es dependency injection dead code.
Fix propuesto:
```java
// Quitar el parámetro userService del constructor y el campo.
```
Justificación: - Buena práctica de mantenimiento; no encontré regla docs específica ⚠️.
```

```
HALLAZGO [PROD-12] — `image-gallery.tag` inyecta IDs en `onclick` JS handler sin escapado (XSS de bajo riesgo pero anti-patrón)
Severidad: BAJA
Archivo: webapp/src/main/webapp/WEB-INF/tags/image-gallery.tag:18
Código actual:
```jsp
<div class="image-gallery__thumb" onclick="showImage(${image.id})">
```
Problema: `${image.id}` se imprime directo en contexto JS sin `<c:out>` ni JSON-encode. Es un Long generado por DB → riesgo XSS real es cero, pero docs/views-and-jsp.md regla 2: "**NUNCA** imprimir datos del usuario/DB con `${var}` directo — siempre `<c:out>` para escapar HTML". `image-carousel.tag:69` usa `<c:out>` correctamente para el mismo dato; la inconsistencia es la marca de un copy-paste sin revisión.
Fix propuesto:
```jsp
<div class="image-gallery__thumb"
     data-image-id="${image.id}"
     onclick="showImage(this.dataset.imageId)">
```
Justificación: - docs/views-and-jsp.md "XSS — `<c:out>` obligatorio. Todo valor que provenga de la DB o del usuario debe imprimirse con `<c:out>`." (regla absoluta del corrector).
```

```
HALLAZGO [PROD-13] — `detail.jsp` inyecta `${sp.priceFrom}/${sp.priceTo}/${sp.amount}` dentro de un JSON-string sin escapado
Severidad: BAJA-MEDIA
Archivo: webapp/src/main/webapp/WEB-INF/views/products/detail.jsp:72
Código actual:
```jsp
<c:set var="specialPricesJson">[<c:forEach var="sp" items="${publication.effectiveSpecialPrices}" varStatus="loop"><c:if test="${not loop.first}">,</c:if>{"from":"${sp.priceFrom}","to":"${sp.priceTo}","amount":"${sp.amount}"}</c:forEach>]</c:set>
```
Problema: `sp.priceFrom` y `sp.priceTo` son `LocalDate` (controlado), `sp.amount` es `BigDecimal` (también controlado). Riesgo XSS real ahora: cero. Pero el patrón es exactamente el que `docs/views-and-jsp.md` y `docs/anti-patterns.md` señalan como "imprimir `${var}` con datos de la DB sin `<c:out>` — error grave del corrector". El equipo en líneas 213, 280, 338, 349 usa `<c:out>` correcto; acá no.
Fix propuesto: Producir el JSON desde el controller con `ObjectMapper`:
```java
mav.addObject("specialPricesJson", JsonUtils.writeOrFallback(objectMapper, specialsList, "[]"));
```
Justificación: - docs/views-and-jsp.md regla 2 (XSS) + docs/domain-and-layering.md "Views, JSP, JSTL & i18n — NO ensamblar JSON en JSP por concatenación".
```

```
HALLAZGO [PROD-14] — `detail.jsp` y `my-listings/products.jsp` setean estilos inline desde JS (`style.background`, `style.color`, `style.fontSize`)
Severidad: BAJA
Archivo: webapp/src/main/webapp/WEB-INF/views/products/detail.jsp:522-548, my-listings/products.jsp:120-156
Código actual:
```javascript
iconBg.style.background = '#fef3c7';
iconEl.className        = 'bi bi-pause-circle';
iconEl.style.color      = '#d97706';
iconEl.style.fontSize   = '2.5rem';
```
Problema: docs/guidelines.md sección "CSS Guidelines" regla 2: "Do NOT write CSS inside JSP files. Do not include `<style>` tags or inline CSS inside JSPs. All styles must live in dedicated CSS files." Setear `style.X` desde inline JS embebido en JSP es ese mismo anti-patrón. Además son HEX hardcodeados (magic colors) que no se pueden cambiar consistentemente desde el design system.
Fix propuesto:
```javascript
iconBg.classList.add('icon-bg--pause');     // background: #fef3c7 en CSS
iconEl.classList.add('icon--pause');        // color: #d97706 en CSS
```
Justificación: - docs/guidelines.md "CSS Guidelines" — todas las reglas.
```

```
HALLAZGO [PROD-15] — `EditProductForm` extiende `PublishProductForm` y dispara `@RequiredNewImages` en EditGroup por herencia transitiva — pero el flow lo "esquiva" pasando otro group
Severidad: MEDIA
Archivo: webapp/src/main/java/ar/edu/itba/paw/webapp/form/PublishProductForm.java:37 / EditProductForm.java:11
Código actual:
```java
@RequiredNewImages(groups = PublishGroup.class)
public class PublishProductForm {...}

@AtLeastOneImage(groups = EditGroup.class)
public class EditProductForm extends PublishProductForm {...}
```
Y en EditProductController.java:53: `@Validated(EditGroup.class)`.
Problema: Funciona pero es frágil: `@RequiredNewImages` queda heredado por `EditProductForm` aunque "deshabilitado" porque su `groups = PublishGroup.class`. Si alguien refactoriza y omite `@Validated(EditGroup.class)` (usa `@Valid` o `Default.class`), `EditProductForm` exigirá imágenes nuevas — un error sutil. docs/forms-and-validation.md sugiere usar grupos cuidadosamente y mantener la jerarquía mínima.
Fix propuesto: Usar composición en vez de herencia entre forms, o documentar explícitamente que `EditProductForm` jamás se valida con `PublishGroup.class`.
Justificación: - docs/forms-and-validation.md ("Decoupling validators from specific forms" + groups).
```

```
HALLAZGO [PROD-16] — `PublishProductForm.extractImages()` lanza `ImageProcessingException` (no documentada) durante el getter — efecto colateral en getter
Severidad: BAJA
Archivo: webapp/src/main/java/ar/edu/itba/paw/webapp/form/PublishProductForm.java:157-178
Código actual:
```java
public List<byte[]> getImageBytes() {
    if (imageBytes == null) {
        imageBytes = extractImages();   // ← side-effect en getter
    }
    return imageBytes;
}
private List<byte[]> extractImages() {
    ...
    for (MultipartFile file : ...) {
        try {
            result.add(file.getBytes());
        } catch (IOException ex) {
            throw new ImageProcessingException("...", ex);
        }
    }
}
```
Problema: Getters con side effect + potencial excepción no checked + caché lazy = código frágil. Si el controller llama `form.getImageBytes()` dos veces en distintos contextos, el comportamiento depende del estado del campo. Además convierte `IOException` (checked) en una excepción runtime sin que el controller lo sepa — `GlobalExceptionHandler.java` captura excepciones generales pero la específica no aparece mapeada.
Fix propuesto: Mover la extracción al controller, o exponer un método explícito `convertToBytes()` que no se llame desde un getter.
Justificación: - docs/anti-patterns.md "Excecption handling — pick the specific exception type" + general clean code.
```

```
HALLAZGO [PROD-17] — `ProductController.productDetail` tiene `productViewService.recordView(...)` en GET — efecto colateral en endpoint idempotente
Severidad: BAJA
Archivo: webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProductController.java:79
Código actual:
```java
@RequestMapping(value = "/products/{id}", method = RequestMethod.GET)
public ModelAndView productDetail(...) {
    final Product product = productService.getProductDetail(id);
    rentForm.setProductId(id);
    productViewService.recordView(id, loggedUser != null ? loggedUser.getId() : null);
    ...
}
```
Problema: HTTP GET semánticamente "safe and idempotent"; acá tiene side effect (UPSERT en `product_views`). Aceptable y común para analítica, pero docs/anti-patterns.md menciona "Domain identity for entities — separar query params de path variables". El issue es real cuando el caller hace prefetch / browser preview → genera vistas falsas. No bloqueante.
Justificación: ⚠️ — convención común, no prohibido por docs/.
```

```
HALLAZGO [PROD-18] — `RentServiceImpl.createRent` y otros métodos usan `@PreAuthorize` aunque docs/security.md lo prohíbe explícitamente
Severidad: MEDIA
Archivo: services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java:78,134,141,148,157 (fuera de scope estricto pero impacta product flow vía `/products/{id}/rent`)
Código actual:
```java
@PreAuthorize("@rentAccessHandler.canCreateRent(authentication, #productId.toString(), #renterId.toString())")
public Rent createRent(...)
```
Problema: docs/security.md "Anti-patterns flagged by the cátedra: Mixed `@PreAuthorize` + `requestMatchers` — pick one." y "Do not put `@PreAuthorize` in services. Authorization belongs at the web boundary." El equipo eligió la primera opción (matchers en WebAuthConfig) pero también pobló `@PreAuthorize` en services. Doble régimen → ambigüedad.
Fix propuesto: Pasar `rentAccessHandler.canCreateRent(...)` como matcher en WebAuthConfig (similar a `/rents/{rentId}`), y quitar el `@PreAuthorize` del servicio.
Justificación: - docs/security.md "ACL — single source of truth" + "Anti-patterns flagged by the cátedra".
```

```
HALLAZGO [PROD-19] — `ProductController.productDetail` invoca `productService.getProductDetail` y luego pasa el `Product` a la vista; la vista llama `${publication.defaultPrice.amount}` que requiere que el service haya populado el `@Transient` — acoplamiento implícito entre service y view
Severidad: MEDIA
Archivo: webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProductController.java:81-82, products/detail.jsp:247
Código actual:
```java
final Product product = productService.getProductDetail(id);
// ...
mav.addObject("publication", product);
```
JSP:
```jsp
defaultPrice="${publication.defaultPrice.amount}"
```
Problema: Solo `getProductDetail(...)` hidrata `defaultPrice`/`effectiveSpecialPrices`. `getProductById(...)` solo hidrata `effectivePrice` (línea 81). Si en futuro alguien refactoriza `productDetail` para usar `getProductById`, el JSP rompe en runtime con NPE. **El contrato entre service y view vive sólo como convención no documentada**.
Fix propuesto: Usar un DTO específico para detail (ProductDetailDTO con effective/default/specials/images) y eliminar los `@Transient` del modelo.
Justificación: - docs/domain-and-layering.md "DTOs / View Models — DTOs deben estar fully ready para ser consumidos por la view; deben tener todos los datos pre-computados".
```

```
HALLAZGO [PROD-20] — `ProductImagesJdbcDao` queda en uso (es `@Repository`) aunque docs/architecture.md indica migración JPA en marcha; coexisten ProductImagesJdbcDao (JDBC) + ImageJpaDao (JPA `@Primary`) + ProductJpaDao
Severidad: BAJA
Archivo: persistence/src/main/java/ar/edu/itba/paw/persistence/ProductImagesJdbcDao.java
Problema: docs/architecture.md ("Persistence") describe esta migración como en curso; `ProductImagesJdbcDao.findByProductIds` (línea 89) carga `Image(id, null)` con bytes null porque solo necesita el id — está bien para el list-view, pero hay 2 patrones de persistencia conviviendo en el mismo dominio (product_images JDBC, image JPA). Recordatorio de deuda técnica, no defecto funcional.
Justificación: ⚠️ — docs/architecture.md menciona migración progresiva.
```

```
HALLAZGO [PROD-21] — `ProductImageServiceImpl.syncImages` ordena operaciones inseguro: borra del join table ANTES de borrar el image — si la transacción se rompe entre `productImageDao.removeFromProduct` y `imageService.deleteByIds`, queda orphan
Severidad: MEDIA
Archivo: services/src/main/java/ar/edu/itba/paw/services/ProductImageServiceImpl.java:39-67
Código actual:
```java
@Transactional
public List<Long> syncImages(final Long productId, final List<Long> existingOrder, final List<byte[]> newImageBytes) {
    final List<Long> current = productImageDao.getImageIdsByProductId(productId);
    final Set<Long> keepIds = ...;
    final List<Long> toDelete = current.stream().filter(...).collect(...);

    if (!toDelete.isEmpty()) {
        productImageDao.removeFromProduct(productId, toDelete);   // borra join
    }
    if (existingOrder != null && !existingOrder.isEmpty()) {
        productImageDao.setOrder(productId, existingOrder);
    }
    final List<Long> newImageIds = new ArrayList<>();
    if (newImageBytes != null && !newImageBytes.isEmpty()) {
        ...
    }
    if (!toDelete.isEmpty()) {
        imageService.deleteByIds(toDelete);    // borra images
    }
    ...
}
```
Problema: Hay un caso real de incoherencia: si la imagen está enlazada con OTRA tabla (por ejemplo `image_access` row, o estaba como `Image.protected = true`), `imageService.deleteByIds(toDelete)` puede fallar por FK no-cascadea o por triggers, dejando filas en `images` huérfanas del producto pero existentes. Más relevante: si Hibernate decide reordenar la flush por el `OrderColumn` annotation en `Product.images`, este orden puede generar conflicto. La función está marcada `@Transactional` así que un rollback la cubre — OK. Pero la **lógica de "primero quitar del join, luego eliminar las filas"** es razonable solo bajo asunción de single-owner; documentar.
Fix propuesto: Documentar el invariante "una image solo pertenece a un product" o introducir reference counting.
Justificación: ⚠️ — no encontré regla específica.
```

```
HALLAZGO [PROD-22] — Tests de ProductServiceImpl usan `Mockito.lenient()` en setup — ocultan dependencias no usadas
Severidad: BAJA
Archivo: services/src/test/java/ar/edu/itba/paw/services/ProductServiceImplTest.java:95
Código actual:
```java
Mockito.lenient().when(priceService.getEffectivePricesMap(
        Mockito.anyCollection(), Mockito.any(LocalDate.class)))
        .thenReturn(price != null ? Map.of(productId, price) : Collections.emptyMap());
```
Problema: docs/testing.md "Strict stubs and `lenient()`": «Avoid lenient stubs as the default — they hide stale code.» Acá se usa porque el helper `mockAssemble` se reusa entre tests que sí necesitan el stub y otros que no. Es justificado por reuso, pero suma deuda de tests difíciles de mantener.
Justificación: - docs/testing.md "Strict stubs and `lenient()`".
```

```
HALLAZGO [PROD-23] — `EditProductController.saveEdit` llama a `getOwnedProduct(...)` para validar ownership y luego invoca `productService.updateProduct(...)` que ADENTRO llama `getOwnedProduct(...)` otra vez
Severidad: BAJA
Archivo: webapp/src/main/java/ar/edu/itba/paw/webapp/controller/EditProductController.java:57 + ProductServiceImpl.java:208
Código actual:
```java
// Controller (línea 57)
final Product product = productService.getOwnedProduct(id, loggedUser.getId());
if (errors.hasErrors()) { return editView(product, id, form); }
productService.updateProduct(id, loggedUser.getId(), ...);   // ← updateProduct vuelve a llamar getOwnedProduct

// Service (línea 208 inside updateProduct)
final Product product = getOwnedProduct(productId, userId);
```
Problema: Ownership y carga full de detail se hace **dos veces**: una en el controller para tener `product` disponible si hay errors (`editView(product, id, form)`), otra dentro del service. Performance impact moderado (N+1 sobre el mismo producto), y duplicación de la garantía. La regla docs/security.md: "Pattern: a `findOwnedByX(resourceId, userId)` method in the service that throws ResourceNotFoundException or ForbiddenException. The controller never branches on ownership." Acá el controller llama `getOwnedProduct` solo para usar el `product` retornado en caso de error — está bien semánticamente, pero el doble fetch es ineficiente.
Fix propuesto: Cachear el `Product` retornado por el primer `getOwnedProduct` y pasarlo al service, o introducir un endpoint que retorne el product como parte del resultado del update.
Justificación: - docs/guidelines.md "Data Access & Performance — Avoid N+1 query patterns".
```

```
HALLAZGO [PROD-24] — `EditProductController.editForm` redirige a `editView(product, id, form)` pero nunca registra log de "edit form shown"; los logs de `ProductServiceImpl` son útiles pero el track de "usuario entró al edit" no existe
Severidad: BAJA (observación)
Archivo: webapp/src/main/java/ar/edu/itba/paw/webapp/controller/EditProductController.java:43-49
Observación: docs/logging.md sugiere logs `INFO` para "Mutaciones y cambios de estado", no para GET. Ningún defecto, pero observable por contraste con otros controllers (e.g. AdminController loguea acciones admin).
Justificación: ⚠️ — no requerido.
```

```
HALLAZGO [PROD-25] — `image-carousel.tag` y `image-gallery.tag` repiten `pageContext.request.contextPath` directamente con `${ctx}` en src de img — debería usar `<c:url>`
Severidad: BAJA
Archivo: webapp/src/main/webapp/WEB-INF/tags/image-carousel.tag:11,30,37 + image-gallery.tag:6,21
Código actual:
```jsp
<c:set var="ctx" value="${pageContext.request.contextPath}" />
...
<img src="${ctx}/images/${images[0].id}" ... />
```
Problema: docs/anti-patterns.md "Severidad error grave: Hardcodear `${pageContext.request.contextPath}/...` en lugar de `<c:url>` (es la opción 'menos mala' pero `<c:url>` es la canónica)."
Fix propuesto:
```jsp
<c:url var="imgUrl" value="/images/${images[0].id}"/>
<img src="${imgUrl}" ... />
```
Justificación: - docs/views-and-jsp.md "`<c:url>` para todos los recursos y URLs" + docs/anti-patterns.md.
```

```
HALLAZGO [PROD-26] — `ProductController.productDetail` no valida que `reviewPage` sea >= 1; un usuario puede pasar `?page=-5` y dispararía paginación con offset negativo
Severidad: BAJA
Archivo: webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProductController.java:76,87
Código actual:
```java
@RequestParam(value = "page", defaultValue = "1") final int reviewPage)
...
mav.addObject("reviews", reviewService.getReviewViewsByProduct(id, reviewPage, REVIEW_DATE_FORMATTER));
```
Problema: docs/pagination-and-search.md "Query parameter validation (GET): Page out of range → clamp to nearest valid page (1 or totalPages). Page negative or non-numeric → fall back to page 1 (do not 500)." Falta clamp. El service quizás clamp internamente — no verifiqué — pero el controller debería hacerlo siempre.
Fix propuesto:
```java
final int page = reviewPage < 1 ? 1 : reviewPage;
```
Justificación: - docs/pagination-and-search.md "Query parameter validation (GET)".
```

```
HALLAZGO [PROD-27] — `MyListingsController.myListings` no clampa `pageNumber` y pasa pageNumber crudo a `getProductsByProvider`
Severidad: BAJA
Archivo: webapp/src/main/java/ar/edu/itba/paw/webapp/controller/MyListingsController.java:30
Código actual:
```java
@RequestParam(value = "page", defaultValue = "1") final int pageNumber) {
    final Page<Product> page = productService.getProductsByProvider(loggedUser.getId(), pageNumber);
```
Problema: igual que PROD-26 — el service sí clampa (`getProductsByProvider`, línea 161: `final int page = pageNumber >= 1 ? pageNumber : 1;`), pero ese clamp tira la información de "el usuario pidió -5". Aceptable, pero docs/pagination-and-search.md aconseja **hacer el clamp explícito en el controller** para que el feedback (no 500) sea visible.
Justificación: - docs/pagination-and-search.md "Query parameter validation (GET)".
```

```
HALLAZGO [PROD-28] — `Image.bytes` está protegido por `@NotNull` pero el RowMapper en `ImageJdbcDao` mapea `bytes` con `rs.getBytes("bytes")` que puede devolver null si la columna está vacía
Severidad: BAJA
Archivo: persistence/src/main/java/ar/edu/itba/paw/persistence/ImageJdbcDao.java:29-34 + models/Image.java:20-22
Código actual:
```java
@Column(nullable = false)
@NotNull
private byte[] bytes;
```
y en JdbcDao:
```java
new Image(rs.getLong("id"), rs.getBytes("bytes"), rs.getBoolean("protected"))
```
Problema: Si la DB devuelve `null` en bytes (no debería pero el schema permite SQL NULL en un edge case anterior a la migración), `Image` se construye con `@NotNull` violado. Pero como Hibernate no valida en build manual, queda silencioso. No bloqueante.
Justificación: ⚠️ — schema NOT NULL ya cubre.
```

```
HALLAZGO [PROD-29] — `ProductServiceImpl.createProduct` lanza `IllegalArgumentException("A product requires at least one image")` aunque el form validator `@RequiredNewImages` ya garantizó eso
Severidad: BAJA
Archivo: services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java:183-186
Código actual:
```java
@Transactional
public Product createProduct(..., final List<byte[]> imageBytes, ...) {
    if (imageBytes == null || imageBytes.isEmpty()) {
        LOGGER.warn("Product creation rejected providerId={}: no images", userId);
        throw new IllegalArgumentException("A product requires at least one image");
    }
```
Problema: docs/forms-and-validation.md "Controllers must rely on @Valid and must not duplicate validation logic. Services may assume that input coming from forms is already validated. Sin embargo, cuando una regla de negocio es crítica para consistencia del dominio, el método para validarla debe vivir en la capa de servicio". Defensa razonable, pero `IllegalArgumentException` no tiene mapeo en `GlobalExceptionHandler` salvo el catch-all → 500. Si la validación falla en service (no debería), el usuario ve 500 con stack trace.
Fix propuesto: usar excepción de dominio (`InvalidProductException`) con mapeo a 400 en GlobalExceptionHandler.
Justificación: - docs/forms-and-validation.md + docs/anti-patterns.md "Exception handling — pick the specific exception type".
```

```
HALLAZGO [PROD-30] — `ImageController.detectContentType` lee magic bytes pero ignora SVG (XSS vector si fuera aceptado) — solo aceptable porque ProductImagesValidator ya restringe a PNG/JPEG; no es bug pero documentación útil
Severidad: BAJA (observación)
Archivo: webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ImageController.java:51-74
Observación: Defensa en profundidad: `detectContentType` devuelve `APPLICATION_OCTET_STREAM` para SVG (que comienza con `<?xml` o `<svg`), lo cual previene que el browser interprete contenido subido como SVG ejecutable. Bien.
Justificación: - docs/anti-patterns.md / OWASP Image Upload best practices.
```

```
HALLAZGO [PROD-31] — `Price.toString()` imprime `productId` indirectamente vía `product.getId()` que puede disparar lazy-load → NPE potencial si se loguea fuera de tx
Severidad: BAJA
Archivo: models/src/main/java/ar/edu/itba/paw/models/Price.java:86-89
Código actual:
```java
@Override
public String toString() {
    return "Price{id=" + id + ", productId=" + (product != null ? product.getId() : null) + ", amount=" + ...;
}
```
Problema: `Price.product` es `@ManyToOne(fetch = FetchType.LAZY, optional = false)`. Si se loguea un `Price` fuera de la sesión Hibernate (e.g. en `@Async`), invocar `product.getId()` dispara una `LazyInitializationException`. Cubierto por que getId() en muchos casos lo entrega el proxy sin hidratación, pero depende del id stored on the proxy.
Justificación: ⚠️ — convención común de Hibernate; no es un bug per se.
```

```
HALLAZGO [PROD-32] — `EditProductController.saveEdit` form binding usa `modelAttribute="publishForm"` pero la clase Java es `EditProductForm` — funciona pero es confuso
Severidad: BAJA (style)
Archivo: webapp/src/main/java/ar/edu/itba/paw/webapp/controller/EditProductController.java:53,87,135
Código actual:
```java
@Validated(EditGroup.class) @ModelAttribute("publishForm") final EditProductForm form
...
mav.addObject("publishForm", form);  // ← attribute name is "publishForm"
```
Problema: La JSP `editProduct.jsp:45` también usa `modelAttribute="publishForm"`. Esto es una herencia de cuando solo existía `PublishProductForm`; al introducir el subtipo, no renombraron. No es bug — Spring permite el alias — pero confunde mantenimiento.
Justificación: ⚠️ — convención local; docs/forms-and-validation.md sugiere "The string in `@ModelAttribute("formName")` must match the modelAttribute of `<form:form modelAttribute="formName">` in the JSP." Eso se cumple, solo la nomenclatura es heredada.
```

```
HALLAZGO [PROD-33] — `Currency.getDisplayName()` retorna "USD $" / "ARS $" / "EUR €" con SÍMBOLO DUPLICADO (símbolo $ embebido en displayName y luego currency.getSymbol() suelto)
Severidad: BAJA
Archivo: models/src/main/java/ar/edu/itba/paw/models/enums/Currency.java:4-6
Código actual:
```java
USD("usd", "USD $", "US$"),
ARS("ars", "ARS $", "AR$"),
EUR("eur", "EUR €", "EUR€");
```
Problema: `displayName` contiene el símbolo `$/€` embebido. La JSP `product-details-fields.tag:49` accede a `enum.currency.${fn:toLowerCase(publishForm.currency)}` (i18n key); pero si alguien usa `${currency.displayName}` ve "USD $" — el `$` aparece duplicado en contextos donde luego se concatena con `${publication.effectivePrice.currency.symbol}` ("US$"). Es la causa de tags como `compactSymbols` (calendar.tag:259) que **deshacen** la redundancia con un mapping JS. Code smell.
Fix propuesto:
```java
USD("usd", "Dólares estadounidenses", "US$"),  // displayName SIN símbolo
```
Justificación: - docs/anti-patterns.md "Representación inconsistente" + docs/views-and-jsp.md i18n (cada locale rinde su propio formato).
```

```
HALLAZGO [PROD-34] — `WebAuthConfig` no permite el envío manual de status `DELETED` a usuarios autenticados — el `EditProductController.updateStatus` permite que cualquier usuario autenticado borre productos por POST si supera el `getOwnedProduct` (que sí valida ownership)
Severidad: BAJA (cubierto por service)
Archivo: webapp/src/main/java/ar/edu/itba/paw/webapp/controller/EditProductController.java:85-103
Observación: El POST `/products/{id}/status` queda autenticado (anyRequest().hasAnyRole("USER","ADMIN")). El ownership check en `productService.updateStatus → getOwnedProduct` (ProductServiceImpl:266) protege correctamente. No es bug — solo se observa que **toda la seguridad de la transición de estado vive en una sola línea del service**. Buen patrón.
Justificación: - docs/security.md "Ownership — service-level pattern".
```

---

## RESUMEN PRODUCT MGMT

```
Total: 34 hallazgos (1 CRÍTICA, 3 ALTAS, 8 MEDIAS, 21 BAJAS) + 1 OBSERVACIÓN
Observaciones: 1 (PROD-17, PROD-24, PROD-30, PROD-34 categorizados como observaciones de bajo riesgo)
Archivos limpios (sin issues): 
  - services/src/main/java/ar/edu/itba/paw/services/ProductImageServiceImpl.java (PROD-21 es observación)
  - persistence/src/main/java/ar/edu/itba/paw/persistence/ProductImagesJdbcDao.java (PROD-20 es observación)
  - models/src/main/java/ar/edu/itba/paw/models/SpecialPriceView.java
  - models/src/main/java/ar/edu/itba/paw/models/enums/Category.java
  - models/src/main/java/ar/edu/itba/paw/models/enums/Condition.java
  - models/src/main/java/ar/edu/itba/paw/models/enums/Size.java
  - models/src/main/java/ar/edu/itba/paw/models/enums/ProductStatus.java
  - service-contracts/src/main/java/ar/edu/itba/paw/services/dto/*.java
  - webapp/src/main/java/ar/edu/itba/paw/webapp/form/UpdateProductStatusForm.java
  - webapp/src/main/java/ar/edu/itba/paw/webapp/validation/groups/PublishGroup.java
  - webapp/src/main/java/ar/edu/itba/paw/webapp/validation/groups/EditGroup.java

Archivos con issues:
  - webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebAuthConfig.java (PROD-01, PROD-03)
  - webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ImageController.java (PROD-01)
  - webapp/src/main/java/ar/edu/itba/paw/webapp/auth/ImageAccessHandler.java (PROD-04, PROD-05)
  - webapp/src/main/java/ar/edu/itba/paw/webapp/controller/EditProductController.java (PROD-02, PROD-06, PROD-10, PROD-23, PROD-32)
  - webapp/src/main/java/ar/edu/itba/paw/webapp/controller/PublishProductController.java (PROD-10)
  - webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProductController.java (PROD-17, PROD-19, PROD-26)
  - webapp/src/main/java/ar/edu/itba/paw/webapp/controller/MyListingsController.java (PROD-27)
  - webapp/src/main/java/ar/edu/itba/paw/webapp/form/PublishProductForm.java (PROD-16)
  - webapp/src/main/java/ar/edu/itba/paw/webapp/form/EditProductForm.java (PROD-15)
  - webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/ProductImagesValidator.java (PROD-09)
  - services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java (PROD-11, PROD-29)
  - services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java (PROD-18)
  - services/src/test/java/ar/edu/itba/paw/services/ProductServiceImplTest.java (PROD-22)
  - models/src/main/java/ar/edu/itba/paw/models/Product.java (PROD-07, PROD-08)
  - models/src/main/java/ar/edu/itba/paw/models/Price.java (PROD-31)
  - models/src/main/java/ar/edu/itba/paw/models/enums/Currency.java (PROD-33)
  - webapp/src/main/webapp/WEB-INF/views/products/detail.jsp (PROD-13, PROD-14)
  - webapp/src/main/webapp/WEB-INF/views/my-listings/products.jsp (PROD-14)
  - webapp/src/main/webapp/WEB-INF/tags/image-gallery.tag (PROD-12, PROD-25)
  - webapp/src/main/webapp/WEB-INF/tags/image-carousel.tag (PROD-25)
```

## Hallazgos críticos resumen rápido
1. **PROD-03 CRÍTICA**: CSRF disabled — todos los POST de la feature expuestos a CSRF.
2. **PROD-01 ALTA**: `/images/**` permitAll + `@PreAuthorize` mezcla matchers con method-security (docs/security.md prohibido).
3. **PROD-02 ALTA**: `updateStatus` no valida transiciones permitidas; admite cualquier `ProductStatus` enum.
4. **PROD-06 ALTA**: `IllegalStateException` lanzada desde controller con lógica de invariante de dominio.
