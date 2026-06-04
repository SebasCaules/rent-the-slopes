/* =============================================================================
   expandable-text.js — wires the <paw:expandable-text> component.

   Loaded globally with `defer`. No external deps (no jQuery). Idempotent and
   guards for missing elements. For each [data-expandable-text] wrapper it:
     1. measures whether the clamped content actually overflows; if not, it
        hides the toggle button so short text shows no useless control;
     2. toggles `.expandable-text--expanded` on the wrapper on click and keeps
        the button's `aria-expanded` attribute in sync.
   ========================================================================== */
(function () {
    'use strict';

    var WRAP_SELECTOR     = '[data-expandable-text]';
    var EXPANDED_CLASS    = 'expandable-text--expanded';
    var TOGGLE_CLASS      = 'expandable-text__toggle';
    var TOGGLE_HIDDEN     = 'expandable-text__toggle--hidden';
    var CONTENT_SELECTOR  = '.expandable-text__content';
    var TOGGLE_SELECTOR   = '.expandable-text__toggle';
    var INIT_FLAG         = 'expandableTextReady';

    function setup(wrap) {
        if (!wrap || wrap.dataset[INIT_FLAG] === 'true') return;

        var content = wrap.querySelector(CONTENT_SELECTOR);
        var toggle  = wrap.querySelector(TOGGLE_SELECTOR);
        if (!content || !toggle) return;

        wrap.dataset[INIT_FLAG] = 'true';

        // While collapsed (clamped), an overflowing element reports a larger
        // scrollHeight than its visible clientHeight. A 1px tolerance avoids
        // sub-pixel rounding false-positives.
        var overflows = content.scrollHeight - content.clientHeight > 1;
        if (!overflows) {
            toggle.classList.add(TOGGLE_HIDDEN);
            return;
        }

        toggle.addEventListener('click', function () {
            var expanded = wrap.classList.toggle(EXPANDED_CLASS);
            toggle.setAttribute('aria-expanded', expanded ? 'true' : 'false');
        });
    }

    function init() {
        var wraps = document.querySelectorAll(WRAP_SELECTOR);
        for (var i = 0; i < wraps.length; i++) {
            setup(wraps[i]);
        }
    }

    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', init);
    } else {
        init();
    }
}());
