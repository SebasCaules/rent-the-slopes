(function () {
    var config = window.__publishFormConfig || {};
    var MAX = config.maxFiles || 7;
    var MAX_SIZE_MB = config.maxMb || 10;
    var MAX_SIZE_BYTES = MAX_SIZE_MB * 1024 * 1024;
    var SHOW_COVER_BADGE = !!config.showCoverBadge;
    var REQUIRE_PHOTOS = config.requirePhotos !== false;
    var categoryGroupMap = config.categoryGroupMap || {};
    var sizeGroupMap = config.sizeGroupMap || {};
    // Which groups take no size is a domain rule (Category.usesSize()) — the server injects it
    // via the config (PublicationFormOptionsHelper#buildSizelessGroups), never hardcoded here.
    var SIZELESS_GROUPS = config.sizelessGroups || [];
    // Localized strings resolved server-side (see PublicationFormOptionsHelper#buildJsMessages).
    var I18N = config.i18n || {};
    // Overridden by initRequiredFieldsGuard when it is active (publish/replicate forms).
    var onFilesChanged = function () {};

    var uploadHandler = window.UploadHandler
        ? window.UploadHandler.init({
            inputId:       'product-images',
            previewGridId: 'image-preview-grid',
            maxFiles:      MAX,
            maxSizeMb:     MAX_SIZE_MB,
            showCoverBadge: SHOW_COVER_BADGE,
            i18n:          I18N,
            onFilesChanged: function () { onFilesChanged(); }
          })
        : null;

    initFieldErrorClearing();
    initCategorySizeSync();
    initNumberInputs();
    initDoubleSubmitGuard();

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

        function rebuildSizeOptions(selectedCategory) {
            while (sizeSelect.options.length) sizeSelect.remove(0);
            var placeholder = allSizeOptions.filter(function (o) { return o.value === ''; })[0];
            if (!selectedCategory || SIZELESS_GROUPS.indexOf(categoryGroupMap[selectedCategory]) !== -1) {
                if (sizeField) sizeField.style.display = 'none';
                if (placeholder) addOption(placeholder);
                sizeSelect.value = '';
                return;
            }
            var group = categoryGroupMap[selectedCategory];
            if (sizeField) sizeField.style.display = '';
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
                    showNumberError(input, I18N.numberInvalid || '');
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
            var location    = document.getElementById('locationId');
            var category    = document.getElementById('category');
            var gender      = document.getElementById('gender');
            var condition   = document.getElementById('condition');
            var size        = document.getElementById('size');

            var files = uploadHandler ? uploadHandler.getFiles() : [];
            if (REQUIRE_PHOTOS && files.length === 0)                              return false;
            if (files.some(function (f) { return f.size > MAX_SIZE_BYTES; }))      return false;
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

        ['title', 'description', 'price', 'currency', 'locationId', 'category', 'gender', 'condition', 'size']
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
                    showNumberError(input, I18N.numberInvalid || '');
                }
            });
            if (!blocked && !e.defaultPrevented) {
                var submitBtn = form.querySelector('[type="submit"]');
                if (submitBtn) submitBtn.disabled = true;
            }
        });
    }
}());
