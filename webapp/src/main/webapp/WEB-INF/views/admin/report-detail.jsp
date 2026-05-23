<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c"      uri="http://java.sun.com/jsp/jstl/core" %>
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
<spring:message code="admin.report.detail.history.empty.title"       var="historyEmptyTitle"/>
<spring:message code="admin.report.detail.history.empty.description" var="historyEmptyDescription"/>
<spring:message code="admin.report.detail.history.group.report"  var="historyGroupReport"/>
<spring:message code="admin.report.detail.history.group.product" var="historyGroupProduct"/>
<spring:message code="admin.report.detail.history.group.user"    var="historyGroupUser"/>
<spring:message code="admin.report.detail.action.resolution.label" var="actionResolutionLabel"/>
<spring:message code="admin.report.detail.action.reason.label"     var="actionReasonLabel"/>
<spring:message code="admin.report.detail.action.reason.placeholder" var="actionReasonPlaceholder"/>
<spring:message code="admin.report.detail.action.submit"    var="actionSubmit"/>
<spring:message code="admin.report.detail.action.cancel"    var="actionCancel"/>
<spring:message code="admin.report.detail.back"             var="backLabel"/>
<spring:message code="admin.tab.users"                      var="tabUsersLabel"/>
<spring:message code="admin.tab.products"                   var="tabProductsLabel"/>
<spring:message code="admin.tab.reports"                    var="tabReportsLabel"/>
<spring:message code="admin.tab.actions"                    var="tabActionsLabel"/>
<spring:message code="admin.tab.locations"                  var="tabLocationsLabel"/>
<spring:message code="admin.tabs.notification.reports"       var="adminTabDotAriaReports"/>
<spring:message code="admin.tabs.notification.locations"     var="adminTabDotAriaLocations"/>

<!DOCTYPE html>
<html>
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

<section class="section-secondary">
    <div class="container">

        <header class="admin-header">
            <paw:h1 cssClass="publish-hero__title mb-2" text="${pageTitle}"/>
        </header>

        <c:url var="usersTabUrl"     value="/admin/users"/>
        <c:url var="productsTabUrl"  value="/admin/products"/>
        <c:url var="reportsTabUrl"   value="/admin/reports"/>
        <c:url var="actionsTabUrl"   value="/admin/actions"/>
        <c:url var="locationsTabUrl" value="/admin/locations"/>
        <nav class="admin-tabs" aria-label="Admin sections">
            <a class="admin-tabs__link" href="${usersTabUrl}">
                <i class="bi bi-people" aria-hidden="true"></i><span><c:out value="${tabUsersLabel}"/></span>
            </a>
            <a class="admin-tabs__link" href="${productsTabUrl}">
                <i class="bi bi-box-seam" aria-hidden="true"></i><span><c:out value="${tabProductsLabel}"/></span>
            </a>
            <a class="admin-tabs__link admin-tabs__link--active" href="${reportsTabUrl}">
                <i class="bi bi-flag" aria-hidden="true"></i><span><c:out value="${tabReportsLabel}"/></span>
                <paw:notification-dot show="${navbarCounters.adminReportsPending}"
                                      ariaLabel="${adminTabDotAriaReports}"
                                      variant="tab" />
            </a>
            <a class="admin-tabs__link" href="${actionsTabUrl}">
                <i class="bi bi-clock-history" aria-hidden="true"></i><span><c:out value="${tabActionsLabel}"/></span>
            </a>
            <a class="admin-tabs__link" href="${locationsTabUrl}">
                <i class="bi bi-geo-alt" aria-hidden="true"></i><span><c:out value="${tabLocationsLabel}"/></span>
                <paw:notification-dot show="${navbarCounters.adminLocationsPending}"
                                      ariaLabel="${adminTabDotAriaLocations}"
                                      variant="tab" />
            </a>
        </nav>

        <div class="mb-3">
            <paw:button text="${backLabel}" variant="secondary" size="sm" href="${reportsTabUrl}"/>
        </div>

        <%-- Pre-compute display labels --%>
        <spring:message code="report.status.${report.status}" var="statusLbl"/>
        <spring:message code="report.reason.${report.reason}" var="reasonLbl"/>
        <c:set var="statusBadgeClass" value="admin-report-badge--rejected"/>
        <c:if test="${report.status == 'PENDING'}"><c:set var="statusBadgeClass" value="admin-report-badge--pending"/></c:if>
        <c:if test="${report.status == 'RESOLVED'}"><c:set var="statusBadgeClass" value="admin-report-badge--resolved"/></c:if>

        <c:set var="createdRaw" value="${report.createdAt}"/>
        <c:set var="createdDisplay" value="${fn:replace(fn:substring(createdRaw, 0, 16), 'T', ' ')}"/>
        <c:set var="resolvedDisplay" value=""/>
        <c:if test="${report.resolvedAt != null}">
            <c:set var="resolvedRaw" value="${report.resolvedAt}"/>
            <c:set var="resolvedDisplay" value="${fn:replace(fn:substring(resolvedRaw, 0, 16), 'T', ' ')}"/>
        </c:if>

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
                        <p class="admin-report-section__body mb-0"><c:out value="${reasonLbl}"/></p>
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
                                <p class="admin-report-section__body mb-0"><c:out value="${report.comments}"/></p>
                            </c:otherwise>
                        </c:choose>
                    </div>
                </div>

                <%-- ============ RESOLVE ACTION (only when PENDING) ============ --%>
                <c:if test="${report.status == 'PENDING'}">
                    <div class="admin-report-section">
                        <h2 class="admin-report-section__title">
                            <i class="bi bi-shield-check" aria-hidden="true"></i>
                            <c:out value="${sectionResolve}"/>
                        </h2>
                        <p class="text-muted small mb-3"><c:out value="${sectionResolveSubtitle}"/></p>

                        <c:url var="resolveUrl" value="/admin/reports/${report.id}/resolve"/>
                        <form:form modelAttribute="resolveReportForm" action="${resolveUrl}" method="post">
                            <div class="publish-field mb-3">
                                <label for="resolutionField" class="publish-field__label">
                                    <c:out value="${actionResolutionLabel}"/>
                                </label>
                                <form:select path="resolution" id="resolutionField" cssClass="publish-field__control form-select">
                                    <c:forEach var="opt" items="${resolutionOptions}">
                                        <spring:message code="report.resolution.${opt}" var="optLbl"/>
                                        <form:option value="${opt}" label="${optLbl}"/>
                                    </c:forEach>
                                </form:select>
                                <form:errors path="resolution" cssClass="publish-field__error" element="p"/>
                            </div>
                            <div class="publish-field mb-3">
                                <label for="adminReason" class="publish-field__label">
                                    <c:out value="${actionReasonLabel}"/>
                                </label>
                                <form:textarea path="reason" id="adminReason" cssClass="publish-field__control"
                                               rows="3" maxlength="500" placeholder="${actionReasonPlaceholder}"/>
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
                                        <c:set var="actCreatedDisplay" value="${fn:replace(fn:substring(a.createdAt, 0, 16), 'T', ' ')}"/>
                                        <c:set var="itemClass" value=""/>
                                        <c:if test="${a.actionType == 'REPORT_RESOLVED'}"><c:set var="itemClass" value="admin-timeline__item--resolved"/></c:if>
                                        <c:if test="${a.actionType == 'REPORT_REJECTED'}"><c:set var="itemClass" value="admin-timeline__item--rejected"/></c:if>
                                        <li class="admin-timeline__item ${itemClass}">
                                            <span class="admin-timeline__dot" aria-hidden="true"></span>
                                            <span class="admin-timeline__action"><c:out value="${actLbl}"/></span>
                                            <span class="admin-timeline__meta">
                                                <c:out value="${a.adminUser.email}"/> · <c:out value="${actCreatedDisplay}"/>
                                            </span>
                                        </li>
                                    </c:forEach>
                                </ul>
                            </c:if>

                            <c:if test="${not empty productActions}">
                                <p class="admin-timeline__group"><c:out value="${historyGroupProduct}"/></p>
                                <ul class="admin-timeline">
                                    <c:forEach var="a" items="${productActions}">
                                        <spring:message code="admin.action.type.${a.actionType}" var="actLbl"/>
                                        <c:set var="actCreatedDisplay" value="${fn:replace(fn:substring(a.createdAt, 0, 16), 'T', ' ')}"/>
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
                                        </li>
                                    </c:forEach>
                                </ul>
                            </c:if>

                            <c:if test="${not empty userActions}">
                                <p class="admin-timeline__group"><c:out value="${historyGroupUser}"/></p>
                                <ul class="admin-timeline">
                                    <c:forEach var="a" items="${userActions}">
                                        <spring:message code="admin.action.type.${a.actionType}" var="actLbl"/>
                                        <c:set var="actCreatedDisplay" value="${fn:replace(fn:substring(a.createdAt, 0, 16), 'T', ' ')}"/>
                                        <c:set var="itemClass" value=""/>
                                        <c:if test="${a.actionType == 'USER_DEACTIVATED'}"><c:set var="itemClass" value="admin-timeline__item--danger"/></c:if>
                                        <c:if test="${a.actionType == 'USER_REACTIVATED'}"><c:set var="itemClass" value="admin-timeline__item--resolved"/></c:if>
                                        <li class="admin-timeline__item ${itemClass}">
                                            <span class="admin-timeline__dot" aria-hidden="true"></span>
                                            <span class="admin-timeline__action"><c:out value="${actLbl}"/></span>
                                            <span class="admin-timeline__meta">
                                                <c:out value="${a.adminUser.email}"/> · <c:out value="${actCreatedDisplay}"/>
                                            </span>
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

<paw:footer></paw:footer>
</body>
</html>
