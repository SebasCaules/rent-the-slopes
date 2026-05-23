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
<spring:message code="admin.tab.locations"                    var="tabLocationsLabel"/>
<spring:message code="admin.tabs.notification.reports"         var="adminTabDotAriaReports"/>
<spring:message code="admin.tabs.notification.locations"       var="adminTabDotAriaLocations"/>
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
<spring:message code="admin.reports.repeated.modal.trigger"   var="modalTriggerLabel"/>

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
            <a class="admin-tabs__link admin-tabs__link--active" href="${reportsTabUrl}">
                <i class="bi bi-flag" aria-hidden="true"></i><span><c:out value="${tabReportsLabel}"/></span>
                <paw:notification-dot show="${navbarCounters.adminReportsPending}"
                                      ariaLabel="${adminTabDotAriaReports}"
                                      variant="tab" />
            </a>
            <a class="admin-tabs__link" href="${actionsTabUrl}">
                <i class="bi bi-clock-history" aria-hidden="true"></i><span><c:out value="${tabActionsLabel}"/></span>
            </a>
            <a class="admin-tabs__link" href="${locationsTabUrl}">
                <i class="bi bi-geo-alt" aria-hidden="true"></i><span><c:out value="${tabLocationsLabel}"/></span>
                <paw:notification-dot show="${navbarCounters.adminLocationsPending}"
                                      ariaLabel="${adminTabDotAriaLocations}"
                                      variant="tab" />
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
                                            <c:set var="productModalId" value="repeatedReportsProductModal-${p.productId}"/>
                                            <c:set var="rowCoverImageId" value="${coverImageByProductId[p.productId]}"/>
                                            <li class="admin-leaderboard__row ${rowExtra}">
                                                <span class="admin-leaderboard__rank">#<c:out value="${loop.index + 1}"/></span>
                                                <c:choose>
                                                    <c:when test="${not empty rowCoverImageId}">
                                                        <c:url var="rowCoverUrl" value="/images/${rowCoverImageId}"/>
                                                        <img class="admin-leaderboard__cover"
                                                             src="${rowCoverUrl}"
                                                             alt="<c:out value='${p.productTitle}'/>"/>
                                                    </c:when>
                                                    <c:otherwise>
                                                        <c:url var="rowPlaceholderUrl" value="/assets/images/product-placeholder.jpg"/>
                                                        <img class="admin-leaderboard__cover admin-leaderboard__cover--placeholder"
                                                             src="${rowPlaceholderUrl}"
                                                             alt=""/>
                                                    </c:otherwise>
                                                </c:choose>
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
                                                <button type="button"
                                                        class="btn btn-custom btn-outline-custom btn-sm-custom admin-leaderboard__view-btn"
                                                        data-bs-toggle="modal"
                                                        data-bs-target="#${productModalId}"
                                                        title="${modalTriggerLabel}"
                                                        aria-label="${modalTriggerLabel}">
                                                    <i class="bi bi-eye-fill btn-custom__icon" aria-hidden="true"></i>
                                                    <span class="admin-leaderboard__view-btn-label"><c:out value="${modalTriggerLabel}"/></span>
                                                </button>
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
                                            <c:set var="providerModalId" value="repeatedReportsProviderModal-${u.providerId}"/>
                                            <c:set var="rowAvatarId" value="${profilePictureByUserId[u.providerId]}"/>
                                            <li class="admin-leaderboard__row ${rowExtra}">
                                                <span class="admin-leaderboard__rank">#<c:out value="${loop.index + 1}"/></span>
                                                <c:choose>
                                                    <c:when test="${not empty rowAvatarId}">
                                                        <c:url var="rowAvatarUrl" value="/images/${rowAvatarId}"/>
                                                        <img class="admin-leaderboard__avatar"
                                                             src="${rowAvatarUrl}"
                                                             alt="<c:out value='${u.providerEmail}'/>"/>
                                                    </c:when>
                                                    <c:otherwise>
                                                        <span class="admin-leaderboard__avatar admin-leaderboard__avatar--placeholder"
                                                              aria-hidden="true">
                                                            <i class="bi bi-person-fill"></i>
                                                        </span>
                                                    </c:otherwise>
                                                </c:choose>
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
                                                <button type="button"
                                                        class="btn btn-custom btn-outline-custom btn-sm-custom admin-leaderboard__view-btn"
                                                        data-bs-toggle="modal"
                                                        data-bs-target="#${providerModalId}"
                                                        title="${modalTriggerLabel}"
                                                        aria-label="${modalTriggerLabel}">
                                                    <i class="bi bi-eye-fill btn-custom__icon" aria-hidden="true"></i>
                                                    <span class="admin-leaderboard__view-btn-label"><c:out value="${modalTriggerLabel}"/></span>
                                                </button>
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

<%-- Per-row Bootstrap modals, rendered outside the leaderboard cards to avoid clipping
     by `overflow: hidden`. Each modal lists every report associated with the row. --%>
<c:forEach var="p" items="${repeatedProducts}">
    <c:set var="productModalId" value="repeatedReportsProductModal-${p.productId}"/>
    <spring:message code="admin.reports.repeated.modal.title.product" var="modalProductTitle">
        <spring:argument value="${p.productTitle}"/>
    </spring:message>
    <spring:message code="admin.reports.repeated.modal.subtitle.product" var="modalProductSubtitle">
        <spring:argument value="${p.productId}"/>
        <spring:argument value="${p.reportCount}"/>
    </spring:message>
    <paw:admin-reports-list-modal modalId="${productModalId}"
                                  title="${modalProductTitle}"
                                  subtitle="${modalProductSubtitle}"
                                  reports="${reportsByProduct[p.productId]}"
                                  showProductColumn="${false}"
                                  headerCoverImageId="${coverImageByProductId[p.productId]}"
                                  coverImageByProductId="${coverImageByProductId}"
                                  profilePictureByUserId="${profilePictureByUserId}"/>
</c:forEach>

<c:forEach var="u" items="${repeatedProviders}">
    <c:set var="providerModalId" value="repeatedReportsProviderModal-${u.providerId}"/>
    <spring:message code="admin.reports.repeated.modal.title.provider" var="modalProviderTitle">
        <spring:argument value="${u.providerEmail}"/>
    </spring:message>
    <spring:message code="admin.reports.repeated.modal.subtitle.provider" var="modalProviderSubtitle">
        <spring:argument value="${u.providerId}"/>
        <spring:argument value="${u.reportCount}"/>
    </spring:message>
    <paw:admin-reports-list-modal modalId="${providerModalId}"
                                  title="${modalProviderTitle}"
                                  subtitle="${modalProviderSubtitle}"
                                  reports="${reportsByProvider[u.providerId]}"
                                  showProductColumn="${true}"
                                  headerAvatarId="${profilePictureByUserId[u.providerId]}"
                                  coverImageByProductId="${coverImageByProductId}"
                                  profilePictureByUserId="${profilePictureByUserId}"/>
</c:forEach>

<paw:footer></paw:footer>
</body>
</html>
