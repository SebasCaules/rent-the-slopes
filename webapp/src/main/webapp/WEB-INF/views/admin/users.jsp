<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c"      uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>
<%@ taglib prefix="paw"    tagdir="/WEB-INF/tags" %>

<spring:message code="admin.users.title"              var="pageTitle"/>
<spring:message code="admin.users.subtitle"           var="pageSubtitle"/>
<spring:message code="admin.users.search.placeholder" var="searchPlaceholder"/>
<spring:message code="admin.users.search.button"      var="searchButton"/>
<spring:message code="admin.users.empty"              var="emptyTitle"/>
<spring:message code="admin.users.action.promote"     var="promoteLabel"/>
<spring:message code="admin.users.action.demote"      var="demoteLabel"/>
<spring:message code="admin.users.action.resetPassword" var="resetPasswordLabel"/>
<spring:message code="admin.tab.users"                var="tabUsersLabel"/>
<spring:message code="admin.tab.products"             var="tabProductsLabel"/>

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

<c:if test="${not empty adminPasswordResetSentForUserId}">
    <span class="d-none rts-flash" data-type="success">
        <spring:message code="admin.users.flash.passwordResetSent" arguments="${adminPasswordResetSentForUserId}"/>
    </span>
</c:if>

<section class="section-secondary">
    <div class="container">

        <header class="admin-header">
            <paw:h1 cssClass="publish-hero__title mb-2"><c:out value="${pageTitle}"/></paw:h1>
            <p class="admin-header__subtitle"><c:out value="${pageSubtitle}"/></p>
        </header>

        <c:url var="usersTabUrl"    value="/admin/users"/>
        <c:url var="productsTabUrl" value="/admin/products"/>
        <nav class="admin-tabs" aria-label="Admin sections">
            <a class="admin-tabs__link admin-tabs__link--active" href="${usersTabUrl}">
                <i class="bi bi-people" aria-hidden="true"></i>
                <span><c:out value="${tabUsersLabel}"/></span>
            </a>
            <a class="admin-tabs__link" href="${productsTabUrl}">
                <i class="bi bi-box-seam" aria-hidden="true"></i>
                <span><c:out value="${tabProductsLabel}"/></span>
            </a>
        </nav>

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
                <div class="admin-table-wrap">
                    <table class="admin-table">
                        <thead>
                        <tr>
                            <th class="admin-table__cell-id"><spring:message code="admin.users.column.id"/></th>
                            <th><spring:message code="admin.users.column.email"/></th>
                            <th><spring:message code="admin.users.column.name"/></th>
                            <th><spring:message code="admin.users.column.role"/></th>
                            <th class="admin-table__cell-actions"><spring:message code="admin.users.column.actions"/></th>
                        </tr>
                        </thead>
                        <tbody>
                        <c:forEach var="u" items="${usersPage.content}">
                            <c:set var="isAdmin" value="${adminUserIds.contains(u.id)}"/>
                            <tr>
                                <td class="admin-table__cell-id">#<c:out value="${u.id}"/></td>
                                <td class="admin-table__cell-email"><c:out value="${u.email}"/></td>
                                <td class="admin-table__cell-name">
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
                                <td class="admin-table__cell-actions">
                                    <c:url var="resetUrl" value="/admin/users/${u.id}/reset-password"/>
                                    <form action="${resetUrl}" method="post" class="admin-table__action-form">
                                        <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}"/>
                                        <paw:button text="${resetPasswordLabel}" variant="secondary" size="sm" type="submit"/>
                                    </form>
                                    <c:choose>
                                        <c:when test="${isAdmin}">
                                            <c:if test="${u.id != loggedUser.id}">
                                                <c:url var="demoteUrl" value="/admin/users/${u.id}/demote"/>
                                                <form action="${demoteUrl}" method="post" class="admin-table__action-form">
                                                    <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}"/>
                                                    <paw:button text="${demoteLabel}" variant="danger-soft" size="sm" type="submit"/>
                                                </form>
                                            </c:if>
                                        </c:when>
                                        <c:otherwise>
                                            <c:url var="promoteUrl" value="/admin/users/${u.id}/promote"/>
                                            <form action="${promoteUrl}" method="post" class="admin-table__action-form">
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

    </div>
</section>

<paw:footer></paw:footer>
</body>
</html>
