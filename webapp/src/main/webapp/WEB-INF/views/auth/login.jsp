<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>
<%@ taglib prefix="form" uri="http://www.springframework.org/tags/form" %>
<%@ taglib prefix="paw" tagdir="/WEB-INF/tags" %>

<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>

<c:url var="loginUrl" value="/login" />
<c:url var="registerUrl" value="/register" />
<c:url var="setupPasswordUrl" value="/setup-password" />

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
<spring:message code="auth.login.passwordSet" var="passwordSetMsg" />
<spring:message code="auth.login.publishedWithout" var="publishedWithoutLabel" />
<spring:message code="auth.login.createPassword" var="createPasswordLabel" />
<spring:message code="auth.login.modal.title" var="modalTitle" />
<spring:message code="auth.login.modal.subtitle" var="modalSubtitle" />
<spring:message code="auth.login.modal.email" var="modalEmailLabel" />
<spring:message code="auth.login.modal.submit" var="modalSubmitLabel" />
<spring:message code="auth.login.modal.cancel" var="modalCancelLabel" />
<spring:message code="auth.login.modal.emailError" var="modalEmailError" />
<spring:message code="auth.login.modal.notFound.title" var="notFoundTitle" />
<spring:message code="auth.login.modal.notFound.body" var="notFoundBody" />
<spring:message code="auth.login.modal.notFound.action" var="notFoundAction" />
<spring:message code="auth.login.modal.alreadyHasPassword.title" var="alreadyHasPasswordTitle" />
<spring:message code="auth.login.modal.alreadyHasPassword.body" var="alreadyHasPasswordBody" />
<spring:message code="auth.login.modal.alreadyHasPassword.action" var="alreadyHasPasswordAction" />

<!DOCTYPE html>
<html>
<head>
    <title><c:out value="${pageTitle}" /> — Rent The Slopes</title>
    <%@ include file="/WEB-INF/views/layout/head.jsp" %>
</head>

<body class="page-bg">
    <script src="https://cdn.jsdelivr.net/npm/bootstrap@5.3.8/dist/js/bootstrap.bundle.min.js" integrity="sha384-FKyoEForCGlyvwx9Hj09JcYn3nv7wiPVlz7YYwJrWVcXK/BmnVDxM+D2scQbITxI" crossorigin="anonymous"></script>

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

                <c:if test="${param.passwordSet != null}">
                    <div class="alert alert-success border-0" role="alert" style="border-radius: 1rem;">
                        <c:out value="${passwordSetMsg}" />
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

                <div class="text-center mb-3" style="font-size: 0.875rem;">
                    <span style="color: var(--slate-500);"><c:out value="${noAccountLabel}" /></span>
                    <a href="${registerUrl}" style="color: var(--btn-cyan-600); font-weight: 600; text-decoration: none;">
                        <c:out value="${registerLabel}" />
                    </a>
                </div>

                <div class="text-center" style="border-top: 1px solid var(--slate-200); padding-top: 0.85rem;">
                    <span style="font-size: 0.84rem; color: var(--slate-500);"><c:out value="${publishedWithoutLabel}" /></span>
                    <a href="#" style="font-size: 0.84rem; color: var(--btn-cyan-600); font-weight: 600; text-decoration: none;"
                       data-bs-toggle="modal" data-bs-target="#setupEmailModal">
                        <c:out value="${createPasswordLabel}" />
                    </a>
                </div>

            </div>
        </div>
    </div>

    <%-- Modal: pedir email para setup-password --%>
    <div class="modal fade" id="setupEmailModal" tabindex="-1" aria-labelledby="setupEmailModalLabel" aria-hidden="true">
        <div class="modal-dialog modal-dialog-centered">
            <div class="modal-content border-0 shadow-lg rounded-4">

                <button type="button" class="btn-close position-absolute"
                        style="top: 1rem; right: 1rem; z-index: 1;"
                        data-bs-dismiss="modal" aria-label="Cerrar"></button>

                <div class="px-4 pt-4 pb-0 text-center">
                    <div class="d-inline-flex align-items-center justify-content-center mb-3"
                         style="width: 72px; height: 72px; border-radius: 50%; background-color: var(--btn-cyan-50);">
                        <i class="bi bi-envelope" style="font-size: 2rem; color: var(--btn-cyan-600);"></i>
                    </div>
                    <h5 class="fw-bold mb-1" id="setupEmailModalLabel" style="font-size: 1.2rem; color: var(--prussian-blue);">
                        <c:out value="${modalTitle}" />
                    </h5>
                    <p style="color: var(--slate-500); font-size: 0.9rem; line-height: 1.5; margin-bottom: 0;">
                        <c:out value="${modalSubtitle}" />
                    </p>
                </div>

                <div class="px-4 pt-3 pb-4">
                    <div class="publish-field mb-3">
                        <label for="setup-email-input" class="form-label publish-field__label">
                            <c:out value="${modalEmailLabel}" />
                        </label>
                        <input type="email" id="setup-email-input"
                               class="form-control publish-field__control"
                               required />
                        <p id="setup-email-error" class="publish-field__error" style="display: none;"></p>
                    </div>

                    <div class="d-flex justify-content-center gap-2">
                        <button type="button"
                                class="btn btn-custom btn-secondary-custom btn-md-custom"
                                data-bs-dismiss="modal">
                            <c:out value="${modalCancelLabel}" />
                        </button>
                        <button type="button" id="setup-email-submit"
                                class="btn btn-custom btn-primary-custom btn-md-custom">
                            <c:out value="${modalSubmitLabel}" />
                        </button>
                    </div>
                </div>

            </div>
        </div>
    </div>

    <%-- Modal: email no encontrado --%>
    <div class="modal fade" id="emailNotFoundModal" tabindex="-1" aria-labelledby="emailNotFoundModalLabel" aria-hidden="true">
        <div class="modal-dialog modal-dialog-centered">
            <div class="modal-content border-0 shadow-lg rounded-4">
                <div class="modal-body text-center px-4 py-5">
                    <div style="font-size: 3.5rem; color: var(--btn-cyan-500); margin-bottom: 1rem;">
                        <i class="bi bi-person-exclamation"></i>
                    </div>
                    <h5 class="fw-bold mb-2" id="emailNotFoundModalLabel" style="color: var(--prussian-blue);">
                        <c:out value="${notFoundTitle}" />
                    </h5>
                    <p style="color: var(--slate-600); font-size: 0.95rem; line-height: 1.5;">
                        <c:out value="${notFoundBody}" />
                    </p>
                    <div class="d-flex justify-content-center gap-2 mt-3">
                        <button type="button" class="btn btn-custom btn-secondary-custom btn-md-custom" data-bs-dismiss="modal">
                            <c:out value="${modalCancelLabel}" />
                        </button>
                        <a href="${registerUrl}" class="btn btn-custom btn-primary-custom btn-md-custom">
                            <c:out value="${notFoundAction}" />
                        </a>
                    </div>
                </div>
            </div>
        </div>
    </div>

    <%-- Modal: ya tiene contrase\u00f1a --%>
    <div class="modal fade" id="alreadyHasPasswordModal" tabindex="-1" aria-labelledby="alreadyHasPasswordModalLabel" aria-hidden="true">
        <div class="modal-dialog modal-dialog-centered">
            <div class="modal-content border-0 shadow-lg rounded-4">
                <div class="modal-body text-center px-4 py-5">
                    <div style="font-size: 3.5rem; color: var(--btn-cyan-500); margin-bottom: 1rem;">
                        <i class="bi bi-shield-check"></i>
                    </div>
                    <h5 class="fw-bold mb-2" id="alreadyHasPasswordModalLabel" style="color: var(--prussian-blue);">
                        <c:out value="${alreadyHasPasswordTitle}" />
                    </h5>
                    <p style="color: var(--slate-600); font-size: 0.95rem; line-height: 1.5;">
                        <c:out value="${alreadyHasPasswordBody}" />
                    </p>
                    <div class="mt-3">
                        <button type="button" class="btn btn-custom btn-primary-custom btn-md-custom" data-bs-dismiss="modal">
                            <c:out value="${alreadyHasPasswordAction}" />
                        </button>
                    </div>
                </div>
            </div>
        </div>
    </div>

    <script>
        document.addEventListener('DOMContentLoaded', function () {
            var submitBtn  = document.getElementById('setup-email-submit');
            var emailInput = document.getElementById('setup-email-input');
            var errorEl    = document.getElementById('setup-email-error');

            function go() {
                var email = emailInput.value.trim();
                if (!email || !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) {
                    errorEl.textContent = '${modalEmailError}';
                    errorEl.style.display = '';
                    emailInput.classList.add('publish-field__control--error');
                    return;
                }
                errorEl.style.display = 'none';
                emailInput.classList.remove('publish-field__control--error');
                window.location.href = '${setupPasswordUrl}?email=' + encodeURIComponent(email);
            }

            submitBtn.addEventListener('click', go);
            emailInput.addEventListener('keydown', function (e) {
                if (e.key === 'Enter') { e.preventDefault(); go(); }
            });
            emailInput.addEventListener('input', function () {
                errorEl.style.display = 'none';
                emailInput.classList.remove('publish-field__control--error');
            });

            var params = new URLSearchParams(window.location.search);
            if (params.has('emailNotFound')) {
                new bootstrap.Modal(document.getElementById('emailNotFoundModal')).show();
            } else if (params.has('alreadyHasPassword')) {
                new bootstrap.Modal(document.getElementById('alreadyHasPasswordModal')).show();
            }
        });
    </script>

</body>
</html>
