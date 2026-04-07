<%@ tag language="java" pageEncoding="UTF-8" %>
<%@ attribute name="productTitle" required="true" type="java.lang.String" %>
<%@ attribute name="productId" required="true" type="java.lang.Long" %>
<%@ attribute name="blockedDates" required="false" type="java.lang.String" %>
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
        }
        var errEl = document.getElementById('modal-dates-error');
        if (errEl) errEl.style.display = 'none';
        document.getElementById('reservationModal').classList.add('modal-overlay--visible');
    }
    function closeModal() {
        document.getElementById('reservationModal').classList.remove('modal-overlay--visible');
    }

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