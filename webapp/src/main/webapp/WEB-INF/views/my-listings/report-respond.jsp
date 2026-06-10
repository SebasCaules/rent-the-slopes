<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>

<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="pawfn" uri="http://itba.edu.ar/paw/functions" %>
<%@ taglib prefix="fn"    uri="http://java.sun.com/jsp/jstl/functions" %>
<%@ taglib prefix="form" uri="http://www.springframework.org/tags/form" %>
<%@ taglib prefix="paw" tagdir="/WEB-INF/tags" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>

<!DOCTYPE html>
<html lang="${pageContext.response.locale}">
<head>
    <%@ include file="/WEB-INF/views/layout/head.jsp" %>
    <c:url var="adminCssUrl" value="/css/admin.css"/>
    <link rel="stylesheet" href="${adminCssUrl}"/>
    <title><spring:message code="myListings.report.respond.title"/> — Rent The Slopes</title>
</head>

<body class="page-bg">

<paw:navbar />

<section class="section-secondary">
    <div class="container">
        <spring:message code="myListings.report.respond.title"        var="mlrTitle"/>
        <spring:message code="myListings.report.respond.product"      var="mlrProduct"/>
        <spring:message code="myListings.report.respond.product.empty" var="mlrProductEmpty"/>
        <spring:message code="myListings.report.respond.questionLabel" var="mlrQuestionLabel"/>
        <spring:message code="myListings.report.respond.responseLabel" var="mlrResponseLabel"/>
        <spring:message code="myListings.report.respond.privacyNote"  var="mlrPrivacyNote"/>
        <spring:message code="myListings.report.respond.submit"       var="mlrSubmit"/>
        <spring:message code="myListings.report.respond.back"         var="mlrBack"/>
        <spring:message code="myListings.report.respond.conflict.title" var="mlrConflictTitle"/>
        <spring:message code="validation.report.respond.alreadyDone"  var="mlrConflictText"/>

        <c:url var="backUrl" value="/my-listings/reports"/>
        <paw:page-header
            title="${mlrTitle}"
            backHref="${backUrl}"
            backText="${mlrBack}"/>

        <div class="row g-4">
            <div class="col-12 col-lg-8">

                <%-- Admin question (rendered as a chat-style bubble with avatar + timestamp pill) --%>
                <div class="admin-report-section">
                    <h2 class="admin-report-section__title">
                        <i class="bi bi-question-circle" aria-hidden="true"></i>
                        <c:out value="${mlrQuestionLabel}"/>
                    </h2>
                    <div class="conversation">
                        <c:set var="adminInitials" value="A"/>
                        <c:if test="${not empty report.adminQuestionBy}">
                            <c:set var="adminEmailRaw" value="${report.adminQuestionBy.email}"/>
                            <c:set var="adminInitials" value="${fn:toUpperCase(fn:substring(adminEmailRaw, 0, 2))}"/>
                        </c:if>
                        <div class="conversation-bubble conversation-bubble--admin">
                            <span class="conversation-bubble__avatar" aria-hidden="true"><c:out value="${adminInitials}"/></span>
                            <div class="conversation-bubble__body">
                                <div class="conversation-bubble__head">
                                    <span class="conversation-bubble__author">
                                        <spring:message code="admin.report.detail.conversation.role.admin"/>
                                    </span>
                                    <c:if test="${report.adminQuestionAt != null}">
                                        <span class="conversation-bubble__timestamp">
                                            <c:out value="${pawfn:fmtDateTime(report.adminQuestionAt)}"/>
                                        </span>
                                    </c:if>
                                </div>
                                <p><c:out value="${report.adminQuestion}"/></p>
                            </div>
                        </div>
                    </div>
                </div>

                <%-- Response form --%>
                <div class="admin-report-section">
                    <h2 class="admin-report-section__title">
                        <i class="bi bi-reply" aria-hidden="true"></i>
                        <c:out value="${mlrResponseLabel}"/>
                    </h2>

                    <c:if test="${respondConflict}">
                        <div class="admin-callout admin-callout--warning mb-3">
                            <span class="admin-callout__icon" aria-hidden="true">
                                <i class="bi bi-exclamation-triangle"></i>
                            </span>
                            <div class="admin-callout__body">
                                <p class="admin-callout__title">
                                    <c:out value="${mlrConflictTitle}"/>
                                </p>
                                <p class="admin-callout__text">
                                    <c:out value="${mlrConflictText}"/>
                                </p>
                            </div>
                        </div>
                    </c:if>

                    <div class="admin-callout mb-3">
                        <span class="admin-callout__icon" aria-hidden="true">
                            <i class="bi bi-shield-lock"></i>
                        </span>
                        <div class="admin-callout__body">
                            <p class="admin-callout__title">
                                <spring:message code="myListings.report.respond.privacyNote.title"/>
                            </p>
                            <p class="admin-callout__text">
                                <c:out value="${mlrPrivacyNote}"/>
                            </p>
                        </div>
                    </div>

                    <c:url var="respondUrl" value="/my-listings/reports/${report.id}/respond"/>
                    <form:form modelAttribute="providerResponseForm" action="${respondUrl}" method="post" id="respond-form" novalidate="novalidate">
                        <spring:message code="myListings.report.respond.placeholder" var="respondPlaceholder"/>
                        <paw:text-input id="respond-response"
                                        path="response"
                                        label="${mlrResponseLabel}"
                                        placeholder="${respondPlaceholder}"
                                        textarea="true"
                                        rows="6"
                                        maxlength="2000"
                                        cssClass="mb-3"/>
                        <div class="d-flex justify-content-end">
                            <paw:button text="${mlrSubmit}" variant="primary" size="md"
                                        type="button" onclick="confirmRespondToAdmin()"/>
                        </div>
                    </form:form>
                </div>
            </div>

            <%-- Sidebar: just the product (no reporter, no reason, no comments) --%>
            <aside class="col-12 col-lg-4">
                <div class="admin-report-section admin-report-section--product">
                    <h2 class="admin-report-section__title">
                        <i class="bi bi-box-seam" aria-hidden="true"></i>
                        <c:out value="${mlrProduct}"/>
                    </h2>
                    <c:choose>
                        <c:when test="${not empty reportedProduct and not empty reportedProductPrice}">
                            <div class="admin-report-product-card">
                                <paw:product-card publication="${reportedProduct}"
                                                  price="${reportedProductPrice}"
                                                  noFavorite="${true}"/>
                            </div>
                        </c:when>
                        <c:otherwise>
                            <p class="admin-report-section__body admin-report-section__body--muted mb-0">
                                <c:out value="${mlrProductEmpty}"/>
                            </p>
                        </c:otherwise>
                    </c:choose>
                </div>
            </aside>
        </div>
    </div>
</section>

<spring:message code="myListings.report.respond.confirm.title"      var="respondConfirmTitle"/>
<spring:message code="myListings.report.respond.confirm.body"       var="respondConfirmBody"/>
<spring:message code="myListings.report.respond.confirm.confirmBtn" var="respondConfirmBtn"/>
<spring:message code="myListings.report.respond.confirm.cancelBtn"  var="respondConfirmCancelBtn"/>

<span id="respond-confirm-body-text" class="visually-hidden"><c:out value="${respondConfirmBody}"/></span>
<paw:confirm-modal modalId="respond-confirm-modal"
                   title="${respondConfirmTitle}"
                   confirmText="${respondConfirmBtn}"
                   cancelText="${respondConfirmCancelBtn}"/>

<script>
(function () {
    var modalEl = document.getElementById('respond-confirm-modal');
    if (!modalEl) return;
    var bodyEl     = document.getElementById('respond-confirm-modal-body');
    var confirmBtn = document.getElementById('respond-confirm-modal-confirm-btn');
    var iconBg     = document.getElementById('respond-confirm-modal-icon-bg');
    var iconEl     = document.getElementById('respond-confirm-modal-icon');
    var bsModal    = new bootstrap.Modal(modalEl);

    iconBg.className   = 'feedback-modal__icon mb-3 feedback-modal__icon--success';
    iconEl.className   = 'bi bi-reply feedback-modal__icon-glyph';
    bodyEl.textContent = document.getElementById('respond-confirm-body-text').textContent;

    window.confirmRespondToAdmin = function () {
        var form = document.getElementById('respond-form');
        if (!form) return;
        var textarea = form.querySelector('textarea[name="response"]');
        if (textarea && textarea.value.trim().length < 10) {
            form.submit();
            return;
        }
        bsModal.show();
    };

    confirmBtn.addEventListener('click', function () {
        var form = document.getElementById('respond-form');
        if (!form) return;
        confirmBtn.disabled = true;
        form.submit();
    });
}());
</script>

<paw:footer></paw:footer>
</body>
</html>
