<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>
<%@ taglib prefix="paw" tagdir="/WEB-INF/tags" %>

<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>

<c:url var="loginUrl" value="/login" />

<spring:message code="auth.reset.title" var="pageTitle" />
<spring:message code="auth.reset.invalidToken" var="invalidMsg" />
<spring:message code="auth.reset.backToLogin" var="backLabel" />

<!DOCTYPE html>
<html lang="${pageContext.response.locale}">
<head>
    <title><c:out value="${pageTitle}" /> — Rent The Slopes</title>
    <%@ include file="/WEB-INF/views/layout/head.jsp" %>
</head>

<body class="page-bg">

    <paw:auth-navbar />

    <div class="container d-flex align-items-center justify-content-center auth-shell">
        <div class="surface-card auth-card">
            <div class="p-4 text-center">

                <div class="auth-icon-header auth-icon-header--lg">
                    <i class="bi bi-exclamation-circle"></i>
                </div>
                <paw:h2 text="${pageTitle}" cssClass="mb-3" />

                <p class="auth-info-text--inline">
                    <c:out value="${invalidMsg}" />
                </p>

                <paw:button text="${backLabel}" href="${loginUrl}" cssClass="w-100 mt-3" />

            </div>
        </div>
    </div>

</body>
</html>
