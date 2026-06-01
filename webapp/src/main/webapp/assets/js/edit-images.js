(function () {
    var gallery = document.getElementById('edit-image-gallery');
    var hiddenContainer = document.getElementById('existing-image-inputs');
    if (!gallery || !hiddenContainer) return;

    var contextPath = gallery.dataset.contextPath || '';
    // Localized strings resolved server-side; shared with publish-form.js via the same config object.
    var i18n = (window.__publishFormConfig || {}).i18n || {};
    var dataEl = document.getElementById('edit-image-data');
    var order;
    try {
        order = dataEl ? JSON.parse(dataEl.textContent) : [];
    } catch (e) {
        order = [];
    }

    var dragSrc = null;

    function syncHiddenInputs() {
        hiddenContainer.innerHTML = '';
        order.forEach(function (id, i) {
            var input = document.createElement('input');
            input.type = 'hidden';
            input.name = 'existingImageOrder[' + i + ']';
            input.value = String(id);
            hiddenContainer.appendChild(input);
        });
    }

    function removeAt(index) {
        order.splice(index, 1);
        renderGallery();
        syncHiddenInputs();
    }

    function moveTo(fromIndex, toIndex) {
        if (fromIndex === toIndex) return;
        var moved = order.splice(fromIndex, 1)[0];
        order.splice(toIndex, 0, moved);
        renderGallery();
        syncHiddenInputs();
    }

    function buildCard(imageId, index) {
        var card = document.createElement('div');
        card.className = 'image-preview-card';
        card.draggable = true;
        card.dataset.imageId = String(imageId);

        var thumbWrap = document.createElement('div');
        thumbWrap.className = 'image-preview-card__thumb-wrap';

        var img = document.createElement('img');
        img.className = 'image-preview-card__thumb';
        img.src = contextPath + '/images/' + imageId;
        img.alt = i18n.photoAlt || '';
        thumbWrap.appendChild(img);
        card.appendChild(thumbWrap);

        var footer = document.createElement('div');
        footer.className = 'image-preview-card__footer';

        var handle = document.createElement('span');
        handle.className = 'image-preview-card__handle';
        handle.setAttribute('aria-label', i18n.dragToReorder || '');
        handle.innerHTML = '<i class="bi bi-grip-vertical" aria-hidden="true"></i>';
        footer.appendChild(handle);

        // spacer — keeps handle left / delete right, matching publish-form layout
        var spacer = document.createElement('span');
        spacer.className = 'image-preview-card__name';
        footer.appendChild(spacer);

        var del = document.createElement('button');
        del.type = 'button';
        del.className = 'image-preview-card__delete';
        del.setAttribute('aria-label', i18n.removeImage || '');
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
            gallery.querySelectorAll('.image-preview-card').forEach(function (c) {
                c.classList.remove('image-preview-card--dragging', 'image-preview-card--dragover');
            });
        });
        card.addEventListener('dragover', function (e) {
            e.preventDefault();
            e.dataTransfer.dropEffect = 'move';
            if (dragSrc !== null && dragSrc !== index) {
                gallery.querySelectorAll('.image-preview-card').forEach(function (c) {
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

    function renderGallery() {
        gallery.innerHTML = '';
        gallery.style.display = order.length > 0 ? 'grid' : 'none';
        order.forEach(function (imageId, index) {
            gallery.appendChild(buildCard(imageId, index));
        });
    }

    syncHiddenInputs();
    renderGallery();
})();
