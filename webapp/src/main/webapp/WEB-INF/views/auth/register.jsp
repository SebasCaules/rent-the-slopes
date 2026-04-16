<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>
<%@ taglib prefix="form" uri="http://www.springframework.org/tags/form" %>
<%@ taglib prefix="paw" tagdir="/WEB-INF/tags" %>

<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>

<c:url var="registerUrl" value="/register" />
<c:url var="loginUrl" value="/login" />

<spring:message code="auth.register.title" var="pageTitle" />
<spring:message code="auth.register.name" var="nameLabel" />
<spring:message code="auth.register.surname" var="surnameLabel" />
<spring:message code="auth.register.email" var="emailLabel" />
<spring:message code="auth.register.password" var="passwordLabel" />
<spring:message code="auth.register.confirmPassword" var="confirmPasswordLabel" />
<spring:message code="auth.register.submit" var="submitLabel" />
<spring:message code="auth.register.hasAccount" var="hasAccountLabel" />
<spring:message code="auth.register.login" var="loginLabel" />
<spring:message code="auth.register.success.title" var="successTitle" />
<spring:message code="auth.register.success.description" var="successDescription" />
<spring:message code="auth.register.success.redirect" var="successRedirect" />

<!DOCTYPE html>
<html>
<head>
    <title><c:out value="${pageTitle}" /> — Rent The Slopes</title>
    <%@ include file="/WEB-INF/views/layout/head.jsp" %>
</head>

<body class="page-bg">
    <script src="https://cdn.jsdelivr.net/npm/bootstrap@5.3.8/dist/js/bootstrap.bundle.min.js" integrity="sha384-FKyoEForCGlyvwx9Hj09JcYn3nv7wiPVlz7YYwJrWVcXK/BmnVDxM+D2scQbITxI" crossorigin="anonymous"></script>

    <div class="container d-flex align-items-center justify-content-center" style="min-height: calc(100vh - 65px);">
        <div class="surface-card" style="width: 100%; max-width: 480px;">
            <div class="p-4">

                <div class="text-center mb-4">
                    <div style="font-size: 2.5rem; color: var(--btn-cyan-500); margin-bottom: 0.5rem;">
                        <i class="bi bi-person-circle"></i>
                    </div>
                    <paw:h2 text="${pageTitle}" cssClass="mb-0" />
                </div>

                <form:form modelAttribute="registerForm" action="${registerUrl}" method="post">

                    <div class="publish-grid publish-grid--two mb-1">
                        <paw:text-input path="name" id="reg-name" label="${nameLabel}" />
                        <paw:text-input path="surname" id="reg-surname" label="${surnameLabel}" />
                    </div>

                    <div class="mb-1">
                        <paw:text-input path="email" id="reg-email" label="${emailLabel}" type="email" />
                    </div>

                    <div class="mb-1">
                        <paw:text-input path="password" id="reg-password" label="${passwordLabel}" type="password" />
                    </div>

                    <div class="mb-3">
                        <paw:text-input path="confirmPassword" id="reg-confirm-password" label="${confirmPasswordLabel}" type="password" />
                    </div>

                    <paw:button text="${submitLabel}" type="submit" cssClass="w-100 mb-3" />

                </form:form>

                <div class="text-center" style="font-size: 0.875rem;">
                    <span style="color: var(--slate-500);"><c:out value="${hasAccountLabel}" /></span>
                    <a href="${loginUrl}" style="color: var(--btn-cyan-600); font-weight: 600; text-decoration: none;">
                        <c:out value="${loginLabel}" />
                    </a>
                </div>

            </div>
        </div>
    </div>

    <c:if test="${registerSuccess}">
        <div class="modal fade" id="registerSuccessModal" tabindex="-1" aria-labelledby="registerSuccessModalLabel" aria-hidden="true" data-bs-backdrop="static" data-bs-keyboard="false">
            <div class="modal-dialog modal-dialog-centered">
                <div class="modal-content border-0 shadow-lg rounded-4">
                    <div class="modal-body text-center px-4 py-5">
                        <div style="font-size: 3.5rem; color: var(--btn-cyan-500); margin-bottom: 1rem;">
                            <i class="bi bi-check2-circle"></i>
                        </div>
                        <h2 class="fw-bold mb-2" id="registerSuccessModalLabel" style="color: var(--prussian-blue);">
                            <c:out value="${successTitle}" />
                        </h2>
                        <p style="color: var(--slate-600); font-size: 0.95rem; line-height: 1.5;">
                            <c:out value="${successDescription}" />
                        </p>
                        <p style="color: var(--slate-400); font-size: 0.85rem;">
                            <c:out value="${successRedirect}" />
                        </p>
                    </div>
                </div>
            </div>
        </div>

        <script>
            document.addEventListener('DOMContentLoaded', function () {
                var modal = new bootstrap.Modal(document.getElementById('registerSuccessModal'));
                modal.show();
                setTimeout(function () {
                    window.location.href = '${loginUrl}';
                }, 3000);
            });
        </script>
    </c:if>

</body>
</html>
