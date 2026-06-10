<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>
<%@ taglib prefix="form" uri="http://www.springframework.org/tags/form" %>
<%@ taglib prefix="paw" tagdir="/WEB-INF/tags" %>

<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>

<c:url var="loginUrl" value="/login" />
<c:url var="registerUrl" value="/register">
    <c:if test="${not empty next}"><c:param name="next" value="${next}" /></c:if>
</c:url>
<c:url var="forgotUrl" value="/forgot-password" />

<spring:message code="auth.login.title" var="pageTitle" />
<spring:message code="auth.login.email" var="emailLabel" />
<spring:message code="auth.login.password" var="passwordLabel" />
<spring:message code="auth.login.rememberMe" var="rememberMeLabel" />
<spring:message code="auth.login.submit" var="submitLabel" />
<spring:message code="auth.login.noAccount" var="noAccountLabel" />
<spring:message code="auth.login.register" var="registerLabel" />
<spring:message code="auth.login.error" var="errorMsg" />
<spring:message code="auth.login.error.heading" var="errorHeading" />
<spring:message code="auth.login.error.unverified" var="unverifiedMsg" />
<spring:message code="auth.login.error.unverified.heading" var="unverifiedHeading" />
<spring:message code="auth.login.error.deactivated" var="deactivatedMsg" />
<spring:message code="auth.login.error.deactivated.heading" var="deactivatedHeading" />
<spring:message code="auth.login.error.banned" var="bannedMsg" />
<spring:message code="auth.login.error.banned.heading" var="bannedHeading" />
<spring:message code="auth.login.reactivate.cta" var="reactivateCtaLabel" />
<spring:message code="account.reactivate.success" var="reactivateSuccessMsg" />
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
                        <i class="bi bi-person-circle"></i>
                    </div>
                    <paw:h2 text="${pageTitle}" cssClass="mb-0" />
                </div>

                <c:if test="${param.error == 'unverified'}">
                    <div class="auth-alert auth-alert--warning mb-3" role="alert">
                        <i class="bi bi-envelope-exclamation auth-alert__icon" aria-hidden="true"></i>
                        <div class="auth-alert__body">
                            <span class="auth-alert__title"><c:out value="${unverifiedHeading}" /></span>
                            <span class="auth-alert__message"><c:out value="${unverifiedMsg}" /></span>
                        </div>
                    </div>
                </c:if>

                <%-- Self-deactivated account: explain + offer the self-service reactivation CTA. --%>
                <c:if test="${param.error == 'deactivated'}">
                    <c:url var="reactivateUrl" value="/account/reactivate" />
                    <div class="auth-alert auth-alert--info mb-3" role="alert">
                        <i class="bi bi-info-circle auth-alert__icon" aria-hidden="true"></i>
                        <div class="auth-alert__body">
                            <span class="auth-alert__title"><c:out value="${deactivatedHeading}" /></span>
                            <span class="auth-alert__message"><c:out value="${deactivatedMsg}" /></span>
                            <a href="${reactivateUrl}" class="auth-alert__cta">
                                <c:out value="${reactivateCtaLabel}" />
                                <i class="bi bi-arrow-right auth-alert__cta-icon" aria-hidden="true"></i>
                            </a>
                        </div>
                    </div>
                </c:if>

                <%-- Administrative ban: no self-service recovery. --%>
                <c:if test="${param.error == 'banned'}">
                    <div class="auth-alert auth-alert--danger mb-3" role="alert">
                        <i class="bi bi-slash-circle auth-alert__icon" aria-hidden="true"></i>
                        <div class="auth-alert__body">
                            <span class="auth-alert__title"><c:out value="${bannedHeading}" /></span>
                            <span class="auth-alert__message"><c:out value="${bannedMsg}" /></span>
                        </div>
                    </div>
                </c:if>

                <c:if test="${param.error != null && param.error != 'unverified'
                              && param.error != 'deactivated' && param.error != 'banned'}">
                    <div class="auth-alert auth-alert--danger mb-3" role="alert">
                        <i class="bi bi-exclamation-circle auth-alert__icon" aria-hidden="true"></i>
                        <div class="auth-alert__body">
                            <span class="auth-alert__title"><c:out value="${errorHeading}" /></span>
                            <span class="auth-alert__message"><c:out value="${errorMsg}" /></span>
                        </div>
                    </div>
                </c:if>

                <c:if test="${reactivateSuccess}">
                    <span class="d-none rts-flash" data-type="success"><c:out value="${reactivateSuccessMsg}" /></span>
                </c:if>

                <c:if test="${param.logout != null}">
                    <span class="d-none rts-flash" data-type="info"><c:out value="${loggedOutMsg}" /></span>
                </c:if>
                <c:if test="${param.registered != null}">
                    <span class="d-none rts-flash" data-type="success"><c:out value="${registeredMsg}" /></span>
                </c:if>

                <form:form modelAttribute="loginForm" action="${loginUrl}" method="post">

                    <%-- Carries the email link's protected destination through login (stateless ?next=). --%>
                    <c:if test="${not empty next}">
                        <input type="hidden" name="next" value="<c:out value='${next}'/>" />
                    </c:if>

                    <div class="mb-3">
                        <paw:text-input path="email" id="login-email" label="${emailLabel}" type="email" autocomplete="email" maxlength="${255}" charCount="${false}" />
                    </div>

                    <div class="mb-2">
                        <paw:text-input path="password" id="login-password" label="${passwordLabel}" type="password" autocomplete="current-password" maxlength="${100}" />
                    </div>

                    <div class="text-end mb-3">
                        <a href="#" data-bs-toggle="modal" data-bs-target="#forgotPasswordModal"
                           class="auth-link-bare auth-link-bare--sm">
                            <c:out value="${forgotPasswordLabel}" />
                        </a>
                    </div>

                    <div class="form-check mb-4">
                        <form:checkbox path="rememberMe" id="login-rememberMe" cssClass="form-check-input" />
                        <label for="login-rememberMe" class="form-check-label auth-secondary-text">
                            <c:out value="${rememberMeLabel}" />
                        </label>
                    </div>

                    <paw:button text="${submitLabel}" type="submit" cssClass="w-100 mb-3" />

                </form:form>

                <div class="text-center auth-meta-text">
                    <span class="auth-meta-text__muted"><c:out value="${noAccountLabel}" /></span>
                    <a href="${registerUrl}" class="auth-link-bare">
                        <c:out value="${registerLabel}" />
                    </a>
                </div>

            </div>
        </div>
    </div>

    <div class="modal fade" id="forgotPasswordModal" tabindex="-1" aria-labelledby="forgotPasswordModalLabel" aria-hidden="true">
        <div class="modal-dialog modal-dialog-centered">
            <div class="modal-content border-0 shadow-lg rounded-4 position-relative">

                <button type="button" class="btn-close position-absolute modal-close-corner"
                        data-bs-dismiss="modal" aria-label="<c:out value='${confirmClose}'/>"></button>

                <form:form modelAttribute="forgotPasswordForm" action="${forgotUrl}" method="post" cssClass="forgot-password-form" novalidate="novalidate">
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
                            <paw:text-input path="email" id="forgot-email" label="${forgotEmailLabel}" type="email" autocomplete="email" maxlength="${255}" charCount="${false}" />
                        </div>
                    </div>
                    <div class="d-flex justify-content-center gap-2 px-4 pb-4 pt-2">
                        <button type="button" class="btn btn-custom btn-secondary-custom btn-md-custom px-4" data-bs-dismiss="modal">
                            <c:out value="${forgotCancelLabel}" />
                        </button>
                        <button type="submit"
                                id="forgot-submit-btn"
                                class="btn btn-custom btn-primary-custom btn-md-custom px-4"
                                data-no-spinner
                                data-default-text="${forgotSubmitLabel}"
                                data-loading-text="${forgotSendingLabel}">
                            <c:out value="${forgotSubmitLabel}" />
                        </button>
                    </div>
                </form:form>
            </div>
        </div>
    </div>

    <paw:feedback-modal modalId="forgotSentModal"
                        iconClass="bi bi-envelope-check-fill"
                        iconTone="success"
                        title="${forgotSentTitle}"
                        body="${forgotSentDesc}"
                        ctaText="${forgotSentUnderstood}" />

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
        <spring:message code="auth.reset.success.title"   var="resetSuccessTitle" />
        <spring:message code="auth.reset.success.desc"    var="resetSuccessDesc" />
        <spring:message code="auth.reset.success.goLogin" var="resetSuccessGoLogin" />
        <paw:feedback-modal modalId="resetSuccessModal"
                            iconClass="bi bi-check-circle-fill"
                            iconTone="success"
                            title="${resetSuccessTitle}"
                            body="${resetSuccessDesc}"
                            ctaText="${resetSuccessGoLogin}"
                            staticBackdrop="${true}" />
        <script>
            document.addEventListener('DOMContentLoaded', function () {
                new bootstrap.Modal(document.getElementById('resetSuccessModal')).show();
            });
        </script>
    </c:if>

</body>
</html>