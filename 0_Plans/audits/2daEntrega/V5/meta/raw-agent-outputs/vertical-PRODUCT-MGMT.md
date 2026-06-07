# Vertical Audit — PRODUCT MANAGEMENT

Auditor: forensic single-agent pass (vertical slice).
Repo: `paw-2026a-10` · branch `main` · commit `d005ce61`.
Scope: publish / edit / replicate / image / detail+quote stack (controllers → forms/validators → services → DAOs → JPA model → JSPs/tags/JS).

---

## ⚡ RE-VERIFICACIÓN CONTRA CÓDIGO ACTUAL (2026-06-07)

| ID | Finding | Veredicto |
|----|---------|-----------|
| M-PMG-02 | `editProduct.jsp`/`replicateProduct.jsp` con EL crudo en `data-image-ids` | **STALE** — ambos usan `data-image-ids="<c:out value='${imageIdsJson}'/>"` |
| A-PMG-01 | IDOR en `replicateProduct` — `copyImages` sin validar ownership de imageIds | **ABIERTO** — `ProductServiceImpl.replicateProduct` pasa `sourceImageIds` del form directo a `imageService.copyImages()` sin verificar que pertenezcan al `sourceProductId` → **ESTADO.md: A-PMG-01** |
| V-PMG-05 | `image-gallery.tag:18` `onclick="showImage(${image})"` sin `<c:out>` | **RIESGO NIL** — `image` es `Long` (número); no puede inyectar script. Violación de convención `<c:out>` pero sin impacto real. No se registra en ESTADO.md. |

---

Prefijos: S(eguridad) · L(ógica) · A(rquitectura) · M(odelo) · V(istas) · T(ests) · B(ase de datos) · C(onfig) · I(dioma/i18n).

---

## Resumen ejecutivo

Stack de Product Management con **buena higiene general** post-V4: ownership migrado a `@PreAuthorize` declarativo (`ProductAccessHandler`), magic bytes ya viven en `ImageService.detectContentType` (reincidencia TP1 cerrada), `validateSizeForCategory` correctamente en service, validators custom completos para precios especiales / availability / delivery spots, paginación 1+1 (`findByProvider` / `findByCriteria`), `@Transactional` correcto en todo método mutador del service, sin scriptlets de código en JSPs, sin `<style>` inline, sin `SecurityContextHolder` en services ni controllers de este vertical.

Pendientes reales para entrega: **1 ALTA** (replicate no valida que las imágenes "kept" pertenezcan al producto fuente — IDOR de imágenes que el dueño puede explotar para clonar fotos ajenas en su propio listing), **3 MEDIAS** (XSS defensivo en `${img.id}` dentro de JSON inline en edit/replicate JSP, accept MIME mismatch (form acepta `image/png,image/jpeg` pero el validador permite también `image/jpg`), código muerto / overload redundante `Product.updateProduct` con parámetro `status` que el caller siempre vuelve a leer), **6 BAJAS** (RowMapper/build wart, comentarios obsoletos, etc.).

Reincidencias TP1 verificadas resueltas: A-01 (magic bytes en service), A-11 (ownership @PreAuthorize), M-34 (raw EL JSON), C-01 (provider.enabled guard en detail).

---

## Hallazgos

### A-PMG-01 — Replicate no verifica que `existingImageOrder[]` pertenezca al producto fuente — **ALTA**

- **Archivo:** `services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java:847-852` (impl) · `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ReplicateProductController.java:43-71` (controller) · `webapp/src/main/java/ar/edu/itba/paw/webapp/form/EditProductForm.java:18-23` (form field).
- **Patrón:** El form de réplica acepta una lista arbitraria de `existingImageOrder[]` (IDs `Long`). El controller la pasa tal cual a `productService.replicateProduct(...)`. En el service, el loop `for (final Long imageId : sourceImageIds) { imageService.findById(imageId).ifPresent(img -> keptBytes.add(img.getBytes())); }` materializa los bytes de **cualquier** `Image` que exista en la BD, sin chequear `productImageDao.getImageIdsByProductId(sourceProductId).contains(imageId)`.
- **Impacto:** un proveedor con permiso sobre el source `S` (gateado por `@PreAuthorize("@productAccessHandler.isOwner(authentication, #id)")`) puede inyectar IDs de imágenes que pertenecen a productos de **otros** proveedores; el resultado es un producto nuevo, propiedad del atacante, con fotos clonadas de listings ajenos. Las fotos públicas ya son visibles vía `/images/{id}` (permitAll) — el daño real es **suplantación / abuso de marca** (clonado de catálogo, no exfiltración pura). Si el ID corresponde a una imagen **protegida** (`isProtected=true`), `imageService.findById` (vs `findViewableById`) **NO** chequea el flag, así que los bytes protegidos también se copian — bypass de la ACL de `ImageService.findViewableById`.
- **Fuente normativa:** `docs/security.md` ("Ownership — declarative at the web boundary" + "Per-resource access control uses @PreAuthorize... backed by access-handler beans"); `docs/correcciones-cohorte.md §3.1 #2` ("Validación de ownership manual en controllers — Grupos 1, 3, 5, 8, 9, 10, 11"); `docs/anti-patterns.md` ("Validación de ownership manual en controllers").
- **Fix sugerido:** en `ProductServiceImpl.replicateProduct`, antes del loop, llamar `productImageService.getImageIdsByProductId(sourceProductId)` y filtrar `sourceImageIds.retainAll(validIds)`. Validador opcional `@ValidExistingImageOrderForSource` que reciba el sourceId + lista y rechace IDs ajenos al producto.

### M-PMG-02 — `${img.id}` raw EL dentro de `<script type="application/json">` en edit/replicate — **MEDIA**

- **Archivo:** `webapp/src/main/webapp/WEB-INF/views/edit/editProduct.jsp:60` · `webapp/src/main/webapp/WEB-INF/views/replicate/replicateProduct.jsp:60`.
- **Patrón:** `<script id="edit-image-data" type="application/json">[<c:forEach var="img" items="${publication.images}" varStatus="s">${img.id}<c:if test="${!s.last}">,</c:if></c:forEach>]</script>`. `img.id` es `Long` controlado por la app (siempre numérico), por lo que **no es XSS explotable hoy**, pero rompe la regla "todo EL en cuerpo HTML / `<script>` va envuelto en `<c:out>`" que es exactamente la que dejaron pendiente como defensa en profundidad para `M-34` (ya marcado y arreglado en `detail.jsp`/`availability.jsp`).
- **Fuente normativa:** `docs/views-and-jsp.md` ("XSS — `<c:out>` obligatorio: Imprimir `${user.name}` o `${product.description}` directo permite a un atacante inyectar `<script>...`. **Todo** valor que provenga de la DB o del usuario debe imprimirse con `<c:out>`."); `0_Plans/audits/2daEntrega/ESTADO.md` línea 76 (M-34 cerrado con la misma técnica).
- **Fix sugerido:** mismo patrón que M-34 — `<c:set var="imgIds"><c:forEach ...>"<c:out value='${img.id}'/>"...</c:forEach></c:set>` o, mejor, pasar el array por `data-image-ids="<c:out value='...'/>"` y parsearlo desde el JS en lugar de inyectarlo crudo.

### M-PMG-03 — `ProductImagesValidator` acepta `image/jpg` pero el `<input accept>` solo acepta `image/png,image/jpeg` — **MEDIA**

- **Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/ProductImagesValidator.java:43-45` (acepta `image/png` · `image/jpeg` · `image/jpg`) vs `webapp/src/main/webapp/WEB-INF/tags/image-upload.tag:20` (`safeAccept` default `"image/png,image/jpeg"`).
- **Patrón:** divergencia de contrato entre validador server-side y el `<input accept>` del cliente. El validator es más permisivo (tres MIME types) que el `accept`. El MIME `image/jpg` no es un tipo oficial; aceptarlo solo le da overhead al validador sin que el usuario lo pueda llegar a generar desde el formulario normal — solo se dispara con un POST construido a mano. No es bug per se, es una **divergencia de surface area** que sugiere que el autor del validator no se acordaba que `image/jpg` no es un MIME canónico (los .jpg los envían los browsers como `image/jpeg`).
- **Fuente normativa:** `docs/forms-and-validation.md` ("Si una constraint es enforced por un form validator, el service asume que el input ya es válido y no re-checkea") — la inconsistencia genera dos contratos para el "mismo" rule.
- **Fix sugerido:** alinear: el validator acepta solo `image/png` y `image/jpeg`; quitar el alias `image/jpg`. Además, ya que la validación por magic bytes vive en `ImageService.detectContentType` y `Spring Security` setea `X-Content-Type-Options: nosniff`, lo correcto es validar el MIME **leyendo los magic bytes** en el validator (reusar `ImageService.detectContentType`) y no confiar en el `getContentType()` del `MultipartFile` (que es controlable por el atacante en el `Content-Type` del part).

### M-PMG-04 — `ProductService.updateProduct` recibe parámetro `status` que el caller siempre re-lee del DB — **MEDIA**

- **Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/EditProductController.java:71` (`product.getStatus()`) · `services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java:313` (parámetro `final ProductStatus status`) · `:325` (`productDao.updateProduct(... status)`).
- **Patrón:** el formulario de edición **no expone el campo `status`** (es `UpdateProductStatusForm`, otro endpoint distinto: `POST /products/{id}/status`). El controller hace `productService.getProductDetail(id)` solo para extraer `product.getStatus()` y volver a pasarlo sin cambio. Resultado: cada `UPDATE Product p SET ... p.status = :status WHERE p.id = :id` reescribe el mismo valor de status. El status real lo cambia `updateStatus(...)` aparte. El parámetro es **muerto**: borrarlo del contrato del service + DAO y dejar que el UPDATE no toque `status`. Bonus: ahora el controller no necesita el `getProductDetail` carísimo para una sola lectura.
- **Fuente normativa:** `docs/architecture.md` (Single Source of Truth: "Every business rule must have a single authoritative implementation"); `docs/anti-patterns.md` (controllers que cargan agregados innecesarios).
- **Fix sugerido:** sacar `ProductStatus status` del signature de `ProductService.updateProduct` y de `ProductDao.updateProduct`. El JPQL pasa a `UPDATE Product p SET p.title=..., p.location=..., p.condition=..., p.size=..., p.brand=..., p.gender=..., p.category=...,p.description=... WHERE p.id = :id`. El `getProductDetail` del controller queda solo si necesita `defaultPrice`/`specials` para el reconcile (`updateProduct` ya lo vuelve a cargar internamente, así que también es eliminable).

### V-PMG-05 — `image-gallery.tag` y `image-carousel.tag` interpolan `${image.id}` directo dentro de JS — **BAJA**

- **Archivo:** `webapp/src/main/webapp/WEB-INF/tags/image-gallery.tag:18` (`onclick="showImage(${image.id})"`) · `webapp/src/main/webapp/WEB-INF/tags/image-carousel.tag:69` (`var carouselImages = [<c:forEach ...><c:out value="${image.id}"/>...]`).
- **Patrón:** `image-carousel.tag:69` ya usa `<c:out>` (correcto). `image-gallery.tag:18` inyecta `${image.id}` crudo en el atributo `onclick=` (handler JS). El valor es numérico (`Long` desde JPA), pero por la misma regla de defensa en profundidad de M-34/M-PMG-02 debería ser `<c:out value='${image.id}'/>` o, mejor, migrar a `data-image-id="..."` + listener delegado.
- **Fuente normativa:** `docs/views-and-jsp.md` ("XSS — `<c:out>` obligatorio").
- **Fix sugerido:** reemplazar `onclick="showImage(${image.id})"` por `data-image-id="<c:out value='${image.id}'/>"` y vincular el listener desde el JS del carousel (ya tiene scope global `showImage`). Coherente con la estrategia del enhancer en el resto del proyecto (`data-*` + delegated listener).

### A-PMG-06 — `imageService.findById` se usa como bypass de `findViewableById` para extraer bytes en `replicateProduct` — **BAJA** (degradado de A-PMG-01)

- **Archivo:** `services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java:850`.
- **Patrón:** `imageService.findById(imageId).ifPresent(img -> keptBytes.add(img.getBytes()))` lee bytes sin pasar por la ACL de `findViewableById` (que es el método con el guard `protected` + grants). Mientras A-PMG-01 esté abierto, este es el vector. Si se aplica el fix de A-PMG-01 (filtrar por ids del source product), este finding cae solo porque las imágenes del source son por contracto siempre lecturables por el owner del source (que `@PreAuthorize` ya validó).
- **Fuente normativa:** `docs/security.md` ("Per-resource access control uses... access-handler beans").
- **Fix sugerido:** ver A-PMG-01.

### A-PMG-07 — `productService.getProductDetail(id)` en `ReplicateProductController.submitReplicate` para descartar — **BAJA**

- **Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ReplicateProductController.java:47`.
- **Patrón:** `final Product source = productService.getProductDetail(id);` se calcula incluso cuando `errors.hasErrors()` es falso. Si hay errores el `source` se usa para re-renderizar (correcto); cuando NO hay errores, el `source` queda sin usar y se llama `replicateProduct(id, ...)` que internamente vuelve a leer `productDao.findById(sourceProductId)`. Doble lectura del agregado en el happy path.
- **Fuente normativa:** `docs/guidelines.md` ("Data Access & Performance — fetch all required data in a single query").
- **Fix sugerido:** mover la carga adentro del `if (errors.hasErrors())` (igual que ya hace `EditProductController.saveEdit`, que también podría mejorar).

### M-PMG-08 — `Product.updateProduct` reload final `return getProductById(productId)` despierta rating subqueries — **BAJA**

- **Archivo:** `services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java:383`.
- **Patrón:** `updateProduct` retorna `getProductById(productId)` que dispara hydration completo (`getEffectivePricesMap` + `findByProductId` imágenes + `findActiveByProductId` delivery spots + `hydrateRating`). El único caller (`EditProductController.saveEdit`) descarta el return — redirige a `/my-listings`. Mismo patrón ya señalado y corregido en `createProduct` (líneas 299-304 con comentario justificándolo) y `updateStatus` (`:411-415`).
- **Fuente normativa:** patrón ya internalizado en este mismo archivo (`createProduct` lo justifica explícitamente).
- **Fix sugerido:** cambiar `updateProduct` a `void` (o devolver el shell ya cargado en `managed`) sin re-llamar `getProductById`.

### V-PMG-09 — `<img alt="${i18nSize}">` y atributos i18n bien resueltos, pero `c:out` faltante en `${effectiveAvailabilityFrom} – ${effectiveAvailabilityTo}` — **BAJA**

- **Archivo:** `webapp/src/main/webapp/WEB-INF/views/products/detail.jsp:353`.
- **Patrón:** `<paw:product-attribute label="${availLabel}" value="${effectiveAvailabilityFrom} – ${effectiveAvailabilityTo}" .../>`. El `value` lo pasa el controller pre-formateado (`PICKUP_TIME_FORMATTER`, siempre 5 chars `HH:mm`), y el tag `product-attribute.tag:35` lo termina envolviendo en `<c:out value="${value}"/>` (correcto). Defendido. Listo como BAJA solo por la misma defensa en profundidad: cuando se inicializan strings que se concatenan con un literal y se pasan a otro tag, sumar `<c:out>` en el call site evita que en el futuro alguien cambie el tag para imprimir crudo.
- **Fuente normativa:** `docs/views-and-jsp.md` ("XSS — `<c:out>` obligatorio").
- **Fix sugerido:** opcional. Si se prefiere, formatear en JSP con `<fmt:formatDate>` y pasar el value pre-concatenado por `<c:out>`.

### M-PMG-10 — `Image.getBytes()` clona el array en cada lectura — **BAJA** (rendimiento)

- **Archivo:** `models/src/main/java/ar/edu/itba/paw/models/Image.java:40`.
- **Patrón:** `public byte[] getBytes() { return bytes == null ? null : bytes.clone(); }`. Defensive copy correcto desde la perspectiva de inmutabilidad. Pero ese `bytes.clone()` se dispara una vez por request en `ImageController.getImage` (líneas 38-43) — dobla el costo en memoria de toda transferencia de imagen y se hace inmediatamente antes de `parseMediaType` que vuelve a leer headers. Bytes son inmutables a nivel JPA (no se reescriben), así que es defensa contra mutación que en la práctica no ocurre. En blob de 10 MB es ~10 MB de alloc/GC innecesario por request.
- **Fuente normativa:** `docs/guidelines.md` (performance / N+1).
- **Fix sugerido:** dejar el getter raw (`return bytes;`) y, si preocupa, exponer `getBytesCopy()` como helper opcional. Documentar que `bytes` es inmutable por convención.

### B-PMG-11 — `product_views` UNIQUE constraint nuevo (V36) vs `ProductViewDao.save` sin upsert — referencia a M-01 — informativo

- **Archivo:** `persistence/src/main/resources/db/migration/V36__product_views_user_product_unique.sql`.
- **Estado:** ya marcado en `ESTADO.md` como M-01 (cerrado), pero el comentario menciona "⚠️ **deploy:** si prod ya tiene filas dup, V36 falla al correr Flyway → dedupar prod antes". No es bug nuevo, recordatorio de operational pre-flight.

### I-PMG-12 — `aria-label` y `title` en `image-carousel.tag` resueltos con `<spring:message>` — **OK**, no es bug

Cita defensiva: `image-carousel.tag` líneas 12-16 usan `<spring:message ... var="...">` y luego `aria-label="${carouselPrevLabel}"`. Correcto. Lo mismo en `product-images-section.tag` y `image-upload.tag`. **Aprobado**.

### V-PMG-13 — Filtración de info: cuando `getProductDetailAndRecordView` retorna 404 por `provider.disabled` (C-01 fix), `GlobalExceptionHandler.handleResourceNotFound` renderiza `error/404`; **OK**

Cita defensiva: `ProductServiceImpl.getProductDetailAndRecordView:165-170` lanza `ResourceNotFoundException` si el provider está deshabilitado. No leakea "el producto existe pero el provider está moderado". **Aprobado** (cumple "C-01" del ESTADO).

### T-PMG-14 — `ProductServiceImplTest` ya migrado: sin `AtomicReference + doAnswer` y sin `Mockito.verify` — **OK**

Cita defensiva: el ESTADO.md (M-27) confirma que se removieron los 5 stubs-trampa `lenient().thenThrow(...)` y los `AtomicReference + doAnswer`. **No vuelve a aparecer en este vertical**. Aprobado.

---

## Lo que está bien (defensivo, para no marcarlo como falso negativo)

- **Ownership 100% declarativa:** `EditProductController` y `ReplicateProductController` usan `@PreAuthorize("@productAccessHandler.isOwner(authentication, #id)")` con `@P("id")` (no required en este código pero el `-parameters` flag resuelve el `#id`). Service `ProductServiceImpl` no tira `ForbiddenException` en ningún método de mutación; solo `ImageService.findViewableById` lo tira para el ACL por-fila de `protected` (justificado y documentado).
- **`validateSizeForCategory` en service, validator lo invoca** (`ProductSizeForCategoryValidator:35`). Patrón correcto.
- **`detectContentType` (magic bytes) en `ImageService`** (`ImageServiceImpl:135-166`) — reincidencia TP1 (A-01) cerrada. El controller solo orquesta.
- **`@Transactional` correcto:** todas las mutaciones del service llevan `@Transactional` (sin flags); lecturas llevan `@Transactional(readOnly=true)`. Cumple `docs/architecture.md`.
- **Paginación 1+1:** `ProductJpaDao.findByProvider` (líneas 84-143) y `findByCriteria` (líneas 284-309) hacen primero query de IDs paginados y luego `JOIN FETCH p.provider/p.location WHERE p.id IN :ids` (`loadProducts`, líneas 311-325). Sin N+1.
- **Rating hydration en batch** (`hydrateRatings`, líneas 780-792) reemplaza las correlated `@Formula` subqueries — fix correcto al patrón "EAGER + @Formula = catástrofe" señalado en TP2.
- **LIKE escape:** `findByProvider` (líneas 119-128) y `findByCriteria` (líneas 394-401) escapan `%`, `_`, `\` y agregan `ESCAPE '\'`. Sin reincidencia del bug de demo TP1.
- **JSP sin scriptlets de código:** los únicos `<%...%>` son `<%--...--%>` (comentarios JSP). Sin `<style>` inline. `<c:url>` usado en TODOS los recursos estáticos. `<c:out>` y `<spring:message>` envuelven todo texto visible.
- **`product-attribute.tag`/`product-attributes-grid.tag`/`product-attribute-total.tag` defensivos:** todo input al tag pasa por `<c:out>` antes de imprimirse.
- **Validators desacoplados del form específico:** `ValidAvailabilityRangeValidator` opera contra la interfaz `HasAvailabilityRange`, `UniqueDeliverySpotsValidator` contra `HasDeliverySpots`. Cumple `docs/forms-and-validation.md` (decoupling).
- **`@PathVariable("id")`** declarado con nombre explícito en todos los endpoints de este vertical. Sin reincidencia del finding TP1.

---

## Cross-ref con ESTADO.md (pendientes ya conocidos que tocan este vertical)

- ☑ **A-01** (magic bytes en `ImageController`) — re-confirmado cerrado.
- ☑ **A-11** (`@PreAuthorize` en services) — re-confirmado cerrado.
- ☑ **A-14** (`product_images` doble propietario) — re-confirmado cerrado (Product.images es `@Transient`, ProductImagesJpaDao único writer).
- ☑ **M-34** (raw EL en JSON inline en `detail.jsp`) — re-confirmado cerrado en `detail.jsp`; pero **M-PMG-02 y V-PMG-05 expanden el alcance**: `editProduct.jsp:60`, `replicateProduct.jsp:60` e `image-gallery.tag:18` quedaron afuera del fix original.
- ☑ **M-27/M-28** (`Mockito.verify` encubierto + `assertDoesNotThrow`) — re-confirmado cerrado.
- ☑ **C-01** (provider.enabled filter) — re-confirmado en `getProductDetailAndRecordView`.

---

## Resumen compacto (severidades)

| Severidad | Count | IDs |
|---|---|---|
| CRÍTICA | 0 | — |
| ALTA | 1 | A-PMG-01 |
| MEDIA | 3 | M-PMG-02, M-PMG-03, M-PMG-04 |
| BAJA | 6 | V-PMG-05, A-PMG-06, A-PMG-07, M-PMG-08, V-PMG-09, M-PMG-10 |
| Informativo / OK | 4 | B-PMG-11, I-PMG-12, V-PMG-13, T-PMG-14 |

Total: **10 hallazgos accionables** (1 alta, 3 medias, 6 bajas).
