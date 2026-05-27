<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>

<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fn" uri="http://java.sun.com/jsp/jstl/functions" %>
<%@ taglib prefix="paw" tagdir="/WEB-INF/tags" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>

<!DOCTYPE html>
<html>
<head>
    <%@ include file="/WEB-INF/views/layout/head.jsp" %>
    <c:url var="adminCssUrl" value="/css/admin.css"/>
    <link rel="stylesheet" href="${adminCssUrl}"/>
    <title><spring:message code="myListings.reports.title"/> — Rent The Slopes</title>
</head>

<body class="page-bg">

<paw:navbar />

<section class="section-secondary">
    <div class="container">

        <c:if test="${not empty providerResponseSentReportId}">
            <span class="d-none rts-flash" data-type="success">
                <spring:message code="myListings.reports.flash.responseSent" arguments="${providerResponseSentReportId}"/>
            </span>
        </c:if>

        <spring:message code="myListings.reports.title"       var="mlrTitle"/>
        <spring:message code="myListings.reports.subtitle"    var="mlrSubtitle"/>
        <spring:message code="myListings.reports.empty.title" var="mlrEmptyTitle"/>
        <spring:message code="myListings.reports.empty.desc"  var="mlrEmptyDesc"/>
        <spring:message code="myListings.reports.card.questionFrom" var="mlrQuestionFrom"/>
        <spring:message code="myListings.reports.card.respond" var="mlrRespond"/>

        <div class="mb-4">
            <paw:h1 cssClass="publish-hero__title mb-2"><c:out value="${mlrTitle}"/></paw:h1>
            <paw:p text="${mlrSubtitle}" cssClass="text-muted"/>
        </div>

        <c:choose>
            <c:when test="${empty reports}">
                <div class="d-flex flex-column align-items-center justify-content-center py-5 empty-state-shell">
                    <div class="empty-state-icon">
                        <i class="bi bi-chat-left-dots"></i>
                    </div>
                    <paw:h2 text="${mlrEmptyTitle}" cssClass="mb-3 fw-bold" />
                    <paw:p text="${mlrEmptyDesc}" cssClass="mb-0 text-muted fs-5" />
                </div>
            </c:when>
            <c:otherwise>
                <div class="inbox d-flex flex-column gap-3">
                    <c:forEach var="r" items="${reports}">
                        <c:url var="respondUrl" value="/my-listings/reports/${r.id}"/>
                        <spring:message code="myListings.reports.card.pending" var="mlrPending"/>
                        <article class="inbox-card">
                            <div class="inbox-card__placeholder" aria-hidden="true">
                                <i class="bi bi-box-seam"></i>
                            </div>
                            <div class="inbox-card__body">
                                <div class="inbox-card__head">
                                    <h3 class="inbox-card__title"><c:out value="${r.product.title}"/></h3>
                                    <span class="inbox-card__badge">
                                        <c:out value="${mlrPending}"/>
                                    </span>
                                </div>
                                <p class="inbox-card__quote">
                                    <c:out value="${r.adminQuestion}"/>
                                </p>
                                <div class="inbox-card__foot">
                                    <span class="inbox-card__meta">
                                        <c:out value="${mlrQuestionFrom}"/>
                                        <c:if test="${r.adminQuestionAt != null}">
                                            · <c:out value="${fn:replace(fn:substring(r.adminQuestionAt, 0, 16), 'T', ' ')}"/>
                                        </c:if>
                                    </span>
                                    <paw:button text="${mlrRespond}" variant="primary" size="sm" href="${respondUrl}"/>
                                </div>
                            </div>
                        </article>
                    </c:forEach>
                </div>

                <c:url var="baseUrl" value="/my-listings/reports"/>
                <paw:pagination
                        currentPage="${page.pageNumber}"
                        totalPages="${page.totalPages}"
                        baseUrl="${baseUrl}?" />
            </c:otherwise>
        </c:choose>
    </div>
</section>

<paw:footer></paw:footer>
</body>
</html>
