(function () {
    'use strict';

    // --- Payment proof: img is rendered first (common case); if the upload is
    // a PDF the <img> fails to load and we inject a fresh <iframe> into the
    // sibling [data-payment-proof-pdf] container. Detalles:
    //   1. La inyección on-demand (en vez de dejar el visor prerenderizado
    //      dentro de un display:none) evita el bug donde Chrome no reinicializa
    //      el visor nativo de PDF al togglear visibilidad.
    //   2. Usamos <iframe> en vez de <embed> porque Chrome solo expone el
    //      visor completo de PDF (con zoom) en iframes; el embed lo muestra
    //      como mini-barra de download/print.
    //   3. La toolbar nativa de Chrome se oculta con #toolbar=0 — no se
    //      lleva bien con anchos chicos (overflowea y rompe responsive).
    //      En su lugar exponemos botones + / – propios que recargan el
    //      iframe cambiando el parámetro #zoom=N.
    //   4. La <img> arranca display:none y solo se muestra cuando dispara
    //      load; si dispara error, swap a PDF y el chip + botones quedan en
    //      la barra superior.
    // Default render mode = fit-to-container-width via Chrome's #view=FitH.
    // No podemos saber a qué % corresponde el fit-width en términos absolutos
    // sin medirlo, así que tratamos ese estado como "sin zoom explícito"
    // (atributo data-current-zoom ausente). El primer click en +/- elige
    // una zoom absoluta arrancando en ZOOM_DEFAULT ± ZOOM_STEP.
    //
    // Importante: Chrome trata cambios solo en el fragmento (#...) de un
    // iframe como navegación in-page y NO recarga el visor de PDF, así que
    // setear iframe.src de "#zoom=100" a "#zoom=125" no hace nada. Para
    // forzar el reload metemos un cache-buster en el path (?_v=N).
    var ZOOM_DEFAULT = 100;
    var ZOOM_MIN = 50;
    var ZOOM_MAX = 250;
    var ZOOM_STEP = 25;
    function buildPdfSrc(url, zoom, version) {
        var cacheBust = '?_v=' + version;
        if (zoom == null) {
            return url + cacheBust + '#toolbar=0&navpanes=0&view=FitH';
        }
        return url + cacheBust + '#toolbar=0&navpanes=0&zoom=' + zoom;
    }
    function setZoom(pdf, nextZoom) {
        var iframe = pdf.querySelector('iframe');
        var url = pdf.getAttribute('data-proof-url');
        var applied;
        if (nextZoom == null) {
            pdf.removeAttribute('data-current-zoom');
            applied = null;
        } else {
            applied = Math.max(ZOOM_MIN, Math.min(ZOOM_MAX, nextZoom));
            pdf.setAttribute('data-current-zoom', String(applied));
        }
        if (iframe && url) {
            var nextVersion = (parseInt(pdf.getAttribute('data-zoom-version'), 10) || 0) + 1;
            pdf.setAttribute('data-zoom-version', String(nextVersion));
            var newSrc = buildPdfSrc(url, applied, nextVersion);
            // location.replace() navega sin agregar entry a la history del
            // browser — sin esto, cada click de zoom se acumulaba en el
            // back-stack y el botón "atrás" de la página recorría los
            // niveles de zoom en lugar de ir al breadcrumb anterior.
            try {
                iframe.contentWindow.location.replace(newSrc);
            } catch (err) {
                iframe.setAttribute('src', newSrc);
            }
        }
        var out = pdf.querySelector('[data-zoom-dir="out"]');
        var in_ = pdf.querySelector('[data-zoom-dir="in"]');
        if (out) out.disabled = applied != null && applied <= ZOOM_MIN;
        if (in_) in_.disabled = applied != null && applied >= ZOOM_MAX;
    }
    document.querySelectorAll('[data-payment-proof-frame="true"]').forEach(function (frame) {
        var img = frame.querySelector('[data-payment-proof-img="true"]');
        var pdf = frame.querySelector('[data-payment-proof-pdf="true"]');
        if (!img || !pdf) return;
        function showImage() {
            img.classList.add('is-loaded');
        }
        function showPdf() {
            img.classList.add('is-hidden');
            var zoomIcon = frame.querySelector('.rent-detail__snapshot-zoom');
            if (zoomIcon) zoomIcon.classList.add('is-hidden');
            pdf.classList.remove('is-hidden');
            frame.classList.add('rent-detail__snapshot-image-frame--pdf');
            if (!pdf.querySelector('iframe, embed')) {
                var url = pdf.getAttribute('data-proof-url');
                if (!url) return;
                var label = pdf.getAttribute('data-proof-label') || '';
                var iframe = document.createElement('iframe');
                pdf.setAttribute('data-zoom-version', '1');
                // null zoom = fit-to-container-width (Chrome's view=FitH).
                iframe.setAttribute('src', buildPdfSrc(url, null, 1));
                iframe.className = 'payment-proof-pdf-embed__viewer';
                iframe.setAttribute('title', label);
                pdf.appendChild(iframe);
            }
        }
        img.addEventListener('load', showImage);
        img.addEventListener('error', showPdf);
        // If the <img> already finished loading before this script ran, the
        // load/error events have already fired and won't fire again. Inspect
        // naturalWidth: a PDF response leaves it at 0 once load completes.
        if (img.complete) {
            if (img.naturalWidth === 0) showPdf();
            else showImage();
        }
        // Zoom + / – delegated to clicks on the bar buttons. Reloading the
        // iframe with a new #zoom=N is the only reliable way to drive
        // Chrome's PDF viewer programmatically (no postMessage API).
        // En fit-width (data-current-zoom ausente) la primera vez saltamos
        // a ZOOM_DEFAULT ± ZOOM_STEP — no podemos hacer un step relativo al
        // fit porque ese valor lo decide el viewer según el ancho real.
        pdf.addEventListener('click', function (e) {
            var btn = e.target.closest('[data-zoom-dir]');
            if (!btn || btn.disabled) return;
            e.preventDefault();
            var currentAttr = pdf.getAttribute('data-current-zoom');
            var dir = btn.getAttribute('data-zoom-dir');
            var next;
            if (currentAttr == null) {
                next = dir === 'in' ? ZOOM_DEFAULT + ZOOM_STEP : ZOOM_DEFAULT - ZOOM_STEP;
            } else {
                var current = parseInt(currentAttr, 10);
                next = dir === 'in' ? current + ZOOM_STEP : current - ZOOM_STEP;
            }
            setZoom(pdf, next);
        });
    });

    // --- Payment proof lightbox: page-level so it works regardless of whether
    // the action panel tag is rendered. Terminal states (PAYMENT_ACCEPTED, etc.)
    // don't include the action panel, but the comprobante thumbnail in the
    // step 3 snapshot still needs to open the lightbox.
    window.openPaymentLightbox = function (src) {
        var overlay = document.getElementById('payment-proof-lightbox');
        var img     = document.getElementById('payment-proof-lightbox-img');
        if (!overlay || !img) return;
        img.src = src;
        overlay.classList.add('lightbox-overlay--visible');
        document.body.style.overflow = 'hidden';
    };
    window.closePaymentLightbox = function () {
        var overlay = document.getElementById('payment-proof-lightbox');
        if (!overlay) return;
        overlay.classList.remove('lightbox-overlay--visible');
        document.body.style.overflow = '';
    };
    document.addEventListener('keydown', function (e) {
        if (e.key === 'Escape') { window.closePaymentLightbox(); }
    });

    // ---- Click-anywhere-to-copy on .is-copyable wrappers ----
    // The wrapper carries data-copy-text. The clipboard write lives here
    // (not in the action panel tag) because terminal-state rents don't render
    // the action panel, so its copy script never loads — copy must keep
    // working for the CBU and email rows in every rent state.
    function flashCopied(target) {
        if (!target) return;
        var icon = target.querySelector('i');
        if (!icon) return;
        var originalClass = icon.className;
        var originalColor = icon.style.color;
        icon.className = 'bi bi-check2';
        icon.style.color = 'var(--color-success)';
        setTimeout(function () {
            icon.className = originalClass;
            icon.style.color = originalColor;
        }, 1500);
    }

    function legacyCopy(text, flashTarget) {
        var ta = document.createElement('textarea');
        ta.value = text;
        ta.setAttribute('readonly', '');
        ta.style.position = 'fixed';
        ta.style.top = '0';
        ta.style.left = '0';
        ta.style.opacity = '0';
        document.body.appendChild(ta);
        ta.select();
        ta.setSelectionRange(0, ta.value.length);
        try { document.execCommand('copy'); flashCopied(flashTarget); } catch (err) { /* noop */ }
        document.body.removeChild(ta);
    }

    function copyText(text, flashTarget) {
        if (!text) return;
        if (navigator.clipboard && window.isSecureContext) {
            navigator.clipboard.writeText(text)
                .then(function () { flashCopied(flashTarget); })
                .catch(function () { legacyCopy(text, flashTarget); });
        } else {
            legacyCopy(text, flashTarget);
        }
    }

    document.addEventListener('click', function (e) {
        var row = e.target.closest('.is-copyable[data-copy-text]');
        if (!row) return;
        // If user clicked an actual interactive child (e.g. a mailto link), let it handle.
        if (e.target.closest('a')) return;
        e.preventDefault();
        copyText(row.getAttribute('data-copy-text'), row.querySelector('.btn-copy-email'));
    });

    // Keyboard accessibility: Enter/Space on a focused .is-copyable triggers the copy.
    document.addEventListener('keydown', function (e) {
        if (e.key !== 'Enter' && e.key !== ' ') return;
        var row = e.target.closest('.is-copyable[data-copy-text]');
        if (!row || row !== e.target) return;
        e.preventDefault();
        copyText(row.getAttribute('data-copy-text'), row.querySelector('.btn-copy-email'));
    });

    document.addEventListener('DOMContentLoaded', function () {
        // Make .is-copyable wrappers focusable for keyboard users
        document.querySelectorAll('.is-copyable[data-copy-text]').forEach(function (el) {
            if (!el.hasAttribute('tabindex')) el.setAttribute('tabindex', '0');
            if (!el.hasAttribute('role')) el.setAttribute('role', 'button');
        });

        // Reparent action-panel modals to <body> so they are never trapped by
        // an ancestor stacking context / containing block. Without this, any
        // future CSS on .rent-detail or its ancestors that creates a stacking
        // context (animation, opacity, etc.) would push the modal below the
        // backdrop (z-index 1050) and the dialog becomes invisible/unclickable
        // while the dim overlay covers the page.
        document.querySelectorAll('.rent-detail .modal').forEach(function (modal) {
            if (modal.parentNode !== document.body) {
                document.body.appendChild(modal);
            }
        });

        // Tooltips on progress nodes
        document.querySelectorAll('.rent-progress__node[data-bs-toggle="tooltip"]').forEach(function (el) {
            new bootstrap.Tooltip(el, { trigger: 'hover focus', boundary: 'window' });
        });

        var detail = document.querySelector('.rent-detail');
        if (!detail) return;
        var panels = detail.querySelectorAll('.rent-detail__panel');
        var stepBtns = document.querySelectorAll('.rent-progress__step--selectable');

        function showPanel(target) {
            panels.forEach(function (p) {
                var matches = p.getAttribute('data-panel') === target;
                p.classList.toggle('is-hidden', !matches);
                p.setAttribute('aria-hidden', matches ? 'false' : 'true');
            });
            stepBtns.forEach(function (btn) {
                var matches = btn.getAttribute('data-panel-target') === target;
                btn.classList.toggle('is-selected', matches);
                btn.setAttribute('aria-selected', matches ? 'true' : 'false');
            });
        }

        stepBtns.forEach(function (btn) {
            btn.addEventListener('click', function (e) {
                // G2 fix #8: evitar el scroll-on-focus que algunos browsers (Safari/Firefox)
                // disparan al clickear un botón dentro de un contenedor sticky. El panel
                // se toggleará in-place, sin mover el viewport.
                e.preventDefault();
                var target = btn.getAttribute('data-panel-target');
                if (target) showPanel(target);
                if (typeof btn.focus === 'function') {
                    try { btn.focus({ preventScroll: true }); } catch (err) { /* noop */ }
                }
            });
        });
    });
}());
