<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>
<%@ taglib prefix="form" uri="http://www.springframework.org/tags/form" %>
<%@ taglib prefix="paw" tagdir="/WEB-INF/tags" %>

<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>

<c:url var="loginUrl" value="/login" />
<c:url var="registerUrl" value="/register" />
<c:url var="forgotUrl" value="/forgot-password" />

<spring:message code="auth.login.title" var="pageTitle" />
<spring:message code="auth.login.email" var="emailLabel" />
<spring:message code="auth.login.password" var="passwordLabel" />
<spring:message code="auth.login.rememberMe" var="rememberMeLabel" />
<spring:message code="auth.login.submit" var="submitLabel" />
<spring:message code="auth.login.noAccount" var="noAccountLabel" />
<spring:message code="auth.login.register" var="registerLabel" />
<spring:message code="auth.login.error" var="errorMsg" />
<spring:message code="auth.login.error.unverified" var="unverifiedMsg" />
<spring:message code="auth.login.loggedOut" var="loggedOutMsg" />
<spring:message code="auth.login.registered" var="registeredMsg" />
<spring:message code="auth.login.forgotPassword" var="forgotPasswordLabel" />
<spring:message code="auth.forgot.title" var="forgotTitle" />
<spring:message code="auth.forgot.description" var="forgotDescription" />
<spring:message code="auth.forgot.email" var="forgotEmailLabel" />
<spring:message code="auth.forgot.submit" var="forgotSubmitLabel" />
<spring:message code="auth.forgot.cancel" var="forgotCancelLabel" />
<spring:message code="auth.forgot.sending" var="forgotSendingLabel" />
<spring:message code="auth.forgot.sent.title" var="forgotSentTitle" />
<spring:message code="auth.forgot.sent.desc" var="forgotSentDesc" />
<spring:message code="auth.forgot.sent.understood" var="forgotSentUnderstood" />
<spring:message code="confirm.close" var="confirmClose" />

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

                <c:if test="${param.error == 'unverified'}">
                    <div class="publish-feedback mb-3">
                        <c:out value="${unverifiedMsg}" />
                    </div>
                </c:if>

                <c:if test="${param.error != null && param.error != 'unverified'}">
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

                    <div class="mb-2">
                        <paw:text-input path="password" id="login-password" label="${passwordLabel}" type="password" />
                    </div>

                    <div class="text-end mb-3">
                        <a href="#" data-bs-toggle="modal" data-bs-target="#forgotPasswordModal"
                           style="font-size: 0.875rem; color: var(--btn-cyan-600); font-weight: 600; text-decoration: none;">
                            <c:out value="${forgotPasswordLabel}" />
                        </a>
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

    <div class="modal fade" id="forgotPasswordModal" tabindex="-1" aria-labelledby="forgotPasswordModalLabel" aria-hidden="true">
        <div class="modal-dialog modal-dialog-centered">
            <div class="modal-content border-0 shadow-lg rounded-4 position-relative">

                <button type="button" class="btn-close position-absolute"
                        style="top:1rem;right:1rem;z-index:1;"
                        data-bs-dismiss="modal" aria-label="${confirmClose}"></button>

                <form:form modelAttribute="forgotPasswordForm" action="${forgotUrl}" method="post" cssClass="forgot-password-form">
                    <div class="px-4 pt-4 pb-0 text-center">
                        <div class="feedback-modal__icon feedback-modal__icon--success mb-3">
                            <i class="bi bi-shield-lock-fill feedback-modal__icon-glyph"></i>
                        </div>
                        <h5 class="feedback-modal__title mb-0" id="forgotPasswordModalLabel">
                            <c:out value="${forgotTitle}" />
                        </h5>
                    </div>
                    <div class="px-4 pt-3 pb-2 text-center">
                        <p class="feedback-modal__body mb-3">
                            <c:out value="${forgotDescription}" />
                        </p>
                        <div class="text-start">
                            <paw:text-input path="email" id="forgot-email" label="${forgotEmailLabel}" type="email" />
                        </div>
                    </div>
                    <div class="d-flex justify-content-center gap-2 px-4 pb-4 pt-2">
                        <button type="button" class="btn btn-custom btn-secondary-custom btn-md-custom px-4" data-bs-dismiss="modal">
                            <c:out value="${forgotCancelLabel}" />
                        </button>
                        <button type="submit"
                                id="forgot-submit-btn"
                                class="btn btn-custom btn-primary-custom btn-md-custom px-4"
                                data-default-text="${forgotSubmitLabel}"
                                data-loading-text="${forgotSendingLabel}">
                            <c:out value="${forgotSubmitLabel}" />
                        </button>
                    </div>
                </form:form>
            </div>
        </div>
    </div>

    <div class="modal fade" id="forgotSentModal" tabindex="-1" aria-hidden="true">
        <div class="modal-dialog modal-dialog-centered">
            <div class="modal-content border-0 shadow-lg rounded-4 position-relative">

                <button type="button" class="btn-close position-absolute"
                        style="top:1rem;right:1rem;z-index:1;"
                        data-bs-dismiss="modal" aria-label="${confirmClose}"></button>

                <div class="px-4 pt-4 pb-0 text-center">
                    <div class="feedback-modal__icon feedback-modal__icon--success mb-3">
                        <i class="bi bi-envelope-check-fill feedback-modal__icon-glyph"></i>
                    </div>
                    <h5 class="feedback-modal__title mb-0"><c:out value="${forgotSentTitle}"/></h5>
                </div>
                <div class="px-4 pt-3 pb-2 text-center">
                    <p class="feedback-modal__body">
                        <c:out value="${forgotSentDesc}"/>
                    </p>
                </div>

                <div class="d-flex justify-content-center px-4 pb-4 pt-2">
                    <button type="button"
                            class="btn btn-custom btn-primary-custom btn-md-custom px-4"
                            data-bs-dismiss="modal">
                        <c:out value="${forgotSentUnderstood}"/>
                    </button>
                </div>

            </div>
        </div>
    </div>

    <script>
        (function () {
            var form = document.querySelector('.forgot-password-form');
            if (form) {
                form.addEventListener('submit', function () {
                    var btn = document.getElementById('forgot-submit-btn');
                    if (!btn) return;
                    var loadingText = btn.getAttribute('data-loading-text') || '';
                    btn.disabled = true;
                    btn.innerHTML = '<span class="spinner-border spinner-border-sm me-2" role="status" aria-hidden="true"></span>' + loadingText;
                });
            }
        }());
    </script>

    <c:if test="${openForgotModal}">
        <script>
            document.addEventListener('DOMContentLoaded', function () {
                new bootstrap.Modal(document.getElementById('forgotPasswordModal')).show();
            });
        </script>
    </c:if>

    <c:if test="${forgotSent}">
        <script>
            document.addEventListener('DOMContentLoaded', function () {
                new bootstrap.Modal(document.getElementById('forgotSentModal')).show();
            });
        </script>
    </c:if>

    <c:if test="${resetSuccess}">
        <spring:message code="auth.reset.success.title" var="resetSuccessTitle" />
        <spring:message code="auth.reset.success.desc" var="resetSuccessDesc" />
        <spring:message code="auth.reset.success.goLogin" var="resetSuccessGoLogin" />
        <div class="modal fade" id="resetSuccessModal" tabindex="-1" aria-hidden="true"
             data-bs-backdrop="static" data-bs-keyboard="false">
            <div class="modal-dialog modal-dialog-centered">
                <div class="modal-content border-0 shadow-lg rounded-4">
                    <div class="px-4 pt-4 pb-0 text-center">
                        <div class="feedback-modal__icon feedback-modal__icon--success mb-3">
                            <i class="bi bi-check-circle-fill feedback-modal__icon-glyph"></i>
                        </div>
                        <h5 class="feedback-modal__title mb-0">
                            <c:out value="${resetSuccessTitle}" />
                        </h5>
                    </div>
                    <div class="px-4 pt-3 pb-2 text-center">
                        <p class="feedback-modal__body mb-0">
                            <c:out value="${resetSuccessDesc}" />
                        </p>
                    </div>
                    <div class="d-flex justify-content-center px-4 pb-4 pt-2">
                        <button type="button" class="btn btn-custom btn-primary-custom btn-md-custom px-4"
                                data-bs-dismiss="modal">
                            <c:out value="${resetSuccessGoLogin}" />
                        </button>
                    </div>
                </div>
            </div>
        </div>
        <script>
            document.addEventListener('DOMContentLoaded', function () {
                new bootstrap.Modal(document.getElementById('resetSuccessModal')).show();
            });
        </script>
    </c:if>

</body>
</html>