# Fix — `my-listings/reports/{id}` (report-respond): product card + form CSS

**Tipo:** Bug Fix
**Vista afectada:** `webapp/src/main/webapp/WEB-INF/views/my-listings/report-respond.jsp`
**URL:** `GET /my-listings/reports/{reportId}` (provider responde la pregunta del admin)

---

## Problemas reportados

1. **La sección "Producto" no muestra la card del producto.** Hoy renderiza solo título + link + `#id` en texto plano. Debería embeber la `<paw:product-card>` igual que la vista del admin (`admin/report-detail.jsp`).
2. **El `<textarea>` de la respuesta se ve sin estilo** (sin borde/radio/fondo de la app — cae al `<textarea>` default del browser).
3. ~~**Los errores del form se muestran en negro**, no con el rojo default de los form errors.~~ **Fuera de scope** — el color por sí solo no alcanzó (el estilo de error de estas vistas es deuda más amplia que afecta también a `admin/report-detail.jsp`). Se descartó el cambio; queda para un fix dedicado.

---

## Causa raíz (verificada)

### (1) Producto sin card
- El controller `MyListingsReportsController` arma el `ModelAndView` solo con `report` (líneas 67-69, 85-87, 100-102). El `report.getProduct()` **no** está hidratado con `imageIds` + `effectivePrice`, que es lo que la `product-card` necesita.
- El patrón canónico ya existe en `AdminController.buildReportDetailView` (líneas 303-330): recarga el producto vía `productService.findById(productId)` (que lo hidrata) y expone `reportedProduct` + `reportedProductPrice` (`reportedProduct.getEffectivePrice()`), con fallback a `null` si el producto fue borrado.
- La vista del admin lo consume en `admin/report-detail.jsp:528-551` con `<div class="admin-report-section admin-report-section--product">` → `<div class="admin-report-product-card">` → `<paw:product-card ... noFavorite="${true}"/>` y un `<c:choose>` con mensaje vacío.

### (2) Textarea sin estilo
- `report-respond.jsp:99` usa `cssClass="publish-field__control"`.
- El gemelo del admin `admin/report-detail.jsp:357` y `:421` usa `cssClass="publish-field__control form-control"`.
- `publish.css` (donde vive el estilo visual de `.publish-field__control`: borde, `border-radius`, `background`, `color`) **no se linkea** en estas páginas — es una decisión deliberada (ver comentario en `admin.css:1746`). `admin.css` solo re-scopea **layout** (`display/width/padding/min-height`) bajo `.admin-report-section .publish-field__control`. El borde/fondo visual lo aporta la clase Bootstrap **`form-control`**, que acá falta.

### (3) Error en negro — DESCARTADO (fuera de scope)
- `admin.css:1756` — `.admin-report-section .publish-field__error` define solo `display: block; width: 100%;`, **sin `color`**. El rojo (`#b42318`) está en `publish.css:417`, que no se carga acá.
- Se intentó agregar `color: var(--color-danger-text)` pero **no fue suficiente**: el tratamiento de errores de estas vistas (sin `publish.css`) es deuda más amplia que excede este fix y también afecta a `admin/report-detail.jsp`. Se revirtió el cambio y queda pendiente para un fix dedicado.

---

## Cambios

### Cambio 1 — Controller: hidratar el producto (`MyListingsReportsController.java`)

Replicar el patrón del admin. Para no duplicar el armado del `ModelAndView` en los 3 sitios (`respondView`, rama `br.hasErrors()` y rama `catch (ConflictException)`), extraer un helper privado.

1. Inyectar `ProductService` por constructor (junto al `ReportService` existente).
2. Agregar helper privado:
   ```java
   private ModelAndView buildRespondView(final Long reportId) {
       final Report report = reportService.findById(reportId)
               .orElseThrow(() -> new ResourceNotFoundException("Report not found: " + reportId));
       // El producto puede haberse borrado entre el reporte y este render: findById no-throwing.
       final Long productId = report.getProduct() != null ? report.getProduct().getId() : null;
       final Product reportedProduct = productId != null
               ? productService.findById(productId).orElse(null)
               : null;
       final ModelAndView mav = new ModelAndView("my-listings/report-respond");
       mav.addObject("report", report);
       mav.addObject("reportedProduct", reportedProduct);
       mav.addObject("reportedProductPrice",
               reportedProduct != null ? reportedProduct.getEffectivePrice() : null);
       return mav;
   }
   ```
3. Usar `buildRespondView(reportId)` en `respondView` y en las dos ramas de error de `respond` (preservando el `br.rejectValue(...)` de la rama `ConflictException`).

> Imports a sumar: `ar.edu.itba.paw.models.Product`, `ar.edu.itba.paw.services.ProductService`.
> El método helper es solo orquestación (cargar y poner en el modelo) — no introduce lógica de negocio en el controller.

### Cambio 2 — Vista: embeber la product-card (`report-respond.jsp`)

Reemplazar el `<aside>` actual (líneas 117-131) por el patrón del admin:

```jsp
<aside class="col-12 col-lg-4">
    <div class="admin-report-section admin-report-section--product">
        <h2 class="admin-report-section__title">
            <i class="bi bi-box-seam" aria-hidden="true"></i>
            <c:out value="${mlrProduct}"/>
        </h2>
        <c:choose>
            <c:when test="${not empty reportedProduct and not empty reportedProductPrice}">
                <div class="admin-report-product-card">
                    <paw:product-card publication="${reportedProduct}"
                                      price="${reportedProductPrice}"
                                      noFavorite="${true}"/>
                </div>
            </c:when>
            <c:otherwise>
                <p class="admin-report-section__body admin-report-section__body--muted mb-0">
                    <c:out value="${mlrProductEmpty}"/>
                </p>
            </c:otherwise>
        </c:choose>
    </div>
</aside>
```

- Reusa el CSS ya existente: `.admin-report-section--product` (`admin.css:3107`) y `.admin-report-product-card` (`admin.css:3112`).
- `noFavorite="${true}"` evita el botón de favorito (igual que el admin).
- El `<paw:product-card>` ya linkea a `/products/{id}`, así que el link plano actual queda cubierto.

### Cambio 3 — Vista: agregar `form-control` al textarea (`report-respond.jsp:99`)

```jsp
<form:textarea path="response" cssClass="publish-field__control form-control"
               rows="6" maxlength="2000" placeholder="${respondPlaceholder}"
               data-char-input="true"/>
```

Igual que `admin/report-detail.jsp:357`. Aporta el borde/fondo/radio visual sobre el que `admin.css` ya pone el layout.

### Cambio 4 — CSS: color de error (`admin.css:1756`) — DESCARTADO

Se intentó agregar `color: var(--color-danger-text)` a `.admin-report-section .publish-field__error`, pero no resolvió el problema (el estilo de error de estas vistas es deuda más amplia, fuera de scope). **Revertido.** Pendiente para un fix dedicado del tratamiento de errores en las vistas de reportes (incluye `admin/report-detail.jsp`).

### Cambio 5 — i18n: mensaje de producto no disponible

Agregar la clave usada en el fallback del Cambio 2 (más su `var` en el JSP, junto a las otras `<spring:message ... var="..."/>` arriba del `<section>`):

- `webapp/src/main/resources/i18n/messages.properties`:
  ```properties
  myListings.report.respond.product.empty=El producto reportado ya no está disponible.
  ```
- `messages_en.properties`:
  ```properties
  myListings.report.respond.product.empty=The reported product is no longer available.
  ```
- `messages_fr.properties`: traducción equivalente.
- `messages_es.properties`: hereda del default (no hace falta duplicar).
- En el JSP, junto a los demás (líneas 25-31):
  ```jsp
  <spring:message code="myListings.report.respond.product.empty" var="mlrProductEmpty"/>
  ```

> Alternativa: reusar `admin.report.detail.section.product.empty` (ya existe, `messages.properties:1836`). Se prefiere clave propia en el namespace `myListings.*` por consistencia con el resto de la vista; reusar la del admin es aceptable si se quiere minimizar claves.

---

## Fuera de alcance / notas

- `products/detail.jsp:788` también usa `publish-field__control` sin `form-control`, pero esa página carga su propio CSS y no es parte de este reporte. No tocar.
- No cambia ningún contrato de servicio/DAO ni el schema. Solo controller (orquestación), vista, CSS e i18n.

---

## Checklist de verificación

- [ ] La sección "Producto" muestra la `product-card` con imagen, título, rating, precio y link a `/products/{id}`.
- [ ] Producto borrado → muestra el mensaje vacío i18n (no rompe).
- [ ] El `<textarea>` tiene el borde/radio/fondo de la app (igual que la vista admin).
- [ ] Sin texto hardcodeado nuevo en el JSP; todo por `<spring:message>`.
- [ ] `mvn clean package` compila; smoke manual en `/my-listings/reports/{id}`.
