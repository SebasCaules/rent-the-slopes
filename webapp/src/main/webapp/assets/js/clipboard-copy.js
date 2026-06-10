/*
 * Shared copy-to-clipboard primitive — the single source of truth for every
 * "copy this text" interaction in the app (share link, renter/provider email,
 * provider CBU, etc.).
 *
 * Why this file exists: the deployed app is served over plain HTTP, NOT HTTPS.
 * `navigator.clipboard` only exists in a secure context (HTTPS or localhost),
 * so in production it is `undefined` and any code that calls it directly fails
 * silently. Always copy through `window.pawCopyToClipboard`, which falls back
 * to the legacy `document.execCommand('copy')` path when the async Clipboard
 * API is unavailable.
 *
 * This file only DEFINES a global helper (no event binding, no DOM scanning),
 * so it is safe to load on every page from head.jsp without side effects.
 * Each page wires its own click handlers and routes the actual copy through
 * this helper.
 */
(function () {
    'use strict';

    function legacyCopy(text, onCopied) {
        var textarea = document.createElement('textarea');
        textarea.value = text;
        textarea.setAttribute('readonly', '');
        textarea.style.position = 'fixed';
        textarea.style.top = '0';
        textarea.style.left = '0';
        textarea.style.opacity = '0';
        // Append INSIDE the open Bootstrap modal (if any), not <body>. A modal
        // traps focus: a textarea added to <body> loses focus/selection the
        // instant we call .select() (the trap forces focus back into the modal),
        // so execCommand('copy') would copy nothing. This is why the share-link
        // copy (which lives in a modal) failed on the HTTP deploy while the
        // inline email/CBU copies worked. Keeping the textarea within the modal
        // stays inside the trap. Falls back to <body> for copies outside a modal.
        var host = document.querySelector('.modal.show') || document.body;
        host.appendChild(textarea);
        textarea.focus();
        textarea.select();
        textarea.setSelectionRange(0, textarea.value.length);
        try {
            document.execCommand('copy');
            if (typeof onCopied === 'function') { onCopied(); }
        } catch (err) {
            /* nothing else to fall back to — leave the page untouched */
        }
        host.removeChild(textarea);
    }

    /**
     * Copy `text` to the clipboard, HTTP-safe.
     *
     * @param {string}   text      the text to copy
     * @param {Function} [onCopied] invoked once the copy succeeds (e.g. to
     *                              flash a "copied" check icon)
     */
    window.pawCopyToClipboard = function (text, onCopied) {
        if (!text) { return; }
        if (navigator.clipboard && window.isSecureContext) {
            navigator.clipboard.writeText(text)
                .then(function () { if (typeof onCopied === 'function') { onCopied(); } })
                .catch(function () { legacyCopy(text, onCopied); });
        } else {
            legacyCopy(text, onCopied);
        }
    };
}());
