<%@ taglib prefix="c"      uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fn"     uri="http://java.sun.com/jsp/jstl/functions" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>
<%@ taglib prefix="paw"    tagdir="/WEB-INF/tags" %>
<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<!DOCTYPE html>
<html lang="es">
<head>
    <%@ include file="/WEB-INF/views/layout/head.jsp" %>
    <spring:message code="manage.title" var="pageTitle"/>
    <title>${pageTitle} — Rent The Slopes</title>
</head>
<body class="page-bg">
<script src="https://cdn.jsdelivr.net/npm/bootstrap@5.3.8/dist/js/bootstrap.bundle.min.js"></script>

<paw:navbar />

<section class="section-secondary section-secondary--compact">
<div class="container">

    <div class="mb-3">
        <spring:message code="manage.title"    var="manageTitle"/>
        <spring:message code="manage.subtitle" var="manageSubtitle"/>
        <paw:h1 text="${manageTitle}" cssClass="mb-0"/>
        <paw:p text="${manageSubtitle}" color="slate-600"/>
    </div>

    <div class="row g-4 align-items-stretch">

        <!-- LEFT: Product card -->
        <div class="col-12 col-lg-5">
            <c:if test="${not empty product and not empty cardPrice}">
                <paw:product-card
                        publication="${product}"
                        price="${cardPrice}"/>
            </c:if>
        </div>

        <!-- RIGHT: Details card -->
        <div class="col-12 col-lg-7">
            <div class="surface-card rounded-4 p-3 p-md-4 shadow-sm h-100">

                <%-- Acción principal: estado actual o botones para responder la solicitud --%>
                <c:choose>
                    <c:when test="${rentStatus == 'APPROVED'}">
                        <div class="d-flex justify-content-center">
                            <div class="status-card status-card--approved">
                                <div class="status-card__icon">
                                    <i class="bi bi-check-circle-fill"></i>
                                </div>
                                <div>
                                    <p class="status-card__title">
                                        <spring:message code="manage.status.approved.title"/>
                                    </p>
                                    <p class="status-card__body">
                                        <spring:message code="manage.status.approved.contact"/>
                                    </p>
                                    <div class="renter-email-chip">
                                        <a href="mailto:${fn:escapeXml(renterEmail)}" class="renter-email-chip__link renter-email-chip__link--sm">
                                            <c:out value="${renterEmail}"/>
                                        </a>
                                        <button type="button" class="btn-copy-email renter-email-chip__copy"
                                                data-email="<c:out value='${renterEmail}'/>"
                                                title="<spring:message code='manage.copy.email'/>">
                                            <i class="bi bi-clipboard"></i>
                                        </button>
                                    </div>
                                </div>
                            </div>
                        </div>
                    </c:when>
                    <c:when test="${rentStatus == 'REJECTED'}">
                        <div class="d-flex justify-content-center">
                            <div class="status-card status-card--rejected">
                                <div class="status-card__icon">
                                    <i class="bi bi-x-circle-fill"></i>
                                </div>
                                <div>
                                    <p class="status-card__title">
                                        <spring:message code="manage.status.rejected.title"/>
                                    </p>
                                    <p class="status-card__body mb-0">
                                        <spring:message code="manage.status.rejected.body"/>
                                    </p>
                                </div>
                            </div>
                        </div>
                    </c:when>
                    <c:otherwise>
                        <p class="text-center mb-3 manage-action__info">
                            <spring:message code="manage.action.info"/>
                        </p>
                        <div class="d-flex justify-content-center gap-3 flex-wrap mb-2">
                            <spring:message code="manage.action.reject"          var="rejectText"/>
                            <spring:message code="manage.action.accept"          var="acceptText"/>
                            <spring:message code="manage.confirm.accept.message" var="confirmAcceptMsg"/>
                            <spring:message code="manage.confirm.reject.message" var="confirmRejectMsg"/>
                            <spring:message code="manage.btn.accept"             var="ctaAccept"/>
                            <spring:message code="manage.btn.reject"             var="ctaReject"/>
                            <spring:message code="manage.sending"                var="manageSending"/>
                            <spring:message code="manage.confirm.reset"          var="manageConfirmReset"/>
                            <span id="manage-i18n" class="visually-hidden"
                                  data-accept-msg="${confirmAcceptMsg}"
                                  data-reject-msg="${confirmRejectMsg}"
                                  data-accept-cta="${ctaAccept}"
                                  data-reject-cta="${ctaReject}"
                                  data-sending="${manageSending}"
                                  data-reset="${manageConfirmReset}"></span>
                            <paw:button id="btn-rechazar"
                                        text="${rejectText}"
                                        variant="danger-soft"
                                        cssClass="px-4"/>
                            <paw:button id="btn-aceptar"
                                        text="${acceptText}"
                                        variant="primary"
                                        cssClass="px-4"/>
                        </div>
                        <p class="text-center mb-0 manage-action__hint">
                            <spring:message code="manage.action.irreversible"/>
                        </p>
                    </c:otherwise>
                </c:choose>

                <hr class="product-detail__divider my-4"/>

                <!-- DATOS DEL ARRENDATARIO -->
                <spring:message code="manage.renter.section"  var="renterSection"/>
                <spring:message code="manage.renter.fullName" var="fullNameLabel"/>
                <spring:message code="manage.renter.email"    var="emailLabel"/>
                <paw:h4 text="${renterSection}" cssClass="mb-2"/>
                <div class="row g-2 product-attributes-grid mb-3">
                    <div class="col-6">
                        <paw:product-attribute label="${fullNameLabel}"
                                               value="${renterName} ${renterSurname}"
                                               iconClass="bi-person"/>
                    </div>
                    <div class="col-6">
                        <paw:product-attribute label="${emailLabel}"
                                               value="${renterEmail}"
                                               iconClass="bi-envelope"/>
                    </div>
                </div>

                <hr class="product-detail__divider"/>

                <!-- DETALLES DE LA RESERVA -->
                <spring:message code="manage.booking.section"        var="bookingSection"/>
                <spring:message code="manage.booking.from"           var="fromLabel"/>
                <spring:message code="manage.booking.to"             var="toLabel"/>
                <spring:message code="manage.price.perDay"    var="perDayLabel"/>
                <spring:message code="manage.price.totalDays" var="totalDaysLabel"/>
                <spring:message code="manage.price.total"     var="totalLabel"/>
                <paw:h4 text="${bookingSection}" cssClass="mb-2"/>

                <%-- Fechas con línea conectora y badge de días (distribución original: col-5 / col-2 / col-5) --%>
                <div class="row g-2 align-items-center mb-2">
                    <div class="col-5">
                        <paw:product-attribute label="${fromLabel}"
                                               value="${dateFrom}"
                                               iconClass="bi-calendar"/>
                    </div>
                    <div class="col-2 d-flex align-items-center justify-content-center">
                        <div class="d-flex align-items-center w-100">
                            <div class="date-range-connector__line"></div>
                            <span class="badge bg-light text-muted rounded-pill px-2 py-1 mx-1 date-range-connector__badge">
                                <c:out value="${totalDays}"/>d
                            </span>
                            <div class="date-range-connector__line"></div>
                        </div>
                    </div>
                    <div class="col-5">
                        <paw:product-attribute label="${toLabel}"
                                               value="${dateTo}"
                                               iconClass="bi-calendar"/>
                    </div>
                </div>

                <%-- Precio/día · días · total con desglose --%>
                <div class="row g-2 product-attributes-grid mb-0">
                    <div class="col-12">
                        <paw:product-attribute-total label="${totalLabel}"
                                                     pricePerDay="${pricePerDay}"
                                                     totalDays="${totalDays}"
                                                     totalPrice="${totalPrice}"
                                                     iconClass="bi-currency-dollar"/>
                    </div>
                </div>
            </div>
        </div>
    </div>

</div>
</section>

<%-- Formulario de respuesta: solo rentId y accepted. El servidor lee el resto de la DB. --%>
<c:url var="respondUrl" value="/rents/${rentId}/respond"/>
<form id="respond-form" method="post" action="${respondUrl}">
    <input type="hidden" name="accepted" id="respond-accepted">
</form>

<spring:message code="manage.confirm.title"  var="confirmTitle"/>
<spring:message code="manage.confirm.btn"    var="confirmBtn"/>
<spring:message code="manage.confirm.cancel" var="confirmCancel"/>
<paw:confirm-modal modalId="rent-response-confirm-modal"
                   title="${confirmTitle}"
                   confirmText="${confirmBtn}"
                   cancelText="${confirmCancel}"/>

<%-- Modal de resultado pre-renderizado en servidor (sin EL en JS ni innerHTML con datos de usuario) --%>
<c:if test="${responded == 'accepted' or responded == 'rejected'}">
<div class="modal fade" id="rent-result-modal" tabindex="-1"
     aria-labelledby="rent-result-modal-label" aria-hidden="true"
     data-bs-backdrop="static" data-bs-keyboard="false">
    <div class="modal-dialog modal-dialog-centered">
        <div class="modal-content border-0 shadow-lg rounded-4 position-relative">
            <c:choose>
                <c:when test="${responded == 'accepted'}">
                    <div class="px-4 pt-4 pb-0 text-center">
                        <div class="feedback-modal__icon feedback-modal__icon--success mb-3">
                            <i class="bi bi-check-circle-fill feedback-modal__icon-glyph"></i>
                        </div>
                        <h5 class="fw-bold mb-0 feedback-modal__title" id="rent-result-modal-label">
                            <spring:message code="manage.result.accepted.title"/>
                        </h5>
                    </div>
                    <div class="px-4 pt-3 pb-2 text-center">
                        <p class="feedback-modal__body" style="margin:0 0 10px;">
                            <spring:message code="manage.result.accepted.contact"/>
                        </p>
                        <div class="renter-email-chip mx-auto">
                            <a href="mailto:${fn:escapeXml(renterEmail)}" class="renter-email-chip__link">
                                <c:out value="${renterEmail}"/>
                            </a>
                            <button type="button" class="btn-copy-email renter-email-chip__copy"
                                    data-email="<c:out value='${renterEmail}'/>"
                                    title="<spring:message code='manage.copy.email'/>">
                                <i class="bi bi-clipboard"></i>
                            </button>
                        </div>
                    </div>
                </c:when>
                <c:otherwise>
                    <div class="px-4 pt-4 pb-0 text-center">
                        <div class="feedback-modal__icon feedback-modal__icon--danger mb-3">
                            <i class="bi bi-x-circle-fill feedback-modal__icon-glyph feedback-modal__icon-glyph--danger"></i>
                        </div>
                        <h5 class="fw-bold mb-0 feedback-modal__title" id="rent-result-modal-label">
                            <spring:message code="manage.result.rejected.title"/>
                        </h5>
                    </div>
                    <div class="px-4 pt-3 pb-2 text-center">
                        <p class="feedback-modal__body">
                            <spring:message code="manage.result.rejected.body"/>
                        </p>
                    </div>
                </c:otherwise>
            </c:choose>
            <div class="d-flex justify-content-center px-4 pb-4 pt-2">
                <button type="button" class="btn btn-custom btn-primary-custom btn-md-custom" data-bs-dismiss="modal">
                    <spring:message code="manage.confirm.understand"/>
                </button>
            </div>
        </div>
    </div>
</div>
</c:if>

<script>
(function () {
    "use strict";

    // --- Confirmation modal (pre-action) ---
    var form             = document.getElementById("respond-form");
    var acceptedInput    = document.getElementById("respond-accepted");
    var confirmModalEl   = document.getElementById("rent-response-confirm-modal");
    var confirmModalBody = document.getElementById("rent-response-confirm-modal-body");
    var confirmSubmitBtn = document.getElementById("rent-response-confirm-modal-confirm-btn");
    var modalIconBg      = document.getElementById("rent-response-confirm-modal-icon-bg");
    var modalIcon        = document.getElementById("rent-response-confirm-modal-icon");
    var bsModal          = new bootstrap.Modal(confirmModalEl);
    var i18n             = document.getElementById("manage-i18n");

    function setConfirmAction(options) {
        acceptedInput.value = options.accepted;
        confirmModalBody.textContent = options.message;
        confirmSubmitBtn.textContent = options.cta;
        confirmSubmitBtn.classList.remove("btn-primary-custom", "btn-secondary-custom", "btn-danger-custom", "btn-danger-soft-custom");
        confirmSubmitBtn.classList.add(options.confirmClass);
        modalIconBg.classList.remove("feedback-modal__icon--success", "feedback-modal__icon--danger");
        modalIconBg.classList.add(options.iconTone === "danger" ? "feedback-modal__icon--danger" : "feedback-modal__icon--success");
        modalIcon.className = options.iconClass + " feedback-modal__icon-glyph" + (options.iconTone === "danger" ? " feedback-modal__icon-glyph--danger" : "");
        bsModal.show();
    }

    var btnAceptar  = document.getElementById("btn-aceptar");
    var btnRechazar = document.getElementById("btn-rechazar");

    if (btnAceptar) {
        btnAceptar.addEventListener("click", function () {
            setConfirmAction({
                accepted:     "true",
                message:      i18n ? i18n.getAttribute("data-accept-msg") : "",
                cta:          i18n ? i18n.getAttribute("data-accept-cta") : "",
                confirmClass: "btn-primary-custom",
                iconClass:    "bi bi-check-circle-fill",
                iconTone:     "success"
            });
        });
    }

    if (btnRechazar) {
        btnRechazar.addEventListener("click", function () {
            setConfirmAction({
                accepted:     "false",
                message:      i18n ? i18n.getAttribute("data-reject-msg") : "",
                cta:          i18n ? i18n.getAttribute("data-reject-cta") : "",
                confirmClass: "btn-danger-soft-custom",
                iconClass:    "bi bi-x-circle-fill",
                iconTone:     "danger"
            });
        });
    }

    if (confirmSubmitBtn) {
        confirmSubmitBtn.addEventListener("click", function () {
            confirmSubmitBtn.disabled = true;
            var sending = i18n ? i18n.getAttribute("data-sending") : "\u2026";
            confirmSubmitBtn.innerHTML =
                '<span class="spinner-border spinner-border-sm me-2" role="status" aria-hidden="true"></span>' + sending;
            form.submit();
        });
    }

    confirmModalEl.addEventListener("hidden.bs.modal", function () {
        confirmSubmitBtn.disabled = false;
        confirmSubmitBtn.textContent = i18n ? i18n.getAttribute("data-reset") : "";
        confirmSubmitBtn.classList.remove("btn-secondary-custom", "btn-danger-custom", "btn-danger-soft-custom");
        confirmSubmitBtn.classList.add("btn-primary-custom");
    });

    // --- Copy-to-clipboard ---
    document.addEventListener("click", function (e) {
        var btn = e.target.closest(".btn-copy-email");
        if (!btn) return;
        navigator.clipboard.writeText(btn.dataset.email).then(function () {
            var icon = btn.querySelector("i");
            icon.className = "bi bi-check2";
            icon.style.color = "var(--color-success)";
            setTimeout(function () {
                icon.className = "bi bi-clipboard";
                icon.style.color = "";
            }, 1500);
        });
    });

    // --- Result modal: mostrar si fue pre-renderizado por el servidor ---
    var resultModalEl = document.getElementById("rent-result-modal");
    if (resultModalEl) {
        new bootstrap.Modal(resultModalEl).show();
    }
}());
</script>

<paw:footer></paw:footer>
</body>
</html>