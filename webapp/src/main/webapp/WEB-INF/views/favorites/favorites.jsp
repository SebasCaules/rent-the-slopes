<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>

<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="paw" tagdir="/WEB-INF/tags" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>

<!DOCTYPE html>
<html>
<head>
    <%@ include file="/WEB-INF/views/layout/head.jsp" %>
    <title><spring:message code="myFavorites.title"/> — Rent The Slopes</title>
</head>

<body class="page-bg">
<script src="https://cdn.jsdelivr.net/npm/bootstrap@5.3.8/dist/js/bootstrap.bundle.min.js"></script>

<paw:navbar />

<c:if test="${favoriteAdded}">
    <span class="d-none rts-flash" data-type="success"><spring:message code="favorite.flash.added"/></span>
</c:if>
<c:if test="${favoriteRemoved}">
    <span class="d-none rts-flash" data-type="info"><spring:message code="favorite.flash.removed"/></span>
</c:if>

<section class="section-secondary">
    <div class="container">

        <spring:message code="myFavorites.title"      var="favTitle"/>
        <spring:message code="myFavorites.empty.title" var="favEmptyTitle"/>
        <spring:message code="myFavorites.empty.desc"  var="favEmptyDesc"/>
        <spring:message code="myFavorites.empty.cta"   var="favEmptyCta"/>
        <spring:message code="catalog.count.single"    var="favCountSingle"/>
        <spring:message code="catalog.count.many"      var="favCountMany" arguments="${page.totalCount}"/>

        <div class="mb-4">
            <paw:h1 cssClass="publish-hero__title mb-2"><c:out value="${favTitle}"/></paw:h1>
            <c:choose>
                <c:when test="${page.totalCount == 1}">
                    <paw:p text="${favCountSingle}" />
                </c:when>
                <c:otherwise>
                    <paw:p text="${favCountMany}" />
                </c:otherwise>
            </c:choose>
        </div>

        <c:choose>
            <c:when test="${page.totalCount == 0}">
                <c:url var="catalogUrl" value="/catalog" />
                <div class="d-flex flex-column align-items-center justify-content-center py-5 favorites-empty">
                    <div class="favorites-empty__icon" aria-hidden="true">
                        <i class="bi bi-heart"></i>
                    </div>
                    <paw:h2 text="${favEmptyTitle}" cssClass="mb-3 fw-bold" />
                    <paw:p text="${favEmptyDesc}" cssClass="mb-4 text-muted fs-5" />
                    <paw:button text="${favEmptyCta}" variant="primary" size="lg" href="${catalogUrl}" />
                </div>
            </c:when>
            <c:otherwise>
                <div class="row g-4">
                    <c:forEach var="publication" items="${favorites}">
                        <div class="col-12 col-sm-6 col-xl-4">
                            <paw:product-card
                                    publication="${publication}"
                                    price="${publication.getEffectivePriceAt(today)}"
                                    isFavorite="${true}" />
                        </div>
                    </c:forEach>
                </div>

                <c:url var="favoritesUrl" value="/favorites"/>
                <paw:pagination
                        currentPage="${page.pageNumber}"
                        totalPages="${page.totalPages}"
                        baseUrl="${favoritesUrl}?" />
            </c:otherwise>
        </c:choose>

    </div>
</section>

<paw:footer></paw:footer>
</body>
</html>
