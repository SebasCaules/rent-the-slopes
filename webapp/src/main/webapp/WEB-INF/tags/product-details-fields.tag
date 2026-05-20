<%@ tag language="java" pageEncoding="UTF-8" body-content="empty" trimDirectiveWhitespaces="true" %>
<%@ taglib prefix="paw" tagdir="/WEB-INF/tags" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="form" uri="http://www.springframework.org/tags/form" %>
<%@ taglib prefix="fn" uri="http://java.sun.com/jsp/jstl/functions" %>

<%@ attribute name="publishForm" required="false" type="ar.edu.itba.paw.webapp.form.PublishProductForm" %>
<%@ attribute name="currencyEditable" required="false" type="java.lang.Boolean" %>

<spring:message code="form.section.details"        var="sectionTitle"/>
<spring:message code="form.label.title"            var="labelTitle"/>
<spring:message code="form.placeholder.title"      var="placeholderTitle"/>
<spring:message code="form.label.description"      var="labelDescription"/>
<spring:message code="form.placeholder.description" var="placeholderDescription"/>
<spring:message code="form.label.defaultPrice"     var="labelPrice"/>
<spring:message code="form.placeholder.price"      var="placeholderPrice"/>
<spring:message code="form.label.currency"         var="labelCurrency"/>
<spring:message code="form.label.location"                   var="labelLocation"/>
<spring:message code="form.label.location.request.link"     var="labelLocationRequestLink"/>
<spring:message code="form.label.location.request.title"    var="labelLocationRequestTitle"/>
<spring:message code="form.label.location.request.name"     var="labelLocationRequestName"/>
<spring:message code="form.label.location.request.region"   var="labelLocationRequestRegion"/>
<spring:message code="form.label.location.request.back"     var="labelLocationRequestBack"/>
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

<paw:form-section title="${sectionTitle}">
    <div class="publish-grid publish-grid--single">
        <paw:text-input path="title" id="title" label="${labelTitle}" placeholder="${placeholderTitle}" />
        <paw:text-input path="description" id="description" label="${labelDescription}" textarea="${true}" rows="${5}" placeholder="${placeholderDescription}" />
    </div>

    <div class="publish-grid publish-grid--two">
        <paw:text-input path="price" id="price" label="${labelPrice}" type="number" step="0.01" min="0.01" placeholder="${placeholderPrice}" />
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
        <%-- Location: DB-backed dropdown + optional "request new location" inline form --%>
        <div class="publish-field" id="location-field-wrapper">
            <%-- Select panel --%>
            <div id="location-select-panel">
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
                <a href="#" class="publish-field__hint-link" id="location-request-link">
                    <c:out value="${labelLocationRequestLink}"/>
                </a>
            </div>

            <%-- Request panel (hidden by default, shown via JS) --%>
            <div id="location-request-panel" class="d-none">
                <p class="form-label publish-field__label"><c:out value="${labelLocationRequestTitle}"/></p>
                <div class="mb-2">
                    <label for="requestLocation_name" class="form-label publish-field__label small">
                        <c:out value="${labelLocationRequestName}"/>
                    </label>
                    <form:input path="requestLocation.name" id="requestLocation_name"
                                cssClass="form-control form-control-sm publish-field__control"
                                cssErrorClass="form-control form-control-sm publish-field__control publish-field__control--error"
                                maxlength="100"/>
                    <form:errors path="requestLocation.name" cssClass="publish-field__error" element="p"/>
                </div>
                <div class="mb-2">
                    <label for="requestLocation_countryRegion" class="form-label publish-field__label small">
                        <c:out value="${labelLocationRequestRegion}"/>
                    </label>
                    <form:input path="requestLocation.countryRegion" id="requestLocation_countryRegion"
                                cssClass="form-control form-control-sm publish-field__control"
                                cssErrorClass="form-control form-control-sm publish-field__control publish-field__control--error"
                                maxlength="100"/>
                    <form:errors path="requestLocation.countryRegion" cssClass="publish-field__error" element="p"/>
                </div>
                <a href="#" class="publish-field__hint-link" id="location-back-link">
                    <i class="bi bi-arrow-left" aria-hidden="true"></i>
                    <c:out value="${labelLocationRequestBack}"/>
                </a>
            </div>
        </div>
        <script>
        (function () {
            var selectPanel  = document.getElementById('location-select-panel');
            var requestPanel = document.getElementById('location-request-panel');
            var requestLink  = document.getElementById('location-request-link');
            var backLink     = document.getElementById('location-back-link');
            var locationSelect = document.getElementById('locationId');
            var nameInput    = document.getElementById('requestLocation_name');
            var regionInput  = document.getElementById('requestLocation_countryRegion');

            function showRequestPanel() {
                if (locationSelect) locationSelect.value = '';
                selectPanel.classList.add('d-none');
                requestPanel.classList.remove('d-none');
            }

            function showSelectPanel() {
                if (nameInput)   nameInput.value   = '';
                if (regionInput) regionInput.value = '';
                requestPanel.classList.add('d-none');
                selectPanel.classList.remove('d-none');
            }

            if (requestLink) requestLink.addEventListener('click', function (e) { e.preventDefault(); showRequestPanel(); });
            if (backLink)    backLink.addEventListener('click',    function (e) { e.preventDefault(); showSelectPanel(); });

            <%-- If the request fields already have values (server-side re-render after validation error), show the request panel --%>
            if ((nameInput && nameInput.value.trim() !== '') || (regionInput && regionInput.value.trim() !== '')) {
                showRequestPanel();
            }
        }());
        </script>
        <paw:dropdown path="category" id="category" label="${labelCategory}" options="${categories}" placeholder="${placeholderSelect}" msgKeyPrefix="enum.category" />
        <paw:text-input path="brand" id="brand" label="${labelBrand}" placeholder="${placeholderBrand}" />
        <paw:dropdown path="size" id="size" label="${labelSize}" options="${sizes}" placeholder="${placeholderSelect}" msgKeyPrefix="enum.size" />
        <paw:dropdown path="gender" id="gender" label="${labelGender}" options="${genders}" placeholder="${placeholderSelect}" msgKeyPrefix="enum.gender" />
        <paw:dropdown path="condition" id="condition" label="${labelCondition}" options="${conditions}" placeholder="${placeholderSelect}" msgKeyPrefix="enum.condition" />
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
                                            type="number" step="0.01" min="0.01"
                                            cssClass="form-control publish-field__control"
                                            cssErrorClass="form-control publish-field__control publish-field__control--error" />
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
                        <input type="number" id="sp-amount-__INDEX__" name="specialPrices[__INDEX__].amount" step="0.01" min="0.01" class="form-control publish-field__control" />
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
}());
</script>
