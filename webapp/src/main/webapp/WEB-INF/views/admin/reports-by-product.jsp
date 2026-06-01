<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c"      uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fn"     uri="http://java.sun.com/jsp/jstl/functions" %>
<%@ taglib prefix="form"   uri="http://www.springframework.org/tags/form" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>
<%@ taglib prefix="paw"    tagdir="/WEB-INF/tags" %>

<spring:message code="admin.reports.byProduct.title"        var="pageTitle" arguments="${product.id}"/>
<spring:message code="admin.reports.byProduct.summary.pending"   var="lblPending"/>
<spring:message code="admin.reports.byProduct.summary.resolved"  var="lblResolved"/>
<spring:message code="admin.reports.byProduct.summary.rejected"  var="lblRejected"/>
<spring:message code="admin.reports.byProduct.summary.reasons"   var="lblReasons"/>
<spring:message code="admin.reports.byProduct.bulk.title"        var="lblBulkTitle"/>
<spring:message code="admin.reports.byProduct.bulk.subtitle"     var="lblBulkSubtitle"/>
<spring:message code="admin.reports.byProduct.bulk.resolutionLabel" var="lblBulkResolutionLabel"/>
<spring:message code="admin.reports.byProduct.bulk.reasonLabel"  var="lblBulkReasonLabel"/>
<spring:message code="admin.reports.byProduct.bulk.confirmation" var="lblBulkConfirmation"/>
<spring:message code="admin.reports.byProduct.bulk.submit"       var="lblBulkSubmit"/>
<spring:message code="admin.reports.byProduct.empty.allResolved" var="lblAllResolved"/>
<spring:message code="admin.reports.byProduct.list.title"        var="lblListTitle"/>
<spring:message code="admin.reports.byProduct.list.empty"        var="lblListEmpty"/>
<spring:message code="admin.reports.byProduct.row.viewDetail"    var="lblViewDetail"/>
<spring:message code="admin.reports.byProduct.back"              var="lblBack"/>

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

<c:if test="${not empty bulkResolvedCount}">
    <spring:message code="report.resolution.${bulkResolvedResolution}" var="bulkResolvedResolutionLbl"
                    text="${bulkResolvedResolution}"/>
    <span class="d-none rts-flash" data-type="success">
        <spring:message code="admin.reports.byProduct.flash.bulkResolved"
                        arguments="${bulkResolvedCount},${bulkResolvedResolutionLbl}"/>
    </span>
</c:if>
<c:if test="${not empty bulkResolveValidationError}">
    <span class="d-none rts-flash" data-type="warning">
        <spring:message code="admin.reports.byProduct.flash.validationError"/>
    </span>
</c:if>

<section class="section-secondary">
    <div class="container">

        <c:url var="reportsTabUrl" value="/admin/reports"/>
        <paw:page-header title="${pageTitle}"
                         backHref="${reportsTabUrl}"
                         backText="${lblBack}"
                         cssClass="admin-header"/>

        <paw:admin-tabs active="reports"/>

        <c:url var="productUrl" value="/products/${product.id}"/>

        <div class="row g-4">

            <%-- ========= LEFT: report context + bulk action + report list ========= --%>
            <div class="col-12 col-lg-8">

                <%-- ----- Report context (provider · timeline · counts) ----- --%>
                <div class="admin-report-section">
                    <span class="product-report-header__eyebrow">
                        <spring:message code="admin.reports.byProduct.eyebrow" arguments="${product.id}"/>
                    </span>
                    <h2 class="product-report-header__title">
                        <a href="${productUrl}"><c:out value="${product.title}"/></a>
                    </h2>

                    <div class="product-report-header__meta">
                        <c:if test="${not empty product.provider}">
                            <span>
                                <strong><spring:message code="admin.reports.byProduct.provider"/>:</strong>
                                <c:out value="${product.provider.email}"/>
                            </span>
                        </c:if>
                        <c:if test="${summary.firstReportedAt != null}">
                            <span>
                                <strong><spring:message code="admin.reports.byProduct.firstReportedAt"/>:</strong>
                                <c:out value="${fn:substring(summary.firstReportedAt, 0, 10)}"/>
                            </span>
                        </c:if>
                        <c:if test="${summary.lastReportedAt != null}">
                            <span>
                                <strong><spring:message code="admin.reports.byProduct.lastReportedAt"/>:</strong>
                                <c:out value="${fn:substring(summary.lastReportedAt, 0, 10)}"/>
                            </span>
                        </c:if>
                    </div>
                    <div class="stat-cluster">
                        <span class="stat-pill stat-pill--pending">
                            <span class="stat-pill__num"><c:out value="${summary.pendingCount}"/></span>
                            <span class="stat-pill__label"><c:out value="${lblPending}"/></span>
                        </span>
                        <span class="stat-pill stat-pill--resolved">
                            <span class="stat-pill__num"><c:out value="${summary.resolvedCount}"/></span>
                            <span class="stat-pill__label"><c:out value="${lblResolved}"/></span>
                        </span>
                        <span class="stat-pill">
                            <span class="stat-pill__num"><c:out value="${summary.rejectedCount}"/></span>
                            <span class="stat-pill__label"><c:out value="${lblRejected}"/></span>
                        </span>
                    </div>

                </div>

                <c:if test="${not empty summary.countByReason}">
                    <div class="admin-report-section mb-4">
                        <h2 class="admin-report-section__title">
                            <i class="bi bi-tags" aria-hidden="true"></i>
                            <c:out value="${lblReasons}"/>
                        </h2>
                        <div class="reason-chips">
                            <c:forEach var="entry" items="${summary.countByReason}">
                                <spring:message code="report.reason.${entry.key}" var="reasonLbl"/>
                                <c:set var="reasonModifier" value=""/>
                                <c:if test="${entry.key == 'INAPPROPRIATE_CONTENT'}"><c:set var="reasonModifier" value="reason-chip--inappropriate"/></c:if>
                                <c:if test="${entry.key == 'FRAUDULENT_LISTING'}"><c:set var="reasonModifier" value="reason-chip--fraudulent"/></c:if>
                                <c:if test="${entry.key == 'MISLEADING_INFO'}"><c:set var="reasonModifier" value="reason-chip--misleading"/></c:if>
                                <c:if test="${entry.key == 'PROHIBITED_ITEM'}"><c:set var="reasonModifier" value="reason-chip--prohibited"/></c:if>
                                <c:if test="${entry.key == 'SPAM_DUPLICATE'}"><c:set var="reasonModifier" value="reason-chip--spam"/></c:if>
                                <c:if test="${entry.key == 'OTHER'}"><c:set var="reasonModifier" value="reason-chip--other"/></c:if>
                                <span class="reason-chip ${reasonModifier}">
                                    <span class="reason-chip__dot" aria-hidden="true"></span>
                                    <c:out value="${reasonLbl}"/>
                                    <span class="reason-chip__num"><c:out value="${entry.value}"/></span>
                                </span>
                            </c:forEach>
                        </div>
                    </div>
                </c:if>

                <%-- ========= Bulk action panel (only when pending > 0) ========= --%>
                <div class="admin-report-section">
                    <h2 class="admin-report-section__title">
                        <i class="bi bi-stack" aria-hidden="true"></i>
                        <c:out value="${lblBulkTitle}"/>
                    </h2>
                    <c:choose>
                        <c:when test="${summary.pendingCount > 0}">
                            <p class="text-muted small mb-3"><c:out value="${lblBulkSubtitle}"/></p>
                            <c:url var="bulkUrl" value="/admin/reports/by-product/${product.id}/bulk-resolve"/>
                            <form:form modelAttribute="bulkResolveReportsForm" action="${bulkUrl}" method="post" novalidate="novalidate">
                                <div class="publish-field mb-3">
                                    <label for="bulkResolutionField" class="publish-field__label">
                                        <c:out value="${lblBulkResolutionLabel}"/>
                                    </label>
                                    <form:select path="resolution" id="bulkResolutionField" cssClass="publish-field__control form-select">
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
                                    <label for="bulkReasonField" class="publish-field__label">
                                        <c:out value="${lblBulkReasonLabel}"/>
                                    </label>
                                    <form:textarea path="reason" id="bulkReasonField" cssClass="publish-field__control"
                                                   rows="3" maxlength="500"/>
                                    <form:errors path="reason" cssClass="publish-field__error" element="p"/>
                                </div>
                                <div class="form-check mb-3">
                                    <form:checkbox path="confirmed" id="bulkConfirmedField" cssClass="form-check-input"/>
                                    <label for="bulkConfirmedField" class="form-check-label">
                                        <c:out value="${lblBulkConfirmation}"/>
                                    </label>
                                    <form:errors path="confirmed" cssClass="publish-field__error" element="p"/>
                                </div>
                                <div class="d-flex justify-content-end">
                                    <paw:button text="${lblBulkSubmit}" variant="primary" size="md" type="submit"/>
                                </div>
                            </form:form>
                        </c:when>
                        <c:otherwise>
                            <div class="admin-callout admin-callout--success">
                                <span class="admin-callout__icon" aria-hidden="true">
                                    <i class="bi bi-check-circle"></i>
                                </span>
                                <div class="admin-callout__body">
                                    <p class="admin-callout__text mb-0">
                                        <c:out value="${lblAllResolved}"/>
                                    </p>
                                </div>
                            </div>
                        </c:otherwise>
                    </c:choose>
                </div>

                <%-- ========= Report list (with drill to individual detail) ========= --%>
                <div class="admin-report-section">
                    <h2 class="admin-report-section__title">
                        <i class="bi bi-list-ul" aria-hidden="true"></i>
                        <c:out value="${lblListTitle}"/>
                    </h2>
                    <c:choose>
                        <c:when test="${empty reportsPage.content}">
                            <p class="admin-report-section__body admin-report-section__body--muted mb-0">
                                <c:out value="${lblListEmpty}"/>
                            </p>
                        </c:when>
                        <c:otherwise>
                            <div class="d-flex flex-column gap-2">
                                <c:forEach var="r" items="${reportsPage.content}">
                                    <spring:message code="report.status.${r.status}" var="rStatusLbl"/>
                                    <spring:message code="report.reason.${r.reason}" var="rReasonLbl"/>
                                    <c:set var="rStatusClass" value="admin-report-badge--rejected"/>
                                    <c:if test="${r.status == 'PENDING'}"><c:set var="rStatusClass" value="admin-report-badge--pending"/></c:if>
                                    <c:if test="${r.status == 'RESOLVED'}"><c:set var="rStatusClass" value="admin-report-badge--resolved"/></c:if>
                                    <c:url var="rDetailUrl" value="/admin/reports/${r.id}"/>
                                    <article class="report-row">
                                        <div class="report-row__main">
                                            <div class="report-row__badges">
                                                <span class="admin-report-badge ${rStatusClass}">
                                                    <c:out value="${rStatusLbl}"/>
                                                </span>
                                                <span class="admin-report-badge"><c:out value="${rReasonLbl}"/></span>
                                            </div>
                                            <p class="report-row__meta">
                                                #<c:out value="${r.id}"/> · <c:out value="${r.reporter.email}"/>
                                            </p>
                                            <c:if test="${not empty r.comments}">
                                                <p class="report-row__comment">
                                                    <c:out value="${r.comments}"/>
                                                </p>
                                            </c:if>
                                        </div>
                                        <div class="report-row__cta">
                                            <paw:button text="${lblViewDetail}" variant="secondary" size="sm" href="${rDetailUrl}"/>
                                        </div>
                                    </article>
                                </c:forEach>
                            </div>

                            <c:url var="paginationBaseUrl" value="/admin/reports/by-product/${product.id}"/>
                            <paw:pagination
                                    currentPage="${reportsPage.pageNumber}"
                                    totalPages="${reportsPage.totalPages}"
                                    baseUrl="${paginationBaseUrl}?"/>
                        </c:otherwise>
                    </c:choose>
                </div>
            </div>

            <%-- ========= RIGHT: reported product (aside) ========= --%>
            <aside class="col-12 col-lg-4">
                <div class="product-reports-aside">
                    <paw:product-card publication="${product}"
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
