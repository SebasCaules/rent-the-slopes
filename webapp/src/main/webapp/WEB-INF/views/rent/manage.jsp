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
    <c:url var="reviewsCssUrl" value="/css/reviews.css" />
    <link rel="stylesheet" href="${reviewsCssUrl}" />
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
        <c:choose>
            <c:when test="${view.viewerProvider and empty view.providerCbu}">
                <c:set var="tip2Key" value="manage.progress.tip.step2.approved.provider.noCbu"/>
            </c:when>
            <c:when test="${view.viewerProvider}">
                <c:set var="tip2Key" value="manage.progress.tip.step2.approved.provider"/>
            </c:when>
            <c:when test="${empty view.providerCbu}">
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

<spring:message code="manage.step1.panel.title"     var="step1PanelTitle"/>
<spring:message code="manage.step2.panel.title"     var="step2PanelTitle"/>
<spring:message code="manage.step3.panel.title"     var="step3PanelTitle"/>
<spring:message code="manage.step4.panel.title"     var="step4PanelTitle"/>
<spring:message code="manage.step2.panel.approved"  var="step2BadgeApproved"/>
<spring:message code="manage.step2.panel.rejected"  var="step2BadgeRejected"/>
<spring:message code="manage.step3.panel.proof"     var="step3ProofLabel"/>
<spring:message code="manage.step3.panel.no_proof"  var="step3NoProof"/>
<spring:message code="manage.step3.panel.cbu"       var="step3CbuLabel"/>
<spring:message code="manage.step4.panel.completed" var="step4Completed"/>
<spring:message code="manage.step4.panel.expired"   var="step4Expired"/>
<spring:message code="manage.step4.panel.cancelled" var="step4Cancelled"/>
<spring:message code="manage.step4.panel.review_cta" var="step4ReviewCta"/>
<spring:message code="manage.panel.back"            var="panelBackLabel"/>
<spring:message code="manage.step.select.aria"      var="stepSelectAria"/>

<%-- Active step index: which step is the "current" one (1-4). Used as default selection. --%>
<c:set var="activeStepIndex" value="${pStep1 == 'active' ? 1 : (pStep2 == 'active' ? 2 : (pStep3 == 'active' ? 3 : 4))}"/>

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
        <div class="col-12 col-lg-4">
            <c:if test="${not empty view.product and not empty view.currentPrice}">
                <paw:product-card
                        publication="${view.product}"
                        price="${view.currentPrice}"/>
            </c:if>
        </div>

        <!-- MIDDLE: Vertical stepper (clickable navigation) -->
        <div class="col-12 col-lg-2">
            <div class="rent-progress" role="tablist" aria-label="${fn:escapeXml(stepSelectAria)}">

                <!-- Step 1: Pedido -->
                <c:set var="step1Selectable" value="${pStep1 == 'done' or pStep1 == 'error' or pStep1 == 'active'}"/>
                <c:choose>
                    <c:when test="${step1Selectable}">
                        <button type="button"
                                class="rent-progress__step rent-progress__step--${pStep1} rent-progress__step--selectable${pStep1 == 'active' ? ' is-selected' : ''}"
                                data-panel-target="${pStep1 == 'active' ? 'default' : 'step1'}"
                                role="tab"
                                aria-selected="${pStep1 == 'active' ? 'true' : 'false'}">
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

                <div class="rent-progress__connector${not empty pConn1 ? ' rent-progress__connector--done' : ''}"></div>

                <!-- Step 2: Aprobación -->
                <c:set var="step2Selectable" value="${pStep2 == 'done' or pStep2 == 'error' or pStep2 == 'active'}"/>
                <c:choose>
                    <c:when test="${step2Selectable}">
                        <button type="button"
                                class="rent-progress__step rent-progress__step--${pStep2} rent-progress__step--selectable${pStep2 == 'active' ? ' is-selected' : ''}"
                                data-panel-target="${pStep2 == 'active' ? 'default' : 'step2'}"
                                role="tab"
                                aria-selected="${pStep2 == 'active' ? 'true' : 'false'}">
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

                <div class="rent-progress__connector${not empty pConn2 ? ' rent-progress__connector--done' : ''}"></div>

                <!-- Step 3: Pago / Comprobante -->
                <c:set var="step3Selectable" value="${pStep3 == 'done' or pStep3 == 'error' or pStep3 == 'active'}"/>
                <c:choose>
                    <c:when test="${step3Selectable}">
                        <button type="button"
                                class="rent-progress__step rent-progress__step--${pStep3} rent-progress__step--selectable${pStep3 == 'active' ? ' is-selected' : ''}"
                                data-panel-target="${pStep3 == 'active' ? 'default' : 'step3'}"
                                role="tab"
                                aria-selected="${pStep3 == 'active' ? 'true' : 'false'}">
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

                <div class="rent-progress__connector${not empty pConn3 ? ' rent-progress__connector--done' : ''}"></div>

                <!-- Step 4: Finalización -->
                <c:set var="step4Selectable" value="${pStep4 == 'done' or pStep4 == 'error' or pStep4 == 'active'}"/>
                <c:choose>
                    <c:when test="${step4Selectable}">
                        <button type="button"
                                class="rent-progress__step rent-progress__step--${pStep4} rent-progress__step--selectable${pStep4 == 'active' ? ' is-selected' : ''}"
                                data-panel-target="${pStep4 == 'active' ? 'default' : 'step4'}"
                                role="tab"
                                aria-selected="${pStep4 == 'active' ? 'true' : 'false'}">
                            <span class="rent-progress__node"
                                  data-bs-toggle="tooltip" data-bs-placement="right" title="${fn:escapeXml(tip4)}">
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

            </div>
        </div>

        <!-- RIGHT: Detail card (multi-panel — only one visible at a time) -->
        <div class="col-12 col-lg-6">
            <div class="surface-card rounded-4 p-3 p-md-4 shadow-sm h-100 rent-detail">

                <!-- ================== DEFAULT PANEL (action panel + info + booking) ================== -->
                <div class="rent-detail__panel" data-panel="default" role="tabpanel">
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

                    <c:choose>
                        <c:when test="${view.viewerProvider}">
                            <spring:message code="manage.renter.section"  var="personSection"/>
                            <spring:message code="manage.renter.fullName" var="fullNameLabel"/>
                            <spring:message code="manage.renter.email"    var="emailLabel"/>
                            <paw:h4 text="${personSection}" cssClass="mb-2"/>
                            <div class="row g-2 product-attributes-grid mb-3">
                                <div class="col-12 col-md-6">
                                    <paw:product-attribute label="${fullNameLabel}"
                                                           value="${view.renterFullName}"
                                                           iconClass="bi-person"/>
                                </div>
                                <div class="col-12 col-md-6">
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
                                <div class="col-12 col-md-6">
                                    <paw:product-attribute label="${fullNameLabel}"
                                                           value="${view.providerFullName}"
                                                           iconClass="bi-person"/>
                                </div>
                                <div class="col-12 col-md-6">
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
                                    <c:out value="${view.totalDays}"/>d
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

                <!-- ================== STEP 1 SNAPSHOT ================== -->
                <c:if test="${pStep1 == 'done' or pStep1 == 'error'}">
                    <div class="rent-detail__panel is-hidden" data-panel="step1" role="tabpanel" aria-hidden="true">
                        <div class="rent-detail__header">
                            <button type="button" class="rent-detail__back" data-panel-back>
                                <i class="bi bi-arrow-left" aria-hidden="true"></i>
                                <c:out value="${panelBackLabel}"/>
                            </button>
                            <paw:h4 text="${step1PanelTitle}" cssClass="mb-0"/>
                        </div>
                        <div class="rent-detail__snapshot">
                            <div class="rent-detail__snapshot-icon rent-detail__snapshot-icon--success">
                                <i class="bi bi-send-check-fill" aria-hidden="true"></i>
                            </div>
                            <p class="rent-detail__snapshot-text">
                                <spring:message code="manage.step1.panel.summary"
                                                arguments="${view.dateFrom},${view.dateTo},${view.totalDays}"/>
                            </p>
                            <div class="row g-2 mt-3 w-100">
                                <div class="col-12 col-md-6">
                                    <paw:product-attribute label="${fromLabel}"
                                                           value="${view.dateFrom}"
                                                           iconClass="bi-calendar"/>
                                </div>
                                <div class="col-12 col-md-6">
                                    <paw:product-attribute label="${toLabel}"
                                                           value="${view.dateTo}"
                                                           iconClass="bi-calendar"/>
                                </div>
                            </div>
                        </div>
                    </div>
                </c:if>

                <!-- ================== STEP 2 SNAPSHOT ================== -->
                <c:if test="${pStep2 == 'done' or pStep2 == 'error'}">
                    <div class="rent-detail__panel is-hidden" data-panel="step2" role="tabpanel" aria-hidden="true">
                        <div class="rent-detail__header">
                            <button type="button" class="rent-detail__back" data-panel-back>
                                <i class="bi bi-arrow-left" aria-hidden="true"></i>
                                <c:out value="${panelBackLabel}"/>
                            </button>
                            <paw:h4 text="${step2PanelTitle}" cssClass="mb-0"/>
                        </div>
                        <div class="rent-detail__snapshot">
                            <c:choose>
                                <c:when test="${pStep2 == 'done'}">
                                    <div class="rent-detail__snapshot-icon rent-detail__snapshot-icon--success">
                                        <i class="bi bi-check-circle-fill" aria-hidden="true"></i>
                                    </div>
                                    <p class="rent-detail__snapshot-text"><c:out value="${step2BadgeApproved}"/></p>
                                </c:when>
                                <c:otherwise>
                                    <div class="rent-detail__snapshot-icon rent-detail__snapshot-icon--danger">
                                        <i class="bi bi-x-circle-fill" aria-hidden="true"></i>
                                    </div>
                                    <p class="rent-detail__snapshot-text"><c:out value="${step2BadgeRejected}"/></p>
                                </c:otherwise>
                            </c:choose>
                        </div>
                    </div>
                </c:if>

                <!-- ================== STEP 3 SNAPSHOT (comprobante) ================== -->
                <c:if test="${pStep3 == 'done' or pStep3 == 'error'}">
                    <div class="rent-detail__panel is-hidden" data-panel="step3" role="tabpanel" aria-hidden="true">
                        <div class="rent-detail__header">
                            <button type="button" class="rent-detail__back" data-panel-back>
                                <i class="bi bi-arrow-left" aria-hidden="true"></i>
                                <c:out value="${panelBackLabel}"/>
                            </button>
                            <paw:h4 text="${step3PanelTitle}" cssClass="mb-0"/>
                        </div>
                        <div class="rent-detail__snapshot rent-detail__snapshot--stack">
                            <c:choose>
                                <c:when test="${not empty view.paymentImageId}">
                                    <span class="rent-detail__snapshot-label"><c:out value="${step3ProofLabel}"/></span>
                                    <img src="<c:url value='/images/${view.paymentImageId}'/>"
                                         alt="${fn:escapeXml(step3ProofLabel)}"
                                         class="rent-detail__snapshot-image"
                                         onclick="openPaymentLightbox(this.src)"/>
                                </c:when>
                                <c:otherwise>
                                    <div class="rent-detail__snapshot-icon rent-detail__snapshot-icon--muted">
                                        <i class="bi bi-receipt" aria-hidden="true"></i>
                                    </div>
                                    <p class="rent-detail__snapshot-text"><c:out value="${step3NoProof}"/></p>
                                </c:otherwise>
                            </c:choose>
                            <c:if test="${not empty view.providerCbu}">
                                <div class="mt-3 w-100 text-center">
                                    <span class="rent-detail__snapshot-label"><c:out value="${step3CbuLabel}"/></span>
                                    <div class="renter-email-chip mx-auto mt-2">
                                        <span class="renter-email-chip__link renter-email-chip__link--sm">
                                            <c:out value="${view.providerCbu}"/>
                                        </span>
                                        <button type="button" class="btn-copy-email renter-email-chip__copy"
                                                data-email="<c:out value='${view.providerCbu}'/>"
                                                title="<spring:message code='manage.copy.cbu'/>">
                                            <i class="bi bi-clipboard"></i>
                                        </button>
                                    </div>
                                </div>
                            </c:if>
                        </div>
                    </div>
                </c:if>

                <!-- ================== STEP 4 SNAPSHOT ================== -->
                <c:if test="${pStep4 == 'done' or pStep4 == 'error'}">
                    <div class="rent-detail__panel is-hidden" data-panel="step4" role="tabpanel" aria-hidden="true">
                        <div class="rent-detail__header">
                            <button type="button" class="rent-detail__back" data-panel-back>
                                <i class="bi bi-arrow-left" aria-hidden="true"></i>
                                <c:out value="${panelBackLabel}"/>
                            </button>
                            <paw:h4 text="${step4PanelTitle}" cssClass="mb-0"/>
                        </div>
                        <div class="rent-detail__snapshot">
                            <c:choose>
                                <c:when test="${view.rentStatus == 'PAYMENT_ACCEPTED'}">
                                    <div class="rent-detail__snapshot-icon rent-detail__snapshot-icon--success">
                                        <i class="bi bi-check-circle-fill" aria-hidden="true"></i>
                                    </div>
                                    <p class="rent-detail__snapshot-text"><c:out value="${step4Completed}"/></p>
                                </c:when>
                                <c:when test="${view.rentStatus == 'EXPIRED'
                                             or view.rentStatus == 'PAYMENT_EXPIRED'
                                             or view.rentStatus == 'PAYMENT_ACCEPTANCE_EXPIRED'}">
                                    <div class="rent-detail__snapshot-icon rent-detail__snapshot-icon--danger">
                                        <i class="bi bi-clock-history" aria-hidden="true"></i>
                                    </div>
                                    <p class="rent-detail__snapshot-text"><c:out value="${step4Expired}"/></p>
                                </c:when>
                                <c:otherwise>
                                    <div class="rent-detail__snapshot-icon rent-detail__snapshot-icon--danger">
                                        <i class="bi bi-x-circle-fill" aria-hidden="true"></i>
                                    </div>
                                    <p class="rent-detail__snapshot-text"><c:out value="${step4Cancelled}"/></p>
                                </c:otherwise>
                            </c:choose>
                            <c:if test="${canReview}">
                                <c:url var="step4ReviewUrl" value="/rents/${view.rentId}/review"/>
                                <div class="mt-3">
                                    <paw:button text="${step4ReviewCta}" variant="primary" href="${step4ReviewUrl}"/>
                                </div>
                            </c:if>
                        </div>
                    </div>
                </c:if>

            </div>
        </div>
    </div>

    <!-- ===================================================================
         REVIEW FOOTER (full width, debajo del row principal)
         =================================================================== -->
    <hr class="product-detail__divider my-4"/>
    <section class="rent-review-footer">
        <spring:message code="manage.review.footer.title" var="reviewFooterTitle"/>
        <spring:message code="manage.review.footer.empty" var="reviewFooterEmpty"/>
        <spring:message code="manage.review.footer.cta"   var="reviewFooterCta"/>
        <paw:h3 text="${reviewFooterTitle}" cssClass="mb-3"/>
        <c:choose>
            <c:when test="${not empty reviewView}">
                <div class="review-card">
                    <div class="review-card__header">
                        <div class="review-card__meta">
                            <span class="review-card__author">
                                <c:out value="${reviewView.reviewer.name}"/> <c:out value="${reviewView.reviewer.surname}"/>
                            </span>
                            <span class="review-card__date"><c:out value="${reviewView.createdAtFormatted}"/></span>
                        </div>
                        <div class="review-card__stars" aria-label="${reviewView.rating}/5">
                            <c:forEach var="i" begin="1" end="5">
                                <i class="bi ${i le reviewView.rating ? 'bi-star-fill' : 'bi-star'} review-star ${i le reviewView.rating ? 'review-star--filled' : 'review-star--empty'}"></i>
                            </c:forEach>
                        </div>
                    </div>
                    <c:if test="${not empty reviewView.comment}">
                        <p class="review-card__comment"><c:out value="${reviewView.comment}"/></p>
                    </c:if>
                </div>
            </c:when>
            <c:otherwise>
                <div class="rent-review-footer__empty">
                    <i class="bi bi-chat-square-text" aria-hidden="true"></i>
                    <p class="mb-0"><c:out value="${reviewFooterEmpty}"/></p>
                    <c:if test="${canReview}">
                        <c:url var="reviewFooterUrl" value="/rents/${view.rentId}/review"/>
                        <paw:button text="${reviewFooterCta}" variant="primary" href="${reviewFooterUrl}" cssClass="mt-2"/>
                    </c:if>
                </div>
            </c:otherwise>
        </c:choose>
    </section>

</div>
</section>

<script>
(function () {
    document.addEventListener('DOMContentLoaded', function () {
        // Tooltips on progress nodes
        document.querySelectorAll('.rent-progress__node[data-bs-toggle="tooltip"]').forEach(function (el) {
            new bootstrap.Tooltip(el, { trigger: 'hover focus', boundary: 'window' });
        });

        var detail = document.querySelector('.rent-detail');
        if (!detail) return;
        var panels = detail.querySelectorAll('.rent-detail__panel');
        var stepBtns = document.querySelectorAll('.rent-progress__step--selectable');

        function showPanel(target) {
            panels.forEach(function (p) {
                var matches = p.getAttribute('data-panel') === target;
                p.classList.toggle('is-hidden', !matches);
                p.setAttribute('aria-hidden', matches ? 'false' : 'true');
            });
            stepBtns.forEach(function (btn) {
                var matches = btn.getAttribute('data-panel-target') === target;
                btn.classList.toggle('is-selected', matches);
                btn.setAttribute('aria-selected', matches ? 'true' : 'false');
            });
        }

        stepBtns.forEach(function (btn) {
            btn.addEventListener('click', function () {
                var target = btn.getAttribute('data-panel-target');
                if (!target) return;
                showPanel(target);
            });
        });

        detail.querySelectorAll('[data-panel-back]').forEach(function (btn) {
            btn.addEventListener('click', function () {
                showPanel('default');
            });
        });
    });
}());
</script>

<paw:footer></paw:footer>
</body>
</html>
