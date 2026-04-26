<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="paw" tagdir="/WEB-INF/tags" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>

<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>

<c:url var="homeUrl" value="/" />
<spring:message code="error.400.pageTitle" var="pageTitle" />
<spring:message code="error.400.heading" var="heading" />
<spring:message code="error.400.description" var="description" />
<spring:message code="error.400.goHome" var="goHome" />

<!DOCTYPE html>
<html>
<head>
    <title><c:out value="${pageTitle}"/></title>
    <%@ include file="/WEB-INF/views/layout/head.jsp" %>
</head>

<body class="page-bg">
<script src="https://cdn.jsdelivr.net/npm/bootstrap@5.3.8/dist/js/bootstrap.bundle.min.js" integrity="sha384-FKyoEForCGlyvwx9Hj09JcYn3nv7wiPVlz7YYwJrWVcXK/BmnVDxM+D2scQbITxI" crossorigin="anonymous"></script>

<div class="container d-flex flex-column align-items-center justify-content-center" style="min-height: 70vh; text-align: center;">
    <div style="font-size: 6rem; margin-bottom: 15px; color: #5c636a;">
        <i class="bi bi-exclamation-triangle"></i>
    </div>
    <paw:h1 text="400" cssClass="mb-2 text-primary display-1 fw-bold" />
    <paw:h2 text="${heading}" cssClass="mb-3 fw-bold" />
    <paw:p text="${description}" cssClass="mb-4 text-muted fs-5" />
    <paw:button text="${goHome}" variant="primary" size="lg" href="${homeUrl}" />
</div>
</body>
</html>
