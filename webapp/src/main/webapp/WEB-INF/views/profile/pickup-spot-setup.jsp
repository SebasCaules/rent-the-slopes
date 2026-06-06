<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>
<%@ taglib prefix="form" uri="http://www.springframework.org/tags/form" %>
<%@ taglib prefix="paw" tagdir="/WEB-INF/tags" %>

<c:url var="setupActionUrl" value="/profile/pickup-spots/setup" />
<c:url var="logoutUrl" value="/logout" />

<spring:message code="onboarding.pickupSpot.title"        var="pageTitle" />
<spring:message code="onboarding.pickupSpot.intro"        var="introMsg" />
<spring:message code="onboarding.pickupSpot.step"         var="stepLabel" />
<spring:message code="onboarding.pickupSpot.benefit1"     var="benefit1" />
<spring:message code="onboarding.pickupSpot.benefit2"     var="benefit2" />
<spring:message code="onboarding.pickupSpot.benefit3"     var="benefit3" />
<spring:message code="onboarding.pickupSpot.missing"      var="missingMsg" />
<spring:message code="onboarding.pickupSpot.formTitle"    var="formTitle" />
<spring:message code="onboarding.pickupSpot.formSubtitle" var="formSubtitle" />
<spring:message code="onboarding.pickupSpot.submit"       var="submitLabel" />
<spring:message code="onboarding.pickupSpot.descHelp"     var="descHelp" />
<spring:message code="onboarding.pickupSpot.descPlaceholder" var="descPlaceholder" />
<spring:message code="onboarding.pickupSpot.timeLabel"    var="timeLabel" />
<spring:message code="onboarding.pickupSpot.timeHelp"     var="timeHelp" />
<spring:message code="profile.pickupSpots.description.label" var="spotDescLabel" />
<spring:message code="profile.pickupSpots.from.label"     var="spotFromLabel" />
<spring:message code="profile.pickupSpots.to.label"       var="spotToLabel" />
<spring:message code="navbar.logout"                      var="logoutLabel" />

<!DOCTYPE html>
<html lang="${pageContext.response.locale}">
<head>
    <title><c:out value="${pageTitle}" /> — Rent The Slopes</title>
    <%@ include file="/WEB-INF/views/layout/head.jsp" %>
    <c:url var="publishCssUrl" value="/css/publish.css" />
    <link rel="stylesheet" href="${publishCssUrl}" />
    <c:url var="onboardingCssUrl" value="/css/onboarding.css" />
    <link rel="stylesheet" href="${onboardingCssUrl}" />
</head>

<body class="page-bg onboarding-page">

    <paw:auth-navbar />

    <main class="onboarding-shell">
        <div class="onboarding-card">

            <%-- ============ ASIDE: the "why" panel ============ --%>
            <aside class="onboarding-aside">
                <span class="onboarding-aside__peaks" aria-hidden="true"></span>

                <div class="onboarding-aside__content">
                    <div class="onboarding-aside__top">
                        <span class="onboarding-step">
                            <span class="onboarding-step__dot" aria-hidden="true"></span>
                            <c:out value="${stepLabel}" />
                        </span>
                        <span class="onboarding-emblem" aria-hidden="true">
                            <i class="bi bi-geo-alt-fill"></i>
                        </span>
                    </div>

                    <div class="onboarding-aside__head">
                        <paw:h1 text="${pageTitle}" cssClass="onboarding-aside__title" />
                        <%-- Plain <p> on purpose: <paw:p> emits the `text-body` class, which collides
                             with Bootstrap's .text-body color utility (!important = forced dark text),
                             unreadable on this dark panel. A plain <p> lets the white color rule win. --%>
                        <p class="onboarding-aside__intro"><c:out value="${introMsg}" /></p>
                    </div>

                    <ul class="onboarding-benefits">
                        <li class="onboarding-benefits__item">
                            <span class="onboarding-benefits__icon" aria-hidden="true"><i class="bi bi-check-lg"></i></span>
                            <span><c:out value="${benefit1}" /></span>
                        </li>
                        <li class="onboarding-benefits__item">
                            <span class="onboarding-benefits__icon" aria-hidden="true"><i class="bi bi-check-lg"></i></span>
                            <span><c:out value="${benefit2}" /></span>
                        </li>
                        <li class="onboarding-benefits__item">
                            <span class="onboarding-benefits__icon" aria-hidden="true"><i class="bi bi-check-lg"></i></span>
                            <span><c:out value="${benefit3}" /></span>
                        </li>
                    </ul>
                </div>
            </aside>

            <%-- ============ FORM PANEL: the single required action ============ --%>
            <section class="onboarding-form-panel">
                <div class="onboarding-form-panel__inner">

                    <div class="onboarding-form-head">
                        <paw:h2 text="${formTitle}" cssClass="onboarding-form-title" />
                        <p class="onboarding-form-sub"><c:out value="${formSubtitle}" /></p>
                    </div>

                    <c:if test="${not empty missingFields}">
                        <div class="onboarding-missing" role="status">
                            <span class="onboarding-missing__label">
                                <i class="bi bi-exclamation-circle" aria-hidden="true"></i>
                                <c:out value="${missingMsg}" />
                            </span>
                            <c:forEach var="field" items="${missingFields}">
                                <span class="onboarding-missing__chip">
                                    <spring:message code="${field.messageCode}" />
                                </span>
                            </c:forEach>
                        </div>
                    </c:if>

                    <form:form modelAttribute="pickupSpotForm" action="${setupActionUrl}" method="post" novalidate="novalidate">

                        <div class="onboarding-field">
                            <form:label path="description" cssClass="onboarding-field__label" for="setup-desc">
                                <c:out value="${spotDescLabel}" />
                            </form:label>
                            <form:input path="description" id="setup-desc" maxlength="200"
                                        placeholder="${descPlaceholder}"
                                        cssClass="form-control publish-field__control"
                                        cssErrorClass="form-control publish-field__control publish-field__control--error" />
                            <form:errors path="description" cssClass="publish-field__error" element="p" />
                            <p class="onboarding-field__help"><c:out value="${descHelp}" /></p>
                        </div>

                        <div class="onboarding-field">
                            <span class="onboarding-field__label"><c:out value="${timeLabel}" /></span>
                            <div class="profile-time-range" data-time-wheel-group>
                                <div class="profile-time-range__group">
                                    <span class="profile-time-range__caption"><c:out value="${spotFromLabel}" /></span>
                                    <paw:time-wheel wheelId="from" mode="time-input" hasTime="${not empty pickupSpotForm.availabilityFrom}">
                                        <form:input path="availabilityFrom" id="setup-from" type="time" cssClass="profile-tw-select"
                                                    data-wheel-time-input="true" aria-label="${spotFromLabel}" />
                                    </paw:time-wheel>
                                </div>
                                <div class="profile-time-range__divider" aria-hidden="true">
                                    <span class="profile-time-range__caption">&nbsp;</span>
                                    <span class="profile-time-range__arrow">→</span>
                                </div>
                                <div class="profile-time-range__group">
                                    <span class="profile-time-range__caption"><c:out value="${spotToLabel}" /></span>
                                    <paw:time-wheel wheelId="to" mode="time-input" hasTime="${not empty pickupSpotForm.availabilityTo}">
                                        <form:input path="availabilityTo" id="setup-to" type="time" cssClass="profile-tw-select"
                                                    data-wheel-time-input="true" aria-label="${spotToLabel}" />
                                    </paw:time-wheel>
                                </div>
                            </div>
                            <form:errors path="availabilityFrom" cssClass="publish-field__error" element="p" />
                            <form:errors path="availabilityTo" cssClass="publish-field__error" element="p" />
                            <p class="onboarding-field__help"><c:out value="${timeHelp}" /></p>
                        </div>

                        <button type="submit" class="btn btn-custom btn-primary-custom btn-md-custom w-100 onboarding-submit">
                            <c:out value="${submitLabel}" />
                        </button>
                    </form:form>

                    <form action="${logoutUrl}" method="post" class="onboarding-logout">
                        <button type="submit" class="btn btn-link">
                            <i class="bi bi-box-arrow-right" aria-hidden="true"></i>
                            <c:out value="${logoutLabel}" />
                        </button>
                    </form>

                </div>
            </section>

        </div>
    </main>

</body>
</html>
