<%@ tag language="java" pageEncoding="UTF-8" body-content="empty" trimDirectiveWhitespaces="true" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>
<%@ taglib prefix="paw" tagdir="/WEB-INF/tags" %>

<%@ attribute name="sections"   required="true" type="java.util.List" %>
<%@ attribute name="baseHref"   required="true" type="java.lang.String" %>
<%@ attribute name="hasFilters" required="false" type="java.lang.Boolean" %>

<spring:message code="dashboard.sidebar.title"        var="sidebarTitle" />
<spring:message code="dashboard.sidebar.clear"        var="sidebarClear" />
<spring:message code="dashboard.sidebar.noFilters"    var="sidebarNoFilters" />
<spring:message code="dashboard.sidebar.selectAll"    var="sidebarSelectAll" />
<spring:message code="dashboard.sidebar.deselectAll"  var="sidebarDeselectAll" />

<paw:filter-panel sticky="true" title="${sidebarTitle}">
    <%-- ===== Status chip (sin filtros / limpiar filtros) ===== --%>
    <c:choose>
        <c:when test="${hasFilters eq true}">
            <a href="<c:out value='${baseHref}'/>" class="filter-clear-chip paw-sidebar-status paw-sidebar-status--active">
                <i class="bi bi-x-circle" aria-hidden="true"></i>
                <c:out value="${sidebarClear}" />
            </a>
        </c:when>
        <c:otherwise>
            <span class="paw-sidebar-status paw-sidebar-status--idle" role="status">
                <i class="bi bi-check2-circle" aria-hidden="true"></i>
                <c:out value="${sidebarNoFilters}" />
            </span>
        </c:otherwise>
    </c:choose>

    <form method="get" action="${baseHref}" id="rents-filter-form" class="paw-sidebar-filter">

        <c:forEach var="section" items="${sections}">
            <c:set var="sectionCollapseId" value="paw-section-${section.id}" />

            <div class="paw-sidebar-section">
                <%-- ===== Section header: expand button + select-all toggle ===== --%>
                <div class="paw-sidebar-row paw-sidebar-row--section">
                    <button type="button"
                            class="paw-sidebar-row__expand"
                            data-bs-toggle="collapse"
                            data-bs-target="#${sectionCollapseId}"
                            aria-controls="${sectionCollapseId}"
                            aria-expanded="${section.expanded}">
                        <i class="bi bi-chevron-down paw-sidebar-row__chevron-icon" aria-hidden="true"></i>
                        <span class="paw-sidebar-row__title paw-sidebar-row__title--section">
                            <spring:message code="${section.labelCode}" />
                        </span>
                        <c:set var="sectionBadgeClass" value="paw-sidebar-row__badge" />
                        <c:if test="${section.count == 0}">
                            <c:set var="sectionBadgeClass" value="${sectionBadgeClass} paw-sidebar-row__badge--empty" />
                        </c:if>
                        <span class="${sectionBadgeClass}"><c:out value="${section.count}" /></span>
                    </button>

                    <button type="button"
                            class="paw-sidebar-row__select-all js-select-all"
                            data-leaves="${section.coveredLeaves}"
                            data-label-select="${sidebarSelectAll}"
                            data-label-deselect="${sidebarDeselectAll}">
                        <c:choose>
                            <c:when test="${section.checked or section.indeterminate}">
                                <c:out value="${sidebarDeselectAll}" />
                            </c:when>
                            <c:otherwise>
                                <c:out value="${sidebarSelectAll}" />
                            </c:otherwise>
                        </c:choose>
                    </button>
                </div>

                <div id="${sectionCollapseId}" class="collapse <c:if test='${section.expanded}'>show</c:if> paw-sidebar-section__body">
                    <ul class="paw-sidebar-list">
                        <c:forEach var="child" items="${section.children}">

                            <li class="paw-sidebar-item">
                                <c:choose>
                                    <%-- ===== Sub-group: header expandible + select-all + leaves ===== --%>
                                    <c:when test="${not child.leaf}">
                                        <c:set var="subId" value="paw-sub-${child.id}" />
                                        <div class="paw-sidebar-row paw-sidebar-row--subgroup">
                                            <button type="button"
                                                    class="paw-sidebar-row__expand"
                                                    data-bs-toggle="collapse"
                                                    data-bs-target="#${subId}"
                                                    aria-controls="${subId}"
                                                    aria-expanded="${child.expanded}">
                                                <i class="bi bi-chevron-down paw-sidebar-row__chevron-icon" aria-hidden="true"></i>
                                                <span class="paw-sidebar-row__title">
                                                    <spring:message code="${child.labelCode}" />
                                                </span>
                                                <c:set var="rowBadgeClass" value="paw-sidebar-row__badge" />
                                                <c:if test="${child.count == 0}">
                                                    <c:set var="rowBadgeClass" value="${rowBadgeClass} paw-sidebar-row__badge--empty" />
                                                </c:if>
                                                <span class="${rowBadgeClass}"><c:out value="${child.count}" /></span>
                                            </button>
                                            <button type="button"
                                                    class="paw-sidebar-row__select-all js-select-all"
                                                    data-leaves="${child.coveredLeaves}"
                                                    data-label-select="${sidebarSelectAll}"
                                                    data-label-deselect="${sidebarDeselectAll}">
                                                <c:choose>
                                                    <c:when test="${child.checked or child.indeterminate}">
                                                        <c:out value="${sidebarDeselectAll}" />
                                                    </c:when>
                                                    <c:otherwise>
                                                        <c:out value="${sidebarSelectAll}" />
                                                    </c:otherwise>
                                                </c:choose>
                                            </button>
                                        </div>

                                        <div id="${subId}" class="collapse <c:if test='${child.expanded}'>show</c:if>">
                                            <ul class="paw-sidebar-list paw-sidebar-list--nested">
                                                <c:forEach var="leaf" items="${child.children}">
                                                    <li class="paw-sidebar-item">
                                                        <div class="paw-sidebar-row paw-sidebar-row--leaf">
                                                            <input type="checkbox"
                                                                   class="form-check-input paw-sidebar-row__check js-leaf-toggle"
                                                                   id="paw-row-${leaf.id}"
                                                                   name="filter"
                                                                   value="${leaf.id}"
                                                                   <c:if test="${leaf.checked}">checked</c:if> />
                                                            <label for="paw-row-${leaf.id}" class="paw-sidebar-row__label">
                                                                <span class="paw-sidebar-row__title">
                                                                    <spring:message code="${leaf.labelCode}" />
                                                                </span>
                                                                <c:set var="leafBadgeClass" value="paw-sidebar-row__badge" />
                                                                <c:if test="${leaf.count == 0}">
                                                                    <c:set var="leafBadgeClass" value="${leafBadgeClass} paw-sidebar-row__badge--empty" />
                                                                </c:if>
                                                                <span class="${leafBadgeClass}"><c:out value="${leaf.count}" /></span>
                                                            </label>
                                                        </div>
                                                    </li>
                                                </c:forEach>
                                            </ul>
                                        </div>
                                    </c:when>

                                    <%-- ===== Direct leaf (e.g., Finalizadas) ===== --%>
                                    <c:otherwise>
                                        <div class="paw-sidebar-row paw-sidebar-row--leaf-direct">
                                            <input type="checkbox"
                                                   class="form-check-input paw-sidebar-row__check js-leaf-toggle"
                                                   id="paw-row-${child.id}"
                                                   name="filter"
                                                   value="${child.id}"
                                                   <c:if test="${child.checked}">checked</c:if> />
                                            <label for="paw-row-${child.id}" class="paw-sidebar-row__label">
                                                <span class="paw-sidebar-row__title">
                                                    <spring:message code="${child.labelCode}" />
                                                </span>
                                                <c:set var="rowBadgeClass" value="paw-sidebar-row__badge" />
                                                <c:if test="${child.count == 0}">
                                                    <c:set var="rowBadgeClass" value="${rowBadgeClass} paw-sidebar-row__badge--empty" />
                                                </c:if>
                                                <span class="${rowBadgeClass}"><c:out value="${child.count}" /></span>
                                            </label>
                                        </div>
                                    </c:otherwise>
                                </c:choose>
                            </li>
                        </c:forEach>
                    </ul>
                </div>
            </div>
        </c:forEach>

        <noscript>
            <button type="submit" class="btn btn-sm btn-primary mt-2">
                <spring:message code="dashboard.filter.apply" />
            </button>
        </noscript>
    </form>
</paw:filter-panel>

<script>
(function () {
    var form = document.getElementById('rents-filter-form');
    if (!form) return;

    var SUBMIT_DELAY_MS = 400;
    var submitTimer = null;
    var resultsCol = document.querySelector('.dashboard-results');

    function scheduleSubmit() {
        if (submitTimer) clearTimeout(submitTimer);
        if (resultsCol) resultsCol.classList.add('dashboard-results--loading');
        submitTimer = setTimeout(function () { form.submit(); }, SUBMIT_DELAY_MS);
    }

    function refreshSelectAllLabel(btn) {
        var slugs = (btn.dataset.leaves || '').split(',').filter(Boolean);
        if (slugs.length === 0) return;
        var allChecked = slugs.every(function (slug) {
            var leaf = form.querySelector('input.js-leaf-toggle[value="' + slug + '"]');
            return leaf && leaf.checked;
        });
        var anyChecked = slugs.some(function (slug) {
            var leaf = form.querySelector('input.js-leaf-toggle[value="' + slug + '"]');
            return leaf && leaf.checked;
        });
        btn.textContent = (allChecked || anyChecked)
            ? (btn.dataset.labelDeselect || 'Quitar')
            : (btn.dataset.labelSelect || 'Seleccionar todos');
        btn.classList.toggle('paw-sidebar-row__select-all--active', anyChecked);
    }

    // Select-all toggle: ticks/unticks all leaves under it; if any was checked, deselect; else select all.
    form.querySelectorAll('button.js-select-all').forEach(function (btn) {
        refreshSelectAllLabel(btn);
        btn.addEventListener('click', function (e) {
            e.preventDefault();
            var slugs = (btn.dataset.leaves || '').split(',').filter(Boolean);
            if (slugs.length === 0) return;
            var anyChecked = slugs.some(function (slug) {
                var leaf = form.querySelector('input.js-leaf-toggle[value="' + slug + '"]');
                return leaf && leaf.checked;
            });
            slugs.forEach(function (slug) {
                var leaf = form.querySelector('input.js-leaf-toggle[value="' + slug + '"]');
                if (leaf) leaf.checked = !anyChecked;
            });
            // Refresh sibling select-all labels in the same group hierarchy.
            form.querySelectorAll('button.js-select-all').forEach(refreshSelectAllLabel);
            scheduleSubmit();
        });
    });

    form.querySelectorAll('input.js-leaf-toggle').forEach(function (cb) {
        cb.addEventListener('change', function () {
            form.querySelectorAll('button.js-select-all').forEach(refreshSelectAllLabel);
            scheduleSubmit();
        });
    });
}());
</script>
