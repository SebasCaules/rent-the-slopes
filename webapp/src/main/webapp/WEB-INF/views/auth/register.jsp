<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>
<%@ taglib prefix="form" uri="http://www.springframework.org/tags/form" %>
<%@ taglib prefix="paw" tagdir="/WEB-INF/tags" %>

<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>

<c:url var="registerUrl" value="/register" />
<c:url var="loginUrl" value="/login">
    <c:if test="${not empty next}"><c:param name="next" value="${next}" /></c:if>
</c:url>

<spring:message code="auth.register.title" var="pageTitle" />
<spring:message code="auth.register.name" var="nameLabel" />
<spring:message code="auth.register.surname" var="surnameLabel" />
<spring:message code="auth.register.email" var="emailLabel" />
<spring:message code="auth.register.email.invite.locked" var="emailLockedHint" />
<spring:message code="auth.register.password" var="passwordLabel" />
<spring:message code="auth.register.confirmPassword" var="confirmPasswordLabel" />
<spring:message code="auth.register.submit" var="submitLabel" />
<spring:message code="auth.register.hasAccount" var="hasAccountLabel" />
<spring:message code="auth.register.login" var="loginLabel" />
<spring:message code="auth.register.submitting" var="submittingLabel" />
<spring:message code="auth.register.conflict.title" var="conflictTitle" />
<spring:message code="auth.register.conflict.subtitle" var="conflictSubtitle" />
<spring:message code="auth.register.conflict.existing" var="conflictExistingLabel" />
<spring:message code="auth.register.conflict.new" var="conflictNewLabel" />
<spring:message code="auth.register.conflict.name" var="conflictNameLabel" />
<spring:message code="auth.register.conflict.surname" var="conflictSurnameLabel" />
<spring:message code="auth.register.conflict.keep" var="conflictKeepLabel" />

<!DOCTYPE html>
<html lang="${pageContext.response.locale}">
<head>
    <title><c:out value="${pageTitle}" /> — Rent The Slopes</title>
    <%@ include file="/WEB-INF/views/layout/head.jsp" %>
    <c:url var="publishCssUrl" value="/css/publish.css" />
    <link rel="stylesheet" href="${publishCssUrl}" />
</head>

<body class="page-bg">

    <paw:auth-navbar />

    <div class="container d-flex align-items-center justify-content-center auth-shell">
        <div class="surface-card auth-card auth-card--wide">
            <div class="p-4">

                <div class="text-center mb-4">
                    <div class="auth-icon-header">
                        <i class="bi bi-person-circle"></i>
                    </div>
                    <paw:h2 text="${pageTitle}" cssClass="mb-0" />
                </div>

                <form:form modelAttribute="registerForm" action="${registerUrl}" method="post" cssClass="register-form" novalidate="novalidate">

                    <form:hidden path="identityChoice" />
                    <form:hidden path="adminInviteToken" />
                    <%-- Carries the email link's protected destination through registration (stateless ?next=). --%>
                    <c:if test="${not empty next}">
                        <input type="hidden" name="next" value="<c:out value='${next}'/>" />
                    </c:if>

                    <div class="publish-grid publish-grid--two mb-1">
                        <paw:text-input path="name" id="reg-name" label="${nameLabel}" maxlength="${80}" charCount="${false}" />
                        <paw:text-input path="surname" id="reg-surname" label="${surnameLabel}" maxlength="${80}" charCount="${false}" />
                    </div>

                    <%-- When arriving from an admin-invite link the email is fixed by the invitation
                         (the token is what gets validated server-side), so it's shown read-only. --%>
                    <c:set var="emailLocked" value="${not empty registerForm.adminInviteToken}" />
                    <div class="mb-1">
                        <paw:text-input path="email" id="reg-email" label="${emailLabel}" type="email" autocomplete="email" maxlength="${255}" readonly="${emailLocked}" charCount="${false}" />
                        <c:if test="${emailLocked}">
                            <p class="form-text text-muted small mb-0 mt-1">
                                <i class="bi bi-lock-fill" aria-hidden="true"></i>
                                <c:out value="${emailLockedHint}" />
                            </p>
                        </c:if>
                    </div>

                    <div class="mb-1">
                        <paw:text-input path="password" id="reg-password" label="${passwordLabel}" type="password" passwordRules="${true}" autocomplete="new-password" maxlength="${100}" />
                    </div>

                    <div class="mb-3">
                        <paw:text-input path="confirmPassword" id="reg-confirm-password" label="${confirmPasswordLabel}" type="password" matchInput="reg-password" autocomplete="new-password" maxlength="${100}" />
                    </div>

                    <button type="submit"
                            id="register-submit-btn"
                            class="btn btn-custom btn-primary-custom btn-md-custom w-100 mb-3"
                            data-default-text="${submitLabel}"
                            data-loading-text="${submittingLabel}">
                        <c:out value="${submitLabel}" />
                    </button>

                </form:form>

                <div class="text-center auth-meta-text">
                    <span class="auth-meta-text__muted"><c:out value="${hasAccountLabel}" /></span>
                    <a href="${loginUrl}" class="auth-link-bare">
                        <c:out value="${loginLabel}" />
                    </a>
                </div>

            </div>
        </div>
    </div>

    <c:if test="${showIdentityModal}">
        <div class="modal fade" id="identityConflictModal" tabindex="-1" aria-labelledby="identityConflictModalLabel" aria-hidden="true" data-bs-backdrop="static" data-bs-keyboard="false">
            <div class="modal-dialog modal-dialog-centered modal-lg">
                <div class="modal-content border-0 shadow-lg rounded-4">
                    <div class="modal-body px-4 py-4">
                        <div class="text-center mb-4">
                            <div class="auth-icon-header">
                                <i class="bi bi-person-exclamation"></i>
                            </div>
                            <h5 class="fw-bold mb-2 identity-conflict__title" id="identityConflictModalLabel">
                                <c:out value="${conflictTitle}" />
                            </h5>
                            <p class="auth-info-text">
                                <c:out value="${conflictSubtitle}" />
                            </p>
                        </div>

                        <div class="row g-3">
                            <div class="col-md-6">
                                <div class="surface-card h-100 p-3">
                                    <div class="text-uppercase fw-semibold mb-2 identity-conflict__group-label">
                                        <c:out value="${conflictExistingLabel}" />
                                    </div>
                                    <div class="mb-2">
                                        <div class="identity-conflict__field-label"><c:out value="${conflictNameLabel}" /></div>
                                        <div class="fw-semibold identity-conflict__field-value"><c:out value="${existingName}" /></div>
                                    </div>
                                    <div class="mb-3">
                                        <div class="identity-conflict__field-label"><c:out value="${conflictSurnameLabel}" /></div>
                                        <div class="fw-semibold identity-conflict__field-value"><c:out value="${existingSurname}" /></div>
                                    </div>
                                    <button type="button"
                                            class="btn btn-custom btn-primary-custom btn-md-custom w-100"
                                            data-identity-choice="${identityChoiceExisting}">
                                        <c:out value="${conflictKeepLabel}" />
                                    </button>
                                </div>
                            </div>
                            <div class="col-md-6">
                                <div class="surface-card h-100 p-3">
                                    <div class="text-uppercase fw-semibold mb-2 identity-conflict__group-label">
                                        <c:out value="${conflictNewLabel}" />
                                    </div>
                                    <div class="mb-2">
                                        <div class="identity-conflict__field-label"><c:out value="${conflictNameLabel}" /></div>
                                        <div class="fw-semibold identity-conflict__field-value"><c:out value="${newName}" /></div>
                                    </div>
                                    <div class="mb-3">
                                        <div class="identity-conflict__field-label"><c:out value="${conflictSurnameLabel}" /></div>
                                        <div class="fw-semibold identity-conflict__field-value"><c:out value="${newSurname}" /></div>
                                    </div>
                                    <button type="button"
                                            class="btn btn-custom btn-primary-custom btn-md-custom w-100"
                                            data-identity-choice="${identityChoiceNew}">
                                        <c:out value="${conflictKeepLabel}" />
                                    </button>
                                </div>
                            </div>
                        </div>
                    </div>
                </div>
            </div>
        </div>

        <script>
            function submitIdentityChoice(choice) {
                var input = document.getElementById('identityChoice');
                if (input) input.value = choice;
                var form = document.querySelector('form.register-form');
                if (form) form.submit();
            }
            
            // Handle click events on buttons with data-identity-choice attribute
            document.addEventListener('click', function(event) {
                if (event.target.hasAttribute('data-identity-choice')) {
                    var choice = event.target.getAttribute('data-identity-choice');
                    submitIdentityChoice(choice);
                }
            });

            document.addEventListener('DOMContentLoaded', function () {
                new bootstrap.Modal(document.getElementById('identityConflictModal'), {
                    backdrop: 'static',
                    keyboard: false
                }).show();
            });
        </script>
    </c:if>

    <script>
        (function () {
            var form = document.querySelector('form.register-form');
            if (!form) return;
            form.addEventListener('submit', function () {
                var btn = document.getElementById('register-submit-btn');
                if (!btn) return;
                var loadingText = btn.getAttribute('data-loading-text') || '';
                btn.disabled = true;
                btn.innerHTML = '<span class="spinner-border spinner-border-sm me-2" role="status" aria-hidden="true"></span>' + loadingText;
            });
        }());
    </script>

</body>
</html>