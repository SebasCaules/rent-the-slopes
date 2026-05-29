<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fn" uri="http://java.sun.com/jsp/jstl/functions" %>
<%@ taglib prefix="paw" tagdir="/WEB-INF/tags" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>

<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>

<!DOCTYPE html>
<html lang="${pageContext.response.locale}">
<head>
    <%@ include file="/WEB-INF/views/layout/head.jsp" %>
    <c:url var="tabsCssUrl"       value="/css/tabs.css" />
    <c:url var="dashboardCssUrl"  value="/css/dashboard.css" />
    <link rel="stylesheet" href="${tabsCssUrl}" />
    <link rel="stylesheet" href="${dashboardCssUrl}" />
    <spring:message code="${pageTitleCode}" var="pageTitle"/>
    <title><c:out value="${pageTitle}" /> — Rent The Slopes</title>
</head>

<body class="page-bg">

<spring:message code="dashboard.rents.empty.action.publish" var="actionPublish"/>
<spring:message code="dashboard.rents.empty.action.catalog" var="actionCatalog"/>
<spring:message code="${emptyTitleCode}"   var="emptyTitle"/>
<spring:message code="${emptyMessageCode}" var="emptyMessage"/>
<spring:message code="dashboard.subtitle.${role}" var="subtitle"/>
<spring:message code="dashboard.counter.all"      var="counterAll"      arguments="${totalCount}" />
<spring:message code="dashboard.counter.filtered" var="counterFiltered" arguments="${shownCount},${totalCount}" />
<spring:message code="dashboard.row.empty"        var="rowEmpty" />

<c:set var="hasAnyRents"  value="${totalCount > 0}" />
<c:set var="isActivasTab" value="${selectedTab eq 'activas'}" />
<c:set var="isFinalizadasTab" value="${selectedTab eq 'finalizadas'}" />
<c:set var="hasGroupedRows" value="${not empty groupedRows}" />

<paw:navbar></paw:navbar>
<section class=" section-secondary">
    <div class="container">
        <c:if test="${rentStateError}">
            <span class="d-none rts-flash" data-type="error"><spring:message code="rent.flash.stateError"/></span>
        </c:if>
        <paw:page-header title="${pageTitle}" subtitle="${subtitle}"
                         cssClass="dashboard-header"
                         subtitleCssClass="dashboard-header__subtitle">
            <p class="dashboard-header__counter mb-0">
                <i class="bi bi-collection" aria-hidden="true"></i>
                <c:choose>
                    <c:when test="${isActivasTab}">
                        <span><c:out value="${counterAll}" /></span>
                    </c:when>
                    <c:otherwise>
                        <span><c:out value="${counterFiltered}" /></span>
                    </c:otherwise>
                </c:choose>
            </p>
        </paw:page-header>

        <div class="row g-4 align-items-start">
            <div class="col-12 col-lg-3">
                <paw:rent-tabs tabs="${tabs}" tabCounts="${tabCounts}"
                               selectedTab="${selectedTab}" i18nPrefix="${i18nPrefix}"
                               baseHref="${baseHref}" />
            </div>

            <div class="col-12 col-lg-9 dashboard-results">
                <c:choose>
                    <%-- ===== Sin reservas en absoluto: CTA contextual por rol ===== --%>
                    <c:when test="${not hasAnyRents}">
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
                    </c:when>

                    <%-- ===== Tabs con filas (Activas / Finalizadas) — cada fila colapsable ===== --%>
                    <c:when test="${hasGroupedRows}">
                        <div class="dashboard-rows">
                            <c:forEach var="row" items="${groupedRows}">
                                <c:set var="rowSlug"  value="${row.key}" />
                                <c:set var="rowRents" value="${row.value}" />
                                <section class="dashboard-row">
                                    <details class="dashboard-row__details" open>
                                        <summary>
                                            <header class="dashboard-row__header">
                                                <h2 class="dashboard-row__title">
                                                    <spring:message code="dashboard.${i18nPrefix}.row.${rowSlug}" />
                                                </h2>
                                                <span class="dashboard-row__count<c:if test='${empty rowRents}'> dashboard-row__count--empty</c:if>">
                                                    <c:out value="${empty rowRents ? 0 : fn:length(rowRents)}" />
                                                </span>
                                                <i class="bi bi-chevron-down dashboard-row__chevron" aria-hidden="true"></i>
                                            </header>
                                        </summary>
                                        <c:choose>
                                            <c:when test="${empty rowRents}">
                                                <p class="dashboard-row__empty"><c:out value="${rowEmpty}" /></p>
                                            </c:when>
                                            <c:otherwise>
                                                <div class="row">
                                                    <c:forEach var="rentInfo" items="${rowRents}">
                                                        <div class="col-12 col-sm-6 col-xl-4 mb-4">
                                                            <paw:rent-card rentData="${rentInfo}" role="${role}" reviewableRentIds="${reviewableRentIds}" />
                                                        </div>
                                                    </c:forEach>
                                                </div>
                                            </c:otherwise>
                                        </c:choose>
                                    </details>
                                </section>
                            </c:forEach>
                        </div>

                        <%-- Activas no se pagina (suele caber); Finalizadas sí. --%>
                        <c:if test="${isFinalizadasTab and page.totalPages > 1}">
                            <c:url var="paginationBaseUrl" value="${baseHref}">
                                <c:param name="_" value="1" />
                                <c:if test="${not empty selectedTab}">
                                    <c:param name="filter" value="${selectedTab}" />
                                </c:if>
                            </c:url>
                            <paw:pagination
                                    currentPage="${page.pageNumber}"
                                    totalPages="${page.totalPages}"
                                    baseUrl="${paginationBaseUrl}" />
                        </c:if>
                    </c:when>

                    <%-- ===== Otros tabs (Caducadas/Rechazadas): grilla normal ===== --%>
                    <c:otherwise>
                        <c:choose>
                            <c:when test="${empty rents}">
                                <div class="dashboard-empty">
                                    <div class="dashboard-empty__icon" aria-hidden="true">
                                        <i class="bi bi-inbox"></i>
                                    </div>
                                    <paw:h2 text="${emptyTitle}" cssClass="dashboard-empty__title" />
                                    <paw:p text="${emptyMessage}" cssClass="dashboard-empty__message" />
                                </div>
                            </c:when>
                            <c:otherwise>
                                <div class="row">
                                    <c:forEach var="rentInfo" items="${rents}">
                                        <div class="col-12 col-sm-6 col-xl-4 mb-4">
                                            <paw:rent-card rentData="${rentInfo}" role="${role}" reviewableRentIds="${reviewableRentIds}" />
                                        </div>
                                    </c:forEach>
                                </div>

                                <c:url var="paginationBaseUrl" value="${baseHref}">
                                    <c:param name="_" value="1" />
                                    <c:if test="${not empty selectedTab}">
                                        <c:param name="filter" value="${selectedTab}" />
                                    </c:if>
                                </c:url>
                                <paw:pagination
                                        currentPage="${page.pageNumber}"
                                        totalPages="${page.totalPages}"
                                        baseUrl="${paginationBaseUrl}" />
                            </c:otherwise>
                        </c:choose>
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
