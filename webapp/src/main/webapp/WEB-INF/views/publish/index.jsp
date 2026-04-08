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
                    <paw:image-upload
                        id="product-images"
                        path="productImages"
                        title="Arrastra imágenes aquí o"
                        ctaText="navega"
                        description="PNG, JPG hasta 10MB"
                        hintText="Podés subir un máximo de 7 imágenes." />
                    <div id="image-preview-grid" class="image-preview-grid" style="display:none"></div>
                </paw:form-section>

                <paw:form-section title="Información personal">
                    <div class="publish-grid publish-grid--single">
                        <div class="publish-grid publish-grid--two">
                            <paw:text-input path="publisherName" id="publisherName" label="Nombre" placeholder="Tu nombre" />
                            <paw:text-input path="publisherSurname" id="publisherSurname" label="Apellido" placeholder="Tu apellido" />
                        </div>

                        <paw:text-input path="publisherEmail" id="publisherEmail" label="Email" type="email" placeholder="tu@email.com" />
                    </div>
                </paw:form-section>

                <paw:form-section title="Detalles del producto">
                    <div class="publish-grid publish-grid--single">
                        <paw:text-input path="title" id="title" label="Título del producto *" placeholder="Ej.: Campera Rossignol Hero" />

                        <paw:text-input path="description" id="description" label="Descripción *" textarea="${true}" rows="${5}" placeholder="Describe las características y el estado de tu equipamiento..." />
                    </div>

                    <div class="publish-grid publish-grid--two">
                        <paw:text-input path="price" id="price" label="Precio por día *" type="number" step="0.01" min="0.01" placeholder="Ej.: 45" />
                        <paw:dropdown path="currency" id="currency" label="Moneda *" options="${currencies}" placeholder="Seleccionar..." />
                        <paw:dropdown path="location" id="location" label="Ubicación *" options="${locations}" placeholder="Seleccionar..." />
                        <paw:dropdown path="category" id="category" label="Categoría *" options="${categories}" placeholder="Seleccionar..." />
                        <paw:text-input path="brand" id="brand" label="Marca" placeholder="Ej.: Rossignol" />
                        <paw:dropdown path="size" id="size" label="Talla" options="${sizes}" placeholder="Seleccionar..." />
                        <paw:dropdown path="gender" id="gender" label="Género *" options="${genders}" placeholder="Seleccionar..." />
                        <paw:dropdown path="condition" id="condition" label="Condición *" options="${conditions}" placeholder="Seleccionar..." />
                    </div>
                </paw:form-section>

                <div class="publish-actions">
                    <paw:button text="Cancelar" variant="outline" size="lg" cssClass="publish-actions__button publish-actions__button--secondary" onclick="goBackOrHome(); return false;" />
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
            function goBackOrHome() {
                var ref = document.referrer;
                if (ref && ref.indexOf(window.location.host) !== -1) {
                    history.back();
                } else {
                    window.location.href = '${pageContext.request.contextPath}/';
                }
            }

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

            const MAX_SIZE_MB = 10;
            const MAX_SIZE_BYTES = MAX_SIZE_MB * 1024 * 1024;
            const sizeError = input.closest('.publish-field') ? input.closest('.publish-field').querySelector('[data-size-error="true"]') : null;
            const form = input.closest('form');

            function setSizeError(msg) {
                if (!sizeError) return;
                if (msg) {
                    sizeError.textContent = msg;
                    sizeError.style.display = '';
                } else {
                    sizeError.textContent = '';
                    sizeError.style.display = 'none';
                }
            }

            if (form) {
                form.addEventListener('submit', function (e) {
                    const oversized = orderedFiles.find(function (f) { return f.size > MAX_SIZE_BYTES; });
                    if (oversized) {
                        e.preventDefault();
                        setSizeError('Cada imagen no puede superar los ' + MAX_SIZE_MB + ' MB.');
                    }
                });
            }


            input.addEventListener('change', function () {
                const incoming = Array.from(input.files || []);
                const oversized = incoming.find(function (f) { return f.size > MAX_SIZE_BYTES; });
                setSizeError(oversized ? 'Cada imagen no puede superar los ' + MAX_SIZE_MB + ' MB.' : null);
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

        (function () {
            document.querySelectorAll('.publish-field input, .publish-field textarea, .publish-field select').forEach(function (el) {
                var events = el.type === 'file' ? ['change'] : ['input', 'change'];
                events.forEach(function (evt) {
                    el.addEventListener(evt, function () {
                        var field = el.closest('.publish-field');
                        if (!field) return;
                        field.querySelectorAll('.publish-field__error:not([data-size-error])').forEach(function (err) {
                            err.style.display = 'none';
                        });
                        if (el.type === 'file') {
                            el.classList.remove('publish-upload__input--error');
                            var shell = field.querySelector('.publish-upload-shell');
                            if (shell) shell.classList.remove('publish-upload-shell--error');
                        } else {
                            el.classList.remove('publish-field__control--error');
                        }
                    });
                });
            });
        }());

        (function () {
            var categorySelect = document.getElementById('category');
            var sizeSelect = document.getElementById('size');
            if (!categorySelect || !sizeSelect) return;

            var sizeField = sizeSelect.closest('.publish-field');
            var sizeLabel = sizeField ? sizeField.querySelector('.publish-field__label') : null;

            var categoryGroupMap = {
                <c:forEach items="${categoryGroupMap}" var="entry" varStatus="vs">"${entry.key}": "${entry.value}"<c:if test="${!vs.last}">, </c:if></c:forEach>
            };

            var sizeGroupMap = {
                <c:forEach items="${sizeGroupMap}" var="entry" varStatus="vs">"${entry.key}": "${entry.value}"<c:if test="${!vs.last}">, </c:if></c:forEach>
            };

            var SIZELESS_GROUPS = ['EQUIPMENT', 'ACCESSORIES'];

            var allSizeOptions = Array.prototype.slice.call(sizeSelect.options).map(function (opt) {
                return { value: opt.value, text: opt.text };
            });

            var initialSizeValue = sizeSelect.value;

            function addOption(item) {
                var opt = document.createElement('option');
                opt.value = item.value;
                opt.text = item.text;
                sizeSelect.add(opt);
            }

            function updateSizeLabel() {
                if (!sizeLabel) return;
                sizeLabel.textContent = sizeSelect.disabled ? 'Talla' : 'Talla *';
            }

            function rebuildSizeOptions(selectedCategory) {
                while (sizeSelect.options.length) sizeSelect.remove(0);

                var placeholder = allSizeOptions.filter(function (o) { return o.value === ''; })[0];

                if (!selectedCategory || SIZELESS_GROUPS.indexOf(categoryGroupMap[selectedCategory]) !== -1) {
                    sizeSelect.disabled = true;
                    updateSizeLabel();
                    if (placeholder) addOption(placeholder);
                    sizeSelect.value = '';
                    return;
                }

                var group = categoryGroupMap[selectedCategory];
                sizeSelect.disabled = false;
                updateSizeLabel();
                if (placeholder) addOption(placeholder);
                allSizeOptions.forEach(function (item) {
                    if (item.value !== '' && sizeGroupMap[item.value] === group) {
                        addOption(item);
                    }
                });
            }

            rebuildSizeOptions(categorySelect.value || null);

            if (initialSizeValue) {
                sizeSelect.value = initialSizeValue;
            }

            categorySelect.addEventListener('change', function () {
                sizeSelect.value = '';
                rebuildSizeOptions(this.value || null);
            });
        }());

        (function () {
            function showNumberError(input, msg) {
                var field = input.closest('.publish-field');
                if (!field) return;
                var err = field.querySelector('.publish-field__error[data-number-error="true"]');
                if (!err) {
                    err = document.createElement('p');
                    err.className = 'publish-field__error';
                    err.setAttribute('data-number-error', 'true');
                    field.appendChild(err);
                }
                err.textContent = msg;
                err.style.display = '';
                input.classList.add('publish-field__control--error');
            }

            function clearNumberError(input) {
                input.setCustomValidity('');
                var field = input.closest('.publish-field');
                if (!field) return;
                var err = field.querySelector('.publish-field__error[data-number-error="true"]');
                if (err) err.style.display = 'none';
                input.classList.remove('publish-field__control--error');
            }

            document.querySelectorAll('.publish-field input[type="number"]').forEach(function (input) {
                input.addEventListener('invalid', function (e) {
                    if (input.validity.badInput) {
                        e.preventDefault();
                        showNumberError(input, 'Ingres\u00e1 un valor num\u00e9rico v\u00e1lido.');
                    }
                });
                input.addEventListener('input', function () {
                    if (!input.validity.badInput) {
                        clearNumberError(input);
                    }
                });
            });

            var publishForm = document.querySelector('form[action$="/publish"]');
            if (publishForm) {
                publishForm.addEventListener('submit', function (e) {
                    var blocked = false;
                    publishForm.querySelectorAll('input[type="number"]').forEach(function (input) {
                        if (input.validity.badInput) {
                            e.preventDefault();
                            blocked = true;
                            showNumberError(input, 'Ingres\u00e1 un valor num\u00e9rico v\u00e1lido.');
                        }
                    });
                    if (!blocked) {
                        var submitBtn = publishForm.querySelector('[type="submit"]');
                        if (submitBtn) {
                            submitBtn.disabled = true;
                        }
                    }
                });
            }
        }());
        </script>
        </div>
        <paw:footer></paw:footer>
    </body>
</html>
