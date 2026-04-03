<%@ tag language="java" pageEncoding="UTF-8" body-content="empty" trimDirectiveWhitespaces="true" %>
<%@ taglib prefix="c"  uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fn" uri="http://java.sun.com/jsp/jstl/functions" %>

<%@ attribute name="modalId"  required="true"  type="java.lang.String" %>
<%@ attribute name="dateFrom" required="false" type="java.lang.String" %>
<%@ attribute name="dateTo"   required="false" type="java.lang.String" %>

<%-- Derive stable, per-instance IDs from the caller-supplied modalId --%>
<c:set var="safeId"            value="${fn:escapeXml(modalId)}" />
<c:set var="labelId"           value="${safeId}-label" />
<c:set var="nombreId"          value="${safeId}-nombre" />
<c:set var="apellidoId"        value="${safeId}-apellido" />
<c:set var="emailId"           value="${safeId}-email" />
<c:set var="recipientEmailId"  value="${safeId}-recipient-email" />
<c:set var="dateFromDisplayId" value="${safeId}-date-from" />
<c:set var="dateToDisplayId"   value="${safeId}-date-to" />
<c:set var="dateFromInputId"   value="${safeId}-date-from-input" />
<c:set var="dateToInputId"     value="${safeId}-date-to-input" />
<c:set var="confirmId"         value="${safeId}-confirm" />
<c:set var="confirmLblId"      value="${safeId}-confirm-label" />

<%-- ===================== RENT FORM MODAL ===================== --%>
<div class="modal fade"
     id="${safeId}"
     tabindex="-1"
     aria-labelledby="${labelId}"
     aria-hidden="true"
     data-reservar-modal>
    <div class="modal-dialog modal-dialog-centered">
        <div class="modal-content border-0 shadow-lg rounded-4">

            <div class="modal-header border-0 px-4 pt-4 pb-2">
                <div>
                    <p class="text-uppercase fw-semibold mb-1"
                       style="font-size:.68rem;letter-spacing:.1em;color:#64748b;">
                        Rent The Slopes
                    </p>
                    <h5 class="modal-title fw-bold mb-0" id="${labelId}"
                        style="font-size:1.2rem;color:#0b132b;">
                        Reservar producto
                    </h5>
                </div>
                <button type="button" class="btn-close ms-auto"
                        data-bs-dismiss="modal" aria-label="Cerrar"></button>
            </div>

            <div class="modal-body px-4 pt-2 pb-3">

                <%-- Date range info block --%>
                <div class="d-flex align-items-center gap-3 rounded-3 px-3 py-2 mb-4"
                     style="background:#f0f9ff;border:1px solid #bae6fd;">
                    <i class="bi bi-calendar-range" style="font-size:1.25rem;color:#0891b2;flex-shrink:0;"></i>
                    <div class="lh-sm">
                        <div class="fw-semibold text-uppercase mb-1"
                             style="font-size:.65rem;letter-spacing:.09em;color:#64748b;">
                            Período de alquiler
                        </div>
                        <div class="fw-semibold" style="color:#0b132b;font-size:.95rem;">
                            <span id="${dateFromDisplayId}">${fn:escapeXml(dateFrom)}</span>
                            <span class="mx-1" style="color:#94a3b8;">&rarr;</span>
                            <span id="${dateToDisplayId}">${fn:escapeXml(dateTo)}</span>
                        </div>
                    </div>
                </div>

                <form method="post"
                      action="${pageContext.request.contextPath}/rent"
                      novalidate
                      data-reservar-form>

                    <%-- Hidden date fields, populated by JS before the modal opens --%>
                    <input type="hidden" name="dateFrom" id="${dateFromInputId}"
                           value="${fn:escapeXml(dateFrom)}">
                    <input type="hidden" name="dateTo"   id="${dateToInputId}"
                           value="${fn:escapeXml(dateTo)}">

                    <div class="row g-3 mb-3">
                        <div class="col-6">
                            <label for="${nombreId}"
                                   class="form-label fw-semibold"
                                   style="font-size:.83rem;">Nombre</label>
                            <input type="text"
                                   class="form-control"
                                   id="${nombreId}"
                                   name="nombre"
                                   maxlength="100"
                                   autocomplete="given-name"
                                   required>
                            <div class="invalid-feedback">Ingresá tu nombre.</div>
                        </div>
                        <div class="col-6">
                            <label for="${apellidoId}"
                                   class="form-label fw-semibold"
                                   style="font-size:.83rem;">Apellido</label>
                            <input type="text"
                                   class="form-control"
                                   id="${apellidoId}"
                                   name="apellido"
                                   maxlength="100"
                                   autocomplete="family-name"
                                   required>
                            <div class="invalid-feedback">Ingresá tu apellido.</div>
                        </div>
                    </div>

                    <div class="mb-3">
                        <label for="${emailId}"
                               class="form-label fw-semibold"
                               style="font-size:.83rem;">Tu mail de contacto</label>
                        <input type="email"
                               class="form-control"
                               id="${emailId}"
                               name="email"
                               maxlength="254"
                               autocomplete="email"
                               required>
                        <div class="invalid-feedback">Ingresá un mail válido.</div>
                    </div>

                    <%-- recipientEmail comes as a hidden field, pre-filled by JS before the modal opens --%>
                    <input type="hidden" name="recipientEmail" id="${recipientEmailId}">

                </form>
            </div>

            <div class="modal-footer border-0 px-4 pb-4 pt-2">
                <button type="button"
                        class="btn btn-custom btn-primary-custom btn-lg-custom w-100"
                        data-reservar-submit>
                    Confirmar Reserva
                </button>
            </div>

        </div>
    </div>
</div>

<%-- ===================== CONFIRMATION MODAL ===================== --%>
<div class="modal fade"
     id="${confirmId}"
     tabindex="-1"
     aria-labelledby="${confirmLblId}"
     aria-hidden="true"
     data-reservar-confirm-modal>
    <div class="modal-dialog modal-dialog-centered">
        <div class="modal-content border-0 shadow-lg rounded-4 text-center">

            <div class="modal-body px-4 py-5">
                <div class="mb-4 d-flex justify-content-center">
                    <div style="width:72px;height:72px;border-radius:50%;
                                background:linear-gradient(135deg,#ecfeff 0%,#cffafe 100%);
                                border:2px solid #a5f3fc;
                                display:flex;align-items:center;justify-content:center;">
                        <i class="bi bi-check-circle-fill" style="font-size:2rem;color:#0891b2;"></i>
                    </div>
                </div>
                <h5 class="fw-bold mb-2" id="${confirmLblId}"
                    style="font-size:1.3rem;color:#0b132b;letter-spacing:-0.01em;">
                    ¡Gracias por tu reserva!
                </h5>
                <p class="mb-0" style="font-size:.95rem;line-height:1.65;color:#475569;">
                    Tu solicitud fue enviada con éxito.<br>
                    El vendedor recibirá tus datos y se pondrá<br>en contacto a la brevedad.
                </p>
            </div>

            <div class="modal-footer justify-content-center border-0 pb-4 pt-0">
                <button type="button"
                        class="btn btn-custom btn-primary-custom btn-md-custom"
                        data-bs-dismiss="modal">
                    Perfecto
                </button>
            </div>

        </div>
    </div>
</div>

<script>
(function () {
    "use strict";

    if (window.__reservarModalBootstrapped) {
        return;
    }
    window.__reservarModalBootstrapped = true;

    function initModal(formModal) {
        var form         = formModal.querySelector("[data-reservar-form]");
        var submitBtn    = formModal.querySelector("[data-reservar-submit]");
        var confirmModal = document.getElementById(formModal.id + "-confirm");

        if (!form || !submitBtn) return;

        submitBtn.addEventListener("click", function () {
            form.classList.add("was-validated");

            var nombreInput   = form.querySelector("[name='nombre']");
            var apellidoInput = form.querySelector("[name='apellido']");
            var emailInput    = form.querySelector("[name='email']");

            var nombre   = nombreInput.value.trim();
            var apellido = apellidoInput.value.trim();
            var email    = emailInput.value.trim();

            if (!nombre || !apellido || !email || !emailInput.validity.valid) {
                return;
            }

            var originalHTML = submitBtn.innerHTML;
            submitBtn.disabled = true;
            submitBtn.innerHTML =
                '<span class="spinner-border spinner-border-sm me-2" role="status" aria-hidden="true"></span>' +
                'Enviando\u2026';

            var params = new URLSearchParams(new FormData(form));
            fetch(form.action, { method: "POST", body: params })
                .then(function (response) {
                    if (response.ok) {
                        form.classList.remove("was-validated");
                        form.reset();

                        var bsFormModal = bootstrap.Modal.getInstance(formModal);
                        if (bsFormModal) bsFormModal.hide();

                        if (confirmModal) {
                            formModal.addEventListener("hidden.bs.modal", function openConfirm() {
                                formModal.removeEventListener("hidden.bs.modal", openConfirm);
                                new bootstrap.Modal(confirmModal).show();
                            });
                        }
                    } else {
                        console.error("Error al enviar la reserva. Status:", response.status);
                    }
                })
                .catch(function (err) {
                    console.error("Error de red al enviar la reserva:", err);
                })
                .finally(function () {
                    submitBtn.disabled = false;
                    submitBtn.innerHTML = originalHTML;
                });
        });

        formModal.addEventListener("hidden.bs.modal", function () {
            form.classList.remove("was-validated");
            form.reset();
        });
    }

    function initAll() {
        document.querySelectorAll("[data-reservar-modal]").forEach(function (modal) {
            if (!modal.dataset.reservarReady) {
                modal.dataset.reservarReady = "true";
                initModal(modal);
            }
        });
    }

    if (document.readyState === "loading") {
        document.addEventListener("DOMContentLoaded", initAll);
    } else {
        initAll();
    }
}());
</script>
