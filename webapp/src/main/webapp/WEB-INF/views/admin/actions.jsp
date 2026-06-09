<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c"      uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="pawfn" uri="http://itba.edu.ar/paw/functions" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>
<%@ taglib prefix="paw"    tagdir="/WEB-INF/tags" %>

<spring:message code="admin.actions.title"        var="pageTitle"/>
<spring:message code="admin.actions.subtitle"     var="pageSubtitle"/>
<spring:message code="admin.actions.filters.panel.title"    var="filtersPanelTitle"/>
<spring:message code="admin.actions.filters.panel.subtitle" var="filtersPanelSubtitle"/>
<spring:message code="admin.actions.empty.title"             var="emptyNoFiltersTitle"/>
<spring:message code="admin.actions.empty.description"       var="emptyNoFiltersDescription"/>
<spring:message code="admin.actions.empty.filtered.title"       var="emptyFilteredTitle"/>
<spring:message code="admin.actions.empty.filtered.description" var="emptyFilteredDescription"/>
<spring:message code="admin.actions.empty.filtered.cta"         var="emptyFilteredCta"/>
<spring:message code="admin.actions.list.title"        var="listPanelTitle"/>
<spring:message code="admin.actions.list.subtitle"     var="listPanelSubtitle"/>
<spring:message code="admin.panel.count.aria"          var="panelCountAria"/>
<spring:message code="admin.actions.column.date"  var="colDate"/>
<spring:message code="admin.actions.column.admin" var="colAdmin"/>
<spring:message code="admin.actions.column.action" var="colAction"/>
<spring:message code="admin.actions.column.target" var="colTarget"/>
<spring:message code="admin.actions.column.reason" var="colReason"/>
<spring:message code="admin.actions.filter.actionType"             var="filterActionTypeLabel"/>
<spring:message code="admin.actions.filter.targetType"             var="filterTargetTypeLabel"/>
<spring:message code="admin.actions.filter.actorQuery"             var="filterActorQueryLabel"/>
<spring:message code="admin.actions.filter.actorQuery.placeholder" var="filterActorQueryPlaceholder"/>
<spring:message code="admin.actions.filter.dateRange"              var="filterDateRangeLabel"/>
<spring:message code="admin.actions.filter.dateRange.placeholder"  var="filterDateRangePlaceholder"/>
<spring:message code="admin.actions.filter.all"                    var="filterAllLabel"/>
<spring:message code="admin.actions.filter.apply"                  var="filterApplyLabel"/>
<spring:message code="admin.actions.filter.clear"                  var="filterClearLabel"/>
<spring:message code="admin.actions.filters.pending"               var="filterPendingLabel"/>
<spring:message code="common.showMore" var="showMoreLabel"/>
<spring:message code="common.showLess" var="showLessLabel"/>

<!DOCTYPE html>
<html lang="${pageContext.response.locale}">
<head>
    <%@ include file="/WEB-INF/views/layout/head.jsp" %>
    <c:url var="adminCssUrl"       value="/css/admin.css"/>
    <c:url var="adminFiltersJsUrl" value="/assets/js/admin-filters.js"/>
    <link rel="stylesheet" href="${adminCssUrl}"/>
    <script src="${adminFiltersJsUrl}"></script>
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

        <paw:admin-tabs active="actions"/>

        <c:url var="filterAction" value="/admin/actions"/>

        <%-- Active-filter count --%>
        <c:set var="hasDateFilter" value="${filterFromDate != null or filterToDate != null}"/>
        <c:set var="isExactDate"   value="${filterFromDate != null and filterToDate != null and filterFromDate eq filterToDate}"/>
        <c:set var="activeFilterCount" value="0"/>
        <c:if test="${not empty filterActionType}"> <c:set var="activeFilterCount" value="${activeFilterCount + 1}"/></c:if>
        <c:if test="${not empty filterTargetType}"> <c:set var="activeFilterCount" value="${activeFilterCount + 1}"/></c:if>
        <c:if test="${not empty filterActorQuery}"> <c:set var="activeFilterCount" value="${activeFilterCount + 1}"/></c:if>
        <c:if test="${hasDateFilter}">              <c:set var="activeFilterCount" value="${activeFilterCount + 1}"/></c:if>

        <section class="admin-panel" aria-labelledby="adminActionsFiltersTitle">
            <header class="admin-panel__header">
                <div class="admin-panel__heading">
                    <span class="admin-panel__icon" aria-hidden="true">
                        <i class="bi bi-funnel"></i>
                    </span>
                    <div class="admin-panel__title-wrap">
                        <h2 id="adminActionsFiltersTitle" class="admin-panel__title">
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
                    <label for="filterActionType" class="form-label small fw-semibold">
                        <c:out value="${filterActionTypeLabel}"/>
                    </label>
                    <select id="filterActionType" name="actionType" class="form-select form-select-sm">
                        <option value=""><c:out value="${filterAllLabel}"/></option>
                        <c:forEach var="at" items="${actionTypeOptions}">
                            <spring:message code="admin.action.type.${at}" var="atLabel"/>
                            <option value="<c:out value='${at}'/>"
                                <c:if test="${filterActionType == at.toString()}">selected</c:if>>
                                <c:out value="${atLabel}"/>
                            </option>
                        </c:forEach>
                    </select>
                </div>
                <div class="col-md-3">
                    <label for="filterTargetType" class="form-label small fw-semibold">
                        <c:out value="${filterTargetTypeLabel}"/>
                    </label>
                    <select id="filterTargetType" name="targetType" class="form-select form-select-sm">
                        <option value=""><c:out value="${filterAllLabel}"/></option>
                        <c:forEach var="tt" items="${targetTypeOptions}">
                            <spring:message code="admin.action.target-type.${tt}" var="ttLabel"/>
                            <option value="<c:out value='${tt}'/>"
                                <c:if test="${filterTargetType == tt.toString()}">selected</c:if>>
                                <c:out value="${ttLabel}"/>
                            </option>
                        </c:forEach>
                    </select>
                </div>
                <div class="col-md-4 admin-filters__date-range">
                    <paw:calendar
                            id="filterActionsDateRange"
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
                    <spring:bind path="adminActionFilterDateRangeForm.fromDate">
                        <c:if test="${status.error}">
                            <p class="formError"><c:out value="${status.errorMessage}"/></p>
                        </c:if>
                    </spring:bind>
                    <spring:bind path="adminActionFilterDateRangeForm.toDate">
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
            <div class="row g-3 mt-1">
                <div class="col-md-12">
                    <label for="filterActorQuery" class="form-label small fw-semibold">
                        <c:out value="${filterActorQueryLabel}"/>
                    </label>
                    <input type="text" id="filterActorQuery" name="actorQuery"
                           class="form-control form-control-sm"
                           placeholder="<c:out value='${filterActorQueryPlaceholder}'/>"
                           value="<c:out value='${filterActorQuery}'/>"/>
                </div>
            </div>

            <c:if test="${activeFilterCount > 0}">
                <div class="admin-filter-summary">
                    <span class="admin-filter-summary__label">
                        <c:choose>
                            <c:when test="${activeFilterCount == 1}">
                                <spring:message code="admin.actions.filters.activeOne"/>
                            </c:when>
                            <c:otherwise>
                                <spring:message code="admin.actions.filters.activeMany" arguments="${activeFilterCount}"/>
                            </c:otherwise>
                        </c:choose>
                    </span>
                    <c:if test="${not empty filterActionType}">
                        <spring:message code="admin.action.type.${filterActionType}" var="chipActionTypeVal"/>
                        <spring:message code="admin.actions.filters.chip.actionType" arguments="${chipActionTypeVal}" var="chipActionType"/>
                        <spring:message code="admin.actions.filters.chip.remove" arguments="${chipActionType}" var="chipActionTypeRemove"/>
                        <span class="admin-filter-chip" data-filter-chip>
                            <i class="bi bi-shield-check" aria-hidden="true"></i><c:out value="${chipActionType}"/>
                            <button type="button" class="admin-filter-chip__remove" data-clear-filter="actionType"
                                    aria-label="${chipActionTypeRemove}" title="${chipActionTypeRemove}"><i class="bi bi-x" aria-hidden="true"></i></button>
                        </span>
                    </c:if>
                    <c:if test="${not empty filterTargetType}">
                        <spring:message code="admin.action.target-type.${filterTargetType}" var="chipTargetTypeVal"/>
                        <spring:message code="admin.actions.filters.chip.targetType" arguments="${chipTargetTypeVal}" var="chipTargetType"/>
                        <spring:message code="admin.actions.filters.chip.remove" arguments="${chipTargetType}" var="chipTargetTypeRemove"/>
                        <span class="admin-filter-chip" data-filter-chip>
                            <i class="bi bi-crosshair" aria-hidden="true"></i><c:out value="${chipTargetType}"/>
                            <button type="button" class="admin-filter-chip__remove" data-clear-filter="targetType"
                                    aria-label="${chipTargetTypeRemove}" title="${chipTargetTypeRemove}"><i class="bi bi-x" aria-hidden="true"></i></button>
                        </span>
                    </c:if>
                    <c:if test="${hasDateFilter}">
                        <c:choose>
                            <c:when test="${isExactDate}">
                                <spring:message code="admin.actions.filters.chip.exactDate" arguments="${filterFromDate}" var="chipDateLabel"/>
                            </c:when>
                            <c:when test="${filterFromDate != null and filterToDate != null}">
                                <spring:message code="admin.actions.filters.chip.rangeDate" var="chipDateLabel">
                                    <spring:argument value="${filterFromDate}"/>
                                    <spring:argument value="${filterToDate}"/>
                                </spring:message>
                            </c:when>
                            <c:when test="${filterFromDate != null}">
                                <spring:message code="admin.actions.filters.chip.fromDate" arguments="${filterFromDate}" var="chipDateLabel"/>
                            </c:when>
                            <c:otherwise>
                                <spring:message code="admin.actions.filters.chip.toDate" arguments="${filterToDate}" var="chipDateLabel"/>
                            </c:otherwise>
                        </c:choose>
                        <spring:message code="admin.actions.filters.chip.remove" arguments="${chipDateLabel}" var="chipDateRemove"/>
                        <span class="admin-filter-chip" data-filter-chip>
                            <i class="bi bi-calendar-event" aria-hidden="true"></i><c:out value="${chipDateLabel}"/>
                            <button type="button" class="admin-filter-chip__remove" data-clear-filter="date"
                                    aria-label="${chipDateRemove}" title="${chipDateRemove}"><i class="bi bi-x" aria-hidden="true"></i></button>
                        </span>
                    </c:if>
                    <c:if test="${not empty filterActorQuery}">
                        <spring:message code="admin.actions.filters.chip.actorQuery" arguments="${filterActorQuery}" var="chipActorQuery"/>
                        <spring:message code="admin.actions.filters.chip.remove" arguments="${chipActorQuery}" var="chipActorQueryRemove"/>
                        <span class="admin-filter-chip" data-filter-chip>
                            <i class="bi bi-person-badge" aria-hidden="true"></i><c:out value="${chipActorQuery}"/>
                            <button type="button" class="admin-filter-chip__remove" data-clear-filter="actorQuery"
                                    aria-label="${chipActorQueryRemove}" title="${chipActorQueryRemove}"><i class="bi bi-x" aria-hidden="true"></i></button>
                        </span>
                    </c:if>
                </div>
            </c:if>

            <p id="admin-actions-filters-pending" class="admin-filters__pending" hidden>
                <i class="bi bi-arrow-repeat" aria-hidden="true"></i>
                <c:out value="${filterPendingLabel}"/>
            </p>
        </form>
            </div>
        </section>

        <section class="admin-panel" aria-labelledby="adminActionsListTitle">
            <header class="admin-panel__header">
                <div class="admin-panel__heading">
                    <span class="admin-panel__icon" aria-hidden="true">
                        <i class="bi bi-clock-history"></i>
                    </span>
                    <div class="admin-panel__title-wrap">
                        <h2 id="adminActionsListTitle" class="admin-panel__title">
                            <c:out value="${listPanelTitle}"/>
                        </h2>
                        <p class="admin-panel__subtitle"><c:out value="${listPanelSubtitle}"/></p>
                    </div>
                </div>
                <span class="admin-panel__count" aria-label="${panelCountAria}">
                    <c:out value="${actionsPage.totalCount}"/>
                </span>
            </header>
            <div class="admin-panel__body">
        <c:choose>
            <c:when test="${empty actionsPage.content}">
                <c:choose>
                    <c:when test="${activeFilterCount > 0}">
                        <paw:empty-state icon="bi-funnel"
                                         title="${emptyFilteredTitle}"
                                         description="${emptyFilteredDescription}"
                                         ctaText="${emptyFilteredCta}"
                                         ctaHref="${filterAction}"
                                         compact="true"/>
                    </c:when>
                    <c:otherwise>
                        <paw:empty-state icon="bi-clock-history"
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
                            <th><c:out value="${colDate}"/></th>
                            <th><c:out value="${colAdmin}"/></th>
                            <th><c:out value="${colAction}"/></th>
                            <th><c:out value="${colTarget}"/></th>
                            <th><c:out value="${colReason}"/></th>
                        </tr>
                        </thead>
                        <tbody>
                        <c:forEach var="a" items="${actionsPage.content}">
                            <spring:message code="admin.action.type.${a.actionType}" var="actLbl"/>
                            <c:set var="targetKey" value="admin.actions.target.user"/>
                            <c:set var="targetIcon" value="bi-person"/>
                            <c:set var="targetChipClass" value="admin-target-chip--user"/>
                            <c:if test="${a.targetType == 'PRODUCT'}">
                                <c:set var="targetKey" value="admin.actions.target.product"/>
                                <c:set var="targetIcon" value="bi-box-seam"/>
                                <c:set var="targetChipClass" value="admin-target-chip--product"/>
                            </c:if>
                            <c:if test="${a.targetType == 'REPORT'}">
                                <c:set var="targetKey" value="admin.actions.target.report"/>
                                <c:set var="targetIcon" value="bi-flag"/>
                                <c:set var="targetChipClass" value="admin-target-chip--report"/>
                            </c:if>
                            <spring:message code="${targetKey}" arguments="${a.targetId}" var="targetLbl"/>

                            <c:set var="actCreatedDisplay" value="${pawfn:fmtDateTime(a.createdAt)}"/>

                            <tr>
                                <td class="admin-table__cell-when"><c:out value="${actCreatedDisplay}"/></td>
                                <td class="admin-table__cell-reporter"><c:out value="${a.adminUser.email}"/></td>
                                <td><strong><c:out value="${actLbl}"/></strong></td>
                                <td>
                                    <span class="admin-target-chip ${targetChipClass}">
                                        <i class="bi ${targetIcon}" aria-hidden="true"></i>
                                        <c:out value="${targetLbl}"/>
                                    </span>
                                </td>
                                <td class="admin-table__cell-reason-col">
                                    <c:choose>
                                        <c:when test="${not empty a.reason}">
                                            <%-- Admin free-text (up to 500 chars). Clamp to two lines and offer a
                                                 "Ver más" toggle (revealed by JS only when the text is actually
                                                 clamped) so a long reason never stretches the row. --%>
                                            <div class="admin-reason" data-reason>
                                                <p class="admin-reason__text"><c:out value="${a.reason}"/></p>
                                                <button type="button"
                                                        class="admin-reason__toggle"
                                                        data-reason-toggle
                                                        data-label-more="<c:out value='${showMoreLabel}'/>"
                                                        data-label-less="<c:out value='${showLessLabel}'/>"
                                                        aria-expanded="false">
                                                    <span class="admin-reason__toggle-label"><c:out value="${showMoreLabel}"/></span>
                                                    <i class="bi bi-chevron-down admin-reason__toggle-icon" aria-hidden="true"></i>
                                                </button>
                                            </div>
                                        </c:when>
                                        <c:otherwise>
                                            <%-- Auto-generated actions (review started/ended, etc.) carry no admin
                                                 free-text. Fall back to a localized canned reason keyed by action
                                                 type; if no key is defined for that type, render the em-dash. --%>
                                            <spring:message code="admin.action.reason.auto.${a.actionType}"
                                                            var="autoReason" text=""/>
                                            <c:choose>
                                                <c:when test="${not empty autoReason}">
                                                    <span class="text-muted"><c:out value="${autoReason}"/></span>
                                                </c:when>
                                                <c:otherwise><span class="text-muted">—</span></c:otherwise>
                                            </c:choose>
                                        </c:otherwise>
                                    </c:choose>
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

        <c:if test="${not empty actionsPage.content and actionsPage.totalPages gt 1}">
            <c:url var="paginationBase" value="/admin/actions">
                <c:if test="${not empty filterActionType}"><c:param name="actionType" value="${filterActionType}"/></c:if>
                <c:if test="${not empty filterTargetType}"><c:param name="targetType" value="${filterTargetType}"/></c:if>
                <c:if test="${not empty filterActorQuery}"><c:param name="actorQuery"  value="${filterActorQuery}"/></c:if>
                <c:if test="${filterFromDate != null}">    <c:param name="fromDate"    value="${filterFromDate}"/></c:if>
                <c:if test="${filterToDate != null}">      <c:param name="toDate"      value="${filterToDate}"/></c:if>
            </c:url>
            <paw:pagination currentPage="${actionsPage.pageNumber}"
                            totalPages="${actionsPage.totalPages}"
                            baseUrl="${paginationBase}"/>
        </c:if>

    </div>
</section>

<script>
window.initAdminFilters({
    pendingId:   "admin-actions-filters-pending",
    calendarId:  "filterActionsDateRange",
    clearMap: {
        actionType: "filterActionType",
        targetType: "filterTargetType",
        actorQuery: "filterActorQuery"
    },
    watchInputs: ["actorQuery"]
});
</script>

<script>
    /* Reason "Ver más / Ver menos": reveal the toggle only when the reason is
       actually clamped, then expand/collapse on click. Re-checked on window load
       so a late web-font swap can't leave a clamped reason without its toggle. */
    (function () {
        function init() {
            document.querySelectorAll('[data-reason]').forEach(function (wrap) {
                var text = wrap.querySelector('.admin-reason__text');
                var toggle = wrap.querySelector('[data-reason-toggle]');
                if (!text || !toggle || toggle.dataset.bound) return;
                if (text.scrollHeight - text.clientHeight > 1) {
                    toggle.classList.add('is-visible');
                    toggle.dataset.bound = '1';
                    toggle.addEventListener('click', function () {
                        var expanded = wrap.classList.toggle('admin-reason--expanded');
                        var labelEl = toggle.querySelector('.admin-reason__toggle-label');
                        if (labelEl) {
                            labelEl.textContent = expanded
                                ? toggle.getAttribute('data-label-less')
                                : toggle.getAttribute('data-label-more');
                        }
                        toggle.setAttribute('aria-expanded', String(expanded));
                    });
                }
            });
        }
        init();
        window.addEventListener('load', init);
    })();
</script>

<paw:footer></paw:footer>
</body>
</html>
