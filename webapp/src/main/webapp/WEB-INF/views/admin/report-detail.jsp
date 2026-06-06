<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c"      uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="pawfn" uri="http://itba.edu.ar/paw/functions" %>
<%@ taglib prefix="fn"     uri="http://java.sun.com/jsp/jstl/functions" %>
<%@ taglib prefix="form"   uri="http://www.springframework.org/tags/form" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>
<%@ taglib prefix="paw"    tagdir="/WEB-INF/tags" %>

<spring:message code="admin.report.detail.title"            arguments="${report.id}" var="pageTitle"/>
<spring:message code="admin.report.detail.product"          var="lblProduct"/>
<spring:message code="admin.report.detail.reporter"         var="lblReporter"/>
<spring:message code="admin.report.detail.reason"           var="lblReason"/>
<spring:message code="admin.report.detail.comments"         var="lblComments"/>
<spring:message code="admin.report.detail.comments.empty"   var="lblCommentsEmpty"/>
<spring:message code="admin.report.detail.status"           var="lblStatus"/>
<spring:message code="admin.report.detail.meta.created"     var="lblMetaCreated"/>
<spring:message code="admin.report.detail.meta.resolved"    var="lblMetaResolved"/>
<spring:message code="admin.report.detail.meta.resolvedBy"  var="lblMetaResolvedBy"/>
<spring:message code="admin.report.detail.meta.resolution"  var="lblMetaResolution"/>
<spring:message code="admin.report.detail.meta.reporter"    var="lblMetaReporter"/>
<spring:message code="admin.report.detail.section.summary"  var="sectionSummary"/>
<spring:message code="admin.report.detail.section.context"  var="sectionContext"/>
<spring:message code="admin.report.detail.section.product"  var="sectionProduct"/>
<spring:message code="admin.report.detail.section.product.subtitle" var="sectionProductSubtitle"/>
<spring:message code="admin.report.detail.section.product.empty"    var="sectionProductEmpty"/>
<spring:message code="admin.report.detail.section.resolve"  var="sectionResolve"/>
<spring:message code="admin.report.detail.section.resolve.subtitle" var="sectionResolveSubtitle"/>
<spring:message code="admin.report.detail.section.history"  var="sectionHistory"/>
<spring:message code="admin.report.detail.history.event.created"     var="historyEvtCreated"/>
<spring:message code="admin.report.detail.action.resolution.label" var="actionResolutionLabel"/>
<spring:message code="admin.report.detail.action.reason.label"     var="actionReasonLabel"/>
<spring:message code="admin.report.detail.action.reason.placeholder" var="actionReasonPlaceholder"/>
<spring:message code="admin.report.detail.action.submit"    var="actionSubmit"/>
<spring:message code="admin.report.detail.action.cancel"    var="actionCancel"/>
<spring:message code="admin.report.detail.back"             var="backLabel"/>

<%-- Hero (start / active / terminal) labels --%>
<spring:message code="admin.report.detail.hero.start.title"               var="heroStartTitle"/>
<spring:message code="admin.report.detail.action.startReview.helper"      var="heroStartText"/>
<spring:message code="admin.report.detail.hero.active.title"              var="heroActiveTitle"/>
<spring:message code="admin.report.detail.hero.active.text"               var="heroActiveText"/>
<spring:message code="admin.report.detail.alreadyResolved.title"          var="heroTerminalTitle"/>
<spring:message code="admin.report.detail.alreadyResolved.description"    var="heroTerminalText"/>
<spring:message code="admin.report.detail.action.startReview"             var="startReviewLabel"/>
<spring:message code="admin.report.detail.action.resolveInvestigation"    var="resolveInvestigationLabel"/>

<!DOCTYPE html>
<html lang="${pageContext.response.locale}">
<head>
    <%@ include file="/WEB-INF/views/layout/head.jsp" %>
    <c:url var="adminCssUrl" value="/css/admin.css"/>
    <link rel="stylesheet" href="${adminCssUrl}"/>
    <title><c:out value="${pageTitle}"/> — Rent The Slopes</title>
</head>
<body class="page-bg">

<paw:navbar/>

<c:if test="${not empty reportResolvedId}">
    <span class="d-none rts-flash" data-type="success">
        <spring:message code="admin.report.detail.flash.resolved" arguments="${reportResolvedId}"/>
    </span>
</c:if>
<c:if test="${not empty reportRejectedId}">
    <span class="d-none rts-flash" data-type="success">
        <spring:message code="admin.report.detail.flash.rejected" arguments="${reportRejectedId}"/>
    </span>
</c:if>
<c:if test="${not empty adminReviewStartedProductId}">
    <span class="d-none rts-flash" data-type="info">
        <spring:message code="admin.report.detail.flash.reviewStarted" arguments="${adminReviewStartedProductId}"/>
    </span>
</c:if>
<c:if test="${not empty adminQuestionSentReportId}">
    <span class="d-none rts-flash" data-type="success">
        <spring:message code="admin.report.detail.flash.questionSent" arguments="${adminQuestionSentReportId}"/>
    </span>
</c:if>

<section class="section-secondary">
    <div class="container">

        <c:url var="reportsTabUrl" value="/admin/reports"/>

        <paw:page-header
                title="${pageTitle}"
                backHref="${reportsTabUrl}"
                backText="${backLabel}"
                cssClass="admin-header"/>

        <paw:admin-tabs active="reports"/>

        <%-- ============ HERO — start / active / terminal CTA ============ --%>
        <c:choose>
            <%-- START: report PENDING, product present and not yet under review --%>
            <c:when test="${report.status == 'PENDING' and not empty report.product and report.product.status != 'UNDER_REVIEW'}">
                <div class="report-hero report-hero--start">
                    <div class="report-hero__icon" aria-hidden="true">
                        <i class="bi bi-shield-exclamation"></i>
                    </div>
                    <div class="report-hero__content">
                        <p class="report-hero__title"><c:out value="${heroStartTitle}"/></p>
                        <p class="report-hero__text"><c:out value="${heroStartText}"/></p>
                    </div>
                    <div class="report-hero__actions">
                        <c:url var="startReviewUrl" value="/admin/reports/${report.id}/start-review"/>
                        <form:form action="${startReviewUrl}" method="post" novalidate="novalidate">
                            <input type="hidden" name="productId" value="${report.product.id}"/>
                            <paw:button text="${startReviewLabel}" variant="primary" size="md" type="submit"/>
                        </form:form>
                    </div>
                </div>
            </c:when>
            <%-- ACTIVE: report PENDING, product currently under review (exit only via resolve) --%>
            <c:when test="${report.status == 'PENDING' and not empty report.product and report.product.status == 'UNDER_REVIEW'}">
                <div class="report-hero report-hero--active">
                    <div class="report-hero__icon" aria-hidden="true">
                        <i class="bi bi-shield-lock"></i>
                    </div>
                    <div class="report-hero__content">
                        <p class="report-hero__title"><c:out value="${heroActiveTitle}"/></p>
                        <p class="report-hero__text"><c:out value="${heroActiveText}"/></p>
                    </div>
                    <div class="report-hero__actions">
                        <paw:button text="${resolveInvestigationLabel}" href="#resolve-section" variant="primary" size="md"/>
                    </div>
                </div>
            </c:when>
            <%-- TERMINAL: report already RESOLVED or REJECTED --%>
            <c:when test="${report.status != 'PENDING'}">
                <div class="report-hero report-hero--terminal">
                    <div class="report-hero__icon" aria-hidden="true">
                        <i class="bi bi-check2-circle"></i>
                    </div>
                    <div class="report-hero__content">
                        <p class="report-hero__title"><c:out value="${heroTerminalTitle}"/></p>
                        <p class="report-hero__text"><c:out value="${heroTerminalText}"/></p>
                    </div>
                </div>
            </c:when>
            <%-- PENDING with deleted product: no hero (cannot start review on a missing product) --%>
        </c:choose>

        <%-- Pre-compute display labels --%>
        <spring:message code="report.status.${report.status}" var="statusLbl"/>
        <spring:message code="report.reason.${report.reason}" var="reasonLbl"/>
        <c:set var="statusBadgeClass" value="admin-report-badge--rejected"/>
        <c:if test="${report.status == 'PENDING'}"><c:set var="statusBadgeClass" value="admin-report-badge--pending"/></c:if>
        <c:if test="${report.status == 'RESOLVED'}"><c:set var="statusBadgeClass" value="admin-report-badge--resolved"/></c:if>

        <c:set var="createdDisplay"  value="${pawfn:fmtDateTime(report.createdAt)}"/>
        <c:set var="resolvedDisplay" value="${pawfn:fmtDateTime(report.resolvedAt)}"/>

        <c:url var="productUrl" value="/products/${report.product.id}"/>

        <div class="row g-4">
            <div class="col-12 col-lg-8">

                <%-- ============ SUMMARY HEADER ============ --%>
                <div class="admin-report-summary">
                    <div>
                        <p class="admin-report-summary__title">
                            <c:out value="${sectionSummary}"/>
                            <span class="admin-report-summary__id">#<c:out value="${report.id}"/></span>
                        </p>
                        <p class="admin-report-summary__product">
                            <c:out value="${lblProduct}"/>:
                            <a href="${productUrl}">
                                <c:out value="${report.product.title}"/>
                            </a>
                            <span class="text-muted">(#<c:out value="${report.product.id}"/>)</span>
                        </p>
                    </div>
                    <div class="admin-report-summary__status">
                        <span class="admin-report-badge admin-report-badge--lg ${statusBadgeClass}">
                            <c:out value="${statusLbl}"/>
                        </span>
                    </div>

                    <dl class="admin-report-summary__meta">
                        <div>
                            <dt><c:out value="${lblMetaReporter}"/></dt>
                            <dd><c:out value="${report.reporter.email}"/></dd>
                        </div>
                        <div>
                            <dt><c:out value="${lblMetaCreated}"/></dt>
                            <dd class="is-muted"><c:out value="${createdDisplay}"/></dd>
                        </div>
                        <c:if test="${report.resolvedAt != null}">
                            <div>
                                <dt><c:out value="${lblMetaResolved}"/></dt>
                                <dd class="is-muted"><c:out value="${resolvedDisplay}"/></dd>
                            </div>
                        </c:if>
                        <c:if test="${report.resolvedBy != null}">
                            <div>
                                <dt><c:out value="${lblMetaResolvedBy}"/></dt>
                                <dd><c:out value="${report.resolvedBy.email}"/></dd>
                            </div>
                        </c:if>
                        <c:if test="${report.resolution != null}">
                            <spring:message code="report.resolution.${report.resolution}" var="resolutionLbl"/>
                            <div>
                                <dt><c:out value="${lblMetaResolution}"/></dt>
                                <dd><c:out value="${resolutionLbl}"/></dd>
                            </div>
                        </c:if>
                    </dl>
                </div>

                <%-- ============ CONTEXT (reason + reporter comments) ============ --%>
                <div class="admin-report-section">
                    <h2 class="admin-report-section__title">
                        <i class="bi bi-info-circle" aria-hidden="true"></i>
                        <c:out value="${sectionContext}"/>
                    </h2>

                    <div class="mb-3">
                        <p class="admin-report-summary__title mb-1"><c:out value="${lblReason}"/></p>
                        <%-- Reason rendered as the same reason-chip used in the report-item cards and the
                             by-product distribution, so the motivo reads identically everywhere. --%>
                        <c:set var="reasonModifier" value=""/>
                        <c:if test="${report.reason == 'INAPPROPRIATE_CONTENT'}"><c:set var="reasonModifier" value="reason-chip--inappropriate"/></c:if>
                        <c:if test="${report.reason == 'FRAUDULENT_LISTING'}"><c:set var="reasonModifier" value="reason-chip--fraudulent"/></c:if>
                        <c:if test="${report.reason == 'MISLEADING_INFO'}"><c:set var="reasonModifier" value="reason-chip--misleading"/></c:if>
                        <c:if test="${report.reason == 'PROHIBITED_ITEM'}"><c:set var="reasonModifier" value="reason-chip--prohibited"/></c:if>
                        <c:if test="${report.reason == 'SPAM_DUPLICATE'}"><c:set var="reasonModifier" value="reason-chip--spam"/></c:if>
                        <c:if test="${report.reason == 'OTHER'}"><c:set var="reasonModifier" value="reason-chip--other"/></c:if>
                        <p class="mb-0">
                            <span class="reason-chip ${reasonModifier}">
                                <span class="reason-chip__dot" aria-hidden="true"></span>
                                <c:out value="${reasonLbl}"/>
                            </span>
                        </p>
                    </div>

                    <div>
                        <p class="admin-report-summary__title mb-1"><c:out value="${lblComments}"/></p>
                        <c:choose>
                            <c:when test="${empty report.comments}">
                                <p class="admin-report-section__body admin-report-section__body--muted mb-0">
                                    <c:out value="${lblCommentsEmpty}"/>
                                </p>
                            </c:when>
                            <c:otherwise>
                                <paw:expandable-text text="${report.comments}" id="report-comments" lines="5"/>
                            </c:otherwise>
                        </c:choose>
                    </div>
                </div>

                <%-- ============ CONVERSATION (admin question + provider response) ============ --%>
                <c:if test="${not empty report.adminQuestion}">
                    <div class="admin-report-section">
                        <h2 class="admin-report-section__title">
                            <i class="bi bi-chat-left-text" aria-hidden="true"></i>
                            <spring:message code="admin.report.detail.conversation.title"/>
                        </h2>
                        <div class="conversation">

                            <%-- Admin bubble --%>
                            <c:set var="adminEmailRaw" value="${report.adminQuestionBy.email}"/>
                            <c:set var="adminInitials" value="${fn:toUpperCase(fn:substring(adminEmailRaw, 0, 2))}"/>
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
                                    <paw:expandable-text text="${report.adminQuestion}" id="report-admin-question" lines="5"/>
                                </div>
                            </div>

                            <%-- Provider bubble (only if response exists) --%>
                            <c:choose>
                                <c:when test="${not empty report.providerResponse}">
                                    <c:set var="providerEmailRaw" value="${report.product.provider.email}"/>
                                    <c:set var="providerInitials" value="${fn:toUpperCase(fn:substring(providerEmailRaw, 0, 2))}"/>
                                    <div class="conversation-bubble conversation-bubble--provider">
                                        <span class="conversation-bubble__avatar" aria-hidden="true"><c:out value="${providerInitials}"/></span>
                                        <div class="conversation-bubble__body">
                                            <div class="conversation-bubble__head">
                                                <span class="conversation-bubble__author">
                                                    <spring:message code="admin.report.detail.conversation.role.provider"/>
                                                </span>
                                                <c:if test="${report.providerResponseAt != null}">
                                                    <span class="conversation-bubble__timestamp">
                                                        <c:out value="${pawfn:fmtDateTime(report.providerResponseAt)}"/>
                                                    </span>
                                                </c:if>
                                            </div>
                                            <paw:expandable-text text="${report.providerResponse}" id="report-provider-response" lines="5"/>
                                        </div>
                                    </div>
                                </c:when>
                                <c:otherwise>
                                    <div class="admin-callout">
                                        <span class="admin-callout__icon" aria-hidden="true">
                                            <i class="bi bi-hourglass-split"></i>
                                        </span>
                                        <div class="admin-callout__body">
                                            <p class="admin-callout__text">
                                                <spring:message code="admin.report.detail.conversation.awaitingResponse"/>
                                            </p>
                                        </div>
                                    </div>
                                </c:otherwise>
                            </c:choose>
                        </div>
                    </div>
                </c:if>

                <%-- ============ ASK PROVIDER (only when PENDING and no question yet) ============ --%>
                <c:if test="${report.status == 'PENDING' and empty report.adminQuestion and not empty report.product}">
                    <div class="admin-report-section">
                        <h2 class="admin-report-section__title">
                            <i class="bi bi-question-circle" aria-hidden="true"></i>
                            <spring:message code="admin.report.detail.askProvider.title"/>
                        </h2>
                        <p class="text-muted small mb-3">
                            <spring:message code="admin.report.detail.askProvider.subtitle"/>
                        </p>

                        <div class="admin-callout admin-callout--warning mb-3">
                            <span class="admin-callout__icon" aria-hidden="true">
                                <i class="bi bi-exclamation-triangle"></i>
                            </span>
                            <div class="admin-callout__body">
                                <p class="admin-callout__title">
                                    <spring:message code="admin.report.detail.askProvider.privacyWarning.title"/>
                                </p>
                                <p class="admin-callout__text">
                                    <spring:message code="admin.report.detail.askProvider.privacyWarning"/>
                                </p>
                            </div>
                        </div>

                        <c:url var="askUrl" value="/admin/reports/${report.id}/ask"/>
                        <form:form modelAttribute="askProviderForm" action="${askUrl}" method="post" id="ask-question-form" novalidate="novalidate">
                            <div class="publish-field mb-3">
                                <label for="askQuestion" class="publish-field__label">
                                    <spring:message code="admin.report.detail.askProvider.questionLabel"/>
                                </label>
                                <spring:message code="admin.report.detail.askProvider.placeholder" var="askPlaceholder"/>
                                <div class="publish-field__char-wrap" data-char-wrap="">
                                    <form:textarea path="question" id="askQuestion" cssClass="publish-field__control form-control"
                                                   rows="4" maxlength="2000" placeholder="${askPlaceholder}"
                                                   data-char-input="true"/>
                                    <span class="publish-field__char-count" data-char-count aria-live="polite">
                                        <span data-char-current>0</span>/<span data-char-max>2000</span>
                                    </span>
                                </div>
                                <form:errors path="question" cssClass="publish-field__error" element="p"/>
                            </div>
                        <spring:message code="admin.report.detail.askProvider.questionLabel" var="askQuestionLabel"/>
                        <spring:message code="admin.report.detail.askProvider.placeholder" var="askPlaceholder"/>
                        <form:form modelAttribute="askProviderForm" action="${askUrl}" method="post" id="ask-question-form" novalidate="novalidate">
                            <paw:text-input id="askQuestion" path="question" label="${askQuestionLabel}"
                                            placeholder="${askPlaceholder}" textarea="true" rows="4" maxlength="2000"
                                            cssClass="mb-3"/>
                            <div class="d-flex justify-content-end">
                                <spring:message code="admin.report.detail.askProvider.submit" var="askSubmitLabel"/>
                                <paw:button text="${askSubmitLabel}" variant="primary" size="md"
                                            type="button" onclick="confirmAskQuestion()"/>
                            </div>
                        </form:form>
                    </div>
                </c:if>

                <%-- ============ RESOLVE ACTION (only when PENDING) ============ --%>
                <c:if test="${report.status == 'PENDING'}">
                    <div id="resolve-section" class="admin-report-section admin-report-section--resolve">
                        <h2 class="admin-report-section__title">
                            <i class="bi bi-shield-check" aria-hidden="true"></i>
                            <c:out value="${sectionResolve}"/>
                        </h2>
                        <p class="text-muted small mb-3"><c:out value="${sectionResolveSubtitle}"/></p>

                        <c:if test="${not empty report.adminQuestion and empty report.providerResponse}">
                            <div class="admin-callout admin-callout--warning mb-3">
                                <span class="admin-callout__icon" aria-hidden="true">
                                    <i class="bi bi-hourglass-split"></i>
                                </span>
                                <div class="admin-callout__body">
                                    <p class="admin-callout__title">
                                        <spring:message code="admin.report.detail.resolveWhileWaiting.title"/>
                                    </p>
                                    <p class="admin-callout__text">
                                        <spring:message code="admin.report.detail.resolveWhileWaiting.text"/>
                                    </p>
                                </div>
                            </div>
                        </c:if>

                        <c:url var="resolveUrl" value="/admin/reports/${report.id}/resolve"/>
                        <form:form modelAttribute="resolveReportForm" action="${resolveUrl}" method="post" novalidate="novalidate">
                            <%-- CTA dropdown: use the imperative form of the action so the
                                 option reads as "pause product" instead of "product paused". --%>
                            <paw:dropdown id="resolutionField" path="resolution" label="${actionResolutionLabel}"
                                          options="${resolutionOptions}" optionMsgPrefix="report.resolution.action"
                                          cssClass="mb-3"/>
                            <paw:text-input id="adminReason" path="reason" label="${actionReasonLabel}"
                                            placeholder="${actionReasonPlaceholder}" textarea="true" rows="3" maxlength="500"
                                            cssClass="mb-3"/>
                            <div class="publish-field mb-3">
                                <label for="resolutionField" class="publish-field__label">
                                    <c:out value="${actionResolutionLabel}"/>
                                </label>
                                <form:select path="resolution" id="resolutionField" cssClass="publish-field__control form-select">
                                    <c:forEach var="opt" items="${resolutionOptions}">
                                        <%-- CTA dropdown: use the imperative form of the action so the
                                             option reads as "pause product" instead of "product paused". --%>
                                        <spring:message code="report.resolution.action.${opt}" var="optLbl"/>
                                        <form:option value="${opt}" label="${optLbl}"/>
                                    </c:forEach>
                                </form:select>
                                <form:errors path="resolution" cssClass="publish-field__error" element="p"/>
                            </div>
                            <div class="publish-field mb-3">
                                <label for="adminReason" class="publish-field__label">
                                    <c:out value="${actionReasonLabel}"/>
                                </label>
                                <div class="publish-field__char-wrap" data-char-wrap="">
                                    <form:textarea path="reason" id="adminReason" cssClass="publish-field__control form-control"
                                                   rows="3" maxlength="500" placeholder="${actionReasonPlaceholder}"
                                                   data-char-input="true"/>
                                    <span class="publish-field__char-count" data-char-count aria-live="polite">
                                        <span data-char-current>0</span>/<span data-char-max>500</span>
                                    </span>
                                </div>
                                <form:errors path="reason" cssClass="publish-field__error" element="p"/>
                            </div>
                            <div class="d-flex gap-2 justify-content-end">
                                <paw:button text="${actionCancel}" variant="secondary" size="md" href="${reportsTabUrl}"/>
                                <paw:button text="${actionSubmit}" variant="primary" size="md" type="submit"/>
                            </div>
                        </form:form>
                    </div>
                </c:if>
            </div>

            <%-- ============ SIDEBAR (reported product + history timeline) ============ --%>
            <aside class="col-12 col-lg-4">

                <div class="admin-report-section">
                    <h2 class="admin-report-section__title">
                        <i class="bi bi-clock-history" aria-hidden="true"></i>
                        <c:out value="${sectionHistory}"/>
                    </h2>

                    <%-- One report-scoped timeline, newest first: it opens at the top with the most recent
                         event (normally the resolution) and closes at the bottom with the report submission.
                         The product / provider events in between are limited to the report's lifetime and
                         ordered newest → oldest by the service, so the spine is a single continuous line. --%>
                    <div class="admin-timeline-wrapper">
                      <ul class="admin-timeline">
                        <c:forEach var="a" items="${historyActions}">
                            <spring:message code="admin.action.type.${a.actionType}" var="actLbl"/>
                            <c:set var="actCreatedDisplay" value="${fn:replace(fn:substring(a.createdAt, 0, 16), 'T', ' ')}"/>
                            <c:set var="itemClass" value=""/>
                            <c:if test="${a.actionType == 'REPORT_RESOLVED' or a.actionType == 'PRODUCT_RESUMED' or a.actionType == 'USER_REACTIVATED'}"><c:set var="itemClass" value="admin-timeline__item--resolved"/></c:if>
                            <c:if test="${a.actionType == 'REPORT_REJECTED' or a.actionType == 'PRODUCT_PAUSED'}"><c:set var="itemClass" value="admin-timeline__item--rejected"/></c:if>
                            <c:if test="${a.actionType == 'PRODUCT_DELETED' or a.actionType == 'USER_DEACTIVATED'}"><c:set var="itemClass" value="admin-timeline__item--danger"/></c:if>
                            <li class="admin-timeline__item ${itemClass}">
                                <span class="admin-timeline__dot" aria-hidden="true"></span>
                                <span class="admin-timeline__action"><c:out value="${actLbl}"/></span>
                                <span class="admin-timeline__meta">
                                    <c:out value="${a.adminUser.email}"/> · <c:out value="${actCreatedDisplay}"/>
                                </span>
                            </li>
                        </c:forEach>
                        <%-- Oldest event, pinned to the bottom: the report submission that opened the case. --%>
                        <li class="admin-timeline__item">
                            <span class="admin-timeline__dot" aria-hidden="true"></span>
                            <span class="admin-timeline__action"><c:out value="${historyEvtCreated}"/></span>
                            <span class="admin-timeline__meta">
                                <c:out value="${fn:replace(fn:substring(report.createdAt, 0, 16), 'T', ' ')}"/>
                            </span>
                        </li>
                      </ul>
                    </div>
                    <c:set var="hasAny" value="${not empty reportActions or not empty productActions or not empty userActions}"/>
                    <c:choose>
                        <c:when test="${not hasAny}">
                            <div class="admin-empty admin-empty--inline">
                                <div class="admin-empty__icon" aria-hidden="true"><i class="bi bi-clock-history"></i></div>
                                <paw:h3 cssClass="admin-empty__title" text="${historyEmptyTitle}"/>
                                <p class="admin-empty__description"><c:out value="${historyEmptyDescription}"/></p>
                            </div>
                        </c:when>
                        <c:otherwise>

                          <div class="admin-timeline-wrapper">

                            <c:if test="${not empty reportActions}">
                                <p class="admin-timeline__group"><c:out value="${historyGroupReport}"/></p>
                                <ul class="admin-timeline">
                                    <c:forEach var="a" items="${reportActions}">
                                        <spring:message code="admin.action.type.${a.actionType}" var="actLbl"/>
                                        <c:set var="actCreatedDisplay" value="${pawfn:fmtDateTime(a.createdAt)}"/>
                                        <c:set var="itemClass" value=""/>
                                        <c:if test="${a.actionType == 'REPORT_RESOLVED'}"><c:set var="itemClass" value="admin-timeline__item--resolved"/></c:if>
                                        <c:if test="${a.actionType == 'REPORT_REJECTED'}"><c:set var="itemClass" value="admin-timeline__item--rejected"/></c:if>
                                        <li class="admin-timeline__item ${itemClass}">
                                            <span class="admin-timeline__dot" aria-hidden="true"></span>
                                            <span class="admin-timeline__action"><c:out value="${actLbl}"/></span>
                                            <span class="admin-timeline__meta">
                                                <c:out value="${a.adminUser.email}"/> · <c:out value="${actCreatedDisplay}"/>
                                            </span>
                                            <c:if test="${not empty a.reason}">
                                                <p class="admin-timeline__reason"><c:out value="${a.reason}"/></p>
                                            </c:if>
                                        </li>
                                    </c:forEach>
                                </ul>
                            </c:if>

                            <c:if test="${not empty productActions}">
                                <p class="admin-timeline__group"><c:out value="${historyGroupProduct}"/></p>
                                <ul class="admin-timeline">
                                    <c:forEach var="a" items="${productActions}">
                                        <spring:message code="admin.action.type.${a.actionType}" var="actLbl"/>
                                        <c:set var="actCreatedDisplay" value="${pawfn:fmtDateTime(a.createdAt)}"/>
                                        <c:set var="itemClass" value=""/>
                                        <c:if test="${a.actionType == 'PRODUCT_DELETED'}"><c:set var="itemClass" value="admin-timeline__item--danger"/></c:if>
                                        <c:if test="${a.actionType == 'PRODUCT_PAUSED'}"><c:set var="itemClass" value="admin-timeline__item--rejected"/></c:if>
                                        <c:if test="${a.actionType == 'PRODUCT_RESUMED'}"><c:set var="itemClass" value="admin-timeline__item--resolved"/></c:if>
                                        <li class="admin-timeline__item ${itemClass}">
                                            <span class="admin-timeline__dot" aria-hidden="true"></span>
                                            <span class="admin-timeline__action"><c:out value="${actLbl}"/></span>
                                            <span class="admin-timeline__meta">
                                                <c:out value="${a.adminUser.email}"/> · <c:out value="${actCreatedDisplay}"/>
                                            </span>
                                            <c:if test="${not empty a.reason}">
                                                <p class="admin-timeline__reason"><c:out value="${a.reason}"/></p>
                                            </c:if>
                                        </li>
                                    </c:forEach>
                                </ul>
                            </c:if>

                            <c:if test="${not empty userActions}">
                                <p class="admin-timeline__group"><c:out value="${historyGroupUser}"/></p>
                                <ul class="admin-timeline">
                                    <c:forEach var="a" items="${userActions}">
                                        <spring:message code="admin.action.type.${a.actionType}" var="actLbl"/>
                                        <c:set var="actCreatedDisplay" value="${pawfn:fmtDateTime(a.createdAt)}"/>
                                        <c:set var="itemClass" value=""/>
                                        <c:if test="${a.actionType == 'USER_DEACTIVATED'}"><c:set var="itemClass" value="admin-timeline__item--danger"/></c:if>
                                        <c:if test="${a.actionType == 'USER_REACTIVATED'}"><c:set var="itemClass" value="admin-timeline__item--resolved"/></c:if>
                                        <li class="admin-timeline__item ${itemClass}">
                                            <span class="admin-timeline__dot" aria-hidden="true"></span>
                                            <span class="admin-timeline__action"><c:out value="${actLbl}"/></span>
                                            <span class="admin-timeline__meta">
                                                <c:out value="${a.adminUser.email}"/> · <c:out value="${actCreatedDisplay}"/>
                                            </span>
                                            <c:if test="${not empty a.reason}">
                                                <p class="admin-timeline__reason"><c:out value="${a.reason}"/></p>
                                            </c:if>
                                        </li>
                                    </c:forEach>
                                </ul>
                            </c:if>

                          </div>

                        </c:otherwise>
                    </c:choose>
                </div>

                <%-- ============ REPORTED PRODUCT (embedded product card) ============ --%>
                <div class="admin-report-section admin-report-section--product">
                    <h2 class="admin-report-section__title">
                        <i class="bi bi-box-seam" aria-hidden="true"></i>
                        <c:out value="${sectionProduct}"/>
                    </h2>
                    <p class="text-muted small mb-3"><c:out value="${sectionProductSubtitle}"/></p>

                    <c:choose>
                        <c:when test="${not empty reportedProduct and not empty reportedProductPrice}">
                            <div class="admin-report-product-card">
                                <paw:product-card
                                        publication="${reportedProduct}"
                                        price="${reportedProductPrice}"
                                        noFavorite="${true}"/>
                            </div>
                        </c:when>
                        <c:otherwise>
                            <p class="admin-report-section__body admin-report-section__body--muted mb-0">
                                <c:out value="${sectionProductEmpty}"/>
                            </p>
                        </c:otherwise>
                    </c:choose>
                </div>
            </aside>
        </div>

    </div>
</section>

<c:if test="${report.status == 'PENDING' and empty report.adminQuestion and not empty report.product}">
    <spring:message code="admin.report.detail.askProvider.confirm.title"      var="askConfirmTitle"/>
    <spring:message code="admin.report.detail.askProvider.confirm.body"       var="askConfirmBody"/>
    <spring:message code="admin.report.detail.askProvider.confirm.confirmBtn" var="askConfirmBtn"/>
    <spring:message code="admin.report.detail.askProvider.confirm.cancelBtn"  var="askConfirmCancelBtn"/>

    <span id="ask-question-confirm-body-text" class="visually-hidden"><c:out value="${askConfirmBody}"/></span>
    <paw:confirm-modal modalId="ask-question-confirm-modal"
                       title="${askConfirmTitle}"
                       confirmText="${askConfirmBtn}"
                       cancelText="${askConfirmCancelBtn}"/>

    <script>
    (function () {
        var modalEl = document.getElementById('ask-question-confirm-modal');
        if (!modalEl) return;
        var bodyEl     = document.getElementById('ask-question-confirm-modal-body');
        var confirmBtn = document.getElementById('ask-question-confirm-modal-confirm-btn');
        var iconBg     = document.getElementById('ask-question-confirm-modal-icon-bg');
        var iconEl     = document.getElementById('ask-question-confirm-modal-icon');
        var bsModal    = new bootstrap.Modal(modalEl);

        iconBg.className   = 'feedback-modal__icon mb-3 feedback-modal__icon--success';
        iconEl.className   = 'bi bi-question-circle feedback-modal__icon-glyph';
        bodyEl.textContent = document.getElementById('ask-question-confirm-body-text').textContent;

        window.confirmAskQuestion = function () {
            var form = document.getElementById('ask-question-form');
            if (!form) return;
            var textarea = form.querySelector('textarea[name="question"]');
            if (textarea && textarea.value.trim().length < 10) {
                // Let the server validator run for the proper error message + re-render.
                form.submit();
                return;
            }
            bsModal.show();
        };

        confirmBtn.addEventListener('click', function () {
            var form = document.getElementById('ask-question-form');
            if (!form) return;
            confirmBtn.disabled = true;
            form.submit();
        });
    }());
    </script>
</c:if>

<paw:footer></paw:footer>
</body>
</html>
