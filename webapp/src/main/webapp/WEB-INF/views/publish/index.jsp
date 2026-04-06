<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="form" uri="http://www.springframework.org/tags/form" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>
<%@ taglib prefix="paw" tagdir="/WEB-INF/tags" %>
<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<!DOCTYPE html>
<html>
    <head>
        <%@ include file="/WEB-INF/views/layout/head.jsp" %>
        <title>Publicar equipamiento</title>
        <link rel="stylesheet" href="${pageContext.request.contextPath}/css/styles.css" />
    </head>

    <body class="page-bg publish-page">
        <script src="https://cdn.jsdelivr.net/npm/bootstrap@5.3.8/dist/js/bootstrap.bundle.min.js" integrity="sha384-FKyoEForCGlyvwx9Hj09JcYn3nv7wiPVlz7YYwJrWVcXK/BmnVDxM+D2scQbITxI" crossorigin="anonymous"></script>
        <paw:navbar></paw:navbar>

        <div class="container">

        <c:set var="redirectTarget" value="${pageContext.request.contextPath}${successRedirectUrl}" />


            <section class="section-secondary text-center">
                <paw:h1 text="Publicar equipamiento" cssClass="publish-hero__title" />
                <paw:p text="Completa la información de tu producto para publicarlo"  color="slate-600" cssClass="mb-4" />
            </section>
        <main class="publish-layout">

            <form:form modelAttribute="publishForm" action="${pageContext.request.contextPath}/publish" method="post" enctype="multipart/form-data" cssClass="publish-form">
                <c:if test="${not empty formError}">
                    <div class="publish-feedback">
                        <c:out value="${formError}" />
                    </div>
                </c:if>

                <paw:form-section title="Imágenes" description="Añade hasta 7 fotos de tu equipamiento">
                    <spring:bind path="publishForm.productImages">
                        <c:if test="${status.error}">
                            <p class="publish-field__error publish-field__error--upload">
                                <c:out value="${status.errorMessage}" />
                            </p>
                        </c:if>
                        <c:set var="uploadShellHasError" value="${status.error}" />
                    </spring:bind>
                    <div class="publish-upload-shell${uploadShellHasError ? ' publish-upload-shell--error' : ''}">
                        <paw:image-upload
                            id="product-images"
                            path="productImages"
                            title="Arrastra imágenes aquí o"
                            ctaText="navega"
                            description="PNG, JPG hasta 10MB"
                            hintText="Podés subir un máximo de 7 imágenes." />
                    </div>
                    <div id="image-preview-grid" class="image-preview-grid" style="display:none"></div>
                </paw:form-section>

                <paw:form-section title="Información básica">
                    <div class="publish-grid publish-grid--single">
                        <div class="publish-grid publish-grid--two">
                            <paw:text-input path="publisherName" id="publisherName" label="Nombre" placeholder="Tu nombre" />
                            <paw:text-input path="publisherSurname" id="publisherSurname" label="Apellido" placeholder="Tu apellido" />
                        </div>

                        <paw:text-input path="publisherEmail" id="publisherEmail" label="Email" type="email" placeholder="tu@email.com" />

                        <paw:text-input path="title" id="title" label="Título del producto" placeholder="Ej.: Campera Rossignol Hero" />

                        <paw:text-input path="description" id="description" label="Descripción" textarea="${true}" rows="${5}" placeholder="Describe las características y el estado de tu equipamiento..." />
                    </div>

                    <div class="publish-grid publish-grid--two">
                        <paw:text-input path="price" id="price" label="Precio por día" type="number" step="0.01" min="0.01" placeholder="Ej.: 45" />
                        <paw:dropdown path="currency" id="currency" label="Moneda" options="${currencies}" placeholder="Seleccionar..." />
                        <paw:dropdown path="location" id="location" label="Ubicación" options="${locations}" placeholder="Seleccionar..." />
                    </div>
                </paw:form-section>

                <paw:form-section title="Detalles del producto">
                    <div class="publish-grid publish-grid--two">
                        <paw:dropdown path="category" id="category" label="Categoría" options="${categories}" placeholder="Seleccionar..." />
                        <paw:text-input path="brand" id="brand" label="Marca" placeholder="Ej.: Rossignol" />
                        <paw:dropdown path="size" id="size" label="Talla" options="${sizes}" placeholder="Seleccionar..." />
                        <paw:dropdown path="gender" id="gender" label="Género" options="${genders}" placeholder="Seleccionar..." />
                        <paw:dropdown path="condition" id="condition" label="Condición" options="${conditions}" placeholder="Seleccionar..." cssClass="publish-grid__item publish-grid__item--narrow" />
                    </div>
                </paw:form-section>

                <div class="publish-actions">
                    <paw:button text="Cancelar" variant="outline" size="lg" cssClass="publish-actions__button publish-actions__button--secondary" onclick="history.back(); return false;" />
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
            if (!input) return;

            const root = input.closest('[data-upload-root="true"]');
            const summary = root ? root.querySelector('[data-upload-summary="true"]') : null;
            const hint    = root ? root.querySelector('[data-upload-hint="true"]')    : null;
            const previewGrid = document.getElementById('image-preview-grid');
            const MAX = 7;

            let orderedFiles = [];
            let dragSrc = null;

            function fileKey(f) {
                return f.name + '|' + f.size + '|' + f.lastModified;
            }

            function syncInput() {
                const dt = new DataTransfer();
                orderedFiles.forEach(function (f) { dt.items.add(f); });
                input.files = dt.files;
            }

            function updateSummary() {
                if (!summary) return;
                const n = orderedFiles.length;
                if (n === 0) {
                    summary.textContent = 'No seleccionaste imágenes todavía.';
                    if (hint) hint.textContent = 'Podés subir un máximo de 7 imágenes.';
                } else {
                    summary.textContent = n === 1 ? '1 imagen seleccionada.' : n + ' imágenes seleccionadas.';
                    if (hint) {
                        const rem = MAX - n;
                        hint.textContent = rem > 0
                            ? 'Podés añadir ' + rem + ' imagen' + (rem > 1 ? 'es' : '') + ' más.'
                            : 'Ya alcanzaste el máximo de ' + MAX + ' imágenes.';
                    }
                }
            }

            function removeAt(index) {
                orderedFiles.splice(index, 1);
                syncInput();
                renderPreview();
                updateSummary();
            }

            function moveTo(fromIndex, toIndex) {
                if (fromIndex === toIndex) return;
                const moved = orderedFiles.splice(fromIndex, 1)[0];
                orderedFiles.splice(toIndex, 0, moved);
                syncInput();
                renderPreview();
                updateSummary();
            }

            function buildCard(file, index) {
                const card = document.createElement('div');
                card.className = 'image-preview-card';
                card.draggable = true;
                card.dataset.index = String(index);

                const thumbWrap = document.createElement('div');
                thumbWrap.className = 'image-preview-card__thumb-wrap';

                const img = document.createElement('img');
                img.className = 'image-preview-card__thumb';
                img.alt = file.name;
                const objUrl = URL.createObjectURL(file);
                img.src = objUrl;
                img.addEventListener('load', function () { URL.revokeObjectURL(objUrl); }, { once: true });
                thumbWrap.appendChild(img);

                if (index === 0) {
                    const badge = document.createElement('span');
                    badge.className = 'image-preview-card__badge';
                    badge.textContent = 'Portada';
                    thumbWrap.appendChild(badge);
                }

                card.appendChild(thumbWrap);

                const footer = document.createElement('div');
                footer.className = 'image-preview-card__footer';

                const handle = document.createElement('span');
                handle.className = 'image-preview-card__handle';
                handle.setAttribute('aria-label', 'Arrastrar para reordenar');
                handle.innerHTML = '<i class="bi bi-grip-vertical" aria-hidden="true"></i>';
                footer.appendChild(handle);

                const name = document.createElement('span');
                name.className = 'image-preview-card__name';
                name.title = file.name;
                name.textContent = file.name;
                footer.appendChild(name);

                const del = document.createElement('button');
                del.type = 'button';
                del.className = 'image-preview-card__delete';
                del.setAttribute('aria-label', 'Eliminar imagen');
                del.innerHTML = '<i class="bi bi-x-lg" aria-hidden="true"></i>';
                del.addEventListener('click', function () { removeAt(index); });
                footer.appendChild(del);

                card.appendChild(footer);

                card.addEventListener('dragstart', function (e) {
                    dragSrc = index;
                    e.dataTransfer.effectAllowed = 'move';
                    card.classList.add('image-preview-card--dragging');
                });
                card.addEventListener('dragend', function () {
                    dragSrc = null;
                    document.querySelectorAll('.image-preview-card').forEach(function (c) {
                        c.classList.remove('image-preview-card--dragging', 'image-preview-card--dragover');
                    });
                });
                card.addEventListener('dragover', function (e) {
                    e.preventDefault();
                    e.dataTransfer.dropEffect = 'move';
                    if (dragSrc !== null && dragSrc !== index) {
                        document.querySelectorAll('.image-preview-card').forEach(function (c) {
                            c.classList.remove('image-preview-card--dragover');
                        });
                        card.classList.add('image-preview-card--dragover');
                    }
                });
                card.addEventListener('dragleave', function () {
                    card.classList.remove('image-preview-card--dragover');
                });
                card.addEventListener('drop', function (e) {
                    e.preventDefault();
                    if (dragSrc !== null) moveTo(dragSrc, index);
                });

                return card;
            }

            function renderPreview() {
                if (!previewGrid) return;
                if (orderedFiles.length === 0) {
                    previewGrid.style.display = 'none';
                    previewGrid.innerHTML = '';
                    return;
                }
                previewGrid.style.display = 'grid';
                previewGrid.innerHTML = '';
                orderedFiles.forEach(function (file, i) {
                    previewGrid.appendChild(buildCard(file, i));
                });
            }

            input.addEventListener('change', function () {
                const incoming = Array.from(input.files || []);
                const existingKeys = new Set(orderedFiles.map(fileKey));
                incoming.forEach(function (f) {
                    if (orderedFiles.length < MAX && !existingKeys.has(fileKey(f))) {
                        orderedFiles.push(f);
                        existingKeys.add(fileKey(f));
                    }
                });
                syncInput();
                renderPreview();
                updateSummary();
            });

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
        </div>
    </body>
</html>
