<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c"      uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fn"     uri="http://java.sun.com/jsp/jstl/functions" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>
<%@ taglib prefix="paw"    tagdir="/WEB-INF/tags" %>

<spring:message code="admin.actions.title"        var="pageTitle"/>
<spring:message code="admin.actions.subtitle"     var="pageSubtitle"/>
<spring:message code="admin.tab.users"            var="tabUsersLabel"/>
<spring:message code="admin.tab.products"         var="tabProductsLabel"/>
<spring:message code="admin.tab.reports"          var="tabReportsLabel"/>
<spring:message code="admin.tab.actions"          var="tabActionsLabel"/>
<spring:message code="admin.tab.locations"        var="tabLocationsLabel"/>
<spring:message code="admin.tabs.notification.reports"   var="adminTabDotAriaReports"/>
<spring:message code="admin.tabs.notification.locations" var="adminTabDotAriaLocations"/>
<spring:message code="admin.actions.empty.title"       var="emptyTitle"/>
<spring:message code="admin.actions.empty.description" var="emptyDescription"/>
<spring:message code="admin.actions.column.date"  var="colDate"/>
<spring:message code="admin.actions.column.admin" var="colAdmin"/>
<spring:message code="admin.actions.column.action" var="colAction"/>
<spring:message code="admin.actions.column.target" var="colTarget"/>
<spring:message code="admin.actions.column.reason" var="colReason"/>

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

<section class="section-secondary">
    <div class="container">

        <header class="admin-header">
            <paw:h1 cssClass="publish-hero__title mb-2" text="${pageTitle}"/>
            <p class="admin-header__subtitle"><c:out value="${pageSubtitle}"/></p>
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
            <a class="admin-tabs__link" href="${reportsTabUrl}">
                <i class="bi bi-flag" aria-hidden="true"></i><span><c:out value="${tabReportsLabel}"/></span>
                <paw:notification-dot show="${navbarCounters.adminReportsPending}"
                                      ariaLabel="${adminTabDotAriaReports}"
                                      variant="tab" />
            </a>
            <a class="admin-tabs__link admin-tabs__link--active" href="${actionsTabUrl}">
                <i class="bi bi-clock-history" aria-hidden="true"></i><span><c:out value="${tabActionsLabel}"/></span>
            </a>
            <a class="admin-tabs__link" href="${locationsTabUrl}">
                <i class="bi bi-geo-alt" aria-hidden="true"></i><span><c:out value="${tabLocationsLabel}"/></span>
                <paw:notification-dot show="${navbarCounters.adminLocationsPending}"
                                      ariaLabel="${adminTabDotAriaLocations}"
                                      variant="tab" />
            </a>
        </nav>

        <c:choose>
            <c:when test="${empty actionsPage.content}">
                <div class="admin-empty">
                    <div class="admin-empty__icon" aria-hidden="true"><i class="bi bi-clock-history"></i></div>
                    <paw:h3 cssClass="admin-empty__title" text="${emptyTitle}"/>
                    <p class="admin-empty__description"><c:out value="${emptyDescription}"/></p>
                </div>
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

                            <%-- Format createdAt LocalDateTime to "YYYY-MM-DD HH:MM" --%>
                            <c:set var="actCreatedDisplay" value="${fn:replace(fn:substring(a.createdAt, 0, 16), 'T', ' ')}"/>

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
                                <td>
                                    <c:choose>
                                        <c:when test="${empty a.reason}"><span class="text-muted">—</span></c:when>
                                        <c:otherwise><c:out value="${a.reason}"/></c:otherwise>
                                    </c:choose>
                                </td>
                            </tr>
                        </c:forEach>
                        </tbody>
                    </table>
                </div>

                <c:if test="${actionsPage.totalPages gt 1}">
                    <c:url var="paginationBase" value="/admin/actions"/>
                    <paw:pagination currentPage="${actionsPage.pageNumber}"
                                    totalPages="${actionsPage.totalPages}"
                                    baseUrl="${paginationBase}?"/>
                </c:if>
            </c:otherwise>
        </c:choose>

    </div>
</section>

<paw:footer></paw:footer>
</body>
</html>
