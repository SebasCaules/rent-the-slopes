<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>

<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fmt" uri="http://java.sun.com/jsp/jstl/fmt" %>
<%@ taglib prefix="paw" tagdir="/WEB-INF/tags" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>

<!DOCTYPE html>
<html>
<head>
    <%@ include file="/WEB-INF/views/layout/head.jsp" %>
    <title><spring:message code="myHistory.title"/> — Rent The Slopes</title>
</head>

<body class="page-bg">

<paw:navbar />

<section class="section-secondary">
    <div class="container">

        <spring:message code="myHistory.title"        var="histTitle"/>
        <spring:message code="myHistory.empty.title"  var="histEmptyTitle"/>
        <spring:message code="myHistory.empty.desc"   var="histEmptyDesc"/>
        <spring:message code="myHistory.empty.cta"    var="histEmptyCta"/>
        <spring:message code="myHistory.lastViewed"   var="histLastViewedLabel"/>
        <spring:message code="catalog.count.single"   var="histCountSingle"/>
        <spring:message code="catalog.count.many"     var="histCountMany" arguments="${page.totalCount}"/>

        <div class="mb-4">
            <paw:h1 cssClass="publish-hero__title mb-2"><c:out value="${histTitle}"/></paw:h1>
            <c:choose>
                <c:when test="${page.totalCount == 1}">
                    <paw:p text="${histCountSingle}" />
                </c:when>
                <c:otherwise>
                    <paw:p text="${histCountMany}" />
                </c:otherwise>
            </c:choose>
        </div>

        <c:choose>
            <c:when test="${page.totalCount == 0}">
                <c:url var="catalogUrl" value="/catalog" />
                <div class="d-flex flex-column align-items-center justify-content-center py-5 favorites-empty">
                    <div class="favorites-empty__icon" aria-hidden="true">
                        <i class="bi bi-clock-history"></i>
                    </div>
                    <paw:h2 text="${histEmptyTitle}" cssClass="mb-3 fw-bold" />
                    <paw:p text="${histEmptyDesc}" cssClass="mb-4 text-muted fs-5" />
                    <paw:button text="${histEmptyCta}" variant="primary" size="lg" href="${catalogUrl}" />
                </div>
            </c:when>
            <c:otherwise>
                <div class="row g-4">
                    <c:forEach var="view" items="${views}">
                        <div class="col-12 col-sm-6 col-xl-4">
                            <paw:product-card
                                    publication="${view.product}"
                                    price="${currentPrices[view.product.id]}" />
                            <p class="text-muted small mt-2 mb-0">
                                <i class="bi bi-clock-history me-1" aria-hidden="true"></i>
                                <c:out value="${histLastViewedLabel}"/>
                                <fmt:parseDate value="${view.lastViewedAt}" pattern="yyyy-MM-dd'T'HH:mm:ss" var="parsedLastViewed" type="both" />
                                <fmt:formatDate value="${parsedLastViewed}" pattern="dd/MM/yyyy HH:mm" />
                            </p>
                        </div>
                    </c:forEach>
                </div>

                <c:url var="historyUrl" value="/my-history"/>
                <paw:pagination
                        currentPage="${page.pageNumber}"
                        totalPages="${page.totalPages}"
                        baseUrl="${historyUrl}?" />
            </c:otherwise>
        </c:choose>

    </div>
</section>

<paw:footer></paw:footer>
</body>
</html>
