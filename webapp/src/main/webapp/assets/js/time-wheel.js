/* ============================================================
   TIME WHEEL — shared slot-machine time picker
   ------------------------------------------------------------
   Drives every [data-time-wheel] element on the page. Two binding
   modes, selected via data-wheel-mode on the wheel:

     - "selects"    (profile): reads/writes three hidden <select>
                    elements ([data-wheel-field=hour|minute|period], 12h).
     - "time-input" (product): reads/writes a single hidden
                    <input type="time"> ([data-wheel-time-input], 24h HH:mm).

   Editing affordances are gated by the `.tw-editing` class on the wheel:
     - Inside an inline-edit form ([data-inline-form]) → toggled on
       edit / off on cancel (profile pattern).
     - Standalone (product forms) → always on.

   Optional clear ([data-wheel-clear-all] inside [data-time-wheel-group])
   resets the grouped wheels to the empty/inherit state.

   Pairing: a "from" and a "to" wheel within the same
   [data-time-wheel-group] (or the document) enforce from < to.
   ============================================================ */
(function () {
    'use strict';

    var DRAG_PX = 18;

    function pad(n) { return String(n).padStart(2, '0'); }

    function defaultState() { return { h: 9, m: 0, p: 'AM' }; }

    function toMinutes(st) {
        var h = st.h % 12;
        if (st.p === 'PM') h += 12;
        return h * 60 + st.m;
    }

    function fromMinutes(total) {
        total = ((total % 1440) + 1440) % 1440;
        var h24 = Math.floor(total / 60);
        var m = total % 60;
        var p = h24 < 12 ? 'AM' : 'PM';
        var h12 = (h24 % 12 === 0) ? 12 : (h24 % 12);
        return { h: h12, m: m, p: p };
    }

    /* Binding adapter abstracts the underlying hidden field(s). */
    function makeAdapter(wheelEl) {
        var mode = wheelEl.dataset.wheelMode || 'selects';

        if (mode === 'time-input') {
            var input = wheelEl.querySelector('[data-wheel-time-input]');
            return {
                read: function () {
                    var v = input ? input.value : '';
                    if (!v) return null;
                    var parts = v.split(':');
                    if (parts.length < 2) return null;
                    var h24 = parseInt(parts[0], 10);
                    var m = parseInt(parts[1], 10);
                    if (isNaN(h24) || isNaN(m)) return null;
                    var p = h24 < 12 ? 'AM' : 'PM';
                    var h12 = (h24 % 12) === 0 ? 12 : (h24 % 12);
                    return { h: h12, m: m, p: p };
                },
                write: function (st) {
                    if (!input) return;
                    var h = st.h % 12;
                    if (st.p === 'PM') h += 12;
                    input.value = pad(h) + ':' + pad(st.m);
                },
                clear: function () { if (input) input.value = ''; }
            };
        }

        var sH = wheelEl.querySelector('[data-wheel-field="hour"]');
        var sM = wheelEl.querySelector('[data-wheel-field="minute"]');
        var sP = wheelEl.querySelector('[data-wheel-field="period"]');
        return {
            read: function () {
                if (!sH || !sM || !sP) return null;
                var h = parseInt(sH.value, 10);
                var m = parseInt(sM.value, 10);
                if (isNaN(h) || isNaN(m)) return null;
                return { h: h, m: m, p: sP.value };
            },
            write: function (st) {
                if (sH) sH.value = st.h;
                if (sM) sM.value = st.m;
                if (sP) sP.value = st.p;
            },
            /* In selects mode the controls always carry a value; the empty
               state is expressed purely through the hasTime flag. */
            clear: function () {}
        };
    }

    function pairedWheel(wheelEl) {
        var id = wheelEl.dataset.wheelId;
        if (id !== 'from' && id !== 'to') return null;
        var otherId = id === 'from' ? 'to' : 'from';
        var scope = wheelEl.closest('[data-time-wheel-group]') || document;
        return scope.querySelector('[data-time-wheel][data-wheel-id="' + otherId + '"]');
    }

    function initWheel(wheelEl) {
        if (wheelEl.__twInit) return;
        wheelEl.__twInit = true;

        var adapter = makeAdapter(wheelEl);
        var inlineForm = wheelEl.closest('[data-inline-form]');

        var initial = adapter.read();
        var hasTime = wheelEl.dataset.hasTime === 'true' && initial != null;
        var state = initial != null ? initial : defaultState();

        // Snapshot for inline-edit cancel (profile).
        var savedState = { h: state.h, m: state.m, p: state.p };
        var savedHasTime = hasTime;

        wheelEl.__tw = { state: state, hasTime: hasTime };

        function setEditing(active) {
            wheelEl.classList.toggle('tw-editing', active);
        }

        // Standalone (no inline-edit wrapper) → always editable. Inside an
        // inline form that the server re-rendered in edit mode (validation
        // errors) → start active too.
        if (!inlineForm) {
            setEditing(true);
        } else if (inlineForm.classList.contains('is-editing')) {
            setEditing(true);
        }

        function isInteractive() {
            return !inlineForm || inlineForm.classList.contains('is-editing');
        }

        function computeCandidate(field, dir) {
            var s = wheelEl.__tw.state;
            if (field === 'period') {
                if (s.p === 'AM' && dir > 0) return { h: s.h, m: s.m, p: 'PM' };
                if (s.p === 'PM' && dir < 0) return { h: s.h, m: s.m, p: 'AM' };
                return null;
            }
            if (field === 'hour') {
                var h24 = (s.h % 12) + (s.p === 'PM' ? 12 : 0);
                var newH24 = ((h24 + dir) % 24 + 24) % 24;
                var h12 = (newH24 % 12 === 0) ? 12 : (newH24 % 12);
                var p = newH24 < 12 ? 'AM' : 'PM';
                return { h: h12, m: s.m, p: p };
            }
            if (field === 'minute') {
                var nm = s.m + dir;
                if (nm < 0 || nm > 59) return null;
                return { h: s.h, m: nm, p: s.p };
            }
            return null;
        }

        function constraintOk(candidate) {
            var other = pairedWheel(wheelEl);
            if (!other || !other.__tw || !other.__tw.hasTime) return true;
            var candMin = toMinutes(candidate);
            var otherMin = toMinutes(other.__tw.state);
            return wheelEl.dataset.wheelId === 'from' ? candMin < otherMin : candMin > otherMin;
        }

        // First value for an empty wheel: nudge the current default so it already
        // satisfies from<to. Without this, a "to" wheel defaulting to 9:00 AM while
        // "from" is in the afternoon sits on the wrong side of the constraint and
        // every step is rejected, leaving the wheel feeling frozen.
        function seedState() {
            var seed = { h: wheelEl.__tw.state.h, m: wheelEl.__tw.state.m, p: wheelEl.__tw.state.p };
            var other = pairedWheel(wheelEl);
            if (!other || !other.__tw || !other.__tw.hasTime) return seed;
            var otherMin = toMinutes(other.__tw.state);
            var seedMin = toMinutes(seed);
            var isFrom = wheelEl.dataset.wheelId === 'from';
            if (isFrom && seedMin >= otherMin) return fromMinutes(Math.max(0, otherMin - 60));
            if (!isFrom && seedMin <= otherMin) return fromMinutes(Math.min(1439, otherMin + 60));
            return seed;
        }

        function renderDrum(field) {
            var drum = wheelEl.querySelector('[data-drum="' + field + '"]');
            if (!drum) return;
            var valEl = drum.querySelector('.profile-tw-drum__val');
            var prevEl = drum.querySelector('[data-ghost="prev"]');
            var nextEl = drum.querySelector('[data-ghost="next"]');
            if (!valEl) return;

            var st = wheelEl.__tw.state;
            var has = wheelEl.__tw.hasTime;

            if (!has) {
                valEl.textContent = '--';
                valEl.classList.add('profile-tw-drum__val--null');
                if (prevEl) prevEl.textContent = '';
                if (nextEl) nextEl.textContent = '';
                return;
            }

            if (field === 'period') {
                valEl.textContent = st.p;
                valEl.classList.remove('profile-tw-drum__val--null');
                var prevCp = computeCandidate('period', -1);
                var nextCp = computeCandidate('period', 1);
                if (prevEl) prevEl.textContent = (prevCp && constraintOk(prevCp)) ? prevCp.p : '';
                if (nextEl) nextEl.textContent = (nextCp && constraintOk(nextCp)) ? nextCp.p : '';
                return;
            }

            var curVal = field === 'hour' ? st.h : st.m;
            valEl.textContent = field === 'minute' ? pad(curVal) : String(curVal);
            valEl.classList.remove('profile-tw-drum__val--null');

            var prevC = computeCandidate(field, -1);
            var nextC = computeCandidate(field, 1);
            var prevOk = prevC && constraintOk(prevC);
            var nextOk = nextC && constraintOk(nextC);
            if (prevEl) prevEl.textContent = prevOk ? (field === 'minute' ? pad(prevC.m) : String(prevC.h)) : '';
            if (nextEl) nextEl.textContent = nextOk ? (field === 'minute' ? pad(nextC.m) : String(nextC.h)) : '';
        }

        function renderAll() {
            renderDrum('hour');
            renderDrum('minute');
            renderDrum('period');
        }
        wheelEl.__rerender = renderAll;

        function animateDrum(field, dir) {
            if (dir === 0) return;
            var drum = wheelEl.querySelector('[data-drum="' + field + '"]');
            if (!drum) return;
            var strip = drum.querySelector('.profile-tw-drum__strip');
            if (!strip) return;
            strip.classList.remove('anim-up', 'anim-down');
            void strip.offsetWidth;
            strip.classList.add(dir > 0 ? 'anim-up' : 'anim-down');
        }

        function commit() {
            if (wheelEl.__tw.hasTime) adapter.write(wheelEl.__tw.state);
            else adapter.clear();
        }

        function step(field, dir) {
            // First interaction on an empty wheel just reveals a value at a
            // constraint-valid seed; subsequent steps move it from there.
            if (!wheelEl.__tw.hasTime) {
                wheelEl.__tw.state = seedState();
                wheelEl.__tw.hasTime = true;
                commit();
                renderAll();
                var seededPair = pairedWheel(wheelEl);
                if (seededPair && seededPair.__rerender) seededPair.__rerender();
                return;
            }
            var cand = computeCandidate(field, dir);
            if (!cand) return;
            if (!constraintOk(cand)) return;
            wheelEl.__tw.state = cand;
            wheelEl.__tw.hasTime = true;
            commit();
            renderAll();
            animateDrum(field, dir);
            if (field === 'hour') animateDrum('period', dir);
            var other = pairedWheel(wheelEl);
            if (other && other.__rerender) other.__rerender();
        }

        function clear() {
            wheelEl.__tw.hasTime = false;
            adapter.clear();
            renderAll();
            var other = pairedWheel(wheelEl);
            if (other && other.__rerender) other.__rerender();
        }
        wheelEl.__twClear = clear;

        ['hour', 'minute', 'period'].forEach(function (field) {
            var drum = wheelEl.querySelector('[data-drum="' + field + '"]');
            if (!drum) return;
            var face = drum.querySelector('.profile-tw-drum__face');
            var upBtn = drum.querySelector('.profile-tw-drum__btn--up');
            var downBtn = drum.querySelector('.profile-tw-drum__btn--down');
            var dragState = null;

            if (upBtn) upBtn.addEventListener('click', function () { if (isInteractive()) step(field, 1); });
            if (downBtn) downBtn.addEventListener('click', function () { if (isInteractive()) step(field, -1); });

            if (!face) return;

            face.addEventListener('pointerdown', function (e) {
                if (!isInteractive()) return;
                e.preventDefault();
                dragState = { lastY: e.clientY, accum: 0 };
                face.setPointerCapture(e.pointerId);
                face.classList.add('is-dragging');
            });

            face.addEventListener('pointermove', function (e) {
                if (!dragState) return;
                var dy = e.clientY - dragState.lastY;
                dragState.lastY = e.clientY;
                dragState.accum += dy;
                while (dragState.accum >= DRAG_PX)  { step(field, -1); dragState.accum -= DRAG_PX; }
                while (dragState.accum <= -DRAG_PX) { step(field,  1); dragState.accum += DRAG_PX; }
            });

            ['pointerup', 'pointercancel'].forEach(function (evt) {
                face.addEventListener(evt, function () {
                    dragState = null;
                    face.classList.remove('is-dragging');
                });
            });
        });

        // Inline-edit wiring (profile): snapshot on edit, restore on cancel.
        if (inlineForm) {
            var editBtn = inlineForm.querySelector('[data-inline-action="edit"]');
            var cancelBtn = inlineForm.querySelector('[data-inline-action="cancel"]');
            if (editBtn) {
                editBtn.addEventListener('click', function () {
                    savedState = { h: wheelEl.__tw.state.h, m: wheelEl.__tw.state.m, p: wheelEl.__tw.state.p };
                    savedHasTime = wheelEl.__tw.hasTime;
                    setEditing(true);
                });
            }
            if (cancelBtn) {
                cancelBtn.addEventListener('click', function () {
                    wheelEl.__tw.state = { h: savedState.h, m: savedState.m, p: savedState.p };
                    wheelEl.__tw.hasTime = savedHasTime;
                    commit();
                    setEditing(false);
                    setTimeout(function () {
                        renderAll();
                        var other = pairedWheel(wheelEl);
                        if (other && other.__rerender) other.__rerender();
                    }, 0);
                });
            }
        }

        renderAll();
    }

    function initClearButtons() {
        document.querySelectorAll('[data-wheel-clear-all]').forEach(function (btn) {
            if (btn.__twClearWired) return;
            btn.__twClearWired = true;
            btn.addEventListener('click', function () {
                var scope = btn.closest('[data-time-wheel-group]') || document;
                scope.querySelectorAll('[data-time-wheel]').forEach(function (w) {
                    if (w.__twClear) w.__twClear();
                });
            });
        });
    }

    function initAll() {
        var wheels = document.querySelectorAll('[data-time-wheel]');
        if (!wheels.length) return;
        // Init paired wheels first so cross-wheel constraint reads see __tw.
        Array.prototype.forEach.call(wheels, initWheel);
        // Re-render once everyone is initialised so ghosts honour the pair.
        Array.prototype.forEach.call(wheels, function (w) {
            if (w.__rerender) w.__rerender();
        });
        initClearButtons();
    }

    // Public hook so dynamically-added wheels (e.g. cloned "new pickup spot" rows on the
    // publish/edit form) can be initialised after insertion. initAll/initWheel are idempotent
    // (guarded by __twInit), so calling this repeatedly only wires the newly added wheels.
    window.PawTimeWheel = { init: initAll };

    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', initAll);
    } else {
        initAll();
    }
}());
