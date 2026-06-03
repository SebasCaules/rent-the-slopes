(function () {
    'use strict';

    var form = document.querySelector('.review-card-form');
    if (!form) return;

    // ---- Image upload (previews + size blocking, shared with product forms) ----
    (function () {
        var el = document.getElementById('review-upload-config');
        if (!el || !window.UploadHandler) return;
        var config = {};
        try { config = JSON.parse(el.dataset.config); } catch (e) { return; }
        window.UploadHandler.init({
            inputId:       'review-images',
            previewGridId: 'review-image-preview-grid',
            maxFiles:      config.maxFiles  || 5,
            maxSizeMb:     config.maxSizeMb || 10,
            showCoverBadge: false,
            i18n:          config.i18n || {}
        });
    }());

    // ---- Live rating readout ----
    var feedback = form.querySelector('[data-rating-feedback]');
    if (feedback) {
        var readout = feedback.querySelector('[data-rating-readout]');
        var stars = feedback.querySelectorAll('.review-input-stars__label[data-rating]');
        var radios = feedback.querySelectorAll('.review-input-stars__radio');

        function showReadout(rating) {
            if (!readout) return;
            Array.prototype.forEach.call(readout.children, function (span) {
                span.hidden = true;
            });
            var key = rating == null ? 'data-default' : ('data-readout-' + rating);
            var target = readout.querySelector('[' + key + ']');
            if (target) target.hidden = false;
        }

        function setRatingClass(rating) {
            // wipe any previous is-rating-N then add the current one
            for (var n = 1; n <= 5; n++) {
                feedback.classList.remove('is-rating-' + n);
            }
            if (rating != null) feedback.classList.add('is-rating-' + rating);
        }

        function currentRating() {
            for (var i = 0; i < radios.length; i++) {
                if (radios[i].checked) return parseInt(radios[i].value, 10);
            }
            return null;
        }

        Array.prototype.forEach.call(stars, function (star) {
            star.addEventListener('mouseenter', function () {
                var r = parseInt(star.getAttribute('data-rating'), 10);
                showReadout(r);
                setRatingClass(r);
                feedback.classList.add('is-previewing');
            });
            star.addEventListener('mouseleave', function () {
                feedback.classList.remove('is-previewing');
                var r = currentRating();
                showReadout(r);
                setRatingClass(r);
            });
            star.addEventListener('focus', function () {
                var r = parseInt(star.getAttribute('data-rating'), 10);
                showReadout(r);
                setRatingClass(r);
            });
        });

        Array.prototype.forEach.call(radios, function (radio) {
            radio.addEventListener('change', function () {
                var r = currentRating();
                showReadout(r);
                setRatingClass(r);
                feedback.classList.add('is-set');
                // sparkle pulse on the chosen star
                var label = feedback.querySelector('label[for="' + radio.id + '"]');
                if (label) {
                    label.classList.remove('is-sparkle');
                    // reflow to restart the animation
                    void label.offsetWidth;
                    label.classList.add('is-sparkle');
                }
            });
        });

        // initial state
        var initial = currentRating();
        showReadout(initial);
        setRatingClass(initial);
        if (initial != null) feedback.classList.add('is-set');
    }

    // ---- Submit lock + send animation ----
    // Hardened against double-submission:
    //  * `submitted` flag prevents re-entrance from any source (button click,
    //    Enter inside an input, programmatic .submit()).
    //  * `capture: true` runs BEFORE bubble-phase listeners so we can call
    //    preventDefault on duplicate attempts.
    //  * The button is disabled + .is-sending the moment the first submit
    //    fires, so a click while the request is in flight does nothing.
    var submitted = false;
    form.addEventListener('submit', function (e) {
        if (submitted) {
            e.preventDefault();
            return;
        }
        if (e.defaultPrevented) return; // a validator blocked the submit
        submitted = true;
        var btn = form.querySelector('[data-submit]');
        if (btn) {
            btn.classList.add('is-sending');
            btn.disabled = true;
            btn.setAttribute('aria-busy', 'true');
        }
    }, true);
}());
