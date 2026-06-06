(function () {
    'use strict';

    function initCharCounters(root) {
        (root || document).querySelectorAll('[data-char-wrap]').forEach(function (wrap) {
            if (wrap._charCounterInit) return;
            var input   = wrap.querySelector('[data-char-input]');
            var current = wrap.querySelector('[data-char-current]');
            var maxEl   = wrap.querySelector('[data-char-max]');
            if (!input || !current || !maxEl) return;
            var max = parseInt(input.getAttribute('maxlength'), 10) || parseInt(maxEl.textContent, 10) || 500;
            maxEl.textContent = String(max);
            var update = function () {
                var len = (input.value || '').length;
                current.textContent = String(len);
                var ratio = len / max;
                wrap.classList.toggle('is-near-limit', ratio >= 0.85 && ratio < 1);
                wrap.classList.toggle('is-at-limit', ratio >= 1);
                wrap.classList.toggle('is-empty', len === 0);
            };
            input.addEventListener('input', update);
            update();
            wrap._charCounterInit = true;
        });
    }

    window.initCharCounters = initCharCounters;

    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', function () { initCharCounters(document); });
    } else {
        initCharCounters(document);
    }
    document.querySelectorAll('[data-char-wrap]').forEach(function (wrap) {
        // Idempotent: the script is loaded globally (head.jsp); skip wraps already wired
        // so a stray per-page include can't attach a second listener.
        if (wrap.dataset.charInit) return;
        var input   = wrap.querySelector('[data-char-input]');
        var current = wrap.querySelector('[data-char-current]');
        var maxEl   = wrap.querySelector('[data-char-max]');
        if (!input || !current || !maxEl) return;
        wrap.dataset.charInit = '1';
        var max = parseInt(input.getAttribute('maxlength'), 10) || parseInt(maxEl.textContent, 10) || 500;
        maxEl.textContent = String(max);
        var update = function () {
            var len = (input.value || '').length;
            current.textContent = String(len);
            var ratio = len / max;
            wrap.classList.toggle('is-near-limit', ratio >= 0.85 && ratio < 1);
            wrap.classList.toggle('is-at-limit', ratio >= 1);
            wrap.classList.toggle('is-empty', len === 0);
        };
        input.addEventListener('input', update);
        update();
    });
}());
