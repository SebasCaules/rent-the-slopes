<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c"      uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>
<%@ taglib prefix="paw"    tagdir="/WEB-INF/tags" %>

<spring:message code="admin.users.title"                   var="pageTitle"/>
<spring:message code="admin.users.subtitle"                var="pageSubtitle"/>
<spring:message code="admin.users.search.placeholder"      var="searchPlaceholder"/>
<spring:message code="admin.users.search.button"           var="searchButton"/>
<spring:message code="admin.users.empty"                   var="emptyTitle"/>
<spring:message code="admin.users.action.promote"          var="promoteLabel"/>
<spring:message code="admin.users.action.demote"           var="demoteLabel"/>
<spring:message code="admin.products.delete.title"         var="dangerTitle"/>
<spring:message code="admin.products.delete.subtitle"      var="dangerSubtitle"/>
<spring:message code="admin.products.delete.idPlaceholder" var="productIdPlaceholder"/>
<spring:message code="admin.products.delete.button"        var="dangerButton"/>
<spring:message code="admin.products.pause.title"          var="pauseTitle"/>
<spring:message code="admin.products.pause.subtitle"       var="pauseSubtitle"/>
<spring:message code="admin.products.pause.idPlaceholder"  var="pauseProductIdPlaceholder"/>
<spring:message code="admin.products.pause.button"         var="pauseButton"/>

<!DOCTYPE html>
<html>
<head>
    <%@ include file="/WEB-INF/views/layout/head.jsp" %>
    <c:url var="adminCssUrl" value="/css/admin.css" />
    <link rel="stylesheet" href="${adminCssUrl}" />
    <title><c:out value="${pageTitle}"/> — Rent The Slopes</title>
</head>
<body class="page-bg">
<script src="https://cdn.jsdelivr.net/npm/bootstrap@5.3.8/dist/js/bootstrap.bundle.min.js"></script>

<paw:navbar />

<c:if test="${not empty adminProductDeletedId}">
    <span class="d-none rts-flash" data-type="success">
        <spring:message code="admin.products.flash.deleted" arguments="${adminProductDeletedId}"/>
    </span>
</c:if>
<c:if test="${not empty adminProductPausedId}">
    <span class="d-none rts-flash" data-type="success">
        <spring:message code="admin.products.flash.paused" arguments="${adminProductPausedId}"/>
    </span>
</c:if>

<section class="section-secondary">
    <div class="container">

        <header class="admin-header">
            <paw:h1 cssClass="publish-hero__title mb-2"><c:out value="${pageTitle}"/></paw:h1>
            <p class="admin-header__subtitle"><c:out value="${pageSubtitle}"/></p>
        </header>

        <c:url var="searchUrl" value="/admin/users"/>
        <form action="${searchUrl}" method="get" role="search" class="admin-toolbar">
            <span class="admin-toolbar__icon" aria-hidden="true">
                <i class="bi bi-search"></i>
            </span>
            <label for="adminUserQuery" class="visually-hidden">
                <c:out value="${searchPlaceholder}"/>
            </label>
            <input id="adminUserQuery"
                   type="search"
                   name="query"
                   value="<c:out value='${query}'/>"
                   placeholder="<c:out value='${searchPlaceholder}'/>"
                   aria-label="<c:out value='${searchPlaceholder}'/>"
                   maxlength="200"
                   class="admin-toolbar__input"/>
            <paw:button text="${searchButton}" variant="primary" size="md" type="submit"/>
        </form>

        <c:choose>
            <c:when test="${empty usersPage.content}">
                <div class="admin-empty">
                    <div class="admin-empty__icon" aria-hidden="true">
                        <i class="bi bi-people"></i>
                    </div>
                    <paw:h3 cssClass="admin-empty__title"><c:out value="${emptyTitle}"/></paw:h3>
                </div>
            </c:when>
            <c:otherwise>
                <div class="admin-users-table-wrap">
                    <table class="admin-users-table">
                        <thead>
                        <tr>
                            <th class="admin-users-table__id"><spring:message code="admin.users.column.id"/></th>
                            <th><spring:message code="admin.users.column.email"/></th>
                            <th><spring:message code="admin.users.column.name"/></th>
                            <th><spring:message code="admin.users.column.role"/></th>
                            <th class="admin-users-table__actions"><spring:message code="admin.users.column.actions"/></th>
                        </tr>
                        </thead>
                        <tbody>
                        <c:forEach var="u" items="${usersPage.content}">
                            <c:set var="isAdmin" value="${adminUserIds.contains(u.id)}"/>
                            <tr>
                                <td class="admin-users-table__id">#<c:out value="${u.id}"/></td>
                                <td class="admin-users-table__email"><c:out value="${u.email}"/></td>
                                <td class="admin-users-table__name">
                                    <c:out value="${u.name}"/>&nbsp;<c:out value="${u.surname}"/>
                                </td>
                                <td>
                                    <c:choose>
                                        <c:when test="${isAdmin}">
                                            <span class="admin-role-badge admin-role-badge--admin">
                                                <spring:message code="admin.users.role.admin"/>
                                            </span>
                                        </c:when>
                                        <c:otherwise>
                                            <span class="admin-role-badge admin-role-badge--user">
                                                <spring:message code="admin.users.role.user"/>
                                            </span>
                                        </c:otherwise>
                                    </c:choose>
                                </td>
                                <td class="admin-users-table__actions">
                                    <c:choose>
                                        <c:when test="${isAdmin}">
                                            <c:if test="${u.id != loggedUser.id}">
                                                <c:url var="demoteUrl" value="/admin/users/${u.id}/demote"/>
                                                <form action="${demoteUrl}" method="post" class="admin-users-table__action-form">
                                                    <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}"/>
                                                    <paw:button text="${demoteLabel}" variant="danger-soft" size="sm" type="submit"/>
                                                </form>
                                            </c:if>
                                        </c:when>
                                        <c:otherwise>
                                            <c:url var="promoteUrl" value="/admin/users/${u.id}/promote"/>
                                            <form action="${promoteUrl}" method="post" class="admin-users-table__action-form">
                                                <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}"/>
                                                <paw:button text="${promoteLabel}" variant="outline" size="sm" type="submit"/>
                                            </form>
                                        </c:otherwise>
                                    </c:choose>
                                </td>
                            </tr>
                        </c:forEach>
                        </tbody>
                    </table>
                </div>

                <c:if test="${usersPage.totalPages gt 1}">
                    <c:url var="adminUsersUrl" value="/admin/users">
                        <c:if test="${not empty query}">
                            <c:param name="query" value="${query}"/>
                        </c:if>
                    </c:url>
                    <paw:pagination currentPage="${usersPage.pageNumber}"
                                    totalPages="${usersPage.totalPages}"
                                    baseUrl="${adminUsersUrl}?"/>
                </c:if>
            </c:otherwise>
        </c:choose>

        <div class="admin-mod-grid">

            <section class="admin-mod-card admin-mod-card--warning" aria-label="${pauseTitle}">
                <div class="admin-mod-card__header">
                    <i class="bi bi-pause-circle-fill" aria-hidden="true"></i>
                    <h2 class="admin-mod-card__title"><c:out value="${pauseTitle}"/></h2>
                </div>
                <p class="admin-mod-card__subtitle"><c:out value="${pauseSubtitle}"/></p>

                <c:url var="forcePauseUrl" value="/admin/products/pause"/>
                <form action="${forcePauseUrl}" method="post" class="admin-mod-card__form">
                    <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}"/>
                    <label for="forcePauseProductId" class="visually-hidden">
                        <c:out value="${pauseProductIdPlaceholder}"/>
                    </label>
                    <input id="forcePauseProductId"
                           type="number"
                           name="productId"
                           min="1"
                           required
                           placeholder="<c:out value='${pauseProductIdPlaceholder}'/>"
                           aria-label="<c:out value='${pauseProductIdPlaceholder}'/>"
                           class="admin-mod-card__input"/>
                    <paw:button text="${pauseButton}" variant="secondary" size="md" type="submit"/>
                </form>
            </section>

            <section class="admin-mod-card admin-mod-card--danger" aria-label="${dangerTitle}">
                <div class="admin-mod-card__header">
                    <i class="bi bi-exclamation-triangle-fill" aria-hidden="true"></i>
                    <h2 class="admin-mod-card__title"><c:out value="${dangerTitle}"/></h2>
                </div>
                <p class="admin-mod-card__subtitle"><c:out value="${dangerSubtitle}"/></p>

                <c:url var="forceDeleteUrl" value="/admin/products/delete"/>
                <form action="${forceDeleteUrl}" method="post" class="admin-mod-card__form">
                    <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}"/>
                    <label for="forceDeleteProductId" class="visually-hidden">
                        <c:out value="${productIdPlaceholder}"/>
                    </label>
                    <input id="forceDeleteProductId"
                           type="number"
                           name="productId"
                           min="1"
                           required
                           placeholder="<c:out value='${productIdPlaceholder}'/>"
                           aria-label="<c:out value='${productIdPlaceholder}'/>"
                           class="admin-mod-card__input"/>
                    <paw:button text="${dangerButton}" variant="danger" size="md" type="submit"/>
                </form>
            </section>

        </div>

    </div>
</section>

<paw:footer></paw:footer>
</body>
</html>
