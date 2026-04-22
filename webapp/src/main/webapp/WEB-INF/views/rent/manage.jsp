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
    <title>${pageTitle} — Rent The Slopes</title>
</head>
<body class="page-bg">
<script src="https://cdn.jsdelivr.net/npm/bootstrap@5.3.8/dist/js/bootstrap.bundle.min.js"></script>

<paw:navbar />

<section class="section-secondary ">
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
            <c:if test="${not empty product and not empty cardPrice}">
                <paw:product-card
                        publication="${product}"
                        price="${cardPrice}"/>
            </c:if>
        </div>

        <!-- RIGHT: Details card -->
        <div class="col-12 col-lg-7">
            <div class="surface-card rounded-4 p-3 p-md-4 shadow-sm h-100">

                <%-- ======================================================
                     ACTION AREA: depends on isProvider + rentStatus
                     ====================================================== --%>
                <paw:rent-action-panel
                        rentId="${rentId}"
                        isProvider="${isProvider}"
                        rentStatus="${rentStatus}"
                        paymentImageId="${paymentImageId}"
                        renterEmail="${renterEmail}"
                        providerEmail="${providerEmail}"
                        providerCbu="${providerCbu}"
                        providerAvailability="${providerAvailability}"
                        responded="${responded}"/>

                <hr class="product-detail__divider my-4"/>

                <%-- INFO SECTIONS: provider sees renter data; renter sees provider data --%>
                <c:choose>
                    <c:when test="${isProvider}">
                        <spring:message code="manage.renter.section"  var="personSection"/>
                        <spring:message code="manage.renter.fullName" var="fullNameLabel"/>
                        <spring:message code="manage.renter.email"    var="emailLabel"/>
                        <paw:h4 text="${personSection}" cssClass="mb-2"/>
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
                        <c:if test="${rentStatus == 'APPROVED'}">
                            <div class="d-flex justify-content-center mb-2">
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
                        </c:if>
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
                                                       value="${providerName} ${providerSurname}"
                                                       iconClass="bi-person"/>
                            </div>
                            <div class="col-6">
                                <paw:product-attribute label="${emailLabel}"
                                                       value="${providerEmail}"
                                                       iconClass="bi-envelope"/>
                            </div>
                            <c:if test="${not empty providerAddress}">
                                <div class="col-12">
                                    <paw:product-attribute label="${addressLabel}"
                                                           value="${providerAddress}"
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
<paw:footer></paw:footer>
</body>
</html>
