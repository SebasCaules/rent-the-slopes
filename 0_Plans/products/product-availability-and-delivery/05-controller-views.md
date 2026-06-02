# Plan 05 — Controller & Vistas

> **Feature:** Product availability override + delivery spots
> **Fase:** 5 de 5 — wiring del controller (publish/edit/detail), campos en los forms JSP + JS de spots dinámicos, render en `detail.jsp`, CSS.
> **Pre-requisito:** Plan 04 completo (forms con los campos, service con las firmas nuevas).
> **Output:** `mvn clean test` en verde; feature funcionando en el browser.

---

## Archivos a modificar

| Archivo | Acción |
|---------|--------|
| Controller de publish/edit/detail (`ProductController` o equiv.) | Pasar campos al service; exponer availability efectiva + spots en el GET de detalle; pre-poblar form en edit |
| `webapp/.../views/products/publish.jsp` | Sección availability + sección spots dinámica |
| `webapp/.../views/edit/editProduct.jsp` | Ídem |
| `webapp/.../views/products/detail.jsp` | Mostrar availability efectiva + lista de spots |
| `webapp/.../css/components.css` (o archivo apropiado) | Estilos de delivery spots |
| (si aplica) `replicateProduct.jsp` + su controller | Mismos campos si la feature de replicar producto los debe copiar |

---

## 1. Controller — wiring

Localizar el controller que llama a `productService.createProduct` / `updateProduct` (buscar los call-sites; tras la Fase 3 no compilan, hay que actualizarlos).

### 1a. Pasar los campos del form al service

```java
// create
productService.createProduct(
        ...,                                  // params existentes
        form.getAvailabilityFrom(),
        form.getAvailabilityTo(),
        form.getDeliverySpots() != null ? form.getDeliverySpots() : Collections.emptyList());

// update
productService.updateProduct(
        ...,                                  // params existentes
        form.getAvailabilityFrom(),
        form.getAvailabilityTo(),
        form.getDeliverySpots() != null ? form.getDeliverySpots() : Collections.emptyList());
```

### 1b. Pre-poblar el form en el GET de edición

Al armar el `EditProductForm` desde el `Product` existente:

```java
form.setAvailabilityFrom(product.getAvailabilityFrom());
form.setAvailabilityTo(product.getAvailabilityTo());
form.setDeliverySpots(product.getDeliverySpots().stream()
        .map(ProductDeliverySpot::getDescription)
        .collect(Collectors.toList()));
```

### 1c. GET de detalle — exponer availability efectiva + spots

```java
final LocalTime[] eff = productService.resolveEffectiveAvailability(product);
final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");
mav.addObject("effectiveAvailabilityFrom", eff != null ? eff[0].format(TIME_FMT) : null);
mav.addObject("effectiveAvailabilityTo",   eff != null ? eff[1].format(TIME_FMT) : null);
mav.addObject("deliverySpots", product.getDeliverySpots());
```

> El controller solo **orquesta**: llama al service para resolver la availability (la lógica vive en el service) y pasa datos ya computados a la vista. Cero lógica de negocio en el controller (`docs/domain-and-layering.md`).

---

## 2. `publish.jsp` / `editProduct.jsp` — campos del form

Agregar después de la sección de precio, antes del submit.

### 2a. Sección disponibilidad horaria

```jsp
<spring:message code="product.availability.section" var="availabilitySection"/>
<fieldset class="mb-3">
    <legend class="h6"><c:out value="${availabilitySection}"/></legend>
    <div class="row g-2">
        <div class="col-md-6">
            <form:label path="availabilityFrom">
                <spring:message code="product.availability.from"/>
            </form:label>
            <form:input path="availabilityFrom" type="time" cssClass="form-control"/>
            <form:errors path="availabilityFrom" element="p" cssClass="formError"/>
        </div>
        <div class="col-md-6">
            <form:label path="availabilityTo">
                <spring:message code="product.availability.to"/>
            </form:label>
            <form:input path="availabilityTo" type="time" cssClass="form-control"/>
            <form:errors path="availabilityTo" element="p" cssClass="formError"/>
        </div>
    </div>
</fieldset>
```

### 2b. Sección puntos de entrega (lista dinámica)

```jsp
<spring:message code="product.deliverySpots.label"       var="spotsLabel"/>
<spring:message code="product.deliverySpots.placeholder" var="spotsPlaceholder"/>
<spring:message code="product.deliverySpots.add"         var="spotsAdd"/>
<spring:message code="product.deliverySpots.remove"      var="spotsRemove"/>

<div id="delivery-spots-section" class="mb-3"
     data-spots-placeholder="${fn:escapeXml(spotsPlaceholder)}"
     data-spots-remove-label="${fn:escapeXml(spotsRemove)}">
    <label class="form-label"><c:out value="${spotsLabel}"/></label>
    <div id="delivery-spots-list">
        <c:forEach var="spot" items="${publishProductForm.deliverySpots}" varStatus="st">
            <div class="delivery-spot-row d-flex gap-2 mb-2">
                <input type="text" name="deliverySpots[${st.index}]"
                       value="<c:out value='${spot}'/>"
                       maxlength="200"
                       placeholder="<c:out value='${spotsPlaceholder}'/>"
                       class="form-control"/>
                <button type="button" class="btn btn-sm btn-outline-danger delivery-spot-remove">
                    <c:out value="${spotsRemove}"/>
                </button>
            </div>
        </c:forEach>
    </div>
    <button type="button" id="delivery-spot-add" class="btn btn-sm btn-outline-secondary">
        <i class="bi bi-plus-lg" aria-hidden="true"></i> <c:out value="${spotsAdd}"/>
    </button>
    <form:errors path="deliverySpots" element="p" cssClass="formError"/>
</div>
```

> En `editProduct.jsp` reemplazar `publishProductForm` por el nombre del `modelAttribute` correspondiente (`editProductForm`).

### 2c. JS para agregar/quitar filas (solo UI)

En el JS del form (o un `<script>` al final del JSP). Solo presentación: clonar inputs y renumerar los `name`. **Sin lógica de negocio.**

```javascript
(function () {
    const section = document.getElementById('delivery-spots-section');
    if (!section) return;
    const list = document.getElementById('delivery-spots-list');
    const addBtn = document.getElementById('delivery-spot-add');
    const placeholder = section.dataset.spotsPlaceholder;
    const removeLabel = section.dataset.spotsRemoveLabel;
    const MAX = 8;

    function renumber() {
        list.querySelectorAll('.delivery-spot-row input').forEach((inp, i) => {
            inp.name = `deliverySpots[${i}]`;
        });
    }
    function addRow(value) {
        if (list.children.length >= MAX) return;
        const row = document.createElement('div');
        row.className = 'delivery-spot-row d-flex gap-2 mb-2';
        row.innerHTML =
            `<input type="text" maxlength="200" class="form-control" placeholder="${placeholder}">` +
            `<button type="button" class="btn btn-sm btn-outline-danger delivery-spot-remove">${removeLabel}</button>`;
        row.querySelector('input').value = value || '';
        list.appendChild(row);
        renumber();
    }
    addBtn.addEventListener('click', () => addRow(''));
    list.addEventListener('click', (e) => {
        if (e.target.classList.contains('delivery-spot-remove')) {
            e.target.closest('.delivery-spot-row').remove();
            renumber();
        }
    });
})();
```

> `name="deliverySpots[0]"`, `[1]`, etc. → Spring MVC los bindea a `List<String> deliverySpots`. Los huecos (si se borra el medio) se renumeran al quitar/agregar para evitar índices salteados.

---

## 3. `products/detail.jsp` — mostrar availability efectiva + spots

### 3a. Disponibilidad efectiva (en la sección de atributos del producto)

```jsp
<c:if test="${not empty effectiveAvailabilityFrom}">
    <spring:message code="product.availability.section" var="availLabel"/>
    <paw:product-attribute label="${availLabel}"
                           value="${effectiveAvailabilityFrom} – ${effectiveAvailabilityTo}"
                           iconClass="bi-clock"/>
</c:if>
```

> `effectiveAvailabilityFrom`/`To` son strings ya formateados y controlados por la app (no input de usuario directo) → seguros sin `<c:out>`, pero igual van por el atributo del tag.

### 3b. Lista de puntos de entrega

```jsp
<c:if test="${not empty deliverySpots}">
    <spring:message code="product.deliverySpots.label" var="spotsLabel"/>
    <div class="product-delivery-spots">
        <span class="product-attribute__label"><c:out value="${spotsLabel}"/></span>
        <ul class="product-delivery-spots__list">
            <c:forEach var="spot" items="${deliverySpots}">
                <li>
                    <i class="bi bi-geo-alt" aria-hidden="true"></i>
                    <c:out value="${spot.description}"/>
                </li>
            </c:forEach>
        </ul>
    </div>
</c:if>
```

> `<c:out value="${spot.description}"/>` obligatorio — es texto libre del provider (XSS, `docs/views-and-jsp.md`).

---

## 4. CSS

Ruta: `webapp/src/main/webapp/css/components.css` (o archivo apropiado). Sin `!important`, sin CSS inline.

```css
.product-delivery-spots { margin-top: 0.5rem; }
.product-delivery-spots__list {
    list-style: none;
    padding: 0;
    margin: 0.25rem 0 0;
    display: flex;
    flex-direction: column;
    gap: 0.25rem;
}
.product-delivery-spots__list li {
    display: flex;
    align-items: center;
    gap: 0.4rem;
    font-size: 0.9rem;
}
```

---

## 5. (Opcional) `replicateProduct.jsp` + controller

Si la feature "replicar publicación" (`plan_replicate-product.md`) debe copiar también la availability y los spots: pre-poblar el `PublishProductForm` desde el producto origen igual que en el GET de edición (sección 1b), y agregar las mismas secciones al JSP. Si está fuera de scope, dejar los campos vacíos (el producto replicado nace sin override ni spots — heredan del perfil).

---

## Verificación

```bash
mvn clean test          # persistence + services en verde
cd webapp && mvn jetty:run
```

**Checklist manual:**

| Caso | Resultado esperado |
|---|---|
| Publicar producto sin tocar availability/spots | Producto creado; detalle muestra la availability del **perfil**; sin sección de spots |
| Publicar con override 10:00–18:00 + 2 spots | Detalle muestra 10:00–18:00 y los 2 spots |
| Editar y borrar un spot | Al guardar, el spot desaparece (orphanRemoval) |
| Editar y vaciar el override (dejar ambos en blanco) | Detalle vuelve a mostrar la availability del perfil |
| Setear solo "desde" y guardar | Error de validación inline en `availabilityFrom` |
| Agregar 9 spots | El botón "Agregar" no agrega el 9º (límite JS) + `@Size(max=8)` lo rechaza server-side |
| Renter abre `/rents/{id}` de una reserva | `manage.jsp` muestra la availability **efectiva** del producto |
| Producto viejo (pre-feature) | Detalle muestra availability del perfil; sin spots |
| Cambiar locale es/en/fr | Textos traducidos |

---

## Cumplimiento de best-practices (chequeo anti-cátedra)

- ✅ Resolución override/perfil en el service (`resolveEffectiveAvailability`), no en JSP ni controller.
- ✅ `@OneToMany orphanRemoval` para replace atómico de spots; default `LAZY`.
- ✅ FK mapeada con entidad (`Product`), no `Long productId`.
- ✅ `<c:out>` en `spot.description` (texto de usuario); `<spring:message>` en todo texto visible.
- ✅ Validación cross-field en Form class con anotación de clase, error atado al campo.
- ✅ `@DateTimeFormat` en los `LocalTime` para binding robusto del `<input type="time">`.
- ✅ JS solo presentación (agregar/quitar filas) — ninguna decisión de negocio.
- ✅ `schema.sql` HSQLDB en paridad con la migración Flyway V41.
- ✅ Controller solo orquesta: pasa datos ya resueltos a la vista.
