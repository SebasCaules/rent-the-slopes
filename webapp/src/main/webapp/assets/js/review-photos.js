(function () {
    'use strict';

    var overlay, imgEl, prevBtn, nextBtn, closeBtn;
    var currentPhotos = [];
    var currentIndex  = 0;

    function buildOverlay() {
        if (overlay) return;

        overlay = document.createElement('div');
        overlay.className = 'lightbox-overlay review-photo-lightbox';
        overlay.setAttribute('role', 'dialog');
        overlay.setAttribute('aria-modal', 'true');

        closeBtn = document.createElement('button');
        closeBtn.className = 'lightbox__close';
        closeBtn.innerHTML = '&times;';
        var closeLabelEl = document.getElementById('review-lightbox-close-label');
        closeBtn.setAttribute('aria-label',
            closeLabelEl ? closeLabelEl.textContent.trim() : 'Close');

        var prevLabelEl = document.getElementById('review-lightbox-prev-label');
        var nextLabelEl = document.getElementById('review-lightbox-next-label');

        prevBtn = document.createElement('button');
        prevBtn.className = 'lightbox__arrow lightbox__arrow--prev';
        prevBtn.setAttribute('aria-label',
            prevLabelEl ? prevLabelEl.textContent.trim() : 'Previous');
        prevBtn.innerHTML = '<i class="bi bi-chevron-left" aria-hidden="true"></i>';

        nextBtn = document.createElement('button');
        nextBtn.className = 'lightbox__arrow lightbox__arrow--next';
        nextBtn.setAttribute('aria-label',
            nextLabelEl ? nextLabelEl.textContent.trim() : 'Next');
        nextBtn.innerHTML = '<i class="bi bi-chevron-right" aria-hidden="true"></i>';

        imgEl = document.createElement('img');
        imgEl.className = 'lightbox__img';
        imgEl.alt = '';

        overlay.appendChild(closeBtn);
        overlay.appendChild(prevBtn);
        overlay.appendChild(imgEl);
        overlay.appendChild(nextBtn);
        document.body.appendChild(overlay);

        overlay.addEventListener('click', function (e) {
            if (e.target === overlay) close();
        });
        closeBtn.addEventListener('click', close);
        prevBtn.addEventListener('click', function (e) {
            e.stopPropagation();
            navigate(-1);
        });
        nextBtn.addEventListener('click', function (e) {
            e.stopPropagation();
            navigate(1);
        });
        document.addEventListener('keydown', function (e) {
            if (!overlay.classList.contains('lightbox-overlay--visible')) return;
            if (e.key === 'Escape')     close();
            if (e.key === 'ArrowLeft')  navigate(-1);
            if (e.key === 'ArrowRight') navigate(1);
        });
    }

    function open(photos, index) {
        buildOverlay();
        currentPhotos = photos;
        currentIndex  = index;
        updateImage();
        overlay.classList.add('lightbox-overlay--visible');
        var hasManyPhotos = currentPhotos.length > 1;
        prevBtn.style.display = hasManyPhotos ? '' : 'none';
        nextBtn.style.display = hasManyPhotos ? '' : 'none';
        closeBtn.focus();
    }

    function close() {
        if (!overlay) return;
        overlay.classList.remove('lightbox-overlay--visible');
    }

    function navigate(dir) {
        currentIndex = (currentIndex + dir + currentPhotos.length) % currentPhotos.length;
        updateImage();
    }

    function updateImage() {
        imgEl.src = currentPhotos[currentIndex];
    }

    document.addEventListener('click', function (e) {
        var btn = e.target.closest ? e.target.closest('.review-card__photo-btn') : null;
        if (!btn) return;
        var container = btn.closest ? btn.closest('[data-review-photos]') : null;
        if (!container) return;

        var allBtns = container.querySelectorAll('.review-card__photo-btn');
        var photos  = [];
        for (var i = 0; i < allBtns.length; i++) {
            photos.push(allBtns[i].getAttribute('data-photo-src'));
        }

        var idx = parseInt(btn.getAttribute('data-photo-index'), 10);
        if (isNaN(idx)) idx = 0;
        open(photos, idx);
    });
}());
