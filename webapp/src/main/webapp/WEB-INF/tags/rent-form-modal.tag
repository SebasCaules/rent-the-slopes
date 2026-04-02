<%@ tag language="java" pageEncoding="UTF-8" body-content="empty" trimDirectiveWhitespaces="true" %>
<%@ taglib prefix="c"  uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fn" uri="http://java.sun.com/jsp/jstl/functions" %>

<%@ attribute name="id"          required="true"  type="java.lang.String" %>
<%@ attribute name="title"       required="false" type="java.lang.String" %>
<%@ attribute name="confirmText" required="false" type="java.lang.String" %>
<%@ attribute name="cancelText"  required="false" type="java.lang.String" %>

<%-- Derive stable, per-instance IDs from the caller-supplied id --%>
<c:set var="safeId"        value="${fn:escapeXml(id)}" />
<c:set var="labelId"       value="${safeId}-label" />
<c:set var="nombreId"      value="${safeId}-nombre" />
<c:set var="apellidoId"    value="${safeId}-apellido" />
<c:set var="emailId"       value="${safeId}-email" />
<c:set var="confirmId"     value="${safeId}-confirm" />
<c:set var="confirmLblId"  value="${safeId}-confirm-label" />

<%-- ===================== RENT FORM MODAL ===================== --%>
<div class="modal fade"
     id="${safeId}"
     tabindex="-1"
     aria-labelledby="${labelId}"
     aria-hidden="true"
     data-reservar-modal>
    <div class="modal-dialog">
        <div class="modal-content">

            <div class="modal-header">
                <h5 class="modal-title" id="${labelId}">
                    <c:out value="${empty title ? 'Reservar Producto' : title}" />
                </h5>
                <button type="button" class="btn-close" data-bs-dismiss="modal" aria-label="Cerrar"></button>
            </div>

            <div class="modal-body">
                <form method="post"
                      action="${pageContext.request.contextPath}/rent"
                      novalidate
                      data-reservar-form>
                    <div class="mb-3">
                        <label for="${nombreId}" class="form-label">Nombre</label>
                        <input
                            type="text"
                            class="form-control"
                            id="${nombreId}"
                            name="nombre"
                            maxlength="100"
                            autocomplete="given-name"
                            required>
                        <div class="invalid-feedback">Ingresá tu nombre.</div>
                    </div>
                    <div class="mb-3">
                        <label for="${apellidoId}" class="form-label">Apellido</label>
                        <input
                            type="text"
                            class="form-control"
                            id="${apellidoId}"
                            name="apellido"
                            maxlength="100"
                            autocomplete="family-name"
                            required>
                        <div class="invalid-feedback">Ingresá tu apellido.</div>
                    </div>
                    <div class="mb-3">
                        <label for="${emailId}" class="form-label">Mail</label>
                        <input
                            type="email"
                            class="form-control"
                            id="${emailId}"
                            name="email"
                            maxlength="254"
                            autocomplete="email"
                            required>
                        <div class="invalid-feedback">Ingresá un mail válido.</div>
                    </div>
                </form>
            </div>

            <div class="modal-footer">
                <button type="button"
                        class="btn btn-custom btn-outline-custom btn-md-custom"
                        data-bs-dismiss="modal">
                    <c:out value="${empty cancelText ? 'Cancelar' : cancelText}" />
                </button>
                <button type="button"
                        class="btn btn-custom btn-primary-custom btn-md-custom"
                        data-reservar-submit>
                    <c:out value="${empty confirmText ? 'Confirmar Reserva' : confirmText}" />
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
        <div class="modal-content text-center" style="border-radius:1.25rem;overflow:hidden;">

            <div class="modal-body px-4 py-5">
                <%-- Checkmark icon --%>
                <div class="mb-4 d-flex justify-content-center">
                    <div style="
                        width:72px;height:72px;border-radius:50%;
                        background:linear-gradient(135deg,#ecfeff 0%,#cffafe 100%);
                        border:2px solid #a5f3fc;
                        display:flex;align-items:center;justify-content:center;">
                        <i class="bi bi-check-circle-fill" style="font-size:2rem;color:#0891b2;"></i>
                    </div>
                </div>

                <h5 class="modal-title mb-2" id="${confirmLblId}"
                    style="font-size:1.3rem;font-weight:800;color:#0b132b;letter-spacing:-0.01em;">
                    ¡Gracias por tu reserva!
                </h5>
                <p class="mb-0" style="font-size:0.95rem;font-weight:400;line-height:1.65;color:#475569;">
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

<style>
    /* Fill animation for the submit button */
    [data-reservar-submit] {
        position: relative;
        overflow: hidden;
    }

    .btn-fill-track {
        position: absolute;
        inset: 0;
        width: 0%;
        background: rgba(255, 255, 255, 0.22);
        border-radius: inherit;
        pointer-events: none;
        animation: btn-fill-progress 2s ease-out forwards;
    }

    @keyframes btn-fill-progress {
        from { width: 0%; }
        to   { width: 100%; }
    }

    .btn-fill-label {
        position: relative;
        z-index: 1;
    }
</style>

<script>
(function () {
    "use strict";

    if (window.__reservarModalBootstrapped) {
        return;
    }
    window.__reservarModalBootstrapped = true;

    function initModal(formModal) {
        var form          = formModal.querySelector("[data-reservar-form]");
        var submitBtn     = formModal.querySelector("[data-reservar-submit]");
        var confirmModal  = document.getElementById(formModal.id + "-confirm");

        if (!form || !submitBtn) {
            return;
        }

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

            console.log("Reserva:", { nombre: nombre, apellido: apellido, email: email });

            /* --- Loading state: fill from left to right --- */
            var originalHTML = submitBtn.innerHTML;
            submitBtn.disabled = true;
            submitBtn.innerHTML =
                '<span class="btn-fill-track" aria-hidden="true"></span>' +
                '<span class="btn-fill-label">Enviando\u2026</span>';

            var params = new URLSearchParams(new FormData(form));
            fetch(form.action, { method: "POST", body: params })
                .then(function (response) {
                    if (response.ok) {
                        form.classList.remove("was-validated");
                        form.reset();

                        /* Close form modal, then open confirmation modal */
                        var bsFormModal = bootstrap.Modal.getInstance(formModal);
                        if (bsFormModal) {
                            bsFormModal.hide();
                        }
                        if (confirmModal) {
                            /* Wait for the form modal to fully close before opening the next one */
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
                    /* Restore button regardless of outcome */
                    submitBtn.disabled = false;
                    submitBtn.innerHTML = originalHTML;
                });
        });

        /* Clear validation state whenever the form modal is fully hidden */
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
