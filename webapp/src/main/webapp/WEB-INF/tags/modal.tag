<%@ tag language="java" pageEncoding="UTF-8" %>
<%@ attribute name="productTitle" required="true" type="java.lang.String" %>
<%@ attribute name="productId" required="true" type="java.lang.Long" %>
<%@ attribute name="blockedDates" required="false" type="java.lang.String" %>
<%@ attribute name="priceAmount" required="false" type="java.lang.String" %>
<%@ attribute name="currencySymbol" required="false" type="java.lang.String" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="paw" tagdir="/WEB-INF/tags" %>
<%@ taglib prefix="form" uri="http://www.springframework.org/tags/form" %>

<div class="modal-overlay" id="reservationModal">
    <div class="modal-box">

        <div class="modal-box__header">
            <span class="modal-box__title">Reservar producto</span>
            <button class="modal-box__close" onclick="closeModal()">✕</button>
        </div>

        <hr class="modal-box__divider" />

        <div class="modal-box__body">
            <p class="modal-box__subtitle">
                Completa tus datos para reservar:
                <a href="/products/${productId}" class="modal-box__product-link">
                    <c:out value="${productTitle}" />
                </a>
            </p>

            <form:form modelAttribute="rentForm" action="/products/${productId}/rent" method="post">

                <%-- Campo oculto con el id del producto --%>
                <form:hidden path="productId" value="${productId}" />

                <paw:text-input id="modal-name"
                               path="name"
                               label="Nombre *"
                               placeholder="Tu nombre"
                               cssClass="modal-box__field"
                               inputCssClass="modal-box__input" />

                <paw:text-input id="modal-surname"
                               path="surname"
                               label="Apellido *"
                               placeholder="Tu apellido"
                               cssClass="modal-box__field"
                               inputCssClass="modal-box__input" />

                <paw:text-input id="modal-email"
                               path="email"
                               label="Email *"
                               placeholder="tu@email.com"
                               type="email"
                               cssClass="modal-box__field"
                               inputCssClass="modal-box__input" />

                <div class="modal-box__field">
                    <paw:calendar id="modalDateRange"
                                  startName="startDate"
                                  endName="endDate"
                                  blockedRanges="${blockedDates}"
                                  label="Fechas de alquiler *"
                                  placeholder="Seleccioná las fechas"
                                  cssClass="calendar-picker--modal" />
                    <p id="modal-dates-error" class="error" style="display:none;margin-top:-4px;">Seleccioná las fechas de alquiler</p>
                </div>

                <div id="modal-price-summary" class="d-none rounded-3 p-3 mb-3" style="background:#f0f7ff;">
                    <div class="d-flex justify-content-between align-items-center mb-2">
                        <span style="font-size:.875rem;color:#475569;">Precio por día</span>
                        <span id="modal-summary-per-day" style="font-size:.875rem;font-weight:600;color:#0b132b;"></span>
                    </div>
                    <div class="d-flex justify-content-between align-items-center mb-2">
                        <span style="font-size:.875rem;color:#475569;">Total días</span>
                        <span id="modal-summary-days" style="font-size:.875rem;font-weight:600;color:#0b132b;"></span>
                    </div>
                    <hr style="border-color:#e2e8f0;margin:.5rem 0;">
                    <div class="d-flex justify-content-between align-items-center">
                        <span style="font-size:.875rem;font-weight:600;color:#475569;">
                            <i class="bi bi-currency-dollar"></i>Total
                        </span>
                        <span id="modal-summary-total" class="fw-bold" style="font-size:1.15rem;color:#0891b2;"></span>
                    </div>
                </div>

                <div class="modal-box__footer">
                    <button type="button"
                            class="btn btn-custom btn-secondary-custom btn-md-custom"
                            onclick="closeModal()">Cancelar</button>
                    <button type="submit"
                            id="rent-confirm-btn"
                            class="btn btn-custom btn-primary-custom btn-md-custom">
                        Confirmar solicitud
                    </button>
                </div>

            </form:form>
        </div>
    </div>
</div>

<script>
    var modalPricePerDay    = parseFloat('${not empty priceAmount ? priceAmount : "0"}') || 0;
    var modalCurrencySymbol = '<c:out value="${not empty currencySymbol ? currencySymbol : &apos;&apos;}" />';

    function updateModalPriceSummary(startDate, endDate) {
        var summaryEl = document.getElementById('modal-price-summary');
        if (!summaryEl) return;
        if (!startDate || !endDate) {
            summaryEl.classList.add('d-none');
            return;
        }
        var msPerDay  = 1000 * 60 * 60 * 24;
        var totalDays = Math.max(1, Math.round((endDate.getTime() - startDate.getTime()) / msPerDay));
        var total     = (modalPricePerDay * totalDays).toFixed(2);
        document.getElementById('modal-summary-per-day').textContent = modalCurrencySymbol + ' ' + modalPricePerDay.toFixed(2);
        document.getElementById('modal-summary-days').textContent    = '\u00d7 ' + totalDays;
        document.getElementById('modal-summary-total').textContent   = modalCurrencySymbol + ' ' + total;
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
        if (errEl) errEl.style.display = 'none';
        document.getElementById('reservationModal').classList.add('modal-overlay--visible');
    }
    function closeModal() {
        document.getElementById('reservationModal').classList.remove('modal-overlay--visible');
    }

    document.addEventListener('DOMContentLoaded', function () {
        var modalCalPicker = document.querySelector('#reservationModal [data-calendar-picker]');
        if (!modalCalPicker) return;
        var instance = modalCalPicker._calendarInstance;
        if (!instance) return;
        var origUpdate = instance.updateFieldValues.bind(instance);
        instance.updateFieldValues = function () {
            origUpdate();
            updateModalPriceSummary(instance.startDate, instance.endDate);
        };
    });

    (function () {
        var form = document.querySelector('[action*="/rent"]');
        var submitBtn = document.getElementById('rent-confirm-btn');
        if (!form || !submitBtn) return;

        form.addEventListener('submit', function (e) {
            var modalCal = document.querySelector('#reservationModal [data-calendar-picker]');
            var startVal = modalCal ? modalCal.querySelector('.calendar-picker__start-value').value : '';
            var endVal   = modalCal ? modalCal.querySelector('.calendar-picker__end-value').value   : '';
            if (!startVal || !endVal) {
                e.preventDefault();
                var errEl = document.getElementById('modal-dates-error');
                if (errEl) errEl.style.display = '';
                return;
            }
            var errEl = document.getElementById('modal-dates-error');
            if (errEl) errEl.style.display = 'none';
            submitBtn.disabled = true;
            submitBtn.innerHTML =
                '<span class="spinner-border spinner-border-sm me-2" role="status" aria-hidden="true"></span>' +
                'Enviando\u2026';
        });
    }());
</script>