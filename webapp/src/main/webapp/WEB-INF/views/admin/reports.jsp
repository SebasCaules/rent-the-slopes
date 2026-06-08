<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c"      uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="pawfn" uri="http://itba.edu.ar/paw/functions" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>
<%@ taglib prefix="paw"    tagdir="/WEB-INF/tags" %>

<spring:message code="admin.reports.title"                var="pageTitle"/>
<spring:message code="admin.reports.subtitle"             var="pageSubtitle"/>
<spring:message code="admin.reports.filters.panel.title"    var="filtersPanelTitle"/>
<spring:message code="admin.reports.filters.panel.subtitle" var="filtersPanelSubtitle"/>
<spring:message code="admin.reports.list.title"             var="listPanelTitle"/>
<spring:message code="admin.reports.list.subtitle"          var="listPanelSubtitle"/>
<spring:message code="admin.panel.count.aria"               var="panelCountAria"/>
<spring:message code="admin.reports.empty.title"          var="emptyNoFiltersTitle"/>
<spring:message code="admin.reports.empty.description"    var="emptyNoFiltersDescription"/>
<spring:message code="admin.reports.empty.filtered.title" var="emptyFilteredTitle"/>
<spring:message code="admin.reports.empty.filtered.description" var="emptyFilteredDescription"/>
<spring:message code="admin.reports.empty.filtered.cta"   var="emptyFilteredCta"/>
<spring:message code="admin.reports.column.id"            var="colId"/>
<spring:message code="admin.reports.column.product"       var="colProduct"/>
<spring:message code="admin.reports.column.reporter"      var="colReporter"/>
<spring:message code="admin.reports.column.reason"        var="colReason"/>
<spring:message code="admin.reports.column.status"        var="colStatus"/>
<spring:message code="admin.reports.column.created"       var="colCreated"/>
<spring:message code="admin.reports.column.actions"       var="colActions"/>
<spring:message code="admin.reports.action.view"          var="actionView"/>
<spring:message code="admin.reports.filter.status"        var="filterStatusLabel"/>
<spring:message code="admin.reports.filter.reason"        var="filterReasonLabel"/>
<spring:message code="admin.reports.filter.fromDate"      var="filterFromLabel"/>
<spring:message code="admin.reports.filter.toDate"        var="filterToLabel"/>
<spring:message code="admin.reports.filter.dateRange"     var="filterDateRangeLabel"/>
<spring:message code="admin.reports.filter.dateRange.placeholder" var="filterDateRangePlaceholder"/>
<spring:message code="admin.reports.filter.all"           var="filterAllLabel"/>
<spring:message code="admin.reports.filter.apply"         var="filterApplyLabel"/>
<spring:message code="admin.reports.filter.clear"         var="filterClearLabel"/>
<spring:message code="admin.reports.tab.dashboard"        var="reportsTabDashboard"/>
<spring:message code="admin.reports.tab.repeated"         var="reportsTabRepeated"/>
<spring:message code="admin.reports.subTabs.aria"         var="reportsSubTabsAria"/>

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

<section class="section-secondary">
    <div class="container">

        <paw:page-header
                title="${pageTitle}"
                subtitle="${pageSubtitle}"
                cssClass="admin-header"/>

        <paw:admin-tabs active="reports"/>

        <c:url var="reportsTabUrl" value="/admin/reports"/>
        <c:url var="repeatedUrl"   value="/admin/reports/repeated"/>
        <nav class="admin-tabs admin-tabs--inner mb-3" aria-label="${reportsSubTabsAria}">
            <a class="admin-tabs__link admin-tabs__link--active" href="${reportsTabUrl}">
                <i class="bi bi-list-ul" aria-hidden="true"></i><span><c:out value="${reportsTabDashboard}"/></span>
            </a>
            <a class="admin-tabs__link" href="${repeatedUrl}">
                <i class="bi bi-bar-chart" aria-hidden="true"></i><span><c:out value="${reportsTabRepeated}"/></span>
            </a>
        </nav>

        <c:url var="filterAction" value="/admin/reports"/>

        <%-- Active-filter chip summary. An exact-date filter (fromDate == toDate) is one
             logical filter, so it counts and renders as a single chip — not two. --%>
        <c:set var="isExactDate" value="${filterFromDate != null and filterToDate != null and filterFromDate eq filterToDate}"/>
        <c:set var="activeFilterCount" value="0"/>
        <c:if test="${not empty filterStatus}"><c:set var="activeFilterCount" value="${activeFilterCount + 1}"/></c:if>
        <c:if test="${not empty filterReason}"><c:set var="activeFilterCount" value="${activeFilterCount + 1}"/></c:if>
        <c:choose>
            <c:when test="${isExactDate}"><c:set var="activeFilterCount" value="${activeFilterCount + 1}"/></c:when>
            <c:otherwise>
                <c:if test="${filterFromDate != null}"><c:set var="activeFilterCount" value="${activeFilterCount + 1}"/></c:if>
                <c:if test="${filterToDate != null}"><c:set var="activeFilterCount" value="${activeFilterCount + 1}"/></c:if>
            </c:otherwise>
        </c:choose>

        <section class="admin-panel" aria-labelledby="adminReportsFiltersTitle">
            <header class="admin-panel__header">
                <div class="admin-panel__heading">
                    <span class="admin-panel__icon" aria-hidden="true">
                        <i class="bi bi-funnel"></i>
                    </span>
                    <div class="admin-panel__title-wrap">
                        <h2 id="adminReportsFiltersTitle" class="admin-panel__title">
                            <c:out value="${filtersPanelTitle}"/>
                        </h2>
                        <p class="admin-panel__subtitle"><c:out value="${filtersPanelSubtitle}"/></p>
                    </div>
                </div>
                <c:if test="${activeFilterCount > 0}">
                    <span class="admin-panel__count admin-panel__count--accent" aria-label="${panelCountAria}">
                        <c:out value="${activeFilterCount}"/>
                    </span>
                </c:if>
            </header>
            <div class="admin-panel__body admin-panel__body--padded">
        <form action="${filterAction}" method="get" class="admin-filters">
            <input type="hidden" name="page" value="1"/>
            <div class="row g-3 align-items-end">
                <div class="col-md-3">
                    <label for="filterStatus" class="form-label small fw-semibold">
                        <c:out value="${filterStatusLabel}"/>
                    </label>
                    <select id="filterStatus" name="status" class="form-select form-select-sm">
                        <option value=""><c:out value="${filterAllLabel}"/></option>
                        <c:forEach var="s" items="${statusOptions}">
                            <spring:message code="report.status.${s}" var="sLabel"/>
                            <option value="<c:out value='${s}'/>"
                                <c:if test="${filterStatus == s.toString()}">selected</c:if>>
                                <c:out value="${sLabel}"/>
                            </option>
                        </c:forEach>
                    </select>
                </div>
                <div class="col-md-3">
                    <label for="filterReason" class="form-label small fw-semibold">
                        <c:out value="${filterReasonLabel}"/>
                    </label>
                    <select id="filterReason" name="reason" class="form-select form-select-sm">
                        <option value=""><c:out value="${filterAllLabel}"/></option>
                        <c:forEach var="r" items="${reasonOptions}">
                            <spring:message code="report.reason.${r}" var="rLabel"/>
                            <option value="<c:out value='${r}'/>"
                                <c:if test="${filterReason == r.toString()}">selected</c:if>>
                                <c:out value="${rLabel}"/>
                            </option>
                        </c:forEach>
                    </select>
                </div>
                <div class="col-md-4 admin-filters__date-range">
                    <paw:calendar
                            id="filterReportsDateRange"
                            label="${filterDateRangeLabel}"
                            labelClass="small fw-semibold"
                            placeholder="${filterDateRangePlaceholder}"
                            startName="fromDate"
                            endName="toDate"
                            startValue="${filterFromDate != null ? filterFromDate : ''}"
                            endValue="${filterToDate != null ? filterToDate : ''}"
                            allowPast="${true}"
                            allowFuture="${false}"
                            allowSameDay="${true}"
                            filterModes="${true}"/>
                    <spring:bind path="reportFilterDateRangeForm.fromDate">
                        <c:if test="${status.error}">
                            <p class="formError"><c:out value="${status.errorMessage}"/></p>
                        </c:if>
                    </spring:bind>
                    <spring:bind path="reportFilterDateRangeForm.toDate">
                        <c:if test="${status.error}">
                            <p class="formError"><c:out value="${status.errorMessage}"/></p>
                        </c:if>
                    </spring:bind>
                </div>
                <div class="col-md-2">
                    <span class="form-label small fw-semibold admin-filters__label-spacer" aria-hidden="true">&nbsp;</span>
                    <div class="admin-filters__actions">
                        <paw:button text="${filterApplyLabel}" variant="primary" size="sm" type="submit" iconClass="bi-funnel-fill"/>
                        <paw:button text="${filterClearLabel}" variant="secondary" size="sm" href="${filterAction}"/>
                    </div>
                </div>
            </div>

            <c:if test="${activeFilterCount > 0}">
                <div class="admin-filter-summary">
                    <span class="admin-filter-summary__label">
                        <c:choose>
                            <c:when test="${activeFilterCount == 1}">
                                <spring:message code="admin.reports.filters.activeOne"/>
                            </c:when>
                            <c:otherwise>
                                <spring:message code="admin.reports.filters.activeMany" arguments="${activeFilterCount}"/>
                            </c:otherwise>
                        </c:choose>
                    </span>
                    <c:if test="${not empty filterStatus}">
                        <spring:message code="report.status.${filterStatus}" var="chipStatusVal"/>
                        <spring:message code="admin.reports.filters.chip.status" arguments="${chipStatusVal}" var="chipStatus"/>
                        <spring:message code="admin.reports.filters.chip.remove" arguments="${chipStatus}" var="chipStatusRemove"/>
                        <c:url var="removeStatusUrl" value="/admin/reports">
                            <c:if test="${not empty filterReason}"><c:param name="reason" value="${filterReason}"/></c:if>
                            <c:if test="${filterFromDate != null}"><c:param name="fromDate" value="${filterFromDate}"/></c:if>
                            <c:if test="${filterToDate != null}"><c:param name="toDate" value="${filterToDate}"/></c:if>
                        </c:url>
                        <span class="admin-filter-chip">
                            <i class="bi bi-shield-check" aria-hidden="true"></i><c:out value="${chipStatus}"/>
                            <a class="admin-filter-chip__remove" href="${removeStatusUrl}" aria-label="${chipStatusRemove}" title="${chipStatusRemove}"><i class="bi bi-x" aria-hidden="true"></i></a>
                        </span>
                    </c:if>
                    <c:if test="${not empty filterReason}">
                        <spring:message code="report.reason.${filterReason}" var="chipReasonVal"/>
                        <spring:message code="admin.reports.filters.chip.reason" arguments="${chipReasonVal}" var="chipReason"/>
                        <spring:message code="admin.reports.filters.chip.remove" arguments="${chipReason}" var="chipReasonRemove"/>
                        <c:url var="removeReasonUrl" value="/admin/reports">
                            <c:if test="${not empty filterStatus}"><c:param name="status" value="${filterStatus}"/></c:if>
                            <c:if test="${filterFromDate != null}"><c:param name="fromDate" value="${filterFromDate}"/></c:if>
                            <c:if test="${filterToDate != null}"><c:param name="toDate" value="${filterToDate}"/></c:if>
                        </c:url>
                        <span class="admin-filter-chip">
                            <i class="bi bi-flag" aria-hidden="true"></i><c:out value="${chipReason}"/>
                            <a class="admin-filter-chip__remove" href="${removeReasonUrl}" aria-label="${chipReasonRemove}" title="${chipReasonRemove}"><i class="bi bi-x" aria-hidden="true"></i></a>
                        </span>
                    </c:if>
                    <c:choose>
                        <c:when test="${isExactDate}">
                            <spring:message code="admin.reports.filters.chip.exactDate" arguments="${filterFromDate}" var="chipExact"/>
                            <spring:message code="admin.reports.filters.chip.remove" arguments="${chipExact}" var="chipExactRemove"/>
                            <c:url var="removeExactUrl" value="/admin/reports">
                                <c:if test="${not empty filterStatus}"><c:param name="status" value="${filterStatus}"/></c:if>
                                <c:if test="${not empty filterReason}"><c:param name="reason" value="${filterReason}"/></c:if>
                            </c:url>
                            <span class="admin-filter-chip">
                                <i class="bi bi-calendar-event" aria-hidden="true"></i><c:out value="${chipExact}"/>
                                <a class="admin-filter-chip__remove" href="${removeExactUrl}" aria-label="${chipExactRemove}" title="${chipExactRemove}"><i class="bi bi-x" aria-hidden="true"></i></a>
                            </span>
                        </c:when>
                        <c:otherwise>
                            <c:if test="${filterFromDate != null}">
                                <spring:message code="admin.reports.filters.chip.fromDate" arguments="${filterFromDate}" var="chipFrom"/>
                                <spring:message code="admin.reports.filters.chip.remove" arguments="${chipFrom}" var="chipFromRemove"/>
                                <c:url var="removeFromUrl" value="/admin/reports">
                                    <c:if test="${not empty filterStatus}"><c:param name="status" value="${filterStatus}"/></c:if>
                                    <c:if test="${not empty filterReason}"><c:param name="reason" value="${filterReason}"/></c:if>
                                    <c:if test="${filterToDate != null}"><c:param name="toDate" value="${filterToDate}"/></c:if>
                                </c:url>
                                <span class="admin-filter-chip">
                                    <i class="bi bi-arrow-right-circle" aria-hidden="true"></i><c:out value="${chipFrom}"/>
                                    <a class="admin-filter-chip__remove" href="${removeFromUrl}" aria-label="${chipFromRemove}" title="${chipFromRemove}"><i class="bi bi-x" aria-hidden="true"></i></a>
                                </span>
                            </c:if>
                            <c:if test="${filterToDate != null}">
                                <spring:message code="admin.reports.filters.chip.toDate" arguments="${filterToDate}" var="chipTo"/>
                                <spring:message code="admin.reports.filters.chip.remove" arguments="${chipTo}" var="chipToRemove"/>
                                <c:url var="removeToUrl" value="/admin/reports">
                                    <c:if test="${not empty filterStatus}"><c:param name="status" value="${filterStatus}"/></c:if>
                                    <c:if test="${not empty filterReason}"><c:param name="reason" value="${filterReason}"/></c:if>
                                    <c:if test="${filterFromDate != null}"><c:param name="fromDate" value="${filterFromDate}"/></c:if>
                                </c:url>
                                <span class="admin-filter-chip">
                                    <i class="bi bi-arrow-left-circle" aria-hidden="true"></i><c:out value="${chipTo}"/>
                                    <a class="admin-filter-chip__remove" href="${removeToUrl}" aria-label="${chipToRemove}" title="${chipToRemove}"><i class="bi bi-x" aria-hidden="true"></i></a>
                                </span>
                            </c:if>
                        </c:otherwise>
                    </c:choose>
                </div>
            </c:if>
        </form>
            </div>
        </section>

        <section class="admin-panel" aria-labelledby="adminReportsListTitle">
            <header class="admin-panel__header">
                <div class="admin-panel__heading">
                    <span class="admin-panel__icon" aria-hidden="true">
                        <i class="bi bi-flag"></i>
                    </span>
                    <div class="admin-panel__title-wrap">
                        <h2 id="adminReportsListTitle" class="admin-panel__title">
                            <c:out value="${listPanelTitle}"/>
                        </h2>
                        <p class="admin-panel__subtitle"><c:out value="${listPanelSubtitle}"/></p>
                    </div>
                </div>
                <span class="admin-panel__count" aria-label="${panelCountAria}">
                    <c:out value="${reportsPage.totalCount}"/>
                </span>
            </header>
            <div class="admin-panel__body">
        <c:choose>
            <c:when test="${empty reportsPage.content}">
                <c:set var="hasReportFilters" value="${activeFilterCount > 0}"/>
                <c:choose>
                    <c:when test="${hasReportFilters}">
                        <paw:empty-state icon="bi-funnel"
                                         title="${emptyFilteredTitle}"
                                         description="${emptyFilteredDescription}"
                                         ctaText="${emptyFilteredCta}"
                                         ctaHref="${filterAction}"
                                         compact="true"/>
                    </c:when>
                    <c:otherwise>
                        <paw:empty-state icon="bi-shield-check"
                                         title="${emptyNoFiltersTitle}"
                                         description="${emptyNoFiltersDescription}"
                                         compact="true"/>
                    </c:otherwise>
                </c:choose>
            </c:when>
            <c:otherwise>
                <div class="admin-table-wrap">
                    <table class="admin-table">
                        <thead>
                        <tr>
                            <th class="admin-table__cell-id"><c:out value="${colId}"/></th>
                            <th><c:out value="${colProduct}"/></th>
                            <th><c:out value="${colReporter}"/></th>
                            <th><c:out value="${colReason}"/></th>
                            <th><c:out value="${colStatus}"/></th>
                            <th><c:out value="${colCreated}"/></th>
                            <th class="admin-table__cell-actions"><c:out value="${colActions}"/></th>
                        </tr>
                        </thead>
                        <tbody>
                        <c:forEach var="r" items="${reportsPage.content}">
                            <c:url var="detailUrl" value="/admin/reports/${r.id}"/>
                            <c:url var="productDetailUrl" value="/products/${r.product.id}"/>
                            <spring:message code="report.status.${r.status}" var="statusLabel"/>
                            <spring:message code="report.reason.${r.reason}" var="reasonLabel"/>
                            <c:set var="statusClass" value="admin-report-badge--rejected"/>
                            <c:if test="${r.status == 'PENDING'}"><c:set var="statusClass" value="admin-report-badge--pending"/></c:if>
                            <c:if test="${r.status == 'RESOLVED'}"><c:set var="statusClass" value="admin-report-badge--resolved"/></c:if>
                            <c:set var="createdDisplay" value="${pawfn:fmtDateTime(r.createdAt)}"/>
                            <c:set var="rowCoverImageId" value="${coverImageByProductId[r.product.id]}"/>
                            <c:set var="rowReporterAvatarId" value="${profilePictureByUserId[r.reporter.id]}"/>
                            <tr>
                                <td class="admin-table__cell-id">#<c:out value="${r.id}"/></td>
                                <td>
                                    <div class="admin-table__cell-product">
                                        <c:choose>
                                            <c:when test="${not empty rowCoverImageId}">
                                                <c:url var="rowCoverUrl" value="/images/${rowCoverImageId}"/>
                                                <img class="admin-table__cell-thumb"
                                                     src="${rowCoverUrl}"
                                                     alt="<c:out value='${r.product.title}'/>"/>
                                            </c:when>
                                            <c:otherwise>
                                                <c:url var="rowPlaceholderUrl" value="/assets/images/product-placeholder.jpg"/>
                                                <img class="admin-table__cell-thumb admin-table__cell-thumb--placeholder"
                                                     src="${rowPlaceholderUrl}"
                                                     alt=""/>
                                            </c:otherwise>
                                        </c:choose>
                                        <a href="${productDetailUrl}" class="admin-table__cell-product-link">
                                            <c:out value="${r.product.title}"/>
                                        </a>
                                    </div>
                                </td>
                                <td class="admin-table__cell-reporter">
                                    <div class="admin-table__cell-reporter-row">
                                        <c:choose>
                                            <c:when test="${not empty rowReporterAvatarId}">
                                                <c:url var="rowReporterAvatarUrl" value="/images/${rowReporterAvatarId}"/>
                                                <img class="admin-table__cell-avatar"
                                                     src="${rowReporterAvatarUrl}"
                                                     alt=""/>
                                            </c:when>
                                            <c:otherwise>
                                                <span class="admin-table__cell-avatar admin-table__cell-avatar--placeholder"
                                                      aria-hidden="true">
                                                    <i class="bi bi-person-fill"></i>
                                                </span>
                                            </c:otherwise>
                                        </c:choose>
                                        <span><c:out value="${r.reporter.email}"/></span>
                                    </div>
                                </td>
                                <td class="admin-table__cell-reason"><c:out value="${reasonLabel}"/></td>
                                <td>
                                    <span class="admin-report-badge ${statusClass}">
                                        <c:out value="${statusLabel}"/>
                                    </span>
                                </td>
                                <td class="admin-table__cell-when"><c:out value="${createdDisplay}"/></td>
                                <td class="admin-table__cell-actions">
                                    <c:set var="viewVariant" value="outline"/>
                                    <c:if test="${r.status == 'PENDING'}"><c:set var="viewVariant" value="primary"/></c:if>
                                    <paw:button text="${actionView}" variant="${viewVariant}" size="sm" href="${detailUrl}" iconClass="bi-eye-fill"/>
                                </td>
                            </tr>
                        </c:forEach>
                        </tbody>
                    </table>
                </div>

            </c:otherwise>
        </c:choose>
            </div>
        </section>

        <c:if test="${not empty reportsPage.content and reportsPage.totalPages gt 1}">
            <c:url var="paginationBase" value="/admin/reports">
                <c:if test="${not empty filterStatus}"><c:param name="status" value="${filterStatus}"/></c:if>
                <c:if test="${not empty filterReason}"><c:param name="reason" value="${filterReason}"/></c:if>
                <c:if test="${filterFromDate != null}"><c:param name="fromDate" value="${filterFromDate}"/></c:if>
                <c:if test="${filterToDate != null}"><c:param name="toDate" value="${filterToDate}"/></c:if>
            </c:url>
            <paw:pagination currentPage="${reportsPage.pageNumber}"
                            totalPages="${reportsPage.totalPages}"
                            baseUrl="${paginationBase}"/>
        </c:if>

    </div>
</section>

<paw:footer></paw:footer>
</body>
</html>
