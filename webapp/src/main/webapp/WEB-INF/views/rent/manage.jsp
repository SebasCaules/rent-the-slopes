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

    <div class="mb-4">
        <spring:message code="manage.title"    var="manageTitle"/>
        <spring:message code="manage.subtitle" var="manageSubtitle"/>
        <paw:h1 text="${manageTitle}" cssClass="mb-1"/>
        <paw:p text="${manageSubtitle}" color="slate-600"/>
    </div>

    <div class="row g-4 align-items-stretch">

        <!-- LEFT: Product card -->
        <div class="col-12 col-lg-5">
            <c:if test="${not empty product and not empty cardPrice}">
                <paw:product-card
                        product="${product}"
                        price="${cardPrice}"/>
            </c:if>
        </div>

        <!-- RIGHT: Details card -->
        <div class="col-12 col-lg-7">
            <div class="bg-white rounded-4 p-4 shadow-sm h-100">

                <!-- DATOS DEL ARRENDATARIO -->
                <spring:message code="manage.renter.section"  var="renterSection"/>
                <spring:message code="manage.renter.fullName" var="fullNameLabel"/>
                <spring:message code="manage.renter.email"    var="emailLabel"/>
                <paw:h4 text="${renterSection}" cssClass="mb-3"/>
                <div class="row g-2 product-attributes-grid mb-4">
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
                <paw:h4 text="${bookingSection}" cssClass="mb-3"/>

                <%-- Fechas con línea conectora y badge de días (distribución original: col-5 / col-2 / col-5) --%>
                <div class="row g-2 align-items-center mb-3">
                    <div class="col-5">
                        <paw:product-attribute label="${fromLabel}"
                                               value="${dateFrom}"
                                               iconClass="bi-calendar"/>
                    </div>
                    <div class="col-2 d-flex align-items-center justify-content-center">
                        <div class="d-flex align-items-center w-100">
                            <div style="flex:1;height:1px;background:#e2e8f0;"></div>
                            <span class="badge bg-light text-muted rounded-pill px-2 py-1 mx-1"
                                  style="font-size:.78rem;border:1px solid #e2e8f0;white-space:nowrap;">
                                <c:out value="${totalDays}"/>d
                            </span>
                            <div style="flex:1;height:1px;background:#e2e8f0;"></div>
                        </div>
                    </div>
                    <div class="col-5">
                        <paw:product-attribute label="${toLabel}"
                                               value="${dateTo}"
                                               iconClass="bi-calendar"/>
                    </div>
                </div>

                <%-- Precio/día · días · total con desglose --%>
                <div class="row g-2 product-attributes-grid mb-4">
                    <div class="col-6">
                        <paw:product-attribute label="${perDayLabel}"
                                               value="$ ${pricePerDay}"
                                               iconClass="bi-tag"/>
                    </div>
                    <div class="col-6">
                        <paw:product-attribute label="${totalDaysLabel}"
                                               value="${totalDays}"
                                               iconClass="bi-calendar-range"/>
                    </div>
                    <div class="col-12">
                        <paw:product-attribute-total label="${totalLabel}"
                                                     pricePerDay="${pricePerDay}"
                                                     totalDays="${totalDays}"
                                                     totalPrice="${totalPrice}"
                                                     iconClass="bi-currency-dollar"/>
                    </div>
                </div>

                <hr class="product-detail__divider"/>

                <c:choose>
                    <c:when test="${rentStatus == 'APPROVED'}">
                        <div class="d-flex justify-content-center">
                            <div class="d-flex align-items-center gap-3 rounded-3 p-3" style="background:#ecfeff;border:1px solid #a5f3fc;max-width:380px;">
                                <div class="d-flex align-items-center justify-content-center flex-shrink-0"
                                     style="width:40px;height:40px;border-radius:50%;background:#cffafe;">
                                    <i class="bi bi-check-circle-fill" style="color:#0891b2;font-size:1.2rem;"></i>
                                </div>
                                <div>
                                    <p class="fw-semibold mb-1" style="color:#0e7490;font-size:.95rem;">
                                        <spring:message code="manage.status.approved.title"/>
                                    </p>
                                    <p class="mb-2" style="color:#475569;font-size:.8rem;">
                                        <spring:message code="manage.status.approved.contact"/>
                                    </p>
                                    <div class="d-flex align-items-center gap-2 rounded-3 px-3 py-2" style="background:#e0f2fe;border:1px solid #bae6fd;width:fit-content;max-width:100%;">
                                        <a href="mailto:${fn:escapeXml(renterEmail)}" style="color:#0891b2;font-weight:600;font-size:.85rem;text-decoration:none;word-break:break-all;">
                                            <c:out value="${renterEmail}"/>
                                        </a>
                                        <button type="button" class="btn-copy-email"
                                                data-email="<c:out value='${renterEmail}'/>"
                                                style="border:none;background:none;padding:0;cursor:pointer;color:#64748b;flex-shrink:0;line-height:1;"
                                                title="<spring:message code='manage.copy.email'/>">
                                            <i class="bi bi-clipboard" style="font-size:.9rem;"></i>
                                        </button>
                                    </div>
                                </div>
                            </div>
                        </div>
                    </c:when>
                    <c:when test="${rentStatus == 'REJECTED'}">
                        <div class="d-flex justify-content-center">
                            <div class="d-flex align-items-center gap-3 rounded-3 p-3" style="background:#fee2e2;border:1px solid #fca5a5;max-width:380px;">
                                <div class="d-flex align-items-center justify-content-center flex-shrink-0"
                                     style="width:40px;height:40px;border-radius:50%;background:#fecaca;">
                                    <i class="bi bi-x-circle-fill" style="color:#b91c1c;font-size:1.2rem;"></i>
                                </div>
                                <div>
                                    <p class="fw-semibold mb-1" style="color:#b91c1c;font-size:.95rem;">
                                        <spring:message code="manage.status.rejected.title"/>
                                    </p>
                                    <p class="mb-0" style="color:#475569;font-size:.8rem;">
                                        <spring:message code="manage.status.rejected.body"/>
                                    </p>
                                </div>
                            </div>
                        </div>
                    </c:when>
                    <c:otherwise>
                        <p class="text-center mb-3" style="font-size:.875rem;color:#475569;">
                            <spring:message code="manage.action.info"/>
                        </p>
                        <div class="d-flex justify-content-center gap-3 flex-wrap mb-2">
                            <spring:message code="manage.action.reject" var="rejectText"/>
                            <spring:message code="manage.action.accept" var="acceptText"/>
                            <paw:button id="btn-rechazar"
                                        text="${rejectText}"
                                        variant="danger-soft"
                                        cssClass="px-4"/>
                            <paw:button id="btn-aceptar"
                                        text="${acceptText}"
                                        cssClass="px-4"/>
                        </div>
                        <p class="text-center mb-0" style="font-size:.75rem;color:#94a3b8;">
                            <spring:message code="manage.action.irreversible"/>
                        </p>
                    </c:otherwise>
                </c:choose>

            </div>
        </div>
    </div>

</div>
</section>

<%-- Formulario de respuesta: solo rentId y accepted. El servidor lee el resto de la DB. --%>
<c:url var="respondUrl" value="/rent/respond"/>
<form id="respond-form" method="post" action="${respondUrl}">
    <input type="hidden" name="accepted" id="respond-accepted">
    <input type="hidden" name="rentId"   value="${rentId}">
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
                        <div class="d-inline-flex align-items-center justify-content-center mb-3"
                             style="width:72px;height:72px;border-radius:50%;background:#dcfce7;">
                            <i class="bi bi-check-circle-fill" style="font-size:2rem;color:#16a34a;"></i>
                        </div>
                        <h5 class="fw-bold mb-0" id="rent-result-modal-label" style="font-size:1.2rem;color:#0b132b;">
                            <spring:message code="manage.result.accepted.title"/>
                        </h5>
                    </div>
                    <div class="px-4 pt-3 pb-2 text-center">
                        <p style="color:#475569;font-size:.95rem;margin:0 0 10px;">
                            <spring:message code="manage.result.accepted.contact"/>
                        </p>
                        <div class="d-flex align-items-center gap-2 rounded-3 px-3 py-2 mx-auto" style="background:#e0f2fe;border:1px solid #bae6fd;width:fit-content;max-width:100%;">
                            <a href="mailto:${fn:escapeXml(renterEmail)}" style="color:#0891b2;font-weight:600;font-size:.9rem;text-decoration:none;word-break:break-all;">
                                <c:out value="${renterEmail}"/>
                            </a>
                            <button type="button" class="btn-copy-email"
                                    data-email="<c:out value='${renterEmail}'/>"
                                    style="border:none;background:none;padding:0;cursor:pointer;color:#64748b;flex-shrink:0;line-height:1;"
                                    title="<spring:message code='manage.copy.email'/>">
                                <i class="bi bi-clipboard" style="font-size:.9rem;"></i>
                            </button>
                        </div>
                    </div>
                </c:when>
                <c:otherwise>
                    <div class="px-4 pt-4 pb-0 text-center">
                        <div class="d-inline-flex align-items-center justify-content-center mb-3"
                             style="width:72px;height:72px;border-radius:50%;background:#fee2e2;">
                            <i class="bi bi-x-circle-fill" style="font-size:2rem;color:#dc2626;"></i>
                        </div>
                        <h5 class="fw-bold mb-0" id="rent-result-modal-label" style="font-size:1.2rem;color:#0b132b;">
                            <spring:message code="manage.result.rejected.title"/>
                        </h5>
                    </div>
                    <div class="px-4 pt-3 pb-2 text-center">
                        <p style="color:#475569;font-size:.95rem;margin:0;line-height:1.6;">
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

    function setConfirmAction(options) {
        acceptedInput.value = options.accepted;
        confirmModalBody.textContent = options.message;
        confirmSubmitBtn.textContent = options.cta;
        confirmSubmitBtn.classList.remove("btn-primary-custom", "btn-secondary-custom", "btn-danger-custom", "btn-danger-soft-custom");
        confirmSubmitBtn.classList.add(options.confirmClass);
        modalIconBg.style.background = options.iconBg;
        modalIcon.className = options.iconClass;
        modalIcon.style.color = options.iconColor;
        bsModal.show();
    }

    var btnAceptar  = document.getElementById("btn-aceptar");
    var btnRechazar = document.getElementById("btn-rechazar");

    if (btnAceptar) {
        btnAceptar.addEventListener("click", function () {
            setConfirmAction({
                accepted:     "true",
                message:      "¿Confirmás que querés aceptar la reserva? El arrendatario recibirá un email de confirmación. Luego deberás contactarte con él para coordinar la entrega.",
                cta:          "Aceptar reserva",
                confirmClass: "btn-primary-custom",
                iconClass:    "bi bi-check-circle-fill",
                iconBg:       "#dcfce7",
                iconColor:    "#16a34a"
            });
        });
    }

    if (btnRechazar) {
        btnRechazar.addEventListener("click", function () {
            setConfirmAction({
                accepted:     "false",
                message:      "¿Confirmás que querés rechazar la solicitud? El arrendatario recibirá un aviso por email y podrá buscar otras opciones.",
                cta:          "Rechazar solicitud",
                confirmClass: "btn-danger-soft-custom",
                iconClass:    "bi bi-x-circle-fill",
                iconBg:       "#fee2e2",
                iconColor:    "#dc2626"
            });
        });
    }

    if (confirmSubmitBtn) {
        confirmSubmitBtn.addEventListener("click", function () {
            confirmSubmitBtn.disabled = true;
            confirmSubmitBtn.innerHTML =
                '<span class="spinner-border spinner-border-sm me-2" role="status" aria-hidden="true"></span>Enviando…';
            form.submit();
        });
    }

    confirmModalEl.addEventListener("hidden.bs.modal", function () {
        confirmSubmitBtn.disabled = false;
        confirmSubmitBtn.textContent = "Confirmar";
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
            icon.style.color = "#16a34a";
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