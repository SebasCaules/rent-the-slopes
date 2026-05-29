<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>
<%@ taglib prefix="paw" tagdir="/WEB-INF/tags" %>

<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>

<c:url var="loginUrl" value="/login" />

<spring:message code="adminInvite.invalid.title"   var="pageTitle" />
<spring:message code="adminInvite.invalid.body"    var="bodyLabel" />
<spring:message code="adminInvite.invalid.cta"     var="ctaLabel" />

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
                <div class="auth-icon-header">
                    <i class="bi bi-shield-exclamation"></i>
                </div>
                <paw:h2 text="${pageTitle}" cssClass="mb-3" />
                <p class="text-muted mb-4"><c:out value="${bodyLabel}" /></p>
                <a href="${loginUrl}" class="btn btn-primary"><c:out value="${ctaLabel}" /></a>
            </div>
        </div>
    </div>

</body>
</html>
