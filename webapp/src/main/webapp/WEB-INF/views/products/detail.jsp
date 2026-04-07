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
    <%@ include file="/WEB-INF/views/layout/head.jsp" %>
<%-- El título de la pestaña del browser muestra el nombre del producto --%>
    <title><c:out value="${product.title}" /> - SkiRent</title>
</head>

<body class="page-bg">
<script src="https://cdn.jsdelivr.net/npm/bootstrap@5.3.8/dist/js/bootstrap.bundle.min.js"></script>

<paw:navbar />

<section class="section-secondary" style="padding-top: 1.5rem;">

    <div class="container">
    <%-- Link para volver al catálogo --%>
    <a href="#" onclick="history.back(); return false;" class="product-detail__back">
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
                <paw:h1 text="${product.title}" cssClass="publish-hero__title"/>
                <paw:product-badge text="${product.condition.getDisplayName()}" />
            </div>

            <%-- Ubicación con ícono de pin --%>
            <div class="product-detail__location mb-3">
                <i class="bi bi-geo-alt-fill"></i>
                <span>${product.location.displayName}</span>
            </div>

            <%--
                Precio: solo se muestra si hay un precio vigente.
                price viene del controller, puede ser null si no hay precio cargado.
            --%>
            <div class="text-end mb-4">
                <paw:price amount="${price.amount}"
                    currencySymbol="${price.currency.displayName}"
                    cssClass="price--detail" />
            </div>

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
                category="${product.category.getDisplayName()}"
                gender="${product.gender.getDisplayName()}"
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

            <div id="price-summary" class="d-none rounded-3 p-3 mb-3" style="background:#f0f7ff;">
                <div class="d-flex justify-content-between align-items-center mb-2">
                    <span style="font-size:.875rem;color:#475569;">Precio por día</span>
                    <span id="summary-per-day" style="font-size:.875rem;font-weight:600;color:#0b132b;"></span>
                </div>
                <div class="d-flex justify-content-between align-items-center mb-2">
                    <span style="font-size:.875rem;color:#475569;">Total días</span>
                    <span id="summary-days" style="font-size:.875rem;font-weight:600;color:#0b132b;"></span>
                </div>
                <hr style="border-color:#e2e8f0;margin:.5rem 0;">
                <div class="d-flex justify-content-between align-items-center">
                    <span style="font-size:.875rem;font-weight:600;color:#475569;">
                        <i class="bi bi-currency-dollar"></i>Total
                    </span>
                    <span id="summary-total" class="fw-bold" style="font-size:1.15rem;color:#0891b2;"></span>
                </div>
            </div>

            <paw:button text="Solicitar reserva"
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
</section>

<%-- Modal de reserva --%>
<paw:modal productTitle="${product.title}" productId="${product.id}" blockedDates="${blockedDatesJson}"
           priceAmount="${price.amount}" currencySymbol="${price.currency.displayName}" />

<%-- Modal de resultado del envío --%>
<div class="modal fade" id="rentSentModal" tabindex="-1" aria-hidden="true">
    <div class="modal-dialog modal-dialog-centered">
        <div class="modal-content border-0 shadow-lg rounded-4 position-relative">

            <button type="button" class="btn-close position-absolute"
                    style="top:1rem;right:1rem;z-index:1;"
                    data-bs-dismiss="modal" aria-label="Cerrar"></button>

            <c:choose>
                <c:when test="${rentSent eq 'true'}">
                    <div class="px-4 pt-4 pb-0 text-center">
                        <div class="d-inline-flex align-items-center justify-content-center mb-3"
                             style="width:72px;height:72px;border-radius:50%;background:#ecfeff;">
                            <i class="bi bi-send-check-fill" style="font-size:2rem;color:#0891b2;"></i>
                        </div>
                        <h5 class="fw-bold mb-0" style="font-size:1.2rem;color:#0b132b;">¡Solicitud enviada!</h5>
                    </div>
                    <div class="px-4 pt-3 pb-2 text-center">
                        <p style="color:#475569;font-size:.95rem;margin:0;line-height:1.6;">
                            Tu solicitud fue enviada con éxito. El propietario recibirá una notificación y se pondrá en contacto a la brevedad.
                        </p>
                    </div>
                </c:when>
                <c:otherwise>
                    <div class="px-4 pt-4 pb-0 text-center">
                        <div class="d-inline-flex align-items-center justify-content-center mb-3"
                             style="width:72px;height:72px;border-radius:50%;background:#fee2e2;">
                            <i class="bi bi-x-circle-fill" style="font-size:2rem;color:#dc2626;"></i>
                        </div>
                        <h5 class="fw-bold mb-0" style="font-size:1.2rem;color:#0b132b;">Algo salió mal</h5>
                    </div>
                    <div class="px-4 pt-3 pb-2 text-center">
                        <p style="color:#475569;font-size:.95rem;margin:0;line-height:1.6;">
                            No pudimos enviar la notificación al propietario. Tu reserva fue registrada, pero revisá tu conexión e intentá de nuevo si no recibís respuesta.
                        </p>
                    </div>
                </c:otherwise>
            </c:choose>

            <div class="d-flex justify-content-center px-4 pb-4 pt-2">
                <button type="button"
                        class="btn btn-custom btn-primary-custom btn-md-custom px-4"
                        data-bs-dismiss="modal">
                    Entendido
                </button>
            </div>

        </div>
    </div>
</div>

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

<c:if test="${not empty rentSent}">
    <script>
        history.replaceState(null, '', '${pageContext.request.contextPath}/products/${product.id}');
        document.addEventListener('DOMContentLoaded', function() {
            new bootstrap.Modal(document.getElementById('rentSentModal')).show();
        });
    </script>
</c:if>

<script>
(function () {
    var pricePerDay    = ${not empty price.amount ? price.amount : 0};
    var currencySymbol = '<c:out value="${price.currency.displayName}" />';

    var summaryEl  = document.getElementById('price-summary');
    var perDayEl   = document.getElementById('summary-per-day');
    var daysEl     = document.getElementById('summary-days');
    var totalEl    = document.getElementById('summary-total');

    function updatePriceSummary(startDate, endDate) {
        if (!startDate || !endDate) {
            summaryEl.classList.add('d-none');
            return;
        }
        var msPerDay  = 1000 * 60 * 60 * 24;
        var totalDays = Math.max(1, Math.round((endDate.getTime() - startDate.getTime()) / msPerDay));
        var total     = (pricePerDay * totalDays).toFixed(2);

        perDayEl.textContent = currencySymbol + ' ' + pricePerDay.toFixed(2);
        daysEl.textContent   = '\u00d7 ' + totalDays;
        totalEl.textContent  = currencySymbol + ' ' + total;
        summaryEl.classList.remove('d-none');
    }

    document.addEventListener('DOMContentLoaded', function () {
        var pickerRoot = document.querySelector('[data-calendar-picker]');
        if (!pickerRoot) return;
        var instance = pickerRoot._calendarInstance;
        if (!instance) return;

        var origUpdate = instance.updateFieldValues.bind(instance);
        instance.updateFieldValues = function () {
            origUpdate();
            updatePriceSummary(instance.startDate, instance.endDate);
        };
    });
}());
</script>

</body>
</html>