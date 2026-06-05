<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>
<%@ taglib prefix="form" uri="http://www.springframework.org/tags/form" %>
<%@ taglib prefix="paw" tagdir="/WEB-INF/tags" %>

<c:url var="setupActionUrl" value="/profile/pickup-spots/setup" />
<c:url var="logoutUrl" value="/logout" />

<spring:message code="onboarding.pickupSpot.title"  var="pageTitle" />
<spring:message code="onboarding.pickupSpot.intro"  var="introMsg" />
<spring:message code="onboarding.pickupSpot.missing" var="missingMsg" />
<spring:message code="onboarding.pickupSpot.submit" var="submitLabel" />
<spring:message code="profile.pickupSpots.description.label" var="spotDescLabel" />
<spring:message code="profile.pickupSpots.from.label" var="spotFromLabel" />
<spring:message code="profile.pickupSpots.to.label" var="spotToLabel" />
<spring:message code="navbar.logout" var="logoutLabel" />

<!DOCTYPE html>
<html lang="${pageContext.response.locale}">
<head>
    <title><c:out value="${pageTitle}" /> — Rent The Slopes</title>
    <%@ include file="/WEB-INF/views/layout/head.jsp" %>
    <c:url var="publishCssUrl" value="/css/publish.css" />
    <link rel="stylesheet" href="${publishCssUrl}" />
</head>

<body class="page-bg">

    <paw:auth-navbar />

    <div class="container d-flex align-items-center justify-content-center auth-shell">
        <div class="surface-card auth-card">
            <div class="p-4">

                <div class="text-center mb-4">
                    <div class="auth-icon-header">
                        <i class="bi bi-geo-alt-fill"></i>
                    </div>
                    <paw:h2 text="${pageTitle}" cssClass="mb-2" />
                    <p class="auth-info-text"><c:out value="${introMsg}" /></p>
                </div>

                <c:if test="${not empty missingFields}">
                    <div class="alert alert-warning" role="status">
                        <span><c:out value="${missingMsg}" /></span>
                        <ul class="mb-0">
                            <c:forEach var="field" items="${missingFields}">
                                <li><spring:message code="${field.messageCode}" /></li>
                            </c:forEach>
                        </ul>
                    </div>
                </c:if>

                <form:form modelAttribute="pickupSpotForm" action="${setupActionUrl}" method="post" novalidate="novalidate">
                    <div class="publish-field">
                        <form:label path="description" cssClass="form-label publish-field__label" for="setup-desc"><c:out value="${spotDescLabel}" /></form:label>
                        <form:input path="description" id="setup-desc" maxlength="200"
                                    cssClass="form-control publish-field__control"
                                    cssErrorClass="form-control publish-field__control publish-field__control--error" />
                        <form:errors path="description" cssClass="publish-field__error" element="p" />
                    </div>

                    <div class="profile-time-range mt-3" data-time-wheel-group>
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

                    <button type="submit" class="btn btn-custom btn-primary-custom btn-md-custom w-100 mt-4">
                        <c:out value="${submitLabel}" />
                    </button>
                </form:form>

                <form action="${logoutUrl}" method="post" class="text-center mt-3">
                    <button type="submit" class="btn btn-link">
                        <i class="bi bi-box-arrow-right" aria-hidden="true"></i>
                        <c:out value="${logoutLabel}" />
                    </button>
                </form>

            </div>
        </div>
    </div>

</body>
</html>
