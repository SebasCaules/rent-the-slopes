<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>
<%@ taglib prefix="form" uri="http://www.springframework.org/tags/form" %>
<%@ taglib prefix="paw" tagdir="/WEB-INF/tags" %>

<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>

<c:url var="resetUrl" value="/reset-password" />
<c:url var="loginUrl" value="/login" />

<spring:message code="auth.reset.title" var="pageTitle" />
<spring:message code="auth.reset.password" var="passwordLabel" />
<spring:message code="auth.reset.confirmPassword" var="confirmPasswordLabel" />
<spring:message code="auth.reset.submit" var="submitLabel" />

<!DOCTYPE html>
<html>
<head>
    <title><c:out value="${pageTitle}" /> — Rent The Slopes</title>
    <%@ include file="/WEB-INF/views/layout/head.jsp" %>
</head>

<body class="page-bg">
    <script src="https://cdn.jsdelivr.net/npm/bootstrap@5.3.8/dist/js/bootstrap.bundle.min.js" integrity="sha384-FKyoEForCGlyvwx9Hj09JcYn3nv7wiPVlz7YYwJrWVcXK/BmnVDxM+D2scQbITxI" crossorigin="anonymous"></script>

    <paw:auth-navbar />

    <div class="container d-flex align-items-center justify-content-center" style="min-height: calc(100vh - 65px);">
        <div class="surface-card" style="width: 100%; max-width: 440px;">
            <div class="p-4">

                <div class="text-center mb-4">
                    <div style="font-size: 2.5rem; color: var(--btn-cyan-500); margin-bottom: 0.5rem;">
                        <i class="bi bi-shield-lock"></i>
                    </div>
                    <paw:h2 text="${pageTitle}" cssClass="mb-0" />
                </div>

                <form:form modelAttribute="resetPasswordForm" action="${resetUrl}" method="post">
                    <form:hidden path="token" />

                    <div class="mb-3">
                        <paw:text-input path="password" id="reset-password" label="${passwordLabel}" type="password" passwordRules="${true}" />
                    </div>

                    <div class="mb-3">
                        <paw:text-input path="confirmPassword" id="reset-confirm-password" label="${confirmPasswordLabel}" type="password" matchInput="reset-password" />
                    </div>

                    <paw:button text="${submitLabel}" type="submit" cssClass="w-100" />
                </form:form>

            </div>
        </div>
    </div>


</body>
</html>
