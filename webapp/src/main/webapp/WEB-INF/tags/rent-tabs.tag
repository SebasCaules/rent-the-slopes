<%@ tag language="java" pageEncoding="UTF-8" body-content="empty" trimDirectiveWhitespaces="true" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fn" uri="http://java.sun.com/jsp/jstl/functions" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>
<%@ taglib prefix="paw" tagdir="/WEB-INF/tags" %>

<%@ attribute name="tabs"        required="true"  type="java.util.List" %>
<%@ attribute name="tabCounts"   required="true"  type="java.util.Map" %>
<%@ attribute name="selectedTab" required="true"  type="java.lang.String" %>
<%@ attribute name="i18nPrefix"  required="true"  type="java.lang.String" %>
<%@ attribute name="baseHref"    required="true"  type="java.lang.String" %>

<spring:message code="dashboard.sidebar.title" var="sidebarTitle" />

<paw:filter-panel sticky="true" title="${sidebarTitle}">
    <ul class="paw-tab-list" role="tablist">
        <c:forEach var="tab" items="${tabs}">
            <c:set var="tabSlug"  value="${tab.slug}" />
            <c:set var="isActive" value="${tabSlug eq selectedTab}" />
            <c:url var="tabHref" value="${baseHref}">
                <c:param name="filter" value="${tabSlug}" />
            </c:url>
            <c:set var="tabCount" value="${tabCounts[tabSlug]}" />

            <li>
                <a href="${fn:escapeXml(tabHref)}"
                   class="paw-tab<c:if test='${isActive}'> paw-tab--active</c:if>"
                   role="tab"
                   aria-selected="${isActive}">
                    <span class="paw-tab__label">
                        <spring:message code="dashboard.${i18nPrefix}.tab.${tabSlug}" />
                    </span>
                    <span class="paw-tab__badge<c:if test='${tabCount == 0}'> paw-tab__badge--empty</c:if>">
                        <c:out value="${tabCount}" />
                    </span>
                </a>
            </li>
        </c:forEach>
    </ul>
</paw:filter-panel>

<script>
(function () {
    var resultsCol = document.querySelector('.dashboard-results');
    if (!resultsCol) return;
    document.querySelectorAll('.paw-tab').forEach(function (el) {
        el.addEventListener('click', function () {
            resultsCol.classList.add('dashboard-results--loading');
        });
    });
}());
</script>
