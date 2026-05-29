<%@ tag language="java" pageEncoding="UTF-8" body-content="empty" trimDirectiveWhitespaces="true" %>
<%@ taglib prefix="c"      uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>
<%@ taglib prefix="t"      tagdir="/WEB-INF/tags" %>

<%--
    Admin section tab nav. Pulls labels via <spring:message> and uses
    `navbarCounters` from request scope for the notification dots.

    Attributes:
      active — string, required: one of users | products | reports | actions | locations.
               Marks that link as active.
--%>

<%@ attribute name="active" required="true" type="java.lang.String" %>

<spring:message code="admin.tab.users"     var="adminTabsUsersLabel"/>
<spring:message code="admin.tab.products"  var="adminTabsProductsLabel"/>
<spring:message code="admin.tab.reports"   var="adminTabsReportsLabel"/>
<spring:message code="admin.tab.actions"   var="adminTabsActionsLabel"/>
<spring:message code="admin.tab.locations" var="adminTabsLocationsLabel"/>
<spring:message code="admin.tabs.notification.reports"   var="adminTabsDotAriaReports"/>
<spring:message code="admin.tabs.notification.locations" var="adminTabsDotAriaLocations"/>
<spring:message code="admin.tabs.aria"                   var="adminTabsAriaLabel"/>

<c:url var="adminTabsUsersUrl"     value="/admin/users"/>
<c:url var="adminTabsProductsUrl"  value="/admin/products"/>
<c:url var="adminTabsReportsUrl"   value="/admin/reports"/>
<c:url var="adminTabsActionsUrl"   value="/admin/actions"/>
<c:url var="adminTabsLocationsUrl" value="/admin/locations"/>

<nav class="admin-tabs" aria-label="${adminTabsAriaLabel}">
    <a class="admin-tabs__link<c:if test="${active eq 'users'}"> admin-tabs__link--active</c:if>"
       href="${adminTabsUsersUrl}">
        <i class="bi bi-people" aria-hidden="true"></i>
        <span><c:out value="${adminTabsUsersLabel}"/></span>
    </a>
    <a class="admin-tabs__link<c:if test="${active eq 'products'}"> admin-tabs__link--active</c:if>"
       href="${adminTabsProductsUrl}">
        <i class="bi bi-box-seam" aria-hidden="true"></i>
        <span><c:out value="${adminTabsProductsLabel}"/></span>
    </a>
    <a class="admin-tabs__link<c:if test="${active eq 'reports'}"> admin-tabs__link--active</c:if>"
       href="${adminTabsReportsUrl}">
        <span class="icon-with-dot">
            <i class="bi bi-flag" aria-hidden="true"></i>
            <t:notification-dot show="${navbarCounters.adminReportsPending}"
                                ariaLabel="${adminTabsDotAriaReports}"
                                variant="tab" />
        </span>
        <span><c:out value="${adminTabsReportsLabel}"/></span>
    </a>
    <a class="admin-tabs__link<c:if test="${active eq 'actions'}"> admin-tabs__link--active</c:if>"
       href="${adminTabsActionsUrl}">
        <i class="bi bi-clock-history" aria-hidden="true"></i>
        <span><c:out value="${adminTabsActionsLabel}"/></span>
    </a>
    <a class="admin-tabs__link<c:if test="${active eq 'locations'}"> admin-tabs__link--active</c:if>"
       href="${adminTabsLocationsUrl}">
        <span class="icon-with-dot">
            <i class="bi bi-geo-alt" aria-hidden="true"></i>
            <t:notification-dot show="${navbarCounters.adminLocationsPending}"
                                ariaLabel="${adminTabsDotAriaLocations}"
                                variant="tab" />
        </span>
        <span><c:out value="${adminTabsLocationsLabel}"/></span>
    </a>
</nav>
