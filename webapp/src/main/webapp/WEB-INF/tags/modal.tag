<%@ tag language="java" pageEncoding="UTF-8" %>
<%@ attribute name="productTitle" required="true" type="java.lang.String" %>
<%@ attribute name="productId" required="true" type="java.lang.Long" %>
<%@ attribute name="blockedDates" required="false" type="java.lang.String" %>
<%@ attribute name="priceAmount" required="false" type="java.lang.String" %>
<%@ attribute name="currencySymbol" required="false" type="java.lang.String" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="paw" tagdir="/WEB-INF/tags" %>
<%@ taglib prefix="form" uri="http://www.springframework.org/tags/form" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>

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
                <c:url var="productUrl" value="/products/${productId}"/>
                <a href="${productUrl}" class="modal-box__product-link">
                    <span class="modal-box__product-title"><c:out value="${productTitle}" /></span>
                </a>
            </div>

            <c:url var="rentActionUrl" value="/products/${productId}/rent"/>
            <form:form modelAttribute="rentForm" action="${rentActionUrl}" method="post">

                <%-- Campo oculto con el id del producto --%>
                <form:hidden path="productId" value="${productId}" />

                <div class="modal-box__name-row">
                    <paw:text-input id="modal-name"
                                   path="renterName"
                                   label="Nombre *"
                                   placeholder="Tu nombre"
                                   cssClass="modal-box__field"
                                   inputCssClass="modal-box__input" />

                    <paw:text-input id="modal-surname"
                                   path="renterSurname"
                                   label="Apellido *"
                                   placeholder="Tu apellido"
                                   cssClass="modal-box__field"
                                   inputCssClass="modal-box__input" />
                </div>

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
                    <p id="modal-dates-error" class="publish-field__error" style="display:none;"><spring:message code="NotEmpty.rentForm.startDate" /></p>
                </div>

                <paw:product-attribute-total
                    label="Total"
                    pricePerDay="${not empty priceAmount ? priceAmount : '0'}"
                    totalDays="0"
                    totalPrice="0"
                    perDayLabel="Precio por día"
                    totalDaysLabel="Total días"
                    iconClass="bi-currency-dollar"
                    containerId="modal-price-summary"
                    pricePerDayId="modal-summary-per-day"
                    totalDaysId="modal-summary-days"
                    totalPriceId="modal-summary-total"
                    cssClass="d-none mb-3" />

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

    function isValidEmail(value) {
        return /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(value);
    }

    function validateModalForm() {
        var valid = true;

        var nameEl    = document.getElementById('modal-name');
        var surnameEl = document.getElementById('modal-surname');
        var emailEl   = document.getElementById('modal-email');
        var modalCal  = document.querySelector('#reservationModal [data-calendar-picker]');
        var startVal  = modalCal ? modalCal.querySelector('.calendar-picker__start-value').value : '';
        var endVal    = modalCal ? modalCal.querySelector('.calendar-picker__end-value').value   : '';

        if (!nameEl.value.trim()) {
            showModalFieldError(nameEl, 'Ingres\u00e1 tu nombre.');
            valid = false;
        } else {
            clearModalFieldError(nameEl);
        }

        if (!surnameEl.value.trim()) {
            showModalFieldError(surnameEl, 'Ingres\u00e1 tu apellido.');
            valid = false;
        } else {
            clearModalFieldError(surnameEl);
        }

        if (!emailEl.value.trim()) {
            showModalFieldError(emailEl, 'Ingres\u00e1 tu email.');
            valid = false;
        } else if (!isValidEmail(emailEl.value.trim())) {
            showModalFieldError(emailEl, 'Ingres\u00e1 un email v\u00e1lido.');
            valid = false;
        } else {
            clearModalFieldError(emailEl);
        }

        var datesErrEl = document.getElementById('modal-dates-error');
        var calInput   = modalCal ? modalCal.querySelector('.calendar-picker__input') : null;
        if (!startVal || !endVal) {
            if (datesErrEl) datesErrEl.style.display = '';
            if (calInput) calInput.classList.add('publish-field__control--error');
            valid = false;
        } else {
            if (datesErrEl) datesErrEl.style.display = 'none';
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
                    if (errEl) errEl.style.display = 'none';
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

        // Re-validate email format while typing (only when non-empty)
        var emailEl = document.getElementById('modal-email');
        if (emailEl) {
            emailEl.addEventListener('input', function () {
                if (emailEl.value.trim() && !isValidEmail(emailEl.value.trim())) {
                    showModalFieldError(emailEl, 'Ingres\u00e1 un email v\u00e1lido.');
                }
            });
        }

        // Client-side form validation — no page refresh on error
        if (form && submitBtn) {
            form.addEventListener('submit', function (e) {
                if (!validateModalForm()) {
                    e.preventDefault();
                    return;
                }
                submitBtn.disabled = true;
                submitBtn.innerHTML =
                    '<span class="spinner-border spinner-border-sm me-2" role="status" aria-hidden="true"></span>' +
                    'Enviando\u2026';
            });
        }
    });
</script>