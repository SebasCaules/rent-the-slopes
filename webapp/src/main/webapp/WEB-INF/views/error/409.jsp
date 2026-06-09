<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="paw" tagdir="/WEB-INF/tags" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>

<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>

<c:url var="homeUrl" value="/" />
<%-- Dedicated copy when the conflict is a publication without a pickup spot; otherwise the neutral generic 409. --%>
<c:choose>
    <c:when test="${pickupSpotConflict}">
        <spring:message code="error.409.pickupSpot.pageTitle" var="pageTitle" />
        <spring:message code="error.409.pickupSpot.heading" var="heading" />
        <spring:message code="error.409.pickupSpot.description" var="description" />
    </c:when>
    <c:otherwise>
        <spring:message code="error.409.pageTitle" var="pageTitle" />
        <spring:message code="error.409.heading" var="heading" />
        <spring:message code="error.409.description" var="description" />
    </c:otherwise>
</c:choose>
<spring:message code="error.409.goHome" var="goHome" />

<!DOCTYPE html>
<html lang="${pageContext.response.locale}">
<head>
    <title><c:out value="${pageTitle}"/></title>
    <%@ include file="/WEB-INF/views/layout/head.jsp" %>
</head>

<body class="page-bg">

<div class="container d-flex flex-column align-items-center justify-content-center error-page-shell">
    <div class="error-page-icon">
        <i class="bi bi-exclamation-triangle"></i>
    </div>
    <paw:h1 text="409" cssClass="mb-2 text-primary display-1 fw-bold" />
    <paw:h2 text="${heading}" cssClass="mb-3 fw-bold" />
    <paw:p text="${description}" cssClass="mb-4 text-muted fs-5" />
    <paw:button text="${goHome}" variant="primary" size="lg" href="${homeUrl}" />
</div>
</body>
</html>
