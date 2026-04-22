(function () {
    var config = window.__publishFormConfig || {};
    var MAX = config.maxFiles || 7;
    var MAX_SIZE_MB = config.maxMb || 10;
    var MAX_SIZE_BYTES = MAX_SIZE_MB * 1024 * 1024;
    var SHOW_COVER_BADGE = !!config.showCoverBadge;
    var categoryGroupMap = config.categoryGroupMap || {};
    var sizeGroupMap = config.sizeGroupMap || {};
    var SIZELESS_GROUPS = ['EQUIPMENT', 'ACCESSORIES'];
    var orderedFiles = [];
    var onFilesChanged = function () {};

    initImageUpload();
    initFieldErrorClearing();
    initCategorySizeSync();
    initNumberInputs();
    initDoubleSubmitGuard();
    initRequiredFieldsGuard();

    function initImageUpload() {
        var input = document.getElementById('product-images');
        if (!input) return;

        var root = input.closest('[data-upload-root="true"]');
        var summary = root ? root.querySelector('[data-upload-summary="true"]') : null;
        var hint = root ? root.querySelector('[data-upload-hint="true"]') : null;
        var initialHint = hint ? hint.textContent : '';
        var previewGrid = document.getElementById('image-preview-grid');
        var sizeErrorEl = input.closest('.publish-field')
            ? input.closest('.publish-field').querySelector('[data-size-error="true"]')
            : null;
        var form = input.closest('form');

        var dragSrc = null;

        function fileKey(f) { return f.name + '|' + f.size + '|' + f.lastModified; }

        function syncInput() {
            var dt = new DataTransfer();
            orderedFiles.forEach(function (f) { dt.items.add(f); });
            input.files = dt.files;
        }

        function updateSummary() {
            if (!summary) return;
            var n = orderedFiles.length;
            if (n === 0) {
                summary.textContent = 'No seleccionaste imágenes todavía.';
                if (hint) hint.textContent = initialHint;
            } else {
                summary.textContent = n === 1 ? '1 imagen seleccionada.' : n + ' imágenes seleccionadas.';
                if (hint) {
                    var rem = MAX - n;
                    hint.textContent = rem > 0
                        ? 'Podés añadir ' + rem + ' imagen' + (rem > 1 ? 'es' : '') + ' más.'
                        : 'Ya alcanzaste el máximo de ' + MAX + ' imágenes.';
                }
            }
        }

        function setSizeError(msg) {
            if (!sizeErrorEl) return;
            if (msg) { sizeErrorEl.textContent = msg; sizeErrorEl.style.display = ''; }
            else { sizeErrorEl.textContent = ''; sizeErrorEl.style.display = 'none'; }
        }

        function removeAt(index) {
            orderedFiles.splice(index, 1);
            syncInput();
            renderPreview();
            updateSummary();
            onFilesChanged();
        }

        function moveTo(fromIndex, toIndex) {
            if (fromIndex === toIndex) return;
            var moved = orderedFiles.splice(fromIndex, 1)[0];
            orderedFiles.splice(toIndex, 0, moved);
            syncInput();
            renderPreview();
            updateSummary();
        }

        function buildCard(file, index) {
            var card = document.createElement('div');
            card.className = 'image-preview-card';
            card.draggable = true;
            card.dataset.index = String(index);

            var thumbWrap = document.createElement('div');
            thumbWrap.className = 'image-preview-card__thumb-wrap';

            var img = document.createElement('img');
            img.className = 'image-preview-card__thumb';
            img.alt = file.name;
            var objUrl = URL.createObjectURL(file);
            img.src = objUrl;
            img.addEventListener('load', function () { URL.revokeObjectURL(objUrl); }, { once: true });
            thumbWrap.appendChild(img);

            if (SHOW_COVER_BADGE && index === 0) {
                var badge = document.createElement('span');
                badge.className = 'image-preview-card__badge';
                badge.textContent = 'Portada';
                thumbWrap.appendChild(badge);
            }

            card.appendChild(thumbWrap);

            var footer = document.createElement('div');
            footer.className = 'image-preview-card__footer';

            var handle = document.createElement('span');
            handle.className = 'image-preview-card__handle';
            handle.setAttribute('aria-label', 'Arrastrar para reordenar');
            handle.innerHTML = '<i class="bi bi-grip-vertical" aria-hidden="true"></i>';
            footer.appendChild(handle);

            var name = document.createElement('span');
            name.className = 'image-preview-card__name';
            name.title = file.name;
            name.textContent = file.name;
            footer.appendChild(name);

            var del = document.createElement('button');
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
            card.addEventListener('dragleave', function () { card.classList.remove('image-preview-card--dragover'); });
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
            orderedFiles.forEach(function (file, i) { previewGrid.appendChild(buildCard(file, i)); });
        }

        if (form) {
            form.addEventListener('submit', function (e) {
                var oversized = orderedFiles.find(function (f) { return f.size > MAX_SIZE_BYTES; });
                if (oversized) {
                    e.preventDefault();
                    setSizeError('Cada imagen no puede superar los ' + MAX_SIZE_MB + ' MB.');
                }
            });
        }

        input.addEventListener('change', function () {
            var incoming = Array.from(input.files || []);
            var oversized = incoming.find(function (f) { return f.size > MAX_SIZE_BYTES; });
            setSizeError(oversized ? 'Cada imagen no puede superar los ' + MAX_SIZE_MB + ' MB.' : null);
            var existingKeys = new Set(orderedFiles.map(fileKey));
            incoming.forEach(function (f) {
                if (orderedFiles.length < MAX && !existingKeys.has(fileKey(f))) {
                    orderedFiles.push(f);
                    existingKeys.add(fileKey(f));
                }
            });
            syncInput();
            renderPreview();
            updateSummary();
            onFilesChanged();
        });

        updateSummary();
    }

    function initFieldErrorClearing() {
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
    }

    function initCategorySizeSync() {
        var categorySelect = document.getElementById('category');
        var sizeSelect = document.getElementById('size');
        if (!categorySelect || !sizeSelect) return;

        var sizeField = sizeSelect.closest('.publish-field');
        var sizeLabel = sizeField ? sizeField.querySelector('.publish-field__label') : null;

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
                if (item.value !== '' && sizeGroupMap[item.value] === group) addOption(item);
            });
        }

        rebuildSizeOptions(categorySelect.value || null);
        if (initialSizeValue) sizeSelect.value = initialSizeValue;

        categorySelect.addEventListener('change', function () {
            sizeSelect.value = '';
            rebuildSizeOptions(this.value || null);
        });
    }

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

    function initNumberInputs() {
        document.querySelectorAll('.publish-field input[type="number"]').forEach(function (input) {
            input.addEventListener('invalid', function (e) {
                if (input.validity.badInput) {
                    e.preventDefault();
                    showNumberError(input, 'Ingresá un valor numérico válido.');
                }
            });
            input.addEventListener('input', function () {
                if (!input.validity.badInput) clearNumberError(input);
            });
            input.addEventListener('wheel', function (e) {
                if (document.activeElement === input) { e.preventDefault(); input.blur(); }
            }, { passive: false });
        });
    }

    function initRequiredFieldsGuard() {
        var form = document.querySelector('.publish-form');
        if (!form) return;
        var submitBtn = form.querySelector('[type="submit"]');
        if (!submitBtn) return;

        function isSizeRequired() {
            var cat = document.getElementById('category');
            return cat && cat.value && SIZELESS_GROUPS.indexOf(categoryGroupMap[cat.value]) === -1;
        }

        function allRequiredFilled() {
            var title       = document.getElementById('title');
            var description = document.getElementById('description');
            var price       = document.getElementById('price');
            var currency    = document.getElementById('currency');
            var location    = document.getElementById('location');
            var category    = document.getElementById('category');
            var gender      = document.getElementById('gender');
            var condition   = document.getElementById('condition');
            var size        = document.getElementById('size');

            if (orderedFiles.length === 0)                                    return false;
            if (!title       || !title.value.trim())                          return false;
            if (!description || !description.value.trim())                    return false;
            if (!price       || !price.value || parseFloat(price.value) <= 0) return false;
            if (!currency    || !currency.value)                              return false;
            if (!location    || !location.value)                              return false;
            if (!category    || !category.value)                              return false;
            if (!gender      || !gender.value)                                return false;
            if (!condition   || !condition.value)                             return false;
            if (isSizeRequired() && (!size || !size.value))                   return false;
            return true;
        }

        function update() {
            submitBtn.disabled = !allRequiredFilled();
        }

        onFilesChanged = update;

        ['title', 'description', 'price', 'currency', 'location', 'category', 'gender', 'condition', 'size']
            .forEach(function (id) {
                var el = document.getElementById(id);
                if (!el) return;
                el.addEventListener('input', update);
                el.addEventListener('change', update);
            });

        update();
    }

    function initDoubleSubmitGuard() {
        var form = document.querySelector('.publish-form');
        if (!form) return;
        form.addEventListener('submit', function (e) {
            var blocked = false;
            form.querySelectorAll('input[type="number"]').forEach(function (input) {
                if (input.validity.badInput) {
                    e.preventDefault();
                    blocked = true;
                    showNumberError(input, 'Ingresá un valor numérico válido.');
                }
            });
            if (!blocked) {
                var submitBtn = form.querySelector('[type="submit"]');
                if (submitBtn) submitBtn.disabled = true;
            }
        });
    }
}());
