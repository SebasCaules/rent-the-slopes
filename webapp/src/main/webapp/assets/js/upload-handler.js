/**
 * Generic file-upload widget: previews, summary, per-file size blocking.
 * Exposes window.UploadHandler.init(opts) so both the product and review
 * forms can share the same behaviour without duplicating code.
 *
 * opts:
 *   inputId        {string}   – id of the <input type="file">
 *   previewGridId  {string}   – id of the preview-grid container (optional)
 *   maxFiles       {number}   – default 7
 *   maxSizeMb      {number}   – default 10
 *   showCoverBadge {boolean}  – show "Portada" badge on first card
 *   i18n           {object}   – localised strings (see below)
 *   onFilesChanged {function} – called after orderedFiles mutates
 *
 * Returns { getFiles } or null when the input is not found.
 */
(function () {
    'use strict';

    function fmt(template, value) {
        return String(template == null ? '' : template).replace('{0}', value);
    }

    function pluralize(count, oneText, manyText) {
        return count === 1
            ? String(oneText == null ? '' : oneText)
            : fmt(manyText, count);
    }

    function initUpload(opts) {
        var inputId         = opts.inputId;
        var MAX             = opts.maxFiles || 7;
        var MAX_SIZE_MB     = opts.maxSizeMb || 10;
        var MAX_SIZE_BYTES  = MAX_SIZE_MB * 1024 * 1024;
        var SHOW_COVER      = !!opts.showCoverBadge;
        var I18N            = opts.i18n || {};
        var onFilesChanged  = typeof opts.onFilesChanged === 'function'
                                ? opts.onFilesChanged : function () {};

        var input = document.getElementById(inputId);
        if (!input) return null;

        var root        = input.closest('[data-upload-root="true"]');
        var summary     = root ? root.querySelector('[data-upload-summary="true"]') : null;
        var hint        = root ? root.querySelector('[data-upload-hint="true"]')    : null;
        var initialHint = hint ? hint.textContent : '';
        var previewGrid = opts.previewGridId
                            ? document.getElementById(opts.previewGridId) : null;
        var sizeErrorEl = input.closest('.publish-field')
                            ? input.closest('.publish-field')
                                   .querySelector('[data-size-error="true"]')
                            : null;
        var form        = input.closest('form');
        var dragSrc     = null;
        var orderedFiles = [];

        /* ── helpers ─────────────────────────────────────────────────── */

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
                summary.textContent = I18N.summaryEmpty || '';
                if (hint) hint.textContent = initialHint;
            } else {
                summary.textContent = pluralize(n, I18N.summaryOne, I18N.summaryMany);
                if (hint) {
                    var rem = MAX - n;
                    hint.textContent = rem > 0
                        ? pluralize(rem, I18N.remainingOne, I18N.remainingMany)
                        : fmt(I18N.max, MAX);
                }
            }
        }

        function setSizeError(msg) {
            if (!sizeErrorEl) return;
            if (msg) {
                sizeErrorEl.textContent = msg;
                sizeErrorEl.classList.remove('is-hidden');
            } else {
                sizeErrorEl.textContent = '';
                sizeErrorEl.classList.add('is-hidden');
            }
        }

        /* ── file management ─────────────────────────────────────────── */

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

        /* ── preview card ─────────────────────────────────────────────── */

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
            img.addEventListener('load', function () {
                URL.revokeObjectURL(objUrl);
            }, { once: true });
            thumbWrap.appendChild(img);

            if (SHOW_COVER && index === 0) {
                var badge = document.createElement('span');
                badge.className = 'image-preview-card__badge';
                badge.textContent = I18N.coverBadge || '';
                thumbWrap.appendChild(badge);
            }

            card.appendChild(thumbWrap);

            var footer = document.createElement('div');
            footer.className = 'image-preview-card__footer';

            var handle = document.createElement('span');
            handle.className = 'image-preview-card__handle';
            handle.setAttribute('aria-label', I18N.dragToReorder || '');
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
            del.setAttribute('aria-label', I18N.removeImage || '');
            del.innerHTML = '<i class="bi bi-x-lg" aria-hidden="true"></i>';
            del.addEventListener('click', function () { removeAt(index); });
            footer.appendChild(del);

            card.appendChild(footer);

            /* drag-to-reorder */
            card.addEventListener('dragstart', function (e) {
                dragSrc = index;
                e.dataTransfer.effectAllowed = 'move';
                card.classList.add('image-preview-card--dragging');
            });
            card.addEventListener('dragend', function () {
                dragSrc = null;
                document.querySelectorAll('.image-preview-card').forEach(function (c) {
                    c.classList.remove('image-preview-card--dragging',
                                       'image-preview-card--dragover');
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

        /* ── events ──────────────────────────────────────────────────── */

        if (form) {
            // Capture phase so this fires before any double-submit guard registered
            // by the calling page. If submission is blocked here, the guard can check
            // e.defaultPrevented and leave the button enabled so the user can fix the
            // file and retry.
            form.addEventListener('submit', function (e) {
                var oversized = orderedFiles.find(function (f) {
                    return f.size > MAX_SIZE_BYTES;
                });
                if (oversized) {
                    e.preventDefault();
                    setSizeError(fmt(I18N.sizeError, MAX_SIZE_MB));
                }
            }, true);
        }

        input.addEventListener('change', function () {
            var incoming = Array.from(input.files || []);
            var oversized = incoming.find(function (f) { return f.size > MAX_SIZE_BYTES; });
            setSizeError(oversized ? fmt(I18N.sizeError, MAX_SIZE_MB) : null);

            var existingKeys = new Set(orderedFiles.map(fileKey));
            incoming.forEach(function (f) {
                if (orderedFiles.length < MAX
                        && !existingKeys.has(fileKey(f))
                        && f.size <= MAX_SIZE_BYTES) {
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

        return { getFiles: function () { return orderedFiles; } };
    }

    window.UploadHandler = { init: initUpload };
}());
