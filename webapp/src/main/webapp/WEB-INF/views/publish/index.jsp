<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="form" uri="http://www.springframework.org/tags/form" %>
<%@ taglib prefix="paw" tagdir="/WEB-INF/tags" %>
<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<!DOCTYPE html>
<html>
    <head>
        <meta charset="UTF-8">
        <meta name="viewport" content="width=device-width, initial-scale=1">
        <title>Publicar equipamiento</title>

        <link href="https://cdn.jsdelivr.net/npm/bootstrap@5.3.8/dist/css/bootstrap.min.css" rel="stylesheet" integrity="sha384-sRIl4kxILFvY47J16cr9ZwB07vP4J8+LH7qKQnuqkuIAvNWLzeN8tE5YBujZqJLB" crossorigin="anonymous">
        <link href="https://cdn.jsdelivr.net/npm/bootstrap-icons@1.11.3/font/bootstrap-icons.css" rel="stylesheet">

        <link rel="stylesheet" href="${pageContext.request.contextPath}/css/colors.css" />
        <link rel="stylesheet" href="${pageContext.request.contextPath}/css/components.css" />
        <link rel="stylesheet" href="${pageContext.request.contextPath}/css/styles.css" />
    </head>

    <body class="page-bg publish-page">
        <script src="https://cdn.jsdelivr.net/npm/bootstrap@5.3.8/dist/js/bootstrap.bundle.min.js" integrity="sha384-FKyoEForCGlyvwx9Hj09JcYn3nv7wiPVlz7YYwJrWVcXK/BmnVDxM+D2scQbITxI" crossorigin="anonymous"></script>
        <paw:navbar></paw:navbar>

        <c:url var="publishPath" value="/publish" />
        <c:set var="redirectTarget" value="${pageContext.request.contextPath}${successRedirectUrl}" />

        <main class="publish-layout">
            <section class="publish-hero">
                <paw:h1 text="Publicar equipamiento" cssClass="publish-hero__title" />
                <paw:p text="Completa la información de tu producto para publicarlo" variant="subtitle" color="slate-600" cssClass="publish-hero__subtitle" />
            </section>

            <form:form modelAttribute="publishForm" action="${publishPath}" method="post" enctype="multipart/form-data" cssClass="publish-form">
                <c:if test="${not empty formError}">
                    <div class="publish-feedback">
                        <c:out value="${formError}" />
                    </div>
                </c:if>

                <paw:form-section title="Imágenes" description="Añade hasta 3 fotos de tu equipamiento">
                    <div class="publish-upload-shell">
                        <paw:image-upload
                            id="product-images"
                            path="productImages"
                            title="Arrastra imágenes aquí o"
                            ctaText="navega"
                            description="PNG, JPG hasta 10MB"
                            hintText="Podés subir un máximo de 3 imágenes." />
                    </div>
                </paw:form-section>

                <paw:form-section title="Información básica">
                    <div class="publish-grid publish-grid--single">
                        <div class="publish-grid publish-grid--two">
                            <paw:text-input path="publisherName" id="publisherName" label="Nombre de quien publica" placeholder="Ej: Martina" />
                            <paw:text-input path="publisherSurname" id="publisherSurname" label="Apellido de quien publica" placeholder="Ej: Pérez" />
                        </div>

                        <paw:text-input path="publisherEmail" id="publisherEmail" label="Email de quien publica" type="email" placeholder="tu-email@ejemplo.com" />

                        <paw:text-input path="title" id="title" label="Título del producto" placeholder="Ej: Campera Rossignol Hero" />

                        <paw:text-input path="description" id="description" label="Descripción" textarea="${true}" rows="${5}" placeholder="Describe las características y el estado de tu equipamiento..." />
                    </div>

                    <div class="publish-grid publish-grid--two">
                        <paw:text-input path="price" id="price" label="Precio por día" type="number" step="0.01" min="0.01" placeholder="45" />
                        <paw:dropdown path="currency" id="currency" label="Moneda" options="${currencies}" placeholder="Seleccionar..." />
                        <paw:dropdown path="location" id="location" label="Ubicación" options="${locations}" placeholder="Seleccionar..." />
                    </div>
                </paw:form-section>

                <paw:form-section title="Detalles del producto">
                    <div class="publish-grid publish-grid--two">
                        <paw:dropdown path="category" id="category" label="Categoría" options="${categories}" placeholder="Seleccionar..." />
                        <paw:text-input path="brand" id="brand" label="Marca" placeholder="Ej: Rossignol" />
                        <paw:dropdown path="size" id="size" label="Talla" options="${sizes}" placeholder="Seleccionar..." />
                        <paw:dropdown path="gender" id="gender" label="Género" options="${genders}" placeholder="Seleccionar..." />
                        <paw:dropdown path="condition" id="condition" label="Condición" options="${conditions}" placeholder="Seleccionar..." cssClass="publish-grid__item publish-grid__item--narrow" />
                    </div>
                </paw:form-section>

                <div class="publish-actions">
                    <paw:button text="Cancelar" variant="outline" size="lg" cssClass="publish-actions__button publish-actions__button--secondary" />
                    <paw:button text="Publicar producto" variant="primary" size="lg" cssClass="publish-actions__button publish-actions__button--primary" type="submit" />
                </div>
            </form:form>
        </main>

        <c:if test="${not empty publishSuccessMessage}">
            <div class="modal fade" id="publishSuccessModal" tabindex="-1" aria-labelledby="publishSuccessModalLabel" aria-hidden="true">
                <div class="modal-dialog modal-dialog-centered">
                    <div class="modal-content publish-success-modal">
                        <div class="modal-body text-center">
                            <div class="publish-success-modal__icon">
                                <i class="bi bi-check2-circle"></i>
                            </div>
                            <h2 class="publish-success-modal__title" id="publishSuccessModalLabel">Publicación creada</h2>
                            <p class="publish-success-modal__description">
                                <c:out value="${publishSuccessMessage}" />
                            </p>
                            <p class="publish-success-modal__redirect">Te estamos redirigiendo al inicio.</p>
                        </div>
                    </div>
                </div>
            </div>
        </c:if>

        <script>
            (function () {
                const input = document.getElementById('product-images');
                if (!input) {
                    return;
                }

                const root = input.closest('[data-upload-root="true"]');
                if (!root) {
                    return;
                }

                const summary = root.querySelector('[data-upload-summary="true"]');
                const hint = root.querySelector('[data-upload-hint="true"]');
                const maxImages = 3;

                const updateSummary = () => {
                    const files = Array.from(input.files || []);
                    if (!summary) {
                        return;
                    }

                    if (files.length === 0) {
                        summary.textContent = 'No seleccionaste imágenes todavía.';
                        if (hint) {
                            hint.textContent = 'Podés subir un máximo de 3 imágenes.';
                        }
                        return;
                    }

                    const names = files.map((file) => file.name).join(', ');
                    summary.textContent = files.length === 1
                        ? '1 imagen seleccionada.'
                        : files.length + ' imágenes seleccionadas.';

                    if (hint) {
                        hint.textContent = names;
                    }

                    if (files.length > maxImages) {
                        summary.textContent += ' Superaste el máximo permitido.';
                    }
                };

                input.addEventListener('change', updateSummary);
                updateSummary();
            }());

            (function () {
                const modalElement = document.getElementById('publishSuccessModal');
                if (!modalElement || typeof bootstrap === 'undefined') {
                    return;
                }

                const successModal = new bootstrap.Modal(modalElement, {
                    backdrop: 'static',
                    keyboard: false
                });

                successModal.show();

                window.setTimeout(function () {
                    window.location.href = '<c:out value="${redirectTarget}" />';
                }, 1800);
            }());
        </script>
    </body>
</html>
