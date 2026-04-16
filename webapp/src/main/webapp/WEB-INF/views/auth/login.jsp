<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>
<%@ taglib prefix="form" uri="http://www.springframework.org/tags/form" %>
<%@ taglib prefix="paw" tagdir="/WEB-INF/tags" %>

<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>

<c:url var="loginUrl" value="/login" />
<c:url var="registerUrl" value="/register" />

<spring:message code="auth.login.title" var="pageTitle" />
<spring:message code="auth.login.email" var="emailLabel" />
<spring:message code="auth.login.password" var="passwordLabel" />
<spring:message code="auth.login.rememberMe" var="rememberMeLabel" />
<spring:message code="auth.login.submit" var="submitLabel" />
<spring:message code="auth.login.noAccount" var="noAccountLabel" />
<spring:message code="auth.login.register" var="registerLabel" />
<spring:message code="auth.login.error" var="errorMsg" />
<spring:message code="auth.login.loggedOut" var="loggedOutMsg" />
<spring:message code="auth.login.registered" var="registeredMsg" />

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
                        <i class="bi bi-person-circle"></i>
                    </div>
                    <paw:h2 text="${pageTitle}" cssClass="mb-0" />
                </div>

                <c:if test="${param.error != null}">
                    <div class="publish-feedback mb-3">
                        <c:out value="${errorMsg}" />
                    </div>
                </c:if>

                <c:if test="${param.logout != null}">
                    <div class="alert alert-info border-0" role="alert" style="border-radius: 1rem; background-color: var(--btn-cyan-50); color: var(--btn-cyan-900);">
                        <c:out value="${loggedOutMsg}" />
                    </div>
                </c:if>

                <c:if test="${param.registered != null}">
                    <div class="alert alert-success border-0" role="alert" style="border-radius: 1rem;">
                        <c:out value="${registeredMsg}" />
                    </div>
                </c:if>

                <form:form modelAttribute="loginForm" action="${loginUrl}" method="post">

                    <div class="mb-3">
                        <paw:text-input path="email" id="login-email" label="${emailLabel}" type="email" />
                    </div>

                    <div class="mb-3">
                        <paw:text-input path="password" id="login-password" label="${passwordLabel}" type="password" />
                    </div>

                    <div class="form-check mb-4">
                        <form:checkbox path="rememberMe" id="login-rememberMe" cssClass="form-check-input" />
                        <label for="login-rememberMe" class="form-check-label" style="font-size: 0.875rem; color: var(--slate-600);">
                            <c:out value="${rememberMeLabel}" />
                        </label>
                    </div>

                    <paw:button text="${submitLabel}" type="submit" cssClass="w-100 mb-3" />

                </form:form>

                <div class="text-center" style="font-size: 0.875rem;">
                    <span style="color: var(--slate-500);"><c:out value="${noAccountLabel}" /></span>
                    <a href="${registerUrl}" style="color: var(--btn-cyan-600); font-weight: 600; text-decoration: none;">
                        <c:out value="${registerLabel}" />
                    </a>
                </div>

            </div>
        </div>
    </div>

</body>
</html>