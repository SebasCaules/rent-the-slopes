<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>

<%@ taglib prefix="c"      uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fn"     uri="http://java.sun.com/jsp/jstl/functions" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>
<%@ taglib prefix="paw"    tagdir="/WEB-INF/tags" %>

<spring:message code="myListings.productReports.title"           var="prTitle"/>
<spring:message code="myListings.productReports.subtitle"        var="prSubtitle"/>
<spring:message code="myListings.productReports.back"            var="prBack"/>
<spring:message code="myListings.productReports.privacyNote"     var="prPrivacy"/>
<spring:message code="myListings.productReports.empty.title"     var="prEmptyTitle"/>
<spring:message code="myListings.productReports.empty.desc"      var="prEmptyDesc"/>
<spring:message code="myListings.productReports.report.eyebrow"  var="prReportEyebrow"/>
<spring:message code="myListings.productReports.timeline.title"  var="prTimelineTitle"/>
<spring:message code="myListings.productReports.conversation.title" var="prConversationTitle"/>
<spring:message code="myListings.productReports.event.submitted" var="prEvtSubmitted"/>
<spring:message code="myListings.productReports.event.adminQuestion"   var="prEvtAdminQuestion"/>
<spring:message code="myListings.productReports.event.providerResponse" var="prEvtProviderResponse"/>
<spring:message code="myListings.productReports.respond.cta"     var="prRespondCta"/>
<spring:message code="myListings.productReports.product.aside"   var="prProductAside"/>
<spring:message code="myListings.productReports.awaitingResponse" var="prAwaitingResponse"/>
<spring:message code="admin.report.detail.conversation.role.admin"    var="prRoleAdmin"/>
<spring:message code="admin.report.detail.conversation.role.provider" var="prRoleProvider"/>

<!DOCTYPE html>
<html>
<head>
    <%@ include file="/WEB-INF/views/layout/head.jsp" %>
    <c:url var="adminCssUrl" value="/css/admin.css"/>
    <link rel="stylesheet" href="${adminCssUrl}"/>
    <title><c:out value="${prTitle}"/> — Rent The Slopes</title>
</head>
<body class="page-bg">

<paw:navbar/>

<section class="section-secondary">
    <div class="container">

        <c:url var="backUrl" value="/my-listings"/>
        <div class="mb-3">
            <a href="${backUrl}" class="btn btn-custom btn-outline-custom btn-sm-custom">
                <i class="bi bi-arrow-left" aria-hidden="true"></i>
                <c:out value="${prBack}"/>
            </a>
        </div>
        <div class="mb-4">
            <paw:h1 text="${prTitle}" cssClass="mb-2"/>
            <paw:p text="${prSubtitle}" cssClass="text-muted mb-0"/>
        </div>

        <%-- Privacy disclaimer: full-container-width, icon left, text spreading across the rest,
             both vertically centered against each other (via base .admin-callout align-items: center). --%>
        <div class="admin-callout mb-4">
            <span class="admin-callout__icon" aria-hidden="true">
                <i class="bi bi-shield-lock"></i>
            </span>
            <p class="admin-callout__text mb-0">
                <c:out value="${prPrivacy}"/>
            </p>
        </div>

        <div class="row g-4">

            <%-- ============== LEFT: timelines + conversations ============== --%>
            <div class="col-12 col-lg-8">
                <c:choose>
                    <c:when test="${empty reports}">
                        <div class="d-flex flex-column align-items-center justify-content-center py-5 empty-state-shell">
                            <div class="empty-state-icon">
                                <i class="bi bi-shield-check"></i>
                            </div>
                            <paw:h2 text="${prEmptyTitle}" cssClass="mb-3 fw-bold"/>
                            <paw:p text="${prEmptyDesc}" cssClass="mb-0 text-muted fs-5"/>
                        </div>
                    </c:when>
                    <c:otherwise>
                        <div class="d-flex flex-column gap-3">
                            <c:forEach var="r" items="${reports}">
                                <c:set var="actions" value="${actionsByReportId[r.id]}"/>
                                <spring:message code="report.status.${r.status}" var="rStatusLbl"/>
                                <c:set var="rStatusClass" value="admin-report-badge--rejected"/>
                                <c:if test="${r.status == 'PENDING'}"><c:set var="rStatusClass" value="admin-report-badge--pending"/></c:if>
                                <c:if test="${r.status == 'RESOLVED'}"><c:set var="rStatusClass" value="admin-report-badge--resolved"/></c:if>

                                <c:set var="createdDisplay" value="${fn:replace(fn:substring(r.createdAt, 0, 16), 'T', ' ')}"/>

                                <article class="admin-report-section">
                                    <header class="d-flex flex-wrap align-items-center justify-content-between gap-2 mb-3">
                                        <span class="text-muted small text-uppercase fw-bold">
                                            <c:out value="${prReportEyebrow}"/> #<c:out value="${r.id}"/>
                                        </span>
                                        <span class="admin-report-badge admin-report-badge--lg ${rStatusClass}">
                                            <c:out value="${rStatusLbl}"/>
                                        </span>
                                    </header>

                                    <%-- =========== CONVERSATION (if admin asked) =========== --%>
                                    <c:if test="${not empty r.adminQuestion}">
                                        <h3 class="admin-report-section__title">
                                            <i class="bi bi-chat-left-text" aria-hidden="true"></i>
                                            <c:out value="${prConversationTitle}"/>
                                        </h3>
                                        <div class="conversation mb-3">
                                            <%-- Admin bubble: provider has the right to see this; it was sent to them --%>
                                            <div class="conversation-bubble conversation-bubble--admin">
                                                <span class="conversation-bubble__avatar" aria-hidden="true">A</span>
                                                <div class="conversation-bubble__body">
                                                    <div class="conversation-bubble__head">
                                                        <span class="conversation-bubble__author">
                                                            <c:out value="${prRoleAdmin}"/>
                                                        </span>
                                                        <c:if test="${r.adminQuestionAt != null}">
                                                            <span class="conversation-bubble__timestamp">
                                                                <c:out value="${fn:replace(fn:substring(r.adminQuestionAt, 0, 16), 'T', ' ')}"/>
                                                            </span>
                                                        </c:if>
                                                    </div>
                                                    <p><c:out value="${r.adminQuestion}"/></p>
                                                </div>
                                            </div>

                                            <%-- Provider bubble: their own response --%>
                                            <c:choose>
                                                <c:when test="${not empty r.providerResponse}">
                                                    <div class="conversation-bubble conversation-bubble--provider">
                                                        <span class="conversation-bubble__avatar" aria-hidden="true">YO</span>
                                                        <div class="conversation-bubble__body">
                                                            <div class="conversation-bubble__head">
                                                                <span class="conversation-bubble__author">
                                                                    <c:out value="${prRoleProvider}"/>
                                                                </span>
                                                                <c:if test="${r.providerResponseAt != null}">
                                                                    <span class="conversation-bubble__timestamp">
                                                                        <c:out value="${fn:replace(fn:substring(r.providerResponseAt, 0, 16), 'T', ' ')}"/>
                                                                    </span>
                                                                </c:if>
                                                            </div>
                                                            <p><c:out value="${r.providerResponse}"/></p>
                                                        </div>
                                                    </div>
                                                </c:when>
                                                <c:otherwise>
                                                    <div class="admin-callout admin-callout--warning admin-callout--centered">
                                                        <span class="admin-callout__icon" aria-hidden="true">
                                                            <i class="bi bi-hourglass-split"></i>
                                                        </span>
                                                        <p class="admin-callout__text mb-0">
                                                            <c:out value="${prAwaitingResponse}"/>
                                                        </p>
                                                    </div>
                                                </c:otherwise>
                                            </c:choose>
                                        </div>
                                    </c:if>

                                    <%-- =========== TIMELINE =========== --%>
                                    <h3 class="admin-report-section__title">
                                        <i class="bi bi-clock-history" aria-hidden="true"></i>
                                        <c:out value="${prTimelineTitle}"/>
                                    </h3>
                                    <div class="admin-timeline-wrapper">
                                        <ul class="admin-timeline">
                                            <li class="admin-timeline__item">
                                                <span class="admin-timeline__dot" aria-hidden="true"></span>
                                                <span class="admin-timeline__action"><c:out value="${prEvtSubmitted}"/></span>
                                                <span class="admin-timeline__meta"><c:out value="${createdDisplay}"/></span>
                                            </li>

                                            <c:if test="${not empty r.adminQuestion}">
                                                <c:set var="aqDisplay" value="${fn:replace(fn:substring(r.adminQuestionAt, 0, 16), 'T', ' ')}"/>
                                                <li class="admin-timeline__item">
                                                    <span class="admin-timeline__dot" aria-hidden="true"></span>
                                                    <span class="admin-timeline__action"><c:out value="${prEvtAdminQuestion}"/></span>
                                                    <span class="admin-timeline__meta"><c:out value="${aqDisplay}"/></span>
                                                </li>
                                            </c:if>

                                            <c:if test="${not empty r.providerResponse}">
                                                <c:set var="prDisplay" value="${fn:replace(fn:substring(r.providerResponseAt, 0, 16), 'T', ' ')}"/>
                                                <li class="admin-timeline__item">
                                                    <span class="admin-timeline__dot" aria-hidden="true"></span>
                                                    <span class="admin-timeline__action"><c:out value="${prEvtProviderResponse}"/></span>
                                                    <span class="admin-timeline__meta"><c:out value="${prDisplay}"/></span>
                                                </li>
                                            </c:if>

                                            <c:forEach var="a" items="${actions}">
                                                <spring:message code="admin.action.type.${a.actionType}" var="actLbl"/>
                                                <c:set var="actDisplay" value="${fn:replace(fn:substring(a.createdAt, 0, 16), 'T', ' ')}"/>
                                                <c:set var="itemClass" value=""/>
                                                <c:if test="${a.actionType == 'REPORT_RESOLVED'}"><c:set var="itemClass" value="admin-timeline__item--resolved"/></c:if>
                                                <c:if test="${a.actionType == 'REPORT_REJECTED'}"><c:set var="itemClass" value="admin-timeline__item--rejected"/></c:if>
                                                <li class="admin-timeline__item ${itemClass}">
                                                    <span class="admin-timeline__dot" aria-hidden="true"></span>
                                                    <span class="admin-timeline__action"><c:out value="${actLbl}"/></span>
                                                    <span class="admin-timeline__meta"><c:out value="${actDisplay}"/></span>
                                                </li>
                                            </c:forEach>
                                        </ul>
                                    </div>

                                    <%-- Respond CTA when there's an open question awaiting the provider --%>
                                    <c:if test="${r.status == 'PENDING' and not empty r.adminQuestion and empty r.providerResponse}">
                                        <c:url var="respondUrl" value="/my-listings/reports/${r.id}"/>
                                        <div class="d-flex justify-content-end mt-3">
                                            <paw:button text="${prRespondCta}" variant="primary" size="sm" href="${respondUrl}"/>
                                        </div>
                                    </c:if>
                                </article>
                            </c:forEach>
                        </div>

                        <c:if test="${page.totalPages > 1}">
                            <c:url var="paginationBaseUrl" value="/my-listings/products/${product.id}/reports"/>
                            <paw:pagination
                                    currentPage="${page.pageNumber}"
                                    totalPages="${page.totalPages}"
                                    baseUrl="${paginationBaseUrl}?"/>
                        </c:if>
                    </c:otherwise>
                </c:choose>
            </div>

            <%-- ============== RIGHT: product card (sticky for long lists) ============== --%>
            <aside class="col-12 col-lg-4">
                <div class="product-reports-aside">
                    <h2 class="admin-report-section__title mb-3">
                        <i class="bi bi-box-seam" aria-hidden="true"></i>
                        <c:out value="${prProductAside}"/>
                    </h2>
                    <paw:product-card
                            publication="${product}"
                            price="${product.effectivePrice}"
                            noFavorite="${true}"/>
                </div>
            </aside>
        </div>
    </div>
</section>

<paw:footer></paw:footer>
</body>
</html>
