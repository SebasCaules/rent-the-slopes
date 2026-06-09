/* Shared admin filter-chip behaviour.
 *
 * Usage:
 *   window.initAdminFilters({
 *     pendingId  : "id-of-the-pending-banner-element",
 *     calendarId : "id-of-the-visible-calendar-input",
 *     clearMap   : { "chip-key": "form-element-id", ... },
 *     watchInputs: ["name-attr-of-text-inputs-to-watch", ...]
 *   });
 *
 * "date" is a reserved key in clearMap — it triggers calendar.setDates(null, null)
 * (with a fallback that clears fromDate/toDate hidden inputs directly).
 * All other keys look up the corresponding element ID from clearMap and reset its value.
 */
(function () {
    "use strict";

    window.initAdminFilters = function (opts) {
        var form = document.querySelector(".admin-filters");
        if (!form) { return; }

        var pending = opts.pendingId ? document.getElementById(opts.pendingId) : null;

        function markPending() {
            if (pending) { pending.hidden = false; }
            form.classList.add("admin-filters--pending");
        }

        function clearDate() {
            var input = opts.calendarId ? document.getElementById(opts.calendarId) : null;
            var root  = input ? input.closest("[data-calendar-picker]") : null;
            var ci    = root ? root._calendarInstance : null;
            if (ci && typeof ci.setDates === "function") { ci.setDates(null, null); return; }
            var from = form.querySelector('input[name="fromDate"]');
            var to   = form.querySelector('input[name="toDate"]');
            if (from) { from.value = ""; }
            if (to)   { to.value   = ""; }
        }

        form.addEventListener("click", function (e) {
            var btn = e.target.closest("[data-clear-filter]");
            if (!btn) { return; }
            e.preventDefault();
            var which = btn.getAttribute("data-clear-filter");
            if (which === "date") {
                clearDate();
            } else {
                var elId = opts.clearMap && opts.clearMap[which];
                var el   = elId ? document.getElementById(elId) : null;
                if (el) { el.value = ""; }
            }
            var chip = btn.closest("[data-filter-chip]");
            if (chip) {
                chip.classList.add("admin-filter-chip--removing");
                window.setTimeout(function () { chip.remove(); }, 170);
            }
            markPending();
        });

        form.querySelectorAll("select").forEach(function (sel) {
            sel.addEventListener("change", markPending);
        });

        (opts.watchInputs || []).forEach(function (name) {
            var inp = form.querySelector('input[name="' + name + '"]');
            if (inp) { inp.addEventListener("input", markPending); }
        });
    };
}());
