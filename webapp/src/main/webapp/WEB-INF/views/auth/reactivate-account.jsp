<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>
<%@ taglib prefix="form" uri="http://www.springframework.org/tags/form" %>
<%@ taglib prefix="paw" tagdir="/WEB-INF/tags" %>

<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>

<c:url var="reactivateUrl" value="/account/reactivate" />
<c:url var="loginUrl" value="/login" />

<spring:message code="account.reactivate.title" var="pageTitle" />
<spring:message code="account.reactivate.email" var="emailLabel" />
<spring:message code="account.reactivate.password" var="passwordLabel" />
<spring:message code="account.reactivate.submit" var="submitLabel" />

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
            <div class="p-4">

                <div class="text-center mb-4">
                    <div class="auth-icon-header">
                        <i class="bi bi-arrow-counterclockwise"></i>
                    </div>
                    <paw:h2 text="${pageTitle}" cssClass="mb-0" />
                    <p class="text-muted mt-2 mb-0"><spring:message code="account.reactivate.help" /></p>
                </div>

                <form:form modelAttribute="reactivateAccountForm" action="${reactivateUrl}" method="post" novalidate="novalidate">

                    <div class="mb-3">
                        <paw:text-input path="email" id="reactivate-email" label="${emailLabel}" type="email" autocomplete="email" maxlength="${254}" />
                    </div>

                    <div class="mb-3">
                        <paw:text-input path="password" id="reactivate-password" label="${passwordLabel}" type="password" autocomplete="current-password" maxlength="${200}" />
                    </div>

                    <paw:button text="${submitLabel}" type="submit" cssClass="w-100" />
                </form:form>

                <div class="text-center mt-3">
                    <a href="${loginUrl}" class="auth-link-bare auth-link-bare--sm">
                        <i class="bi bi-arrow-left me-1" aria-hidden="true"></i><spring:message code="account.reactivate.backToLogin" />
                    </a>
                </div>

            </div>
        </div>
    </div>


</body>
</html>
