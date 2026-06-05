<%@ taglib prefix="c"      uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fn"     uri="http://java.sun.com/jsp/jstl/functions" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>
<%@ taglib prefix="form"   uri="http://www.springframework.org/tags/form" %>
<%@ taglib prefix="paw"    tagdir="/WEB-INF/tags" %>
<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<!DOCTYPE html>
<html lang="es">
<head>
    <%@ include file="/WEB-INF/views/layout/head.jsp" %>
    <c:choose>
        <c:when test="${view.historical}">
            <spring:message code="manage.title.final" var="pageTitle"/>
        </c:when>
        <c:otherwise>
            <spring:message code="manage.title" var="pageTitle"/>
        </c:otherwise>
    </c:choose>
    <title><c:out value="${pageTitle}"/> — Rent The Slopes</title>
    <c:url var="reviewsCssUrl" value="/css/reviews.css"/>
    <link rel="stylesheet" href="${reviewsCssUrl}"/>
</head>
<body class="page-bg">

<paw:navbar />

<section class="section-secondary ">

<c:if test="${not empty reviewSent}">
    <spring:message code="reviews.form.sent.title" var="reviewSentTitle"/>
    <span class="d-none rts-flash" data-type="success"><c:out value="${reviewSentTitle}"/></span>
</c:if>

<%-- Progress bar: node and connector states are computed in the service. --%>
<c:set var="rentStatus" value="${view.rentStatus}"/>
<spring:message code="manage.progress.step1" var="progressStep1"/>
<spring:message code="manage.progress.step2" var="progressStep2"/>
<spring:message code="manage.progress.step3" var="progressStep3"/>
<spring:message code="manage.progress.step4" var="progressStep4"/>
<c:set var="pStep1" value="${view.progressNodes[0]}"/>
<c:set var="pStep2" value="${view.progressNodes[1]}"/>
<c:set var="pStep3" value="${view.progressNodes[2]}"/>
<c:set var="pStep4" value="${view.progressNodes[3]}"/>
<c:set var="pConn1" value="${view.progressConnectors[0]}"/>
<c:set var="pConn2" value="${view.progressConnectors[1]}"/>
<c:set var="pConn3" value="${view.progressConnectors[2]}"/>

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
        <c:set var="tip2Key" value="${view.viewerProvider ? 'manage.progress.tip.step2.approved.provider' : 'manage.progress.tip.step2.approved.renter'}"/>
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
        <spring:message code="manage.progress.tip.step4.completed" var="tip4"/>
    </c:when>
    <c:when test="${view.rentStatus == 'EXPIRED'
                 or view.rentStatus == 'PAYMENT_EXPIRED'
                 or view.rentStatus == 'PAYMENT_ACCEPTANCE_EXPIRED'}">
        <spring:message code="manage.progress.tip.step4.expired" var="tip4"/>
    </c:when>
    <c:when test="${view.rentStatus == 'PAYMENT_CANCELLED'}">
        <spring:message code="manage.progress.tip.step4.error" var="tip4"/>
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
    <c:when test="${view.rentStatus == 'RETURNED'}">
        <spring:message code="manage.progress.tip.step5.returned" var="tip5"/>
    </c:when>
    <c:otherwise><c:set var="tip5" value=""/></c:otherwise>
</c:choose>

<spring:message code="manage.step1.panel.title"     var="step1PanelTitle"/>
<spring:message code="manage.step2.panel.title"     var="step2PanelTitle"/>
<spring:message code="manage.step3.panel.title"     var="step3PanelTitle"/>
<spring:message code="manage.step4.panel.title"     var="step4PanelTitle"/>
<spring:message code="manage.step5.panel.returned"  var="step5Returned"/>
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

<%-- Active step index (1-4): the step whose panel is the default visible one.
     PENDING→1, APPROVED→2, PAYMENT_PENDING→3, anything else→4 (terminal/error states). --%>
<c:choose>
    <c:when test="${pStep1 == 'active'}"><c:set var="activeStepIndex" value="1"/></c:when>
    <c:when test="${pStep2 == 'active' or pStep2 == 'error'}"><c:set var="activeStepIndex" value="2"/></c:when>
    <c:when test="${pStep3 == 'active' or pStep3 == 'error'}"><c:set var="activeStepIndex" value="3"/></c:when>
    <c:when test="${pStep4 == 'active' or pStep4 == 'error'}"><c:set var="activeStepIndex" value="4"/></c:when>
    <c:otherwise><c:set var="activeStepIndex" value="5"/></c:otherwise>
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
                <spring:message code="manage.subtitle" var="manageSubtitle"/>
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

<div class="container pt-3">
    <div class="rent-progress">
        <div class="rent-progress__step rent-progress__step--${pStep1}">
            <div class="rent-progress__node"
                 data-bs-toggle="tooltip" data-bs-placement="bottom" title="${fn:escapeXml(tip1)}">
        <!-- Vertical stepper (clickable navigation) -->
        <div class="col-12 col-lg-4 d-flex rent-manage__stepper-col">
            <div class="rent-progress" role="tablist" aria-label="${fn:escapeXml(stepSelectAria)}">

                <!-- Step 1: Pedido -->
                <c:set var="step1Selectable" value="${pStep1 == 'done' or pStep1 == 'error' or pStep1 == 'active'}"/>
                <c:choose>
                    <c:when test="${pStep1 == 'done'}"><i class="bi bi-check-lg" aria-hidden="true"></i></c:when>
                    <c:when test="${pStep1 == 'error'}"><i class="bi bi-x-lg" aria-hidden="true"></i></c:when>
                    <c:otherwise>1</c:otherwise>
                </c:choose>
            </div>
            <span class="rent-progress__label"><c:out value="${progressStep1}"/></span>
        </div>
        <div class="rent-progress__connector${not empty pConn1 ? ' rent-progress__connector--done' : ''}"></div>
        <div class="rent-progress__step rent-progress__step--${pStep2}">
            <div class="rent-progress__node"
                 <c:if test="${not empty tip2}">data-bs-toggle="tooltip" data-bs-placement="bottom" title="${fn:escapeXml(tip2)}"</c:if>>
                <c:choose>
                    <c:when test="${pStep2 == 'done'}"><i class="bi bi-check-lg" aria-hidden="true"></i></c:when>
                    <c:when test="${pStep2 == 'error'}"><i class="bi bi-x-lg" aria-hidden="true"></i></c:when>
                    <c:otherwise>2</c:otherwise>
                </c:choose>
            </div>
            <span class="rent-progress__label"><c:out value="${progressStep2}"/></span>
        </div>
        <div class="rent-progress__connector${not empty pConn2 ? ' rent-progress__connector--done' : ''}"></div>
        <div class="rent-progress__step rent-progress__step--${pStep3}">
            <div class="rent-progress__node"
                 <c:if test="${not empty tip3}">data-bs-toggle="tooltip" data-bs-placement="bottom" title="${fn:escapeXml(tip3)}"</c:if>>
                <c:choose>
                    <c:when test="${pStep3 == 'done'}"><i class="bi bi-check-lg" aria-hidden="true"></i></c:when>
                    <c:when test="${pStep3 == 'error'}"><i class="bi bi-x-lg" aria-hidden="true"></i></c:when>
                    <c:otherwise>3</c:otherwise>
                </c:choose>
            </div>
            <span class="rent-progress__label"><c:out value="${progressStep3}"/></span>
        </div>
        <div class="rent-progress__connector${not empty pConn3 ? ' rent-progress__connector--done' : ''}"></div>
        <div class="rent-progress__step rent-progress__step--${pStep4}">
            <div class="rent-progress__node"
                 data-bs-toggle="tooltip" data-bs-placement="bottom" title="${fn:escapeXml(tip4)}">
                <c:choose>
                    <c:when test="${pStep4 == 'done'}"><i class="bi bi-check-lg" aria-hidden="true"></i></c:when>
                    <c:when test="${pStep4 == 'error'}"><i class="bi bi-x-lg" aria-hidden="true"></i></c:when>
                    <c:otherwise>4</c:otherwise>
                </c:choose>
            </div>
            <span class="rent-progress__label"><c:out value="${progressStep4}"/></span>
        </div>
    </div>
</div>
<script>
document.addEventListener('DOMContentLoaded', function () {
    if (!window.bootstrap) return;
    document.querySelectorAll('.rent-progress__node[data-bs-toggle="tooltip"]').forEach(function (el) {
        new bootstrap.Tooltip(el, { trigger: 'hover focus', boundary: 'window' });
    });
});
</script>

                <div class="rent-progress__connector${not empty pConn4 ? ' rent-progress__connector--done' : ''}"></div>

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
                                        providerAvailability="${view.providerAvailability}"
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
                                        providerAvailability="${view.providerAvailability}"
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

<div class="container">

    <div class="mb-3">
        <c:choose>
            <c:when test="${view.historical}">
                <spring:message code="manage.title.final"    var="manageTitle"/>
                <spring:message code="manage.subtitle.final" var="manageSubtitle"/>
            </c:when>
            <c:otherwise>
                <spring:message code="manage.title"    var="manageTitle"/>
                <spring:message code="manage.subtitle" var="manageSubtitle"/>
            </c:otherwise>
        </c:choose>
        <paw:h1 text="${manageTitle}" cssClass="mb-2"/>
        <paw:p text="${manageSubtitle}" color="slate-600"/>
    </div>

    <div class="row g-4 align-items-stretch">

        <!-- LEFT: Product card -->
        <div class="col-12 col-lg-5">
            <c:if test="${not empty view.product and not empty view.currentPrice}">
                <paw:product-card
                        publication="${view.product}"
                        price="${view.currentPrice}"/>
            </c:if>
        </div>

        <!-- RIGHT: Details card -->
        <div class="col-12 col-lg-7">
            <div class="surface-card rounded-4 p-3 p-md-4 shadow-sm h-100">

                <%-- ======================================================
                     ACTION AREA: depends on isProvider + rentStatus
                     ====================================================== --%>
                <paw:rent-action-panel
                        rentId="${view.rentId}"
                        isProvider="${view.viewerProvider}"
                        rentStatus="${view.rentStatus}"
                        paymentImageId="${view.paymentImageId}"
                        renterEmail="${view.renterEmail}"
                        providerEmail="${view.providerEmail}"
                        providerCbu="${view.providerCbu}"
                        providerAvailability="${view.providerAvailability}"
                        responded="${responded}"
                        canReview="${canReview}"/>

                <hr class="product-detail__divider my-4"/>

                <%-- INFO SECTIONS: provider sees renter data; renter sees provider data --%>
                <c:choose>
                    <c:when test="${view.viewerProvider}">
                        <spring:message code="manage.renter.section"  var="personSection"/>
                        <spring:message code="manage.renter.fullName" var="fullNameLabel"/>
                        <spring:message code="manage.renter.email"    var="emailLabel"/>
                        <paw:h4 text="${personSection}" cssClass="mb-2"/>
                        <div class="row g-2 product-attributes-grid mb-3">
                            <div class="col-6">
                                <paw:product-attribute label="${fullNameLabel}"
                                                       value="${view.renterFullName}"
                                                       iconClass="bi-person"/>
                            </div>
                            <div class="col-6">
                                <div class="product-attribute">
                                    <span class="product-attribute__icon" aria-hidden="true"><i class="bi bi-envelope"></i></span>
                                    <span class="product-attribute__text">
                                        <span class="product-attribute__label"><c:out value="${emailLabel}"/></span>
                                        <span class="product-attribute__value"><c:out value="${view.renterEmail}"/></span>
                                    </span>
                                    <button type="button" class="btn-copy-email product-attribute__copy-btn"
                                            data-email="<c:out value='${view.renterEmail}'/>"
                                            title="<spring:message code='manage.copy.email'/>">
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
                            <div class="col-6">
                                <paw:product-attribute label="${fullNameLabel}"
                                                       value="${view.providerFullName}"
                                                       iconClass="bi-person"/>
                            </div>
                            <div class="col-6">
                                <div class="product-attribute">
                                    <span class="product-attribute__icon" aria-hidden="true"><i class="bi bi-envelope"></i></span>
                                    <span class="product-attribute__text">
                                        <span class="product-attribute__label"><c:out value="${emailLabel}"/></span>
                                        <span class="product-attribute__value"><c:out value="${view.providerEmail}"/></span>
                                    </span>
                                    <button type="button" class="btn-copy-email product-attribute__copy-btn"
                                            data-email="<c:out value='${view.providerEmail}'/>"
                                            title="<spring:message code='manage.copy.email'/>">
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

                <!-- BOOKING DETAILS -->
                <spring:message code="manage.booking.section" var="bookingSection"/>
                <spring:message code="manage.booking.from"    var="fromLabel"/>
                <spring:message code="manage.booking.to"      var="toLabel"/>
                <spring:message code="manage.price.perDay"    var="perDayLabel"/>
                <spring:message code="manage.price.totalDays" var="totalDaysLabel"/>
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
                                                     currencySymbol="${not empty view.currentPrice ? view.currentPrice.currency.symbol : '$'}"/>
                    </div>
                </div>
            </div>
        </div>
    </div>

    <%-- REVIEW SECTION: shown once the renter submitted a review. Visible to both renter and provider. --%>
    <c:if test="${not empty reviewView}">
        <c:if test="${not empty replySent}">
            <spring:message code="manage.review.reply.sent.title" var="replySentTitle"/>
            <span class="d-none rts-flash" data-type="success"><c:out value="${replySentTitle}"/></span>
        </c:if>
        <hr class="my-4"/>
        <c:choose>
            <c:when test="${view.viewerProvider}">
                <spring:message code="manage.review.section.provider" var="reviewSectionTitle"/>
            </c:when>
            <c:otherwise>
                <spring:message code="manage.review.section.renter" var="reviewSectionTitle"/>
            </c:otherwise>
        </c:choose>
        <paw:h4 text="${reviewSectionTitle}" cssClass="mb-3"/>
        <div class="review-list mb-4">
            <paw:review-card review="${reviewView}"/>
        </div>
        <c:if test="${view.viewerProvider and empty reviewView.reply}">
            <spring:message code="manage.review.reply.form.label"  var="replyFormLabel"/>
            <spring:message code="manage.review.reply.placeholder" var="replyPlaceholder"/>
            <c:url var="replyActionUrl" value="/rents/${view.rentId}/review/reply"/>
            <form:form modelAttribute="reviewReplyForm"
                       action="${replyActionUrl}" method="post"
                       cssClass="mt-1">
                <paw:h4 text="${replyFormLabel}" cssClass="mb-2"/>
                <form:textarea path="reply"
                               cssClass="form-control mb-2"
                               placeholder="${replyPlaceholder}"
                               maxlength="${replyMaxLength}"
                               rows="3"/>
                <form:errors path="reply" cssClass="text-danger small d-block mb-2" element="span"/>
                <button type="submit" class="btn btn-primary btn-sm">
                    <spring:message code="manage.review.reply.button"/>
                </button>
            </form:form>
        </c:if>
    </c:if>

</div>
</section>
<paw:footer></paw:footer>
<c:if test="${not empty reviewView}">
    <c:url var="reviewPhotosJsUrl" value="/assets/js/review-photos.js"/>
    <script src="${reviewPhotosJsUrl}"></script>
</c:if>
</body>
</html>
