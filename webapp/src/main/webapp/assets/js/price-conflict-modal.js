(function () {
    var form           = document.querySelector('.publish-form');
    var priceInput     = document.getElementById('price');
    var modalEl        = document.getElementById('price-conflict-modal');
    var confirmBtn     = document.getElementById('price-conflict-modal__confirm');
    var listEl         = document.getElementById('price-conflict-modal__list');
    var countEl        = document.getElementById('price-conflict-modal__count');
    var defaultValueEl = document.getElementById('price-conflict-modal__default-value');
    var defaultUnitEl  = document.getElementById('price-conflict-modal__default-unit');
    var rowTpl         = document.getElementById('price-conflict-row-template');

    if (!form || !priceInput || !modalEl || !confirmBtn || !listEl || !rowTpl) return;

    var bsModal  = new bootstrap.Modal(modalEl);
    var symbol   = modalEl.dataset.currencySymbol || '$';
    var locale   = modalEl.dataset.locale || document.documentElement.lang || navigator.language || 'en';
    var dateFmt  = new Intl.DateTimeFormat(locale, { day: '2-digit', month: 'short', year: 'numeric' });
    var amountFmt = new Intl.NumberFormat(locale, { minimumFractionDigits: 2, maximumFractionDigits: 2 });
    var pendingConflicts = [];

    function formatDate(raw) {
        if (!raw) return '—';
        var d = new Date(raw + 'T00:00:00');
        if (isNaN(d.getTime())) return raw;
        return dateFmt.format(d);
    }

    function formatAmount(num) {
        if (isNaN(num)) return '—';
        return amountFmt.format(num);
    }

    function findConflictingCards() {
        var defaultVal = parseFloat(priceInput.value);
        if (isNaN(defaultVal)) return [];
        return Array.from(
            document.querySelectorAll('#special-prices-list .publish-special-prices__card')
        ).filter(function (card) {
            var amt = card.querySelector('input[name*=".amount"]');
            return amt && amt.value !== '' && Math.abs(parseFloat(amt.value) - defaultVal) < 0.001;
        });
    }

    function reindexSpecialPrices() {
        var list = document.getElementById('special-prices-list');
        if (!list) return;
        list.querySelectorAll('.publish-special-prices__card').forEach(function (card, idx) {
            card.dataset.index = String(idx);
            card.querySelectorAll('input').forEach(function (input) {
                if (input.name) {
                    input.name = input.name.replace(/specialPrices\[\d+\]/, 'specialPrices[' + idx + ']');
                }
            });
        });
    }

    function buildRow(card, idx) {
        var amtInput  = card.querySelector('input[name*=".amount"]');
        var fromInput = card.querySelector('input[name*=".priceFrom"]');
        var toInput   = card.querySelector('input[name*=".priceTo"]');
        var amount    = amtInput  ? parseFloat(amtInput.value) : NaN;
        var fromVal   = fromInput ? fromInput.value : '';
        var toVal     = toInput   ? toInput.value   : '';

        var node = rowTpl.content.cloneNode(true);
        var row  = node.firstElementChild;
        row.style.setProperty('--row-delay', (idx * 60) + 'ms');

        var slots = {
            'date-from':    formatDate(fromVal),
            'date-to':      formatDate(toVal),
            'amount-value': formatAmount(amount),
            'amount-unit':  symbol
        };
        Object.keys(slots).forEach(function (key) {
            var el = row.querySelector('[data-slot="' + key + '"]');
            if (el) el.textContent = slots[key];
        });

        return row;
    }

    function paintModal() {
        listEl.innerHTML = '';
        var defaultVal = parseFloat(priceInput.value);
        if (defaultValueEl) defaultValueEl.textContent = formatAmount(defaultVal);
        if (defaultUnitEl)  defaultUnitEl.textContent  = symbol;
        if (countEl)        countEl.textContent        = String(pendingConflicts.length);
        pendingConflicts.forEach(function (card, idx) {
            listEl.appendChild(buildRow(card, idx));
        });
    }

    form.addEventListener('submit', function (e) {
        pendingConflicts = findConflictingCards();
        if (pendingConflicts.length === 0) return;
        e.preventDefault();
        paintModal();
        bsModal.show();
    });

    confirmBtn.addEventListener('click', function () {
        bsModal.hide();
        pendingConflicts.forEach(function (card) { card.remove(); });
        reindexSpecialPrices();
        form.submit();
    });
}());
