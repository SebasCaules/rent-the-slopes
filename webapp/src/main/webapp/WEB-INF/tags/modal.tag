<%@ tag language="java" pageEncoding="UTF-8" %>
<%@ attribute name="productTitle" required="true" type="java.lang.String" %>
<%@ attribute name="productId" required="true" type="java.lang.Long" %>
<%@ attribute name="blockedDates" required="false" type="java.lang.String" %>
<%@ attribute name="priceAmount" required="false" type="java.lang.String" %>
<%@ attribute name="currencySymbol" required="false" type="java.lang.String" %>
<%@ attribute name="defaultPrice" required="false" type="java.lang.String" %>
<%@ attribute name="specialPricesJson" required="false" type="java.lang.String" %>
<%@ attribute name="pickupSpots" required="false" type="java.util.List" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fn" uri="http://java.sun.com/jsp/jstl/functions" %>
<%@ taglib prefix="paw" tagdir="/WEB-INF/tags" %>
<%@ taglib prefix="form" uri="http://www.springframework.org/tags/form" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>

<spring:message code="modal.title"             var="modalTitle"/>
<spring:message code="modal.subtitle"          var="modalSubtitle"/>
<spring:message code="modal.rentDates"         var="modalRentDates"/>
<spring:message code="modal.rentDates.placeholder" var="modalRentDatesPlaceholder"/>
<spring:message code="modal.total"             var="modalTotal"/>
<spring:message code="modal.perDay"            var="modalPerDay"/>
<spring:message code="modal.totalDays"         var="modalTotalDays"/>
<spring:message code="modal.btn.cancel"        var="modalBtnCancel"/>
<spring:message code="modal.btn.confirm"       var="modalBtnConfirm"/>
<spring:message code="modal.sending"           var="modalSending"/>
<spring:message code="modal.pickupSpot.label"  var="modalPickupSpotLabel"/>
<spring:message code="product.pickupSpots.schedule" var="spotScheduleTpl" arguments="__FROM__,__TO__"/>

<c:set var="resolvedPriceAmount" value="${not empty priceAmount ? priceAmount : '0'}" />
<c:set var="resolvedCurrencySymbol" value="${not empty currencySymbol ? currencySymbol : ''}" />
<c:set var="resolvedDefaultPrice" value="${not empty defaultPrice ? defaultPrice : resolvedPriceAmount}" />
<c:set var="resolvedSpecialPricesJson" value="${not empty specialPricesJson ? specialPricesJson : '[]'}" />

<div class="modal-overlay" id="reservationModal" tabindex="-1"
     data-price-per-day="<c:out value='${resolvedPriceAmount}'/>"
     data-currency-symbol="<c:out value='${resolvedCurrencySymbol}'/>"
     data-default-price="<c:out value='${resolvedDefaultPrice}'/>"
     data-special-prices="<c:out value='${resolvedSpecialPricesJson}'/>">
    <div class="modal-box">

        <div class="modal-box__header">
            <span class="modal-box__title"><c:out value="${modalTitle}"/></span>
            <button class="modal-box__close" onclick="closeModal()">✕</button>
        </div>

        <hr class="modal-box__divider" />

        <div class="modal-box__body">
            <p class="modal-box__subtitle">
                <c:out value="${modalSubtitle}"/>
                <c:url var="productUrl" value="/products/${productId}"/>
                <a href="${productUrl}" class="modal-box__product-link">
                    <span class="modal-box__product-title"><c:out value="${productTitle}" /></span>
                </a>
            </p>

            <c:url var="rentActionUrl" value="/products/${productId}/rent"/>
            <form:form modelAttribute="rentForm" action="${rentActionUrl}" method="post">

                <%-- Campo oculto con el id del producto --%>
                <form:hidden path="productId" value="${productId}" />

                <div class="modal-box__field">
                    <paw:calendar id="modalDateRange"
                                  startName="startDate"
                                  endName="endDate"
                                  blockedRanges="${blockedDates}"
                                  genericBlocked="${true}"
                                  defaultPrice="${defaultPrice}"
                                  specialPricesJson="${specialPricesJson}"
                                  currencySymbol="${currencySymbol}"
                                  label="${modalRentDates}"
                                  placeholder="${modalRentDatesPlaceholder}"
                                  cssClass="calendar-picker--modal" />
                    <p id="modal-dates-error" class="publish-field__error is-hidden"><spring:message code="NotEmpty.rentForm.startDate" /></p>
                    <form:errors path="startDate" cssClass="publish-field__error" element="p" />
                    <form:errors path="endDate" cssClass="publish-field__error" element="p" />
                </div>

                <%-- Pickup spot selection: radio buttons when multiple spots; hidden field when only one --%>
                <c:if test="${not empty pickupSpots}">
                    <div class="modal-box__field publish-field">
                        <label class="publish-field__label"><c:out value="${modalPickupSpotLabel}"/></label>
                        <c:choose>
                            <c:when test="${fn:length(pickupSpots) == 1}">
                                <%-- Single spot: auto-select silently --%>
                                <c:set var="singleSpot" value="${pickupSpots[0]}"/>
                                <form:hidden path="pickupSpotId" value="${singleSpot.id}"/>
                                <div class="modal-pickup-spot modal-pickup-spot--single">
                                    <span class="modal-pickup-spot__icon" aria-hidden="true"><i class="bi bi-geo-alt-fill"></i></span>
                                    <span class="modal-pickup-spot__text">
                                        <span class="modal-pickup-spot__desc"><c:out value="${singleSpot.description}"/></span>
                                        <c:if test="${not empty singleSpot.availabilityFrom}">
                                            <span class="modal-pickup-spot__schedule">
                                                <i class="bi bi-clock" aria-hidden="true"></i>
                                                <spring:message code="product.pickupSpots.schedule">
                                                    <spring:argument value="${singleSpot.availabilityFrom}"/>
                                                    <spring:argument value="${singleSpot.availabilityTo}"/>
                                                </spring:message>
                                            </span>
                                        </c:if>
                                    </span>
                                </div>
                            </c:when>
                            <c:otherwise>
                                <%-- Multiple spots: radio group --%>
                                <div class="modal-pickup-spots" role="group">
                                    <c:forEach var="spot" items="${pickupSpots}">
                                        <label class="modal-pickup-spot modal-pickup-spot--radio">
                                            <form:radiobutton path="pickupSpotId" value="${spot.id}" cssClass="modal-pickup-spot__radio"/>
                                            <span class="modal-pickup-spot__icon" aria-hidden="true"><i class="bi bi-geo-alt-fill"></i></span>
                                            <span class="modal-pickup-spot__text">
                                                <span class="modal-pickup-spot__desc"><c:out value="${spot.description}"/></span>
                                                <c:if test="${not empty spot.availabilityFrom}">
                                                    <span class="modal-pickup-spot__schedule">
                                                        <i class="bi bi-clock" aria-hidden="true"></i>
                                                        <spring:message code="product.pickupSpots.schedule">
                                                            <spring:argument value="${spot.availabilityFrom}"/>
                                                            <spring:argument value="${spot.availabilityTo}"/>
                                                        </spring:message>
                                                    </span>
                                                </c:if>
                                            </span>
                                        </label>
                                    </c:forEach>
                                </div>
                            </c:otherwise>
                        </c:choose>
                        <form:errors path="pickupSpotId" cssClass="publish-field__error" element="p"/>
                    </div>
                </c:if>

                <paw:product-attribute-total
                    label="${modalTotal}"
                    pricePerDay="${not empty priceAmount ? priceAmount : '0'}"
                    totalDays="0"
                    totalPrice="0"
                    perDayLabel="${modalPerDay}"
                    totalDaysLabel="${modalTotalDays}"
                    iconClass="bi-currency-dollar"
                    containerId="modal-price-summary"
                    pricePerDayId="modal-summary-per-day"
                    totalDaysId="modal-summary-days"
                    totalPriceId="modal-summary-total"
                    cssClass="d-none mb-3" />

                <div class="modal-box__footer">
                    <button type="button"
                            class="btn btn-custom btn-secondary-custom btn-md-custom"
                            onclick="closeModal()"><c:out value="${modalBtnCancel}"/></button>
                    <button type="submit"
                            id="rent-confirm-btn"
                            class="btn btn-custom btn-primary-custom btn-md-custom"
                            data-no-spinner
                            data-sending-text="${modalSending}">
                        <c:out value="${modalBtnConfirm}"/>
                    </button>
                </div>

            </form:form>
        </div>
    </div>
</div>

<script>
    var modalCurrencySymbol = '';
    var modalDefaultAmount = 0;
    var modalSpecialPrices = [];
    var modalTriggerButton = null;
    (function () {
        var modalEl = document.getElementById('reservationModal');
        if (!modalEl) return;
        modalCurrencySymbol = modalEl.dataset.currencySymbol || '';
        modalDefaultAmount = parseFloat(modalEl.dataset.defaultPrice || modalEl.dataset.pricePerDay || '0') || 0;
        try {
            modalSpecialPrices = JSON.parse(modalEl.dataset.specialPrices || '[]');
        } catch (e) {
            modalSpecialPrices = [];
        }
    })();

    function modalAddDays(isoDate, n) {
        var d = new Date(isoDate + 'T00:00:00');
        d.setDate(d.getDate() + n);
        return d.toISOString().slice(0, 10);
    }

    function modalEffectiveAmount(isoDate) {
        var sp = modalSpecialPrices.find(function (p) { return p.from <= isoDate && p.to >= isoDate; });
        return sp ? parseFloat(sp.amount) : modalDefaultAmount;
    }

    function modalQuoteRange(fromIso, toIso) {
        var segments = [];
        var cur = null;
        var d = fromIso;
        while (d <= toIso) {
            var amt = modalEffectiveAmount(d);
            if (!cur || cur.amount !== amt) {
                if (cur) segments.push(cur);
                cur = { from: d, to: d, amount: amt, days: 1 };
            } else { cur.to = d; cur.days++; }
            d = modalAddDays(d, 1);
        }
        if (cur) segments.push(cur);
        var total = segments.reduce(function (s, seg) { return s + seg.amount * seg.days; }, 0);
        return { total: total, segments: segments };
    }

    function updateModalPriceSummary(startDate, endDate) {
        var summaryEl = document.getElementById('modal-price-summary');
        if (!summaryEl) return;
        if (!startDate || !endDate) {
            summaryEl.classList.add('d-none');
            return;
        }
        var fromIso = startDate.toISOString().slice(0, 10);
        var toIso   = endDate.toISOString().slice(0, 10);
        var msPerDay  = 1000 * 60 * 60 * 24;
        var totalDays = Math.max(1, Math.round((endDate.getTime() - startDate.getTime()) / msPerDay) + 1);

        var quote = modalQuoteRange(fromIso, toIso);
        var total = quote.total > 0 ? quote.total : 0;
        var singleSegment = quote.segments.length === 1;
        var perDay = singleSegment ? quote.segments[0].amount : (total / totalDays);

        document.getElementById('modal-summary-per-day').textContent = modalCurrencySymbol + ' ' + perDay.toFixed(2);
        document.getElementById('modal-summary-days').textContent    = '\u00d7 ' + totalDays;
        document.getElementById('modal-summary-total').textContent   = modalCurrencySymbol + ' ' + total.toFixed(2);
        summaryEl.classList.remove('d-none');
    }

    function openModal() {
        var pageCalPicker = document.querySelector('[data-calendar-picker]:not(#reservationModal [data-calendar-picker])');
        var modalCalPicker = document.querySelector('#reservationModal [data-calendar-picker]');
        if (pageCalPicker && modalCalPicker && modalCalPicker._calendarInstance) {
            var ps = pageCalPicker.querySelector('.calendar-picker__start-value');
            var pe = pageCalPicker.querySelector('.calendar-picker__end-value');
            modalCalPicker._calendarInstance.setDates(
                ps ? ps.value : '',
                pe ? pe.value : ''
            );
            updateModalPriceSummary(
                modalCalPicker._calendarInstance.startDate,
                modalCalPicker._calendarInstance.endDate
            );
        }
        var errEl = document.getElementById('modal-dates-error');
        if (errEl) errEl.classList.add('is-hidden');
        modalTriggerButton = document.activeElement;
        var modal = document.getElementById('reservationModal');
        modal.classList.add('modal-overlay--visible');
        modal.focus();
    }

    function closeModal() {
        document.getElementById('reservationModal').classList.remove('modal-overlay--visible');
        if (modalTriggerButton) {
            modalTriggerButton.focus();
            modalTriggerButton = null;
        }
    }

    function showModalFieldError(inputEl, message) {
        var field = inputEl.closest('.publish-field');
        if (!field) return;
        var err = field.querySelector('.publish-field__error[data-client]');
        if (!err) {
            err = document.createElement('p');
            err.className = 'publish-field__error';
            err.setAttribute('data-client', '');
            field.appendChild(err);
        }
        err.textContent = message;
        err.style.display = '';
        inputEl.classList.add('publish-field__control--error');
    }

    function clearModalFieldError(inputEl) {
        var field = inputEl.closest('.publish-field');
        if (!field) return;
        var err = field.querySelector('.publish-field__error[data-client]');
        if (err) err.style.display = 'none';
        field.querySelectorAll('.publish-field__error:not([data-client])').forEach(function (e) {
            e.style.display = 'none';
        });
        inputEl.classList.remove('publish-field__control--error');
    }

    function validateModalForm() {
        var valid = true;

        var modalCal  = document.querySelector('#reservationModal [data-calendar-picker]');
        var startVal  = modalCal ? modalCal.querySelector('.calendar-picker__start-value').value : '';
        var endVal    = modalCal ? modalCal.querySelector('.calendar-picker__end-value').value   : '';

        var datesErrEl = document.getElementById('modal-dates-error');
        var calInput   = modalCal ? modalCal.querySelector('.calendar-picker__input') : null;
        if (!startVal || !endVal) {
            if (datesErrEl) datesErrEl.classList.remove('is-hidden');
            if (calInput) calInput.classList.add('publish-field__control--error');
            valid = false;
        } else {
            if (datesErrEl) datesErrEl.classList.add('is-hidden');
            if (calInput) calInput.classList.remove('publish-field__control--error');
        }

        return valid;
    }

    document.addEventListener('DOMContentLoaded', function () {
        var form      = document.querySelector('#reservationModal form');
        var submitBtn = document.getElementById('rent-confirm-btn');

        if (form) {
            form.setAttribute('novalidate', '');
        }

        // Sync calendar date changes with price summary and date error
        var modalCalPicker = document.querySelector('#reservationModal [data-calendar-picker]');
        if (modalCalPicker && modalCalPicker._calendarInstance) {
            var instance = modalCalPicker._calendarInstance;
            var origUpdate = instance.updateFieldValues.bind(instance);
            instance.updateFieldValues = function () {
                origUpdate();
                updateModalPriceSummary(instance.startDate, instance.endDate);
                if (instance.startDate && instance.endDate) {
                    var errEl = document.getElementById('modal-dates-error');
                    if (errEl) errEl.classList.add('is-hidden');
                    var calInput = modalCalPicker.querySelector('.calendar-picker__input');
                    if (calInput) calInput.classList.remove('publish-field__control--error');
                }
            };
        }

        // Clear errors on input for all text fields
        document.querySelectorAll('#reservationModal .publish-field input, #reservationModal .publish-field textarea').forEach(function (el) {
            ['input', 'change'].forEach(function (evt) {
                el.addEventListener(evt, function () {
                    clearModalFieldError(el);
                });
            });
        });

        // Client-side form validation — no page refresh on error
        if (form && submitBtn) {
            form.addEventListener('submit', function (e) {
                if (!validateModalForm()) {
                    e.preventDefault();
                    return;
                }
                submitBtn.disabled = true;
                var sendingText = submitBtn.getAttribute('data-sending-text') || 'Enviando\u2026';
                submitBtn.innerHTML =
                    '<span class="spinner-border spinner-border-sm me-2" role="status" aria-hidden="true"></span>' +
                    sendingText;
            });
        }
    });
</script>
