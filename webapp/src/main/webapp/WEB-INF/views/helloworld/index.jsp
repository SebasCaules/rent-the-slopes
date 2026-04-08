<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="paw" tagdir="/WEB-INF/tags" %>

<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<!DOCTYPE html>
<html>
<head>
    <meta charset="UTF-8">

    <meta name="viewport" content="width=device-width, initial-scale=1">
    <link href="https://cdn.jsdelivr.net/npm/bootstrap@5.3.8/dist/css/bootstrap.min.css" rel="stylesheet"
          integrity="sha384-sRIl4kxILFvY47J16cr9ZwB07vP4J8+LH7qKQnuqkuIAvNWLzeN8tE5YBujZqJLB" crossorigin="anonymous">

    <link href="https://cdn.jsdelivr.net/npm/bootstrap-icons@1.11.3/font/bootstrap-icons.css" rel="stylesheet">

    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/colors.css"/>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/components.css"/>


</head>

<body class="page-bg">
<script src="https://cdn.jsdelivr.net/npm/bootstrap@5.3.8/dist/js/bootstrap.bundle.min.js"
        integrity="sha384-FKyoEForCGlyvwx9Hj09JcYn3nv7wiPVlz7YYwJrWVcXK/BmnVDxM+D2scQbITxI"
        crossorigin="anonymous"></script>

<div class="page-shell">

    <!-- ========== SECTION 1: HERO ========== -->
    <div class="mb-5 p-5 rounded-4 demo-hero">
        <paw:p text="Rent The Slopes" color="cyan-50" variant="meta" cssClass="mb-2"/>
        <paw:h1 text="Alquila Equipamiento Premium" variant="hero" cssClass="mb-2"/>
        <paw:p text="Los mejores esquís y tablas para tu próxima aventura" variant="subtitle" color="cyan-50"
               cssClass="mt-2"/>
    </div>

    <!-- ========== SECTION 2: TYPOGRAPHY SHOWCASE ========== -->
    <div class="bg-white p-5 rounded-3 mb-5 demo-card">
        <paw:h2 text="Sistema de Tipografía"/>
        <paw:p text="Ejemplos de todos los estilos disponibles según el design system" cssClass="mb-4"/>

        <!-- Headings Examples -->
        <div class="mb-4 pb-4 demo-divider">
            <paw:h4 text="Headings (H1, H2, H3, H4)"/>
            <paw:h1 text="Heading H1 - Títulos Principales" cssClass="mt-3"/>
            <paw:h2 text="Heading H2 - Títulos de Sección" cssClass="mt-3"/>
            <paw:h3 text="Heading H3 - Títulos de Tarjeta" cssClass="mt-3"/>
            <paw:p text="Font-weight: 500 (medium) en todos los headings | Sin bold" variant="meta" cssClass="mt-2"/>
        </div>

        <!-- Paragraphs & Variants -->
        <div class="mb-4 pb-4 demo-divider">
            <paw:h4 text="Párrafos - Variantes"/>
            <paw:p text="Este es un párrafo de cuerpo normal (variant=body) con font-weight 400" cssClass="mt-3"/>
            <paw:p text="Este es un subtítulo más grande (variant=subtitle) con font-weight 400" variant="subtitle"
                   cssClass="mt-2"/>
            <paw:p text="Este es metadata (variant=meta) • Actualizado hace 2 horas • 5 unidades disponibles"
                   variant="meta" cssClass="mt-2"/>
        </div>

        <!-- H3 Truncate Example -->
        <div class="mb-4 pb-4 demo-divider">
            <paw:h4 text="H3 con Truncate (para Product Cards)"/>
            <div class="border border-warning p-3 rounded mt-3 demo-truncate-sample">
                <paw:h3 text="Este es un título muy largo que se trunca a una línea con puntos suspensivos cuando el espacio es limitado"
                        truncate="true"/>
            </div>
            <paw:p text="Atributo truncate=true genera clase .text-h3--truncate" variant="meta" cssClass="mt-2"/>
        </div>

        <!-- Colors Examples -->
        <div>
            <paw:h4 text="Colores & Badges Inline"/>
            <div class="mt-3">
                <div class="row">
                    <div class="col-12 col-md-6">
                        <h5 class="demo-label">Slate (Neutrals)</h5>
                        <paw:p text="Slate-900 (Headings - Oscuro)" color="slate-900" cssClass="mb-2"/>
                        <paw:p text="Slate-600 (Body text - Gris)" color="slate-600" cssClass="mb-2"/>
                        <paw:p text="Slate-500 (Metadata - Más gris)" color="slate-500"/>
                    </div>
                    <div class="col-12 col-md-6">
                        <h5 class="demo-label">Cyan (Brand Primary)</h5>
                        <paw:p text="Cyan-600 (Precios, Links Activos)" color="cyan-600" cssClass="mb-2"/>
                        <div class="p-2 rounded d-inline-block demo-chip-dark">
                            <paw:p text="Cyan-50 (Light - Sobre fondo oscuro)" color="cyan-50" cssClass="mb-0"/>
                        </div>
                    </div>
                </div>
                <div class="mt-4">
                    <h5 class="demo-label demo-label--tight">Badges Inline</h5>
                    <span class="text-inline">Nuevo</span>
                    <span class="text-inline">Premium</span>
                    <span class="text-inline">Disponible</span>
                </div>
            </div>
        </div>
    </div>

    <!-- ========== SECTION 3: PRODUCT ATTRIBUTES ========== -->
    <div class="bg-white p-5 rounded-3 mb-5 demo-card">
        <paw:h2 text="Atributos de Producto"/>
        <paw:product-attributes-grid
                brand="Rossignol"
                size="170cm"
                category="Esquís"
                gender="Unisex"/>
    </div>

    <!-- ========== SECTION 4: BUTTON COMPONENTS ========== -->
    <div class="bg-white p-5 rounded-3 mb-5 demo-card">
        <paw:h2 text="Componentes de Botones"/>

        <div class="mb-4 mt-4">
            <paw:h4 text="Variante Primary"/>
            <div class="d-flex flex-wrap gap-3 align-items-center mt-3">
                <paw:button text="Small" variant="primary" size="sm"/>
                <paw:button text="Medium" variant="primary" size="md"/>
                <paw:button text="Large" variant="primary" size="lg"/>
                <paw:button text="Disabled" variant="primary" size="md" disabled="${true}"/>
            </div>
        </div>

        <div class="mb-4">
            <paw:h4 text="Variante Secondary"/>
            <div class="d-flex flex-wrap gap-3 align-items-center mt-3">
                <paw:button text="Small" variant="secondary" size="sm"/>
                <paw:button text="Medium" variant="secondary" size="md"/>
                <paw:button text="Large" variant="secondary" size="lg"/>
                <paw:button text="Disabled" variant="secondary" size="md" disabled="${true}"/>
            </div>
        </div>

        <div>
            <paw:h4 text="Variante Outline"/>
            <div class="d-flex flex-wrap gap-3 align-items-center mt-3">
                <paw:button text="Small" variant="outline" size="sm"/>
                <paw:button text="Medium" variant="outline" size="md"/>
                <paw:button text="Large" variant="outline" size="lg"/>
                <paw:button text="Disabled" variant="outline" size="md" disabled="${true}"/>
            </div>
        </div>
    </div>

    <!-- ========== SECTION 5: PRODUCT CATALOG & FILTERS ========== -->
    <div class="bg-white p-5 rounded-3 mb-5 demo-card">
        <paw:h2 text="Catálogo de Productos"/>

        <div class="row g-4 align-items-start mt-2">

            <!-- Filter Panel -->
            <div class="col-12 col-lg-3">
                <paw:filter-panel title="Filtros" sticky="${true}">
                    <paw:filter-section title="Categoría" sectionId="category">
                        <paw:filter-checkbox text="Esquís" name="category" value="skis"/>
                        <paw:filter-checkbox text="Snowboard" name="category" value="snowboard"/>
                        <paw:filter-checkbox text="Botas" name="category" value="boots"/>
                        <paw:filter-checkbox text="Chaquetas" name="category" value="jackets"/>
                    </paw:filter-section>

                    <paw:filter-section title="Talla" sectionId="size">
                        <paw:filter-checkbox text="S" name="size" value="s"/>
                        <paw:filter-checkbox text="M" name="size" value="m"/>
                    </paw:filter-section>

                    <paw:filter-section title="Marca" sectionId="brand">
                        <paw:filter-checkbox text="Rossignol" name="brand" value="rossignol"/>
                        <paw:filter-checkbox text="Burton" name="brand" value="burton"/>
                    </paw:filter-section>
                </paw:filter-panel>
            </div>

                    <!-- Products Grid -->
                     <!--
                    <div class="col-12 col-lg-9">
                        <div class="row g-4">
                            <div class="col-12 col-md-6 col-xl-4">
                                <paw:product-card
                                    id="1"
                                    title="Rossignol Hero Elite ST Ti"
                                    price="45"
                                    location="Bariloche"
                                    condition="new"
                                    category="Esquís"
                                    brand="Rossignol"
                                    size="170cm"
                                    gender="Unisex" />
                            </div>

                            <div class="col-12 col-md-6 col-xl-4">
                                <paw:product-card
                                    id="2"
                                    title="Burton Custom X Snowboard"
                                    price="40"
                                    location="Ushuaia"
                                    condition="like_new"
                                    category="Snowboard"
                                    brand="Burton"
                                    size="158cm"
                                    gender="Hombre" />
                            </div>

                            <div class="col-12 col-md-6 col-xl-4">
                                <paw:product-card
                                    id="3"
                                    title="Salomon S/Pro 120 Boots"
                                    price="30"
                                    location="Mendoza"
                                    condition="poor"
                                    category="Botas"
                                    brand="Salomon"
                                    size="27.5"
                                    gender="Hombre" />
                            </div>
                        </div>
                    </div>
                </div>
            </div>
        -->

    <!-- ========== SECTION 6: MAILING SYSTEM ========== -->
    <div class="bg-white p-5 rounded-3 mb-5 demo-card">
        <paw:h2 text="Mailing System"/>
        <paw:p text="Demo de reserva: ingresá el mail del vendedor y el período de alquiler para enviarle una notificación."
               cssClass="mb-4"/>

        <div class="row g-3 align-items-end">
            <div class="col-12 col-md-4">
                <label for="ms-recipient" class="form-label fw-semibold" style="font-size:.85rem;">
                    Mail del vendedor
                </label>
                <input type="email"
                       class="form-control"
                       id="ms-recipient"
                       placeholder="vendedor@example.com">
            </div>
            <div class="col-12 col-md-6">
                <paw:calendar
                        id="ms-calendar"
                        label="Período de alquiler"
                        startName="ms-date-from"
                        endName="ms-date-to"
                        placeholder="Seleccionar fechas"/>
            </div>
            <div class="col-12 col-md-2">
                <button type="button"
                        class="btn btn-custom btn-primary-custom btn-md-custom w-100"
                        id="ms-reservar-btn"
                        disabled>
                    Reservar
                </button>
            </div>
        </div>
    </div>

    <paw:rent-form-modal modalId="rentModal"/>

    <script>
    (function () {
        "use strict";

        var recipientInput = document.getElementById("ms-recipient");
        var reservarBtn    = document.getElementById("ms-reservar-btn");

        /* The calendar tag renders hidden inputs inside [data-calendar-picker].
           We locate them via their name attribute within the calendar root. */
        var calendarRoot   = document.getElementById("ms-calendar")
                                     .closest("[data-calendar-picker]");
        var dateFromHidden = calendarRoot.querySelector("[name='ms-date-from']");
        var dateToHidden   = calendarRoot.querySelector("[name='ms-date-to']");

        function checkFields() {
            var allFilled = recipientInput.value.trim() !== "" &&
                            dateFromHidden.value !== "" &&
                            dateToHidden.value   !== "";
            reservarBtn.disabled = !allFilled;
        }

        recipientInput.addEventListener("input", checkFields);

        /* The calendar calls stopPropagation() inside its popover, so we listen
           in the CAPTURE phase (third arg = true) which fires before stopPropagation.
           A setTimeout(0) lets the calendar finish updating its hidden inputs first. */
        calendarRoot.addEventListener("click", function (e) {
            if (e.target.closest(".calendar-picker__day") ||
                e.target.closest("[data-calendar-clear]")) {
                setTimeout(checkFields, 0);
            }
        }, true);

        reservarBtn.addEventListener("click", function () {
            var recipient = recipientInput.value.trim();
            var rawFrom   = dateFromHidden.value;   /* YYYY-MM-DD */
            var rawTo     = dateToHidden.value;

            /* Calendar already formats display as DD/MM/YYYY internally,
               but the hidden values are ISO (YYYY-MM-DD) — convert for display. */
            function fmt(s) {
                if (!s) return "";
                var p = s.split("-");
                return p[2] + "/" + p[1] + "/" + p[0];
            }

            var fmtFrom = fmt(rawFrom);
            var fmtTo   = fmt(rawTo);

            /* Update the date display spans inside the modal */
            var dfDisplay = document.getElementById("rentModal-date-from");
            var dtDisplay = document.getElementById("rentModal-date-to");
            if (dfDisplay) dfDisplay.textContent = fmtFrom;
            if (dtDisplay) dtDisplay.textContent = fmtTo;

            /* Update the hidden form inputs so they are submitted */
            var dfInput = document.getElementById("rentModal-date-from-input");
            var dtInput = document.getElementById("rentModal-date-to-input");
            if (dfInput) dfInput.value = fmtFrom;
            if (dtInput) dtInput.value = fmtTo;

            /* Pre-fill and persist the recipient email */
            var recipientEl = document.getElementById("rentModal-recipient-email");
            if (recipientEl) {
                recipientEl.value = recipient;
                localStorage.setItem("rentRecipientEmail", recipient);
            }

            bootstrap.Modal.getOrCreateInstance(
                document.getElementById("rentModal")
            ).show();
        });
    }());
    </script>

    <!-- ========== SECTION 8: FORM COMPONENTS ========== -->
    <div class="bg-white p-5 rounded-3 demo-card">
        <paw:h2 text="Componentes de Formulario"/>

        <div class="row g-4 mt-2">
            <div class="col-12 col-md-6">
                <paw:h4 text="Información Básica"/>

                <div class="mb-3">
                    <label for="title" class="form-label">Título del producto</label>
                    <input
                            type="text"
                            class="form-control"
                            id="title"
                            name="title"
                            placeholder="Ej: Rossignol Hero Elite ST Ti"
                    >
                </div>

                <div class="mb-3">
                    <label for="description" class="form-label">Descripción</label>
                    <textarea
                            class="form-control"
                            id="description"
                            name="description"
                            rows="4"
                            placeholder="Describe las características..."
                    ></textarea>
                </div>

                <div class="mb-3">
                    <label for="category" class="form-label">Categoría</label>
                    <select class="form-select" id="category" name="category">
                        <option selected disabled>Seleccionar...</option>
                        <option value="skis">Esquís</option>
                        <option value="snowboard">Snowboard</option>
                        <option value="boots">Botas</option>
                    </select>
                </div>
            </div>

                    <div class="col-12 col-md-6">
                        <paw:h4 text="Disponibilidad" />
                        <paw:calendar
                            id="availabilityRange"
                            label="Fechas disponibles"
                            startName="availableFrom"
                            endName="availableTo"
                            placeholder="Seleccionar inicio y fin" />
                    </div>
                </div>
            </div>
            <!-- ========== SECTION 7: IMAGE CAROUSEL ========== -->
            <div class="bg-white p-5 rounded-3 mb-5 demo-card">
                <paw:h2 text="Carrusel de Imágenes" />
                <paw:p text="Probando con imágenes de placeholder" variant="meta" cssClass="mb-4" />

                <%-- Lista de imágenes hardcodeada para probar visualmente --%>
                <%
                    java.util.List<ar.edu.itba.paw.models.Image> testImages = new java.util.ArrayList<>();
                    testImages.add(new ar.edu.itba.paw.models.Image(1L, new byte[0], 1));
                    testImages.add(new ar.edu.itba.paw.models.Image(2L, new byte[0], 2));
                    testImages.add(new ar.edu.itba.paw.models.Image(3L, new byte[0], 3));
                    request.setAttribute("testImages", testImages);
                %>

                <paw:image-carousel images="${testImages}" />
            </div>
        </div>

<paw:footer></paw:footer>
</body>

</html>


