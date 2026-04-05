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

                <div class="modal-box__field">
                    <form:label path="name" cssClass="modal-box__label">Nombre *</form:label>
                    <form:input path="name" placeholder="Tu nombre"
                                cssClass="modal-box__input" />
                    <form:errors path="name" cssClass="error" element="p" />
                </div>

                <div class="modal-box__field">
                    <form:label path="surname" cssClass="modal-box__label">Apellido *</form:label>
                    <form:input path="surname" placeholder="Tu apellido"
                                cssClass="modal-box__input" />
                    <form:errors path="surname" cssClass="error" element="p" />
                </div>

                <div class="modal-box__field">
                    <form:label path="email" cssClass="modal-box__label">Email *</form:label>
                    <form:input path="email" placeholder="tu@email.com"
                                cssClass="modal-box__input" />
                    <form:errors path="email" cssClass="error" element="p" />
                </div>

                <div class="modal-box__field">
                    <paw:calendar
                        id="rentDateRange"
                        label="Fechas de alquiler *"
                        startName="startDate"
                        endName="endDate"
                        placeholder="Seleccioná las fechas"
                        blockedRanges="${blockedDates}"
                        cssClass="modal-box__field" />
                </div>

                <div class="modal-box__footer">
                    <button type="button" class="modal-box__btn-cancel"
                            onclick="closeModal()">Cancelar</button>
                    <button type="submit" class="modal-box__btn-confirm">
                        Confirmar reserva
                    </button>
                </div>

            </form:form>
        </div>
    </div>
</div>

<script>
    function openModal() {
        document.getElementById('reservationModal').classList.add('modal-overlay--visible');
    }
    function closeModal() {
        document.getElementById('reservationModal').classList.remove('modal-overlay--visible');
    }
</script>