<%--
    Vista de detalle de un producto.
    El controller le pasa dos objetos:
    - "product" → el producto a mostrar (tipo Product)
    - "price"   → el precio actual del producto (tipo Price, puede ser null)
--%>
<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>

<%-- Importamos JSTL para usar c:if, c:out, etc. --%>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>

<%-- Importamos nuestros tags custom (los .tag que están en WEB-INF/tags) --%>
<%@ taglib prefix="paw" tagdir="/WEB-INF/tags" %>

<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>

<!DOCTYPE html>
<html>
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">

    <%-- El título de la pestaña del browser muestra el nombre del producto --%>
    <title>${product.title} - SkiRent</title>

    <link href="https://cdn.jsdelivr.net/npm/bootstrap@5.3.8/dist/css/bootstrap.min.css" rel="stylesheet">
    <link href="https://cdn.jsdelivr.net/npm/bootstrap-icons@1.11.3/font/bootstrap-icons.css" rel="stylesheet">

    <%-- contextPath es la URL base de la app, evita problemas si la app no está en / --%>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/colors.css" />
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/components.css" />
</head>

<body class="page-bg">
<script src="https://cdn.jsdelivr.net/npm/bootstrap@5.3.8/dist/js/bootstrap.bundle.min.js"></script>

<paw:navbar />

<div class="page-shell">

    <%-- Link para volver al catálogo --%>
    <a href="/products" class="product-detail__back">
        <i class="bi bi-arrow-left"></i> Volver al catálogo
    </a>

    <%--
        Layout de dos columnas con Bootstrap:
        - col-md-6: en pantallas medianas o grandes cada columna ocupa la mitad
        - col-12: en pantallas chicas cada columna ocupa todo el ancho (se apilan)
        - g-5: gap entre columnas
    --%>
    <div class="row g-5 mt-1">

        <%-- COLUMNA IZQUIERDA: carrusel de imágenes --%>
        <div class="col-12 col-md-6">
            <%-- Le pasamos la lista de imágenes del producto al carrusel --%>
            <paw:image-carousel images="${product.images}" />
        </div>

        <%-- COLUMNA DERECHA: información del producto --%>
        <div class="col-12 col-md-6">

            <%--
                Título y badge de condición en la misma fila.
                justify-content-between los separa a los extremos.
                align-items-start los alinea arriba.
            --%>
            <div class="d-flex justify-content-between align-items-start gap-3 mb-2">
                <paw:h1 text="${product.title}" />
                <paw:product-badge text="${product.condition}" />
            </div>

            <%-- Ubicación con ícono de pin --%>
            <div class="product-detail__location mb-3">
                <i class="bi bi-geo-alt-fill"></i>
                <span>${product.location}</span>
            </div>

            <%--
                Precio: solo se muestra si hay un precio vigente.
                price viene del controller, puede ser null si no hay precio cargado.
            --%>
            <paw:price amount="${price.amount}"
                currencySymbol="${price.currency.symbol}"
                cssClass="mb-4" />

            <hr class="product-detail__divider" />

            <%-- Descripción: solo se muestra si el producto tiene descripción --%>
            <div class="mb-4">
                <paw:h4 text="Descripción" cssClass="mb-2" />
                <paw:p text="${product.description}" />
            </div>

            <%--
                Grid de atributos: marca, talla, categoría, género.
                Llama a product-attributes-grid.tag pasándole los datos del producto.
            --%>
            <paw:product-attributes-grid
                brand="${product.brand}"
                size="${product.size}"
                category="${product.category}"
                gender="${product.gender}"
                cssClass="mb-4" />

            <%--
                Botón de reserva.
                w-100 es una clase de Bootstrap que hace que ocupe todo el ancho.
            --%>
            <paw:calendar
                id="rentDateRange"
                label="Fechas de alquiler"
                startName="startDate"
                endName="endDate"
                placeholder="Seleccioná las fechas"
                blockedRanges="${blockedDatesJson}"
                cssClass="mb-3" />

            <paw:button text="Reservar ahora"
                         variant="primary"
                         size="lg"
                         cssClass="w-100 mb-2"
                         onclick="openModal()" />

            <%-- Texto aclaratorio debajo del botón --%>
            <paw:p text="Disponibilidad sujeta a confirmación del propietario"
                   variant="meta"
                   cssClass="text-center" />

        </div>
        </div>
    </div>
</div>

<%-- Modal de reserva --%>
<paw:modal productTitle="${product.title}" productId="${product.id}" blockedDates="${blockedDatesJson}" />

<%--
    PREGUNTAR
    Si hay errores de validación:
    - history.replaceState corrige la URL de /products/{id}/rent a /products/{id} antes de que el usuario la vea.
    - openModal() reabre el modal con los campos pre-cargados y los mensajes de error visibles.
--%>
<spring:hasBindErrors name="rentForm">
    <script>
        history.replaceState(null, '', '${pageContext.request.contextPath}/products/${product.id}');
        document.addEventListener('DOMContentLoaded', function() {
            openModal();
        });
    </script>
</spring:hasBindErrors>

</body>
</html>