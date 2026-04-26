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
    <spring:message code="manage.title" var="pageTitle"/>
    <title><c:out value="${pageTitle}"/> — Rent The Slopes</title>
</head>
<body class="page-bg">
<script src="https://cdn.jsdelivr.net/npm/bootstrap@5.3.8/dist/js/bootstrap.bundle.min.js"></script>

<paw:navbar />

<section class="section-secondary ">

<%-- Progress bar: determine node states from rentStatus --%>
<spring:message code="manage.progress.step1" var="progressStep1"/>
<spring:message code="manage.progress.step2" var="progressStep2"/>
<spring:message code="manage.progress.step3" var="progressStep3"/>
<spring:message code="manage.progress.step4" var="progressStep4"/>
<c:set var="pStep1" value="future"/>
<c:set var="pStep2" value="future"/>
<c:set var="pStep3" value="future"/>
<c:set var="pStep4" value="future"/>
<c:set var="pConn1" value=""/>
<c:set var="pConn2" value=""/>
<c:set var="pConn3" value=""/>
<c:choose>
    <c:when test="${view.rentStatus == 'PENDING'}">
        <c:set var="pStep1" value="active"/>
    </c:when>
    <c:when test="${view.rentStatus == 'APPROVED'}">
        <c:set var="pStep1" value="done"/> <c:set var="pConn1" value="done"/>
        <c:set var="pStep2" value="active"/>
    </c:when>
    <c:when test="${view.rentStatus == 'PAYMENT_PENDING'}">
        <c:set var="pStep1" value="done"/> <c:set var="pConn1" value="done"/>
        <c:set var="pStep2" value="done"/> <c:set var="pConn2" value="done"/>
        <c:set var="pStep3" value="active"/>
    </c:when>
    <c:when test="${view.rentStatus == 'PAYMENT_ACCEPTED' or rentStatus == 'EXPIRED'}">
        <c:set var="pStep1" value="done"/> <c:set var="pConn1" value="done"/>
        <c:set var="pStep2" value="done"/> <c:set var="pConn2" value="done"/>
        <c:set var="pStep3" value="done"/> <c:set var="pConn3" value="done"/>
        <c:set var="pStep4" value="done"/>
    </c:when>
    <c:when test="${view.rentStatus == 'REJECTED'}">
        <c:set var="pStep1" value="done"/> <c:set var="pConn1" value="done"/>
        <c:set var="pStep2" value="error"/>
    </c:when>
    <c:when test="${view.rentStatus == 'CANCELLED'}">
        <c:set var="pStep1" value="done"/> <c:set var="pConn1" value="done"/>
        <c:set var="pStep2" value="done"/> <c:set var="pConn2" value="done"/>
        <c:set var="pStep3" value="error"/>
    </c:when>
    <c:when test="${view.rentStatus == 'PAYMENT_CANCELLED' or rentStatus == 'PAYMENT_EXPIRED'}">
        <c:set var="pStep1" value="done"/> <c:set var="pConn1" value="done"/>
        <c:set var="pStep2" value="done"/> <c:set var="pConn2" value="done"/>
        <c:set var="pStep3" value="done"/> <c:set var="pConn3" value="done"/>
        <c:set var="pStep4" value="error"/>
    </c:when>
</c:choose>

<%-- Compute tooltip per step (context-aware: isProvider + rentStatus) --%>
<c:choose>
    <c:when test="${view.rentStatus == 'PENDING'}">
        <spring:message code="${isProvider ? 'manage.progress.tip.step1.pending.provider' : 'manage.progress.tip.step1.pending.renter'}" var="tip1"/>
    </c:when>
    <c:otherwise>
        <spring:message code="manage.progress.tip.step1.done" var="tip1"/>
    </c:otherwise>
</c:choose>
<c:choose>
    <c:when test="${view.rentStatus == 'APPROVED'}">
        <spring:message code="${isProvider ? 'manage.progress.tip.step2.approved.provider' : 'manage.progress.tip.step2.approved.renter'}" var="tip2"/>
    </c:when>
    <c:when test="${view.rentStatus == 'REJECTED'}">
        <spring:message code="${isProvider ? 'manage.progress.tip.step2.rejected.provider' : 'manage.progress.tip.step2.rejected.renter'}" var="tip2"/>
    </c:when>
    <c:when test="${pStep2 == 'done'}">
        <spring:message code="manage.progress.tip.step2.done" var="tip2"/>
    </c:when>
    <c:otherwise><c:set var="tip2" value=""/></c:otherwise>
</c:choose>
<c:choose>
    <c:when test="${view.rentStatus == 'PAYMENT_PENDING'}">
        <spring:message code="${isProvider ? 'manage.progress.tip.step3.payment_pending.provider' : 'manage.progress.tip.step3.payment_pending.renter'}" var="tip3"/>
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
    <c:when test="${view.rentStatus == 'EXPIRED'}">
        <spring:message code="manage.progress.tip.step4.expired" var="tip4"/>
    </c:when>
    <c:when test="${view.rentStatus == 'PAYMENT_CANCELLED' or rentStatus == 'PAYMENT_EXPIRED'}">
        <spring:message code="manage.progress.tip.step4.error" var="tip4"/>
    </c:when>
    <c:otherwise>
        <spring:message code="manage.progress.tip.step4.future" var="tip4"/>
    </c:otherwise>
</c:choose>

<div class="container pt-3">
    <div class="rent-progress">
        <div class="rent-progress__step rent-progress__step--${pStep1}">
            <div class="rent-progress__node"
                 data-bs-toggle="tooltip" data-bs-placement="bottom" title="${fn:escapeXml(tip1)}">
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
    document.querySelectorAll('.rent-progress__node[data-bs-toggle="tooltip"]').forEach(function (el) {
        new bootstrap.Tooltip(el, { trigger: 'hover focus', boundary: 'window' });
    });
});
</script>

<div class="container">

    <div class="mb-3">
        <spring:message code="manage.title"    var="manageTitle"/>
        <spring:message code="manage.subtitle" var="manageSubtitle"/>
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
                        renterEmail="${view.renter.email}"
                        providerEmail="${view.provider.email}"
                        providerCbu="${view.provider.cbu}"
                        providerAvailability="${view.providerAvailability}"
                        responded="${responded}"/>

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
                                                       value="${view.renter.name} ${view.renter.surname}"
                                                       iconClass="bi-person"/>
                            </div>
                            <div class="col-6">
                                <div class="product-attribute">
                                    <span class="product-attribute__icon" aria-hidden="true"><i class="bi bi-envelope"></i></span>
                                    <span class="product-attribute__text">
                                        <span class="product-attribute__label"><c:out value="${emailLabel}"/></span>
                                        <span class="product-attribute__value"><c:out value="${view.renter.email}"/></span>
                                    </span>
                                    <button type="button" class="btn-copy-email product-attribute__copy-btn"
                                            data-email="<c:out value='${view.renter.email}'/>"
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
                                                       value="${view.provider.name} ${view.provider.surname}"
                                                       iconClass="bi-person"/>
                            </div>
                            <div class="col-6">
                                <div class="product-attribute">
                                    <span class="product-attribute__icon" aria-hidden="true"><i class="bi bi-envelope"></i></span>
                                    <span class="product-attribute__text">
                                        <span class="product-attribute__label"><c:out value="${emailLabel}"/></span>
                                        <span class="product-attribute__value"><c:out value="${view.provider.email}"/></span>
                                    </span>
                                    <button type="button" class="btn-copy-email product-attribute__copy-btn"
                                            data-email="<c:out value='${view.provider.email}'/>"
                                            title="<spring:message code='manage.copy.email'/>">
                                        <i class="bi bi-clipboard"></i>
                                    </button>
                                </div>
                            </div>
                            <c:if test="${not empty providerAddress}">
                                <div class="col-12">
                                    <paw:product-attribute label="${addressLabel}"
                                                           value="${view.provider.address}"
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
                                                     iconClass="${not empty product and product.currentPrice.currency.name() == 'EUR' ? 'bi-currency-euro' : 'bi-currency-dollar'}"
                                                     currencySymbol="${not empty product ? product.currentPrice.currency.symbol : '$'}"/>
                    </div>
                </div>
            </div>
        </div>
    </div>

</div>
</section>
<paw:footer></paw:footer>
</body>
</html>
