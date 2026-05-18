<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c"      uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fn"     uri="http://java.sun.com/jsp/jstl/functions" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>
<%@ taglib prefix="paw"    tagdir="/WEB-INF/tags" %>

<spring:message code="admin.reports.repeated.title"           var="pageTitle"/>
<spring:message code="admin.reports.repeated.subtitle"        var="pageSubtitle"/>
<spring:message code="admin.tab.users"                        var="tabUsersLabel"/>
<spring:message code="admin.tab.products"                     var="tabProductsLabel"/>
<spring:message code="admin.tab.reports"                      var="tabReportsLabel"/>
<spring:message code="admin.tab.actions"                      var="tabActionsLabel"/>
<spring:message code="admin.reports.repeated.products.title"  var="productsTitle"/>
<spring:message code="admin.reports.repeated.providers.title" var="providersTitle"/>
<spring:message code="admin.reports.repeated.column.count"    var="countLabel"/>
<spring:message code="admin.reports.repeated.empty.title"             var="emptyAllTitle"/>
<spring:message code="admin.reports.repeated.empty.description"       var="emptyAllDescription"/>
<spring:message code="admin.reports.repeated.empty.cta"               var="emptyAllCta"/>
<spring:message code="admin.reports.repeated.products.empty.title"    var="emptyProductsTitle"/>
<spring:message code="admin.reports.repeated.products.empty.description" var="emptyProductsDescription"/>
<spring:message code="admin.reports.repeated.providers.empty.title"   var="emptyProvidersTitle"/>
<spring:message code="admin.reports.repeated.providers.empty.description" var="emptyProvidersDescription"/>
<spring:message code="admin.reports.tab.dashboard"            var="reportsTabDashboard"/>
<spring:message code="admin.reports.tab.repeated"             var="reportsTabRepeated"/>
<spring:message code="admin.reports.repeated.count.label"     var="reportsCountLabel"/>
<spring:message code="admin.reports.repeated.count.singular"  var="reportsCountSingular"/>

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

        <c:url var="usersTabUrl"    value="/admin/users"/>
        <c:url var="productsTabUrl" value="/admin/products"/>
        <c:url var="reportsTabUrl"  value="/admin/reports"/>
        <c:url var="actionsTabUrl"  value="/admin/actions"/>
        <nav class="admin-tabs" aria-label="Admin sections">
            <a class="admin-tabs__link" href="${usersTabUrl}">
                <i class="bi bi-people" aria-hidden="true"></i><span><c:out value="${tabUsersLabel}"/></span>
            </a>
            <a class="admin-tabs__link" href="${productsTabUrl}">
                <i class="bi bi-box-seam" aria-hidden="true"></i><span><c:out value="${tabProductsLabel}"/></span>
            </a>
            <a class="admin-tabs__link admin-tabs__link--active" href="${reportsTabUrl}">
                <i class="bi bi-flag" aria-hidden="true"></i><span><c:out value="${tabReportsLabel}"/></span>
            </a>
            <a class="admin-tabs__link" href="${actionsTabUrl}">
                <i class="bi bi-clock-history" aria-hidden="true"></i><span><c:out value="${tabActionsLabel}"/></span>
            </a>
        </nav>

        <c:url var="repeatedUrl" value="/admin/reports/repeated"/>
        <nav class="admin-tabs admin-tabs--inner mb-3" aria-label="Reports sub-sections">
            <a class="admin-tabs__link" href="${reportsTabUrl}">
                <i class="bi bi-list-ul" aria-hidden="true"></i><span><c:out value="${reportsTabDashboard}"/></span>
            </a>
            <a class="admin-tabs__link admin-tabs__link--active" href="${repeatedUrl}">
                <i class="bi bi-bar-chart" aria-hidden="true"></i><span><c:out value="${reportsTabRepeated}"/></span>
            </a>
        </nav>

        <c:choose>
            <c:when test="${empty repeatedProducts and empty repeatedProviders}">
                <div class="admin-empty">
                    <div class="admin-empty__icon" aria-hidden="true"><i class="bi bi-shield-check"></i></div>
                    <paw:h3 cssClass="admin-empty__title" text="${emptyAllTitle}"/>
                    <p class="admin-empty__description"><c:out value="${emptyAllDescription}"/></p>
                    <div class="admin-empty__cta">
                        <paw:button text="${emptyAllCta}" variant="secondary" size="md" href="${reportsTabUrl}"/>
                    </div>
                </div>
            </c:when>
            <c:otherwise>
                <div class="row g-4">
                    <div class="col-12 col-lg-6">
                        <c:choose>
                            <c:when test="${empty repeatedProducts}">
                                <div class="admin-empty admin-empty--inline">
                                    <div class="admin-empty__icon" aria-hidden="true"><i class="bi bi-shield-check"></i></div>
                                    <paw:h3 cssClass="admin-empty__title" text="${emptyProductsTitle}"/>
                                    <p class="admin-empty__description"><c:out value="${emptyProductsDescription}"/></p>
                                </div>
                            </c:when>
                            <c:otherwise>
                                <div class="admin-leaderboard">
                                    <header class="admin-leaderboard__header">
                                        <h2 class="admin-leaderboard__title">
                                            <i class="bi bi-box-seam" aria-hidden="true"></i>
                                            <c:out value="${productsTitle}"/>
                                        </h2>
                                        <span class="admin-leaderboard__count-pill">
                                            <c:out value="${fn:length(repeatedProducts)}"/>
                                        </span>
                                    </header>
                                    <ol class="admin-leaderboard__list">
                                        <c:forEach var="p" items="${repeatedProducts}" varStatus="loop">
                                            <c:url var="prodUrl" value="/products/${p.productId}"/>
                                            <c:set var="rowExtra" value=""/>
                                            <c:if test="${loop.index == 0}"><c:set var="rowExtra" value="admin-leaderboard__row--top"/></c:if>
                                            <li class="admin-leaderboard__row ${rowExtra}">
                                                <span class="admin-leaderboard__rank">#<c:out value="${loop.index + 1}"/></span>
                                                <div class="admin-leaderboard__main">
                                                    <span class="admin-leaderboard__name">
                                                        <a href="${prodUrl}"><c:out value="${p.productTitle}"/></a>
                                                    </span>
                                                    <span class="admin-leaderboard__sub">
                                                        ID #<c:out value="${p.productId}"/>
                                                    </span>
                                                </div>
                                                <span class="admin-leaderboard__count">
                                                    <c:out value="${p.reportCount}"/>
                                                    <span class="admin-leaderboard__count-label">
                                                        <c:choose>
                                                            <c:when test="${p.reportCount == 1}"><c:out value="${reportsCountSingular}"/></c:when>
                                                            <c:otherwise><c:out value="${reportsCountLabel}"/></c:otherwise>
                                                        </c:choose>
                                                    </span>
                                                </span>
                                            </li>
                                        </c:forEach>
                                    </ol>
                                </div>
                            </c:otherwise>
                        </c:choose>
                    </div>

                    <div class="col-12 col-lg-6">
                        <c:choose>
                            <c:when test="${empty repeatedProviders}">
                                <div class="admin-empty admin-empty--inline">
                                    <div class="admin-empty__icon" aria-hidden="true"><i class="bi bi-shield-check"></i></div>
                                    <paw:h3 cssClass="admin-empty__title" text="${emptyProvidersTitle}"/>
                                    <p class="admin-empty__description"><c:out value="${emptyProvidersDescription}"/></p>
                                </div>
                            </c:when>
                            <c:otherwise>
                                <div class="admin-leaderboard">
                                    <header class="admin-leaderboard__header">
                                        <h2 class="admin-leaderboard__title">
                                            <i class="bi bi-person-badge" aria-hidden="true"></i>
                                            <c:out value="${providersTitle}"/>
                                        </h2>
                                        <span class="admin-leaderboard__count-pill">
                                            <c:out value="${fn:length(repeatedProviders)}"/>
                                        </span>
                                    </header>
                                    <ol class="admin-leaderboard__list">
                                        <c:forEach var="u" items="${repeatedProviders}" varStatus="loop">
                                            <c:set var="rowExtra" value=""/>
                                            <c:if test="${loop.index == 0}"><c:set var="rowExtra" value="admin-leaderboard__row--top"/></c:if>
                                            <li class="admin-leaderboard__row ${rowExtra}">
                                                <span class="admin-leaderboard__rank">#<c:out value="${loop.index + 1}"/></span>
                                                <div class="admin-leaderboard__main">
                                                    <span class="admin-leaderboard__name">
                                                        <c:out value="${u.providerEmail}"/>
                                                    </span>
                                                    <span class="admin-leaderboard__sub">
                                                        ID #<c:out value="${u.providerId}"/>
                                                    </span>
                                                </div>
                                                <span class="admin-leaderboard__count">
                                                    <c:out value="${u.reportCount}"/>
                                                    <span class="admin-leaderboard__count-label">
                                                        <c:choose>
                                                            <c:when test="${u.reportCount == 1}"><c:out value="${reportsCountSingular}"/></c:when>
                                                            <c:otherwise><c:out value="${reportsCountLabel}"/></c:otherwise>
                                                        </c:choose>
                                                    </span>
                                                </span>
                                            </li>
                                        </c:forEach>
                                    </ol>
                                </div>
                            </c:otherwise>
                        </c:choose>
                    </div>
                </div>
            </c:otherwise>
        </c:choose>

    </div>
</section>

<paw:footer></paw:footer>
</body>
</html>
