<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>
<%@ taglib prefix="form" uri="http://www.springframework.org/tags/form" %>
<%@ taglib prefix="paw" tagdir="/WEB-INF/tags" %>

<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>

<c:url var="setupUrl" value="/setup-password" />

<spring:message code="auth.setup.title" var="pageTitle" />
<spring:message code="auth.setup.subtitle" var="pageSubtitle" />
<spring:message code="auth.setup.name" var="nameLabel" />
<spring:message code="auth.setup.surname" var="surnameLabel" />
<spring:message code="auth.setup.email" var="emailLabel" />
<spring:message code="auth.setup.password" var="passwordLabel" />
<spring:message code="auth.setup.confirmPassword" var="confirmPasswordLabel" />
<spring:message code="auth.setup.submit" var="submitLabel" />
<spring:message code="auth.setup.section.data" var="dataSectionTitle" />
<spring:message code="auth.setup.section.password" var="passwordSectionTitle" />

<!DOCTYPE html>
<html>
<head>
    <title><c:out value="${pageTitle}" /> — Rent The Slopes</title>
    <%@ include file="/WEB-INF/views/layout/head.jsp" %>
</head>

<body class="page-bg">
    <script src="https://cdn.jsdelivr.net/npm/bootstrap@5.3.8/dist/js/bootstrap.bundle.min.js" integrity="sha384-FKyoEForCGlyvwx9Hj09JcYn3nv7wiPVlz7YYwJrWVcXK/BmnVDxM+D2scQbITxI" crossorigin="anonymous"></script>


    <div class="container">
        <section class="section-secondary text-center">
            <div style="font-size: 2.5rem; color: var(--btn-cyan-500); margin-bottom: 0.5rem;">
                <i class="bi bi-shield-lock"></i>
            </div>
            <paw:h1 text="${pageTitle}" cssClass="publish-hero__title" />
            <paw:p text="${pageSubtitle}" color="slate-600" cssClass="mb-0" />
        </section>

        <main class="publish-layout">
            <form:form modelAttribute="setupPasswordForm" action="${setupUrl}" method="post" cssClass="publish-form">
                <form:hidden path="email" />

                <paw:form-section title="${dataSectionTitle}">
                    <div class="publish-grid publish-grid--two">
                        <div class="publish-field">
                            <label class="form-label publish-field__label"><c:out value="${nameLabel}" /></label>
                            <input type="text" class="form-control publish-field__control" value="<c:out value='${userName}' />" disabled />
                        </div>
                        <div class="publish-field">
                            <label class="form-label publish-field__label"><c:out value="${surnameLabel}" /></label>
                            <input type="text" class="form-control publish-field__control" value="<c:out value='${userSurname}' />" disabled />
                        </div>
                    </div>
                    <div class="publish-grid publish-grid--single">
                        <div class="publish-field">
                            <label class="form-label publish-field__label"><c:out value="${emailLabel}" /></label>
                            <input type="email" class="form-control publish-field__control" value="<c:out value='${userEmail}' />" disabled />
                        </div>
                    </div>
                </paw:form-section>

                <paw:form-section title="${passwordSectionTitle}">
                    <div class="publish-grid publish-grid--two">
                        <paw:text-input path="password" id="setup-password" label="${passwordLabel}" type="password" />
                        <paw:text-input path="confirmPassword" id="setup-confirm-password" label="${confirmPasswordLabel}" type="password" />
                    </div>
                </paw:form-section>

                <div class="publish-actions">
                    <paw:button text="${submitLabel}" type="submit" cssClass="publish-actions__button publish-actions__button--primary" />
                </div>

            </form:form>
        </main>
    </div>

</body>
</html>
