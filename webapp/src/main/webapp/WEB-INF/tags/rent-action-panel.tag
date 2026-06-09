<%@ tag language="java" pageEncoding="UTF-8" body-content="empty" trimDirectiveWhitespaces="true" %>
<%@ taglib prefix="c"      uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fn"     uri="http://java.sun.com/jsp/jstl/functions" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>
<%@ taglib prefix="form"   uri="http://www.springframework.org/tags/form" %>
<%@ taglib prefix="paw"    tagdir="/WEB-INF/tags" %>

<%@ attribute name="rentId"         required="true"  type="java.lang.Long" %>
<%@ attribute name="isProvider"     required="true"  type="java.lang.Boolean" %>
<%@ attribute name="rentStatus"     required="true"  type="java.lang.String" %>
<%@ attribute name="paymentImageId" required="false" type="java.lang.Long" %>
<%@ attribute name="paymentMethod"  required="false" type="java.lang.String" %>
<%-- Snapshot of the methods offered when the rent was created (CASH / BANK_TRANSFER / BOTH). Drives the
     renter's payment choice in APPROVED: BOTH → choose; a single method → straight to it. --%>
<%@ attribute name="rentPaymentPreference" required="false" type="java.lang.String" %>
<%@ attribute name="renterEmail"    required="true"  type="java.lang.String" %>
<%@ attribute name="responded"      required="false" type="java.lang.String" %>
<%@ attribute name="providerCbu"    required="false" type="java.lang.String" %>
<%@ attribute name="providerEmail"  required="false" type="java.lang.String" %>
<%@ attribute name="selectedPickupSpot" required="false" type="ar.edu.itba.paw.models.PickupSpot" %>
<%@ attribute name="canReview"           required="false" type="java.lang.Boolean" %>
<%@ attribute name="returnDueDate"       required="false" type="java.lang.String" %>
<%@ attribute name="canInitiateReturn"   required="false" type="java.lang.Boolean" %>

<%-- ======================================================================
     ACTION AREA: depends on isProvider + rentStatus
     ====================================================================== --%>
<c:choose>

    <%-- ==================== PROVIDER VIEW ==================== --%>
    <c:when test="${isProvider}">
        <c:choose>

            <%-- PENDING: approve or reject. The CBU invariant (can't publish bank transfer / can't remove
                 CBU while needed) guarantees a CBU exists whenever the rent offers bank transfer, so the
                 old "no CBU" gate is gone — cash-only bookings are always acceptable. --%>
            <c:when test="${rentStatus == 'PENDING'}">
                <p class="text-center mb-3 manage-action__info">
                    <spring:message code="manage.action.info"/>
                </p>
                <div class="d-flex justify-content-center gap-3 mb-2">
                    <spring:message code="manage.action.reject"          var="rejectText"/>
                    <spring:message code="manage.action.accept"          var="acceptText"/>
                    <spring:message code="manage.confirm.accept.message" var="confirmAcceptMsg"/>
                    <spring:message code="manage.confirm.reject.message" var="confirmRejectMsg"/>
                    <spring:message code="manage.btn.accept"             var="ctaAccept"/>
                    <spring:message code="manage.btn.reject"             var="ctaReject"/>
                    <spring:message code="manage.sending"                var="manageSending"/>
                    <spring:message code="manage.confirm.reset"          var="manageConfirmReset"/>
                    <span id="manage-i18n" class="visually-hidden"
                          data-accept-msg="${fn:escapeXml(confirmAcceptMsg)}"
                          data-reject-msg="${fn:escapeXml(confirmRejectMsg)}"
                          data-accept-cta="${fn:escapeXml(ctaAccept)}"
                          data-reject-cta="${fn:escapeXml(ctaReject)}"
                          data-sending="${fn:escapeXml(manageSending)}"
                          data-reset="${fn:escapeXml(manageConfirmReset)}"></span>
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
            </c:when>

            <%-- APPROVED: waiting for renter to pay + cancel option --%>
            <c:when test="${rentStatus == 'APPROVED'}">
                <div class="mb-2">
                    <div class="status-card status-card--approved">
                        <div class="status-card__icon">
                            <i class="bi bi-hourglass-split"></i>
                        </div>
                        <div>
                            <p class="status-card__title">
                                <spring:message code="manage.provider.status.approved.title"/>
                            </p>
                            <p class="status-card__body mb-0">
                                <c:choose>
                                    <%-- Cash-only snapshot → renter coordinates the payment externally. --%>
                                    <c:when test="${rentPaymentPreference == 'CASH'}">
                                        <spring:message code="manage.provider.status.approved.body.noCbu"/>
                                    </c:when>
                                    <c:otherwise>
                                        <spring:message code="manage.provider.status.approved.body"/>
                                    </c:otherwise>
                                </c:choose>
                            </p>
                        </div>
                    </div>
                </div>
                <div class="d-flex justify-content-center mt-3">
                    <spring:message code="manage.action.cancel"          var="cancelText"/>
                    <spring:message code="manage.confirm.cancel.message" var="confirmCancelMsg"/>
                    <spring:message code="manage.confirm.cancel.cta"     var="ctaCancel"/>
                    <span id="manage-cancel-i18n" class="visually-hidden"
                          data-msg="${fn:escapeXml(confirmCancelMsg)}"
                          data-cta="${fn:escapeXml(ctaCancel)}"></span>
                    <paw:button id="btn-cancel"
                                text="${cancelText}"
                                variant="danger-soft"
                                cssClass="px-4"/>
                </div>
            </c:when>

            <%-- REJECTED: terminal --%>
            <c:when test="${rentStatus == 'REJECTED'}">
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
            </c:when>

            <%-- PAYMENT_PENDING: show proof image (UPLOAD) or CASH notice + accept/cancel payment --%>
            <c:when test="${rentStatus == 'PAYMENT_PENDING'}">
                <p class="text-center fw-semibold mb-2">
                    <spring:message code="manage.provider.status.payment_pending.title"/>
                </p>
                <p class="text-center mb-3 manage-action__info">
                    <c:choose>
                        <c:when test="${paymentMethod == 'CASH'}">
                            <spring:message code="manage.provider.status.payment_pending.body.cash"/>
                        </c:when>
                        <c:otherwise>
                            <spring:message code="manage.provider.status.payment_pending.body"/>
                        </c:otherwise>
                    </c:choose>
                </p>
                <c:if test="${paymentMethod == 'CASH'}">
                    <div class="status-card status-card--approved mb-3">
                        <div class="status-card__icon">
                            <i class="bi bi-cash-coin"></i>
                        </div>
                        <div>
                            <p class="status-card__title">
                                <spring:message code="manage.provider.status.payment_pending.cash.title"/>
                            </p>
                            <p class="status-card__body mb-0">
                                <spring:message code="manage.provider.status.payment_pending.cash.body"/>
                            </p>
                        </div>
                    </div>
                </c:if>
                <c:if test="${not empty paymentImageId}">
                    <div class="d-flex flex-column align-items-center mb-3 w-100 payment-proof-frame"
                         data-payment-proof-frame="true">
                        <spring:message code="manage.provider.proof.label"        var="proofLabel"/>
                        <spring:message code="manage.provider.proof.openInNewTab" var="proofOpenNewTab"/>
                        <c:url value="/images/${paymentImageId}" var="proofUrl"/>
                        <%-- Visor inline. Render imagen primero (caso típico); si falla la carga
                             (el archivo es PDF), rent-manage.js inyecta un <embed> recién creado en
                             el contenedor data-payment-proof-pdf. La inyección dinámica evita el bug
                             de Chrome donde un <object>/<embed> renderizado dentro de un display:none
                             nunca inicializa el visor de PDF nativo y termina mostrando el fallback. --%>
                        <img src="${proofUrl}"
                             alt="${fn:escapeXml(proofLabel)}"
                             class="img-fluid rounded-3 border payment-image-preview"
                             data-payment-proof-img="true"
                             onclick="openPaymentLightbox(this.src)"/>
                        <spring:message code="manage.provider.proof.pdf.zoomIn"  var="proofZoomIn"/>
                        <spring:message code="manage.provider.proof.pdf.zoomOut" var="proofZoomOut"/>
                        <div class="payment-proof-pdf-embed rounded-3 border is-hidden"
                             data-payment-proof-pdf="true"
                             data-proof-url="${fn:escapeXml(proofUrl)}"
                             data-proof-label="${fn:escapeXml(proofLabel)}">
                            <div class="payment-proof-pdf-embed__bar">
                                <div class="payment-proof-pdf-embed__zoom">
                                    <button type="button"
                                            class="payment-proof-pdf-embed__zoom-btn"
                                            data-zoom-dir="out"
                                            aria-label="${fn:escapeXml(proofZoomOut)}"
                                            title="${fn:escapeXml(proofZoomOut)}">
                                        <i class="bi bi-dash-lg" aria-hidden="true"></i>
                                    </button>
                                    <button type="button"
                                            class="payment-proof-pdf-embed__zoom-btn"
                                            data-zoom-dir="in"
                                            aria-label="${fn:escapeXml(proofZoomIn)}"
                                            title="${fn:escapeXml(proofZoomIn)}">
                                        <i class="bi bi-plus-lg" aria-hidden="true"></i>
                                    </button>
                                </div>
                                <a href="${proofUrl}" target="_blank" rel="noopener noreferrer"
                                   class="payment-proof-pdf-embed__open-tab"
                                   title="${fn:escapeXml(proofOpenNewTab)}">
                                    <i class="bi bi-box-arrow-up-right" aria-hidden="true"></i>
                                    <span><c:out value="${proofOpenNewTab}"/></span>
                                </a>
                            </div>
                        </div>
                    </div>
                </c:if>
                <div class="d-flex justify-content-center gap-3">
                    <spring:message code="manage.action.cancelPayment"          var="cancelPaymentText"/>
                    <spring:message code="manage.action.acceptPayment"          var="acceptPaymentText"/>
                    <spring:message code="manage.confirm.cancelPayment.message" var="confirmCancelPaymentMsg"/>
                    <spring:message code="manage.confirm.cancelPayment.cta"     var="ctaCancelPayment"/>
                    <spring:message code="manage.confirm.acceptPayment.message" var="confirmAcceptPaymentMsg"/>
                    <spring:message code="manage.confirm.acceptPayment.cta"     var="ctaAcceptPayment"/>
                    <span id="manage-payment-i18n" class="visually-hidden"
                          data-cancel-msg="${fn:escapeXml(confirmCancelPaymentMsg)}"
                          data-cancel-cta="${fn:escapeXml(ctaCancelPayment)}"
                          data-accept-msg="${fn:escapeXml(confirmAcceptPaymentMsg)}"
                          data-accept-cta="${fn:escapeXml(ctaAcceptPayment)}"></span>
                    <paw:button id="btn-cancel-payment"
                                text="${cancelPaymentText}"
                                variant="danger-soft"
                                cssClass="px-4"/>
                    <paw:button id="btn-accept-payment"
                                text="${acceptPaymentText}"
                                variant="primary"
                                cssClass="px-4"/>
                </div>
            </c:when>

            <%-- PAYMENT_ACCEPTED: reserva en curso, provider espera el producto de vuelta --%>
            <c:when test="${rentStatus == 'PAYMENT_ACCEPTED'}">
                <div class="status-card status-card--approved">
                    <div class="status-card__icon"><i class="bi bi-check-circle-fill"></i></div>
                    <div>
                        <p class="status-card__title"><spring:message code="manage.provider.status.payment_accepted.title"/></p>
                        <p class="status-card__body mb-0"><spring:message code="manage.provider.status.payment_accepted.body"/></p>
                    </div>
                </div>
            </c:when>

            <%-- RETURN_PENDING: provider confirma recepción del producto --%>
            <c:when test="${rentStatus == 'RETURN_PENDING'}">
                <p class="text-center fw-semibold mb-2">
                    <spring:message code="manage.provider.status.return_pending.title"/>
                </p>
                <p class="text-center mb-3 manage-action__info">
                    <spring:message code="manage.provider.status.return_pending.body"/>
                </p>
                <spring:message code="manage.action.confirmReturn"          var="confirmReturnText"/>
                <spring:message code="manage.confirm.confirmReturn.message" var="confirmReturnMsg"/>
                <spring:message code="manage.confirm.confirmReturn.cta"     var="ctaConfirmReturn"/>
                <span id="manage-confirm-return-i18n" class="visually-hidden"
                      data-msg="${fn:escapeXml(confirmReturnMsg)}" data-cta="${fn:escapeXml(ctaConfirmReturn)}"></span>
                <div class="d-flex justify-content-center gap-3">
                    <paw:button id="btn-confirm-return"
                                text="${confirmReturnText}"
                                variant="primary"
                                cssClass="px-4"/>
                </div>
            </c:when>

            <%-- All other terminal states --%>
            <c:otherwise>
                <c:choose>
                        <c:when test="${rentStatus == 'PAYMENT_ACCEPTED'}">
                            <%-- Legacy fallback — should not be reached with updated flow --%>
                            <div class="status-card status-card--approved">
                                <div class="status-card__icon"><i class="bi bi-check-circle-fill"></i></div>
                                <div>
                                    <p class="status-card__title"><spring:message code="manage.status.payment_accepted.title"/></p>
                                    <p class="status-card__body mb-0"><spring:message code="manage.status.payment_accepted.body"/></p>
                                </div>
                            </div>
                        </c:when>
                        <c:when test="${rentStatus == 'PAYMENT_ACCEPTANCE_EXPIRED'}">
                            <div class="status-card status-card--rejected">
                                <div class="status-card__icon"><i class="bi bi-clock-history"></i></div>
                                <div>
                                    <p class="status-card__title"><spring:message code="manage.status.payment_acceptance_expired.provider.title"/></p>
                                    <p class="status-card__body mb-0"><spring:message code="manage.status.payment_acceptance_expired.provider.body"/></p>
                                </div>
                            </div>
                        </c:when>
                        <c:when test="${rentStatus == 'EXPIRED' or rentStatus == 'PAYMENT_EXPIRED'}">
                            <div class="status-card status-card--rejected">
                                <div class="status-card__icon"><i class="bi bi-clock-history"></i></div>
                                <div>
                                    <p class="status-card__title"><spring:message code="manage.status.expired.title"/></p>
                                    <p class="status-card__body mb-0"><spring:message code="manage.status.expired.body"/></p>
                                </div>
                            </div>
                        </c:when>
                        <c:otherwise>
                            <div class="status-card status-card--rejected">
                                <div class="status-card__icon"><i class="bi bi-x-circle-fill"></i></div>
                                <div>
                                    <p class="status-card__title"><spring:message code="manage.status.cancelled.title"/></p>
                                    <p class="status-card__body mb-0"><spring:message code="manage.status.cancelled.body"/></p>
                                </div>
                            </div>
                        </c:otherwise>
                </c:choose>
            </c:otherwise>

        </c:choose>
    </c:when>

    <%-- ==================== RENTER VIEW ==================== --%>
    <c:otherwise>
        <c:choose>

            <%-- PENDING: under review --%>
            <c:when test="${rentStatus == 'PENDING'}">
                <div class="status-card status-card--approved">
                    <div class="status-card__icon">
                        <i class="bi bi-hourglass-split"></i>
                    </div>
                    <div>
                        <p class="status-card__title">
                            <spring:message code="manage.renter.status.pending.title"/>
                        </p>
                        <p class="status-card__body mb-0">
                            <spring:message code="manage.renter.status.pending.body"/>
                        </p>
                    </div>
                </div>
            </c:when>

            <%-- APPROVED: the renter pays. Methods come from the rent SNAPSHOT (what was offered at booking):
                 BOTH → choose cash or bank transfer; a single method goes straight to it. Transfer maps to
                 the proof-upload flow (PaymentMethod.UPLOAD); cash to "mark as paid" (PaymentMethod.CASH). --%>
            <c:when test="${rentStatus == 'APPROVED'}">
                <c:set var="ppCash"     value="${rentPaymentPreference == 'CASH' or rentPaymentPreference == 'BOTH'}"/>
                <c:set var="ppTransfer" value="${rentPaymentPreference == 'BANK_TRANSFER' or rentPaymentPreference == 'BOTH'}"/>
                <c:set var="ppBoth"     value="${ppCash and ppTransfer}"/>

                <p class="text-center fw-semibold mb-1">
                    <spring:message code="manage.renter.status.approved.title"/>
                </p>

                <%-- Shared cancel wiring (declared once; the button is rendered once at the bottom). --%>
                <spring:message code="manage.action.cancel"          var="cancelText"/>
                <spring:message code="manage.confirm.cancel.message" var="confirmCancelMsg"/>
                <spring:message code="manage.confirm.cancel.cta"     var="ctaCancel"/>
                <span id="manage-cancel-i18n" class="visually-hidden"
                      data-msg="${fn:escapeXml(confirmCancelMsg)}"
                      data-cta="${fn:escapeXml(ctaCancel)}"></span>

                <%-- BOTH: let the renter choose the method. --%>
                <c:if test="${ppBoth}">
                    <p class="text-center mb-2 manage-action__info">
                        <spring:message code="manage.payment.choose.title"/>
                    </p>
                    <div class="d-flex justify-content-center gap-4 mb-3" data-payment-method-chooser>
                        <div class="form-check">
                            <input class="form-check-input" type="radio" name="paymentMethodChoice"
                                   id="pm-choice-transfer" value="transfer" checked
                                   data-payment-choice="transfer"/>
                            <label class="form-check-label" for="pm-choice-transfer">
                                <spring:message code="manage.payment.choose.bankTransfer"/>
                            </label>
                        </div>
                        <div class="form-check">
                            <input class="form-check-input" type="radio" name="paymentMethodChoice"
                                   id="pm-choice-cash" value="cash" data-payment-choice="cash"/>
                            <label class="form-check-label" for="pm-choice-cash">
                                <spring:message code="manage.payment.choose.cash"/>
                            </label>
                        </div>
                    </div>
                </c:if>

                <%-- ===== TRANSFER sub-block (bank transfer + proof upload) ===== --%>
                <c:if test="${ppTransfer}">
                    <div data-payment-block="transfer">
                        <p class="text-center mb-3 manage-action__info">
                            <spring:message code="manage.renter.status.approved.body"/>
                        </p>
                        <c:if test="${not empty providerCbu}">
                            <div class="d-flex flex-column align-items-center mb-3">
                                <spring:message code="manage.payment.cbu.label" var="cbuLabel"/>
                                <p class="text-muted small mb-1"><c:out value="${cbuLabel}"/></p>
                                <div class="renter-email-chip">
                                    <span class="renter-email-chip__link renter-email-chip__link--sm">
                                        <c:out value="${providerCbu}"/>
                                    </span>
                                    <button type="button" class="btn-copy-email renter-email-chip__copy"
                                            data-email="<c:out value='${providerCbu}'/>"
                                            title="<spring:message code='manage.copy.cbu'/>">
                                        <i class="bi bi-clipboard"></i>
                                    </button>
                                </div>
                            </div>
                        </c:if>
                        <c:url var="initiatePaymentUrl" value="/rents/${rentId}/initiate-payment"/>
                        <form:form modelAttribute="initiatePaymentForm"
                                   action="${initiatePaymentUrl}"
                                   method="post"
                                   enctype="multipart/form-data">
                            <%-- Snapshot offered bank transfer → upload flow (PaymentMethod.UPLOAD is the form default). --%>
                            <spring:message code="manage.payment.proof.label" var="proofLabel"/>
                            <spring:message code="manage.payment.proof.cta"   var="proofCta"/>
                            <spring:message code="manage.payment.proof.hint"  var="proofHint"/>
                            <paw:image-upload
                                id="payment-proof-upload"
                                path="paymentProof"
                                title="${proofLabel}"
                                ctaText="${proofCta}"
                                hintText="${proofHint}"
                                accept="image/png,image/jpeg,application/pdf"
                                ctaNewLine="true"
                                multiple="false"/>
                            <spring:message code="validation.paymentProof.size" var="proofSizeErrorMsg"/>
                            <p id="payment-proof-size-error" class="text-danger small mt-1 is-hidden"><c:out value="${proofSizeErrorMsg}"/></p>
                            <spring:message code="manage.payment.proof.preview.alt" var="previewAlt"/>
                            <spring:message code="manage.image.remove.aria"         var="removeImageAria"/>
                            <div id="payment-proof-preview-wrap" class="payment-proof-preview-wrap is-hidden">
                                <img id="payment-proof-preview-img"
                                     class="payment-proof-preview-img"
                                     src=""
                                     alt="${fn:escapeXml(previewAlt)}"/>
                                <div id="payment-proof-preview-pdf"
                                     class="payment-proof-pdf-placeholder is-hidden">
                                    <i class="bi bi-file-earmark-pdf-fill" aria-hidden="true"></i>
                                    <span id="payment-proof-pdf-name" class="payment-proof-pdf-name"></span>
                                </div>
                                <button type="button"
                                        id="payment-proof-preview-del"
                                        class="payment-proof-preview-del"
                                        aria-label="${fn:escapeXml(removeImageAria)}">
                                    <i class="bi bi-x-lg" aria-hidden="true"></i>
                                </button>
                            </div>
                            <spring:message code="manage.action.initiatePayment" var="initiatePaymentText"/>
                            <div class="d-flex justify-content-center mt-3">
                                <%-- Rendered enabled so the form still submits with JS off (the
                                     server-side @ValidPaymentProof then rejects an empty/forged file).
                                     JS disables it on load and re-enables only once a file is chosen. --%>
                                <paw:button id="btn-initiate-payment"
                                            type="submit"
                                            text="${initiatePaymentText}"
                                            variant="primary"
                                            cssClass="px-4"/>
                            </div>
                        </form:form>
                    </div>
                </c:if>

                <%-- ===== CASH sub-block (coordinate externally, declare as paid) ===== --%>
                <c:if test="${ppCash}">
                    <div data-payment-block="cash"${ppBoth ? ' class=\"is-hidden\"' : ''}>
                        <p class="text-center mb-3 manage-action__info">
                            <spring:message code="manage.renter.status.approved.body.cash"/>
                        </p>
                        <div class="d-flex flex-column align-items-center mb-3">
                            <p class="text-muted small mb-1"><spring:message code="manage.payment.no_cbu.contact"/></p>
                            <div class="renter-email-chip">
                                <a href="mailto:${fn:escapeXml(providerEmail)}" class="renter-email-chip__link renter-email-chip__link--sm">
                                    <c:out value="${providerEmail}"/>
                                </a>
                                <button type="button" class="btn-copy-email renter-email-chip__copy"
                                        data-email="<c:out value='${providerEmail}'/>"
                                        title="<spring:message code='manage.copy.email'/>">
                                    <i class="bi bi-clipboard"></i>
                                </button>
                            </div>
                        </div>
                        <c:url var="initiatePaymentCashUrl" value="/rents/${rentId}/initiate-payment"/>
                        <spring:message code="manage.action.markPaidExternal"          var="markPaidText"/>
                        <spring:message code="manage.confirm.markPaidExternal.message" var="markPaidConfirmMsg"/>
                        <spring:message code="manage.confirm.markPaidExternal.cta"     var="markPaidConfirmCta"/>
                        <span id="manage-mark-paid-i18n" class="visually-hidden"
                              data-msg="${fn:escapeXml(markPaidConfirmMsg)}"
                              data-cta="${fn:escapeXml(markPaidConfirmCta)}"></span>
                        <form id="mark-paid-external-form" method="post" action="${initiatePaymentCashUrl}">
                            <input type="hidden" name="paymentMethod" value="CASH"/>
                        </form>
                        <div class="d-flex justify-content-center mt-3">
                            <paw:button id="btn-mark-paid-external"
                                        text="${markPaidText}"
                                        variant="primary"
                                        cssClass="px-4"/>
                        </div>
                    </div>
                </c:if>

                <%-- Shared cancel (rendered once for all method variants). --%>
                <div class="d-flex justify-content-center mt-3">
                    <paw:button id="btn-cancel"
                                text="${cancelText}"
                                variant="danger-soft"
                                cssClass="px-4"/>
                </div>
            </c:when>

            <%-- REJECTED: request rejected --%>
            <c:when test="${rentStatus == 'REJECTED'}">
                <div class="status-card status-card--rejected">
                    <div class="status-card__icon">
                        <i class="bi bi-x-circle-fill"></i>
                    </div>
                    <div>
                        <p class="status-card__title">
                            <spring:message code="manage.status.rejected.renter.title"/>
                        </p>
                        <p class="status-card__body mb-0">
                            <spring:message code="manage.status.rejected.renter.body"/>
                        </p>
                    </div>
                </div>
            </c:when>

            <%-- PAYMENT_PENDING: waiting for provider confirmation (no cancel: renter already sent proof) --%>
            <c:when test="${rentStatus == 'PAYMENT_PENDING'}">
                <div class="status-card status-card--approved mb-2">
                    <div class="status-card__icon">
                        <i class="bi bi-hourglass-split"></i>
                    </div>
                    <div>
                        <p class="status-card__title">
                            <spring:message code="manage.renter.status.payment_pending.title"/>
                        </p>
                        <p class="status-card__body mb-0">
                            <spring:message code="manage.renter.status.payment_pending.body"/>
                        </p>
                    </div>
                </div>
            </c:when>

            <%-- PAYMENT_ACCEPTED: renter tiene el producto, muestra fecha de devolución --%>
            <c:when test="${rentStatus == 'PAYMENT_ACCEPTED'}">
                <p class="text-center fw-semibold mb-1">
                    <spring:message code="manage.renter.status.payment_accepted.title"/>
                </p>
                <c:choose>
                    <c:when test="${canInitiateReturn eq true}">
                        <p class="text-center mb-3 manage-action__info">
                            <spring:message code="manage.renter.status.payment_accepted.body.ready"/>
                        </p>
                    </c:when>
                    <c:otherwise>
                        <p class="text-center mb-3 manage-action__info">
                            <spring:message code="manage.renter.status.payment_accepted.body.waiting" arguments="${returnDueDate}"/>
                        </p>
                    </c:otherwise>
                </c:choose>
                <spring:message code="manage.action.initiateReturn"          var="initiateReturnText"/>
                <spring:message code="manage.confirm.initiateReturn.message" var="confirmInitiateReturnMsg"/>
                <spring:message code="manage.confirm.initiateReturn.cta"     var="ctaInitiateReturn"/>
                <span id="manage-initiate-return-i18n" class="visually-hidden"
                      data-msg="${fn:escapeXml(confirmInitiateReturnMsg)}" data-cta="${fn:escapeXml(ctaInitiateReturn)}"></span>
                <div class="d-flex justify-content-center gap-3 mt-3">
                    <c:choose>
                        <c:when test="${canInitiateReturn eq true}">
                            <paw:button id="btn-initiate-return"
                                        text="${initiateReturnText}"
                                        variant="primary"
                                        cssClass="px-4"/>
                        </c:when>
                        <c:otherwise>
                            <paw:button id="btn-initiate-return"
                                        text="${initiateReturnText}"
                                        variant="primary"
                                        cssClass="px-4"
                                        disabled="true"/>
                        </c:otherwise>
                    </c:choose>
                </div>
            </c:when>

            <%-- RETURN_PENDING: renter espera confirmación del provider --%>
            <c:when test="${rentStatus == 'RETURN_PENDING'}">
                <div class="status-card status-card--approved">
                    <div class="status-card__icon"><i class="bi bi-hourglass-split"></i></div>
                    <div>
                        <p class="status-card__title"><spring:message code="manage.renter.status.return_pending.title"/></p>
                        <p class="status-card__body mb-0"><spring:message code="manage.renter.status.return_pending.body"/></p>
                    </div>
                </div>
            </c:when>

            <%-- Terminal states --%>
            <c:otherwise>
                <div class="w-100">
                    <c:choose>
                        <c:when test="${rentStatus == 'PAYMENT_ACCEPTED'}">
                            <%-- Legacy fallback — should not be reached with updated flow --%>
                            <div class="d-flex flex-column align-items-center gap-3 w-100">
                                <div class="status-card status-card--approved">
                                    <div class="status-card__icon"><i class="bi bi-check-circle-fill"></i></div>
                                    <div>
                                        <p class="status-card__title"><spring:message code="manage.status.payment_accepted.title"/></p>
                                        <p class="status-card__body mb-0"><spring:message code="manage.status.payment_accepted.body"/></p>
                                    </div>
                                </div>
                                <c:if test="${not empty selectedPickupSpot}">
                                    <spring:message code="manage.selectedPickupSpot.label" var="spotLabel"/>
                                    <div class="product-pickup-spots w-100">
                                        <span class="product-pickup-spots__label"><c:out value="${spotLabel}"/></span>
                                        <ul class="product-pickup-spots__list">
                                            <li class="product-attribute product-pickup-spot">
                                                <span class="product-attribute__icon" aria-hidden="true">
                                                    <i class="bi bi-geo-alt-fill"></i>
                                                </span>
                                                <span class="product-attribute__text">
                                                    <span class="product-attribute__value"><c:out value="${selectedPickupSpot.description}"/></span>
                                                    <c:if test="${not empty selectedPickupSpot.availabilityFrom}">
                                                        <span class="product-attribute__label product-pickup-spot__schedule">
                                                            <i class="bi bi-clock" aria-hidden="true"></i>
                                                            <spring:message code="product.pickupSpots.schedule">
                                                                <spring:argument value="${selectedPickupSpot.availabilityFrom}"/>
                                                                <spring:argument value="${selectedPickupSpot.availabilityTo}"/>
                                                            </spring:message>
                                                        </span>
                                                    </c:if>
                                                </span>
                                            </li>
                                        </ul>
                                    </div>
                                </c:if>
                                <c:if test="${empty selectedPickupSpot}">
                                    <div class="status-card status-card--approved status-card--stack w-100">
                                        <div class="status-card__icon"><i class="bi bi-envelope-fill"></i></div>
                                        <p class="status-card__title mb-0">
                                            <spring:message code="manage.status.payment_accepted.no_delivery.contact"/>
                                        </p>
                                        <div class="d-flex justify-content-center mt-2">
                                            <div class="renter-email-chip">
                                                <a href="mailto:${fn:escapeXml(providerEmail)}" class="renter-email-chip__link renter-email-chip__link--sm">
                                                    <c:out value="${providerEmail}"/>
                                                </a>
                                                <button type="button" class="btn-copy-email renter-email-chip__copy"
                                                        data-email="<c:out value='${providerEmail}'/>"
                                                        title="<spring:message code='manage.copy.email'/>">
                                                    <i class="bi bi-clipboard"></i>
                                                </button>
                                            </div>
                                        </div>
                                    </div>
                                </c:if>
                                <c:if test="${canReview}">
                                    <c:url var="reviewUrl" value="/rents/${rentId}/review"/>
                                    <spring:message code="manage.review.cta" var="reviewCta"/>
                                    <paw:button text="${reviewCta}" variant="primary" href="${reviewUrl}" cssClass="mt-2"/>
                                </c:if>
                            </div>
                        </c:when>
                        <c:when test="${rentStatus == 'PAYMENT_ACCEPTANCE_EXPIRED'}">
                            <div class="status-card status-card--rejected">
                                <div class="status-card__icon"><i class="bi bi-clock-history"></i></div>
                                <div>
                                    <p class="status-card__title"><spring:message code="manage.status.payment_acceptance_expired.renter.title"/></p>
                                    <p class="status-card__body mb-0"><spring:message code="manage.status.payment_acceptance_expired.renter.body"/></p>
                                </div>
                            </div>
                        </c:when>
                        <c:when test="${rentStatus == 'EXPIRED' or rentStatus == 'PAYMENT_EXPIRED'}">
                            <div class="status-card status-card--rejected">
                                <div class="status-card__icon"><i class="bi bi-clock-history"></i></div>
                                <div>
                                    <p class="status-card__title"><spring:message code="manage.status.expired.title"/></p>
                                    <p class="status-card__body mb-0"><spring:message code="manage.status.expired.body"/></p>
                                </div>
                            </div>
                        </c:when>
                        <c:otherwise>
                            <div class="status-card status-card--rejected">
                                <div class="status-card__icon"><i class="bi bi-x-circle-fill"></i></div>
                                <div>
                                    <p class="status-card__title"><spring:message code="manage.status.cancelled.title"/></p>
                                    <p class="status-card__body mb-0"><spring:message code="manage.status.cancelled.body"/></p>
                                </div>
                            </div>
                        </c:otherwise>
                    </c:choose>
                </div>
            </c:otherwise>

        </c:choose>
    </c:otherwise>
</c:choose>

<%-- Hidden forms for confirmation-modal-triggered actions --%>
<c:url var="initiateReturnUrl" value="/rents/${rentId}/initiate-return"/>
<c:url var="confirmReturnUrl"  value="/rents/${rentId}/confirm-return"/>
<form id="initiate-return-form" method="post" action="${initiateReturnUrl}"></form>
<form id="confirm-return-form"  method="post" action="${confirmReturnUrl}"></form>

<c:url var="respondUrl"       value="/rents/${rentId}/respond"/>
<c:url var="cancelUrl"        value="/rents/${rentId}/cancel"/>
<c:url var="cancelPaymentUrl" value="/rents/${rentId}/cancel-payment"/>
<c:url var="acceptPaymentUrl" value="/rents/${rentId}/accept-payment"/>

<form id="respond-form" method="post" action="${respondUrl}">
    <input type="hidden" name="accepted" id="respond-accepted">
</form>
<form id="cancel-form" method="post" action="${cancelUrl}">
</form>
<form id="cancel-payment-form" method="post" action="${cancelPaymentUrl}">
</form>
<form id="accept-payment-form" method="post" action="${acceptPaymentUrl}">
</form>

<%-- Modals --%>
<spring:message code="manage.confirm.title"  var="confirmTitle"/>
<spring:message code="manage.confirm.btn"    var="confirmBtn"/>
<spring:message code="manage.confirm.cancel" var="confirmCancel"/>

<paw:confirm-modal modalId="rent-initiate-return-confirm-modal"
                   cancelText="${confirmCancel}"/>

<paw:confirm-modal modalId="rent-confirm-return-confirm-modal"
                   cancelText="${confirmCancel}"/>

<paw:confirm-modal modalId="rent-response-confirm-modal"
                   title="${confirmTitle}"
                   confirmText="${confirmBtn}"
                   cancelText="${confirmCancel}"/>

<paw:confirm-modal modalId="rent-cancel-confirm-modal"
                   cancelText="${confirmCancel}"/>

<paw:confirm-modal modalId="rent-accept-payment-confirm-modal"
                   cancelText="${confirmCancel}"/>

<paw:confirm-modal modalId="rent-cancel-payment-confirm-modal"
                   cancelText="${confirmCancel}"/>

<paw:confirm-modal modalId="rent-mark-paid-external-confirm-modal"
                   cancelText="${confirmCancel}"/>

<%-- Result modal after approve/reject --%>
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
                        <p class="feedback-modal__body feedback-modal__body--gap">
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

    function wireConfirmModal(modalId, triggerId, formId, getMsg, getCta, iconClass, iconTone) {
        var modalEl   = document.getElementById(modalId);
        if (!modalEl) return;
        var trigger   = document.getElementById(triggerId);
        if (!trigger) return;
        var form      = document.getElementById(formId);
        var bodyEl    = document.getElementById(modalId + "-body");
        var submitBtn = document.getElementById(modalId + "-confirm-btn");
        var iconBgEl  = document.getElementById(modalId + "-icon-bg");
        var iconEl    = document.getElementById(modalId + "-icon");
        var bsModal   = new bootstrap.Modal(modalEl);

        trigger.addEventListener("click", function () {
            if (bodyEl)    bodyEl.textContent = getMsg();
            if (submitBtn) submitBtn.textContent = getCta();
            if (iconBgEl) {
                iconBgEl.classList.remove("feedback-modal__icon--success", "feedback-modal__icon--danger");
                iconBgEl.classList.add(iconTone === "danger" ? "feedback-modal__icon--danger" : "feedback-modal__icon--success");
            }
            if (iconEl) {
                iconEl.className = iconClass + " feedback-modal__icon-glyph" + (iconTone === "danger" ? " feedback-modal__icon-glyph--danger" : "");
            }
            bsModal.show();
        });

        if (submitBtn && form) {
            submitBtn.addEventListener("click", function () {
                submitBtn.disabled = true;
                form.submit();
            });
        }
    }

    // --- Approve / Reject (PENDING, provider) ---
    var respondForm    = document.getElementById("respond-form");
    var acceptedInput  = document.getElementById("respond-accepted");
    var confirmModalEl = document.getElementById("rent-response-confirm-modal");
    if (confirmModalEl && respondForm) {
        var confirmBody    = document.getElementById("rent-response-confirm-modal-body");
        var confirmSubmit  = document.getElementById("rent-response-confirm-modal-confirm-btn");
        var confirmIconBg  = document.getElementById("rent-response-confirm-modal-icon-bg");
        var confirmIcon    = document.getElementById("rent-response-confirm-modal-icon");
        var bsConfirm      = new bootstrap.Modal(confirmModalEl);
        var i18n           = document.getElementById("manage-i18n");

        function setRespondAction(options) {
            acceptedInput.value = options.accepted;
            if (confirmBody)   confirmBody.textContent = options.message;
            if (confirmSubmit) {
                confirmSubmit.textContent = options.cta;
                confirmSubmit.classList.remove("btn-primary-custom", "btn-secondary-custom", "btn-danger-custom", "btn-danger-soft-custom");
                confirmSubmit.classList.add(options.confirmClass);
            }
            if (confirmIconBg) {
                confirmIconBg.classList.remove("feedback-modal__icon--success", "feedback-modal__icon--danger");
                confirmIconBg.classList.add(options.iconTone === "danger" ? "feedback-modal__icon--danger" : "feedback-modal__icon--success");
            }
            if (confirmIcon) {
                confirmIcon.className = options.iconClass + " feedback-modal__icon-glyph" + (options.iconTone === "danger" ? " feedback-modal__icon-glyph--danger" : "");
            }
            bsConfirm.show();
        }

        var btnAceptar  = document.getElementById("btn-aceptar");
        var btnRechazar = document.getElementById("btn-rechazar");

        if (btnAceptar) {
            btnAceptar.addEventListener("click", function () {
                setRespondAction({ accepted: "true",  message: i18n ? i18n.getAttribute("data-accept-msg") : "", cta: i18n ? i18n.getAttribute("data-accept-cta") : "", confirmClass: "btn-primary-custom",    iconClass: "bi bi-check-circle-fill", iconTone: "success" });
            });
        }
        if (btnRechazar) {
            btnRechazar.addEventListener("click", function () {
                setRespondAction({ accepted: "false", message: i18n ? i18n.getAttribute("data-reject-msg") : "", cta: i18n ? i18n.getAttribute("data-reject-cta") : "", confirmClass: "btn-danger-soft-custom", iconClass: "bi bi-x-circle-fill",     iconTone: "danger"  });
            });
        }
        if (confirmSubmit) {
            confirmSubmit.addEventListener("click", function () {
                confirmSubmit.disabled = true;
                confirmSubmit.innerHTML = '<span class="spinner-border spinner-border-sm me-2" role="status" aria-hidden="true"></span>' + (i18n ? i18n.getAttribute("data-sending") : "");
                respondForm.submit();
            });
        }
        confirmModalEl.addEventListener("hidden.bs.modal", function () {
            if (confirmSubmit) {
                confirmSubmit.disabled = false;
                confirmSubmit.textContent = i18n ? i18n.getAttribute("data-reset") : "";
                confirmSubmit.classList.remove("btn-secondary-custom", "btn-danger-custom", "btn-danger-soft-custom");
                confirmSubmit.classList.add("btn-primary-custom");
            }
        });
    }

    // --- Cancel booking ---
    (function () {
        var i18n = document.getElementById("manage-cancel-i18n");
        if (!i18n) return;
        wireConfirmModal("rent-cancel-confirm-modal", "btn-cancel", "cancel-form",
            function() { return i18n.getAttribute("data-msg"); },
            function() { return i18n.getAttribute("data-cta"); },
            "bi bi-exclamation-circle-fill", "danger");
    }());

    // --- Accept/cancel payment (provider, PAYMENT_PENDING) ---
    (function () {
        var i18n = document.getElementById("manage-payment-i18n");
        if (!i18n) return;
        wireConfirmModal("rent-accept-payment-confirm-modal", "btn-accept-payment", "accept-payment-form",
            function() { return i18n.getAttribute("data-accept-msg"); },
            function() { return i18n.getAttribute("data-accept-cta"); },
            "bi bi-check-circle-fill", "success");
        wireConfirmModal("rent-cancel-payment-confirm-modal", "btn-cancel-payment", "cancel-payment-form",
            function() { return i18n.getAttribute("data-cancel-msg"); },
            function() { return i18n.getAttribute("data-cancel-cta"); },
            "bi bi-x-circle-fill", "danger");
    }());

    // --- Cancel payment (renter, PAYMENT_PENDING) ---
    (function () {
        var i18n = document.getElementById("manage-cancel-payment-i18n");
        if (!i18n) return;
        wireConfirmModal("rent-cancel-payment-confirm-modal", "btn-cancel-payment", "cancel-payment-form",
            function() { return i18n.getAttribute("data-msg"); },
            function() { return i18n.getAttribute("data-cta"); },
            "bi bi-x-circle-fill", "danger");
    }());

    // --- Initiate return (renter, PAYMENT_ACCEPTED) ---
    (function () {
        var i18n = document.getElementById("manage-initiate-return-i18n");
        if (!i18n) return;
        wireConfirmModal("rent-initiate-return-confirm-modal", "btn-initiate-return", "initiate-return-form",
            function() { return i18n.getAttribute("data-msg"); },
            function() { return i18n.getAttribute("data-cta"); },
            "bi bi-box-seam", "success");
    }());

    // --- Confirm return (provider, RETURN_PENDING) ---
    (function () {
        var i18n = document.getElementById("manage-confirm-return-i18n");
        if (!i18n) return;
        wireConfirmModal("rent-confirm-return-confirm-modal", "btn-confirm-return", "confirm-return-form",
            function() { return i18n.getAttribute("data-msg"); },
            function() { return i18n.getAttribute("data-cta"); },
            "bi bi-box-seam-fill", "success");
    }());

    // --- Mark as paid externally (renter, APPROVED, no-CBU escape hatch — #10) ---
    (function () {
        var i18n = document.getElementById("manage-mark-paid-i18n");
        if (!i18n) return;
        wireConfirmModal("rent-mark-paid-external-confirm-modal", "btn-mark-paid-external",
            "mark-paid-external-form",
            function() { return i18n.getAttribute("data-msg"); },
            function() { return i18n.getAttribute("data-cta"); },
            "bi bi-check-circle-fill", "success");
    }());

    // --- Payment-method chooser (renter, APPROVED, snapshot=BOTH): toggle transfer vs cash blocks ---
    (function () {
        var chooser = document.querySelector("[data-payment-method-chooser]");
        if (!chooser) return;
        var transferBlock = document.querySelector("[data-payment-block=\"transfer\"]");
        var cashBlock     = document.querySelector("[data-payment-block=\"cash\"]");
        function apply(choice) {
            if (transferBlock) { transferBlock.classList.toggle("is-hidden", choice !== "transfer"); }
            if (cashBlock)     { cashBlock.classList.toggle("is-hidden", choice !== "cash"); }
        }
        chooser.querySelectorAll("input[type=\"radio\"][data-payment-choice]").forEach(function (radio) {
            radio.addEventListener("change", function () {
                if (radio.checked) { apply(radio.getAttribute("data-payment-choice")); }
            });
        });
    }());

    // --- Payment proof upload: file name + image preview ---
    (function () {
        var proofInput  = document.getElementById("payment-proof-upload");
        if (!proofInput) return;
        var noImagesMsg = '<spring:message code="imageUpload.none" javaScriptEscape="true"/>';
        var previewWrap = document.getElementById("payment-proof-preview-wrap");
        var previewImg  = document.getElementById("payment-proof-preview-img");
        var previewPdf  = document.getElementById("payment-proof-preview-pdf");
        var delBtn      = document.getElementById("payment-proof-preview-del");
        var submitBtn   = document.getElementById("btn-initiate-payment");
        var currentUrl  = null;

        // Convenience UX: keep submit disabled until a file is chosen.
        // The server-side @ValidPaymentProof is the real gate.
        if (submitBtn) { submitBtn.disabled = true; }

        function clearPreview() {
            if (currentUrl) { URL.revokeObjectURL(currentUrl); currentUrl = null; }
            proofInput.value = "";
            if (submitBtn)   { submitBtn.disabled = true; }
            if (previewImg)  { previewImg.src = ""; previewImg.classList.remove("is-hidden"); }
            if (previewPdf)  { previewPdf.classList.add("is-hidden"); }
            if (previewWrap) { previewWrap.classList.add("is-hidden"); }
            var root    = proofInput.closest("[data-upload-root=\"true\"]");
            var summary = root ? root.querySelector("[data-upload-summary=\"true\"]") : null;
            if (summary) { summary.textContent = noImagesMsg; }
        }

        proofInput.addEventListener("change", function () {
            var root      = proofInput.closest("[data-upload-root=\"true\"]");
            var summary   = root ? root.querySelector("[data-upload-summary=\"true\"]") : null;
            var sizeError = document.getElementById("payment-proof-size-error");

            if (currentUrl) { URL.revokeObjectURL(currentUrl); currentUrl = null; }

            if (proofInput.files && proofInput.files.length > 0) {
                var file = proofInput.files[0];
                if (file.size > 10 * 1024 * 1024) {
                    if (sizeError) { sizeError.classList.remove("is-hidden"); }
                    clearPreview();
                    return;
                }
                if (sizeError) { sizeError.classList.add("is-hidden"); }
                if (submitBtn) { submitBtn.disabled = false; }
                if (summary)   { summary.textContent = file.name; }
                if (file.type === "application/pdf") {
                    if (previewImg) { previewImg.src = ""; previewImg.classList.add("is-hidden"); }
                    if (previewPdf) {
                        var nameEl = document.getElementById("payment-proof-pdf-name");
                        if (nameEl) { nameEl.textContent = file.name; }
                        previewPdf.classList.remove("is-hidden");
                    }
                } else {
                    currentUrl = URL.createObjectURL(file);
                    if (previewPdf) { previewPdf.classList.add("is-hidden"); }
                    if (previewImg) { previewImg.src = currentUrl; previewImg.classList.remove("is-hidden"); }
                }
                if (previewWrap) { previewWrap.classList.remove("is-hidden"); }
            } else {
                if (sizeError)   { sizeError.classList.add("is-hidden"); }
                if (submitBtn)   { submitBtn.disabled = true; }
                if (summary)     { summary.textContent = noImagesMsg; }
                if (previewImg)  { previewImg.src = ""; previewImg.classList.remove("is-hidden"); }
                if (previewPdf)  { previewPdf.classList.add("is-hidden"); }
                if (previewWrap) { previewWrap.classList.add("is-hidden"); }
            }
        });

        if (delBtn) { delBtn.addEventListener("click", clearPreview); }
    }());

    // --- Copy-to-clipboard (HTTP-safe via the shared window.pawCopyToClipboard) ---
    document.addEventListener("click", function (e) {
        var btn = e.target.closest(".btn-copy-email");
        if (!btn) return;
        var text = btn.dataset.email || btn.dataset.value || "";
        var icon = btn.querySelector("i");
        var originalClass = icon ? icon.className : "bi bi-clipboard";
        window.pawCopyToClipboard(text, function () {
            if (!icon) return;
            icon.className = "bi bi-check2";
            icon.style.color = "var(--color-success)";
            setTimeout(function () { icon.className = originalClass; icon.style.color = ""; }, 1500);
        });
    });

    // --- Result modal ---
    // Note: the img-error → swap-to-PDF-viewer logic lives in rent-manage.js
    // (page-level) so it also fires for the step 3 snapshot in terminal states
    // where this action panel tag isn't rendered.
    var resultModalEl = document.getElementById("rent-result-modal");
    if (resultModalEl) { new bootstrap.Modal(resultModalEl).show(); }

    // --- Payment proof lightbox ---
    window.openPaymentLightbox = function(src) {
        var overlay = document.getElementById("payment-proof-lightbox");
        var img     = document.getElementById("payment-proof-lightbox-img");
        if (!overlay || !img) return;
        img.src = src;
        overlay.classList.add("lightbox-overlay--visible");
        document.body.style.overflow = "hidden";
    };
    window.closePaymentLightbox = function() {
        var overlay = document.getElementById("payment-proof-lightbox");
        if (!overlay) return;
        overlay.classList.remove("lightbox-overlay--visible");
        document.body.style.overflow = "";
    };
    document.addEventListener("keydown", function(e) {
        if (e.key === "Escape") { window.closePaymentLightbox(); }
    });
}());
</script>

