(function () {
    'use strict';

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
            btn.addEventListener('click', function () {
                var target = btn.getAttribute('data-panel-target');
                if (target) showPanel(target);
            });
        });
    });
}());
