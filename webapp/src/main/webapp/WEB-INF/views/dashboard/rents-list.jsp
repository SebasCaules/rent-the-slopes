<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="paw" tagdir="/WEB-INF/tags" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>

<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>

<!DOCTYPE html>
<html>
<head>
    <%@ include file="/WEB-INF/views/layout/head.jsp" %>
    <c:url var="tabsCssUrl" value="/css/tabs.css" />
    <link rel="stylesheet" href="${tabsCssUrl}" />
    <spring:message code="${pageTitleCode}" var="pageTitle"/>
    <title><c:out value="${pageTitle}" /> — Rent The Slopes</title>
</head>

<body class="page-bg">
<script src="https://cdn.jsdelivr.net/npm/bootstrap@5.3.8/dist/js/bootstrap.bundle.min.js" integrity="sha384-FKyoEForCGlyvwx9Hj09JcYn3nv7wiPVlz7YYwJrWVcXK/BmnVDxM+D2scQbITxI" crossorigin="anonymous"></script>

<spring:message code="dashboard.rents.empty.action.publish" var="actionPublish"/>
<spring:message code="dashboard.rents.empty.action.catalog" var="actionCatalog"/>
<spring:message code="dashboard.empty.filtered.title"   var="emptyFilteredTitle"/>
<spring:message code="dashboard.empty.filtered.message" var="emptyFilteredMessage"/>
<spring:message code="dashboard.empty.filtered.action"  var="emptyFilteredAction"/>
<spring:message code="${emptyTitleCode}"   var="emptyTitle"/>
<spring:message code="${emptyMessageCode}" var="emptyMessage"/>
<spring:message code="dashboard.subtitle.${role}" var="subtitle"/>
<spring:message code="dashboard.counter.all"      var="counterAll"      arguments="${totalCount}" />
<spring:message code="dashboard.counter.filtered" var="counterFiltered" arguments="${shownCount},${totalCount}" />

<paw:navbar></paw:navbar>
<section class=" section-secondary">
    <div class="container">
        <header class="dashboard-header">
            <paw:h1 cssClass="dashboard-header__title"><c:out value="${pageTitle}"/></paw:h1>
            <p class="dashboard-header__counter">
                <i class="bi bi-collection" aria-hidden="true"></i>
                <c:choose>
                    <c:when test="${hasFilters eq true}">
                        <span><c:out value="${counterFiltered}" /></span>
                    </c:when>
                    <c:otherwise>
                        <span><c:out value="${counterAll}" /></span>
                    </c:otherwise>
                </c:choose>
            </p>
            <p class="dashboard-header__subtitle">
                <c:out value="${subtitle}"/>
            </p>
        </header>

        <div class="row g-4 align-items-start">
            <div class="col-12 col-lg-3">
                <paw:rent-tabs sections="${sections}" baseHref="${baseHref}" hasFilters="${hasFilters}" />
            </div>

            <div class="col-12 col-lg-9 dashboard-results">
                <c:choose>
                    <c:when test="${empty rents}">
                        <c:choose>
                            <%-- Filters active but no matches → encourage clearing filters --%>
                            <c:when test="${hasFilters eq true}">
                                <div class="dashboard-empty">
                                    <div class="dashboard-empty__icon" aria-hidden="true">
                                        <i class="bi bi-funnel"></i>
                                    </div>
                                    <paw:h2 text="${emptyFilteredTitle}" cssClass="dashboard-empty__title" />
                                    <paw:p text="${emptyFilteredMessage}" cssClass="dashboard-empty__message" />
                                    <paw:button text="${emptyFilteredAction}" variant="primary" size="lg" href="${baseHref}" />
                                </div>
                            </c:when>

                            <%-- No filters and no rents → contextual CTA per role --%>
                            <c:otherwise>
                                <c:choose>
                                    <c:when test="${role eq 'provider'}">
                                        <c:url var="actionUrl" value="/publish" />
                                        <c:set var="actionText" value="${actionPublish}" />
                                    </c:when>
                                    <c:otherwise>
                                        <c:url var="actionUrl" value="/catalog" />
                                        <c:set var="actionText" value="${actionCatalog}" />
                                    </c:otherwise>
                                </c:choose>
                                <div class="dashboard-empty">
                                    <div class="dashboard-empty__icon" aria-hidden="true">
                                        <i class="bi bi-inbox"></i>
                                    </div>
                                    <paw:h2 text="${emptyTitle}" cssClass="dashboard-empty__title" />
                                    <paw:p text="${emptyMessage}" cssClass="dashboard-empty__message" />
                                    <paw:button text="${actionText}" variant="primary" size="lg" href="${actionUrl}" />
                                </div>
                            </c:otherwise>
                        </c:choose>
                    </c:when>
                    <c:otherwise>
                        <div class="row">
                            <c:forEach var="rentInfo" items="${rents}">
                                <div class="col-12 col-sm-6 col-xl-4 mb-4">
                                    <paw:rent-card rentData="${rentInfo}" role="${role}" />
                                </div>
                            </c:forEach>
                        </div>

                        <c:set var="paginationBase" value="${baseHref}?${filterQueryString}"/>
                        <paw:pagination
                                currentPage="${page.pageNumber}"
                                totalPages="${page.totalPages}"
                                baseUrl="${empty filterQueryString ? baseHref.concat('?') : paginationBase.concat('&')}" />
                    </c:otherwise>
                </c:choose>
            </div>
        </div>
    </div>
</section>

<paw:footer></paw:footer>

<script>
(function () {
    if (window.bootstrap && window.bootstrap.Tooltip) {
        document.querySelectorAll('[data-bs-toggle="tooltip"]').forEach(function (el) {
            new window.bootstrap.Tooltip(el);
        });
    }
}());
</script>

</body>
</html>
