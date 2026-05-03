<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>
<%@ taglib prefix="paw" tagdir="/WEB-INF/tags" %>

<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>

<c:url var="loginUrl" value="/login" />

<spring:message code="auth.verifyInvalid.title" var="pageTitle" />
<spring:message code="auth.verifyInvalid.desc" var="invalidDesc" />
<spring:message code="auth.reset.backToLogin" var="backLabel" />

<!DOCTYPE html>
<html>
<head>
    <title><c:out value="${pageTitle}" /> — Rent The Slopes</title>
    <%@ include file="/WEB-INF/views/layout/head.jsp" %>
</head>

<body class="page-bg">
    <script src="https://cdn.jsdelivr.net/npm/bootstrap@5.3.8/dist/js/bootstrap.bundle.min.js" integrity="sha384-FKyoEForCGlyvwx9Hj09JcYn3nv7wiPVlz7YYwJrWVcXK/BmnVDxM+D2scQbITxI" crossorigin="anonymous"></script>

    <paw:auth-navbar />

    <div class="container d-flex align-items-center justify-content-center auth-shell">
        <div class="surface-card auth-card">
            <div class="p-4 text-center">

                <div class="auth-icon-header auth-icon-header--lg auth-icon-header--neutral">
                    <i class="bi bi-envelope-x"></i>
                </div>
                <paw:h2 text="${pageTitle}" cssClass="mb-3" />

                <p class="auth-info-text--lg">
                    <c:out value="${invalidDesc}" />
                </p>

                <paw:button text="${backLabel}" href="${loginUrl}" cssClass="w-100" />

            </div>
        </div>
    </div>

</body>
</html>
