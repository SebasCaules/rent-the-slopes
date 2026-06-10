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
<spring:message code="confirm.close"          var="modalCloseLabel"/>

<c:set var="resolvedCurrencySymbol" value="${not empty currencySymbol ? currencySymbol : ''}" />

<%-- The quote (which price applies per day, totals) is business logic and is never computed
     client-side: the modal fetches GET /products/{id}/quote — same single source of truth as
     the page-level summary in detail.jsp.

     Bootstrap modal: focus-trap, scroll-lock, Escape-to-close and focus restoration are handled
     by Bootstrap. openModal() (kept as the public trigger API) just calls .show(); the date/quote
     sync runs on the `show.bs.modal` event below. --%>
<c:url var="modalQuoteUrl" value="/products/${productId}/quote"/>
<div class="modal fade" id="reservationModal" tabindex="-1"
     aria-labelledby="reservationModalLabel" aria-hidden="true"
     data-quote-url="${modalQuoteUrl}"
     data-currency-symbol="<c:out value='${resolvedCurrencySymbol}'/>">
    <%-- No modal-dialog-scrollable: it puts overflow:auto on .modal-body, which would clip the
         calendar date-picker popover. The whole .modal scrolls instead (Bootstrap default). --%>
    <div class="modal-dialog modal-dialog-centered">
        <div class="modal-content">

        <div class="modal-header">
            <h5 class="modal-title" id="reservationModalLabel"><c:out value="${modalTitle}"/></h5>
            <button type="button" class="btn-close" data-bs-dismiss="modal" aria-label="${modalCloseLabel}"></button>
        </div>

            <c:url var="rentActionUrl" value="/products/${productId}/rent"/>
            <form:form modelAttribute="rentForm" action="${rentActionUrl}" method="post">

            <div class="modal-body">
            <p class="reservation-modal__subtitle">
                <c:out value="${modalSubtitle}"/>
                <c:url var="productUrl" value="/products/${productId}"/>
                <a href="${productUrl}" class="reservation-modal__product-link">
                    <span class="reservation-modal__product-title"><c:out value="${productTitle}" /></span>
                </a>
            </p>

                <%-- Campo oculto con el id del producto --%>
                <form:hidden path="productId" value="${productId}" />

                <div class="mb-3">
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

                <%-- Pickup spot selection: selectable tiles that mirror .pickup-spot-option in the
                     publish form so the reservation modal reads as part of the same product flow
                     (accent selected state, custom check indicator, theme-aware tokens, dark mode).
                     A single pre-selected tile (auto-bound via a hidden field) when there is only
                     one spot; a native single-select radio group, each radio hidden behind a tile,
                     when there are several. --%>
                <c:if test="${not empty pickupSpots}">
                    <div class="mb-3 publish-field">
                        <label class="publish-field__label"><c:out value="${modalPickupSpotLabel}"/></label>
                        <c:choose>
                            <c:when test="${fn:length(pickupSpots) == 1}">
                                <%-- Single spot: auto-select silently; render it as a settled,
                                     accent-tinted tile so the user sees where they'll pick up. --%>
                                <c:set var="singleSpot" value="${pickupSpots[0]}"/>
                                <form:hidden path="pickupSpotId" value="${singleSpot.id}"/>
                                <div class="modal-pickup-spots">
                                    <div class="modal-pickup-spot modal-pickup-spot--single">
                                        <span class="modal-pickup-spot__indicator" aria-hidden="true"><i class="bi bi-check-lg"></i></span>
                                        <span class="modal-pickup-spot__body">
                                            <span class="modal-pickup-spot__desc">
                                                <i class="bi bi-geo-alt-fill modal-pickup-spot__pin" aria-hidden="true"></i><c:out value="${singleSpot.description}"/>
                                            </span>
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
                                </div>
                            </c:when>
                            <c:otherwise>
                                <%-- Multiple spots: native radio group (single-select via shared name),
                                     each radio visually hidden behind a styled tile. --%>
                                <div class="modal-pickup-spots" role="radiogroup">
                                    <c:forEach var="spot" items="${pickupSpots}">
                                        <label class="modal-pickup-spot modal-pickup-spot--radio">
                                            <form:radiobutton path="pickupSpotId" value="${spot.id}" cssClass="modal-pickup-spot__radio"/>
                                            <span class="modal-pickup-spot__indicator" aria-hidden="true"><i class="bi bi-check-lg"></i></span>
                                            <span class="modal-pickup-spot__body">
                                                <span class="modal-pickup-spot__desc">
                                                    <i class="bi bi-geo-alt-fill modal-pickup-spot__pin" aria-hidden="true"></i><c:out value="${spot.description}"/>
                                                </span>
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

            </div><%-- /.modal-body --%>

            <div class="modal-footer">
                <button type="button"
                        class="btn btn-custom btn-secondary-custom btn-md-custom"
                        data-bs-dismiss="modal"><c:out value="${modalBtnCancel}"/></button>
                <button type="submit"
                        id="rent-confirm-btn"
                        class="btn btn-custom btn-primary-custom btn-md-custom"
                        data-no-spinner
                        data-sending-text="${modalSending}">
                    <c:out value="${modalBtnConfirm}"/>
                </button>
            </div>

            </form:form>
        </div><%-- /.modal-content --%>
    </div><%-- /.modal-dialog --%>
</div><%-- /.modal --%>

<script>
    var modalCurrencySymbol = '';
    var modalQuoteUrl = '';
    (function () {
        var modalEl = document.getElementById('reservationModal');
        if (!modalEl) return;
        modalCurrencySymbol = modalEl.dataset.currencySymbol || '';
        modalQuoteUrl = modalEl.dataset.quoteUrl || '';
    })();

    // Which price applies per day is a business rule: the server answers it via the quote
    // endpoint. The sequence counter discards stale responses when the user changes dates
    // faster than the requests resolve.
    var modalQuoteSeq = 0;

    function updateModalPriceSummary(startDate, endDate) {
        var summaryEl = document.getElementById('modal-price-summary');
        if (!summaryEl) return;
        if (!startDate || !endDate || !modalQuoteUrl) {
            summaryEl.classList.add('d-none');
            return;
        }
        var fromIso = startDate.toISOString().slice(0, 10);
        var toIso   = endDate.toISOString().slice(0, 10);
        var seq = ++modalQuoteSeq;

        fetch(modalQuoteUrl + '?from=' + fromIso + '&to=' + toIso)
            .then(function (r) { return r.ok ? r.json() : null; })
            .then(function (quote) {
                if (seq !== modalQuoteSeq) return; // superseded by a newer selection
                if (!quote || !quote.total) {
                    summaryEl.classList.add('d-none');
                    return;
                }
                var totalDays = quote.segments.reduce(function (s, seg) { return s + seg.days; }, 0);
                var singleSegment = quote.segments.length === 1;
                var perDay = singleSegment
                    ? Number(quote.segments[0].pricePerDay)
                    : Number(quote.total) / totalDays;

                document.getElementById('modal-summary-per-day').textContent = modalCurrencySymbol + ' ' + perDay.toFixed(2);
                document.getElementById('modal-summary-days').textContent    = '\u00d7 ' + totalDays;
                document.getElementById('modal-summary-total').textContent   = modalCurrencySymbol + ' ' + Number(quote.total).toFixed(2);
                summaryEl.classList.remove('d-none');
            })
            .catch(function () { summaryEl.classList.add('d-none'); });
    }

    // Sync the page-level calendar selection into the modal and refresh the quote summary.
    // Runs on `show.bs.modal` (below) so it fires regardless of how the modal is opened.
    function syncReservationModalOnShow() {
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
    }

    // Public trigger API kept for detail.jsp (the booking button and the re-open on bind errors).
    // Bootstrap handles focus-trap, scroll-lock, Escape and focus restoration; the cancel/× buttons
    // close via data-bs-dismiss, so no manual closeModal() is needed.
    function openModal() {
        var modalEl = document.getElementById('reservationModal');
        if (!modalEl || !window.bootstrap || !bootstrap.Modal) return;
        bootstrap.Modal.getOrCreateInstance(modalEl).show();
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
        var modalEl   = document.getElementById('reservationModal');

        if (form) {
            form.setAttribute('novalidate', '');
        }

        // Prepare the modal content (date sync + quote) every time it opens.
        if (modalEl) {
            modalEl.addEventListener('show.bs.modal', syncReservationModalOnShow);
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
