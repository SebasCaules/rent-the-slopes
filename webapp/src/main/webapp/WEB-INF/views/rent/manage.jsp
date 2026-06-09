<%@ taglib prefix="c"      uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fn"     uri="http://java.sun.com/jsp/jstl/functions" %>
<%@ taglib prefix="fmt"    uri="http://java.sun.com/jsp/jstl/fmt" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>
<%@ taglib prefix="form"   uri="http://www.springframework.org/tags/form" %>
<%@ taglib prefix="paw"    tagdir="/WEB-INF/tags" %>
<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<!DOCTYPE html>
<html lang="${pageContext.response.locale}">
<head>
    <%@ include file="/WEB-INF/views/layout/head.jsp" %>
    <%-- dashboard.css owns the .rent-progress stepper styles (shared with the rents dashboard);
         without it the vertical step "tree" renders as an unstyled list. --%>
    <c:url var="dashboardCssUrl" value="/css/dashboard.css" />
    <link rel="stylesheet" href="${dashboardCssUrl}" />
    <c:url var="reviewsCssUrl" value="/css/reviews.css" />
    <link rel="stylesheet" href="${reviewsCssUrl}" />
    <%-- publish.css owns the upload-dropzone styles (.publish-upload*, .publish-field*)
         used by the shared <paw:image-upload> tag and the .payment-proof-preview-*
         classes for the picked-file preview. The renter's "upload payment proof"
         form (APPROVED step) renders both. Without this link the dropzone falls back
         to the raw browser <input type=file> chrome and the preview/delete button lose
         their layout — the "upload state looks broken" symptom. Same fix shape as the
         carousel.css link below. --%>
    <c:url var="publishCssUrl" value="/css/publish.css" />
    <link rel="stylesheet" href="${publishCssUrl}" />
    <%-- carousel.css owns the .lightbox-overlay / .lightbox__* styles used by the
         payment-proof lightbox at the bottom of this page. Without it the overlay
         loses its base rule (display:none + position:fixed) and its empty <img>
         renders inline as a "ghost" placeholder above the footer — visible for
         both renter and provider whenever a payment proof exists. --%>
    <c:url var="carouselCssUrl" value="/css/carousel.css" />
    <link rel="stylesheet" href="${carouselCssUrl}" />
    <c:choose>
        <c:when test="${view.historical}">
            <spring:message code="manage.title.final" var="pageTitle"/>
        </c:when>
        <c:otherwise>
            <spring:message code="manage.title" var="pageTitle"/>
        </c:otherwise>
    </c:choose>
    <title><c:out value="${pageTitle}"/> — Rent The Slopes</title>
</head>
<body class="page-bg">

<paw:navbar />

<section class="section-secondary rent-manage">

<c:if test="${not empty reviewSent}">
    <spring:message code="reviews.form.sent.title" var="reviewSentTitle"/>
    <span class="d-none rts-flash" data-type="success"><c:out value="${reviewSentTitle}"/></span>
</c:if>
<c:if test="${not empty param.replySent}">
    <spring:message code="manage.review.reply.sent.title" var="replySentTitle"/>
    <span class="d-none rts-flash" data-type="success"><c:out value="${replySentTitle}"/></span>
</c:if>

<%-- Progress bar: the service computes each node's lifecycle state (ProgressNodeState enum:
     DONE/ACTIVE/FUTURE/ERROR) and each connector's done flag. The view owns the enum -> CSS-class
     mapping below, so no presentation token lives in the service. The rest of this page consumes
     the resulting pStepN string ('done'/'active'/'future'/'error') and pConnN boolean. --%>
<c:set var="rentStatus" value="${view.rentStatus}"/>
<spring:message code="manage.progress.step1" var="progressStep1"/>
<spring:message code="manage.progress.step2" var="progressStep2"/>
<spring:message code="manage.progress.step3" var="progressStep3"/>
<spring:message code="manage.progress.step4" var="progressStep4"/>
<spring:message code="manage.progress.step5" var="progressStep5"/>
<spring:message code="manage.progress.step6" var="progressStep6"/>
<%-- enum -> CSS class. Explicit <c:choose> per node so the CSS tokens are not coupled to the
     enum name. One mapping fragment, reused for the six nodes via a request-scope param. --%>
<c:set var="nodeState0" value="${view.progressNodes[0]}"/>
<c:choose>
    <c:when test="${nodeState0 == 'DONE'}"><c:set var="pStep1" value="done"/></c:when>
    <c:when test="${nodeState0 == 'ACTIVE'}"><c:set var="pStep1" value="active"/></c:when>
    <c:when test="${nodeState0 == 'ERROR'}"><c:set var="pStep1" value="error"/></c:when>
    <c:otherwise><c:set var="pStep1" value="future"/></c:otherwise>
</c:choose>
<c:set var="nodeState1" value="${view.progressNodes[1]}"/>
<c:choose>
    <c:when test="${nodeState1 == 'DONE'}"><c:set var="pStep2" value="done"/></c:when>
    <c:when test="${nodeState1 == 'ACTIVE'}"><c:set var="pStep2" value="active"/></c:when>
    <c:when test="${nodeState1 == 'ERROR'}"><c:set var="pStep2" value="error"/></c:when>
    <c:otherwise><c:set var="pStep2" value="future"/></c:otherwise>
</c:choose>
<c:set var="nodeState2" value="${view.progressNodes[2]}"/>
<c:choose>
    <c:when test="${nodeState2 == 'DONE'}"><c:set var="pStep3" value="done"/></c:when>
    <c:when test="${nodeState2 == 'ACTIVE'}"><c:set var="pStep3" value="active"/></c:when>
    <c:when test="${nodeState2 == 'ERROR'}"><c:set var="pStep3" value="error"/></c:when>
    <c:otherwise><c:set var="pStep3" value="future"/></c:otherwise>
</c:choose>
<c:set var="nodeState3" value="${view.progressNodes[3]}"/>
<c:choose>
    <c:when test="${nodeState3 == 'DONE'}"><c:set var="pStep4" value="done"/></c:when>
    <c:when test="${nodeState3 == 'ACTIVE'}"><c:set var="pStep4" value="active"/></c:when>
    <c:when test="${nodeState3 == 'ERROR'}"><c:set var="pStep4" value="error"/></c:when>
    <c:otherwise><c:set var="pStep4" value="future"/></c:otherwise>
</c:choose>
<c:set var="nodeState4" value="${view.progressNodes[4]}"/>
<c:choose>
    <c:when test="${nodeState4 == 'DONE'}"><c:set var="pStep5" value="done"/></c:when>
    <c:when test="${nodeState4 == 'ACTIVE'}"><c:set var="pStep5" value="active"/></c:when>
    <c:when test="${nodeState4 == 'ERROR'}"><c:set var="pStep5" value="error"/></c:when>
    <c:otherwise><c:set var="pStep5" value="future"/></c:otherwise>
</c:choose>
<c:set var="nodeState5" value="${view.progressNodes[5]}"/>
<c:choose>
    <c:when test="${nodeState5 == 'DONE'}"><c:set var="pStep6" value="done"/></c:when>
    <c:when test="${nodeState5 == 'ACTIVE'}"><c:set var="pStep6" value="active"/></c:when>
    <c:when test="${nodeState5 == 'ERROR'}"><c:set var="pStep6" value="error"/></c:when>
    <c:otherwise><c:set var="pStep6" value="future"/></c:otherwise>
</c:choose>
<%-- connectors: service emits a boolean "done" per connector; pConnN stays boolean. --%>
<c:set var="pConn1" value="${view.progressConnectors[0]}"/>
<c:set var="pConn2" value="${view.progressConnectors[1]}"/>
<c:set var="pConn3" value="${view.progressConnectors[2]}"/>
<c:set var="pConn4" value="${view.progressConnectors[3]}"/>
<c:set var="pConn5" value="${view.progressConnectors[4]}"/>

<%-- Compute tooltip per step (context-aware: isProvider + rentStatus) --%>
<c:choose>
    <c:when test="${view.rentStatus == 'PENDING'}">
        <c:set var="tip1Key" value="${view.viewerProvider ? 'manage.progress.tip.step1.pending.provider' : 'manage.progress.tip.step1.pending.renter'}"/>
        <spring:message code="${tip1Key}" var="tip1"/>
    </c:when>
    <c:otherwise>
        <spring:message code="manage.progress.tip.step1.done" var="tip1"/>
    </c:otherwise>
</c:choose>
<c:choose>
    <c:when test="${view.rentStatus == 'APPROVED'}">
        <c:choose>
            <c:when test="${view.viewerProvider and not view.paymentPreference.acceptsBankTransfer()}">
                <c:set var="tip2Key" value="manage.progress.tip.step2.approved.provider.noCbu"/>
            </c:when>
            <c:when test="${view.viewerProvider}">
                <c:set var="tip2Key" value="manage.progress.tip.step2.approved.provider"/>
            </c:when>
            <c:when test="${not view.paymentPreference.acceptsBankTransfer()}">
                <c:set var="tip2Key" value="manage.progress.tip.step2.approved.renter.noCbu"/>
            </c:when>
            <c:otherwise>
                <c:set var="tip2Key" value="manage.progress.tip.step2.approved.renter"/>
            </c:otherwise>
        </c:choose>
        <spring:message code="${tip2Key}" var="tip2"/>
    </c:when>
    <c:when test="${view.rentStatus == 'REJECTED'}">
        <c:set var="tip2Key" value="${view.viewerProvider ? 'manage.progress.tip.step2.rejected.provider' : 'manage.progress.tip.step2.rejected.renter'}"/>
        <spring:message code="${tip2Key}" var="tip2"/>
    </c:when>
    <c:when test="${pStep2 == 'done'}">
        <spring:message code="manage.progress.tip.step2.done" var="tip2"/>
    </c:when>
    <c:otherwise><c:set var="tip2" value=""/></c:otherwise>
</c:choose>
<c:choose>
    <c:when test="${view.rentStatus == 'PAYMENT_PENDING'}">
        <c:set var="tip3Key" value="${view.viewerProvider ? 'manage.progress.tip.step3.payment_pending.provider' : 'manage.progress.tip.step3.payment_pending.renter'}"/>
        <spring:message code="${tip3Key}" var="tip3"/>
    </c:when>
    <c:when test="${view.rentStatus == 'CANCELLED'}">
        <spring:message code="manage.progress.tip.step3.cancelled" var="tip3"/>
    </c:when>
    <c:when test="${pStep3 == 'done'}">
        <spring:message code="manage.progress.tip.step3.done" var="tip3"/>
    </c:when>
    <c:otherwise><c:set var="tip3" value=""/></c:otherwise>
</c:choose>
<c:choose>
    <c:when test="${view.rentStatus == 'PAYMENT_ACCEPTED'}">
        <spring:message code="manage.progress.tip.step4.active" var="tip4"/>
    </c:when>
    <c:when test="${view.rentStatus == 'EXPIRED'
                 or view.rentStatus == 'PAYMENT_EXPIRED'
                 or view.rentStatus == 'PAYMENT_ACCEPTANCE_EXPIRED'}">
        <spring:message code="manage.progress.tip.step4.expired" var="tip4"/>
    </c:when>
    <c:when test="${view.rentStatus == 'PAYMENT_CANCELLED'}">
        <spring:message code="manage.progress.tip.step4.error" var="tip4"/>
    </c:when>
    <c:when test="${pStep4 == 'done'}">
        <spring:message code="manage.progress.tip.step4.done" var="tip4"/>
    </c:when>
    <c:otherwise>
        <spring:message code="manage.progress.tip.step4.future" var="tip4"/>
    </c:otherwise>
</c:choose>
<c:choose>
    <c:when test="${view.rentStatus == 'RETURN_PENDING'}">
        <c:set var="tip5Key" value="${view.viewerProvider ? 'manage.progress.tip.step5.return_pending.provider' : 'manage.progress.tip.step5.return_pending.renter'}"/>
        <spring:message code="${tip5Key}" var="tip5"/>
    </c:when>
    <c:when test="${pStep5 == 'done'}">
        <spring:message code="manage.progress.tip.step5.returned" var="tip5"/>
    </c:when>
    <c:otherwise><c:set var="tip5" value=""/></c:otherwise>
</c:choose>
<c:choose>
    <c:when test="${view.rentStatus == 'RETURNED'}">
        <c:set var="tip6Key" value="${view.viewerProvider ? 'manage.progress.tip.step6.provider' : 'manage.progress.tip.step6.renter'}"/>
        <spring:message code="${tip6Key}" var="tip6"/>
    </c:when>
    <c:otherwise><c:set var="tip6" value=""/></c:otherwise>
</c:choose>

<spring:message code="manage.step1.panel.title"     var="step1PanelTitle"/>
<spring:message code="manage.step2.panel.title"     var="step2PanelTitle"/>
<spring:message code="manage.step3.panel.title"     var="step3PanelTitle"/>
<spring:message code="manage.step4.panel.title"     var="step4PanelTitle"/>
<spring:message code="manage.step5.panel.returned"  var="step5Returned"/>
<spring:message code="manage.step5.panel.return_late" var="step5ReturnLate"/>
<spring:message code="manage.step6.panel.title"     var="step6PanelTitle"/>
<spring:message code="manage.step6.panel.body"      var="step6PanelBody"/>
<spring:message code="manage.step6.panel.reviewInvite" var="step6ReviewInvite"/>
<spring:message code="manage.step1.panel.summary"   var="step1Summary" arguments="${view.dateFrom},${view.dateTo},${view.totalDays}"/>
<spring:message code="manage.step2.panel.approved"  var="step2BadgeApproved"/>
<c:set var="step2RejectedKey" value="${view.viewerProvider ? 'manage.step2.panel.rejected.provider' : 'manage.step2.panel.rejected.renter'}"/>
<spring:message code="${step2RejectedKey}" var="step2BadgeRejected"/>
<spring:message code="manage.step3.panel.proof"     var="step3ProofLabel"/>
<spring:message code="manage.step3.panel.no_proof"  var="step3NoProof"/>
<spring:message code="manage.step3.panel.cbu"       var="step3CbuLabel"/>
<spring:message code="manage.step3.panel.cancelled_title" var="step3CancelledTitle"/>
<spring:message code="manage.step3.panel.cancelled_body"  var="step3CancelledBody"/>
<spring:message code="manage.step4.panel.completed" var="step4Completed"/>
<spring:message code="manage.step4.panel.expired"   var="step4Expired"/>
<spring:message code="manage.step4.panel.cancelled" var="step4Cancelled"/>
<spring:message code="manage.step4.panel.review_cta" var="step4ReviewCta"/>
<c:set var="step4PaymentCancelledKey" value="${view.viewerProvider ? 'manage.step4.panel.payment_cancelled.provider' : 'manage.step4.panel.payment_cancelled.renter'}"/>
<spring:message code="${step4PaymentCancelledKey}"      var="step4PaymentCancelledText"/>
<spring:message code="manage.step4.panel.payment_expired" var="step4PaymentExpiredText"/>
<c:set var="step4AcceptanceExpiredKey" value="${view.viewerProvider ? 'manage.step4.panel.acceptance_expired.provider' : 'manage.step4.panel.acceptance_expired.renter'}"/>
<spring:message code="${step4AcceptanceExpiredKey}"     var="step4AcceptanceExpiredText"/>
<spring:message code="manage.step.select.aria"      var="stepSelectAria"/>
<spring:message code="manage.snapshot.totalLabel"   var="snapshotTotalLabel"/>
<spring:message code="manage.snapshot.providerLabel" var="snapshotProviderLabel"/>
<spring:message code="manage.snapshot.renterLabel"  var="snapshotRenterLabel"/>

<%-- Active step index (1-6): the step whose panel is the default visible one. --%>
<c:choose>
    <c:when test="${pStep1 == 'active'}"><c:set var="activeStepIndex" value="1"/></c:when>
    <c:when test="${pStep2 == 'active' or pStep2 == 'error'}"><c:set var="activeStepIndex" value="2"/></c:when>
    <c:when test="${pStep3 == 'active' or pStep3 == 'error'}"><c:set var="activeStepIndex" value="3"/></c:when>
    <c:when test="${pStep4 == 'active' or pStep4 == 'error'}"><c:set var="activeStepIndex" value="4"/></c:when>
    <c:when test="${pStep5 == 'active' or pStep5 == 'error'}"><c:set var="activeStepIndex" value="5"/></c:when>
    <c:otherwise><c:set var="activeStepIndex" value="6"/></c:otherwise>
</c:choose>

<div class="container">

    <%-- FINALIZED BANNER (renter, eligible to review). Sits above everything
         to combine the new "Reserva finalizada" state visual with the prominent
         review CTA. Only renderers when canReview is true (= rent's block_to
         passed, status PAYMENT_ACCEPTED, no review yet, viewer is the renter). --%>
    <c:if test="${canReview and not view.viewerProvider}">
        <c:url var="finalizedReviewUrl" value="/rents/${view.rentId}/review"/>
        <spring:message code="manage.finalized.eyebrow" var="finalizedEyebrow"/>
        <spring:message code="manage.finalized.title" var="finalizedTitle" arguments="${view.providerFullNameForMessageArg}"/>
        <spring:message code="manage.finalized.body" var="finalizedBody" arguments="${view.providerFullNameForMessageArg}"/>
        <spring:message code="manage.finalized.cta" var="finalizedCta"/>
        <section class="rent-finalized" role="region" aria-label="${fn:escapeXml(finalizedEyebrow)}">
            <div class="rent-finalized__seal" aria-hidden="true">
                <i class="bi bi-patch-check-fill"></i>
            </div>
            <div class="rent-finalized__content">
                <span class="rent-finalized__eyebrow">
                    <span class="rent-finalized__dot" aria-hidden="true"></span>
                    <c:out value="${finalizedEyebrow}"/>
                </span>
                <p class="rent-finalized__title"><c:out value="${finalizedTitle}"/></p>
                <p class="rent-finalized__body"><c:out value="${finalizedBody}"/></p>
            </div>
            <a href="${finalizedReviewUrl}" class="rent-finalized__cta">
                <span><c:out value="${finalizedCta}"/></span>
                <i class="bi bi-arrow-right rent-finalized__cta-arrow" aria-hidden="true"></i>
            </a>
        </section>
    </c:if>

    <div class="rent-manage__hero mb-4">
        <c:choose>
            <c:when test="${view.historical}">
                <spring:message code="manage.title.final"    var="manageTitle"/>
                <spring:message code="manage.subtitle.final" var="manageSubtitle"/>
            </c:when>
            <c:otherwise>
                <spring:message code="manage.title"    var="manageTitle"/>
                <c:set var="manageSubtitleKey" value="${view.viewerProvider ? 'manage.subtitle.provider' : 'manage.subtitle.renter'}"/>
                <spring:message code="${manageSubtitleKey}" var="manageSubtitle"/>
            </c:otherwise>
        </c:choose>
        <paw:h1 text="${manageTitle}" cssClass="rent-manage__title mb-2"/>
        <paw:p text="${manageSubtitle}" color="slate-600" cssClass="rent-manage__subtitle"/>
    </div>

    <div class="row g-4 align-items-stretch">

        <!-- LEFT + MIDDLE: product card and stepper share ONE sticky aside so both
             columns are always the exact same height (the inner row stretches them
             to match) and stick/scroll as a single unit. When they were two separate
             sticky columns of different heights they detached from the sticky anchor
             at different scroll points — hence the inconsistent behavior. -->
        <div class="col-12 col-lg-6 rent-manage__sticky-aside">
        <div class="row g-4 align-items-stretch rent-manage__aside-row">

        <!-- Product card -->
        <div class="col-12 col-lg-8 rent-manage__product-col">
            <c:if test="${not empty view.product and not empty view.currentPrice}">
                <paw:product-card
                        publication="${view.product}"
                        price="${view.currentPrice}"/>
            </c:if>
        </div>

        <!-- Vertical stepper (clickable navigation) -->
        <div class="col-12 col-lg-4 d-flex rent-manage__stepper-col">
            <div class="rent-progress" role="tablist" aria-label="${fn:escapeXml(stepSelectAria)}">

                <!-- Step 1: Pedido -->
                <c:set var="step1Selectable" value="${pStep1 == 'done' or pStep1 == 'error' or pStep1 == 'active'}"/>
                <c:choose>
                    <c:when test="${step1Selectable}">
                        <button type="button"
                                class="rent-progress__step rent-progress__step--${pStep1} rent-progress__step--selectable${activeStepIndex == 1 ? ' is-selected' : ''}"
                                data-panel-target="step1"
                                role="tab"
                                aria-selected="${activeStepIndex == 1 ? 'true' : 'false'}">
                            <span class="rent-progress__node"
                                  data-bs-toggle="tooltip" data-bs-placement="right" title="${fn:escapeXml(tip1)}">
                                <c:choose>
                                    <c:when test="${pStep1 == 'done'}"><i class="bi bi-check-lg" aria-hidden="true"></i></c:when>
                                    <c:when test="${pStep1 == 'error'}"><i class="bi bi-x-lg" aria-hidden="true"></i></c:when>
                                    <c:otherwise>1</c:otherwise>
                                </c:choose>
                            </span>
                            <span class="rent-progress__label"><c:out value="${progressStep1}"/></span>
                        </button>
                    </c:when>
                    <c:otherwise>
                        <div class="rent-progress__step rent-progress__step--${pStep1}">
                            <span class="rent-progress__node"
                                  data-bs-toggle="tooltip" data-bs-placement="right" title="${fn:escapeXml(tip1)}">1</span>
                            <span class="rent-progress__label"><c:out value="${progressStep1}"/></span>
                        </div>
                    </c:otherwise>
                </c:choose>

                <div class="rent-progress__connector${pConn1 ? ' rent-progress__connector--done' : ''}"></div>

                <!-- Step 2: Aprobación -->
                <c:set var="step2Selectable" value="${pStep2 == 'done' or pStep2 == 'error' or pStep2 == 'active'}"/>
                <c:choose>
                    <c:when test="${step2Selectable}">
                        <button type="button"
                                class="rent-progress__step rent-progress__step--${pStep2} rent-progress__step--selectable${activeStepIndex == 2 ? ' is-selected' : ''}"
                                data-panel-target="step2"
                                role="tab"
                                aria-selected="${activeStepIndex == 2 ? 'true' : 'false'}">
                            <span class="rent-progress__node"
                                  <c:if test="${not empty tip2}">data-bs-toggle="tooltip" data-bs-placement="right" title="${fn:escapeXml(tip2)}"</c:if>>
                                <c:choose>
                                    <c:when test="${pStep2 == 'done'}"><i class="bi bi-check-lg" aria-hidden="true"></i></c:when>
                                    <c:when test="${pStep2 == 'error'}"><i class="bi bi-x-lg" aria-hidden="true"></i></c:when>
                                    <c:otherwise>2</c:otherwise>
                                </c:choose>
                            </span>
                            <span class="rent-progress__label"><c:out value="${progressStep2}"/></span>
                        </button>
                    </c:when>
                    <c:otherwise>
                        <div class="rent-progress__step rent-progress__step--${pStep2}">
                            <span class="rent-progress__node">2</span>
                            <span class="rent-progress__label"><c:out value="${progressStep2}"/></span>
                        </div>
                    </c:otherwise>
                </c:choose>

                <div class="rent-progress__connector${pConn2 ? ' rent-progress__connector--done' : ''}"></div>

                <!-- Step 3: Pago / Comprobante -->
                <c:set var="step3Selectable" value="${pStep3 == 'done' or pStep3 == 'error' or pStep3 == 'active'}"/>
                <c:choose>
                    <c:when test="${step3Selectable}">
                        <button type="button"
                                class="rent-progress__step rent-progress__step--${pStep3} rent-progress__step--selectable${activeStepIndex == 3 ? ' is-selected' : ''}"
                                data-panel-target="step3"
                                role="tab"
                                aria-selected="${activeStepIndex == 3 ? 'true' : 'false'}">
                            <span class="rent-progress__node"
                                  <c:if test="${not empty tip3}">data-bs-toggle="tooltip" data-bs-placement="right" title="${fn:escapeXml(tip3)}"</c:if>>
                                <c:choose>
                                    <c:when test="${pStep3 == 'done'}"><i class="bi bi-check-lg" aria-hidden="true"></i></c:when>
                                    <c:when test="${pStep3 == 'error'}"><i class="bi bi-x-lg" aria-hidden="true"></i></c:when>
                                    <c:otherwise>3</c:otherwise>
                                </c:choose>
                            </span>
                            <span class="rent-progress__label"><c:out value="${progressStep3}"/></span>
                        </button>
                    </c:when>
                    <c:otherwise>
                        <div class="rent-progress__step rent-progress__step--${pStep3}">
                            <span class="rent-progress__node">3</span>
                            <span class="rent-progress__label"><c:out value="${progressStep3}"/></span>
                        </div>
                    </c:otherwise>
                </c:choose>

                <div class="rent-progress__connector${pConn3 ? ' rent-progress__connector--done' : ''}"></div>

                <!-- Step 4: Pago aceptado -->
                <c:set var="step4Selectable" value="${pStep4 == 'done' or pStep4 == 'error' or pStep4 == 'active'}"/>
                <c:choose>
                    <c:when test="${step4Selectable}">
                        <button type="button"
                                class="rent-progress__step rent-progress__step--${pStep4} rent-progress__step--selectable${activeStepIndex == 4 ? ' is-selected' : ''}"
                                data-panel-target="step4"
                                role="tab"
                                aria-selected="${activeStepIndex == 4 ? 'true' : 'false'}">
                            <span class="rent-progress__node"
                                  <c:if test="${not empty tip4}">data-bs-toggle="tooltip" data-bs-placement="right" title="${fn:escapeXml(tip4)}"</c:if>>
                                <c:choose>
                                    <c:when test="${pStep4 == 'done'}"><i class="bi bi-check-lg" aria-hidden="true"></i></c:when>
                                    <c:when test="${pStep4 == 'error'}"><i class="bi bi-x-lg" aria-hidden="true"></i></c:when>
                                    <c:otherwise>4</c:otherwise>
                                </c:choose>
                            </span>
                            <span class="rent-progress__label"><c:out value="${progressStep4}"/></span>
                        </button>
                    </c:when>
                    <c:otherwise>
                        <div class="rent-progress__step rent-progress__step--${pStep4}">
                            <span class="rent-progress__node">4</span>
                            <span class="rent-progress__label"><c:out value="${progressStep4}"/></span>
                        </div>
                    </c:otherwise>
                </c:choose>

                <div class="rent-progress__connector${pConn4 ? ' rent-progress__connector--done' : ''}"></div>

                <!-- Step 5: Devolución -->
                <c:set var="step5Selectable" value="${pStep5 == 'done' or pStep5 == 'error' or pStep5 == 'active'}"/>
                <c:choose>
                    <c:when test="${step5Selectable}">
                        <button type="button"
                                class="rent-progress__step rent-progress__step--${pStep5} rent-progress__step--selectable${activeStepIndex == 5 ? ' is-selected' : ''}"
                                data-panel-target="step5"
                                role="tab"
                                aria-selected="${activeStepIndex == 5 ? 'true' : 'false'}">
                            <span class="rent-progress__node"
                                  <c:if test="${not empty tip5}">data-bs-toggle="tooltip" data-bs-placement="right" title="${fn:escapeXml(tip5)}"</c:if>>
                                <c:choose>
                                    <c:when test="${pStep5 == 'done'}"><i class="bi bi-check-lg" aria-hidden="true"></i></c:when>
                                    <c:when test="${pStep5 == 'error'}"><i class="bi bi-x-lg" aria-hidden="true"></i></c:when>
                                    <c:otherwise>5</c:otherwise>
                                </c:choose>
                            </span>
                            <span class="rent-progress__label"><c:out value="${progressStep5}"/></span>
                        </button>
                    </c:when>
                    <c:otherwise>
                        <div class="rent-progress__step rent-progress__step--${pStep5}">
                            <span class="rent-progress__node">5</span>
                            <span class="rent-progress__label"><c:out value="${progressStep5}"/></span>
                        </div>
                    </c:otherwise>
                </c:choose>

                <div class="rent-progress__connector${pConn5 ? ' rent-progress__connector--done' : ''}"></div>

                <!-- Step 6: Finalizada -->
                <c:set var="step6Selectable" value="${pStep6 == 'done' or pStep6 == 'error' or pStep6 == 'active'}"/>
                <c:choose>
                    <c:when test="${step6Selectable}">
                        <button type="button"
                                class="rent-progress__step rent-progress__step--${pStep6} rent-progress__step--selectable${activeStepIndex == 6 ? ' is-selected' : ''}"
                                data-panel-target="step6"
                                role="tab"
                                aria-selected="${activeStepIndex == 6 ? 'true' : 'false'}">
                            <span class="rent-progress__node"
                                  <c:if test="${not empty tip6}">data-bs-toggle="tooltip" data-bs-placement="right" title="${fn:escapeXml(tip6)}"</c:if>>
                                <c:choose>
                                    <c:when test="${pStep6 == 'done'}"><i class="bi bi-check-lg" aria-hidden="true"></i></c:when>
                                    <c:when test="${pStep6 == 'error'}"><i class="bi bi-x-lg" aria-hidden="true"></i></c:when>
                                    <c:otherwise>6</c:otherwise>
                                </c:choose>
                            </span>
                            <span class="rent-progress__label"><c:out value="${progressStep6}"/></span>
                        </button>
                    </c:when>
                    <c:otherwise>
                        <div class="rent-progress__step rent-progress__step--${pStep6}">
                            <span class="rent-progress__node">6</span>
                            <span class="rent-progress__label"><c:out value="${progressStep6}"/></span>
                        </div>
                    </c:otherwise>
                </c:choose>

            </div>
        </div>
        </div><%-- /.rent-manage__aside-row --%>
        </div><%-- /.rent-manage__sticky-aside --%>

        <!-- RIGHT: Detail card. One panel per step. Active step shows action panel; past steps show snapshot. -->
        <div class="col-12 col-lg-6">
            <div class="surface-card rounded-4 p-3 p-md-4 shadow-sm h-100 rent-detail">

                <c:set var="currencySym" value="${not empty view.currentPrice ? view.currentPrice.currency.symbol : '$'}"/>
                <c:set var="counterpartyName"  value="${view.viewerProvider ? view.renterFullName : view.providerFullName}"/>
                <c:set var="counterpartyEmail" value="${view.viewerProvider ? view.renterEmail    : view.providerEmail}"/>
                <c:set var="counterpartyLabel" value="${view.viewerProvider ? snapshotRenterLabel : snapshotProviderLabel}"/>

                <!-- ============== STEP 1 PANEL ============== -->
                <c:if test="${step1Selectable}">
                    <div class="rent-detail__panel${activeStepIndex == 1 ? '' : ' is-hidden'}" data-panel="step1" role="tabpanel" aria-hidden="${activeStepIndex == 1 ? 'false' : 'true'}">
                        <c:choose>
                            <c:when test="${pStep1 == 'active'}">
                                <%-- Active: action panel for PENDING --%>
                                <paw:rent-action-panel
                                        rentId="${view.rentId}"
                                        isProvider="${view.viewerProvider}"
                                        rentStatus="${view.rentStatus}"
                                        paymentImageId="${view.paymentImageId}"
                                        paymentMethod="${view.paymentMethod}"
                                        renterEmail="${view.renterEmail}"
                                        providerEmail="${view.providerEmail}"
                                        providerCbu="${view.providerCbu}"
                                        selectedPickupSpot="${view.selectedPickupSpot}"
                                        rentPaymentPreference="${view.paymentPreference}"
                                        responded="${responded}"
                                        canReview="${canReview}"/>
                            </c:when>
                            <c:otherwise>
                                <%-- Done: snapshot of the request --%>
                                <div class="rent-detail__snapshot">
                                    <div class="rent-detail__snapshot-halo">
                                        <div class="rent-detail__snapshot-icon rent-detail__snapshot-icon--success">
                                            <i class="bi bi-send-check-fill" aria-hidden="true"></i>
                                        </div>
                                    </div>
                                    <span class="rent-detail__snapshot-eyebrow">
                                        <spring:message code="manage.snapshot.eyebrow.step"/> 01
                                    </span>
                                    <p class="rent-detail__snapshot-text"><c:out value="${step1PanelTitle}"/></p>
                                </div>
                            </c:otherwise>
                        </c:choose>
                    </div>
                </c:if>

                <!-- ============== STEP 2 PANEL ============== -->
                <c:if test="${step2Selectable}">
                    <div class="rent-detail__panel${activeStepIndex == 2 ? '' : ' is-hidden'}" data-panel="step2" role="tabpanel" aria-hidden="${activeStepIndex == 2 ? 'false' : 'true'}">
                        <c:choose>
                            <c:when test="${pStep2 == 'active'}">
                                <%-- Active: action panel for APPROVED --%>
                                <paw:rent-action-panel
                                        rentId="${view.rentId}"
                                        isProvider="${view.viewerProvider}"
                                        rentStatus="${view.rentStatus}"
                                        paymentImageId="${view.paymentImageId}"
                                        paymentMethod="${view.paymentMethod}"
                                        renterEmail="${view.renterEmail}"
                                        providerEmail="${view.providerEmail}"
                                        providerCbu="${view.providerCbu}"
                                        selectedPickupSpot="${view.selectedPickupSpot}"
                                        rentPaymentPreference="${view.paymentPreference}"
                                        responded="${responded}"
                                        canReview="${canReview}"/>
                            </c:when>
                            <c:otherwise>
                                <%-- Done/Error: snapshot of provider response --%>
                                <div class="rent-detail__snapshot">
                                    <c:choose>
                                        <c:when test="${pStep2 == 'done'}">
                                            <div class="rent-detail__snapshot-halo">
                                                <div class="rent-detail__snapshot-icon rent-detail__snapshot-icon--success">
                                                    <i class="bi bi-check-circle-fill" aria-hidden="true"></i>
                                                </div>
                                            </div>
                                            <span class="rent-detail__snapshot-eyebrow">
                                                <spring:message code="manage.snapshot.eyebrow.step"/> 02
                                            </span>
                                            <p class="rent-detail__snapshot-text"><c:out value="${step2BadgeApproved}"/></p>
                                        </c:when>
                                        <c:otherwise>
                                            <div class="rent-detail__snapshot-halo rent-detail__snapshot-halo--danger">
                                                <div class="rent-detail__snapshot-icon rent-detail__snapshot-icon--danger">
                                                    <i class="bi bi-x-circle-fill" aria-hidden="true"></i>
                                                </div>
                                            </div>
                                            <span class="rent-detail__snapshot-eyebrow rent-detail__snapshot-eyebrow--danger">
                                                <spring:message code="manage.snapshot.eyebrow.step"/> 02
                                            </span>
                                            <p class="rent-detail__snapshot-text"><c:out value="${step2BadgeRejected}"/></p>
                                        </c:otherwise>
                                    </c:choose>
                                </div>
                            </c:otherwise>
                        </c:choose>
                    </div>
                </c:if>

                <!-- ============== STEP 3 PANEL ============== -->
                <c:if test="${step3Selectable}">
                    <div class="rent-detail__panel${activeStepIndex == 3 ? '' : ' is-hidden'}" data-panel="step3" role="tabpanel" aria-hidden="${activeStepIndex == 3 ? 'false' : 'true'}">
                        <c:choose>
                            <c:when test="${pStep3 == 'active'}">
                                <%-- Active: action panel for PAYMENT_PENDING --%>
                                <paw:rent-action-panel
                                        rentId="${view.rentId}"
                                        isProvider="${view.viewerProvider}"
                                        rentStatus="${view.rentStatus}"
                                        paymentImageId="${view.paymentImageId}"
                                        paymentMethod="${view.paymentMethod}"
                                        renterEmail="${view.renterEmail}"
                                        providerEmail="${view.providerEmail}"
                                        providerCbu="${view.providerCbu}"
                                        selectedPickupSpot="${view.selectedPickupSpot}"
                                        rentPaymentPreference="${view.paymentPreference}"
                                        responded="${responded}"
                                        canReview="${canReview}"/>
                            </c:when>
                            <c:otherwise>
                                <%-- Done/Error: snapshot — different content per terminal sub-state --%>
                                <div class="rent-detail__snapshot rent-detail__snapshot--stack">
                                    <c:choose>
                                        <%-- CANCELLED: APPROVED → cancelled BEFORE any payment was uploaded.
                                             Step 3 is error and there is no receipt: explain why. --%>
                                        <c:when test="${view.rentStatus == 'CANCELLED'}">
                                            <div class="rent-detail__snapshot-halo rent-detail__snapshot-halo--danger">
                                                <div class="rent-detail__snapshot-icon rent-detail__snapshot-icon--danger">
                                                    <i class="bi bi-slash-circle-fill" aria-hidden="true"></i>
                                                </div>
                                            </div>
                                            <span class="rent-detail__snapshot-eyebrow rent-detail__snapshot-eyebrow--danger">
                                                <spring:message code="manage.snapshot.eyebrow.step"/> 03
                                            </span>
                                            <p class="rent-detail__snapshot-text"><c:out value="${step3CancelledTitle}"/></p>
                                            <p class="rent-detail__snapshot-sub"><c:out value="${step3CancelledBody}"/></p>
                                        </c:when>

                                        <%-- Receipt was uploaded: show it (works for PAYMENT_PENDING-derived
                                             terminals like PAYMENT_CANCELLED, PAYMENT_EXPIRED, etc.).
                                             Img path is the common case; if the file is a PDF the <img>
                                             fails to load and rent-manage.js swaps in the inline PDF
                                             viewer with an "open in new tab" affordance. --%>
                                        <c:when test="${not empty view.paymentImageId}">
                                            <c:url value="/images/${view.paymentImageId}" var="snapshotProofUrl"/>
                                            <spring:message code="manage.provider.proof.openInNewTab" var="snapshotProofOpenNewTab"/>
                                            <span class="rent-detail__snapshot-eyebrow">
                                                <spring:message code="manage.snapshot.eyebrow.step"/> 03
                                            </span>
                                            <p class="rent-detail__snapshot-text"><c:out value="${step3ProofLabel}"/></p>
                                            <div class="rent-detail__snapshot-image-frame"
                                                 data-payment-proof-frame="true">
                                                <img src="${snapshotProofUrl}"
                                                     alt="${fn:escapeXml(step3ProofLabel)}"
                                                     class="rent-detail__snapshot-image"
                                                     data-payment-proof-img="true"
                                                     onclick="openPaymentLightbox(this.src)"/>
                                                <span class="rent-detail__snapshot-zoom" aria-hidden="true">
                                                    <i class="bi bi-arrows-fullscreen"></i>
                                                </span>
                                                <spring:message code="manage.provider.proof.pdf.zoomIn"  var="snapshotProofZoomIn"/>
                                                <spring:message code="manage.provider.proof.pdf.zoomOut" var="snapshotProofZoomOut"/>
                                                <div class="payment-proof-pdf-embed is-hidden"
                                                     data-payment-proof-pdf="true"
                                                     data-proof-url="${snapshotProofUrl}"
                                                     data-proof-label="${fn:escapeXml(step3ProofLabel)}">
                                                    <div class="payment-proof-pdf-embed__bar">
                                                        <div class="payment-proof-pdf-embed__zoom">
                                                            <button type="button"
                                                                    class="payment-proof-pdf-embed__zoom-btn"
                                                                    data-zoom-dir="out"
                                                                    aria-label="${fn:escapeXml(snapshotProofZoomOut)}"
                                                                    title="${fn:escapeXml(snapshotProofZoomOut)}">
                                                                <i class="bi bi-dash-lg" aria-hidden="true"></i>
                                                            </button>
                                                            <button type="button"
                                                                    class="payment-proof-pdf-embed__zoom-btn"
                                                                    data-zoom-dir="in"
                                                                    aria-label="${fn:escapeXml(snapshotProofZoomIn)}"
                                                                    title="${fn:escapeXml(snapshotProofZoomIn)}">
                                                                <i class="bi bi-plus-lg" aria-hidden="true"></i>
                                                            </button>
                                                        </div>
                                                        <a href="${snapshotProofUrl}" target="_blank" rel="noopener noreferrer"
                                                           class="payment-proof-pdf-embed__open-tab"
                                                           title="${fn:escapeXml(snapshotProofOpenNewTab)}">
                                                            <i class="bi bi-box-arrow-up-right" aria-hidden="true"></i>
                                                            <span><c:out value="${snapshotProofOpenNewTab}"/></span>
                                                        </a>
                                                    </div>
                                                </div>
                                            </div>
                                            <c:if test="${view.paymentMethod == 'UPLOAD' and not empty view.providerCbu}">
                                                <div class="rent-detail__snapshot-cbu">
                                                    <span class="rent-detail__snapshot-label"><c:out value="${step3CbuLabel}"/></span>
                                                    <div class="renter-email-chip is-copyable" data-copy-text="${fn:escapeXml(view.providerCbu)}"
                                                         title="<spring:message code='manage.copy.cbu'/>">
                                                        <span class="renter-email-chip__link renter-email-chip__link--sm">
                                                            <c:out value="${view.providerCbu}"/>
                                                        </span>
                                                        <button type="button" class="btn-copy-email renter-email-chip__copy"
                                                                data-email="<c:out value='${view.providerCbu}'/>"
                                                                tabindex="-1" aria-hidden="true">
                                                            <i class="bi bi-clipboard"></i>
                                                        </button>
                                                    </div>
                                                </div>
                                            </c:if>
                                        </c:when>

                                        <%-- Defensive fallback: should not happen with current flows --%>
                                        <c:otherwise>
                                            <div class="rent-detail__snapshot-halo rent-detail__snapshot-halo--muted">
                                                <div class="rent-detail__snapshot-icon rent-detail__snapshot-icon--muted">
                                                    <i class="bi bi-receipt" aria-hidden="true"></i>
                                                </div>
                                            </div>
                                            <span class="rent-detail__snapshot-eyebrow">
                                                <spring:message code="manage.snapshot.eyebrow.step"/> 03
                                            </span>
                                            <p class="rent-detail__snapshot-text"><c:out value="${step3NoProof}"/></p>
                                        </c:otherwise>
                                    </c:choose>
                                </div>
                            </c:otherwise>
                        </c:choose>
                    </div>
                </c:if>

                <!-- ============== STEP 4 PANEL ============== -->
                <c:if test="${step4Selectable}">
                    <div class="rent-detail__panel${activeStepIndex == 4 ? '' : ' is-hidden'}" data-panel="step4" role="tabpanel" aria-hidden="${activeStepIndex == 4 ? 'false' : 'true'}">
                        <c:choose>
                            <c:when test="${pStep4 == 'active'}">
                                <%-- Active: PAYMENT_ACCEPTED — rental in progress, waiting for return --%>
                                <paw:rent-action-panel
                                        rentId="${view.rentId}"
                                        isProvider="${view.viewerProvider}"
                                        rentStatus="${view.rentStatus}"
                                        paymentImageId="${view.paymentImageId}"
                                        paymentMethod="${view.paymentMethod}"
                                        renterEmail="${view.renterEmail}"
                                        providerEmail="${view.providerEmail}"
                                        providerCbu="${view.providerCbu}"
                                        selectedPickupSpot="${view.selectedPickupSpot}"
                                        rentPaymentPreference="${view.paymentPreference}"
                                        returnDueDate="${view.dateTo}"
                                        canInitiateReturn="${view.canInitiateReturn}"
                                        responded="${responded}"
                                        canReview="${canReview}"/>
                            </c:when>
                            <c:otherwise>
                                <div class="rent-detail__snapshot">
                                    <c:choose>
                                        <%-- done: payment was accepted and rent progressed to return flow --%>
                                        <c:when test="${pStep4 == 'done'}">
                                            <div class="rent-detail__snapshot-halo">
                                                <div class="rent-detail__snapshot-icon rent-detail__snapshot-icon--success">
                                                    <i class="bi bi-check-circle-fill" aria-hidden="true"></i>
                                                </div>
                                            </div>
                                            <span class="rent-detail__snapshot-eyebrow">
                                                <spring:message code="manage.snapshot.eyebrow.step"/> 04
                                            </span>
                                            <p class="rent-detail__snapshot-text"><c:out value="${step4Completed}"/></p>
                                        </c:when>
                                        <%-- Provider rejected the payment (PAYMENT_PENDING → PAYMENT_CANCELLED) --%>
                                        <c:when test="${view.rentStatus == 'PAYMENT_CANCELLED'}">
                                            <div class="rent-detail__snapshot-halo rent-detail__snapshot-halo--danger">
                                                <div class="rent-detail__snapshot-icon rent-detail__snapshot-icon--danger">
                                                    <i class="bi bi-x-circle-fill" aria-hidden="true"></i>
                                                </div>
                                            </div>
                                            <span class="rent-detail__snapshot-eyebrow rent-detail__snapshot-eyebrow--danger">
                                                <spring:message code="manage.snapshot.eyebrow.step"/> 04
                                            </span>
                                            <p class="rent-detail__snapshot-text"><c:out value="${step4PaymentCancelledText}"/></p>
                                        </c:when>

                                        <%-- Payment timed out while PAYMENT_PENDING --%>
                                        <c:when test="${view.rentStatus == 'PAYMENT_EXPIRED'}">
                                            <div class="rent-detail__snapshot-halo rent-detail__snapshot-halo--danger">
                                                <div class="rent-detail__snapshot-icon rent-detail__snapshot-icon--danger">
                                                    <i class="bi bi-clock-history" aria-hidden="true"></i>
                                                </div>
                                            </div>
                                            <span class="rent-detail__snapshot-eyebrow rent-detail__snapshot-eyebrow--danger">
                                                <spring:message code="manage.snapshot.eyebrow.step"/> 04
                                            </span>
                                            <p class="rent-detail__snapshot-text"><c:out value="${step4PaymentExpiredText}"/></p>
                                        </c:when>

                                        <%-- Provider didn't respond to PAYMENT_PENDING in time --%>
                                        <c:when test="${view.rentStatus == 'PAYMENT_ACCEPTANCE_EXPIRED'}">
                                            <div class="rent-detail__snapshot-halo rent-detail__snapshot-halo--danger">
                                                <div class="rent-detail__snapshot-icon rent-detail__snapshot-icon--danger">
                                                    <i class="bi bi-clock-history" aria-hidden="true"></i>
                                                </div>
                                            </div>
                                            <span class="rent-detail__snapshot-eyebrow rent-detail__snapshot-eyebrow--danger">
                                                <spring:message code="manage.snapshot.eyebrow.step"/> 04
                                            </span>
                                            <p class="rent-detail__snapshot-text"><c:out value="${step4AcceptanceExpiredText}"/></p>
                                        </c:when>

                                        <%-- EXPIRED via scheduler --%>
                                        <c:when test="${view.rentStatus == 'EXPIRED'}">
                                            <div class="rent-detail__snapshot-halo rent-detail__snapshot-halo--danger">
                                                <div class="rent-detail__snapshot-icon rent-detail__snapshot-icon--danger">
                                                    <i class="bi bi-clock-history" aria-hidden="true"></i>
                                                </div>
                                            </div>
                                            <span class="rent-detail__snapshot-eyebrow rent-detail__snapshot-eyebrow--danger">
                                                <spring:message code="manage.snapshot.eyebrow.step"/> 04
                                            </span>
                                            <p class="rent-detail__snapshot-text"><c:out value="${step4Expired}"/></p>
                                        </c:when>

                                        <c:otherwise>
                                            <div class="rent-detail__snapshot-halo rent-detail__snapshot-halo--danger">
                                                <div class="rent-detail__snapshot-icon rent-detail__snapshot-icon--danger">
                                                    <i class="bi bi-x-circle-fill" aria-hidden="true"></i>
                                                </div>
                                            </div>
                                            <span class="rent-detail__snapshot-eyebrow rent-detail__snapshot-eyebrow--danger">
                                                <spring:message code="manage.snapshot.eyebrow.step"/> 04
                                            </span>
                                            <p class="rent-detail__snapshot-text"><c:out value="${step4Cancelled}"/></p>
                                        </c:otherwise>
                                    </c:choose>
                                </div>
                            </c:otherwise>
                        </c:choose>
                    </div>
                </c:if>

                <!-- ============== STEP 5 PANEL ============== -->
                <c:if test="${step5Selectable}">
                    <div class="rent-detail__panel${activeStepIndex == 5 ? '' : ' is-hidden'}" data-panel="step5" role="tabpanel" aria-hidden="${activeStepIndex == 5 ? 'false' : 'true'}">
                        <c:choose>
                            <c:when test="${pStep5 == 'active'}">
                                <%-- Active: RETURN_PENDING action panel --%>
                                <paw:rent-action-panel
                                        rentId="${view.rentId}"
                                        isProvider="${view.viewerProvider}"
                                        rentStatus="${view.rentStatus}"
                                        paymentImageId="${view.paymentImageId}"
                                        paymentMethod="${view.paymentMethod}"
                                        renterEmail="${view.renterEmail}"
                                        providerEmail="${view.providerEmail}"
                                        providerCbu="${view.providerCbu}"
                                        selectedPickupSpot="${view.selectedPickupSpot}"
                                        rentPaymentPreference="${view.paymentPreference}"
                                        returnDueDate="${view.dateTo}"
                                        responded="${responded}"
                                        canReview="${canReview}"/>
                            </c:when>
                            <c:when test="${pStep5 == 'done'}">
                                <%-- Done: return was completed and confirmed --%>
                                <div class="rent-detail__snapshot">
                                    <div class="rent-detail__snapshot-halo">
                                        <div class="rent-detail__snapshot-icon rent-detail__snapshot-icon--success">
                                            <i class="bi bi-box-seam-fill" aria-hidden="true"></i>
                                        </div>
                                    </div>
                                    <span class="rent-detail__snapshot-eyebrow">
                                        <spring:message code="manage.snapshot.eyebrow.step"/> 05
                                    </span>
                                    <p class="rent-detail__snapshot-text"><c:out value="${step5Returned}"/></p>
                                </div>
                            </c:when>
                            <c:otherwise>
                                <%-- Error: RETURN_LATE --%>
                                <div class="rent-detail__snapshot">
                                    <div class="rent-detail__snapshot-halo rent-detail__snapshot-halo--danger">
                                        <div class="rent-detail__snapshot-icon rent-detail__snapshot-icon--danger">
                                            <i class="bi bi-clock-history" aria-hidden="true"></i>
                                        </div>
                                    </div>
                                    <span class="rent-detail__snapshot-eyebrow rent-detail__snapshot-eyebrow--danger">
                                        <spring:message code="manage.snapshot.eyebrow.step"/> 05
                                    </span>
                                    <p class="rent-detail__snapshot-text"><c:out value="${step5ReturnLate}"/></p>
                                </div>
                            </c:otherwise>
                        </c:choose>
                    </div>
                </c:if>

                <!-- ============== STEP 6 PANEL ============== -->
                <c:if test="${step6Selectable}">
                    <div class="rent-detail__panel${activeStepIndex == 6 ? '' : ' is-hidden'}" data-panel="step6" role="tabpanel" aria-hidden="${activeStepIndex == 6 ? 'false' : 'true'}">
                        <%-- RETURNED: rental completed --%>
                        <div class="rent-detail__snapshot">
                            <div class="rent-detail__snapshot-halo">
                                <div class="rent-detail__snapshot-icon rent-detail__snapshot-icon--success">
                                    <i class="bi bi-trophy-fill" aria-hidden="true"></i>
                                </div>
                            </div>
                            <span class="rent-detail__snapshot-eyebrow">
                                <spring:message code="manage.snapshot.eyebrow.step"/> 06
                            </span>
                            <p class="rent-detail__snapshot-text"><c:out value="${step6PanelTitle}"/></p>
                            <p class="rent-detail__snapshot-sub"><c:out value="${step6PanelBody}"/></p>
                            <%-- Solo el inquilino puede reseñar: la invitación y el CTA viven dentro del
                                 guard renter-only, así el proveedor nunca lee que "puede dejar una reseña". --%>
                            <c:if test="${canReview and not view.viewerProvider}">
                                <p class="rent-detail__snapshot-sub"><c:out value="${step6ReviewInvite}"/></p>
                                <c:url var="step6ReviewUrl" value="/rents/${view.rentId}/review"/>
                                <a href="${step6ReviewUrl}" class="rent-review__cta">
                                    <i class="bi bi-pencil-square rent-review__cta-icon" aria-hidden="true"></i>
                                    <c:out value="${step4ReviewCta}"/>
                                </a>
                            </c:if>
                        </div>
                    </div>
                </c:if>

                <!-- ============== ALWAYS-VISIBLE INFO STRIP (person + booking) ============== -->
                <hr class="product-detail__divider my-4 rent-detail__divider"/>

                <c:choose>
                    <c:when test="${view.viewerProvider}">
                        <spring:message code="manage.renter.section"  var="personSection"/>
                        <spring:message code="manage.renter.fullName" var="fullNameLabel"/>
                        <spring:message code="manage.renter.email"    var="emailLabel"/>
                        <paw:h4 text="${personSection}" cssClass="mb-2"/>
                        <div class="row g-2 product-attributes-grid mb-3">
                            <div class="col-12">
                                <paw:product-attribute label="${fullNameLabel}"
                                                       value="${view.renterFullName}"
                                                       iconClass="bi-person"/>
                            </div>
                            <div class="col-12">
                                <div class="product-attribute is-copyable" data-copy-text="${fn:escapeXml(view.renterEmail)}"
                                     title="<spring:message code='manage.copy.email'/>">
                                    <span class="product-attribute__icon" aria-hidden="true"><i class="bi bi-envelope"></i></span>
                                    <span class="product-attribute__text">
                                        <span class="product-attribute__label"><c:out value="${emailLabel}"/></span>
                                        <span class="product-attribute__value"><c:out value="${view.renterEmail}"/></span>
                                    </span>
                                    <button type="button" class="btn-copy-email product-attribute__copy-btn"
                                            data-email="<c:out value='${view.renterEmail}'/>"
                                            tabindex="-1" aria-hidden="true">
                                        <i class="bi bi-clipboard"></i>
                                    </button>
                                </div>
                            </div>
                        </div>
                    </c:when>
                    <c:otherwise>
                        <spring:message code="manage.provider.section"  var="personSection"/>
                        <spring:message code="manage.provider.fullName" var="fullNameLabel"/>
                        <spring:message code="manage.provider.email"    var="emailLabel"/>
                        <spring:message code="manage.provider.address"  var="addressLabel"/>
                        <paw:h4 text="${personSection}" cssClass="mb-2"/>
                        <div class="row g-2 product-attributes-grid mb-3">
                            <div class="col-12">
                                <paw:product-attribute label="${fullNameLabel}"
                                                       value="${view.providerFullName}"
                                                       iconClass="bi-person"/>
                            </div>
                            <div class="col-12">
                                <div class="product-attribute is-copyable" data-copy-text="${fn:escapeXml(view.providerEmail)}"
                                     title="<spring:message code='manage.copy.email'/>">
                                    <span class="product-attribute__icon" aria-hidden="true"><i class="bi bi-envelope"></i></span>
                                    <span class="product-attribute__text">
                                        <span class="product-attribute__label"><c:out value="${emailLabel}"/></span>
                                        <span class="product-attribute__value"><c:out value="${view.providerEmail}"/></span>
                                    </span>
                                    <button type="button" class="btn-copy-email product-attribute__copy-btn"
                                            data-email="<c:out value='${view.providerEmail}'/>"
                                            tabindex="-1" aria-hidden="true">
                                        <i class="bi bi-clipboard"></i>
                                    </button>
                                </div>
                            </div>
                            <c:if test="${not empty view.providerAddress}">
                                <div class="col-12">
                                    <paw:product-attribute label="${addressLabel}"
                                                           value="${view.providerAddress}"
                                                           iconClass="bi-geo-alt"/>
                                </div>
                            </c:if>
                        </div>
                    </c:otherwise>
                </c:choose>

                <hr class="product-detail__divider"/>

                <spring:message code="manage.booking.section" var="bookingSection"/>
                <spring:message code="manage.booking.from"    var="fromLabel"/>
                <spring:message code="manage.booking.to"      var="toLabel"/>
                <spring:message code="manage.price.total"     var="totalLabel"/>
                <paw:h4 text="${bookingSection}" cssClass="mb-2"/>

                <div class="row g-2 align-items-center mb-2">
                    <div class="col-5">
                        <paw:product-attribute label="${fromLabel}"
                                               value="${view.dateFrom}"
                                               iconClass="bi-calendar"/>
                    </div>
                    <div class="col-2 d-flex align-items-center justify-content-center">
                        <div class="d-flex align-items-center w-100">
                            <div class="date-range-connector__line"></div>
                            <span class="badge bg-light text-muted rounded-pill px-2 py-1 mx-1 date-range-connector__badge">
                                <spring:message code="manage.totalDays.badge" arguments="${view.totalDays}"/>
                            </span>
                            <div class="date-range-connector__line"></div>
                        </div>
                    </div>
                    <div class="col-5">
                        <paw:product-attribute label="${toLabel}"
                                               value="${view.dateTo}"
                                               iconClass="bi-calendar"/>
                    </div>
                </div>

                <div class="row g-2 product-attributes-grid mb-0">
                    <div class="col-12">
                        <paw:product-attribute-total label="${totalLabel}"
                                                     pricePerDay="${view.pricePerDay}"
                                                     totalDays="${view.totalDays}"
                                                     totalPrice="${view.totalPrice}"
                                                     iconClass="${not empty view.currentPrice and view.currentPrice.currency.name() == 'EUR' ? 'bi-currency-euro' : 'bi-currency-dollar'}"
                                                     currencySymbol="${currencySym}"/>
                    </div>
                </div>

            </div>
        </div>
    </div>

    <!-- ===================================================================
         REVIEW FOOTER — quiet surface-card matching the page vocabulary
         (same pill eyebrow / sans-serif title / glass card as the rest)
         =================================================================== -->
    <spring:message code="manage.review.footer.eyebrow"  var="reviewEyebrow"/>
    <spring:message code="manage.review.footer.title"    var="reviewTitle"/>
    <%-- open: review can be left now · closed: rent ended without completing, no review will ever exist · pending: still in progress --%>
    <c:choose>
        <c:when test="${reviewWindowOpen}">
            <c:set var="reviewEmptyState" value="open"/>
        </c:when>
        <c:when test="${view.rentStatus.rejected or view.rentStatus.expired}">
            <c:set var="reviewEmptyState" value="closed"/>
        </c:when>
        <c:otherwise>
            <c:set var="reviewEmptyState" value="pending"/>
        </c:otherwise>
    </c:choose>
    <c:set var="reviewEmptyKey" value="manage.review.footer.empty.${view.viewerProvider ? 'provider' : 'renter'}.${reviewEmptyState}"/>
    <spring:message code="${reviewEmptyKey}"             var="reviewEmpty"/>
    <spring:message code="manage.review.footer.cta"      var="reviewCta"/>
    <spring:message code="manage.review.reply.form.label" var="replyFormLabel"/>
    <spring:message code="rent.review.reply.placeholder" var="replyPlaceholder"/>
    <spring:message code="reviews.form.charCount.suffix" var="charCountSuffix"/>
    <spring:message code="manage.review.reply.button"     var="replyButton"/>

    <c:set var="reviewState" value="${not empty reviewView ? 'filled' : 'empty'}"/>

    <section class="rent-review surface-card rent-review--${reviewState}" aria-labelledby="rentReviewTitle">

        <header class="rent-review__head">
            <span class="rent-review__eyebrow">
                <span class="rent-review__dot" aria-hidden="true"></span>
                <c:out value="${reviewEyebrow}"/>
            </span>
            <h3 id="rentReviewTitle" class="rent-review__title"><c:out value="${reviewTitle}"/></h3>
        </header>

        <c:choose>
            <c:when test="${not empty reviewView}">
                <%-- FILLED — unified review-card component --%>
                <paw:review-card review="${reviewView}" cssClass="review-card--flat"/>

                <%-- Reply form: shown only when the provider has not replied yet --%>
                <c:if test="${view.viewerProvider and empty reviewView.reply}">
                    <c:url var="replyActionUrl" value="/rents/${view.rentId}/review/reply"/>
                    <form:form modelAttribute="reviewReplyForm" action="${replyActionUrl}" method="post"
                               cssClass="rent-review__reply-form" novalidate="novalidate">
                        <form:label path="reply"><c:out value="${replyFormLabel}"/></form:label>
                        <div class="review-card-form__editor" data-char-wrap="">
                            <form:textarea path="reply"
                                           maxlength="${replyMaxLength}"
                                           rows="3"
                                           cssClass="form-control"
                                           placeholder="${replyPlaceholder}"
                                           data-char-input="true"/>
                            <span class="review-card-form__char-count" data-char-count aria-live="polite">
                                <span data-char-current>0</span>/<span data-char-max>${replyMaxLength}</span>
                            </span>
                        </div>
                        <form:errors path="reply" element="p" cssClass="formError"/>
                        <button type="submit" class="rent-review__cta">
                            <i class="bi bi-reply rent-review__cta-icon" aria-hidden="true"></i>
                            <c:out value="${replyButton}"/>
                        </button>
                    </form:form>
                </c:if>
            </c:when>

            <c:otherwise>
                <%-- EMPTY — soft hint + optional CTA --%>
                <div class="rent-review__empty">
                    <span class="rent-review__empty-stars" aria-hidden="true">
                        <c:forEach var="i" begin="1" end="5">
                            <i class="bi bi-star rent-review__star is-off"></i>
                        </c:forEach>
                    </span>
                    <p class="rent-review__empty-text"><c:out value="${reviewEmpty}"/></p>
                    <c:if test="${canReview}">
                        <c:url var="reviewFooterUrl" value="/rents/${view.rentId}/review"/>
                        <a href="${reviewFooterUrl}" class="rent-review__cta">
                            <i class="bi bi-pencil-square rent-review__cta-icon" aria-hidden="true"></i>
                            <c:out value="${reviewCta}"/>
                        </a>
                    </c:if>
                </div>
            </c:otherwise>
        </c:choose>
    </section>

</div>
</section>

<%-- ============================================================
     LIGHTBOX OVERLAY — sibling of all panels, so it's never hidden
     by a display:none parent. openPaymentLightbox() is defined in
     rent-action-panel.tag's <script> (always loaded with the tag).
     ============================================================ --%>
<c:if test="${not empty view.paymentImageId}">
    <spring:message code="manage.provider.proof.label" var="proofLightboxAlt"/>
    <spring:message code="carousel.close"              var="proofCloseLabel"/>
    <div id="payment-proof-lightbox" class="lightbox-overlay" onclick="closePaymentLightbox()">
        <button class="lightbox__close" onclick="closePaymentLightbox()" aria-label="${fn:escapeXml(proofCloseLabel)}">&times;</button>
        <img id="payment-proof-lightbox-img" class="lightbox__img" src="" alt="${fn:escapeXml(proofLightboxAlt)}" onclick="event.stopPropagation()"/>
    </div>
</c:if>

<spring:message code="carousel.close" var="reviewLightboxCloseLabel"/>
<spring:message code="carousel.prev"  var="reviewLightboxPrevLabel"/>
<spring:message code="carousel.next"  var="reviewLightboxNextLabel"/>
<span id="review-lightbox-close-label" hidden><c:out value="${reviewLightboxCloseLabel}"/></span>
<span id="review-lightbox-prev-label"  hidden><c:out value="${reviewLightboxPrevLabel}"/></span>
<span id="review-lightbox-next-label"  hidden><c:out value="${reviewLightboxNextLabel}"/></span>
<c:url var="reviewPhotosJsUrl" value="/assets/js/review-photos.js"/>
<script src="${reviewPhotosJsUrl}"></script>
<paw:footer></paw:footer>
<c:url var="rentManageJsUrl" value="/assets/js/rent-manage.js"/>
<script src="${rentManageJsUrl}"></script>
</body>
</html>
