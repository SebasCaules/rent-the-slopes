<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c"      uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fn"     uri="http://java.sun.com/jsp/jstl/functions" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>
<%@ taglib prefix="paw"    tagdir="/WEB-INF/tags" %>

<spring:message code="admin.actions.title"        var="pageTitle"/>
<spring:message code="admin.actions.subtitle"     var="pageSubtitle"/>
<spring:message code="admin.actions.empty.title"       var="emptyTitle"/>
<spring:message code="admin.actions.empty.description" var="emptyDescription"/>
<spring:message code="admin.actions.list.title"        var="listPanelTitle"/>
<spring:message code="admin.actions.list.subtitle"     var="listPanelSubtitle"/>
<spring:message code="admin.panel.count.aria"          var="panelCountAria"/>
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

        <paw:admin-tabs active="actions"/>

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
                <div class="admin-empty admin-empty--inline">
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
                                        <c:when test="${not empty a.reason}">
                                            <c:out value="${a.reason}"/>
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
            <c:url var="paginationBase" value="/admin/actions"/>
            <paw:pagination currentPage="${actionsPage.pageNumber}"
                            totalPages="${actionsPage.totalPages}"
                            baseUrl="${paginationBase}?"/>
        </c:if>

    </div>
</section>

<paw:footer></paw:footer>
</body>
</html>
