<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c"      uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>
<%@ taglib prefix="paw"    tagdir="/WEB-INF/tags" %>

<spring:message code="admin.products.title"          var="pageTitle"/>
<spring:message code="admin.products.subtitle"       var="pageSubtitle"/>
<spring:message code="admin.products.empty"          var="emptyTitle"/>
<spring:message code="admin.products.action.pause"   var="pauseLabel"/>
<spring:message code="admin.products.action.delete"  var="deleteLabel"/>
<spring:message code="admin.products.action.resume"  var="resumeLabel"/>
<spring:message code="admin.tab.users"               var="tabUsersLabel"/>
<spring:message code="admin.tab.products"            var="tabProductsLabel"/>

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
<c:if test="${not empty adminProductResumedId}">
    <span class="d-none rts-flash" data-type="success">
        <spring:message code="admin.products.flash.resumed" arguments="${adminProductResumedId}"/>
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
            <a class="admin-tabs__link" href="${usersTabUrl}">
                <i class="bi bi-people" aria-hidden="true"></i>
                <span><c:out value="${tabUsersLabel}"/></span>
            </a>
            <a class="admin-tabs__link admin-tabs__link--active" href="${productsTabUrl}">
                <i class="bi bi-box-seam" aria-hidden="true"></i>
                <span><c:out value="${tabProductsLabel}"/></span>
            </a>
        </nav>

        <c:choose>
            <c:when test="${empty productsPage.content}">
                <div class="admin-empty">
                    <div class="admin-empty__icon" aria-hidden="true">
                        <i class="bi bi-box-seam"></i>
                    </div>
                    <paw:h3 cssClass="admin-empty__title"><c:out value="${emptyTitle}"/></paw:h3>
                </div>
            </c:when>
            <c:otherwise>
                <div class="admin-table-wrap">
                    <table class="admin-table">
                        <thead>
                        <tr>
                            <th class="admin-table__cell-thumb" aria-label="thumb">&nbsp;</th>
                            <th class="admin-table__cell-id"><spring:message code="admin.products.column.id"/></th>
                            <th><spring:message code="admin.products.column.title"/></th>
                            <th><spring:message code="admin.products.column.provider"/></th>
                            <th><spring:message code="admin.products.column.status"/></th>
                            <th class="admin-table__cell-actions"><spring:message code="admin.products.column.actions"/></th>
                        </tr>
                        </thead>
                        <tbody>
                        <c:forEach var="p" items="${productsPage.content}">
                            <c:set var="provider" value="${providersById[p.providerId]}"/>
                            <c:set var="firstImageId" value="${not empty p.images ? p.images[0].id : null}"/>
                            <c:set var="status" value="${p.status.name()}"/>
                            <tr>
                                <td class="admin-table__cell-thumb">
                                    <c:choose>
                                        <c:when test="${not empty firstImageId}">
                                            <c:url var="thumbUrl" value="/images/${firstImageId}"/>
                                            <img src="${thumbUrl}" alt="" class="admin-product-thumb"/>
                                        </c:when>
                                        <c:otherwise>
                                            <span class="admin-product-thumb admin-product-thumb--placeholder" aria-hidden="true">
                                                <i class="bi bi-image"></i>
                                            </span>
                                        </c:otherwise>
                                    </c:choose>
                                </td>
                                <td class="admin-table__cell-id">#<c:out value="${p.id}"/></td>
                                <td class="admin-table__cell-title">
                                    <c:out value="${p.title}"/>
                                    <small><c:out value="${p.category.displayName}"/> &middot; <c:out value="${p.location.displayName}"/></small>
                                </td>
                                <td class="admin-table__cell-provider">
                                    <c:choose>
                                        <c:when test="${not empty provider}">
                                            <c:out value="${provider.name}"/>&nbsp;<c:out value="${provider.surname}"/>
                                            <small><c:out value="${provider.email}"/></small>
                                        </c:when>
                                        <c:otherwise>
                                            <span class="text-muted">#<c:out value="${p.providerId}"/></span>
                                        </c:otherwise>
                                    </c:choose>
                                </td>
                                <td>
                                    <c:choose>
                                        <c:when test="${status eq 'ACTIVE'}">
                                            <span class="admin-status-badge admin-status-badge--active">
                                                <spring:message code="admin.products.status.active"/>
                                            </span>
                                        </c:when>
                                        <c:when test="${status eq 'PAUSED'}">
                                            <span class="admin-status-badge admin-status-badge--paused">
                                                <spring:message code="admin.products.status.paused"/>
                                            </span>
                                        </c:when>
                                        <c:otherwise>
                                            <span class="admin-status-badge admin-status-badge--deleted">
                                                <spring:message code="admin.products.status.deleted"/>
                                            </span>
                                        </c:otherwise>
                                    </c:choose>
                                </td>
                                <td class="admin-table__cell-actions">
                                    <c:if test="${status ne 'DELETED'}">
                                        <c:choose>
                                            <c:when test="${status eq 'PAUSED'}">
                                                <c:url var="resumeUrl" value="/admin/products/${p.id}/resume"/>
                                                <form action="${resumeUrl}" method="post" class="admin-table__action-form">
                                                    <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}"/>
                                                    <paw:button text="${resumeLabel}" variant="success-soft" size="sm" type="submit"/>
                                                </form>
                                            </c:when>
                                            <c:otherwise>
                                                <c:url var="pauseUrl" value="/admin/products/${p.id}/pause"/>
                                                <form action="${pauseUrl}" method="post" class="admin-table__action-form">
                                                    <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}"/>
                                                    <paw:button text="${pauseLabel}" variant="secondary" size="sm" type="submit"/>
                                                </form>
                                            </c:otherwise>
                                        </c:choose>
                                        <c:url var="deleteUrl" value="/admin/products/${p.id}/delete"/>
                                        <form action="${deleteUrl}" method="post" class="admin-table__action-form">
                                            <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}"/>
                                            <paw:button text="${deleteLabel}" variant="danger-soft" size="sm" type="submit"/>
                                        </form>
                                    </c:if>
                                </td>
                            </tr>
                        </c:forEach>
                        </tbody>
                    </table>
                </div>

                <c:if test="${productsPage.totalPages gt 1}">
                    <c:url var="adminProductsUrl" value="/admin/products"/>
                    <paw:pagination currentPage="${productsPage.pageNumber}"
                                    totalPages="${productsPage.totalPages}"
                                    baseUrl="${adminProductsUrl}?"/>
                </c:if>
            </c:otherwise>
        </c:choose>

    </div>
</section>

<paw:footer></paw:footer>
</body>
</html>
