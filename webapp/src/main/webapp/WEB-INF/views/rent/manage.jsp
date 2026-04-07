<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fn" uri="http://java.sun.com/jsp/jstl/functions" %>
<%@ taglib prefix="paw" tagdir="/WEB-INF/tags" %>
<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<!DOCTYPE html>
<html lang="es">
<head>
    <%@ include file="/WEB-INF/views/layout/head.jsp" %>
    <title>Gestionar solicitud — Rent The Slopes</title>
</head>
<body class="page-bg">
<script src="https://cdn.jsdelivr.net/npm/bootstrap@5.3.8/dist/js/bootstrap.bundle.min.js"></script>

<paw:navbar />

<div class="page-shell py-5">

    <div class="mb-5">
        <paw:h1 text="Gestionar solicitud" cssClass="mb-1"/>
        <paw:p text="Revisá los datos del interesado y decidí si aceptás o rechazás la reserva." color="slate-600"/>
    </div>

    <div class="row g-4 align-items-stretch">

        <!-- LEFT: Product card -->
        <div class="col-12 col-lg-5">
            <c:if test="${not empty product}">
                <paw:product-card
                        id="${fn:escapeXml(productId)}"
                        title="${fn:escapeXml(product.title)}"
                        price="${fn:escapeXml(pricePerDay)}"
                        location="${fn:escapeXml(product.location.displayName)}"
                        condition="${fn:escapeXml(product.condition)}"
                        category="${fn:escapeXml(product.category)}"
                        brand="${fn:escapeXml(product.brand)}"
                        size="${fn:escapeXml(product.size)}"
                        gender="${fn:escapeXml(product.gender)}"
                        images="${product.images}"
                        cssClass="h-100 product-card--arrows-visible"
                        noLightbox="${true}"
                        href="${pageContext.request.contextPath}/products/${fn:escapeXml(productId)}"/>
            </c:if>
        </div>

        <!-- RIGHT: Details card -->
        <div class="col-12 col-lg-7">
            <div class="bg-white rounded-4 p-4 shadow-sm h-100">

                <!-- DATOS DEL ARRENDATARIO -->
                <p class="text-uppercase fw-semibold mb-3"
                   style="font-size:.68rem;letter-spacing:.1em;color:#64748b;">
                    Datos del arrendatario
                </p>
                <div class="row g-3 mb-4">
                    <div class="col-12 col-sm-6">
                        <div class="rounded-3 p-3 h-100" style="background:#f0f7ff;">
                            <div class="d-flex align-items-center gap-2 mb-1">
                                <i class="bi bi-person" style="color:#0891b2;font-size:1rem;"></i>
                                <span style="font-size:.68rem;font-weight:700;text-transform:uppercase;letter-spacing:.09em;color:#64748b;">Nombre completo</span>
                            </div>
                            <div class="fw-bold" style="color:#0b132b;">
                                ${fn:escapeXml(renterName)} ${fn:escapeXml(renterSurname)}
                            </div>
                        </div>
                    </div>
                    <div class="col-12 col-sm-6">
                        <div class="rounded-3 p-3 h-100" style="background:#f0f7ff;">
                            <div class="d-flex align-items-center gap-2 mb-1">
                                <i class="bi bi-envelope" style="color:#0891b2;font-size:1rem;"></i>
                                <span style="font-size:.68rem;font-weight:700;text-transform:uppercase;letter-spacing:.09em;color:#64748b;">Email</span>
                            </div>
                            <a href="mailto:${fn:escapeXml(renterEmail)}"
                               class="fw-bold text-break"
                               style="color:#0891b2;text-decoration:none;">
                                ${fn:escapeXml(renterEmail)}
                            </a>
                        </div>
                    </div>
                </div>

                <!-- DETALLES DE LA RESERVA -->
                <p class="text-uppercase fw-semibold mb-3"
                   style="font-size:.68rem;letter-spacing:.1em;color:#64748b;">
                    Detalles de la reserva
                </p>

                <div class="row g-2 align-items-center mb-3">
                    <div class="col-5">
                        <div class="rounded-3 p-3 text-center" style="background:#f0f7ff;">
                            <div class="d-flex align-items-center justify-content-center gap-1 mb-1">
                                <i class="bi bi-calendar" style="color:#0891b2;font-size:.9rem;"></i>
                                <span style="font-size:.68rem;font-weight:700;text-transform:uppercase;letter-spacing:.09em;color:#64748b;">Desde</span>
                            </div>
                            <div class="fw-bold" style="color:#0b132b;font-size:.95rem;">
                                ${fn:escapeXml(dateFrom)}
                            </div>
                        </div>
                    </div>
                    <div class="col-2 d-flex align-items-center justify-content-center">
                        <div class="d-flex align-items-center w-100">
                            <div style="flex:1;height:1px;background:#e2e8f0;"></div>
                            <span class="badge bg-light text-muted rounded-pill px-2 py-1 mx-1"
                                  style="font-size:.78rem;border:1px solid #e2e8f0;white-space:nowrap;">
                                ${totalDays}d
                            </span>
                            <div style="flex:1;height:1px;background:#e2e8f0;"></div>
                        </div>
                    </div>
                    <div class="col-5">
                        <div class="rounded-3 p-3 text-center" style="background:#f0f7ff;">
                            <div class="d-flex align-items-center justify-content-center gap-1 mb-1">
                                <i class="bi bi-calendar" style="color:#0891b2;font-size:.9rem;"></i>
                                <span style="font-size:.68rem;font-weight:700;text-transform:uppercase;letter-spacing:.09em;color:#64748b;">Hasta</span>
                            </div>
                            <div class="fw-bold" style="color:#0b132b;font-size:.95rem;">
                                ${fn:escapeXml(dateTo)}
                            </div>
                        </div>
                    </div>
                </div>

                <div class="rounded-3 p-3 mb-4" style="background:#f0f7ff;">
                    <div class="d-flex justify-content-between align-items-center mb-2">
                        <span style="font-size:.875rem;color:#475569;">Precio por día</span>
                        <span style="font-size:.875rem;font-weight:600;color:#0b132b;">$${fn:escapeXml(pricePerDay)}</span>
                    </div>
                    <div class="d-flex justify-content-between align-items-center mb-2">
                        <span style="font-size:.875rem;color:#475569;">Total días</span>
                        <span style="font-size:.875rem;font-weight:600;color:#0b132b;">&times; ${totalDays}</span>
                    </div>
                    <hr style="border-color:#e2e8f0;margin:.5rem 0;">
                    <div class="d-flex justify-content-between align-items-center">
                        <span class="fw-bold d-flex align-items-center gap-1" style="font-size:.95rem;color:#0b132b;">
                            <i class="bi bi-currency-dollar"></i>Total
                        </span>
                        <span class="fw-bold" style="font-size:1.15rem;color:#0891b2;">
                            $${fn:escapeXml(totalPrice)}
                        </span>
                    </div>
                </div>

                <c:choose>
                    <c:when test="${rentStatus == 'APPROVED'}">
                        <div class="d-flex justify-content-center">
                            <div class="d-flex align-items-center gap-3 rounded-3 p-3" style="background:#ecfeff;border:1px solid #a5f3fc;max-width:380px;">
                                <div class="d-flex align-items-center justify-content-center flex-shrink-0"
                                     style="width:40px;height:40px;border-radius:50%;background:#cffafe;">
                                    <i class="bi bi-check-circle-fill" style="color:#0891b2;font-size:1.2rem;"></i>
                                </div>
                                <div>
                                    <p class="fw-semibold mb-1" style="color:#0e7490;font-size:.95rem;">Aceptaste esta reserva</p>
                                    <p class="mb-2" style="color:#475569;font-size:.8rem;">El arrendatario fue notificado. Contactate para coordinar la entrega:</p>
                                    <div class="d-flex align-items-center gap-2 rounded-3 px-3 py-2" style="background:#e0f2fe;border:1px solid #bae6fd;width:fit-content;max-width:100%;">
                                        <a href="mailto:${fn:escapeXml(renterEmail)}" style="color:#0891b2;font-weight:600;font-size:.85rem;text-decoration:none;word-break:break-all;">${fn:escapeXml(renterEmail)}</a>
                                        <button type="button" class="btn-copy-email" data-email="${fn:escapeXml(renterEmail)}" style="border:none;background:none;padding:0;cursor:pointer;color:#64748b;flex-shrink:0;line-height:1;" title="Copiar email">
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
                                    <p class="fw-semibold mb-1" style="color:#b91c1c;font-size:.95rem;">Rechazaste esta reserva</p>
                                    <p class="mb-0" style="color:#475569;font-size:.8rem;">El arrendatario fue notificado por email y puede buscar otras opciones en la plataforma.</p>
                                </div>
                            </div>
                        </div>
                    </c:when>
                    <c:otherwise>
                        <p class="text-center mb-3" style="font-size:.875rem;color:#475569;">
                            Si aceptás, coordiná la entrega con el arrendatario por email. Si rechazás, se le avisará automáticamente.
                        </p>
                        <div class="d-flex justify-content-center gap-3 flex-wrap mb-2">
                            <paw:button id="btn-rechazar"
                                        text="Rechazar"
                                        variant="danger-soft"
                                        cssClass="px-4"/>
                            <paw:button id="btn-aceptar"
                                        text="Aceptar reserva"
                                        cssClass="px-4"/>
                        </div>
                        <p class="text-center mb-0" style="font-size:.75rem;color:#94a3b8;">
                            Esta acción no puede deshacerse.
                        </p>
                    </c:otherwise>
                </c:choose>

            </div>
        </div>
    </div>
</div>

<form id="respond-form" method="post"
      action="${pageContext.request.contextPath}/rent/respond">
    <input type="hidden" name="accepted"      id="respond-accepted">
    <input type="hidden" name="rentId"        value="${rentId}">
    <input type="hidden" name="renterName"    value="${fn:escapeXml(renterName)}">
    <input type="hidden" name="renterSurname" value="${fn:escapeXml(renterSurname)}">
    <input type="hidden" name="renterEmail"   value="${fn:escapeXml(renterEmail)}">
    <input type="hidden" name="productTitle"  value="${fn:escapeXml(product.title)}">
    <input type="hidden" name="productId"     value="${fn:escapeXml(productId)}">
    <input type="hidden" name="dateFrom"      value="${fn:escapeXml(dateFrom)}">
    <input type="hidden" name="dateTo"        value="${fn:escapeXml(dateTo)}">
    <input type="hidden" name="pricePerDay"   value="${fn:escapeXml(pricePerDay)}">
    <input type="hidden" name="totalDays"     value="${totalDays}">
</form>

<paw:confirm-modal modalId="rent-response-confirm-modal"
                   title="¿Confirmar respuesta?"
                   confirmText="Confirmar"
                   cancelText="Cancelar"/>

<!-- Result modal (shown after accept/reject redirect) -->
<div class="modal fade" id="rent-result-modal" tabindex="-1" aria-labelledby="rent-result-modal-label" aria-hidden="true" data-bs-backdrop="static" data-bs-keyboard="false">
    <div class="modal-dialog modal-dialog-centered">
        <div class="modal-content border-0 shadow-lg rounded-4 position-relative">
            <div class="px-4 pt-4 pb-0 text-center">
                <div class="d-inline-flex align-items-center justify-content-center mb-3"
                     id="rent-result-modal-icon-bg"
                     style="width:72px;height:72px;border-radius:50%;">
                    <i id="rent-result-modal-icon" style="font-size:2rem;"></i>
                </div>
                <h5 class="fw-bold mb-0" id="rent-result-modal-label" style="font-size:1.2rem;color:#0b132b;"></h5>
            </div>
            <div class="px-4 pt-3 pb-2 text-center">
                <div id="rent-result-modal-body" style="color:#475569;font-size:.95rem;margin:0;line-height:1.6;"></div>
            </div>
            <div class="d-flex justify-content-center px-4 pb-4 pt-2">
                <button type="button" class="btn btn-custom btn-primary-custom btn-md-custom" data-bs-dismiss="modal">Entendido</button>
            </div>
        </div>
    </div>
</div>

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

    var btnAceptar = document.getElementById("btn-aceptar");
    var btnRechazar = document.getElementById("btn-rechazar");

    if (btnAceptar) {
        btnAceptar.addEventListener("click", function () {
            setConfirmAction({
                accepted: "true",
                message: "¿Confirmás que querés aceptar la reserva? El arrendatario recibirá un email de confirmación. Luego deberás contactarte con él para coordinar la entrega.",
                cta: "Aceptar reserva",
                confirmClass: "btn-primary-custom",
                iconClass: "bi bi-check-circle-fill",
                iconBg: "#dcfce7",
                iconColor: "#16a34a"
            });
        });
    }

    if (btnRechazar) {
        btnRechazar.addEventListener("click", function () {
            setConfirmAction({
                accepted: "false",
                message: "¿Confirmás que querés rechazar la solicitud? El arrendatario recibirá un aviso por email y podrá buscar otras opciones.",
                cta: "Rechazar solicitud",
                confirmClass: "btn-danger-soft-custom",
                iconClass: "bi bi-x-circle-fill",
                iconBg: "#fee2e2",
                iconColor: "#dc2626"
            });
        });
    }

    if (confirmSubmitBtn) {
        confirmSubmitBtn.addEventListener("click", function () {
            confirmSubmitBtn.disabled = true;
            confirmSubmitBtn.innerHTML =
                '<span class="spinner-border spinner-border-sm me-2" role="status" aria-hidden="true"></span>Enviando\u2026';
            form.submit();
        });
    }

    confirmModalEl.addEventListener("hidden.bs.modal", function () {
        confirmSubmitBtn.disabled = false;
        confirmSubmitBtn.textContent = "Confirmar";
        confirmSubmitBtn.classList.remove("btn-secondary-custom", "btn-danger-custom", "btn-danger-soft-custom");
        confirmSubmitBtn.classList.add("btn-primary-custom");
    });

    // --- Copy-to-clipboard helper ---
    function copyEmail(btn, email) {
        navigator.clipboard.writeText(email).then(function () {
            var icon = btn.querySelector("i");
            icon.className = "bi bi-check2";
            icon.style.color = "#16a34a";
            setTimeout(function () {
                icon.className = "bi bi-clipboard";
                icon.style.color = "";
            }, 1500);
        });
    }

    document.addEventListener("click", function (e) {
        var btn = e.target.closest(".btn-copy-email");
        if (btn) copyEmail(btn, btn.dataset.email);
    });

    // --- Result modal (post-action) ---
    var responded = "${fn:escapeXml(param.responded)}";
    if (responded === "accepted" || responded === "rejected") {
        var resultModalEl    = document.getElementById("rent-result-modal");
        var resultTitle      = document.getElementById("rent-result-modal-label");
        var resultBody       = document.getElementById("rent-result-modal-body");
        var resultIconBg     = document.getElementById("rent-result-modal-icon-bg");
        var resultIcon       = document.getElementById("rent-result-modal-icon");
        var renterName       = "${fn:escapeXml(renterName)}";
        var renterEmail      = "${fn:escapeXml(renterEmail)}";

        if (responded === "accepted") {
            resultTitle.textContent       = "\u00a1Reserva aceptada!";
            resultBody.innerHTML          =
                "<p style=\"margin:0 0 10px;\">El arrendatario <strong>" + renterName + "</strong> fue notificado. Contactate para coordinar la entrega:</p>"
                + "<div class=\"d-flex align-items-center gap-2 rounded-3 px-3 py-2 mx-auto\" style=\"background:#e0f2fe;border:1px solid #bae6fd;width:fit-content;max-width:100%;\">"
                +   "<a href=\"mailto:" + renterEmail + "\" style=\"color:#0891b2;font-weight:600;font-size:.9rem;text-decoration:none;word-break:break-all;\">" + renterEmail + "</a>"
                +   "<button type=\"button\" class=\"btn-copy-email\" data-email=\"" + renterEmail + "\" style=\"border:none;background:none;padding:0;cursor:pointer;color:#64748b;flex-shrink:0;line-height:1;\" title=\"Copiar email\">"
                +     "<i class=\"bi bi-clipboard\" style=\"font-size:.9rem;\"></i>"
                +   "</button>"
                + "</div>";
            resultIconBg.style.background = "#dcfce7";
            resultIcon.className          = "bi bi-check-circle-fill";
            resultIcon.style.color        = "#16a34a";
        } else {
            resultTitle.textContent       = "Solicitud rechazada";
            resultBody.innerHTML          = "<p style=\"margin:0;\">Rechazaste la solicitud de <strong>" + renterName + "</strong>. El arrendatario fue notificado por email y puede buscar otras opciones en la plataforma.</p>";
            resultIconBg.style.background = "#fee2e2";
            resultIcon.className          = "bi bi-x-circle-fill";
            resultIcon.style.color        = "#dc2626";
        }

        new bootstrap.Modal(resultModalEl).show();
    }
}());
</script>

</body>
</html>
