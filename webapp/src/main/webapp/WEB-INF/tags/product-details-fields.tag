<%@ tag language="java" pageEncoding="UTF-8" body-content="empty" trimDirectiveWhitespaces="true" %>
<%@ taglib prefix="paw" tagdir="/WEB-INF/tags" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="form" uri="http://www.springframework.org/tags/form" %>
<%@ taglib prefix="fn" uri="http://java.sun.com/jsp/jstl/functions" %>

<%@ attribute name="publishForm" required="false" type="ar.edu.itba.paw.webapp.form.PublishProductForm" %>
<%@ attribute name="currencyEditable" required="false" type="java.lang.Boolean" %>

<spring:message code="form.section.details"        var="sectionTitle"/>
<spring:message code="form.section.pricing"        var="pricingSectionTitle"/>
<spring:message code="form.label.title"            var="labelTitle"/>
<spring:message code="form.label.description"      var="labelDescription"/>
<spring:message code="form.label.defaultPrice"     var="labelPrice"/>
<spring:message code="form.defaultPrice.note"       var="labelDefaultPriceNote"/>
<spring:message code="form.placeholder.price"      var="placeholderPrice"/>
<spring:message code="form.label.currency"         var="labelCurrency"/>
<spring:message code="form.label.location"               var="labelLocation"/>
<spring:message code="form.label.location.request.link" var="labelLocationRequestLink"/>
<spring:message code="form.label.category"         var="labelCategory"/>
<spring:message code="form.label.brand"            var="labelBrand"/>
<spring:message code="form.placeholder.brand"      var="placeholderBrand"/>
<spring:message code="form.label.size"             var="labelSize"/>
<spring:message code="form.label.gender"           var="labelGender"/>
<spring:message code="form.label.condition"        var="labelCondition"/>
<spring:message code="form.placeholder.select"     var="placeholderSelect"/>
<spring:message code="form.label.specialPrices"    var="labelSpecialPrices"/>
<spring:message code="form.label.specialPrice.from" var="labelSpFrom"/>
<spring:message code="form.label.specialPrice.to"  var="labelSpTo"/>
<spring:message code="form.label.specialPrice.amount" var="labelSpAmount"/>
<spring:message code="form.addSpecialPrice"        var="labelAddSpecial"/>
<spring:message code="form.removeSpecialPrice"     var="labelRemoveSpecial"/>
<spring:message code="form.specialPrice.none"      var="labelNoSpecials"/>
<spring:message code="form.specialPrice.note"      var="labelSpecialNote"/>
<spring:message code="product.availability.section" var="availabilitySection"/>
<spring:message code="product.availability.from"    var="labelAvailabilityFrom"/>
<spring:message code="product.availability.to"      var="labelAvailabilityTo"/>
<spring:message code="product.availability.placeholder" var="availabilityPlaceholder"/>
<spring:message code="product.availability.clear" var="availabilityClear"/>
<spring:message code="product.deliverySpots.label"       var="spotsLabel"/>
<spring:message code="product.deliverySpots.placeholder" var="spotsPlaceholder"/>
<spring:message code="product.deliverySpots.add"         var="spotsAdd"/>
<spring:message code="product.deliverySpots.remove"      var="spotsRemove"/>

<paw:form-section title="${sectionTitle}">
    <div class="publish-grid publish-grid--single">
        <paw:text-input path="title" id="title" label="${labelTitle}" placeholder="${placeholderTitle}" maxlength="${120}" />
        <paw:text-input path="description" id="description" label="${labelDescription}" textarea="${true}" rows="${5}" placeholder="${placeholderDescription}" maxlength="${descriptionMaxLength}" />
    </div>

    <div class="publish-grid publish-grid--two">
        <%-- Location: DB-backed dropdown --%>
        <div class="publish-field">
            <form:label path="locationId" cssClass="form-label publish-field__label" for="locationId">
                <c:out value="${labelLocation}"/>
            </form:label>
            <div class="publish-select">
                <form:select path="locationId" id="locationId"
                             cssClass="form-select publish-field__control"
                             cssErrorClass="form-select publish-field__control publish-field__control--error">
                    <form:option value=""><c:out value="${placeholderSelect}"/></form:option>
                    <c:forEach var="loc" items="${locations}">
                        <form:option value="${loc.id}"><c:out value="${loc.name}"/></form:option>
                    </c:forEach>
                </form:select>
                <span class="publish-select__icon" aria-hidden="true"><i class="bi bi-chevron-down"></i></span>
            </div>
            <form:errors path="locationId" cssClass="publish-field__error" element="p"/>
            <c:url value="/locations/request" var="requestLocationUrl"/>
            <a href="${requestLocationUrl}" class="publish-field__request-chip">
                <span class="publish-field__request-chip-icon" aria-hidden="true">
                    <i class="bi bi-geo-alt"></i>
                    <i class="bi bi-plus-lg publish-field__request-chip-plus"></i>
                </span>
                <span class="publish-field__request-chip-text">
                    <c:out value="${labelLocationRequestLink}"/>
                </span>
                <i class="bi bi-arrow-right publish-field__request-chip-arrow" aria-hidden="true"></i>
            </a>
        </div>
        <paw:dropdown path="category" id="category" label="${labelCategory}" options="${categories}" placeholder="${placeholderSelect}" msgKeyPrefix="enum.category" />
        <paw:text-input path="brand" id="brand" label="${labelBrand}" placeholder="${placeholderBrand}" maxlength="${80}" />
        <paw:dropdown path="size" id="size" label="${labelSize}" options="${sizes}" placeholder="${placeholderSelect}" msgKeyPrefix="enum.size" />
        <paw:dropdown path="gender" id="gender" label="${labelGender}" options="${genders}" placeholder="${placeholderSelect}" msgKeyPrefix="enum.gender" />
        <paw:dropdown path="condition" id="condition" label="${labelCondition}" options="${conditions}" placeholder="${placeholderSelect}" msgKeyPrefix="enum.condition" />
    </div>
</paw:form-section>

<paw:form-section title="${pricingSectionTitle}">
    <div class="publish-grid publish-grid--two">
        <div class="publish-field">
            <form:label path="price" cssClass="form-label publish-field__label" for="price">
                <c:out value="${labelPrice}"/>
            </form:label>
            <form:input path="price" id="price" type="number"
                        cssClass="form-control publish-field__control js-price-amount"
                        cssErrorClass="form-control publish-field__control publish-field__control--error js-price-amount"
                        step="0.01" min="0.01" max="9999999999.99" placeholder="${placeholderPrice}" />
            <form:errors path="price" cssClass="publish-field__error" element="p" />
            <p class="publish-special-prices__hint"><c:out value="${labelDefaultPriceNote}"/></p>
        </div>
        <c:choose>
            <c:when test="${currencyEditable == false}">
                <div class="publish-field">
                    <span class="form-label publish-field__label"><c:out value="${labelCurrency}"/></span>
                    <p class="form-control-plaintext publish-field__control">
                        <spring:message code="enum.currency.${fn:toLowerCase(publishForm.currency)}"/>
                    </p>
                    <form:hidden path="currency"/>
                </div>
            </c:when>
            <c:otherwise>
                <paw:dropdown path="currency" id="currency" label="${labelCurrency}" options="${currencies}" placeholder="${placeholderSelect}" msgKeyPrefix="enum.currency" />
            </c:otherwise>
        </c:choose>
    </div>

    <%-- Special Prices Panel --%>
    <c:set var="hasSpecials" value="${not empty publishForm and not empty publishForm.specialPrices}" />
    <div class="publish-special-prices">
        <header class="publish-special-prices__header">
            <h3 class="publish-special-prices__title"><c:out value="${labelSpecialPrices}"/></h3>
            <p class="publish-special-prices__hint"><c:out value="${labelSpecialNote}"/></p>
        </header>

        <%-- Cross-form error for overlapping special prices --%>
        <form:errors path="specialPrices" cssClass="publish-special-prices__alert" element="p" />

        <%-- Bottom-right toast when the validator catches overlapping ranges (e.g. after a payload injection bypassed the calendar JS). --%>
        <spring:hasBindErrors name="publishForm">
            <c:if test="${errors.hasFieldErrors('specialPrices')}">
                <span class="d-none rts-flash" data-type="error"><spring:message code="validation.specialPrice.overlap"/></span>
            </c:if>
        </spring:hasBindErrors>

        <div id="special-prices-list" class="publish-special-prices__list">
            <p class="publish-special-prices__empty sp-empty-msg<c:if test='${hasSpecials}'> publish-special-prices__empty--hidden</c:if>">
                <i class="bi bi-calendar-week" aria-hidden="true"></i>
                <span><c:out value="${labelNoSpecials}"/></span>
            </p>

            <c:if test="${hasSpecials}">
                <c:forEach var="sp" items="${publishForm.specialPrices}" varStatus="loop">
                    <article class="publish-special-prices__card" data-index="${loop.index}">
                        <div class="publish-special-prices__grid">
                            <div class="publish-special-prices__range">
                                <paw:calendar
                                    id="sp-cal-${loop.index}"
                                    startName="specialPrices[${loop.index}].priceFrom"
                                    endName="specialPrices[${loop.index}].priceTo"
                                    startValue="${sp.priceFrom}"
                                    endValue="${sp.priceTo}" />
                                <form:errors path="specialPrices[${loop.index}].priceTo" cssClass="publish-field__error" element="p" />
                            </div>
                            <div class="publish-field publish-special-prices__amount">
                                <label for="sp-amount-${loop.index}" class="form-label publish-field__label"><c:out value="${labelSpAmount}"/></label>
                                <form:input path="specialPrices[${loop.index}].amount"
                                            id="sp-amount-${loop.index}"
                                            type="number" step="0.01" min="0.01" max="9999999999.99"
                                            cssClass="form-control publish-field__control js-price-amount"
                                            cssErrorClass="form-control publish-field__control publish-field__control--error js-price-amount" />
                                <form:errors path="specialPrices[${loop.index}].amount" cssClass="publish-field__error" element="p" />
                            </div>
                            <div class="publish-special-prices__remove-wrap">
                                <button type="button" class="publish-special-prices__remove sp-remove-btn" aria-label="${labelRemoveSpecial}" title="${labelRemoveSpecial}">
                                    <i class="bi bi-trash" aria-hidden="true"></i>
                                </button>
                            </div>
                        </div>
                    </article>
                </c:forEach>
            </c:if>
        </div>

        <%-- Hidden template row — __INDEX__ is replaced by JS before appending --%>
        <template id="special-price-template">
            <article class="publish-special-prices__card">
                <div class="publish-special-prices__grid">
                    <div class="publish-special-prices__range">
                        <paw:calendar
                            id="sp-cal-__INDEX__"
                            startName="specialPrices[__INDEX__].priceFrom"
                            endName="specialPrices[__INDEX__].priceTo" />
                    </div>
                    <div class="publish-field publish-special-prices__amount">
                        <label for="sp-amount-__INDEX__" class="form-label publish-field__label"><c:out value="${labelSpAmount}"/></label>
                        <input type="number" id="sp-amount-__INDEX__" name="specialPrices[__INDEX__].amount" step="0.01" min="0.01" max="9999999999.99" class="form-control publish-field__control js-price-amount" />
                    </div>
                    <div class="publish-special-prices__remove-wrap">
                        <button type="button" class="publish-special-prices__remove sp-remove-btn" aria-label="${labelRemoveSpecial}" title="${labelRemoveSpecial}">
                            <i class="bi bi-trash" aria-hidden="true"></i>
                        </button>
                    </div>
                </div>
            </article>
        </template>

        <%-- Bootstrap calendar JS even when there are no existing rows so dynamically-added pickers can initialize.
             Inert: hidden, tab-skipped, and uses startName/endName that won't bind to anything on PublishProductForm. --%>
        <c:if test="${not hasSpecials}">
            <div class="publish-special-prices__bootstrap" aria-hidden="true">
                <paw:calendar id="sp-cal-bootstrap"
                              startName="__spCalBootstrapStart"
                              endName="__spCalBootstrapEnd" />
            </div>
        </c:if>

        <div class="publish-special-prices__actions">
            <paw:button id="sp-add-btn" variant="outline" size="sm" text="${labelAddSpecial}" cssClass="publish-special-prices__add-btn" />
        </div>
    </div>
</paw:form-section>

<paw:form-section title="${availabilitySection}">
    <%-- Optional per-product availability override. Both blank => inherit the profile default.
         The "both or neither" rule is enforced server-side by @ValidAvailabilityRange.
         The shared <paw:time-wheel> renders the slot-machine picker over the hidden,
         still-bound <form:input type="time"> fields (see /assets/js/time-wheel.js). --%>
    <div class="publish-field" data-time-wheel-group>
        <div class="profile-time-range">
            <div class="profile-time-range__group">
                <span class="profile-time-range__caption"><c:out value="${labelAvailabilityFrom}"/></span>
                <paw:time-wheel wheelId="from" mode="time-input" hasTime="${not empty publishForm.availabilityFrom}">
                    <form:input path="availabilityFrom" id="availabilityFrom" type="time"
                                cssClass="profile-tw-select"
                                data-wheel-time-input="true"
                                aria-label="${labelAvailabilityFrom}" />
                </paw:time-wheel>
            </div>

            <div class="profile-time-range__divider" aria-hidden="true">
                <span class="profile-time-range__caption">&nbsp;</span>
                <span class="profile-time-range__arrow">→</span>
            </div>

            <div class="profile-time-range__group">
                <span class="profile-time-range__caption"><c:out value="${labelAvailabilityTo}"/></span>
                <paw:time-wheel wheelId="to" mode="time-input" hasTime="${not empty publishForm.availabilityTo}">
                    <form:input path="availabilityTo" id="availabilityTo" type="time"
                                cssClass="profile-tw-select"
                                data-wheel-time-input="true"
                                aria-label="${labelAvailabilityTo}" />
                </paw:time-wheel>
            </div>
        </div>

        <button type="button" class="time-wheel-group__clear" data-wheel-clear-all>
            <i class="bi bi-arrow-counterclockwise" aria-hidden="true"></i>
            <c:out value="${availabilityClear}"/>
        </button>

        <form:errors path="availabilityFrom" cssClass="publish-field__error" element="p" />
        <form:errors path="availabilityTo" cssClass="publish-field__error" element="p" />
        <p class="publish-special-prices__hint"><c:out value="${availabilityPlaceholder}"/></p>
    </div>

    <%-- Free-text delivery spots (0..8). Rows are added/removed by JS; Spring binds
         deliverySpots[0], deliverySpots[1], ... to List<String> deliverySpots. --%>
    <div id="delivery-spots-section" class="publish-field"
         data-spots-placeholder="${fn:escapeXml(spotsPlaceholder)}"
         data-spots-remove-label="${fn:escapeXml(spotsRemove)}">
        <span class="form-label publish-field__label"><c:out value="${spotsLabel}"/></span>
        <div id="delivery-spots-list">
            <c:if test="${not empty publishForm}">
                <c:forEach var="spot" items="${publishForm.deliverySpots}" varStatus="st">
                    <div class="delivery-spot-row">
                        <div class="publish-field__char-wrap delivery-spot-row__wrap" data-char-wrap="">
                            <input type="text" name="deliverySpots[${st.index}]"
                                   value="<c:out value='${spot}'/>"
                                   maxlength="200"
                                   placeholder="<c:out value='${spotsPlaceholder}'/>"
                                   class="form-control publish-field__control delivery-spot-row__input"
                                   data-char-input="true" />
                            <span class="publish-field__char-count" data-char-count aria-live="polite">
                                <span data-char-current>0</span>/<span data-char-max>200</span>
                            </span>
                        </div>
                        <button type="button" class="btn btn-outline-danger delivery-spot-remove" aria-label="${fn:escapeXml(spotsRemove)}" title="${fn:escapeXml(spotsRemove)}">
                            <i class="bi bi-trash" aria-hidden="true"></i>
                        </button>
                    </div>
                </c:forEach>
            </c:if>
        </div>
        <form:errors path="deliverySpots" cssClass="publish-field__error" element="p" />
        <paw:button id="delivery-spot-add" variant="outline" size="sm" text="${spotsAdd}" cssClass="publish-special-prices__add-btn" />
    </div>
</paw:form-section>

<script>
(function () {
    var section = document.getElementById('delivery-spots-section');
    if (!section) return;
    var list = document.getElementById('delivery-spots-list');
    var addBtn = document.getElementById('delivery-spot-add');
    var placeholder = section.dataset.spotsPlaceholder || '';
    var removeLabel = section.dataset.spotsRemoveLabel || '';
    var MAX = 8;

    function renumber() {
        list.querySelectorAll('.delivery-spot-row__input').forEach(function (input, i) {
            input.name = 'deliverySpots[' + i + ']';
        });
    }
    function addRow() {
        if (list.children.length >= MAX) return;
        var row = document.createElement('div');
        row.className = 'delivery-spot-row';
        var wrap = document.createElement('div');
        wrap.className = 'publish-field__char-wrap delivery-spot-row__wrap';
        wrap.setAttribute('data-char-wrap', '');
        var input = document.createElement('input');
        input.type = 'text';
        input.maxLength = 200;
        input.className = 'form-control publish-field__control delivery-spot-row__input';
        input.placeholder = placeholder;
        input.setAttribute('data-char-input', 'true');
        var counter = document.createElement('span');
        counter.className = 'publish-field__char-count';
        counter.setAttribute('data-char-count', '');
        counter.setAttribute('aria-live', 'polite');
        counter.innerHTML = '<span data-char-current>0</span>/<span data-char-max>200</span>';
        wrap.appendChild(input);
        wrap.appendChild(counter);
        var btn = document.createElement('button');
        btn.type = 'button';
        btn.className = 'btn btn-outline-danger delivery-spot-remove';
        btn.setAttribute('aria-label', removeLabel);
        btn.title = removeLabel;
        btn.innerHTML = '<i class="bi bi-trash" aria-hidden="true"></i>';
        row.appendChild(wrap);
        row.appendChild(btn);
        list.appendChild(row);
        renumber();
        if (typeof window.initCharCounters === 'function') window.initCharCounters(wrap);
    }
    if (addBtn) addBtn.addEventListener('click', addRow);
    list.addEventListener('click', function (e) {
        var btn = e.target.closest('.delivery-spot-remove');
        if (btn) {
            btn.closest('.delivery-spot-row').remove();
            renumber();
        }
    });
}());
</script>

<script>
(function () {
    var list      = document.getElementById('special-prices-list');
    var addBtn    = document.getElementById('sp-add-btn');
    var template  = document.getElementById('special-price-template');
    var emptyMsg  = list ? list.querySelector('.sp-empty-msg') : null;
    var cardSelector = '.publish-special-prices__card';
    var pickerSelector = '[data-calendar-picker]';

    var counter   = list ? list.querySelectorAll(cardSelector).length : 0;

    function syncEmptyMsg() {
        if (!emptyMsg || !list) return;
        var hasRows = list.querySelectorAll(cardSelector).length > 0;
        emptyMsg.classList.toggle('publish-special-prices__empty--hidden', hasRows);
    }

    function getCardEntries() {
        if (!list) return [];
        var cards = list.querySelectorAll(cardSelector);
        var entries = [];
        cards.forEach(function (card) {
            var picker = card.querySelector(pickerSelector);
            if (!picker) return;
            var startInput = picker.querySelector('.calendar-picker__start-value');
            var endInput   = picker.querySelector('.calendar-picker__end-value');
            entries.push({
                picker: picker,
                from: startInput ? startInput.value : '',
                to:   endInput   ? endInput.value   : ''
            });
        });
        return entries;
    }

    function syncBlockedRanges() {
        var entries = getCardEntries();
        entries.forEach(function (entry) {
            var blocked = [];
            entries.forEach(function (other) {
                if (other === entry) return;
                if (!other.from || !other.to) return;
                blocked.push({ from: other.from, to: other.to });
            });
            var instance = entry.picker._calendarInstance;
            if (instance && typeof instance.setBlockedRanges === 'function') {
                instance.setBlockedRanges(blocked);
            }
        });
    }

    function removeRow(row) {
        row.remove();
        reindex();
        syncEmptyMsg();
        syncBlockedRanges();
    }

    function reindex() {
        list.querySelectorAll(cardSelector).forEach(function (card, idx) {
            card.dataset.index = String(idx);
            card.querySelectorAll('input').forEach(function (input) {
                if (input.name) {
                    input.name = input.name.replace(/specialPrices\[\d+\]/, 'specialPrices[' + idx + ']');
                }
            });
        });
        counter = list.querySelectorAll(cardSelector).length;
    }

    function attachRemove(row) {
        var btn = row.querySelector('.sp-remove-btn');
        if (btn) btn.addEventListener('click', function () { removeRow(row); });
    }

    if (list) {
        list.querySelectorAll(cardSelector).forEach(attachRemove);
        list.addEventListener('calendar:change', syncBlockedRanges);
        // Initial sync covers server-rendered rows that already had ranges (edit view).
        syncBlockedRanges();
    }

    if (addBtn && template && list) {
        addBtn.addEventListener('click', function () {
            var idx = counter;
            var clone = template.content.cloneNode(true);
            var holder = document.createElement('div');
            holder.appendChild(clone);
            holder.innerHTML = holder.innerHTML.replace(/__INDEX__/g, String(idx));
            var row = holder.firstElementChild;
            list.appendChild(row);
            attachRemove(row);
            counter++;
            syncEmptyMsg();
            if (typeof window.initializeCalendarPickers === 'function') {
                window.initializeCalendarPickers();
            }
            syncBlockedRanges();
        });
    }

    // --- Price amount input cap (UX) ---------------------------------------
    // maxlength is ignored on <input type="number">, so the integer-digit cap
    // and the NUMERIC(12,2) ceiling are enforced as the user types here. The
    // real boundary is still the server-side @Digits constraint.
    var PRICE_MAX_INTEGER_DIGITS = 10;        // DB column prices.amount NUMERIC(12,2)
    var PRICE_MAX_FRACTION_DIGITS = 2;
    var PRICE_MAX_VALUE = 9999999999.99;
    var priceSelector = '.js-price-amount';

    function clampPriceField(field) {
        var raw = field.value;
        if (raw === '' || raw === '-') return;
        // Keep digits and a single decimal separator; strip anything else (incl. '-').
        var cleaned = raw.replace(/[^0-9.]/g, '');
        var firstDot = cleaned.indexOf('.');
        if (firstDot !== -1) {
            cleaned = cleaned.slice(0, firstDot + 1) + cleaned.slice(firstDot + 1).replace(/\./g, '');
        }
        var parts = cleaned.split('.');
        // Cap integer digits as typed (prevents going beyond the column precision).
        if (parts[0].length > PRICE_MAX_INTEGER_DIGITS) {
            parts[0] = parts[0].slice(0, PRICE_MAX_INTEGER_DIGITS);
        }
        // Respect the decimal scale; never break entering "0.01".
        if (parts.length > 1 && parts[1].length > PRICE_MAX_FRACTION_DIGITS) {
            parts[1] = parts[1].slice(0, PRICE_MAX_FRACTION_DIGITS);
        }
        var normalized = parts.length > 1 ? parts[0] + '.' + parts[1] : parts[0];
        // Final numeric clamp to the NUMERIC(12,2) ceiling.
        var num = parseFloat(normalized);
        if (!isNaN(num) && num > PRICE_MAX_VALUE) {
            normalized = String(PRICE_MAX_VALUE);
        }
        if (normalized !== raw) {
            field.value = normalized;
        }
    }

    // Delegated handler: covers the default price, server-rendered special
    // amounts, AND dynamically-added rows (which carry .js-price-amount too).
    document.addEventListener('input', function (e) {
        var field = e.target;
        if (field && field.classList && field.classList.contains('js-price-amount')) {
            clampPriceField(field);
        }
    });

    // Clamp any server-rendered value that already exceeds the cap (edit view).
    document.querySelectorAll(priceSelector).forEach(clampPriceField);
}());
</script>
